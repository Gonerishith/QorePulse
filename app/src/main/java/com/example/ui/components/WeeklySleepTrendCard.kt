package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.data.model.SleepSummary
import com.example.ui.theme.AccentSleep
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.StageDeep
import java.time.LocalDate
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

@Immutable
data class WeeklySleepTrendPoint(
    val date: LocalDate,
    val dayShortLabel: String,
    val totalMinutes: Int?,
    val deepMinutes: Int?
)

@Immutable
data class WeeklySleepTrendSummary(
    val avgTotalMinutes: Double?,
    val avgDeepMinutes: Double?,
    val yAxisMaxMinutes: Int,
    val recordedTotalDays: Int,
    val recordedDeepDays: Int
)

object SleepTrendMath {

    /**
     * Builds an ordered 7-day trend ending on [endDate] from raw [sessions].
     * Missing nights stay strictly null (never fabricated as zero).
     */
    fun buildWeeklyPoints(
        endDate: LocalDate,
        sessions: List<SleepSummary>,
        locale: Locale = Locale.getDefault()
    ): List<WeeklySleepTrendPoint> {
        val start = endDate.minusDays(6)
        val byDate = sessions.groupBy { it.dateIso }
        return (0..6).map { offset ->
            val d = start.plusDays(offset.toLong())
            val daySessions = byDate[d.toString()].orEmpty()
            val primary = daySessions.maxByOrNull { it.totalMinutes }
            val deepVal = primary?.deepMinutes
                ?: daySessions.mapNotNull { it.deepMinutes }.maxOrNull()
            WeeklySleepTrendPoint(
                date = d,
                dayShortLabel = d.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, locale).take(3),
                totalMinutes = primary?.totalMinutes,
                deepMinutes = deepVal
            )
        }
    }

    /**
     * Summarizes verified non-null averages and selects a clean 2-hour-stepped Y-axis ceiling.
     */
    fun summarize(
        points: List<WeeklySleepTrendPoint>,
        sleepGoalMinutes: Int = 480
    ): WeeklySleepTrendSummary {
        val totalVals = points.mapNotNull { it.totalMinutes }
        val deepVals = points.mapNotNull { it.deepMinutes }
        val avgTotal = if (totalVals.isNotEmpty()) totalVals.average() else null
        val avgDeep = if (deepVals.isNotEmpty()) deepVals.average() else null

        val rawMax = maxOf(
            totalVals.maxOrNull() ?: 0,
            deepVals.maxOrNull() ?: 0,
            sleepGoalMinutes.coerceAtLeast(360)
        )
        // Add headroom above the peak bar/line and round up to a clean 2-hour multiple (min 8h).
        val withHeadroom = (rawMax * 1.12).coerceAtLeast(480.0)
        val yMax = (ceil(withHeadroom / 120.0) * 120.0).toInt().coerceAtLeast(480)

        return WeeklySleepTrendSummary(
            avgTotalMinutes = avgTotal,
            avgDeepMinutes = avgDeep,
            yAxisMaxMinutes = yMax,
            recordedTotalDays = totalVals.size,
            recordedDeepDays = deepVals.size
        )
    }

    /**
     * Splits an ordered series into contiguous non-null runs so missing nights break the trend
     * line instead of interpolating false values across unrecorded days.
     */
    fun contiguousNonNullRuns(points: List<WeeklySleepTrendPoint>): List<List<Int>> {
        val runs = mutableListOf<List<Int>>()
        var current = mutableListOf<Int>()
        points.forEachIndexed { idx, pt ->
            if (pt.totalMinutes != null) {
                current += idx
            } else if (current.isNotEmpty()) {
                runs += current
                current = mutableListOf()
            }
        }
        if (current.isNotEmpty()) runs += current
        return runs
    }

    fun yCoordinate(minutes: Double, topY: Float, plotHeight: Float, maxMinutes: Int): Float {
        if (maxMinutes <= 0) return topY + plotHeight
        val fraction = (minutes / maxMinutes.toDouble()).toFloat().coerceIn(0f, 1f)
        return topY + plotHeight * (1f - fraction)
    }
}

/**
 * Weekly sleep duration (smooth line + area) and deep sleep (grounded rounded bars) trend chart
 * drawn directly with Jetpack Compose Canvas, including dashed average reference lines for both
 * series and interactive day inspection. Strictly displays empty gaps when data is missing.
 */
