package com.example.data.model

import com.example.data.prefs.BiologicalSex
import com.example.data.prefs.FitnessFocus
import com.example.data.prefs.UserProfile
import java.util.Locale
import kotlin.math.roundToInt

data class HeartRateZone(
    val zone: Int,
    val label: String,
    val minBpm: Int,
    val maxBpm: Int
)

data class ProfileMetrics(
    val bmi: Double,
    val bmiCategory: String,
    val estimatedBmrKcal: Int,
    val estimatedMaxHrBpm: Int,
    val recommendedSteps: Int,
    val recommendedSleepMinutes: Int,
    val hrZones: List<HeartRateZone>
)

/**
 * Pure deterministic calculations derived strictly from the user's entered profile.
 * Never fabricates health sensor readings—all derived values are explicitly labeled as formula estimates.
 */
object ProfileAnalyzer {

    fun calculate(profile: UserProfile): ProfileMetrics {
        val heightM = (profile.heightCm / 100.0).coerceAtLeast(0.8)
        val bmi = profile.weightKg / (heightM * heightM)
        val bmiCategory = when {
            bmi < 18.5 -> "Underweight"
            bmi < 25.0 -> "Healthy range"
            bmi < 30.0 -> "Overweight"
            else -> "Elevated BMI"
        }

        // Mifflin-St Jeor BMR equation (standard physiological estimate)
        val base = 10.0 * profile.weightKg + 6.25 * profile.heightCm - 5.0 * profile.age
        val sexOffset = when (profile.sex) {
            BiologicalSex.MALE -> 5.0
            BiologicalSex.FEMALE -> -161.0
            BiologicalSex.OTHER, BiologicalSex.UNSPECIFIED -> -78.0
        }
        val bmr = (base + sexOffset).roundToInt().coerceAtLeast(900)

        // Tanaka formula: 208 - 0.7 * age
        val maxHr = (208.0 - 0.7 * profile.age).roundToInt().coerceIn(130, 210)

        val zones = listOf(
            HeartRateZone(1, "Warm-up", (maxHr * 0.50).roundToInt(), (maxHr * 0.60).roundToInt()),
            HeartRateZone(2, "Fat Burn", (maxHr * 0.60).roundToInt(), (maxHr * 0.70).roundToInt()),
            HeartRateZone(3, "Aerobic", (maxHr * 0.70).roundToInt(), (maxHr * 0.80).roundToInt()),
            HeartRateZone(4, "Threshold", (maxHr * 0.80).roundToInt(), (maxHr * 0.90).roundToInt()),
            HeartRateZone(5, "Peak", (maxHr * 0.90).roundToInt(), maxHr)
        )

        val recommendedSteps = recommendSteps(profile.age, profile.focus)
        val recommendedSleep = recommendSleepMinutes(profile.age, profile.focus)

        return ProfileMetrics(
            bmi = bmi,
            bmiCategory = bmiCategory,
            estimatedBmrKcal = bmr,
            estimatedMaxHrBpm = maxHr,
            recommendedSteps = recommendedSteps,
            recommendedSleepMinutes = recommendedSleep,
            hrZones = zones
        )
    }

    fun recommendSteps(age: Int, focus: FitnessFocus): Int {
        val ageBase = when {
            age < 18 -> 10000
            age < 40 -> 8500
            age < 60 -> 7500
            else -> 6500
        }
        return when (focus) {
            FitnessFocus.ACTIVITY -> (ageBase + 2000).coerceAtMost(15000)
            FitnessFocus.SLEEP, FitnessFocus.VITALS -> ageBase
            FitnessFocus.GENERAL -> ageBase
        }
    }

    fun recommendSleepMinutes(age: Int, focus: FitnessFocus): Int {
        val ageBase = when {
            age < 18 -> 540 // 9h
            age < 65 -> 480 // 8h
            else -> 450     // 7.5h
        }
        return when (focus) {
            FitnessFocus.SLEEP -> (ageBase + 30).coerceAtMost(570)
            else -> ageBase
        }
    }

    fun buildDailyAnalysisSummary(
        profile: UserProfile,
        metrics: ProfileMetrics,
        stepsToday: Long?,
        stepGoal: Int,
        sleepMinutes: Int?,
        sleepGoalMinutes: Int,
        restingHr: Double?,
        totalCalories: Double?,
        hrv: Double?,
        spo2: Double?
    ): String {
        val namePrefix = profile.name.takeIf { it.isNotBlank() }?.let { "$it, " } ?: ""
        val lines = mutableListOf<String>()

        if (stepsToday != null) {
            val pct = ((stepsToday.toDouble() / stepGoal.coerceAtLeast(1)) * 100).roundToInt()
            lines += when {
                pct >= 100 -> "you hit $pct% of your daily ${Formatters.formatSteps(stepGoal.toLong())} step goal"
                else -> "you're at $pct% of your ${Formatters.formatSteps(stepGoal.toLong())} step target (${Formatters.formatSteps((stepGoal - stepsToday).coerceAtLeast(0))} left)"
            }
        }
        if (sleepMinutes != null) {
            val diff = sleepMinutes - sleepGoalMinutes
            lines += when {
                diff >= 0 -> "sleep met target (+${Formatters.formatDurationMinutes(diff)})"
                else -> "sleep was ${Formatters.formatDurationMinutes(-diff)} below your ${Formatters.formatDurationMinutes(sleepGoalMinutes)} target"
            }
        }
        if (restingHr != null) {
            lines += "resting HR is ${restingHr.roundToInt()} bpm (est. max HR ${metrics.estimatedMaxHrBpm} bpm for age ${profile.age})"
        }
        if (totalCalories != null) {
            val surplus = totalCalories.roundToInt() - metrics.estimatedBmrKcal
            lines += if (surplus >= 0) {
                "total burn is ~${surplus} kcal above your estimated ${metrics.estimatedBmrKcal} kcal BMR"
            } else {
                "logged ${totalCalories.roundToInt()} kcal vs. ${metrics.estimatedBmrKcal} kcal est. daily BMR"
            }
        }
        if (hrv != null) lines += "HRV is ${hrv.roundToInt()} ms"
        if (spo2 != null) lines += "SpO₂ is ${spo2.roundToInt()}%"

        return if (lines.isEmpty()) {
            "${namePrefix}your profile targets are ready (BMI ${String.format(Locale.getDefault(), "%.1f", metrics.bmi)} · est. BMR ${metrics.estimatedBmrKcal} kcal · est. max HR ${metrics.estimatedMaxHrBpm} bpm). Connect Health Connect to automatically analyze your real Pebble Qore 2 steps, sleep, and vitals."
        } else {
            val joined = lines.joinToString(" · ")
            "${namePrefix}$joined."
        }
    }
}
