package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.blocking.AppLimitRule
import com.example.blocking.BlockingStore
import com.example.blocking.ContentRuleId
import com.example.blocking.FocusModeType
import com.example.data.local.LocalUsageCache
import com.example.data.local.LocalUsageStore
import com.example.data.model.AppCategory
import com.example.data.model.AppCategoryOverride
import com.example.data.model.AppUsageRecord
import com.example.data.model.AppUsageSession
import com.example.data.model.AssessmentRecord
import com.example.data.model.CategoryBreakdownItem
import com.example.data.model.CloudState
import com.example.data.model.DailyRecord
import com.example.data.model.DailyTrackingMeta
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
import com.example.focus.FocusCompleteReceiver
import com.example.focus.FocusLockManager
import com.example.notifications.ReminderScheduler
import com.example.ui.screens.SmartAlertsTab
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
    DASHBOARD, APPS, ANALYSIS, BLOCK, FOCUS, SMART_ALERTS, REPORTS, SETTINGS
}

data class FocusTimerState(
    val selectedMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isLocked: Boolean = false,
    val isCompleted: Boolean = false,
    val autoLockEnabled: Boolean = true,
    val isDeviceAdminEnabled: Boolean = false,
    val isDeviceSecure: Boolean = false,
    val lockedEndMillis: Long = 0L,
    val message: String = "Put your phone in another room, then press Start."
) {
    val progress: Float
        get() {
            val total = selectedMinutes * 60
            return if (total > 0) (total - remainingSeconds).toFloat() / total.toFloat() else 0f
        }
}

enum class AnalysisSubTab(val label: String) {
    OVERVIEW("Overview"),
    PATTERNS("Patterns"),
    FEEDBACK("Feedback"),
    AI_COACH("AI Coach"),
    HABITS("Habits"),
    FOCUS("Focus"),
    QUIZ("Quiz")
}

