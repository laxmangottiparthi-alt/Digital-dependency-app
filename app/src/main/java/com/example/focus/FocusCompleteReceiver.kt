package com.example.focus

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.notifications.ReminderScheduler

/**
 * Fired when a Focus Session ends while the device is locked or the app is backgrounded.
 * Unlocks the active focus session state and posts a high-priority lock-screen notification.
 */
class FocusCompleteReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val minutes = intent.getIntExtra(EXTRA_MINUTES, 25)
        FocusLockManager.markCompletedAndClear(context)

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "DigitalDependency:FocusCompleteWake"
        )
        runCatching { wakeLock?.acquire(3_000L) }
        try {
            showCompletionNotification(context, minutes)
        } finally {
            runCatching {
                if (wakeLock?.isHeld == true) wakeLock.release()
            }
        }
    }

    companion object {
        const val EXTRA_MINUTES = "extra_focus_minutes"
        const val CHANNEL_ID_FOCUS_COMPLETE = "focus_session_complete_alerts"
        const val NOTIFICATION_ID_COMPLETE = 4201

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID_FOCUS_COMPLETE,
                    "Focus Session Complete",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts you when a locked Focus Session finishes."
                    enableVibration(true)
                    lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                }
                context.getSystemService(NotificationManager::class.java)
                    ?.createNotificationChannel(channel)
            }
        }

        fun showCompletionNotification(context: Context, minutes: Int) {
            ensureChannel(context)
            if (!ReminderScheduler.hasNotificationPermission(context)) return

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPending = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID_COMPLETE,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID_FOCUS_COMPLETE)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Focus session complete")
                .setContentText("Your ${minutes}-minute focus session is over. Great job staying focused!")
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("Your ${minutes}-minute focus session is over. Your screen lock guard is lifted — take a short break!")
                )
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(contentPending)
                .build()

            runCatching {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_COMPLETE, notification)
            }
        }
    }
}
