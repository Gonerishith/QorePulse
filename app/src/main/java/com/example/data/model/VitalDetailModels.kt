package com.example.data.model

import com.example.data.db.VitalSampleEntity
import com.example.data.repository.HealthRepository
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Every vital metric available for full drill-down monitoring in the Vitals tab.
 */
enum class VitalDetailMetric(
    val title: String,
    val shortLabel: String,
    val description: String,
    val vitalType: VitalType?
) {
    HEART_RATE(
        title = "Heart Rate",
        shortLabel = "HR",
        description = "Continuous beats-per-minute monitoring and zone distribution",
        vitalType = VitalType.HEART_RATE
    ),
    RESTING_HR(
        title = "Resting Heart Rate",
        shortLabel = "RHR",
        description = "Lowest steady-state heart rate measured at rest",
        vitalType = VitalType.RESTING_HR
    ),
    HRV_RMSSD(
        title = "HRV (RMSSD)",
        shortLabel = "HRV",
        description = "Heart rate variability reflecting autonomic nervous system recovery",
        vitalType = VitalType.HRV_RMSSD
    ),
    SPO2(
        title = "Blood Oxygen (SpO₂)",
        shortLabel = "SpO₂",
        description = "Peripheral blood oxygen saturation percentage",
        vitalType = VitalType.SPO2
    ),
    TEMPERATURE(
        title = "Body Temperature",
        shortLabel = "Temp",
        description = "Core body temperature or relative skin temperature delta",
        vitalType = VitalType.BODY_TEMP
    ),
    STRESS(
        title = "Stress & Load",
        shortLabel = "Stress",
        description = "Daily physiological load derived from HRV and Resting HR",
        vitalType = null
    ),
    RESPIRATORY_RATE(
        title = "Respiratory Rate",
        shortLabel = "Resp",
        description = "Breaths per minute tracked during rest and sleep",
        vitalType = VitalType.RESPIRATORY_RATE
    ),
    VO2_MAX(
        title = "VO₂ Max",
        shortLabel = "VO₂",
        description = "Estimated cardiorespiratory aerobic fitness capacity",
        vitalType = VitalType.VO2_MAX
    ),
    FLOORS_CLIMBED(
        title = "Floors Climbed",
        shortLabel = "Floors",
        description = "Vertical elevation flights climbed per day",
        vitalType = VitalType.FLOORS_CLIMBED
    ),
    WEIGHT(
        title = "Weight",
        shortLabel = "Weight",
        description = "Logged body weight trend over time",
        vitalType = VitalType.WEIGHT
    ),
    BODY_FAT(
        title = "Body Fat",
        shortLabel = "Body Fat",
        description = "Estimated body fat percentage readings",
        vitalType = VitalType.BODY_FAT
    )
}

enum class VitalTier(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    GOOD("Good"),
    EXCELLENT("Excellent")
}

data class VitalTierSlice(
    val tier: VitalTier,
    val count: Int,
    val share: Float,
    val rangeHint: String
)

data class VitalReadingRow(
    val id: String,
    val value: Double,
    val formattedValue: String,
    val dateIso: String,
    val timeLabel: String,
    val sourceLabel: String,
    val timestampMillis: Long = 0L
)

data class VitalDetailUiState(
    val metric: VitalDetailMetric = VitalDetailMetric.HRV_RMSSD,
    val isTemperatureDelta: Boolean = false,
    val rangeMode: RangeMode = RangeMode.WEEK,
    val bounds: DateRangeBounds = DateRangeBounds(LocalDate.now().minusDays(6), LocalDate.now()),
    val latestValue: Double? = null,
    val latestTimestampLabel: String? = null,
    val sourceLabel: String? = null,
    val avgValue: Double? = null,
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val sampleCount: Int = 0,
    val chartPoints: List<MetricSeriesPoint> = emptyList(),
    val last7DaysPoints: List<MetricSeriesPoint> = emptyList(),
    val tierSlices: List<VitalTierSlice> = emptyList(),
    val recentReadings: List<VitalReadingRow> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val isToday: Boolean = false,
    val isFutureDate: Boolean = false,
    val heartRate24h: HeartRate24hData? = null,
    val hcStatusMessage: String? = null,
    val isRefreshing: Boolean = false,
    val lastRefreshedLabel: String? = null
)

