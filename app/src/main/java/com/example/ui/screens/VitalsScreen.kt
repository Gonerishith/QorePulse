package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DateRangeBounds
import com.example.data.model.Formatters
import com.example.data.model.ProfileMetrics
import com.example.data.model.RangeMode
import com.example.data.model.UnitSystem
import com.example.data.model.VitalDetailAnalyzer
import com.example.data.model.VitalDetailMetric
import com.example.data.model.VitalFocusSection
import com.example.data.model.VitalSummary
import com.example.data.model.VitalType
import com.example.ui.VitalsTabState
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.HeartRate24hChartCard
import com.example.ui.components.HrZonePetalPieCard
import com.example.ui.components.RangeControlHeader
import com.example.ui.components.SpectrumBarChartCard
import com.example.ui.components.StyledVitalSparkline
import com.example.ui.components.VitalChartStyle
import com.example.ui.components.rememberQoreHaptics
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
    onOpenCustomPicker: () -> Unit,
    onOpenVitalDetail: (VitalDetailMetric) -> Unit = {}
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val listState = rememberLazyListState()
    val rhrSum = state.summaries[VitalType.RESTING_HR]
    val hrvSum = state.summaries[VitalType.HRV_RMSSD]
    val spo2Sum = state.summaries[VitalType.SPO2]
    val bodyTempSum = state.summaries[VitalType.BODY_TEMP]
    val skinDeltaSum = state.summaries[VitalType.SKIN_TEMP_DELTA]
    val respSum = state.summaries[VitalType.RESPIRATORY_RATE]
    val vo2Sum = state.summaries[VitalType.VO2_MAX]
    val floorsSum = state.summaries[VitalType.FLOORS_CLIMBED]
    val weightSum = state.summaries[VitalType.WEIGHT]
    val bodyFatSum = state.summaries[VitalType.BODY_FAT]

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
                        text = "${bounds.formatLabel()} · Tap any vital for full graphs & zones",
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .testTag("vitals_card_heart_rate")
                        .clickable {
                            haptics.tick()
                            onOpenVitalDetail(VitalDetailMetric.HEART_RATE)
                        }
                ) {
                    HeartRate24hChartCard(
                        data = state.heartRate24h,
                        hrZones = profileMetrics.hrZones
                    )
                }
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .testTag("vitals_stress_chart_card")
                        .clickable {
                            haptics.tick()
                            onOpenVitalDetail(VitalDetailMetric.STRESS)
                        }
                ) {
                    SpectrumBarChartCard(
                        title = "Stress & recovery load",
                        headlineValue = stressHeadline,
                        deltaBadge = latestStress?.let { "Index $it/100" },
                        deltaPositive = (latestStress ?: 0) <= 52,
                        points = state.stressSeries,
                        valueFormatter = { v -> "${v.roundToInt()}" },
                        emptyHint = "Sync HRV or Resting HR in Health Connect to plot daily stress",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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
                    trendValues = state.restingHrSeries.mapNotNull { it.value },
                    chartStyle = VitalChartStyle.forMetric(VitalDetailMetric.RESTING_HR),
                    testTag = "vitals_card_resting_hr",
                    onClick = {
                        haptics.tick()
                        onOpenVitalDetail(VitalDetailMetric.RESTING_HR)
                    }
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
                    trendValues = state.hrvSeries.mapNotNull { it.value },
                    chartStyle = VitalChartStyle.forMetric(VitalDetailMetric.HRV_RMSSD),
                    testTag = "vitals_card_hrv",
                    onClick = {
                        haptics.tick()
                        onOpenVitalDetail(VitalDetailMetric.HRV_RMSSD)
                    }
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
                    trendValues = state.spo2Series.mapNotNull { it.value },
                    chartStyle = VitalChartStyle.forMetric(VitalDetailMetric.SPO2),
                    testTag = "vitals_card_spo2",
                    onClick = {
                        haptics.tick()
                        onOpenVitalDetail(VitalDetailMetric.SPO2)
                    }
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
                    trendValues = state.tempSeries.mapNotNull { it.value },
                    chartStyle = VitalChartStyle.forMetric(VitalDetailMetric.TEMPERATURE),
                    testTag = "vitals_card_temperature",
                    onClick = {
                        haptics.tick()
                        onOpenVitalDetail(VitalDetailMetric.TEMPERATURE)
                    }
                )
            }

            item {
                VitalDetailCard(
                    title = "Respiratory Rate",
                    icon = Icons.Rounded.Air,
                    accent = AccentSpO2,
                    accentBg = c.spo2Bg,
                    summary = respSum,
                    valueText = Formatters.formatDecimal(respSum?.latestValue, 1, " brpm"),
                    minMaxAvgText = if (respSum != null && respSum.sampleCount > 0) {
                        "Min ${Formatters.formatDecimal(respSum.minValue, 1)} · Avg ${Formatters.formatDecimal(respSum.avgValue, 1)} · Max ${Formatters.formatDecimal(respSum.maxValue, 1)}"
                    } else "No respiratory rate records found yet",
                    trendValues = state.respiratorySeries.mapNotNull { it.value },
                    chartStyle = VitalChartStyle.forMetric(VitalDetailMetric.RESPIRATORY_RATE),
                    testTag = "vitals_card_respiratory",
                    onClick = {
                        haptics.tick()
                        onOpenVitalDetail(VitalDetailMetric.RESPIRATORY_RATE)
                    }
                )
            }

            item {
                VitalDetailCard(
                    title = "VO₂ Max",
                    icon = Icons.Rounded.DirectionsRun,
                    accent = AccentEmerald,
                    accentBg = c.emeraldBg,
                    summary = vo2Sum,
                    valueText = Formatters.formatDecimal(vo2Sum?.latestValue, 1),
                    minMaxAvgText = if (vo2Sum != null && vo2Sum.sampleCount > 0) {
                        "Avg ${Formatters.formatDecimal(vo2Sum.avgValue, 1)} mL/kg/min (${vo2Sum.sampleCount} reading(s))"
                    } else "No VO₂ Max records synced yet",
                    trendValues = state.vo2MaxSeries.mapNotNull { it.value },
                    chartStyle = VitalChartStyle.forMetric(VitalDetailMetric.VO2_MAX),
                    testTag = "vitals_card_vo2max",
                    onClick = {
                        haptics.tick()
                        onOpenVitalDetail(VitalDetailMetric.VO2_MAX)
                    }
                )
            }

            item {
                VitalDetailCard(
                    title = "Floors Climbed",
                    icon = Icons.Rounded.Stairs,
                    accent = AccentSteps,
                    accentBg = c.stepsBg,
                    summary = floorsSum,
                    valueText = Formatters.formatInt(floorsSum?.latestValue, " fl"),
                    minMaxAvgText = if (floorsSum != null && floorsSum.sampleCount > 0) {
                        "Avg ${Formatters.formatDecimal(floorsSum.avgValue, 1)} · Max ${Formatters.formatInt(floorsSum.maxValue)} fl"
                    } else "No floors climbed records synced yet",
                    trendValues = state.floorsSeries.mapNotNull { it.value },
                    chartStyle = VitalChartStyle.forMetric(VitalDetailMetric.FLOORS_CLIMBED),
                    testTag = "vitals_card_floors",
                    onClick = {
                        haptics.tick()
                        onOpenVitalDetail(VitalDetailMetric.FLOORS_CLIMBED)
                    }
                )
            }

            item {
                VitalDetailCard(
                    title = "Weight",
                    icon = Icons.Rounded.MonitorWeight,
                    accent = AccentSteps,
                    accentBg = c.stepsBg,
                    summary = weightSum,
                    valueText = VitalDetailAnalyzer.formatValue(VitalDetailMetric.WEIGHT, weightSum?.latestValue, unitSystem),
                    minMaxAvgText = if (weightSum != null && weightSum.sampleCount > 0) {
                        "Min ${VitalDetailAnalyzer.formatValue(VitalDetailMetric.WEIGHT, weightSum.minValue, unitSystem)} · Max ${VitalDetailAnalyzer.formatValue(VitalDetailMetric.WEIGHT, weightSum.maxValue, unitSystem)}"
                    } else "No weight entries synced yet",
                    trendValues = state.weightSeries.mapNotNull { it.value },
                    chartStyle = VitalChartStyle.forMetric(VitalDetailMetric.WEIGHT),
                    testTag = "vitals_card_weight",
                    onClick = {
                        haptics.tick()
                        onOpenVitalDetail(VitalDetailMetric.WEIGHT)
                    }
                )
            }

            item {
                VitalDetailCard(
                    title = "Body Fat",
                    icon = Icons.Rounded.Percent,
                    accent = AccentAmber,
                    accentBg = c.amberBg,
                    summary = bodyFatSum,
                    valueText = Formatters.formatDecimal(bodyFatSum?.latestValue, 1, "%"),
                    minMaxAvgText = if (bodyFatSum != null && bodyFatSum.sampleCount > 0) {
                        "Min ${Formatters.formatDecimal(bodyFatSum.minValue, 1)}% · Max ${Formatters.formatDecimal(bodyFatSum.maxValue, 1)}%"
                    } else "No body fat percentage records synced yet",
                    trendValues = state.bodyFatSeries.mapNotNull { it.value },
                    chartStyle = VitalChartStyle.forMetric(VitalDetailMetric.BODY_FAT),
                    testTag = "vitals_card_body_fat",
                    onClick = {
                        haptics.tick()
                        onOpenVitalDetail(VitalDetailMetric.BODY_FAT)
                    }
                )
            }

            item {
                HrZonePetalPieCard(
                    userAge = userAge,
                    profileMetrics = profileMetrics,
                    heartRateSamples = state.heartRateSamples
                )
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
    trendValues: List<Double>,
    chartStyle: VitalChartStyle,
    testTag: String,
    onClick: () -> Unit
) {
    val c = QoreTheme.colors
    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        borderWidth = 1.dp,
        elevation = 7.dp,
        accentTint = accent,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .testTag(testTag)
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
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
                            .background(accentBg)
                    ) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = summary?.sourcePackage?.let { Formatters.formatSourceName(it) } ?: "Tap to inspect",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (summary?.latestValue != null) c.ink else c.inkMuted
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open $title details",
                        tint = c.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            StyledVitalSparkline(
                values = trendValues,
                lineColor = accent,
                style = chartStyle
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = minMaxAvgText,
                style = MaterialTheme.typography.labelMedium,
                color = c.inkMuted
            )
        }
    }
}
