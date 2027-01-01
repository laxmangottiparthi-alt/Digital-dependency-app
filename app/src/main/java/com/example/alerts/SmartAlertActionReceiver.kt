package com.example.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

class SmartAlertActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, -1)
        val routineId = intent.getStringExtra(EXTRA_ROUTINE_ID)

        when (intent.action) {
            ACTION_SNOOZE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Reminder"
                val body = intent.getStringExtra(EXTRA_BODY) ?: "Take a mindful break."
                val catName = intent.getStringExtra(EXTRA_CATEGORY)
                val cat = AlertCategory.entries.firstOrNull { it.name == catName } ?: AlertCategory.ROUTINE
                val mins = intent.getIntExtra(EXTRA_SNOOZE_MIN, SmartAlertsStore.getConfig(context).snoozeMinutes)
                RoutineAlarmScheduler.scheduleSnooze(context, title, body, cat, routineId, mins)
            }

            ACTION_MARK_DONE -> {
                if (routineId != null) {
                    SmartAlertsStore.setRoutineCompletedToday(context, routineId, completed = true)
                }
            }

            ACTION_DISMISS -> Unit
        }

        if (notifId >= 0) {
            runCatching { NotificationManagerCompat.from(context).cancel(notifId) }
        }
    }

    companion object {
        const val ACTION_SNOOZE = "com.example.alerts.ACTION_SNOOZE"
        const val ACTION_MARK_DONE = "com.example.alerts.ACTION_MARK_DONE"
        const val ACTION_DISMISS = "com.example.alerts.ACTION_DISMISS"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_ROUTINE_ID = "extra_routine_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_SNOOZE_MIN = "extra_snooze_min"
    }
}
