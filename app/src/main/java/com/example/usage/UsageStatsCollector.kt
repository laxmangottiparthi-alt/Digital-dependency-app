package com.example.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.example.data.model.AppCategory
import com.example.data.model.AppUsageRecord
import com.example.data.model.AppUsageSession
import com.example.data.model.DailyTrackingMeta
import com.example.domain.BalanceAnalytics
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Raw event DTO extracted from Android's [UsageEvents] stream so session calculation
 * can be accurately unit-tested without an Android framework emulator.
 */
data class RawUsageEvent(
    val packageName: String,
    val className: String?,
    val eventType: Int,
    val timeStamp: Long
)

data class CollectedDayUsage(
    val dateKey: String,
    val apps: List<AppUsageRecord>,
    val longSessionsCount: Int,
    val rapidReopensCount: Int,
    val focusWindowMinutes: Int,
    val lateNightMinutes: Int,
    val sessions: List<AppUsageSession> = emptyList(),
    val meta: DailyTrackingMeta = DailyTrackingMeta(dateKey = dateKey)
)

data class ProcessedSessionSummary(
    val totalMsByPackage: Map<String, Long>,
    val launchesByPackage: Map<String, Int>,
    val longestSessionMsByPackage: Map<String, Long>,
    val sessions: List<AppUsageSession>,
    val longSessionsCount: Int,
    val rapidReopensCount: Int,
    val focusWindowMinutes: Int,
    val lateNightMinutes: Int,
    val firstUsedAtMillis: Long?,
    val lastUsedAtMillis: Long?,
    val longestSessionMinutes: Int,
    val longestSessionPackage: String?
)

object UsageStatsCollector {

    private const val MIN_SESSION_MS = 10_000L
    private const val MAX_SINGLE_SESSION_MS = 6L * 60L * 60L * 1000L
    private const val LOOKBACK_WINDOW_MS = 2L * 60L * 60L * 1000L
    private const val RAPID_REOPEN_MIN_MS = 1_000L
    private const val RAPID_REOPEN_MAX_MS = 15L * 60_000L
    private const val LONG_SESSION_THRESHOLD_MS = 45L * 60_000L

