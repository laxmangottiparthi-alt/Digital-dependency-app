package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppCategory(
    val label: String,
    val tagline: String,
    val description: String,
    val isProductiveGroup: Boolean
) {
    EDUCATIONAL(
        label = "Educational",
        tagline = "Learning & study",
        description = "Online classes, reading, tutorials, study tools, and research.",
        isProductiveGroup = true
    ),
    PRODUCTIVITY(
        label = "Productivity",
        tagline = "Work & planning",
        description = "Notes, docs, calendars, email, coding, and task management.",
        isProductiveGroup = true
    ),
    SOCIAL_MEDIA(
        label = "Social Media",
        tagline = "Social & feeds",
        description = "Social feeds, messaging platforms, and community apps.",
        isProductiveGroup = false
    ),
    ENTERTAINMENT(
        label = "Entertainment",
        tagline = "Video & leisure",
        description = "Video streaming, music, podcasts, and casual browsing.",
        isProductiveGroup = false
    ),
    GAMING(
        label = "Gaming",
        tagline = "Games & play",
        description = "Mobile games and interactive gaming platforms.",
        isProductiveGroup = false
    ),
    OTHER(
        label = "Other",
        tagline = "Utilities & misc",
        description = "System utilities, settings, shopping, maps, and uncategorized apps.",
        isProductiveGroup = false
    );

    companion object {
        fun fromRaw(value: String?): AppCategory =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) ||
                    it.label.equals(value, ignoreCase = true)
            } ?: OTHER
    }
}

enum class FeedbackType {
    BREAK, FOCUS, BEDTIME, POSITIVE, BALANCE, USER_NOTE;

    companion object {
        fun fromRaw(value: String?): FeedbackType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: BALANCE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dailyGoalHours: Long = 4L,
    val focusStartHour: Long = 9L,
    val focusEndHour: Long = 17L,
    val bedtimeHour: Long = 22L,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val notifyFocus: Boolean = false,
    val notifyBreaks: Boolean = false,
    val notifyGoals: Boolean = false,
    val notifyBedtime: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedTheme(): ThemeMode =
        ThemeMode.entries.firstOrNull { it.name == themeMode } ?: ThemeMode.SYSTEM
}

@Keep
@IgnoreExtraProperties
data class DailyRecord(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val totalMinutes: Long = 0L,
    val appCount: Long = 0L,
    val educationalMinutes: Long = 0L,
    val productivityMinutes: Long = 0L,
    val socialMediaMinutes: Long = 0L,
    val entertainmentMinutes: Long = 0L,
    val gamingMinutes: Long = 0L,
    val otherMinutes: Long = 0L,
    val wellnessScore: Long = 0L,
    val longSessions: Long = 0L,
    val rapidReopens: Long = 0L,
    val focusWindowMinutes: Long = 0L,
    val lateNightMinutes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppUsageRecord(
    @DocumentId val id: String = "",
    val packageName: String = "",
    val appName: String = "",
    val dateKey: String = "",
    val minutes: Long = 0L,
    val launchCount: Long = 0L,
    val longestSessionMinutes: Long = 0L,
    val category: String = AppCategory.OTHER.name,
    val manual: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): AppCategory = AppCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class AppCategoryOverride(
    @DocumentId val id: String = "",
    val packageName: String = "",
    val appName: String = "",
    val category: String = AppCategory.OTHER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): AppCategory = AppCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class FeedbackItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val feedbackType: String = FeedbackType.BALANCE.name,
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedType(): FeedbackType = FeedbackType.fromRaw(feedbackType)
}

@Keep
@IgnoreExtraProperties
data class WeeklyReportSnapshot(
    @DocumentId val id: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val totalMinutes: Long = 0L,
    val dailyAverageMinutes: Long = 0L,
    val topAppName: String = "",
    val topCategory: String = "",
    val wellnessScore: Long = 0L,
    val trendPercent: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HabitLog(
    @DocumentId val id: String = "",
    val dateKey: String = "",
    val completedIndices: List<Long> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssessmentRecord(
    @DocumentId val id: String = "",
    val score: Long = 0L,
    val level: String = "Low",
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class CategoryBreakdownItem(
    val category: AppCategory,
    val minutes: Int,
    val fraction: Float
)

data class AppUsageSession(
    val dateKey: String,
    val packageName: String,
    val appName: String,
    val startMillis: Long,
    val endMillis: Long,
    val durationMinutes: Int,
    val ongoing: Boolean = false
)

data class DailyTrackingMeta(
    val dateKey: String,
    val firstUsedAtMillis: Long? = null,
    val lastUsedAtMillis: Long? = null,
    val usedFallbackPackages: Set<String> = emptySet(),
    val totalLaunches: Int = 0,
    val longestSessionMinutes: Int = 0,
    val longestSessionAppName: String? = null,
    val launchCountReliable: Boolean = true
)

data class PatternMetrics(
    val frequentApps: List<AppUsageRecord>,
    val longSessionsCount: Int,
    val rapidReopensCount: Int,
    val focusWindowMinutes: Int,
    val lateNightMinutes: Int,
    val dailyChangePercent: Int?,
    val totalLaunches: Int = 0,
    val longestSessionMinutes: Int = 0,
    val longestSessionAppName: String? = null,
    val isExcessiveUsage: Boolean = false,
    val excessiveReason: String? = null
)

data class SmartSuggestion(
    val title: String,
    val body: String,
    val type: FeedbackType,
    val ruleExplanation: String? = null
)

data class RangeReport(
    val startDate: String,
    val endDate: String,
    val days: List<DayUsage>,
    val totalMinutes: Int,
    val dailyAverageMinutes: Int,
    val appCount: Int,
    val topApps: List<AppUsageRecord>,
    val categoryBreakdown: List<CategoryBreakdownItem>,
    val wellnessScore: Int,
    val trendPercent: Int?,
    val daysWithinGoal: Int
)

sealed interface CloudState<out T> {
    data object Loading : CloudState<Nothing>
    data class Success<T>(val data: T) : CloudState<T>
    data class Error(val message: String) : CloudState<Nothing>
}
