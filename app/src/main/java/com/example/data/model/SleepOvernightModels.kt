package com.example.data.model

import com.example.data.db.VitalSampleEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

enum class OvernightVitalKind(
    val title: String,
    val shortLabel: String,
    val detailMetric: VitalDetailMetric
) {
    HEART_RATE(
        title = "Heart Rate",
        shortLabel = "Heart Rate",
        detailMetric = VitalDetailMetric.HEART_RATE
    ),
    HRV(
        title = "HRV (RMSSD)",
        shortLabel = "HRV",
        detailMetric = VitalDetailMetric.HRV_RMSSD
    ),
    SPO2(
        title = "Blood Oxygen (SpO₂)",
        shortLabel = "SpO₂",
        detailMetric = VitalDetailMetric.SPO2
    ),
    TEMPERATURE(
        title = "Body Temperature",
        shortLabel = "Body Temp",
        detailMetric = VitalDetailMetric.TEMPERATURE
    )
}

data class OvernightVitalReading(
    val id: String,
    val timestampMillis: Long,
    val timeLabel: String,
    val stageLabel: String? = null,
    val value: Double,
    val sourcePackage: String
)

data class OvernightVitalSeries(
    val kind: OvernightVitalKind,
    val isTemperatureDelta: Boolean = false,
    val points: List<MetricSeriesPoint> = emptyList(),
    val readings: List<OvernightVitalReading> = emptyList(),
    val avgValue: Double? = null,
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val latestValue: Double? = null,
    val latestTimeLabel: String? = null,
    val sampleCount: Int = 0,
    val sourcePackage: String? = null
) {
    val hasData: Boolean
        get() = sampleCount > 0 && points.any { it.value != null }

    val displayTitle: String
        get() = if (kind == OvernightVitalKind.TEMPERATURE && isTemperatureDelta) {
            "Skin Temperature Δ"
        } else {
            kind.title
        }
}

data class OvernightVitalDayPoint(
    val date: LocalDate,
    val dayLetter: String,
    val dayShortLabel: String,
    val dateLabel: String,
    val avgValue: Double? = null,
    val minValue: Double? = null,
    val maxValue: Double? = null,
    val sampleCount: Int = 0,
    val isSelectedDay: Boolean = false,
    val isTemperatureDelta: Boolean = false
) {
    val hasData: Boolean
        get() = sampleCount > 0 && avgValue != null
}

data class OvernightVital7DayTrend(
    val kind: OvernightVitalKind,
    val isTemperatureDelta: Boolean = false,
    val points: List<OvernightVitalDayPoint> = emptyList(),
    val sevenDayAvg: Double? = null,
    val sevenDayMin: Double? = null,
    val sevenDayMax: Double? = null,
    val selectedDayAvg: Double? = null,
    val deltaVsBaseline: Double? = null,
    val recordedNights: Int = 0
) {
    val hasData: Boolean
        get() = recordedNights > 0 && points.any { it.hasData }

    val displayTitle: String
        get() = if (kind == OvernightVitalKind.TEMPERATURE && isTemperatureDelta) {
            "Skin Temp Δ"
        } else {
            kind.shortLabel
        }

    val fullTitle: String
        get() = if (kind == OvernightVitalKind.TEMPERATURE && isTemperatureDelta) {
            "Skin Temperature Δ"
        } else {
            kind.title
        }
}

object SleepOvernightAnalyzer {

    fun buildSeries(
        kind: OvernightVitalKind,
        samples: List<VitalSampleEntity>,
        sessionStartMillis: Long,
        sessionEndMillis: Long,
        stages: List<SleepStageBlock>,
        isTemperatureDelta: Boolean = false,
        zone: ZoneId = ZoneId.systemDefault()
    ): OvernightVitalSeries {
        val sorted = samples
            .filter { it.timestampMillis in sessionStartMillis..sessionEndMillis }
            .sortedBy { it.timestampMillis }

        if (sorted.isEmpty()) {
            return OvernightVitalSeries(
                kind = kind,
                isTemperatureDelta = isTemperatureDelta
            )
        }

        val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
        val durationMin = ((sessionEndMillis - sessionStartMillis) / 60_000L).toInt().coerceAtLeast(1)

        fun stageAt(ts: Long): String? =
            stages.firstOrNull { ts in it.startEpochMillis..it.endEpochMillis }?.stage?.label

        // Downsample / bucket chronologically so dense 1-min HR bands render cleanly on graphs
        // while keeping sparse HRV / SpO2 / Temperature timestamps exact.
        val chartPoints: List<MetricSeriesPoint> = if (sorted.size > 44) {
            val bucketMinutes = (durationMin / 36).coerceIn(10, 30)
            val bucketMs = bucketMinutes * 60_000L
            sorted.groupBy { ((it.timestampMillis - sessionStartMillis).coerceAtLeast(0L)) / bucketMs }
                .toSortedMap()
                .values
                .map { bucket ->
                    val avgTs = bucket.map { it.timestampMillis }.average().toLong()
                    val tStr = Instant.ofEpochMilli(avgTs).atZone(zone).format(timeFmt)
                    val st = stageAt(avgTs)
                    val sub = if (st != null) "$tStr · $st" else tStr
                    MetricSeriesPoint(
                        key = avgTs.toString(),
                        label = tStr,
                        subLabel = sub,
                        value = bucket.map { it.value }.average(),
                        sourcePackage = bucket.last().sourcePackage
                    )
                }
        } else {
            sorted.map { sample ->
                val tStr = Instant.ofEpochMilli(sample.timestampMillis).atZone(zone).format(timeFmt)
                val st = stageAt(sample.timestampMillis)
                val sub = if (st != null) "$tStr · $st" else tStr
                MetricSeriesPoint(
                    key = sample.sampleId,
                    label = tStr,
                    subLabel = sub,
                    value = sample.value,
                    sourcePackage = sample.sourcePackage
                )
            }
        }

        val values = sorted.map { it.value }
        val latest = sorted.last()
        val latestTime = Instant.ofEpochMilli(latest.timestampMillis).atZone(zone).format(timeFmt)
        val latestStage = stageAt(latest.timestampMillis)

        val readingRows = sorted
            .asReversed()
            .take(60)
            .map { s ->
                OvernightVitalReading(
                    id = s.sampleId,
                    timestampMillis = s.timestampMillis,
                    timeLabel = Instant.ofEpochMilli(s.timestampMillis).atZone(zone).format(timeFmt),
                    stageLabel = stageAt(s.timestampMillis),
                    value = s.value,
                    sourcePackage = s.sourcePackage
                )
            }

        return OvernightVitalSeries(
            kind = kind,
            isTemperatureDelta = isTemperatureDelta,
            points = chartPoints,
            readings = readingRows,
            avgValue = values.average(),
            minValue = values.minOrNull(),
            maxValue = values.maxOrNull(),
            latestValue = latest.value,
            latestTimeLabel = if (latestStage != null) "$latestTime · $latestStage" else latestTime,
            sampleCount = sorted.size,
            sourcePackage = latest.sourcePackage
        )
    }

