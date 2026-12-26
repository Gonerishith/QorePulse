package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.VitalDetailMetric
import com.example.data.model.VitalTier
import com.example.data.model.VitalTierSlice
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSpO2
import com.example.ui.theme.QoreTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Three signature radial/pie distribution diagram styles mapped to the most fitting vital metrics.
 * Rendered purely with Skia vector paths & gradients (zero RenderEffect blur or shadow stalls).
 */
enum class VitalDistributionStyle {
    /** Reference 1: Exploded two-layer frosted radial glow pie (optimal vs attention share). */
    SPLIT_RADIAL_PIE,

    /** Reference 2: Thin rounded outer arc ring paired with soft translucent inner capsule bands. */
    CAPSULE_GLOW_DONUT,

    /** Reference 3: Concentric circular radar grid with silky smooth organic closed spline blob. */
    ORGANIC_RADAR_BLOB;

    companion object {
        fun forMetric(metric: VitalDetailMetric): VitalDistributionStyle = when (metric) {
            // Threshold / optimal-vs-alert vitals → Exploded frosted radial pie
            VitalDetailMetric.SPO2 -> SPLIT_RADIAL_PIE
            VitalDetailMetric.RESPIRATORY_RATE -> SPLIT_RADIAL_PIE
            VitalDetailMetric.TEMPERATURE -> SPLIT_RADIAL_PIE
            VitalDetailMetric.BODY_FAT -> SPLIT_RADIAL_PIE

            // Multi-zone heart, strain & volume vitals → Segmented capsule-glow donut ring
            VitalDetailMetric.HEART_RATE -> CAPSULE_GLOW_DONUT
            VitalDetailMetric.RESTING_HR -> CAPSULE_GLOW_DONUT
            VitalDetailMetric.STRESS -> CAPSULE_GLOW_DONUT
            VitalDetailMetric.FLOORS_CLIMBED -> CAPSULE_GLOW_DONUT

            // Balance & fitness readiness vitals → Smooth organic radar spline blob
            VitalDetailMetric.HRV_RMSSD -> ORGANIC_RADAR_BLOB
            VitalDetailMetric.VO2_MAX -> ORGANIC_RADAR_BLOB
            VitalDetailMetric.WEIGHT -> ORGANIC_RADAR_BLOB
        }
    }
}

private fun vitalTierColor(tier: VitalTier): Color = when (tier) {
    VitalTier.LOW -> AccentHeart
    VitalTier.MEDIUM -> AccentAmber
    VitalTier.GOOD -> AccentSpO2
    VitalTier.EXCELLENT -> AccentEmerald
}

/**
 * Unified quality distribution card hosting the metric's matched radial/pie diagram
 * plus a crisp interactive 4-tier legend (Low / Medium / Good / Excellent).
 */
