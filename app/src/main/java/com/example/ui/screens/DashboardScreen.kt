package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.BalanceAnalytics
import com.example.ui.components.BalanceCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeatureIconBadge
import com.example.ui.components.PageHeader
import com.example.ui.components.PurposeBreakdownList
import com.example.ui.components.StatTile
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.AnalyzeTab
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.PrimaryDestination
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onNavigate: (PrimaryDestination) -> Unit,
    onOpenAnalyze: (AnalyzeTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = BalanceTheme.extended
    val goalMinutes = (state.goalHours * 60f).roundToInt().coerceAtLeast(60)
    val goalProgress = (state.todayTotalMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    val withinGoal = state.todayTotalMinutes <= goalMinutes

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = stringResource(R.string.dash_eyebrow),
                title = stringResource(R.string.dash_title),
                subtitle = stringResource(R.string.dash_subtitle),
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        // 2x2 Stats Grid
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatTile(
                        label = stringResource(R.string.dash_total_label),
                        value = BalanceAnalytics.formatMinutes(state.todayTotalMinutes),
                        subtitle = stringResource(R.string.dash_total_sub),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = stringResource(R.string.dash_sessions_label),
                        value = state.todayEntries.size.toString(),
                        subtitle = stringResource(R.string.dash_sessions_sub),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatTile(
                        label = stringResource(R.string.dash_category_label),
                        value = state.todayTopCategory,
                        subtitle = stringResource(R.string.dash_category_sub),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = stringResource(R.string.dash_indicator_label),
                        value = state.todayAnalysis.level,
                        subtitle = stringResource(R.string.dash_indicator_sub),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Daily Goal Progress Card
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        EyebrowText("DAILY GOAL PROGRESS")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (state.todayTotalMinutes == 0) {
                                "No entry for today yet"
                            } else {
                                "${BalanceAnalytics.formatMinutes(state.todayTotalMinutes)} of ${state.goalHours.roundToInt()}h goal"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (withinGoal) "Within goal" else "Over goal",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (withinGoal) ext.productiveColor else MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { goalProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    color = if (withinGoal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    trackColor = ext.barTrack
                )
            }
        }

        // Purpose Breakdown Panel
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        EyebrowText(stringResource(R.string.dash_breakdown_eyebrow))
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.dash_breakdown_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    TextButton(
                        onClick = { onOpenAnalyze(AnalyzeTab.REPORTS) },
                        modifier = Modifier.testTag("dashboard_view_reports_button")
                    ) {
                        Text(stringResource(R.string.dash_view_reports))
                    }
                }
                Spacer(Modifier.height(18.dp))
                PurposeBreakdownList(stats = state.todayBreakdown)
            }
        }

        // Helpful Reminder Insight Card
        item {
            BalanceCard(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .clickable { onOpenAnalyze(AnalyzeTab.PURPOSE) },
                containerColor = ext.softPanelBg,
                borderColor = ext.softPanelBorder
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    FeatureIconBadge(
                        icon = Icons.Rounded.AutoAwesome,
                        tint = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.surface
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EyebrowText(stringResource(R.string.dash_reminder_eyebrow))
                        Text(
                            text = if (state.todayTotalMinutes > 0) {
                                stringResource(R.string.dash_reminder_active)
                            } else {
                                stringResource(R.string.dash_reminder_empty)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.dash_reminder_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Quick Add Button
        item {
            Button(
                onClick = { onNavigate(PrimaryDestination.TRACKER) },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .testTag("dashboard_add_activity_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.padding(start = 6.dp))
                Text(stringResource(R.string.tracker_form_title))
            }
        }
    }
}
