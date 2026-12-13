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
import com.sabid.xcustomization.gating.GatingManager
import com.sabid.xcustomization.gesture.CustomGestureDatabase
import com.sabid.xcustomization.gesture.CustomGestureEngine
import com.sabid.xcustomization.gesture.CustomGestureMatch
import com.sabid.xcustomization.gesture.CustomGestureRepository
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
    lateinit var customGestureEngine: CustomGestureEngine
        private set
    lateinit var actionExecutor: ActionExecutor
        private set
    lateinit var gatingManager: GatingManager
        private set
    lateinit var settingsRepository: BackTapSettingsRepository
        private set
    lateinit var customGestureRepository: CustomGestureRepository
        private set

    private var sensorManager: SensorManager? = null

    @Volatile
    var currentSettings: BackTapSettings = BackTapSettings()
        private set

    @Volatile
    private var recordingPaused: Boolean = false

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        customGestureEngine = CustomGestureEngine()
        actionExecutor = ActionExecutor(this)
        gatingManager = GatingManager(this)
        gatingManager.register()
        settingsRepository = BackTapSettingsRepository(applicationContext.backTapDataStore)
        customGestureRepository = CustomGestureRepository(
            CustomGestureDatabase.getInstance(applicationContext).dao()
        )
        instance = this

        serviceScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                currentSettings = settings
                gatingManager.gateScreenOff = settings.gateScreenOff
                gatingManager.gateInCall = settings.gateInCall
                updateListeningState()
            }
        }

        serviceScope.launch {
            customGestureRepository.gesturesFlow.collect { gestures ->
                customGestureEngine.registeredGestures = gestures
            }
        }

        serviceScope.launch {
            customGestureRepository.falseFlagsFlow.collect { flags ->
                customGestureEngine.falseFlags = flags
            }
        }

        serviceScope.launch {
            gatingManager.isGated.collect { isGated ->
                Log.d(TAG, "Gating state changed: isGated=$isGated")
                updateListeningState()
            }
        }

        serviceScope.launch {
            customGestureEngine.matches.collect { match ->
                try {
                    handleCustomGestureMatch(match)
                } catch (t: Throwable) {
                    Log.e(TAG, "Error handling custom gesture match: ${t.message}", t)
                }
            }
        }

        serviceScope.launch {
            customGestureEngine.liveEnergy.collect { energy ->
                _liveCustomEnergy.value = energy
            }
        }

        serviceScope.launch {
            customGestureEngine.lastRejectionReason.collect { reason ->
                _lastCustomRejectionReason.value = reason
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
        _liveCustomEnergy.value = 0f
        _lastCustomMatch.value = null
        _lastCustomRejectionReason.value = null
        gatingManager.unregister()
        sensorManager?.let {
            customGestureEngine.stopListening(it)
        }
        serviceScope.cancel()
    }

    fun setEngineEnabled(enabled: Boolean) {
        customGestureEngine.isEnabled = enabled
        if (!enabled) {
            customGestureEngine.resetState()
        }
    }

    fun setRecordingPaused(paused: Boolean) {
        recordingPaused = paused
        updateListeningState()
    }

    private fun updateListeningState() {
        try {
            val sm = sensorManager ?: return
            val shouldListen = currentSettings.serviceEnabled &&
                !gatingManager.isGated.value &&
                !recordingPaused

            if (!shouldListen) {
                customGestureEngine.isEnabled = false
                customGestureEngine.stopListening(sm)
                Log.d(
                    TAG,
                    "Listening state -> paused (enabled=${currentSettings.serviceEnabled}, gated=${gatingManager.isGated.value}, recordingPaused=$recordingPaused)"
                )
                return
            }

            customGestureEngine.isEnabled = true
            val success = customGestureEngine.startListening(sm)
            Log.d(TAG, "Listening state -> CUSTOM_GESTURES ($success)")
        } catch (t: Throwable) {
            Log.e(TAG, "Error updating listening state: ${t.message}", t)
        }
    }

    private fun handleCustomGestureMatch(match: CustomGestureMatch) {
        try {
            Log.i(TAG, "Custom gesture matched: ${match.gesture.name} -> ${match.gesture.action} (score=${match.normalizedScore})")

            if (currentSettings.hapticFeedbackEnabled) {
                triggerHapticFeedback()
            }

            actionExecutor.execute(match.gesture.action, match.gesture.appPackage, this)
            _lastCustomMatch.value = match

            serviceScope.launch {
                try {
                    customGestureRepository.recordTriggerEvent(match)
                    _customGestureFlow.emit(match)
                } catch (t: Throwable) {
                    Log.e(TAG, "Error recording custom gesture match: ${t.message}", t)
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Error handling custom gesture match: ${t.message}", t)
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

        private val _customGestureFlow = MutableSharedFlow<CustomGestureMatch>(extraBufferCapacity = 32)
        val customGestureFlow: SharedFlow<CustomGestureMatch> = _customGestureFlow.asSharedFlow()

        private val _liveCustomEnergy = MutableStateFlow(0f)
        val liveCustomEnergy: StateFlow<Float> = _liveCustomEnergy.asStateFlow()

        private val _lastCustomMatch = MutableStateFlow<CustomGestureMatch?>(null)
        val lastCustomMatch: StateFlow<CustomGestureMatch?> = _lastCustomMatch.asStateFlow()

        private val _lastCustomRejectionReason = MutableStateFlow<String?>(null)
        val lastCustomRejectionReason: StateFlow<String?> = _lastCustomRejectionReason.asStateFlow()

        @Volatile
        var instance: BackTapAccessibilityService? = null
            private set
    }
}
