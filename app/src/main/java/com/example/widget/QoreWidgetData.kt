package com.example.widget

import android.content.Context
import android.content.res.Configuration
import com.example.QorePulseApp
import com.example.data.db.DailyActivityEntity
import com.example.data.db.SleepSessionEntity
import com.example.data.db.VitalSampleEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.model.Formatters
import com.example.data.model.SleepSummary
import com.example.data.model.UnitSystem
import com.example.data.model.VitalType
import com.example.data.prefs.AppPreferences
import com.example.data.repository.HealthRepository
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class QoreWidgetSnapshot(
    // Core display state
    val isDark: Boolean,
    val unitSystem: UnitSystem,
    val greetingText: String,
    val userInitials: String,
    val syncStatusText: String,
    val syncTimeShort: String,
    val hasAnyData: Boolean,

    // Activity & Steps (Walk/Steps Liquid Glass widget)
    val steps: Long?,
    val stepsText: String,
    val stepGoal: Int,
    val stepGoalText: String,
    val stepProgressPercent: Int,
    val stepGoalBadgeText: String,
    val stepStreakDays: Int,
    val activeCaloriesKcal: Double?,
    val activeCaloriesText: String,
    val distanceMeters: Double?,
    val distanceText: String,
    val activeMinutesToday: Int?,
    val activeMinutesText: String,
    val todayHrWaveValues: List<Double>,
    val latestHrBpm: Double?,
    val latestHrTimestampText: String,

    // Sleep Score & Breakdown (Sleep Score Semicircle Gauge widget)
    val sleepDurationText: String,
    val sleepHoursCompactText: String,
    val sleepSubText: String,
    val sleepScore: Int?,
    val sleepScoreLabel: String,
    val sleepEfficiencyPercent: Int?,
    val sleepRestorativePercent: Int?,
    val weekSleepBarMinutes: List<Int?>,

    // Heart Rate Split-Glass Hero widget
    val heartLabel: String,
    val heartValueText: String,
    val heartPrimaryBpm: Double?,
    val heartWeeklyAvgBpm: Double?,
    val heartMonthlyAvgBpm: Double?,

    // 2x2 Mini-Bento Grid extras (strictly real data)
    val spo2Percent: Double?,
    val hrvMs: Double?,
    val weightKg: Double?,
    val weightTrendValues: List<Double>,
    val hrvTrendValues: List<Double>,
    val recoverySubText: String,
    val recoveryValueText: String
)

object QoreWidgetDataBuilder {

    suspend fun loadSnapshot(
        context: Context,
        today: LocalDate = LocalDate.now()
    ): QoreWidgetSnapshot = withContext(Dispatchers.IO) {
        val app = context.applicationContext as? QorePulseApp
            ?: return@withContext buildSnapshot(
                isDark = resolveIsDark(context, ThemeMode.SYSTEM),
                prefs = AppPreferences(),
                monthActivities = emptyList(),
                recentSleeps = emptyList(),
                monthVitals = emptyList(),
                todayWorkouts = emptyList(),
                today = today
            )
        val container = app.container
        val prefs = container.preferences.preferences.first()
        val dao = container.database.qoreDao()

        val todayIso = today.toString()
        val monthStartIso = today.minusDays(29).toString()
        val weekStartIso = today.minusDays(6).toString()

        val monthActivities = dao.getActivitiesSnapshot(monthStartIso, todayIso, prefs.selectedSource)
        val recentSleeps = dao.getSleepSessionsSnapshot(weekStartIso, todayIso, prefs.selectedSource)
        val monthVitals = dao.getVitalsSnapshot(monthStartIso, todayIso, prefs.selectedSource)
        val todayWorkouts = runCatching {
            dao.getAllWorkouts().filter {
                it.dateIso == todayIso && (prefs.selectedSource == null || it.sourcePackage == prefs.selectedSource)
            }
        }.getOrDefault(emptyList())

        buildSnapshot(
            isDark = resolveIsDark(context, prefs.themeMode),
            prefs = prefs,
            monthActivities = monthActivities,
            recentSleeps = recentSleeps,
            monthVitals = monthVitals,
            todayWorkouts = todayWorkouts,
            today = today
        )
    }

    /**
     * Backward-compatible overload for JVM unit tests and lightweight callers.
     */
    fun buildSnapshot(
        prefs: AppPreferences,
        todayActivities: List<DailyActivityEntity>,
        recentSleep: SleepSessionEntity?,
        recentVitals: List<VitalSampleEntity>,
        today: LocalDate = LocalDate.now()
    ): QoreWidgetSnapshot = buildSnapshot(
        isDark = prefs.themeMode == ThemeMode.DARK,
        prefs = prefs,
        monthActivities = todayActivities,
        recentSleeps = listOfNotNull(recentSleep),
        monthVitals = recentVitals,
        todayWorkouts = emptyList(),
        today = today
    )

