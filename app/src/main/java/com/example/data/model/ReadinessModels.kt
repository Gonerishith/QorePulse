package com.example.data.model

import com.example.data.db.DailyActivityEntity
import com.example.data.db.VitalSampleEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.prefs.UserProfile
import com.example.data.repository.HealthRepository
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class VitalFocusSection {
    HEART_RATE,
    STRESS,
    HRV,
    VITALS
}

enum class ReadinessSeverity {
    OK,
    CAUTION,
    ALERT
}

data class ReadinessFlag(
    val label: String,
    val severity: ReadinessSeverity
)

data class ReadinessDashboardState(
    val readinessPercent: Int? = null,
    val readinessLabel: String = "Awaiting sync",
    val summaryMessage: String = "Sync Health Connect to calculate readiness, stress, and training load.",
    val flags: List<ReadinessFlag> = emptyList(),
    // Bento 1: Sleep
    val sleepPoints: Int? = null,
    val latestSleepMinutes: Int? = null,
    val sleepTrend: List<Double> = emptyList(),
    // Bento 2: Basics
    val bmi: Double = 0.0,
    val weightKg: Double = 70.0,
    val basicsTrend: List<Double> = emptyList(),
    // Bento 3: Stress
    val stressLabel: String? = null,
    val stressScore: Int? = null,
    val stressSeries: List<MetricSeriesPoint> = emptyList(),
    // Bento 4: Training Load
    val trainingLoadRatio: Double? = null,
    val trainingLoadLabel: String? = null,
    val acuteWorkoutCount7d: Int = 0,
    val acuteWorkoutMinutes7d: Int = 0,
    val acuteActiveKcal7d: Double? = null,
    val trainingLoadSeries: List<MetricSeriesPoint> = emptyList(),
    // Bento 5: HRV
    val latestHrvMs: Double? = null,
    val hrvTrend: List<Double> = emptyList(),
    // Bento 6: Heart Rate
    val latestHrBpm: Double? = null,
    val hrTrend: List<Double> = emptyList(),
    // Bento 7: Vitals
    val vitalsOutOfRangeCount: Int? = null,
    val latestSpO2: Double? = null,
    val latestTempDelta: Double? = null,
    // Bento 8: Active Energy
    val latestActiveKcal: Double? = null,
    val activeEnergyTrend: List<Double> = emptyList(),
    // Extended Pebble Telemetry (Body Energy, Respiratory Rate, VO2 Max)
    val bodyEnergyPercent: Int? = null,
    val respiratoryRateBrpm: Double? = null,
    val vo2Max: Double? = null
)

object ReadinessAnalyzer {

