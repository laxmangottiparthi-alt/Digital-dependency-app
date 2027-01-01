package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.alerts.AlertSoundOption
import com.example.alerts.NotificationPriorityLevel
import com.example.alerts.RoutineReminder
import com.example.alerts.SmartAlertsConfig
import com.example.alerts.SmartNotificationManager
import com.example.ui.components.BalanceCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.PageHeader
import com.example.ui.theme.BalanceTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyRoutineSection(
    routines: List<RoutineReminder>,
    config: SmartAlertsConfig,
    onSaveRoutine: (RoutineReminder) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onToggleCompleted: (String, Boolean) -> Unit,
    onSnoozeRoutine: (RoutineReminder) -> Unit
) {
    var editing by remember { mutableStateOf<RoutineReminder?>(null) }
    var creating by remember { mutableStateOf(false) }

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
                PageHeader(
                    eyebrow = "DAILY ROUTINE REMINDERS",
                    title = "Healthy rhythm",
                    subtitle = "Schedule meals, study blocks, breaks, walking, and sleep.",
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { creating = true },
                    modifier = Modifier.testTag("routine_add_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Add")
                }
            }
        }

        items(routines, key = { it.id }) { reminder ->
            val completed = reminder.isCompletedToday()
            BalanceCard(
                modifier = Modifier.widthIn(max = 680.dp),
                containerColor = if (completed) BalanceTheme.extended.productiveBg else MaterialTheme.colorScheme.surface,
                contentPadding = 14.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(reminder.formattedTime(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("· ${reminder.repeatSummary()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(reminder.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(reminder.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = reminder.enabled,
                        onCheckedChange = { on -> onSaveRoutine(reminder.copy(enabled = on)) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = completed,
                        onClick = { onToggleCompleted(reminder.id, !completed) },
                        leadingIcon = {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(if (completed) "Done today" else "Mark done") }
                    )
                    OutlinedButton(onClick = { onSnoozeRoutine(reminder) }) {
                        Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Snooze ${config.snoozeMinutes}m")
                    }
                    IconButton(onClick = { editing = reminder }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit reminder")
                    }
                    IconButton(onClick = { onDeleteRoutine(reminder.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete reminder")
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        RoutineEditorDialog(
            initial = editing,
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { updated ->
                onSaveRoutine(updated)
                creating = false
                editing = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RoutineEditorDialog(
    initial: RoutineReminder?,
    onDismiss: () -> Unit,
    onSave: (RoutineReminder) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var message by remember { mutableStateOf(initial?.message ?: "") }
    val timeState = rememberTimePickerState(
        initialHour = initial?.hour ?: 9,
        initialMinute = initial?.minute ?: 0,
        is24Hour = false
    )
    var repeatDays by remember { mutableStateOf(initial?.repeatDays ?: RoutineReminder.ALL_DAYS) }
    var sound by remember { mutableStateOf(initial?.soundOption ?: AlertSoundOption.GENTLE_ALARM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New routine reminder" else "Edit reminder") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Reminder title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Notification message") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    TimePicker(state = timeState)
                }
                item {
                    Text("Repeat days", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RoutineReminder.DAY_ORDER.forEach { day ->
                            val selected = day in repeatDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    repeatDays = if (selected) (repeatDays - day).ifEmpty { RoutineReminder.ALL_DAYS }
                                    else repeatDays + day
                                },
                                label = { Text(RoutineReminder.dayShortLabel(day)) }
                            )
                        }
                    }
                }
                item {
                    Text("Sound", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            AlertSoundOption.DEFAULT_NOTIFICATION,
                            AlertSoundOption.GENTLE_ALARM,
                            AlertSoundOption.RINGTONE_SHORT,
                            AlertSoundOption.SILENT
                        ).forEach { opt ->
                            FilterChip(
                                selected = sound == opt,
                                onClick = { sound = opt },
                                label = { Text(opt.label) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim().ifEmpty { "Mindful reminder" }
                    val cleanMsg = message.trim().ifEmpty { "Take a brief pause from your screen." }
                    onSave(
                        (initial ?: RoutineReminder(title = cleanTitle, message = cleanMsg, hour = timeState.hour, minute = timeState.minute)).copy(
                            title = cleanTitle,
                            message = cleanMsg,
                            hour = timeState.hour,
                            minute = timeState.minute,
                            repeatDays = repeatDays,
                            soundOption = sound
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlertSettingsSection(
    config: SmartAlertsConfig,
    notifGranted: Boolean,
    onRequestNotif: () -> Unit,
    onUpdateConfig: ((SmartAlertsConfig) -> SmartAlertsConfig) -> SmartAlertsConfig,
    onResetDefaults: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showResetDialog by remember { mutableStateOf(false) }
    var pickingForRoutine by remember { mutableStateOf(false) }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (uri != null) {
                if (pickingForRoutine) {
                    onUpdateConfig { it.copy(routineAlertSound = AlertSoundOption.CUSTOM, routineCustomSoundUri = uri.toString()) }
                } else {
                    onUpdateConfig { it.copy(usageAlertSound = AlertSoundOption.CUSTOM, usageCustomSoundUri = uri.toString()) }
                }
                onShowMessage("Custom notification sound saved.")
            }
        }
    }

    val openRingtonePicker: (Boolean) -> Unit = { forRoutine ->
        pickingForRoutine = forRoutine
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, if (forRoutine) "Routine reminder sound" else "Usage alert sound")
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
        }
        runCatching { ringtoneLauncher.launch(intent) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "ALERT SETTINGS",
                title = "Sound, timing & preferences",
                subtitle = "Changes save automatically and apply immediately to notifications.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        // General & Sound
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("SOUND & VIBRATION")
                Spacer(Modifier.height(6.dp))
                ToggleLine("Master switch", "Enable all smart alerts & reminders", config.masterEnabled) { on ->
                    onUpdateConfig { it.copy(masterEnabled = on) }
                }
                ToggleLine("Notification sound", "Respects silent mode & Do Not Disturb", config.soundEnabled) { on ->
                    onUpdateConfig { it.copy(soundEnabled = on) }
                }
                ToggleLine("Vibration", "Vibrate when alerts arrive", config.vibrationEnabled) { on ->
                    onUpdateConfig { it.copy(vibrationEnabled = on) }
                }
                ToggleLine("Smart feedback alerts", "Optional daily summary insight notification", config.smartFeedbackNotificationsEnabled) { on ->
                    onUpdateConfig { it.copy(smartFeedbackNotificationsEnabled = on) }
                }
            }
        }

        // Sound selection
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("USAGE ALERT SOUND")
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlertSoundOption.entries.filter { it != AlertSoundOption.CUSTOM }.forEach { opt ->
                        FilterChip(
                            selected = config.usageAlertSound == opt,
                            onClick = { onUpdateConfig { it.copy(usageAlertSound = opt) } },
                            label = { Text(opt.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { openRingtonePicker(false) }) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Pick custom")
                    }
                    OutlinedButton(onClick = {
                        val played = SmartNotificationManager.playPreviewSound(context, config.usageAlertSound, config.usageCustomSoundUri)
                        if (!played) onShowMessage("Muted by Silent mode, DND, or Silent sound setting.")
                    }) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Preview")
                    }
                }

                Spacer(Modifier.height(14.dp))
                EyebrowText("DAILY ROUTINE SOUND")
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlertSoundOption.entries.filter { it != AlertSoundOption.CUSTOM }.forEach { opt ->
                        FilterChip(
                            selected = config.routineAlertSound == opt,
                            onClick = { onUpdateConfig { it.copy(routineAlertSound = opt) } },
                            label = { Text(opt.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { openRingtonePicker(true) }) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Pick custom")
                    }
                    OutlinedButton(onClick = {
                        val played = SmartNotificationManager.playPreviewSound(context, config.routineAlertSound, config.routineCustomSoundUri)
                        if (!played) onShowMessage("Muted by Silent mode, DND, or Silent sound setting.")
                    }) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Preview")
                    }
                }

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (!notifGranted) onRequestNotif()
                        val sent = SmartNotificationManager.sendTestNotification(context, isRoutineSound = false)
                        onShowMessage(if (sent) "Test notification sent." else "Grant notification permission first.")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alerts_test_sound_notification_btn")
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Test notification sound")
                }
            }
        }

        // Total Screen-Time Target & Snooze / Quiet Hours / Priority
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("TARGETS, SNOOZE & QUIET HOURS")
                Spacer(Modifier.height(8.dp))
                var targetSlider by remember(config.totalTargetMinutes) {
                    mutableFloatStateOf(config.totalTargetMinutes.toFloat().coerceIn(60f, 600f))
                }
                Text("Daily target: ${targetSlider.roundToInt() / 60}h ${targetSlider.roundToInt() % 60}m", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = targetSlider,
                    onValueChange = { targetSlider = it },
                    onValueChangeFinished = {
                        onUpdateConfig { it.copy(totalTargetMinutes = targetSlider.roundToInt().coerceIn(30, 960)) }
                    },
                    valueRange = 60f..600f,
                    steps = 17
                )
                Spacer(Modifier.height(8.dp))
                Text("Snooze duration", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15).forEach { m ->
                        FilterChip(
                            selected = config.snoozeMinutes == m,
                            onClick = { onUpdateConfig { it.copy(snoozeMinutes = m) } },
                            label = { Text("${m} min") }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Notification priority", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NotificationPriorityLevel.entries.forEach { p ->
                        FilterChip(
                            selected = config.priority == p,
                            onClick = { onUpdateConfig { it.copy(priority = p) } },
                            label = { Text(p.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                ToggleLine("Quiet hours", "Silence alerts from ${config.quietStartHour}:00 to ${config.quietEndHour}:00", config.quietHoursEnabled) { on ->
                    onUpdateConfig { it.copy(quietHoursEnabled = on) }
                }
                if (config.quietHoursEnabled) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(21 to 6, 22 to 7, 23 to 7, 0 to 8).forEach { (s, e) ->
                            FilterChip(
                                selected = config.quietStartHour == s && config.quietEndHour == e,
                                onClick = { onUpdateConfig { it.copy(quietStartHour = s, quietEndHour = e) } },
                                label = { Text("$s:00–$e:00") }
                            )
                        }
                    }
                }
            }
        }

        // Reset
        item {
            OutlinedButton(
                onClick = { showResetDialog = true },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("Reset Smart Alerts to defaults")
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Smart Alerts & Reminders?") },
            text = { Text("Restores the 10 default routine reminders and default 50%/80%/100% alert preferences.") },
            confirmButton = {
                Button(onClick = {
                    onResetDefaults()
                    showResetDialog = false
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ToggleLine(
    title: String,
    subtitle: String,
    checked: Boolean,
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
