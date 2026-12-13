package com.sabid.xcustomization.vibrate

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class VibrateTimerReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val manager = VibrateTimerManager.getInstance(context)

        when (action) {
            ACTION_ADD_5_MIN -> manager.addMinutes(5)
            ACTION_SUBTRACT_5_MIN -> manager.subtractMinutes(5)
            ACTION_STOP_TIMER -> manager.stopTimer()
        }
    }

    companion object {
        const val ACTION_ADD_5_MIN = "com.sabid.xcustomization.vibrate.ACTION_ADD_5_MIN"
        const val ACTION_SUBTRACT_5_MIN = "com.sabid.xcustomization.vibrate.ACTION_SUBTRACT_5_MIN"
        const val ACTION_STOP_TIMER = "com.sabid.xcustomization.vibrate.ACTION_STOP_TIMER"
    }
}