    /**
     * Computes 7-day nightly averages/ranges strictly from vital samples recorded inside each
     * night's sleep session window ([SleepSummary.startEpochMillis]..[SleepSummary.endEpochMillis]).
     * Never mixes daytime / wake-time readings into sleeping trends.
     */
    fun buildWeeklyComparisonTrends(
        endDate: LocalDate,
        weekSessions: List<SleepSummary>,
        weekVitals: List<VitalSampleEntity>,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<OvernightVital7DayTrend> {
        val startDate = endDate.minusDays(6)
        val dates = (0..6).map { startDate.plusDays(it.toLong()) }
        val byDate = weekSessions.groupBy { it.dateIso }
        val dateFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

        fun samplesForNight(
            nightSessions: List<SleepSummary>,
            vitalTypeName: String
        ): List<VitalSampleEntity> {
            if (nightSessions.isEmpty()) return emptyList()
            val collected = LinkedHashMap<String, VitalSampleEntity>()
            nightSessions.forEach { session ->
                val inWindow = weekVitals.filter {
                    it.metricType == vitalTypeName &&
                        it.timestampMillis in session.startEpochMillis..session.endEpochMillis
                }
                val sameSource = inWindow.filter { it.sourcePackage == session.sourcePackage }
                sameSource.ifEmpty { inWindow }.forEach { s ->
                    collected[s.sampleId] = s
                }
            }
            return collected.values.toList()
        }

        // Keep temperature scale consistent across all 7 nights (body temp if any exists, else skin delta).
        val anyBodyTempInSleep = dates.any { d ->
            samplesForNight(byDate[d.toString()].orEmpty(), VitalType.BODY_TEMP.name).isNotEmpty()
        }
        val anySkinDeltaInSleep = dates.any { d ->
            samplesForNight(byDate[d.toString()].orEmpty(), VitalType.SKIN_TEMP_DELTA.name).isNotEmpty()
        }
        val tempMetricName = if (anyBodyTempInSleep) VitalType.BODY_TEMP.name else VitalType.SKIN_TEMP_DELTA.name
        val useTempDelta = !anyBodyTempInSleep && anySkinDeltaInSleep

        return OvernightVitalKind.entries.map { kind ->
            val vitalTypeName = when (kind) {
                OvernightVitalKind.HEART_RATE -> VitalType.HEART_RATE.name
                OvernightVitalKind.HRV -> VitalType.HRV_RMSSD.name
                OvernightVitalKind.SPO2 -> VitalType.SPO2.name
                OvernightVitalKind.TEMPERATURE -> tempMetricName
            }
            val isDelta = kind == OvernightVitalKind.TEMPERATURE && useTempDelta

            val dayPoints = dates.map { date ->
                val samples = samplesForNight(byDate[date.toString()].orEmpty(), vitalTypeName)
                val vals = samples.map { it.value }
                OvernightVitalDayPoint(
                    date = date,
                    dayLetter = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    dayShortLabel = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                    dateLabel = date.format(dateFmt),
                    avgValue = if (vals.isNotEmpty()) vals.average() else null,
                    minValue = vals.minOrNull(),
                    maxValue = vals.maxOrNull(),
                    sampleCount = vals.size,
                    isSelectedDay = date == endDate,
                    isTemperatureDelta = isDelta
                )
            }

            val recordedAvgs = dayPoints.mapNotNull { it.avgValue }
            val sevenDayAvg = if (recordedAvgs.isNotEmpty()) recordedAvgs.average() else null
            val sevenDayMin = dayPoints.mapNotNull { it.minValue }.minOrNull()
            val sevenDayMax = dayPoints.mapNotNull { it.maxValue }.maxOrNull()
            val selectedAvg = dayPoints.lastOrNull { it.isSelectedDay }?.avgValue
            val delta = if (selectedAvg != null && sevenDayAvg != null && recordedAvgs.size >= 2) {
                val raw = selectedAvg - sevenDayAvg
                if (abs(raw) < 0.0001) 0.0 else raw
            } else {
                null
            }

            OvernightVital7DayTrend(
                kind = kind,
                isTemperatureDelta = isDelta,
                points = dayPoints,
                sevenDayAvg = sevenDayAvg,
                sevenDayMin = sevenDayMin,
                sevenDayMax = sevenDayMax,
                selectedDayAvg = selectedAvg,
                deltaVsBaseline = delta,
                recordedNights = recordedAvgs.size
            )
        }
    }
}
