package com.example.domain

import com.example.data.model.AppCategory
import com.example.data.model.AppUsageRecord
import com.example.data.model.CategoryBreakdownItem
import com.example.data.model.DailyRecord
import com.example.data.model.DayUsage
import com.example.data.model.FeedbackType
import com.example.data.model.PatternMetrics
import com.example.data.model.RangeReport
import com.example.data.model.SmartSuggestion
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object DependencyAnalyzer {

    fun breakdownByCategory(apps: List<AppUsageRecord>): List<CategoryBreakdownItem> {
        val total = apps.sumOf { it.minutes.toInt() }
        return AppCategory.entries.map { cat ->
            val mins = apps.filter { it.resolvedCategory() == cat }.sumOf { it.minutes.toInt() }
            CategoryBreakdownItem(
                category = cat,
                minutes = mins,
                fraction = if (total > 0) mins.toFloat() / total.toFloat() else 0f
            )
        }
    }

    fun calculateWellnessScore(
        totalMinutes: Int,
        goalHours: Int,
        breakdown: List<CategoryBreakdownItem>,
        longSessions: Int,
        lateNightMinutes: Int,
        todayHabitsCount: Int,
        assessmentScore: Int?
    ): Int {
        val parts = mutableListOf<Double>()
        val goalMin = max(60, goalHours * 60)
        val durationScore = if (totalMinutes <= goalMin) {
            100.0
        } else {
            max(0.0, 100.0 - ((totalMinutes - goalMin) / 30.0) * 8.0)
        }
        parts.add(durationScore)

        if (totalMinutes > 0) {
            val productiveMin = breakdown.filter { it.category.isProductiveGroup }.sumOf { it.minutes }
            val entertainmentMin = breakdown.filter {
                it.category == AppCategory.ENTERTAINMENT ||
                    it.category == AppCategory.SOCIAL_MEDIA ||
                    it.category == AppCategory.GAMING
            }.sumOf { it.minutes }
            val balanceScore = ((productiveMin.toDouble() / totalMinutes) * 45.0 +
                (1.0 - entertainmentMin.toDouble() / totalMinutes) * 55.0).coerceIn(0.0, 100.0)
            parts.add(balanceScore)
        }

        val patternPenalty = min(35.0, longSessions * 8.0 + (lateNightMinutes / 15.0) * 5.0)
        parts.add(max(0.0, 100.0 - patternPenalty))
        parts.add((todayHabitsCount.toDouble() / BalanceAnalytics.HABITS.size) * 100.0)

        if (assessmentScore != null) {
            parts.add(max(0.0, 100.0 - (assessmentScore.toDouble() / 45.0) * 100.0))
        }

        return parts.average().roundToInt().coerceIn(0, 100)
    }

    fun analyzePatterns(
        todayApps: List<AppUsageRecord>,
        yesterdayMinutes: Int,
        longSessionsCount: Int,
        rapidReopensCount: Int,
        focusWindowMinutes: Int,
        lateNightMinutes: Int,
        goalHours: Int = 4,
        longestSessionAppName: String? = null
    ): PatternMetrics {
        val todayTotal = todayApps.sumOf { it.minutes.toInt() }
        val delta = if (yesterdayMinutes > 0) {
            (((todayTotal - yesterdayMinutes).toDouble() / yesterdayMinutes) * 100.0).roundToInt()
        } else null

        val frequent = todayApps
            .sortedByDescending { it.launchCount }
            .take(5)

        val totalLaunches = todayApps.sumOf { it.launchCount.toInt() }
        val longestApp = todayApps.maxByOrNull { it.longestSessionMinutes }
        val longestMin = longestApp?.longestSessionMinutes?.toInt() ?: 0
        val longestName = longestSessionAppName ?: longestApp?.appName

        val inferredLong = max(longSessionsCount, todayApps.count { it.longestSessionMinutes >= 45L })
        val goalMinutes = max(60, goalHours * 60)
        val isExcessive = todayTotal > goalMinutes
        val excessiveReason = when {
            todayTotal >= (goalMinutes * 1.25).roundToInt() ->
                "Total screen time (${BalanceAnalytics.formatMinutes(todayTotal)}) is 25%+ above your ${goalHours}h daily goal."
            todayTotal > goalMinutes ->
                "Total screen time (${BalanceAnalytics.formatMinutes(todayTotal)}) exceeded your ${goalHours}h daily goal by ${BalanceAnalytics.formatMinutes(todayTotal - goalMinutes)}."
            else -> null
        }

        return PatternMetrics(
            frequentApps = frequent,
            longSessionsCount = inferredLong,
            rapidReopensCount = rapidReopensCount,
            focusWindowMinutes = focusWindowMinutes,
            lateNightMinutes = lateNightMinutes,
            dailyChangePercent = delta,
            totalLaunches = totalLaunches,
            longestSessionMinutes = longestMin,
            longestSessionAppName = longestName,
            isExcessiveUsage = isExcessive,
            excessiveReason = excessiveReason
        )
    }

    fun generateSmartFeedback(
        todayApps: List<AppUsageRecord>,
        todayBreakdown: List<CategoryBreakdownItem>,
        patterns: PatternMetrics,
        goalHours: Int,
        dailyRecords: List<DailyRecord>,
        report: RangeReport
    ): List<SmartSuggestion> {
        val suggestions = mutableListOf<SmartSuggestion>()
        val total = todayApps.sumOf { it.minutes.toInt() }
        if (total == 0) {
            return listOf(
                SmartSuggestion(
                    title = "Ready to build healthy habits",
                    body = "Grant Usage Access or add an app session manually to unlock tailored, constructive insights based on your routine.",
                    type = FeedbackType.BALANCE,
                    ruleExplanation = "Rule: Shown when today has 0 recorded minutes."
                ),
                SmartSuggestion(
                    title = "Set your study & bedtime windows",
                    body = "Visit Settings to choose focus hours and bedtime so reminders and pattern insights reflect your actual schedule.",
                    type = FeedbackType.FOCUS,
                    ruleExplanation = "Rule: Default onboarding guidance."
                )
            )
        }

        val eduMin = todayBreakdown.firstOrNull { it.category == AppCategory.EDUCATIONAL }?.minutes ?: 0
        val socialMin = todayBreakdown.firstOrNull { it.category == AppCategory.SOCIAL_MEDIA }?.minutes ?: 0
        val entMin = todayBreakdown.firstOrNull { it.category == AppCategory.ENTERTAINMENT }?.minutes ?: 0
        val gamingMin = todayBreakdown.firstOrNull { it.category == AppCategory.GAMING }?.minutes ?: 0

        if (patterns.isExcessiveUsage) {
            val goalMin = max(60, goalHours * 60)
            suggestions.add(
                SmartSuggestion(
                    title = if (total >= (goalMin * 1.25).roundToInt()) "High daily screen-time alert" else "Above today's ${goalHours}h goal",
                    body = "You're at ${BalanceAnalytics.formatMinutes(total)} today. This is an awareness signal, not a medical diagnosis — consider stepping away for a short screen-free break.",
                    type = FeedbackType.BALANCE,
                    ruleExplanation = patterns.excessiveReason ?: "Rule: Triggered when daily screen time exceeds ${goalHours}h goal."
                )
            )
        }

        if (patterns.longSessionsCount >= 1) {
            val longestLabel = if (patterns.longestSessionAppName != null && patterns.longestSessionMinutes > 0) {
                " Longest: ${patterns.longestSessionAppName} (${patterns.longestSessionMinutes}m)."
            } else ""
            suggestions.add(
                SmartSuggestion(
                    title = "Long-session awareness",
                    body = "You had ${patterns.longSessionsCount} continuous session(s) of 45 minutes or more.$longestLabel Try the 20-20-20 eye break and stretch briefly between sessions.",
                    type = FeedbackType.BREAK,
                    ruleExplanation = "Rule: Triggered when any single continuous foreground session reaches 45+ min."
                )
            )
        }

        val topFrequent = patterns.frequentApps.firstOrNull()
        if (topFrequent != null && (topFrequent.launchCount >= 12 || patterns.rapidReopensCount >= 5)) {
            suggestions.add(
                SmartSuggestion(
                    title = "Frequent app-opening pattern",
                    body = "${topFrequent.appName} was opened ${topFrequent.launchCount} time(s) today (${patterns.rapidReopensCount} rapid reopen(s) within 15 min). Batching checks into planned windows can help protect your attention.",
                    type = FeedbackType.FOCUS,
                    ruleExplanation = "Rule: Triggered at 12+ launches for one app or 5+ rapid reopens within 15 min."
                )
            )
        }

        if (entMin + gamingMin >= 90 || (total > 0 && (entMin + gamingMin).toFloat() / total > 0.45f)) {
            suggestions.add(
                SmartSuggestion(
                    title = "Try scheduled entertainment breaks",
                    body = "Entertainment and gaming accounted for ${BalanceAnalytics.formatMinutes(entMin + gamingMin)} today. Setting short planned breaks helps you enjoy leisure time without losing track of the clock.",
                    type = FeedbackType.BREAK,
                    ruleExplanation = "Rule: Triggered when Entertainment + Gaming >= 90m or > 45% of total."
                )
            )
        }

        if (socialMin >= 30 && patterns.focusWindowMinutes >= 20) {
            suggestions.add(
                SmartSuggestion(
                    title = "Protect your focus sessions",
                    body = "Social apps were active during your selected study/focus window (${BalanceAnalytics.formatMinutes(patterns.focusWindowMinutes)}). Try starting a 25-minute Focus Timer or pausing non-essential alerts during study hours.",
                    type = FeedbackType.FOCUS,
                    ruleExplanation = "Rule: Triggered when Social Media >= 30m and focus-window usage >= 20m."
                )
            )
        }

        if (patterns.lateNightMinutes >= 20) {
            suggestions.add(
                SmartSuggestion(
                    title = "Consider a screen-free bedtime routine",
                    body = "You had ${BalanceAnalytics.formatMinutes(patterns.lateNightMinutes)} of late-evening screen time. Putting your phone away 30–60 minutes before sleep can support calmer rest.",
                    type = FeedbackType.BEDTIME,
                    ruleExplanation = "Rule: Triggered when screen time after bedtime hour (or before 05:00) >= 20m."
                )
            )
        }

        val prevEdu = dailyRecords.drop(1).firstOrNull()?.educationalMinutes?.toInt() ?: 0
        if (eduMin >= 30 && eduMin >= prevEdu) {
            suggestions.add(
                SmartSuggestion(
                    title = "Great progress with learning time",
                    body = "You logged ${BalanceAnalytics.formatMinutes(eduMin)} of educational activity today. Keep nurturing intentional screen time that helps you grow.",
                    type = FeedbackType.POSITIVE,
                    ruleExplanation = "Rule: Triggered when Educational >= 30m and >= previous day."
                )
            )
        }

        val trend = report.trendPercent
        if (trend != null && trend < 0) {
            suggestions.add(
                SmartSuggestion(
                    title = "Positive weekly balance trend",
                    body = "Your recent screen time shifted ${trend}% compared with the earlier half of the selected range. Small, consistent steps make a lasting difference.",
                    type = FeedbackType.BALANCE,
                    ruleExplanation = "Rule: Triggered when second half of report range is lower than first half."
                )
            )
        }

        if (suggestions.isEmpty()) {
            suggestions.add(
                SmartSuggestion(
                    title = "Steady and mindful usage",
                    body = "Your digital activity looks balanced relative to your ${goalHours}h goal. Keep noticing which sessions genuinely support your day.",
                    type = FeedbackType.POSITIVE,
                    ruleExplanation = "Rule: Daily usage is within goal with no elevated alert thresholds."
                )
            )
        }

        return suggestions
    }

    fun buildRangeReport(
        allUsage: List<AppUsageRecord>,
        startDate: String,
        endDate: String,
        goalHours: Int,
        todayHabitsCount: Int,
        assessmentScore: Int?
    ): RangeReport {
        val dateKeys = generateDateKeys(startDate, endDate)
        val filtered = allUsage.filter { it.dateKey in dateKeys }

        val days = dateKeys.map { key ->
            val mins = filtered.filter { it.dateKey == key }.sumOf { it.minutes.toInt() }
            DayUsage(
                dateKey = key,
                label = key.takeLast(5),
                minutes = mins
            )
        }

        val groupedApps = filtered.groupBy { it.packageName }.map { (pkg, items) ->
            val sample = items.first()
            AppUsageRecord(
                id = sample.id,
                packageName = pkg,
                appName = sample.appName,
                dateKey = endDate,
                minutes = items.sumOf { it.minutes },
                launchCount = items.sumOf { it.launchCount },
                longestSessionMinutes = items.maxOfOrNull { it.longestSessionMinutes } ?: 0L,
                category = sample.category,
                manual = items.all { it.manual }
            )
        }.sortedByDescending { it.minutes }

        val totalMinutes = days.sumOf { it.minutes }
        val dayCount = max(1, days.size)
        val avgMinutes = (totalMinutes.toDouble() / dayCount).roundToInt()
        val breakdown = breakdownByCategory(groupedApps)
        val goalMin = goalHours * 60
        val daysWithinGoal = days.count { it.minutes in 1..goalMin }

        val trendPercent = if (days.size >= 2) {
            val mid = days.size / 2
            val firstHalf = days.take(mid).sumOf { it.minutes }
            val secondHalf = days.drop(mid).sumOf { it.minutes }
            if (firstHalf > 0) (((secondHalf - firstHalf).toDouble() / firstHalf) * 100.0).roundToInt() else null
        } else null

        val score = calculateWellnessScore(
            totalMinutes = avgMinutes,
            goalHours = goalHours,
            breakdown = breakdown,
            longSessions = groupedApps.count { it.longestSessionMinutes >= 45L },
            lateNightMinutes = 0,
            todayHabitsCount = todayHabitsCount,
            assessmentScore = assessmentScore
        )

        return RangeReport(
            startDate = startDate,
            endDate = endDate,
            days = days,
            totalMinutes = totalMinutes,
            dailyAverageMinutes = avgMinutes,
            appCount = groupedApps.size,
            topApps = groupedApps.take(10),
            categoryBreakdown = breakdown,
            wellnessScore = score,
            trendPercent = trendPercent,
            daysWithinGoal = daysWithinGoal
        )
    }

    private fun generateDateKeys(startDate: String, endDate: String): List<String> {
        val result = mutableListOf<String>()
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val start = runCatching { sdf.parse(startDate) }.getOrNull() ?: return listOf(endDate)
        val end = runCatching { sdf.parse(endDate) }.getOrNull() ?: return listOf(startDate)
        val cal = java.util.Calendar.getInstance()
        cal.time = if (start.before(end) || start == end) start else end
        val limit = if (end.after(start) || start == end) end else start
        var safety = 0
        while (!cal.time.after(limit) && safety < 62) {
            result.add(sdf.format(cal.time))
            cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
            safety++
        }
        return result
    }
}