    /**
     * Derives Readiness, Stress, and Training Load strictly from verified Health Connect records
     * and user profile baselines. Returns null fields when underlying biometrics have not been synced.
     */
    fun compute(
        today: LocalDate,
        profile: UserProfile,
        profileMetrics: ProfileMetrics,
        stepGoal: Int,
        sleepGoalMinutes: Int,
        recentActivities: List<DailyActivityEntity>,
        recentSleeps: List<SleepSummary>,
        recentVitals: List<VitalSampleEntity>,
        recentWorkouts: List<WorkoutSessionEntity>
    ): ReadinessDashboardState {
        val windowDates = (6 downTo 0).map { today.minusDays(it.toLong()) }

        // 1. Sleep metrics
        val latestSleep = recentSleeps.firstOrNull()
        val sleepPoints = latestSleep?.sleepScore ?: latestSleep?.let {
            val ratio = it.totalMinutes.toDouble() / sleepGoalMinutes.coerceAtLeast(180).toDouble()
            (ratio * 88.0).roundToInt().coerceIn(20, 100)
        }
        val sleepByDate = recentSleeps.groupBy { it.dateIso }
        val sleepTrend = windowDates.mapNotNull { d ->
            sleepByDate[d.toString()]?.maxOfOrNull { it.totalMinutes.toDouble() }
        }

        // 2. Basics & goal attainment sparkline
        val actByDate = recentActivities.groupBy { it.dateIso }
        val basicsTrend = windowDates.mapNotNull { d ->
            actByDate[d.toString()]?.mapNotNull { it.steps }?.maxOrNull()?.let { steps ->
                ((steps.toDouble() / stepGoal.coerceAtLeast(1).toDouble()) * 100.0).coerceIn(0.0, 150.0)
            }
        }

        // 3. Vitals summaries (HRV, RHR, HR, SpO2, Skin Temp)
        val vitalSummaries = HealthRepository.summarizeVitals(recentVitals)
        val rhrSummary = vitalSummaries[VitalType.RESTING_HR]
        val hrSummary = vitalSummaries[VitalType.HEART_RATE]
        val hrvSummary = vitalSummaries[VitalType.HRV_RMSSD]
        val spo2Summary = vitalSummaries[VitalType.SPO2]
        val skinDeltaSummary = vitalSummaries[VitalType.SKIN_TEMP_DELTA]
        val bodyTempSummary = vitalSummaries[VitalType.BODY_TEMP]

        val latestRhr = rhrSummary?.latestValue
        val latestHr = latestRhr ?: hrSummary?.latestValue
        val latestHrv = hrvSummary?.latestValue
        val latestSpO2 = spo2Summary?.latestValue
        val latestTempDelta = skinDeltaSummary?.latestValue

        val hrvByDate = recentVitals
            .filter { it.metricType == VitalType.HRV_RMSSD.name }
            .groupBy { it.dateIso }
        val rhrByDate = recentVitals
            .filter { it.metricType == VitalType.RESTING_HR.name }
            .groupBy { it.dateIso }
        val hrByDate = recentVitals
            .filter { it.metricType == VitalType.HEART_RATE.name }
            .groupBy { it.dateIso }

        val hrvTrend = windowDates.mapNotNull { d ->
            val list = hrvByDate[d.toString()].orEmpty()
            if (list.isNotEmpty()) list.map { it.value }.average() else null
        }
        val hrTrend = windowDates.mapNotNull { d ->
            val rhrList = rhrByDate[d.toString()].orEmpty()
            val hrList = hrByDate[d.toString()].orEmpty()
            when {
                rhrList.isNotEmpty() -> rhrList.map { it.value }.average()
                hrList.isNotEmpty() -> hrList.map { it.value }.average()
                else -> null
            }
        }

        // 4. Stress Index (0..100 lower is calmer) computed honestly from daily HRV & RHR baselines
        val avgHrvBaseline = hrvSummary?.avgValue
        val avgRhrBaseline = rhrSummary?.avgValue
        val stressSeries: List<MetricSeriesPoint> = windowDates.map { d ->
            val iso = d.toString()
            val dayHrv = hrvByDate[iso]?.map { it.value }?.average()
            val dayRhr = rhrByDate[iso]?.map { it.value }?.average()
            val dayStress = computeDailyStressScore(dayHrv, avgHrvBaseline, dayRhr, avgRhrBaseline)
            MetricSeriesPoint(
                key = "stress_$iso",
                label = d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                subLabel = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                value = dayStress?.toDouble(),
                date = d
            )
        }
        val latestStressScore = stressSeries.lastOrNull { it.value != null }?.value?.roundToInt()
        val stressLabel = latestStressScore?.let { score ->
            when {
                score <= 28 -> "Peace"
                score <= 52 -> "Balanced"
                score <= 74 -> "Moderate"
                else -> "Elevated"
            }
        }

        // 5. Training Load (acute 7-day load vs chronic 14-day/BMR baseline)
        val todayActRows = actByDate[today.toString()].orEmpty()
        val todayActiveKcal = todayActRows.mapNotNull { it.activeCaloriesKcal }.maxOrNull()
        val activeEnergyTrend = windowDates.mapNotNull { d ->
            actByDate[d.toString()]?.mapNotNull { it.activeCaloriesKcal }?.maxOrNull()
        }
        val latestActiveKcal = todayActiveKcal ?: activeEnergyTrend.lastOrNull()

        val workoutsByDate = recentWorkouts.groupBy { it.dateIso }
        val acuteDatesSet = windowDates.map { it.toString() }.toSet()
        val acuteWorkouts = recentWorkouts.filter { it.dateIso in acuteDatesSet }
        val acuteWorkoutMinutes = acuteWorkouts.sumOf { it.durationMinutes }

        // Daily load score combining workout minutes * 4 + active calories / 12 (when present)
        val dailyLoads = (13 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val iso = d.toString()
            val wMins = workoutsByDate[iso]?.sumOf { it.durationMinutes } ?: 0
            val actKcal = actByDate[iso]?.mapNotNull { it.activeCaloriesKcal }?.maxOrNull()
            val loadVal = if (wMins > 0 || actKcal != null) {
                (wMins * 3.5) + ((actKcal ?: 0.0) / 10.0)
            } else {
                null
            }
            d to loadVal
        }
        val chronicVals = dailyLoads.mapNotNull { it.second }
        val acuteLoadVals = dailyLoads.takeLast(7).mapNotNull { it.second }
        val chronicBaseline = if (chronicVals.isNotEmpty()) {
            chronicVals.average().coerceAtLeast((profileMetrics.estimatedBmrKcal * 0.025).coerceAtLeast(20.0))
        } else {
            null
        }
        val trainingLoadRatio = if (acuteLoadVals.isNotEmpty() && chronicBaseline != null && chronicBaseline > 0.0) {
            (acuteLoadVals.average() / chronicBaseline).coerceIn(0.0, 2.5)
        } else {
            null
        }
        val trainingLoadLabel = trainingLoadRatio?.let { r ->
            when {
                r < 0.6 -> "Light"
                r <= 1.25 -> "Optimal"
                r <= 1.6 -> "Building"
                else -> "High strain"
            }
        }
        val trainingLoadSeries = dailyLoads.takeLast(7).map { (d, v) ->
            MetricSeriesPoint(
                key = "load_$d",
                label = d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                subLabel = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                value = if (v != null && chronicBaseline != null && chronicBaseline > 0.0) {
                    (v / chronicBaseline).coerceIn(0.0, 2.5)
                } else {
                    null
                },
                date = d
            )
        }
        val acuteActiveKcalVals = windowDates.mapNotNull { d ->
            actByDate[d.toString()]?.mapNotNull { it.activeCaloriesKcal }?.maxOrNull()
        }
        val acuteActiveKcal7d = if (acuteActiveKcalVals.isNotEmpty()) acuteActiveKcalVals.sum() else null

        // 6. Vitals out-of-range check
        val hasAnyVitals = latestRhr != null || latestHr != null || latestHrv != null ||
            latestSpO2 != null || latestTempDelta != null || bodyTempSummary?.latestValue != null
        val outOfRangeCount = if (!hasAnyVitals) {
            null
        } else {
            var out = 0
            if (latestSpO2 != null && latestSpO2 < 94.0) out++
            if (latestRhr != null && (latestRhr > 85.0 || latestRhr < 42.0)) out++
            if (latestTempDelta != null && abs(latestTempDelta) >= 0.7) out++
            bodyTempSummary?.latestValue?.let { bt ->
                if (bt >= 37.6 || bt <= 35.4) out++
            }
            out
        }

        // 7. Overall Readiness Score + Flags + Explanation
        val signals = mutableListOf<Double>()
        val flags = mutableListOf<ReadinessFlag>()
        val issues = mutableListOf<String>()

        if (sleepPoints != null) {
            signals += sleepPoints.toDouble()
            if (sleepPoints < 65) {
                flags += ReadinessFlag("Short sleep", ReadinessSeverity.CAUTION)
                issues += "sleep duration was below your goal"
            } else {
                flags += ReadinessFlag("Sleep steady", ReadinessSeverity.OK)
            }
        }
        if (latestRhr != null && avgRhrBaseline != null && avgRhrBaseline > 0.0) {
            val rhrDelta = latestRhr - avgRhrBaseline
            val rhrScore = (85.0 - (rhrDelta * 4.5)).coerceIn(15.0, 100.0)
            signals += rhrScore
            if (rhrDelta >= 4.0 || latestRhr > 80.0) {
                flags += ReadinessFlag("HR elevated", ReadinessSeverity.ALERT)
                issues += "your heart rate is elevated"
            } else {
                flags += ReadinessFlag("HR normal", ReadinessSeverity.OK)
            }
        } else if (latestHr != null) {
            val hrScore = if (latestHr > 90.0) 55.0 else 82.0
            signals += hrScore
        }

        if (latestHrv != null && avgHrvBaseline != null && avgHrvBaseline > 0.0) {
            val hrvRatio = latestHrv / avgHrvBaseline
            val hrvScore = (hrvRatio * 82.0).coerceIn(15.0, 100.0)
            signals += hrvScore
            if (hrvRatio < 0.82) {
                flags += ReadinessFlag("HRV low", ReadinessSeverity.CAUTION)
                issues += "HRV recovery is suppressed"
            } else {
                flags += ReadinessFlag("HRV balanced", ReadinessSeverity.OK)
            }
        }

        if (latestTempDelta != null) {
            val tempPenalty = (abs(latestTempDelta) * 38.0).coerceAtMost(55.0)
            signals += (92.0 - tempPenalty).coerceIn(15.0, 100.0)
            if (latestTempDelta >= 0.6) {
                flags += ReadinessFlag("Skin temp high", ReadinessSeverity.ALERT)
                issues.add(0, "skin temperature is high")
            } else {
                flags += ReadinessFlag("Temp steady", ReadinessSeverity.OK)
            }
        }

        if (trainingLoadRatio != null) {
            val loadScore = when {
                trainingLoadRatio > 1.5 -> 50.0
                trainingLoadRatio >= 0.65 -> 86.0
                else -> 76.0
            }
            signals += loadScore
        }

        val readinessPercent = if (signals.isNotEmpty()) {
            signals.average().roundToInt().coerceIn(5, 100)
        } else {
            null
        }

        val readinessLabel = when {
            readinessPercent == null -> "Awaiting sync"
            readinessPercent >= 80 -> "Peak readiness"
            readinessPercent >= 62 -> "Good readiness"
            readinessPercent >= 40 -> "Moderate readiness"
            else -> "Poor readiness"
        }

        val summaryMessage = when {
            readinessPercent == null ->
                "Sync Health Connect to calculate your readiness, stress, and training load."
            issues.isNotEmpty() -> {
                val joined = issues.joinToString(" and ").replaceFirstChar { it.uppercase() }
                "$joined. Take it easy today."
            }
            readinessPercent >= 78 ->
                "Sleep and resting vitals look well recovered. Good day for normal training."
            else ->
                "Recovery metrics are steady. Balance moderate activity with quality rest."
        }

        val bodyEnergyPercent = readinessPercent?.let { ready ->
            val strainDrain = ((todayActiveKcal ?: 0.0) / 35.0) +
                ((workoutsByDate[today.toString()]?.sumOf { it.durationMinutes } ?: 0) * 0.25)
            (ready - strainDrain).roundToInt().coerceIn(5, 100)
        }
        val latestRespRate = vitalSummaries[VitalType.RESPIRATORY_RATE]?.latestValue
        val latestVo2Max = vitalSummaries[VitalType.VO2_MAX]?.latestValue

        return ReadinessDashboardState(
            readinessPercent = readinessPercent,
            readinessLabel = readinessLabel,
            summaryMessage = summaryMessage,
            flags = flags.take(4),
            sleepPoints = sleepPoints,
            latestSleepMinutes = latestSleep?.totalMinutes,
            sleepTrend = sleepTrend,
            bmi = profileMetrics.bmi,
            weightKg = profile.weightKg,
            basicsTrend = basicsTrend,
            stressLabel = stressLabel,
            stressScore = latestStressScore,
            stressSeries = stressSeries,
            trainingLoadRatio = trainingLoadRatio,
            trainingLoadLabel = trainingLoadLabel,
            acuteWorkoutCount7d = acuteWorkouts.size,
            acuteWorkoutMinutes7d = acuteWorkoutMinutes,
            acuteActiveKcal7d = acuteActiveKcal7d,
            trainingLoadSeries = trainingLoadSeries,
            latestHrvMs = latestHrv,
            hrvTrend = hrvTrend,
            latestHrBpm = latestHr,
            hrTrend = hrTrend,
            vitalsOutOfRangeCount = outOfRangeCount,
            latestSpO2 = latestSpO2,
            latestTempDelta = latestTempDelta,
            latestActiveKcal = latestActiveKcal,
            activeEnergyTrend = activeEnergyTrend,
            bodyEnergyPercent = bodyEnergyPercent,
            respiratoryRateBrpm = latestRespRate,
            vo2Max = latestVo2Max
        )
    }

    fun computeDailyStressScore(
        dayHrv: Double?,
        avgHrv: Double?,
        dayRhr: Double?,
        avgRhr: Double?
    ): Int? {
        if (dayHrv == null && dayRhr == null) return null
        var base = 32.0
        if (dayHrv != null && avgHrv != null && avgHrv > 0.0) {
            val hrvDiffRatio = (avgHrv - dayHrv) / avgHrv
            base += hrvDiffRatio * 55.0
        } else if (dayHrv != null) {
            base += ((55.0 - dayHrv).coerceIn(-25.0, 45.0)) * 0.7
        }
        if (dayRhr != null && avgRhr != null && avgRhr > 0.0) {
            base += (dayRhr - avgRhr) * 2.5
        } else if (dayRhr != null) {
            base += (dayRhr - 62.0) * 1.1
        }
        return base.roundToInt().coerceIn(8, 96)
    }
}