@Composable
fun VitalDistributionCard(
    metric: VitalDetailMetric,
    metricTitle: String,
    accent: Color,
    totalSamples: Int,
    slices: List<VitalTierSlice>,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val style = remember(metric) { VitalDistributionStyle.forMetric(metric) }
    val dominantTier = remember(slices) {
        slices.maxByOrNull { it.count }?.takeIf { it.count > 0 }?.tier
    }
    var selectedTier by remember(metric, totalSamples) { mutableStateOf<VitalTier?>(null) }
    val activeTier = selectedTier ?: dominantTier

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        elevation = 6.dp,
        accentTint = accent,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Column {
                Text(
                    text = "Quality Distribution",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = c.ink
                )
                Text(
                    text = "$metricTitle · Low / Medium / Good / Excellent",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted
                )
            }

            // Signature diagram centered prominently with crisp breathing room
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            ) {
                when (style) {
                    VitalDistributionStyle.SPLIT_RADIAL_PIE -> SplitFrostedRadialPie(
                        accent = accent,
                        totalSamples = totalSamples,
                        slices = slices
                    )

                    VitalDistributionStyle.CAPSULE_GLOW_DONUT -> CapsuleGlowDonutChart(
                        totalSamples = totalSamples,
                        slices = slices,
                        activeTier = activeTier
                    )

                    VitalDistributionStyle.ORGANIC_RADAR_BLOB -> OrganicRadarBlobChart(
                        accent = accent,
                        totalSamples = totalSamples,
                        slices = slices
                    )
                }
            }

            // Interactive 4-tier breakdown legend
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slices.forEach { slice ->
                    val tierClr = vitalTierColor(slice.tier)
                    val pct = (slice.share * 100f).roundToInt()
                    val isHighlighted = style == VitalDistributionStyle.CAPSULE_GLOW_DONUT &&
                        slice.tier == activeTier && totalSamples > 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isHighlighted) {
                                    tierClr.copy(alpha = if (c.isDark) 0.16f else 0.10f)
                                } else {
                                    Color.Transparent
                                }
                            )
                            .clickable(enabled = style == VitalDistributionStyle.CAPSULE_GLOW_DONUT && slice.count > 0) {
                                selectedTier = if (selectedTier == slice.tier) null else slice.tier
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(tierClr)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = slice.tier.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.ink,
                                    maxLines = 1
                                )
                                if (slice.rangeHint.isNotBlank()) {
                                    Text(
                                        text = slice.rangeHint,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = c.inkMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${slice.count}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = c.inkMuted
                            )
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (slice.count > 0) tierClr else c.inkMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reference Diagram 1: Two-layer exploded frosted radial glow pie chart.
 * Pairs Optimal (Good + Excellent) against Attention (Low + Medium) over a luminous inner core.
 */
@Composable
private fun SplitFrostedRadialPie(
    accent: Color,
    totalSamples: Int,
    slices: List<VitalTierSlice>
) {
    val c = QoreTheme.colors
    val optimalCount = remember(slices) {
        slices.filter { it.tier == VitalTier.GOOD || it.tier == VitalTier.EXCELLENT }.sumOf { it.count }
    }
    val attentionCount = (totalSamples - optimalCount).coerceAtLeast(0)
    val optimalShare = if (totalSamples > 0) optimalCount.toFloat() / totalSamples else 0f
    val attentionShare = if (totalSamples > 0) attentionCount.toFloat() / totalSamples else 0f
    val optimalPct = (optimalShare * 100f).roundToInt()
    val attentionPct = (attentionShare * 100f).roundToInt()

    val deepCoreColor = remember(accent) { accent.copy(alpha = 0.92f) }
    val brightCoreColor = remember(accent) { AccentSpO2.copy(alpha = 0.90f) }
    val frostedOuterRim = if (c.isDark) Color(0xFF1F3042).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.92f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(216.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val outerR = (minOf(w, h) / 2f) - 12.dp.toPx()
            val innerR = outerR * 0.62f

            if (totalSamples == 0) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(c.inkMuted.copy(alpha = 0.16f), frostedOuterRim),
                        center = Offset(cx, cy),
                        radius = outerR
                    ),
                    radius = outerR,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = c.inkMuted.copy(alpha = 0.18f),
                    radius = outerR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
                return@Canvas
            }

            // Inner glowing core circle revealed inside the exploded gap
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF4267EA), accent, brightCoreColor),
                    start = Offset(cx - innerR, cy - innerR),
                    end = Offset(cx + innerR, cy + innerR)
                ),
                radius = innerR,
                center = Offset(cx, cy)
            )

            val majorStart = 0f
            val attentionSweep = (attentionShare * 360f).coerceIn(0f, 360f)
            val optimalSweep = (360f - attentionSweep).coerceIn(0f, 360f)
            val gapPx = if (attentionCount > 0 && optimalCount > 0) 9.dp.toPx() else 0f

            // Major slice (Optimal = Good + Excellent)
            if (optimalCount > 0) {
                val startDeg = majorStart + (if (attentionCount > 0) 3f else 0f)
                val sweepDeg = (optimalSweep - (if (attentionCount > 0) 6f else 0f)).coerceAtLeast(4f)
                val midRad = ((startDeg + sweepDeg / 2f) * PI / 180.0)
                val dx = (cos(midRad) * (gapPx * 0.35f)).toFloat()
                val dy = (sin(midRad) * (gapPx * 0.35f)).toFloat()
                translate(left = dx, top = dy) {
                    val brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFF3E6DF0),
                            0.50f to deepCoreColor.copy(alpha = 0.88f),
                            0.74f to brightCoreColor.copy(alpha = 0.50f),
                            1f to frostedOuterRim
                        ),
                        center = Offset(cx, cy),
                        radius = outerR
                    )
                    drawArc(
                        brush = brush,
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = true,
                        topLeft = Offset(cx - outerR, cy - outerR),
                        size = Size(outerR * 2f, outerR * 2f)
                    )
                    drawArc(
                        color = Color.White.copy(alpha = if (c.isDark) 0.22f else 0.72f),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = true,
                        topLeft = Offset(cx - outerR, cy - outerR),
                        size = Size(outerR * 2f, outerR * 2f),
                        style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
                    )
                }
            }

            // Exploded secondary slice (Attention = Low + Medium) lifted smoothly outward
            if (attentionCount > 0) {
                val startDeg = -attentionSweep + (if (optimalCount > 0) 3f else 0f)
                val sweepDeg = (attentionSweep - (if (optimalCount > 0) 6f else 0f)).coerceAtLeast(4f)
                val midRad = ((startDeg + sweepDeg / 2f) * PI / 180.0)
                val dx = (cos(midRad) * gapPx).toFloat()
                val dy = (sin(midRad) * gapPx).toFloat()
                translate(left = dx, top = dy) {
                    val brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFF4F78F7),
                            0.46f to accent.copy(alpha = 0.86f),
                            0.74f to AccentAmber.copy(alpha = 0.36f),
                            1f to frostedOuterRim
                        ),
                        center = Offset(cx, cy),
                        radius = outerR * 0.94f
                    )
                    drawArc(
                        brush = brush,
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = true,
                        topLeft = Offset(cx - outerR * 0.94f, cy - outerR * 0.94f),
                        size = Size(outerR * 1.88f, outerR * 1.88f)
                    )
                    drawArc(
                        color = Color.White.copy(alpha = if (c.isDark) 0.24f else 0.80f),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = true,
                        topLeft = Offset(cx - outerR * 0.94f, cy - outerR * 0.94f),
                        size = Size(outerR * 1.88f, outerR * 1.88f),
                        style = Stroke(width = 1.dp.toPx(), join = StrokeJoin.Round)
                    )
                }
            }
        }

        // Clean percentage + reading count overlays inside the two slices
        if (totalSamples == 0) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.inkMuted
                )
                Text(
                    text = "readings",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted
                )
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                if (attentionCount > 0) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$attentionPct%",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White
                        )
                        Text(
                            text = "$attentionCount low/med",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    }
                }
                if (optimalCount > 0) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$optimalPct%",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White
                        )
                        Text(
                            text = "$optimalCount optimal",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Color.White.copy(alpha = 0.86f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reference Diagram 2: Thin crisp rounded-cap outer arc ring paired with lush soft translucent
 * pill-shaped inner bands hugging each segment, plus interactive center tier readout.
 */
@Composable
private fun CapsuleGlowDonutChart(
    totalSamples: Int,
    slices: List<VitalTierSlice>,
    activeTier: VitalTier?
) {
    val c = QoreTheme.colors
    val activeSlice = remember(slices, activeTier) {
        slices.firstOrNull { it.tier == activeTier }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(216.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outerStrokeW = 5.5.dp.toPx()
            val innerBandW = 15.dp.toPx()
            val outerInset = outerStrokeW / 2f + 8.dp.toPx()
            val innerInset = outerInset + outerStrokeW / 2f + innerBandW / 2f + 3.dp.toPx()

            val outerSize = Size(size.width - outerInset * 2f, size.height - outerInset * 2f)
            val outerTopLeft = Offset(outerInset, outerInset)
            val innerSize = Size(size.width - innerInset * 2f, size.height - innerInset * 2f)
            val innerTopLeft = Offset(innerInset, innerInset)

            if (totalSamples == 0) {
                drawArc(
                    color = c.inkMuted.copy(alpha = 0.16f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(width = outerStrokeW, cap = StrokeCap.Round)
                )
                drawArc(
                    color = c.inkMuted.copy(alpha = 0.08f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = innerBandW, cap = StrokeCap.Round)
                )
                return@Canvas
            }

            val nonZero = slices.filter { it.share > 0f }
            val gapDeg = if (nonZero.size > 1) 11f else 0f
            var cursor = -90f

            nonZero.forEach { slice ->
                val rawSweep = slice.share * 360f
                val sweep = (rawSweep - gapDeg).coerceAtLeast(3f)
                val start = cursor + gapDeg / 2f
                val clr = vitalTierColor(slice.tier)
                val isSelected = slice.tier == activeTier

                // Soft thick translucent inner capsule band
                drawArc(
                    color = clr.copy(alpha = when {
                        isSelected -> if (c.isDark) 0.28f else 0.22f
                        else -> if (c.isDark) 0.16f else 0.13f
                    }),
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = innerBandW, cap = StrokeCap.Round)
                )

                // Whisper hairline edge around the inner capsule band for glassy definition
                drawArc(
                    color = clr.copy(alpha = if (c.isDark) 0.30f else 0.22f),
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = innerBandW + 1.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = if (c.isDark) Color(0xFF1A2836).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.55f),
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = (innerBandW - 1.5.dp.toPx()).coerceAtLeast(2f), cap = StrokeCap.Round)
                )
                drawArc(
                    color = clr.copy(alpha = if (isSelected) 0.26f else 0.15f),
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = innerTopLeft,
                    size = innerSize,
                    style = Stroke(width = (innerBandW - 1.5.dp.toPx()).coerceAtLeast(2f), cap = StrokeCap.Round)
                )

                // Crisp thin rounded outer arc rim
                drawArc(
                    color = clr,
                    startAngle = start,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = outerTopLeft,
                    size = outerSize,
                    style = Stroke(
                        width = if (isSelected) outerStrokeW + 1.2.dp.toPx() else outerStrokeW,
                        cap = StrokeCap.Round
                    )
                )

                cursor += rawSweep
            }
        }

        // Clean center summary matching Reference Diagram 2
        if (totalSamples == 0 || activeSlice == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.inkMuted
                )
                Text(
                    text = "readings",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted
                )
            }
        } else {
            val dotColor = vitalTierColor(activeSlice.tier)
            val pct = (activeSlice.share * 100f).roundToInt()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = activeSlice.tier.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.inkMuted
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = "${activeSlice.count} [$pct%]",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = c.ink
                    )
                }
            }
        }
    }
}

