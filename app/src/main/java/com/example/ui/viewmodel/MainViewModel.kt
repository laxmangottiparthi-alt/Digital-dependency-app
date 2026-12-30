package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AnalysisResult
import com.example.data.model.AssessmentResult
import com.example.data.model.FeedbackMessage
import com.example.data.model.PurposeStat
import com.example.data.model.ThemeMode
import com.example.data.model.UsageEntry
import com.example.data.model.UsagePurpose
import com.example.data.model.WeeklyReport
import com.example.data.repository.BalanceRepository
import com.example.domain.BalanceAnalytics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PrimaryDestination {
    HOME, DASHBOARD, TRACKER, ANALYZE, WELLNESS
}

enum class AnalyzeTab(val label: String) {
    INDICATOR("Indicator"),
    REPORTS("Reports"),
    PURPOSE("Purpose"),
    QUIZ("Assessment")
}

enum class WellnessTab(val label: String) {
    HABITS("Habits"),
    FOCUS("Focus"),
    TIPS("Tips"),
    MORE("More")
}

data class FocusTimerState(
    val selectedMinutes: Int = 25,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val message: String = "Put your phone in another room, then press Start."
) {
    val progress: Float
        get() {
            val total = selectedMinutes * 60
            return if (total > 0) (total - remainingSeconds).toFloat() / total.toFloat() else 0f
        }
}

data class DashboardUiState(
    val entries: List<UsageEntry> = emptyList(),
    val todayEntries: List<UsageEntry> = emptyList(),
    val todayTotalMinutes: Int = 0,
    val todayTopCategory: String = "—",
    val todayBreakdown: List<PurposeStat> = BalanceAnalytics.byPurpose(emptyList()),
    val allTimeBreakdown: List<PurposeStat> = BalanceAnalytics.byPurpose(emptyList()),
    val todayAnalysis: AnalysisResult = BalanceAnalytics.analyze(emptyList()),
    val overallAnalysis: AnalysisResult = BalanceAnalytics.analyze(emptyList()),
    val personalizedTips: List<String> = BalanceAnalytics.personalizedTips(emptyList()),
    val weeklyReport: WeeklyReport = BalanceAnalytics.weeklyReport(emptyList(), 4f),
    val todayCompletedHabits: Set<Int> = emptySet(),
    val weekHabitsCount: Int = 0,
    val latestAssessment: AssessmentResult? = null,
    val feedbackMessages: List<FeedbackMessage> = emptyList(),
    val goalHours: Float = 4f,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val wellnessScore: Int = 0,
    val dailyQuote: String = BalanceAnalytics.dailyQuote()
)

