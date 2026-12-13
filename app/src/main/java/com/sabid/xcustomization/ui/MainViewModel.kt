package com.sabid.xcustomization.ui

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.SensorManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sabid.xcustomization.actions.ActionExecutor
import com.sabid.xcustomization.actions.BackTapAction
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
import com.sabid.xcustomization.vibrate.VibrateTimerManager
import com.sabid.xcustomization.vibrate.VibrateTimerState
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

    private val _hasNotificationPermission = MutableStateFlow(true)
    val hasNotificationPermission: StateFlow<Boolean> = _hasNotificationPermission.asStateFlow()

    private val _hasNotificationPolicyAccess = MutableStateFlow(true)
    val hasNotificationPolicyAccess: StateFlow<Boolean> = _hasNotificationPolicyAccess.asStateFlow()

    val vibrateTimerState: StateFlow<VibrateTimerState> = VibrateTimerManager.getInstance(application).timerState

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

    private var studioGestureEngine: CustomGestureEngine? = null
    private var sensorManager: SensorManager? = null
    private val localActionExecutor = ActionExecutor(application)

    init {
        checkPermissionsStatus()
        setupTapObservers()
        viewModelScope.launch {
            settings.collect { s ->
                VibrateTimerManager.getInstance(application).setConfiguredDurationMinutes(s.vibrateDefaultDurationMinutes)
                VibrateTimerManager.getInstance(application).setIncrementMinutes(s.vibrateIncrementMinutes)
            }
        }
    }

    private fun setupTapObservers() {
        val context = getApplication<Application>()
        sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

        val customEngine = CustomGestureEngine()
        studioGestureEngine = customEngine

        viewModelScope.launch {
            settings.collect { _ ->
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
                updateFallbackSensors()
            }
        }

        // Custom gesture engine collectors
        viewModelScope.launch {
            customEngine.liveEnergy.collect { energy ->
                if (_isRecording.value || !_isAccessibilityServiceEnabled.value) {
                    _liveCustomEnergy.value = energy
                }
            }
        }

        viewModelScope.launch {
            BackTapAccessibilityService.liveCustomEnergy.collect { energy ->
                if (!_isRecording.value && _isAccessibilityServiceEnabled.value) {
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
        val studio = studioGestureEngine ?: return

        val recording = _isRecording.value
        val serviceActive = _isAccessibilityServiceEnabled.value

        if (recording) {
            studio.engineMode = GestureEngineMode.RECORDING_SAMPLE
            studio.isEnabled = true
            studio.startListening(sm)
            return
        }

        if (serviceActive) {
            studio.stopListening(sm)
            return
        }

        studio.engineMode = GestureEngineMode.PASSIVE_DETECTION
        studio.isEnabled = true
        studio.startListening(sm)
    }

    fun checkPermissionsStatus() {
        val context = getApplication<Application>()
        _isAccessibilityServiceEnabled.value = isServiceEnabled(context)
        _hasNotificationPermission.value = hasPostNotificationsPermission(context)
        _hasNotificationPolicyAccess.value = hasNotificationPolicyAccess()
        updateFallbackSensors()
    }

    fun checkAccessibilityServiceStatus() {
        checkPermissionsStatus()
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

    // Timed Vibrate Mode controls
    fun startVibrateTimer(durationMinutes: Int? = null) {
        val manager = VibrateTimerManager.getInstance(getApplication())
        val defaultMin = settings.value.vibrateDefaultDurationMinutes
        val stepMin = settings.value.vibrateIncrementMinutes
        if (durationMinutes != null) {
            manager.startTimer(durationMinutes, stepMin)
        } else {
            manager.startTimer(defaultMin, stepMin)
        }
    }

    fun stopVibrateTimer() {
        VibrateTimerManager.getInstance(getApplication()).stopTimer()
    }

    fun add5MinutesToVibrateTimer() {
        val step = settings.value.vibrateIncrementMinutes
        VibrateTimerManager.getInstance(getApplication()).addMinutes(step)
    }

    fun subtract5MinutesFromVibrateTimer() {
        val step = settings.value.vibrateIncrementMinutes
        VibrateTimerManager.getInstance(getApplication()).subtractMinutes(step)
    }

    fun setVibrateDefaultDurationMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.setVibrateDefaultDurationMinutes(minutes)
        }
        VibrateTimerManager.getInstance(getApplication()).setConfiguredDurationMinutes(minutes)
    }

    fun setVibrateIncrementMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.setVibrateIncrementMinutes(minutes)
        }
        VibrateTimerManager.getInstance(getApplication()).setIncrementMinutes(minutes)
    }

    fun hasNotificationPolicyAccess(): Boolean {
        return VibrateTimerManager.getInstance(getApplication()).hasNotificationPolicyAccess()
    }

    fun openNotificationPolicySettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
    }

    fun hasPostNotificationsPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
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

    // Settings controls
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
            studioGestureEngine?.stopListening(it)
        }
    }
}
