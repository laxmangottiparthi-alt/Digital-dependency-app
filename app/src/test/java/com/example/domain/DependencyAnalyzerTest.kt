package com.example.domain

import com.example.data.model.AppCategory
import com.example.data.model.AppUsageRecord
import com.example.data.model.DailyRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DependencyAnalyzerTest {

    @Test
    fun `analyzePatterns computes launches longest session and excessive usage alert`() {
        val apps = listOf(
            AppUsageRecord(
                packageName = "com.example.video",
                appName = "VideoHub",
                dateKey = "2026-06-10",
                minutes = 180,
                launchCount = 15,
                longestSessionMinutes = 65,
                category = AppCategory.ENTERTAINMENT.name
            ),
            AppUsageRecord(
                packageName = "com.example.study",
                appName = "StudyNotes",
                dateKey = "2026-06-10",
                minutes = 90,
                launchCount = 4,
                longestSessionMinutes = 40,
                category = AppCategory.EDUCATIONAL.name
            )
        )

        val patterns = DependencyAnalyzer.analyzePatterns(
            todayApps = apps,
            yesterdayMinutes = 180,
            longSessionsCount = 0,
            rapidReopensCount = 6,
            focusWindowMinutes = 45,
            lateNightMinutes = 25,
            goalHours = 4,
            longestSessionAppName = "VideoHub"
        )

        assertEquals(19, patterns.totalLaunches)
        assertEquals(65, patterns.longestSessionMinutes)
        assertEquals("VideoHub", patterns.longestSessionAppName)
        assertEquals(1, patterns.longSessionsCount)
        assertEquals(50, patterns.dailyChangePercent)
        assertTrue(patterns.isExcessiveUsage)
        assertNotNull(patterns.excessiveReason)
    }

    @Test
    fun `generateSmartFeedback includes explainable non-clinical rules`() {
        val apps = listOf(
            AppUsageRecord(
                packageName = "com.example.social",
                appName = "Chatter",
                dateKey = "2026-06-10",
                minutes = 140,
                launchCount = 14,
                longestSessionMinutes = 50,
                category = AppCategory.SOCIAL_MEDIA.name
            ),
            AppUsageRecord(
                packageName = "com.example.game",
                appName = "Quest",
                dateKey = "2026-06-10",
                minutes = 130,
                launchCount = 3,
                longestSessionMinutes = 48,
                category = AppCategory.GAMING.name
            ),
            AppUsageRecord(
                packageName = "com.example.learn",
                appName = "LearnApp",
                dateKey = "2026-06-10",
                minutes = 45,
                launchCount = 2,
                longestSessionMinutes = 30,
                category = AppCategory.EDUCATIONAL.name
            )
        )
        val breakdown = DependencyAnalyzer.breakdownByCategory(apps)
        val patterns = DependencyAnalyzer.analyzePatterns(
            todayApps = apps,
            yesterdayMinutes = 200,
            longSessionsCount = 2,
            rapidReopensCount = 6,
            focusWindowMinutes = 35,
            lateNightMinutes = 30,
            goalHours = 4,
            longestSessionAppName = "Chatter"
        )
        val report = DependencyAnalyzer.buildRangeReport(
            allUsage = apps,
            startDate = "2026-06-04",
            endDate = "2026-06-10",
            goalHours = 4,
            todayHabitsCount = 2,
            assessmentScore = null
        )

        val tips = DependencyAnalyzer.generateSmartFeedback(
            todayApps = apps,
            todayBreakdown = breakdown,
            patterns = patterns,
            goalHours = 4,
            dailyRecords = listOf(DailyRecord(dateKey = "2026-06-10", totalMinutes = 315)),
            report = report
        )

        assertTrue(tips.size >= 5)
        tips.forEach { tip ->
            assertNotNull("Every suggestion should expose its ruleExplanation", tip.ruleExplanation)
            assertTrue(tip.ruleExplanation!!.isNotBlank())
            val combined = "${tip.title} ${tip.body}".lowercase()
            assertFalse("Must not claim medical diagnosis", combined.contains("diagnosed with"))
            assertFalse("Must not diagnose addiction", combined.contains("you are addicted"))
        }
    }

    @Test
    fun `generateSmartFeedback handles empty day safely with onboarding explanation`() {
        val breakdown = DependencyAnalyzer.breakdownByCategory(emptyList())
        val patterns = DependencyAnalyzer.analyzePatterns(emptyList(), 0, 0, 0, 0, 0)
        val report = DependencyAnalyzer.buildRangeReport(emptyList(), "2026-06-04", "2026-06-10", 4, 0, null)

        val tips = DependencyAnalyzer.generateSmartFeedback(
            todayApps = emptyList(),
            todayBreakdown = breakdown,
            patterns = patterns,
            goalHours = 4,
            dailyRecords = emptyList(),
            report = report
        )

        assertTrue(tips.isNotEmpty())
        assertTrue(tips.all { !it.ruleExplanation.isNullOrBlank() })
    }

    @Test
    fun `wellness score remains clamped within 0 to 100`() {
        val breakdown = DependencyAnalyzer.breakdownByCategory(emptyList())
        val lowScore = DependencyAnalyzer.calculateWellnessScore(
            totalMinutes = 900,
            goalHours = 2,
            breakdown = breakdown,
            longSessions = 10,
            lateNightMinutes = 300,
            todayHabitsCount = 0,
            assessmentScore = 45
        )
        val highScore = DependencyAnalyzer.calculateWellnessScore(
            totalMinutes = 60,
            goalHours = 4,
            breakdown = breakdown,
            longSessions = 0,
            lateNightMinutes = 0,
            todayHabitsCount = BalanceAnalytics.HABITS.size,
            assessmentScore = 0
        )
        assertTrue(lowScore in 0..100)
        assertTrue(highScore in 0..100)
        assertTrue(highScore > lowScore)
    }
}
