package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import com.example.focus.FocusLockManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FeedbackType
import com.example.domain.BalanceAnalytics
import com.example.ui.components.BalanceCard
import com.example.ui.components.CategoryBarBreakdown
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.CategoryPill
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeatureIconBadge
import com.example.ui.components.PageHeader
import com.example.ui.components.ScoreRing
import com.example.ui.components.StatTile
import com.example.ui.theme.BalanceTheme
import com.example.ai.AiChatMessage
import com.example.ai.AiChatStatus
import com.example.ai.AiPlanUiState
import com.example.ui.viewmodel.AnalysisSubTab
import com.example.ui.viewmodel.DependencyUiState
import com.example.ui.viewmodel.FocusTimerState
import com.example.usage.UsageStatsCollector

@Composable
fun ActivityAnalysisScreen(
    state: DependencyUiState,
    activeTab: AnalysisSubTab,
    focusState: FocusTimerState,
    onSelectTab: (AnalysisSubTab) -> Unit,
    onSaveFeedbackNote: (title: String, body: String) -> Unit,
    onToggleHabit: (index: Int, completed: Boolean) -> Unit,
    onSelectFocusDuration: (Int) -> Unit,
    onStartFocus: () -> Unit,
    onPauseFocus: () -> Unit,
    onResetFocus: () -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onRefreshFocusLockStatus: () -> Unit,
    onSaveAssessment: (Int) -> Unit,
    aiPlanState: AiPlanUiState = AiPlanUiState.Idle,
    aiMessages: List<AiChatMessage> = emptyList(),
    aiChatStatus: AiChatStatus = AiChatStatus.Idle,
    onGenerateAiPlan: () -> Unit = {},
    onSendAiMessage: (String) -> Unit = {},
    onClearAiChat: () -> Unit = {},
    hideTabBar: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (!hideTabBar) {
            PrimaryScrollableTabRow(
                selectedTabIndex = activeTab.ordinal,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                AnalysisSubTab.entries.forEach { tab ->
                    Tab(
                        selected = activeTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = { Text(tab.label, maxLines = 1) },
                        modifier = Modifier.testTag("analysis_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (activeTab) {
            AnalysisSubTab.OVERVIEW,
            AnalysisSubTab.PATTERNS -> PatternsSection(state)
            AnalysisSubTab.FEEDBACK -> SmartFeedbackSection(state, onSaveFeedbackNote)
            AnalysisSubTab.AI_COACH -> AiCoachScreen(
                planState = aiPlanState,
                messages = aiMessages,
                chatStatus = aiChatStatus,
                onGeneratePlan = onGenerateAiPlan,
                onSendMessage = onSendAiMessage,
                onClearChat = onClearAiChat
            )
            AnalysisSubTab.HABITS -> HabitsSection(state, onToggleHabit)
            AnalysisSubTab.FOCUS -> FocusTimerSection(
                focusState = focusState,
                onSelectDuration = onSelectFocusDuration,
                onStart = onStartFocus,
                onPause = onPauseFocus,
                onReset = onResetFocus,
                onToggleAutoLock = onToggleAutoLock,
                onRefreshLockStatus = onRefreshFocusLockStatus
            )
            AnalysisSubTab.QUIZ -> AssessmentSection(state, onSaveAssessment)
        }
    }
}

@Composable
private fun PatternsSection(state: DependencyUiState) {
    val ext = BalanceTheme.extended
    val p = state.patterns
    val deltaLabel = p.dailyChangePercent?.let { d -> if (d > 0) "+$d%" else "$d%" } ?: "—"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "SMART ACTIVITY ANALYSIS",
                title = "Usage patterns",
                subtitle = "See how your time breaks down across categories, sessions, and focus hours.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("TODAY BY CATEGORY")
                Spacer(Modifier.height(4.dp))
                Text("6-category distribution", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(14.dp))
                CategoryDonutChart(items = state.todayCategoryBreakdown)
                Spacer(Modifier.height(18.dp))
                CategoryBarBreakdown(items = state.todayCategoryBreakdown)
            }
        }

        item {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Long sessions (45m+)",
                        value = p.longSessionsCount.toString(),
                        subtitle = "Continuous app sessions",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Rapid reopens",
                        value = p.rapidReopensCount.toString(),
                        subtitle = "Reopened within 15 min",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Daily change",
                        value = deltaLabel,
                        subtitle = "Compared with yesterday",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Focus-window use",
                        value = BalanceAnalytics.formatMinutes(p.focusWindowMinutes),
                        subtitle = "${state.profile.focusStartHour}:00–${state.profile.focusEndHour}:00 window",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Total launches",
                        value = if (state.todayMeta.launchCountReliable) p.totalLaunches.toString() else "—",
                        subtitle = if (state.todayMeta.launchCountReliable) "App opens today" else "Aggregate fallback used",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Longest session",
                        value = if (p.longestSessionMinutes > 0) "${p.longestSessionMinutes}m" else "—",
                        subtitle = p.longestSessionAppName ?: "No session yet",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "First observed",
                        value = UsageStatsCollector.formatTimeOfDay(state.todayMeta.firstUsedAtMillis),
                        subtitle = "Earliest activity today",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Last observed",
                        value = UsageStatsCollector.formatTimeOfDay(state.todayMeta.lastUsedAtMillis),
                        subtitle = "Latest activity today",
                        modifier = Modifier.weight(1f)
                    )
                }
                StatTile(
                    label = "Late-evening screen time",
                    value = BalanceAnalytics.formatMinutes(p.lateNightMinutes),
                    subtitle = "Activity at or after ${state.profile.bedtimeHour}:00",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("REPEATED APP OPENINGS")
                Spacer(Modifier.height(4.dp))
                Text("Most frequently opened today", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                if (p.frequentApps.isEmpty()) {
                    Text(
                        text = "Sync Usage Access or add sessions to spot your most frequently opened apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        p.frequentApps.forEach { app ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "${app.launchCount} opens · ${BalanceAnalytics.formatMinutes(app.minutes.toInt())}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                CategoryPill(app.resolvedCategory())
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Tip: Open the Apps tab to recategorize any app if it is grouped incorrectly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.learningColor
                )
            }
        }
    }
}

