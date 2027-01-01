package com.example.alerts

import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
class SmartAlertsRobolectricTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Before
    fun setUp() {
        SmartAlertsStore.resetToDefaults(context)
        SmartAlertsStore.clearHistory(context)
    }

    @Test
    fun defaultRoutinesIncludeAllTenRequiredReminders() {
        val routines = SmartAlertsStore.getRoutines(context)
        assertEquals(10, routines.size)
        val titles = routines.map { it.title.lowercase() }
        assertTrue(titles.any { "wake-up" in it })
        assertTrue(titles.any { "breakfast" in it })
        assertTrue(titles.any { "study" in it })
        assertTrue(titles.any { "lunch" in it })
        assertTrue(titles.any { "tea" in it })
        assertTrue(titles.any { "evening break" in it })
        assertTrue(titles.any { "walking" in it })
        assertTrue(titles.any { "dinner" in it })
        assertTrue(titles.any { "sleep" in it })
        assertTrue(titles.any { "eye-rest" in it })
    }

    @Test
    fun thresholdEvaluatorDeduplicatesAndResetsDaily() {
        val thresholds = listOf(50, 80, 100)
        assertNull(ThresholdEvaluator.highestNewThreshold(20, 100, thresholds, emptySet(), "total"))
        assertEquals(50, ThresholdEvaluator.highestNewThreshold(50, 100, thresholds, emptySet(), "total"))

        SmartAlertsStore.markKeysFired(context, listOf("total:50"), todayKey = "2027-01-01")
        val day1Fired = SmartAlertsStore.getFiredKeysForDate(context, "2027-01-01")
        assertNull(ThresholdEvaluator.highestNewThreshold(60, 100, thresholds, day1Fired, "total"))
        assertEquals(80, ThresholdEvaluator.highestNewThreshold(82, 100, thresholds, day1Fired, "total"))
        assertEquals(100, ThresholdEvaluator.highestNewThreshold(110, 100, thresholds, day1Fired, "total"))

        // Next day automatically clears fired keys
        val day2Fired = SmartAlertsStore.getFiredKeysForDate(context, "2027-01-02")
        assertTrue(day2Fired.isEmpty())
        assertEquals(50, ThresholdEvaluator.highestNewThreshold(55, 100, thresholds, day2Fired, "total"))
    }

    @Test
    fun quietHoursHandlesOvernightAndSameDayRanges() {
        val overnight = SmartAlertsConfig(quietHoursEnabled = true, quietStartHour = 22, quietEndHour = 7)
        assertTrue(overnight.isInQuietHours(23))
        assertTrue(overnight.isInQuietHours(0))
        assertTrue(overnight.isInQuietHours(6))
        assertFalse(overnight.isInQuietHours(7))
        assertFalse(overnight.isInQuietHours(14))

        val daytime = SmartAlertsConfig(quietHoursEnabled = true, quietStartHour = 13, quietEndHour = 15)
        assertTrue(daytime.isInQuietHours(13))
        assertTrue(daytime.isInQuietHours(14))
        assertFalse(daytime.isInQuietHours(15))
    }

    @Test
    fun routinePersistenceCompleteAndDeleteWork() {
        val custom = RoutineReminder(
            id = "custom_1",
            title = "Hydration check",
            message = "Drink a glass of water.",
            hour = 11,
            minute = 15,
            repeatDays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY)
        )
        SmartAlertsStore.upsertRoutine(context, custom)
        assertTrue(SmartAlertsStore.getRoutines(context).any { it.id == "custom_1" })

        SmartAlertsStore.setRoutineCompletedToday(context, "custom_1", true)
        val saved = SmartAlertsStore.getRoutines(context).first { it.id == "custom_1" }
        assertTrue(saved.isCompletedToday())

        SmartAlertsStore.deleteRoutine(context, "custom_1")
        assertFalse(SmartAlertsStore.getRoutines(context).any { it.id == "custom_1" })
    }

    @Test
    fun nextTriggerMillisAdvancesToSelectedRepeatDay() {
        val cal = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 4, 12, 0, 0) // Monday 12:00 PM
            set(Calendar.MILLISECOND, 0)
        }
        val next = RoutineAlarmScheduler.computeNextTriggerMillis(
            hour = 10,
            minute = 0,
            repeatDays = setOf(Calendar.WEDNESDAY),
            nowMillis = cal.timeInMillis
        )
        val result = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(Calendar.WEDNESDAY, result.get(Calendar.DAY_OF_WEEK))
        assertEquals(10, result.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, result.get(Calendar.MINUTE))
    }

    @Test
    fun notificationHistoryReadAndClearWork() {
        SmartAlertsStore.recordHistory(context, AlertCategory.APP_LIMIT, "Instagram limit", "Reached 80%.", "com.instagram.android")
        SmartAlertsStore.recordHistory(context, AlertCategory.ROUTINE, "Lunch time", "Take a break.")
        val items = SmartAlertsStore.historyFlow.value
        assertEquals(2, items.size)
        assertTrue(items.all { !it.isRead })

        SmartAlertsStore.markHistoryRead(context, items.first().id)
        assertEquals(1, SmartAlertsStore.historyFlow.value.count { !it.isRead })

        SmartAlertsStore.markAllHistoryRead(context)
        assertEquals(0, SmartAlertsStore.historyFlow.value.count { !it.isRead })

        SmartAlertsStore.clearHistory(context)
        assertTrue(SmartAlertsStore.historyFlow.value.isEmpty())
    }

    @Test
    fun manifestRegistersReceiversAndBootPermission() {
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_RECEIVERS or PackageManager.GET_PERMISSIONS)
        assertTrue(pkgInfo.requestedPermissions?.contains(android.Manifest.permission.RECEIVE_BOOT_COMPLETED) == true)

        val receiverNames = pkgInfo.receivers?.map { it.name }.orEmpty()
        assertTrue(receiverNames.any { it.endsWith("RoutineAlarmReceiver") })
        assertTrue(receiverNames.any { it.endsWith("SmartAlertActionReceiver") })
        assertTrue(receiverNames.any { it.endsWith("AlertsBootReceiver") })

        val bootResolved = pm.queryBroadcastReceivers(Intent(Intent.ACTION_BOOT_COMPLETED), 0)
        assertNotNull(bootResolved.firstOrNull { it.activityInfo.name.endsWith("AlertsBootReceiver") })
    }
}
