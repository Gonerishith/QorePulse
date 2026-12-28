package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.data.model.HeartRate24hData
import com.example.data.model.HeartRateTrendPoint
import com.example.data.model.HeartRateZone
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentHrv
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.SpectrumAmber
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private const val MAX_GAP_HOURS = 1.5f
private const val HOURS_IN_DAY = 24f

/**
 * Interactive 24-hour heart rate trend line chart drawn with Jetpack Compose Canvas.
 *
 * Features:
 * - Smooth cubic Bezier curves with gap splitting (> 90 min gaps are never fabricated)
 * - Vertical intensity stroke gradient and multi-stop translucent area fill
 * - Min/max range whiskers for bucketed intervals
 * - Resting HR dashed baseline reference line when available
 * - Left-to-right animated draw-in reveal
 * - Tap and horizontal scrub gestures with haptic feedback and clamped touch tooltip
 * - Strict zero-fake-data empty state grid when no readings exist
 */
@Composable
fun HeartRate24hChartCard(
    data: HeartRate24hData,
    hrZones: List<HeartRateZone>,
    modifier: Modifier = Modifier,
    onRefresh: (() -> Unit)? = null,
    isRefreshing: Boolean = false
) {
    val c = QoreTheme.colors
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val points = data.points
    val hasData = points.isNotEmpty()
    val dayHours = data.dayHours.coerceIn(22f, 26f)
    val maxGapHours = if (data.isMinuteResolution) 0.25f else MAX_GAP_HOURS

    var selectedIndex by remember(data.date, points.size) { mutableIntStateOf(-1) }
    var isScrubbing by remember { mutableIntStateOf(0) } // >0 while actively dragging
    var tooltipWidthPx by remember { mutableIntStateOf(0) }

    val selectedPoint: HeartRateTrendPoint? = points.getOrNull(selectedIndex)
    val revealAnim = remember { Animatable(0f) }

    LaunchedEffect(data.date, points.size) {
        if (hasData) {
            revealAnim.snapTo(0f)
            revealAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
            )
        } else {
            revealAnim.snapTo(1f)
        }
    }

    val markerScale by animateFloatAsState(
        targetValue = if (selectedPoint != null) (if (isScrubbing > 0) 1.25f else 1.0f) else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "hr_marker_scale"
    )

    // Compute clean Y-axis domain rounding to multiples of 10 with >= 40 bpm span
    val (yMin, yMax) = remember(points, data.restingHrBpm) {
        if (points.isEmpty()) {
            40.0 to 160.0
        } else {
            var low = points.minOf { it.minBpm }
            var high = points.maxOf { it.maxBpm }
            data.restingHrBpm?.let { rhr ->
                if (rhr in 30.0..120.0) low = minOf(low, rhr)
            }
            low = floor((low - 6.0) / 10.0) * 10.0
            high = ceil((high + 8.0) / 10.0) * 10.0
            if (high - low < 40.0) {
                val center = (high + low) / 2.0
                low = floor((center - 20.0) / 10.0) * 10.0
                high = low + 40.0
            }
            low.coerceAtLeast(30.0) to high.coerceAtMost(230.0)
        }
    }
    val yMid = (yMin + yMax) / 2.0

    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
    val timeFormatter = remember(data.isMinuteResolution) {
        DateTimeFormatter.ofPattern(
            if (data.isMinuteResolution) "h:mm:ss a" else "h:mm a",
            Locale.getDefault()
        )
    }
    val zoneId = remember { ZoneId.systemDefault() }

    val displayBpm = selectedPoint?.avgBpm ?: data.latestBpm
    val displayTimeText = remember(selectedPoint, data.latestTimestampMillis, points, timeFormatter) {
        val ts = selectedPoint?.timestampMillis
            ?: data.latestTimestampMillis
            ?: points.maxByOrNull { it.timestampMillis }?.timestampMillis
        ts?.let { Instant.ofEpochMilli(it).atZone(zoneId).format(timeFormatter) }
    }
    val selectedZone = remember(selectedPoint, hrZones) {
        selectedPoint?.let { findZoneForBpm(it.avgBpm.roundToInt(), hrZones) }
    }

    val yAxisWidth = 34.dp
    val chartHeight = 178.dp
    val padTopDp = 12.dp
    val padBottomDp = 10.dp
    val padEndDp = 8.dp
    val padStartDp = 6.dp

    FrostedGlassSurface(
        shape = RoundedCornerShape(28.dp),
        borderWidth = 1.dp,
        elevation = if (c.isDark) 12.dp else 8.dp,
        accentTint = AccentHeart,
        modifier = modifier
            .fillMaxWidth()
            .testTag("hr_24h_chart_card")
    ) {
        Box {
            Column(modifier = Modifier.padding(18.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            c.heartBg,
                                            AccentHeart.copy(alpha = if (c.isDark) 0.35f else 0.20f)
                                        )
                                    )
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "Heart rate",
                                tint = AccentHeart,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (data.isMinuteResolution) "Daily Heart Rate" else "24-Hour Heart Rate",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (data.isMinuteResolution) {
                                    Surface(
                                        color = if (data.isToday) {
                                            AccentEmerald.copy(alpha = if (c.isDark) 0.22f else 0.14f)
                                        } else {
                                            c.cardSubtle
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(
                                            0.5.dp,
                                            if (data.isToday) AccentEmerald.copy(alpha = 0.45f) else c.outline
                                        )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            if (data.isToday) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(AccentEmerald)
                                                )
                                            }
                                            Text(
                                                text = if (data.isToday) "LIVE" else "HISTORY",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 0.5.sp
                                                ),
                                                color = if (data.isToday) AccentEmerald else c.inkMuted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = buildString {
                                    append(data.date.format(dateFormatter))
                                    if (data.isMinuteResolution) {
                                        append(if (data.isToday) " · Today" else " · Historical")
                                    }
                                    append(" · ")
                                    append(data.sourcePackage?.let { Formatters.formatSourceName(it) } ?: "Health Connect")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onRefresh != null && data.isToday) {
                        IconButton(
                            onClick = onRefresh,
                            enabled = !isRefreshing,
                            modifier = Modifier.testTag("hr_daily_refresh_btn")
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentHeart
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh today's heart rate",
                                    tint = c.inkMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = Formatters.formatInt(displayBpm),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (selectedPoint != null) AccentHeart else if (displayBpm != null) c.ink else c.inkMuted
                            )
                            if (displayBpm != null) {
                                Text(
                                    text = " bpm",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.inkMuted,
                                    modifier = Modifier.padding(bottom = 4.dp)
                                )
                            }
                        }
                        if (displayTimeText != null) {
                            Text(
                                text = if (selectedPoint != null) displayTimeText else "Latest $displayTimeText",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (selectedPoint != null) AccentHeart else c.inkMuted,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Interactive tooltip banner area (floats cleanly above canvas without clipping)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    val containerWidthPx = with(density) { maxWidth.toPx() }
                    val yAxisPx = with(density) { yAxisWidth.toPx() }
                    val padStartPx = with(density) { padStartDp.toPx() }
                    val padEndPx = with(density) { padEndDp.toPx() }
                    val plotW = (containerWidthPx - yAxisPx - padStartPx - padEndPx).coerceAtLeast(1f)

                    if (selectedPoint != null) {
                        val anchorX = yAxisPx + padStartPx + (selectedPoint.hourFraction / dayHours).coerceIn(0f, 1f) * plotW
                        val desiredLeft = anchorX - tooltipWidthPx / 2f
                        val clampedLeft = desiredLeft
                            .coerceIn(0f, (containerWidthPx - tooltipWidthPx).coerceAtLeast(0f))
                            .roundToInt()
                        val pointTime = Instant.ofEpochMilli(selectedPoint.timestampMillis)
                            .atZone(zoneId)
                            .format(timeFormatter)

                        androidx.compose.animation.AnimatedVisibility(
                            visible = true,
                            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.92f, animationSpec = tween(150)),
                            exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.92f, animationSpec = tween(120)),
                            modifier = Modifier
                                .offset { IntOffset(x = clampedLeft, y = 0) }
                                .onSizeChanged { tooltipWidthPx = it.width }
                                .testTag("hr_24h_tooltip")
                        ) {
                            Surface(
                                color = c.activePill,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    1.dp,
                                    AccentHeart.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { selectedIndex = -1 }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${selectedPoint.avgBpm.roundToInt()} bpm",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = c.onActivePill
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = pointTime,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = c.onActivePill.copy(alpha = 0.72f)
                                            )
                                        }
                                        val detail = if (selectedPoint.sampleCount > 1) {
                                            "${selectedPoint.minBpm.roundToInt()}–${selectedPoint.maxBpm.roundToInt()} bpm · ${selectedPoint.sampleCount} samples"
                                        } else {
                                            selectedZone?.let { "Z${it.zone} · ${it.label}" } ?: "Single reading"
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (selectedZone != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(zoneColorFor(selectedZone.zone))
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = detail,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = c.onActivePill.copy(alpha = 0.80f),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(c.onActivePill.copy(alpha = 0.14f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear selection",
                                            tint = c.onActivePill,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Calm resting hint row when no point is selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.CenterStart),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    hasData && data.isMinuteResolution -> "Minute-level · Gaps show unrecorded minutes"
                                    hasData -> "Tap or drag across the curve to inspect readings"
                                    data.isToday -> "No readings recorded yet today · Pull or tap refresh"
                                    else -> "No heart rate readings recorded for this date"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (data.sampleCount > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    color = c.heartBg,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "${data.sampleCount} pts",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 10.sp,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = AccentHeart,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Chart Row: Y-axis labels + Interactive Canvas
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                ) {
                    // Y-Axis Labels
                    Column(
                        modifier = Modifier
                            .width(yAxisWidth)
                            .height(chartHeight)
                            .padding(top = padTopDp - 6.dp, bottom = padBottomDp - 6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        val labelStyle = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontFeatureSettings = "tnum"
                        )
                        Text(text = yMax.roundToInt().toString(), style = labelStyle, color = c.inkMuted)
                        Text(text = yMid.roundToInt().toString(), style = labelStyle, color = c.inkMuted)
                        Text(text = yMin.roundToInt().toString(), style = labelStyle, color = c.inkMuted)
                    }

                    // Plot Area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(chartHeight)
                            .semantics {
                                contentDescription = if (hasData) {
                                    "24-hour heart rate chart with ${data.sampleCount} samples"
                                } else {
                                    "24-hour heart rate chart with no data"
                                }
                            }
                            .testTag("hr_24h_canvas")
                            .let { base ->
                                if (hasData) {
                                    base
                                        .pointerInput(points, dayHours) {
                                            val padStartPx = padStartDp.toPx()
                                            val padEndPx = padEndDp.toPx()
                                            detectTapGestures { offset ->
                                                val usableW = (size.width - padStartPx - padEndPx).coerceAtLeast(1f)
                                                val hour = (((offset.x - padStartPx) / usableW) * dayHours).coerceIn(0f, dayHours)
                                                val nearestIdx = findNearestPointIndex(points, hour)
                                                if (nearestIdx == selectedIndex) {
                                                    selectedIndex = -1
                                                } else {
                                                    selectedIndex = nearestIdx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        }
                                        .pointerInput(points, dayHours) {
                                            val padStartPx = padStartDp.toPx()
                                            val padEndPx = padEndDp.toPx()
                                            detectHorizontalDragGestures(
                                                onDragStart = { startOffset ->
                                                    isScrubbing = 1
                                                    val usableW = (size.width - padStartPx - padEndPx).coerceAtLeast(1f)
                                                    val hour = (((startOffset.x - padStartPx) / usableW) * dayHours).coerceIn(0f, dayHours)
                                                    val nearestIdx = findNearestPointIndex(points, hour)
                                                    if (nearestIdx != selectedIndex) {
                                                        selectedIndex = nearestIdx
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                },
                                                onDragEnd = { isScrubbing = 0 },
                                                onDragCancel = { isScrubbing = 0 },
                                                onHorizontalDrag = { change, _ ->
                                                    change.consume()
                                                    val usableW = (size.width - padStartPx - padEndPx).coerceAtLeast(1f)
                                                    val hour = (((change.position.x - padStartPx) / usableW) * dayHours).coerceIn(0f, dayHours)
                                                    val nearestIdx = findNearestPointIndex(points, hour)
                                                    if (nearestIdx != selectedIndex) {
                                                        selectedIndex = nearestIdx
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                }
                                            )
                                        }
                                } else base
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val padStartPx = padStartDp.toPx()
                            val padEndPx = padEndDp.toPx()
                            val padTopPx = padTopDp.toPx()
                            val padBottomPx = padBottomDp.toPx()
                            val plotW = (size.width - padStartPx - padEndPx).coerceAtLeast(1f)
                            val plotH = (size.height - padTopPx - padBottomPx).coerceAtLeast(1f)
                            val bottomY = padTopPx + plotH
                            val ySpan = (yMax - yMin).coerceAtLeast(1.0)

                            fun xForHour(hour: Float): Float =
                                padStartPx + (hour / dayHours).coerceIn(0f, 1f) * plotW

                            fun yForBpm(bpm: Double): Float {
                                val frac = ((bpm - yMin) / ySpan).toFloat().coerceIn(0f, 1f)
                                return padTopPx + (1f - frac) * plotH
                            }

                            // Horizontal dashed gridlines (top, mid, bottom + quarter ticks)
                            val gridDash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                            val gridColor = c.outline.copy(alpha = if (c.isDark) 0.55f else 0.72f)
                            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                                val y = padTopPx + plotH * frac
                                drawLine(
                                    color = if (frac == 0f || frac == 0.5f || frac == 1f) gridColor else gridColor.copy(alpha = 0.35f),
                                    start = Offset(padStartPx, y),
                                    end = Offset(padStartPx + plotW, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = if (frac == 1f) null else gridDash
                                )
                            }

                            // Subtle vertical quarter-day tick guides
                            listOf(dayHours * 0.25f, dayHours * 0.5f, dayHours * 0.75f).forEach { h ->
                                val x = xForHour(h)
                                drawLine(
                                    color = gridColor.copy(alpha = 0.28f),
                                    start = Offset(x, padTopPx),
                                    end = Offset(x, bottomY),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 8f))
                                )
                            }

                            // Optional Resting HR dashed reference line
                            data.restingHrBpm?.let { rhr ->
                                if (rhr in yMin..yMax) {
                                    val rhrY = yForBpm(rhr)
                                    drawLine(
                                        color = AccentEmerald.copy(alpha = if (c.isDark) 0.65f else 0.55f),
                                        start = Offset(padStartPx, rhrY),
                                        end = Offset(padStartPx + plotW, rhrY),
                                        strokeWidth = 1.2.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f))
                                    )
                                }
                            }

                            if (!hasData) return@Canvas

                            // Split points into contiguous segments (never bridge across missing intervals)
                            val segments = mutableListOf<List<HeartRateTrendPoint>>()
                            var currentSeg = mutableListOf<HeartRateTrendPoint>()
                            points.forEach { pt ->
                                val prev = currentSeg.lastOrNull()
                                if (prev != null && (pt.hourFraction - prev.hourFraction) > maxGapHours) {
                                    segments += currentSeg
                                    currentSeg = mutableListOf(pt)
                                } else {
                                    currentSeg += pt
                                }
                            }
                            if (currentSeg.isNotEmpty()) segments += currentSeg

                            val strokeBrush = Brush.verticalGradient(
                                colors = listOf(
                                    SpectrumAmber,
                                    AccentHeart,
                                    AccentSteps
                                ),
                                startY = padTopPx,
                                endY = bottomY
                            )

                            val fillBrush = Brush.verticalGradient(
                                colors = listOf(
                                    AccentHeart.copy(alpha = if (c.isDark) 0.34f else 0.24f),
                                    AccentHeart.copy(alpha = if (c.isDark) 0.12f else 0.08f),
                                    AccentSteps.copy(alpha = if (c.isDark) 0.04f else 0.02f),
                                    Color.Transparent
                                ),
                                startY = padTopPx,
                                endY = bottomY
                            )

                            val revealRight = padStartPx + plotW * revealAnim.value.coerceIn(0f, 1f)

                            clipRect(
                                left = 0f,
                                top = 0f,
                                right = revealRight + 8.dp.toPx(),
                                bottom = size.height
                            ) {
                                // Min-max range whiskers behind the curve for multi-sample buckets
                                points.forEach { pt ->
                                    if (pt.sampleCount > 1 && pt.maxBpm > pt.minBpm + 0.5) {
                                        val x = xForHour(pt.hourFraction)
                                        drawLine(
                                            color = AccentHeart.copy(alpha = if (c.isDark) 0.28f else 0.20f),
                                            start = Offset(x, yForBpm(pt.maxBpm)),
                                            end = Offset(x, yForBpm(pt.minBpm)),
                                            strokeWidth = 3.5.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                }

                                segments.forEach { seg ->
                                    if (seg.size == 1) {
                                        val p = seg.first()
                                        val cx = xForHour(p.hourFraction)
                                        val cy = yForBpm(p.avgBpm)
                                        drawCircle(
                                            color = AccentHeart.copy(alpha = 0.22f),
                                            radius = 10.dp.toPx(),
                                            center = Offset(cx, cy)
                                        )
                                        drawCircle(
                                            color = AccentHeart,
                                            radius = 4.5.dp.toPx(),
                                            center = Offset(cx, cy)
                                        )
                                        drawCircle(
                                            color = c.card,
                                            radius = 2.dp.toPx(),
                                            center = Offset(cx, cy)
                                        )
                                    } else {
                                        val linePath = Path()
                                        val fillPath = Path()
                                        val coords = seg.map { Offset(xForHour(it.hourFraction), yForBpm(it.avgBpm)) }
                                        linePath.moveTo(coords.first().x, coords.first().y)
                                        fillPath.moveTo(coords.first().x, bottomY)
                                        fillPath.lineTo(coords.first().x, coords.first().y)

                                        for (i in 0 until coords.lastIndex) {
                                            val p0 = coords[i]
                                            val p1 = coords[i + 1]
                                            val midX = (p0.x + p1.x) / 2f
                                            linePath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                            fillPath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                        }
                                        fillPath.lineTo(coords.last().x, bottomY)
                                        fillPath.close()

                                        // Rich area gradient + multi-pass soft outer pulse glow
                                        drawPath(
                                            path = fillPath,
                                            brush = fillBrush
                                        )
                                        val glowBoost = if (c.isDark) 1.25f else 1f
                                        listOf(
                                            14.dp.toPx() to 0.08f,
                                            8.5.dp.toPx() to 0.15f,
                                            4.8.dp.toPx() to 0.25f
                                        ).forEach { (glowW, glowAlpha) ->
                                            drawPath(
                                                path = linePath,
                                                color = AccentHeart.copy(alpha = (glowAlpha * glowBoost).coerceAtMost(0.42f)),
                                                style = Stroke(
                                                    width = glowW,
                                                    cap = StrokeCap.Round,
                                                    join = StrokeJoin.Round
                                                )
                                            )
                                        }
                                        drawPath(
                                            path = linePath,
                                            brush = strokeBrush,
                                            style = Stroke(
                                                width = 2.8.dp.toPx(),
                                                cap = StrokeCap.Round,
                                                join = StrokeJoin.Round
                                            )
                                        )
                                        if (data.isMinuteResolution && seg.size <= 180) {
                                            coords.forEach { pt ->
                                                drawCircle(
                                                    color = AccentHeart,
                                                    radius = 2.2.dp.toPx(),
                                                    center = pt
                                                )
                                            }
                                        }
                                    }
                                }

                                // Highlight min & max subtly and latest point with a luminous hollow ring
                                if (selectedPoint == null && points.isNotEmpty()) {
                                    if (points.size >= 3) {
                                        val minPt = points.minByOrNull { it.avgBpm }
                                        val maxPt = points.maxByOrNull { it.avgBpm }
                                        if (minPt != null && maxPt != null && maxPt != minPt) {
                                            val minOffset = Offset(xForHour(minPt.hourFraction), yForBpm(minPt.avgBpm))
                                            val maxOffset = Offset(xForHour(maxPt.hourFraction), yForBpm(maxPt.avgBpm))
                                            drawCircle(color = c.card, radius = 4.6.dp.toPx(), center = minOffset)
                                            drawCircle(color = AccentSteps, radius = 3.2.dp.toPx(), center = minOffset)
                                            drawCircle(color = c.card, radius = 4.6.dp.toPx(), center = maxOffset)
                                            drawCircle(color = SpectrumAmber, radius = 3.2.dp.toPx(), center = maxOffset)
                                        }
                                    }
                                    val latestPt = points.last()
                                    val latestOffset = Offset(xForHour(latestPt.hourFraction), yForBpm(latestPt.avgBpm))
                                    drawCircle(
                                        color = AccentHeart.copy(alpha = if (c.isDark) 0.20f else 0.14f),
                                        radius = 12.dp.toPx(),
                                        center = latestOffset
                                    )
                                    drawCircle(
                                        color = AccentHeart.copy(alpha = if (c.isDark) 0.34f else 0.24f),
                                        radius = 8.dp.toPx(),
                                        center = latestOffset
                                    )
                                    drawCircle(
                                        color = if (c.isDark) c.card else Color.White,
                                        radius = 5.4.dp.toPx(),
                                        center = latestOffset
                                    )
                                    drawCircle(
                                        color = AccentHeart,
                                        radius = 5.4.dp.toPx(),
                                        center = latestOffset,
                                        style = Stroke(width = 2.6.dp.toPx())
                                    )
                                }
                            }

                            // Active touch crosshair & glowing concentric dot
                            if (selectedPoint != null && markerScale > 0.01f) {
                                val sx = xForHour(selectedPoint.hourFraction)
                                val sy = yForBpm(selectedPoint.avgBpm)

                                drawLine(
                                    color = AccentHeart.copy(alpha = 0.65f),
                                    start = Offset(sx, 0f),
                                    end = Offset(sx, bottomY),
                                    strokeWidth = 1.4.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                                )
                                drawCircle(
                                    color = AccentHeart.copy(alpha = if (c.isDark) 0.34f else 0.24f),
                                    radius = 12.dp.toPx() * markerScale,
                                    center = Offset(sx, sy)
                                )
                                drawCircle(
                                    color = AccentHeart,
                                    radius = 6.dp.toPx() * markerScale,
                                    center = Offset(sx, sy)
                                )
                                drawCircle(
                                    color = c.card,
                                    radius = 2.8.dp.toPx() * markerScale,
                                    center = Offset(sx, sy)
                                )
                            }
                        }

                        // Empty state pill overlay (zero fake curve)
                        if (!hasData) {
                            Surface(
                                color = c.card.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, c.outline),
                                modifier = Modifier.align(Alignment.Center)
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
                                        text = "No 24-hour heart rate samples",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.inkMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // X-Axis Time Labels
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = yAxisWidth + padStartDp, end = padEndDp, top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val xStyle = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFeatureSettings = "tnum"
                    )
                    listOf("12a", "6a", "12p", "6p", "12a").forEach { lbl ->
                        Text(text = lbl, style = xStyle, color = c.inkMuted)
                    }
                }

                // Optional RHR legend / clear chip row
                if (data.restingHrBpm != null || selectedPoint != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (data.restingHrBpm != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .width(14.dp)
                                        .height(2.dp)
                                        .background(AccentEmerald, RoundedCornerShape(1.dp))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Resting HR baseline · ${data.restingHrBpm.roundToInt()} bpm",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = c.inkMuted
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }
                        if (selectedPoint != null) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AccentHeart,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedIndex = -1 }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Summary Stat Pills (MIN / AVG / MAX)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HrSummaryPill(
                        label = "MIN",
                        value = Formatters.formatInt(data.minBpm),
                        accent = AccentSteps,
                        modifier = Modifier.weight(1f)
                    )
                    HrSummaryPill(
                        label = "AVG",
                        value = Formatters.formatInt(data.avgBpm),
                        accent = AccentHeart,
                        modifier = Modifier.weight(1f)
                    )
                    HrSummaryPill(
                        label = "MAX",
                        value = Formatters.formatInt(data.maxBpm),
                        accent = SpectrumAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HrSummaryPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    Surface(
        color = c.cardSubtle.copy(alpha = if (c.isDark) 0.72f else 0.85f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp
                ),
                color = c.inkMuted
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (value == Formatters.UNAVAILABLE) c.inkMuted else c.ink,
                maxLines = 1
            )
        }
    }
}

private fun findNearestPointIndex(points: List<HeartRateTrendPoint>, hour: Float): Int {
    if (points.isEmpty()) return -1
    var bestIdx = 0
    var bestDist = abs(points[0].hourFraction - hour)
    for (i in 1 until points.size) {
        val dist = abs(points[i].hourFraction - hour)
        if (dist < bestDist) {
            bestDist = dist
            bestIdx = i
        }
    }
    return bestIdx
}

private fun findZoneForBpm(bpm: Int, zones: List<HeartRateZone>): HeartRateZone? {
    if (zones.isEmpty()) return null
    return zones.firstOrNull { bpm in it.minBpm..it.maxBpm }
        ?: if (bpm < zones.first().minBpm) zones.first() else zones.last()
}

private fun zoneColorFor(zone: Int): Color = when (zone) {
    1 -> AccentSteps
    2 -> AccentEmerald
    3 -> AccentAmber
    4 -> AccentHeart
    else -> AccentHrv
}
