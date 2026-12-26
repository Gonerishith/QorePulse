package com.example.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.data.model.OvernightVital7DayTrend
import com.example.data.model.OvernightVitalDayPoint
import com.example.data.model.OvernightVitalKind
import com.example.data.model.UnitSystem
import com.example.data.model.VitalDetailAnalyzer
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentHrv
import com.example.ui.theme.AccentSleep
import com.example.ui.theme.AccentSpO2
import com.example.ui.theme.QoreTheme
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Historical 7-day trend comparison card strictly scoped to sleeping-window vitals
 * (Heart Rate, HRV, SpO₂, and Body/Skin Temperature). Complements the single-night
 * breakdown view above with a normalized multi-vital comparison overlay as well as
 * individual range-whisker trend charts against a 7-day average baseline.
 */
@Composable
fun SleepVitals7DayTrendCard(
    trends: List<OvernightVital7DayTrend>,
    selectedDay: LocalDate,
    unitSystem: UnitSystem,
    onSelectDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()

    val orderedTrends = remember(trends) {
        if (trends.isNotEmpty()) {
            trends
        } else {
            OvernightVitalKind.entries.map { OvernightVital7DayTrend(kind = it) }
        }
    }

    val recordedTrends = remember(orderedTrends) { orderedTrends.filter { it.hasData } }
    val anyData = recordedTrends.isNotEmpty()
    val maxRecordedNights = remember(orderedTrends) { orderedTrends.maxOfOrNull { it.recordedNights } ?: 0 }

    // null == Compare All (normalized multi-vital overlay); non-null == single vital deep trend
    var selectedMode by remember { mutableStateOf<OvernightVitalKind?>(null) }
    val activeTrend = remember(orderedTrends, selectedMode) {
        selectedMode?.let { kind -> orderedTrends.firstOrNull { it.kind == kind } }
    }
    val cardAccent = selectedMode?.let { trendAccent(it) } ?: AccentSleep

    val axisReferencePoints = remember(orderedTrends) {
        orderedTrends.firstOrNull { it.points.size == 7 }?.points ?: emptyList()
    }
    val defaultIdx = remember(axisReferencePoints, selectedDay) {
        val exact = axisReferencePoints.indexOfFirst { it.date == selectedDay }
        if (exact >= 0) exact else (axisReferencePoints.lastIndex).coerceAtLeast(0)
    }
    var inspectedIdx by remember(axisReferencePoints, selectedDay) { mutableIntStateOf(defaultIdx) }

    val inspectedDayPoint = axisReferencePoints.getOrNull(inspectedIdx)
    val inspectedHasAnyVital = remember(orderedTrends, inspectedIdx) {
        orderedTrends.any { it.points.getOrNull(inspectedIdx)?.hasData == true }
    }

    var revealed by remember(orderedTrends) { mutableStateOf(false) }
    LaunchedEffect(orderedTrends) { revealed = true }
    val revealProgress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        label = "sleep_vitals_7d_reveal"
    )

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        borderWidth = 1.dp,
        elevation = 7.dp,
        accentTint = cardAccent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sleep_vitals_7d_trend_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(cardAccent.copy(alpha = if (c.isDark) 0.22f else 0.13f))
                    ) {
                        Icon(
                            imageVector = if (selectedMode == null) Icons.Rounded.CompareArrows else Icons.Rounded.AutoGraph,
                            contentDescription = null,
                            tint = cardAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "7-Day Sleep Vitals Trend",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (anyData) {
                                "$maxRecordedNights/7 nights · tap a night to compare"
                            } else {
                                "Heart Rate, HRV, SpO₂ & Temp vs. 7-day baseline"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Active vital baseline delta badge or Compare scale pill
                val headerBadge = remember(activeTrend, unitSystem, selectedMode) {
                    when {
                        selectedMode == null && anyData -> "Normalized"
                        activeTrend?.deltaVsBaseline != null -> {
                            "vs 7d avg ${formatVitalDelta(activeTrend.kind, activeTrend.deltaVsBaseline, unitSystem, activeTrend.isTemperatureDelta)}"
                        }
                        else -> null
                    }
                }
                if (headerBadge != null) {
                    val deltaVal = activeTrend?.deltaVsBaseline
                    val badgeColor = if (selectedMode == null || deltaVal == null) {
                        cardAccent
                    } else {
                        deltaToneColor(activeTrend.kind, deltaVal, cardAccent)
                    }
                    Surface(
                        color = badgeColor.copy(alpha = if (c.isDark) 0.22f else 0.12f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.30f)),
                        modifier = Modifier.testTag("sleep_vitals_7d_header_badge")
                    ) {
                        Text(
                            text = headerBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = badgeColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Mode & Vital Filter Pills (Compare | Heart Rate | HRV | SpO₂ | Temp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrendModeChip(
                    label = "Compare",
                    accent = AccentSleep,
                    selected = selectedMode == null,
                    testTag = "sleep_vitals_7d_tab_compare",
                    onClick = {
                        haptics.tick()
                        selectedMode = null
                    }
                )
                orderedTrends.forEach { trend ->
                    TrendModeChip(
                        label = trend.displayTitle,
                        accent = trendAccent(trend.kind),
                        selected = selectedMode == trend.kind,
                        testTag = "sleep_vitals_7d_tab_${trend.kind.name.lowercase()}",
                        onClick = {
                            haptics.tick()
                            selectedMode = trend.kind
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (!anyData) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.ghostTrack.copy(alpha = 0.55f))
                        .padding(18.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = c.inkMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "No sleeping vitals logged across these 7 nights yet. Sync Health Connect or keep wearing your band while sleeping to build your 7-day trend comparison.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                AnimatedContent(
                    targetState = selectedMode,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    },
                    label = "sleep_vitals_7d_chart_mode"
                ) { mode ->
                    if (mode == null) {
                        CompareOverlaySection(
                            trends = orderedTrends,
                            axisPoints = axisReferencePoints,
                            inspectedIdx = inspectedIdx,
                            selectedDay = selectedDay,
                            unitSystem = unitSystem,
                            revealProgress = revealProgress,
                            onInspect = { idx ->
                                if (inspectedIdx != idx) {
                                    haptics.tick()
                                    inspectedIdx = idx
                                }
                            }
                        )
                    } else {
                        val trend = orderedTrends.first { it.kind == mode }
                        SingleVital7DaySection(
                            trend = trend,
                            inspectedIdx = inspectedIdx,
                            unitSystem = unitSystem,
                            revealProgress = revealProgress,
                            onInspect = { idx ->
                                if (inspectedIdx != idx) {
                                    haptics.tick()
                                    inspectedIdx = idx
                                }
                            }
                        )
                    }
                }

                // Inspected Night Header Strip + Quick Jump to that Night
                if (inspectedDayPoint != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val canJump = inspectedDayPoint.date != selectedDay && inspectedHasAnyVital
                    Surface(
                        color = c.cardSubtle.copy(alpha = if (c.isDark) 0.58f else 0.78f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (canJump) {
                                    Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            haptics.tick()
                                            onSelectDay(inspectedDayPoint.date)
                                        }
                                        .testTag("sleep_vitals_7d_jump_day")
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        append(inspectedDayPoint.dayShortLabel)
                                        append(", ")
                                        append(inspectedDayPoint.dateLabel)
                                        if (inspectedDayPoint.date == selectedDay) append(" · Selected night")
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = c.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (inspectedHasAnyVital) {
                                        "Strictly sleeping-window measurements"
                                    } else {
                                        "No sleeping vitals recorded on this night"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkMuted,
                                    maxLines = 1
                                )
                            }
                            if (canJump) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "View night",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = cardAccent
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Jump to selected night breakdown",
                                        tint = cardAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareOverlaySection(
    trends: List<OvernightVital7DayTrend>,
    axisPoints: List<OvernightVitalDayPoint>,
    inspectedIdx: Int,
    selectedDay: LocalDate,
    unitSystem: UnitSystem,
    revealProgress: Float,
    onInspect: (Int) -> Unit
) {
    val c = QoreTheme.colors
    val available = remember(trends) { trends.filter { it.hasData } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Multi-line Normalized 7-Day Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .pointerInput(axisPoints) {
                    detectTapGestures { offset ->
                        if (axisPoints.isEmpty()) return@detectTapGestures
                        val padH = 14.dp.toPx()
                        val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                        val frac = ((offset.x - padH) / usableW).coerceIn(0f, 1f)
                        val idx = (frac * (axisPoints.size - 1)).roundToInt().coerceIn(0, axisPoints.lastIndex)
                        onInspect(idx)
                    }
                }
                .testTag("sleep_vitals_7d_compare_canvas")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val padH = 14.dp.toPx()
                val padTop = 16.dp.toPx()
                val padBottom = 16.dp.toPx()
                val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                val count = axisPoints.size.coerceAtLeast(2)

                // Horizontal subtle reference bands (high / mid / low relative to each vital's 7-day range)
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = padTop + usableH * frac
                    drawLine(
                        color = c.outline.copy(alpha = if (c.isDark) 0.45f else 0.55f),
                        start = Offset(padH, y),
                        end = Offset(padH + usableW, y),
                        strokeWidth = 0.9.dp.toPx(),
                        pathEffect = if (frac == 0.5f) dash else null
                    )
                }

                fun xFor(idx: Int): Float = padH + (idx.toFloat() / (count - 1)) * usableW

                // Highlight band for inspected day
                if (inspectedIdx in axisPoints.indices) {
                    val colW = (usableW / count) * 0.72f
                    val cx = xFor(inspectedIdx)
                    drawRoundRect(
                        color = AccentSleep.copy(alpha = if (c.isDark) 0.16f else 0.10f),
                        topLeft = Offset((cx - colW / 2f).coerceAtLeast(0f), padTop - 6.dp.toPx()),
                        size = Size(colW, usableH + 12.dp.toPx()),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                    )
                }

                // Draw each available vital series normalized 0..1 within its own 7-day nightly average range
                val nodeSurface = if (c.isDark) c.card else Color.White
                available.forEach { trend ->
                    val accent = trendAccent(trend.kind)
                    val avgs = trend.points.mapNotNull { it.avgValue }
                    val minV = avgs.minOrNull() ?: return@forEach
                    val maxV = avgs.maxOrNull() ?: return@forEach
                    val span = (maxV - minV)

                    val coords = trend.points.mapIndexedNotNull { idx, pt ->
                        val v = pt.avgValue ?: return@mapIndexedNotNull null
                        val norm = if (span < 0.0001) {
                            0.5f
                        } else {
                            (((v - minV) / span).toFloat()).coerceIn(0.08f, 0.92f)
                        }
                        val targetY = padTop + usableH * (1f - norm)
                        val animatedY = padTop + usableH * 0.5f + (targetY - (padTop + usableH * 0.5f)) * revealProgress
                        idx to Offset(xFor(idx), animatedY)
                    }

                    if (coords.size >= 2) {
                        val path = Path().apply {
                            moveTo(coords.first().second.x, coords.first().second.y)
                            for (i in 0 until coords.lastIndex) {
                                val p0 = coords[i].second
                                val p1 = coords[i + 1].second
                                val midX = (p0.x + p1.x) / 2f
                                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = accent.copy(alpha = if (c.isDark) 0.24f else 0.16f),
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = path,
                            color = accent,
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    coords.forEach { (idx, pt) ->
                        val isActive = idx == inspectedIdx
                        if (isActive) {
                            drawCircle(color = accent.copy(alpha = 0.24f), radius = 9.dp.toPx(), center = pt)
                            drawCircle(color = nodeSurface, radius = 5.2.dp.toPx(), center = pt)
                            drawCircle(color = accent, radius = 5.2.dp.toPx(), center = pt, style = Stroke(width = 2.4.dp.toPx()))
                        } else {
                            drawCircle(color = nodeSurface, radius = 4.2.dp.toPx(), center = pt)
                            drawCircle(color = accent, radius = 2.8.dp.toPx(), center = pt)
                        }
                    }
                }
            }
        }

        // Day Labels Strip (highlights selected and inspected day)
        DayAxisLabelsRow(
            points = axisPoints,
            inspectedIdx = inspectedIdx,
            selectedDay = selectedDay,
            accent = AccentSleep,
            onInspect = onInspect
        )

        // Color-Coded Legend Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            available.forEach { trend ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(trendAccent(trend.kind))
                    )
                    Text(
                        text = trend.displayTitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = c.inkMuted
                    )
                }
            }
            Text(
                text = "· Scaled to each vital's 7d range",
                style = MaterialTheme.typography.labelSmall,
                color = c.inkMuted.copy(alpha = 0.72f)
            )
        }

        // 2x2 Inspected-Night Comparison Readout Grid
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompareVitalReadoutTile(
                    trend = trends[0],
                    inspectedIdx = inspectedIdx,
                    unitSystem = unitSystem,
                    modifier = Modifier.weight(1f)
                )
                CompareVitalReadoutTile(
                    trend = trends[1],
                    inspectedIdx = inspectedIdx,
                    unitSystem = unitSystem,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompareVitalReadoutTile(
                    trend = trends[2],
                    inspectedIdx = inspectedIdx,
                    unitSystem = unitSystem,
                    modifier = Modifier.weight(1f)
                )
                CompareVitalReadoutTile(
                    trend = trends[3],
                    inspectedIdx = inspectedIdx,
                    unitSystem = unitSystem,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CompareVitalReadoutTile(
    trend: OvernightVital7DayTrend,
    inspectedIdx: Int,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val accent = trendAccent(trend.kind)
    val pt = trend.points.getOrNull(inspectedIdx)
    val dayAvg = pt?.avgValue
    val baseline = trend.sevenDayAvg
    val delta = if (dayAvg != null && baseline != null && trend.recordedNights >= 2) {
        dayAvg - baseline
    } else {
        null
    }

    Surface(
        color = c.cardSubtle.copy(alpha = if (c.isDark) 0.58f else 0.78f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = trendIcon(trend.kind),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = trend.displayTitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = VitalDetailAnalyzer.formatValue(
                    metric = trend.kind.detailMetric,
                    value = dayAvg,
                    unitSystem = unitSystem,
                    isTemperatureDelta = trend.isTemperatureDelta
                ),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (dayAvg != null) c.ink else c.inkMuted,
                maxLines = 1
            )
            Text(
                text = when {
                    delta != null -> "${formatVitalDelta(trend.kind, delta, unitSystem, trend.isTemperatureDelta)} vs 7d"
                    baseline != null -> "7d avg ${VitalDetailAnalyzer.formatValue(trend.kind.detailMetric, baseline, unitSystem, trend.isTemperatureDelta)}"
                    else -> "No sleep data"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = if (delta != null) deltaToneColor(trend.kind, delta, accent) else c.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SingleVital7DaySection(
    trend: OvernightVital7DayTrend,
    inspectedIdx: Int,
    unitSystem: UnitSystem,
    revealProgress: Float,
    onInspect: (Int) -> Unit
) {
    val c = QoreTheme.colors
    val accent = trendAccent(trend.kind)
    val textMeasurer = rememberTextMeasurer()
    val refStyle = remember(accent) {
        TextStyle(
            color = accent,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = "tnum"
        )
    }

    val inspectedPt = trend.points.getOrNull(inspectedIdx)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!trend.hasData) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.ghostTrack.copy(alpha = 0.55f))
                    .padding(16.dp)
            ) {
                Text(
                    text = "No sleeping ${trend.fullTitle.lowercase()} readings recorded in the past 7 nights.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkMuted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val allLows = remember(trend.points) { trend.points.mapNotNull { it.minValue ?: it.avgValue } }
            val allHighs = remember(trend.points) { trend.points.mapNotNull { it.maxValue ?: it.avgValue } }
            val minV = remember(allLows) { allLows.minOrNull() ?: 0.0 }
            val maxV = remember(allHighs) { allHighs.maxOrNull() ?: 1.0 }
            val rawSpan = (maxV - minV).coerceAtLeast(if (trend.kind == OvernightVitalKind.TEMPERATURE) 0.4 else 2.0)
            val padMin = minV - rawSpan * 0.18
            val padMax = maxV + rawSpan * 0.18
            val padSpan = (padMax - padMin).coerceAtLeast(0.2)
            val nodeSurface = if (c.isDark) c.card else Color.White

            // Headline readout for inspected night
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = VitalDetailAnalyzer.formatValue(
                            metric = trend.kind.detailMetric,
                            value = inspectedPt?.avgValue,
                            unitSystem = unitSystem,
                            isTemperatureDelta = trend.isTemperatureDelta
                        ),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (inspectedPt?.hasData == true) c.ink else c.inkMuted
                    )
                    Text(
                        text = if (inspectedPt?.hasData == true) {
                            val minS = VitalDetailAnalyzer.formatValue(trend.kind.detailMetric, inspectedPt.minValue, unitSystem, trend.isTemperatureDelta)
                            val maxS = VitalDetailAnalyzer.formatValue(trend.kind.detailMetric, inspectedPt.maxValue, unitSystem, trend.isTemperatureDelta)
                            "Nightly avg · Range $minS – $maxS (${inspectedPt.sampleCount} pts)"
                        } else {
                            "No ${trend.displayTitle} recorded on ${inspectedPt?.dateLabel.orEmpty()}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = c.inkMuted
                    )
                }
            }

            // Interactive Range-Whisker + Average Spline + 7-Day Baseline Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .pointerInput(trend.points) {
                        detectTapGestures { offset ->
                            if (trend.points.isEmpty()) return@detectTapGestures
                            val padH = 16.dp.toPx()
                            val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                            val frac = ((offset.x - padH) / usableW).coerceIn(0f, 1f)
                            val idx = (frac * (trend.points.size - 1)).roundToInt().coerceIn(0, trend.points.lastIndex)
                            onInspect(idx)
                        }
                    }
                    .testTag("sleep_vitals_7d_single_canvas")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val padH = 16.dp.toPx()
                    val padTop = 18.dp.toPx()
                    val padBottom = 16.dp.toPx()
                    val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
                    val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                    val count = trend.points.size.coerceAtLeast(2)

                    fun xFor(idx: Int): Float = padH + (idx.toFloat() / (count - 1)) * usableW
                    fun yFor(value: Double): Float {
                        val norm = ((value - padMin) / padSpan).toFloat().coerceIn(0f, 1f)
                        return padTop + usableH * (1f - norm)
                    }

                    // Bottom baseline rule
                    drawLine(
                        color = c.outline.copy(alpha = if (c.isDark) 0.45f else 0.55f),
                        start = Offset(padH, padTop + usableH),
                        end = Offset(padH + usableW, padTop + usableH),
                        strokeWidth = 0.9.dp.toPx()
                    )

                    // Highlight active day column
                    if (inspectedIdx in trend.points.indices) {
                        val colW = (usableW / count) * 0.68f
                        val cx = xFor(inspectedIdx)
                        drawRoundRect(
                            color = accent.copy(alpha = if (c.isDark) 0.16f else 0.10f),
                            topLeft = Offset((cx - colW / 2f).coerceAtLeast(0f), padTop - 6.dp.toPx()),
                            size = Size(colW, usableH + 12.dp.toPx()),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                        )
                    }

                    // Dashed 7-day average baseline
                    trend.sevenDayAvg?.let { avg7 ->
                        val yAvg = yFor(avg7)
                        drawLine(
                            color = accent.copy(alpha = 0.55f),
                            start = Offset(padH, yAvg),
                            end = Offset(padH + usableW, yAvg),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                        val labelText = "7d avg"
                        val measured = textMeasurer.measure(labelText, style = refStyle)
                        val lx = (padH + usableW - measured.size.width).coerceAtLeast(padH)
                        val ly = (yAvg - measured.size.height - 3.dp.toPx()).coerceAtLeast(0f)
                        drawText(textLayoutResult = measured, topLeft = Offset(lx, ly))
                    }

                    // Vertical Min–Max range whisker capsules behind each night's average dot
                    val barW = 7.dp.toPx()
                    trend.points.forEachIndexed { idx, pt ->
                        val cx = xFor(idx)
                        if (pt.hasData && pt.minValue != null && pt.maxValue != null && pt.avgValue != null) {
                            val yAvg = yFor(pt.avgValue)
                            val yTopTarget = yFor(pt.maxValue)
                            val yBotTarget = yFor(pt.minValue)
                            val yTop = yAvg + (yTopTarget - yAvg) * revealProgress
                            val yBot = yAvg + (yBotTarget - yAvg) * revealProgress
                            val h = (yBot - yTop).coerceAtLeast(barW)
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        accent.copy(alpha = if (idx == inspectedIdx) 0.44f else 0.24f),
                                        accent.copy(alpha = if (idx == inspectedIdx) 0.20f else 0.11f)
                                    ),
                                    startY = yTop,
                                    endY = yTop + h
                                ),
                                topLeft = Offset(cx - barW / 2f, yTop),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        } else {
                            // Subtle hollow tick marking unrecorded night
                            drawCircle(
                                color = c.outline.copy(alpha = 0.65f),
                                radius = 3.dp.toPx(),
                                center = Offset(cx, padTop + usableH - 6.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }

                    // Smooth spline connecting recorded nightly averages
                    val avgCoords = trend.points.mapIndexedNotNull { idx, pt ->
                        val v = pt.avgValue ?: return@mapIndexedNotNull null
                        idx to Offset(xFor(idx), yFor(v))
                    }
                    if (avgCoords.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(avgCoords.first().second.x, avgCoords.first().second.y)
                            for (i in 0 until avgCoords.lastIndex) {
                                val p0 = avgCoords[i].second
                                val p1 = avgCoords[i + 1].second
                                val midX = (p0.x + p1.x) / 2f
                                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            }
                        }
                        drawPath(
                            path = linePath,
                            color = accent.copy(alpha = if (c.isDark) 0.28f else 0.18f),
                            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            path = linePath,
                            color = accent,
                            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    // Crisp data nodes
                    avgCoords.forEach { (idx, pt) ->
                        if (idx == inspectedIdx) {
                            drawCircle(color = accent.copy(alpha = 0.24f), radius = 11.dp.toPx(), center = pt)
                            drawCircle(color = nodeSurface, radius = 6.dp.toPx(), center = pt)
                            drawCircle(color = accent, radius = 6.dp.toPx(), center = pt, style = Stroke(width = 2.6.dp.toPx()))
                        } else {
                            drawCircle(color = nodeSurface, radius = 4.6.dp.toPx(), center = pt)
                            drawCircle(color = accent, radius = 3.1.dp.toPx(), center = pt)
                        }
                    }
                }
            }

            // Day axis selector labels
            DayAxisLabelsRow(
                points = trend.points,
                inspectedIdx = inspectedIdx,
                selectedDay = trend.points.firstOrNull { it.isSelectedDay }?.date ?: LocalDate.now(),
                accent = accent,
                onInspect = onInspect
            )

            // 7-day Summary Row (Lowest / 7d Average / Highest)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrendMiniStat(
                    label = "7d Lowest",
                    value = VitalDetailAnalyzer.formatValue(trend.kind.detailMetric, trend.sevenDayMin, unitSystem, trend.isTemperatureDelta),
                    accent = AccentSpO2,
                    modifier = Modifier.weight(1f)
                )
                TrendMiniStat(
                    label = "7d Average",
                    value = VitalDetailAnalyzer.formatValue(trend.kind.detailMetric, trend.sevenDayAvg, unitSystem, trend.isTemperatureDelta),
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                TrendMiniStat(
                    label = "7d Highest",
                    value = VitalDetailAnalyzer.formatValue(trend.kind.detailMetric, trend.sevenDayMax, unitSystem, trend.isTemperatureDelta),
                    accent = AccentHeart,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DayAxisLabelsRow(
    points: List<OvernightVitalDayPoint>,
    inspectedIdx: Int,
    selectedDay: LocalDate,
    accent: Color,
    onInspect: (Int) -> Unit
) {
    val c = QoreTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        points.forEachIndexed { idx, pt ->
            val isInspected = idx == inspectedIdx
            val isSelected = pt.date == selectedDay
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onInspect(idx) }
                    .padding(vertical = 6.dp)
            ) {
                Text(
                    text = pt.dayLetter,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isInspected || isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 11.5.sp
                    ),
                    color = when {
                        isInspected -> accent
                        isSelected -> c.ink
                        else -> c.inkMuted
                    }
                )
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .size(if (isInspected) 5.dp else 3.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isInspected -> accent
                                isSelected -> c.inkMuted.copy(alpha = 0.65f)
                                else -> Color.Transparent
                            }
                        )
                )
            }
        }
    }
}

@Composable
private fun TrendModeChip(
    label: String,
    accent: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val c = QoreTheme.colors
    Surface(
        color = if (selected) accent else c.cardSubtle.copy(alpha = if (c.isDark) 0.65f else 0.85f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(
            1.dp,
            if (selected) accent else c.outline.copy(alpha = 0.55f)
        ),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.sp
                ),
                color = if (selected) Color.White else c.ink,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TrendMiniStat(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    Surface(
        color = c.cardSubtle.copy(alpha = if (c.isDark) 0.58f else 0.78f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (value == Formatters.UNAVAILABLE) c.inkMuted else c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun trendAccent(kind: OvernightVitalKind): Color = when (kind) {
    OvernightVitalKind.HEART_RATE -> AccentHeart
    OvernightVitalKind.HRV -> AccentHrv
    OvernightVitalKind.SPO2 -> AccentSpO2
    OvernightVitalKind.TEMPERATURE -> AccentAmber
}

private fun trendIcon(kind: OvernightVitalKind): ImageVector = when (kind) {
    OvernightVitalKind.HEART_RATE -> Icons.Rounded.Favorite
    OvernightVitalKind.HRV -> Icons.Rounded.GraphicEq
    OvernightVitalKind.SPO2 -> Icons.Rounded.WaterDrop
    OvernightVitalKind.TEMPERATURE -> Icons.Rounded.Thermostat
}

private fun deltaToneColor(kind: OvernightVitalKind, delta: Double, fallback: Color): Color {
    if (abs(delta) < 0.05) return fallback
    return when (kind) {
        OvernightVitalKind.HEART_RATE -> if (delta <= 0) AccentEmerald else AccentAmber
        OvernightVitalKind.HRV -> if (delta >= 0) AccentEmerald else AccentAmber
        OvernightVitalKind.SPO2 -> if (delta >= 0) AccentEmerald else AccentAmber
        OvernightVitalKind.TEMPERATURE -> fallback
    }
}

private fun formatVitalDelta(
    kind: OvernightVitalKind,
    delta: Double,
    unitSystem: UnitSystem,
    isTemperatureDelta: Boolean
): String {
    val sign = when {
        delta > 0.0001 -> "+"
        delta < -0.0001 -> "−"
        else -> ""
    }
    val absVal = abs(delta)
    return when (kind) {
        OvernightVitalKind.HEART_RATE -> "$sign${absVal.roundToInt()} bpm"
        OvernightVitalKind.HRV -> String.format(Locale.getDefault(), "%s%.1f ms", sign, absVal)
        OvernightVitalKind.SPO2 -> String.format(Locale.getDefault(), "%s%.1f%%", sign, absVal)
        OvernightVitalKind.TEMPERATURE -> {
            val scaled = if (unitSystem == UnitSystem.IMPERIAL) absVal * 1.8 else absVal
            val unit = if (unitSystem == UnitSystem.IMPERIAL) "°F" else "°C"
            val prefix = if (isTemperatureDelta) "Δ " else ""
            String.format(Locale.getDefault(), "%s%s%.2f%s", prefix, sign, scaled, unit)
        }
    }
}
