package com.example.data.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AppTab(val route: String) {
    HOME("home"),
    ACTIVITY("activity"),
    SPORTS("sports"),
    SLEEP("sleep"),
    VITALS("vitals"),
    DEVICES("devices")
}

enum class RangeMode(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month"),
    YEAR("Year"),
    CUSTOM("Custom")
}

enum class UnitSystem(val label: String) {
    METRIC("Metric"),
    IMPERIAL("Imperial")
}

enum class VitalType(val label: String, val unitMetric: String) {
    HEART_RATE("Heart Rate", "bpm"),
    RESTING_HR("Resting HR", "bpm"),
    HRV_RMSSD("HRV (RMSSD)", "ms"),
    SPO2("Blood Oxygen", "%"),
    SKIN_TEMP_DELTA("Skin Temp Δ", "°C"),
    SKIN_TEMP_BASELINE("Skin Temp Baseline", "°C"),
    BODY_TEMP("Body Temp", "°C"),
    RESPIRATORY_RATE("Respiratory Rate", "brpm"),
    VO2_MAX("VO₂ Max", "mL/kg/min"),
    FLOORS_CLIMBED("Floors Climbed", "floors"),
    WEIGHT("Weight", "kg"),
    BODY_FAT("Body Fat", "%")
}

enum class SleepStageType(val label: String) {
    DEEP("Deep"),
    LIGHT("Light"),
    REM("REM"),
    AWAKE("Awake"),
    SLEEPING("Asleep")
}

enum class SyncStatus {
    SUCCESS,
    PARTIAL,
    PERMISSION_DENIED,
    UNAVAILABLE,
    ERROR
}

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE
}

data class DateRangeBounds(
    val start: LocalDate,
    val end: LocalDate
) {
    fun formatLabel(): String {
        val shortFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
        val yearFmt = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
        return if (start == end) {
            start.format(yearFmt)
        } else if (start.year == end.year) {
            "${start.format(shortFmt)} – ${end.format(shortFmt)}"
        } else {
            "${start.format(yearFmt)} – ${end.format(yearFmt)}"
        }
    }
}

data class ActivityTotals(
    val steps: Long? = null,
    val distanceMeters: Double? = null,
    val activeCaloriesKcal: Double? = null,
    val totalCaloriesKcal: Double? = null,
    val recordedDays: Int = 0,
    val workoutMinutes: Int = 0,
    val workoutCount: Int = 0,
    val floorsClimbed: Double? = null
)

data class SportModeSummary(
    val exerciseLabel: String,
    val sessionCount: Int,
    val totalDurationMinutes: Int,
    val totalCaloriesKcal: Double? = null,
    val totalDistanceMeters: Double? = null,
    val avgHeartRateBpm: Double? = null
)

data class MetricSeriesPoint(
    val key: String,
    val label: String,
    val subLabel: String,
    val value: Double?,
    val secondaryValue: Double? = null,
    val date: LocalDate? = null,
    val sourcePackage: String? = null
)

data class SleepStageBlock(
    val stage: SleepStageType,
    val startEpochMillis: Long,
    val endEpochMillis: Long
) {
    val durationMinutes: Int
        get() = ((endEpochMillis - startEpochMillis) / 60_000L).toInt().coerceAtLeast(0)
}

data class SleepStageRatio(
    val deepPercent: Float? = null,
    val lightPercent: Float? = null,
    val remPercent: Float? = null,
    val awakePercent: Float? = null,
    val restorativePercent: Float? = null,
    val efficiencyPercent: Int? = null
)

