package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UsagePurpose
import com.example.domain.BalanceAnalytics
import com.example.ui.components.BalanceCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeatureIconBadge
import com.example.ui.components.PageHeader
import com.example.ui.components.PurposePill
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.DashboardUiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackerScreen(
    state: DashboardUiState,
    onAddEntry: (name: String, minutes: Int, purpose: UsagePurpose, date: String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAllEntries: () -> Unit,
    onGoalChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = BalanceTheme.extended
    var appName by rememberSaveable { mutableStateOf("") }
    var durationText by rememberSaveable { mutableStateOf("") }
    var selectedPurpose by rememberSaveable { mutableStateOf(UsagePurpose.LEARNING) }
    var dateText by rememberSaveable { mutableStateOf(BalanceAnalytics.todayKey()) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    val invalidMsg = stringResource(R.string.tracker_invalid_msg)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = stringResource(R.string.tracker_eyebrow),
                title = stringResource(R.string.tracker_title),
                subtitle = stringResource(R.string.tracker_subtitle),
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        // Add Activity Form
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText(stringResource(R.string.tracker_form_eyebrow))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.tracker_form_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = appName,
                    onValueChange = {
                        if (it.length <= 50) appName = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.tracker_field_app)) },
                    placeholder = { Text(stringResource(R.string.tracker_field_app_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tracker_app_name_input")
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = durationText,
                    onValueChange = { value ->
                        if (value.all { it.isDigit() } && value.length <= 4) {
                            durationText = value
                            errorMessage = null
                        }
                    },
                    label = { Text(stringResource(R.string.tracker_field_duration)) },
                    placeholder = { Text(stringResource(R.string.tracker_field_duration_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tracker_duration_input")
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = stringResource(R.string.tracker_field_purpose),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UsagePurpose.entries.forEach { purpose ->
                        FilterChip(
                            selected = selectedPurpose == purpose,
                            onClick = { selectedPurpose = purpose },
                            label = { Text(purpose.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ext.softPanelBg,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("purpose_chip_${purpose.name.lowercase()}")
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tracker_date_button")
                ) {
                    Icon(
                        Icons.Rounded.CalendarToday,
                        contentDescription = stringResource(R.string.tracker_field_date)
                    )
                    Spacer(Modifier.padding(start = 8.dp))
                    Text("${stringResource(R.string.tracker_field_date)}: $dateText")
                }

                if (errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = {
                        val trimmed = appName.trim()
                        val mins = durationText.toIntOrNull()
                        if (trimmed.isEmpty() || mins == null || mins !in 1..1440 || !BalanceAnalytics.isValidIsoDate(dateText)) {
                            errorMessage = invalidMsg
                        } else {
                            onAddEntry(trimmed, mins, selectedPurpose, dateText)
                            appName = ""
                            durationText = ""
                            dateText = BalanceAnalytics.todayKey()
                            errorMessage = null
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tracker_save_button")
                ) {
                    Text(stringResource(R.string.tracker_submit))
                }
            }
        }

        // Daily Goal Setting (from script.js tracker.html)
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.tracker_goal_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${state.goalHours.roundToInt()} h / day",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = state.goalHours,
                    onValueChange = { onGoalChanged(it.roundToInt().toFloat()) },
                    valueRange = 1f..12f,
                    steps = 10,
                    modifier = Modifier.testTag("tracker_goal_slider")
                )
            }
        }

        // Manual tracking info note
        item {
            BalanceCard(
                modifier = Modifier.widthIn(max = 680.dp),
                containerColor = ext.softPanelBg,
                borderColor = ext.softPanelBorder
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FeatureIconBadge(
                        icon = Icons.Rounded.Info,
                        tint = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        size = 40.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EyebrowText("PLEASE NOTE")
                        Text(
                            text = stringResource(R.string.tracker_manual_note_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.tracker_manual_note_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Recent Entries Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    EyebrowText("RECENT ACTIVITY")
                    Text(
                        text = stringResource(R.string.tracker_recent_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (state.entries.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier.testTag("tracker_clear_all_button")
                    ) {
                        Text(
                            text = stringResource(R.string.tracker_clear_all),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        if (state.entries.isEmpty()) {
            item {
                BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Text(
                        text = stringResource(R.string.tracker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(state.entries, key = { it.id }) { entry ->
                BalanceCard(
                    modifier = Modifier.widthIn(max = 680.dp),
                    contentPadding = 14.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PurposePill(entry.purpose)
                                Text(
                                    text = entry.date,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = BalanceAnalytics.formatMinutes(entry.minutes),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = { onDeleteEntry(entry.id) },
                                modifier = Modifier.testTag("delete_entry_${entry.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.delete),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0f),
                        thickness = 0.dp
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            dateText = BalanceAnalytics.formatDateFromMillis(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.tracker_clear_confirm_title)) },
            text = { Text(stringResource(R.string.tracker_clear_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllEntries()
                        showClearDialog = false
                    }
                ) {
                    Text(
                        stringResource(R.string.tracker_clear_all),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
