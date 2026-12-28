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
import com.example.data.model.OvernightVitalKind
import com.example.data.model.RangeMode
import com.example.data.model.SleepOvernightAnalyzer
import com.example.data.model.SleepOvernightVitals
import com.example.data.model.SleepStageBlock
import com.example.data.model.SleepStageBreakdown
import com.example.data.model.SleepStageRatio
import com.example.data.model.SleepStageType
import com.example.data.model.SleepSummary
import com.example.data.model.SportModeSummary
import com.example.data.model.SyncResult
import com.example.data.model.SyncStatus
import com.example.data.model.VitalSummary
import com.example.data.model.VitalType
import com.example.data.prefs.UserPreferencesRepository
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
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

    suspend fun saveTrackedWorkout(entity: WorkoutSessionEntity) {
        withContext(Dispatchers.IO) {
            dao.upsertWorkouts(listOf(entity))
        }
    }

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

    fun observeVitalsByType(
        metricType: VitalType,
        range: DateRangeBounds,
        source: String?
    ): Flow<List<VitalSampleEntity>> =
        dao.observeVitalsByType(metricType.name, range.start.toString(), range.end.toString(), source)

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
        fun aggregateActivityTotals(
            rows: List<DailyActivityEntity>,
            workouts: List<WorkoutSessionEntity> = emptyList(),
            vitalSamples: List<VitalSampleEntity> = emptyList()
        ): ActivityTotals {
            val workoutMinutes = workouts.sumOf { it.durationMinutes }
            val workoutCount = workouts.size
            val floorsSamples = vitalSamples.filter { it.metricType == VitalType.FLOORS_CLIMBED.name }
            val floors = if (floorsSamples.isNotEmpty()) floorsSamples.sumOf { it.value } else null

            if (rows.isEmpty()) {
                return ActivityTotals(
                    workoutMinutes = workoutMinutes,
                    workoutCount = workoutCount,
                    floorsClimbed = floors
                )
            }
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
                recordedDays = byDate.size,
                workoutMinutes = workoutMinutes,
                workoutCount = workoutCount,
                floorsClimbed = floors
            )
        }

        /**
         * Derives a real resting/sleeping heart rate (10th percentile of real HEART_RATE samples
         * captured inside the user's latest sleep session) when no RestingHeartRateRecord exists.
         * Returns null when fewer than 5 real samples exist in the sleep window.
         */
        fun computeSleepRestingHrFallback(
            vitals: List<VitalSampleEntity>,
            sleep: SleepSummary?
        ): Double? {
            if (sleep == null) return null
            val hrValues = vitals
                .asSequence()
                .filter {
                    it.metricType == VitalType.HEART_RATE.name &&
                        it.timestampMillis in sleep.startEpochMillis..sleep.endEpochMillis &&
                        it.value in 30.0..180.0
                }
                .map { it.value }
                .sorted()
                .toList()
            if (hrValues.size < 5) return null
            val idx = ((hrValues.size - 1) * 0.10).toInt().coerceIn(0, hrValues.lastIndex)
            return hrValues[idx]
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
         * Removes duplicate vital samples representing the exact same measurement instant,
         * source package, and numeric value so repeated Health Connect refreshes never double-count.
         */
        fun deduplicateVitalSamples(samples: List<VitalSampleEntity>): List<VitalSampleEntity> {
            if (samples.size <= 1) return samples
            return samples.distinctBy { Triple(it.timestampMillis, it.sourcePackage, it.value) }
        }

        /**
         * Builds a verified intraday heart rate curve for [preferredDate] (or the latest day with
         * HR readings in [hrSamples] when [allowFallbackToLatestDay] is true). Never invents or
         * interpolates missing readings.
         *
         * - Uses exact local-timezone `[dayStartMillis, dayEndMillis)` boundaries so midnight and
         *   DST transitions (23h / 25h days) are handled accurately.
         * - When [minuteResolution] is true, readings sharing the same local minute are grouped
         *   strictly for visualization while preserving original min/max/avg/count and the exact
         *   latest sample timestamp. Single-reading minutes retain their original timestamp.
         * - When [allowFallbackToLatestDay] is false or [preferredDate] is in the future, returns
         *   an empty dataset for [preferredDate] instead of leaking another day's readings.
         */
        fun buildHeartRate24h(
            hrSamples: List<VitalSampleEntity>,
            restingHrSamples: List<VitalSampleEntity>,
            preferredDate: LocalDate,
            zoneId: ZoneId = ZoneId.systemDefault(),
            allowFallbackToLatestDay: Boolean = true,
            minuteResolution: Boolean = false,
            today: LocalDate = LocalDate.now(zoneId)
        ): HeartRate24hData {
            val dedupedHr = deduplicateVitalSamples(hrSamples)
            val dedupedRhr = deduplicateVitalSamples(restingHrSamples)

            fun dayWindow(date: LocalDate): Triple<Long, Long, Float> {
                val startMs = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
                val endMs = date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val hours = ((endMs - startMs).toFloat() / 3_600_000f).coerceIn(22f, 26f)
                return Triple(startMs, endMs, hours)
            }

            fun resolveRestingHr(date: LocalDate, startMs: Long, endMs: Long): Double? {
                val exactDay = dedupedRhr.filter { it.timestampMillis in startMs until endMs }
                    .maxByOrNull { it.timestampMillis }?.value
                    ?: dedupedRhr.filter { it.dateIso == date.toString() }
                        .maxByOrNull { it.timestampMillis }?.value
                return if (allowFallbackToLatestDay) {
                    exactDay ?: dedupedRhr.maxByOrNull { it.timestampMillis }?.value
                } else {
                    exactDay
                }
            }

            // Never fabricate or leak readings for future dates
            if (preferredDate.isAfter(today)) {
                val (_, _, futureHours) = dayWindow(preferredDate)
                return HeartRate24hData(
                    date = preferredDate,
                    dayHours = futureHours,
                    isMinuteResolution = minuteResolution,
                    isToday = false
                )
            }

            val preferredWindow = dayWindow(preferredDate)
            val preferredDaySamples = dedupedHr
                .filter { it.timestampMillis in preferredWindow.first until preferredWindow.second }
                .sortedBy { it.timestampMillis }

            val targetDate: LocalDate
            val dayStartMillis: Long
            val dayEndMillis: Long
            val dayHours: Float
            val daySamples: List<VitalSampleEntity>

            if (preferredDaySamples.isNotEmpty() || !allowFallbackToLatestDay) {
                targetDate = preferredDate
                dayStartMillis = preferredWindow.first
                dayEndMillis = preferredWindow.second
                dayHours = preferredWindow.third
                daySamples = preferredDaySamples
            } else {
                // Multi-day overview fallback: pick latest available non-future day in hrSamples
                val latestSampleDate = dedupedHr
                    .map { Instant.ofEpochMilli(it.timestampMillis).atZone(zoneId).toLocalDate() }
                    .filter { !it.isAfter(today) }
                    .maxOrNull()
                if (latestSampleDate == null) {
                    return HeartRate24hData(
                        date = preferredDate,
                        restingHrBpm = resolveRestingHr(preferredDate, preferredWindow.first, preferredWindow.second),
                        dayHours = preferredWindow.third,
                        isMinuteResolution = minuteResolution,
                        isToday = preferredDate == today
                    )
                }
                val fallbackWindow = dayWindow(latestSampleDate)
                targetDate = latestSampleDate
                dayStartMillis = fallbackWindow.first
                dayEndMillis = fallbackWindow.second
                dayHours = fallbackWindow.third
                daySamples = dedupedHr
                    .filter { it.timestampMillis in dayStartMillis until dayEndMillis }
                    .sortedBy { it.timestampMillis }
            }

            val isTargetToday = targetDate == today
            val matchingRhr = resolveRestingHr(targetDate, dayStartMillis, dayEndMillis)

            if (daySamples.isEmpty()) {
                return HeartRate24hData(
                    date = targetDate,
                    restingHrBpm = matchingRhr,
                    dayHours = dayHours,
                    isMinuteResolution = minuteResolution,
                    isToday = isTargetToday
                )
            }

            val points = when {
                minuteResolution -> {
                    val minuteMs = 60_000L
                    daySamples
                        .groupBy { (it.timestampMillis - dayStartMillis) / minuteMs }
                        .toSortedMap()
                        .values
                        .map { bucket ->
                            val latestInBucket = bucket.maxByOrNull { it.timestampMillis }!!
                            val ts = if (bucket.size == 1) {
                                bucket.first().timestampMillis
                            } else {
                                latestInBucket.timestampMillis
                            }
                            val values = bucket.map { it.value }
                            HeartRateTrendPoint(
                                timestampMillis = ts,
                                hourFraction = ((ts - dayStartMillis).toFloat() / 3_600_000f)
                                    .coerceIn(0f, dayHours),
                                avgBpm = values.average(),
                                minBpm = values.minOrNull() ?: values.first(),
                                maxBpm = values.maxOrNull() ?: values.first(),
                                sampleCount = bucket.size,
                                sourcePackage = latestInBucket.sourcePackage
                            )
                        }
                }
                daySamples.size > 96 -> {
                    val bucketMs = 15L * 60L * 1000L // 15 minutes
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
                                hourFraction = ((avgTs - dayStartMillis).toFloat() / 3_600_000f)
                                    .coerceIn(0f, dayHours),
                                avgBpm = values.average(),
                                minBpm = values.minOrNull() ?: values.first(),
                                maxBpm = values.maxOrNull() ?: values.first(),
                                sampleCount = bucket.size,
                                sourcePackage = latestInBucket.sourcePackage
                            )
                        }
                }
                else -> {
                    daySamples.map { sample ->
                        HeartRateTrendPoint(
                            timestampMillis = sample.timestampMillis,
                            hourFraction = ((sample.timestampMillis - dayStartMillis).toFloat() / 3_600_000f)
                                .coerceIn(0f, dayHours),
                            avgBpm = sample.value,
                            minBpm = sample.value,
                            maxBpm = sample.value,
                            sampleCount = 1,
                            sourcePackage = sample.sourcePackage
                        )
                    }
                }
            }

            val allValues = daySamples.map { it.value }
            val latestSample = daySamples.maxByOrNull { it.timestampMillis }!!

            return HeartRate24hData(
                date = targetDate,
                points = points,
                minBpm = allValues.minOrNull(),
                maxBpm = allValues.maxOrNull(),
                avgBpm = allValues.average(),
                latestBpm = latestSample.value,
                sampleCount = daySamples.size,
                restingHrBpm = matchingRhr,
                sourcePackage = latestSample.sourcePackage,
                dayHours = dayHours,
                isMinuteResolution = minuteResolution,
                isToday = isTargetToday,
                latestTimestampMillis = latestSample.timestampMillis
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
            val restorative = if (asleep > 0 && (deep != null || rem != null)) {
                ((((deep ?: 0) + (rem ?: 0)).toFloat() / asleep.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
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
                restorativePercent = restorative,
                sessionCountWithStages = staged.size
            )
        }

        /**
         * Enriches each sleep session with sleep score, sleep stage ratios, time in bed, summary,
         * and overnight vital averages (HR, SpO2, HRV, Body/Skin Temperature, Respiratory Rate)
         * recorded inside the sleep window. Never fabricates missing readings.
         */
        fun enrichSleepSummaries(
            sessions: List<SleepSummary>,
            vitalSamples: List<VitalSampleEntity>,
            sleepGoalMinutes: Int
        ): List<SleepSummary> = sessions.map { s -> enrichSingleSleep(s, vitalSamples, sleepGoalMinutes) }

        fun enrichSingleSleep(
            session: SleepSummary,
            vitalSamples: List<VitalSampleEntity>,
            sleepGoalMinutes: Int
        ): SleepSummary {
            val inBed = ((session.endEpochMillis - session.startEpochMillis) / 60_000L)
                .toInt()
                .coerceAtLeast(session.totalMinutes)

            val deep = session.deepMinutes
            val light = session.lightMinutes
            val rem = session.remMinutes
            val awake = session.awakeMinutes
            val stageTotal = (deep ?: 0) + (light ?: 0) + (rem ?: 0) + (awake ?: 0)
            val asleepTotal = (deep ?: 0) + (light ?: 0) + (rem ?: 0)

            val ratio = if (stageTotal > 0) {
                val eff = if (awake != null) {
                    ((asleepTotal.toFloat() / stageTotal.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                } else null
                SleepStageRatio(
                    deepPercent = deep?.let { (it * 100f / stageTotal).coerceIn(0f, 100f) },
                    lightPercent = light?.let { (it * 100f / stageTotal).coerceIn(0f, 100f) },
                    remPercent = rem?.let { (it * 100f / stageTotal).coerceIn(0f, 100f) },
                    awakePercent = awake?.let { (it * 100f / stageTotal).coerceIn(0f, 100f) },
                    restorativePercent = if (asleepTotal > 0 && (deep != null || rem != null)) {
                        (((deep ?: 0) + (rem ?: 0)) * 100f / asleepTotal).coerceIn(0f, 100f)
                    } else null,
                    efficiencyPercent = eff
                )
            } else {
                null
            }

            fun windowSamples(type: VitalType): List<VitalSampleEntity> {
                val inWindow = vitalSamples.filter {
                    it.metricType == type.name &&
                        it.timestampMillis in session.startEpochMillis..session.endEpochMillis
                }
                val sameSource = inWindow.filter { it.sourcePackage == session.sourcePackage }
                return sameSource.ifEmpty { inWindow }
            }

            val hrSamples = windowSamples(VitalType.HEART_RATE)
            val rhrDayFallback = vitalSamples.filter {
                it.metricType == VitalType.RESTING_HR.name && it.dateIso == session.dateIso
            }
            val spo2Samples = windowSamples(VitalType.SPO2)
            val hrvSamples = windowSamples(VitalType.HRV_RMSSD)
            val bodyTempSamples = windowSamples(VitalType.BODY_TEMP)
            val skinDeltaSamples = windowSamples(VitalType.SKIN_TEMP_DELTA)
            val respSamples = windowSamples(VitalType.RESPIRATORY_RATE)

            val hrValues = if (hrSamples.isNotEmpty()) hrSamples.map { it.value } else rhrDayFallback.map { it.value }
            val spo2Values = spo2Samples.map { it.value }
            val hrvValues = hrvSamples.map { it.value }
            val bodyTempValues = bodyTempSamples.map { it.value }
            val skinDeltaValues = skinDeltaSamples.map { it.value }
            val respValues = respSamples.map { it.value }

            // Strictly sleeping-window graphs & details (never mix daytime RHR fallback into sleeping curves)
            val hrSeries = SleepOvernightAnalyzer.buildSeries(
                kind = OvernightVitalKind.HEART_RATE,
                samples = hrSamples,
                sessionStartMillis = session.startEpochMillis,
                sessionEndMillis = session.endEpochMillis,
                stages = session.stages
            )
            val hrvSeries = SleepOvernightAnalyzer.buildSeries(
                kind = OvernightVitalKind.HRV,
                samples = hrvSamples,
                sessionStartMillis = session.startEpochMillis,
                sessionEndMillis = session.endEpochMillis,
                stages = session.stages
            )
            val spo2Series = SleepOvernightAnalyzer.buildSeries(
                kind = OvernightVitalKind.SPO2,
                samples = spo2Samples,
                sessionStartMillis = session.startEpochMillis,
                sessionEndMillis = session.endEpochMillis,
                stages = session.stages
            )
            val useBodyTemp = bodyTempSamples.isNotEmpty()
            val tempSeries = SleepOvernightAnalyzer.buildSeries(
                kind = OvernightVitalKind.TEMPERATURE,
                samples = if (useBodyTemp) bodyTempSamples else skinDeltaSamples,
                sessionStartMillis = session.startEpochMillis,
                sessionEndMillis = session.endEpochMillis,
                stages = session.stages,
                isTemperatureDelta = !useBodyTemp && skinDeltaSamples.isNotEmpty()
            )

            val overnight = SleepOvernightVitals(
                avgHeartRateBpm = if (hrValues.isNotEmpty()) hrValues.average() else null,
                minHeartRateBpm = hrValues.minOrNull(),
                maxHeartRateBpm = hrValues.maxOrNull(),
                avgSpO2Percent = if (spo2Values.isNotEmpty()) spo2Values.average() else null,
                minSpO2Percent = spo2Values.minOrNull(),
                avgHrvMs = if (hrvValues.isNotEmpty()) hrvValues.average() else null,
                avgBodyTempCelsius = if (bodyTempValues.isNotEmpty()) bodyTempValues.average() else null,
                avgSkinTempDeltaCelsius = if (skinDeltaValues.isNotEmpty()) skinDeltaValues.average() else null,
                avgRespiratoryRateBrpm = if (respValues.isNotEmpty()) respValues.average() else null,
                heartRateSeries = hrSeries,
                hrvSeries = hrvSeries,
                spo2Series = spo2Series,
                temperatureSeries = tempSeries
            )

            val score = computeSleepScore(
                totalMinutes = session.totalMinutes,
                sleepGoalMinutes = sleepGoalMinutes,
                ratio = ratio,
                overnight = overnight
            )

            val durText = com.example.data.model.Formatters.formatDurationMinutes(session.totalMinutes)
            val parts = mutableListOf("$durText asleep")
            parts += "Score $score/100"
            ratio?.restorativePercent?.let { rest ->
                parts += "${rest.roundToInt()}% restorative"
            }
            overnight.avgHeartRateBpm?.let { hr -> parts += "HR ${hr.roundToInt()} bpm" }
            overnight.avgSpO2Percent?.let { sp -> parts += "SpO₂ ${String.format(Locale.getDefault(), "%.0f", sp)}%" }
            overnight.avgHrvMs?.let { hrv -> parts += "HRV ${hrv.roundToInt()} ms" }

            return session.copy(
                sleepScore = score,
                inBedMinutes = inBed,
                stageRatio = ratio,
                overnightVitals = overnight,
                summaryText = parts.joinToString(" · ")
            )
        }

        fun computeSleepScore(
            totalMinutes: Int,
            sleepGoalMinutes: Int,
            ratio: SleepStageRatio?,
            overnight: SleepOvernightVitals?
        ): Int {
            val goal = sleepGoalMinutes.coerceAtLeast(180).toDouble()
            val durationRatio = (totalMinutes / goal).coerceIn(0.0, 1.05)
            val durationScore = durationRatio * 50.0

            val effScore = ratio?.efficiencyPercent?.let { eff ->
                (eff / 100.0).coerceIn(0.3, 1.0) * 25.0
            }

            val restScore = ratio?.restorativePercent?.let { rest ->
                // Optimal restorative (Deep + REM) ~ 40%
                (rest / 42.0).coerceIn(0.2, 1.05) * 25.0
            }

            val raw = if (effScore != null && restScore != null) {
                durationScore + effScore + restScore
            } else {
                // Without stage breakdowns, scale duration fairly up to 88 pts
                (durationRatio * 86.0)
            }

            val spO2Penalty = if ((overnight?.minSpO2Percent ?: 100.0) < 92.0) 6.0 else 0.0
            return (raw - spO2Penalty).roundToInt().coerceIn(15, 100)
        }

        fun computeSportsBreakdown(workouts: List<WorkoutSessionEntity>): List<SportModeSummary> {
            if (workouts.isEmpty()) return emptyList()
            return workouts.groupBy { it.exerciseLabel }
                .map { (label, list) ->
                    val cals = list.mapNotNull { it.activeCaloriesKcal }
                    val dists = list.mapNotNull { it.distanceMeters }
                    val hrs = list.mapNotNull { it.avgHeartRateBpm }
                    SportModeSummary(
                        exerciseLabel = label,
                        sessionCount = list.size,
                        totalDurationMinutes = list.sumOf { it.durationMinutes },
                        totalCaloriesKcal = if (cals.isNotEmpty()) cals.sum() else null,
                        totalDistanceMeters = if (dists.isNotEmpty()) dists.sum() else null,
                        avgHeartRateBpm = if (hrs.isNotEmpty()) hrs.average() else null
                    )
                }
                .sortedByDescending { it.totalDurationMinutes }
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
