package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppCategory
import com.example.data.model.AppCategoryOverride
import com.example.data.model.AppUsageRecord
import com.example.data.model.AssessmentRecord
import com.example.data.model.CategoryBreakdownItem
import com.example.data.model.CloudState
import com.example.data.model.DailyRecord
import com.example.data.model.FeedbackItem
import com.example.data.model.FeedbackType
import com.example.data.model.HabitLog
import com.example.data.model.PatternMetrics
import com.example.data.model.RangeReport
import com.example.data.model.SmartSuggestion
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.data.model.WeeklyReportSnapshot
import com.example.data.remote.FirestoreRepository
import com.example.domain.BalanceAnalytics
import com.example.domain.DependencyAnalyzer
import com.example.notifications.ReminderScheduler
import com.example.usage.UsageStatsCollector
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

enum class AppDestination {
    DASHBOARD, APPS, ANALYSIS, REPORTS, SETTINGS
}

enum class AnalysisSubTab(val label: String) {
    PATTERNS("Patterns"),
    FEEDBACK("Feedback"),
    HABITS("Habits"),
    FOCUS("Focus"),
    QUIZ("Quiz")
}

data class DependencyUiState(
    val profile: UserProfile = UserProfile(),
    val hasUsagePermission: Boolean = false,
    val isSyncingUsage: Boolean = false,
    val lastSyncedLabel: String? = null,
    val dailyRecords: List<DailyRecord> = emptyList(),
    val allUsage: List<AppUsageRecord> = emptyList(),
    val todayApps: List<AppUsageRecord> = emptyList(),
    val todayTotalMinutes: Int = 0,
    val yesterdayTotalMinutes: Int = 0,
    val todayCategoryBreakdown: List<CategoryBreakdownItem> = DependencyAnalyzer.breakdownByCategory(emptyList()),
    val productiveMinutes: Int = 0,
    val leisureMinutes: Int = 0,
    val wellnessScore: Int = 0,
    val patterns: PatternMetrics = PatternMetrics(emptyList(), 0, 0, 0, 0, null),
    val suggestions: List<SmartSuggestion> = emptyList(),
    val categoryOverrides: Map<String, AppCategory> = emptyMap(),
    val savedFeedback: List<FeedbackItem> = emptyList(),
    val savedReports: List<WeeklyReportSnapshot> = emptyList(),
    val todayCompletedHabits: Set<Int> = emptySet(),
    val latestAssessment: AssessmentRecord? = null,
    val reportStartDate: String = BalanceAnalytics.dateKeyDaysAgo(6),
    val reportEndDate: String = BalanceAnalytics.todayKey(),
    val rangeReport: RangeReport = DependencyAnalyzer.buildRangeReport(
        emptyList(),
        BalanceAnalytics.dateKeyDaysAgo(6),
        BalanceAnalytics.todayKey(),
        4,
        0,
        null
    ),
    val dailyQuote: String = BalanceAnalytics.dailyQuote(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM
)

class DependencyViewModel(
    private val repository: FirestoreRepository,
    val currentUserId: String
) : ViewModel() {

    private val _activeDestination = MutableStateFlow(AppDestination.DASHBOARD)
    val activeDestination: StateFlow<AppDestination> = _activeDestination.asStateFlow()

    private val _analysisSubTab = MutableStateFlow(AnalysisSubTab.PATTERNS)
    val analysisSubTab: StateFlow<AnalysisSubTab> = _analysisSubTab.asStateFlow()

    private val _hasUsagePermission = MutableStateFlow(false)
    private val _isSyncing = MutableStateFlow(false)
    private val _lastSyncedLabel = MutableStateFlow<String?>(null)
    private val _showPermissionDialog = MutableStateFlow(false)
    val showPermissionDialog: StateFlow<Boolean> = _showPermissionDialog.asStateFlow()

    private val _reportStart = MutableStateFlow(BalanceAnalytics.dateKeyDaysAgo(6))
    private val _reportEnd = MutableStateFlow(BalanceAnalytics.todayKey())

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _focusState = MutableStateFlow(FocusTimerState())
    val focusState: StateFlow<FocusTimerState> = _focusState.asStateFlow()

    private var timerJob: Job? = null
    private var timerEndMillis: Long = 0L

    private data class UsageDataBundle(
        val profile: UserProfile?,
        val daily: List<DailyRecord>,
        val usage: List<AppUsageRecord>,
        val overrides: List<AppCategoryOverride>
    )

    private data class WellnessDataBundle(
        val feedback: List<FeedbackItem>,
        val reports: List<WeeklyReportSnapshot>,
        val habits: List<HabitLog>,
        val assessments: List<AssessmentRecord>
    )

    private data class LocalControlState(
        val hasPermission: Boolean,
        val isSyncing: Boolean,
        val lastSynced: String?,
        val startDate: String,
        val endDate: String
    )

    private val usageBundle = combine(
        repository.observeProfile(currentUserId),
        repository.observeDailyRecords(currentUserId),
        repository.observeAppUsage(currentUserId),
        repository.observeCategoryOverrides(currentUserId)
    ) { profile, daily, usage, overrides ->
        UsageDataBundle(profile, daily, usage, overrides)
    }

    private val wellnessBundle = combine(
        repository.observeFeedbackItems(currentUserId),
        repository.observeWeeklyReports(currentUserId),
        repository.observeHabits(currentUserId),
        repository.observeAssessments(currentUserId)
    ) { feedback, reports, habits, assessments ->
        WellnessDataBundle(feedback, reports, habits, assessments)
    }

    private val controlsBundle = combine(
        _hasUsagePermission,
        _isSyncing,
        _lastSyncedLabel,
        _reportStart,
        _reportEnd
    ) { perm, syncing, last, start, end ->
        LocalControlState(perm, syncing, last, start, end)
    }

    val uiState: StateFlow<CloudState<DependencyUiState>> = combine(
        usageBundle,
        wellnessBundle,
        controlsBundle
    ) { u, w, c ->
        val profile = u.profile ?: UserProfile(userId = currentUserId)
        val todayKey = BalanceAnalytics.todayKey()
        val yesterdayKey = BalanceAnalytics.dateKeyDaysAgo(1)
        val overrideMap = u.overrides.associate { it.packageName to it.resolvedCategory() }

        val normalizedUsage = u.usage.map { rec ->
            val override = overrideMap[rec.packageName]
            if (override != null && override.name != rec.category) rec.copy(category = override.name) else rec
        }

        val todayApps = normalizedUsage
            .filter { it.dateKey == todayKey }
            .sortedByDescending { it.minutes }
        val todayTotal = todayApps.sumOf { it.minutes.toInt() }
        val yesterdayTotal = normalizedUsage
            .filter { it.dateKey == yesterdayKey }
            .sumOf { it.minutes.toInt() }

        val todayBreakdown = DependencyAnalyzer.breakdownByCategory(todayApps)
        val productiveMin = todayBreakdown.filter { it.category.isProductiveGroup }.sumOf { it.minutes }
        val leisureMin = todayBreakdown.filter {
            it.category == AppCategory.SOCIAL_MEDIA ||
                it.category == AppCategory.ENTERTAINMENT ||
                it.category == AppCategory.GAMING
        }.sumOf { it.minutes }

        val todayHabits = w.habits.firstOrNull { it.dateKey == todayKey }
            ?.completedIndices?.map { it.toInt() }?.toSet() ?: emptySet()
        val latestQuiz = w.assessments.firstOrNull()
        val todayDaily = u.daily.firstOrNull { it.dateKey == todayKey }

        val patterns = DependencyAnalyzer.analyzePatterns(
            todayApps = todayApps,
            yesterdayMinutes = yesterdayTotal,
            longSessionsCount = todayDaily?.longSessions?.toInt() ?: 0,
            rapidReopensCount = todayDaily?.rapidReopens?.toInt() ?: 0,
            focusWindowMinutes = todayDaily?.focusWindowMinutes?.toInt() ?: 0,
            lateNightMinutes = todayDaily?.lateNightMinutes?.toInt() ?: 0
        )

        val rangeReport = DependencyAnalyzer.buildRangeReport(
            allUsage = normalizedUsage,
            startDate = c.startDate,
            endDate = c.endDate,
            goalHours = profile.dailyGoalHours.toInt(),
            todayHabitsCount = todayHabits.size,
            assessmentScore = latestQuiz?.score?.toInt()
        )

        val wellnessScore = DependencyAnalyzer.calculateWellnessScore(
            totalMinutes = todayTotal,
            goalHours = profile.dailyGoalHours.toInt(),
            breakdown = todayBreakdown,
            longSessions = patterns.longSessionsCount,
            lateNightMinutes = patterns.lateNightMinutes,
            todayHabitsCount = todayHabits.size,
            assessmentScore = latestQuiz?.score?.toInt()
        )

        val suggestions = DependencyAnalyzer.generateSmartFeedback(
            todayApps = todayApps,
            todayBreakdown = todayBreakdown,
            patterns = patterns,
            goalHours = profile.dailyGoalHours.toInt(),
            dailyRecords = u.daily,
            report = rangeReport
        )

        CloudState.Success(
            DependencyUiState(
                profile = profile,
                hasUsagePermission = c.hasPermission,
                isSyncingUsage = c.isSyncing,
                lastSyncedLabel = c.lastSynced,
                dailyRecords = u.daily,
                allUsage = normalizedUsage,
                todayApps = todayApps,
                todayTotalMinutes = todayTotal,
                yesterdayTotalMinutes = yesterdayTotal,
                todayCategoryBreakdown = todayBreakdown,
                productiveMinutes = productiveMin,
                leisureMinutes = leisureMin,
                wellnessScore = wellnessScore,
                patterns = patterns,
                suggestions = suggestions,
                categoryOverrides = overrideMap,
                savedFeedback = w.feedback,
                savedReports = w.reports,
                todayCompletedHabits = todayHabits,
                latestAssessment = latestQuiz,
                reportStartDate = c.startDate,
                reportEndDate = c.endDate,
                rangeReport = rangeReport,
                themeMode = profile.resolvedTheme()
            )
        ) as CloudState<DependencyUiState>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing user wellness data", root)
            emit(CloudState.Error(root.message ?: "Unable to load your data from Firestore."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = CloudState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(currentUserId)
        }
    }

    fun navigateTo(destination: AppDestination) {
        _activeDestination.value = destination
    }

    fun openAnalysis(tab: AnalysisSubTab) {
        _analysisSubTab.value = tab
        _activeDestination.value = AppDestination.ANALYSIS
    }

    fun setAnalysisSubTab(tab: AnalysisSubTab) {
        _analysisSubTab.value = tab
    }

    fun setPermissionDialogVisible(visible: Boolean) {
        _showPermissionDialog.value = visible
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun setDateRange(startDate: String, endDate: String) {
        _reportStart.value = if (startDate <= endDate) startDate else endDate
        _reportEnd.value = if (endDate >= startDate) endDate else startDate
    }

    fun refreshUsageAccessAndSync(context: Context, forceToast: Boolean = false) {
        val granted = UsageStatsCollector.hasUsageAccess(context)
        _hasUsagePermission.value = granted
        if (!granted) {
            if (forceToast) {
                _snackbarMessage.value = "Usage Access permission is not granted yet."
            }
            return
        }
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val currentData = (uiState.value as? CloudState.Success)?.data
                val overrides = currentData?.categoryOverrides ?: emptyMap()
                val profile = currentData?.profile ?: UserProfile(userId = currentUserId)
                val todayHabits = currentData?.todayCompletedHabits?.size ?: 0
                val quizScore = currentData?.latestAssessment?.score?.toInt()

                val collectedDays = withContext(Dispatchers.IO) {
                    (0..6).mapNotNull { daysAgo ->
                        UsageStatsCollector.collectForDay(
                            context = context,
                            daysAgo = daysAgo,
                            categoryOverrides = overrides,
                            focusStartHour = profile.focusStartHour.toInt(),
                            focusEndHour = profile.focusEndHour.toInt(),
                            bedtimeHour = profile.bedtimeHour.toInt()
                        )
                    }
                }

                collectedDays.forEach { day ->
                    day.apps.take(25).forEach { app ->
                        repository.upsertAppUsage(currentUserId, app)
                    }
                    val breakdown = DependencyAnalyzer.breakdownByCategory(day.apps)
                    val total = day.apps.sumOf { it.minutes.toInt() }
                    val score = DependencyAnalyzer.calculateWellnessScore(
                        totalMinutes = total,
                        goalHours = profile.dailyGoalHours.toInt(),
                        breakdown = breakdown,
                        longSessions = day.longSessionsCount,
                        lateNightMinutes = day.lateNightMinutes,
                        todayHabitsCount = todayHabits,
                        assessmentScore = quizScore
                    )
                    repository.upsertDailyRecord(
                        currentUserId,
                        DailyRecord(
                            dateKey = day.dateKey,
                            totalMinutes = total.toLong(),
                            appCount = day.apps.size.toLong(),
                            educationalMinutes = breakdown.first { it.category == AppCategory.EDUCATIONAL }.minutes.toLong(),
                            productivityMinutes = breakdown.first { it.category == AppCategory.PRODUCTIVITY }.minutes.toLong(),
                            socialMediaMinutes = breakdown.first { it.category == AppCategory.SOCIAL_MEDIA }.minutes.toLong(),
                            entertainmentMinutes = breakdown.first { it.category == AppCategory.ENTERTAINMENT }.minutes.toLong(),
                            gamingMinutes = breakdown.first { it.category == AppCategory.GAMING }.minutes.toLong(),
                            otherMinutes = breakdown.first { it.category == AppCategory.OTHER }.minutes.toLong(),
                            wellnessScore = score.toLong(),
                            longSessions = day.longSessionsCount.toLong(),
                            rapidReopens = day.rapidReopensCount.toLong(),
                            focusWindowMinutes = day.focusWindowMinutes.toLong(),
                            lateNightMinutes = day.lateNightMinutes.toLong()
                        )
                    )
                }

                _lastSyncedLabel.value = "Synced just now"
                if (forceToast) _snackbarMessage.value = "Usage stats refreshed from Android."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = "Could not sync usage stats: ${e.localizedMessage ?: "error"}"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun addManualUsage(appName: String, minutes: Int, category: AppCategory, dateKey: String) {
        viewModelScope.launch {
            val cleanName = appName.trim().take(80)
            val pkg = "manual.${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "app" }}"
            val result = repository.upsertAppUsage(
                currentUserId,
                AppUsageRecord(
                    packageName = pkg,
                    appName = cleanName,
                    dateKey = dateKey,
                    minutes = minutes.coerceIn(1, 1440).toLong(),
                    launchCount = 1L,
                    longestSessionMinutes = minutes.coerceIn(1, 1440).toLong(),
                    category = category.name,
                    manual = true
                )
            )
            _snackbarMessage.value = if (result.isSuccess) "Entry saved to your account." else "Could not save entry."
        }
    }

    fun deleteUsageEntry(entryId: String) {
        viewModelScope.launch {
            val result = repository.deleteAppUsage(currentUserId, entryId)
            if (result.isFailure) _snackbarMessage.value = "Could not delete entry."
        }
    }

    fun updateAppCategory(packageName: String, appName: String, newCategory: AppCategory) {
        viewModelScope.launch {
            val result = repository.setAppCategoryOverride(currentUserId, packageName, appName, newCategory)
            _snackbarMessage.value = if (result.isSuccess) {
                "$appName moved to ${newCategory.label}."
            } else {
                "Could not update category."
            }
        }
    }

    fun saveFeedbackNote(title: String, body: String, type: FeedbackType = FeedbackType.USER_NOTE) {
        viewModelScope.launch {
            val result = repository.addFeedbackItem(currentUserId, title, body, type, BalanceAnalytics.todayKey())
            _snackbarMessage.value = if (result.isSuccess) "Saved to cloud history." else "Could not save note."
        }
    }

    fun saveCurrentReportSnapshot(report: RangeReport) {
        viewModelScope.launch {
            val topApp = report.topApps.firstOrNull()?.appName ?: "None"
            val topCat = report.categoryBreakdown.maxByOrNull { it.minutes }?.category?.label ?: "Other"
            val result = repository.saveReportSnapshot(
                uid = currentUserId,
                startDate = report.startDate,
                endDate = report.endDate,
                totalMinutes = report.totalMinutes,
                dailyAverageMinutes = report.dailyAverageMinutes,
                topAppName = topApp,
                topCategory = topCat,
                wellnessScore = report.wellnessScore,
                trendPercent = report.trendPercent ?: 0
            )
            _snackbarMessage.value = if (result.isSuccess) "Report snapshot saved." else "Could not save report."
        }
    }

    fun toggleHabit(index: Int, completed: Boolean) {
        val current = (uiState.value as? CloudState.Success)?.data?.todayCompletedHabits ?: emptySet()
        val updated = if (completed) current + index else current - index
        viewModelScope.launch {
            repository.saveHabitLog(currentUserId, BalanceAnalytics.todayKey(), updated)
        }
    }

    fun saveAssessment(score: Int) {
        val scored = BalanceAnalytics.scoreAssessment(score, BalanceAnalytics.todayKey())
        viewModelScope.launch {
            val result = repository.saveAssessment(currentUserId, score, scored.level, scored.date)
            _snackbarMessage.value = if (result.isSuccess) "Assessment result saved." else "Could not save assessment."
        }
    }

    fun updatePreferences(
        context: Context,
        dailyGoalHours: Int? = null,
        focusStartHour: Int? = null,
        focusEndHour: Int? = null,
        bedtimeHour: Int? = null,
        themeMode: ThemeMode? = null,
        notifyFocus: Boolean? = null,
        notifyBreaks: Boolean? = null,
        notifyGoals: Boolean? = null,
        notifyBedtime: Boolean? = null
    ) {
        val cur = (uiState.value as? CloudState.Success)?.data?.profile ?: UserProfile(userId = currentUserId)
        val goal = dailyGoalHours ?: cur.dailyGoalHours.toInt()
        val start = focusStartHour ?: cur.focusStartHour.toInt()
        val end = focusEndHour ?: cur.focusEndHour.toInt()
        val bed = bedtimeHour ?: cur.bedtimeHour.toInt()
        val theme = themeMode ?: cur.resolvedTheme()
        val nf = notifyFocus ?: cur.notifyFocus
        val nb = notifyBreaks ?: cur.notifyBreaks
        val ng = notifyGoals ?: cur.notifyGoals
        val nbed = notifyBedtime ?: cur.notifyBedtime

        ReminderScheduler.syncReminders(context, nf, nb, ng, nbed, start, bed)

        viewModelScope.launch {
            repository.updatePreferences(
                uid = currentUserId,
                dailyGoalHours = goal,
                focusStartHour = start,
                focusEndHour = end,
                bedtimeHour = bed,
                themeMode = theme,
                notifyFocus = nf,
                notifyBreaks = nb,
                notifyGoals = ng,
                notifyBedtime = nbed
            )
        }
    }

    fun deleteAllCloudData(context: Context) {
        viewModelScope.launch {
            ReminderScheduler.syncReminders(context, false, false, false, false, 9, 22)
            val result = repository.deleteAllUserData(currentUserId)
            _snackbarMessage.value = if (result.isSuccess) {
                "All stored user data has been deleted."
            } else {
                "Could not delete all records. Please retry."
            }
        }
    }

    // Pomodoro Focus Timer
    fun selectFocusDuration(minutes: Int) {
        stopTimer()
        _focusState.value = FocusTimerState(
            selectedMinutes = minutes,
            remainingSeconds = minutes * 60,
            isRunning = false,
            message = "Ready when you are."
        )
    }

    fun startFocusTimer() {
        val current = _focusState.value
        if (current.isRunning || current.remainingSeconds <= 0) return
        timerEndMillis = System.currentTimeMillis() + current.remainingSeconds * 1000L
        val cheer = BalanceAnalytics.FOCUS_CHEERS.random()
        _focusState.value = current.copy(isRunning = true, message = cheer)
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val leftSec = max(0, kotlin.math.round((timerEndMillis - System.currentTimeMillis()) / 1000.0).toInt())
                if (leftSec <= 0) {
                    _focusState.value = _focusState.value.copy(
                        remainingSeconds = 0,
                        isRunning = false,
                        message = "Session complete. Take a short break!"
                    )
                    break
                }
                _focusState.value = _focusState.value.copy(remainingSeconds = leftSec)
                delay(250L)
            }
        }
    }

    fun pauseFocusTimer() {
        if (!_focusState.value.isRunning) return
        stopTimer()
        _focusState.value = _focusState.value.copy(isRunning = false, message = "Paused. Press Start to continue.")
    }

    fun resetFocusTimer() {
        stopTimer()
        val mins = _focusState.value.selectedMinutes
        _focusState.value = FocusTimerState(mins, mins * 60, false, "Ready when you are.")
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    override fun onCleared() {
        super.onCleared()
        stopTimer()
    }

    class Factory(
        private val repository: FirestoreRepository,
        private val currentUserId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DependencyViewModel(repository, currentUserId) as T
        }
    }

    private companion object {
        const val TAG = "DependencyVM"
    }
}
