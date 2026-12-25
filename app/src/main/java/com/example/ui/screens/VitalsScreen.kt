package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.DateRangeBounds
import com.example.data.model.Formatters
import com.example.data.model.ProfileMetrics
import com.example.data.model.RangeMode
import com.example.data.model.UnitSystem
import com.example.data.model.VitalFocusSection
import com.example.data.model.VitalSummary
import com.example.data.model.VitalType
import com.example.ui.VitalsTabState
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.HeartRate24hChartCard
import com.example.ui.components.RangeControlHeader
import com.example.ui.components.SpectrumBarChartCard
import com.example.ui.components.VitalTrendLine
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentHrv
import com.example.ui.theme.AccentSpO2
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import kotlin.math.roundToInt

@Composable
fun VitalsScreen(
    state: VitalsTabState,
    userAge: Int,
    profileMetrics: ProfileMetrics,
    rangeMode: RangeMode,
    bounds: DateRangeBounds,
    unitSystem: UnitSystem,
    focusSection: VitalFocusSection? = null,
    onConsumeFocusSection: () -> Unit = {},
    onSelectMode: (RangeMode) -> Unit,
    onShiftPeriod: (Boolean) -> Unit,
    onOpenCustomPicker: () -> Unit
) {
    val c = QoreTheme.colors
    val listState = rememberLazyListState()
    val rhrSum = state.summaries[VitalType.RESTING_HR]
    val hrvSum = state.summaries[VitalType.HRV_RMSSD]
    val spo2Sum = state.summaries[VitalType.SPO2]
    val bodyTempSum = state.summaries[VitalType.BODY_TEMP]
    val skinDeltaSum = state.summaries[VitalType.SKIN_TEMP_DELTA]

    LaunchedEffect(focusSection) {
        val target = focusSection ?: return@LaunchedEffect
        val index = when (target) {
            VitalFocusSection.HEART_RATE -> 2
            VitalFocusSection.STRESS -> 3
            VitalFocusSection.HRV -> 5
            VitalFocusSection.VITALS -> 0
        }
        listState.animateScrollToItem(index)
        onConsumeFocusSection()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
    ) {
        AuroraHeaderWash()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Vitals",
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.ink
                    )
                    Text(
                        text = "${bounds.formatLabel()} · Verified Health Connect biometrics",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkMuted
                    )
                }
            }

            item {
                RangeControlHeader(
                    rangeMode = rangeMode,
                    bounds = bounds,
                    onSelectMode = onSelectMode,
                    onShiftPeriod = onShiftPeriod,
                    onOpenCustomPicker = onOpenCustomPicker
                )
            }

            item {
                HeartRate24hChartCard(
                    data = state.heartRate24h,
                    hrZones = profileMetrics.hrZones
                )
            }

            item {
                val latestStress = state.stressSeries.lastOrNull { it.value != null }?.value?.roundToInt()
                val stressHeadline = latestStress?.let { score ->
                    when {
                        score <= 28 -> "Peace"
                        score <= 52 -> "Balanced"
                        score <= 74 -> "Moderate"
                        else -> "Elevated"
                    }
                } ?: Formatters.UNAVAILABLE
                SpectrumBarChartCard(
                    title = "Stress & recovery load",
                    headlineValue = stressHeadline,
                    deltaBadge = latestStress?.let { "Index $it/100" },
                    deltaPositive = (latestStress ?: 0) <= 52,
                    points = state.stressSeries,
                    valueFormatter = { v -> "${v.roundToInt()}" },
                    emptyHint = "Sync HRV or Resting HR in Health Connect to plot daily stress",
                    modifier = Modifier.testTag("vitals_stress_chart_card")
                )
            }

            item {
                VitalDetailCard(
                    title = "Resting Heart Rate",
                    icon = Icons.Rounded.MonitorHeart,
                    accent = AccentEmerald,
                    accentBg = c.emeraldBg,
                    summary = rhrSum,
                    valueText = Formatters.formatInt(rhrSum?.latestValue, " bpm"),
                    minMaxAvgText = if (rhrSum != null && rhrSum.sampleCount > 0) {
                        "Avg ${Formatters.formatInt(rhrSum.avgValue)} bpm (${rhrSum.sampleCount} reading(s))"
                    } else "No resting HR records found",
                    trendValues = state.restingHrSeries.mapNotNull { it.value }
                )
            }

            item {
                VitalDetailCard(
                    title = "HRV (RMSSD)",
                    icon = Icons.Rounded.GraphicEq,
                    accent = AccentHrv,
                    accentBg = c.hrvBg,
                    summary = hrvSum,
                    valueText = Formatters.formatDecimal(hrvSum?.latestValue, 0, " ms"),
                    minMaxAvgText = if (hrvSum != null && hrvSum.sampleCount > 0) {
                        "Min ${Formatters.formatDecimal(hrvSum.minValue, 0)} · Avg ${Formatters.formatDecimal(hrvSum.avgValue, 0)} · Max ${Formatters.formatDecimal(hrvSum.maxValue, 0)} ms"
                    } else "Unavailable unless written by Pebble Qore to Health Connect",
                    trendValues = state.hrvSeries.mapNotNull { it.value }
                )
            }

            item {
                VitalDetailCard(
                    title = "Blood Oxygen (SpO₂)",
                    icon = Icons.Rounded.WaterDrop,
                    accent = AccentSpO2,
                    accentBg = c.spo2Bg,
                    summary = spo2Sum,
                    valueText = Formatters.formatDecimal(spo2Sum?.latestValue, 0, "%"),
                    minMaxAvgText = if (spo2Sum != null && spo2Sum.sampleCount > 0) {
                        "Min ${Formatters.formatDecimal(spo2Sum.minValue, 0)}% · Avg ${Formatters.formatDecimal(spo2Sum.avgValue, 0)}%"
                    } else "No SpO₂ saturation records found",
                    trendValues = state.spo2Series.mapNotNull { it.value }
                )
            }

            item {
                val useBody = bodyTempSum != null && bodyTempSum.sampleCount > 0
                val chosen = if (useBody) bodyTempSum else skinDeltaSum
                val isDelta = !useBody && (skinDeltaSum?.sampleCount ?: 0) > 0
                VitalDetailCard(
                    title = if (isDelta) "Skin Temperature (Delta Δ)" else "Body Temperature",
                    icon = Icons.Rounded.Thermostat,
                    accent = AccentAmber,
                    accentBg = c.amberBg,
                    summary = chosen,
                    valueText = Formatters.formatTemperature(chosen?.latestValue, unitSystem, isDelta),
                    minMaxAvgText = when {
                        useBody -> "Absolute core/body reading · ${chosen?.sampleCount ?: 0} sample(s)"
                        isDelta -> "Relative skin temperature delta vs. baseline · ${chosen?.sampleCount ?: 0} sample(s)"
                        else -> "Neither body nor skin temperature written to Health Connect yet"
                    },
                    trendValues = state.tempSeries.mapNotNull { it.value }
                )
            }

            item {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    borderWidth = 1.dp,
                    elevation = 7.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Estimated HR Zones",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ink
                            )
                            Text(
                                text = "Tanaka formula for age $userAge · est. max ${profileMetrics.estimatedMaxHrBpm} bpm",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted
                            )
                        }
                        val zoneColors = listOf(AccentSteps, AccentEmerald, AccentAmber, AccentHeart, AccentHrv)
                        profileMetrics.hrZones.forEachIndexed { idx, zone ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(zoneColors[idx])
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Z${zone.zone} · ${zone.label}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.ink
                                    )
                                }
                                Text(
                                    text = "${zone.minBpm}–${zone.maxBpm} bpm",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.inkMuted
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
private fun VitalDetailCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    accentBg: Color,
    summary: VitalSummary?,
    valueText: String,
    minMaxAvgText: String,
    trendValues: List<Double>
) {
    val c = QoreTheme.colors
    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        borderWidth = 1.dp,
        elevation = 7.dp,
        accentTint = accent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accentBg)
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink
                        )
                        Text(
                            text = summary?.sourcePackage?.let { Formatters.formatSourceName(it) } ?: "No source",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted
                        )
                    }
                }
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (summary?.latestValue != null) c.ink else c.inkMuted
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            VitalTrendLine(values = trendValues, lineColor = accent)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = minMaxAvgText,
                style = MaterialTheme.typography.labelMedium,
                color = c.inkMuted
            )
        }
    }
}