@Composable
fun WeeklySleepTrendCard(
    points: List<WeeklySleepTrendPoint>,
    sleepGoalMinutes: Int,
    selectedDay: LocalDate,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptic = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val summary = remember(points, sleepGoalMinutes) {
        SleepTrendMath.summarize(points, sleepGoalMinutes)
    }
    val hasAnyData = summary.recordedTotalDays > 0 || summary.recordedDeepDays > 0

    val defaultSelectedIdx = remember(points, selectedDay) {
        val matching = points.indexOfFirst { it.date == selectedDay }
        if (matching >= 0 && (points[matching].totalMinutes != null || points[matching].deepMinutes != null)) {
            matching
        } else {
            points.indexOfLast { it.totalMinutes != null || it.deepMinutes != null }
                .takeIf { it >= 0 }
                ?: matching.coerceAtLeast(points.lastIndex)
        }
    }
    var inspectedIdx by remember(points, selectedDay) { mutableIntStateOf(defaultSelectedIdx) }

    var revealed by remember(points) { mutableStateOf(false) }
    LaunchedEffect(points) { revealed = true }
    val animProgress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "weekly_sleep_trend_reveal"
    )

    val inspectedPoint = points.getOrNull(inspectedIdx)

    val totalLineColor = AccentSleep
    val deepBarColor = StageDeep
    val gridColor = c.outline.copy(alpha = if (c.isDark) 0.55f else 0.70f)
    val axisLabelStyle = TextStyle(
        color = c.inkMuted,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum"
    )
    val refLabelStyle = TextStyle(
        fontSize = 9.5.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    )

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        borderWidth = 1.dp,
        elevation = 7.dp,
        accentTint = AccentSleep,
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_sleep_trend_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Title + active day inspection pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Weekly sleep trend",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (hasAnyData) {
                            "${summary.recordedTotalDays}/7 nights logged · tap a day to inspect"
                        } else {
                            "Duration & deep sleep with 7-day averages"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (inspectedPoint != null) {
                    Surface(
                        color = c.cardSubtle,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("weekly_sleep_trend_pill")
                    ) {
                        Text(
                            text = buildString {
                                append(inspectedPoint.dayShortLabel)
                                append(" · ")
                                append(Formatters.formatDurationMinutes(inspectedPoint.totalMinutes))
                                if (inspectedPoint.deepMinutes != null) {
                                    append(" (")
                                    append(Formatters.formatDurationMinutes(inspectedPoint.deepMinutes))
                                    append(" deep)")
                                }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = c.ink,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Legend & Average Reference Summary Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TrendLegendStatChip(
                    dotColor = totalLineColor,
                    label = "Avg duration",
                    value = Formatters.formatDurationMinutes(summary.avgTotalMinutes?.roundToInt()),
                    dashedIndicator = true,
                    modifier = Modifier.weight(1f)
                )
                TrendLegendStatChip(
                    dotColor = deepBarColor,
                    label = "Avg deep sleep",
                    value = Formatters.formatDurationMinutes(summary.avgDeepMinutes?.roundToInt()),
                    dashedIndicator = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Canvas Plot
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(216.dp)
                    .testTag("weekly_sleep_trend_canvas")
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                if (points.isEmpty()) return@detectTapGestures
                                val leftPadPx = 34.dp.toPx()
                                val rightPadPx = 14.dp.toPx()
                                val plotWidth = (size.width - leftPadPx - rightPadPx).coerceAtLeast(1f)
                                val slotW = plotWidth / points.size.toFloat()
                                val idx = ((offset.x - leftPadPx) / slotW).toInt().coerceIn(0, points.lastIndex)
                                if (idx != inspectedIdx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    inspectedIdx = idx
                                }
                            }
                        }
                ) {
                    val leftPad = 34.dp.toPx()
                    val rightPad = 14.dp.toPx()
                    val topPad = 16.dp.toPx()
                    val bottomPad = 26.dp.toPx()
                    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                    val baselineY = topPad + plotH
                    val maxMin = summary.yAxisMaxMinutes

                    val count = points.size.coerceAtLeast(1)
                    val slotW = plotW / count.toFloat()
                    fun xForIndex(i: Int): Float = leftPad + slotW * (i + 0.5f)

                    // 1. Horizontal hour gridlines + Y-axis labels (2-hour increments)
                    val hourStep = 120
                    var tickMin = 0
                    while (tickMin <= maxMin) {
                        val y = SleepTrendMath.yCoordinate(tickMin.toDouble(), topPad, plotH, maxMin)
                        drawLine(
                            color = gridColor,
                            start = Offset(leftPad, y),
                            end = Offset(size.width - rightPad, y),
                            strokeWidth = if (tickMin == 0) 1.2.dp.toPx() else 0.8.dp.toPx(),
                            pathEffect = if (tickMin == 0) null else PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        )
                        val lbl = "${tickMin / 60}h"
                        val measured = textMeasurer.measure(lbl, axisLabelStyle)
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(
                                x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                                y = y - measured.size.height / 2f
                            )
                        )
                        tickMin += hourStep
                    }

                    // 2. Highlighted subtle column wash behind inspected day
                    if (inspectedIdx in points.indices) {
                        val cx = xForIndex(inspectedIdx)
                        val colW = (slotW * 0.72f).coerceAtLeast(18.dp.toPx())
                        drawRoundRect(
                            color = totalLineColor.copy(alpha = if (c.isDark) 0.11f else 0.06f),
                            topLeft = Offset(cx - colW / 2f, topPad),
                            size = Size(colW, plotH),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        )
                    }

                    // 3. Deep sleep rounded vertical bars anchored on baseline
                    val barW = (slotW * 0.44f).coerceIn(10.dp.toPx(), 20.dp.toPx())
                    points.forEachIndexed { idx, pt ->
                        val deep = pt.deepMinutes ?: return@forEachIndexed
                        val targetY = SleepTrendMath.yCoordinate(deep.toDouble(), topPad, plotH, maxMin)
                        val fullBarH = (baselineY - targetY).coerceAtLeast(3.dp.toPx())
                        val animBarH = fullBarH * animProgress
                        val isSelected = idx == inspectedIdx
                        val bx = xForIndex(idx) - barW / 2f
                        val by = baselineY - animBarH

                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = if (isSelected) {
                                    listOf(deepBarColor, deepBarColor.copy(alpha = 0.78f))
                                } else {
                                    listOf(deepBarColor.copy(alpha = 0.72f), deepBarColor.copy(alpha = 0.36f))
                                },
                                startY = by,
                                endY = baselineY
                            ),
                            topLeft = Offset(bx, by),
                            size = Size(barW, animBarH),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }

                    // 4. Total sleep duration smooth trend line + soft area wash (broken across missing nights)
                    val runs = SleepTrendMath.contiguousNonNullRuns(points)
                    runs.forEach { run ->
                        val coords = run.map { idx ->
                            val mins = points[idx].totalMinutes!!.toDouble()
                            val targetY = SleepTrendMath.yCoordinate(mins, topPad, plotH, maxMin)
                            val y = baselineY - (baselineY - targetY) * animProgress
                            Offset(xForIndex(idx), y)
                        }

                        if (coords.size >= 2) {
                            val linePath = Path().apply {
                                moveTo(coords.first().x, coords.first().y)
                                for (i in 1 until coords.size) {
                                    val prev = coords[i - 1]
                                    val curr = coords[i]
                                    val midX = (prev.x + curr.x) / 2f
                                    cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                                }
                            }
                            val fillPath = Path().apply {
                                addPath(linePath)
                                lineTo(coords.last().x, baselineY)
                                lineTo(coords.first().x, baselineY)
                                close()
                            }
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        totalLineColor.copy(alpha = if (c.isDark) 0.24f else 0.16f),
                                        totalLineColor.copy(alpha = 0.01f)
                                    ),
                                    startY = topPad,
                                    endY = baselineY
                                )
                            )
                            drawPath(
                                path = linePath,
                                color = totalLineColor,
                                style = Stroke(
                                    width = 2.6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        run.forEachIndexed { localIdx, ptIdx ->
                            val center = coords[localIdx]
                            val isSelected = ptIdx == inspectedIdx
                            val outerR = if (isSelected) 6.dp.toPx() else 4.dp.toPx()
                            val innerR = if (isSelected) 3.dp.toPx() else 2.dp.toPx()
                            if (isSelected) {
                                drawCircle(
                                    color = totalLineColor.copy(alpha = 0.24f),
                                    radius = 10.dp.toPx(),
                                    center = center
                                )
                            }
                            drawCircle(color = totalLineColor, radius = outerR, center = center)
                            drawCircle(color = c.card, radius = innerR, center = center)
                        }
                    }

                    // 5. Dashed Average Reference Lines + collision-safe pill badges
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    val avgTotalY = summary.avgTotalMinutes?.let {
                        SleepTrendMath.yCoordinate(it, topPad, plotH, maxMin)
                    }
                    val avgDeepY = summary.avgDeepMinutes?.let {
                        SleepTrendMath.yCoordinate(it, topPad, plotH, maxMin)
                    }

                    if (avgTotalY != null) {
                        drawLine(
                            color = totalLineColor.copy(alpha = 0.85f),
                            start = Offset(leftPad, avgTotalY),
                            end = Offset(size.width - rightPad, avgTotalY),
                            strokeWidth = 1.4.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }
                    if (avgDeepY != null) {
                        drawLine(
                            color = deepBarColor.copy(alpha = 0.90f),
                            start = Offset(leftPad, avgDeepY),
                            end = Offset(size.width - rightPad, avgDeepY),
                            strokeWidth = 1.4.dp.toPx(),
                            pathEffect = dashEffect
                        )
                    }

                    // Reference line pill tags on right edge with overlap guard
                    val badgeHeightPx = 15.dp.toPx()
                    val minGapPx = 3.dp.toPx()
                    var totalBadgeY = avgTotalY?.let { (it - badgeHeightPx - 2.dp.toPx()).coerceAtLeast(topPad) }
                    var deepBadgeY = avgDeepY?.let { (it - badgeHeightPx - 2.dp.toPx()).coerceAtLeast(topPad) }
                    if (totalBadgeY != null && deepBadgeY != null && deepBadgeY < totalBadgeY + badgeHeightPx + minGapPx) {
                        deepBadgeY = (totalBadgeY + badgeHeightPx + minGapPx).coerceAtMost(baselineY - badgeHeightPx)
                    }

                    fun drawRefBadge(label: String, bg: Color, topY: Float) {
                        val measured = textMeasurer.measure(
                            label,
                            refLabelStyle.copy(color = Color.White)
                        )
                        val padH = 5.dp.toPx()
                        val boxW = measured.size.width + padH * 2f
                        val boxH = measured.size.height + 2.dp.toPx()
                        val bx = size.width - rightPad - boxW
                        drawRoundRect(
                            color = bg,
                            topLeft = Offset(bx, topY),
                            size = Size(boxW, boxH),
                            cornerRadius = CornerRadius(boxH / 2f, boxH / 2f)
                        )
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(bx + padH, topY + 1.dp.toPx())
                        )
                    }

                    if (summary.avgTotalMinutes != null && totalBadgeY != null) {
                        drawRefBadge(
                            label = "Avg ${Formatters.formatDurationMinutes(summary.avgTotalMinutes.roundToInt())}",
                            bg = totalLineColor,
                            topY = totalBadgeY
                        )
                    }
                    if (summary.avgDeepMinutes != null && deepBadgeY != null) {
                        drawRefBadge(
                            label = "Deep ${Formatters.formatDurationMinutes(summary.avgDeepMinutes.roundToInt())}",
                            bg = deepBarColor,
                            topY = deepBadgeY
                        )
                    }

                    // 6. X-axis day labels
                    points.forEachIndexed { idx, pt ->
                        val isSelected = idx == inspectedIdx
                        val style = TextStyle(
                            color = if (isSelected) c.ink else c.inkMuted,
                            fontSize = 10.5.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                        val measured = textMeasurer.measure(pt.dayShortLabel, style)
                        val cx = xForIndex(idx)
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(
                                x = cx - measured.size.width / 2f,
                                y = baselineY + with(density) { 8.dp.toPx() }
                            )
                        )
                    }
                }

                if (!hasAnyData) {
                    Surface(
                        color = c.card.copy(alpha = 0.90f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = 14.dp)
                    ) {
                        Text(
                            text = "No sleep records in this 7-day window",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.inkMuted,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendLegendStatChip(
    dotColor: Color,
    label: String,
    value: String,
    dashedIndicator: Boolean,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    Surface(
        color = c.ghostTrack.copy(alpha = if (c.isDark) 0.55f else 0.7f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (dashedIndicator) {
                Canvas(modifier = Modifier.size(width = 16.dp, height = 8.dp)) {
                    val y = size.height / 2f
                    drawLine(
                        color = dotColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)),
                        cap = StrokeCap.Round
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = c.inkMuted,
                    maxLines = 1
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = c.ink,
                    maxLines = 1
                )
            }
        }
    }
}
