package com.example.data.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AppTab(val route: String) {
    HOME("home"),
    ACTIVITY("activity"),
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
    BODY_TEMP("Body Temp", "°C")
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
    val recordedDays: Int = 0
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
    val stages: List<SleepStageBlock>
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
    val sourcePackage: String? = null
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

    fun formatSourceName(packageName: String?): String = when (packageName) {
        null -> "All Sources"
        "com.pebble.plus" -> "Pebble Qore"
        "com.pebble.halo", "com.srk.pebblehalo" -> "Pebble Halo"
        "com.google.android.apps.fitness" -> "Google Fit"
        "com.google.android.gms" -> "Android System"
        "com.sec.android.app.shealth" -> "Samsung Health"
        "com.fitbit.FitbitMobile" -> "Fitbit"
        else -> packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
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

    fun greetingForHour(hour: Int): String = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Rest well"
    }
}
