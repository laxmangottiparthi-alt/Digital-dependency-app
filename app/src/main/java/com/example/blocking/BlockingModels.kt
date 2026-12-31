package com.example.blocking

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.BalanceAnalytics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class SupportLevel(val label: String) {
    SUPPORTED("Supported"),
    PARTIAL("Partial"),
    UNSUPPORTED("Unsupported")
}

enum class ContentRuleId(
    val packageName: String,
    val appLabel: String,
    val title: String,
    val description: String,
    val supportLevel: SupportLevel,
    val note: String
) {
    YT_SHORTS(
        packageName = "com.google.android.youtube",
        appLabel = "YouTube",
        title = "YouTube Shorts",
        description = "Blocks the Shorts player and Shorts shelf while allowing normal videos.",
        supportLevel = SupportLevel.SUPPORTED,
        note = "Educational search and normal playback remain accessible."
    ),
    YT_HOME_FEED(
        packageName = "com.google.android.youtube",
        appLabel = "YouTube",
        title = "Home Recommendations",
        description = "Detects prolonged scrolling on the YouTube Home feed.",
        supportLevel = SupportLevel.PARTIAL,
        note = "Depends on YouTube UI layout labels."
    ),
    YT_EXPLORE(
        packageName = "com.google.android.youtube",
        appLabel = "YouTube",
        title = "Explore & Trending",
        description = "Warns when opening Explore or Trending feeds.",
        supportLevel = SupportLevel.PARTIAL,
        note = "Depends on YouTube tab labeling across versions."
    ),
    YT_RECOMMENDATIONS(
        packageName = "com.google.android.youtube",
        appLabel = "YouTube",
        title = "Distracting Suggestions",
        description = "Best-effort detection for Up Next / suggested video shelves.",
        supportLevel = SupportLevel.PARTIAL,
        note = "Cannot alter video contents inside YouTube."
    ),
    IG_REELS(
        packageName = "com.instagram.android",
        appLabel = "Instagram",
        title = "Instagram Reels",
        description = "Blocks the Reels feed and Reels viewer.",
        supportLevel = SupportLevel.SUPPORTED,
        note = "Direct messages remain accessible."
    ),
    IG_EXPLORE(
        packageName = "com.instagram.android",
        appLabel = "Instagram",
        title = "Instagram Explore",
        description = "Blocks the Explore / Search discovery grid.",
        supportLevel = SupportLevel.SUPPORTED,
        note = "Direct messages remain accessible."
    ),
    IG_SUGGESTED(
        packageName = "com.instagram.android",
        appLabel = "Instagram",
        title = "Suggested Posts",
        description = "Detects suggested post banners inside the home feed.",
        supportLevel = SupportLevel.PARTIAL,
        note = "Varies across Instagram updates."
    ),
    IG_FULL_BLOCK(
        packageName = "com.instagram.android",
        appLabel = "Instagram",
        title = "Complete Instagram Block",
        description = "Restricts opening Instagram entirely during active schedules or Focus.",
        supportLevel = SupportLevel.SUPPORTED,
        note = "Use temporary override anytime if you need DMs."
    )
}

enum class FocusModeType(
    val label: String,
    val description: String,
    val defaultMinutes: Int,
    val colorHex: Long,
    val defaultContentRules: Set<ContentRuleId>
) {
    STUDY(
        label = "Study Mode",
        description = "Block Shorts, Reels & feeds while keeping educational videos open.",
        defaultMinutes = 25,
        colorHex = 0xFF6366F1,
        defaultContentRules = setOf(ContentRuleId.YT_SHORTS, ContentRuleId.IG_REELS, ContentRuleId.IG_EXPLORE)
    ),
    WORK(
        label = "Work Mode",
        description = "Stay clear of social discovery feeds during work sprints.",
        defaultMinutes = 50,
        colorHex = 0xFF3B82F6,
        defaultContentRules = setOf(ContentRuleId.YT_SHORTS, ContentRuleId.YT_EXPLORE, ContentRuleId.IG_REELS, ContentRuleId.IG_EXPLORE)
    ),
    DEEP_FOCUS(
        label = "Deep Focus",
        description = "Maximum focus protection for demanding problem-solving.",
        defaultMinutes = 50,
        colorHex = 0xFF7C3AED,
        defaultContentRules = setOf(
            ContentRuleId.YT_SHORTS,
            ContentRuleId.YT_HOME_FEED,
            ContentRuleId.YT_EXPLORE,
            ContentRuleId.IG_REELS,
            ContentRuleId.IG_EXPLORE,
            ContentRuleId.IG_FULL_BLOCK
        )
    ),
    READING(
        label = "Reading Mode",
        description = "Calm reading window free from short-form loops.",
        defaultMinutes = 30,
        colorHex = 0xFF0EA5E9,
        defaultContentRules = setOf(ContentRuleId.YT_SHORTS, ContentRuleId.IG_REELS)
    ),
    SLEEP(
        label = "Sleep Mode",
        description = "Wind down peacefully by blocking late-night scrolling.",
        defaultMinutes = 45,
        colorHex = 0xFF4F46E5,
        defaultContentRules = setOf(ContentRuleId.YT_SHORTS, ContentRuleId.YT_HOME_FEED, ContentRuleId.IG_REELS, ContentRuleId.IG_FULL_BLOCK)
    ),
    CUSTOM(
        label = "Custom Mode",
        description = "Pick your own duration and custom distraction rules.",
        defaultMinutes = 20,
        colorHex = 0xFF8B5CF6,
        defaultContentRules = setOf(ContentRuleId.YT_SHORTS, ContentRuleId.IG_REELS)
    )
}

