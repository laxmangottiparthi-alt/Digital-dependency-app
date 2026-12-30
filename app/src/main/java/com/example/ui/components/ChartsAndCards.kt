package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppCategory
import com.example.data.model.CategoryBreakdownItem
import com.example.domain.BalanceAnalytics
import com.example.ui.theme.BalanceTheme

@Composable
fun categoryColor(category: AppCategory): Color {
    val ext = BalanceTheme.extended
    return when (category) {
        AppCategory.EDUCATIONAL -> ext.learningColor
        AppCategory.PRODUCTIVITY -> ext.productiveColor
        AppCategory.SOCIAL_MEDIA -> Color(0xFF9B6CE8)
        AppCategory.ENTERTAINMENT -> ext.entertainmentColor
        AppCategory.GAMING -> Color(0xFFE05E7C)
        AppCategory.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
fun categoryBackground(category: AppCategory): Color = categoryColor(category).copy(alpha = 0.14f)

@Composable
fun CategoryPill(category: AppCategory, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = categoryBackground(category)
    ) {
        Text(
            text = category.label,
            style = MaterialTheme.typography.labelMedium,
            color = categoryColor(category),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun CategoryDonutChart(
    items: List<CategoryBreakdownItem>,
    modifier: Modifier = Modifier
) {
    val total = items.sumOf { it.minutes }
    val track = BalanceTheme.extended.barTrack
    val colors = items.map { categoryColor(it.category) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Box(
            modifier = Modifier.size(138.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(138.dp)) {
                val strokeWidth = 18.dp.toPx()
                val inset = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                if (total <= 0) {
                    drawArc(
                        color = track,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(strokeWidth, cap = StrokeCap.Butt)
                    )
                } else {
                    var startAngle = -90f
                    items.forEachIndexed { idx, item ->
                        if (item.minutes > 0) {
                            val sweep = (item.fraction * 360f).coerceAtLeast(2f)
                            drawArc(
                                color = colors[idx],
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(strokeWidth, cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = BalanceAnalytics.formatMinutes(total),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(colors[idx])
                        )
                        Text(
                            text = item.category.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = BalanceAnalytics.formatMinutes(item.minutes),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun CategoryBarBreakdown(
    items: List<CategoryBreakdownItem>,
    modifier: Modifier = Modifier
) {
    val track = BalanceTheme.extended.barTrack
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items.forEach { item ->
            val anim by animateFloatAsState(
                targetValue = item.fraction.coerceIn(0f, 1f),
                animationSpec = spring(stiffness = 280f),
                label = "cat_bar_${item.category.name}"
            )
            val color = categoryColor(item.category)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = item.category.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(104.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(9.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(track)
                ) {
                    if (anim > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(anim)
                                .height(9.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(color)
                        )
                    }
                }
                Text(
                    text = BalanceAnalytics.formatMinutes(item.minutes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(54.dp)
                )
            }
        }
    }
}

@Composable
fun UsagePermissionBanner(
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = BalanceTheme.extended
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ext.softPanelBg,
        border = BorderStroke(1.dp, ext.softPanelBorder)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LockOpen,
                    contentDescription = "Usage Access required",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Enable Usage Access",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Required to read daily app usage duration & launch frequency. We never collect messages, passwords, or keystrokes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = onGrantClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("permission_banner_button")
            ) {
                Text("Set up Usage Access")
            }
        }
    }
}