    private const val EVENT_MOVE_TO_FOREGROUND = 1 // ACTIVITY_RESUMED / MOVE_TO_FOREGROUND
    private const val EVENT_MOVE_TO_BACKGROUND = 2 // ACTIVITY_PAUSED / MOVE_TO_BACKGROUND
    private const val EVENT_ACTIVITY_STOPPED = 23
    private const val EVENT_ACTIVITY_DESTROYED = 24
    private const val EVENT_SCREEN_NON_INTERACTIVE = 16
    private const val EVENT_KEYGUARD_SHOWN = 17
    private const val EVENT_DEVICE_SHUTDOWN = 26

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun formatTimeOfDay(millis: Long?): String {
        if (millis == null || millis <= 0L) return "—"
        val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun collectForDay(
        context: Context,
        daysAgo: Int,
        categoryOverrides: Map<String, AppCategory>,
        focusStartHour: Int,
        focusEndHour: Int,
        bedtimeHour: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): CollectedDayUsage? {
        if (!hasUsageAccess(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null

        val (dayStart, dayEnd) = dayBoundsMillis(daysAgo, nowMillis)
        if (dayEnd <= dayStart) return null
        val dateKey = BalanceAnalytics.formatDateFromMillis(dayStart)

        val pm = context.packageManager
        val homePackages = resolveHomeLauncherPackages(pm)
        val rawEvents = mutableListOf<RawUsageEvent>()

        // Include a 2-hour lookback before midnight to recover sessions already open at 00:00.
        val queryStart = dayStart - LOOKBACK_WINDOW_MS
        try {
            val events = usm.queryEvents(queryStart, dayEnd)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                if (pkg == context.packageName) continue
                if (isSystemNoise(pkg, homePackages)) continue

                rawEvents.add(
                    RawUsageEvent(
                        packageName = pkg,
                        className = event.className,
                        eventType = event.eventType,
                        timeStamp = event.timeStamp
                    )
                )
            }
        } catch (_: SecurityException) {
            return null
        } catch (_: Exception) {
            // Fall through safely to aggregate fallback only if available.
        }

        val summary = processUsageEvents(
            events = rawEvents,
            dateKey = dateKey,
            dayStart = dayStart,
            dayEnd = dayEnd,
            focusStartHour = focusStartHour,
            focusEndHour = focusEndHour,
            bedtimeHour = bedtimeHour,
            isCurrentDay = (daysAgo == 0),
            appLabelProvider = { pkg -> resolveAppLabel(pm, pkg) }
        )

        // Aggregate UsageStats fallback: only supplement packages that have NO event-based sessions.
        // Never invent usage data when both events and stats are empty.
        val statsMap = runCatching {
            usm.queryAndAggregateUsageStats(dayStart, dayEnd)
        }.getOrDefault(emptyMap())

        val dayElapsedMs = (dayEnd - dayStart).coerceAtLeast(1L)
        val packages = (summary.totalMsByPackage.keys + statsMap.keys)
            .filter { it != context.packageName && !isSystemNoise(it, homePackages) }
            .toSet()

        val fallbackPackages = mutableSetOf<String>()
        var totalLaunches = 0
        var overallLongestMin = summary.longestSessionMinutes
        var overallLongestPkg = summary.longestSessionPackage

        val records = packages.mapNotNull { pkg ->
            val eventMs = summary.totalMsByPackage[pkg] ?: 0L
            val useFallback = eventMs < MIN_SESSION_MS
            val aggMs = if (useFallback) {
                (statsMap[pkg]?.totalTimeInForeground ?: 0L).coerceIn(0L, dayElapsedMs)
            } else {
                0L
            }
            val finalMs = if (useFallback) aggMs else eventMs
            val minutes = (finalMs / 60_000.0).roundToInt()
            if (minutes < 1) return@mapNotNull null

            if (useFallback) {
                fallbackPackages.add(pkg)
            }

            val appName = resolveAppLabel(pm, pkg)
            val category = categoryOverrides[pkg] ?: classifyApp(pm, pkg, appName)
            val launchCount = if (useFallback) {
                // Aggregate API does not expose launch counts reliably; use 0 if unknown or event count if seen.
                (summary.launchesByPackage[pkg] ?: 0)
            } else {
                (summary.launchesByPackage[pkg] ?: 1).coerceAtLeast(1)
            }
            totalLaunches += launchCount

            val longestMin = if (useFallback) {
                0
            } else {
                ((summary.longestSessionMsByPackage[pkg] ?: 0L) / 60_000.0).roundToInt().coerceAtMost(minutes)
            }

            if (longestMin > overallLongestMin) {
                overallLongestMin = longestMin
                overallLongestPkg = pkg
            }

            AppUsageRecord(
                packageName = pkg,
                appName = appName,
                dateKey = dateKey,
                minutes = minutes.toLong(),
                launchCount = launchCount.toLong(),
                longestSessionMinutes = longestMin.toLong(),
                category = category.name,
                manual = false
            )
        }.sortedByDescending { it.minutes }

        val firstFallbackTs = statsMap.entries
            .filter { it.key in fallbackPackages }
            .mapNotNull { (_, stat) -> stat.firstTimeStamp.takeIf { it in dayStart..dayEnd } }
            .minOrNull()
        val lastFallbackTs = statsMap.entries
            .filter { it.key in fallbackPackages }
            .mapNotNull { (_, stat) -> stat.lastTimeUsed.takeIf { it in dayStart..dayEnd } }
            .maxOrNull()

        val firstUsed = listOfNotNull(summary.firstUsedAtMillis, firstFallbackTs).minOrNull()
        val lastUsed = listOfNotNull(summary.lastUsedAtMillis, lastFallbackTs).maxOrNull()

        val longestAppName = overallLongestPkg?.let { pkg ->
            records.firstOrNull { it.packageName == pkg }?.appName ?: resolveAppLabel(pm, pkg)
        }

        val meta = DailyTrackingMeta(
            dateKey = dateKey,
            firstUsedAtMillis = firstUsed,
            lastUsedAtMillis = lastUsed,
            usedFallbackPackages = fallbackPackages,
            totalLaunches = totalLaunches,
            longestSessionMinutes = overallLongestMin,
            longestSessionAppName = longestAppName,
            launchCountReliable = records.isNotEmpty() && fallbackPackages.size < records.size
        )

        return CollectedDayUsage(
            dateKey = dateKey,
            apps = records,
            longSessionsCount = summary.longSessionsCount,
            rapidReopensCount = summary.rapidReopensCount,
            focusWindowMinutes = summary.focusWindowMinutes,
            lateNightMinutes = summary.lateNightMinutes,
            sessions = summary.sessions.sortedByDescending { it.startMillis },
            meta = meta
        )
    }

    /**
     * Computes accurate foreground/background sessions from raw [RawUsageEvent] items:
     * - Tracks active activities per package so intra-app activity switches never split or truncate sessions.
     * - Handles cross-midnight sessions started within the lookback window by clamping strictly to [dayStart, dayEnd].
     * - Closes all active sessions on screen-off / keyguard / shutdown events.
     * - Flushes still-open foreground sessions at [dayEnd] (flagged as `ongoing` on the current day).
     * - Splits duration accurately across focus and late-night hour windows.
     */
    fun processUsageEvents(
        events: List<RawUsageEvent>,
        dateKey: String,
        dayStart: Long,
        dayEnd: Long,
        focusStartHour: Int,
        focusEndHour: Int,
        bedtimeHour: Int,
        isCurrentDay: Boolean,
        appLabelProvider: (String) -> String = { it.substringAfterLast('.').replaceFirstChar { c -> c.uppercase() } }
    ): ProcessedSessionSummary {
        val sorted = events.sortedBy { it.timeStamp }

        val activeActivities = mutableMapOf<String, MutableSet<String>>()
        val packageSessionStart = mutableMapOf<String, Long>()
        val packageHadLaunchInDay = mutableMapOf<String, Boolean>()
        val lastClosed = mutableMapOf<String, Long>()

        val totalMs = mutableMapOf<String, Long>()
        val launches = mutableMapOf<String, Int>()
        val longestMs = mutableMapOf<String, Long>()
        val sessions = mutableListOf<AppUsageSession>()

        var longSessions = 0
        var rapidReopens = 0
        var focusMs = 0L
        var lateNightMs = 0L
        var firstUsed: Long? = null
        var lastUsed: Long? = null
        var overallLongestMs = 0L
        var overallLongestPkg: String? = null

        fun closePackageSession(pkg: String, rawEnd: Long, ongoing: Boolean) {
            val rawStart = packageSessionStart.remove(pkg) ?: return
            activeActivities.remove(pkg)

            val clampedStart = max(rawStart, dayStart)
            val clampedEnd = min(rawEnd, dayEnd)
            if (clampedEnd <= clampedStart) return

            val duration = (clampedEnd - clampedStart).coerceIn(0L, MAX_SINGLE_SESSION_MS)
            if (duration < MIN_SESSION_MS) return

            totalMs[pkg] = (totalMs[pkg] ?: 0L) + duration
            longestMs[pkg] = max(longestMs[pkg] ?: 0L, duration)
            if (duration > overallLongestMs) {
                overallLongestMs = duration
                overallLongestPkg = pkg
            }
            lastClosed[pkg] = clampedEnd

            if (firstUsed == null || clampedStart < firstUsed!!) firstUsed = clampedStart
            if (lastUsed == null || clampedEnd > lastUsed!!) lastUsed = clampedEnd

            if (duration >= LONG_SESSION_THRESHOLD_MS) {
                longSessions++
            }

            val windowSplit = splitDurationByWindows(
                startMs = clampedStart,
                endMs = clampedStart + duration,
                focusStartHour = focusStartHour,
                focusEndHour = focusEndHour,
                bedtimeHour = bedtimeHour
            )
            focusMs += windowSplit.first
            lateNightMs += windowSplit.second

            val durationMinutes = (duration / 60_000.0).roundToInt()
            if (durationMinutes >= 1) {
                sessions.add(
                    AppUsageSession(
                        dateKey = dateKey,
                        packageName = pkg,
                        appName = appLabelProvider(pkg),
                        startMillis = clampedStart,
                        endMillis = clampedEnd,
                        durationMinutes = durationMinutes,
                        ongoing = ongoing
                    )
                )
            }
        }

        fun closeAllActive(atTimestamp: Long, ongoing: Boolean) {
            val openPackages = packageSessionStart.keys.toList()
            openPackages.forEach { pkg ->
                closePackageSession(pkg, atTimestamp, ongoing = ongoing)
            }
        }

        for (ev in sorted) {
            val pkg = ev.packageName
            val ts = ev.timeStamp
            val activityKey = ev.className?.takeIf { it.isNotBlank() } ?: "__default__"

            when (ev.eventType) {
                EVENT_MOVE_TO_FOREGROUND -> {
                    val acts = activeActivities.getOrPut(pkg) { mutableSetOf() }
                    val wasInBackground = pkg !in packageSessionStart
                    acts.add(activityKey)

                    if (wasInBackground) {
                        packageSessionStart[pkg] = ts
                        if (ts >= dayStart) {
                            launches[pkg] = (launches[pkg] ?: 0) + 1
                            packageHadLaunchInDay[pkg] = true
                            val prevClose = lastClosed[pkg]
                            if (prevClose != null && (ts - prevClose) in RAPID_REOPEN_MIN_MS..RAPID_REOPEN_MAX_MS) {
                                rapidReopens++
                            }
                        }
                    } else if (ts >= dayStart && packageHadLaunchInDay[pkg] != true) {
                        // Cross-midnight continuation — active at midnight, count as 1 active occurrence only if needed.
                        packageHadLaunchInDay[pkg] = true
                    }
                }

                EVENT_MOVE_TO_BACKGROUND,
                EVENT_ACTIVITY_STOPPED,
                EVENT_ACTIVITY_DESTROYED -> {
                    val acts = activeActivities[pkg] ?: continue
                    acts.remove(activityKey)
                    if (acts.isEmpty()) {
                        closePackageSession(pkg, ts, ongoing = false)
                    }
                }

                EVENT_SCREEN_NON_INTERACTIVE,
                EVENT_KEYGUARD_SHOWN,
                EVENT_DEVICE_SHUTDOWN -> {
                    closeAllActive(ts, ongoing = false)
                }
            }
        }

        // Flush any apps still open when data collection runs (or at end of past day).
        closeAllActive(dayEnd, ongoing = isCurrentDay)

        // Ensure every package with recorded event usage inside the day has at least 1 launch count
        // if its session carried over midnight.
        totalMs.keys.forEach { pkg ->
            if ((totalMs[pkg] ?: 0L) >= MIN_SESSION_MS && (launches[pkg] ?: 0) == 0) {
                launches[pkg] = 1
            }
        }

        return ProcessedSessionSummary(
            totalMsByPackage = totalMs,
            launchesByPackage = launches,
            longestSessionMsByPackage = longestMs,
            sessions = sessions,
            longSessionsCount = longSessions,
            rapidReopensCount = rapidReopens,
            focusWindowMinutes = (focusMs / 60_000.0).roundToInt(),
            lateNightMinutes = (lateNightMs / 60_000.0).roundToInt(),
            firstUsedAtMillis = firstUsed,
            lastUsedAtMillis = lastUsed,
            longestSessionMinutes = (overallLongestMs / 60_000.0).roundToInt(),
            longestSessionPackage = overallLongestPkg
        )
    }

    /**
     * Computes DST-safe local midnight bounds `[dayStart, dayEnd]` for `daysAgo`.
     */
    fun dayBoundsMillis(daysAgo: Int, nowMillis: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStart = cal.timeInMillis
        val dayEnd = if (daysAgo == 0) {
            nowMillis
        } else {
            cal.add(Calendar.DAY_OF_YEAR, 1)
            cal.timeInMillis - 1L
        }
        return dayStart to dayEnd
    }

    /**
     * Splits a session interval accurately across hour boundaries into (focusWindowMs, lateNightMs).
     */
    private fun splitDurationByWindows(
        startMs: Long,
        endMs: Long,
        focusStartHour: Int,
        focusEndHour: Int,
        bedtimeHour: Int
    ): Pair<Long, Long> {
        if (endMs <= startMs) return 0L to 0L
        var focusMs = 0L
        var lateNightMs = 0L
        var cursor = startMs
        val cal = Calendar.getInstance()

        while (cursor < endMs) {
            cal.timeInMillis = cursor
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.add(Calendar.HOUR_OF_DAY, 1)
            val nextHourBoundary = min(cal.timeInMillis, endMs)
            val slice = (nextHourBoundary - cursor).coerceAtLeast(0L)

            val inFocus = if (focusStartHour <= focusEndHour) {
                hour in focusStartHour until focusEndHour
            } else {
                hour >= focusStartHour || hour < focusEndHour
            }
            if (inFocus) focusMs += slice
            if (hour >= bedtimeHour || hour < 5) lateNightMs += slice

            cursor = nextHourBoundary
            if (slice == 0L) break
        }
        return focusMs to lateNightMs
    }

    private fun resolveHomeLauncherPackages(pm: PackageManager): Set<String> = runCatching {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        pm.queryIntentActivities(intent, 0).mapNotNull { it.activityInfo?.packageName }.toSet()
    }.getOrDefault(emptySet())

    private fun isSystemNoise(pkg: String, homePackages: Set<String>): Boolean {
        if (pkg in homePackages) return true
        val lower = pkg.lowercase()
        val exactIgnored = setOf(
            "com.android.systemui",
            "android",
            "com.google.android.permissioncontroller",
            "com.android.permissioncontroller",
            "com.google.android.settings.intelligence"
        )
        if (lower in exactIgnored) return true
        return lower.contains(".launcher") || lower.contains(".inputmethod")
    }

    private fun resolveAppLabel(pm: PackageManager, pkg: String): String = try {
        val info = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(info).toString().take(80)
    } catch (_: Exception) {
        pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }.take(80)
    }

    fun classifyApp(pm: PackageManager, packageName: String, appName: String): AppCategory {
        val text = "${packageName.lowercase()} ${appName.lowercase()}"

        if (listOf("duolingo", "khan", "coursera", "udemy", "quizlet", "anki", "classroom", "canvas", "school", "study", "kindle", "wikipedia", "dictionary", "learn", "edureka", "byju").any { it in text }) {
            return AppCategory.EDUCATIONAL
        }
        if (listOf("docs", "sheets", "slides", "office", "word", "excel", "notion", "slack", "teams", "zoom", "meet", "calendar", "gmail", "outlook", "drive", "keep", "todo", "trello", "jira", "github", "notes", "pdf", "calculator").any { it in text }) {
            return AppCategory.PRODUCTIVITY
        }
        if (listOf("instagram", "facebook", "twitter", "x.android", "snapchat", "tiktok", "reddit", "whatsapp", "telegram", "discord", "linkedin", "threads", "pinterest", "messenger", "wechat").any { it in text }) {
            return AppCategory.SOCIAL_MEDIA
        }
        if (listOf("youtube", "netflix", "disney", "hulu", "primevideo", "spotify", "twitch", "soundcloud", "music", "podcast", "vlc", "hotstar", "crunchyroll", "browser", "chrome").any { it in text }) {
            return AppCategory.ENTERTAINMENT
        }
        if (listOf("game", "pubg", "fortnite", "roblox", "minecraft", "clash", "brawl", "genshin", "freefire", "codm", "chess", "candy", "supercell", "unity").any { it in text }) {
            return AppCategory.GAMING
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val cat = runCatching { pm.getApplicationInfo(packageName, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
            return when (cat) {
                ApplicationInfo.CATEGORY_GAME -> AppCategory.GAMING
                ApplicationInfo.CATEGORY_SOCIAL -> AppCategory.SOCIAL_MEDIA
                ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_AUDIO -> AppCategory.ENTERTAINMENT
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_NEWS -> AppCategory.EDUCATIONAL
                else -> AppCategory.OTHER
            }
        }
        return AppCategory.OTHER
    }
}