object VitalDetailAnalyzer {

    fun boundsFor(mode: RangeMode, anchor: LocalDate): DateRangeBounds = when (mode) {
        RangeMode.DAY -> DateRangeBounds(anchor, anchor)
        RangeMode.WEEK -> DateRangeBounds(anchor.minusDays(6), anchor)
        RangeMode.MONTH -> {
            val ym = YearMonth.from(anchor)
            DateRangeBounds(ym.atDay(1), ym.atEndOfMonth())
        }
        RangeMode.YEAR -> DateRangeBounds(
            LocalDate.of(anchor.year, 1, 1),
            LocalDate.of(anchor.year, 12, 31)
        )
        RangeMode.CUSTOM -> DateRangeBounds(anchor.minusDays(6), anchor)
    }

    fun formatValue(
        metric: VitalDetailMetric,
        value: Double?,
        unitSystem: UnitSystem,
        isTemperatureDelta: Boolean = false
    ): String {
        if (value == null) return Formatters.UNAVAILABLE
        return when (metric) {
            VitalDetailMetric.HEART_RATE,
            VitalDetailMetric.RESTING_HR -> Formatters.formatInt(value, " bpm")
            VitalDetailMetric.HRV_RMSSD -> Formatters.formatDecimal(value, 1, " ms")
            VitalDetailMetric.SPO2 -> Formatters.formatDecimal(value, 0, "%")
            VitalDetailMetric.TEMPERATURE -> Formatters.formatTemperature(value, unitSystem, isTemperatureDelta)
            VitalDetailMetric.STRESS -> "${value.roundToInt()}/100"
            VitalDetailMetric.RESPIRATORY_RATE -> Formatters.formatDecimal(value, 1, " brpm")
            VitalDetailMetric.VO2_MAX -> Formatters.formatDecimal(value, 1, " mL/kg")
            VitalDetailMetric.FLOORS_CLIMBED -> Formatters.formatInt(value, " fl")
            VitalDetailMetric.WEIGHT -> if (unitSystem == UnitSystem.IMPERIAL) {
                "%.1f lb".format(value * 2.2046226)
            } else {
                "%.1f kg".format(value)
            }
            VitalDetailMetric.BODY_FAT -> Formatters.formatDecimal(value, 1, "%")
        }
    }

    fun compute(
        metric: VitalDetailMetric,
        rangeMode: RangeMode,
        bounds: DateRangeBounds,
        today: LocalDate,
        periodSamples: List<VitalSampleEntity>,
        last7DaysSamples: List<VitalSampleEntity>,
        unitSystem: UnitSystem,
        isTemperatureDelta: Boolean = false,
        zone: ZoneId = ZoneId.systemDefault(),
        restingHrSamples: List<VitalSampleEntity> = emptyList(),
        hcStatusMessage: String? = null,
        isRefreshing: Boolean = false,
        lastRefreshedLabel: String? = null
    ): VitalDetailUiState {
        val isDailyHeartRate = metric == VitalDetailMetric.HEART_RATE && rangeMode == RangeMode.DAY
        val isFuture = bounds.start.isAfter(today)
        val isTodaySelected = rangeMode == RangeMode.DAY && bounds.start == today

        val dedupedPeriod = HealthRepository.deduplicateVitalSamples(periodSamples)
        val dedupedLast7 = HealthRepository.deduplicateVitalSamples(last7DaysSamples)

        // Exact local-timezone day filtering protects midnight and DST transitions (23h / 25h days)
        val sortedPeriod = when {
            isFuture -> emptyList()
            isDailyHeartRate -> {
                val dayStartMs = bounds.start.atStartOfDay(zone).toInstant().toEpochMilli()
                val dayEndMs = bounds.start.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                dedupedPeriod
                    .filter { it.timestampMillis in dayStartMs until dayEndMs }
                    .sortedBy { it.timestampMillis }
            }
            else -> dedupedPeriod.sortedBy { it.timestampMillis }
        }

        val values = sortedPeriod.map { it.value }
        val latest = sortedPeriod.lastOrNull()
        val timeFmt = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())
        val dailyHrTimeFmt = DateTimeFormatter.ofPattern("h:mm:ss a", Locale.getDefault())
        val shortTimeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

