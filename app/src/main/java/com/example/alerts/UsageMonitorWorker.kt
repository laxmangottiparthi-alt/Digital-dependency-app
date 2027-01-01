package com.example.alerts

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.blocking.BlockingStore
import com.example.data.model.AppCategory
import com.example.data.model.AppUsageRecord
import com.example.domain.BalanceAnalytics
import com.example.usage.UsageStatsCollector
import java.util.concurrent.TimeUnit

class UsageMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val config = SmartAlertsStore.getConfig(applicationContext)
            if (!config.masterEnabled) return Result.success()
            if (!UsageStatsCollector.hasUsageAccess(applicationContext)) return Result.success()

            val today = UsageStatsCollector.collectForDay(
                context = applicationContext,
                daysAgo = 0,
                categoryOverrides = emptyMap(),
                focusStartHour = 9,
                focusEndHour = 17,
                bedtimeHour = 22
            ) ?: return Result.success()
            val yesterday = UsageStatsCollector.collectForDay(
                context = applicationContext,
                daysAgo = 1,
                categoryOverrides = emptyMap(),
                focusStartHour = 9,
                focusEndHour = 17,
                bedtimeHour = 22
            )
            BlockingStore.updateTodayUsageCache(
                applicationContext,
                today.apps.associate { it.packageName to it.minutes.toInt() }
            )
            val longestRecent = today.sessions
                .filter { System.currentTimeMillis() - it.endMillis <= 30 * 60_000L }
                .maxOfOrNull { it.durationMinutes } ?: 0
            evaluateAndNotify(
                context = applicationContext,
                todayApps = today.apps,
                yesterdayTotalMinutes = yesterday?.apps?.sumOf { it.minutes.toInt() } ?: 0,
                recentContinuousMinutes = longestRecent
            )
            Result.success()
        }.getOrElse {
            Result.success()
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "digital_dependency_usage_monitor"

        fun ensureScheduled(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<UsageMonitorWorker>(15, TimeUnit.MINUTES)
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniquePeriodicWork(
                        UNIQUE_WORK_NAME,
                        ExistingPeriodicWorkPolicy.KEEP,
                        request
                    )
            }
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(UNIQUE_WORK_NAME)
            }
        }

        /**
         * Immediate check invoked whenever the user refreshes usage stats or edits alert limits.
         */
        fun evaluateAndNotify(
            context: Context,
            todayApps: List<AppUsageRecord>,
            yesterdayTotalMinutes: Int,
            recentContinuousMinutes: Int = 0
        ) {
            val config = SmartAlertsStore.getConfig(context)
            if (!config.masterEnabled) return

            val todayKey = BalanceAnalytics.todayKey()
            val fired = SmartAlertsStore.getFiredKeysForDate(context, todayKey)
            val newlyFired = mutableListOf<String>()

            // 1. Total daily screen-time alerts (default 50% / 80% / 100%)
            val totalMinutes = todayApps.sumOf { it.minutes.toInt() }
            if (config.totalScreenTimeAlertsEnabled && totalMinutes > 0) {
                val totalKeyPrefix = "total"
                val pct = ThresholdEvaluator.highestNewThreshold(
                    usedMinutes = totalMinutes,
                    limitMinutes = config.totalTargetMinutes,
                    thresholds = config.totalThresholds,
                    alreadyFiredKeys = fired,
                    keyPrefix = totalKeyPrefix
                )
                if (pct != null) {
                    val formatted = BalanceAnalytics.formatMinutes(totalMinutes)
                    val targetFormatted = BalanceAnalytics.formatMinutes(config.totalTargetMinutes)
                    val title = when {
                        pct >= 100 -> "Daily screen-time target reached ($pct%)"
                        pct >= 80 -> "Strong warning: $pct% of daily target"
                        else -> "Screen-time check-in ($pct%)"
                    }
                    val body = when {
                        pct >= 100 -> "You have spent $formatted on your mobile today (target $targetFormatted). Consider reducing unnecessary screen time."
                        pct >= 80 -> "You've reached $formatted of your $targetFormatted goal today. A short break can help reset your focus."
                        else -> "You're halfway through today's target at $formatted. Great moment for a quick posture & eye break."
                    }
                    SmartNotificationManager.deliverAlert(
                        context = context,
                        category = AlertCategory.TOTAL_SCREEN_TIME,
                        title = title,
                        body = body
                    )
                    config.totalThresholds.filter { it <= pct }.forEach { newlyFired.add("$totalKeyPrefix:$it") }
                }
            }

            // 2. Per-app usage limit alerts (configured via BlockingStore app limits)
            if (config.appAlertsEnabled) {
                val limits = BlockingStore.getConfig(context).appLimits
                todayApps.forEach { app ->
                    val rule = limits[app.packageName] ?: return@forEach
                    val limitMin = rule.dailyLimitMinutes
                    if (limitMin <= 0 || !config.isAppAlertEnabled(app.packageName)) return@forEach
                    val usedMin = app.minutes.toInt()
                    val prefix = "app:${app.packageName}"
                    val thresholds = config.thresholdsForApp(app.packageName)
                    val pct = ThresholdEvaluator.highestNewThreshold(
                        usedMinutes = usedMin,
                        limitMinutes = limitMin,
                        thresholds = thresholds,
                        alreadyFiredKeys = fired,
                        keyPrefix = prefix
                    )
                    if (pct != null) {
                        val soundOverride = config.appOverrides[app.packageName]?.soundOption
                        val (title, body) = buildAppAlertCopy(app.appName, app.resolvedCategory(), usedMin, limitMin, pct)
                        SmartNotificationManager.deliverAlert(
                            context = context,
                            category = AlertCategory.APP_LIMIT,
                            title = title,
                            body = body,
                            packageName = app.packageName,
                            soundOptionOverride = soundOverride
                        )
                        thresholds.filter { it <= pct }.forEach { newlyFired.add("$prefix:$it") }
                    }
                }
            }

            // 3. Automatic break reminder after continuous usage session
            if (config.breakRemindersEnabled &&
                recentContinuousMinutes >= config.breakIntervalMinutes &&
                SmartAlertsStore.canSendBreakReminder(context, config.breakIntervalMinutes)
            ) {
                SmartNotificationManager.deliverAlert(
                    context = context,
                    category = AlertCategory.BREAK,
                    title = "Time for a ${config.breakDurationMinutes}-minute break",
                    body = "You have been using your phone continuously for $recentContinuousMinutes minutes. Rest your eyes, stretch, and grab some water."
                )
                SmartAlertsStore.markBreakReminderSent(context)
            }

            // 4. Optional once-per-day personalized smart feedback notification
            if (config.smartFeedbackNotificationsEnabled &&
                totalMinutes >= 30 &&
                "feedback:daily" !in fired
            ) {
                val feedbackMsg = buildDailyFeedbackCopy(todayApps, totalMinutes, yesterdayTotalMinutes, config.totalTargetMinutes)
                if (feedbackMsg != null) {
                    SmartNotificationManager.deliverAlert(
                        context = context,
                        category = AlertCategory.FEEDBACK,
                        title = feedbackMsg.first,
                        body = feedbackMsg.second
                    )
                    newlyFired.add("feedback:daily")
                }
            }

            SmartAlertsStore.markKeysFired(context, newlyFired, todayKey)
        }

        private fun buildAppAlertCopy(
            appName: String,
            category: AppCategory,
            usedMinutes: Int,
            limitMinutes: Int,
            pct: Int
        ): Pair<String, String> {
            return when {
                pct >= 100 && category == AppCategory.GAMING ->
                    "You have reached your gaming time limit" to
                        "You've used $appName for $usedMinutes min today (limit $limitMinutes min). Take a break and spend some time away from your phone."
                pct >= 100 ->
                    "$appName daily limit reached ($pct%)" to
                        "You have used $appName for $usedMinutes minutes (limit $limitMinutes min). Consider taking a break."
                pct >= 80 ->
                    "$appName is approaching your limit ($pct%)" to
                        "Your $appName usage is at $usedMinutes of $limitMinutes min today. Wrap up when ready."
                else ->
                    "$appName usage check-in ($pct%)" to
                        "You have used $appName for $usedMinutes minutes today. Consider taking a brief pause."
            }
        }

        fun buildDailyFeedbackCopy(
            todayApps: List<AppUsageRecord>,
            todayTotal: Int,
            yesterdayTotal: Int,
            targetMinutes: Int
        ): Pair<String, String>? {
            if (todayTotal <= 0) return null
            val leisureMin = todayApps
                .filter {
                    val cat = it.resolvedCategory()
                    cat == AppCategory.ENTERTAINMENT || cat == AppCategory.SOCIAL_MEDIA || cat == AppCategory.GAMING
                }
                .sumOf { it.minutes.toInt() }
            val topApp = todayApps.maxByOrNull { it.minutes }

            return when {
                yesterdayTotal > 0 && todayTotal < (yesterdayTotal * 0.85).toInt() ->
                    "Great screen-time progress!" to
                        "You spent less time on your phone today (${BalanceAnalytics.formatMinutes(todayTotal)} vs ${BalanceAnalytics.formatMinutes(yesterdayTotal)} yesterday)."
                leisureMin > todayTotal * 0.6 && leisureMin >= 60 ->
                    "Entertainment share is high" to
                        "You are spending most of today's screen time on social/entertainment apps${topApp?.let { " (led by ${it.appName})" } ?: ""}. Consider focusing on your studies or a short offline break."
                todayTotal <= targetMinutes ->
                    "Healthy routine on track" to
                        "You are maintaining a healthy screen-time routine at ${BalanceAnalytics.formatMinutes(todayTotal)} of ${BalanceAnalytics.formatMinutes(targetMinutes)}."
                else ->
                    "Daily balance check-in" to
                        "You're at ${BalanceAnalytics.formatMinutes(todayTotal)} today. A quick screen-free reset can help keep the rest of your day intentional."
            }
        }
    }
}
