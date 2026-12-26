package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.data.model.MetricSeriesPoint
import com.example.data.model.SleepStageBlock
import com.example.data.model.SleepStageType
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.SpectrumAmber
import com.example.ui.theme.SpectrumCyan
import com.example.ui.theme.SpectrumEmerald
import com.example.ui.theme.SpectrumLime
import com.example.ui.theme.StageAwake
import com.example.ui.theme.StageDeep
import com.example.ui.theme.StageLight
import com.example.ui.theme.StageRem
import com.example.ui.theme.StageUnspecified

enum class ActivityChartMetric(
    val shortLabel: String,
    val chartTitle: String
) {
    STEPS("Steps", "Steps trend"),
    ACTIVE_CALORIES("Active kcal", "Active calories trend"),
    DISTANCE("Distance", "Distance trend")
}

@Composable
fun ActivityMetricSwitcher(
    selectedMetric: ActivityChartMetric,
    onSelectMetric: (ActivityChartMetric) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    Surface(
        color = c.ghostTrack.copy(alpha = if (c.isDark) 0.65f else 0.75f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActivityChartMetric.entries.forEach { metric ->
                val active = selectedMetric == metric
                val (icon, activeTint) = when (metric) {
                    ActivityChartMetric.STEPS -> Icons.AutoMirrored.Rounded.DirectionsWalk to AccentSteps
                    ActivityChartMetric.ACTIVE_CALORIES -> Icons.Rounded.LocalFireDepartment to AccentAmber
                    ActivityChartMetric.DISTANCE -> Icons.Rounded.Route to AccentEmerald
                }
                val bgColor by animateColorAsState(
                    targetValue = if (active) c.activePill else Color.Transparent,
                    animationSpec = tween(durationMillis = 200),
                    label = "switcher_bg_${metric.name}"
                )
                val textColor by animateColorAsState(
                    targetValue = if (active) c.onActivePill else c.inkMuted,
                    animationSpec = tween(durationMillis = 200),
                    label = "switcher_text_${metric.name}"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (active) activeTint else c.inkMuted,
                    animationSpec = tween(durationMillis = 200),
                    label = "switcher_icon_${metric.name}"
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(bgColor)
                        .semantics {
                            selected = active
                        }
                        .testTag("activity_metric_${metric.name.lowercase()}")
                        .clickable(role = Role.Tab) {
                            if (!active) haptics.tick()
                            onSelectMetric(metric)
                        }
                        .padding(horizontal = 6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = metric.shortLabel,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = textColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Signature rounded bar chart inspired by Reference Screenshot 3:
 * - Ghost tracks behind every bar
 * - Dashed average horizontal line
 * - Selected/latest recorded bar filled with vertical aurora rainbow gradient + floating dark value pill
 * - Strictly renders empty ghost state when all values are null (zero fake data).
 */
@Composable
fun SpectrumBarChartCard(
    title: String,
    headlineValue: String,
    deltaBadge: String? = null,
    deltaPositive: Boolean = true,
    points: List<MetricSeriesPoint>,
    valueFormatter: (Double) -> String,
    emptyHint: String = "No synced readings in this range",
    headerSlot: (@Composable () -> Unit)? = null,
    headlineFormatter: ((Double) -> String)? = null,
    subtitleFormatter: ((MetricSeriesPoint) -> String)? = null,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val recorded = points.mapNotNull { it.value }
    val hasData = recorded.isNotEmpty()
    val maxVal = recorded.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
    val avgVal = if (hasData) recorded.average() else null
    val defaultSelectedIdx = points.indexOfLast { it.value != null }.coerceAtLeast(-1)
    var selectedIdx by remember(points) { mutableIntStateOf(defaultSelectedIdx) }
    val activePoint = points.getOrNull(selectedIdx)
    val displayedHeadline = if (hasData && activePoint?.value != null && headlineFormatter != null) {
        headlineFormatter(activePoint.value)
    } else {
        headlineValue
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        borderWidth = 1.dp,
        elevation = 7.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            AnimatedContent(
                targetState = Triple(title, displayedHeadline, deltaBadge to deltaPositive),
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "chart_header_transition"
            ) { (curTitle, curHeadline, curDelta) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = curTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.inkMuted
                        )
                        Text(
                            text = curHeadline,
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = c.ink
                        )
                    }
                    val badge = curDelta.first
                    val positive = curDelta.second
                    if (!badge.isNullOrBlank()) {
                        Surface(
                            color = if (positive) c.emeraldBg else c.heartBg,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (positive) AccentEmerald else AccentHeart,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (headerSlot != null) {
                Spacer(modifier = Modifier.height(12.dp))
                headerSlot()
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!hasData) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Subtle empty ghost bars
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val ghostCount = 7
                        repeat(ghostCount) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.ghostTrack.copy(alpha = 0.65f))
                            )
                        }
                    }
                    Surface(
                        color = c.card.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, c.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShowChart,
                                contentDescription = null,
                                tint = c.inkMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = emptyHint,
                                style = MaterialTheme.typography.labelMedium,
                                color = c.inkMuted
                            )
                        }
                    }
                }
            } else {
                val barTrackHeight = 104.dp
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Dashed avg reference line aligned strictly with the 104.dp bar container
                    if (avgVal != null) {
                        val targetAvgRatio = (avgVal / maxVal).toFloat().coerceIn(0.06f, 0.94f)
                        val avgRatio by animateFloatAsState(
                            targetValue = targetAvgRatio,
                            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                            label = "chart_avg_ratio"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 30.dp)
                                .height(barTrackHeight)
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val y = size.height * (1f - avgRatio)
                                drawLine(
                                    color = c.inkMuted.copy(alpha = 0.5f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                                )
                            }
                            Text(
                                text = "avg",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = c.inkMuted,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(
                                        top = (barTrackHeight * (1f - avgRatio) - 13.dp).coerceAtLeast(0.dp)
                                    )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (points.size > 14) 3.dp else 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        points.forEachIndexed { idx, point ->
                            val isSelected = idx == selectedIdx
                            val valDouble = point.value
                            val targetFrac = if (valDouble != null && maxVal > 0) {
                                (valDouble / maxVal).toFloat().coerceIn(0.06f, 1f)
                            } else 0f
                            val animatedFrac by animateFloatAsState(
                                targetValue = targetFrac,
                                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                                label = "bar_frac_$idx"
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = valDouble != null) {
                                        if (idx != selectedIdx) {
                                            haptics.tick()
                                            selectedIdx = idx
                                        }
                                    }
                            ) {
                                val pillAlign = when (idx) {
                                    0 -> Alignment.BottomStart
                                    points.lastIndex -> Alignment.BottomEnd
                                    else -> Alignment.BottomCenter
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(26.dp),
                                    contentAlignment = pillAlign
                                ) {
                                    if (isSelected && valDouble != null) {
                                        val pillHorizontalAlign = when (idx) {
                                            0 -> Alignment.Start
                                            points.lastIndex -> Alignment.End
                                            else -> Alignment.CenterHorizontally
                                        }
                                        Surface(
                                            color = c.activePill,
                                            shape = RoundedCornerShape(999.dp),
                                            modifier = Modifier.wrapContentWidth(
                                                align = pillHorizontalAlign,
                                                unbounded = true
                                            )
                                        ) {
                                            Text(
                                                text = valueFormatter(valDouble),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 9.5.sp,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = c.onActivePill,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(barTrackHeight)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(c.ghostTrack),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (valDouble != null) {
                                        val fillModifier = if (isSelected) {
                                            Modifier.background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        SpectrumCyan,
                                                        AccentSteps,
                                                        SpectrumEmerald
                                                    )
                                                )
                                            )
                                        } else {
                                            Modifier.background(c.inkMuted.copy(alpha = if (c.isDark) 0.45f else 0.35f))
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .fillMaxHeight(animatedFrac.coerceAtLeast(0.01f))
                                                .clip(RoundedCornerShape(10.dp))
                                                .then(fillModifier)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                if (points.size <= 12 || idx % (points.size / 6).coerceAtLeast(1) == 0 || isSelected) {
                                    Text(
                                        text = point.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) c.ink else c.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                            }
                        }
                    }
                }

                if (activePoint != null && activePoint.value != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = subtitleFormatter?.invoke(activePoint)
                            ?: "${activePoint.subLabel}: ${valueFormatter(activePoint.value)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = c.inkMuted
                    )
                }
            }
        }
    }
}

