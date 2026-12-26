package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.example.data.model.Formatters
import com.example.data.model.MetricSeriesPoint
import com.example.data.model.VitalDetailMetric
import com.example.ui.theme.QoreTheme
import kotlin.math.hypot
import kotlin.math.min

/**
 * Distinct signature line-graph visual styles used across Vitals sparklines and detail graphs.
 * All glows and floating drop-shadow ribbons use pure Skia multi-pass strokes (zero RenderEffect
 * blur or software-stalling BlurMaskFilter).
 */
enum class VitalChartStyle {
    /** Vivid layered heartbeat wave with luminous aura and crisp hollow ring endpoint. */
    PULSE_GLOW,

    /** Smooth flowing wave spline with soft outer glow, gradient wash, and hollow end ring. */
    GLOW_WAVE,

    /** Rounded-corner terrace slope with vertical column guides, translucent area sparkles, and hollow active node. */
    TERRACE_SPARKLE,

    /** Sculpted floating spline with offset drop-shadow ribbon, thin drop stems, and white-halo data nodes. */
    FLOATING_NODES;

    companion object {
        fun forMetric(metric: VitalDetailMetric): VitalChartStyle = when (metric) {
            VitalDetailMetric.HEART_RATE -> PULSE_GLOW
            VitalDetailMetric.STRESS -> PULSE_GLOW
            VitalDetailMetric.RESTING_HR -> GLOW_WAVE
            VitalDetailMetric.HRV_RMSSD -> GLOW_WAVE
            VitalDetailMetric.RESPIRATORY_RATE -> GLOW_WAVE
            VitalDetailMetric.VO2_MAX -> GLOW_WAVE
            VitalDetailMetric.SPO2 -> TERRACE_SPARKLE
            VitalDetailMetric.FLOORS_CLIMBED -> TERRACE_SPARKLE
            VitalDetailMetric.BODY_FAT -> TERRACE_SPARKLE
            VitalDetailMetric.TEMPERATURE -> FLOATING_NODES
            VitalDetailMetric.WEIGHT -> FLOATING_NODES
        }
    }
}

/**
 * Compact styled sparkline rendered inside each Vitals overview card.
 */
@Composable
fun StyledVitalSparkline(
    values: List<Double>,
    lineColor: Color,
    style: VitalChartStyle,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    if (values.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(c.ghostTrack.copy(alpha = 0.55f)),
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

    val sampled = remember(values) { downsampleValues(values, maxCount = 26) }
    val nodeSurface = if (c.isDark) c.card else Color.White

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp)
    ) {
        val minV = sampled.minOrNull() ?: 0.0
        val maxV = sampled.maxOrNull() ?: 1.0
        val span = (maxV - minV).takeIf { it > 0.0001 } ?: 1.0
        val padH = 8.dp.toPx()
        val padTop = 9.dp.toPx()
        val padBottom = 10.dp.toPx()
        val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
        val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)
        val bottomY = padTop + usableH

        val coords = sampled.mapIndexed { i, v ->
            val x = padH + (i.toFloat() / (sampled.size - 1)) * usableW
            val norm = ((v - minV) / span).toFloat().coerceIn(0.06f, 0.94f)
            val y = padTop + (1f - norm) * usableH
            Offset(x, y)
        }

        drawStyledSeries(
            coords = coords,
            highlightIndex = coords.lastIndex,
            bottomY = bottomY,
            topY = padTop,
            accent = lineColor,
            style = style,
            isDark = c.isDark,
            nodeSurface = nodeSurface,
            compact = true
        )
    }
}

/**
 * Full-size interactive styled chart canvas rendered inside VitalDetailScreen.
 */
