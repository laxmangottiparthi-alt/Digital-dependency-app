package com.example.alerts

import android.content.Context
import com.example.domain.BalanceAnalytics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

enum class AlertSoundOption(val label: String, val subtitle: String) {
    DEFAULT_NOTIFICATION("Default Notification", "System default alert tone"),
    GENTLE_ALARM("Gentle Alarm", "Clear system alarm chime"),
    RINGTONE_SHORT("Soft Ringtone", "Light attention tone"),
    CUSTOM("Custom Sound", "Picked from device sounds"),
    SILENT("Silent", "Visual notification only")
}

enum class NotificationPriorityLevel(val label: String) {
    LOW("Low"),
    DEFAULT("Balanced"),
    HIGH("High")
}

enum class AlertCategory(val label: String) {
    APP_LIMIT("App Limit"),
    TOTAL_SCREEN_TIME("Screen Time"),
    ROUTINE("Daily Routine"),
    BREAK("Break Reminder"),
    FEEDBACK("Smart Feedback"),
    TEST("Test")
}

data class AppAlertOverride(
    val packageName: String,
    val alertsEnabled: Boolean = true,
    val customThresholds: List<Int> = emptyList(),
    val soundOption: AlertSoundOption? = null
)

data class RoutineReminder(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val message: String,
    val hour: Int,
    val minute: Int,
    val repeatDays: Set<Int> = ALL_DAYS,
    val enabled: Boolean = true,
    val soundOption: AlertSoundOption = AlertSoundOption.DEFAULT_NOTIFICATION,
    val customSoundUri: String? = null,
    val completedDateKey: String? = null
) {
    fun formattedTime(): String {
        val h12 = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }
        val amPm = if (hour < 12) "AM" else "PM"
        return "$h12:${minute.toString().padStart(2, '0')} $amPm"
    }

    fun isCompletedToday(todayKey: String = BalanceAnalytics.todayKey()): Boolean =
        completedDateKey == todayKey

    fun repeatSummary(): String = when {
        repeatDays.size == 7 || repeatDays.isEmpty() -> "Every day"
        repeatDays == WEEKDAYS -> "Weekdays"
        repeatDays == WEEKENDS -> "Weekends"
        else -> DAY_ORDER.filter { it in repeatDays }.joinToString(", ") { dayShortLabel(it) }
    }

    companion object {
        val ALL_DAYS: Set<Int> = setOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
        )
        val WEEKDAYS: Set<Int> = setOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY
        )
        val WEEKENDS: Set<Int> = setOf(Calendar.SATURDAY, Calendar.SUNDAY)
        val DAY_ORDER: List<Int> = listOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
        )

        fun dayShortLabel(day: Int): String = when (day) {
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            Calendar.SATURDAY -> "Sat"
            Calendar.SUNDAY -> "Sun"
            else -> ""
        }
    }
}

data class NotificationHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val timestampMillis: Long = System.currentTimeMillis(),
    val dateKey: String = BalanceAnalytics.todayKey(),
    val category: AlertCategory,
    val title: String,
    val body: String,
    val packageName: String? = null,
    val isRead: Boolean = false
)

