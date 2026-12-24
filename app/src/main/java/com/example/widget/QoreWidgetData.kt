package com.example.widget

import android.content.Context
import com.example.QorePulseApp
import com.example.data.db.DailyActivityEntity
import com.example.data.db.SleepSessionEntity
import com.example.data.db.VitalSampleEntity
import com.example.data.model.Formatters
import com.example.data.model.UnitSystem
import com.example.data.model.VitalType
import com.example.data.prefs.AppPreferences
import com.example.data.repository.HealthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class QoreWidgetSnapshot(
    val stepsText: String,
    val stepGoalText: String,
    val stepProgressPercent: Int,
    val stepGoalBadgeText: String,
    val activeCaloriesText: String,
    val distanceText: String,
    val sleepDurationText: String,
    val sleepSubText: String,
    val heartLabel: String,
    val heartValueText: String,
    val recoverySubText: String,
    val recoveryValueText: String,
    val syncStatusText: String,
    val hasAnyData: Boolean
)

object QoreWidgetDataBuilder {

    suspend fun loadSnapshot(
        context: Context,
        today: LocalDate = LocalDate.now()
    ): QoreWidgetSnapshot = withContext(Dispatchers.IO) {
        val app = context.applicationContext as? QorePulseApp
            ?: return@withContext buildSnapshot(
                prefs = AppPreferences(),
                todayActivities = emptyList(),
                recentSleep = null,
                recentVitals = emptyList(),
                today = today
            )
        val container = app.container
        val prefs = container.preferences.preferences.first()
        val dao = container.database.qoreDao()

        val todayIso = today.toString()
        val recentStartIso = today.minusDays(3).toString()

        val todayActivities = dao.getActivitiesSnapshot(todayIso, todayIso, prefs.selectedSource)
        val recentSleeps = dao.getSleepSessionsSnapshot(recentStartIso, todayIso, prefs.selectedSource)
        val recentVitals = dao.getVitalsSnapshot(recentStartIso, todayIso, prefs.selectedSource)

        buildSnapshot(
            prefs = prefs,
            todayActivities = todayActivities,
            recentSleep = recentSleeps.firstOrNull(),
            recentVitals = recentVitals,
            today = today
        )
    }

    fun buildSnapshot(
        prefs: AppPreferences,
        todayActivities: List<DailyActivityEntity>,
        recentSleep: SleepSessionEntity?,
        recentVitals: List<VitalSampleEntity>,
        today: LocalDate = LocalDate.now()
    ): QoreWidgetSnapshot {
        val totals = HealthRepository.aggregateActivityTotals(todayActivities)
        val vitalMap = HealthRepository.summarizeVitals(recentVitals)

        val steps = totals.steps
        val goal = prefs.stepGoal.coerceAtLeast(1)
        val rawPercent = steps?.let { ((it.toDouble() / goal.toDouble()) * 100.0).roundToInt() }
        val progressPercent = rawPercent?.coerceIn(0, 100) ?: 0

        val stepsText = Formatters.formatSteps(steps)
        val stepGoalText = "Goal ${Formatters.formatSteps(goal.toLong())}"
        val stepGoalBadgeText = when {
            rawPercent == null -> "No sync"
            rawPercent >= 100 -> "$rawPercent% · Goal hit"
            else -> "$rawPercent%"
        }

        val activeCaloriesText = totals.activeCaloriesKcal?.let {
            "${Formatters.formatInt(it)} kcal"
        } ?: Formatters.UNAVAILABLE

        val distanceText = Formatters.formatDistance(totals.distanceMeters, prefs.unitSystem)

        val sleepDurationText = Formatters.formatDurationMinutes(recentSleep?.totalMinutes)
        val sleepSubText = if (recentSleep != null) {
            val asleep = (recentSleep.deepMinutes ?: 0) +
                (recentSleep.lightMinutes ?: 0) +
                (recentSleep.remMinutes ?: 0)
            val totalStaged = asleep + (recentSleep.awakeMinutes ?: 0)
            if (totalStaged > 0 && recentSleep.awakeMinutes != null) {
                val eff = ((asleep.toFloat() / totalStaged.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
                "$eff% eff · Goal ${Formatters.formatDurationMinutes(prefs.sleepGoalMinutes)}"
            } else {
                val prefix = if (recentSleep.dateIso == today.toString()) "Last night" else recentSleep.dateIso
                "$prefix · Goal ${Formatters.formatDurationMinutes(prefs.sleepGoalMinutes)}"
            }
        } else {
            "Goal ${Formatters.formatDurationMinutes(prefs.sleepGoalMinutes)}"
        }

        val rhr = vitalMap[VitalType.RESTING_HR]?.latestValue
        val latestHr = vitalMap[VitalType.HEART_RATE]?.latestValue
        val heartLabel: String
        val heartValueText: String
        if (rhr != null) {
            heartLabel = "Rest HR"
            heartValueText = Formatters.formatInt(rhr, " bpm")
        } else if (latestHr != null) {
            heartLabel = "Heart"
            heartValueText = Formatters.formatInt(latestHr, " bpm")
        } else {
            heartLabel = "Rest HR"
            heartValueText = Formatters.UNAVAILABLE
        }

        val hrv = vitalMap[VitalType.HRV_RMSSD]?.latestValue
        val spo2 = vitalMap[VitalType.SPO2]?.latestValue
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
        val syncStatusText = if (syncMillis != null) {
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(syncMillis))
            "Synced $timeStr"
        } else {
            "Tap sync"
        }

        val hasAnyData = steps != null ||
            totals.activeCaloriesKcal != null ||
            totals.distanceMeters != null ||
            recentSleep != null ||
            rhr != null ||
            latestHr != null ||
            hrv != null ||
            spo2 != null

        return QoreWidgetSnapshot(
            stepsText = stepsText,
            stepGoalText = stepGoalText,
            stepProgressPercent = progressPercent,
            stepGoalBadgeText = stepGoalBadgeText,
            activeCaloriesText = activeCaloriesText,
            distanceText = distanceText,
            sleepDurationText = sleepDurationText,
            sleepSubText = sleepSubText,
            heartLabel = heartLabel,
            heartValueText = heartValueText,
            recoverySubText = recoveryLabel,
            recoveryValueText = recoveryValueText,
            syncStatusText = syncStatusText,
            hasAnyData = hasAnyData
        )
    }
}
