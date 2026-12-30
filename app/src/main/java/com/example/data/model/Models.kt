package com.example.data.model

enum class UsagePurpose(val label: String, val tagline: String, val description: String) {
    LEARNING(
        label = "Learning",
        tagline = "Knowledge & skills",
        description = "Online classes, tutorials, reading, research and educational practice."
    ),
    PRODUCTIVE(
        label = "Productive",
        tagline = "Tasks & goals",
        description = "Work tasks, creating content, planning, communication and useful tasks."
    ),
    ENTERTAINMENT(
        label = "Entertainment",
        tagline = "Rest & recreation",
        description = "Streaming, casual browsing, games and social media for leisure."
    );

    companion object {
        fun fromLabel(value: String): UsagePurpose =
            entries.firstOrNull { it.label.equals(value, ignoreCase = true) || it.name.equals(value, ignoreCase = true) }
                ?: LEARNING
    }
}

data class UsageEntry(
    val id: String,
    val name: String,
    val minutes: Int,
    val purpose: UsagePurpose,
    val date: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class PurposeStat(
    val purpose: UsagePurpose,
    val minutes: Int,
    val fraction: Float
)

data class AnalysisResult(
    val score: Int?,
    val level: String,
    val totalMinutes: Int,
    val entertainmentMinutes: Int,
    val entertainmentPercent: Int?,
    val daysRepresented: Int,
    val entryCount: Int,
    val summary: String,
    val actionTitle: String,
    val advice: String
)

data class DayUsage(
    val dateKey: String,
    val label: String,
    val minutes: Int
)

data class WeeklyReport(
    val days: List<DayUsage>,
    val totalMinutes: Int,
    val dailyAverageMinutes: Int,
    val entryCount: Int,
    val purposeBreakdown: List<PurposeStat>,
    val daysWithinGoal: Int,
    val daysWithEntries: Int
)

data class AssessmentResult(
    val score: Int,
    val date: String,
    val level: String,
    val tip: String
)

data class FeedbackMessage(
    val id: String,
    val name: String,
    val email: String,
    val message: String,
    val date: String,
    val createdAt: Long
)

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}
