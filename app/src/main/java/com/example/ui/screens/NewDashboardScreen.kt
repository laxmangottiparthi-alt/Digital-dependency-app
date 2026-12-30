package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.VideogameAsset
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.BalanceAnalytics
import com.example.ui.components.BalanceCard
import com.example.ui.components.CategoryPill
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeatureIconBadge
import com.example.ui.components.PageHeader
import com.example.ui.components.ScoreRing
import com.example.ui.components.StatTile
import com.example.ui.components.UsagePermissionBanner
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.AnalysisSubTab
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.DependencyUiState

@Composable
fun NewDashboardScreen(
    state: DependencyUiState,
    onRefreshUsage: () -> Unit,
    onOpenPermissionSetup: () -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onOpenAnalysis: (AnalysisSubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = BalanceTheme.extended
    val goalHours = state.profile.dailyGoalHours.toInt().coerceAtLeast(1)
    val goalMinutes = goalHours * 60
    val goalProgress = (state.todayTotalMinutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    val withinGoal = state.todayTotalMinutes <= goalMinutes
    val delta = state.patterns.dailyChangePercent

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                PageHeader(
                    eyebrow = "DIGITAL DEPENDENCY / DASHBOARD",
                    title = "Today's balance",
                    subtitle = state.lastSyncedLabel ?: if (state.hasUsagePermission) {
                        "Tap refresh to pull the latest Android usage stats."
                    } else {
                        "Grant Usage Access or log entries manually in Apps."
                    },
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRefreshUsage,
                    enabled = !state.isSyncingUsage,
                    modifier = Modifier.testTag("dashboard_refresh_button")
                ) {
                    if (state.isSyncingUsage) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh usage stats")
                    }
                }
            }
        }

        if (!state.hasUsagePermission) {
            item {
                UsagePermissionBanner(
                    onGrantClick = onOpenPermissionSetup,
                    modifier = Modifier.widthIn(max = 680.dp)
                )
            }
        }

        // Hero Wellness Score & Daily Total Card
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
                        EyebrowText("TOTAL DAILY SCREEN TIME")
                        Text(
                            text = BalanceAnalytics.formatMinutes(state.todayTotalMinutes),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = delta?.let { d ->
                                if (d > 0) "+$d% vs yesterday" else "$d% vs yesterday"
                            } ?: "Yesterday: ${BalanceAnalytics.formatMinutes(state.yesterdayTotalMinutes)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                delta == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                delta <= 0 -> ext.productiveColor
                                else -> ext.entertainmentColor
                            }
                        )
                        Text(
                            text = "Goal: ${goalHours}h · ${if (withinGoal) "Within goal" else "Over goal"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ScoreRing(
                        progress = state.wellnessScore / 100f,
                        centerValue = state.wellnessScore.toString(),
                        centerLabel = "Wellness",
                        ringColor = if (state.wellnessScore >= 65) ext.productiveColor else MaterialTheme.colorScheme.primary,
                        size = 118.dp,
                        strokeWidth = 10.dp
                    )
                }
                Spacer(Modifier.height(14.dp))
                LinearProgressIndicator(
                    progress = { goalProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(9.dp)),
                    color = if (withinGoal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    trackColor = MaterialTheme.colorScheme.surface
                )
            }
        }

        // Study/Productive vs Entertainment/Social/Gaming + App count
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BalanceCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                        FeatureIconBadge(
                            icon = Icons.Rounded.School,
                            tint = ext.learningColor,
                            backgroundColor = ext.learningBg,
                            size = 36.dp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Study & productive", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(BalanceAnalytics.formatMinutes(state.productiveMinutes), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    BalanceCard(modifier = Modifier.weight(1f), contentPadding = 14.dp) {
                        FeatureIconBadge(
                            icon = Icons.Rounded.VideogameAsset,
                            tint = ext.entertainmentColor,
                            backgroundColor = ext.entertainmentBg,
                            size = 36.dp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("Social & entertainment", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(BalanceAnalytics.formatMinutes(state.leisureMinutes), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Apps used today",
                        value = state.todayApps.size.toString(),
                        subtitle = "Distinct apps recorded",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Daily habits done",
                        value = "${state.todayCompletedHabits.size}/${BalanceAnalytics.HABITS.size}",
                        subtitle = state.dailyQuote,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Most-used apps preview
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        EyebrowText("MOST-USED APPS")
                        Text("Top activity today", style = MaterialTheme.typography.headlineMedium)
                    }
                    TextButton(
                        onClick = { onNavigate(AppDestination.APPS) },
                        modifier = Modifier.testTag("dashboard_see_all_apps_button")
                    ) {
                        Text("See all")
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (state.todayApps.isEmpty()) {
                    Text(
                        text = "No app activity recorded for today yet. Sync Usage Access or add an entry in the Apps tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.todayApps.take(5).forEach { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(AppDestination.APPS) }
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(app.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("${app.launchCount} open(s) · Longest ${app.longestSessionMinutes}m", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            }
        }

        // Weekly chart preview
        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        EyebrowText("WEEKLY SCREEN TIME")
                        Text("Last 7 days", style = MaterialTheme.typography.headlineMedium)
                    }
                    TextButton(
                        onClick = { onNavigate(AppDestination.REPORTS) },
                        modifier = Modifier.testTag("dashboard_open_reports_button")
                    ) {
                        Text("Reports")
                    }
                }
                Spacer(Modifier.height(14.dp))
                val last7Days = state.rangeReport.days.takeLast(7)
                WeeklyBarChart(
                    days = last7Days,
                    goalMinutes = goalMinutes
                )
            }
        }

        // Smart suggestion teaser
        state.suggestions.firstOrNull()?.let { topTip ->
            item {
                Surface(
                    onClick = { onOpenAnalysis(AnalysisSubTab.FEEDBACK) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .testTag("dashboard_feedback_teaser")
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        FeatureIconBadge(
                            icon = Icons.Rounded.AutoAwesome,
                            tint = MaterialTheme.colorScheme.primary,
                            backgroundColor = ext.violetBg
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            EyebrowText("SMART FEEDBACK")
                            Text(topTip.title, style = MaterialTheme.typography.titleLarge)
                            Text(topTip.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
