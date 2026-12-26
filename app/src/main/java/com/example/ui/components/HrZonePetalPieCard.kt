package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.VitalSampleEntity
import com.example.data.model.HeartRateZone
import com.example.data.model.ProfileMetrics
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentHrv
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private data class HrZonePetalSlice(
    val zone: HeartRateZone,
    val accent: Color,
    val sampleCount: Int,
    val sharePct: Int,
    val fillFraction: Float,
    val startDeg: Float,
    val sweepDeg: Float,
    val midDeg: Float
)

/**
 * Clean Frozen Glass Coxcomb / Petal Radial Pie Diagram replacing the flat line-by-line
 * Estimated HR Zones list at the bottom of VitalsScreen.
 */
@Composable
fun HrZonePetalPieCard(
    userAge: Int,
    profileMetrics: ProfileMetrics,
    heartRateSamples: List<VitalSampleEntity>,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val zoneColors = remember {
        listOf(AccentSteps, AccentEmerald, AccentAmber, AccentHeart, AccentHrv)
    }

    val hasLiveHr = heartRateSamples.isNotEmpty()
    val slices = remember(profileMetrics.hrZones, heartRateSamples) {
        val zones = profileMetrics.hrZones
        if (zones.isEmpty()) return@remember emptyList()

        val counts = IntArray(zones.size)
        if (heartRateSamples.isNotEmpty()) {
            heartRateSamples.forEach { sample ->
                val bpm = sample.value.roundToInt()
                val idx = zones.indexOfFirst { bpm in it.minBpm..it.maxBpm }.let { found ->
                    when {
                        found >= 0 -> found
                        bpm < zones.first().minBpm -> 0
                        else -> zones.lastIndex
                    }
                }
                counts[idx]++
            }
        }
        val total = counts.sum().coerceAtLeast(1)
        val maxCount = counts.maxOrNull()?.coerceAtLeast(1) ?: 1
        val sectorSpan = 360f / zones.size
        val gapDeg = 2.8f
        val baseStart = -90f - sectorSpan / 2f

        zones.mapIndexed { idx, zone ->
            val count = counts[idx]
            val pct = if (heartRateSamples.isNotEmpty()) {
                ((count.toFloat() / total) * 100f).roundToInt()
            } else {
                0
            }
            val targetFill = if (heartRateSamples.isNotEmpty()) {
                if (count == 0) 0f else (0.34f + 0.66f * (count.toFloat() / maxCount)).coerceIn(0.34f, 1f)
            } else {
                // Smooth proportional intensity progression across Z1..Z5
                (0.46f + idx * 0.13f).coerceIn(0.46f, 0.98f)
            }
            val startDeg = baseStart + idx * sectorSpan + gapDeg / 2f
            val sweepDeg = (sectorSpan - gapDeg).coerceAtLeast(12f)
            val midDeg = startDeg + sweepDeg / 2f
            HrZonePetalSlice(
                zone = zone,
                accent = zoneColors.getOrElse(idx) { AccentHeart },
                sampleCount = count,
                sharePct = pct,
                fillFraction = targetFill,
                startDeg = startDeg,
                sweepDeg = sweepDeg,
                midDeg = midDeg
            )
        }
    }

    var selectedIdx by remember(slices.size) { mutableIntStateOf(-1) }
    val selectedSlice = selectedIdx.takeIf { it in slices.indices }?.let { slices[it] }

    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "hr_zone_petal_reveal"
    )

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        borderWidth = 1.dp,
        elevation = 7.dp,
        accentTint = selectedSlice?.accent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("vitals_hr_zones_petal_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Estimated HR Zones",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.ink
                    )
                    Text(
                        text = if (hasLiveHr) {
                            "Tanaka max ${profileMetrics.estimatedMaxHrBpm} bpm · ${heartRateSamples.size} HR reading(s)"
                        } else {
                            "Tanaka formula for age $userAge · est. max ${profileMetrics.estimatedMaxHrBpm} bpm"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkMuted
                    )
                }
                if (selectedSlice != null) {
                    Surface(
                        color = selectedSlice.accent.copy(alpha = if (c.isDark) 0.22f else 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, selectedSlice.accent.copy(alpha = 0.40f))
                    ) {
                        val badgeText = if (hasLiveHr) {
                            "Z${selectedSlice.zone.zone} · ${selectedSlice.zone.minBpm}–${selectedSlice.zone.maxBpm} bpm · ${selectedSlice.sampleCount} pts"
                        } else {
                            "Z${selectedSlice.zone.zone} · ${selectedSlice.zone.minBpm}–${selectedSlice.zone.maxBpm} bpm"
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = selectedSlice.accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Clean Petal Radial Diagram (exact replacement for line-by-line rows)
            val wheelSize = 292.dp
            val density = LocalDensity.current
            val wheelPx = with(density) { wheelSize.toPx() }
            val outerR = wheelPx / 2f - with(density) { 6.dp.toPx() }
            val innerHubR = outerR * 0.15f

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(wheelSize)
                        .pointerInput(slices) {
                            detectTapGestures { offset ->
                                if (slices.isEmpty()) return@detectTapGestures
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = offset.x - cx
                                val dy = offset.y - cy
                                val dist = hypot(dx, dy)
                                if (dist < innerHubR * 0.85f || dist > outerR + 12f) {
                                    selectedIdx = -1
                                    return@detectTapGestures
                                }
                                val rawDeg = (atan2(dy, dx) * 180.0 / PI).toFloat()
                                val tapped = slices.indexOfFirst { s ->
                                    isAngleInsideSector(rawDeg, s.startDeg, s.sweepDeg)
                                }
                                if (tapped >= 0) {
                                    haptics.tick()
                                    selectedIdx = if (selectedIdx == tapped) -1 else tapped
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val maxRadius = (minOf(size.width, size.height) / 2f) - 6.dp.toPx()
                        val hubR = maxRadius * 0.15f
                        val outerCornerR = 13.dp.toPx()
                        val innerCornerR = 7.dp.toPx()

                        val backdropFill = if (c.isDark) {
                            Color.White.copy(alpha = 0.15f)
                        } else {
                            Color(0xFF64748B).copy(alpha = 0.18f)
                        }

                        slices.forEachIndexed { idx, slice ->
                            val isSelected = selectedIdx == idx
                            val outerPath = buildRoundedPetalPath(
                                cx = cx,
                                cy = cy,
                                rInner = hubR,
                                rOuter = maxRadius,
                                startDeg = slice.startDeg,
                                sweepDeg = slice.sweepDeg,
                                innerCornerR = innerCornerR,
                                outerCornerR = outerCornerR
                            )

                            // Full-radius frosted neutral backdrop petal
                            drawPath(
                                path = outerPath,
                                color = if (isSelected) {
                                    slice.accent.copy(alpha = if (c.isDark) 0.22f else 0.16f)
                                } else {
                                    backdropFill
                                }
                            )

                            // Smooth luminous frosted pearl petal scaled radially
                            val effectiveFill = (slice.fillFraction * animProgress).coerceIn(0f, 1f)
                            if (effectiveFill > 0.02f) {
                                val filledOuterR = hubR + (maxRadius - hubR) * effectiveFill
                                val filledCornerOut = (outerCornerR * effectiveFill).coerceAtLeast(6.dp.toPx())
                                val innerPetalPath = buildRoundedPetalPath(
                                    cx = cx,
                                    cy = cy,
                                    rInner = hubR,
                                    rOuter = filledOuterR,
                                    startDeg = slice.startDeg,
                                    sweepDeg = slice.sweepDeg,
                                    innerCornerR = innerCornerR,
                                    outerCornerR = filledCornerOut
                                )

                                // Smooth warm-pearl to soft-lavender-ice frosted gradient matching the reference
                                val topPearl = if (c.isDark) {
                                    lerp(Color(0xFFEDE8E8), slice.accent, 0.08f).copy(alpha = if (isSelected) 0.98f else 0.92f)
                                } else {
                                    lerp(Color.White, slice.accent, 0.12f).copy(alpha = if (isSelected) 0.98f else 0.92f)
                                }
                                val botLavender = if (c.isDark) {
                                    lerp(Color(0xFFD7D1EA), slice.accent, 0.16f).copy(alpha = if (isSelected) 0.96f else 0.88f)
                                } else {
                                    lerp(Color(0xFFE3E8F6), slice.accent, 0.24f).copy(alpha = if (isSelected) 0.96f else 0.86f)
                                }

                                drawPath(
                                    path = innerPetalPath,
                                    brush = Brush.linearGradient(
                                        colors = listOf(topPearl, botLavender),
                                        start = Offset(cx - filledOuterR * 0.7f, cy - filledOuterR * 0.7f),
                                        end = Offset(cx + filledOuterR * 0.7f, cy + filledOuterR * 0.7f)
                                    )
                                )
                                if (isSelected) {
                                    drawPath(
                                        path = innerPetalPath,
                                        color = slice.accent.copy(alpha = 0.85f),
                                        style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
                                    )
                                }
                            }
                        }
                    }

                    // Upright bold value + zone label centered cleanly inside each petal
                    slices.forEachIndexed { idx, slice ->
                        val isSelected = selectedIdx == idx
                        val labelRadiusPx = innerHubR + (outerR - innerHubR) * 0.63f
                        val rad = slice.midDeg * PI / 180.0
                        val ox = (cos(rad) * labelRadiusPx).roundToInt()
                        val oy = (sin(rad) * labelRadiusPx).roundToInt()

                        val overBrightPetal = slice.fillFraction >= 0.56f
                        val valueColor = when {
                            isSelected && !overBrightPetal -> slice.accent
                            c.isDark && overBrightPetal -> Color(0xFF111827)
                            c.isDark -> Color.White.copy(alpha = 0.94f)
                            else -> Color(0xFF111827)
                        }
                        val labelColor = when {
                            c.isDark && overBrightPetal -> Color(0xFF1F2937)
                            c.isDark -> Color.White.copy(alpha = 0.80f)
                            else -> Color(0xFF334155)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.offset { IntOffset(ox, oy) }
                        ) {
                            Text(
                                text = if (hasLiveHr) "${slice.sharePct}%" else "${slice.zone.minBpm}–${slice.zone.maxBpm}",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = if (hasLiveHr) 16.sp else 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = valueColor,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                            Text(
                                text = slice.zone.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = labelColor,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun isAngleInsideSector(rawDeg: Float, startDeg: Float, sweepDeg: Float): Boolean {
    var diff = (rawDeg - startDeg) % 360f
    if (diff < 0f) diff += 360f
    return diff <= sweepDeg
}

private fun buildRoundedPetalPath(
    cx: Float,
    cy: Float,
    rInner: Float,
    rOuter: Float,
    startDeg: Float,
    sweepDeg: Float,
    innerCornerR: Float,
    outerCornerR: Float
): Path = Path().apply {
    val safeOuter = rOuter.coerceAtLeast(rInner + 6f)
    val radialSpan = safeOuter - rInner
    val effOutR = outerCornerR.coerceAtMost(radialSpan * 0.42f)
    val effInR = innerCornerR.coerceAtMost(radialSpan * 0.38f)

    val dThetaOut = ((effOutR / safeOuter) * 180.0 / PI).toFloat().coerceAtMost(sweepDeg * 0.38f)
    val dThetaIn = ((effInR / rInner) * 180.0 / PI).toFloat().coerceAtMost(sweepDeg * 0.40f)
    val endDeg = startDeg + sweepDeg

    val rSideIn = rInner + effInR
    val rSideOut = safeOuter - effOutR

    fun pt(r: Float, deg: Float): Offset {
        val rad = deg * PI / 180.0
        return Offset(cx + (r * cos(rad)).toFloat(), cy + (r * sin(rad)).toFloat())
    }

    val pStartIn = pt(rSideIn, startDeg)
    val pStartOutSide = pt(rSideOut, startDeg)
    val pStartCorner = pt(safeOuter, startDeg)
    val pStartArc = pt(safeOuter, startDeg + dThetaOut)

    val pEndCorner = pt(safeOuter, endDeg)
    val pEndOutSide = pt(rSideOut, endDeg)
    val pEndInSide = pt(rSideIn, endDeg)
    val pEndInCorner = pt(rInner, endDeg)
    val pEndInArc = pt(rInner, endDeg - dThetaIn)

    val pStartInCorner = pt(rInner, startDeg)

    moveTo(pStartIn.x, pStartIn.y)
    lineTo(pStartOutSide.x, pStartOutSide.y)
    quadraticTo(pStartCorner.x, pStartCorner.y, pStartArc.x, pStartArc.y)
    arcTo(
        rect = Rect(cx - safeOuter, cy - safeOuter, cx + safeOuter, cy + safeOuter),
        startAngleDegrees = startDeg + dThetaOut,
        sweepAngleDegrees = (sweepDeg - 2f * dThetaOut).coerceAtLeast(0.5f),
        forceMoveTo = false
    )
    quadraticTo(pEndCorner.x, pEndCorner.y, pEndOutSide.x, pEndOutSide.y)
    lineTo(pEndInSide.x, pEndInSide.y)
    quadraticTo(pEndInCorner.x, pEndInCorner.y, pEndInArc.x, pEndInArc.y)
    arcTo(
        rect = Rect(cx - rInner, cy - rInner, cx + rInner, cy + rInner),
        startAngleDegrees = endDeg - dThetaIn,
        sweepAngleDegrees = -(sweepDeg - 2f * dThetaIn).coerceAtLeast(0.5f),
        forceMoveTo = false
    )
    quadraticTo(pStartInCorner.x, pStartInCorner.y, pStartIn.x, pStartIn.y)
    close()
}
