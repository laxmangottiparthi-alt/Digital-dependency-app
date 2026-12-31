package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.blocking.AppLimitRule
import com.example.blocking.BlockingConfig
import com.example.blocking.ContentRuleId
import com.example.blocking.DistractionBlockerService
import com.example.blocking.RestrictionEvent
import com.example.blocking.SupportLevel
import com.example.data.model.AppUsageRecord
import com.example.domain.BalanceAnalytics
import com.example.focus.FocusLockManager
import com.example.ui.components.AppIconImage
import com.example.ui.components.BalanceCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeatureIconBadge
import com.example.ui.components.PageHeader
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.DependencyUiState
import com.example.usage.UsageStatsCollector
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockCenterScreen(
    state: DependencyUiState,
    config: BlockingConfig,
    events: List<RestrictionEvent>,
    accessibilityEnabled: Boolean,
    onToggleRule: (ContentRuleId, Boolean) -> Unit,
    onUpsertAppLimit: (AppLimitRule) -> Unit,
    onUpdateSchedule: (enabled: Boolean, startHour: Int, endHour: Int) -> Unit,
    onPauseRestrictions: (Int) -> Unit,
    onRefreshAccessibility: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = BalanceTheme.extended
    var showDisclosureDialog by remember { mutableStateOf(false) }
    var editingLimitApp by remember { mutableStateOf<AppUsageRecord?>(null) }

    val todayKey = BalanceAnalytics.todayKey()
    val todayEvents = remember(events, todayKey) { events.filter { it.dateKey == todayKey } }
    val isPaused = config.isPausedNow()
    val ytRules = remember { ContentRuleId.entries.filter { it.packageName == DistractionBlockerService.YOUTUBE_PKG } }
    val igRules = remember { ContentRuleId.entries.filter { it.packageName == DistractionBlockerService.INSTAGRAM_PKG } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "DISTRACTION BLOCKER",
                title = "Block & limits",
                subtitle = "Restrict distracting feeds like YouTube Shorts and Instagram Reels while keeping useful tools open.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        // Hero Accessibility Service status card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                if (accessibilityEnabled) {
                                    listOf(Color(0xFF0F766E), Color(0xFF2563EB))
                                } else {
                                    listOf(Color(0xFF5B21B6), Color(0xFF2563EB))
                                }
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (accessibilityEnabled) Icons.Rounded.CheckCircle else Icons.Rounded.AccessibilityNew,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        text = if (accessibilityEnabled) "Content Blocker Active" else "Enable Content Blocker",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (accessibilityEnabled) {
                                            "${todayEvents.size} distraction(s) blocked today"
                                        } else {
                                            "Optional Accessibility access for Shorts, Reels & app limits"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Privacy guarantee: checks only app/section structure. Never collects private messages, passwords, or personal content.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (accessibilityEnabled) {
                                        DistractionBlockerService.openAccessibilitySettings(context)
                                    } else {
                                        showDisclosureDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("block_accessibility_button")
                            ) {
                                Text(if (accessibilityEnabled) "Manage Access" else "Enable Blocker")
                            }
                            if (!accessibilityEnabled) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(FocusLockManager.createAppDetailsIntent(context))
                                        }
                                    },
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f))
                                ) {
                                    Text("App Info", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Temporary Override / Pause Strip
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp), contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle,
                            contentDescription = null,
                            tint = if (isPaused) ext.entertainmentColor else ext.productiveColor
                        )
                        Column {
                            Text(
                                text = if (isPaused) "Restrictions paused" else "Restrictions armed",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (isPaused) {
                                    "Resumes at ${UsageStatsCollector.formatTimeOfDay(config.pauseAllUntilMillis)}"
                                } else {
                                    "Temporarily pause anytime when you need flexibility."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = { onPauseRestrictions(15) },
                        label = { Text("Pause 15m") },
                        modifier = Modifier.testTag("block_pause_15m")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { onPauseRestrictions(30) },
                        label = { Text("Pause 30m") },
                        modifier = Modifier.testTag("block_pause_30m")
                    )
                    if (isPaused) {
                        FilterChip(
                            selected = true,
                            onClick = { onPauseRestrictions(0) },
                            label = { Text("Resume now") },
                            modifier = Modifier.testTag("block_resume_now")
                        )
                    }
                }
            }
        }

        // YouTube Restrictions Card
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeatureIconBadge(
                        icon = Icons.Rounded.VideoLibrary,
                        tint = Color(0xFFDC2626),
                        backgroundColor = Color(0xFFFEE2E2)
                    )
                    Column {
                        EyebrowText("YOUTUBE CONTROLS")
                        Text("YouTube restrictions", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Normal search and educational video playback remain open.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                ytRules.forEachIndexed { idx, rule ->
                    ContentRuleRow(
                        rule = rule,
                        checked = rule in config.enabledRules,
                        onToggle = { onToggleRule(rule, it) }
                    )
                    if (idx < ytRules.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }

        // Instagram Restrictions Card
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeatureIconBadge(
                        icon = Icons.Rounded.CameraAlt,
                        tint = Color(0xFFC026D3),
                        backgroundColor = Color(0xFFFAE8FF)
                    )
                    Column {
                        EyebrowText("INSTAGRAM CONTROLS")
                        Text("Instagram restrictions", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Direct messaging stays accessible unless complete block is on.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                igRules.forEachIndexed { idx, rule ->
                    ContentRuleRow(
                        rule = rule,
                        checked = rule in config.enabledRules,
                        onToggle = { onToggleRule(rule, it) }
                    )
                    if (idx < igRules.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    }
                }
            }
        }

        // Scheduled Blocking Card
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            EyebrowText("SCHEDULED PROTECTION")
                            Text("Active restriction hours", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (config.scheduleEnabled) {
                                    "Enforced ${config.scheduleStartHour}:00–${config.scheduleEndHour}:00"
                                } else {
                                    "Always active whenever toggles are on"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = config.scheduleEnabled,
                        onCheckedChange = {
                            onUpdateSchedule(it, config.scheduleStartHour, config.scheduleEndHour)
                        },
                        modifier = Modifier.testTag("block_schedule_switch")
                    )
                }
                if (config.scheduleEnabled) {
                    Spacer(Modifier.height(12.dp))
                    Text("Start hour: ${config.scheduleStartHour}:00", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = config.scheduleStartHour.toFloat(),
                        onValueChange = { onUpdateSchedule(true, it.roundToInt(), config.scheduleEndHour) },
                        valueRange = 0f..23f,
                        steps = 22
                    )
                    Text("End hour: ${config.scheduleEndHour}:00", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = config.scheduleEndHour.toFloat(),
                        onValueChange = { onUpdateSchedule(true, config.scheduleStartHour, it.roundToInt()) },
                        valueRange = 0f..23f,
                        steps = 22
                    )
                }
            }
        }

        // Individual App Limits & Blocks
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Block, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        EyebrowText("PER-APP LIMITS")
                        Text("Apps & daily usage limits", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Tap any app to set a daily limit, block it, or auto-pause during Focus.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                val apps = remember(state.todayApps) {
                    state.todayApps.filter { !it.manual }.take(12)
                }
                if (apps.isEmpty()) {
                    Text(
                        text = "Sync Usage Access to pick installed apps and set daily limits.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        apps.forEach { app ->
                            val rule = config.appLimits[app.packageName]
                            val used = app.minutes.toInt()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { editingLimitApp = app }
                                    .testTag("block_app_row_${app.packageName}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    AppIconImage(packageName = app.packageName, appName = app.appName, size = 38.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(app.appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        val detail = buildList {
                                            add("${BalanceAnalytics.formatMinutes(used)} today")
                                            if ((rule?.dailyLimitMinutes ?: 0) > 0) add("Limit ${rule?.dailyLimitMinutes}m")
                                            if (rule?.blockCompletely == true) add("Blocked")
                                            if (rule?.blockDuringFocus == true) add("Focus block")
                                        }.joinToString(" · ")
                                        Text(
                                            text = detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (rule?.blockCompletely == true || ((rule?.dailyLimitMinutes ?: 0) in 1..used)) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    Icon(
                                        imageVector = if (rule != null) Icons.Rounded.Shield else Icons.Rounded.RemoveCircleOutline,
                                        contentDescription = "Configure limit",
                                        tint = if (rule != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Restriction Events Log
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        EyebrowText("RESTRICTION ACTIVITY")
                        Text("Recent blocks (${todayEvents.size} today)", style = MaterialTheme.typography.titleLarge)
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (events.isEmpty()) {
                    Text(
                        text = "No distractions blocked yet. Only app names and timestamps are stored locally.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        events.take(8).forEach { ev ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ev.appLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(ev.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = UsageStatsCollector.formatTimeOfDay(ev.timestampMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showDisclosureDialog = false },
            icon = { Icon(Icons.Rounded.AccessibilityNew, contentDescription = null) },
            title = { Text("Enable Accessibility Blocker") },
            text = {
                Text(
                    "Digital Dependency uses Android's Accessibility Service solely to detect supported distracting sections (like YouTube Shorts and Instagram Reels) and your blocked apps so it can show a focus reminder.\n\n" +
                        "• Never reads private messages, passwords, or personal content.\n" +
                        "• Runs locally on your device — you can turn it off anytime.\n\n" +
                        "On Android 13–16 (including realme UI), if the switch is grayed out, tap App Info → ⋮ → Allow restricted settings first."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDisclosureDialog = false
                        DistractionBlockerService.openAccessibilitySettings(context)
                        onRefreshAccessibility()
                    }
                ) {
                    Text("Open Settings")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosureDialog = false }) {
                    Text("Not now")
                }
            }
        )
    }

    editingLimitApp?.let { app ->
        val existing = config.appLimits[app.packageName] ?: AppLimitRule(
            packageName = app.packageName,
            appName = app.appName
        )
        AppLimitEditorDialog(
            appName = app.appName,
            initialRule = existing,
            onDismiss = { editingLimitApp = null },
            onSave = { updated ->
                onUpsertAppLimit(updated)
                editingLimitApp = null
            }
        )
    }
}

@Composable
private fun ContentRuleRow(
    rule: ContentRuleId,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val badgeColor = when (rule.supportLevel) {
        SupportLevel.SUPPORTED -> Color(0xFF059669)
        SupportLevel.PARTIAL -> Color(0xFFD97706)
        SupportLevel.UNSUPPORTED -> Color(0xFF64748B)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(rule.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = rule.supportLevel.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = rule.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = rule.note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onToggle,
            modifier = Modifier.testTag("block_rule_${rule.name.lowercase()}")
        )
    }
}

@Composable
fun AppLimitEditorDialog(
    appName: String,
    initialRule: AppLimitRule,
    onDismiss: () -> Unit,
    onSave: (AppLimitRule) -> Unit
) {
    var limitMinutes by remember { mutableStateOf(initialRule.dailyLimitMinutes) }
    var blockComplete by remember { mutableStateOf(initialRule.blockCompletely) }
    var blockFocus by remember { mutableStateOf(initialRule.blockDuringFocus) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Limits for $appName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column {
                    Text(
                        text = if (limitMinutes == 0) "Daily limit: Off" else "Daily limit: $limitMinutes min/day",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = limitMinutes.toFloat(),
                        onValueChange = { limitMinutes = (it / 5f).roundToInt() * 5 },
                        valueRange = 0f..240f
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Block completely", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = blockComplete, onCheckedChange = { blockComplete = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pause during Focus Mode", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = blockFocus, onCheckedChange = { blockFocus = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initialRule.copy(
                            dailyLimitMinutes = limitMinutes,
                            blockCompletely = blockComplete,
                            blockDuringFocus = blockFocus
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
