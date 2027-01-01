package com.example.alerts

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar
import kotlin.math.abs

object RoutineAlarmScheduler {

    /**
     * Pure next-trigger calculation respecting custom repeat days (Calendar.SUNDAY..SATURDAY).
     */
    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        repeatDays: Set<Int>,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val activeDays = if (repeatDays.isEmpty()) RoutineReminder.ALL_DAYS else repeatDays
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        for (offset in 0..7) {
            val candidate = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dow = candidate.get(Calendar.DAY_OF_WEEK)
            if (dow in activeDays && candidate.timeInMillis > nowMillis + 1_000L) {
                return candidate.timeInMillis
            }
        }
        return cal.apply { add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
    }

    private fun requestCodeFor(id: String): Int = 30_000 + abs(id.hashCode() % 9_000)

    fun scheduleRoutine(context: Context, reminder: RoutineReminder) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val reqCode = requestCodeFor(reminder.id)
        if (!reminder.enabled || !SmartAlertsStore.getConfig(context).masterEnabled) {
            cancelRoutine(context, reminder.id)
            return
        }
        val triggerAt = computeNextTriggerMillis(reminder.hour, reminder.minute, reminder.repeatDays)
        val intent = Intent(context, RoutineAlarmReceiver::class.java).apply {
            putExtra(RoutineAlarmReceiver.EXTRA_ROUTINE_ID, reminder.id)
            putExtra(RoutineAlarmReceiver.EXTRA_TITLE, reminder.title)
            putExtra(RoutineAlarmReceiver.EXTRA_BODY, reminder.message)
            putExtra(RoutineAlarmReceiver.EXTRA_CATEGORY, AlertCategory.ROUTINE.name)
            putExtra(RoutineAlarmReceiver.EXTRA_IS_SNOOZE, false)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleSafely(alarm, triggerAt, pi)
    }

    fun cancelRoutine(context: Context, routineId: String) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val reqCode = requestCodeFor(routineId)
        val intent = Intent(context, RoutineAlarmReceiver::class.java)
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

    fun scheduleSnooze(
        context: Context,
        title: String,
        body: String,
        category: AlertCategory,
        routineId: String?,
        snoozeMinutes: Int
    ) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val safeMins = snoozeMinutes.coerceIn(1, 60)
        val triggerAt = System.currentTimeMillis() + safeMins * 60_000L
        val reqCode = 70_000 + abs((routineId ?: title).hashCode() % 5_000)
        val intent = Intent(context, RoutineAlarmReceiver::class.java).apply {
            putExtra(RoutineAlarmReceiver.EXTRA_ROUTINE_ID, routineId)
            putExtra(RoutineAlarmReceiver.EXTRA_TITLE, title)
            putExtra(RoutineAlarmReceiver.EXTRA_BODY, body)
            putExtra(RoutineAlarmReceiver.EXTRA_CATEGORY, category.name)
            putExtra(RoutineAlarmReceiver.EXTRA_IS_SNOOZE, true)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleSafely(alarm, triggerAt, pi)
    }

    fun rescheduleAll(context: Context) {
        val config = SmartAlertsStore.getConfig(context)
        val routines = SmartAlertsStore.getRoutines(context)
        routines.forEach { reminder ->
            if (config.masterEnabled && reminder.enabled) {
                scheduleRoutine(context, reminder)
            } else {
                cancelRoutine(context, reminder.id)
            }
        }
        if (config.masterEnabled) {
            UsageMonitorWorker.ensureScheduled(context)
        } else {
            UsageMonitorWorker.cancel(context)
        }
    }

    private fun scheduleSafely(alarm: AlarmManager, triggerAtMillis: Long, pi: PendingIntent) {
        runCatching {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarm.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }.onFailure {
            runCatching {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }
}