data class SmartAlertsConfig(
    val masterEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val usageAlertSound: AlertSoundOption = AlertSoundOption.DEFAULT_NOTIFICATION,
    val usageCustomSoundUri: String? = null,
    val routineAlertSound: AlertSoundOption = AlertSoundOption.GENTLE_ALARM,
    val routineCustomSoundUri: String? = null,
    val snoozeMinutes: Int = 10,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val priority: NotificationPriorityLevel = NotificationPriorityLevel.DEFAULT,
    val appAlertsEnabled: Boolean = true,
    val defaultAppThresholds: List<Int> = listOf(50, 80, 100),
    val appOverrides: Map<String, AppAlertOverride> = emptyMap(),
    val totalScreenTimeAlertsEnabled: Boolean = true,
    val totalTargetMinutes: Int = 240,
    val totalThresholds: List<Int> = listOf(50, 80, 100),
    val breakRemindersEnabled: Boolean = true,
    val breakIntervalMinutes: Int = 45,
    val breakDurationMinutes: Int = 5,
    val smartFeedbackNotificationsEnabled: Boolean = false
) {
    fun isInQuietHours(hourOfDay: Int): Boolean {
        if (!quietHoursEnabled) return false
        val h = hourOfDay.coerceIn(0, 23)
        val s = quietStartHour.coerceIn(0, 23)
        val e = quietEndHour.coerceIn(0, 23)
        return when {
            s == e -> false
            s < e -> h in s until e
            else -> h >= s || h < e
        }
    }

    fun thresholdsForApp(packageName: String): List<Int> {
        val override = appOverrides[packageName]
        val list = if (override != null && override.customThresholds.isNotEmpty()) {
            override.customThresholds
        } else {
            defaultAppThresholds
        }
        return list.filter { it in 10..200 }.distinct().sorted()
    }

    fun isAppAlertEnabled(packageName: String): Boolean =
        appAlertsEnabled && (appOverrides[packageName]?.alertsEnabled ?: true)
}

/**
 * Pure threshold helper so unit tests can verify 50/80/100% deduplication and daily reset.
 */
object ThresholdEvaluator {
    fun highestNewThreshold(
        usedMinutes: Int,
        limitMinutes: Int,
        thresholds: List<Int>,
        alreadyFiredKeys: Set<String>,
        keyPrefix: String
    ): Int? {
        if (limitMinutes <= 0 || usedMinutes <= 0) return null
        val percent = (usedMinutes * 100) / limitMinutes
        val crossed = thresholds
            .filter { it > 0 && percent >= it }
            .sorted()
        val unfired = crossed.filter { pct -> "$keyPrefix:$pct" !in alreadyFiredKeys }
        return unfired.maxOrNull()
    }
}

object SmartAlertsStore {
    private const val PREFS = "smart_alerts_store_v1"
    private const val KEY_CONFIG = "config_json"
    private const val KEY_ROUTINES = "routines_json"
    private const val KEY_HISTORY = "history_json"
    private const val KEY_FIRED_DATE = "fired_date_key"
    private const val KEY_FIRED_KEYS = "fired_keys_set"
    private const val KEY_LAST_BREAK_MILLIS = "last_break_notif_millis"
    private const val KEY_LAST_SOUND_MILLIS = "last_sound_millis"
    private const val MAX_HISTORY = 150
    private const val SOUND_COOLDOWN_MS = 12_000L

    private val _configFlow = MutableStateFlow(SmartAlertsConfig())
    val configFlow: StateFlow<SmartAlertsConfig> = _configFlow.asStateFlow()

    private val _routinesFlow = MutableStateFlow<List<RoutineReminder>>(emptyList())
    val routinesFlow: StateFlow<List<RoutineReminder>> = _routinesFlow.asStateFlow()

    private val _historyFlow = MutableStateFlow<List<NotificationHistoryEntry>>(emptyList())
    val historyFlow: StateFlow<List<NotificationHistoryEntry>> = _historyFlow.asStateFlow()

    @Volatile
    private var loaded = false

