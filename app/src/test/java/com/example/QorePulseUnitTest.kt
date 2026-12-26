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
import org.junit.Assert.assertNotNull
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

    @Test
    fun githubUpdater_normalizesReposAndEvaluatesNewerReleases() {
        val helper = com.example.data.update.GithubUpdateHelper
        assertEquals("rishi/QorePulse", helper.normalizeRepoSlug("rishi/QorePulse"))
        assertEquals("rishi/QorePulse", helper.normalizeRepoSlug("https://github.com/rishi/QorePulse"))
        assertEquals("rishi/QorePulse", helper.normalizeRepoSlug("https://github.com/rishi/QorePulse/releases/latest"))
        assertEquals("rishi/QorePulse", helper.normalizeRepoSlug("github.com/rishi/QorePulse.git"))
        assertNull(helper.normalizeRepoSlug("https://github.com/onlyowner"))
        assertNull(helper.normalizeRepoSlug("invalid repo with spaces/test"))

        assertEquals(14, helper.extractBuildNumber("debug-apk-build-14-1", "Debug APK Build #14"))
        assertEquals(7, helper.extractBuildNumber("v1.2.0", "Debug APK Build #7"))
        assertNull(helper.extractBuildNumber("v1.2.0", "Manual Release"))

        val installedAt = 1_766_600_000_000L
        val olderOrSame = com.example.data.update.GithubReleaseInfo(
            tagName = "debug-apk-build-4-1",
            title = "Debug APK Build #4",
            body = "",
            publishedAtMillis = installedAt - 30_000L,
            htmlUrl = "",
            apkAssetName = "QorePulse-debug-build-4.apk",
            apkDownloadUrl = "https://example.com/4.apk",
            apkSizeBytes = 12_000_000L,
            buildNumber = 4
        )
        val newerRelease = olderOrSame.copy(
            tagName = "debug-apk-build-5-1",
            title = "Debug APK Build #5",
            publishedAtMillis = installedAt + 120_000L,
            apkAssetName = "QorePulse-debug-build-5.apk",
            buildNumber = 5
        )

        // Newer publish time triggers update when no installedTag is saved yet
        assertFalse(helper.isUpdateAvailable(olderOrSame, installedAt, null, null, ignoreSkipped = false))
        assertTrue(helper.isUpdateAvailable(newerRelease, installedAt, null, null, ignoreSkipped = false))

        // Respects skipped tag during automatic launch check, but shows on manual check
        assertFalse(helper.isUpdateAvailable(newerRelease, installedAt, null, "debug-apk-build-5-1", ignoreSkipped = false))
        assertTrue(helper.isUpdateAvailable(newerRelease, installedAt, null, "debug-apk-build-5-1", ignoreSkipped = true))

        // Compares build numbers when installedTag is tracked
        assertFalse(helper.isUpdateAvailable(olderOrSame, installedAt, "debug-apk-build-4-1", null, ignoreSkipped = true))
        assertTrue(helper.isUpdateAvailable(newerRelease, installedAt + 999_999L, "debug-apk-build-4-1", null, ignoreSkipped = false))
    }

    @Test
    fun curvedDateStripMath_buildsWindowAndArcGeometry() {
        val anchor = LocalDate.of(2026, 12, 24)
        val window = com.example.ui.components.CurvedDateStripMath.buildDateWindow(
            maxDate = anchor,
            daysBack = 14
        )
        assertEquals(15, window.size)
        assertEquals(LocalDate.of(2026, 12, 10), window.first())
        assertEquals(anchor, window.last())

        val center = com.example.ui.components.CurvedDateStripMath.visualsForSlotOffset(0f)
        val oneAway = com.example.ui.components.CurvedDateStripMath.visualsForSlotOffset(1f)
        val twoAway = com.example.ui.components.CurvedDateStripMath.visualsForSlotOffset(-2f)

        // Symmetrical pronounced concave arc: center dips lowest (32.dp) and outer corners rise sharply
        assertEquals(32f, center.dropDp, 0.01f)
        assertTrue(center.dropDp - oneAway.dropDp >= 10f)
        assertTrue(oneAway.dropDp - twoAway.dropDp >= 10f)
        assertTrue(twoAway.dropDp <= 5f)
        assertEquals(1f, center.alpha, 0.001f)
        assertEquals(1f, center.focusProgress, 0.001f)
        assertTrue(center.alpha > oneAway.alpha && oneAway.alpha > twoAway.alpha)
        assertTrue(center.scale > oneAway.scale && oneAway.scale > twoAway.scale)

        // Calendar jumps far into an earlier year still yield a bounded window containing the date
        val oldDate = LocalDate.of(2023, 6, 15)
        val oldWindow = com.example.ui.components.CurvedDateStripMath.buildWindowContaining(
            selectedDate = oldDate,
            today = anchor,
            daysBack = 180
        )
        assertTrue(oldWindow.contains(oldDate))
        assertTrue(oldWindow.size <= 125)

        val todaySub = com.example.ui.components.CurvedDateStripMath.formatReadableDaySubtitle(anchor, anchor)
        val yesterdaySub = com.example.ui.components.CurvedDateStripMath.formatReadableDaySubtitle(anchor.minusDays(1), anchor)
        val earlierSub = com.example.ui.components.CurvedDateStripMath.formatReadableDaySubtitle(anchor.minusDays(3), anchor)
        assertTrue(todaySub.startsWith("Today ·"))
        assertTrue(yesterdaySub.startsWith("Yesterday ·"))
        assertFalse(earlierSub.startsWith("Today") || earlierSub.startsWith("Yesterday"))
    }

    @Test
    fun readinessRingMath_hitsCorrectSegmentsAcrossWrapAround() {
        val segs = listOf(
            -82f to 49f,  // 0: Readiness
            -12f to 27f,  // 1: Training Load
            35f to 47f,   // 2: Heart Rate
            102f to 45f,  // 3: Stress
            168f to 0.5f, // 4: SpO2 & Breathing
            188f to 30f,  // 5: HRV
            238f to 0.5f, // 6: Basics & Steps
            258f to 0.5f  // 7: Sleep
        )
        val math = com.example.ui.components.ReadinessRingMath
        assertEquals(0, math.findClosestSegmentIndex(-60f, segs))
        assertEquals(1, math.findClosestSegmentIndex(0f, segs))
        assertEquals(2, math.findClosestSegmentIndex(60f, segs))
        assertEquals(3, math.findClosestSegmentIndex(125f, segs))
        assertEquals(4, math.findClosestSegmentIndex(168f, segs))
        assertEquals(5, math.findClosestSegmentIndex(-155f, segs)) // 205 deg equivalent
        assertEquals(6, math.findClosestSegmentIndex(-122f, segs)) // 238 deg equivalent
        assertEquals(7, math.findClosestSegmentIndex(-102f, segs)) // 258 deg (Sleep)
        // Seam between Sleep (258 deg = -102 deg) and Readiness (-82 deg) resolves accurately
        assertEquals(7, math.findClosestSegmentIndex(-96f, segs))
        assertEquals(0, math.findClosestSegmentIndex(-88f, segs))
        assertEquals(-1, math.findClosestSegmentIndex(0f, emptyList()))
    }

    @Test
    fun sleepTrendMath_computesAveragesPreservesNullsAndSplitsRuns() {
        val endDate = LocalDate.of(2026, 12, 24)
        fun session(daysAgo: Long, totalMin: Int, deepMin: Int?) = com.example.data.model.SleepSummary(
            sessionId = "s_$daysAgo",
            dateIso = endDate.minusDays(daysAgo).toString(),
            startEpochMillis = 0L,
            endEpochMillis = totalMin * 60_000L,
            totalMinutes = totalMin,
            deepMinutes = deepMin,
            lightMinutes = null,
            remMinutes = null,
            awakeMinutes = null,
            sourcePackage = "com.pebble.plus",
            stages = emptyList()
        )

        // Day 0 = 6 days ago, Day 6 = endDate. Missing Day 2 and Day 3 (null gap).
        val sessions = listOf(
            session(6, 420, 80),  // idx 0
            session(5, 480, 100), // idx 1
            session(2, 450, null), // idx 4 (duration only, deep missing!)
            session(1, 510, 90),  // idx 5
            session(0, 390, 60)   // idx 6
        )
        val pts = com.example.ui.components.SleepTrendMath.buildWeeklyPoints(endDate, sessions)
        assertEquals(7, pts.size)
        assertEquals(endDate.minusDays(6), pts.first().date)
        assertEquals(endDate, pts.last().date)
        assertNull(pts[2].totalMinutes)
        assertNull(pts[3].totalMinutes)
        assertEquals(450, pts[4].totalMinutes)
        assertNull(pts[4].deepMinutes)

        val summary = com.example.ui.components.SleepTrendMath.summarize(pts, sleepGoalMinutes = 480)
        assertEquals(5, summary.recordedTotalDays)
        assertEquals(4, summary.recordedDeepDays)
        assertEquals((420 + 480 + 450 + 510 + 390) / 5.0, summary.avgTotalMinutes!!, 0.01)
        assertEquals((80 + 100 + 90 + 60) / 4.0, summary.avgDeepMinutes!!, 0.01)
        assertTrue(summary.yAxisMaxMinutes >= 600)
        assertEquals(0, summary.yAxisMaxMinutes % 120)

        val runs = com.example.ui.components.SleepTrendMath.contiguousNonNullRuns(pts)
        assertEquals(listOf(listOf(0, 1), listOf(4, 5, 6)), runs)

        // Y-axis coordinate maps 0 -> baseline and max -> top
        assertEquals(200f, com.example.ui.components.SleepTrendMath.yCoordinate(0.0, 20f, 180f, 600), 0.01f)
        assertEquals(20f, com.example.ui.components.SleepTrendMath.yCoordinate(600.0, 20f, 180f, 600), 0.01f)

        // Empty list preserves null averages without fabricating zeros
        val emptySummary = com.example.ui.components.SleepTrendMath.summarize(
            com.example.ui.components.SleepTrendMath.buildWeeklyPoints(endDate, emptyList())
        )
        assertNull(emptySummary.avgTotalMinutes)
        assertNull(emptySummary.avgDeepMinutes)
        assertEquals(0, emptySummary.recordedTotalDays)
        assertEquals(0, emptySummary.recordedDeepDays)
    }

    @Test
    fun bleTelemetryParser_decodesHeartRateBatteryPlxTempRscAndHelpers() {
        val parser = com.example.data.ble.BleTelemetryParser

        // 8-bit HR with sensor contact supported & detected
        val hr8 = parser.parseHeartRateMeasurement(byteArrayOf(0x06, 72))
        assertNotNull(hr8)
        assertEquals(72, hr8!!.bpm)
        assertTrue(hr8.sensorContactSupported)
        assertEquals(true, hr8.sensorContactDetected)
        assertNull(hr8.energyExpendedKj)
        assertTrue(hr8.rrIntervalsMs.isEmpty())

        // 16-bit HR + contact not detected + Energy Expended + RR-intervals (1024 -> 1000ms, 768 -> 750ms)
        val hr16 = parser.parseHeartRateMeasurement(
            byteArrayOf(
                0x1D,
                0x04, 0x01,             // bpm = 260
                0x96.toByte(), 0x00,    // energy = 150 kJ
                0x00, 0x04,             // rr1 = 1024 -> 1000 ms
                0x00, 0x03              // rr2 = 768 -> 750 ms
            )
        )
        assertNotNull(hr16)
        assertEquals(260, hr16!!.bpm)
        assertTrue(hr16.sensorContactSupported)
        assertEquals(false, hr16.sensorContactDetected)
        assertEquals(150, hr16.energyExpendedKj)
        assertEquals(listOf(1000, 750), hr16.rrIntervalsMs)
        assertNull(parser.parseHeartRateMeasurement(byteArrayOf(0x01, 0x48)))

        // Battery level
        assertNull(parser.parseBatteryLevel(byteArrayOf()))
        assertEquals(85, parser.parseBatteryLevel(byteArrayOf(0x55)))
        assertEquals(100, parser.parseBatteryLevel(byteArrayOf(0xFF.toByte())))

        // PLX SpO2 (98.5%) + Pulse (64 bpm) using IEEE-11073 SFLOAT
        val plx = parser.parsePlxMeasurement(
            byteArrayOf(0x00, 0xD9.toByte(), 0xF3.toByte(), 0x40, 0x00),
            isContinuous = true
        )
        assertNotNull(plx)
        assertEquals(98.5, plx!!.spo2Percent, 0.01)
        assertEquals(64.0, plx.pulseRateBpm!!, 0.01)
        assertNull(parser.decodeSfloat(0xFF.toByte(), 0x07)) // NaN

        // Health Thermometer Celsius & Fahrenheit conversion using IEEE-11073 FLOAT
        val tempC = parser.parseTemperatureMeasurement(
            byteArrayOf(0x00, 0x70, 0x01, 0x00, 0xFF.toByte())
        )
        assertEquals(36.8, tempC!!, 0.01)
        val tempF = parser.parseTemperatureMeasurement(
            byteArrayOf(0x01, 0xDA.toByte(), 0x03, 0x00, 0xFF.toByte())
        )
        assertEquals(37.0, tempF!!, 0.01)

        // Running Speed & Cadence (3.5 m/s, 172 spm)
        val rsc = parser.parseRscMeasurement(
            byteArrayOf(0x00, 0x80.toByte(), 0x03, 0xAC.toByte())
        )
        assertNotNull(rsc)
        assertEquals(3.5, rsc!!.speedMetersPerSec, 0.01)
        assertEquals(172, rsc.cadenceSpm)

        // MAC normalization, RSSI labels, hex formatting, Pebble name heuristics
        assertEquals("AA:BB:CC:DD:EE:FF", parser.normalizeMacAddress("aa-bb-cc-dd-ee-ff "))
        assertNull(parser.normalizeMacAddress("not-a-mac"))
        assertEquals("Excellent", parser.signalQualityLabel(-50))
        assertEquals("Good", parser.signalQualityLabel(-65))
        assertEquals("Fair", parser.signalQualityLabel(-78))
        assertEquals("Weak", parser.signalQualityLabel(-92))
        assertEquals("06 48", parser.formatHexBytes(byteArrayOf(0x06, 0x48)))

        assertTrue(com.example.data.ble.BleDeviceRepository.isLikelyPebbleName("Pebble Qore 2"))
        assertTrue(com.example.data.ble.BleDeviceRepository.isLikelyPebbleName("PFB21-A1B2"))
        assertFalse(com.example.data.ble.BleDeviceRepository.isLikelyPebbleName("Living Room TV"))
    }

    @Test
    fun computeSleepRestingHrFallback_usesLowPercentileOnlyWhenSufficientSleepSamplesExist() {
        val sleep = com.example.data.model.SleepSummary(
            sessionId = "s1",
            dateIso = "2026-12-25",
            startEpochMillis = 1_000L,
            endEpochMillis = 10_000L,
            totalMinutes = 305,
            deepMinutes = 80,
            lightMinutes = 180,
            remMinutes = 45,
            awakeMinutes = 0,
            sourcePackage = "com.pebble.plus",
            stages = emptyList()
        )
        fun hr(id: String, ts: Long, bpm: Double) = VitalSampleEntity(
            sampleId = id,
            metricType = com.example.data.model.VitalType.HEART_RATE.name,
            dateIso = "2026-12-25",
            timestampMillis = ts,
            value = bpm,
            unit = "bpm",
            sourcePackage = "com.pebble.plus"
        )

        // Fewer than 5 samples returns null honestly
        val tooFew = listOf(hr("1", 2_000L, 58.0), hr("2", 3_000L, 60.0), hr("3", 4_000L, 62.0))
        assertNull(HealthRepository.computeSleepRestingHrFallback(tooFew, sleep))

        // Out-of-window samples ignored; picks 10th percentile of in-window HR samples
        val samples = listOf(
            hr("out", 500L, 42.0), // outside sleep window
            hr("a", 2_000L, 54.0),
            hr("b", 3_000L, 56.0),
            hr("c", 4_000L, 58.0),
            hr("d", 5_000L, 60.0),
            hr("e", 6_000L, 62.0),
            hr("f", 7_000L, 64.0),
            hr("g", 8_000L, 66.0),
            hr("h", 8_500L, 68.0),
            hr("i", 9_000L, 70.0),
            hr("j", 9_500L, 72.0),
            hr("k", 9_900L, 74.0)
        )
        assertEquals(56.0, HealthRepository.computeSleepRestingHrFallback(samples, sleep)!!, 0.01)
    }

    @Test
    fun sportsCatalog_verifiesPerModeMetricsAndCalculations() {
        val all = com.example.data.model.SportsCatalog.allModes
        assertTrue(all.size >= 60)

        val running = com.example.data.model.SportsCatalog.findById("running")!!
        val walking = com.example.data.model.SportsCatalog.findById("walking")!!
        val cycling = com.example.data.model.SportsCatalog.findById("cycling")!!
        val spinning = com.example.data.model.SportsCatalog.findById("spinning_bike")!!
        val rope = com.example.data.model.SportsCatalog.findById("rope_skipping")!!
        val chess = com.example.data.model.SportsCatalog.findById("chess")!!
        val checkers = com.example.data.model.SportsCatalog.findById("checkers")!!
        val board = com.example.data.model.SportsCatalog.findById("board_games")!!
        val driving = com.example.data.model.SportsCatalog.findById("driving")!!

        // Running & Walking -> Steps, BPM, Distance, Calories
        val expectedWalkRun = listOf(
            com.example.data.model.SportMetricField.STEPS,
            com.example.data.model.SportMetricField.BPM,
            com.example.data.model.SportMetricField.DISTANCE,
            com.example.data.model.SportMetricField.CALORIES
        )
        assertEquals(expectedWalkRun, running.metrics)
        assertEquals(expectedWalkRun, walking.metrics)

        // Cycling & Spinning Bike -> ONLY BPM, Distance, Calories (no Steps)
        val expectedCycling = listOf(
            com.example.data.model.SportMetricField.BPM,
            com.example.data.model.SportMetricField.DISTANCE,
            com.example.data.model.SportMetricField.CALORIES
        )
        assertEquals(expectedCycling, cycling.metrics)
        assertEquals(expectedCycling, spinning.metrics)

        // Rope Skipping -> Jumps, BPM, Calories
        assertTrue(com.example.data.model.SportMetricField.JUMPS in rope.metrics)
        assertTrue(com.example.data.model.SportMetricField.DISTANCE !in rope.metrics)

        // Chess, Checkers, Board Games -> BPM & Calories only
        listOf(chess, checkers, board).forEach { game ->
            assertEquals(
                listOf(
                    com.example.data.model.SportMetricField.BPM,
                    com.example.data.model.SportMetricField.CALORIES
                ),
                game.metrics
            )
        }

        // Driving -> BPM, Distance, Calories (GPS enabled, no Steps)
        assertEquals(expectedCycling, driving.metrics)
        assertTrue(driving.usesGps)
        assertFalse(driving.usesSteps)

        // Unique IDs across catalog
        assertEquals(all.size, all.map { it.id }.toSet().size)

        // Search and category filtering
        assertTrue(com.example.data.model.SportsCatalog.filter("chess", null).any { it.id == "chess" })
        assertTrue(
            com.example.data.model.SportsCatalog.filter("", com.example.data.model.SportCategory.INDOOR_GAMES)
                .any { it.id == "board_games" }
        )

        // Deterministic MET calorie and timer formatting
        val kcal = com.example.data.model.SportsCatalog.estimateCaloriesKcal(met = 10.0, weightKg = 70.0, elapsedSeconds = 1800L)
        assertEquals(350.0, kcal, 0.01)
        assertEquals("05:09", com.example.data.model.SportsCatalog.formatElapsedTimer(309L))
        assertEquals("1:02:03", com.example.data.model.SportsCatalog.formatElapsedTimer(3723L))
        assertEquals("QorePulse", Formatters.formatSourceName("com.aistudio.qorepulse.krmvtz"))

        // Shortcut pills & Quick Start 2x2 verification
        val qs = com.example.data.model.SportsCatalog.featuredModes.map { it.id }
        assertEquals(listOf("walking", "running", "cycling", "hiking"), qs)
        assertTrue(com.example.data.model.SportsCatalog.filterByShortcut("", com.example.data.model.SportShortcut.OUTDOOR).any { it.id == "running" })
        assertTrue(com.example.data.model.SportsCatalog.filterByShortcut("", com.example.data.model.SportShortcut.INDOOR).any { it.id == "spinning_bike" })
        assertTrue(com.example.data.model.SportsCatalog.filterByShortcut("", com.example.data.model.SportShortcut.CARDIO).any { it.id == "rope_skipping" })
        assertTrue(com.example.data.model.SportsCatalog.filterByShortcut("", com.example.data.model.SportShortcut.MIND_BODY).any { it.id == "yoga" })
        assertTrue(com.example.data.model.SportsCatalog.filterByShortcut("", com.example.data.model.SportShortcut.GAMES).any { it.id == "chess" })
        assertTrue(com.example.data.model.SportsCatalog.filterByShortcut("", com.example.data.model.SportShortcut.DRIVE).any { it.id == "driving" })

        // GPS route projection normalization
        val pts = listOf(
            com.example.data.sports.RoutePoint(12.9716, 77.5946, 1000L),
            com.example.data.sports.RoutePoint(12.9750, 77.5990, 2000L)
        )
        val norm = com.example.ui.components.SportRouteProjection.normalize(pts)
        assertEquals(2, norm.size)
        assertTrue(norm[1].y < norm[0].y) // North is up on screen
        assertTrue(norm[1].x > norm[0].x) // East is right on screen
    }
}


