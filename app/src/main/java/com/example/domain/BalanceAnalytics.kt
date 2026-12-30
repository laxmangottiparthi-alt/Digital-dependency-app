package com.example.domain

import com.example.data.model.AnalysisResult
import com.example.data.model.AssessmentResult
import com.example.data.model.DayUsage
import com.example.data.model.PurposeStat
import com.example.data.model.UsageEntry
import com.example.data.model.UsagePurpose
import com.example.data.model.WeeklyReport
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object BalanceAnalytics {
    val HABITS: List<String> = listOf(
        "No phone during meals",
        "No phone before sleeping",
        "Spend time outdoors",
        "Read a book",
        "Study session without distractions"
    )

    val ASSESSMENT_QUESTIONS: List<String> = listOf(
        "I check my phone soon after waking.",
        "I use my phone longer than I planned.",
        "I feel restless without my phone.",
        "I check notifications while studying.",
        "I use screens late at night.",
        "I lose sleep because of screens.",
        "I use my phone during meals.",
        "I scroll to escape stress or boredom.",
        "I have tried to cut down and failed.",
        "My schoolwork suffers because of screens.",
        "I skip offline hobbies to stay online.",
        "People complain about my screen use.",
        "I compare myself with others online.",
        "I fear missing out when offline.",
        "I keep gaming or scrolling despite problems."
    )

    val ASSESSMENT_OPTIONS: List<String> = listOf("Never", "Sometimes", "Often", "Always")

    val DAILY_QUOTES: List<String> = listOf(
        "Your attention is yours to spend.",
        "Small breaks build big focus.",
        "Look up: life is happening.",
        "Rest is not the same as scrolling.",
        "One mindful choice at a time.",
        "Put the phone down, pick a goal up.",
        "Progress matters more than perfection."
    )

    val FOCUS_CHEERS: List<String> = listOf(
        "One task at a time.",
        "You are doing well. Stay with it.",
        "Your future self says thanks."
    )

    private val isoFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val weekdayFormat = SimpleDateFormat("EEE", Locale.getDefault())

    @Synchronized
    fun dateKeyDaysAgo(daysAgo: Int = 0): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return isoFormat.format(cal.time)
    }

    @Synchronized
    fun weekdayLabelDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return weekdayFormat.format(cal.time)
    }

    @Synchronized
    fun formatDateFromMillis(millis: Long): String = isoFormat.format(Date(millis))

    fun todayKey(): String = dateKeyDaysAgo(0)

    fun isValidIsoDate(value: String): Boolean {
        if (!Regex("""^\d{4}-\d{2}-\d{2}$""").matches(value)) return false
        return try {
            synchronized(isoFormat) {
                isoFormat.isLenient = false
                isoFormat.parse(value) != null
            }
        } catch (_: Exception) {
            false
        }
    }

    fun dailyQuote(): String {
        val dayOfMonth = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        return DAILY_QUOTES[dayOfMonth % DAILY_QUOTES.size]
    }

    fun formatMinutes(minutes: Int): String {
        val safe = max(0, minutes)
        return "${safe / 60}h ${safe % 60}m"
    }

    fun formatTimer(seconds: Int): String {
        val safe = max(0, seconds)
        val mm = safe / 60
        val ss = safe % 60
        return String.format(Locale.US, "%02d:%02d", mm, ss)
    }

    fun byPurpose(entries: List<UsageEntry>): List<PurposeStat> {
        val total = entries.sumOf { it.minutes }
        return UsagePurpose.entries.map { purpose ->
            val mins = entries.filter { it.purpose == purpose }.sumOf { it.minutes }
            PurposeStat(
                purpose = purpose,
                minutes = mins,
                fraction = if (total > 0) mins.toFloat() / total.toFloat() else 0f
            )
        }
    }

    fun analyze(entries: List<UsageEntry>): AnalysisResult {
        val total = entries.sumOf { it.minutes }
        val entertainment = entries.filter { it.purpose == UsagePurpose.ENTERTAINMENT }.sumOf { it.minutes }
        val days = entries.map { it.date }.toSet().size

        val score: Int? = if (entries.size >= 3) {
            val hours = total / 60.0
            val raw = max(0.0, (hours - 2.0) * 9.0) +
                (if (total > 0) entertainment.toDouble() / total * 35.0 else 0.0) +
                (if (entries.size > 10) 10.0 else 0.0)
            min(100, raw.roundToInt())
        } else {
            null
        }

        val level = when {
            score == null -> "Not enough data"
            score < 25 -> "Low indicator"
            score < 55 -> "Moderate indicator"
            else -> "High indicator"
        }

        val summary = if (score == null) {
            "Record at least three activities to see this educational indicator."
        } else {
            "This indicator summarizes only the usage entries saved on this device."
        }

        val actionTitle = if (score != null && score >= 55) {
            "Review your longest sessions."
        } else {
            "Keep recording your activity."
        }

        val advice = if (score != null && score >= 55) {
            "Try planning a stopping point before opening entertainment apps, and take regular breaks."
        } else {
            "Use purpose labels consistently so your activity patterns become easier to understand."
        }

        return AnalysisResult(
            score = score,
            level = level,
            totalMinutes = total,
            entertainmentMinutes = entertainment,
            entertainmentPercent = if (total > 0) ((entertainment.toDouble() / total) * 100).roundToInt() else null,
            daysRepresented = days,
            entryCount = entries.size,
            summary = summary,
            actionTitle = actionTitle,
            advice = advice
        )
    }

    fun personalizedTips(entries: List<UsageEntry>): List<String> {
        if (entries.isEmpty()) {
            return listOf(
                "Record a few activities to create a useful summary.",
                "Choose the purpose that best describes each session."
            )
        }
        val total = entries.sumOf { it.minutes }
        val ent = entries.filter { it.purpose == UsagePurpose.ENTERTAINMENT }.sumOf { it.minutes }
        val tips = mutableListOf<String>()
        if (total > 240) {
            tips.add("Your recorded activity is over four hours. Consider scheduling screen-free breaks.")
        }
        if (total > 0 && ent.toDouble() / total > 0.5) {
            tips.add("Entertainment is more than half of your recorded time. Try setting a clear stopping point before starting a session.")
        }
        if (tips.isEmpty()) {
            tips.add("Your recorded categories are spread across your activities. Keep checking whether each session matches your intention.")
        }
        tips.add("Keep devices away during one focused study or work session.")
        tips.add("Review your weekly report and choose one small habit to improve.")
        return tips
    }

    fun weeklyReport(entries: List<UsageEntry>, goalHours: Float): WeeklyReport {
        val days = (6 downTo 0).map { offset ->
            val key = dateKeyDaysAgo(offset)
            val mins = entries.filter { it.date == key }.sumOf { it.minutes }
            DayUsage(
                dateKey = key,
                label = weekdayLabelDaysAgo(offset),
                minutes = mins
            )
        }
        val keySet = days.map { it.dateKey }.toSet()
        val subset = entries.filter { it.date in keySet }
        val total = subset.sumOf { it.minutes }
        val daysWithEntries = days.count { it.minutes > 0 }
        val goalMinutes = (goalHours * 60f).roundToInt()
        val daysWithinGoal = days.count { it.minutes in 1..goalMinutes }
        return WeeklyReport(
            days = days,
            totalMinutes = total,
            dailyAverageMinutes = (total / 7.0).roundToInt(),
            entryCount = subset.size,
            purposeBreakdown = byPurpose(subset),
            daysWithinGoal = daysWithinGoal,
            daysWithEntries = daysWithEntries
        )
    }

    fun scoreAssessment(score: Int, date: String): AssessmentResult {
        val (level, tip) = when {
            score <= 15 -> "Low" to "Keep your phone-free routines going."
            score <= 30 -> "Moderate" to "Set a daily goal, mute extra alerts and keep the hour before bed screen-free."
            else -> "High" to "Start with one small change, such as charging your phone outside the bedroom. Consider talking to a counsellor or trusted adult."
        }
        return AssessmentResult(score = score, date = date, level = level, tip = tip)
    }

    fun wellnessScore(
        todayHabitCount: Int,
        weeklyReport: WeeklyReport,
        goalHours: Float,
        assessment: AssessmentResult?
    ): Int {
        val parts = mutableListOf<Double>()
        parts.add(todayHabitCount.toDouble() / HABITS.size * 100.0)
        if (weeklyReport.daysWithEntries > 0) {
            val avgHours = weeklyReport.totalMinutes / 60.0 / weeklyReport.daysWithEntries
            parts.add(max(0.0, 100.0 - max(0.0, avgHours - goalHours) * 20.0))
        }
        if (assessment != null) {
            parts.add(100.0 - assessment.score.toDouble() / 45.0 * 100.0)
        }
        return parts.average().roundToInt().coerceIn(0, 100)
    }
}
