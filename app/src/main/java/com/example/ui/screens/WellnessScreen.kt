package com.example.ui.screens

import android.util.Patterns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.R
import com.example.data.model.ThemeMode
import com.example.domain.BalanceAnalytics
import com.example.ui.components.BalanceCard
import com.example.ui.components.CtaGradientBand
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeatureIconBadge
import com.example.ui.components.PageHeader
import com.example.ui.components.ScoreRing
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.FocusTimerState
import com.example.ui.viewmodel.PrimaryDestination
import com.example.ui.viewmodel.WellnessTab

@Composable
fun WellnessScreen(
    state: DashboardUiState,
    focusState: FocusTimerState,
    activeTab: WellnessTab,
    onTabSelected: (WellnessTab) -> Unit,
    onToggleHabit: (Int, Boolean) -> Unit,
    onSelectFocusDuration: (Int) -> Unit,
    onStartFocus: () -> Unit,
    onPauseFocus: () -> Unit,
    onResetFocus: () -> Unit,
    onSaveFeedback: (String, String, String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onResetAllData: () -> Unit,
    onNavigate: (PrimaryDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            WellnessTab.entries.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = activeTab == tab,
                    onClick = { onTabSelected(tab) },
                    shape = SegmentedButtonDefaults.itemShape(index, WellnessTab.entries.size),
                    modifier = Modifier.testTag("wellness_tab_${tab.name.lowercase()}")
                ) {
                    Text(tab.label, maxLines = 1)
                }
            }
        }

        when (activeTab) {
            WellnessTab.HABITS -> HabitsSection(state = state, onToggleHabit = onToggleHabit)
            WellnessTab.FOCUS -> FocusSection(
                focusState = focusState,
                onSelectDuration = onSelectFocusDuration,
                onStart = onStartFocus,
                onPause = onPauseFocus,
                onReset = onResetFocus
            )
            WellnessTab.TIPS -> TipsSection(state = state, onNavigate = onNavigate)
            WellnessTab.MORE -> MoreSection(
                state = state,
                onSaveFeedback = onSaveFeedback,
                onThemeModeChange = onThemeModeChange,
                onResetAllData = onResetAllData
            )
        }
    }
}

@Composable
private fun HabitsSection(
    state: DashboardUiState,
    onToggleHabit: (Int, Boolean) -> Unit
) {
    val completed = state.todayCompletedHabits
    val progress = completed.size.toFloat() / BalanceAnalytics.HABITS.size.toFloat()
    val ext = BalanceTheme.extended

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "DIGITAL BALANCE / DAILY HABITS",
                title = stringResource(R.string.habits_title),
                subtitle = stringResource(R.string.habits_subtitle),
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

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
                    Text(
                        text = "Today's progress",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${completed.size} / ${BalanceAnalytics.HABITS.size}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    trackColor = MaterialTheme.colorScheme.surface
                )
            }
        }

        BalanceAnalytics.HABITS.forEachIndexed { index, habitLabel ->
            item(key = "habit_$index") {
                val checked = index in completed
                BalanceCard(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .clickable { onToggleHabit(index, !checked) }
                        .testTag("habit_row_$index"),
                    contentPadding = 12.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleHabit(index, it) },
                            modifier = Modifier.testTag("habit_checkbox_$index")
                        )
                        Spacer(Modifier.padding(start = 6.dp))
                        Text(
                            text = habitLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusSection(
    focusState: FocusTimerState,
    onSelectDuration: (Int) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit
) {
    val ext = BalanceTheme.extended
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_focus_calm)
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "DIGITAL BALANCE / FOCUS MODE",
                title = stringResource(R.string.focus_title),
                subtitle = "Stay present with a clock-based focus timer.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(25, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = focusState.selectedMinutes == mins,
                                onClick = { onSelectDuration(mins) },
                                label = { Text("$mins min") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.softPanelBg,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("focus_mode_$mins")
                            )
                        }
                    }

                    ScoreRing(
                        progress = focusState.progress,
                        centerValue = BalanceAnalytics.formatTimer(focusState.remainingSeconds),
                        centerLabel = if (focusState.isRunning) "Focusing" else "Ready",
                        size = 210.dp,
                        strokeWidth = 14.dp
                    )

                    Text(
                        text = focusState.message,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onStart,
                            enabled = !focusState.isRunning && focusState.remainingSeconds > 0,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("focus_start_button")
                        ) {
                            Text(stringResource(R.string.focus_start))
                        }
                        OutlinedButton(
                            onClick = onPause,
                            enabled = focusState.isRunning,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("focus_pause_button")
                        ) {
                            Text(stringResource(R.string.focus_pause))
                        }
                        OutlinedButton(
                            onClick = onReset,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("focus_reset_button")
                        ) {
                            Text(stringResource(R.string.focus_reset))
                        }
                    }
                }
            }
        }

        item {
            BalanceCard(
                modifier = Modifier.widthIn(max = 680.dp),
                contentPadding = 0.dp
            ) {
                AsyncImage(
                    model = R.drawable.img_focus_calm,
                    contentDescription = stringResource(R.string.focus_illustration_desc),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(18.dp))
                )
            }
        }
    }
}