data class SleepOvernightVitals(
    val avgHeartRateBpm: Double? = null,
    val minHeartRateBpm: Double? = null,
    val maxHeartRateBpm: Double? = null,
    val avgSpO2Percent: Double? = null,
    val minSpO2Percent: Double? = null,
    val avgHrvMs: Double? = null,
    val avgBodyTempCelsius: Double? = null,
    val avgSkinTempDeltaCelsius: Double? = null,
    val avgRespiratoryRateBrpm: Double? = null,
    val heartRateSeries: OvernightVitalSeries? = null,
    val hrvSeries: OvernightVitalSeries? = null,
    val spo2Series: OvernightVitalSeries? = null,
    val temperatureSeries: OvernightVitalSeries? = null
) {
    val hasAnyReading: Boolean
        get() = avgHeartRateBpm != null || avgSpO2Percent != null || avgHrvMs != null ||
            avgBodyTempCelsius != null || avgSkinTempDeltaCelsius != null || avgRespiratoryRateBrpm != null ||
            (heartRateSeries?.hasData == true) || (hrvSeries?.hasData == true) ||
            (spo2Series?.hasData == true) || (temperatureSeries?.hasData == true)
}

data class SleepSummary(
    val sessionId: String,
    val dateIso: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val totalMinutes: Int,
    val deepMinutes: Int?,
    val lightMinutes: Int?,
    val remMinutes: Int?,
    val awakeMinutes: Int?,
    val sourcePackage: String,
    val stages: List<SleepStageBlock>,
    val sleepScore: Int? = null,
    val inBedMinutes: Int = ((endEpochMillis - startEpochMillis) / 60_000L).toInt().coerceAtLeast(totalMinutes),
    val stageRatio: SleepStageRatio? = null,
    val overnightVitals: SleepOvernightVitals? = null,
    val summaryText: String? = null
) {
    val hasStages: Boolean
        get() = (deepMinutes ?: 0) + (lightMinutes ?: 0) + (remMinutes ?: 0) > 0
}

data class SleepStageBreakdown(
    val deepMinutes: Int? = null,
    val lightMinutes: Int? = null,
    val remMinutes: Int? = null,
    val awakeMinutes: Int? = null,
    val totalStageMinutes: Int = 0,
    val efficiencyPercent: Int? = null,
    val restorativePercent: Int? = null,
    val sessionCountWithStages: Int = 0
) {
    val hasStages: Boolean get() = totalStageMinutes > 0

    fun percentOf(minutes: Int?): Float? {
        if (minutes == null || totalStageMinutes <= 0) return null
        return (minutes.toFloat() / totalStageMinutes.toFloat()).coerceIn(0f, 1f)
    }
}

data class VitalSummary(
    val type: VitalType,
    val latestValue: Double?,
    val minValue: Double?,
    val maxValue: Double?,
    val avgValue: Double?,
    val sampleCount: Int,
    val latestTimestampMillis: Long?,
    val sourcePackage: String?
)

data class HeartRateTrendPoint(
    val timestampMillis: Long,
    val hourFraction: Float,
    val avgBpm: Double,
    val minBpm: Double,
    val maxBpm: Double,
    val sampleCount: Int,
    val sourcePackage: String
)

data class HeartRate24hData(
    val date: LocalDate,
    val points: List<HeartRateTrendPoint> = emptyList(),
    val minBpm: Double? = null,
    val maxBpm: Double? = null,
    val avgBpm: Double? = null,
    val latestBpm: Double? = null,
    val sampleCount: Int = 0,
    val restingHrBpm: Double? = null,
    val sourcePackage: String? = null,
    val dayHours: Float = 24f,
    val isMinuteResolution: Boolean = false,
    val isToday: Boolean = false,
    val latestTimestampMillis: Long? = null
)

data class SyncResult(
    val status: SyncStatus,
    val recordsSynced: Int,
    val message: String,
    val skippedMetrics: List<String> = emptyList(),
    val timestampMillis: Long = System.currentTimeMillis()
)

data class BleServiceSummary(
    val uuid: String,
    val name: String,
    val characteristics: List<BleCharacteristicSummary>
)

data class BleCharacteristicSummary(
    val uuid: String,
    val name: String,
    val canRead: Boolean,
    val canNotify: Boolean,
    val canWrite: Boolean,
    val lastValueText: String? = null
)

object Formatters {
    const val UNAVAILABLE = "—"

    fun formatSteps(value: Long?): String =
        if (value == null) UNAVAILABLE else String.format(Locale.getDefault(), "%,d", value)

    fun formatInt(value: Double?, suffix: String = ""): String =
        if (value == null) UNAVAILABLE else "${value.roundToInt()}$suffix"

