package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UsagePurpose
import com.example.domain.BalanceAnalytics
import com.example.ui.components.BalanceCard
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeatureIconBadge
import com.example.ui.components.PageHeader
import com.example.ui.components.PurposeBreakdownList
import com.example.ui.components.ScoreRing
import com.example.ui.components.StatTile
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.AnalyzeTab
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.PrimaryDestination
import kotlin.math.roundToInt

@Composable
fun AnalyzeScreen(
    state: DashboardUiState,
    activeTab: AnalyzeTab,
    onTabSelected: (AnalyzeTab) -> Unit,
    onNavigate: (PrimaryDestination) -> Unit,
    onSaveAssessment: (Int) -> Unit,
    onClearAssessment: () -> Unit,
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
            AnalyzeTab.entries.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = activeTab == tab,
                    onClick = { onTabSelected(tab) },
                    shape = SegmentedButtonDefaults.itemShape(index, AnalyzeTab.entries.size),
                    modifier = Modifier.testTag("analyze_tab_${tab.name.lowercase()}")
                ) {
                    Text(tab.label, maxLines = 1)
                }
            }
        }

        when (activeTab) {
            AnalyzeTab.INDICATOR -> IndicatorSection(state = state, onNavigate = onNavigate)
            AnalyzeTab.REPORTS -> ReportsSection(state = state)
            AnalyzeTab.PURPOSE -> PurposeSection(state = state)
            AnalyzeTab.QUIZ -> AssessmentSection(
                state = state,
                onSaveAssessment = onSaveAssessment,
                onClearAssessment = onClearAssessment
            )
        }
    }
}

@Composable
private fun IndicatorSection(
    state: DashboardUiState,
    onNavigate: (PrimaryDestination) -> Unit
) {
    val analysis = state.overallAnalysis
    val ext = BalanceTheme.extended
    val ringColor = when {
        analysis.score == null -> MaterialTheme.colorScheme.primary
        analysis.score < 25 -> ext.productiveColor
        analysis.score < 55 -> ext.entertainmentColor
        else -> MaterialTheme.colorScheme.error
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "DIGITAL BALANCE / DEPENDENCY ANALYZER",
                title = stringResource(R.string.analyzer_title),
                subtitle = stringResource(R.string.analyzer_subtitle),
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    EyebrowText(stringResource(R.string.analyzer_score_eyebrow))
                    Spacer(Modifier.height(18.dp))
                    ScoreRing(
                        progress = (analysis.score ?: 0) / 100f,
                        centerValue = analysis.score?.toString() ?: "—",
                        centerLabel = "/ 100",
                        ringColor = ringColor
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = analysis.level,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = analysis.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.analyzer_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText(stringResource(R.string.analyzer_signals_eyebrow))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.analyzer_signals_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(14.dp))
                val signals = listOf(
                    "Recorded duration" to BalanceAnalytics.formatMinutes(analysis.totalMinutes),
                    "Entertainment share" to (analysis.entertainmentPercent?.let { "$it%" } ?: "—"),
                    "Days represented" to analysis.daysRepresented.toString(),
                    "Entries analyzed" to analysis.entryCount.toString()
                )
                signals.forEachIndexed { index, (label, value) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (index < signals.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText(stringResource(R.string.analyzer_next_step))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = analysis.actionTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = analysis.advice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { onNavigate(PrimaryDestination.TRACKER) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("analyzer_record_usage_button")
                ) {
                    Text("Record usage")
                }
            }
        }
    }
}

