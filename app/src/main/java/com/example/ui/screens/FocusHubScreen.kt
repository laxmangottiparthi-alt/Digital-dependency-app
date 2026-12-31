package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.blocking.BlockingConfig
import com.example.blocking.ContentRuleId
import com.example.blocking.FocusModeType
import com.example.blocking.FocusSessionRecord
import com.example.blocking.RestrictionEvent
import com.example.domain.BalanceAnalytics
import com.example.focus.FocusLockManager
import com.example.ui.components.BalanceCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.StatTile
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.FocusTimerState
import com.example.usage.UsageStatsCollector
import kotlin.math.roundToInt

private val FOCUS_QUOTES = listOf(
    "Focus on progress, not distractions.",
    "Every focused minute counts.",
    "Your goals deserve your attention.",
    "Make today productive.",
    "Small steps create big results."
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusHubScreen(
    focusState: FocusTimerState,
    selectedMode: FocusModeType,
    blockingConfig: BlockingConfig,
    focusHistory: List<FocusSessionRecord>,
    restrictionEvents: List<RestrictionEvent>,
    onSelectMode: (FocusModeType) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onStartFocus: () -> Unit,
    onPauseFocus: () -> Unit,
    onResetFocus: () -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onRefreshLockStatus: () -> Unit,
    onToggleModeRule: (ContentRuleId, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = BalanceTheme.extended
    var showAdminHelp by remember { mutableStateOf(false) }

    val openDeviceAdminSettings: () -> Unit = {
        val openedDirect = runCatching {
            context.startActivity(FocusLockManager.createDeviceAdminSettingsIntent())
        }.isSuccess
        if (!openedDirect) {
            runCatching {
                context.startActivity(FocusLockManager.createSecuritySettingsIntent())
            }
        }
    }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshLockStatus()
        showAdminHelp = !FocusLockManager.isDeviceAdminActive(context)
    }

    val todayKey = BalanceAnalytics.todayKey()
    val weekStart = BalanceAnalytics.dateKeyDaysAgo(6)
    val monthStart = BalanceAnalytics.dateKeyDaysAgo(29)

    val todayFocusMin = remember(focusHistory, todayKey) {
        focusHistory.filter { it.dateKey == todayKey }.sumOf { it.durationMinutes }
    }
    val weekFocusMin = remember(focusHistory, weekStart, todayKey) {
        focusHistory.filter { it.dateKey in weekStart..todayKey }.sumOf { it.durationMinutes }
    }
    val monthFocusMin = remember(focusHistory, monthStart, todayKey) {
        focusHistory.filter { it.dateKey in monthStart..todayKey }.sumOf { it.durationMinutes }
    }
    val completedSessions = remember(focusHistory) {
        focusHistory.count { it.completed }
    }
    val blockedToday = remember(restrictionEvents, todayKey) {
        restrictionEvents.count { it.dateKey == todayKey }
    }
    val goalMinutes = blockingConfig.focusGoalMinutes.coerceAtLeast(15)
    val goalProgress = (todayFocusMin.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)

    val animatedProgress by animateFloatAsState(
        targetValue = focusState.progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "focus_ring_progress"
    )
    val quote = remember(selectedMode) { FOCUS_QUOTES[selectedMode.ordinal % FOCUS_QUOTES.size] }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Signature Purple-Blue Gradient Hero Timer Card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color.Transparent,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF4C1D95),
                                    Color(0xFF5B21B6),
                                    Color(0xFF2563EB)
                                )
                            )
                        )
                        .padding(22.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = focusModeIcon(selectedMode),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = selectedMode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (focusState.isRunning) Color(0xFF10B981).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = when {
                                        focusState.isCompleted -> "Completed"
                                        focusState.isRunning -> "Active"
                                        else -> "Ready"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Large animated circular focus ring
                        Box(
                            modifier = Modifier.size(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 16.dp.toPx()
                                drawArc(
                                    color = Color.White.copy(alpha = 0.18f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    brush = Brush.sweepGradient(
                                        listOf(Color(0xFFC4B5FD), Color(0xFF60A5FA), Color.White)
                                    ),
                                    startAngle = -90f,
                                    sweepAngle = 360f * animatedProgress,
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = BalanceAnalytics.formatTimer(focusState.remainingSeconds),
                                    style = MaterialTheme.typography.displayMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${focusState.selectedMinutes} min session",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Text(
                            text = if (focusState.isCompleted) "Celebration unlocked — great focus session! Take a short break." else quote,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f),
                            textAlign = TextAlign.Center
                        )

                        // Quick duration presets (Pomodoro / Deep Work / Breaks)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(5 to "5m Break", 15 to "15m Break", 25 to "25m Focus", 50 to "50m Deep").forEach { (mins, lbl) ->
                                FilterChip(
                                    selected = focusState.selectedMinutes == mins,
                                    onClick = { onSelectDuration(mins) },
                                    label = { Text(lbl) },
                                    enabled = !focusState.isRunning,
                                    modifier = Modifier.testTag("focus_duration_$mins")
                                )
                            }
                        }

                        // Primary action row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (focusState.isRunning) {
                                Button(
                                    onClick = onPauseFocus,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF4C1D95)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("focus_pause_button")
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null)
                                    Spacer(Modifier.size(6.dp))
                                    Text("Pause")
                                }
                            } else {
                                Button(
                                    onClick = onStartFocus,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF4C1D95)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("focus_start_button")
                                ) {
                                    Icon(
                                        imageVector = if (focusState.autoLockEnabled) Icons.Rounded.Lock else Icons.Rounded.PlayArrow,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.size(6.dp))
                                    Text(if (focusState.autoLockEnabled) "Start & lock" else "Start Focus")
                                }
                            }
                            OutlinedButton(
                                onClick = onResetFocus,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("focus_reset_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset", tint = Color.White)
                                Spacer(Modifier.size(4.dp))
                                Text("Stop", color = Color.White)
                            }
                        }

                        if (selectedMode == FocusModeType.CUSTOM && !focusState.isRunning) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Custom duration: ${focusState.selectedMinutes} min",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                                Slider(
                                    value = focusState.selectedMinutes.toFloat().coerceIn(5f, 120f),
                                    onValueChange = { onSelectDuration(((it / 5f).roundToInt() * 5).coerceIn(5, 120)) },
                                    valueRange = 5f..120f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily Focus Progress & KPI Tiles
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        EyebrowText("TODAY'S FOCUS GOAL")
                        Text(
                            text = "${BalanceAnalytics.formatMinutes(todayFocusMin)} / ${BalanceAnalytics.formatMinutes(goalMinutes)}",
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                    Text(
                        text = "${(goalProgress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { goalProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        label = "Completed",
                        value = completedSessions.toString(),
                        subtitle = "Focus sessions",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Blocked today",
                        value = blockedToday.toString(),
                        subtitle = "Distractions stopped",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        label = "This week",
                        value = BalanceAnalytics.formatMinutes(weekFocusMin),
                        subtitle = "Focused time",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "This month",
                        value = BalanceAnalytics.formatMinutes(monthFocusMin),
                        subtitle = "30-day total",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 6 Selectable Focus Modes Grid
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EyebrowText("FOCUS MODES")
                val rows = FocusModeType.entries.chunked(2)
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { mode ->
                            val isSelected = mode == selectedMode
                            val accent = Color(mode.colorHex)
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = if (isSelected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) accent else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !focusState.isRunning) { onSelectMode(mode) }
                                    .testTag("focus_mode_${mode.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(accent.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = focusModeIcon(mode),
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "${mode.defaultMinutes}m",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accent
                                        )
                                    }
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = mode.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Auto-Block Shields during Focus
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        EyebrowText("ACTIVE SHIELDS")
                        Text("Block during Focus sessions", style = MaterialTheme.typography.titleLarge)
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ContentRuleId.YT_SHORTS,
                        ContentRuleId.YT_EXPLORE,
                        ContentRuleId.IG_REELS,
                        ContentRuleId.IG_EXPLORE,
                        ContentRuleId.IG_FULL_BLOCK
                    ).forEach { rule ->
                        val active = rule in blockingConfig.enabledRules || rule in selectedMode.defaultContentRules
                        FilterChip(
                            selected = rule in blockingConfig.enabledRules,
                            onClick = { onToggleModeRule(rule, rule !in blockingConfig.enabledRules) },
                            label = { Text(rule.title) },
                            leadingIcon = if (active) {
                                { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }
        }

        // Screen Lock / Device Admin Protection Card
        item {
            BalanceCard(
                modifier = Modifier.widthIn(max = 680.dp),
                containerColor = ext.softPanelBg,
                borderColor = ext.softPanelBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        EyebrowText("SCREEN LOCK PROTECTION")
                        Text("Auto-lock during Focus", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Locks the phone when you start and requires your screen lock to exit early.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = focusState.autoLockEnabled,
                        onCheckedChange = onToggleAutoLock,
                        modifier = Modifier.testTag("focus_auto_lock_switch")
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (focusState.isDeviceAdminEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (focusState.isDeviceAdminEnabled) ext.productiveColor else MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (focusState.isDeviceAdminEnabled) "Device lock permission active" else "Enable Device Lock to turn off screen on Start",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (focusState.isDeviceAdminEnabled) ext.productiveColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!focusState.isDeviceAdminEnabled) {
                        TextButton(
                            onClick = {
                                val launched = runCatching {
                                    deviceAdminLauncher.launch(FocusLockManager.createEnableDeviceAdminIntent(context))
                                }.isSuccess
                                if (!launched) {
                                    showAdminHelp = true
                                    openDeviceAdminSettings()
                                }
                            },
                            modifier = Modifier.testTag("focus_enable_device_lock_button")
                        ) {
                            Text("Enable")
                        }
                    }
                }
                if (!focusState.isDeviceAdminEnabled && showAdminHelp) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = openDeviceAdminSettings) {
                            Text("Device Admin Settings")
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching { context.startActivity(FocusLockManager.createAppDetailsIntent(context)) }
                            }
                        ) {
                            Text("App Info")
                        }
                    }
                }
            }
        }

        // Milestones & Recent History
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color(0xFFD97706))
                    Column {
                        EyebrowText("MILESTONES & HISTORY")
                        Text("Focus achievements", style = MaterialTheme.typography.titleLarge)
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MilestoneChip("First Session", completedSessions >= 1)
                    MilestoneChip("1 Hour Club", monthFocusMin >= 60)
                    MilestoneChip("5 Sessions", completedSessions >= 5)
                    MilestoneChip("Daily Goal", todayFocusMin >= goalMinutes)
                }
                Spacer(Modifier.height(14.dp))
                if (focusHistory.isEmpty()) {
                    Text(
                        text = "Complete your first focus session to build your history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        focusHistory.take(6).forEach { record ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${record.modeName} · ${record.durationMinutes}m",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${record.dateKey} at ${UsageStatsCollector.formatTimeOfDay(record.timestampMillis)} · ${record.distractionsBlocked} blocked",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (record.completed) "Done" else "Stopped",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (record.completed) ext.productiveColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestoneChip(title: String, unlocked: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (unlocked) Color(0xFF7C3AED).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (unlocked) Color(0xFF7C3AED) else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (unlocked) Icons.Rounded.AutoAwesome else Icons.Rounded.EmojiEvents,
                contentDescription = null,
                tint = if (unlocked) Color(0xFF7C3AED) else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = if (unlocked) Color(0xFF7C3AED) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun focusModeIcon(mode: FocusModeType): ImageVector = when (mode) {
    FocusModeType.STUDY -> Icons.Rounded.School
    FocusModeType.WORK -> Icons.Rounded.Work
    FocusModeType.DEEP_FOCUS -> Icons.Rounded.Bolt
    FocusModeType.READING -> Icons.AutoMirrored.Rounded.MenuBook
    FocusModeType.SLEEP -> Icons.Rounded.Bedtime
    FocusModeType.CUSTOM -> Icons.Rounded.Tune
}
