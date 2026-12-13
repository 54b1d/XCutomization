package com.sabid.xcustomization.vibrate

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.sabid.xcustomization.MainActivity
import com.sabid.xcustomization.R

object VibrateTimerNotificationHelper {

    private const val CHANNEL_ID = "vibrate_mode_timer_channel"
    private const val NOTIFICATION_ID = 2001

    fun showOrUpdateNotification(context: Context, state: VibrateTimerState) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Timed Vibrate Mode",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Shows active vibrate mode countdown timer and quick duration controls"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val totalSeconds = state.remainingTimeMs / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        val timeString = String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
        val step = state.incrementMinutes

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val addIntent = Intent(context, VibrateTimerReceiver::class.java).apply {
            action = VibrateTimerReceiver.ACTION_ADD_5_MIN
        }
        val addPendingIntent = PendingIntent.getBroadcast(
            context,
            1,
            addIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subIntent = Intent(context, VibrateTimerReceiver::class.java).apply {
            action = VibrateTimerReceiver.ACTION_SUBTRACT_5_MIN
        }
        val subPendingIntent = PendingIntent.getBroadcast(
            context,
            2,
            subIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, VibrateTimerReceiver::class.java).apply {
            action = VibrateTimerReceiver.ACTION_STOP_TIMER
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            3,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_vibrate)
            .setContentTitle("Vibrate Mode Active ($timeString)")
            .setContentIntent(openAppPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(0, "+${step} min", addPendingIntent)
            .addAction(0, "-${step} min", subPendingIntent)
            .addAction(0, "Stop", stopPendingIntent)
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    fun cancelNotification(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        notificationManager.cancel(NOTIFICATION_ID)
    }
}