@Composable
fun StyledVitalChartCanvas(
    points: List<MetricSeriesPoint>,
    accent: Color,
    style: VitalChartStyle,
    selectedIndex: Int,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val nonNull = remember(points) { points.mapNotNull { it.value } }
    if (nonNull.isEmpty()) return

    val minVal = remember(nonNull) { nonNull.minOrNull() ?: 0.0 }
    val maxVal = remember(nonNull) { nonNull.maxOrNull() ?: 1.0 }
    val span = (maxVal - minVal).coerceAtLeast(1.0)
    val paddedMin = minVal - span * 0.16
    val paddedMax = maxVal + span * 0.16
    val paddedSpan = (paddedMax - paddedMin).coerceAtLeast(0.5)
    val nodeSurface = if (c.isDark) c.card else Color.White

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padH = 10.dp.toPx()
        val topPad = 16.dp.toPx()
        val botPad = 18.dp.toPx()
        val usableW = (w - padH * 2f).coerceAtLeast(1f)
        val usableH = (h - topPad - botPad).coerceAtLeast(1f)
        val bottomY = topPad + usableH

        val mapped = points.mapIndexedNotNull { idx, pt ->
            val v = pt.value ?: return@mapIndexedNotNull null
            val x = if (points.size <= 1) {
                padH + usableW / 2f
            } else {
                padH + (idx.toFloat() / (points.size - 1)) * usableW
            }
            val norm = ((v - paddedMin) / paddedSpan).toFloat().coerceIn(0f, 1f)
            val y = topPad + usableH * (1f - norm)
            idx to Offset(x, y)
        }

        if (mapped.isEmpty()) return@Canvas

        // Very subtle horizontal guide hairlines only for PULSE_GLOW so other styles stay ultra-clean
        if (style == VitalChartStyle.PULSE_GLOW) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
            val gridColor = c.inkMuted.copy(alpha = if (c.isDark) 0.18f else 0.14f)
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = topPad + usableH * frac
                drawLine(
                    color = gridColor,
                    start = Offset(padH, y),
                    end = Offset(padH + usableW, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (frac == 1f) null else dash
                )
            }
        } else {
            // Ultra-faint baseline rule so the bottom of the gradient/stems feels grounded
            drawLine(
                color = c.inkMuted.copy(alpha = if (c.isDark) 0.14f else 0.10f),
                start = Offset(padH, bottomY),
                end = Offset(padH + usableW, bottomY),
                strokeWidth = 0.8.dp.toPx()
            )
        }

        val coords = mapped.map { it.second }
        val highlightPos = if (selectedIndex >= 0) {
            mapped.indexOfFirst { it.first == selectedIndex }.takeIf { it >= 0 } ?: coords.lastIndex
        } else {
            coords.lastIndex
        }

        // Subtle vertical selection hairline when user taps a point
        if (selectedIndex >= 0 && highlightPos in coords.indices) {
            val selPt = coords[highlightPos]
            drawLine(
                color = accent.copy(alpha = if (c.isDark) 0.40f else 0.30f),
                start = Offset(selPt.x, topPad),
                end = Offset(selPt.x, bottomY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
            )
        }

        drawStyledSeries(
            coords = coords,
            highlightIndex = highlightPos,
            bottomY = bottomY,
            topY = topPad,
            accent = accent,
            style = style,
            isDark = c.isDark,
            nodeSurface = nodeSurface,
            compact = false
        )
    }
}

private fun DrawScope.drawStyledSeries(
    coords: List<Offset>,
    highlightIndex: Int,
    bottomY: Float,
    topY: Float,
    accent: Color,
    style: VitalChartStyle,
    isDark: Boolean,
    nodeSurface: Color,
    compact: Boolean
) {
    if (coords.isEmpty()) return

    if (coords.size == 1) {
        drawGlowingHollowNode(
            center = coords.first(),
            accent = accent,
            hollowColor = nodeSurface,
            outerRadius = if (compact) 4.8.dp.toPx() else 6.5.dp.toPx(),
            strokeWidth = if (compact) 2.2.dp.toPx() else 2.8.dp.toPx(),
            isDark = isDark
        )
        return
    }

    when (style) {
        VitalChartStyle.GLOW_WAVE -> drawGlowWave(
            coords = coords,
            highlightIndex = highlightIndex,
            bottomY = bottomY,
            topY = topY,
            accent = accent,
            hollowColor = nodeSurface,
            isDark = isDark,
            compact = compact
        )

        VitalChartStyle.PULSE_GLOW -> drawPulseGlow(
            coords = coords,
            highlightIndex = highlightIndex,
            bottomY = bottomY,
            topY = topY,
            accent = accent,
            hollowColor = nodeSurface,
            isDark = isDark,
            compact = compact
        )

        VitalChartStyle.TERRACE_SPARKLE -> drawTerraceSparkle(
            coords = coords,
            highlightIndex = highlightIndex,
            bottomY = bottomY,
            topY = topY,
            accent = accent,
            hollowColor = nodeSurface,
            isDark = isDark,
            compact = compact
        )

        VitalChartStyle.FLOATING_NODES -> drawFloatingNodes(
            coords = coords,
            highlightIndex = highlightIndex,
            bottomY = bottomY,
            accent = accent,
            haloColor = nodeSurface,
            isDark = isDark,
            compact = compact
        )
    }
}

