package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.data.model.OvernightVitalKind
import com.example.data.model.OvernightVitalSeries
import com.example.data.model.SleepSummary
import com.example.data.model.UnitSystem
import com.example.data.model.VitalDetailAnalyzer
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentHrv
import com.example.ui.theme.AccentSleep
import com.example.ui.theme.AccentSpO2
import com.example.ui.theme.QoreTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Strictly while-sleeping vitals analytics section inside Sleep Mode.
 * Displays Heart Rate, HRV (RMSSD), Blood Oxygen (SpO₂), and Body/Skin Temperature
 * filtered strictly to [SleepSummary.startEpochMillis]..[SleepSummary.endEpochMillis],
 * completely separated from daytime / wake-time Vitals tab readings.
 */
@Composable
fun SleepOvernightVitalsSection(
    sessions: List<SleepSummary>,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()

    val primaryIndex = remember(sessions) {
        val maxIdx = sessions.indices.maxByOrNull { sessions[it].totalMinutes } ?: 0
        maxIdx
    }
    var selectedSessionIdx by remember(sessions) { mutableIntStateOf(primaryIndex) }
    val activeSession = sessions.getOrNull(selectedSessionIdx) ?: sessions.firstOrNull()
    var selectedFilter by remember { mutableStateOf<OvernightVitalKind?>(null) }

    val zone = remember { ZoneId.systemDefault() }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val windowLabel = remember(activeSession?.sessionId, activeSession?.startEpochMillis, activeSession?.endEpochMillis) {
        activeSession?.let {
            val bed = Instant.ofEpochMilli(it.startEpochMillis).atZone(zone).format(timeFmt)
            val wake = Instant.ofEpochMilli(it.endEpochMillis).atZone(zone).format(timeFmt)
            "$bed – $wake"
        }
    }

    val overnight = activeSession?.overnightVitals
    val seriesList = remember(overnight) {
        listOf(
            overnight?.heartRateSeries ?: OvernightVitalSeries(kind = OvernightVitalKind.HEART_RATE),
            overnight?.hrvSeries ?: OvernightVitalSeries(kind = OvernightVitalKind.HRV),
            overnight?.spo2Series ?: OvernightVitalSeries(kind = OvernightVitalKind.SPO2),
            overnight?.temperatureSeries ?: OvernightVitalSeries(kind = OvernightVitalKind.TEMPERATURE)
        )
    }

    val visibleSeries = remember(seriesList, selectedFilter) {
        if (selectedFilter == null) seriesList else seriesList.filter { it.kind == selectedFilter }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sleep_overnight_vitals_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Section Header + Sleep-Only Scope Pill
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(c.sleepBg)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = AccentSleep,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "While Sleeping Vitals",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (windowLabel != null) {
                    Surface(
                        color = AccentSleep.copy(alpha = if (c.isDark) 0.22f else 0.12f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, AccentSleep.copy(alpha = 0.30f))
                    ) {
                        Text(
                            text = windowLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = AccentSleep,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Text(
                text = if (activeSession != null) {
                    "Strictly recorded while asleep · Separate from wake-time Vitals"
                } else {
                    "Sync a sleep session to view Heart Rate, HRV, SpO₂ & Temp while sleeping"
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.inkMuted
            )
        }

        // Multi-session selector if user had main sleep + nap on the same day
        if (sessions.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sessions.forEachIndexed { idx, s ->
                    val selected = idx == selectedSessionIdx
                    val bed = Instant.ofEpochMilli(s.startEpochMillis).atZone(zone).format(timeFmt)
                    val label = "${if (idx == primaryIndex) "Main sleep" else "Session ${idx + 1}"} · $bed (${Formatters.formatDurationMinutes(s.totalMinutes)})"
                    Surface(
                        color = if (selected) AccentSleep else c.cardSubtle.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) AccentSleep else c.outline.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                haptics.tick()
                                selectedSessionIdx = idx
                            }
                            .testTag("sleep_vitals_session_pill_$idx")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (selected) Color.White else c.ink,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 2x2 At-a-Glance Overnight Vitals Summary Tiles
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OvernightSummaryTile(
                    series = seriesList[0],
                    unitSystem = unitSystem,
                    selected = selectedFilter == OvernightVitalKind.HEART_RATE,
                    onClick = {
                        haptics.tick()
                        selectedFilter = if (selectedFilter == OvernightVitalKind.HEART_RATE) null else OvernightVitalKind.HEART_RATE
                    },
                    modifier = Modifier.weight(1f)
                )
                OvernightSummaryTile(
                    series = seriesList[1],
                    unitSystem = unitSystem,
                    selected = selectedFilter == OvernightVitalKind.HRV,
                    onClick = {
                        haptics.tick()
                        selectedFilter = if (selectedFilter == OvernightVitalKind.HRV) null else OvernightVitalKind.HRV
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OvernightSummaryTile(
                    series = seriesList[2],
                    unitSystem = unitSystem,
                    selected = selectedFilter == OvernightVitalKind.SPO2,
                    onClick = {
                        haptics.tick()
                        selectedFilter = if (selectedFilter == OvernightVitalKind.SPO2) null else OvernightVitalKind.SPO2
                    },
                    modifier = Modifier.weight(1f)
                )
                OvernightSummaryTile(
                    series = seriesList[3],
                    unitSystem = unitSystem,
                    selected = selectedFilter == OvernightVitalKind.TEMPERATURE,
                    onClick = {
                        haptics.tick()
                        selectedFilter = if (selectedFilter == OvernightVitalKind.TEMPERATURE) null else OvernightVitalKind.TEMPERATURE
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Metric Filter Pill Strip (All | Heart Rate | HRV | SpO₂ | Body Temp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OvernightFilterChip(
                label = "All Graphs",
                accent = AccentSleep,
                selected = selectedFilter == null,
                testTag = "sleep_vitals_filter_all",
                onClick = {
                    haptics.tick()
                    selectedFilter = null
                }
            )
            seriesList.forEach { s ->
                OvernightFilterChip(
                    label = s.kind.shortLabel,
                    accent = overnightAccent(s.kind),
                    selected = selectedFilter == s.kind,
                    testTag = "sleep_vitals_filter_${s.kind.name.lowercase()}",
                    onClick = {
                        haptics.tick()
                        selectedFilter = if (selectedFilter == s.kind) null else s.kind
                    }
                )
            }
        }

        // Full Interactive Styled Graphs (matching Vitals style, scoped strictly to sleep window)
        visibleSeries.forEach { series ->
            OvernightVitalGraphCard(
                series = series,
                windowLabel = windowLabel,
                unitSystem = unitSystem
            )
        }
    }
}

@Composable
private fun OvernightFilterChip(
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
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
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
private fun OvernightSummaryTile(
    series: OvernightVitalSeries,
    unitSystem: UnitSystem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val accent = overnightAccent(series.kind)
    val bg = overnightIconBg(series.kind)
    val avgFormatted = VitalDetailAnalyzer.formatValue(
        metric = series.kind.detailMetric,
        value = series.avgValue,
        unitSystem = unitSystem,
        isTemperatureDelta = series.isTemperatureDelta
    )
    val rangeText = if (series.hasData && series.minValue != null && series.maxValue != null) {
        val minStr = formatCompactOvernightStat(series.kind, series.minValue, unitSystem, series.isTemperatureDelta)
        val maxStr = formatCompactOvernightStat(series.kind, series.maxValue, unitSystem, series.isTemperatureDelta)
        "$minStr – $maxStr"
    } else {
        "No sleep pts"
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(20.dp),
        borderWidth = if (selected) 1.5.dp else 1.dp,
        elevation = if (selected) 8.dp else 5.dp,
        accentTint = if (selected) accent else null,
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("sleep_vital_tile_${series.kind.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(bg)
                ) {
                    Icon(
                        imageVector = overnightIcon(series.kind),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = series.kind.shortLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column {
                Text(
                    text = avgFormatted,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (series.hasData) c.ink else c.inkMuted,
                    maxLines = 1
                )
                Text(
                    text = if (series.hasData) "Avg · $rangeText" else rangeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun OvernightVitalGraphCard(
    series: OvernightVitalSeries,
    windowLabel: String?,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val accent = overnightAccent(series.kind)
    val iconBg = overnightIconBg(series.kind)
    val chartStyle = remember(series.kind) { VitalChartStyle.forMetric(series.kind.detailMetric) }

    var selectedIdx by remember(series.points) { mutableIntStateOf(-1) }
    var showReadings by remember(series.kind) { mutableStateOf(false) }
    val activePoint = selectedIdx.takeIf { it in series.points.indices }?.let { series.points[it] }

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        borderWidth = 1.dp,
        elevation = 6.dp,
        accentTint = accent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sleep_vital_graph_card_${series.kind.name.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Top Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(iconBg)
                    ) {
                        Icon(
                            imageVector = overnightIcon(series.kind),
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Sleeping ${series.displayTitle}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (windowLabel != null) {
                                "Sleep window · $windowLabel"
                            } else {
                                "While sleeping only"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    color = accent.copy(alpha = if (c.isDark) 0.20f else 0.12f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
                ) {
                    Text(
                        text = if (series.hasData) "${series.sampleCount} pts" else "No pts",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Headline Value + Tap-to-Inspect Callout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = VitalDetailAnalyzer.formatValue(
                            metric = series.kind.detailMetric,
                            value = series.avgValue,
                            unitSystem = unitSystem,
                            isTemperatureDelta = series.isTemperatureDelta
                        ),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (series.hasData) c.ink else c.inkMuted
                    )
                    Text(
                        text = if (series.hasData) {
                            val latestLabel = series.latestTimeLabel?.let { " · Last at $it" }.orEmpty()
                            "Overnight average$latestLabel"
                        } else {
                            "Awaiting sleeping readings"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkMuted
                    )
                }

                if (activePoint != null) {
                    Surface(
                        color = accent.copy(alpha = if (c.isDark) 0.24f else 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${activePoint.subLabel.ifBlank { activePoint.label }} · ${
                                VitalDetailAnalyzer.formatValue(
                                    metric = series.kind.detailMetric,
                                    value = activePoint.value,
                                    unitSystem = unitSystem,
                                    isTemperatureDelta = series.isTemperatureDelta
                                )
                            }",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Graph Canvas or Honest Empty State
            if (!series.hasData) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.ghostTrack.copy(alpha = 0.55f))
                        .padding(16.dp)
                ) {
                    Text(
                        text = "No ${series.displayTitle.lowercase()} readings recorded during this sleep window. Keep wearing your band to track overnight vitals.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(166.dp)
                        .pointerInput(series.points) {
                            detectTapGestures { offset ->
                                if (series.points.isEmpty()) return@detectTapGestures
                                val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val idx = (frac * (series.points.size - 1))
                                    .roundToInt()
                                    .coerceIn(0, series.points.lastIndex)
                                selectedIdx = if (selectedIdx == idx) -1 else idx
                            }
                        }
                ) {
                    StyledVitalChartCanvas(
                        points = series.points,
                        accent = accent,
                        style = chartStyle,
                        selectedIndex = selectedIdx,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Compact Sleeping Time Axis Labels
                val step = when {
                    series.points.size <= 6 -> 1
                    series.points.size <= 14 -> 2
                    series.points.size <= 24 -> 4
                    else -> 6
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    series.points.forEachIndexed { idx, pt ->
                        if (idx % step == 0 || idx == series.points.lastIndex) {
                            Text(
                                text = pt.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (selectedIdx == idx) accent else c.inkMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Min / Avg / Max Overnight Stats Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OvernightMiniStat(
                    label = "Lowest",
                    value = VitalDetailAnalyzer.formatValue(
                        series.kind.detailMetric,
                        series.minValue,
                        unitSystem,
                        series.isTemperatureDelta
                    ),
                    accent = AccentSpO2,
                    modifier = Modifier.weight(1f)
                )
                OvernightMiniStat(
                    label = "Average",
                    value = VitalDetailAnalyzer.formatValue(
                        series.kind.detailMetric,
                        series.avgValue,
                        unitSystem,
                        series.isTemperatureDelta
                    ),
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                OvernightMiniStat(
                    label = "Highest",
                    value = VitalDetailAnalyzer.formatValue(
                        series.kind.detailMetric,
                        series.maxValue,
                        unitSystem,
                        series.isTemperatureDelta
                    ),
                    accent = AccentHeart,
                    modifier = Modifier.weight(1f)
                )
            }

            // Expandable Sleeping Readings Log (full timestamp + sleep stage breakdown)
            if (series.readings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = c.cardSubtle.copy(alpha = if (c.isDark) 0.58f else 0.78f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            haptics.tick()
                            showReadings = !showReadings
                        }
                        .testTag("sleep_vital_toggle_readings_${series.kind.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showReadings) {
                                "Hide sleeping readings (${series.readings.size})"
                            } else {
                                "View sleeping readings (${series.readings.size})"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink
                        )
                        Icon(
                            imageVector = if (showReadings) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showReadings) "Collapse readings" else "Expand readings",
                            tint = c.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showReadings,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        series.readings.take(15).forEach { reading ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(c.ghostTrack.copy(alpha = if (c.isDark) 0.45f else 0.65f))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (reading.stageLabel != null) {
                                            "${reading.timeLabel} · ${reading.stageLabel}"
                                        } else {
                                            reading.timeLabel
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = c.ink
                                    )
                                    Text(
                                        text = Formatters.formatSourceName(reading.sourcePackage),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.inkMuted
                                    )
                                }
                                Text(
                                    text = VitalDetailAnalyzer.formatValue(
                                        series.kind.detailMetric,
                                        reading.value,
                                        unitSystem,
                                        series.isTemperatureDelta
                                    ),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OvernightMiniStat(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    Surface(
        color = c.cardSubtle.copy(alpha = if (c.isDark) 0.60f else 0.80f),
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

/**
 * Compact while-sleeping vitals cards + sparklines for SleepSessionDetailSheet modal.
 */
@Composable
fun SleepSheetOvernightVitalsSection(
    session: SleepSummary,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val overnight = session.overnightVitals
    val seriesList = remember(overnight) {
        listOf(
            overnight?.heartRateSeries ?: OvernightVitalSeries(kind = OvernightVitalKind.HEART_RATE),
            overnight?.hrvSeries ?: OvernightVitalSeries(kind = OvernightVitalKind.HRV),
            overnight?.spo2Series ?: OvernightVitalSeries(kind = OvernightVitalKind.SPO2),
            overnight?.temperatureSeries ?: OvernightVitalSeries(kind = OvernightVitalKind.TEMPERATURE)
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "While Sleeping Vitals",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = c.ink
        )
        seriesList.forEach { series ->
            val accent = overnightAccent(series.kind)
            Surface(
                color = c.cardSubtle.copy(alpha = if (c.isDark) 0.72f else 0.85f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, c.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(overnightIconBg(series.kind))
                            ) {
                                Icon(
                                    imageVector = overnightIcon(series.kind),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = series.displayTitle,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                        }
                        Text(
                            text = VitalDetailAnalyzer.formatValue(
                                series.kind.detailMetric,
                                series.avgValue,
                                unitSystem,
                                series.isTemperatureDelta
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (series.hasData) accent else c.inkMuted
                        )
                    }

                    StyledVitalSparkline(
                        values = series.points.mapNotNull { it.value },
                        lineColor = accent,
                        style = VitalChartStyle.forMetric(series.kind.detailMetric),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (series.hasData) {
                        val minStr = VitalDetailAnalyzer.formatValue(
                            series.kind.detailMetric,
                            series.minValue,
                            unitSystem,
                            series.isTemperatureDelta
                        )
                        val maxStr = VitalDetailAnalyzer.formatValue(
                            series.kind.detailMetric,
                            series.maxValue,
                            unitSystem,
                            series.isTemperatureDelta
                        )
                        Text(
                            text = "Min $minStr · Max $maxStr · ${series.sampleCount} sleeping pts",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = c.inkMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun overnightIconBg(kind: OvernightVitalKind): Color {
    val c = QoreTheme.colors
    return when (kind) {
        OvernightVitalKind.HEART_RATE -> c.heartBg
        OvernightVitalKind.HRV -> c.hrvBg
        OvernightVitalKind.SPO2 -> c.spo2Bg
        OvernightVitalKind.TEMPERATURE -> c.amberBg
    }
}

private fun overnightAccent(kind: OvernightVitalKind): Color = when (kind) {
    OvernightVitalKind.HEART_RATE -> AccentHeart
    OvernightVitalKind.HRV -> AccentHrv
    OvernightVitalKind.SPO2 -> AccentSpO2
    OvernightVitalKind.TEMPERATURE -> AccentAmber
}

private fun overnightIcon(kind: OvernightVitalKind): ImageVector = when (kind) {
    OvernightVitalKind.HEART_RATE -> Icons.Rounded.Favorite
    OvernightVitalKind.HRV -> Icons.Rounded.GraphicEq
    OvernightVitalKind.SPO2 -> Icons.Rounded.WaterDrop
    OvernightVitalKind.TEMPERATURE -> Icons.Rounded.Thermostat
}

private fun formatCompactOvernightStat(
    kind: OvernightVitalKind,
    value: Double,
    unitSystem: UnitSystem,
    isTemperatureDelta: Boolean
): String = when (kind) {
    OvernightVitalKind.HEART_RATE -> Formatters.formatInt(value)
    OvernightVitalKind.HRV -> Formatters.formatDecimal(value, 0)
    OvernightVitalKind.SPO2 -> "${value.roundToInt()}%"
    OvernightVitalKind.TEMPERATURE -> Formatters.formatTemperature(value, unitSystem, isTemperatureDelta)
}