    fun formatDecimal(value: Double?, decimals: Int = 1, suffix: String = ""): String =
        if (value == null) UNAVAILABLE else String.format(Locale.getDefault(), "%.${decimals}f%s", value, suffix)

    fun formatDistance(meters: Double?, unitSystem: UnitSystem): String {
        if (meters == null) return UNAVAILABLE
        return if (unitSystem == UnitSystem.IMPERIAL) {
            val miles = meters / 1609.344
            String.format(Locale.getDefault(), "%.2f mi", miles)
        } else {
            val km = meters / 1000.0
            String.format(Locale.getDefault(), "%.2f km", km)
        }
    }

    fun formatTemperature(celsius: Double?, unitSystem: UnitSystem, isDelta: Boolean = false): String {
        if (celsius == null) return UNAVAILABLE
        val converted = if (unitSystem == UnitSystem.IMPERIAL) {
            if (isDelta) celsius * 9.0 / 5.0 else (celsius * 9.0 / 5.0) + 32.0
        } else {
            celsius
        }
        val sign = if (isDelta && converted > 0) "+" else ""
        val unit = if (unitSystem == UnitSystem.IMPERIAL) "°F" else "°C"
        return String.format(Locale.getDefault(), "%s%.2f%s", sign, converted, unit)
    }

    fun formatDurationMinutes(minutes: Int?): String {
        if (minutes == null) return UNAVAILABLE
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatSourceName(packageName: String?): String = when {
        packageName == null -> "All Sources"
        packageName == "com.aistudio.qorepulse.krmvtz" -> "QorePulse"
        packageName == "com.pebble.plus" -> "Pebble Qore"
        packageName == "com.pebble.halo" || packageName == "com.srk.pebblehalo" -> "Pebble Halo"
        packageName == "com.pebble.qore" || packageName == "com.pebble.health" -> "Pebble Qore"
        packageName == "com.google.android.apps.fitness" -> "Google Fit"
        packageName == "com.google.android.gms" -> "Android System"
        packageName == "com.sec.android.app.shealth" -> "Samsung Health"
        packageName == "com.fitbit.FitbitMobile" -> "Fitbit"
        packageName.contains("halo", ignoreCase = true) -> "Pebble Halo"
        packageName.contains("pebble", ignoreCase = true) ||
            packageName.contains("qore", ignoreCase = true) -> "Pebble Qore"
        !packageName.contains('.') && packageName.length > 16 ->
            "Synced App (${packageName.take(6)}…)"
        else -> {
            val tail = packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            if (tail.length > 18) "${tail.take(12)}…" else tail
        }
    }

    fun computePercentDelta(current: Double?, previous: Double?): Double? {
        if (current == null || previous == null || previous <= 0.0) return null
        return ((current - previous) / previous) * 100.0
    }

    fun formatDeltaPill(deltaPercent: Double?): String? {
        if (deltaPercent == null) return null
        val rounded = deltaPercent.roundToInt()
        return when {
            rounded > 0 -> "+$rounded%"
            rounded < 0 -> "−${abs(rounded)}%"
            else -> "0%"
        }
    }

    fun greetingForHour(hour: Int): String = when (((hour % 24) + 24) % 24) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Rest well"
    }

    fun heroPeriodForHour(hour: Int): HeroTimePeriod = when (((hour % 24) + 24) % 24) {
        in 5..11 -> HeroTimePeriod.MORNING
        in 12..16 -> HeroTimePeriod.AFTERNOON
        in 17..20 -> HeroTimePeriod.EVENING
        else -> HeroTimePeriod.NIGHT
    }
}

enum class HeroTimePeriod(val label: String, val contentDescription: String) {
    MORNING("Morning sunrise", "Morning sunrise runner atmosphere"),
    AFTERNOON("Afternoon daylight", "Afternoon sunlight runner atmosphere"),
    EVENING("Sunset evening", "Sunset evening cooldown atmosphere"),
    NIGHT("Calm night", "Calm sleeping nighttime atmosphere")
}
