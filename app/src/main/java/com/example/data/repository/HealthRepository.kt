package com.example.data.repository

import com.example.data.db.BleDeviceEntity
import com.example.data.db.DailyActivityEntity
import com.example.data.db.QoreDao
import com.example.data.db.SleepSessionEntity
import com.example.data.db.SyncLogEntity
import com.example.data.db.VitalSampleEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.health.HealthConnectManager
import com.example.data.model.ActivityTotals
import com.example.data.model.DateRangeBounds
import com.example.data.model.HealthConnectAvailability
import com.example.data.model.HeartRate24hData
import com.example.data.model.HeartRateTrendPoint
import com.example.data.model.MetricSeriesPoint
import com.example.data.model.RangeMode
import com.example.data.model.SleepStageBlock
import com.example.data.model.SleepStageBreakdown
import com.example.data.model.SleepStageType
import com.example.data.model.SleepSummary
import com.example.data.model.SyncResult
import com.example.data.model.SyncStatus
import com.example.data.model.VitalSummary
import com.example.data.model.VitalType
import com.example.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

data class ArchiveStats(
    val activityDaysCount: Int = 0,
    val sleepSessionsCount: Int = 0,
    val vitalSamplesCount: Int = 0,
    val workoutsCount: Int = 0,
    val earliestDateIso: String? = null
)