/**
 * Sleep stage hypnogram rendered cleanly with Compose Canvas.
 */
@Composable
fun SleepHypnogramCard(
    stages: List<SleepStageBlock>,
    startMillis: Long,
    endMillis: Long,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val totalMs = (endMillis - startMillis).coerceAtLeast(1L).toFloat()

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        borderWidth = 1.dp,
        elevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Sleep Stages",
                style = MaterialTheme.typography.titleMedium,
                color = c.ink
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (stages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.ghostTrack),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Stage intervals were not exported by the source app",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkMuted
                    )
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp)
                ) {
                    val lanes = 4
                    val laneH = size.height / lanes
                    // Subtle lane guides
                    for (i in 0 until lanes) {
                        val y = i * laneH + laneH / 2f
                        drawLine(
                            color = c.outline.copy(alpha = 0.5f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    stages.forEach { block ->
                        val left = ((block.startEpochMillis - startMillis) / totalMs).coerceIn(0f, 1f) * size.width
                        val right = ((block.endEpochMillis - startMillis) / totalMs).coerceIn(0f, 1f) * size.width
                        val w = (right - left).coerceAtLeast(2.dp.toPx())
                        val (laneIndex, color) = when (block.stage) {
                            SleepStageType.AWAKE -> 0 to StageAwake
                            SleepStageType.REM -> 1 to StageRem
                            SleepStageType.LIGHT -> 2 to StageLight
                            SleepStageType.DEEP -> 3 to StageDeep
                            SleepStageType.SLEEPING -> 2 to StageUnspecified
                        }
                        val top = laneIndex * laneH + laneH * 0.22f
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(left, top),
                            size = Size(w, laneH * 0.56f),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StageLegendDot("Awake", StageAwake)
                    StageLegendDot("REM", StageRem)
                    StageLegendDot("Light", StageLight)
                    StageLegendDot("Deep", StageDeep)
                }
            }
        }
    }
}