data class DependencyUiState(
    val profile: UserProfile = UserProfile(),
    val hasUsagePermission: Boolean = false,
    val isSyncingUsage: Boolean = false,
    val cloudSyncEnabled: Boolean = true,
    val lastSyncedLabel: String? = null,
    val lastSyncedAtMillis: Long = 0L,
    val dailyRecords: List<DailyRecord> = emptyList(),
    val allUsage: List<AppUsageRecord> = emptyList(),
    val todayApps: List<AppUsageRecord> = emptyList(),
    val mostUsedAppToday: AppUsageRecord? = null,
    val todaySessions: List<AppUsageSession> = emptyList(),
    val todayMeta: DailyTrackingMeta = DailyTrackingMeta(BalanceAnalytics.todayKey()),
    val allDailyMeta: Map<String, DailyTrackingMeta> = emptyMap(),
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
    private val localStore: LocalUsageStore,
    val currentUserId: String
) : ViewModel() {

    private val _activeDestination = MutableStateFlow(AppDestination.DASHBOARD)
    val activeDestination: StateFlow<AppDestination> = _activeDestination.asStateFlow()

    private val _analysisSubTab = MutableStateFlow(AnalysisSubTab.OVERVIEW)
    val analysisSubTab: StateFlow<AnalysisSubTab> = _analysisSubTab.asStateFlow()

    private val _smartAlertsTab = MutableStateFlow(SmartAlertsTab.OVERVIEW)
    val smartAlertsTab: StateFlow<SmartAlertsTab> = _smartAlertsTab.asStateFlow()

    private val _hasUsagePermission = MutableStateFlow(false)
    private val _isSyncing = MutableStateFlow(false)
    private val _cloudSyncEnabled = MutableStateFlow(localStore.isCloudSyncEnabled(currentUserId))
    private val _lastSyncedLabel = MutableStateFlow<String?>(null)
    private val _localCache = MutableStateFlow(LocalUsageCache())
    private val _showPermissionDialog = MutableStateFlow(false)
    val showPermissionDialog: StateFlow<Boolean> = _showPermissionDialog.asStateFlow()

    private val _reportStart = MutableStateFlow(BalanceAnalytics.dateKeyDaysAgo(6))
    private val _reportEnd = MutableStateFlow(BalanceAnalytics.todayKey())

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _focusState = MutableStateFlow(FocusTimerState())
    val focusState: StateFlow<FocusTimerState> = _focusState.asStateFlow()

    private val _selectedFocusMode = MutableStateFlow(FocusModeType.STUDY)
    val selectedFocusMode: StateFlow<FocusModeType> = _selectedFocusMode.asStateFlow()

    private var timerJob: Job? = null
    private var timerEndMillis: Long = 0L
    private var sessionStartMillis: Long = 0L
    private var lastAutoSyncMillis: Long = 0L
    private var lastPermissionGranted: Boolean? = null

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
        val endDate: String,
        val cloudSyncEnabled: Boolean,
        val cache: LocalUsageCache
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

    private val syncMetaBundle = combine(
        _cloudSyncEnabled,
        _localCache
    ) { syncEnabled, cache ->
        syncEnabled to cache
    }

    private val controlsBundle = combine(
        _hasUsagePermission,
        _isSyncing,
        _lastSyncedLabel,
        combine(_reportStart, _reportEnd) { s, e -> s to e },
        syncMetaBundle
    ) { perm, syncing, last, dates, syncMeta ->
        LocalControlState(
            hasPermission = perm,
            isSyncing = syncing,
            lastSynced = last,
            startDate = dates.first,
            endDate = dates.second,
            cloudSyncEnabled = syncMeta.first,
            cache = syncMeta.second
        )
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

        // Merge Firestore records with local on-device cache (deduplicated by dateKey|packageName).
        val mergedUsageMap = LinkedHashMap<String, AppUsageRecord>()
        u.usage.forEach { rec -> mergedUsageMap["${rec.dateKey}|${rec.packageName}"] = rec }
        c.cache.appUsage.forEach { rec ->
            val key = "${rec.dateKey}|${rec.packageName}"
            val existing = mergedUsageMap[key]
            // Prefer local cache for freshly tracked auto entries or when cloud sync is disabled.
            if (existing == null || !c.cloudSyncEnabled || (!existing.manual && !rec.manual)) {
                mergedUsageMap[key] = rec
            }
        }

        val normalizedUsage = mergedUsageMap.values.map { rec ->
            val override = overrideMap[rec.packageName]
            if (override != null && override.name != rec.category) rec.copy(category = override.name) else rec
        }

        val mergedDailyMap = LinkedHashMap<String, DailyRecord>()
        u.daily.forEach { d -> mergedDailyMap[d.dateKey] = d }
        c.cache.dailyRecords.forEach { d ->
            if (!mergedDailyMap.containsKey(d.dateKey) || !c.cloudSyncEnabled || d.dateKey == todayKey) {
                mergedDailyMap[d.dateKey] = d
            }
        }
        val mergedDaily = mergedDailyMap.values.sortedByDescending { it.dateKey }

        val todayApps = normalizedUsage
            .filter { it.dateKey == todayKey }
            .sortedByDescending { it.minutes }
        val mostUsedAppToday = todayApps.firstOrNull()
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
        val todayDaily = mergedDaily.firstOrNull { it.dateKey == todayKey }
        val todaySessions = c.cache.sessions
            .filter { it.dateKey == todayKey }
            .sortedByDescending { it.startMillis }
        val todayMeta = c.cache.dailyMeta[todayKey] ?: DailyTrackingMeta(
            dateKey = todayKey,
            totalLaunches = todayApps.sumOf { it.launchCount.toInt() },
            longestSessionMinutes = todayApps.maxOfOrNull { it.longestSessionMinutes.toInt() } ?: 0,
            longestSessionAppName = todayApps.maxByOrNull { it.longestSessionMinutes }?.appName
        )

        val patterns = DependencyAnalyzer.analyzePatterns(
            todayApps = todayApps,
            yesterdayMinutes = yesterdayTotal,
            longSessionsCount = todayDaily?.longSessions?.toInt() ?: 0,
            rapidReopensCount = todayDaily?.rapidReopens?.toInt() ?: 0,
            focusWindowMinutes = todayDaily?.focusWindowMinutes?.toInt() ?: 0,
            lateNightMinutes = todayDaily?.lateNightMinutes?.toInt() ?: 0,
            goalHours = profile.dailyGoalHours.toInt(),
            longestSessionAppName = todayMeta.longestSessionAppName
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
            dailyRecords = mergedDaily,
            report = rangeReport
        )

        val lastSyncMillis = c.cache.lastSyncedAtMillis
        val resolvedLastSyncLabel = c.lastSynced ?: formatSyncLabel(lastSyncMillis, c.cloudSyncEnabled)

        CloudState.Success(
            DependencyUiState(
                profile = profile,
                hasUsagePermission = c.hasPermission,
                isSyncingUsage = c.isSyncing,
                cloudSyncEnabled = c.cloudSyncEnabled,
                lastSyncedLabel = resolvedLastSyncLabel,
                lastSyncedAtMillis = lastSyncMillis,
                dailyRecords = mergedDaily,
                allUsage = normalizedUsage,
                todayApps = todayApps,
                mostUsedAppToday = mostUsedAppToday,
                todaySessions = todaySessions,
                todayMeta = todayMeta,
                allDailyMeta = c.cache.dailyMeta,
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
            val loaded = localStore.loadCache(currentUserId)
            _localCache.value = loaded
            if (loaded.lastSyncedAtMillis > 0L) {
                _lastSyncedLabel.value = formatSyncLabel(loaded.lastSyncedAtMillis, _cloudSyncEnabled.value)
            }
        }
        viewModelScope.launch {
            if (_cloudSyncEnabled.value) {
                repository.ensureProfileExists(currentUserId)
            }
        }
    }

    fun navigateTo(destination: AppDestination) {
        _activeDestination.value = destination
    }

    fun openAnalysis(tab: AnalysisSubTab) {
        if (tab == AnalysisSubTab.FOCUS) {
            _activeDestination.value = AppDestination.FOCUS
            return
        }
        _analysisSubTab.value = tab
        _activeDestination.value = AppDestination.ANALYSIS
    }

    fun setAnalysisSubTab(tab: AnalysisSubTab) {
        _analysisSubTab.value = tab
    }

    fun openSmartAlerts(tab: SmartAlertsTab = SmartAlertsTab.OVERVIEW) {
        _smartAlertsTab.value = tab
        _activeDestination.value = AppDestination.SMART_ALERTS
    }

    fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    fun selectFocusMode(mode: FocusModeType) {
        _selectedFocusMode.value = mode
        if (!_focusState.value.isRunning) {
            selectFocusDuration(mode.defaultMinutes)
        }
    }

    fun toggleContentRule(context: Context, rule: ContentRuleId, enabled: Boolean) {
        BlockingStore.toggleRule(context, rule, enabled)
    }

    fun upsertAppLimit(context: Context, rule: AppLimitRule) {
        BlockingStore.upsertAppLimit(context, rule)
        _snackbarMessage.value = "Updated limit for ${rule.appName}."
    }

    fun updateBlockingSchedule(context: Context, enabled: Boolean, startHour: Int, endHour: Int) {
        val current = BlockingStore.getConfig(context)
        BlockingStore.saveConfig(
            context,
            current.copy(
                scheduleEnabled = enabled,
                scheduleStartHour = startHour.coerceIn(0, 23),
                scheduleEndHour = endHour.coerceIn(0, 23)
            )
        )
    }

    fun pauseRestrictions(context: Context, minutes: Int) {
        BlockingStore.setTemporaryOverride(context, minutes)
        _snackbarMessage.value = if (minutes > 0) {
            "Restrictions paused for $minutes minutes."
        } else {
            "Restrictions resumed."
        }
    }

    fun syncTodayUsageToBlocker(context: Context) {
        val data = (uiState.value as? CloudState.Success)?.data ?: return
        val map = data.todayApps.associate { it.packageName to it.minutes.toInt() }
        BlockingStore.updateTodayUsageCache(context, map)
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

    fun setCloudSyncEnabled(enabled: Boolean) {
        localStore.setCloudSyncEnabled(currentUserId, enabled)
        _cloudSyncEnabled.value = enabled
        val ts = _localCache.value.lastSyncedAtMillis
        _lastSyncedLabel.value = formatSyncLabel(ts, enabled)
        _snackbarMessage.value = if (enabled) {
            "Cloud sync enabled. Usage summaries will sync to your private account."
        } else {
            "Cloud sync paused. Usage tracking stays on this device only."
        }
    }

    fun refreshUsageAccessAndSync(
        context: Context,
        forceToast: Boolean = false,
        forceSync: Boolean = false
    ) {
        val granted = UsageStatsCollector.hasUsageAccess(context)
        val justGranted = lastPermissionGranted == false && granted
        lastPermissionGranted = granted
        _hasUsagePermission.value = granted

        if (!granted) {
            if (forceToast || forceSync) {
                _snackbarMessage.value = "Usage Access is disabled. Enable it in Settings to track screen time automatically."
            }
            return
        }

        if (justGranted) {
            _snackbarMessage.value = "Usage Access enabled — syncing your usage stats..."
        }

        val now = System.currentTimeMillis()
        if (!forceSync && !forceToast && !justGranted && (now - lastAutoSyncMillis) < AUTO_SYNC_THROTTLE_MS) {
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
                val existingUsageByKey = (currentData?.allUsage ?: emptyList())
                    .associateBy { "${it.dateKey}|${it.packageName}" }
                val existingDailyByKey = (currentData?.dailyRecords ?: emptyList())
                    .associateBy { it.dateKey }
                val syncToCloud = _cloudSyncEnabled.value

                val collectedDays = withContext(Dispatchers.IO) {
                    (0..6).mapNotNull { daysAgo ->
                        UsageStatsCollector.collectForDay(
                            context = context,
                            daysAgo = daysAgo,
                            categoryOverrides = overrides,
                            focusStartHour = profile.focusStartHour.toInt(),
                            focusEndHour = profile.focusEndHour.toInt(),
                            bedtimeHour = profile.bedtimeHour.toInt(),
                            nowMillis = now
                        )
                    }
                }

                val updatedUsageMap = LinkedHashMap<String, AppUsageRecord>()
                _localCache.value.appUsage.forEach { rec ->
                    updatedUsageMap["${rec.dateKey}|${rec.packageName}"] = rec
                }
                val updatedDailyMap = LinkedHashMap<String, DailyRecord>()
                _localCache.value.dailyRecords.forEach { d ->
                    updatedDailyMap[d.dateKey] = d
                }
                val updatedMetaMap = LinkedHashMap<String, DailyTrackingMeta>(_localCache.value.dailyMeta)
                val collectedDateKeys = collectedDays.map { it.dateKey }.toSet()
                val retainedSessions = _localCache.value.sessions
                    .filterNot { it.dateKey in collectedDateKeys }
                    .toMutableList()

                var cloudWrites = 0

                collectedDays.forEach { day ->
                    val topApps = day.apps.take(25)
                    topApps.forEach { app ->
                        val key = "${app.dateKey}|${app.packageName}"
                        val existing = existingUsageByKey[key]
                        if (existing == null || !existing.manual) {
                            updatedUsageMap[key] = app
                        }
                        if (syncToCloud && shouldWriteAppUsage(existing, app)) {
                            repository.upsertAppUsage(currentUserId, app)
                            cloudWrites++
                        }
                    }

                    retainedSessions.addAll(day.sessions)
                    updatedMetaMap[day.dateKey] = day.meta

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
                    val dailyRecord = DailyRecord(
                        id = day.dateKey,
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
                    updatedDailyMap[day.dateKey] = dailyRecord
                    if (syncToCloud && shouldWriteDailyRecord(existingDailyByKey[day.dateKey], dailyRecord)) {
                        repository.upsertDailyRecord(currentUserId, dailyRecord)
                        cloudWrites++
                    }
                }

                val syncedAt = System.currentTimeMillis()
                lastAutoSyncMillis = syncedAt
                val newCache = LocalUsageCache(
                    dailyRecords = updatedDailyMap.values.sortedByDescending { it.dateKey }.take(90),
                    appUsage = updatedUsageMap.values
                        .sortedWith(compareByDescending<AppUsageRecord> { it.dateKey }.thenByDescending { it.minutes })
                        .take(600),
                    sessions = retainedSessions.sortedByDescending { it.startMillis }.take(400),
                    dailyMeta = updatedMetaMap,
                    lastSyncedAtMillis = syncedAt
                )
                localStore.saveCache(currentUserId, newCache)
                _localCache.value = newCache
                _lastSyncedLabel.value = formatSyncLabel(syncedAt, syncToCloud)

                if (forceToast || forceSync) {
                    _snackbarMessage.value = when {
                        !syncToCloud -> "Usage stats updated locally (cloud sync paused)."
                        cloudWrites == 0 -> "Usage stats are already up to date."
                        else -> "Usage stats refreshed and synced."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = "Could not sync usage stats: ${e.localizedMessage ?: "error"}"
            } finally {
                _isSyncing.value = false
            }
        }
    }

    private fun shouldWriteAppUsage(existing: AppUsageRecord?, incoming: AppUsageRecord): Boolean {
        if (existing == null) return true
        if (existing.manual) return false
        return existing.minutes != incoming.minutes ||
            existing.launchCount != incoming.launchCount ||
            existing.longestSessionMinutes != incoming.longestSessionMinutes ||
            existing.category != incoming.category ||
            existing.appName != incoming.appName
    }

    private fun shouldWriteDailyRecord(existing: DailyRecord?, incoming: DailyRecord): Boolean {
        if (existing == null) return true
        return existing.totalMinutes != incoming.totalMinutes ||
            existing.appCount != incoming.appCount ||
            existing.educationalMinutes != incoming.educationalMinutes ||
            existing.productivityMinutes != incoming.productivityMinutes ||
            existing.socialMediaMinutes != incoming.socialMediaMinutes ||
            existing.entertainmentMinutes != incoming.entertainmentMinutes ||
            existing.gamingMinutes != incoming.gamingMinutes ||
            existing.otherMinutes != incoming.otherMinutes ||
            existing.wellnessScore != incoming.wellnessScore ||
            existing.longSessions != incoming.longSessions ||
            existing.rapidReopens != incoming.rapidReopens ||
            existing.focusWindowMinutes != incoming.focusWindowMinutes ||
            existing.lateNightMinutes != incoming.lateNightMinutes
    }

    private fun formatSyncLabel(millis: Long, syncEnabled: Boolean): String? {
        if (millis <= 0L) return if (syncEnabled) null else "Local-only mode"
        val time = UsageStatsCollector.formatTimeOfDay(millis)
        return if (syncEnabled) "Synced $time" else "Saved locally $time"
    }

    fun addManualUsage(appName: String, minutes: Int, category: AppCategory, dateKey: String) {
        viewModelScope.launch {
            val cleanName = appName.trim().take(80)
            val pkg = "manual.${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "app" }}"
            val entry = AppUsageRecord(
                id = "${dateKey}_$pkg",
                packageName = pkg,
                appName = cleanName,
                dateKey = dateKey,
                minutes = minutes.coerceIn(1, 1440).toLong(),
                launchCount = 1L,
                longestSessionMinutes = minutes.coerceIn(1, 1440).toLong(),
                category = category.name,
                manual = true
            )
            // Always update local cache immediately.
            val cur = _localCache.value
            val updatedApps = cur.appUsage
                .filterNot { it.dateKey == entry.dateKey && it.packageName == entry.packageName }
                .plus(entry)
            val newCache = cur.copy(appUsage = updatedApps)
            localStore.saveCache(currentUserId, newCache)
            _localCache.value = newCache

            if (_cloudSyncEnabled.value) {
                val result = repository.upsertAppUsage(currentUserId, entry)
                _snackbarMessage.value = if (result.isSuccess) "Entry saved to your account." else "Saved locally; cloud sync failed."
            } else {
                _snackbarMessage.value = "Entry saved locally on this device."
            }
        }
    }

    fun deleteUsageEntry(entryId: String) {
        viewModelScope.launch {
            val cur = _localCache.value
            val updatedApps = cur.appUsage.filterNot { it.id == entryId || "${it.dateKey}_${it.packageName}" == entryId }
            val newCache = cur.copy(appUsage = updatedApps)
            localStore.saveCache(currentUserId, newCache)
            _localCache.value = newCache

            if (_cloudSyncEnabled.value) {
                val result = repository.deleteAppUsage(currentUserId, entryId)
                if (result.isFailure) _snackbarMessage.value = "Could not delete entry from cloud."
            }
        }
    }

    fun updateAppCategory(packageName: String, appName: String, newCategory: AppCategory) {
        viewModelScope.launch {
            val cur = _localCache.value
            val updatedApps = cur.appUsage.map { rec ->
                if (rec.packageName == packageName) rec.copy(category = newCategory.name) else rec
            }
            val newCache = cur.copy(appUsage = updatedApps)
            localStore.saveCache(currentUserId, newCache)
            _localCache.value = newCache

            if (_cloudSyncEnabled.value) {
                val result = repository.setAppCategoryOverride(currentUserId, packageName, appName, newCategory)
                _snackbarMessage.value = if (result.isSuccess) {
                    "$appName moved to ${newCategory.label}."
                } else {
                    "Updated locally; could not sync category."
                }
            } else {
                _snackbarMessage.value = "$appName moved to ${newCategory.label} locally."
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

        if (!_cloudSyncEnabled.value) {
            _snackbarMessage.value = "Reminders updated locally. Enable cloud sync to save preferences across devices."
            return
        }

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
            localStore.clearUserCache(currentUserId)
            _localCache.value = LocalUsageCache()
            _lastSyncedLabel.value = formatSyncLabel(0L, _cloudSyncEnabled.value)
            lastAutoSyncMillis = 0L

            val result = repository.deleteAllUserData(currentUserId)
            _snackbarMessage.value = if (result.isSuccess) {
                "All local and cloud user data has been deleted."
            } else {
                "Local cache cleared. Cloud deletion failed — please retry."
            }
        }
    }

    // Pomodoro Focus Timer + optional device screen lock
    fun refreshFocusLockStatus(context: Context) {
        val adminActive = FocusLockManager.isDeviceAdminActive(context)
        val secure = FocusLockManager.isDeviceSecure(context)
        val autoLock = FocusLockManager.isAutoLockEnabled(context)
        val completedWhileLocked = FocusLockManager.consumeCompletedFlag(context)
        val persisted = FocusLockManager.loadActiveSession(context)
        val now = System.currentTimeMillis()

        when {
            persisted != null && persisted.endMillis > now -> {
                val leftSec = max(1, kotlin.math.round((persisted.endMillis - now) / 1000.0).toInt())
                timerEndMillis = persisted.endMillis
                _focusState.value = _focusState.value.copy(
                    selectedMinutes = persisted.selectedMinutes,
                    remainingSeconds = leftSec,
                    isRunning = true,
                    isLocked = persisted.lockActive,
                    isCompleted = false,
                    autoLockEnabled = autoLock,
                    isDeviceAdminEnabled = adminActive,
                    isDeviceSecure = secure,
                    lockedEndMillis = persisted.endMillis,
                    message = "Focus lock active until ${UsageStatsCollector.formatTimeOfDay(persisted.endMillis)}."
                )
                startCountdownLoop(context)
            }

            (persisted != null && persisted.endMillis <= now) || completedWhileLocked -> {
                stopTimer()
                FocusLockManager.clearActiveSession(context)
                val mins = persisted?.selectedMinutes ?: _focusState.value.selectedMinutes
                _focusState.value = _focusState.value.copy(
                    selectedMinutes = mins,
                    remainingSeconds = 0,
                    isRunning = false,
                    isLocked = false,
                    isCompleted = true,
                    autoLockEnabled = autoLock,
                    isDeviceAdminEnabled = adminActive,
                    isDeviceSecure = secure,
                    lockedEndMillis = 0L,
                    message = "Session complete. Welcome back — take a short break!"
                )
            }

            else -> {
                _focusState.value = _focusState.value.copy(
                    autoLockEnabled = autoLock,
                    isDeviceAdminEnabled = adminActive,
                    isDeviceSecure = secure
                )
            }
        }
    }

    fun setAutoLockEnabled(context: Context, enabled: Boolean) {
        FocusLockManager.setAutoLockEnabled(context, enabled)
        _focusState.value = _focusState.value.copy(
            autoLockEnabled = enabled,
            isDeviceAdminEnabled = FocusLockManager.isDeviceAdminActive(context),
            isDeviceSecure = FocusLockManager.isDeviceSecure(context)
        )
        _snackbarMessage.value = if (enabled) {
            "Focus screen lock enabled for new sessions."
        } else {
            "Auto-lock turned off. Focus timer will run without locking."
        }
    }

    fun selectFocusDuration(minutes: Int) {
        stopTimer()
        val cur = _focusState.value
        _focusState.value = FocusTimerState(
            selectedMinutes = minutes,
            remainingSeconds = minutes * 60,
            isRunning = false,
            isLocked = false,
            isCompleted = false,
            autoLockEnabled = cur.autoLockEnabled,
            isDeviceAdminEnabled = cur.isDeviceAdminEnabled,
            isDeviceSecure = cur.isDeviceSecure,
            lockedEndMillis = 0L,
            message = "Ready when you are."
        )
    }

    fun startFocusTimer(context: Context) {
        val current = _focusState.value
        if (current.isRunning || current.remainingSeconds <= 0) return

        val appCtx = context.applicationContext
        val endMillis = System.currentTimeMillis() + current.remainingSeconds * 1000L
        timerEndMillis = endMillis
        val autoLock = FocusLockManager.isAutoLockEnabled(appCtx)
        val adminActive = FocusLockManager.isDeviceAdminActive(appCtx)
        val secure = FocusLockManager.isDeviceSecure(appCtx)
        val cheer = BalanceAnalytics.FOCUS_CHEERS.random()

        // Activate the Focus Mode content restriction shields immediately.
        val mode = _selectedFocusMode.value
        val activeRules = BlockingStore.getConfig(appCtx).enabledRules + mode.defaultContentRules
        BlockingStore.setActiveFocusProtection(
            context = appCtx,
            active = true,
            rules = activeRules,
            modeName = mode.label
        )
        sessionStartMillis = System.currentTimeMillis()

        // Always activate the in-app credential lock when auto-lock is enabled so returning early requires screen lock.
        val shouldLock = autoLock
        FocusLockManager.saveActiveSession(appCtx, endMillis, current.selectedMinutes, shouldLock)
        FocusLockManager.scheduleFocusCompleteAlarm(appCtx, endMillis, current.selectedMinutes)

        _focusState.value = current.copy(
            isRunning = true,
            isLocked = shouldLock,
            isCompleted = false,
            autoLockEnabled = autoLock,
            isDeviceAdminEnabled = adminActive,
            isDeviceSecure = secure,
            lockedEndMillis = endMillis,
            message = cheer
        )
        startCountdownLoop(appCtx)

        if (shouldLock && adminActive) {
            val locked = FocusLockManager.lockScreenNow(appCtx)
            if (!locked) {
                _snackbarMessage.value = "Focus lock started. Enable Device Lock in Android Settings to lock the screen automatically."
            }
        } else if (shouldLock) {
            _snackbarMessage.value = "Focus lock active. Enable Device Lock permission to turn off the screen automatically."
        }
    }

    private fun startCountdownLoop(appCtx: Context) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val leftSec = max(0, kotlin.math.round((timerEndMillis - System.currentTimeMillis()) / 1000.0).toInt())
                if (leftSec <= 0) {
                    val mins = _focusState.value.selectedMinutes
                    FocusLockManager.clearActiveSession(appCtx)
                    FocusLockManager.cancelFocusCompleteAlarm(appCtx)
                    BlockingStore.setActiveFocusProtection(appCtx, active = false)
                    BlockingStore.recordFocusSession(
                        context = appCtx,
                        modeName = _selectedFocusMode.value.label,
                        durationMinutes = mins,
                        completed = true,
                        startMillis = if (sessionStartMillis > 0L) sessionStartMillis else System.currentTimeMillis() - mins * 60_000L
                    )
                    FocusCompleteReceiver.showCompletionNotification(appCtx, mins)
                    _focusState.value = _focusState.value.copy(
                        remainingSeconds = 0,
                        isRunning = false,
                        isLocked = false,
                        isCompleted = true,
                        lockedEndMillis = 0L,
                        message = "Session complete. Take a short break!"
                    )
                    break
                }
                _focusState.value = _focusState.value.copy(remainingSeconds = leftSec)
                delay(250L)
            }
        }
    }

    fun unlockFocusWithConfirmation(context: Context) {
        stopTimer()
        val appCtx = context.applicationContext
        FocusLockManager.cancelFocusCompleteAlarm(appCtx)
        FocusLockManager.clearActiveSession(appCtx)
        BlockingStore.setActiveFocusProtection(appCtx, active = false)
        _focusState.value = _focusState.value.copy(
            isRunning = false,
            isLocked = false,
            lockedEndMillis = 0L,
            message = "Unlocked with screen lock. Press Start to resume anytime."
        )
        _snackbarMessage.value = "Focus session unlocked."
    }

    fun pauseFocusTimer(context: Context) {
        if (!_focusState.value.isRunning) return
        stopTimer()
        val appCtx = context.applicationContext
        FocusLockManager.cancelFocusCompleteAlarm(appCtx)
        FocusLockManager.clearActiveSession(appCtx)
        BlockingStore.setActiveFocusProtection(appCtx, active = false)
        _focusState.value = _focusState.value.copy(
            isRunning = false,
            isLocked = false,
            lockedEndMillis = 0L,
            message = "Paused. Press Start to continue."
        )
    }

    fun resetFocusTimer(context: Context) {
        val wasRunning = _focusState.value.isRunning
        val startedAt = sessionStartMillis
        stopTimer()
        val appCtx = context.applicationContext
        FocusLockManager.cancelFocusCompleteAlarm(appCtx)
        FocusLockManager.clearActiveSession(appCtx)
        BlockingStore.setActiveFocusProtection(appCtx, active = false)
        if (wasRunning && startedAt > 0L) {
            val elapsedMin = ((System.currentTimeMillis() - startedAt) / 60_000L).toInt()
            if (elapsedMin >= 1) {
                BlockingStore.recordFocusSession(
                    context = appCtx,
                    modeName = _selectedFocusMode.value.label,
                    durationMinutes = elapsedMin,
                    completed = false,
                    startMillis = startedAt
                )
            }
        }
        sessionStartMillis = 0L
        val cur = _focusState.value
        val mins = cur.selectedMinutes
        _focusState.value = FocusTimerState(
            selectedMinutes = mins,
            remainingSeconds = mins * 60,
            isRunning = false,
            isLocked = false,
            isCompleted = false,
            autoLockEnabled = cur.autoLockEnabled,
            isDeviceAdminEnabled = cur.isDeviceAdminEnabled,
            isDeviceSecure = cur.isDeviceSecure,
            lockedEndMillis = 0L,
            message = "Ready when you are."
        )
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
        private val localStore: LocalUsageStore,
        private val currentUserId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DependencyViewModel(repository, localStore, currentUserId) as T
        }
    }

    private companion object {
        const val TAG = "DependencyVM"
        const val AUTO_SYNC_THROTTLE_MS = 60_000L
    }
}
