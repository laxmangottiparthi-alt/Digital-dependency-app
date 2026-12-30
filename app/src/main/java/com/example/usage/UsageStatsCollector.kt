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
import com.example.domain.BalanceAnalytics
import java.util.Calendar
import kotlin.math.max
import kotlin.math.roundToInt

data class CollectedDayUsage(
    val dateKey: String,
    val apps: List<AppUsageRecord>,
    val longSessionsCount: Int,
    val rapidReopensCount: Int,
    val focusWindowMinutes: Int,
    val lateNightMinutes: Int
)

object UsageStatsCollector {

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

    fun collectForDay(
        context: Context,
        daysAgo: Int,
        categoryOverrides: Map<String, AppCategory>,
        focusStartHour: Int,
        focusEndHour: Int,
        bedtimeHour: Int
    ): CollectedDayUsage? {
        if (!hasUsageAccess(context)) return null
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null

        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val dayStart = cal.timeInMillis
        val dayEnd = if (daysAgo == 0) {
            System.currentTimeMillis()
        } else {
            dayStart + 24L * 60L * 60L * 1000L - 1L
        }
        val dateKey = BalanceAnalytics.formatDateFromMillis(dayStart)

        val pm = context.packageManager
        val event = UsageEvents.Event()
        val activeStart = mutableMapOf<String, Long>()
        val lastClosed = mutableMapOf<String, Long>()
        val totalMs = mutableMapOf<String, Long>()
        val launches = mutableMapOf<String, Int>()
        val longestMs = mutableMapOf<String, Long>()
        var longSessions = 0
        var rapidReopens = 0
        var focusMs = 0L
        var lateNightMs = 0L

        try {
            val events = usm.queryEvents(dayStart, dayEnd)
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                if (pkg == context.packageName) continue

                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        activeStart[pkg] = event.timeStamp
                        launches[pkg] = (launches[pkg] ?: 0) + 1
                        val prevClose = lastClosed[pkg]
                        if (prevClose != null && event.timeStamp - prevClose in 1_000L..(15L * 60_000L)) {
                            rapidReopens++
                        }
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        val start = activeStart.remove(pkg) ?: continue
                        val duration = (event.timeStamp - start).coerceIn(0L, 6L * 60L * 60L * 1000L)
                        if (duration >= 10_000L) {
                            totalMs[pkg] = (totalMs[pkg] ?: 0L) + duration
                            longestMs[pkg] = max(longestMs[pkg] ?: 0L, duration)
                            lastClosed[pkg] = event.timeStamp
                            if (duration >= 45L * 60_000L) longSessions++

                            val hourCal = Calendar.getInstance().apply { timeInMillis = start }
                            val hour = hourCal.get(Calendar.HOUR_OF_DAY)
                            val inFocus = if (focusStartHour <= focusEndHour) {
                                hour in focusStartHour until focusEndHour
                            } else {
                                hour >= focusStartHour || hour < focusEndHour
                            }
                            if (inFocus) focusMs += duration
                            if (hour >= bedtimeHour || hour < 5) lateNightMs += duration
                        }
                    }
                }
            }
        } catch (_: SecurityException) {
            return null
        }

        // Supplement with queryUsageStats totals if events are sparse
        val statsMap = runCatching {
            usm.queryAndAggregateUsageStats(dayStart, dayEnd)
        }.getOrDefault(emptyMap())

        val packages = (totalMs.keys + statsMap.keys)
            .filter { it != context.packageName && !isSystemNoise(it) }
            .toSet()

        val records = packages.mapNotNull { pkg ->
            val eventMs = totalMs[pkg] ?: 0L
            val aggMs = statsMap[pkg]?.totalTimeInForeground ?: 0L
            val finalMs = max(eventMs, aggMs)
            val minutes = (finalMs / 60_000.0).roundToInt()
            if (minutes < 1) return@mapNotNull null

            val appName = resolveAppLabel(pm, pkg)
            val category = categoryOverrides[pkg] ?: classifyApp(pm, pkg, appName)
            val launchCount = launches[pkg] ?: 1
            val longestMin = ((longestMs[pkg] ?: finalMs) / 60_000.0).roundToInt().coerceAtMost(minutes)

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

        return CollectedDayUsage(
            dateKey = dateKey,
            apps = records,
            longSessionsCount = longSessions,
            rapidReopensCount = rapidReopens,
            focusWindowMinutes = (focusMs / 60_000.0).roundToInt(),
            lateNightMinutes = (lateNightMs / 60_000.0).roundToInt()
        )
    }

    private fun isSystemNoise(pkg: String): Boolean {
        val ignored = listOf("com.android.systemui", "android", "launcher", "trebuchet", "nexuslauncher")
        val lower = pkg.lowercase()
        return ignored.any { lower == it || lower.contains(".launcher") }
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