@Composable
private fun StageLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = QoreTheme.colors.inkMuted
        )
    }
}

/**
 * Clean minimal trend sparkline for Vitals cards (HR, RHR, HRV, SpO2, Temperature).
 */
@Composable
fun VitalTrendLine(
    values: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    if (values.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.ghostTrack.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (values.isEmpty()) Formatters.UNAVAILABLE else "Single reading",
                style = MaterialTheme.typography.labelSmall,
                color = c.inkMuted
            )
        }
        return
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        val minV = values.minOrNull() ?: 0.0
        val maxV = values.maxOrNull() ?: 1.0
        val span = (maxV - minV).takeIf { it > 0.0001 } ?: 1.0
        val pad = 6.dp.toPx()
        val usableW = size.width - pad * 2
        val usableH = size.height - pad * 2
        val path = Path()
        val fill = Path()
        values.forEachIndexed { i, v ->
            val x = pad + (i.toFloat() / (values.size - 1)) * usableW
            val y = pad + (1f - ((v - minV) / span).toFloat()) * usableH
            if (i == 0) {
                path.moveTo(x, y)
                fill.moveTo(x, size.height)
                fill.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(pad + usableW, size.height)
        fill.close()

        drawPath(
            path = fill,
            brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.25f), Color.Transparent))
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )
        // Highlight latest point
        val lastX = pad + usableW
        val lastY = pad + (1f - ((values.last() - minV) / span).toFloat()) * usableH
        drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(lastX, lastY))
    }
}
