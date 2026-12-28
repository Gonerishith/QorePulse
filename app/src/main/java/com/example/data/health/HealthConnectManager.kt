package com.example.data.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.data.db.DailyActivityEntity
import com.example.data.db.SleepSessionEntity
import com.example.data.db.SleepStageEntity
import com.example.data.db.VitalSampleEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.model.HealthConnectAvailability
import com.example.data.model.SleepStageType
import com.example.data.model.VitalType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import kotlin.reflect.KClass

data class HealthSyncPayload(
    val activities: List<DailyActivityEntity>,
    val sleepSessions: List<SleepSessionEntity>,
    val sleepStages: List<SleepStageEntity>,
    val vitals: List<VitalSampleEntity>,
    val workouts: List<WorkoutSessionEntity> = emptyList(),
    val skippedMetrics: List<String>
)

data class HealthPermissionState(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val grantedPermissions: Set<String> = emptySet(),
    val missingForegroundLabels: List<String> = emptyList(),
    val backgroundReadSupported: Boolean = false,
    val backgroundReadGranted: Boolean = false
) {
    val foregroundGrantedCount: Int
        get() = grantedPermissions.count { it != HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND }
    val hasAnyForeground: Boolean get() = foregroundGrantedCount > 0
    val hasAllForeground: Boolean get() = missingForegroundLabels.isEmpty() && availability == HealthConnectAvailability.AVAILABLE
    val hasHeartRateReadPermission: Boolean
        get() = grantedPermissions.contains(HealthPermission.getReadPermission(HeartRateRecord::class))

    fun heartRateStatusMessage(): String? = when {
        availability == HealthConnectAvailability.UNAVAILABLE ->
            "Health Connect is unavailable on this device. Install or enable Health Connect to view live heart rate readings."
        availability == HealthConnectAvailability.UPDATE_REQUIRED ->
            "Health Connect needs an update from Google Play to refresh heart rate readings."
        !hasHeartRateReadPermission ->
            "Heart rate read permission is not granted in Health Connect. Grant permission in Devices to refresh today's readings."
        else -> null
    }
}

class HealthConnectManager(private val context: Context) {

    val backgroundReadPermission: String = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND

    private val foregroundPermissionLabels: List<Pair<String, String>> = listOf(
        HealthPermission.getReadPermission(StepsRecord::class) to "Steps",
        HealthPermission.getReadPermission(DistanceRecord::class) to "Distance",
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class) to "Active kcal",
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class) to "Total kcal",
        HealthPermission.getReadPermission(ExerciseSessionRecord::class) to "Workouts",
        HealthPermission.getReadPermission(SleepSessionRecord::class) to "Sleep",
        HealthPermission.getReadPermission(HeartRateRecord::class) to "Heart rate",
        HealthPermission.getReadPermission(RestingHeartRateRecord::class) to "Resting HR",
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) to "HRV",
        HealthPermission.getReadPermission(OxygenSaturationRecord::class) to "SpO₂",
        HealthPermission.getReadPermission(BodyTemperatureRecord::class) to "Body temp",
        HealthPermission.getReadPermission(SkinTemperatureRecord::class) to "Skin temp",
        HealthPermission.getReadPermission(RespiratoryRateRecord::class) to "Respiratory",
        HealthPermission.getReadPermission(Vo2MaxRecord::class) to "VO₂ max",
        HealthPermission.getReadPermission(FloorsClimbedRecord::class) to "Floors",
        HealthPermission.getReadPermission(WeightRecord::class) to "Weight",
        HealthPermission.getReadPermission(BodyFatRecord::class) to "Body fat"
    )

    val readPermissions: Set<String> = foregroundPermissionLabels.map { it.first }.toSet()

    fun checkAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
    }

    fun getClientOrNull(): HealthConnectClient? {
        return if (checkAvailability() == HealthConnectAvailability.AVAILABLE) {
            runCatching { HealthConnectClient.getOrCreate(context) }.getOrNull()
        } else null
    }

    fun isBackgroundReadSupported(): Boolean {
        val client = getClientOrNull() ?: return false
        return runCatching {
            client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }.getOrDefault(false)
    }

    suspend fun getGrantedPermissions(): Set<String> {
        val client = getClientOrNull() ?: return emptySet()
        return runCatching { client.permissionController.getGrantedPermissions() }
            .getOrDefault(emptySet())
    }

    suspend fun getPermissionState(): HealthPermissionState {
        val availability = checkAvailability()
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return HealthPermissionState(availability = availability)
        }
        val granted = getGrantedPermissions()
        val missing = foregroundPermissionLabels
            .filter { (perm, _) -> !granted.contains(perm) }
            .map { it.second }
        val bgSupported = isBackgroundReadSupported()
        val bgGranted = granted.contains(backgroundReadPermission)
        return HealthPermissionState(
            availability = availability,
            grantedPermissions = granted,
            missingForegroundLabels = missing,
            backgroundReadSupported = bgSupported,
            backgroundReadGranted = bgGranted
        )
    }

    fun createPlayStoreInstallIntent(): Intent {
        val uri = Uri.parse("market://details?id=$PROVIDER_PACKAGE&url=healthconnect%3A%2F%2Fonboarding")
        return Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.android.vending")
            putExtra("overlay", true)
            putExtra("callerId", context.packageName)
        }
    }

    fun createHealthConnectSettingsIntent(): Intent {
        return Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    suspend fun readWindow(daysBack: Long = 30L): HealthSyncPayload {
        val client = getClientOrNull() ?: return HealthSyncPayload(
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), listOf("Health Connect unavailable")
        )
        val granted = getGrantedPermissions()
        val zone = ZoneId.systemDefault()
        val endInstant = Instant.now()
        val startInstant = LocalDate.now(zone).minusDays(daysBack).atStartOfDay(zone).toInstant()
        val nowMillis = System.currentTimeMillis()
        val skipped = mutableListOf<String>()

        // Accumulate daily activity per (dateIso, sourcePackage)
        data class DayKey(val dateIso: String, val source: String)
        val stepsMap = mutableMapOf<DayKey, Long>()
        val distanceMap = mutableMapOf<DayKey, Double>()
        val activeKcalMap = mutableMapOf<DayKey, Double>()
        val totalKcalMap = mutableMapOf<DayKey, Double>()

        fun <T : Record> isAllowed(cls: KClass<T>): Boolean =
            granted.contains(HealthPermission.getReadPermission(cls))

        // Steps
        if (isAllowed(StepsRecord::class)) {
            readAllRecords(client, StepsRecord::class, startInstant, endInstant).forEach { rec ->
                val dateIso = rec.startTime.atZone(zone).toLocalDate().toString()
                val key = DayKey(dateIso, rec.metadata.dataOrigin.packageName)
                stepsMap[key] = (stepsMap[key] ?: 0L) + rec.count
            }
        } else skipped += "Steps"

        // Retain raw distance/energy spans so active workouts can reuse them without duplicate reads
        val rawDistanceSpans = mutableListOf<TimedSpanValue>()
        val rawActiveKcalSpans = mutableListOf<TimedSpanValue>()

        // Distance
        if (isAllowed(DistanceRecord::class)) {
            readAllRecords(client, DistanceRecord::class, startInstant, endInstant).forEach { rec ->
                val dateIso = rec.startTime.atZone(zone).toLocalDate().toString()
                val key = DayKey(dateIso, rec.metadata.dataOrigin.packageName)
                val meters = rec.distance.inMeters
                distanceMap[key] = (distanceMap[key] ?: 0.0) + meters
                rawDistanceSpans += TimedSpanValue(
                    startMillis = rec.startTime.toEpochMilli(),
                    endMillis = rec.endTime.toEpochMilli(),
                    value = meters
                )
            }
        } else skipped += "Distance"

        // Active calories
        if (isAllowed(ActiveCaloriesBurnedRecord::class)) {
            readAllRecords(client, ActiveCaloriesBurnedRecord::class, startInstant, endInstant).forEach { rec ->
                val dateIso = rec.startTime.atZone(zone).toLocalDate().toString()
                val key = DayKey(dateIso, rec.metadata.dataOrigin.packageName)
                val kcal = rec.energy.inKilocalories
                activeKcalMap[key] = (activeKcalMap[key] ?: 0.0) + kcal
                rawActiveKcalSpans += TimedSpanValue(
                    startMillis = rec.startTime.toEpochMilli(),
                    endMillis = rec.endTime.toEpochMilli(),
                    value = kcal
                )
            }
        } else skipped += "Active kcal"

        // Total calories
        if (isAllowed(TotalCaloriesBurnedRecord::class)) {
            readAllRecords(client, TotalCaloriesBurnedRecord::class, startInstant, endInstant).forEach { rec ->
                val dateIso = rec.startTime.atZone(zone).toLocalDate().toString()
                val key = DayKey(dateIso, rec.metadata.dataOrigin.packageName)
                totalKcalMap[key] = (totalKcalMap[key] ?: 0.0) + rec.energy.inKilocalories
            }
        } else skipped += "Total kcal"

        // Authoritative daily aggregates (bypasses pagination caps & handles midnight splits)
        val aggregateMetrics = buildSet {
            if (isAllowed(StepsRecord::class)) add(StepsRecord.COUNT_TOTAL)
            if (isAllowed(DistanceRecord::class)) add(DistanceRecord.DISTANCE_TOTAL)
            if (isAllowed(ActiveCaloriesBurnedRecord::class)) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            if (isAllowed(TotalCaloriesBurnedRecord::class)) add(TotalCaloriesBurnedRecord.ENERGY_TOTAL)
        }
        val startLocal = LocalDate.now(zone).minusDays(daysBack).atStartOfDay()
        val endLocal = LocalDateTime.now(zone)
        if (aggregateMetrics.isNotEmpty() && endLocal.isAfter(startLocal)) {
            val buckets = runCatching {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = aggregateMetrics,
                        timeRangeFilter = TimeRangeFilter.between(startLocal, endLocal),
                        timeRangeSlicer = Period.ofDays(1)
                    )
                )
            }.getOrNull().orEmpty()

            buckets.forEach { bucket ->
                val dateIso = bucket.startTime.toLocalDate().toString()
                val origins = bucket.result.dataOrigins.map { it.packageName }
                val existingSourcesForDay = buildSet {
                    stepsMap.keys.forEach { if (it.dateIso == dateIso) add(it.source) }
                    distanceMap.keys.forEach { if (it.dateIso == dateIso) add(it.source) }
                    activeKcalMap.keys.forEach { if (it.dateIso == dateIso) add(it.source) }
                    totalKcalMap.keys.forEach { if (it.dateIso == dateIso) add(it.source) }
                }
                val targetSource = existingSourcesForDay.firstOrNull { it in origins }
                    ?: origins.firstOrNull()
                    ?: existingSourcesForDay.firstOrNull()
                    ?: return@forEach
                val key = DayKey(dateIso, targetSource)

                if (isAllowed(StepsRecord::class)) {
                    val aggSteps = bucket.result[StepsRecord.COUNT_TOTAL]
                    if (aggSteps != null && aggSteps > (stepsMap[key] ?: -1L)) {
                        stepsMap[key] = aggSteps
                    }
                }
                if (isAllowed(DistanceRecord::class)) {
                    val aggDist = bucket.result[DistanceRecord.DISTANCE_TOTAL]?.inMeters
                    if (aggDist != null && aggDist > (distanceMap[key] ?: -1.0)) {
                        distanceMap[key] = aggDist
                    }
                }
                if (isAllowed(ActiveCaloriesBurnedRecord::class)) {
                    val aggActive = bucket.result[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories
                    if (aggActive != null && aggActive > (activeKcalMap[key] ?: -1.0)) {
                        activeKcalMap[key] = aggActive
                    }
                }
                if (isAllowed(TotalCaloriesBurnedRecord::class)) {
                    val aggTotal = bucket.result[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories
                    if (aggTotal != null && aggTotal > (totalKcalMap[key] ?: -1.0)) {
                        totalKcalMap[key] = aggTotal
                    }
                }
            }
        }

        val allDayKeys = buildSet {
            addAll(stepsMap.keys)
            addAll(distanceMap.keys)
            addAll(activeKcalMap.keys)
            addAll(totalKcalMap.keys)
        }
        val activities = allDayKeys.map { key ->
            DailyActivityEntity(
                dateIso = key.dateIso,
                sourcePackage = key.source,
                steps = stepsMap[key],
                distanceMeters = distanceMap[key],
                activeCaloriesKcal = activeKcalMap[key],
                totalCaloriesKcal = totalKcalMap[key],
                updatedAtMillis = nowMillis
            )
        }

        // Sleep sessions & stages
        val sleepSessions = mutableListOf<SleepSessionEntity>()
        val sleepStages = mutableListOf<SleepStageEntity>()
        if (isAllowed(SleepSessionRecord::class)) {
            readAllRecords(client, SleepSessionRecord::class, startInstant, endInstant).forEach { rec ->
                val sessionId = rec.metadata.id
                val endDate = rec.endTime.atZone(zone).toLocalDate().toString()
                val source = rec.metadata.dataOrigin.packageName
                val totalMin = ((rec.endTime.toEpochMilli() - rec.startTime.toEpochMilli()) / 60_000L)
                    .toInt().coerceAtLeast(0)

                var deep = 0
                var light = 0
                var rem = 0
                var awake = 0
                var hasStageData = false

                rec.stages.forEach { st ->
                    val mapped = mapSleepStage(st.stage)
                    val dur = ((st.endTime.toEpochMilli() - st.startTime.toEpochMilli()) / 60_000L)
                        .toInt().coerceAtLeast(0)
                    when (mapped) {
                        SleepStageType.DEEP -> { deep += dur; hasStageData = true }
                        SleepStageType.LIGHT -> { light += dur; hasStageData = true }
                        SleepStageType.REM -> { rem += dur; hasStageData = true }
                        SleepStageType.AWAKE -> { awake += dur; hasStageData = true }
                        SleepStageType.SLEEPING -> Unit
                    }
                    sleepStages += SleepStageEntity(
                        sessionId = sessionId,
                        stageType = mapped.name,
                        startEpochMillis = st.startTime.toEpochMilli(),
                        endEpochMillis = st.endTime.toEpochMilli()
                    )
                }

                sleepSessions += SleepSessionEntity(
                    sessionId = sessionId,
                    dateIso = endDate,
                    startEpochMillis = rec.startTime.toEpochMilli(),
                    endEpochMillis = rec.endTime.toEpochMilli(),
                    totalMinutes = totalMin,
                    deepMinutes = if (hasStageData) deep else null,
                    lightMinutes = if (hasStageData) light else null,
                    remMinutes = if (hasStageData) rem else null,
                    awakeMinutes = if (hasStageData) awake else null,
                    sourcePackage = source,
                    updatedAtMillis = nowMillis
                )
            }
        } else skipped += "Sleep"

        // Vitals
        val vitals = mutableListOf<VitalSampleEntity>()

        if (isAllowed(HeartRateRecord::class)) {
            readAllRecords(client, HeartRateRecord::class, startInstant, endInstant).forEach { rec ->
                val src = rec.metadata.dataOrigin.packageName
                val baseId = rec.metadata.id
                rec.samples.forEachIndexed { idx, sample ->
                    vitals += VitalSampleEntity(
                        sampleId = "${baseId}_hr_$idx",
                        metricType = VitalType.HEART_RATE.name,
                        dateIso = sample.time.atZone(zone).toLocalDate().toString(),
                        timestampMillis = sample.time.toEpochMilli(),
                        value = sample.beatsPerMinute.toDouble(),
                        unit = "bpm",
                        sourcePackage = src
                    )
                }
            }
        } else skipped += "Heart rate"

        if (isAllowed(RestingHeartRateRecord::class)) {
            readAllRecords(client, RestingHeartRateRecord::class, startInstant, endInstant).forEach { rec ->
                vitals += VitalSampleEntity(
                    sampleId = "${rec.metadata.id}_rhr",
                    metricType = VitalType.RESTING_HR.name,
                    dateIso = rec.time.atZone(zone).toLocalDate().toString(),
                    timestampMillis = rec.time.toEpochMilli(),
                    value = rec.beatsPerMinute.toDouble(),
                    unit = "bpm",
                    sourcePackage = rec.metadata.dataOrigin.packageName
                )
            }
        } else skipped += "Resting HR"

        if (isAllowed(HeartRateVariabilityRmssdRecord::class)) {
            readAllRecords(client, HeartRateVariabilityRmssdRecord::class, startInstant, endInstant).forEach { rec ->
                vitals += VitalSampleEntity(
                    sampleId = "${rec.metadata.id}_hrv",
                    metricType = VitalType.HRV_RMSSD.name,
                    dateIso = rec.time.atZone(zone).toLocalDate().toString(),
                    timestampMillis = rec.time.toEpochMilli(),
                    value = rec.heartRateVariabilityMillis,
                    unit = "ms",
                    sourcePackage = rec.metadata.dataOrigin.packageName
                )
            }
        } else skipped += "HRV"

        if (isAllowed(OxygenSaturationRecord::class)) {
            readAllRecords(client, OxygenSaturationRecord::class, startInstant, endInstant).forEach { rec ->
                vitals += VitalSampleEntity(
                    sampleId = "${rec.metadata.id}_spo2",
                    metricType = VitalType.SPO2.name,
                    dateIso = rec.time.atZone(zone).toLocalDate().toString(),
                    timestampMillis = rec.time.toEpochMilli(),
                    value = rec.percentage.value,
                    unit = "%",
                    sourcePackage = rec.metadata.dataOrigin.packageName
                )
            }
        } else skipped += "SpO₂"

        if (isAllowed(BodyTemperatureRecord::class)) {
            readAllRecords(client, BodyTemperatureRecord::class, startInstant, endInstant).forEach { rec ->
                vitals += VitalSampleEntity(
                    sampleId = "${rec.metadata.id}_btemp",
                    metricType = VitalType.BODY_TEMP.name,
                    dateIso = rec.time.atZone(zone).toLocalDate().toString(),
                    timestampMillis = rec.time.toEpochMilli(),
                    value = rec.temperature.inCelsius,
                    unit = "°C",
                    sourcePackage = rec.metadata.dataOrigin.packageName
                )
            }
        } else skipped += "Body temp"

        if (isAllowed(SkinTemperatureRecord::class)) {
            readAllRecords(client, SkinTemperatureRecord::class, startInstant, endInstant).forEach { rec ->
                val src = rec.metadata.dataOrigin.packageName
                val baseId = rec.metadata.id
                rec.baseline?.let { baseTemp ->
                    vitals += VitalSampleEntity(
                        sampleId = "${baseId}_stemp_base",
                        metricType = VitalType.SKIN_TEMP_BASELINE.name,
                        dateIso = rec.startTime.atZone(zone).toLocalDate().toString(),
                        timestampMillis = rec.startTime.toEpochMilli(),
                        value = baseTemp.inCelsius,
                        unit = "°C",
                        sourcePackage = src
                    )
                }
                rec.deltas.forEachIndexed { idx, delta ->
                    vitals += VitalSampleEntity(
                        sampleId = "${baseId}_stemp_d_$idx",
                        metricType = VitalType.SKIN_TEMP_DELTA.name,
                        dateIso = delta.time.atZone(zone).toLocalDate().toString(),
                        timestampMillis = delta.time.toEpochMilli(),
                        value = delta.delta.inCelsius,
                        unit = "°C",
                        sourcePackage = src
                    )
                }
            }
        } else skipped += "Skin temp"

        if (isAllowed(RespiratoryRateRecord::class)) {
            readAllRecords(client, RespiratoryRateRecord::class, startInstant, endInstant).forEach { rec ->
                vitals += VitalSampleEntity(
                    sampleId = "${rec.metadata.id}_resp",
                    metricType = VitalType.RESPIRATORY_RATE.name,
                    dateIso = rec.time.atZone(zone).toLocalDate().toString(),
                    timestampMillis = rec.time.toEpochMilli(),
                    value = rec.rate,
                    unit = "brpm",
                    sourcePackage = rec.metadata.dataOrigin.packageName
                )
            }
        } else skipped += "Respiratory"

        if (isAllowed(Vo2MaxRecord::class)) {
            readAllRecords(client, Vo2MaxRecord::class, startInstant, endInstant).forEach { rec ->
                vitals += VitalSampleEntity(
                    sampleId = "${rec.metadata.id}_vo2",
                    metricType = VitalType.VO2_MAX.name,
                    dateIso = rec.time.atZone(zone).toLocalDate().toString(),
                    timestampMillis = rec.time.toEpochMilli(),
                    value = rec.vo2MillilitersPerMinuteKilogram,
                    unit = "mL/kg/min",
                    sourcePackage = rec.metadata.dataOrigin.packageName
                )
            }
        } else skipped += "VO₂ max"

        if (isAllowed(FloorsClimbedRecord::class)) {
            readAllRecords(client, FloorsClimbedRecord::class, startInstant, endInstant).forEach { rec ->
                vitals += VitalSampleEntity(
                    sampleId = "${rec.metadata.id}_floors",
                    metricType = VitalType.FLOORS_CLIMBED.name,
                    dateIso = rec.startTime.atZone(zone).toLocalDate().toString(),
                    timestampMillis = rec.endTime.toEpochMilli(),
                    value = rec.floors,
                    unit = "floors",
                    sourcePackage = rec.metadata.dataOrigin.packageName
                )
            }
        } else skipped += "Floors"

        if (isAllowed(WeightRecord::class)) {
            readAllRecords(client, WeightRecord::class, startInstant, endInstant).forEach { rec ->
                vitals += VitalSampleEntity(
                    sampleId = "${rec.metadata.id}_weight",
                    metricType = VitalType.WEIGHT.name,
                    dateIso = rec.time.atZone(zone).toLocalDate().toString(),
                    timestampMillis = rec.time.toEpochMilli(),
                    value = rec.weight.inKilograms,
                    unit = "kg",
                    sourcePackage = rec.metadata.dataOrigin.packageName
                )
            }
        } else skipped += "Weight"

        if (isAllowed(BodyFatRecord::class)) {
            readAllRecords(client, BodyFatRecord::class, startInstant, endInstant).forEach { rec ->
                vitals += VitalSampleEntity(
                    sampleId = "${rec.metadata.id}_bodyfat",
                    metricType = VitalType.BODY_FAT.name,
                    dateIso = rec.time.atZone(zone).toLocalDate().toString(),
                    timestampMillis = rec.time.toEpochMilli(),
                    value = rec.percentage.value,
                    unit = "%",
                    sourcePackage = rec.metadata.dataOrigin.packageName
                )
            }
        } else skipped += "Body fat"

        // Active Workouts (ExerciseSessionRecord) enriched strictly from real overlapping samples
        val workouts = mutableListOf<WorkoutSessionEntity>()
        if (isAllowed(ExerciseSessionRecord::class)) {
            val hrPoints = vitals
                .filter { it.metricType == VitalType.HEART_RATE.name }
                .map { TimedPointValue(it.timestampMillis, it.value) }
            readAllRecords(client, ExerciseSessionRecord::class, startInstant, endInstant).forEach { rec ->
                val startMs = rec.startTime.toEpochMilli()
                val endMs = rec.endTime.toEpochMilli()
                val durationMin = ((endMs - startMs) / 60_000L).toInt().coerceAtLeast(1)
                val metrics = enrichWorkoutMetrics(
                    startMillis = startMs,
                    endMillis = endMs,
                    activeKcalSpans = rawActiveKcalSpans,
                    distanceSpans = rawDistanceSpans,
                    hrPoints = hrPoints
                )
                workouts += WorkoutSessionEntity(
                    sessionId = rec.metadata.id,
                    dateIso = rec.startTime.atZone(zone).toLocalDate().toString(),
                    startEpochMillis = startMs,
                    endEpochMillis = endMs,
                    durationMinutes = durationMin,
                    exerciseType = rec.exerciseType,
                    exerciseLabel = mapExerciseTypeToLabel(rec.exerciseType),
                    title = rec.title?.takeIf { it.isNotBlank() },
                    activeCaloriesKcal = metrics.activeCaloriesKcal,
                    distanceMeters = metrics.distanceMeters,
                    avgHeartRateBpm = metrics.avgHeartRateBpm,
                    maxHeartRateBpm = metrics.maxHeartRateBpm,
                    sourcePackage = rec.metadata.dataOrigin.packageName,
                    updatedAtMillis = nowMillis
                )
            }
        } else skipped += "Workouts"

        return HealthSyncPayload(
            activities = activities,
            sleepSessions = sleepSessions,
            sleepStages = sleepStages,
            vitals = vitals,
            workouts = workouts,
            skippedMetrics = skipped
        )
    }

    private suspend fun <T : Record> readAllRecords(
        client: HealthConnectClient,
        recordType: KClass<T>,
        start: Instant,
        end: Instant
    ): List<T> {
        val collected = mutableListOf<T>()
        var pageToken: String? = null
        val maxRecords = if (recordType == HeartRateRecord::class) 15_000 else 10_000
        do {
            val response = runCatching {
                client.readRecords(
                    ReadRecordsRequest(
                        recordType = recordType,
                        timeRangeFilter = TimeRangeFilter.between(start, end),
                        ascendingOrder = false,
                        pageSize = 500,
                        pageToken = pageToken
                    )
                )
            }.getOrNull() ?: break
            collected.addAll(response.records)
            pageToken = response.pageToken
        } while (!pageToken.isNullOrEmpty() && collected.size < maxRecords)
        return collected
    }

    private fun mapSleepStage(stage: Int): SleepStageType = when (stage) {
        SleepSessionRecord.STAGE_TYPE_DEEP -> SleepStageType.DEEP
        SleepSessionRecord.STAGE_TYPE_LIGHT -> SleepStageType.LIGHT
        SleepSessionRecord.STAGE_TYPE_REM -> SleepStageType.REM
        SleepSessionRecord.STAGE_TYPE_AWAKE,
        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepStageType.AWAKE
        else -> SleepStageType.SLEEPING
    }

    companion object {
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"

        data class TimedSpanValue(val startMillis: Long, val endMillis: Long, val value: Double)
        data class TimedPointValue(val timestampMillis: Long, val value: Double)
        data class EnrichedWorkoutMetrics(
            val activeCaloriesKcal: Double?,
            val distanceMeters: Double?,
            val avgHeartRateBpm: Double?,
            val maxHeartRateBpm: Double?
        )

        fun enrichWorkoutMetrics(
            startMillis: Long,
            endMillis: Long,
            activeKcalSpans: List<TimedSpanValue>,
            distanceSpans: List<TimedSpanValue>,
            hrPoints: List<TimedPointValue>
        ): EnrichedWorkoutMetrics {
            val kcalMatches = activeKcalSpans.filter { it.startMillis < endMillis && it.endMillis > startMillis }
            val distMatches = distanceSpans.filter { it.startMillis < endMillis && it.endMillis > startMillis }
            val hrMatches = hrPoints.filter { it.timestampMillis in startMillis..endMillis }

            return EnrichedWorkoutMetrics(
                activeCaloriesKcal = if (kcalMatches.isNotEmpty()) kcalMatches.sumOf { it.value } else null,
                distanceMeters = if (distMatches.isNotEmpty()) distMatches.sumOf { it.value } else null,
                avgHeartRateBpm = if (hrMatches.isNotEmpty()) hrMatches.map { it.value }.average() else null,
                maxHeartRateBpm = if (hrMatches.isNotEmpty()) hrMatches.maxOf { it.value } else null
            )
        }

        fun mapExerciseTypeToLabel(exerciseType: Int): String = when (exerciseType) {
            ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Walking"
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING -> "Running"
            ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Treadmill Run"
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING -> "Cycling"
            ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Indoor Cycling"
            ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Hiking"
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
            ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Swimming"
            ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING,
            ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING -> "Strength"
            ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
            ExerciseSessionRecord.EXERCISE_TYPE_BOOT_CAMP -> "Boot Camp"
            ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
            ExerciseSessionRecord.EXERCISE_TYPE_PILATES -> "Pilates"
            ExerciseSessionRecord.EXERCISE_TYPE_STRETCHING -> "Stretching"
            ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL -> "Elliptical"
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING,
            ExerciseSessionRecord.EXERCISE_TYPE_ROWING_MACHINE -> "Rowing"
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING,
            ExerciseSessionRecord.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE -> "Stairs"
            ExerciseSessionRecord.EXERCISE_TYPE_BADMINTON -> "Badminton"
            ExerciseSessionRecord.EXERCISE_TYPE_CRICKET -> "Cricket"
            ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AMERICAN,
            ExerciseSessionRecord.EXERCISE_TYPE_FOOTBALL_AUSTRALIAN,
            ExerciseSessionRecord.EXERCISE_TYPE_SOCCER -> "Football"
            ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL -> "Basketball"
            ExerciseSessionRecord.EXERCISE_TYPE_VOLLEYBALL -> "Volleyball"
            ExerciseSessionRecord.EXERCISE_TYPE_TENNIS -> "Tennis"
            ExerciseSessionRecord.EXERCISE_TYPE_TABLE_TENNIS -> "Table Tennis"
            ExerciseSessionRecord.EXERCISE_TYPE_SQUASH -> "Squash"
            ExerciseSessionRecord.EXERCISE_TYPE_RACQUETBALL -> "Racquetball"
            ExerciseSessionRecord.EXERCISE_TYPE_BASEBALL,
            ExerciseSessionRecord.EXERCISE_TYPE_SOFTBALL -> "Baseball"
            ExerciseSessionRecord.EXERCISE_TYPE_GOLF -> "Golf"
            ExerciseSessionRecord.EXERCISE_TYPE_BOXING -> "Boxing"
            ExerciseSessionRecord.EXERCISE_TYPE_MARTIAL_ARTS -> "Martial Arts"
            ExerciseSessionRecord.EXERCISE_TYPE_FENCING -> "Fencing"
            ExerciseSessionRecord.EXERCISE_TYPE_GYMNASTICS -> "Gymnastics"
            ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> "Calisthenics"
            ExerciseSessionRecord.EXERCISE_TYPE_DANCING -> "Dancing"
            ExerciseSessionRecord.EXERCISE_TYPE_ROCK_CLIMBING -> "Climbing"
            ExerciseSessionRecord.EXERCISE_TYPE_SKATING -> "Skating"
            ExerciseSessionRecord.EXERCISE_TYPE_SKIING,
            ExerciseSessionRecord.EXERCISE_TYPE_SNOWBOARDING,
            ExerciseSessionRecord.EXERCISE_TYPE_SNOWSHOEING -> "Winter Sports"
            ExerciseSessionRecord.EXERCISE_TYPE_SURFING,
            ExerciseSessionRecord.EXERCISE_TYPE_PADDLING,
            ExerciseSessionRecord.EXERCISE_TYPE_SAILING -> "Water Sports"
            ExerciseSessionRecord.EXERCISE_TYPE_WHEELCHAIR -> "Wheelchair"
            ExerciseSessionRecord.EXERCISE_TYPE_GUIDED_BREATHING -> "Breathwork"
            ExerciseSessionRecord.EXERCISE_TYPE_OTHER_WORKOUT -> "Workout"
            else -> "Workout"
        }
    }
}