class MainViewModel(
    private val repository: BalanceRepository
) : ViewModel() {

    private val _activeDestination = MutableStateFlow(PrimaryDestination.HOME)
    val activeDestination: StateFlow<PrimaryDestination> = _activeDestination.asStateFlow()

    private val _analyzeTab = MutableStateFlow(AnalyzeTab.INDICATOR)
    val analyzeTab: StateFlow<AnalyzeTab> = _analyzeTab.asStateFlow()

    private val _wellnessTab = MutableStateFlow(WellnessTab.HABITS)
    val wellnessTab: StateFlow<WellnessTab> = _wellnessTab.asStateFlow()

    private val _focusState = MutableStateFlow(FocusTimerState())
    val focusState: StateFlow<FocusTimerState> = _focusState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private var timerJob: Job? = null
    private var timerEndMillis: Long = 0L

    private data class CoreSnapshot(
        val entries: List<UsageEntry>,
        val habitsByDate: Map<String, Set<Int>>,
        val assessment: AssessmentResult?,
        val feedback: List<FeedbackMessage>
    )

    val uiState: StateFlow<DashboardUiState> = combine(
        combine(
            repository.entries,
            repository.habitsByDate,
            repository.latestAssessment,
            repository.feedbackMessages
        ) { entries, habits, assessment, feedback ->
            CoreSnapshot(entries, habits, assessment, feedback)
        },
        repository.goalHours,
        repository.themeMode
    ) { core, goalHours, themeMode ->
        val today = BalanceAnalytics.todayKey()
        val todayEntries = core.entries.filter { it.date == today }
        val todayTotal = todayEntries.sumOf { it.minutes }
        val todayBreakdown = BalanceAnalytics.byPurpose(todayEntries)
        val topCategory = if (todayTotal > 0) {
            todayBreakdown.maxByOrNull { it.minutes }?.purpose?.label ?: "—"
        } else {
            "—"
        }
        val weekly = BalanceAnalytics.weeklyReport(core.entries, goalHours)
        val todayHabits = core.habitsByDate[today] ?: emptySet()
        val weekKeys = weekly.days.map { it.dateKey }.toSet()
        val weekHabitsCount = weekKeys.sumOf { key -> core.habitsByDate[key]?.size ?: 0 }

        DashboardUiState(
            entries = core.entries,
            todayEntries = todayEntries,
            todayTotalMinutes = todayTotal,
            todayTopCategory = topCategory,
            todayBreakdown = todayBreakdown,
            allTimeBreakdown = BalanceAnalytics.byPurpose(core.entries),
            todayAnalysis = BalanceAnalytics.analyze(todayEntries),
            overallAnalysis = BalanceAnalytics.analyze(core.entries),
            personalizedTips = BalanceAnalytics.personalizedTips(core.entries),
            weeklyReport = weekly,
            todayCompletedHabits = todayHabits,
            weekHabitsCount = weekHabitsCount,
            latestAssessment = core.assessment,
            feedbackMessages = core.feedback,
            goalHours = goalHours,
            themeMode = themeMode,
            wellnessScore = BalanceAnalytics.wellnessScore(
                todayHabitCount = todayHabits.size,
                weeklyReport = weekly,
                goalHours = goalHours,
                assessment = core.assessment
            ),
            dailyQuote = BalanceAnalytics.dailyQuote()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    fun navigateTo(destination: PrimaryDestination) {
        _activeDestination.value = destination
    }

    fun openAnalyze(tab: AnalyzeTab) {
        _analyzeTab.value = tab
        _activeDestination.value = PrimaryDestination.ANALYZE
    }

    fun openWellness(tab: WellnessTab) {
        _wellnessTab.value = tab
        _activeDestination.value = PrimaryDestination.WELLNESS
    }

    fun setAnalyzeTab(tab: AnalyzeTab) {
        _analyzeTab.value = tab
    }

    fun setWellnessTab(tab: WellnessTab) {
        _wellnessTab.value = tab
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun addUsageEntry(name: String, minutes: Int, purpose: UsagePurpose, date: String) {
        viewModelScope.launch {
            repository.addEntry(name, minutes, purpose, date)
            _snackbarMessage.value = "Activity saved on this device."
        }
    }

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            repository.deleteEntry(id)
        }
    }

    fun clearAllEntries() {
        viewModelScope.launch {
            repository.clearEntries()
            _snackbarMessage.value = "All usage entries cleared."
        }
    }

    fun toggleHabit(habitIndex: Int, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleHabit(BalanceAnalytics.todayKey(), habitIndex, completed)
        }
    }

    fun saveAssessmentScore(score: Int) {
        viewModelScope.launch {
            repository.saveAssessment(score, BalanceAnalytics.todayKey())
        }
    }

    fun clearAssessment() {
        viewModelScope.launch {
            repository.clearAssessment()
        }
    }

    fun saveFeedback(name: String, email: String, message: String) {
        viewModelScope.launch {
            repository.saveFeedback(name, email, message, BalanceAnalytics.todayKey())
            _snackbarMessage.value = "Feedback saved on this device."
        }
    }

    fun setGoalHours(hours: Float) {
        repository.setGoalHours(hours)
    }

    fun setThemeMode(mode: ThemeMode) {
        repository.setThemeMode(mode)
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            _snackbarMessage.value = "All saved data reset."
        }
    }

    // Focus timer (clock-based so it remains accurate across lifecycle/recomposition)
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
                val leftSec = ((timerEndMillis - System.currentTimeMillis()) / 1000.0)
                    .let { kotlin.math.max(0, kotlin.math.round(it).toInt()) }
                if (leftSec <= 0) {
                    _focusState.value = _focusState.value.copy(
                        remainingSeconds = 0,
                        isRunning = false,
                        message = "Session complete. Take a short break!"
                    )
                    break
                } else {
                    _focusState.value = _focusState.value.copy(remainingSeconds = leftSec)
                }
                delay(250L)
            }
        }
    }

    fun pauseFocusTimer() {
        if (!_focusState.value.isRunning) return
        stopTimer()
        _focusState.value = _focusState.value.copy(
            isRunning = false,
            message = "Paused. Press Start to continue."
        )
    }

    fun resetFocusTimer() {
        stopTimer()
        val minutes = _focusState.value.selectedMinutes
        _focusState.value = FocusTimerState(
            selectedMinutes = minutes,
            remainingSeconds = minutes * 60,
            isRunning = false,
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

    class Factory(private val repository: BalanceRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
