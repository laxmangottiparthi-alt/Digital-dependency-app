package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode
import com.example.notifications.ReminderScheduler
import com.example.ui.components.BalanceCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.PageHeader
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.DependencyUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsPrivacyScreen(
    state: DependencyUiState,
    onOpenPermissionSetup: () -> Unit,
    onOpenSmartAlerts: () -> Unit = {},
    onUpdateGoalHours: (Int) -> Unit,
    onUpdateSchedule: (focusStart: Int, focusEnd: Int, bedtime: Int) -> Unit,
    onUpdateNotifications: (focus: Boolean, breaks: Boolean, goals: Boolean, bedtime: Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onToggleCloudSync: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = BalanceTheme.extended
    val user = Firebase.auth.currentUser
    val p = state.profile

    var showDeleteDialog by remember { mutableStateOf(false) }
    var notifPermissionGranted by remember {
        mutableStateOf(ReminderScheduler.hasNotificationPermission(context))
    }
    var pendingToggleAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted
        if (granted) {
            pendingToggleAction?.invoke()
        }
        pendingToggleAction = null
    }

    fun requestNotifAndRun(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ReminderScheduler.hasNotificationPermission(context)) {
            pendingToggleAction = action
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notifPermissionGranted = true
            action()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "SETTINGS & PRIVACY",
                title = "Preferences",
                subtitle = "Control permissions, schedules, optional reminders, appearance, and your stored data.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        // Google Account
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("ACCOUNT")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = "Google account",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Column {
                            Text(user?.displayName ?: "Signed in", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(user?.email ?: "Private account sync active", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("settings_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Sign out")
                    }
                }
            }
        }

        // Usage Access Status
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("ANDROID DIGITAL WELLBEING")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (state.hasUsagePermission) Icons.Rounded.CheckCircle else Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = if (state.hasUsagePermission) ext.productiveColor else MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = if (state.hasUsagePermission) "Usage Access enabled" else "Usage Access needed",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (state.hasUsagePermission) "Syncs app duration and launch counts." else "Tap to review privacy info and open Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    TextButton(
                        onClick = onOpenPermissionSetup,
                        modifier = Modifier.testTag("settings_usage_access_button")
                    ) {
                        Text(if (state.hasUsagePermission) "Manage" else "Grant")
                    }
                }
            }
        }

        // Daily Goal & Schedule
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("DAILY GOAL & SCHEDULE")
                Spacer(Modifier.height(8.dp))
                var sliderGoal by remember(p.dailyGoalHours) { mutableStateOf(p.dailyGoalHours.toFloat().coerceIn(1f, 12f)) }
                Text(
                    text = "Daily screen-time goal: ${sliderGoal.roundToInt()}h",
                    style = MaterialTheme.typography.titleMedium
                )
                Slider(
                    value = sliderGoal,
                    onValueChange = { sliderGoal = it },
                    onValueChangeFinished = {
                        val newHours = sliderGoal.roundToInt().coerceIn(1, 12)
                        if (newHours != p.dailyGoalHours.toInt()) {
                            onUpdateGoalHours(newHours)
                        }
                    },
                    valueRange = 1f..12f,
                    steps = 10,
                    modifier = Modifier.testTag("settings_goal_slider")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4, 6, 8).forEach { hrs ->
                        FilterChip(
                            selected = p.dailyGoalHours.toInt() == hrs,
                            onClick = { onUpdateGoalHours(hrs) },
                            label = { Text("${hrs}h") }
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("Study / focus window", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("8–12", 8, 12),
                        Triple("9–17", 9, 17),
                        Triple("14–20", 14, 20),
                        Triple("18–22", 18, 22)
                    ).forEach { (label, s, e) ->
                        FilterChip(
                            selected = p.focusStartHour.toInt() == s && p.focusEndHour.toInt() == e,
                            onClick = { onUpdateSchedule(s, e, p.bedtimeHour.toInt()) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Bedtime wind-down hour: ${p.bedtimeHour}:00", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (20..23).forEach { hr ->
                        FilterChip(
                            selected = p.bedtimeHour.toInt() == hr,
                            onClick = { onUpdateSchedule(p.focusStartHour.toInt(), p.focusEndHour.toInt(), hr) },
                            label = { Text("$hr:00") }
                        )
                    }
                }
            }
        }

        // Dedicated Smart Alerts & Reminders Hub entry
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
                        EyebrowText("SOUND, LIMITS & ROUTINE")
                        Text("Smart Alerts & Reminders", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Configure 50/80/100% warnings, custom sounds, vibration, quiet hours, break reminders, daily routines, and history.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onOpenSmartAlerts,
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .testTag("settings_open_smart_alerts_button")
                    ) {
                        Text("Open")
                    }
                }
            }
        }

        // Optional Reminders
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        EyebrowText("OPTIONAL REMINDERS")
                        Text("Notifications", style = MaterialTheme.typography.headlineMedium)
                    }
                    if (p.notifyFocus || p.notifyBreaks || p.notifyGoals || p.notifyBedtime) {
                        TextButton(
                            onClick = { onUpdateNotifications(false, false, false, false) },
                            modifier = Modifier.testTag("settings_disable_all_notifs")
                        ) {
                            Icon(Icons.Rounded.NotificationsOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Disable all")
                        }
                    }
                }
                if (!notifPermissionGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Android notification permission will be requested when you enable a reminder.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                ReminderSwitchRow(
                    title = "Focus sessions",
                    subtitle = "Daily reminder at ${p.focusStartHour}:00",
                    checked = p.notifyFocus,
                    tag = "switch_notify_focus"
                ) { enabled ->
                    if (enabled) requestNotifAndRun { onUpdateNotifications(true, p.notifyBreaks, p.notifyGoals, p.notifyBedtime) }
                    else onUpdateNotifications(false, p.notifyBreaks, p.notifyGoals, p.notifyBedtime)
                }
                ReminderSwitchRow(
                    title = "Break periods",
                    subtitle = "Midday stretch & eye break at 14:00",
                    checked = p.notifyBreaks,
                    tag = "switch_notify_breaks"
                ) { enabled ->
                    if (enabled) requestNotifAndRun { onUpdateNotifications(p.notifyFocus, true, p.notifyGoals, p.notifyBedtime) }
                    else onUpdateNotifications(p.notifyFocus, false, p.notifyGoals, p.notifyBedtime)
                }
                ReminderSwitchRow(
                    title = "Personal usage goals",
                    subtitle = "Evening check-in at 19:00",
                    checked = p.notifyGoals,
                    tag = "switch_notify_goals"
                ) { enabled ->
                    if (enabled) requestNotifAndRun { onUpdateNotifications(p.notifyFocus, p.notifyBreaks, true, p.notifyBedtime) }
                    else onUpdateNotifications(p.notifyFocus, p.notifyBreaks, false, p.notifyBedtime)
                }
                ReminderSwitchRow(
                    title = "Bedtime routine",
                    subtitle = "Screen-free wind-down at ${p.bedtimeHour}:00",
                    checked = p.notifyBedtime,
                    tag = "switch_notify_bedtime"
                ) { enabled ->
                    if (enabled) requestNotifAndRun { onUpdateNotifications(p.notifyFocus, p.notifyBreaks, p.notifyGoals, true) }
                    else onUpdateNotifications(p.notifyFocus, p.notifyBreaks, p.notifyGoals, false)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        requestNotifAndRun {
                            ReminderScheduler.showNotification(
                                context,
                                9001,
                                "Digital Dependency Check-In",
                                "Reminders are active! Take a brief mindful break when you can."
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_test_notification_button")
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Send test reminder")
                }
            }
        }

        // Theme Mode
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("APPEARANCE")
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "System"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.DARK -> "Dark"
                                    }
                                )
                            },
                            modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Privacy Disclosure & Delete Data
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = "Privacy", tint = MaterialTheme.colorScheme.primary)
                    EyebrowText("PRIVACY & DATA CONTROL")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Only aggregate app names, package identifiers, usage durations, launch counts, categories, habits, feedback notes, and report snapshots are saved to your private account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Never collected: passwords, messages, keystrokes, contacts, or private app content. Insights are educational and never diagnose addiction or medical conditions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                ReminderSwitchRow(
                    title = "Cloud synchronization",
                    subtitle = if (state.cloudSyncEnabled) {
                        "Syncs usage summaries with your private Firebase account."
                    } else {
                        "Paused — tracking stays on this device only."
                    },
                    checked = state.cloudSyncEnabled,
                    tag = "switch_cloud_sync",
                    onCheckedChange = onToggleCloudSync
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showDeleteDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_delete_all_data_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Delete all stored data")
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete all stored data?") },
            text = {
                Text("This permanently deletes your on-device usage cache and your screen-time records, app summaries, categories, feedback notes, saved reports, habits, and assessment history from Cloud Firestore.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllData()
                        showDeleteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_all_data_button")
                ) {
                    Text("Delete permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ReminderSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