@Composable
private fun SmartFeedbackSection(
    state: DependencyUiState,
    onSaveFeedbackNote: (String, String) -> Unit
) {
    val ext = BalanceTheme.extended
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "CONSTRUCTIVE SUGGESTIONS",
                title = "Smart feedback",
                subtitle = "Supportive, non-judgmental ideas based on your real usage trends — never a medical diagnosis.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        items(state.suggestions) { tip ->
            val (icon, tint, bg) = feedbackVisual(tip.type, ext.productiveColor, ext.learningColor, ext.entertainmentColor, ext.violetBg)
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    FeatureIconBadge(icon = icon, tint = tint, backgroundColor = bg)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tip.title, style = MaterialTheme.typography.titleLarge)
                        Text(tip.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        tip.ruleExplanation?.let { explanation ->
                            Text(
                                text = explanation,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("PERSONAL REFLECTION")
                Spacer(Modifier.height(4.dp))
                Text("Save a habit note", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = noteTitle,
                    onValueChange = { noteTitle = it },
                    label = { Text("Short title (e.g. Evening wind-down)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feedback_title_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = noteBody,
                    onValueChange = { noteBody = it },
                    label = { Text("What worked well or what you'd like to try") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feedback_body_input")
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        onSaveFeedbackNote(noteTitle.trim(), noteBody.trim())
                        noteTitle = ""
                        noteBody = ""
                    },
                    enabled = noteTitle.trim().length >= 2 && noteBody.trim().length >= 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feedback_save_button")
                ) {
                    Text("Save reflection")
                }
            }
        }

        if (state.savedFeedback.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EyebrowText("SAVED NOTES & HISTORY")
                    state.savedFeedback.take(10).forEach { item ->
                        BalanceCard(contentPadding = 14.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(item.dateKey, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(item.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun feedbackVisual(
    type: FeedbackType,
    green: Color,
    blue: Color,
    orange: Color,
    violetBg: Color
): Triple<ImageVector, Color, Color> {
    return when (type) {
        FeedbackType.BREAK -> Triple(Icons.Rounded.Coffee, orange, orange.copy(alpha = 0.14f))
        FeedbackType.FOCUS -> Triple(Icons.Rounded.CenterFocusStrong, MaterialTheme.colorScheme.primary, violetBg)
        FeedbackType.BEDTIME -> Triple(Icons.Rounded.Bedtime, blue, blue.copy(alpha = 0.14f))
        FeedbackType.POSITIVE -> Triple(Icons.Rounded.ThumbUp, green, green.copy(alpha = 0.14f))
        FeedbackType.BALANCE -> Triple(Icons.Rounded.AutoAwesome, MaterialTheme.colorScheme.primary, violetBg)
        FeedbackType.USER_NOTE -> Triple(Icons.Rounded.EditNote, blue, blue.copy(alpha = 0.14f))
    }
}

@Composable
private fun HabitsSection(
    state: DependencyUiState,
    onToggleHabit: (Int, Boolean) -> Unit
) {
    val completed = state.todayCompletedHabits
    val progress = completed.size.toFloat() / BalanceAnalytics.HABITS.size.toFloat()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "DAILY ROUTINES",
                title = "Healthy habits",
                subtitle = "Check off today's simple phone-free actions. Progress resets each day.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Today's progress", style = MaterialTheme.typography.titleLarge)
                    Text("${completed.size}/${BalanceAnalytics.HABITS.size}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
        }

        items(BalanceAnalytics.HABITS.withIndex().toList()) { (index, habit) ->
            val checked = index in completed
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .clickable { onToggleHabit(index, !checked) }
                    .testTag("habit_row_$index"),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleHabit(index, it) }
                    )
                    Text(
                        text = habit,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (checked) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Completed",
                            tint = BalanceTheme.extended.productiveColor
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusTimerSection(
    focusState: FocusTimerState,
    onSelectDuration: (Int) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onRefreshLockStatus: () -> Unit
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "MINDFUL FOCUS",
                title = "Focus session",
                subtitle = "Step away from distracting apps — lock your phone automatically and require your screen lock to open early.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Image(
                    painter = painterResource(id = R.drawable.img_focus_calm),
                    contentDescription = "Calm focus illustration",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7f)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(Modifier.height(16.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ScoreRing(
                        progress = focusState.progress,
                        centerValue = BalanceAnalytics.formatTimer(focusState.remainingSeconds),
                        centerLabel = when {
                            focusState.isCompleted -> "Done"
                            focusState.isRunning -> "Focusing"
                            else -> "Ready"
                        },
                        ringColor = if (focusState.isCompleted) ext.productiveColor else MaterialTheme.colorScheme.primary,
                        size = 190.dp,
                        strokeWidth = 14.dp
                    )
                    Text(
                        text = focusState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = focusState.selectedMinutes == mins,
                                onClick = { onSelectDuration(mins) },
                                label = { Text("$mins min") },
                                modifier = Modifier.testTag("focus_duration_$mins")
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (focusState.isRunning) {
                            Button(
                                onClick = onPause,
                                modifier = Modifier.testTag("focus_pause_button")
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = null)
                                Spacer(Modifier.size(6.dp))
                                Text("Pause")
                            }
                        } else {
                            Button(
                                onClick = onStart,
                                modifier = Modifier.testTag("focus_start_button")
                            ) {
                                Icon(
                                    imageVector = if (focusState.autoLockEnabled) Icons.Rounded.Lock else Icons.Rounded.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(if (focusState.autoLockEnabled) "Start & lock" else "Start")
                            }
                        }
                        OutlinedButton(
                            onClick = onReset,
                            modifier = Modifier.testTag("focus_reset_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.size(6.dp))
                            Text("Reset")
                        }
                    }
                }
            }
        }

        // Auto-lock & device screen-lock guard card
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
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        EyebrowText("SCREEN LOCK PROTECTION")
                        Text(
                            text = "Auto-lock during Focus",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Locks the phone when you start and requires your screen lock to open early. Lifts automatically when time is over.",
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

                Spacer(Modifier.height(12.dp))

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
                            text = if (focusState.isDeviceAdminEnabled) {
                                "Device lock permission active"
                            } else {
                                "Enable Device Lock to turn off the screen immediately on Start"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (focusState.isDeviceAdminEnabled) ext.productiveColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!focusState.isDeviceAdminEnabled) {
                        TextButton(
                            onClick = {
                                val launched = runCatching {
                                    deviceAdminLauncher.launch(
                                        FocusLockManager.createEnableDeviceAdminIntent(context)
                                    )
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
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "If the popup didn't open or stayed off (common on Android 13–16 & realme UI): open Device Admin Apps to enable Digital Dependency Focus Lock, or open App Info → ⋮ → Allow restricted settings first.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = openDeviceAdminSettings,
                                    modifier = Modifier.testTag("focus_open_device_admin_settings_button")
                                ) {
                                    Text("Device Admin Settings")
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(FocusLockManager.createAppDetailsIntent(context))
                                        }
                                    },
                                    modifier = Modifier.testTag("focus_open_app_info_button")
                                ) {
                                    Text("App Info")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssessmentSection(
    state: DependencyUiState,
    onSaveAssessment: (Int) -> Unit
) {
    val answers = remember { mutableStateMapOf<Int, Int>() }
    val allAnswered = answers.size == BalanceAnalytics.ASSESSMENT_QUESTIONS.size

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "SELF-AWARENESS CHECK",
                title = "Balance reflection quiz",
                subtitle = "An awareness tool only — not a medical or psychological diagnosis.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        state.latestAssessment?.let { latest ->
            item {
                BalanceCard(
                    modifier = Modifier.widthIn(max = 680.dp),
                    containerColor = BalanceTheme.extended.softPanelBg,
                    borderColor = BalanceTheme.extended.softPanelBorder
                ) {
                    EyebrowText("LATEST SAVED RESULT")
                    Spacer(Modifier.height(4.dp))
                    Text("${latest.level} indicator (${latest.score}/45)", style = MaterialTheme.typography.headlineMedium)
                    Text("Recorded on ${latest.dateKey}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        items(
            items = BalanceAnalytics.ASSESSMENT_QUESTIONS.withIndex().toList(),
            key = { (idx, _) -> idx }
        ) { (idx, question) ->
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp), contentPadding = 14.dp) {
                Text("${idx + 1}. $question", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BalanceAnalytics.ASSESSMENT_OPTIONS
                        .withIndex()
                        .chunked(2)
                        .forEach { rowOptions ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowOptions.forEach { (optIdx, optLabel) ->
                                    val selected = answers[idx] == optIdx
                                    Surface(
                                        onClick = { answers[idx] = optIdx },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quiz_q${idx}_opt$optIdx")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(end = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(
                                                selected = selected,
                                                onClick = { answers[idx] = optIdx }
                                            )
                                            Text(
                                                text = optLabel,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (rowOptions.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TextButton(onClick = { answers.clear() }) {
                    Text("Clear answers")
                }
                Button(
                    onClick = {
                        val score = answers.values.sum()
                        onSaveAssessment(score)
                    },
                    enabled = allAnswered,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("assessment_submit_button")
                ) {
                    Text(if (allAnswered) "Save result" else "Answer all (${answers.size}/${BalanceAnalytics.ASSESSMENT_QUESTIONS.size})")
                }
            }
        }
    }
}
