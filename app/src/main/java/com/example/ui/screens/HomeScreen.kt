package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.R
import com.example.domain.BalanceAnalytics
import com.example.ui.components.BalanceCard
import com.example.ui.components.CtaGradientBand
import com.example.ui.components.EyebrowText
import com.example.ui.components.FeatureIconBadge
import com.example.ui.components.PulseStatusNote
import com.example.ui.theme.BalanceTheme
import com.example.ui.viewmodel.AnalyzeTab
import com.example.ui.viewmodel.DashboardUiState
import com.example.ui.viewmodel.PrimaryDestination
import com.example.ui.viewmodel.WellnessTab

@Composable
fun HomeScreen(
    state: DashboardUiState,
    onNavigate: (PrimaryDestination) -> Unit,
    onOpenAnalyze: (AnalyzeTab) -> Unit,
    onOpenWellness: (WellnessTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = BalanceTheme.extended
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_balance)
    } else null

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                EyebrowText(stringResource(R.string.home_eyebrow))

                Text(
                    text = buildAnnotatedString {
                        append("Make technology work ")
                        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                            append("for you.")
                        }
                    },
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { onNavigate(PrimaryDestination.DASHBOARD) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("home_explore_dashboard_button")
                    ) {
                        Text(stringResource(R.string.home_cta_dashboard))
                        Spacer(Modifier.size(6.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = { onNavigate(PrimaryDestination.TRACKER) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                        modifier = Modifier.testTag("home_add_usage_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(stringResource(R.string.home_cta_track))
                    }
                }

                PulseStatusNote(stringResource(R.string.home_device_note))
            }
        }

        // Hero Preview Card with generated editorial banner
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AsyncImage(
                        model = R.drawable.img_hero_balance,
                        contentDescription = stringResource(R.string.hero_banner_desc),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    )
                    // Bottom scrim so overlaid summary card stays razor-sharp in light and dark modes
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = ext.softPanelBg,
                                border = BorderStroke(1.dp, ext.softPanelBorder)
                            ) {
                                Text(
                                    text = "Today",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = if (state.entries.size >= 3) state.overallAnalysis.level else "Add entries",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.productiveColor
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = BalanceAnalytics.formatMinutes(state.todayTotalMinutes),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Recorded screen time",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${state.wellnessScore}",
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Wellness score",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily Quote Card (from script.js)
        item {
            BalanceCard(
                modifier = Modifier.widthIn(max = 680.dp),
                containerColor = ext.softPanelBg,
                borderColor = ext.softPanelBorder,
                contentPadding = 18.dp
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FeatureIconBadge(
                        icon = Icons.Rounded.FormatQuote,
                        tint = MaterialTheme.colorScheme.primary,
                        backgroundColor = MaterialTheme.colorScheme.surface
                    )
                    Column {
                        EyebrowText("DAILY REFLECTION")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = state.dailyQuote,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Section Heading + 4 Core Pillars
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EyebrowText(stringResource(R.string.home_section_eyebrow))
                Text(
                    text = stringResource(R.string.home_section_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.home_section_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FeatureMiniCard(
                        icon = Icons.Rounded.Schedule,
                        title = "Know your time",
                        body = "Record usage duration and frequency to see how your day is spent.",
                        iconTint = MaterialTheme.colorScheme.primary,
                        iconBg = ext.violetBg,
                        modifier = Modifier.weight(1f)
                    )
                    FeatureMiniCard(
                        icon = Icons.Rounded.TrackChanges,
                        title = "Understand purpose",
                        body = "Separate learning, productive work and entertainment activity.",
                        iconTint = ext.learningColor,
                        iconBg = ext.learningBg,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FeatureMiniCard(
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        title = "Spot patterns",
                        body = "Review usage trends and notice when your screen time rises.",
                        iconTint = ext.entertainmentColor,
                        iconBg = ext.entertainmentBg,
                        modifier = Modifier.weight(1f)
                    )
                    FeatureMiniCard(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Build better habits",
                        body = "Get practical suggestions to support focus and balance.",
                        iconTint = ext.productiveColor,
                        iconBg = ext.productiveBg,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick shortcuts to Assessment, Focus, Habits, Tips
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EyebrowText(stringResource(R.string.home_quick_tools))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickToolTile(
                        title = "Focus timer",
                        subtitle = "${state.todayCompletedHabits.size}/5 habits today",
                        icon = Icons.Rounded.Timer,
                        onClick = { onOpenWellness(WellnessTab.FOCUS) },
                        modifier = Modifier.weight(1f),
                        testTag = "quick_focus_tile"
                    )
                    QuickToolTile(
                        title = "Assessment",
                        subtitle = state.latestAssessment?.let { "${it.level} (${it.score}/45)" } ?: "15-question quiz",
                        icon = Icons.Rounded.Quiz,
                        onClick = { onOpenAnalyze(AnalyzeTab.QUIZ) },
                        modifier = Modifier.weight(1f),
                        testTag = "quick_assessment_tile"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    QuickToolTile(
                        title = "Daily habits",
                        subtitle = "5 daily goals",
                        icon = Icons.Rounded.CheckCircle,
                        onClick = { onOpenWellness(WellnessTab.HABITS) },
                        modifier = Modifier.weight(1f),
                        testTag = "quick_habits_tile"
                    )
                    QuickToolTile(
                        title = "Tips & ideas",
                        subtitle = "Routine guidance",
                        icon = Icons.Rounded.Lightbulb,
                        onClick = { onOpenWellness(WellnessTab.TIPS) },
                        modifier = Modifier.weight(1f),
                        testTag = "quick_tips_tile"
                    )
                }
            }
        }

        // Bottom CTA Band
        item {
            CtaGradientBand(
                eyebrow = stringResource(R.string.home_cta_band_eyebrow),
                title = stringResource(R.string.home_cta_band_title),
                description = stringResource(R.string.home_cta_band_desc),
                buttonLabel = stringResource(R.string.home_start_tracking),
                onAction = { onNavigate(PrimaryDestination.TRACKER) },
                modifier = Modifier.widthIn(max = 680.dp)
            )
        }
    }
}

@Composable
private fun FeatureMiniCard(
    icon: ImageVector,
    title: String,
    body: String,
    iconTint: Color,
    iconBg: Color,
    modifier: Modifier = Modifier
) {
    BalanceCard(modifier = modifier, contentPadding = 16.dp) {
        FeatureIconBadge(icon = icon, tint = iconTint, backgroundColor = iconBg, size = 40.dp)
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun QuickToolTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