class HealthRepository(
    private val dao: QoreDao,
    val healthConnect: HealthConnectManager,
    private val prefs: UserPreferencesRepository
) {

    val distinctSources: Flow<List<String>> = dao.observeDistinctSources()
    val recentSyncLogs: Flow<List<SyncLogEntity>> = dao.observeRecentSyncLogs()
    val bleDevices: Flow<List<BleDeviceEntity>> = dao.observeBleDevices()

    val activityRowCount: Flow<Int> = dao.observeActivityRowCount()
    val sleepRowCount: Flow<Int> = dao.observeSleepCount()
    val vitalRowCount: Flow<Int> = dao.observeVitalCount()
    val workoutRowCount: Flow<Int> = dao.observeWorkoutCount()
    val earliestActivityDate: Flow<String?> = dao.observeEarliestActivityDate()

    fun observeActivities(range: DateRangeBounds, source: String?): Flow<List<DailyActivityEntity>> =
        dao.observeActivities(range.start.toString(), range.end.toString(), source)

    fun observeWorkouts(range: DateRangeBounds, source: String?): Flow<List<WorkoutSessionEntity>> =
        dao.observeWorkouts(range.start.toString(), range.end.toString(), source)

    fun observeSleepSummaries(range: DateRangeBounds, source: String?): Flow<List<SleepSummary>> =
        dao.observeSleepSessions(range.start.toString(), range.end.toString(), source)
            .map { sessions ->
                if (sessions.isEmpty()) return@map emptyList()
                val stageMap = withContext(Dispatchers.IO) {
                    dao.getStagesForSessions(sessions.map { it.sessionId }).groupBy { it.sessionId }
                }
                sessions.map { it.toSummary(stageMap[it.sessionId].orEmpty()) }
            }

    fun observeVitals(range: DateRangeBounds, source: String?): Flow<List<VitalSampleEntity>> =
        dao.observeVitals(range.start.toString(), range.end.toString(), source)

    suspend fun getActivitiesSnapshot(range: DateRangeBounds, source: String?): List<DailyActivityEntity> =
        withContext(Dispatchers.IO) {
            dao.getActivitiesSnapshot(range.start.toString(), range.end.toString(), source)
        }

    suspend fun getHeartRateForWorkout(
        startMillis: Long,
        endMillis: Long,
        source: String?
    ): List<VitalSampleEntity> = withContext(Dispatchers.IO) {
        dao.getVitalsBetweenMillis(
            metricType = VitalType.HEART_RATE.name,
            startMillis = startMillis,
            endMillis = endMillis,
            source = source
        )
    }

    suspend fun getTodayStepCount(dateIso: String, source: String?): Long? = withContext(Dispatchers.IO) {
        val rows = dao.getActivitiesSnapshot(dateIso, dateIso, source)
        aggregateActivityTotals(rows).steps
    }

    suspend fun syncFromHealthConnect(
        daysBack: Long = 30L,
        originLabel: String = "Manual"
    ): SyncResult = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        when (healthConnect.checkAvailability()) {
            HealthConnectAvailability.UNAVAILABLE -> {
                val res = SyncResult(
                    status = SyncStatus.UNAVAILABLE,
                    recordsSynced = 0,
                    message = "Health Connect is not installed on this device."
                )
                logSync(started, res)
                return@withContext res
            }
            HealthConnectAvailability.UPDATE_REQUIRED -> {
                val res = SyncResult(
                    status = SyncStatus.UNAVAILABLE,
                    recordsSynced = 0,
                    message = "Health Connect needs an update from Google Play."
                )
                logSync(started, res)
                return@withContext res
            }
            HealthConnectAvailability.AVAILABLE -> Unit
        }

        val granted = healthConnect.getGrantedPermissions()
        if (granted.isEmpty()) {
            val res = SyncResult(
                status = SyncStatus.PERMISSION_DENIED,
                recordsSynced = 0,
                message = "No Health Connect read permissions granted yet."
            )
            logSync(started, res)
            return@withContext res
        }

        return@withContext try {
            val payload = healthConnect.readWindow(daysBack)
            if (payload.activities.isNotEmpty()) dao.upsertActivities(payload.activities)
            if (payload.sleepSessions.isNotEmpty()) {
                dao.replaceSleepData(payload.sleepSessions, payload.sleepStages)
            }
            if (payload.vitals.isNotEmpty()) dao.upsertVitals(payload.vitals)
            if (payload.workouts.isNotEmpty()) dao.upsertWorkouts(payload.workouts)

            val total = payload.activities.size + payload.sleepSessions.size +
                payload.vitals.size + payload.workouts.size
            val status = when {
                payload.skippedMetrics.isEmpty() -> SyncStatus.SUCCESS
                else -> SyncStatus.PARTIAL
            }
            val workoutPart = if (payload.workouts.isNotEmpty()) " (${payload.workouts.size} workout(s))" else ""
            val msg = when {
                total == 0 && payload.skippedMetrics.isEmpty() ->
                    "Connected. No records written to Health Connect yet."
                payload.skippedMetrics.isNotEmpty() ->
                    "Synced $total entries$workoutPart. Missing: ${payload.skippedMetrics.joinToString(", ")}."
                else ->
                    "Archived $total Health Connect entries$workoutPart locally."
            }
            val res = SyncResult(status, total, msg, payload.skippedMetrics, System.currentTimeMillis())
            prefs.setLastSyncMillis(res.timestampMillis)
            logSync(started, res, originLabel)
            res
        } catch (e: Exception) {
            val res = SyncResult(
                status = SyncStatus.ERROR,
                recordsSynced = 0,
                message = e.localizedMessage ?: "Sync failed unexpectedly."
            )
            logSync(started, res, originLabel)
            res
        }
    }

    suspend fun clearAllHealthArchive() = withContext(Dispatchers.IO) {
        dao.clearAllHealthData()
    }

    private suspend fun logSync(started: Long, result: SyncResult, originLabel: String = "Manual") {
        dao.insertSyncLog(
            SyncLogEntity(
                startedAtMillis = started,
                finishedAtMillis = result.timestampMillis,
                status = result.status.name,
                recordsSynced = result.recordsSynced,
                message = "[$originLabel] ${result.message}"
            )
        )
    }

    // ── Pure Aggregation Helpers (Tested directly in JVM unit tests) ──────────

    companion object {

        fun boundsFor(
            mode: RangeMode,
            anchor: LocalDate,
            customBounds: DateRangeBounds? = null
        ): DateRangeBounds = when (mode) {
            RangeMode.DAY -> DateRangeBounds(anchor, anchor)
            RangeMode.WEEK -> {
                val start = anchor.with(DayOfWeek.MONDAY)
                DateRangeBounds(start, start.plusDays(6))
            }
            RangeMode.MONTH -> {
                val ym = YearMonth.from(anchor)
                DateRangeBounds(ym.atDay(1), ym.atEndOfMonth())
            }
            RangeMode.YEAR -> {
                DateRangeBounds(LocalDate.of(anchor.year, 1, 1), LocalDate.of(anchor.year, 12, 31))
            }
            RangeMode.CUSTOM -> customBounds ?: DateRangeBounds(anchor.minusDays(6), anchor)
        }

        fun previousBounds(mode: RangeMode, current: DateRangeBounds): DateRangeBounds {
            val days = java.time.temporal.ChronoUnit.DAYS.between(current.start, current.end) + 1
            return when (mode) {
                RangeMode.MONTH -> {
                    val prev = YearMonth.from(current.start).minusMonths(1)
                    DateRangeBounds(prev.atDay(1), prev.atEndOfMonth())
                }
                RangeMode.YEAR -> {
                    val prevYear = current.start.year - 1
                    DateRangeBounds(LocalDate.of(prevYear, 1, 1), LocalDate.of(prevYear, 12, 31))
                }
                else -> DateRangeBounds(current.start.minusDays(days), current.end.minusDays(days))
            }
        }

        /**
         * Aggregates daily rows per date without fabricating zeros.
         * If multiple sources exist on the same date, picks the highest reported count for steps/calories
         * to minimize double-counting when "All Sources" is selected.
         */
        fun aggregateActivityTotals(rows: List<DailyActivityEntity>): ActivityTotals {
            if (rows.isEmpty()) return ActivityTotals()
            val byDate = rows.groupBy { it.dateIso }
            val stepValues = byDate.values.mapNotNull { dayRows ->
                dayRows.mapNotNull { it.steps }.maxOrNull()
            }
            val distValues = byDate.values.mapNotNull { dayRows ->
                dayRows.mapNotNull { it.distanceMeters }.maxOrNull()
            }
            val activeValues = byDate.values.mapNotNull { dayRows ->
                dayRows.mapNotNull { it.activeCaloriesKcal }.maxOrNull()
            }
            val totalValues = byDate.values.mapNotNull { dayRows ->
                dayRows.mapNotNull { it.totalCaloriesKcal }.maxOrNull()
            }
            return ActivityTotals(
                steps = if (stepValues.isNotEmpty()) stepValues.sum() else null,
                distanceMeters = if (distValues.isNotEmpty()) distValues.sum() else null,
                activeCaloriesKcal = if (activeValues.isNotEmpty()) activeValues.sum() else null,
                totalCaloriesKcal = if (totalValues.isNotEmpty()) totalValues.sum() else null,
                recordedDays = byDate.size
            )
        }

        fun buildActivitySeries(
            rows: List<DailyActivityEntity>,
            mode: RangeMode,
            bounds: DateRangeBounds,
            selector: (DailyActivityEntity) -> Double?
        ): List<MetricSeriesPoint> {
            val byDate = rows.groupBy { it.dateIso }
            fun valueForDate(date: LocalDate): Double? {
                val list = byDate[date.toString()] ?: return null
                return list.mapNotNull(selector).maxOrNull()
            }

            return when (mode) {
                RangeMode.YEAR -> {
                    (1..12).map { m ->
                        val ym = YearMonth.of(bounds.start.year, m)
                        val vals = (1..ym.lengthOfMonth()).mapNotNull { d -> valueForDate(ym.atDay(d)) }
                        MetricSeriesPoint(
                            key = "${bounds.start.year}-$m",
                            label = ym.month.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            subLabel = ym.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            value = if (vals.isNotEmpty()) vals.average() else null,
                            date = ym.atDay(1)
                        )
                    }
                }
                RangeMode.WEEK -> {
                    (0..6).map { offset ->
                        val d = bounds.start.plusDays(offset.toLong())
                        MetricSeriesPoint(
                            key = d.toString(),
                            label = d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            subLabel = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            value = valueForDate(d),
                            date = d
                        )
                    }
                }
                else -> {
                    val totalDays = java.time.temporal.ChronoUnit.DAYS.between(bounds.start, bounds.end).toInt()
                    val stepDays = if (totalDays > 35) (totalDays / 12).coerceAtLeast(1) else 1
                    var cursor = bounds.start
                    val pts = mutableListOf<MetricSeriesPoint>()
                    while (!cursor.isAfter(bounds.end)) {
                        val bucketEnd = cursor.plusDays((stepDays - 1).toLong()).coerceAtMost(bounds.end)
                        val vals = mutableListOf<Double>()
                        var d = cursor
                        while (!d.isAfter(bucketEnd)) {
                            valueForDate(d)?.let { vals += it }
                            d = d.plusDays(1)
                        }
                        pts += MetricSeriesPoint(
                            key = cursor.toString(),
                            label = cursor.dayOfMonth.toString(),
                            subLabel = "${cursor.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${cursor.dayOfMonth}",
                            value = if (vals.isNotEmpty()) vals.average() else null,
                            date = cursor
                        )
                        cursor = cursor.plusDays(stepDays.toLong())
                    }
                    pts
                }
            }
        }

        fun summarizeVitals(samples: List<VitalSampleEntity>): Map<VitalType, VitalSummary> {
            val grouped = samples.groupBy { it.metricType }
            return VitalType.entries.associateWith { type ->
                val list = grouped[type.name].orEmpty()
                if (list.isEmpty()) {
                    VitalSummary(type, null, null, null, null, 0, null, null)
                } else {
                    val latest = list.maxByOrNull { it.timestampMillis }!!
                    val values = list.map { it.value }
                    VitalSummary(
                        type = type,
                        latestValue = latest.value,
                        minValue = values.minOrNull(),
                        maxValue = values.maxOrNull(),
                        avgValue = values.average(),
                        sampleCount = list.size,
                        latestTimestampMillis = latest.timestampMillis,
                        sourcePackage = latest.sourcePackage
                    )
                }
            }
        }

        /**
         * Builds a verified 24-hour heart rate curve for [preferredDate] (or the latest day with
         * HR readings in [hrSamples] when browsing a multi-day range). Never invents readings;
         * dense streams (>96 samples) are bucketed into 15-minute intervals preserving true min/max.
         */
        fun buildHeartRate24h(
            hrSamples: List<VitalSampleEntity>,
            restingHrSamples: List<VitalSampleEntity>,
            preferredDate: LocalDate,
            zoneId: ZoneId = ZoneId.systemDefault()
        ): HeartRate24hData {
            if (hrSamples.isEmpty()) {
                val rhrFallback = restingHrSamples
                    .filter { it.dateIso == preferredDate.toString() }
                    .maxByOrNull { it.timestampMillis }?.value
                    ?: restingHrSamples.maxByOrNull { it.timestampMillis }?.value
                return HeartRate24hData(date = preferredDate, restingHrBpm = rhrFallback)
            }

            val preferredIso = preferredDate.toString()
            val byDate = hrSamples.groupBy { it.dateIso }
            val targetIso = if (byDate.containsKey(preferredIso)) {
                preferredIso
            } else {
                byDate.keys.maxOrNull() ?: preferredIso
            }
            val targetDate = runCatching { LocalDate.parse(targetIso) }.getOrDefault(preferredDate)
            val daySamples = byDate[targetIso].orEmpty().sortedBy { it.timestampMillis }
            if (daySamples.isEmpty()) {
                return HeartRate24hData(date = targetDate)
            }

            val dayStartMillis = targetDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val bucketMs = 15L * 60L * 1000L // 15 minutes

            val points = if (daySamples.size > 96) {
                daySamples
                    .groupBy { ((it.timestampMillis - dayStartMillis).coerceAtLeast(0L)) / bucketMs }
                    .toSortedMap()
                    .values
                    .map { bucket ->
                        val avgTs = bucket.map { it.timestampMillis }.average().toLong()
                        val values = bucket.map { it.value }
                        val latestInBucket = bucket.maxByOrNull { it.timestampMillis }!!
                        HeartRateTrendPoint(
                            timestampMillis = avgTs,
                            hourFraction = ((avgTs - dayStartMillis).toFloat() / 3_600_000f).coerceIn(0f, 24f),
                            avgBpm = values.average(),
                            minBpm = values.minOrNull() ?: values.first(),
                            maxBpm = values.maxOrNull() ?: values.first(),
                            sampleCount = bucket.size,
                            sourcePackage = latestInBucket.sourcePackage
                        )
                    }
            } else {
                daySamples.map { sample ->
                    HeartRateTrendPoint(
                        timestampMillis = sample.timestampMillis,
                        hourFraction = ((sample.timestampMillis - dayStartMillis).toFloat() / 3_600_000f).coerceIn(0f, 24f),
                        avgBpm = sample.value,
                        minBpm = sample.value,
                        maxBpm = sample.value,
                        sampleCount = 1,
                        sourcePackage = sample.sourcePackage
                    )
                }
            }

            val allValues = daySamples.map { it.value }
            val latestSample = daySamples.maxByOrNull { it.timestampMillis }!!
            val matchingRhr = restingHrSamples
                .filter { it.dateIso == targetIso }
                .maxByOrNull { it.timestampMillis }?.value
                ?: restingHrSamples.maxByOrNull { it.timestampMillis }?.value

            return HeartRate24hData(
                date = targetDate,
                points = points,
                minBpm = allValues.minOrNull(),
                maxBpm = allValues.maxOrNull(),
                avgBpm = allValues.average(),
                latestBpm = latestSample.value,
                sampleCount = daySamples.size,
                restingHrBpm = matchingRhr,
                sourcePackage = latestSample.sourcePackage
            )
        }

        /**
         * Aggregates verified Deep, Light, REM, and Awake durations across one or more sessions.
         * Never turns missing (null) stages into zeros.
         */
        fun computeSleepBreakdown(sessions: List<SleepSummary>): SleepStageBreakdown {
            val staged = sessions.filter {
                (it.deepMinutes ?: 0) + (it.lightMinutes ?: 0) + (it.remMinutes ?: 0) + (it.awakeMinutes ?: 0) > 0
            }
            if (staged.isEmpty()) return SleepStageBreakdown()

            fun avgNonNull(selector: (SleepSummary) -> Int?): Int? {
                val vals = staged.mapNotNull(selector)
                return if (vals.isNotEmpty()) vals.average().toInt() else null
            }

            val deep = avgNonNull { it.deepMinutes }
            val light = avgNonNull { it.lightMinutes }
            val rem = avgNonNull { it.remMinutes }
            val awake = avgNonNull { it.awakeMinutes }
            val total = (deep ?: 0) + (light ?: 0) + (rem ?: 0) + (awake ?: 0)
            val asleep = (deep ?: 0) + (light ?: 0) + (rem ?: 0)
            val efficiency = if (total > 0 && awake != null) {
                ((asleep.toFloat() / total.toFloat()) * 100f).toInt().coerceIn(0, 100)
            } else {
                null
            }

            return SleepStageBreakdown(
                deepMinutes = deep,
                lightMinutes = light,
                remMinutes = rem,
                awakeMinutes = awake,
                totalStageMinutes = total,
                efficiencyPercent = efficiency,
                sessionCountWithStages = staged.size
            )
        }

        /**
         * Distributes real workout duration across Tanaka HR zones using recorded HR sample counts.
         * Returns empty list when no HR samples overlap the workout (never invents zone minutes).
         */
        fun computeHrZonePercentages(
            hrBpmValues: List<Double>,
            zones: List<com.example.data.model.HeartRateZone>
        ): List<Pair<com.example.data.model.HeartRateZone, Float>> {
            if (hrBpmValues.isEmpty() || zones.isEmpty()) return emptyList()
            val counts = IntArray(zones.size)
            hrBpmValues.forEach { bpmDouble ->
                val bpm = bpmDouble.toInt()
                val idx = zones.indexOfFirst { bpm in it.minBpm..it.maxBpm }.let { found ->
                    when {
                        found >= 0 -> found
                        bpm < zones.first().minBpm -> 0
                        else -> zones.lastIndex
                    }
                }
                counts[idx]++
            }
            val total = hrBpmValues.size.toFloat()
            return zones.mapIndexed { idx, zone -> zone to (counts[idx] / total) }
        }

        fun formatWorkoutPaceOrSpeed(
            exerciseLabel: String,
            durationMinutes: Int,
            distanceMeters: Double?,
            unitSystem: com.example.data.model.UnitSystem
        ): Pair<String, String>? {
            if (distanceMeters == null || distanceMeters <= 50.0 || durationMinutes <= 0) return null
            val distUnits = if (unitSystem == com.example.data.model.UnitSystem.IMPERIAL) {
                distanceMeters / 1609.344
            } else {
                distanceMeters / 1000.0
            }
            val unitSuffix = if (unitSystem == com.example.data.model.UnitSystem.IMPERIAL) "mi" else "km"
            val isSpeedSport = exerciseLabel.contains("Cycling", ignoreCase = true) ||
                exerciseLabel.contains("Bike", ignoreCase = true)
            return if (isSpeedSport) {
                val hours = durationMinutes / 60.0
                val speed = distUnits / hours
                "Avg speed" to String.format(Locale.getDefault(), "%.1f %s/h", speed, unitSuffix)
            } else {
                val minsPerUnit = durationMinutes / distUnits
                val whole = minsPerUnit.toInt()
                val secs = ((minsPerUnit - whole) * 60.0).toInt().coerceIn(0, 59)
                "Avg pace" to String.format(Locale.getDefault(), "%d:%02d /%s", whole, secs, unitSuffix)
            }
        }

        private fun SleepSessionEntity.toSummary(stages: List<com.example.data.db.SleepStageEntity>): SleepSummary =
            SleepSummary(
                sessionId = sessionId,
                dateIso = dateIso,
                startEpochMillis = startEpochMillis,
                endEpochMillis = endEpochMillis,
                totalMinutes = totalMinutes,
                deepMinutes = deepMinutes,
                lightMinutes = lightMinutes,
                remMinutes = remMinutes,
                awakeMinutes = awakeMinutes,
                sourcePackage = sourcePackage,
                stages = stages.map { st ->
                    SleepStageBlock(
                        stage = runCatching { SleepStageType.valueOf(st.stageType) }
                            .getOrDefault(SleepStageType.SLEEPING),
                        startEpochMillis = st.startEpochMillis,
                        endEpochMillis = st.endEpochMillis
                    )
                }
            )
    }
}
