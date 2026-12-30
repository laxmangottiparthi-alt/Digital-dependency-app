package com.example.usage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class UsageStatsCollectorTest {

    private fun atTime(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int, second: Int = 0): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `multi-activity switch inside same package stays one session and one launch`() {
        val (dayStart, dayEnd) = UsageStatsCollector.dayBoundsMillis(0, atTime(2026, 5, 10, 18, 0))
        val events = listOf(
            RawUsageEvent("com.example.study", "MainActivity", 1, atTime(2026, 5, 10, 10, 0)),
            RawUsageEvent("com.example.study", "LessonActivity", 1, atTime(2026, 5, 10, 10, 5)),
            RawUsageEvent("com.example.study", "MainActivity", 2, atTime(2026, 5, 10, 10, 6)),
            RawUsageEvent("com.example.study", "LessonActivity", 2, atTime(2026, 5, 10, 10, 30))
        )

        val result = UsageStatsCollector.processUsageEvents(
            events = events,
            dateKey = "2026-06-10",
            dayStart = dayStart,
            dayEnd = dayEnd,
            focusStartHour = 9,
            focusEndHour = 17,
            bedtimeHour = 22,
            isCurrentDay = true
        )

        assertEquals(1, result.launchesByPackage["com.example.study"])
        assertEquals(30L * 60_000L, result.totalMsByPackage["com.example.study"])
        assertEquals(1, result.sessions.size)
        assertEquals(30, result.sessions.first().durationMinutes)
        assertEquals(false, result.sessions.first().ongoing)
        assertEquals(30, result.focusWindowMinutes)
        assertEquals(0, result.lateNightMinutes)
        assertEquals(atTime(2026, 5, 10, 10, 0), result.firstUsedAtMillis)
        assertEquals(atTime(2026, 5, 10, 10, 30), result.lastUsedAtMillis)
    }

    @Test
    fun `cross-midnight session is clamped strictly to dayStart and counts active occurrence`() {
        val (dayStart, dayEnd) = UsageStatsCollector.dayBoundsMillis(0, atTime(2026, 5, 10, 12, 0))
        val events = listOf(
            // Started 30 min before midnight
            RawUsageEvent("com.example.video", "PlayerActivity", 1, atTime(2026, 5, 9, 23, 30)),
            // Closed 20 min after midnight
            RawUsageEvent("com.example.video", "PlayerActivity", 2, atTime(2026, 5, 10, 0, 20))
        )

        val result = UsageStatsCollector.processUsageEvents(
            events = events,
            dateKey = "2026-06-10",
            dayStart = dayStart,
            dayEnd = dayEnd,
            focusStartHour = 9,
            focusEndHour = 17,
            bedtimeHour = 22,
            isCurrentDay = true
        )

        assertEquals(20L * 60_000L, result.totalMsByPackage["com.example.video"])
        assertEquals(1, result.launchesByPackage["com.example.video"])
        assertEquals(20, result.lateNightMinutes)
        assertEquals(dayStart, result.firstUsedAtMillis)
        assertEquals(atTime(2026, 5, 10, 0, 20), result.lastUsedAtMillis)
    }

    @Test
    fun `screen off closes open foreground session and ongoing app flushes at dayEnd`() {
        val now = atTime(2026, 5, 10, 14, 0)
        val (dayStart, dayEnd) = UsageStatsCollector.dayBoundsMillis(0, now)
        val events = listOf(
            RawUsageEvent("com.example.chat", "ChatActivity", 1, atTime(2026, 5, 10, 11, 0)),
            // Screen non-interactive (16) closes chat at 11:15
            RawUsageEvent("android", null, 16, atTime(2026, 5, 10, 11, 15)),
            // Reader remains open when collection runs at 14:00
            RawUsageEvent("com.example.reader", "BookActivity", 1, atTime(2026, 5, 10, 13, 10))
        )

        val result = UsageStatsCollector.processUsageEvents(
            events = events,
            dateKey = "2026-06-10",
            dayStart = dayStart,
            dayEnd = dayEnd,
            focusStartHour = 9,
            focusEndHour = 17,
            bedtimeHour = 22,
            isCurrentDay = true
        )

        assertEquals(15L * 60_000L, result.totalMsByPackage["com.example.chat"])
        assertEquals(50L * 60_000L, result.totalMsByPackage["com.example.reader"])
        assertEquals(1, result.longSessionsCount)
        assertEquals("com.example.reader", result.longestSessionPackage)
        assertEquals(50, result.longestSessionMinutes)

        val readerSession = result.sessions.firstOrNull { it.packageName == "com.example.reader" }
        assertNotNull(readerSession)
        assertEquals(true, readerSession?.ongoing)
        assertEquals(dayEnd, readerSession?.endMillis)
    }

    @Test
    fun `rapid reopen within 15 minutes is detected`() {
        val (dayStart, dayEnd) = UsageStatsCollector.dayBoundsMillis(0, atTime(2026, 5, 10, 18, 0))
        val events = listOf(
            RawUsageEvent("com.example.social", "Feed", 1, atTime(2026, 5, 10, 12, 0)),
            RawUsageEvent("com.example.social", "Feed", 2, atTime(2026, 5, 10, 12, 5)),
            RawUsageEvent("com.example.social", "Feed", 1, atTime(2026, 5, 10, 12, 12)),
            RawUsageEvent("com.example.social", "Feed", 2, atTime(2026, 5, 10, 12, 16))
        )

        val result = UsageStatsCollector.processUsageEvents(
            events = events,
            dateKey = "2026-06-10",
            dayStart = dayStart,
            dayEnd = dayEnd,
            focusStartHour = 9,
            focusEndHour = 17,
            bedtimeHour = 22,
            isCurrentDay = true
        )

        assertEquals(2, result.launchesByPackage["com.example.social"])
        assertEquals(1, result.rapidReopensCount)
        assertEquals(9L * 60_000L, result.totalMsByPackage["com.example.social"])
    }

    @Test
    fun `duration crossing bedtime boundary splits focus and late night minutes accurately`() {
        val (dayStart, dayEnd) = UsageStatsCollector.dayBoundsMillis(0, atTime(2026, 5, 10, 23, 30))
        val events = listOf(
            RawUsageEvent("com.example.notes", "Editor", 1, atTime(2026, 5, 10, 21, 30)),
            RawUsageEvent("com.example.notes", "Editor", 2, atTime(2026, 5, 10, 22, 45))
        )

        val result = UsageStatsCollector.processUsageEvents(
            events = events,
            dateKey = "2026-06-10",
            dayStart = dayStart,
            dayEnd = dayEnd,
            focusStartHour = 9,
            focusEndHour = 22,
            bedtimeHour = 22,
            isCurrentDay = true
        )

        assertEquals(30, result.focusWindowMinutes)
        assertEquals(45, result.lateNightMinutes)
        assertEquals(1, result.longSessionsCount)
    }

    @Test
    fun `empty event stream never invents usage data`() {
        val (dayStart, dayEnd) = UsageStatsCollector.dayBoundsMillis(0, atTime(2026, 5, 10, 15, 0))
        val result = UsageStatsCollector.processUsageEvents(
            events = emptyList(),
            dateKey = "2026-06-10",
            dayStart = dayStart,
            dayEnd = dayEnd,
            focusStartHour = 9,
            focusEndHour = 17,
            bedtimeHour = 22,
            isCurrentDay = true
        )

        assertTrue(result.totalMsByPackage.isEmpty())
        assertTrue(result.launchesByPackage.isEmpty())
        assertTrue(result.sessions.isEmpty())
        assertNull(result.firstUsedAtMillis)
        assertNull(result.lastUsedAtMillis)
        assertEquals(0, result.longestSessionMinutes)
        assertEquals("—", UsageStatsCollector.formatTimeOfDay(null))
    }

    @Test
    fun `past dayBoundsMillis spans local midnight to 23 59 59 999`() {
        val now = atTime(2026, 5, 10, 15, 30)
        val (start, end) = UsageStatsCollector.dayBoundsMillis(1, now)
        assertEquals(atTime(2026, 5, 9, 0, 0), start)
        assertEquals(atTime(2026, 5, 10, 0, 0) - 1L, end)
    }
}