data class AppLimitRule(
    val packageName: String,
    val appName: String,
    val dailyLimitMinutes: Int = 0, // 0 = no limit
    val blockCompletely: Boolean = false,
    val blockDuringFocus: Boolean = false
)

data class RestrictionEvent(
    val id: String,
    val dateKey: String,
    val timestampMillis: Long,
    val packageName: String,
    val appLabel: String,
    val reason: String
)

data class FocusSessionRecord(
    val id: String,
    val dateKey: String,
    val timestampMillis: Long,
    val modeName: String,
    val durationMinutes: Int,
    val completed: Boolean,
    val distractionsBlocked: Int
)

data class BlockingConfig(
    val enabledRules: Set<ContentRuleId> = emptySet(),
    val appLimits: Map<String, AppLimitRule> = emptyMap(),
    val scheduleEnabled: Boolean = false,
    val scheduleStartHour: Int = 9,
    val scheduleEndHour: Int = 18,
    val focusGoalMinutes: Int = 120,
    val pauseAllUntilMillis: Long = 0L,
    val activeFocusActive: Boolean = false,
    val activeFocusRules: Set<ContentRuleId> = emptySet(),
    val activeFocusModeName: String? = null
) {
    fun isPausedNow(nowMillis: Long = System.currentTimeMillis()): Boolean =
        pauseAllUntilMillis > nowMillis

    fun isWithinSchedule(hourOfDay: Int): Boolean {
        if (!scheduleEnabled) return true
        return if (scheduleStartHour <= scheduleEndHour) {
            hourOfDay in scheduleStartHour until scheduleEndHour
        } else {
            hourOfDay >= scheduleStartHour || hourOfDay < scheduleEndHour
        }
    }

    fun isRuleActiveNow(rule: ContentRuleId, hourOfDay: Int, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (isPausedNow(nowMillis)) return false
        if (activeFocusActive && rule in activeFocusRules) return true
        return rule in enabledRules && isWithinSchedule(hourOfDay)
    }

    fun isAppBlockedNow(
        packageName: String,
        todayMinutes: Int,
        hourOfDay: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<Boolean, String?> {
        if (isPausedNow(nowMillis)) return false to null
        val rule = appLimits[packageName] ?: return false to null
        if (activeFocusActive && rule.blockDuringFocus) {
            return true to "${rule.appName} is paused during ${activeFocusModeName ?: "Focus"}."
        }
        if (rule.blockCompletely && isWithinSchedule(hourOfDay)) {
            return true to "${rule.appName} is restricted by your schedule."
        }
        if (rule.dailyLimitMinutes > 0 && todayMinutes >= rule.dailyLimitMinutes) {
            return true to "Daily limit of ${rule.dailyLimitMinutes}m reached for ${rule.appName}."
        }
        return false to null
    }
}

/**
 * Local-first SharedPreferences + JSON store shared between Compose UI and
 * DistractionBlockerService for instant, low-battery reads without private content collection.
 */
object BlockingStore {
    private const val PREFS_NAME = "digital_dependency_blocking_v1"
    private const val KEY_CONFIG = "blocking_config_json"
    private const val KEY_EVENTS = "restriction_events_json"
    private const val KEY_FOCUS_HISTORY = "focus_history_json"
    private const val KEY_APP_USAGE_TODAY = "today_usage_minutes_json"
    private const val MAX_EVENTS = 150
    private const val MAX_FOCUS_RECORDS = 150

    private val _configFlow = MutableStateFlow(BlockingConfig())
    val configFlow: StateFlow<BlockingConfig> = _configFlow.asStateFlow()

    private val _eventsFlow = MutableStateFlow<List<RestrictionEvent>>(emptyList())
    val eventsFlow: StateFlow<List<RestrictionEvent>> = _eventsFlow.asStateFlow()

    private val _focusHistoryFlow = MutableStateFlow<List<FocusSessionRecord>>(emptyList())
    val focusHistoryFlow: StateFlow<List<FocusSessionRecord>> = _focusHistoryFlow.asStateFlow()

    private var loaded = false

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun ensureLoaded(context: Context) {
        if (loaded) return
        _configFlow.value = readConfig(context)
        _eventsFlow.value = readEvents(context)
        _focusHistoryFlow.value = readFocusHistory(context)
        loaded = true
    }

    fun getConfig(context: Context): BlockingConfig {
        val cfg = readConfig(context)
        _configFlow.value = cfg
        return cfg
    }

    fun saveConfig(context: Context, config: BlockingConfig) {
        val json = JSONObject().apply {
            put("enabledRules", JSONArray(config.enabledRules.map { it.name }))
            val limitsObj = JSONObject()
            config.appLimits.forEach { (pkg, r) ->
                limitsObj.put(
                    pkg,
                    JSONObject().apply {
                        put("packageName", r.packageName)
                        put("appName", r.appName)
                        put("dailyLimitMinutes", r.dailyLimitMinutes)
                        put("blockCompletely", r.blockCompletely)
                        put("blockDuringFocus", r.blockDuringFocus)
                    }
                )
            }
            put("appLimits", limitsObj)
            put("scheduleEnabled", config.scheduleEnabled)
            put("scheduleStartHour", config.scheduleStartHour)
            put("scheduleEndHour", config.scheduleEndHour)
            put("focusGoalMinutes", config.focusGoalMinutes)
            put("pauseAllUntilMillis", config.pauseAllUntilMillis)
            put("activeFocusActive", config.activeFocusActive)
            put("activeFocusRules", JSONArray(config.activeFocusRules.map { it.name }))
            put("activeFocusModeName", config.activeFocusModeName ?: "")
        }
        prefs(context).edit().putString(KEY_CONFIG, json.toString()).apply()
        _configFlow.value = config
    }

    fun updateTodayUsageCache(context: Context, usageByPackage: Map<String, Int>) {
        val obj = JSONObject()
        usageByPackage.forEach { (pkg, mins) -> obj.put(pkg, mins) }
        prefs(context).edit().putString(KEY_APP_USAGE_TODAY, obj.toString()).apply()
    }

    fun getTodayUsageMinutesFor(context: Context, packageName: String): Int {
        val raw = prefs(context).getString(KEY_APP_USAGE_TODAY, null) ?: return 0
        return runCatching { JSONObject(raw).optInt(packageName, 0) }.getOrDefault(0)
    }

    fun toggleRule(context: Context, rule: ContentRuleId, enabled: Boolean) {
        val current = getConfig(context)
        val next = if (enabled) current.enabledRules + rule else current.enabledRules - rule
        saveConfig(context, current.copy(enabledRules = next))
    }

    fun upsertAppLimit(context: Context, rule: AppLimitRule) {
        val current = getConfig(context)
        val nextMap = current.appLimits.toMutableMap()
        if (rule.dailyLimitMinutes <= 0 && !rule.blockCompletely && !rule.blockDuringFocus) {
            nextMap.remove(rule.packageName)
        } else {
            nextMap[rule.packageName] = rule
        }
        saveConfig(context, current.copy(appLimits = nextMap))
    }

    fun setTemporaryOverride(context: Context, minutes: Int) {
        val current = getConfig(context)
        val until = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        saveConfig(context, current.copy(pauseAllUntilMillis = until))
    }

    fun setActiveFocusProtection(
        context: Context,
        active: Boolean,
        rules: Set<ContentRuleId> = emptySet(),
        modeName: String? = null
    ) {
        val current = getConfig(context)
        saveConfig(
            context,
            current.copy(
                activeFocusActive = active,
                activeFocusRules = if (active) rules else emptySet(),
                activeFocusModeName = if (active) modeName else null
            )
        )
    }

    fun recordRestrictionEvent(
        context: Context,
        packageName: String,
        appLabel: String,
        reason: String
    ) {
        val now = System.currentTimeMillis()
        val event = RestrictionEvent(
            id = "${now}_${packageName.hashCode()}",
            dateKey = BalanceAnalytics.todayKey(),
            timestampMillis = now,
            packageName = packageName,
            appLabel = appLabel,
            reason = reason
        )
        val updated = (listOf(event) + readEvents(context)).take(MAX_EVENTS)
        val arr = JSONArray()
        updated.forEach { ev ->
            arr.put(
                JSONObject().apply {
                    put("id", ev.id)
                    put("dateKey", ev.dateKey)
                    put("timestampMillis", ev.timestampMillis)
                    put("packageName", ev.packageName)
                    put("appLabel", ev.appLabel)
                    put("reason", ev.reason)
                }
            )
        }
        prefs(context).edit().putString(KEY_EVENTS, arr.toString()).apply()
        _eventsFlow.value = updated
    }

    fun recordFocusSession(
        context: Context,
        modeName: String,
        durationMinutes: Int,
        completed: Boolean,
        startMillis: Long
    ) {
        val now = System.currentTimeMillis()
        val blockedDuring = readEvents(context).count { it.timestampMillis in startMillis..now }
        val record = FocusSessionRecord(
            id = "${now}_focus",
            dateKey = BalanceAnalytics.todayKey(),
            timestampMillis = now,
            modeName = modeName,
            durationMinutes = durationMinutes.coerceAtLeast(1),
            completed = completed,
            distractionsBlocked = blockedDuring
        )
        val updated = (listOf(record) + readFocusHistory(context)).take(MAX_FOCUS_RECORDS)
        val arr = JSONArray()
        updated.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("dateKey", r.dateKey)
                    put("timestampMillis", r.timestampMillis)
                    put("modeName", r.modeName)
                    put("durationMinutes", r.durationMinutes)
                    put("completed", r.completed)
                    put("distractionsBlocked", r.distractionsBlocked)
                }
            )
        }
        prefs(context).edit().putString(KEY_FOCUS_HISTORY, arr.toString()).apply()
        _focusHistoryFlow.value = updated
    }

    fun clearLocalBlockingStats(context: Context) {
        prefs(context).edit()
            .remove(KEY_EVENTS)
            .remove(KEY_FOCUS_HISTORY)
            .apply()
        _eventsFlow.value = emptyList()
        _focusHistoryFlow.value = emptyList()
    }

    fun refreshFromDisk(context: Context) {
        _configFlow.value = readConfig(context)
        _eventsFlow.value = readEvents(context)
        _focusHistoryFlow.value = readFocusHistory(context)
        loaded = true
    }

    private fun readConfig(context: Context): BlockingConfig {
        val raw = prefs(context).getString(KEY_CONFIG, null) ?: return BlockingConfig()
        return runCatching {
            val json = JSONObject(raw)
            val rules = mutableSetOf<ContentRuleId>()
            json.optJSONArray("enabledRules")?.let { arr ->
                for (i in 0 until arr.length()) {
                    runCatching { ContentRuleId.valueOf(arr.getString(i)) }.getOrNull()?.let { rules.add(it) }
                }
            }
            val limits = mutableMapOf<String, AppLimitRule>()
            json.optJSONObject("appLimits")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val pkg = keys.next()
                    val item = obj.optJSONObject(pkg) ?: continue
                    limits[pkg] = AppLimitRule(
                        packageName = item.optString("packageName", pkg),
                        appName = item.optString("appName", pkg),
                        dailyLimitMinutes = item.optInt("dailyLimitMinutes", 0),
                        blockCompletely = item.optBoolean("blockCompletely", false),
                        blockDuringFocus = item.optBoolean("blockDuringFocus", false)
                    )
                }
            }
            val activeRules = mutableSetOf<ContentRuleId>()
            json.optJSONArray("activeFocusRules")?.let { arr ->
                for (i in 0 until arr.length()) {
                    runCatching { ContentRuleId.valueOf(arr.getString(i)) }.getOrNull()?.let { activeRules.add(it) }
                }
            }
            BlockingConfig(
                enabledRules = rules,
                appLimits = limits,
                scheduleEnabled = json.optBoolean("scheduleEnabled", false),
                scheduleStartHour = json.optInt("scheduleStartHour", 9),
                scheduleEndHour = json.optInt("scheduleEndHour", 18),
                focusGoalMinutes = json.optInt("focusGoalMinutes", 120),
                pauseAllUntilMillis = json.optLong("pauseAllUntilMillis", 0L),
                activeFocusActive = json.optBoolean("activeFocusActive", false),
                activeFocusRules = activeRules,
                activeFocusModeName = json.optString("activeFocusModeName", "").ifBlank { null }
            )
        }.getOrDefault(BlockingConfig())
    }

    private fun readEvents(context: Context): List<RestrictionEvent> {
        val raw = prefs(context).getString(KEY_EVENTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                RestrictionEvent(
                    id = o.optString("id"),
                    dateKey = o.optString("dateKey"),
                    timestampMillis = o.optLong("timestampMillis"),
                    packageName = o.optString("packageName"),
                    appLabel = o.optString("appLabel"),
                    reason = o.optString("reason")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun readFocusHistory(context: Context): List<FocusSessionRecord> {
        val raw = prefs(context).getString(KEY_FOCUS_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                FocusSessionRecord(
                    id = o.optString("id"),
                    dateKey = o.optString("dateKey"),
                    timestampMillis = o.optLong("timestampMillis"),
                    modeName = o.optString("modeName", "Focus"),
                    durationMinutes = o.optInt("durationMinutes", 25),
                    completed = o.optBoolean("completed", true),
                    distractionsBlocked = o.optInt("distractionsBlocked", 0)
                )
            }
        }.getOrDefault(emptyList())
    }
}
