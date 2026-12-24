package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.data.model.SleepStageBreakdown
import com.example.data.model.SleepStageType
import com.example.data.model.SleepSummary
import com.example.data.repository.HealthRepository
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.StageAwake
import com.example.ui.theme.StageDeep
import com.example.ui.theme.StageLight
import com.example.ui.theme.StageRem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private data class StageDisplaySpec(
    val type: SleepStageType,
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val iconBg: Color,
    val minutes: Int?,
    val guideRange: String
)

/**
 * Detailed sleep breakdown card featuring:
 * - Animated horizontal proportional stacked bar across Deep, Light, REM, and Awake
 * - Interactive stage selection highlighting both bar segment and summary row
 * - Per-stage duration summaries with proportional fill bars & general adult range hints
 * - Multi-night vertical stacked bar comparison strip (up to 7 nights) when multiple sessions exist
 * - Toggle between individual night inspection and range average (strictly zero fake data)
 */
@Composable
fun SleepBreakdownChartCard(
    sessions: List<SleepSummary>,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    var showAverage by remember(sessions.size) { mutableStateOf(false) }
    var selectedSessionId by remember(sessions.firstOrNull()?.sessionId) {
        mutableStateOf(sessions.firstOrNull()?.sessionId)
    }
    var highlightedStage by remember { mutableStateOf<SleepStageType?>(null) }

    val selectedSession = remember(sessions, selectedSessionId) {
        sessions.firstOrNull { it.sessionId == selectedSessionId } ?: sessions.firstOrNull()
    }
    val breakdown: SleepStageBreakdown = remember(sessions, selectedSession, showAverage) {
        if (showAverage && sessions.size >= 2) {
            HealthRepository.computeSleepBreakdown(sessions)
        } else if (selectedSession != null) {
            HealthRepository.computeSleepBreakdown(listOf(selectedSession))
        } else {
            SleepStageBreakdown()
        }
    }

    var revealed by remember(showAverage, selectedSession?.sessionId, breakdown.totalStageMinutes) {
        mutableStateOf(false)
    }
    LaunchedEffect(showAverage, selectedSession?.sessionId, breakdown.totalStageMinutes) {
        revealed = true
    }
    val barReveal by animateFloatAsState(
        targetValue = if (revealed && breakdown.hasStages) 1f else 0f,
        animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing),
        label = "sleep_stack_reveal"
    )

    val shortDateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
    val subtitleText = remember(showAverage, selectedSession, breakdown) {
        when {
            showAverage && breakdown.sessionCountWithStages > 0 ->
                "Avg of ${breakdown.sessionCountWithStages} night(s) with stages"
            showAverage -> "No staged nights in range"
            selectedSession != null -> {
                val d = runCatching { LocalDate.parse(selectedSession.dateIso).format(shortDateFmt) }
                    .getOrDefault(selectedSession.dateIso)
                "$d · ${Formatters.formatDurationMinutes(selectedSession.totalMinutes)}"
            }
            else -> "No sleep session recorded"
        }
    }

    val stageSpecs = remember(breakdown, c) {
        listOf(
            StageDisplaySpec(
                type = SleepStageType.DEEP,
                label = "Deep",
                icon = Icons.Rounded.NightsStay,
                color = StageDeep,
                iconBg = c.hrvBg,
                minutes = breakdown.deepMinutes,
                guideRange = "13–23%"
            ),
            StageDisplaySpec(
                type = SleepStageType.LIGHT,
                label = "Light",
                icon = Icons.Rounded.Bedtime,
                color = StageLight,
                iconBg = c.sleepBg,
                minutes = breakdown.lightMinutes,
                guideRange = "45–55%"
            ),
            StageDisplaySpec(
                type = SleepStageType.REM,
                label = "REM",
                icon = Icons.Rounded.AutoAwesome,
                color = StageRem,
                iconBg = c.spo2Bg,
                minutes = breakdown.remMinutes,
                guideRange = "20–25%"
            ),
            StageDisplaySpec(
                type = SleepStageType.AWAKE,
                label = "Awake",
                icon = Icons.Rounded.WbTwilight,
                color = StageAwake,
                iconBg = c.heartBg,
                minutes = breakdown.awakeMinutes,
                guideRange = "< 10%"
            )
        )
    }

    Surface(
        color = c.card,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    StageDeep.copy(alpha = if (c.isDark) 0.50f else 0.30f),
                    c.outline.copy(alpha = if (c.isDark) 0.40f else 0.35f),
                    StageRem.copy(alpha = if (c.isDark) 0.40f else 0.25f)
                )
            )
        ),
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (c.isDark) 12.dp else 8.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = StageDeep.copy(alpha = if (c.isDark) 0.24f else 0.12f),
                spotColor = StageRem.copy(alpha = if (c.isDark) 0.22f else 0.12f)
            )
            .testTag("sleep_breakdown_card")
    ) {
        Box(
            modifier = Modifier.background(
                Brush.radialGradient(
                    colors = listOf(
                        StageDeep.copy(alpha = if (c.isDark) 0.18f else 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(100f, 32f),
                    radius = 400f
                )
            )
        ) {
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
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            c.sleepBg,
                                            StageDeep.copy(alpha = if (c.isDark) 0.35f else 0.22f)
                                        )
                                    )
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = "Sleep stages breakdown",
                                tint = StageDeep,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Stage Breakdown",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (breakdown.efficiencyPercent != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = c.emeraldBg,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${breakdown.efficiencyPercent}% eff.",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = AccentEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Optional Night vs Range Average pill toggle
                if (sessions.size >= 2) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = c.cardSubtle,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ToggleChip(
                                label = "Selected night",
                                selected = !showAverage,
                                onClick = { showAverage = false },
                                modifier = Modifier.weight(1f)
                            )
                            ToggleChip(
                                label = "Range average",
                                selected = showAverage,
                                onClick = { showAverage = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Primary Proportional Horizontal Stacked Bar
                if (!breakdown.hasStages) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.ghostTrack),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No stage durations exported for this view",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted
                        )
                    }
                } else {
                    val activeSpecs = stageSpecs.filter { (it.minutes ?: 0) > 0 }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.ghostTrack)
                            .testTag("sleep_stacked_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth(barReveal.coerceIn(0.01f, 1f))
                                .fillMaxHeight()
                                .padding(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            activeSpecs.forEach { spec ->
                                val mins = spec.minutes ?: 0
                                val isHighlighted = highlightedStage == spec.type
                                val dimmed = highlightedStage != null && !isHighlighted
                                val segAlpha by animateFloatAsState(
                                    targetValue = if (dimmed) 0.32f else 1f,
                                    animationSpec = tween(180),
                                    label = "stage_seg_alpha"
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(mins.toFloat())
                                        .fillMaxHeight()
                                        .alpha(segAlpha)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    spec.color,
                                                    spec.color.copy(alpha = 0.78f)
                                                )
                                            )
                                        )
                                        .clickable {
                                            highlightedStage = if (isHighlighted) null else spec.type
                                        }
                                )
                            }
                        }
                    }

                    // Compact total in-bed caption beneath stacked bar
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total staged: ${Formatters.formatDurationMinutes(breakdown.totalStageMinutes)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = c.inkMuted
                        )
                        Text(
                            text = if (highlightedStage != null) "Tap stage again to reset" else "Tap a stage to highlight",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = if (highlightedStage != null) StageDeep else c.inkMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 4 Stage Duration Summary Rows with proportional mini stacked bars
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    stageSpecs.forEach { spec ->
                        val ratio = breakdown.percentOf(spec.minutes)
                        val isHighlighted = highlightedStage == spec.type
                        val dimmed = highlightedStage != null && !isHighlighted
                        StageSummaryRow(
                            spec = spec,
                            ratio = ratio,
                            reveal = barReveal,
                            highlighted = isHighlighted,
                            dimmed = dimmed,
                            onClick = {
                                if (spec.minutes != null) {
                                    highlightedStage = if (isHighlighted) null else spec.type
                                }
                            }
                        )
                    }
                }

                // Multi-night vertical proportional stacked bar strip
                val recentSessions = remember(sessions) { sessions.take(7).reversed() }
                if (recentSessions.size >= 2) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(c.outline.copy(alpha = 0.5f))
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Nightly Stage Mix",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.ink
                        )
                        Text(
                            text = "Last ${recentSessions.size} nights",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val maxTotalMins = recentSessions.maxOf {
                        val stageSum = (it.deepMinutes ?: 0) + (it.lightMinutes ?: 0) +
                            (it.remMinutes ?: 0) + (it.awakeMinutes ?: 0)
                        maxOf(it.totalMinutes, stageSum)
                    }.coerceAtLeast(1)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(114.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        recentSessions.forEach { session ->
                            val isSelected = !showAverage && session.sessionId == selectedSession?.sessionId
                            val label = runCatching {
                                LocalDate.parse(session.dateIso).dayOfMonth.toString()
                            }.getOrDefault(session.dateIso.takeLast(2))
                            NightStackedColumn(
                                session = session,
                                maxTotalMinutes = maxTotalMins,
                                label = label,
                                isSelected = isSelected,
                                highlightedStage = highlightedStage,
                                onClick = {
                                    showAverage = false
                                    selectedSessionId = session.sessionId
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val bg by animateColorAsState(if (selected) c.activePill else Color.Transparent, label = "sleep_toggle_bg")
    val fg by animateColorAsState(if (selected) c.onActivePill else c.inkMuted, label = "sleep_toggle_fg")
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun StageSummaryRow(
    spec: StageDisplaySpec,
    ratio: Float?,
    reveal: Float,
    highlighted: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit
) {
    val c = QoreTheme.colors
    val rowAlpha by animateFloatAsState(if (dimmed) 0.45f else 1f, tween(180), label = "stage_row_alpha")
    val borderColor by animateColorAsState(
        if (highlighted) spec.color.copy(alpha = 0.7f) else c.outline.copy(alpha = 0.4f),
        label = "stage_row_border"
    )
    val bgColor by animateColorAsState(
        if (highlighted) spec.iconBg.copy(alpha = if (c.isDark) 0.7f else 0.9f)
        else c.cardSubtle.copy(alpha = if (c.isDark) 0.55f else 0.6f),
        label = "stage_row_bg"
    )
    val percentText = ratio?.let { "${(it * 100f).roundToInt()}%" } ?: Formatters.UNAVAILABLE

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (highlighted) 1.3.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(rowAlpha)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = spec.minutes != null, onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(spec.iconBg)
                    ) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = null,
                            tint = spec.color,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = spec.label,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = spec.color.copy(alpha = if (c.isDark) 0.24f else 0.14f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = percentText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = spec.color,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Typical ${spec.guideRange}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = c.inkMuted
                        )
                    }
                }
                Text(
                    text = Formatters.formatDurationMinutes(spec.minutes),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (spec.minutes != null) c.ink else c.inkMuted
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.ghostTrack)
            ) {
                val filledFraction = ((ratio ?: 0f) * reveal).coerceIn(0f, 1f)
                if (filledFraction > 0.005f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(filledFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        spec.color.copy(alpha = 0.72f),
                                        spec.color
                                    )
                                )
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun NightStackedColumn(
    session: SleepSummary,
    maxTotalMinutes: Int,
    label: String,
    isSelected: Boolean,
    highlightedStage: SleepStageType?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val totalStage = (session.deepMinutes ?: 0) + (session.lightMinutes ?: 0) +
        (session.remMinutes ?: 0) + (session.awakeMinutes ?: 0)
    val effectiveTotal = maxOf(session.totalMinutes, totalStage)
    val heightFrac = (effectiveTotal.toFloat() / maxTotalMinutes.toFloat()).coerceIn(0.14f, 1f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isSelected) c.sleepBg.copy(alpha = 0.5f) else c.ghostTrack.copy(alpha = 0.55f))
                .padding(if (isSelected) 2.dp else 0.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            if (totalStage > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(heightFrac)
                        .clip(RoundedCornerShape(8.dp)),
                    verticalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    val order = listOf(
                        Triple(SleepStageType.AWAKE, session.awakeMinutes ?: 0, StageAwake),
                        Triple(SleepStageType.REM, session.remMinutes ?: 0, StageRem),
                        Triple(SleepStageType.LIGHT, session.lightMinutes ?: 0, StageLight),
                        Triple(SleepStageType.DEEP, session.deepMinutes ?: 0, StageDeep)
                    ).filter { it.second > 0 }

                    order.forEach { (stage, mins, color) ->
                        val alpha = if (highlightedStage == null || highlightedStage == stage) 1f else 0.25f
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(mins.toFloat())
                                .alpha(alpha)
                                .background(color)
                        )
                    }
                }
            } else {
                // Duration-only night rendered as calm muted bar (never fake stages)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(heightFrac)
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.inkMuted.copy(alpha = if (c.isDark) 0.35f else 0.28f))
                )
            }
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.sp,
                fontFeatureSettings = "tnum"
            ),
            color = if (isSelected) c.ink else c.inkMuted,
            maxLines = 1
        )
    }
}
