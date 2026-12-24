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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.data.model.ReadinessDashboardState
import com.example.data.model.ReadinessSeverity
import com.example.data.model.UnitSystem
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.QoreTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val BentoSleepBlue = Color(0xFF38BDF8)
private val BentoBasicsViolet = Color(0xFF818CF8)
private val BentoStressPurple = Color(0xFFC084FC)
private val BentoLoadOrange = Color(0xFFFB923C)
private val BentoHrvRose = Color(0xFFF43F5E)
private val BentoHrPink = Color(0xFFF472B6)
private val BentoVitalsSky = Color(0xFF38BDF8)
private val BentoEnergyAmber = Color(0xFFF59E0B)
private val GaugePoorRed = Color(0xFFEF442A)
private val GaugeModAmber = Color(0xFFF59E0B)
private val GaugeGoodLime = Color(0xFF12C482)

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
        ReadinessGaugeHeroCard(state = state)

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
                icon = Icons.Rounded.AutoAwesome,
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

@Composable
private fun ReadinessGaugeHeroCard(state: ReadinessDashboardState) {
    val c = QoreTheme.colors
    val pct = state.readinessPercent
    val activeAccent = when {
        pct == null -> c.inkMuted
        pct >= 62 -> GaugeGoodLime
        pct >= 40 -> GaugeModAmber
        else -> GaugePoorRed
    }

    var revealed by remember(pct) { mutableStateOf(false) }
    LaunchedEffect(pct) { revealed = true }
    val targetFraction = (pct ?: 0) / 100f
    val animFrac by animateFloatAsState(
        targetValue = if (revealed) targetFraction else 0f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "readiness_gauge_frac"
    )

    val cardBg = if (c.isDark) Color(0xFF0E1015) else c.card
    val cardBorder = if (c.isDark) Color(0xFF232836) else c.outline.copy(alpha = 0.7f)

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, cardBorder),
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
                            activeAccent.copy(alpha = if (c.isDark) 0.16f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(380f, 240f),
                        radius = 420f
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(230.dp)) {
                        val strokePx = 19.dp.toPx()
                        val pad = strokePx / 2f + 8.dp.toPx()
                        val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                        val topLeft = Offset(pad, pad + 18.dp.toPx())

                        // 5 segmented capsule arcs spanning 200° (-190° to +10°)
                        val segmentCount = 5
                        val totalSpan = 200f
                        val gapDeg = 9f
                        val segSpan = (totalSpan - gapDeg * (segmentCount - 1)) / segmentCount
                        val startBase = -190f

                        val activeSegIdx = if (pct == null) {
                            -1
                        } else {
                            ((animFrac * segmentCount).toInt()).coerceIn(0, segmentCount - 1)
                        }

                        for (i in 0 until segmentCount) {
                            val segStart = startBase + i * (segSpan + gapDeg)
                            val isActiveSeg = pct != null && i <= activeSegIdx
                            val segColor = when {
                                pct == null -> c.ghostTrack
                                i == activeSegIdx -> activeAccent.copy(alpha = 0.42f)
                                isActiveSeg -> activeAccent.copy(alpha = 0.28f)
                                else -> c.ghostTrack.copy(alpha = if (c.isDark) 0.85f else 0.9f)
                            }
                            drawArc(
                                color = segColor,
                                startAngle = segStart,
                                sweepAngle = segSpan,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }

                        // Glowing indicator dot positioned along the arc
                        if (pct != null) {
                            val dotAngleDeg = startBase + (animFrac.coerceIn(0.02f, 0.98f) * totalSpan)
                            val rad = dotAngleDeg * (PI / 180.0)
                            val radius = arcSize.width / 2f
                            val cx = topLeft.x + radius + (radius * cos(rad)).toFloat()
                            val cy = topLeft.y + radius + (radius * sin(rad)).toFloat()

                            drawCircle(
                                color = activeAccent.copy(alpha = 0.35f),
                                radius = 12.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = activeAccent,
                                radius = 6.5.dp.toPx(),
                                center = Offset(cx, cy)
                            )
                        }
                    }

                    // Center percentage + label + status indicator row
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 42.dp)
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
                                            fontSize = 24.sp
                                        )
                                    ) {
                                        append("%")
                                    }
                                }
                            },
                            fontSize = 46.sp,
                            letterSpacing = (-1.5).sp,
                            modifier = Modifier.testTag("readiness_percent_text")
                        )
                        Text(
                            text = state.readinessLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.inkMuted
                        )
                        if (state.flags.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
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
    val cardBg = if (c.isDark) Color(0xFF131720) else c.card
    val borderCol = if (c.isDark) Color(0xFF232938) else c.outline.copy(alpha = 0.65f)

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, borderCol),
        modifier = modifier
            .height(132.dp)
            .clip(RoundedCornerShape(22.dp))
            .testTag(testTag)
            .clickable(onClick = onClick)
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