/**
 * Reference Style 1: Luminous smooth wave spline with soft multi-pass outer glow,
 * clean vertical area fade, and crisp hollow glowing endpoint ring.
 */
private fun DrawScope.drawGlowWave(
    coords: List<Offset>,
    highlightIndex: Int,
    bottomY: Float,
    topY: Float,
    accent: Color,
    hollowColor: Color,
    isDark: Boolean,
    compact: Boolean
) {
    val linePath = buildSmoothSplinePath(coords)
    val fillPath = buildClosedFillPath(linePath, coords, bottomY)

    // Smooth luminous vertical gradient fill under the wave
    drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to accent.copy(alpha = if (isDark) 0.34f else 0.28f),
                0.55f to accent.copy(alpha = if (isDark) 0.14f else 0.11f),
                1f to Color.Transparent
            ),
            startY = topY,
            endY = bottomY
        )
    )

    // Soft outer glow passes hugging the smooth wave
    val glowPasses = if (compact) {
        listOf(10.dp.toPx() to 0.08f, 6.dp.toPx() to 0.16f, 3.6.dp.toPx() to 0.28f)
    } else {
        listOf(14.dp.toPx() to 0.08f, 8.5.dp.toPx() to 0.16f, 4.8.dp.toPx() to 0.28f)
    }
    val darkBoost = if (isDark) 1.25f else 1f
    glowPasses.forEach { (w, a) ->
        drawPath(
            path = linePath,
            color = accent.copy(alpha = (a * darkBoost).coerceAtMost(0.42f)),
            style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // Crisp luminous main wave line
    drawPath(
        path = linePath,
        color = accent,
        style = Stroke(
            width = if (compact) 2.3.dp.toPx() else 2.8.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // Crisp hollow glowing circular ring on the latest or selected point
    if (highlightIndex in coords.indices) {
        drawGlowingHollowNode(
            center = coords[highlightIndex],
            accent = accent,
            hollowColor = hollowColor,
            outerRadius = if (compact) 4.4.dp.toPx() else 5.8.dp.toPx(),
            strokeWidth = if (compact) 2.1.dp.toPx() else 2.6.dp.toPx(),
            isDark = isDark
        )
    }
}

/**
 * Custom Heartbeat / Stress style: vivid glowing smooth pulse curve with subtle translucent
 * vertical beat guides, rich dual-tone area gradient, and double-halo glowing hollow end ring.
 */
private fun DrawScope.drawPulseGlow(
    coords: List<Offset>,
    highlightIndex: Int,
    bottomY: Float,
    topY: Float,
    accent: Color,
    hollowColor: Color,
    isDark: Boolean,
    compact: Boolean
) {
    val linePath = buildSmoothSplinePath(coords)
    val fillPath = buildClosedFillPath(linePath, coords, bottomY)

    // Subtle heartbeat intensity wash
    drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to accent.copy(alpha = if (isDark) 0.36f else 0.28f),
                0.48f to accent.copy(alpha = if (isDark) 0.14f else 0.10f),
                1f to Color.Transparent
            ),
            startY = topY,
            endY = bottomY
        )
    )

    // Subtle vertical pulse ticks along major peaks inside the shaded area
    if (!compact && coords.size >= 4) {
        clipPath(fillPath) {
            val tickStep = (coords.size / 8).coerceAtLeast(1)
            for (i in coords.indices step tickStep) {
                val p = coords[i]
                drawLine(
                    color = accent.copy(alpha = if (isDark) 0.16f else 0.12f),
                    start = Offset(p.x, p.y),
                    end = Offset(p.x, bottomY),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }

    // Layered outer pulse halo
    val darkBoost = if (isDark) 1.25f else 1f
    val halos = if (compact) {
        listOf(9.dp.toPx() to 0.08f, 5.2.dp.toPx() to 0.18f)
    } else {
        listOf(15.dp.toPx() to 0.08f, 9.dp.toPx() to 0.16f, 5.dp.toPx() to 0.28f)
    }
    halos.forEach { (w, a) ->
        drawPath(
            path = linePath,
            color = accent.copy(alpha = (a * darkBoost).coerceAtMost(0.45f)),
            style = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // Vivid core heartbeat stroke
    drawPath(
        path = linePath,
        color = accent,
        style = Stroke(
            width = if (compact) 2.3.dp.toPx() else 2.8.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // Subtle small marker dots on peaks/valleys in full-size chart
    if (!compact) {
        val minPt = coords.minByOrNull { it.y } // highest value
        val maxPt = coords.maxByOrNull { it.y } // lowest value
        listOfNotNull(minPt, maxPt).distinct().forEach { extreme ->
            if (extreme != coords.getOrNull(highlightIndex)) {
                drawCircle(
                    color = hollowColor,
                    radius = 4.2.dp.toPx(),
                    center = extreme
                )
                drawCircle(
                    color = accent,
                    radius = 2.6.dp.toPx(),
                    center = extreme
                )
            }
        }
    }

    // Luminous pulse ring on latest / active point
    if (highlightIndex in coords.indices) {
        val pt = coords[highlightIndex]
        drawCircle(
            color = accent.copy(alpha = if (isDark) 0.16f else 0.12f),
            radius = if (compact) 9.5.dp.toPx() else 13.dp.toPx(),
            center = pt
        )
        drawGlowingHollowNode(
            center = pt,
            accent = accent,
            hollowColor = hollowColor,
            outerRadius = if (compact) 4.4.dp.toPx() else 6.0.dp.toPx(),
            strokeWidth = if (compact) 2.2.dp.toPx() else 2.8.dp.toPx(),
            isDark = isDark
        )
    }
}

/**
 * Reference Style 2: Rounded-corner terrace contour with deep saturated top stroke,
 * smooth gradient wash, vertical interval divider lines, deterministic tiny white sparkles
 * floating inside the shaded area, and a bold hollow ring node.
 */
private fun DrawScope.drawTerraceSparkle(
    coords: List<Offset>,
    highlightIndex: Int,
    bottomY: Float,
    topY: Float,
    accent: Color,
    hollowColor: Color,
    isDark: Boolean,
    compact: Boolean
) {
    val cornerRadius = if (compact) 7.dp.toPx() else 12.dp.toPx()
    val linePath = buildRoundedPolylinePath(coords, cornerRadius)
    val fillPath = buildClosedFillPath(linePath, coords, bottomY)

    // Deep vertical area fill fading cleanly to transparent
    drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0f to accent.copy(alpha = if (isDark) 0.48f else 0.50f),
                0.52f to accent.copy(alpha = if (isDark) 0.24f else 0.26f),
                0.86f to accent.copy(alpha = if (isDark) 0.08f else 0.06f),
                1f to Color.Transparent
            ),
            startY = topY,
            endY = bottomY
        )
    )

    // Clipped vertical column dividers + deterministic floating white sparkle dots inside the area
    clipPath(fillPath) {
        val dividerStep = when {
            compact && coords.size > 10 -> (coords.size / 4).coerceAtLeast(1)
            compact -> 2
            coords.size <= 9 -> 1
            coords.size <= 16 -> 2
            else -> (coords.size / 7).coerceAtLeast(2)
        }
        val dividerColor = if (isDark) {
            Color.Black.copy(alpha = 0.24f)
        } else {
            accent.copy(alpha = 0.22f)
        }
        for (i in 1 until coords.lastIndex step dividerStep) {
            val pt = coords[i]
            drawLine(
                color = dividerColor,
                start = Offset(pt.x, topY),
                end = Offset(pt.x, bottomY),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Tiny deterministic white translucent sparkle dots scattered inside the shaded region
        val minX = coords.first().x
        val maxX = coords.last().x
        val widthSpan = (maxX - minX).coerceAtLeast(1f)
        val heightSpan = (bottomY - topY).coerceAtLeast(1f)
        val speckleCount = if (compact) 14 else 28
        for (s in 0 until speckleCount) {
            val hx = ((s * 1973 + 7919) % 1000) / 1000f
            val hy = ((s * 3571 + 2909) % 1000) / 1000f
            val hr = ((s * 613 + 101) % 100) / 100f
            val sx = minX + hx * widthSpan
            // Bias sparkles gently toward the upper/middle rich area band
            val sy = topY + (0.14f + hy * 0.72f) * heightSpan
            val radius = (if (compact) 0.9f else 1.2f).dp.toPx() + hr * (if (compact) 0.9f else 1.2f).dp.toPx()
            val alpha = 0.34f + hr * 0.44f
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = radius,
                center = Offset(sx, sy)
            )
        }
    }

    // Crisp bold rounded-corner top stroke
    drawPath(
        path = linePath,
        color = accent,
        style = Stroke(
            width = if (compact) 2.4.dp.toPx() else 3.0.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // Bold hollow ring node with soft halo at active/latest point
    if (highlightIndex in coords.indices) {
        drawGlowingHollowNode(
            center = coords[highlightIndex],
            accent = accent,
            hollowColor = hollowColor,
            outerRadius = if (compact) 4.6.dp.toPx() else 6.4.dp.toPx(),
            strokeWidth = if (compact) 2.4.dp.toPx() else 3.2.dp.toPx(),
            isDark = isDark
        )
    }
}

/**
 * Reference Style 3: Sculpted smooth floating spline with soft downward offset drop-shadow
 * ribbon, ultra-thin vertical drop stems to the baseline, and crisp white-halo nodes.
 */
private fun DrawScope.drawFloatingNodes(
    coords: List<Offset>,
    highlightIndex: Int,
    bottomY: Float,
    accent: Color,
    haloColor: Color,
    isDark: Boolean,
    compact: Boolean
) {
    val linePath = buildSmoothSplinePath(coords)

    // Subtle vertical drop-stem guide lines under data points
    val nodeStride = when {
        compact && coords.size > 10 -> (coords.size / 6).coerceAtLeast(1)
        compact -> 1
        coords.size > 16 -> (coords.size / 12).coerceAtLeast(1)
        else -> 1
    }
    coords.forEachIndexed { idx, pt ->
        val showNode = idx == 0 || idx == coords.lastIndex || idx == highlightIndex || idx % nodeStride == 0
        if (showNode) {
            drawLine(
                color = accent.copy(
                    alpha = when {
                        idx == highlightIndex && !compact -> if (isDark) 0.36f else 0.28f
                        else -> if (isDark) 0.16f else 0.14f
                    }
                ),
                start = Offset(pt.x, pt.y + 4.dp.toPx()),
                end = Offset(pt.x, bottomY),
                strokeWidth = 0.9.dp.toPx()
            )
        }
    }

    // Soft floating drop-shadow ribbon offset downward beneath the spline
    val shadowBase = if (isDark) Color.Black else Color(0xFF1E293B)
    val shadowLayers = if (compact) {
        listOf(
            Triple(5.dp.toPx(), 7.dp.toPx(), if (isDark) 0.26f else 0.07f),
            Triple(3.dp.toPx(), 4.dp.toPx(), if (isDark) 0.18f else 0.05f)
        )
    } else {
        listOf(
            Triple(8.dp.toPx(), 11.dp.toPx(), if (isDark) 0.24f else 0.055f),
            Triple(6.dp.toPx(), 7.dp.toPx(), if (isDark) 0.28f else 0.075f),
            Triple(4.dp.toPx(), 3.8.dp.toPx(), if (isDark) 0.22f else 0.06f)
        )
    }
    shadowLayers.forEach { (offsetY, strokeW, alpha) ->
        translate(left = 0f, top = offsetY) {
            drawPath(
                path = linePath,
                color = shadowBase.copy(alpha = alpha),
                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }

    // Clean primary spline stroke
    drawPath(
        path = linePath,
        color = accent,
        style = Stroke(
            width = if (compact) 2.2.dp.toPx() else 2.7.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // Crisp solid colored dots ringed with clean surface/white halos breaking the line
    val haloRadius = if (compact) 4.4.dp.toPx() else 6.0.dp.toPx()
    val dotRadius = if (compact) 2.7.dp.toPx() else 3.9.dp.toPx()
    coords.forEachIndexed { idx, pt ->
        val showNode = idx == 0 || idx == coords.lastIndex || idx == highlightIndex || idx % nodeStride == 0
        if (!showNode) return@forEachIndexed
        if (idx == highlightIndex && !compact) {
            drawCircle(
                color = accent.copy(alpha = if (isDark) 0.26f else 0.18f),
                radius = 11.dp.toPx(),
                center = pt
            )
            drawCircle(color = haloColor, radius = 7.4.dp.toPx(), center = pt)
            drawCircle(color = accent, radius = 5.0.dp.toPx(), center = pt)
        } else {
            drawCircle(color = haloColor, radius = haloRadius, center = pt)
            drawCircle(color = accent, radius = dotRadius, center = pt)
        }
    }
}

private fun DrawScope.drawGlowingHollowNode(
    center: Offset,
    accent: Color,
    hollowColor: Color,
    outerRadius: Float,
    strokeWidth: Float,
    isDark: Boolean
) {
    drawCircle(
        color = accent.copy(alpha = if (isDark) 0.24f else 0.18f),
        radius = outerRadius + 5.5.dp.toPx(),
        center = center
    )
    drawCircle(
        color = accent.copy(alpha = if (isDark) 0.36f else 0.26f),
        radius = outerRadius + 2.6.dp.toPx(),
        center = center
    )
    drawCircle(
        color = hollowColor,
        radius = outerRadius,
        center = center
    )
    drawCircle(
        color = accent,
        radius = outerRadius,
        center = center,
        style = Stroke(width = strokeWidth)
    )
}

/**
 * Monotonic horizontal-midpoint cubic Bezier spline (silky smooth without peak/valley overshoot).
 */
private fun buildSmoothSplinePath(coords: List<Offset>): Path = Path().apply {
    moveTo(coords.first().x, coords.first().y)
    for (i in 0 until coords.lastIndex) {
        val p0 = coords[i]
        val p1 = coords[i + 1]
        val midX = (p0.x + p1.x) / 2f
        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
    }
}

/**
 * Straight-segment polyline with smoothly rounded quadratic Bezier corners at every elbow.
 */
private fun buildRoundedPolylinePath(coords: List<Offset>, cornerRadiusPx: Float): Path = Path().apply {
    moveTo(coords.first().x, coords.first().y)
    if (coords.size == 2) {
        lineTo(coords[1].x, coords[1].y)
        return@apply
    }
    for (i in 1 until coords.lastIndex) {
        val prev = coords[i - 1]
        val curr = coords[i]
        val next = coords[i + 1]
        val vPrevX = prev.x - curr.x
        val vPrevY = prev.y - curr.y
        val vNextX = next.x - curr.x
        val vNextY = next.y - curr.y
        val lenPrev = hypot(vPrevX, vPrevY)
        val lenNext = hypot(vNextX, vNextY)
        if (lenPrev < 0.5f || lenNext < 0.5f) {
            lineTo(curr.x, curr.y)
            continue
        }
        val r = min(cornerRadiusPx, min(lenPrev * 0.42f, lenNext * 0.42f))
        val startX = curr.x + (vPrevX / lenPrev) * r
        val startY = curr.y + (vPrevY / lenPrev) * r
        val endX = curr.x + (vNextX / lenNext) * r
        val endY = curr.y + (vNextY / lenNext) * r
        lineTo(startX, startY)
        quadraticTo(curr.x, curr.y, endX, endY)
    }
    lineTo(coords.last().x, coords.last().y)
}

private fun buildClosedFillPath(linePath: Path, coords: List<Offset>, bottomY: Float): Path = Path().apply {
    addPath(linePath)
    lineTo(coords.last().x, bottomY)
    lineTo(coords.first().x, bottomY)
    close()
}

private fun downsampleValues(values: List<Double>, maxCount: Int): List<Double> {
    if (values.size <= maxCount) return values
    val result = ArrayList<Double>(maxCount)
    val lastIdx = values.lastIndex.toDouble()
    for (i in 0 until maxCount) {
        val pos = (i.toDouble() / (maxCount - 1)) * lastIdx
        result += values[pos.toInt().coerceIn(0, values.lastIndex)]
    }
    return result
}
