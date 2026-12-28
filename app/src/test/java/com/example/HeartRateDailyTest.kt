package com.example

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import com.example.data.db.VitalSampleEntity
import com.example.data.health.HealthPermissionState
import com.example.data.model.DateRangeBounds
import com.example.data.model.HealthConnectAvailability
import com.example.data.model.RangeMode
import com.example.data.model.UnitSystem
import com.example.data.model.VitalDetailAnalyzer
import com.example.data.model.VitalDetailMetric
import com.example.data.model.VitalType
import com.example.data.repository.HealthRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeartRateDailyTest {

    private val laZone: ZoneId = ZoneId.of("America/Los_Angeles")
    private val pkg = "com.example.pebbleqore"

    private fun hrSample(
        id: String,
        date: LocalDate,
        hour: Int,
        minute: Int,
        second: Int = 0,
        bpm: Double,
        zone: ZoneId = laZone,
        dateIsoOverride: String? = null,
        sourcePackage: String = pkg
    ): VitalSampleEntity {
        val ts = ZonedDateTime.of(date, LocalTime.of(hour, minute, second), zone)
            .toInstant()
            .toEpochMilli()
        return VitalSampleEntity(
            sampleId = id,
            metricType = VitalType.HEART_RATE.name,
            dateIso = dateIsoOverride ?: date.toString(),
            timestampMillis = ts,
            value = bpm,
            unit = "bpm",
            sourcePackage = sourcePackage
        )
    }

    @Test
    fun todayHeartRate_ordersChronologicallyAndComputesExactStats() {
        val today = LocalDate.of(2026, 6, 15)
        val samples = listOf(
            hrSample("s3", today, 14, 22, 45, 92.0),
            hrSample("s1", today, 7, 5, 12, 58.0),
            hrSample("s2", today, 9, 30, 8, 74.0)
        )

        val state = VitalDetailAnalyzer.compute(
            metric = VitalDetailMetric.HEART_RATE,
            rangeMode = RangeMode.DAY,
            bounds = DateRangeBounds(today, today),
            today = today,
            periodSamples = samples,
            last7DaysSamples = samples,
            unitSystem = UnitSystem.METRIC,
            zone = laZone
        )

        assertTrue(state.isToday)
        assertFalse(state.isFutureDate)
        assertEquals(3, state.sampleCount)
        assertEquals(58.0, state.minValue!!, 0.001)
        assertEquals(92.0, state.maxValue!!, 0.001)
        assertEquals((58.0 + 74.0 + 92.0) / 3.0, state.avgValue!!, 0.001)
        assertEquals(92.0, state.latestValue!!, 0.001)
        // Ascending chronological order
        assertEquals(listOf("s1", "s2", "s3"), state.recentReadings.map { it.id })
        assertTrue(state.recentReadings.first().timestampMillis < state.recentReadings.last().timestampMillis)
        assertNotNull(state.heartRate24h)
        assertTrue(state.heartRate24h!!.isMinuteResolution)
        assertTrue(state.heartRate24h!!.isToday)
        assertEquals(24f, state.heartRate24h!!.dayHours, 0.01f)
    }

    @Test
    fun minuteResolution_groupsSameMinuteWithoutFabricatingMissingMinutes() {
        val day = LocalDate.of(2026, 6, 15)
        val m1a = hrSample("m1a", day, 8, 10, 5, 62.0)
        val m1b = hrSample("m1b", day, 8, 10, 42, 74.0)
        val m2 = hrSample("m2", day, 8, 45, 17, 68.0)

        val data = HealthRepository.buildHeartRate24h(
            hrSamples = listOf(m1a, m1b, m2),
            restingHrSamples = emptyList(),
            preferredDate = day,
            zoneId = laZone,
            allowFallbackToLatestDay = false,
            minuteResolution = true,
            today = day
        )

        // Only 2 distinct minutes exist — the 34 missing minutes are NEVER fabricated
        assertEquals(2, data.points.size)
        assertEquals(3, data.sampleCount)

        val firstBucket = data.points[0]
        assertEquals(2, firstBucket.sampleCount)
        assertEquals(62.0, firstBucket.minBpm, 0.001)
        assertEquals(74.0, firstBucket.maxBpm, 0.001)
        assertEquals(68.0, firstBucket.avgBpm, 0.001)
        assertEquals(m1b.timestampMillis, firstBucket.timestampMillis)

        val secondBucket = data.points[1]
        assertEquals(1, secondBucket.sampleCount)
        assertEquals(m2.timestampMillis, secondBucket.timestampMillis)
        assertEquals(68.0, secondBucket.avgBpm, 0.001)
    }

    @Test
    fun dailyReadings_areNotTruncatedPastFortySamples() {
        val day = LocalDate.of(2026, 6, 15)
        val many = (0 until 65).map { idx ->
            hrSample("h_$idx", day, 8 + (idx / 60), idx % 60, 0, 60.0 + (idx % 20))
        }

        val state = VitalDetailAnalyzer.compute(
            metric = VitalDetailMetric.HEART_RATE,
            rangeMode = RangeMode.DAY,
            bounds = DateRangeBounds(day, day),
            today = day,
            periodSamples = many,
            last7DaysSamples = many,
            unitSystem = UnitSystem.METRIC,
            zone = laZone
        )

        assertEquals(65, state.recentReadings.size)
        assertEquals("h_0", state.recentReadings.first().id)
        assertEquals("h_64", state.recentReadings.last().id)
    }

    @Test
    fun historicalDate_emptyDayNeverLeaksOtherDayReadings() {
        val today = LocalDate.of(2026, 6, 15)
        val yesterday = today.minusDays(1)
        val twoDaysAgo = today.minusDays(2)

        val todayOnly = listOf(hrSample("t1", today, 10, 0, 0, 72.0))
        val yesterdayEmpty = HealthRepository.buildHeartRate24h(
            hrSamples = todayOnly,
            restingHrSamples = emptyList(),
            preferredDate = yesterday,
            zoneId = laZone,
            allowFallbackToLatestDay = false,
            minuteResolution = true,
            today = today
        )

        assertEquals(yesterday, yesterdayEmpty.date)
        assertFalse(yesterdayEmpty.isToday)
        assertEquals(0, yesterdayEmpty.sampleCount)
        assertTrue(yesterdayEmpty.points.isEmpty())
        assertNull(yesterdayEmpty.minBpm)
        assertNull(yesterdayEmpty.maxBpm)
        assertNull(yesterdayEmpty.avgBpm)
        assertNull(yesterdayEmpty.latestBpm)

        val detailState = VitalDetailAnalyzer.compute(
            metric = VitalDetailMetric.HEART_RATE,
            rangeMode = RangeMode.DAY,
            bounds = DateRangeBounds(twoDaysAgo, twoDaysAgo),
            today = today,
            periodSamples = todayOnly,
            last7DaysSamples = todayOnly,
            unitSystem = UnitSystem.METRIC,
            zone = laZone
        )

        assertFalse(detailState.isToday)
        assertEquals(0, detailState.sampleCount)
        assertTrue(detailState.recentReadings.isEmpty())
        assertNull(detailState.latestValue)
    }

    @Test
    fun futureDate_returnsEmptyStateAndZeroFabricatedData() {
        val today = LocalDate.of(2026, 6, 15)
        val tomorrow = today.plusDays(1)
        val leakedFutureSample = hrSample("f1", tomorrow, 9, 0, 0, 80.0)

        val state = VitalDetailAnalyzer.compute(
            metric = VitalDetailMetric.HEART_RATE,
            rangeMode = RangeMode.DAY,
            bounds = DateRangeBounds(tomorrow, tomorrow),
            today = today,
            periodSamples = listOf(leakedFutureSample),
            last7DaysSamples = emptyList(),
            unitSystem = UnitSystem.METRIC,
            zone = laZone
        )

        assertTrue(state.isFutureDate)
        assertFalse(state.isToday)
        assertEquals(0, state.sampleCount)
        assertTrue(state.recentReadings.isEmpty())
        assertNull(state.latestValue)
        assertTrue(state.heartRate24h!!.points.isEmpty())
    }

    @Test
    fun midnightBoundaries_strictlyPartitionLocalDayEvenWithStaleDateIso() {
        val day = LocalDate.of(2026, 6, 15)
        val beforeMidnight = hrSample("prev", day.minusDays(1), 23, 59, 59, 55.0, dateIsoOverride = day.toString())
        val atMidnightStart = hrSample("start", day, 0, 0, 0, 56.0, dateIsoOverride = day.minusDays(1).toString())
        val atMidnightEnd = hrSample("end", day, 23, 59, 59, 64.0)
        val nextMidnight = hrSample("next", day.plusDays(1), 0, 0, 0, 65.0, dateIsoOverride = day.toString())

        val state = VitalDetailAnalyzer.compute(
            metric = VitalDetailMetric.HEART_RATE,
            rangeMode = RangeMode.DAY,
            bounds = DateRangeBounds(day, day),
            today = day,
            periodSamples = listOf(beforeMidnight, atMidnightStart, atMidnightEnd, nextMidnight),
            last7DaysSamples = emptyList(),
            unitSystem = UnitSystem.METRIC,
            zone = laZone
        )

        assertEquals(listOf("start", "end"), state.recentReadings.map { it.id })
        assertEquals(56.0, state.minValue!!, 0.001)
        assertEquals(64.0, state.maxValue!!, 0.001)
    }

    @Test
    fun dstTransitions_useExactLocalDayHours23And25() {
        // US Pacific Spring Forward 2026: March 8 has 23 hours
        val springForward = LocalDate.of(2026, 3, 8)
        val springSamples = listOf(
            hrSample("sp1", springForward, 1, 30, 0, 58.0, zone = laZone),
            hrSample("sp2", springForward, 23, 0, 0, 66.0, zone = laZone)
        )
        val springData = HealthRepository.buildHeartRate24h(
            hrSamples = springSamples,
            restingHrSamples = emptyList(),
            preferredDate = springForward,
            zoneId = laZone,
            allowFallbackToLatestDay = false,
            minuteResolution = true,
            today = springForward
        )
        assertEquals(23f, springData.dayHours, 0.01f)
        assertEquals(22f, springData.points.last().hourFraction, 0.01f)

        // US Pacific Fall Back 2026: November 1 has 25 hours
        val fallBack = LocalDate.of(2026, 11, 1)
        val fallSamples = listOf(
            hrSample("fb1", fallBack, 0, 30, 0, 54.0, zone = laZone),
            hrSample("fb2", fallBack, 23, 0, 0, 62.0, zone = laZone)
        )
        val fallData = HealthRepository.buildHeartRate24h(
            hrSamples = fallSamples,
            restingHrSamples = emptyList(),
            preferredDate = fallBack,
            zoneId = laZone,
            allowFallbackToLatestDay = false,
            minuteResolution = true,
            today = fallBack
        )
        assertEquals(25f, fallData.dayHours, 0.01f)
        assertEquals(24f, fallData.points.last().hourFraction, 0.01f)
    }

    @Test
    fun duplicateReadings_areDeduplicatedAfterRepeatedSyncs() {
        val day = LocalDate.of(2026, 6, 15)
        val original = hrSample("orig_0", day, 11, 15, 30, 77.0)
        val resyncedDup = original.copy(sampleId = "resynced_record_0")
        val differentValue = original.copy(sampleId = "diff_0", value = 78.0)

        val state = VitalDetailAnalyzer.compute(
            metric = VitalDetailMetric.HEART_RATE,
            rangeMode = RangeMode.DAY,
            bounds = DateRangeBounds(day, day),
            today = day,
            periodSamples = listOf(original, resyncedDup, differentValue),
            last7DaysSamples = emptyList(),
            unitSystem = UnitSystem.METRIC,
            zone = laZone
        )

        assertEquals(2, state.sampleCount)
        assertEquals(2, state.recentReadings.size)
        assertEquals(2, state.heartRate24h!!.sampleCount)
        assertEquals(77.5, state.avgValue!!, 0.001)
    }

    @Test
    fun postSyncRefresh_updatesLatestReadingAndStats() {
        val today = LocalDate.of(2026, 6, 15)
        val initial = listOf(hrSample("s1", today, 8, 0, 0, 60.0))
        val afterSync = initial + hrSample("s2", today, 12, 15, 10, 88.0)

        val beforeState = VitalDetailAnalyzer.compute(
            metric = VitalDetailMetric.HEART_RATE,
            rangeMode = RangeMode.DAY,
            bounds = DateRangeBounds(today, today),
            today = today,
            periodSamples = initial,
            last7DaysSamples = initial,
            unitSystem = UnitSystem.METRIC,
            zone = laZone
        )
        val afterState = VitalDetailAnalyzer.compute(
            metric = VitalDetailMetric.HEART_RATE,
            rangeMode = RangeMode.DAY,
            bounds = DateRangeBounds(today, today),
            today = today,
            periodSamples = afterSync,
            last7DaysSamples = afterSync,
            unitSystem = UnitSystem.METRIC,
            zone = laZone
        )

        assertEquals(60.0, beforeState.latestValue!!, 0.001)
        assertEquals(88.0, afterState.latestValue!!, 0.001)
        assertEquals(74.0, afterState.avgValue!!, 0.001)
        assertEquals(2, afterState.sampleCount)
    }

    @Test
    fun healthPermissionState_reportsUnavailableUpdateRequiredDeniedAndGranted() {
        val hrPerm = HealthPermission.getReadPermission(HeartRateRecord::class)
        val stepsPerm = HealthPermission.getReadPermission(StepsRecord::class)

        val unavailable = HealthPermissionState(availability = HealthConnectAvailability.UNAVAILABLE)
        assertTrue(unavailable.heartRateStatusMessage()!!.contains("unavailable", ignoreCase = true))

        val updateRequired = HealthPermissionState(availability = HealthConnectAvailability.UPDATE_REQUIRED)
        assertTrue(updateRequired.heartRateStatusMessage()!!.contains("update", ignoreCase = true))

        val denied = HealthPermissionState(
            availability = HealthConnectAvailability.AVAILABLE,
            grantedPermissions = setOf(stepsPerm)
        )
        assertFalse(denied.hasHeartRateReadPermission)
        assertTrue(denied.heartRateStatusMessage()!!.contains("permission", ignoreCase = true))

        val granted = HealthPermissionState(
            availability = HealthConnectAvailability.AVAILABLE,
            grantedPermissions = setOf(hrPerm)
        )
        assertTrue(granted.hasHeartRateReadPermission)
        assertNull(granted.heartRateStatusMessage())
    }
}
