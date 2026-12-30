package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.DayUsage
import com.example.data.model.PurposeStat
import com.example.data.model.UsagePurpose
import com.example.domain.BalanceAnalytics
import com.example.ui.theme.BalanceTheme
import kotlin.math.max

@Composable
fun EyebrowText(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color
    )
}

@Composable
fun PageHeader(
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        EyebrowText(eyebrow)
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun BalanceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    contentPadding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun FeatureIconBadge(
    icon: ImageVector,
    tint: Color,
    backgroundColor: Color,
    contentDescription: String? = null,
    size: Dp = 44.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(13.dp))
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun PurposePill(purpose: UsagePurpose) {
    val ext = BalanceTheme.extended
    val (bg, fg) = when (purpose) {
        UsagePurpose.LEARNING -> ext.learningBg to ext.learningColor
        UsagePurpose.PRODUCTIVE -> ext.productiveBg to ext.productiveColor
        UsagePurpose.ENTERTAINMENT -> ext.entertainmentBg to ext.entertainmentColor
    }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg
    ) {
        Text(
            text = purpose.label,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PurposeBreakdownList(
    stats: List<PurposeStat>,
    modifier: Modifier = Modifier
) {
    val ext = BalanceTheme.extended
    val primary = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        stats.forEach { stat ->
            val animatedFraction by animateFloatAsState(
                targetValue = stat.fraction.coerceIn(0f, 1f),
                animationSpec = spring(stiffness = 300f),
                label = "purpose_bar_${stat.purpose.name}"
            )
            val barGradient = when (stat.purpose) {
                UsagePurpose.LEARNING -> listOf(primary, primary.copy(alpha = 0.65f))
                UsagePurpose.PRODUCTIVE -> listOf(ext.learningColor, ext.learningColor.copy(alpha = 0.65f))
                UsagePurpose.ENTERTAINMENT -> listOf(ext.entertainmentColor, ext.entertainmentColor.copy(alpha = 0.65f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stat.purpose.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(104.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ext.barTrack)
                ) {
                    if (animatedFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedFraction)
                                .height(10.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.horizontalGradient(barGradient))
                        )
                    }
                }
                Text(
                    text = BalanceAnalytics.formatMinutes(stat.minutes),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(56.dp)
                )
            }
        }
    }
}

@Composable
fun ScoreRing(
    progress: Float,
    centerValue: String,
    centerLabel: String,
    ringColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = BalanceTheme.extended.barTrack,
    size: Dp = 160.dp,
    strokeWidth: Dp = 12.dp
) {
    val animatedSweep by animateFloatAsState(
        targetValue = (progress.coerceIn(0f, 1f)) * 360f,
        animationSpec = spring(stiffness = 220f),
        label = "score_ring"
    )
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedSweep > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerValue,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun WeeklyBarChart(
    days: List<DayUsage>,
    goalMinutes: Int,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryGlow = primary.copy(alpha = 0.55f)
    val goalColor = BalanceTheme.extended.learningColor
    val trackColor = BalanceTheme.extended.barTrack

    val maxMinutes = max(goalMinutes, days.maxOfOrNull { it.minutes } ?: 60).coerceAtLeast(60)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        ) {
            val count = days.size.coerceAtLeast(1)
            val colWidth = size.width / count
            val barWidth = (colWidth * 0.5f).coerceAtMost(32.dp.toPx())
            val chartBottom = size.height - 6.dp.toPx()
            val chartTop = 10.dp.toPx()
            val usableHeight = (chartBottom - chartTop).coerceAtLeast(1f)

            // Goal reference dashed line
            val goalRatio = (goalMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
            val goalY = chartBottom - goalRatio * usableHeight
            drawLine(
                color = goalColor.copy(alpha = 0.5f),
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 2.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
            )

            days.forEachIndexed { index, day ->
                val centerX = colWidth * index + colWidth / 2f
                val left = centerX - barWidth / 2f
                val fraction = (day.minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
                val barHeight = if (day.minutes > 0) (fraction * usableHeight).coerceAtLeast(6.dp.toPx()) else 4.dp.toPx()
                val top = chartBottom - barHeight

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, chartTop),
                    size = Size(barWidth, usableHeight),
                    cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                )

                if (day.minutes > 0) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(primaryGlow, primary)),
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEach { day ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = day.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = if (day.minutes > 0) BalanceAnalytics.formatMinutes(day.minutes) else "—",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    BalanceCard(modifier = modifier, contentPadding = 16.dp) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CtaGradientBand(
    eyebrow: String,
    title: String,
    description: String,
    buttonLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    actionTestTag: String = "cta_band_button"
) {
    val primary = MaterialTheme.colorScheme.primary
    val gradientColors = if (BalanceTheme.extended.isDark) {
        listOf(Color(0xFF4A3C99), Color(0xFF6B59C8))
    } else {
        listOf(Color(0xFF6554DF), Color(0xFF8B7CF1))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(gradientColors))
            .padding(24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EyebrowText(eyebrow, color = Color(0xFFE2DDFF))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFE4E0FF)
            )
            Spacer(Modifier.height(6.dp))
            Surface(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                color = Color.White
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = buttonLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (BalanceTheme.extended.isDark) Color(0xFF4A3C99) else primary
                    )
                }
            }
        }
    }
}

@Composable
fun PulseStatusNote(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(BalanceTheme.extended.productiveColor)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
