package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.Calendar

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Digital Dependency Reminder"
        val body = intent.getStringExtra(EXTRA_BODY) ?: "Take a mindful pause and check your balance."
        val id = intent.getIntExtra(EXTRA_ID, 1001)
        ReminderScheduler.showNotification(context, id, title, body)
    }

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_ID = "extra_id"
    }
}

object ReminderScheduler {
    private const val CHANNEL_ID = "digital_wellness_reminders"
    private const val REQ_FOCUS = 2001
    private const val REQ_BREAK = 2002
    private const val REQ_GOAL = 2003
    private const val REQ_BEDTIME = 2004

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wellness Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Optional reminders for focus sessions, breaks, usage goals, and bedtime."
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun showNotification(context: Context, id: Int, title: String, body: String) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }

    fun syncReminders(
        context: Context,
        notifyFocus: Boolean,
        notifyBreaks: Boolean,
        notifyGoals: Boolean,
        notifyBedtime: Boolean,
        focusStartHour: Int,
        bedtimeHour: Int
    ) {
        ensureChannel(context)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        if (notifyFocus) {
            scheduleDaily(
                context, alarm, REQ_FOCUS, focusStartHour, 0,
                "Focus session reminder",
                "Ready for a focused study or work session? Try setting a 25-minute timer."
            )
        } else cancel(context, alarm, REQ_FOCUS)

        if (notifyBreaks) {
            scheduleDaily(
                context, alarm, REQ_BREAK, 14, 0,
                "Mindful break reminder",
                "Time to stretch, rest your eyes, and step away from the screen for a few minutes."
            )
        } else cancel(context, alarm, REQ_BREAK)

        if (notifyGoals) {
            scheduleDaily(
                context, alarm, REQ_GOAL, 19, 0,
                "Daily usage goal check-in",
                "Check today's screen-time summary and celebrate your progress."
            )
        } else cancel(context, alarm, REQ_GOAL)

        if (notifyBedtime) {
            scheduleDaily(
                context, alarm, REQ_BEDTIME, bedtimeHour, 0,
                "Screen-free bedtime routine",
                "Consider dimming screens and winding down for restful sleep."
            )
        } else cancel(context, alarm, REQ_BEDTIME)
    }

    private fun scheduleDaily(
        context: Context,
        alarm: AlarmManager,
        reqCode: Int,
        hour: Int,
        minute: Int,
        title: String,
        body: String
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(ReminderReceiver.EXTRA_ID, reqCode)
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_BODY, body)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarm.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pi
        )
    }

    private fun cancel(context: Context, alarm: AlarmManager, reqCode: Int) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarm.cancel(pi)
            pi.cancel()
        }
    }
}
