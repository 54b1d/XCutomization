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
import com.sabid.xcustomization.actions.ActionExecutor
import com.sabid.xcustomization.actions.BackTapAction
import com.sabid.xcustomization.engine.BackTapDetector
import com.sabid.xcustomization.engine.BackTapEvent
import com.sabid.xcustomization.engine.DetectionMode
import com.sabid.xcustomization.engine.Sensitivity
import com.sabid.xcustomization.gesture.CustomGesture
import com.sabid.xcustomization.gesture.CustomGestureDatabase
import com.sabid.xcustomization.gesture.CustomGestureEngine
import com.sabid.xcustomization.gesture.CustomGestureMatch
import com.sabid.xcustomization.gesture.CustomGestureRepository
import com.sabid.xcustomization.gesture.FalseFlagRecord
import com.sabid.xcustomization.gesture.GestureEngineMode
import com.sabid.xcustomization.gesture.GestureWindow
import com.sabid.xcustomization.gesture.TriggerLogRecord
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
    private val repository: BackTapSettingsRepository = BackTapSettingsRepository(application.backTapDataStore),
    private val gestureRepository: CustomGestureRepository = CustomGestureRepository(
        CustomGestureDatabase.getInstance(application).dao()
    )
) : AndroidViewModel(application) {

    val settings: StateFlow<BackTapSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BackTapSettings()
    )

    val customGestures: StateFlow<List<CustomGesture>> = gestureRepository.gesturesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val falseFlags: StateFlow<List<FalseFlagRecord>> = gestureRepository.falseFlagsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val triggerLogs: StateFlow<List<TriggerLogRecord>> = gestureRepository.triggerLogsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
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

    // Custom gesture recording & live match state
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isCapturingMotion = MutableStateFlow(false)
    val isCapturingMotion: StateFlow<Boolean> = _isCapturingMotion.asStateFlow()

    private val _recordedSamples = MutableStateFlow<List<GestureWindow>>(emptyList())
    val recordedSamples: StateFlow<List<GestureWindow>> = _recordedSamples.asStateFlow()

    private val _liveCustomEnergy = MutableStateFlow(0f)
    val liveCustomEnergy: StateFlow<Float> = _liveCustomEnergy.asStateFlow()

    private val _lastCustomMatch = MutableStateFlow<CustomGestureMatch?>(null)
    val lastCustomMatch: StateFlow<CustomGestureMatch?> = _lastCustomMatch.asStateFlow()

    private val _lastCustomRejectionReason = MutableStateFlow<String?>(null)
    val lastCustomRejectionReason: StateFlow<String?> = _lastCustomRejectionReason.asStateFlow()

    private var fallbackClassicDetector: BackTapDetector? = null
    private var studioGestureEngine: CustomGestureEngine? = null
    private var sensorManager: SensorManager? = null
    private var pressedResetJob: Job? = null
    private val localActionExecutor = ActionExecutor(application)

    init {
        checkAccessibilityServiceStatus()
        setupTapObservers()
    }

    private fun setupTapObservers() {
        val context = getApplication<Application>()
        sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

        val classicDetector = BackTapDetector(scope = viewModelScope)
        fallbackClassicDetector = classicDetector

        val customEngine = CustomGestureEngine()
        studioGestureEngine = customEngine

        viewModelScope.launch {
            settings.collect { s ->
                classicDetector.sensitivity = s.sensitivity
                classicDetector.customThreshold = s.customThreshold
                updateFallbackSensors()
            }
        }

        viewModelScope.launch {
            customGestures.collect { list ->
                customEngine.registeredGestures = list
            }
        }

        viewModelScope.launch {
            falseFlags.collect { flags ->
                customEngine.falseFlags = flags
            }
        }

        viewModelScope.launch {
            isAccessibilityServiceEnabled.collect {
                _tapCount.value = 0
                updateFallbackSensors()
            }
        }

        viewModelScope.launch {
            classicDetector.currentTapForce.collect { force ->
                if (!_isAccessibilityServiceEnabled.value &&
                    settings.value.detectionMode == DetectionMode.CLASSIC_BACK_TAP
                ) {
                    updateLiveForce(force)
                }
            }
        }

        viewModelScope.launch {
            BackTapAccessibilityService.liveTapForce.collect { force ->
                if (_isAccessibilityServiceEnabled.value &&
                    settings.value.detectionMode == DetectionMode.CLASSIC_BACK_TAP
                ) {
                    updateLiveForce(force)
                }
            }
        }

        viewModelScope.launch {
            classicDetector.lastDetectedTapEvent.collect { event ->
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
            classicDetector.tapCount.collect { count ->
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

        // Custom gesture engine collectors
        viewModelScope.launch {
            customEngine.liveEnergy.collect { energy ->
                if (_isRecording.value ||
                    (!_isAccessibilityServiceEnabled.value &&
                        settings.value.detectionMode == DetectionMode.CUSTOM_GESTURES)
                ) {
                    _liveCustomEnergy.value = energy
                }
            }
        }

        viewModelScope.launch {
            BackTapAccessibilityService.liveCustomEnergy.collect { energy ->
                if (!_isRecording.value &&
                    _isAccessibilityServiceEnabled.value &&
                    settings.value.detectionMode == DetectionMode.CUSTOM_GESTURES
                ) {
                    _liveCustomEnergy.value = energy
                }
            }
        }

        viewModelScope.launch {
            customEngine.isCapturingMotion.collect { capturing ->
                _isCapturingMotion.value = capturing
            }
        }

        viewModelScope.launch {
            customEngine.recordedWindows.collect { window ->
                if (_isRecording.value) {
                    _recordedSamples.value = _recordedSamples.value + window
                }
            }
        }

        viewModelScope.launch {
            customEngine.matches.collect { match ->
                if (!_isRecording.value && !_isAccessibilityServiceEnabled.value) {
                    _lastCustomMatch.value = match
                    gestureRepository.recordTriggerEvent(match)
                }
            }
        }

        viewModelScope.launch {
            BackTapAccessibilityService.lastCustomMatch.collect { match ->
                if (_isAccessibilityServiceEnabled.value && match != null) {
                    _lastCustomMatch.value = match
                }
            }
        }

        viewModelScope.launch {
            customEngine.lastRejectionReason.collect { reason ->
                if (!_isAccessibilityServiceEnabled.value) {
                    _lastCustomRejectionReason.value = reason
                }
            }
        }

        viewModelScope.launch {
            BackTapAccessibilityService.lastCustomRejectionReason.collect { reason ->
                if (_isAccessibilityServiceEnabled.value) {
                    _lastCustomRejectionReason.value = reason
                }
            }
        }
    }

    private fun updateFallbackSensors() {
        val sm = sensorManager ?: return
        val classic = fallbackClassicDetector ?: return
        val studio = studioGestureEngine ?: return

        val recording = _isRecording.value
        val serviceActive = _isAccessibilityServiceEnabled.value
        val mode = settings.value.detectionMode

        if (recording) {
            classic.stopListening(sm)
            studio.engineMode = GestureEngineMode.RECORDING_SAMPLE
            studio.isEnabled = true
            studio.startListening(sm)
            return
        }

        if (serviceActive) {
            classic.stopListening(sm)
            studio.stopListening(sm)
            return
        }

        when (mode) {
            DetectionMode.CLASSIC_BACK_TAP -> {
                studio.stopListening(sm)
                classic.isEnabled = true
                classic.startListening(sm)
            }

            DetectionMode.CUSTOM_GESTURES -> {
                classic.stopListening(sm)
                studio.engineMode = GestureEngineMode.PASSIVE_DETECTION
                studio.isEnabled = true
                studio.startListening(sm)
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
        updateFallbackSensors()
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

    // Recording Studio controls
    fun startGestureRecording() {
        _isRecording.value = true
        BackTapAccessibilityService.instance?.setRecordingPaused(true)
        studioGestureEngine?.startRecordingMode()
        updateFallbackSensors()
    }

    fun stopGestureRecording() {
        studioGestureEngine?.flushActiveSegment()
        _isRecording.value = false
        studioGestureEngine?.stopRecordingMode()
        BackTapAccessibilityService.instance?.setRecordingPaused(false)
        updateFallbackSensors()
    }

    fun removeRecordedSample(index: Int) {
        val current = _recordedSamples.value
        if (index in current.indices) {
            _recordedSamples.value = current.toMutableList().apply { removeAt(index) }
        }
    }

    fun clearRecordedSamples() {
        _recordedSamples.value = emptyList()
    }

    fun saveRecordedGesture(
        name: String,
        action: BackTapAction,
        strictness: Float = 1.0f
    ) {
        val samples = _recordedSamples.value
        if (samples.isEmpty()) return
        stopGestureRecording()
        viewModelScope.launch {
            gestureRepository.saveCustomGesture(
                name = name,
                action = action,
                samples = samples,
                strictness = strictness
            )
            _recordedSamples.value = emptyList()
            if (settings.value.detectionMode != DetectionMode.CUSTOM_GESTURES) {
                repository.setDetectionMode(DetectionMode.CUSTOM_GESTURES)
            }
        }
    }

    fun setCustomGestureEnabled(gestureId: String, enabled: Boolean) {
        viewModelScope.launch {
            gestureRepository.setGestureEnabled(gestureId, enabled)
        }
    }

    fun setCustomGestureStrictness(gestureId: String, strictness: Float) {
        viewModelScope.launch {
            gestureRepository.setGestureStrictness(gestureId, strictness)
        }
    }

    fun updateCustomGestureAction(gestureId: String, action: BackTapAction) {
        viewModelScope.launch {
            gestureRepository.updateGestureAction(gestureId, action)
        }
    }

    fun deleteCustomGesture(gestureId: String) {
        viewModelScope.launch {
            gestureRepository.deleteGesture(gestureId)
        }
    }

    fun tagTriggerAsFalseFlag(triggerId: Long) {
        viewModelScope.launch {
            gestureRepository.tagTriggerAsFalseFlag(triggerId)
        }
    }

    fun deleteFalseFlag(falseFlagId: Long) {
        viewModelScope.launch {
            gestureRepository.deleteFalseFlag(falseFlagId)
        }
    }

    fun clearFalseFlags() {
        viewModelScope.launch {
            gestureRepository.clearFalseFlags()
        }
    }

    fun clearTriggerLogs() {
        viewModelScope.launch {
            gestureRepository.clearTriggerLogs()
        }
    }

    fun testQuickAction(action: BackTapAction): Boolean {
        val service = BackTapAccessibilityService.instance
        return if (service != null) {
            service.actionExecutor.execute(action, null, service)
        } else {
            localActionExecutor.execute(action, null, null)
        }
    }

    // Classic & Shared Settings
    fun setDetectionMode(mode: DetectionMode) {
        viewModelScope.launch {
            repository.setDetectionMode(mode)
        }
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
        if (_isRecording.value) {
            BackTapAccessibilityService.instance?.setRecordingPaused(false)
        }
        sensorManager?.let {
            fallbackClassicDetector?.stopListening(it)
            studioGestureEngine?.stopListening(it)
        }
    }
}
