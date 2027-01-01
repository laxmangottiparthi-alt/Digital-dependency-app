package com.example.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class RoutineAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SmartAlertsStore.ensureLoaded(context)
        val routineId = intent.getStringExtra(EXTRA_ROUTINE_ID)
        val isSnooze = intent.getBooleanExtra(EXTRA_IS_SNOOZE, false)
        val categoryName = intent.getStringExtra(EXTRA_CATEGORY)
        val category = AlertCategory.entries.firstOrNull { it.name == categoryName } ?: AlertCategory.ROUTINE

        val routine = routineId?.let { id ->
            SmartAlertsStore.getRoutines(context).firstOrNull { it.id == id }
        }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: routine?.title ?: "Routine reminder"
        val body = intent.getStringExtra(EXTRA_BODY) ?: routine?.message ?: "Take a mindful break."

        if (isSnooze || routine == null || routine.enabled) {
            SmartNotificationManager.deliverAlert(
                context = context,
                category = category,
                title = title,
                body = body,
                routineId = routineId,
                soundOptionOverride = routine?.soundOption,
                customUriOverride = routine?.customSoundUri
            )
        }

        // Schedule the next repeat occurrence for non-snooze routine alarms.
        if (!isSnooze && routine != null && routine.enabled) {
            RoutineAlarmScheduler.scheduleRoutine(context, routine)
        }
    }

    companion object {
        const val EXTRA_ROUTINE_ID = "extra_routine_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_BODY = "extra_body"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    }
}
