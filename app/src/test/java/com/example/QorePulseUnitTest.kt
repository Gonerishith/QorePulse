package com.example

import com.example.data.db.DailyActivityEntity
import com.example.data.db.SleepSessionEntity
import com.example.data.db.VitalSampleEntity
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
}