    fun buildSnapshot(
        isDark: Boolean,
        prefs: AppPreferences,
        monthActivities: List<DailyActivityEntity>,
        recentSleeps: List<SleepSessionEntity>,
        monthVitals: List<VitalSampleEntity>,
        todayWorkouts: List<WorkoutSessionEntity> = emptyList(),
        today: LocalDate = LocalDate.now()
    ): QoreWidgetSnapshot {
        val todayIso = today.toString()
        val weekStart = today.minusDays(6)
        val weekStartIso = weekStart.toString()

        val todayActivities = monthActivities.filter { it.dateIso == todayIso }
        val totals = HealthRepository.aggregateActivityTotals(todayActivities)
        val recentVitals = monthVitals.filter { it.dateIso >= today.minusDays(3).toString() }
        val vitalMap = HealthRepository.summarizeVitals(recentVitals)

        // Greeting + initials (honest fallback if profile name empty)
        val firstName = prefs.profile.name.trim().split(" ").firstOrNull().orEmpty()
        val hour = LocalTime.now().hour
        val periodGreeting = when (hour) {
            in 4..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            else -> "Good Evening"
        }
        val greetingText = if (firstName.isNotEmpty()) "$periodGreeting, $firstName" else periodGreeting
        val initials = prefs.profile.name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "QP" }

        // Steps & Streak
        val steps = totals.steps
        val goal = prefs.stepGoal.coerceAtLeast(1)
        val rawPercent = steps?.let { ((it.toDouble() / goal.toDouble()) * 100.0).roundToInt() }
        val progressPercent = rawPercent?.coerceIn(0, 100) ?: 0
        val stepsText = Formatters.formatSteps(steps)
        val stepGoalText = "Goal ${Formatters.formatSteps(goal.toLong())}"
        val stepGoalBadgeText = when {
            rawPercent == null -> "No sync"
            rawPercent >= 100 -> "$rawPercent% · Hit"
            else -> "$rawPercent%"
        }

        // Consecutive days with recorded steps > 0 ending at today (or yesterday if today not synced yet)
        val stepsByDate = monthActivities
            .groupBy { it.dateIso }
            .mapValues { (_, rows) -> rows.mapNotNull { it.steps }.sum() }
        var streak = 0
        var cursor = if ((stepsByDate[todayIso] ?: 0L) > 0L) today else today.minusDays(1)
        while (streak < 30) {
            if ((stepsByDate[cursor.toString()] ?: 0L) > 0L) {
                streak++
                cursor = cursor.minusDays(1)
            } else {
                break
            }
        }

        val activeCaloriesKcal = totals.activeCaloriesKcal
        val activeCaloriesText = activeCaloriesKcal?.let {
            "${Formatters.formatInt(it)} kcal"
        } ?: Formatters.UNAVAILABLE

        val distanceMeters = totals.distanceMeters
        val distanceText = Formatters.formatDistance(distanceMeters, prefs.unitSystem)

        val workoutMins = todayWorkouts.sumOf { it.durationMinutes }
        val activeMinutesToday = if (workoutMins > 0) workoutMins else null
        val activeMinutesText = activeMinutesToday?.let { "$it min" } ?: Formatters.UNAVAILABLE

        // Heart rate: waveform for today, plus weekly & monthly averages
        val hrMonthSamples = monthVitals.filter { it.metricType == VitalType.HEART_RATE.name }
        val rhrMonthSamples = monthVitals.filter { it.metricType == VitalType.RESTING_HR.name }

        val todayHrSamples = hrMonthSamples
            .filter { it.dateIso == todayIso }
            .sortedBy { it.timestampMillis }
        val fallbackHrSamples = if (todayHrSamples.size >= 2) {
            todayHrSamples
        } else {
            hrMonthSamples.sortedBy { it.timestampMillis }.takeLast(18)
        }
        val todayHrWaveValues = downsample(fallbackHrSamples.map { it.value }, 18)

        val latestHrSample = hrMonthSamples.maxByOrNull { it.timestampMillis }
        val latestRhrSample = rhrMonthSamples.maxByOrNull { it.timestampMillis }

        val rhrLatest = vitalMap[VitalType.RESTING_HR]?.latestValue
        val hrLatest = vitalMap[VitalType.HEART_RATE]?.latestValue