@Composable
private fun TipsSection(
    state: DashboardUiState,
    onNavigate: (PrimaryDestination) -> Unit
) {
    val ext = BalanceTheme.extended
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "DIGITAL BALANCE / FEEDBACK & TIPS",
                title = stringResource(R.string.tips_title),
                subtitle = stringResource(R.string.tips_subtitle),
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        // Personalized suggestions from feedback.html
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("PERSONALIZED INSIGHTS")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.tips_personalized_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.personalizedTips.forEachIndexed { index, tip ->
                        BalanceCard(
                            containerColor = ext.softPanelBg,
                            borderColor = ext.softPanelBorder,
                            contentPadding = 14.dp
                        ) {
                            Text(
                                text = "Suggestion ${index + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = tip,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Awareness cards from tips.html
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EyebrowText(stringResource(R.string.tips_awareness_title))
                TipListCard(
                    icon = Icons.Rounded.NotificationsOff,
                    title = "Cut screen time",
                    bullets = listOf(
                        "Silence non-essential alerts",
                        "Move social apps off the home screen",
                        "Try greyscale mode"
                    ),
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconBg = ext.violetBg
                )
                TipListCard(
                    icon = Icons.Rounded.PhoneAndroid,
                    title = "Healthy habits",
                    bullets = listOf(
                        "Charge outside the bedroom",
                        "Check messages at set times",
                        "Look 20 feet away for 20 seconds every 20 minutes"
                    ),
                    iconTint = ext.learningColor,
                    iconBg = ext.learningBg
                )
                TipListCard(
                    icon = Icons.Rounded.WorkspacePremium,
                    title = "Detox challenges",
                    bullets = listOf(
                        "One phone-free meal today",
                        "A screen-free hour before bed for 3 days",
                        "A social-media-free Sunday"
                    ),
                    iconTint = ext.productiveColor,
                    iconBg = ext.productiveBg
                )
                TipBodyCard(
                    icon = Icons.Rounded.Share,
                    title = "Social media addiction",
                    body = "Infinite scroll and unpredictable likes keep you checking. Warning signs include comparing yourself constantly and using apps to escape feelings. Set app timers and unfollow accounts that leave you feeling worse.",
                    iconTint = ext.entertainmentColor,
                    iconBg = ext.entertainmentBg
                )
                TipBodyCard(
                    icon = Icons.Rounded.SportsEsports,
                    title = "Gaming dependency",
                    body = "The WHO lists gaming disorder in ICD-11: impaired control, gaming taking priority, and continuing despite harm, usually for at least 12 months. Only a professional can diagnose it.",
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconBg = ext.violetBg
                )
            }
        }

        item {
            CtaGradientBand(
                eyebrow = "REMEMBER",
                title = "Progress is about awareness, not perfection.",
                description = "Choose one suggestion that feels manageable and review your activity again later.",
                buttonLabel = "Update activity",
                onAction = { onNavigate(PrimaryDestination.TRACKER) },
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }
    }
}

@Composable
private fun TipListCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    bullets: List<String>,
    iconTint: androidx.compose.ui.graphics.Color,
    iconBg: androidx.compose.ui.graphics.Color
) {
    BalanceCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            FeatureIconBadge(icon = icon, tint = iconTint, backgroundColor = iconBg, size = 40.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                bullets.forEach { bullet ->
                    Text("• $bullet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun TipBodyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    iconTint: androidx.compose.ui.graphics.Color,
    iconBg: androidx.compose.ui.graphics.Color
) {
    BalanceCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            FeatureIconBadge(icon = icon, tint = iconTint, backgroundColor = iconBg, size = 40.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MoreSection(
    state: DashboardUiState,
    onSaveFeedback: (String, String, String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onResetAllData: () -> Unit
) {
    val ext = BalanceTheme.extended
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Theme mode card (Dark / Light toggle from script.js)
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FeatureIconBadge(
                        icon = Icons.Rounded.DarkMode,
                        tint = MaterialTheme.colorScheme.primary,
                        backgroundColor = ext.violetBg,
                        size = 40.dp
                    )
                    Column {
                        EyebrowText("PREFERENCES")
                        Text(
                            text = stringResource(R.string.theme_toggle),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.softPanelBg,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Send Feedback form (from contact.html)
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("CONTACT")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.contact_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.contact_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; formError = null },
                    label = { Text(stringResource(R.string.contact_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("feedback_name_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; formError = null },
                    label = { Text(stringResource(R.string.contact_email)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("feedback_email_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it; formError = null },
                    label = { Text(stringResource(R.string.contact_message)) },
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("feedback_message_input")
                )
                if (formError != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = formError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        val trimmedEmail = email.trim()
                        val trimmedMsg = message.trim()
                        when {
                            trimmedName.length < 2 -> formError = "Please enter your name (at least 2 characters)."
                            !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches() -> formError = "Please enter a valid email address."
                            trimmedMsg.length < 10 -> formError = "Please enter a message of at least 10 characters."
                            else -> {
                                onSaveFeedback(trimmedName, trimmedEmail, trimmedMsg)
                                name = ""
                                email = ""
                                message = ""
                                formError = null
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("feedback_save_button")
                ) {
                    Text(stringResource(R.string.contact_submit))
                }

                if (state.feedbackMessages.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Saved feedback (${state.feedbackMessages.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    state.feedbackMessages.take(5).forEach { msg ->
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "${msg.name} · ${msg.date}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = msg.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // About the project (from about.html)
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("PROJECT OVERVIEW")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.about_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Digital tools support communication, learning and work. However, when use becomes excessive or unintentional, it can affect focus and everyday routines. This project helps you understand your digital activity and make informed choices.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                listOf(
                    "01 · Monitor — Record application usage duration and frequency.",
                    "02 · Classify — Identify learning, productive and entertainment purposes.",
                    "03 · Analyze — Review patterns and highlight potentially high usage.",
                    "04 · Improve — Provide suggestions and encourage balanced habits."
                ).forEach { step ->
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 3.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                EyebrowText("PRIVACY")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "All entries, daily habits, assessment scores, and feedback stay strictly on this device in a local database. Clearing app data or resetting below removes saved entries.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Reset all data action (from script.js footer)
        item {
            OutlinedButton(
                onClick = { showResetDialog = true },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .testTag("reset_all_data_button")
            ) {
                Text(stringResource(R.string.reset_all_data))
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.reset_confirm_title)) },
            text = { Text(stringResource(R.string.reset_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onResetAllData()
                        showResetDialog = false
                    }
                ) {
                    Text(
                        stringResource(R.string.reset_all_data),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
