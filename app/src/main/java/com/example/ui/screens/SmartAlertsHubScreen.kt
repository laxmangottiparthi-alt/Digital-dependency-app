package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.alerts.AlertCategory
import com.example.alerts.AppAlertOverride
import com.example.alerts.NotificationHistoryEntry
import com.example.alerts.RoutineAlarmScheduler
import com.example.alerts.RoutineReminder
import com.example.alerts.SmartAlertsConfig
import com.example.alerts.SmartAlertsStore
import com.example.alerts.UsageMonitorWorker
import com.example.blocking.AppLimitRule
import com.example.blocking.BlockingConfig
import com.example.domain.BalanceAnalytics
import com.example.notifications.ReminderScheduler
import com.example.ui.components.AppIconImage
import com.example.ui.components.BalanceCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeatureIconBadge
import com.example.ui.components.PageHeader
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.DependencyUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class SmartAlertsTab(val label: String) {
    OVERVIEW("Alerts"),
    APP_LIMITS("App Limits"),
    ROUTINE("Routine"),
    HISTORY("History"),
    SETTINGS("Settings")
}

@Composable
fun SmartAlertsHubScreen(
    state: DependencyUiState,
    alertsConfig: SmartAlertsConfig,
    routines: List<RoutineReminder>,
    history: List<NotificationHistoryEntry>,
    blockingConfig: BlockingConfig,
    initialTab: SmartAlertsTab = SmartAlertsTab.OVERVIEW,
    onBack: () -> Unit,
    onUpsertAppLimit: (AppLimitRule) -> Unit,
    onOpenPermissionSetup: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var notifGranted by remember { mutableStateOf(ReminderScheduler.hasNotificationPermission(context)) }
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
        onShowMessage(if (granted) "Notification permission granted." else "Enable notifications in Android Settings to receive alerts.")
    }

    val requestNotif: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ReminderScheduler.hasNotificationPermission(context)) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notifGranted = true
        }
    }

    BackHandler(onBack = onBack)

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("smart_alerts_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text(
                text = "Smart Alerts & Reminders",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val unread = history.count { !it.isRead }
            if (unread > 0 && activeTab != SmartAlertsTab.HISTORY) {
                Surface(
                    onClick = { activeTab = SmartAlertsTab.HISTORY },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Text(
                        text = "$unread new",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        val selectedIndex = SmartAlertsTab.entries.indexOf(activeTab).coerceAtLeast(0)
        PrimaryScrollableTabRow(selectedTabIndex = selectedIndex, edgePadding = 16.dp) {
            SmartAlertsTab.entries.forEach { tab ->
                Tab(
                    selected = tab == activeTab,
                    onClick = { activeTab = tab },
                    text = {
                        Text(
                            text = if (tab == SmartAlertsTab.HISTORY) {
                                val u = history.count { !it.isRead }
                                if (u > 0) "History ($u)" else tab.label
                            } else tab.label,
                            maxLines = 1
                        )
                    },
                    modifier = Modifier.testTag("alerts_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (activeTab) {
            SmartAlertsTab.OVERVIEW -> SmartAlertsOverviewTab(
                state = state,
                config = alertsConfig,
                notifGranted = notifGranted,
                routinesCount = routines.count { it.enabled },
                onRequestNotif = requestNotif,
                onOpenPermissionSetup = onOpenPermissionSetup,
                onOpenTab = { activeTab = it },
                onUpdateConfig = { transform ->
                    val updated = SmartAlertsStore.updateConfig(context, transform)
                    RoutineAlarmScheduler.rescheduleAll(context)
                    if (updated.masterEnabled) {
                        UsageMonitorWorker.evaluateAndNotify(context, state.todayApps, state.yesterdayTotalMinutes)
                    }
                },
                onShowMessage = onShowMessage
            )

            SmartAlertsTab.APP_LIMITS -> AppUsageAlertsTab(
                state = state,
                config = alertsConfig,
                blockingConfig = blockingConfig,
                onUpsertAppLimit = { rule ->
                    onUpsertAppLimit(rule)
                    UsageMonitorWorker.evaluateAndNotify(context, state.todayApps, state.yesterdayTotalMinutes)
                },
                onUpdateOverride = { override ->
                    SmartAlertsStore.updateConfig(context) { cfg ->
                        cfg.copy(appOverrides = cfg.appOverrides + (override.packageName to override))
                    }
                }
            )

            SmartAlertsTab.ROUTINE -> DailyRoutineSection(
                routines = routines,
                config = alertsConfig,
                onSaveRoutine = { routine ->
                    SmartAlertsStore.upsertRoutine(context, routine)
                    RoutineAlarmScheduler.scheduleRoutine(context, routine)
                    onShowMessage("${routine.title} saved for ${routine.formattedTime()}.")
                },
                onDeleteRoutine = { id ->
                    RoutineAlarmScheduler.cancelRoutine(context, id)
                    SmartAlertsStore.deleteRoutine(context, id)
                    onShowMessage("Reminder deleted.")
                },
                onToggleCompleted = { id, done ->
                    SmartAlertsStore.setRoutineCompletedToday(context, id, done)
                },
                onSnoozeRoutine = { routine ->
                    RoutineAlarmScheduler.scheduleSnooze(
                        context = context,
                        title = routine.title,
                        body = routine.message,
                        category = AlertCategory.ROUTINE,
                        routineId = routine.id,
                        snoozeMinutes = alertsConfig.snoozeMinutes
                    )
                    onShowMessage("${routine.title} snoozed for ${alertsConfig.snoozeMinutes} min.")
                }
            )

            SmartAlertsTab.HISTORY -> NotificationHistorySection(
                history = history,
                onMarkRead = { id -> SmartAlertsStore.markHistoryRead(context, id) },
                onMarkAllRead = {
                    SmartAlertsStore.markAllHistoryRead(context)
                    onShowMessage("All notifications marked as read.")
                },
                onClearAll = {
                    SmartAlertsStore.clearHistory(context)
                    onShowMessage("Notification history cleared.")
                }
            )

            SmartAlertsTab.SETTINGS -> AlertSettingsSection(
                config = alertsConfig,
                notifGranted = notifGranted,
                onRequestNotif = requestNotif,
                onUpdateConfig = { transform ->
                    val updated = SmartAlertsStore.updateConfig(context, transform)
                    RoutineAlarmScheduler.rescheduleAll(context)
                    updated
                },
                onResetDefaults = {
                    SmartAlertsStore.resetToDefaults(context)
                    RoutineAlarmScheduler.rescheduleAll(context)
                    onShowMessage("Smart Alerts & Reminders reset to defaults.")
                },
                onShowMessage = onShowMessage
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartAlertsOverviewTab(
    state: DependencyUiState,
    config: SmartAlertsConfig,
    notifGranted: Boolean,
    routinesCount: Int,
    onRequestNotif: () -> Unit,
    onOpenPermissionSetup: () -> Unit,
    onOpenTab: (SmartAlertsTab) -> Unit,
    onUpdateConfig: ((SmartAlertsConfig) -> SmartAlertsConfig) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val ext = BalanceTheme.extended
    val targetMin = config.totalTargetMinutes.coerceAtLeast(30)
    val usedMin = state.todayTotalMinutes
    val pct = ((usedMin * 100f) / targetMin).roundToInt()
    val progress = (usedMin.toFloat() / targetMin.toFloat()).coerceIn(0f, 1f)
    val delta = state.patterns.dailyChangePercent

    val liveFeedback = remember(state.todayApps, state.yesterdayTotalMinutes, config.totalTargetMinutes) {
        buildList {
            UsageMonitorWorker.buildDailyFeedbackCopy(
                state.todayApps, usedMin, state.yesterdayTotalMinutes, targetMin
            )?.let { add(it) }
            state.suggestions.take(3).forEach { add(it.title to it.body) }
        }.distinctBy { it.first }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "INTELLIGENT MONITORING",
                title = "Stay ahead of distractions",
                subtitle = "Automatic threshold warnings, routine nudges, sound alerts, and break reminders.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                BalanceCard(
                    modifier = Modifier.widthIn(max = 680.dp),
                    containerColor = ext.entertainmentBg,
                    borderColor = ext.entertainmentColor.copy(alpha = 0.4f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notification permission needed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Allow notifications so usage alerts and meal/sleep reminders can chime.", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = onRequestNotif, modifier = Modifier.testTag("alerts_grant_notif_btn")) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        if (!state.hasUsagePermission) {
            item {
                BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Usage Access needed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Grant Usage Access to monitor app limits and continuous-use breaks.", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = onOpenPermissionSetup) {
                            Text("Grant")
                        }
                    }
                }
            }
        }

        // Master Toggle
        item {
            BalanceCard(
                modifier = Modifier.widthIn(max = 680.dp),
                containerColor = if (config.masterEnabled) ext.softPanelBg else MaterialTheme.colorScheme.surfaceVariant,
                borderColor = if (config.masterEnabled) ext.softPanelBorder else MaterialTheme.colorScheme.outline
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FeatureIconBadge(
                            icon = if (config.masterEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            tint = if (config.masterEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            backgroundColor = if (config.masterEnabled) ext.violetBg else MaterialTheme.colorScheme.surface
                        )
                        Column {
                            Text("Smart Alerts system", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Text(
                                if (config.masterEnabled) "Active · $routinesCount routine(s) scheduled" else "Paused — no alerts will fire",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = config.masterEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateConfig { it.copy(masterEnabled = enabled) }
                            onShowMessage(if (enabled) "Smart Alerts enabled." else "Smart Alerts paused.")
                        },
                        modifier = Modifier.testTag("alerts_master_switch")
                    )
                }
            }
        }

        // Total Screen Time Alerts Card
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        EyebrowText("TOTAL SCREEN TIME")
                        Text(
                            "${BalanceAnalytics.formatMinutes(usedMin)} / ${BalanceAnalytics.formatMinutes(targetMin)} ($pct%)",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            delta?.let { d -> if (d > 0) "+$d% vs yesterday" else "$d% vs yesterday" }
                                ?: "Yesterday: ${BalanceAnalytics.formatMinutes(state.yesterdayTotalMinutes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = config.totalScreenTimeAlertsEnabled,
                        onCheckedChange = { on -> onUpdateConfig { it.copy(totalScreenTimeAlertsEnabled = on) } }
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    color = when {
                        pct >= 100 -> MaterialTheme.colorScheme.error
                        pct >= 80 -> ext.entertainmentColor
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text("Warning thresholds", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(50, 75, 80, 90, 100).forEach { th ->
                        val active = th in config.totalThresholds
                        FilterChip(
                            selected = active,
                            onClick = {
                                onUpdateConfig { c ->
                                    val next = if (active) c.totalThresholds - th else (c.totalThresholds + th).sorted()
                                    c.copy(totalThresholds = next.ifEmpty { listOf(100) })
                                }
                            },
                            label = { Text("$th%") }
                        )
                    }
                }
            }
        }

        // Break Reminders Card
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FeatureIconBadge(
                            icon = Icons.Rounded.SelfImprovement,
                            tint = ext.learningColor,
                            backgroundColor = ext.learningBg,
                            size = 40.dp
                        )
                        Column {
                            EyebrowText("BREAK REMINDERS")
                            Text("Every ${config.breakIntervalMinutes}m continuous use", style = MaterialTheme.typography.titleMedium)
                            Text("Suggests a ${config.breakDurationMinutes}-min eye & movement rest.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(
                        checked = config.breakRemindersEnabled,
                        onCheckedChange = { on -> onUpdateConfig { it.copy(breakRemindersEnabled = on) } }
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 45, 60, 90).forEach { interval ->
                        FilterChip(
                            selected = config.breakIntervalMinutes == interval,
                            onClick = { onUpdateConfig { it.copy(breakIntervalMinutes = interval) } },
                            label = { Text("${interval}m") }
                        )
                    }
                }
            }
        }

        // Quick navigation tiles
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickNavCard(
                    icon = Icons.Rounded.Alarm,
                    title = "Daily Routine",
                    subtitle = "$routinesCount active",
                    onClick = { onOpenTab(SmartAlertsTab.ROUTINE) },
                    modifier = Modifier.weight(1f)
                )
                QuickNavCard(
                    icon = Icons.Rounded.Timer,
                    title = "App Limits",
                    subtitle = "50 / 80 / 100%",
                    onClick = { onOpenTab(SmartAlertsTab.APP_LIMITS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickNavCard(
                    icon = Icons.Rounded.History,
                    title = "History",
                    subtitle = "View & clear",
                    onClick = { onOpenTab(SmartAlertsTab.HISTORY) },
                    modifier = Modifier.weight(1f)
                )
                QuickNavCard(
                    icon = Icons.Rounded.Settings,
                    title = "Alert Settings",
                    subtitle = "Sound & quiet hrs",
                    onClick = { onOpenTab(SmartAlertsTab.SETTINGS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Personalized Smart Feedback
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    EyebrowText("PERSONALIZED SMART FEEDBACK")
                }
                Spacer(Modifier.height(8.dp))
                if (liveFeedback.isEmpty()) {
                    Text(
                        "Record or sync today's usage to receive personalized feedback based on your real statistics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        liveFeedback.forEach { (title, body) ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Note: Background usage checks run every ~15 minutes via Android WorkManager to save battery and follow Android background limits.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun QuickNavCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppUsageAlertsTab(
    state: DependencyUiState,
    config: SmartAlertsConfig,
    blockingConfig: BlockingConfig,
    onUpsertAppLimit: (AppLimitRule) -> Unit,
    onUpdateOverride: (AppAlertOverride) -> Unit
) {
    var editingPkg by remember { mutableStateOf<Pair<String, String>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "APP USAGE ALERTS",
                title = "Per-app limits & warnings",
                subtitle = "Set daily limits and customize 50%, 80%, and 100% alerts for each app.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        if (state.todayApps.isEmpty()) {
            item {
                BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Text(
                        "No apps tracked today yet. Grant Usage Access or add an app in the Apps tab to configure alerts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.todayApps, key = { it.packageName }) { app ->
                val rule = blockingConfig.appLimits[app.packageName]
                val limitMin = rule?.dailyLimitMinutes ?: 0
                val usedMin = app.minutes.toInt()
                val alertsOn = config.isAppAlertEnabled(app.packageName)
                val thresholds = config.thresholdsForApp(app.packageName)
                val progress = if (limitMin > 0) (usedMin.toFloat() / limitMin.toFloat()).coerceIn(0f, 1f) else 0f

                BalanceCard(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .clickable { editingPkg = app.packageName to app.appName },
                    contentPadding = 14.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppIconImage(packageName = app.packageName, appName = app.appName, size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (limitMin > 0) {
                                    "${BalanceAnalytics.formatMinutes(usedMin)} of ${BalanceAnalytics.formatMinutes(limitMin)} · ${thresholds.joinToString("/")}%"
                                } else {
                                    "${BalanceAnalytics.formatMinutes(usedMin)} today · Tap to set limit"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = alertsOn && limitMin > 0,
                            onCheckedChange = { enabled ->
                                if (limitMin <= 0 && enabled) {
                                    editingPkg = app.packageName to app.appName
                                } else {
                                    onUpdateOverride(
                                        (config.appOverrides[app.packageName] ?: AppAlertOverride(app.packageName))
                                            .copy(alertsEnabled = enabled)
                                    )
                                }
                            }
                        )
                    }
                    if (limitMin > 0) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(7.dp)),
                            color = when {
                                progress >= 1f -> MaterialTheme.colorScheme.error
                                progress >= 0.8f -> BalanceTheme.extended.entertainmentColor
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }
            }
        }
    }

    editingPkg?.let { (pkg, name) ->
        val existingRule = blockingConfig.appLimits[pkg]
        val existingOv = config.appOverrides[pkg]
        var limitSlider by remember(pkg) {
            mutableFloatStateOf((existingRule?.dailyLimitMinutes?.takeIf { it > 0 } ?: 60).toFloat())
        }
        var selectedThresholds by remember(pkg) {
            mutableStateOf(
                existingOv?.customThresholds?.takeIf { it.isNotEmpty() } ?: config.defaultAppThresholds
            )
        }
        AlertDialog(
            onDismissRequest = { editingPkg = null },
            title = { Text("Alert limit for $name") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Daily limit: ${limitSlider.roundToInt()} min", style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = limitSlider,
                        onValueChange = { limitSlider = it },
                        valueRange = 15f..300f,
                        steps = 18
                    )
                    Text("Notify at thresholds:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(50, 75, 80, 100).forEach { th ->
                            val isSel = th in selectedThresholds
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    selectedThresholds = if (isSel) (selectedThresholds - th).ifEmpty { listOf(100) }
                                    else (selectedThresholds + th).sorted()
                                },
                                label = { Text("$th%") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mins = limitSlider.roundToInt().coerceIn(5, 720)
                    onUpsertAppLimit(
                        (existingRule ?: AppLimitRule(packageName = pkg, appName = name)).copy(
                            dailyLimitMinutes = mins
                        )
                    )
                    onUpdateOverride(
                        AppAlertOverride(
                            packageName = pkg,
                            alertsEnabled = true,
                            customThresholds = selectedThresholds
                        )
                    )
                    editingPkg = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingPkg = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationHistorySection(
    history: List<NotificationHistoryEntry>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit
) {
    var filterCat by remember { mutableStateOf<AlertCategory?>(null) }
    val fmt = remember { SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()) }
    val visible = remember(history, filterCat) {
        if (filterCat == null) history else history.filter { it.category == filterCat }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    EyebrowText("NOTIFICATION LOG")
                    Text("History", style = MaterialTheme.typography.headlineMedium)
                }
                Row {
                    IconButton(onClick = onMarkAllRead, enabled = history.any { !it.isRead }) {
                        Icon(Icons.Rounded.DoneAll, contentDescription = "Mark all read")
                    }
                    IconButton(onClick = onClearAll, enabled = history.isNotEmpty()) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear history")
                    }
                }
            }
        }

        item {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = filterCat == null,
                    onClick = { filterCat = null },
                    label = { Text("All (${history.size})") }
                )
                listOf(
                    AlertCategory.APP_LIMIT,
                    AlertCategory.TOTAL_SCREEN_TIME,
                    AlertCategory.ROUTINE,
                    AlertCategory.BREAK
                ).forEach { cat ->
                    FilterChip(
                        selected = filterCat == cat,
                        onClick = { filterCat = if (filterCat == cat) null else cat },
                        label = { Text(cat.label) }
                    )
                }
            }
        }

        if (visible.isEmpty()) {
            item {
                BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Text(
                        "No notifications recorded yet. Alerts, routine reminders, and break nudges will appear here automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(visible, key = { it.id }) { entry ->
                BalanceCard(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .clickable { onMarkRead(entry.id) },
                    containerColor = if (entry.isRead) MaterialTheme.colorScheme.surface else BalanceTheme.extended.softPanelBg,
                    contentPadding = 14.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            entry.category.label.uppercase(Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                fmt.format(Date(entry.timestampMillis)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!entry.isRead) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = "Unread",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = if (entry.isRead) FontWeight.Medium else FontWeight.Bold)
                    Text(entry.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
