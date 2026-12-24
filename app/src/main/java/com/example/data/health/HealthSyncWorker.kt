package com.example.data.health

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.QorePulseApp
import com.example.data.model.HealthConnectAvailability
import kotlinx.coroutines.flow.first

/**
 * Periodic and one-time background worker that synchronizes active workouts and daily
 * summaries from Health Connect into the local Room archive when background read permission
 * is granted. Never fabricates data and fails gracefully if permissions were revoked.
 */
class HealthSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? QorePulseApp ?: return Result.failure()
        val container = app.container
        val prefs = container.preferences.preferences.first()
        val isManualBackgroundTest = inputData.getBoolean(KEY_ONE_TIME, false)

        if (!isManualBackgroundTest && !prefs.backgroundSyncEnabled) {
            return Result.success()
        }

        val permState = container.healthConnectManager.getPermissionState()
        if (permState.availability != HealthConnectAvailability.AVAILABLE) {
            return Result.success()
        }
        if (!permState.hasAnyForeground) {
            return Result.success()
        }
        if (!isManualBackgroundTest && !permState.backgroundReadGranted) {
            return Result.success()
        }

        return try {
            val res = container.healthRepository.syncFromHealthConnect(
                daysBack = inputData.getLong(KEY_DAYS_BACK, DEFAULT_BG_DAYS_BACK),
                originLabel = "Background"
            )
            container.preferences.setLastBackgroundSyncMillis(res.timestampMillis)

            if (prefs.notificationsEnabled) {
                if (prefs.notifyBackgroundSync && res.recordsSynced > 0) {
                    val workoutMatch = Regex("\\((\\d+) workout").find(res.message)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                    com.example.data.notifications.QoreNotificationHelper.postSyncSummary(
                        context = applicationContext,
                        recordsSynced = res.recordsSynced,
                        workoutCount = workoutMatch
                    )
                }
                if (prefs.notifyGoalReached) {
                    val todayIso = java.time.LocalDate.now().toString()
                    val todaySteps = container.healthRepository.getTodayStepCount(todayIso, prefs.selectedSource)
                    if (todaySteps != null && todaySteps >= prefs.stepGoal && prefs.lastStepGoalNotifiedDateIso != todayIso) {
                        com.example.data.notifications.QoreNotificationHelper.postStepGoalReached(
                            context = applicationContext,
                            steps = todaySteps,
                            goal = prefs.stepGoal
                        )
                        container.preferences.setLastStepGoalNotifiedDateIso(todayIso)
                    }
                }
            }

            com.example.widget.QoreWidgetUpdater.updateAll(applicationContext)

            if (res.status == com.example.data.model.SyncStatus.ERROR && runAttemptCount < 2) {
                Result.retry()
            } else {
                Result.success()
            }
        } catch (_: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_DAYS_BACK = "days_back"
        const val KEY_ONE_TIME = "one_time"
        const val DEFAULT_BG_DAYS_BACK = 7L
    }
}
