package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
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
import com.example.data.model.MetricSeriesPoint
import com.example.data.model.RangeMode
import com.example.data.model.UnitSystem
import com.example.data.model.VitalDetailAnalyzer
import com.example.data.model.VitalDetailMetric
import com.example.data.model.VitalDetailUiState
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.HeartRate24hChartCard
import com.example.ui.components.StyledVitalChartCanvas
import com.example.ui.components.VitalChartStyle
import com.example.ui.components.VitalCurvedDateHeader
import com.example.ui.components.VitalDistributionCard
import com.example.ui.components.rememberQoreHaptics
import com.example.data.model.ProfileAnalyzer
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentHrv
import com.example.ui.theme.AccentSpO2
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Full drill-down detail screen for every vital metric:
 *  - Streamlined frosted glass Weekly / Monthly curved date header (no redundant top title bar)
 *  - Compact metric & latest reading hero card + source chip
 *  - Interactive styled monitoring graph (tap any point to inspect exact value & time)
 *  - Average / Lowest / Highest summary row
 *  - Last 7 days trend graph
 *  - Low / Medium / Good / Excellent distribution Pie/Donut chart with percentages & legend
 *  - Recent timestamped readings log
 */
@Composable
fun VitalDetailScreen(
    state: VitalDetailUiState,
    unitSystem: UnitSystem,
    onBack: () -> Unit,
    onSelectRangeMode: (RangeMode) -> Unit,
    onSelectAnchorDate: (LocalDate) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onShiftPeriod: (Boolean) -> Unit = {},
    onRefreshToday: (Boolean) -> Unit = {}
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val accent = vitalAccentColor(state.metric)
    val icon = vitalIconFor(state.metric)
    val isHeartRate = state.metric == VitalDetailMetric.HEART_RATE
    val isDailyHeartRate = isHeartRate && state.rangeMode == RangeMode.DAY && state.heartRate24h != null
    val defaultHrZones = remember { ProfileAnalyzer.calculate(com.example.data.prefs.UserProfile()).hrZones }
    val displayTitle = if (state.metric == VitalDetailMetric.TEMPERATURE && state.isTemperatureDelta) {
        "Skin Temperature (Δ)"
    } else {
        state.metric.title
    }

    // Visible-screen 60s refresh ticker ONLY while viewing Today's Heart Rate (no background polling)
    LaunchedEffect(isDailyHeartRate, state.isToday) {
        if (isDailyHeartRate && state.isToday) {
            while (true) {
                delay(60_000L)
                onRefreshToday(false)
            }
        }
    }

    // Refresh Today's Heart Rate immediately whenever returning to foreground while screen is open
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, isDailyHeartRate, state.isToday) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && isDailyHeartRate && state.isToday) {
                onRefreshToday(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler {
        haptics.tick()
        onBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
    ) {
        AuroraHeaderWash()

        Column(modifier = Modifier.fillMaxSize()) {
            VitalCurvedDateHeader(
                rangeMode = state.rangeMode,
                anchorDate = state.bounds.end,
                onBack = onBack,
                onSelectRangeMode = onSelectRangeMode,
                onSelectAnchorDate = onSelectAnchorDate,
                today = state.today,
                preferDayModeOnDateSelect = isHeartRate
            )

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 116.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {

            // Permission / Health Connect unavailable notice for Heart Rate
            if (isHeartRate && state.hcStatusMessage != null) {
                item {
                    Surface(
                        color = AccentAmber.copy(alpha = if (c.isDark) 0.16f else 0.12f),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.42f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hr_permission_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = AccentAmber,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = state.hcStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink
                            )
                        }
                    }
                }
            }

            // Hero Latest Reading Card
            item {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    elevation = 7.dp,
                    accentTint = accent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = if (c.isDark) 0.22f else 0.14f))
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = if (isDailyHeartRate) {
                                        if (state.isToday) "Latest Heart Rate · Today" else "Last Reading · ${state.bounds.formatLabel()}"
                                    } else {
                                        displayTitle
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = VitalDetailAnalyzer.formatValue(
                                    state.metric,
                                    state.latestValue,
                                    unitSystem,
                                    state.isTemperatureDelta
                                ),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (state.latestValue != null) c.ink else c.inkMuted,
                                modifier = Modifier.testTag("vital_detail_latest_value")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = when {
                                    state.latestTimestampLabel != null && isDailyHeartRate && state.isToday ->
                                        "Recorded at ${state.latestTimestampLabel}" +
                                            (state.lastRefreshedLabel?.let { " · Synced $it" } ?: "")
                                    state.latestTimestampLabel != null && isDailyHeartRate ->
                                        "Recorded at ${state.latestTimestampLabel} · Historical day"
                                    state.latestTimestampLabel != null -> state.latestTimestampLabel
                                    isDailyHeartRate && state.isFutureDate ->
                                        "No data available for a future date"
                                    isDailyHeartRate && state.isToday ->
                                        "No heart rate readings recorded yet today"
                                    isDailyHeartRate ->
                                        "No heart rate readings stored for ${state.bounds.formatLabel()}"
                                    else -> "Sync Health Connect or wear your band to log readings"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted
                            )
                        }
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = accent.copy(alpha = if (c.isDark) 0.22f else 0.14f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = state.sourceLabel ?: "${state.sampleCount} pts",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            if (isDailyHeartRate && !state.isToday) {
                                Surface(
                                    color = c.activePill,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .testTag("hr_jump_today_btn")
                                        .clickable {
                                            haptics.tick()
                                            onSelectAnchorDate(state.today)
                                            onSelectRangeMode(RangeMode.DAY)
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Today,
                                            contentDescription = "Jump to today",
                                            tint = c.onActivePill,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "Today",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = c.onActivePill
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Primary Range Monitoring Graph (Minute-level intraday chart for Daily Heart Rate)
            item {
                if (isDailyHeartRate && state.heartRate24h != null) {
                    HeartRate24hChartCard(
                        data = state.heartRate24h,
                        hrZones = defaultHrZones,
                        onRefresh = if (state.isToday) { { onRefreshToday(true) } } else null,
                        isRefreshing = state.isRefreshing,
                        modifier = Modifier.testTag("vital_detail_main_chart")
                    )
                } else {
                    InteractiveVitalChartCard(
                        title = "${state.rangeMode.label} Monitoring Graph",
                        subtitle = "${state.bounds.formatLabel()} · ${state.sampleCount} reading(s)",
                        points = state.chartPoints,
                        accent = accent,
                        metric = state.metric,
                        unitSystem = unitSystem,
                        isTemperatureDelta = state.isTemperatureDelta,
                        emptyText = "No ${state.metric.shortLabel} data logged for this ${state.rangeMode.label.lowercase()}",
                        modifier = Modifier.testTag("vital_detail_main_chart")
                    )
                }
            }

            // Average / Lowest / Highest Stat Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VitalStatMiniCard(
                        label = "Average",
                        value = VitalDetailAnalyzer.formatValue(state.metric, state.avgValue, unitSystem, state.isTemperatureDelta),
                        icon = Icons.Rounded.Equalizer,
                        accent = accent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vital_detail_stat_avg")
                    )
                    VitalStatMiniCard(
                        label = "Lowest",
                        value = VitalDetailAnalyzer.formatValue(state.metric, state.minValue, unitSystem, state.isTemperatureDelta),
                        icon = Icons.Rounded.ArrowDownward,
                        accent = AccentSpO2,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vital_detail_stat_min")
                    )
                    VitalStatMiniCard(
                        label = "Highest",
                        value = VitalDetailAnalyzer.formatValue(state.metric, state.maxValue, unitSystem, state.isTemperatureDelta),
                        icon = Icons.Rounded.ArrowUpward,
                        accent = AccentHeart,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vital_detail_stat_max")
                    )
                }
            }

            // Last 7 Days Trend Card
            item {
                InteractiveVitalChartCard(
                    title = "Last 7 Days Trend",
                    subtitle = "Trailing 7-day rolling daily averages",
                    points = state.last7DaysPoints,
                    accent = accent,
                    metric = state.metric,
                    unitSystem = unitSystem,
                    isTemperatureDelta = state.isTemperatureDelta,
                    emptyText = "No ${state.metric.shortLabel} readings in the last 7 days",
                    modifier = Modifier.testTag("vital_detail_7day_chart")
                )
            }

            // Matched Radial / Pie Distribution Diagram: Low / Medium / Good / Excellent
            item {
                VitalDistributionCard(
                    metric = state.metric,
                    metricTitle = displayTitle,
                    accent = accent,
                    totalSamples = state.sampleCount,
                    slices = state.tierSlices,
                    modifier = Modifier.testTag("vital_detail_pie_card")
                )
            }

            // Recorded Timestamped Readings List
            if (isDailyHeartRate) {
                item(key = "hr_readings_header") {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        elevation = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hr_readings_header_card")
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (state.isToday) "Today's Readings" else "Recorded Readings",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = c.ink
                                )
                                Text(
                                    text = "${state.recentReadings.size} total",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (state.isToday) AccentEmerald else c.inkMuted
                                )
                            }
                            Text(
                                text = if (state.recentReadings.isEmpty()) {
                                    if (state.isToday) {
                                        "No heart rate readings recorded yet today."
                                    } else {
                                        "No readings stored for ${state.bounds.formatLabel()}."
                                    }
                                } else {
                                    "Chronological order · Actual local measurement timestamps"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted
                            )
                        }
                    }
                }
                items(
                    items = state.recentReadings,
                    key = { row -> "${row.id}_${row.timestampMillis}" }
                ) { row ->
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(0.5.dp, c.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hr_reading_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = row.timeLabel,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = c.ink
                                )
                                Text(
                                    text = row.sourceLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkMuted
                                )
                            }
                            Text(
                                text = row.formattedValue,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = accent
                            )
                        }
                    }
                }
            } else {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        elevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recorded Readings",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = c.ink
                                )
                                Text(
                                    text = "${state.recentReadings.size} shown",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkMuted
                                )
                            }

                            if (state.recentReadings.isEmpty()) {
                                Text(
                                    text = "No readings stored for this period yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkMuted
                                )
                            } else {
                                state.recentReadings.forEach { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(c.cardSubtle)
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = row.timeLabel,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = c.ink
                                            )
                                            Text(
                                                text = row.sourceLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.inkMuted
                                            )
                                        }
                                        Text(
                                            text = row.formattedValue,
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
        }
    }
}

