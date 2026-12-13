package com.sabid.xcustomization.vibrate

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.N)
class VibrateTileService : TileService() {

    private val serviceScope = CoroutineScope(Dispatchers.Main)
    private var listenJob: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
        listenJob?.cancel()
        listenJob = serviceScope.launch {
            VibrateTimerManager.getInstance(applicationContext).timerState.collect {
                updateTileState()
            }
        }
    }

    override fun onStopListening() {
        super.onStopListening()
        listenJob?.cancel()
        listenJob = null
    }

    override fun onClick() {
        super.onClick()
        val manager = VibrateTimerManager.getInstance(applicationContext)
        val state = manager.timerState.value

        if (state.isActive) {
            manager.stopTimer()
        } else {
            manager.startTimer(state.totalDurationMinutes.coerceAtLeast(1))
        }
        updateTileState()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val manager = VibrateTimerManager.getInstance(applicationContext)
        val state = manager.timerState.value

        if (state.isActive) {
            val totalSeconds = state.remainingTimeMs / 1000
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            val timeLabel = if (minutes > 0) "${minutes}m" else "${seconds}s"

            tile.state = Tile.STATE_ACTIVE
            tile.label = "Vibrate ($timeLabel)"
            tile.subtitle = "Tap to turn off"
        } else {
            val h = state.totalDurationMinutes / 60
            val m = state.totalDurationMinutes % 60
            val durLabel = if (h > 0) "${h}h ${m}m" else "${m}m"

            tile.state = Tile.STATE_INACTIVE
            tile.label = "Vibrate Mode"
            tile.subtitle = "Start $durLabel timer"
        }
        tile.updateTile()
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    requestListeningState(
                        context,
                        ComponentName(context, VibrateTileService::class.java)
                    )
                } catch (e: Exception) {
                    // Ignore tile update error if not added yet
                }
            }
        }
    }
}