        val hr24hData = if (isDailyHeartRate) {
            HealthRepository.buildHeartRate24h(
                hrSamples = dedupedPeriod,
                restingHrSamples = restingHrSamples,
                preferredDate = bounds.start,
                zoneId = zone,
                allowFallbackToLatestDay = false,
                minuteResolution = true,
                today = today
            )
        } else null

        val chartPoints = buildRangeSeries(
            samples = sortedPeriod,
            mode = rangeMode,
            bounds = bounds,
            zone = zone
        )

        val last7Bounds = DateRangeBounds(today.minusDays(6), today)
        val last7Points = buildRangeSeries(
            samples = dedupedLast7,
            mode = RangeMode.WEEK,
            bounds = last7Bounds,
            zone = zone
        )

        val tierSlices = buildTierSlices(
            metric = metric,
            values = values,
            isTemperatureDelta = isTemperatureDelta
        )

        val recentRows = if (isDailyHeartRate) {
            // Daily Heart Rate: chronological ascending order, exact local timestamp with seconds, no truncation
            sortedPeriod.map { s ->
                val localDt = Instant.ofEpochMilli(s.timestampMillis).atZone(zone)
                VitalReadingRow(
                    id = s.sampleId,
                    value = s.value,
                    formattedValue = formatValue(metric, s.value, unitSystem, isTemperatureDelta),
                    dateIso = localDt.toLocalDate().toString(),
                    timeLabel = localDt.format(dailyHrTimeFmt),
                    sourceLabel = Formatters.formatSourceName(s.sourcePackage),
                    timestampMillis = s.timestampMillis
                )
            }
        } else {
            sortedPeriod
                .asReversed()
                .take(40)
                .map { s ->
                    val localDt = Instant.ofEpochMilli(s.timestampMillis).atZone(zone)
                    VitalReadingRow(
                        id = s.sampleId,
                        value = s.value,
                        formattedValue = formatValue(metric, s.value, unitSystem, isTemperatureDelta),
                        dateIso = s.dateIso,
                        timeLabel = localDt.format(if (rangeMode == RangeMode.DAY) shortTimeFmt else timeFmt),
                        sourceLabel = Formatters.formatSourceName(s.sourcePackage),
                        timestampMillis = s.timestampMillis
                    )
                }
        }