@Composable
private fun VitalStatMiniCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    FrostedGlassSurface(
        shape = RoundedCornerShape(20.dp),
        elevation = 5.dp,
        accentTint = accent,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted,
                    maxLines = 1
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = if (value == Formatters.UNAVAILABLE) c.inkMuted else c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InteractiveVitalChartCard(
    title: String,
    subtitle: String,
    points: List<MetricSeriesPoint>,
    accent: Color,
    metric: VitalDetailMetric,
    unitSystem: UnitSystem,
    isTemperatureDelta: Boolean,
    emptyText: String,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val chartStyle = remember(metric) { VitalChartStyle.forMetric(metric) }
    val nonNull = remember(points) { points.mapNotNull { it.value } }
    var selectedIdx by remember(points) { mutableIntStateOf(-1) }
    val activePoint = selectedIdx.takeIf { it in points.indices }?.let { points[it] }

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        elevation = 6.dp,
        accentTint = accent,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.ink
                    )
                    Text(
                        text = subtitle,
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
                                VitalDetailAnalyzer.formatValue(metric, activePoint.value, unitSystem, isTemperatureDelta)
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

            Spacer(modifier = Modifier.height(14.dp))

            if (nonNull.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(144.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.cardSubtle)
                        .padding(16.dp)
                ) {
                    Text(
                        text = emptyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(178.dp)
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                if (points.isEmpty()) return@detectTapGestures
                                val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val idx = (frac * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                                selectedIdx = if (selectedIdx == idx) -1 else idx
                            }
                        }
                ) {
                    StyledVitalChartCanvas(
                        points = points,
                        accent = accent,
                        style = chartStyle,
                        selectedIndex = selectedIdx,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                // Compact axis labels (evenly thinned for dense Month/Day charts)
                val step = when {
                    points.size <= 8 -> 1
                    points.size <= 14 -> 2
                    points.size <= 25 -> 4
                    else -> 6
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    points.forEachIndexed { idx, pt ->
                        if (idx % step == 0 || idx == points.lastIndex) {
                            Text(
                                text = pt.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (selectedIdx == idx) accent else c.inkMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}


internal fun vitalAccentColor(metric: VitalDetailMetric): Color = when (metric) {
    VitalDetailMetric.HEART_RATE -> AccentHeart
    VitalDetailMetric.RESTING_HR -> AccentEmerald
    VitalDetailMetric.HRV_RMSSD -> AccentHrv
    VitalDetailMetric.SPO2 -> AccentSpO2
    VitalDetailMetric.TEMPERATURE -> AccentAmber
    VitalDetailMetric.STRESS -> AccentHrv
    VitalDetailMetric.RESPIRATORY_RATE -> AccentSpO2
    VitalDetailMetric.VO2_MAX -> AccentEmerald
    VitalDetailMetric.FLOORS_CLIMBED -> AccentSteps
    VitalDetailMetric.WEIGHT -> AccentSteps
    VitalDetailMetric.BODY_FAT -> AccentAmber
}

internal fun vitalIconFor(metric: VitalDetailMetric): ImageVector = when (metric) {
    VitalDetailMetric.HEART_RATE -> Icons.Rounded.Favorite
    VitalDetailMetric.RESTING_HR -> Icons.Rounded.MonitorHeart
    VitalDetailMetric.HRV_RMSSD -> Icons.Rounded.GraphicEq
    VitalDetailMetric.SPO2 -> Icons.Rounded.WaterDrop
    VitalDetailMetric.TEMPERATURE -> Icons.Rounded.Thermostat
    VitalDetailMetric.STRESS -> Icons.Rounded.Psychology
    VitalDetailMetric.RESPIRATORY_RATE -> Icons.Rounded.Air
    VitalDetailMetric.VO2_MAX -> Icons.Rounded.DirectionsRun
    VitalDetailMetric.FLOORS_CLIMBED -> Icons.Rounded.Stairs
    VitalDetailMetric.WEIGHT -> Icons.Rounded.MonitorWeight
    VitalDetailMetric.BODY_FAT -> Icons.Rounded.Percent
}