    fun defaultRoutines(): List<RoutineReminder> = listOf(
        RoutineReminder(
            id = "routine_wakeup",
            title = "Wake-up reminder",
            message = "Good morning! Start your day intentionally before checking social feeds.",
            hour = 7,
            minute = 0
        ),
        RoutineReminder(
            id = "routine_breakfast",
            title = "Breakfast reminder",
            message = "It's breakfast time. Enjoy your breakfast without scrolling.",
            hour = 8,
            minute = 30
        ),
        RoutineReminder(
            id = "routine_study",
            title = "Study time",
            message = "Time for a focused study block. Consider enabling Study Mode in Focus.",
            hour = 10,
            minute = 0,
            repeatDays = RoutineReminder.WEEKDAYS
        ),
        RoutineReminder(
            id = "routine_lunch",
            title = "Lunch time",
            message = "It's lunch time. Take a break from your mobile.",
            hour = 13,
            minute = 0
        ),
        RoutineReminder(
            id = "routine_eye_rest",
            title = "Eye-rest reminder",
            message = "It's time for a short break. Look 20 feet away for 20 seconds and rest your eyes.",
            hour = 15,
            minute = 0
        ),
        RoutineReminder(
            id = "routine_tea",
            title = "Tea time",
            message = "It's tea time. Relax and refresh yourself.",
            hour = 16,
            minute = 30
        ),
        RoutineReminder(
            id = "routine_evening_break",
            title = "Evening break",
            message = "Step away from screens for a short evening reset.",
            hour = 17,
            minute = 30
        ),
        RoutineReminder(
            id = "routine_walking",
            title = "Walking time",
            message = "Time for a quick walk outside to recharge your mind and body.",
            hour = 18,
            minute = 15
        ),
        RoutineReminder(
            id = "routine_dinner",
            title = "Dinner time",
            message = "It's dinner time. Enjoy your meal without screen distractions.",
            hour = 20,
            minute = 0
        ),
        RoutineReminder(
            id = "routine_sleep",
            title = "Sleep reminder",
            message = "It's bedtime. Reduce screen usage and prepare for sleep.",
            hour = 22,
            minute = 30
        )
    )