@Composable
private fun ReportsSection(state: DashboardUiState) {
    val report = state.weeklyReport
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "DIGITAL BALANCE / USAGE REPORTS",
                title = stringResource(R.string.reports_title),
                subtitle = stringResource(R.string.reports_subtitle),
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile(
                    label = stringResource(R.string.reports_last_7),
                    value = BalanceAnalytics.formatMinutes(report.totalMinutes),
                    subtitle = "Total recorded",
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = stringResource(R.string.reports_daily_avg),
                    value = "${report.dailyAverageMinutes}m",
                    subtitle = "Over 7 days",
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = stringResource(R.string.reports_entries),
                    value = report.entryCount.toString(),
                    subtitle = "Activities",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        EyebrowText("LAST 7 DAYS")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.reports_chart_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Goal: ${state.goalHours.roundToInt()}h",
                        style = MaterialTheme.typography.labelLarge,
                        color = BalanceTheme.extended.learningColor
                    )
                }
                Spacer(Modifier.height(16.dp))
                WeeklyBarChart(
                    days = report.days,
                    goalMinutes = (state.goalHours * 60f).roundToInt()
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Days within goal: ${report.daysWithinGoal} of ${report.daysWithEntries} active days · Habits done (7 days): ${state.weekHabitsCount} of ${BalanceAnalytics.HABITS.size * 7}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("CATEGORY VIEW")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.reports_purpose_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(16.dp))
                PurposeBreakdownList(stats = report.purposeBreakdown)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.reports_device_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PurposeSection(state: DashboardUiState) {
    val ext = BalanceTheme.extended
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "DIGITAL BALANCE / PURPOSE ANALYSIS",
                title = stringResource(R.string.purpose_title),
                subtitle = stringResource(R.string.purpose_subtitle),
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UsagePurpose.entries.forEach { purpose ->
                    val (icon, tint, bg) = when (purpose) {
                        UsagePurpose.LEARNING -> Triple(Icons.Rounded.EditNote, ext.learningColor, ext.learningBg)
                        UsagePurpose.PRODUCTIVE -> Triple(Icons.Rounded.WorkOutline, ext.productiveColor, ext.productiveBg)
                        UsagePurpose.ENTERTAINMENT -> Triple(Icons.Rounded.MusicNote, ext.entertainmentColor, ext.entertainmentBg)
                    }
                    BalanceCard {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            FeatureIconBadge(icon = icon, tint = tint, backgroundColor = bg)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = purpose.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = purpose.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = purpose.tagline.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            BalanceCard(modifier = Modifier.widthIn(max = 680.dp)) {
                EyebrowText("YOUR RECORDED PURPOSES")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.purpose_summary_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(16.dp))
                PurposeBreakdownList(stats = state.allTimeBreakdown)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.purpose_summary_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssessmentSection(
    state: DashboardUiState,
    onSaveAssessment: (Int) -> Unit,
    onClearAssessment: () -> Unit
) {
    val ext = BalanceTheme.extended
    val answers = remember { mutableStateMapOf<Int, Int>() }
    var quizError by remember { mutableStateOf<String?>(null) }
    val progress = answers.size.toFloat() / BalanceAnalytics.ASSESSMENT_QUESTIONS.size.toFloat()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            PageHeader(
                eyebrow = "DIGITAL BALANCE / SELF-ASSESSMENT",
                title = stringResource(R.string.assessment_title),
                subtitle = stringResource(R.string.assessment_disclaimer),
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }

        // Saved result banner if available
        state.latestAssessment?.let { result ->
            item {
                val (badgeBg, badgeFg) = when (result.level) {
                    "Low" -> ext.productiveBg to ext.productiveColor
                    "Moderate" -> ext.entertainmentBg to ext.entertainmentColor
                    else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                }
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
                            text = "${result.level} dependency",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = badgeBg
                        ) {
                            Text(
                                text = "${result.score} / 45",
                                style = MaterialTheme.typography.labelLarge,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = result.tip,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Last taken: ${result.date} · ${stringResource(R.string.assessment_disclaimer)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${answers.size} of ${BalanceAnalytics.ASSESSMENT_QUESTIONS.size} answered",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    trackColor = ext.barTrack
                )
            }
        }

        BalanceAnalytics.ASSESSMENT_QUESTIONS.forEachIndexed { qIndex, question ->
            item(key = "quiz_q_$qIndex") {
                BalanceCard(
                    modifier = Modifier.widthIn(max = 680.dp),
                    contentPadding = 16.dp
                ) {
                    Text(
                        text = "${qIndex + 1}. $question",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BalanceAnalytics.ASSESSMENT_OPTIONS.forEachIndexed { value, label ->
                            FilterChip(
                                selected = answers[qIndex] == value,
                                onClick = {
                                    answers[qIndex] = value
                                    quizError = null
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ext.softPanelBg,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (quizError != null) {
                    Text(
                        text = quizError ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            if (answers.size < BalanceAnalytics.ASSESSMENT_QUESTIONS.size) {
                                val remaining = BalanceAnalytics.ASSESSMENT_QUESTIONS.size - answers.size
                                quizError = "Answer all questions. $remaining left."
                            } else {
                                quizError = null
                                onSaveAssessment(answers.values.sum())
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("assessment_submit_button")
                    ) {
                        Text(stringResource(R.string.assessment_submit))
                    }
                    if (answers.isNotEmpty() || state.latestAssessment != null) {
                        OutlinedButton(
                            onClick = {
                                answers.clear()
                                quizError = null
                                onClearAssessment()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.testTag("assessment_clear_button")
                        ) {
                            Text(stringResource(R.string.assessment_retake))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}
