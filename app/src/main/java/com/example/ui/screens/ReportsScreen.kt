package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.RangeReport
import com.example.domain.BalanceAnalytics
import com.example.ui.components.BalanceCard
import com.example.ui.components.CategoryBarBreakdown
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.CategoryPill
import com.example.ui.components.EyebrowText
import com.example.ui.components.PageHeader
import com.example.ui.components.ScoreRing
import com.example.ui.components.StatTile
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.DependencyUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    state: DependencyUiState,
    onDateRangeSelected: (String, String) -> Unit,
    onSaveSnapshot: (RangeReport) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = BalanceTheme.extended
    val report = state.rangeReport
    val goalMinutes = (state.profile.dailyGoalHours.toInt().coerceAtLeast(1)) * 60
    var showDatePicker by remember { mutableStateOf(false) }

    val todayKey = BalanceAnalytics.todayKey()
    val weekStart = BalanceAnalytics.dateKeyDaysAgo(6)
    val monthStart = BalanceAnalytics.dateKeyDaysAgo(29)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "USAGE REPORTS",
                title = "Trends & progress",
                subtitle = "Compare daily and weekly activity, inspect categories, and save cloud snapshots.",
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        // Date Range selector
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp), contentPadding = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.reportStartDate} to ${state.reportEndDate}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.testTag("reports_custom_range_button")
                    ) {
                        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Custom")
                    }
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.reportStartDate == todayKey && state.reportEndDate == todayKey,
                        onClick = { onDateRangeSelected(todayKey, todayKey) },
                        label = { Text("Today") },
                        modifier = Modifier.testTag("reports_preset_today")
                    )
                    FilterChip(
                        selected = state.reportStartDate == weekStart && state.reportEndDate == todayKey,
                        onClick = { onDateRangeSelected(weekStart, todayKey) },
                        label = { Text("7 days") },
                        modifier = Modifier.testTag("reports_preset_7d")
                    )
                    FilterChip(
                        selected = state.reportStartDate == monthStart && state.reportEndDate == todayKey,
                        onClick = { onDateRangeSelected(monthStart, todayKey) },
                        label = { Text("30 days") },
                        modifier = Modifier.testTag("reports_preset_30d")
                    )
                }
            }
        }

        // Summary KPIs
        item {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        label = "Total screen time",
                        value = BalanceAnalytics.formatMinutes(report.totalMinutes),
                        subtitle = "Across ${report.days.size} day(s)",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Daily average",
                        value = BalanceAnalytics.formatMinutes(report.dailyAverageMinutes),
                        subtitle = "Goal: ${state.profile.dailyGoalHours}h/day",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        label = "Apps used",
                        value = report.appCount.toString(),
                        subtitle = "Distinct apps in range",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Days within goal",
                        value = report.daysWithinGoal.toString(),
                        subtitle = "Tracked days ≤ ${state.profile.dailyGoalHours}h",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Trend comparison & Wellness progress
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
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EyebrowText("USAGE TREND & WELLNESS")
                        val trend = report.trendPercent
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (trend != null) {
                                Icon(
                                    imageVector = if (trend <= 0) Icons.AutoMirrored.Rounded.TrendingDown else Icons.AutoMirrored.Rounded.TrendingUp,
                                    contentDescription = if (trend <= 0) "Usage decreased" else "Usage increased",
                                    tint = if (trend <= 0) ext.productiveColor else ext.entertainmentColor
                                )
                                Text(
                                    text = if (trend > 0) "+$trend%" else "$trend%",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = if (trend <= 0) ext.productiveColor else ext.entertainmentColor
                                )
                            } else {
                                Text("Needs 2+ days", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                        Text(
                            text = if (trend != null) {
                                "Second half of the selected period compared with the first half."
                            } else {
                                "Select at least 2 days with recorded usage to see a trend comparison."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ScoreRing(
                        progress = report.wellnessScore / 100f,
                        centerValue = report.wellnessScore.toString(),
                        centerLabel = "Progress",
                        ringColor = if (report.wellnessScore >= 65) ext.productiveColor else MaterialTheme.colorScheme.primary,
                        size = 114.dp,
                        strokeWidth = 10.dp
                    )
                }
            }
        }

        // Daily bar chart
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("DAILY USAGE CHART")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (report.days.size > 10) "Recent 10 days shown" else "Daily totals vs goal",
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(Modifier.height(14.dp))
                WeeklyBarChart(
                    days = report.days.takeLast(10),
                    goalMinutes = goalMinutes
                )
            }
        }

        // Category breakdown chart
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("CATEGORY-WISE CHART")
                Spacer(Modifier.height(4.dp))
                Text("Distribution across 6 categories", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(14.dp))
                CategoryDonutChart(items = report.categoryBreakdown)
                Spacer(Modifier.height(16.dp))
                CategoryBarBreakdown(items = report.categoryBreakdown)
            }
        }

        // Most-used apps report
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("MOST-USED APPS REPORT")
                Spacer(Modifier.height(4.dp))
                Text("Top apps in range", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                if (report.topApps.isEmpty()) {
                    Text(
                        text = "No usage data found for this date range.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        report.topApps.forEachIndexed { idx, app ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${app.appName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${app.launchCount} open(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CategoryPill(app.resolvedCategory())
                                    Text(BalanceAnalytics.formatMinutes(app.minutes.toInt()), style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { onSaveSnapshot(report) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reports_save_snapshot_button")
                ) {
                    Icon(Icons.Rounded.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Save report snapshot")
                }
            }
        }

        if (state.savedReports.isNotEmpty()) {
            item {
                EyebrowText("SAVED CLOUD SNAPSHOTS")
            }
            items(state.savedReports.take(8)) { snap ->
                BalanceCard(modifier = Modifier.widthIn(max = 680.dp), contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${snap.startDate} – ${snap.endDate}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Top: ${snap.topAppName} · ${snap.topCategory}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(BalanceAnalytics.formatMinutes(snap.totalMinutes.toInt()), style = MaterialTheme.typography.titleSmall)
                            Text("Score ${snap.wellnessScore}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDateRangePickerState()
        AlertDialog(
            onDismissRequest = { showDatePicker = false },
            title = { Text("Select report date range") },
            text = {
                DateRangePicker(
                    state = pickerState,
                    modifier = Modifier.height(420.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val s = pickerState.selectedStartDateMillis
                        val e = pickerState.selectedEndDateMillis
                        if (s != null && e != null) {
                            onDateRangeSelected(
                                BalanceAnalytics.formatDateFromMillis(s),
                                BalanceAnalytics.formatDateFromMillis(e)
                            )
                        }
                        showDatePicker = false
                    },
                    enabled = pickerState.selectedStartDateMillis != null && pickerState.selectedEndDateMillis != null
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        )
    }
}