        val latestLabelFmt = if (isDailyHeartRate) dailyHrTimeFmt else timeFmt
        return VitalDetailUiState(
            metric = metric,
            isTemperatureDelta = isTemperatureDelta,
            rangeMode = rangeMode,
            bounds = bounds,
            latestValue = latest?.value,
            latestTimestampLabel = latest?.let {
                Instant.ofEpochMilli(it.timestampMillis).atZone(zone).format(latestLabelFmt)
            },
            sourceLabel = latest?.sourcePackage?.let { Formatters.formatSourceName(it) },
            avgValue = if (values.isNotEmpty()) values.average() else null,
            minValue = values.minOrNull(),
            maxValue = values.maxOrNull(),
            sampleCount = values.size,
            chartPoints = chartPoints,
            last7DaysPoints = last7Points,
            tierSlices = tierSlices,
            recentReadings = recentRows,
            today = today,
            isToday = isTodaySelected,
            isFutureDate = isFuture,
            heartRate24h = hr24hData,
            hcStatusMessage = hcStatusMessage,
            isRefreshing = isRefreshing,
            lastRefreshedLabel = lastRefreshedLabel
        )
    }

    /**
     * Synthesizes daily stress score sample entities from stored HRV & Resting HR readings.
     */
    fun buildStressSamples(
        hrvSamples: List<VitalSampleEntity>,
        rhrSamples: List<VitalSampleEntity>
    ): List<VitalSampleEntity> {
        val avgHrv = hrvSamples.takeIf { it.isNotEmpty() }?.map { it.value }?.average()
        val avgRhr = rhrSamples.takeIf { it.isNotEmpty() }?.map { it.value }?.average()
        val hrvByDay = hrvSamples.groupBy { it.dateIso }
        val rhrByDay = rhrSamples.groupBy { it.dateIso }
        val days = (hrvByDay.keys + rhrByDay.keys).toSortedSet()

        return days.mapNotNull { iso ->
            val dayHrv = hrvByDay[iso]?.map { it.value }?.average()
            val dayRhr = rhrByDay[iso]?.map { it.value }?.average()
            val score = ReadinessAnalyzer.computeDailyStressScore(dayHrv, avgHrv, dayRhr, avgRhr)
                ?: return@mapNotNull null
            val rep = rhrByDay[iso]?.lastOrNull() ?: hrvByDay[iso]?.lastOrNull()
                ?: return@mapNotNull null
            VitalSampleEntity(
                sampleId = "stress_$iso",
                metricType = "STRESS",
                dateIso = iso,
                timestampMillis = rep.timestampMillis,
                value = score.toDouble(),
                unit = "score",
                sourcePackage = rep.sourcePackage
            )
        }
    }

    private fun buildRangeSeries(
        samples: List<VitalSampleEntity>,
        mode: RangeMode,
        bounds: DateRangeBounds,
        zone: ZoneId
    ): List<MetricSeriesPoint> {
        return when (mode) {
            RangeMode.DAY -> {
                val byHour = samples.groupBy {
                    Instant.ofEpochMilli(it.timestampMillis).atZone(zone).hour
                }
                (0..23).map { hour ->
                    val bucket = byHour[hour]
                    val avg = bucket?.takeIf { it.isNotEmpty() }?.map { it.value }?.average()
                    MetricSeriesPoint(
                        key = "h_$hour",
                        label = when (hour) {
                            0 -> "12a"
                            6 -> "6a"
                            12 -> "12p"
                            18 -> "6p"
                            else -> "$hour"
                        },
                        subLabel = "%02d:00".format(hour),
                        value = avg,
                        date = bounds.start
                    )
                }
            }
            RangeMode.WEEK -> {
                val byDay = samples.groupBy { it.dateIso }
                val days = ChronoUnit.DAYS.between(bounds.start, bounds.end).toInt().coerceIn(0, 13)
                (0..days).map { offset ->
                    val d = bounds.start.plusDays(offset.toLong())
                    val iso = d.toString()
                    val avg = byDay[iso]?.takeIf { it.isNotEmpty() }?.map { it.value }?.average()
                    MetricSeriesPoint(
                        key = "d_$iso",
                        label = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                        subLabel = d.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())),
                        value = avg,
                        date = d
                    )
                }
            }
            RangeMode.MONTH -> {
                val byDay = samples.groupBy { it.dateIso }
                val days = ChronoUnit.DAYS.between(bounds.start, bounds.end).toInt().coerceIn(0, 31)
                (0..days).map { offset ->
                    val d = bounds.start.plusDays(offset.toLong())
                    val iso = d.toString()
                    val avg = byDay[iso]?.takeIf { it.isNotEmpty() }?.map { it.value }?.average()
                    MetricSeriesPoint(
                        key = "m_$iso",
                        label = d.dayOfMonth.toString(),
                        subLabel = d.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())),
                        value = avg,
                        date = d
                    )
                }
            }
            RangeMode.YEAR -> {
                val byMonth = samples.groupBy { s ->
                    runCatching { LocalDate.parse(s.dateIso).monthValue }.getOrNull() ?: 1
                }
                (1..12).map { month ->
                    val d = LocalDate.of(bounds.start.year, month, 1)
                    val avg = byMonth[month]?.takeIf { it.isNotEmpty() }?.map { it.value }?.average()
                    MetricSeriesPoint(
                        key = "y_${bounds.start.year}_$month",
                        label = d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3),
                        subLabel = d.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())),
                        value = avg,
                        date = d
                    )
                }
            }
            RangeMode.CUSTOM -> {
                val byDay = samples.groupBy { it.dateIso }
                val days = ChronoUnit.DAYS.between(bounds.start, bounds.end).toInt().coerceIn(0, 62)
                (0..days).map { offset ->
                    val d = bounds.start.plusDays(offset.toLong())
                    val iso = d.toString()
                    val avg = byDay[iso]?.takeIf { it.isNotEmpty() }?.map { it.value }?.average()
                    MetricSeriesPoint(
                        key = "c_$iso",
                        label = d.dayOfMonth.toString(),
                        subLabel = d.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())),
                        value = avg,
                        date = d
                    )
                }
            }
        }
    }

    private fun buildTierSlices(
        metric: VitalDetailMetric,
        values: List<Double>,
        isTemperatureDelta: Boolean
    ): List<VitalTierSlice> {
        val hints = tierRangeHints(metric, isTemperatureDelta)
        if (values.isEmpty()) {
            return VitalTier.entries.map { tier ->
                VitalTierSlice(tier = tier, count = 0, share = 0f, rangeHint = hints[tier].orEmpty())
            }
        }
        val counts = mutableMapOf(
            VitalTier.LOW to 0,
            VitalTier.MEDIUM to 0,
            VitalTier.GOOD to 0,
            VitalTier.EXCELLENT to 0
        )
        val sortedVals = values.sorted()
        values.forEach { v ->
            val tier = classifyValue(metric, v, isTemperatureDelta, sortedVals)
            counts[tier] = (counts[tier] ?: 0) + 1
        }
        val total = values.size.toFloat()
        return VitalTier.entries.map { tier ->
            val c = counts[tier] ?: 0
            VitalTierSlice(
                tier = tier,
                count = c,
                share = c / total,
                rangeHint = hints[tier].orEmpty()
            )
        }
    }

    private fun classifyValue(
        metric: VitalDetailMetric,
        v: Double,
        isTemperatureDelta: Boolean,
        sortedVals: List<Double>
    ): VitalTier = when (metric) {
        VitalDetailMetric.HRV_RMSSD -> when {
            v < 30.0 -> VitalTier.LOW
            v < 50.0 -> VitalTier.MEDIUM
            v < 75.0 -> VitalTier.GOOD
            else -> VitalTier.EXCELLENT
        }
        VitalDetailMetric.SPO2 -> when {
            v < 92.0 -> VitalTier.LOW
            v < 95.0 -> VitalTier.MEDIUM
            v < 98.0 -> VitalTier.GOOD
            else -> VitalTier.EXCELLENT
        }
        VitalDetailMetric.RESTING_HR -> when {
            v >= 76.0 -> VitalTier.LOW
            v >= 66.0 -> VitalTier.MEDIUM
            v >= 56.0 -> VitalTier.GOOD
            else -> VitalTier.EXCELLENT
        }
        VitalDetailMetric.HEART_RATE -> when {
            v < 60.0 -> VitalTier.LOW
            v < 100.0 -> VitalTier.MEDIUM
            v < 140.0 -> VitalTier.GOOD
            else -> VitalTier.EXCELLENT
        }
        VitalDetailMetric.STRESS -> when {
            v >= 75.0 -> VitalTier.LOW
            v >= 53.0 -> VitalTier.MEDIUM
            v >= 29.0 -> VitalTier.GOOD
            else -> VitalTier.EXCELLENT
        }
        VitalDetailMetric.TEMPERATURE -> if (isTemperatureDelta) {
            val absD = kotlin.math.abs(v)
            when {
                absD >= 1.2 -> VitalTier.LOW
                absD >= 0.7 -> VitalTier.MEDIUM
                absD >= 0.3 -> VitalTier.GOOD
                else -> VitalTier.EXCELLENT
            }
        } else {
            when {
                v < 35.8 || v >= 37.8 -> VitalTier.LOW
                v >= 37.2 -> VitalTier.MEDIUM
                v < 36.1 || v >= 36.9 -> VitalTier.GOOD
                else -> VitalTier.EXCELLENT
            }
        }
        VitalDetailMetric.RESPIRATORY_RATE -> when {
            v < 10.0 || v >= 22.0 -> VitalTier.LOW
            v >= 18.0 -> VitalTier.MEDIUM
            v >= 15.0 -> VitalTier.GOOD
            else -> VitalTier.EXCELLENT
        }
        VitalDetailMetric.VO2_MAX -> when {
            v < 32.0 -> VitalTier.LOW
            v < 42.0 -> VitalTier.MEDIUM
            v < 51.0 -> VitalTier.GOOD
            else -> VitalTier.EXCELLENT
        }
        VitalDetailMetric.FLOORS_CLIMBED -> when {
            v < 3.0 -> VitalTier.LOW
            v < 8.0 -> VitalTier.MEDIUM
            v < 15.0 -> VitalTier.GOOD
            else -> VitalTier.EXCELLENT
        }
        VitalDetailMetric.WEIGHT,
        VitalDetailMetric.BODY_FAT -> {
            // Quartile distribution relative to the user's own readings (no arbitrary external threshold)
            val min = sortedVals.first()
            val max = sortedVals.last()
            val span = max - min
            if (span <= 0.0001) {
                VitalTier.GOOD
            } else {
                val frac = (v - min) / span
                when {
                    frac >= 0.75 -> VitalTier.LOW
                    frac >= 0.50 -> VitalTier.MEDIUM
                    frac >= 0.25 -> VitalTier.GOOD
                    else -> VitalTier.EXCELLENT
                }
            }
        }
    }

    private fun tierRangeHints(
        metric: VitalDetailMetric,
        isTemperatureDelta: Boolean
    ): Map<VitalTier, String> = when (metric) {
        VitalDetailMetric.HRV_RMSSD -> mapOf(
            VitalTier.LOW to "< 30 ms",
            VitalTier.MEDIUM to "30–49 ms",
            VitalTier.GOOD to "50–74 ms",
            VitalTier.EXCELLENT to "≥ 75 ms"
        )
        VitalDetailMetric.SPO2 -> mapOf(
            VitalTier.LOW to "< 92%",
            VitalTier.MEDIUM to "92–94%",
            VitalTier.GOOD to "95–97%",
            VitalTier.EXCELLENT to "98–100%"
        )
        VitalDetailMetric.RESTING_HR -> mapOf(
            VitalTier.LOW to "≥ 76 bpm",
            VitalTier.MEDIUM to "66–75 bpm",
            VitalTier.GOOD to "56–65 bpm",
            VitalTier.EXCELLENT to "< 56 bpm"
        )
        VitalDetailMetric.HEART_RATE -> mapOf(
            VitalTier.LOW to "< 60 bpm",
            VitalTier.MEDIUM to "60–99 bpm",
            VitalTier.GOOD to "100–139 bpm",
            VitalTier.EXCELLENT to "≥ 140 bpm"
        )
        VitalDetailMetric.STRESS -> mapOf(
            VitalTier.LOW to "Elevated (75+)",
            VitalTier.MEDIUM to "Moderate (53–74)",
            VitalTier.GOOD to "Balanced (29–52)",
            VitalTier.EXCELLENT to "Calm (0–28)"
        )
        VitalDetailMetric.TEMPERATURE -> if (isTemperatureDelta) {
            mapOf(
                VitalTier.LOW to "±1.2°C+",
                VitalTier.MEDIUM to "±0.7–1.1°C",
                VitalTier.GOOD to "±0.3–0.6°C",
                VitalTier.EXCELLENT to "±0.0–0.2°C"
            )
        } else {
            mapOf(
                VitalTier.LOW to "<35.8 or ≥37.8°C",
                VitalTier.MEDIUM to "37.2–37.7°C",
                VitalTier.GOOD to "36.9–37.1°C",
                VitalTier.EXCELLENT to "36.1–36.8°C"
            )
        }
        VitalDetailMetric.RESPIRATORY_RATE -> mapOf(
            VitalTier.LOW to "<10 or 22+ brpm",
            VitalTier.MEDIUM to "18–21 brpm",
            VitalTier.GOOD to "15–17 brpm",
            VitalTier.EXCELLENT to "10–14 brpm"
        )
        VitalDetailMetric.VO2_MAX -> mapOf(
            VitalTier.LOW to "< 32",
            VitalTier.MEDIUM to "32–41",
            VitalTier.GOOD to "42–50",
            VitalTier.EXCELLENT to "≥ 51"
        )
        VitalDetailMetric.FLOORS_CLIMBED -> mapOf(
            VitalTier.LOW to "< 3 fl",
            VitalTier.MEDIUM to "3–7 fl",
            VitalTier.GOOD to "8–14 fl",
            VitalTier.EXCELLENT to "≥ 15 fl"
        )
        VitalDetailMetric.WEIGHT,
        VitalDetailMetric.BODY_FAT -> mapOf(
            VitalTier.LOW to "Upper 25%",
            VitalTier.MEDIUM to "50–75% band",
            VitalTier.GOOD to "25–50% band",
            VitalTier.EXCELLENT to "Lower 25%"
        )
    }
}
