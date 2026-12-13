package com.sabid.xcustomization.vibrate

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class VibrateTimerState(
    val isActive: Boolean = false,
    val remainingTimeMs: Long = 0L,
    val totalDurationMinutes: Int = 30,
    val incrementMinutes: Int = 5,
    val endTimeMillis: Long = 0L,
    val originalRingerMode: Int = AudioManager.RINGER_MODE_NORMAL
)

class VibrateTimerManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val _timerState = MutableStateFlow(VibrateTimerState())
    val timerState: StateFlow<VibrateTimerState> = _timerState.asStateFlow()

    private var timerJob: Job? = null

    fun hasNotificationPolicyAccess(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            return notificationManager?.isNotificationPolicyAccessGranted == true
        }
        return true
    }

    fun setConfiguredDurationMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 480)
        _timerState.value = _timerState.value.copy(totalDurationMinutes = clamped)
        VibrateTileService.requestTileUpdate(appContext)
    }

    fun setIncrementMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 60)
        _timerState.value = _timerState.value.copy(incrementMinutes = clamped)
        if (_timerState.value.isActive) {
            updateNotificationAndTile()
        }
    }

    @Synchronized
    fun startTimer(
        durationMinutes: Int = _timerState.value.totalDurationMinutes,
        incrementMinutes: Int = _timerState.value.incrementMinutes
    ) {
        val clampedDuration = durationMinutes.coerceIn(1, 480)
        val clampedIncrement = incrementMinutes.coerceIn(1, 60)

        val originalMode = if (!_timerState.value.isActive) {
            audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        } else {
            _timerState.value.originalRingerMode
        }

        try {
            audioManager?.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set ringer mode to vibrate: ${e.message}")
        }

        val durationMs = clampedDuration * 60 * 1000L
        val endTime = SystemClock.elapsedRealtime() + durationMs

        _timerState.value = VibrateTimerState(
            isActive = true,
            remainingTimeMs = durationMs,
            totalDurationMinutes = clampedDuration,
            incrementMinutes = clampedIncrement,
            endTimeMillis = endTime,
            originalRingerMode = originalMode
        )

        updateNotificationAndTile()
        startCountdownJob()
    }

    @Synchronized
    fun addMinutes(minutes: Int = _timerState.value.incrementMinutes) {
        if (!_timerState.value.isActive) return
        val currentEnd = _timerState.value.endTimeMillis
        val newEnd = currentEnd + (minutes * 60 * 1000L)
        val now = SystemClock.elapsedRealtime()
        val newRemaining = (newEnd - now).coerceAtLeast(0L)

        if (newRemaining <= 0L) {
            stopTimer()
            return
        }

        _timerState.value = _timerState.value.copy(
            remainingTimeMs = newRemaining,
            endTimeMillis = newEnd
        )
        updateNotificationAndTile()
    }

    @Synchronized
    fun subtractMinutes(minutes: Int = _timerState.value.incrementMinutes) {
        addMinutes(-minutes)
    }

    @Synchronized
    fun stopTimer() {
        timerJob?.cancel()
        timerJob = null

        val originalMode = _timerState.value.originalRingerMode
        try {
            audioManager?.ringerMode = originalMode
        } catch (e: Exception) {
            Log.e(TAG, "Failed to restore original ringer mode: ${e.message}")
        }

        _timerState.value = VibrateTimerState(
            isActive = false,
            remainingTimeMs = 0L,
            totalDurationMinutes = _timerState.value.totalDurationMinutes,
            incrementMinutes = _timerState.value.incrementMinutes,
            endTimeMillis = 0L,
            originalRingerMode = AudioManager.RINGER_MODE_NORMAL
        )

        VibrateTimerNotificationHelper.cancelNotification(appContext)
        VibrateTileService.requestTileUpdate(appContext)
    }

    private fun startCountdownJob() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (_timerState.value.isActive) {
                val now = SystemClock.elapsedRealtime()
                val remaining = (_timerState.value.endTimeMillis - now).coerceAtLeast(0L)

                if (remaining <= 0L) {
                    stopTimer()
                    break
                }

                _timerState.value = _timerState.value.copy(remainingTimeMs = remaining)
                updateNotificationAndTile()
                delay(1000L)
            }
        }
    }

    private fun updateNotificationAndTile() {
        if (_timerState.value.isActive) {
            VibrateTimerNotificationHelper.showOrUpdateNotification(appContext, _timerState.value)
            VibrateTileService.requestTileUpdate(appContext)
        }
    }

    companion object {
        private const val TAG = "VibrateTimerManager"

        @Volatile
        private var INSTANCE: VibrateTimerManager? = null

        fun getInstance(context: Context): VibrateTimerManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: VibrateTimerManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