    fun ensureLoaded(context: Context) {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    refreshFromDisk(context)
                    loaded = true
                }
            }
        }
    }

    fun refreshFromDisk(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _configFlow.value = parseConfig(prefs.getString(KEY_CONFIG, null))
        val routinesRaw = prefs.getString(KEY_ROUTINES, null)
        _routinesFlow.value = if (routinesRaw.isNullOrBlank()) {
            val defaults = defaultRoutines()
            saveRoutines(context, defaults)
            defaults
        } else {
            parseRoutines(routinesRaw)
        }
        _historyFlow.value = parseHistory(prefs.getString(KEY_HISTORY, null))
    }

    fun getConfig(context: Context): SmartAlertsConfig {
        ensureLoaded(context)
        return _configFlow.value
    }

    fun updateConfig(context: Context, transform: (SmartAlertsConfig) -> SmartAlertsConfig): SmartAlertsConfig {
        ensureLoaded(context)
        val updated = transform(_configFlow.value)
        _configFlow.value = updated
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CONFIG, serializeConfig(updated))
            .apply()
        return updated
    }

    fun resetToDefaults(context: Context) {
        val defaults = SmartAlertsConfig()
        _configFlow.value = defaults
        val defaultList = defaultRoutines()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CONFIG, serializeConfig(defaults))
            .putString(KEY_ROUTINES, serializeRoutines(defaultList))
            .remove(KEY_FIRED_KEYS)
            .remove(KEY_FIRED_DATE)
            .apply()
        _routinesFlow.value = defaultList
    }

    fun getRoutines(context: Context): List<RoutineReminder> {
        ensureLoaded(context)
        return _routinesFlow.value
    }

    fun upsertRoutine(context: Context, reminder: RoutineReminder) {
        ensureLoaded(context)
        val current = _routinesFlow.value.toMutableList()
        val idx = current.indexOfFirst { it.id == reminder.id }
        if (idx >= 0) current[idx] = reminder else current.add(reminder)
        val sorted = current.sortedWith(compareBy({ it.hour }, { it.minute }, { it.title }))
        saveRoutines(context, sorted)
    }

    fun deleteRoutine(context: Context, id: String) {
        ensureLoaded(context)
        saveRoutines(context, _routinesFlow.value.filterNot { it.id == id })
    }

    fun setRoutineCompletedToday(context: Context, id: String, completed: Boolean) {
        ensureLoaded(context)
        val today = BalanceAnalytics.todayKey()
        val updated = _routinesFlow.value.map { r ->
            if (r.id == id) r.copy(completedDateKey = if (completed) today else null) else r
        }
        saveRoutines(context, updated)
    }

    private fun saveRoutines(context: Context, list: List<RoutineReminder>) {
        _routinesFlow.value = list
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ROUTINES, serializeRoutines(list))
            .apply()
    }

    fun recordHistory(
        context: Context,
        category: AlertCategory,
        title: String,
        body: String,
        packageName: String? = null
    ) {
        ensureLoaded(context)
        val entry = NotificationHistoryEntry(
            category = category,
            title = title,
            body = body,
            packageName = packageName
        )
        val updated = (listOf(entry) + _historyFlow.value).take(MAX_HISTORY)
        _historyFlow.value = updated
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HISTORY, serializeHistory(updated))
            .apply()
    }

    fun markHistoryRead(context: Context, id: String) {
        ensureLoaded(context)
        val updated = _historyFlow.value.map { if (it.id == id) it.copy(isRead = true) else it }
        _historyFlow.value = updated
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HISTORY, serializeHistory(updated))
            .apply()
    }

    fun markAllHistoryRead(context: Context) {
        ensureLoaded(context)
        val updated = _historyFlow.value.map { it.copy(isRead = true) }
        _historyFlow.value = updated
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HISTORY, serializeHistory(updated))
            .apply()
    }

    fun clearHistory(context: Context) {
        ensureLoaded(context)
        _historyFlow.value = emptyList()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_HISTORY)
            .apply()
    }

    /**
     * Returns fired threshold keys for [todayKey]; automatically clears old keys at midnight.
     */
    fun getFiredKeysForDate(context: Context, todayKey: String = BalanceAnalytics.todayKey()): Set<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val storedDate = prefs.getString(KEY_FIRED_DATE, null)
        if (storedDate != todayKey) {
            prefs.edit()
                .putString(KEY_FIRED_DATE, todayKey)
                .putStringSet(KEY_FIRED_KEYS, emptySet())
                .apply()
            return emptySet()
        }
        return prefs.getStringSet(KEY_FIRED_KEYS, emptySet())?.toSet().orEmpty()
    }

    fun markKeysFired(context: Context, keys: Collection<String>, todayKey: String = BalanceAnalytics.todayKey()) {
        if (keys.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = getFiredKeysForDate(context, todayKey).toMutableSet()
        existing.addAll(keys)
        prefs.edit()
            .putString(KEY_FIRED_DATE, todayKey)
            .putStringSet(KEY_FIRED_KEYS, existing)
            .apply()
    }

    fun canPlaySoundNow(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getLong(KEY_LAST_SOUND_MILLIS, 0L)
        if (nowMillis - last < SOUND_COOLDOWN_MS) return false
        prefs.edit().putLong(KEY_LAST_SOUND_MILLIS, nowMillis).apply()
        return true
    }

    fun canSendBreakReminder(
        context: Context,
        intervalMinutes: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = prefs.getLong(KEY_LAST_BREAK_MILLIS, 0L)
        val cooldownMs = (intervalMinutes.coerceAtLeast(15) * 60_000L)
        return nowMillis - last >= cooldownMs
    }

    fun markBreakReminderSent(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BREAK_MILLIS, nowMillis)
            .apply()
    }

    private fun serializeConfig(c: SmartAlertsConfig): String {
        val overrides = JSONObject()
        c.appOverrides.forEach { (pkg, o) ->
            overrides.put(
                pkg,
                JSONObject().apply {
                    put("alertsEnabled", o.alertsEnabled)
                    put("thresholds", JSONArray(o.customThresholds))
                    if (o.soundOption != null) put("sound", o.soundOption.name)
                }
            )
        }
        return JSONObject().apply {
            put("masterEnabled", c.masterEnabled)
            put("soundEnabled", c.soundEnabled)
            put("vibrationEnabled", c.vibrationEnabled)
            put("usageAlertSound", c.usageAlertSound.name)
            put("usageCustomSoundUri", c.usageCustomSoundUri ?: JSONObject.NULL)
            put("routineAlertSound", c.routineAlertSound.name)
            put("routineCustomSoundUri", c.routineCustomSoundUri ?: JSONObject.NULL)
            put("snoozeMinutes", c.snoozeMinutes)
            put("quietHoursEnabled", c.quietHoursEnabled)
            put("quietStartHour", c.quietStartHour)
            put("quietEndHour", c.quietEndHour)
            put("priority", c.priority.name)
            put("appAlertsEnabled", c.appAlertsEnabled)
            put("defaultAppThresholds", JSONArray(c.defaultAppThresholds))
            put("appOverrides", overrides)
            put("totalScreenTimeAlertsEnabled", c.totalScreenTimeAlertsEnabled)
            put("totalTargetMinutes", c.totalTargetMinutes)
            put("totalThresholds", JSONArray(c.totalThresholds))
            put("breakRemindersEnabled", c.breakRemindersEnabled)
            put("breakIntervalMinutes", c.breakIntervalMinutes)
            put("breakDurationMinutes", c.breakDurationMinutes)
            put("smartFeedbackNotificationsEnabled", c.smartFeedbackNotificationsEnabled)
        }.toString()
    }

    private fun parseConfig(raw: String?): SmartAlertsConfig {
        if (raw.isNullOrBlank()) return SmartAlertsConfig()
        return runCatching {
            val j = JSONObject(raw)
            val overridesMap = mutableMapOf<String, AppAlertOverride>()
            val ovObj = j.optJSONObject("appOverrides")
            if (ovObj != null) {
                val keys = ovObj.keys()
                while (keys.hasNext()) {
                    val pkg = keys.next()
                    val item = ovObj.optJSONObject(pkg) ?: continue
                    val th = item.optJSONArray("thresholds")?.let { arr ->
                        (0 until arr.length()).mapNotNull { arr.optInt(it, -1).takeIf { v -> v > 0 } }
                    }.orEmpty()
                    val soundName = item.optString("sound", "")
                    val sound = AlertSoundOption.entries.firstOrNull { it.name == soundName }
                    overridesMap[pkg] = AppAlertOverride(
                        packageName = pkg,
                        alertsEnabled = item.optBoolean("alertsEnabled", true),
                        customThresholds = th,
                        soundOption = sound
                    )
                }
            }
            fun readIntList(key: String, fallback: List<Int>): List<Int> {
                val arr = j.optJSONArray(key) ?: return fallback
                val parsed = (0 until arr.length()).mapNotNull { arr.optInt(it, -1).takeIf { v -> v > 0 } }
                return parsed.ifEmpty { fallback }
            }
            val usageSound = AlertSoundOption.entries.firstOrNull {
                it.name == j.optString("usageAlertSound")
            } ?: AlertSoundOption.DEFAULT_NOTIFICATION
            val routineSound = AlertSoundOption.entries.firstOrNull {
                it.name == j.optString("routineAlertSound")
            } ?: AlertSoundOption.GENTLE_ALARM
            val priority = NotificationPriorityLevel.entries.firstOrNull {
                it.name == j.optString("priority")
            } ?: NotificationPriorityLevel.DEFAULT

            SmartAlertsConfig(
                masterEnabled = j.optBoolean("masterEnabled", true),
                soundEnabled = j.optBoolean("soundEnabled", true),
                vibrationEnabled = j.optBoolean("vibrationEnabled", true),
                usageAlertSound = usageSound,
                usageCustomSoundUri = j.optString("usageCustomSoundUri", "").takeIf { it.isNotBlank() && it != "null" },
                routineAlertSound = routineSound,
                routineCustomSoundUri = j.optString("routineCustomSoundUri", "").takeIf { it.isNotBlank() && it != "null" },
                snoozeMinutes = j.optInt("snoozeMinutes", 10).takeIf { it in listOf(5, 10, 15) } ?: 10,
                quietHoursEnabled = j.optBoolean("quietHoursEnabled", false),
                quietStartHour = j.optInt("quietStartHour", 22).coerceIn(0, 23),
                quietEndHour = j.optInt("quietEndHour", 7).coerceIn(0, 23),
                priority = priority,
                appAlertsEnabled = j.optBoolean("appAlertsEnabled", true),
                defaultAppThresholds = readIntList("defaultAppThresholds", listOf(50, 80, 100)),
                appOverrides = overridesMap,
                totalScreenTimeAlertsEnabled = j.optBoolean("totalScreenTimeAlertsEnabled", true),
                totalTargetMinutes = j.optInt("totalTargetMinutes", 240).coerceIn(30, 960),
                totalThresholds = readIntList("totalThresholds", listOf(50, 80, 100)),
                breakRemindersEnabled = j.optBoolean("breakRemindersEnabled", true),
                breakIntervalMinutes = j.optInt("breakIntervalMinutes", 45).coerceIn(15, 180),
                breakDurationMinutes = j.optInt("breakDurationMinutes", 5).coerceIn(1, 30),
                smartFeedbackNotificationsEnabled = j.optBoolean("smartFeedbackNotificationsEnabled", false)
            )
        }.getOrDefault(SmartAlertsConfig())
    }

    private fun serializeRoutines(list: List<RoutineReminder>): String {
        val arr = JSONArray()
        list.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("message", r.message)
                    put("hour", r.hour)
                    put("minute", r.minute)
                    put("repeatDays", JSONArray(r.repeatDays.toList()))
                    put("enabled", r.enabled)
                    put("soundOption", r.soundOption.name)
                    put("customSoundUri", r.customSoundUri ?: JSONObject.NULL)
                    put("completedDateKey", r.completedDateKey ?: JSONObject.NULL)
                }
            )
        }
        return arr.toString()
    }

    private fun parseRoutines(raw: String): List<RoutineReminder> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val daysArr = o.optJSONArray("repeatDays")
            val days = if (daysArr != null && daysArr.length() > 0) {
                (0 until daysArr.length()).mapNotNull { daysArr.optInt(it, -1).takeIf { d -> d in 1..7 } }.toSet()
            } else {
                RoutineReminder.ALL_DAYS
            }
            val sound = AlertSoundOption.entries.firstOrNull {
                it.name == o.optString("soundOption")
            } ?: AlertSoundOption.DEFAULT_NOTIFICATION
            RoutineReminder(
                id = o.optString("id", UUID.randomUUID().toString()),
                title = o.optString("title", "Reminder"),
                message = o.optString("message", "Take a mindful pause."),
                hour = o.optInt("hour", 9).coerceIn(0, 23),
                minute = o.optInt("minute", 0).coerceIn(0, 59),
                repeatDays = days,
                enabled = o.optBoolean("enabled", true),
                soundOption = sound,
                customSoundUri = o.optString("customSoundUri", "").takeIf { it.isNotBlank() && it != "null" },
                completedDateKey = o.optString("completedDateKey", "").takeIf { it.isNotBlank() && it != "null" }
            )
        }
    }.getOrDefault(defaultRoutines())

    private fun serializeHistory(list: List<NotificationHistoryEntry>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("ts", e.timestampMillis)
                    put("dateKey", e.dateKey)
                    put("category", e.category.name)
                    put("title", e.title)
                    put("body", e.body)
                    put("pkg", e.packageName ?: JSONObject.NULL)
                    put("isRead", e.isRead)
                }
            )
        }
        return arr.toString()
    }

    private fun parseHistory(raw: String?): List<NotificationHistoryEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val cat = AlertCategory.entries.firstOrNull {
                    it.name == o.optString("category")
                } ?: AlertCategory.FEEDBACK
                NotificationHistoryEntry(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    timestampMillis = o.optLong("ts", System.currentTimeMillis()),
                    dateKey = o.optString("dateKey", BalanceAnalytics.todayKey()),
                    category = cat,
                    title = o.optString("title", "Alert"),
                    body = o.optString("body", ""),
                    packageName = o.optString("pkg", "").takeIf { it.isNotBlank() && it != "null" },
                    isRead = o.optBoolean("isRead", false)
                )
            }
        }.getOrDefault(emptyList())
    }
}