        val heartPrimarySample = latestHrSample ?: latestRhrSample
        val heartPrimaryBpm = heartPrimarySample?.value
        val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        val dayFmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
        val zone = ZoneId.systemDefault()
        val latestHrTimestampText = heartPrimarySample?.let { sample ->
            val zdt = Instant.ofEpochMilli(sample.timestampMillis).atZone(zone)
            val prefix = when (zdt.toLocalDate()) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                else -> zdt.toLocalDate().format(dayFmt)
            }
            "$prefix ${zdt.format(timeFmt)}"
        } ?: "Awaiting sync"

        val hrWeeklyValues = hrMonthSamples.filter { it.dateIso >= weekStartIso }.map { it.value }
            .ifEmpty { rhrMonthSamples.filter { it.dateIso >= weekStartIso }.map { it.value } }
        val hrMonthlyValues = hrMonthSamples.map { it.value }
            .ifEmpty { rhrMonthSamples.map { it.value } }
        val heartWeeklyAvgBpm = if (hrWeeklyValues.isNotEmpty()) hrWeeklyValues.average() else null
        val heartMonthlyAvgBpm = if (hrMonthlyValues.isNotEmpty()) hrMonthlyValues.average() else null

        val heartLabel: String
        val heartValueText: String
        if (rhrLatest != null) {
            heartLabel = "Rest HR"
            heartValueText = Formatters.formatInt(rhrLatest, " bpm")
        } else if (hrLatest != null) {
            heartLabel = "Heart"
            heartValueText = Formatters.formatInt(hrLatest, " bpm")
        } else {
            heartLabel = "Rest HR"
            heartValueText = Formatters.UNAVAILABLE
        }

        // Sleep summary + Score + 7-night mini bar chart
        val latestSleepEntity = recentSleeps.maxByOrNull { it.endEpochMillis }
        val sleepDurationText = Formatters.formatDurationMinutes(latestSleepEntity?.totalMinutes)
        val sleepHoursCompactText = latestSleepEntity?.totalMinutes?.let { mins ->
            String.format(Locale.getDefault(), "%.2f", mins / 60.0)
        } ?: Formatters.UNAVAILABLE

        val sleepEfficiencyPercent: Int?
        val sleepRestorativePercent: Int?
        val sleepScore: Int?
        val sleepSubText: String

        if (latestSleepEntity != null) {
            val summary = SleepSummary(
                sessionId = latestSleepEntity.sessionId,
                dateIso = latestSleepEntity.dateIso,
                startEpochMillis = latestSleepEntity.startEpochMillis,
                endEpochMillis = latestSleepEntity.endEpochMillis,
                totalMinutes = latestSleepEntity.totalMinutes,
                deepMinutes = latestSleepEntity.deepMinutes,
                lightMinutes = latestSleepEntity.lightMinutes,
                remMinutes = latestSleepEntity.remMinutes,
                awakeMinutes = latestSleepEntity.awakeMinutes,
                sourcePackage = latestSleepEntity.sourcePackage,
                stages = emptyList()
            )
            val enriched = HealthRepository.enrichSingleSleep(
                session = summary,
                vitalSamples = monthVitals,
                sleepGoalMinutes = prefs.sleepGoalMinutes
            )
            sleepScore = enriched.sleepScore
            sleepEfficiencyPercent = enriched.stageRatio?.efficiencyPercent
            sleepRestorativePercent = enriched.stageRatio?.restorativePercent?.roundToInt()

            sleepSubText = if (sleepEfficiencyPercent != null) {
                "$sleepEfficiencyPercent% eff · Goal ${Formatters.formatDurationMinutes(prefs.sleepGoalMinutes)}"
            } else {
                val prefix = if (latestSleepEntity.dateIso == todayIso) "Last night" else latestSleepEntity.dateIso
                "$prefix · Goal ${Formatters.formatDurationMinutes(prefs.sleepGoalMinutes)}"
            }
        } else {
            sleepScore = null
            sleepEfficiencyPercent = null
            sleepRestorativePercent = null
            sleepSubText = "Goal ${Formatters.formatDurationMinutes(prefs.sleepGoalMinutes)}"
        }

        val sleepScoreLabel = when {
            sleepScore == null -> "Awaiting sync"
            sleepScore >= 85 -> "Excellent"
            sleepScore >= 70 -> "Good"
            sleepScore >= 55 -> "Fair"
            else -> "Low"
        }

        val sleepByDate = recentSleeps.groupBy { it.dateIso }
        val weekSleepBarMinutes = (0..6).map { offset ->
            val iso = weekStart.plusDays(offset.toLong()).toString()
            sleepByDate[iso]?.maxOfOrNull { it.totalMinutes }
        }

        // Recovery / SpO2 / HRV / Weight mini-cards (strictly real)
        val spo2 = vitalMap[VitalType.SPO2]?.latestValue
        val hrv = vitalMap[VitalType.HRV_RMSSD]?.latestValue
        val weightLatest = monthVitals
            .filter { it.metricType == VitalType.WEIGHT.name }
            .maxByOrNull { it.timestampMillis }?.value
        val weightTrendValues = downsample(
            monthVitals.filter { it.metricType == VitalType.WEIGHT.name }
                .sortedBy { it.timestampMillis }
                .map { it.value },
            14
        )
        val hrvTrendValues = downsample(
            monthVitals.filter { it.metricType == VitalType.HRV_RMSSD.name }
                .sortedBy { it.timestampMillis }
                .map { it.value },
            14
        )

        val recoveryLabel: String
        val recoveryValueText: String
        when {
            hrv != null && spo2 != null -> {
                recoveryLabel = "HRV · SpO₂"
                recoveryValueText = "${Formatters.formatInt(hrv, " ms")} · ${Formatters.formatInt(spo2, "%")}"
            }
            hrv != null -> {
                recoveryLabel = "HRV"
                recoveryValueText = Formatters.formatInt(hrv, " ms")
            }
            spo2 != null -> {
                recoveryLabel = "SpO₂"
                recoveryValueText = Formatters.formatInt(spo2, "%")
            }
            else -> {
                recoveryLabel = "HRV · SpO₂"
                recoveryValueText = Formatters.UNAVAILABLE
            }
        }

        val syncMillis = listOfNotNull(prefs.lastSyncMillis, prefs.lastBackgroundSyncMillis).maxOrNull()
        val syncTimeShort = if (syncMillis != null) {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(syncMillis))
        } else {
            "Tap sync"
        }
        val syncStatusText = if (syncMillis != null) {
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(syncMillis))
            "Synced $timeStr"
        } else {
            "Tap sync"
        }

        val hasAnyData = steps != null ||
            activeCaloriesKcal != null ||
            distanceMeters != null ||
            latestSleepEntity != null ||
            heartPrimaryBpm != null ||
            hrv != null ||
            spo2 != null ||
            weightLatest != null

        return QoreWidgetSnapshot(
            isDark = isDark,
            unitSystem = prefs.unitSystem,
            greetingText = greetingText,
            userInitials = initials,
            syncStatusText = syncStatusText,
            syncTimeShort = syncTimeShort,
            hasAnyData = hasAnyData,
            steps = steps,
            stepsText = stepsText,
            stepGoal = goal,
            stepGoalText = stepGoalText,
            stepProgressPercent = progressPercent,
            stepGoalBadgeText = stepGoalBadgeText,
            stepStreakDays = streak,
            activeCaloriesKcal = activeCaloriesKcal,
            activeCaloriesText = activeCaloriesText,
            distanceMeters = distanceMeters,
            distanceText = distanceText,
            activeMinutesToday = activeMinutesToday,
            activeMinutesText = activeMinutesText,
            todayHrWaveValues = todayHrWaveValues,
            latestHrBpm = hrLatest ?: rhrLatest,
            latestHrTimestampText = latestHrTimestampText,
            sleepDurationText = sleepDurationText,
            sleepHoursCompactText = sleepHoursCompactText,
            sleepSubText = sleepSubText,
            sleepScore = sleepScore,
            sleepScoreLabel = sleepScoreLabel,
            sleepEfficiencyPercent = sleepEfficiencyPercent,
            sleepRestorativePercent = sleepRestorativePercent,
            weekSleepBarMinutes = weekSleepBarMinutes,
            heartLabel = heartLabel,
            heartValueText = heartValueText,
            heartPrimaryBpm = heartPrimaryBpm,
            heartWeeklyAvgBpm = heartWeeklyAvgBpm,
            heartMonthlyAvgBpm = heartMonthlyAvgBpm,
            spo2Percent = spo2,
            hrvMs = hrv,
            weightKg = weightLatest,
            weightTrendValues = weightTrendValues,
            hrvTrendValues = hrvTrendValues,
            recoverySubText = recoveryLabel,
            recoveryValueText = recoveryValueText
        )
    }

    private fun resolveIsDark(context: Context, mode: ThemeMode): Boolean = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> {
            val mask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            mask == Configuration.UI_MODE_NIGHT_YES
        }
    }

    private fun downsample(values: List<Double>, maxCount: Int): List<Double> {
        if (values.size <= maxCount) return values
        val out = ArrayList<Double>(maxCount)
        val last = values.lastIndex.toDouble()
        for (i in 0 until maxCount) {
            val idx = ((i.toDouble() / (maxCount - 1)) * last).toInt().coerceIn(0, values.lastIndex)
            out += values[idx]
        }
        return out
    }
}
