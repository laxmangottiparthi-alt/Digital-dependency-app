package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.AssessmentResultEntity
import com.example.data.local.FeedbackMessageEntity
import com.example.data.local.HabitCompletionEntity
import com.example.data.local.UsageEntryEntity
import com.example.data.model.AssessmentResult
import com.example.data.model.FeedbackMessage
import com.example.data.model.ThemeMode
import com.example.data.model.UsageEntry
import com.example.data.model.UsagePurpose
import com.example.domain.BalanceAnalytics
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

class BalanceRepository(
    context: Context,
    database: AppDatabase
) {
    private val usageDao = database.usageEntryDao()
    private val habitDao = database.habitCompletionDao()
    private val assessmentDao = database.assessmentDao()
    private val feedbackDao = database.feedbackDao()
    private val prefs = context.getSharedPreferences("digital_balance_prefs", Context.MODE_PRIVATE)

    private val _goalHours = MutableStateFlow(prefs.getFloat(KEY_GOAL_HOURS, 4f).coerceIn(1f, 16f))
    val goalHours: StateFlow<Float> = _goalHours.asStateFlow()

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    val entries: Flow<List<UsageEntry>> = usageDao.observeAll().map { list ->
        list.map { entity ->
            UsageEntry(
                id = entity.id,
                name = entity.name,
                minutes = entity.minutes,
                purpose = UsagePurpose.fromLabel(entity.purpose),
                date = entity.date,
                createdAt = entity.createdAt
            )
        }
    }

    val habitsByDate: Flow<Map<String, Set<Int>>> = habitDao.observeAll().map { list ->
        list.groupBy { it.date }.mapValues { (_, items) -> items.map { it.habitIndex }.toSet() }
    }

    val latestAssessment: Flow<AssessmentResult?> = assessmentDao.observeLatest().map { entity ->
        entity?.let { BalanceAnalytics.scoreAssessment(it.score, it.date) }
    }

    val feedbackMessages: Flow<List<FeedbackMessage>> = feedbackDao.observeAll().map { list ->
        list.map { entity ->
            FeedbackMessage(
                id = entity.id,
                name = entity.name,
                email = entity.email,
                message = entity.message,
                date = entity.date,
                createdAt = entity.createdAt
            )
        }
    }

    suspend fun addEntry(name: String, minutes: Int, purpose: UsagePurpose, date: String) {
        usageDao.insert(
            UsageEntryEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim().take(50),
                minutes = minutes,
                purpose = purpose.label,
                date = date,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteEntry(id: String) {
        usageDao.deleteById(id)
    }

    suspend fun clearEntries() {
        usageDao.clearAll()
    }

    suspend fun toggleHabit(date: String, habitIndex: Int, completed: Boolean) {
        if (completed) {
            habitDao.insert(HabitCompletionEntity(date = date, habitIndex = habitIndex))
        } else {
            habitDao.delete(date = date, habitIndex = habitIndex)
        }
    }

    suspend fun saveAssessment(score: Int, date: String) {
        assessmentDao.save(AssessmentResultEntity(id = 1, score = score, date = date))
    }

    suspend fun clearAssessment() {
        assessmentDao.clearAll()
    }

    suspend fun saveFeedback(name: String, email: String, message: String, date: String) {
        feedbackDao.insert(
            FeedbackMessageEntity(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                email = email.trim(),
                message = message.trim(),
                date = date,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    fun setGoalHours(hours: Float) {
        val clamped = hours.coerceIn(1f, 16f)
        prefs.edit().putFloat(KEY_GOAL_HOURS, clamped).apply()
        _goalHours.value = clamped
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    suspend fun resetAllData() {
        usageDao.clearAll()
        habitDao.clearAll()
        assessmentDao.clearAll()
        feedbackDao.clearAll()
        setGoalHours(4f)
    }

    companion object {
        private const val KEY_GOAL_HOURS = "goal_hours"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
