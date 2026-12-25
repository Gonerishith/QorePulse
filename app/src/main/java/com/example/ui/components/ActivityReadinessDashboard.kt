package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.data.model.ReadinessDashboardState
import com.example.data.model.ReadinessSeverity
import com.example.data.model.UnitSystem
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.QoreTheme
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val BentoSleepBlue = Color(0xFF2563EB)
private val BentoBasicsViolet = Color(0xFF475569)
private val BentoStressPurple = Color(0xFF0D9488)
private val BentoLoadOrange = Color(0xFFD97706)
private val BentoHrvRose = Color(0xFF0891B2)
private val BentoHrPink = Color(0xFFD93848)
private val BentoVitalsSky = Color(0xFF0284C7)
private val BentoEnergyAmber = Color(0xFFE59528)
private val GaugePoorRed = Color(0xFFDC4535)
private val GaugeModAmber = Color(0xFFE59528)
private val GaugeGoodLime = Color(0xFF10B981)

@Composable
fun ActivityReadinessDashboard(
    state: ReadinessDashboardState,
    unitSystem: UnitSystem,
    onClickSleep: () -> Unit,
    onClickBasics: () -> Unit,
    onClickStress: () -> Unit,
    onClickTrainingLoad: () -> Unit,
    onClickHrv: () -> Unit,
    onClickHeartRate: () -> Unit,
    onClickVitals: () -> Unit,
    onClickActiveEnergy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // ── Segmented Readiness Gauge Card ────────────────────────────────────
        ReadinessGaugeHeroCard(
            state = state,
            onClickSleep = onClickSleep,
            onClickBasics = onClickBasics,
            onClickStress = onClickStress,
            onClickTrainingLoad = onClickTrainingLoad,
            onClickHrv = onClickHrv,
            onClickHeartRate = onClickHeartRate,
            onClickVitals = onClickVitals
        )

        // ── 2x4 Reference Bento Metric Grid ──────────────────────────────────
        // Row 1: Sleep + Basics
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val sleepPrimary = state.sleepPoints?.let { "$it" } ?: Formatters.UNAVAILABLE
            val sleepSecondary = Formatters.formatDurationMinutes(state.latestSleepMinutes)
            BentoMetricCard(
                title = "Sleep",
                primaryValue = sleepPrimary,
                primaryUnit = if (state.sleepPoints != null) "pts" else null,
                secondaryValue = if (state.latestSleepMinutes != null) sleepSecondary else null,
                secondaryUnit = null,
                icon = Icons.Rounded.Bedtime,
                accentColor = BentoSleepBlue,
                sparklineValues = state.sleepTrend,
                testTag = "bento_card_sleep",
                onClick = onClickSleep,
                modifier = Modifier.weight(1f)
            )

            val weightVal = if (unitSystem == UnitSystem.IMPERIAL) {
                String.format(Locale.getDefault(), "%.1f", state.weightKg * 2.20462)
            } else {
                String.format(Locale.getDefault(), "%.1f", state.weightKg)
            }
            val weightUnit = if (unitSystem == UnitSystem.IMPERIAL) "lbs" else "kg"
            BentoMetricCard(
                title = "Basics",
                primaryValue = String.format(Locale.getDefault(), "%.1f", state.bmi),
                primaryUnit = "BMI",
                secondaryValue = weightVal,
                secondaryUnit = weightUnit,
                icon = Icons.Rounded.AccessibilityNew,
                accentColor = BentoBasicsViolet,
                sparklineValues = state.basicsTrend,
                testTag = "bento_card_basics",
                onClick = onClickBasics,
                modifier = Modifier.weight(1f)
            )
        }

        // Row 2: Stress + Training Load
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BentoMetricCard(
                title = "Stress",
                primaryValue = state.stressLabel ?: Formatters.UNAVAILABLE,
                primaryUnit = state.stressScore?.let { "($it)" },
                secondaryValue = null,
                secondaryUnit = null,
                icon = Icons.Rounded.Psychology,
                accentColor = BentoStressPurple,
                sparklineValues = state.stressSeries.mapNotNull { it.value },
                testTag = "bento_card_stress",
                onClick = onClickStress,
                modifier = Modifier.weight(1f)
            )

            BentoMetricCard(
                title = "Training\nLoad",
                primaryValue = state.trainingLoadRatio?.let {
                    String.format(Locale.getDefault(), "%.2f", it)
                } ?: Formatters.UNAVAILABLE,
                primaryUnit = state.trainingLoadLabel,
                secondaryValue = null,
                secondaryUnit = null,
                icon = Icons.Rounded.FitnessCenter,
                accentColor = BentoLoadOrange,
                sparklineValues = state.trainingLoadSeries.mapNotNull { it.value },
                testTag = "bento_card_training_load",
                onClick = onClickTrainingLoad,
                modifier = Modifier.weight(1f)
            )
        }

        // Row 3: HRV + Heart Rate
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BentoMetricCard(
                title = "HRV",
                primaryValue = Formatters.formatDecimal(state.latestHrvMs, 1),
                primaryUnit = if (state.latestHrvMs != null) "ms" else null,
                secondaryValue = null,
                secondaryUnit = null,
                icon = Icons.Rounded.MonitorHeart,
                accentColor = BentoHrvRose,
                sparklineValues = state.hrvTrend,
                testTag = "bento_card_hrv",
                onClick = onClickHrv,
                modifier = Modifier.weight(1f)
            )

            BentoMetricCard(
                title = "Heart Rate",
                primaryValue = Formatters.formatInt(state.latestHrBpm),
                primaryUnit = if (state.latestHrBpm != null) "bpm" else null,
                secondaryValue = null,
                secondaryUnit = null,
                icon = Icons.Rounded.Favorite,
                accentColor = BentoHrPink,
                sparklineValues = state.hrTrend,
                testTag = "bento_card_heart_rate",
                onClick = onClickHeartRate,
                modifier = Modifier.weight(1f)
            )
        }

        // Row 4: Vitals + Active Energy
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val vitalsText = when (state.vitalsOutOfRangeCount) {
                null -> Formatters.UNAVAILABLE
                0 -> "Normal"
                else -> "${state.vitalsOutOfRangeCount} Out"
            }
            BentoMetricCard(
                title = "Vitals",
                primaryValue = vitalsText,
                primaryUnit = if (state.vitalsOutOfRangeCount == 0) "all ok" else null,
                secondaryValue = null,
                secondaryUnit = null,
                icon = Icons.Rounded.HealthAndSafety,
                accentColor = BentoVitalsSky,
                sparklineValues = emptyList(),
                isVitalsMatrixStyle = true,
                vitalsAlertCount = state.vitalsOutOfRangeCount ?: 0,
                testTag = "bento_card_vitals",
                onClick = onClickVitals,
                modifier = Modifier.weight(1f)
            )

            BentoMetricCard(
                title = "Active\nEnergy",
                primaryValue = Formatters.formatInt(state.latestActiveKcal),
                primaryUnit = if (state.latestActiveKcal != null) "kcal" else null,
                secondaryValue = null,
                secondaryUnit = null,
                icon = Icons.Rounded.LocalFireDepartment,
                accentColor = BentoEnergyAmber,
                sparklineValues = state.activeEnergyTrend,
                isBarSparklineStyle = true,
                testTag = "bento_card_active_energy",
                onClick = onClickActiveEnergy,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private val RingPastelYellow = Color(0xFFEEC968)
private val RingPastelGreen = Color(0xFF6FB392)
private val RingPastelPink = Color(0xFFDF9B8C)
private val RingPastelBlue = Color(0xFF88B4DC)
private val RingIconInk = Color(0xFF131B26)

internal data class ReadinessRingSegmentSpec(
    val startAngle: Float,
    val sweepAngle: Float,
    val color: Color,
    val icon: ImageVector,
    val label: String,
    val tag: String,
    val onClick: () -> Unit
)

object ReadinessRingMath {

    /**
     * Computes shortest angular distance in degrees from [touchDeg] to the arc interval
     * [[startDeg], [startDeg] + [sweepDeg]], handling wrap-around across the -90°/270° seam.
     * Returns 0f when [touchDeg] falls directly inside the arc span.
     */
    fun angularDistanceToArc(touchDeg: Float, startDeg: Float, sweepDeg: Float): Float {
        val mid = startDeg + sweepDeg / 2f
        var diff = (touchDeg - mid) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        val halfSpan = (sweepDeg.coerceAtLeast(0f)) / 2f
        return (abs(diff) - halfSpan).coerceAtLeast(0f)
    }

    /**
     * Finds the index of the ring segment closest to [touchDeg], given a list of (startDeg, sweepDeg)
     * pairs. Returns -1 when [segments] is empty or [touchDeg] is outside [maxAngularSlackDeg].
     */
    fun findClosestSegmentIndex(
        touchDeg: Float,
        segments: List<Pair<Float, Float>>,
        maxAngularSlackDeg: Float = 24f
    ): Int {
        if (segments.isEmpty()) return -1
        var bestIdx = -1
        var bestDist = Float.MAX_VALUE
        segments.forEachIndexed { idx, (start, sweep) ->
            val d = angularDistanceToArc(touchDeg, start, sweep)
            if (d < bestDist) {
                bestDist = d
                bestIdx = idx
            }
        }
        return if (bestDist <= maxAngularSlackDeg) bestIdx else -1
    }
}

@Composable
private fun ReadinessGaugeHeroCard(
    state: ReadinessDashboardState,
    onClickSleep: () -> Unit,
    onClickBasics: () -> Unit,
    onClickStress: () -> Unit,
    onClickTrainingLoad: () -> Unit,
    onClickHrv: () -> Unit,
    onClickHeartRate: () -> Unit,
    onClickVitals: () -> Unit
) {
    val c = QoreTheme.colors
    val haptic = LocalHapticFeedback.current
    val pct = state.readinessPercent

    var revealed by remember(pct) { mutableStateOf(false) }
    LaunchedEffect(pct) { revealed = true }
    val animReveal by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "readiness_ring_reveal"
    )
    var showScoreInfoDialog by remember { mutableStateOf(false) }
    var pressedSegmentIdx by remember { mutableStateOf<Int?>(null) }

    val cardBg = if (c.isDark) Color(0xFF0E1015) else c.card
    val cardBorder = if (c.isDark) Color(0xFF232836) else c.outline.copy(alpha = 0.7f)

    val segments = remember(
        onClickSleep,
        onClickBasics,
        onClickStress,
        onClickTrainingLoad,
        onClickHrv,
        onClickHeartRate,
        onClickVitals
    ) {
        listOf(
            ReadinessRingSegmentSpec(
                startAngle = -82f,
                sweepAngle = 49f,
                color = RingPastelYellow,
                icon = Icons.Outlined.VerifiedUser,
                label = "Readiness",
                tag = "readiness",
                onClick = { showScoreInfoDialog = true }
            ),
            ReadinessRingSegmentSpec(
                startAngle = -12f,
                sweepAngle = 27f,
                color = RingPastelGreen,
                icon = Icons.Outlined.FitnessCenter,
                label = "Training Load",
                tag = "training_load",
                onClick = onClickTrainingLoad
            ),
            ReadinessRingSegmentSpec(
                startAngle = 35f,
                sweepAngle = 47f,
                color = RingPastelPink,
                icon = Icons.Outlined.FavoriteBorder,
                label = "Heart Rate",
                tag = "heart_rate",
                onClick = onClickHeartRate
            ),
            ReadinessRingSegmentSpec(
                startAngle = 102f,
                sweepAngle = 45f,
                color = RingPastelBlue,
                icon = Icons.Outlined.Psychology,
                label = "Stress",
                tag = "stress",
                onClick = onClickStress
            ),
            ReadinessRingSegmentSpec(
                startAngle = 168f,
                sweepAngle = 0.5f,
                color = RingPastelGreen,
                icon = Icons.Outlined.Air,
                label = "SpO₂ & Breathing",
                tag = "vitals",
                onClick = onClickVitals
            ),
            ReadinessRingSegmentSpec(
                startAngle = 188f,
                sweepAngle = 30f,
                color = RingPastelYellow,
                icon = Icons.Outlined.MonitorHeart,
                label = "HRV",
                tag = "hrv",
                onClick = onClickHrv
            ),
            ReadinessRingSegmentSpec(
                startAngle = 238f,
                sweepAngle = 0.5f,
                color = RingPastelBlue,
                icon = Icons.Outlined.AccessibilityNew,
                label = "Basics & Steps",
                tag = "basics",
                onClick = onClickBasics
            ),
            ReadinessRingSegmentSpec(
                startAngle = 258f,
                sweepAngle = 0.5f,
                color = RingPastelPink,
                icon = Icons.Outlined.DarkMode,
                label = "Sleep",
                tag = "sleep",
                onClick = onClickSleep
            )
        )
    }

    val segmentAngles = remember(segments) {
        segments.map { it.startAngle to it.sweepAngle }
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(28.dp),
        borderWidth = 1.dp,
        elevation = if (c.isDark) 12.dp else 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("readiness_gauge_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            c.ambientFrostC.copy(alpha = if (c.isDark) 0.24f else 0.30f),
                            Color.Transparent
                        ),
                        center = Offset(380f, 240f),
                        radius = 440f
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val ringSize = 236.dp
                val strokeDp = 24.dp

                Box(
                    modifier = Modifier
                        .size(ringSize)
                        .testTag("readiness_ring_interactive")
                        .semantics {
                            customActions = segments.map { seg ->
                                CustomAccessibilityAction(label = "Open ${seg.label}") {
                                    seg.onClick()
                                    true
                                }
                            }
                        }
                        .pointerInput(segmentAngles, segments) {
                            detectTapGestures(
                                onPress = { offset ->
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val dx = offset.x - center.x
                                    val dy = offset.y - center.y
                                    val dist = sqrt(dx * dx + dy * dy)
                                    val strokePx = strokeDp.toPx()
                                    val ringRadiusPx = size.width / 2f - strokePx / 2f - 6.dp.toPx()
                                    val hitIdx = if (dist in (ringRadiusPx - 30.dp.toPx())..(ringRadiusPx + 28.dp.toPx())) {
                                        val deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                        ReadinessRingMath.findClosestSegmentIndex(deg, segmentAngles)
                                    } else {
                                        -1
                                    }
                                    if (hitIdx >= 0) {
                                        pressedSegmentIdx = hitIdx
                                        tryAwaitRelease()
                                        pressedSegmentIdx = null
                                    }
                                },
                                onTap = { offset ->
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val dx = offset.x - center.x
                                    val dy = offset.y - center.y
                                    val dist = sqrt(dx * dx + dy * dy)
                                    val strokePx = strokeDp.toPx()
                                    val ringRadiusPx = size.width / 2f - strokePx / 2f - 6.dp.toPx()
                                    if (dist in (ringRadiusPx - 30.dp.toPx())..(ringRadiusPx + 28.dp.toPx())) {
                                        val deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                        val hitIdx = ReadinessRingMath.findClosestSegmentIndex(deg, segmentAngles)
                                        if (hitIdx >= 0) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            segments[hitIdx].onClick()
                                        }
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = strokeDp.toPx()
                        val pad = strokePx / 2f + 6.dp.toPx()
                        val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                        val topLeft = Offset(pad, pad)
                        val baseAlpha = if (c.isDark) 0.90f else 1f

                        segments.forEachIndexed { idx, seg ->
                            val isPressed = pressedSegmentIdx == idx
                            val segStroke = if (isPressed) strokePx + 5.dp.toPx() else strokePx
                            val segAlpha = if (isPressed) 1f else if (pressedSegmentIdx != null) baseAlpha * 0.6f else baseAlpha
                            val sweep = if (seg.sweepAngle <= 1f) {
                                seg.sweepAngle
                            } else {
                                (seg.sweepAngle * animReveal).coerceAtLeast(0.5f)
                            }
                            drawArc(
                                color = seg.color.copy(alpha = segAlpha),
                                startAngle = seg.startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = segStroke, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Crisp dark outlined icons anchored inside each colored segment/dot
                    segments.forEach { seg ->
                        val rad = seg.startAngle * (PI / 180.0)
                        Icon(
                            imageVector = seg.icon,
                            contentDescription = "Open ${seg.label}",
                            tint = RingIconInk,
                            modifier = Modifier
                                .offset {
                                    val radiusPx = (ringSize / 2f - strokeDp / 2f - 6.dp).toPx()
                                    IntOffset(
                                        x = (radiusPx * cos(rad)).roundToInt(),
                                        y = (radiusPx * sin(rad)).roundToInt()
                                    )
                                }
                                .size(14.dp)
                                .testTag("readiness_ring_seg_${seg.tag}")
                        )
                    }

                    // Center Readiness Score + Label + Info icon
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showScoreInfoDialog = true }
                            .padding(horizontal = 24.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        color = c.ink,
                                        fontWeight = FontWeight.Bold
                                    )
                                ) {
                                    append(pct?.toString() ?: Formatters.UNAVAILABLE)
                                }
                                if (pct != null) {
                                    withStyle(
                                        SpanStyle(
                                            color = c.inkMuted,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 22.sp
                                        )
                                    ) {
                                        append("%")
                                    }
                                }
                            },
                            fontSize = 48.sp,
                            letterSpacing = (-1.5).sp,
                            modifier = Modifier.testTag("readiness_percent_text")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Text(
                                text = pressedSegmentIdx?.let { segments[it].label } ?: state.readinessLabel,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = if (pressedSegmentIdx != null) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (pressedSegmentIdx != null) c.ink else c.inkMuted
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = "Readiness score details",
                                tint = c.inkMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }

                        if (state.flags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                state.flags.forEach { flag ->
                                    val (icon, tint) = when (flag.severity) {
                                        ReadinessSeverity.ALERT -> Icons.Rounded.Warning to BentoHrPink
                                        ReadinessSeverity.CAUTION -> Icons.Rounded.Warning to GaugeModAmber
                                        ReadinessSeverity.OK -> Icons.Rounded.CheckCircle to AccentEmerald
                                    }
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = flag.label,
                                        tint = tint,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = c.inkMuted,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(14.dp)
                    )
                    Text(
                        text = state.summaryMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkMuted
                    )
                }
            }
        }
    }

    if (showScoreInfoDialog) {
        AlertDialog(
            onDismissRequest = { showScoreInfoDialog = false },
            title = { Text("Readiness ring") },
            text = {
                Text(
                    "Your readiness score combines recent sleep duration & recovery, resting heart rate, HRV, SpO₂, skin/body temperature, stress balance, and 7-day training load synced from your Pebble Qore 2."
                )
            },
            confirmButton = {
                TextButton(onClick = { showScoreInfoDialog = false }) {
                    Text("Got it")
                }
            }
        )
    }
}

@Composable
private fun BentoMetricCard(
    title: String,
    primaryValue: String,
    primaryUnit: String?,
    secondaryValue: String?,
    secondaryUnit: String?,
    icon: ImageVector,
    accentColor: Color,
    sparklineValues: List<Double>,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isBarSparklineStyle: Boolean = false,
    isVitalsMatrixStyle: Boolean = false,
    vitalsAlertCount: Int = 0
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val cardBg = if (c.isDark) Color(0xFF131720) else c.card
    val borderCol = if (c.isDark) Color(0xFF232938) else c.outline.copy(alpha = 0.65f)

    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        borderWidth = 1.dp,
        elevation = 5.dp,
        accentTint = accentColor,
        modifier = modifier
            .height(132.dp)
            .clip(RoundedCornerShape(22.dp))
            .testTag(testTag)
            .clickable {
                haptics.tick()
                onClick()
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Title + Mini Graph
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Medium,
                        lineHeight = 16.sp
                    ),
                    color = c.ink.copy(alpha = 0.92f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))

                when {
                    isVitalsMatrixStyle -> BentoVitalsMatrixGlyph(
                        alertCount = vitalsAlertCount,
                        accent = accentColor,
                        modifier = Modifier.size(width = 44.dp, height = 28.dp)
                    )
                    isBarSparklineStyle -> BentoMiniBarSparkline(
                        values = sparklineValues,
                        accent = accentColor,
                        modifier = Modifier.size(width = 44.dp, height = 28.dp)
                    )
                    else -> BentoDotSparkline(
                        values = sparklineValues,
                        accent = accentColor,
                        modifier = Modifier.size(width = 46.dp, height = 28.dp)
                    )
                }
            }

            // Bottom Row: Metric Value(s) + Colored Rounded Icon Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = c.ink,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                            ) {
                                append(primaryValue)
                            }
                            if (!primaryUnit.isNullOrBlank()) {
                                withStyle(
                                    SpanStyle(
                                        color = c.inkMuted,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 11.5.sp
                                    )
                                ) {
                                    append(" $primaryUnit")
                                }
                            }
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!secondaryValue.isNullOrBlank()) {
                        Text(
                            text = buildAnnotatedString {
                                withStyle(
                                    SpanStyle(
                                        color = c.ink,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )
                                ) {
                                    append(secondaryValue)
                                }
                                if (!secondaryUnit.isNullOrBlank()) {
                                    withStyle(
                                        SpanStyle(
                                            color = c.inkMuted,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 11.5.sp
                                        )
                                    ) {
                                        append(" $secondaryUnit")
                                    }
                                }
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = if (c.isDark) 0.20f else 0.14f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoDotSparkline(
    values: List<Double>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val muted = QoreTheme.colors.inkMuted.copy(alpha = 0.42f)
    Canvas(modifier = modifier) {
        if (values.size < 2) {
            val y = size.height * 0.6f
            drawLine(
                color = muted.copy(alpha = 0.4f),
                start = Offset(2.dp.toPx(), y),
                end = Offset(size.width - 6.dp.toPx(), y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = if (values.size == 1) accent else muted,
                radius = 3.dp.toPx(),
                center = Offset(size.width - 4.dp.toPx(), y)
            )
            return@Canvas
        }

        val minV = values.minOrNull() ?: 0.0
        val maxV = values.maxOrNull() ?: 1.0
        val span = (maxV - minV).takeIf { it > 0.0001 } ?: 1.0
        val pad = 3.5.dp.toPx()
        val usableW = (size.width - pad * 2).coerceAtLeast(1f)
        val usableH = (size.height - pad * 2).coerceAtLeast(1f)

        val pts = values.mapIndexed { idx, v ->
            val x = pad + (idx.toFloat() / (values.size - 1).coerceAtLeast(1)) * usableW
            val normY = ((v - minV) / span).toFloat().coerceIn(0f, 1f)
            val y = pad + (1f - normY) * usableH
            Offset(x, y)
        }

        for (i in 0 until pts.lastIndex) {
            drawLine(
                color = muted,
                start = pts[i],
                end = pts[i + 1],
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        pts.dropLast(1).forEach { pt ->
            drawCircle(color = muted, radius = 2.dp.toPx(), center = pt)
        }
        drawCircle(color = accent, radius = 3.2.dp.toPx(), center = pts.last())
    }
}

@Composable
private fun BentoMiniBarSparkline(
    values: List<Double>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val muted = QoreTheme.colors.inkMuted.copy(alpha = 0.35f)
    Canvas(modifier = modifier) {
        val barCount = 4
        val slice = if (values.isNotEmpty()) values.takeLast(barCount) else List(barCount) { 0.0 }
        val maxV = slice.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0
        val gap = 3.dp.toPx()
        val barW = ((size.width - gap * (slice.size - 1)) / slice.size.coerceAtLeast(1)).coerceAtLeast(2.dp.toPx())

        slice.forEachIndexed { idx, v ->
            val frac = if (values.isEmpty()) 0.35f else (v / maxV).toFloat().coerceIn(0.2f, 1f)
            val h = size.height * frac
            val left = idx * (barW + gap)
            val top = size.height - h
            val isLast = idx == slice.lastIndex && values.isNotEmpty()
            drawRoundRect(
                color = if (isLast) accent else muted,
                topLeft = Offset(left, top),
                size = Size(barW, h),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

@Composable
private fun BentoVitalsMatrixGlyph(
    alertCount: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    Canvas(modifier = modifier) {
        val rowH = (size.height - 4.dp.toPx()) / 2f
        val topColors = listOf(accent, accent)
        for (r in 0..1) {
            val top = r * (rowH + 4.dp.toPx())
            drawRoundRect(
                color = c.ghostTrack,
                topLeft = Offset(0f, top),
                size = Size(size.width, rowH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            val dotColor = if (r == 0 && alertCount > 0) BentoHrPink else topColors[r]
            drawCircle(
                color = dotColor,
                radius = 2.5.dp.toPx(),
                center = Offset(size.width * 0.72f, top + rowH / 2f)
            )
            drawCircle(
                color = accent.copy(alpha = 0.7f),
                radius = 2.dp.toPx(),
                center = Offset(size.width * 0.32f, top + rowH / 2f)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingLoadDetailSheet(
    state: ReadinessDashboardState,
    onJumpToWorkouts: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = QoreTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
                .testTag("training_load_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Training Load", style = MaterialTheme.typography.headlineSmall, color = c.ink)
                    Text(
                        text = "7-day acute load vs. 14-day baseline",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkMuted
                    )
                }
                Text(
                    text = state.trainingLoadRatio?.let { String.format(Locale.getDefault(), "%.2f", it) }
                        ?: Formatters.UNAVAILABLE,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = BentoLoadOrange
                )
            }

            if (state.trainingLoadLabel != null) {
                Surface(color = c.amberBg, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = "Status: ${state.trainingLoadLabel}",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = AccentAmber,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = c.ghostTrack.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("7d Workouts", style = MaterialTheme.typography.labelSmall, color = c.inkMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${state.acuteWorkoutCount7d} (${Formatters.formatDurationMinutes(state.acuteWorkoutMinutes7d)})",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.ink
                        )
                    }
                }
                Surface(
                    color = c.ghostTrack.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("7d Active Burn", style = MaterialTheme.typography.labelSmall, color = c.inkMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = Formatters.formatInt(state.acuteActiveKcal7d, " kcal"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.ink
                        )
                    }
                }
            }

            SpectrumBarChartCard(
                title = "Daily load ratio",
                headlineValue = state.trainingLoadRatio?.let { String.format(Locale.getDefault(), "%.2f", it) }
                    ?: Formatters.UNAVAILABLE,
                points = state.trainingLoadSeries,
                valueFormatter = { v -> String.format(Locale.getDefault(), "%.2f", v) },
                emptyHint = "Sync workouts or active calories to track training load"
            )

            Button(
                onClick = onJumpToWorkouts,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = c.activePill, contentColor = c.onActivePill),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("training_load_jump_workouts_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("View workout sessions")
            }
        }
    }
}
