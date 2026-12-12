package com.sabid.xcustomization.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import android.content.Context
import android.content.Intent
import android.hardware.SensorManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sabid.xcustomization.actions.BackTapAction
import com.sabid.xcustomization.engine.BackTapDetector
import com.sabid.xcustomization.engine.BackTapEvent
import com.sabid.xcustomization.engine.Sensitivity
import com.sabid.xcustomization.repository.BackTapSettings
import com.sabid.xcustomization.repository.BackTapSettingsRepository
import com.sabid.xcustomization.repository.backTapDataStore
import com.sabid.xcustomization.service.BackTapAccessibilityService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: BackTapSettingsRepository = BackTapSettingsRepository(application.backTapDataStore)
) : AndroidViewModel(application) {

    val settings: StateFlow<BackTapSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BackTapSettings()
    )

    private val _isAccessibilityServiceEnabled = MutableStateFlow(false)
    val isAccessibilityServiceEnabled: StateFlow<Boolean> = _isAccessibilityServiceEnabled.asStateFlow()

    private val _liveForce = MutableStateFlow(0f)
    val liveForce: StateFlow<Float> = _liveForce.asStateFlow()

    private val _lastGesture = MutableStateFlow<BackTapEvent.TapDetected?>(null)
    val lastGesture: StateFlow<BackTapEvent.TapDetected?> = _lastGesture.asStateFlow()

    private val _isPressed = MutableStateFlow(false)
    val isPressed: StateFlow<Boolean> = _isPressed.asStateFlow()

    private val _tapCount = MutableStateFlow(0)
    val tapCount: StateFlow<Int> = _tapCount.asStateFlow()

    private var fallbackDetector: BackTapDetector? = null
    private var sensorManager: SensorManager? = null
    private var pressedResetJob: Job? = null

    init {
        checkAccessibilityServiceStatus()
        setupTapObservers()
    }

    private fun setupTapObservers() {
        val context = getApplication<Application>()
        sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val detector = BackTapDetector(scope = viewModelScope)
        fallbackDetector = detector

        viewModelScope.launch {
            settings.collect { s ->
                detector.sensitivity = s.sensitivity
                detector.customThreshold = s.customThreshold
            }
        }

        viewModelScope.launch {
            isAccessibilityServiceEnabled.collect { serviceActive ->
                _tapCount.value = 0
                val sm = sensorManager
                if (serviceActive) {
                    if (sm != null) detector.stopListening(sm)
                } else {
                    if (sm != null) detector.startListening(sm)
                }
            }
        }

        viewModelScope.launch {
            detector.currentTapForce.collect { force ->
                if (!_isAccessibilityServiceEnabled.value) {
                    updateLiveForce(force)
                }
            }
        }

        viewModelScope.launch {
            BackTapAccessibilityService.liveTapForce.collect { force ->
                if (_isAccessibilityServiceEnabled.value) {
                    updateLiveForce(force)
                }
            }
        }

        viewModelScope.launch {
            detector.lastDetectedTapEvent.collect { event ->
                if (!_isAccessibilityServiceEnabled.value && event != null) {
                    onTapDetected(event)
                }
            }
        }

        viewModelScope.launch {
            BackTapAccessibilityService.lastTapEvent.collect { event ->
                if (_isAccessibilityServiceEnabled.value && event != null) {
                    onTapDetected(event)
                }
            }
        }

        viewModelScope.launch {
            detector.tapCount.collect { count ->
                if (!_isAccessibilityServiceEnabled.value) {
                    _tapCount.value = count
                }
            }
        }

        viewModelScope.launch {
            BackTapAccessibilityService.tapCount.collect { count ->
                if (_isAccessibilityServiceEnabled.value) {
                    _tapCount.value = count
                }
            }
        }
    }

    private fun updateLiveForce(force: Float) {
        _liveForce.value = force
        if (force >= 1.0f) {
            triggerPressedState()
        }
    }

    private fun onTapDetected(event: BackTapEvent.TapDetected) {
        _lastGesture.value = event
        triggerPressedState()
    }

    private fun triggerPressedState() {
        _isPressed.value = true
        pressedResetJob?.cancel()
        pressedResetJob = viewModelScope.launch {
            delay(750)
            if (_liveForce.value < 1.0f) {
                _isPressed.value = false
            }
        }
    }

    fun checkAccessibilityServiceStatus() {
        val context = getApplication<Application>()
        val active = isServiceEnabled(context)
        _isAccessibilityServiceEnabled.value = active
        val sm = sensorManager
        if (active) {
            if (sm != null) fallbackDetector?.stopListening(sm)
        } else {
            if (sm != null) fallbackDetector?.startListening(sm)
        }
    }

    private fun isServiceEnabled(context: Context): Boolean {
        if (BackTapAccessibilityService.isServiceRunning) return true
        val accessibilityManager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
        val enabledServices = accessibilityManager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        val myPackageName = context.packageName
        for (service in enabledServices) {
            val serviceInfo = service.resolveInfo?.serviceInfo
            if (serviceInfo != null && serviceInfo.packageName == myPackageName &&
                serviceInfo.name == BackTapAccessibilityService::class.java.name) {
                return true
            }
        }
        return false
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    fun setDoubleTapAction(action: BackTapAction, packageName: String = "") {
        viewModelScope.launch {
            repository.setDoubleTapAction(action, packageName)
        }
    }

    fun setTripleTapAction(action: BackTapAction, packageName: String = "") {
        viewModelScope.launch {
            repository.setTripleTapAction(action, packageName)
        }
    }

    fun setSensitivity(sensitivity: Sensitivity) {
        viewModelScope.launch {
            repository.setSensitivity(sensitivity)
        }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setHapticFeedbackEnabled(enabled)
        }
    }

    fun setGateScreenOff(enabled: Boolean) {
        viewModelScope.launch {
            repository.setGateScreenOff(enabled)
        }
    }

    fun setGateInCall(enabled: Boolean) {
        viewModelScope.launch {
            repository.setGateInCall(enabled)
        }
    }

    fun setAutostartOnBoot(enabled: Boolean) {
        viewModelScope.launch {
            repository.setAutostartOnBoot(enabled)
        }
    }

    fun setServiceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setServiceEnabled(enabled)
        }
    }

    override fun onCleared() {
        super.onCleared()
        sensorManager?.let { fallbackDetector?.stopListening(it) }
    }
}
