package com.example

import com.example.data.db.DailyActivityEntity
import com.example.data.db.SleepSessionEntity
import com.example.data.db.VitalSampleEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.model.DateRangeBounds
import com.example.data.model.Formatters
import com.example.data.model.RangeMode
import com.example.data.model.UnitSystem
import com.example.data.repository.ExportRepository
import com.example.data.repository.HealthRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class QorePulseUnitTest {

    @Test
    fun formatters_distinguishNullFromZero() {
        assertEquals("—", Formatters.formatSteps(null))
        assertEquals("0", Formatters.formatSteps(0L))
        assertEquals("—", Formatters.formatDurationMinutes(null))
        assertEquals("0m", Formatters.formatDurationMinutes(0))
        assertEquals("—", Formatters.formatDistance(null, UnitSystem.METRIC))
        assertEquals("0.00 km", Formatters.formatDistance(0.0, UnitSystem.METRIC))
        assertEquals("—", Formatters.formatTemperature(null, UnitSystem.METRIC))
        assertEquals("36.50°C", Formatters.formatTemperature(36.5, UnitSystem.METRIC))
        assertEquals("+0.40°C", Formatters.formatTemperature(0.4, UnitSystem.METRIC, isDelta = true))
    }

    @Test
    fun deltaComputation_returnsNullWhenPreviousMissingOrZero() {
        assertNull(Formatters.computePercentDelta(5000.0, null))
        assertNull(Formatters.computePercentDelta(5000.0, 0.0))
        assertNull(Formatters.computePercentDelta(null, 4000.0))
        assertEquals(25.0, Formatters.computePercentDelta(5000.0, 4000.0)!!, 0.001)
        assertEquals("+25%", Formatters.formatDeltaPill(25.0))
    }

    @Test
    fun aggregateActivityTotals_avoidsDoubleCountingSameDate() {
        val rows = listOf(
            DailyActivityEntity("2026-12-20", "com.pebble.plus", 6400, 4800.0, 310.0, 1850.0, 1L),
            DailyActivityEntity("2026-12-20", "com.google.android.gms", 4100, 3100.0, null, null, 2L),
            DailyActivityEntity("2026-12-21", "com.pebble.plus", 8200, 6150.0, 420.0, 1980.0, 3L)
        )
        val totals = HealthRepository.aggregateActivityTotals(rows)
        assertEquals(14600L, totals.steps)
        assertEquals(10950.0, totals.distanceMeters!!, 0.1)
        assertEquals(730.0, totals.activeCaloriesKcal!!, 0.1)
        assertEquals(2, totals.recordedDays)
    }

    @Test
    fun aggregateActivityTotals_emptyReturnsNullFields() {
        val totals = HealthRepository.aggregateActivityTotals(emptyList())
        assertNull(totals.steps)
        assertNull(totals.distanceMeters)
        assertNull(totals.activeCaloriesKcal)
        assertNull(totals.totalCaloriesKcal)
        assertEquals(0, totals.recordedDays)
    }

    @Test
    fun boundsFor_computesExpectedWindows() {
        val wed = LocalDate.of(2026, 12, 23) // Wednesday
        val week = HealthRepository.boundsFor(RangeMode.WEEK, wed)
        assertEquals(LocalDate.of(2026, 12, 21), week.start)
        assertEquals(LocalDate.of(2026, 12, 27), week.end)

        val month = HealthRepository.boundsFor(RangeMode.MONTH, wed)
        assertEquals(LocalDate.of(2026, 12, 1), month.start)
        assertEquals(LocalDate.of(2026, 12, 31), month.end)

        val custom = DateRangeBounds(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 14))
        assertEquals(custom, HealthRepository.boundsFor(RangeMode.CUSTOM, wed, custom))
    }

    @Test
    fun csvExport_omitsNullMetricsAndIncludesVerifiedValues() {
        val acts = listOf(
            DailyActivityEntity("2026-12-20", "com.pebble.plus", 7500, null, 250.0, null, 1L)
        )
        val sleeps = listOf(
            SleepSessionEntity("s1", "2026-12-20", 100L, 200L, 420, null, null, null, null, "com.pebble.plus", 1L)
        )
        val vitals = listOf(
            VitalSampleEntity("v1", "RESTING_HR", "2026-12-20", 300L, 58.0, "bpm", "com.pebble.plus")
        )
        val csv = ExportRepository.buildCsv(acts, sleeps, vitals)
        assertTrue(csv.contains("activity,2026-12-20,,steps,7500,count,com.pebble.plus"))
        assertFalse(csv.contains("distance"))
        assertTrue(csv.contains("sleep,2026-12-20,200,total_duration,420,min,com.pebble.plus"))
        assertFalse(csv.contains("deep"))
        assertTrue(csv.contains("vital,2026-12-20,300,RESTING_HR,58.0,bpm,com.pebble.plus"))
    }

    @Test
    fun profileAnalyzer_computesExpectedBaselinesAndZones() {
        val profile = com.example.data.prefs.UserProfile(
            name = "Rishi",
            age = 20,
            sex = com.example.data.prefs.BiologicalSex.MALE,
            heightCm = 175.0,
            weightKg = 70.0,
            focus = com.example.data.prefs.FitnessFocus.ACTIVITY,
            onboardingCompleted = true
        )
        val metrics = com.example.data.model.ProfileAnalyzer.calculate(profile)
        assertEquals(22.86, metrics.bmi, 0.05)
        assertEquals("Healthy range", metrics.bmiCategory)
        assertEquals(1699, metrics.estimatedBmrKcal) // 10*70 + 6.25*175 - 5*20 + 5
        assertEquals(194, metrics.estimatedMaxHrBpm)  // 208 - 14
        assertEquals(5, metrics.hrZones.size)
        assertEquals(10500, metrics.recommendedSteps)

        val emptySummary = com.example.data.model.ProfileAnalyzer.buildDailyAnalysisSummary(
            profile = profile,
            metrics = metrics,
            stepsToday = null,
            stepGoal = metrics.recommendedSteps,
            sleepMinutes = null,
            sleepGoalMinutes = metrics.recommendedSleepMinutes,
            restingHr = null,
            totalCalories = null,
            hrv = null,
            spo2 = null
        )
        assertTrue(emptySummary.contains("Rishi"))
        assertTrue(emptySummary.contains("Health Connect"))
    }

    @Test
    fun buildHeartRate24h_emptyReturnsNullStatsAndNoPoints() {
        val day = LocalDate.of(2026, 12, 24)
        val result = HealthRepository.buildHeartRate24h(
            hrSamples = emptyList(),
            restingHrSamples = emptyList(),
            preferredDate = day,
            zoneId = java.time.ZoneOffset.UTC
        )
        assertEquals(day, result.date)
        assertTrue(result.points.isEmpty())
        assertNull(result.minBpm)
        assertNull(result.maxBpm)
        assertNull(result.avgBpm)
        assertNull(result.latestBpm)
        assertEquals(0, result.sampleCount)
    }

    @Test
    fun buildHeartRate24h_selectsPreferredDateAndBucketsDenseStreams() {
        val zone = java.time.ZoneOffset.UTC
        val day = LocalDate.of(2026, 12, 24)
        val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()

        // 120 samples spaced 5 min apart (10 hours) -> should bucket into 15-min intervals
        val denseSamples = (0 until 120).map { i ->
            VitalSampleEntity(
                sampleId = "hr_$i",
                metricType = "HEART_RATE",
                dateIso = day.toString(),
                timestampMillis = dayStart + i * 5L * 60L * 1000L,
                value = 60.0 + (i % 40),
                unit = "bpm",
                sourcePackage = "com.pebble.plus"
            )
        }
        val rhr = listOf(
            VitalSampleEntity(
                sampleId = "rhr_1",
                metricType = "RESTING_HR",
                dateIso = day.toString(),
                timestampMillis = dayStart + 6L * 3600L * 1000L,
                value = 57.0,
                unit = "bpm",
                sourcePackage = "com.pebble.plus"
            )
        )
        val result = HealthRepository.buildHeartRate24h(denseSamples, rhr, day, zone)
        assertEquals(day, result.date)
        assertEquals(120, result.sampleCount)
        assertEquals(40, result.points.size) // 10 hours * 4 buckets/hr
        assertEquals(60.0, result.minBpm!!, 0.01)
        assertEquals(99.0, result.maxBpm!!, 0.01)
        assertEquals(57.0, result.restingHrBpm!!, 0.01)
        assertEquals(120, result.points.sumOf { it.sampleCount })

        // Fallback to latest available date when preferredDate has no samples
        val nextDay = day.plusDays(1)
        val fallback = HealthRepository.buildHeartRate24h(denseSamples, rhr, nextDay, zone)
        assertEquals(day, fallback.date)
        assertEquals(120, fallback.sampleCount)
    }

    @Test
    fun computeSleepBreakdown_preservesNullsAndCalculatesEfficiency() {
        val noStages = com.example.data.model.SleepSummary(
            sessionId = "s0",
            dateIso = "2026-12-22",
            startEpochMillis = 0L,
            endEpochMillis = 100L,
            totalMinutes = 420,
            deepMinutes = null,
            lightMinutes = null,
            remMinutes = null,
            awakeMinutes = null,
            sourcePackage = "com.pebble.plus",
            stages = emptyList()
        )
        val emptyBreakdown = HealthRepository.computeSleepBreakdown(listOf(noStages))
        assertFalse(emptyBreakdown.hasStages)
        assertNull(emptyBreakdown.deepMinutes)
        assertNull(emptyBreakdown.efficiencyPercent)

        val n1 = noStages.copy(
            sessionId = "s1",
            dateIso = "2026-12-23",
            totalMinutes = 450,
            deepMinutes = 90,
            lightMinutes = 240,
            remMinutes = 120,
            awakeMinutes = 30
        )
        val n2 = noStages.copy(
            sessionId = "s2",
            dateIso = "2026-12-24",
            totalMinutes = 410,
            deepMinutes = 70,
            lightMinutes = 220,
            remMinutes = 100,
            awakeMinutes = null // missing awake shouldn't drag down as zero
        )
        val avg = HealthRepository.computeSleepBreakdown(listOf(noStages, n1, n2))
        assertTrue(avg.hasStages)
        assertEquals(2, avg.sessionCountWithStages)
        assertEquals(80, avg.deepMinutes)
        assertEquals(230, avg.lightMinutes)
        assertEquals(110, avg.remMinutes)
        assertEquals(30, avg.awakeMinutes) // averaged only from non-null n1
        assertEquals(450, avg.totalStageMinutes)
        assertEquals(93, avg.efficiencyPercent) // 420 / 450 = 93.3%
    }

    @Test
    fun workoutEnrichment_computesOverlappingMetricsAndPreservesNulls() {
        val label = com.example.data.health.HealthConnectManager.mapExerciseTypeToLabel(
            androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
        )
        assertEquals("Running", label)

        val kcalSpans = listOf(
            com.example.data.health.HealthConnectManager.Companion.TimedSpanValue(1000L, 2000L, 120.0),
            com.example.data.health.HealthConnectManager.Companion.TimedSpanValue(2000L, 3000L, 150.0),
            com.example.data.health.HealthConnectManager.Companion.TimedSpanValue(5000L, 6000L, 90.0) // outside
        )
        val distSpans = listOf(
            com.example.data.health.HealthConnectManager.Companion.TimedSpanValue(5000L, 6000L, 1200.0) // outside
        )
        val hrPts = listOf(
            com.example.data.health.HealthConnectManager.Companion.TimedPointValue(1500L, 140.0),
            com.example.data.health.HealthConnectManager.Companion.TimedPointValue(2500L, 160.0),
            com.example.data.health.HealthConnectManager.Companion.TimedPointValue(4000L, 80.0) // outside
        )
        val enriched = com.example.data.health.HealthConnectManager.enrichWorkoutMetrics(
            startMillis = 1000L,
            endMillis = 3000L,
            activeKcalSpans = kcalSpans,
            distanceSpans = distSpans,
            hrPoints = hrPts
        )
        assertEquals(270.0, enriched.activeCaloriesKcal!!, 0.01)
        assertNull(enriched.distanceMeters) // no overlap stays null
        assertEquals(150.0, enriched.avgHeartRateBpm!!, 0.01)
        assertEquals(160.0, enriched.maxHeartRateBpm!!, 0.01)
    }

    @Test
    fun workoutAnalytics_hrZonesAndPaceFormatting() {
        val profile = com.example.data.prefs.UserProfile(
            name = "Test",
            age = 25,
            sex = com.example.data.prefs.BiologicalSex.MALE,
            heightCm = 175.0,
            weightKg = 70.0,
            focus = com.example.data.prefs.FitnessFocus.ACTIVITY,
            onboardingCompleted = true
        )
        val zones = com.example.data.model.ProfileAnalyzer.calculate(profile).hrZones

        // Empty HR samples return empty list (never invented)
        assertTrue(HealthRepository.computeHrZonePercentages(emptyList(), zones).isEmpty())

        // Samples across below-Z1, mid, and above-Z5 clamp properly and sum to 1.0
        val bpmSamples = listOf(80.0, 120.0, 145.0, 175.0, 210.0)
        val shares = HealthRepository.computeHrZonePercentages(bpmSamples, zones)
        assertEquals(zones.size, shares.size)
        assertEquals(1.0f, shares.sumOf { it.second.toDouble() }.toFloat(), 0.001f)

        // Pace/speed returns null when distance or duration missing/trivial
        assertNull(HealthRepository.formatWorkoutPaceOrSpeed("Running", 30, null, UnitSystem.METRIC))
        assertNull(HealthRepository.formatWorkoutPaceOrSpeed("Running", 30, 40.0, UnitSystem.METRIC))
        assertNull(HealthRepository.formatWorkoutPaceOrSpeed("Running", 0, 5000.0, UnitSystem.METRIC))

        val runPace = HealthRepository.formatWorkoutPaceOrSpeed("Running", 25, 5000.0, UnitSystem.METRIC)
        assertEquals("Avg pace", runPace?.first)
        assertEquals("5:00 /km", runPace?.second)

        val cycleSpeed = HealthRepository.formatWorkoutPaceOrSpeed("Cycling", 60, 24000.0, UnitSystem.METRIC)
        assertEquals("Avg speed", cycleSpeed?.first)
        assertEquals("24.0 km/h", cycleSpeed?.second)

        val runPaceImperial = HealthRepository.formatWorkoutPaceOrSpeed("Running", 30, 4828.032, UnitSystem.IMPERIAL)
        assertEquals("Avg pace", runPaceImperial?.first)
        assertEquals("10:00 /mi", runPaceImperial?.second)
    }

    @Test
    fun activitySeries_distinguishesActiveCaloriesFromTotalAndBuildsAllThreeMetrics() {
        val monday = LocalDate.of(2026, 12, 21)
        val tuesday = LocalDate.of(2026, 12, 22)
        val bounds = DateRangeBounds(monday, monday.plusDays(6))
        val rows = listOf(
            DailyActivityEntity(monday.toString(), "com.pebble.plus", 8100, 6200.0, null, 1950.0, 1L),
            DailyActivityEntity(tuesday.toString(), "com.pebble.plus", 9400, 7100.0, 340.0, 2100.0, 2L)
        )

        val stepsSeries = HealthRepository.buildActivitySeries(rows, RangeMode.WEEK, bounds) { it.steps?.toDouble() }
        val activeCalSeries = HealthRepository.buildActivitySeries(rows, RangeMode.WEEK, bounds) { it.activeCaloriesKcal }
        val distSeries = HealthRepository.buildActivitySeries(rows, RangeMode.WEEK, bounds) { it.distanceMeters }

        assertEquals(8100.0, stepsSeries[0].value!!, 0.01)
        assertEquals(9400.0, stepsSeries[1].value!!, 0.01)
        // Monday has totalCaloriesKcal=1950 but activeCaloriesKcal=null -> must stay null
        assertNull(activeCalSeries[0].value)
        assertEquals(340.0, activeCalSeries[1].value!!, 0.01)
        assertEquals(6200.0, distSeries[0].value!!, 0.01)
        assertEquals(7100.0, distSeries[1].value!!, 0.01)
    }

    @Test
    fun sourceFormattingAndBleMatching_handlesPblQore2AndOpaqueIds() {
        assertTrue(com.example.data.ble.BleDeviceRepository.isLikelyPebbleName("PBL Qore 2"))
        assertTrue(com.example.data.ble.BleDeviceRepository.isLikelyPebbleName("RS25P_1.00.09_261103"))
        assertFalse(com.example.data.ble.BleDeviceRepository.isLikelyPebbleName("OnePlus Nord Buds 3 Pro"))

        val hashed = Formatters.formatSourceName("J8ccc9e8bb73b3a28a5f03e75f668d19c")
        assertEquals("Synced App (J8ccc9…)", hashed)
        assertEquals("Pebble Qore", Formatters.formatSourceName("com.pebble.plus"))
    }

    @Test
    fun widgetSnapshot_honorsEmptyStateAndFormatsSyncedMetrics() {
        val day = LocalDate.of(2026, 12, 24)
        val prefs = com.example.data.prefs.AppPreferences(
            unitSystem = UnitSystem.METRIC,
            stepGoal = 8000,
            sleepGoalMinutes = 480
        )
        val empty = com.example.widget.QoreWidgetDataBuilder.buildSnapshot(
            prefs = prefs,
            todayActivities = emptyList(),
            recentSleep = null,
            recentVitals = emptyList(),
            today = day
        )
        assertFalse(empty.hasAnyData)
        assertEquals("—", empty.stepsText)
        assertEquals(0, empty.stepProgressPercent)
        assertEquals("No sync", empty.stepGoalBadgeText)
        assertEquals("—", empty.sleepDurationText)
        assertEquals("—", empty.heartValueText)
        assertEquals("—", empty.recoveryValueText)
        assertEquals("Tap sync", empty.syncStatusText)

        val synced = com.example.widget.QoreWidgetDataBuilder.buildSnapshot(
            prefs = prefs.copy(lastSyncMillis = 1766577600000L),
            todayActivities = listOf(
                DailyActivityEntity(day.toString(), "com.pebble.plus", 6000L, 4500.0, 280.0, 1750.0, 1L)
            ),
            recentSleep = SleepSessionEntity(
                sessionId = "sl1",
                dateIso = day.toString(),
                startEpochMillis = 100L,
                endEpochMillis = 200L,
                totalMinutes = 450,
                deepMinutes = 90,
                lightMinutes = 240,
                remMinutes = 90,
                awakeMinutes = 30,
                sourcePackage = "com.pebble.plus",
                updatedAtMillis = 1L
            ),
            recentVitals = listOf(
                VitalSampleEntity("rhr1", "RESTING_HR", day.toString(), 500L, 58.0, "bpm", "com.pebble.plus"),
                VitalSampleEntity("hrv1", "HRV_RMSSD", day.toString(), 510L, 44.0, "ms", "com.pebble.plus"),
                VitalSampleEntity("sp1", "SPO2", day.toString(), 520L, 98.0, "%", "com.pebble.plus")
            ),
            today = day
        )
        assertTrue(synced.hasAnyData)
        assertEquals(75, synced.stepProgressPercent)
        assertEquals("75%", synced.stepGoalBadgeText)
        assertEquals("280 kcal", synced.activeCaloriesText)
        assertEquals("4.50 km", synced.distanceText)
        assertEquals("7h 30m", synced.sleepDurationText)
        assertTrue(synced.sleepSubText.contains("93% eff"))
        assertEquals("Rest HR", synced.heartLabel)
        assertEquals("58 bpm", synced.heartValueText)
        assertEquals("HRV · SpO₂", synced.recoverySubText)
        assertEquals("44 ms · 98%", synced.recoveryValueText)
    }

    @Test
    fun sleepDialMath_computesClockAnglesTicksAndCountdown() {
        val zone = java.time.ZoneOffset.UTC
        val bed = java.time.ZonedDateTime.of(2026, 12, 25, 1, 40, 0, 0, zone).toInstant().toEpochMilli()
        val wake = java.time.ZonedDateTime.of(2026, 12, 25, 8, 50, 0, 0, zone).toInstant().toEpochMilli()

        // 1:40 AM -> (1 + 40/60)/12 * 360 = 50°
        assertEquals(50f, com.example.ui.components.SleepDialMath.clockDegreesFromTop(bed, zone), 0.1f)
        // 8:50 AM -> (8 + 50/60)/12 * 360 = 265°
        assertEquals(265f, com.example.ui.components.SleepDialMath.clockDegreesFromTop(wake, zone), 0.1f)

        val mid = (bed + wake) / 2L
        val ticks = com.example.ui.components.SleepDialMath.buildDialTicks(
            startMillis = bed,
            endMillis = wake,
            stages = listOf(
                com.example.data.model.SleepStageBlock(com.example.data.model.SleepStageType.DEEP, bed, mid),
                com.example.data.model.SleepStageBlock(com.example.data.model.SleepStageType.REM, mid + 1L, wake)
            ),
            zoneId = zone
        )
        assertEquals(com.example.ui.components.SleepDialMath.TOTAL_TICKS, ticks.size)
        val inWindow = ticks.filter { it.inSleepWindow }
        assertTrue(inWindow.any { it.stage == com.example.data.model.SleepStageType.DEEP })
        assertTrue(inWindow.any { it.stage == com.example.data.model.SleepStageType.REM })

        val status = com.example.ui.components.SleepDialMath.computeBedtimeStatusLabel(
            now = java.time.LocalTime.of(21, 10),
            bedtimeMinutesFromMidnight = 22 * 60 + 40
        )
        assertEquals("Starts in 1h 30m", status)
    }

    @Test
    fun sleepTimerMath_computesElapsedRemainingAndFormatting() {
        // Elapsed with prior accumulated 60s + 90s active = 150s
        val elapsed = com.example.ui.components.SleepTimerMath.computeElapsedMillis(
            isRunning = true,
            startedAtMillis = 10_000L,
            accumulatedMs = 60_000L,
            nowMillis = 100_000L
        )
        assertEquals(150_000L, elapsed)

        // Countdown remaining clamps cleanly at 0 when past endMillis
        assertEquals(
            45_000L,
            com.example.ui.components.SleepTimerMath.computeRemainingMillis(
                isRunning = true,
                endAtMillis = 145_000L,
                pausedRemainingMs = 0L,
                nowMillis = 100_000L
            )
        )
        assertEquals(
            0L,
            com.example.ui.components.SleepTimerMath.computeRemainingMillis(
                isRunning = true,
                endAtMillis = 90_000L,
                pausedRemainingMs = 0L,
                nowMillis = 100_000L
            )
        )

        val parts = com.example.ui.components.SleepTimerMath.formatTimerParts(3665L)
        assertEquals(Triple("01", "01", "05"), parts)
        assertEquals(0.5f, com.example.ui.components.SleepTimerMath.computeProgress(1800L, 3600L), 0.001f)
    }

    @Test
    fun readinessAnalyzer_returnsNullsWhenEmptyAndComputesPoorOrGoodReadiness() {
        val today = LocalDate.of(2026, 12, 25)
        val profile = com.example.data.prefs.UserProfile(weightKg = 70.75, heightCm = 175.0, age = 28)
        val metrics = com.example.data.model.ProfileAnalyzer.calculate(profile)

        val empty = com.example.data.model.ReadinessAnalyzer.compute(
            today = today,
            profile = profile,
            profileMetrics = metrics,
            stepGoal = 8000,
            sleepGoalMinutes = 480,
            recentActivities = emptyList(),
            recentSleeps = emptyList(),
            recentVitals = emptyList(),
            recentWorkouts = emptyList()
        )
        assertNull(empty.readinessPercent)
        assertNull(empty.stressLabel)
        assertNull(empty.trainingLoadRatio)
        assertNull(empty.vitalsOutOfRangeCount)
        assertEquals("Awaiting sync", empty.readinessLabel)

        val dayPrev = today.minusDays(1).toString()
        val dayCur = today.toString()
        val stressed = com.example.data.model.ReadinessAnalyzer.compute(
            today = today,
            profile = profile,
            profileMetrics = metrics,
            stepGoal = 8000,
            sleepGoalMinutes = 480,
            recentActivities = listOf(
                DailyActivityEntity(dayCur, "com.pebble.plus", 5000L, 3800.0, 210.0, 1850.0, 1L)
            ),
            recentSleeps = listOf(
                com.example.data.model.SleepSummary(
                    sessionId = "s_short",
                    dateIso = dayCur,
                    startEpochMillis = 0L,
                    endEpochMillis = 1L,
                    totalMinutes = 260,
                    deepMinutes = 40,
                    lightMinutes = 170,
                    remMinutes = 50,
                    awakeMinutes = 20,
                    sourcePackage = "com.pebble.plus",
                    stages = emptyList()
                )
            ),
            recentVitals = listOf(
                VitalSampleEntity("r1", "RESTING_HR", dayPrev, 100L, 58.0, "bpm", "com.pebble.plus"),
                VitalSampleEntity("r2", "RESTING_HR", dayCur, 200L, 74.0, "bpm", "com.pebble.plus"),
                VitalSampleEntity("h1", "HRV_RMSSD", dayPrev, 100L, 56.0, "ms", "com.pebble.plus"),
                VitalSampleEntity("h2", "HRV_RMSSD", dayCur, 200L, 31.0, "ms", "com.pebble.plus"),
                VitalSampleEntity("t1", "SKIN_TEMP_DELTA", dayCur, 200L, 1.1, "C", "com.pebble.plus")
            ),
            recentWorkouts = listOf(
                WorkoutSessionEntity(
                    sessionId = "w1",
                    dateIso = dayCur,
                    startEpochMillis = 1000L,
                    endEpochMillis = 4000L,
                    durationMinutes = 50,
                    exerciseType = 56,
                    exerciseLabel = "Running",
                    title = null,
                    activeCaloriesKcal = 350.0,
                    distanceMeters = 7200.0,
                    avgHeartRateBpm = 148.0,
                    maxHeartRateBpm = 168.0,
                    sourcePackage = "com.pebble.plus",
                    updatedAtMillis = 1L
                )
            )
        )
        assertTrue((stressed.readinessPercent ?: 100) < 62)
        assertTrue(stressed.summaryMessage.contains("Take it easy today"))
        assertTrue((stressed.vitalsOutOfRangeCount ?: 0) >= 1)
        assertTrue((stressed.trainingLoadRatio ?: 0.0) > 0.0)

        val calm = com.example.data.model.ReadinessAnalyzer.compute(
            today = today,
            profile = profile,
            profileMetrics = metrics,
            stepGoal = 8000,
            sleepGoalMinutes = 480,
            recentActivities = listOf(
                DailyActivityEntity(dayCur, "com.pebble.plus", 8200L, 6200.0, 340.0, 2000.0, 1L)
            ),
            recentSleeps = listOf(
                com.example.data.model.SleepSummary(
                    sessionId = "s_good",
                    dateIso = dayCur,
                    startEpochMillis = 0L,
                    endEpochMillis = 1L,
                    totalMinutes = 490,
                    deepMinutes = 100,
                    lightMinutes = 270,
                    remMinutes = 120,
                    awakeMinutes = 10,
                    sourcePackage = "com.pebble.plus",
                    stages = emptyList()
                )
            ),
            recentVitals = listOf(
                VitalSampleEntity("r1", "RESTING_HR", dayPrev, 100L, 58.0, "bpm", "com.pebble.plus"),
                VitalSampleEntity("r2", "RESTING_HR", dayCur, 200L, 55.0, "bpm", "com.pebble.plus"),
                VitalSampleEntity("h1", "HRV_RMSSD", dayPrev, 100L, 48.0, "ms", "com.pebble.plus"),
                VitalSampleEntity("h2", "HRV_RMSSD", dayCur, 200L, 64.0, "ms", "com.pebble.plus"),
                VitalSampleEntity("sp1", "SPO2", dayCur, 200L, 98.0, "%", "com.pebble.plus")
            ),
            recentWorkouts = emptyList()
        )
        assertTrue((calm.readinessPercent ?: 0) >= 80)
        assertEquals("Peace", calm.stressLabel)
        assertEquals(0, calm.vitalsOutOfRangeCount)
        assertTrue((calm.bodyEnergyPercent ?: 0) >= 75)
    }

    @Test
    fun sleepEnrichment_correlatesOvernightVitalsAndComputesScoreAndRatios() {
        val bedMs = 1_766_600_000_000L
        val wakeMs = bedMs + 480L * 60_000L // 8h in bed
        val midMs = (bedMs + wakeMs) / 2L

        val session = com.example.data.model.SleepSummary(
            sessionId = "sleep_full",
            dateIso = "2026-12-25",
            startEpochMillis = bedMs,
            endEpochMillis = wakeMs,
            totalMinutes = 450,
            deepMinutes = 95,
            lightMinutes = 240,
            remMinutes = 115,
            awakeMinutes = 30,
            sourcePackage = "com.pebble.plus",
            stages = emptyList()
        )
        val vitals = listOf(
            // Outside window (should be ignored for overnight HR)
            VitalSampleEntity("hr_out", "HEART_RATE", "2026-12-25", wakeMs + 600_000L, 118.0, "bpm", "com.pebble.plus"),
            // Inside sleep window
            VitalSampleEntity("hr_1", "HEART_RATE", "2026-12-25", bedMs + 60_000L, 54.0, "bpm", "com.pebble.plus"),
            VitalSampleEntity("hr_2", "HEART_RATE", "2026-12-25", midMs, 58.0, "bpm", "com.pebble.plus"),
            VitalSampleEntity("sp_1", "SPO2", "2026-12-25", midMs, 97.0, "%", "com.pebble.plus"),
            VitalSampleEntity("sp_2", "SPO2", "2026-12-25", wakeMs - 60_000L, 99.0, "%", "com.pebble.plus"),
            VitalSampleEntity("hrv_1", "HRV_RMSSD", "2026-12-25", midMs, 62.0, "ms", "com.pebble.plus"),
            VitalSampleEntity("temp_1", "BODY_TEMP", "2026-12-25", midMs, 36.4, "C", "com.pebble.plus"),
            VitalSampleEntity("td_1", "SKIN_TEMP_DELTA", "2026-12-25", midMs, -0.15, "C", "com.pebble.plus"),
            VitalSampleEntity("resp_1", "RESPIRATORY_RATE", "2026-12-25", midMs, 14.5, "brpm", "com.pebble.plus")
        )

        val enriched = HealthRepository.enrichSingleSleep(session, vitals, sleepGoalMinutes = 480)
        assertEquals(480, enriched.inBedMinutes)
        assertTrue((enriched.sleepScore ?: 0) >= 85)
        assertEquals(94, enriched.stageRatio?.efficiencyPercent)
        assertTrue((enriched.stageRatio?.restorativePercent ?: 0f) > 45f)
        val vitalsOv = enriched.overnightVitals!!
        assertEquals(56.0, vitalsOv.avgHeartRateBpm!!, 0.01)
        assertEquals(98.0, vitalsOv.avgSpO2Percent!!, 0.01)
        assertEquals(97.0, vitalsOv.minSpO2Percent!!, 0.01)
        assertEquals(62.0, vitalsOv.avgHrvMs!!, 0.01)
        assertEquals(36.4, vitalsOv.avgBodyTempCelsius!!, 0.01)
        assertEquals(-0.15, vitalsOv.avgSkinTempDeltaCelsius!!, 0.01)
        assertEquals(14.5, vitalsOv.avgRespiratoryRateBrpm!!, 0.01)
        assertTrue(enriched.summaryText?.contains("HR 56 bpm") == true)
        assertTrue(enriched.summaryText?.contains("SpO₂ 98%") == true)
        assertTrue(enriched.summaryText?.contains("HRV 62 ms") == true)

        val sports = HealthRepository.computeSportsBreakdown(
            listOf(
                WorkoutSessionEntity("w1", "2026-12-24", 1L, 2L, 30, 56, "Running", null, 240.0, 5000.0, 150.0, 170.0, "com.pebble.plus", 1L),
                WorkoutSessionEntity("w2", "2026-12-25", 3L, 4L, 45, 56, "Running", null, 360.0, 7500.0, 156.0, 175.0, "com.pebble.plus", 1L),
                WorkoutSessionEntity("w3", "2026-12-25", 5L, 6L, 25, 8, "Cycling", null, 180.0, 9000.0, 132.0, 150.0, "com.pebble.plus", 1L)
            )
        )
        assertEquals(2, sports.size)
        assertEquals("Running", sports.first().exerciseLabel)
        assertEquals(2, sports.first().sessionCount)
        assertEquals(75, sports.first().totalDurationMinutes)
        assertEquals(153.0, sports.first().avgHeartRateBpm!!, 0.01)
    }

    @Test
    fun pebbleCapabilityCatalog_evaluatesSyncedAndMissingCapabilities() {
        val snap = com.example.data.model.PebbleCapabilityCatalog.evaluate(
            missingPermissionLabels = setOf("Respiratory"),
            activityTotals = com.example.data.model.ActivityTotals(steps = 7500L, workoutMinutes = 40, workoutCount = 1),
            latestSleep = null,
            vitalSummaries = emptyMap(),
            readiness = com.example.data.model.ReadinessDashboardState(readinessPercent = 82),
            workoutCount = 1,
            bleConnected = true
        )
        assertTrue(snap.totalCount >= 16)
        assertEquals(
            com.example.data.model.TrackerMetricAvailability.ACTIVE,
            snap.items.first { it.id == "steps" }.availability
        )
        assertEquals(
            com.example.data.model.TrackerMetricAvailability.PERMISSION_REQUIRED,
            snap.items.first { it.id == "respiratory_rate" }.availability
        )
        assertEquals(
            com.example.data.model.TrackerMetricAvailability.AWAITING_DEVICE_SYNC,
            snap.items.first { it.id == "sleep_duration_score" }.availability
        )
    }

    @Test
    fun heroPeriodForHour_coversAllFourTimeWindowsAcross24Hours() {
        (5..11).forEach { hr ->
            assertEquals(com.example.data.model.HeroTimePeriod.MORNING, Formatters.heroPeriodForHour(hr))
            assertEquals("Good morning", Formatters.greetingForHour(hr))
        }
        (12..16).forEach { hr ->
            assertEquals(com.example.data.model.HeroTimePeriod.AFTERNOON, Formatters.heroPeriodForHour(hr))
            assertEquals("Good afternoon", Formatters.greetingForHour(hr))
        }
        (17..20).forEach { hr ->
            assertEquals(com.example.data.model.HeroTimePeriod.EVENING, Formatters.heroPeriodForHour(hr))
            assertEquals("Good evening", Formatters.greetingForHour(hr))
        }
        (listOf(21, 22, 23, 0, 1, 2, 3, 4)).forEach { hr ->
            assertEquals(com.example.data.model.HeroTimePeriod.NIGHT, Formatters.heroPeriodForHour(hr))
            assertEquals("Rest well", Formatters.greetingForHour(hr))
        }
    }
}