/**
 * Reference Diagram 3: Smooth organic closed polar radar spline blob inside concentric
 * circular rings with orthogonal crosshair axes and rim indicator dots for the 4 tiers.
 */
@Composable
private fun OrganicRadarBlobChart(
    accent: Color,
    totalSamples: Int,
    slices: List<VitalTierSlice>
) {
    val c = QoreTheme.colors
    // Fixed compass ordering: Top = Excellent, Right = Good, Bottom = Medium, Left = Low
    val shareOf: (VitalTier) -> Float = { tier ->
        slices.firstOrNull { it.tier == tier }?.share ?: 0f
    }
    val excellent = shareOf(VitalTier.EXCELLENT)
    val good = shareOf(VitalTier.GOOD)
    val medium = shareOf(VitalTier.MEDIUM)
    val low = shareOf(VitalTier.LOW)
    val maxShare = maxOf(excellent, good, medium, low, 0.01f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(236.dp)
    ) {
        Canvas(modifier = Modifier.size(192.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = (minOf(size.width, size.height) / 2f) - 10.dp.toPx()

            // Soft frosted circular background disc
            drawCircle(
                color = if (c.isDark) Color.White.copy(alpha = 0.04f) else accent.copy(alpha = 0.04f),
                radius = maxR,
                center = Offset(cx, cy)
            )

            // Concentric thin circular grid rings (25%, 50%, 75%, 100%)
            val ringColor = c.inkMuted.copy(alpha = if (c.isDark) 0.22f else 0.16f)
            listOf(0.25f, 0.50f, 0.75f, 1f).forEach { frac ->
                drawCircle(
                    color = ringColor,
                    radius = maxR * frac,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Orthogonal crosshair axes
            drawLine(ringColor, Offset(cx, cy - maxR), Offset(cx, cy + maxR), strokeWidth = 1.dp.toPx())
            drawLine(ringColor, Offset(cx - maxR, cy), Offset(cx + maxR, cy), strokeWidth = 1.dp.toPx())

            // Crisp rim indicator dots at the 4 compass endpoints
            val rimPts = listOf(
                Offset(cx, cy - maxR) to vitalTierColor(VitalTier.EXCELLENT),
                Offset(cx + maxR, cy) to vitalTierColor(VitalTier.GOOD),
                Offset(cx, cy + maxR) to vitalTierColor(VitalTier.MEDIUM),
                Offset(cx - maxR, cy) to vitalTierColor(VitalTier.LOW)
            )
            rimPts.forEach { (pt, clr) ->
                drawCircle(color = if (c.isDark) c.card else Color.White, radius = 5.5.dp.toPx(), center = pt)
                drawCircle(color = clr, radius = 3.8.dp.toPx(), center = pt)
            }

            if (totalSamples == 0) return@Canvas

            // Normalized organic radii mapped cleanly onto the 4 compass axes
            fun radiusFor(share: Float): Float {
                val scaled = (share / maxShare).coerceIn(0f, 1f)
                return maxR * (0.18f + scaled * 0.72f)
            }

            val top = Offset(cx, cy - radiusFor(excellent))
            val right = Offset(cx + radiusFor(good), cy)
            val bottom = Offset(cx, cy + radiusFor(medium))
            val left = Offset(cx - radiusFor(low), cy)

            val pts = listOf(top, right, bottom, left)
            val blobPath = buildClosedOrganicPath(pts)

            // Silky translucent gradient fill inside the organic blob
            drawPath(
                path = blobPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = if (c.isDark) 0.24f else 0.16f),
                        accent.copy(alpha = if (c.isDark) 0.44f else 0.34f)
                    ),
                    startY = cy - maxR,
                    endY = cy + maxR
                )
            )

            // Crisp smooth outer contour stroke
            drawPath(
                path = blobPath,
                color = accent.copy(alpha = if (c.isDark) 0.92f else 0.85f),
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Compass tier labels cleanly outside the circular frame
        Text(
            text = "Excellent",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = vitalTierColor(VitalTier.EXCELLENT),
            modifier = Modifier.align(Alignment.TopCenter)
        )
        Text(
            text = "Medium",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = vitalTierColor(VitalTier.MEDIUM),
            modifier = Modifier.align(Alignment.BottomCenter)
        )
        Text(
            text = "Low",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = vitalTierColor(VitalTier.LOW),
            textAlign = TextAlign.End,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp)
        )
        Text(
            text = "Good",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = vitalTierColor(VitalTier.GOOD),
            textAlign = TextAlign.Start,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp)
        )
    }
}

/**
 * Builds a silky closed organic loop through the 4 compass points using Catmull-Rom to cubic Bezier
 * conversion (smooth round lobes matching Reference Diagram 3).
 */
private fun buildClosedOrganicPath(pts: List<Offset>): Path = Path().apply {
    if (pts.size < 3) return@apply
    val n = pts.size
    val tension = 0.24f
    moveTo(pts[0].x, pts[0].y)
    for (i in 0 until n) {
        val pPrev = pts[(i - 1 + n) % n]
        val pCurr = pts[i]
        val pNext = pts[(i + 1) % n]
        val pNext2 = pts[(i + 2) % n]

        val cp1 = Offset(
            pCurr.x + (pNext.x - pPrev.x) * tension,
            pCurr.y + (pNext.y - pPrev.y) * tension
        )
        val cp2 = Offset(
            pNext.x - (pNext2.x - pCurr.x) * tension,
            pNext.y - (pNext2.y - pCurr.y) * tension
        )
        cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, pNext.x, pNext.y)
    }
    close()
}
