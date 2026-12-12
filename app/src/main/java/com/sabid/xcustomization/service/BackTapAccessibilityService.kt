package com.sabid.xcustomization.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.sabid.xcustomization.actions.ActionExecutor
import com.sabid.xcustomization.actions.BackTapAction
import com.sabid.xcustomization.engine.BackTapDetector
import com.sabid.xcustomization.engine.BackTapEvent
import com.sabid.xcustomization.engine.Sensitivity
import com.sabid.xcustomization.engine.TapType
import com.sabid.xcustomization.gating.GatingManager
import com.sabid.xcustomization.repository.BackTapSettings
import com.sabid.xcustomization.repository.BackTapSettingsRepository
import com.sabid.xcustomization.repository.backTapDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class BackTapAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    lateinit var tapDetector: BackTapDetector
        private set
    lateinit var actionExecutor: ActionExecutor
        private set
    lateinit var gatingManager: GatingManager
        private set
    lateinit var settingsRepository: BackTapSettingsRepository
        private set

    private var sensorManager: SensorManager? = null

    @Volatile
    var currentSettings: BackTapSettings = BackTapSettings()
        private set

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        tapDetector = BackTapDetector(scope = serviceScope)
        actionExecutor = ActionExecutor(this)
        gatingManager = GatingManager(this)
        gatingManager.register()
        settingsRepository = BackTapSettingsRepository(applicationContext.backTapDataStore)
        instance = this

        serviceScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                currentSettings = settings
                tapDetector.sensitivity = settings.sensitivity
                tapDetector.customThreshold = settings.customThreshold
                gatingManager.gateScreenOff = settings.gateScreenOff
                gatingManager.gateInCall = settings.gateInCall
                updateListeningState()
            }
        }

        serviceScope.launch {
            gatingManager.isGated.collect { isGated ->
                Log.d(TAG, "Gating state changed: isGated=$isGated")
                updateListeningState()
            }
        }

        serviceScope.launch {
            tapDetector.events.collect { event ->
                try {
                    handleBackTapEvent(event)
                } catch (t: Throwable) {
                    Log.e(TAG, "Error collecting back tap event: ${t.message}", t)
                }
            }
        }

        serviceScope.launch {
            tapDetector.currentTapForce.collect { force ->
                _liveTapForce.value = force
            }
        }

        serviceScope.launch {
            tapDetector.lastDetectedTapEvent.collect { event ->
                _lastTapEvent.value = event
            }
        }

        serviceScope.launch {
            tapDetector.tapCount.collect { count ->
                _tapCount.value = count
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "BackTapAccessibilityService connected")
        isServiceRunning = true
        instance = this
        updateListeningState()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Accessibility event processing if needed
    }

    override fun onInterrupt() {
        Log.d(TAG, "BackTapAccessibilityService interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "BackTapAccessibilityService destroyed")
        isServiceRunning = false
        if (instance == this) {
            instance = null
        }
        _liveTapForce.value = 0f
        _lastTapEvent.value = null
        _tapCount.value = 0
        gatingManager.unregister()
        sensorManager?.let { tapDetector.stopListening(it) }
        serviceScope.cancel()
    }

    fun setSensitivity(sensitivity: Sensitivity) {
        tapDetector.sensitivity = sensitivity
    }

    fun setCustomThreshold(threshold: Float?) {
        tapDetector.customThreshold = threshold
    }

    fun setEngineEnabled(enabled: Boolean) {
        tapDetector.isEnabled = enabled
        if (!enabled) {
            tapDetector.reset()
        }
    }

    private fun updateListeningState() {
        try {
            val sm = sensorManager ?: return
            val shouldListen = currentSettings.serviceEnabled && !gatingManager.isGated.value
            if (shouldListen) {
                tapDetector.isEnabled = true
                val success = tapDetector.startListening(sm)
                Log.d(TAG, "Listening state updated -> active ($success)")
            } else {
                tapDetector.isEnabled = false
                tapDetector.stopListening(sm)
                Log.d(TAG, "Listening state updated -> paused (serviceEnabled=${currentSettings.serviceEnabled}, isGated=${gatingManager.isGated.value})")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Error updating listening state: ${t.message}", t)
        }
    }

    private fun handleBackTapEvent(event: BackTapEvent) {
        try {
            if (event is BackTapEvent.TapDetected) {
                Log.i(TAG, "Back tap detected: ${event.type}")

                if (currentSettings.hapticFeedbackEnabled) {
                    triggerHapticFeedback()
                }

                val (action, packageName) = when (event.type) {
                    TapType.DOUBLE_TAP -> Pair(currentSettings.doubleTapAction, currentSettings.doubleTapAppPackage)
                    TapType.TRIPLE_TAP -> Pair(currentSettings.tripleTapAction, currentSettings.tripleTapAppPackage)
                }

                actionExecutor.execute(action, packageName, this)

                serviceScope.launch {
                    try {
                        _backTapFlow.emit(event)
                    } catch (t: Throwable) {
                        Log.e(TAG, "Error emitting back tap flow: ${t.message}", t)
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Error handling back tap event: ${t.message}", t)
        }
    }

    private fun triggerHapticFeedback() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator?.vibrate(
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(
                        VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(50)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Haptic feedback trigger error: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "BackTapService"

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        private val _backTapFlow = MutableSharedFlow<BackTapEvent>(extraBufferCapacity = 64)
        val backTapFlow: SharedFlow<BackTapEvent> = _backTapFlow.asSharedFlow()

        private val _liveTapForce = MutableStateFlow(0f)
        val liveTapForce: StateFlow<Float> = _liveTapForce.asStateFlow()

        private val _lastTapEvent = MutableStateFlow<BackTapEvent.TapDetected?>(null)
        val lastTapEvent: StateFlow<BackTapEvent.TapDetected?> = _lastTapEvent.asStateFlow()

        private val _tapCount = MutableStateFlow(0)
        val tapCount: StateFlow<Int> = _tapCount.asStateFlow()

        @Volatile
        var instance: BackTapAccessibilityService? = null
            private set
    }
}
