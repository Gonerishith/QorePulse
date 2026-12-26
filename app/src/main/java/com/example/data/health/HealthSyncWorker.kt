package com.example.data.health

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.QorePulseApp
import kotlinx.coroutines.flow.first

/**
 * Reliable periodic and one-time background worker that synchronizes workouts and daily
 * summaries from Health Connect into the local Room archive according to scheduled intervals (1h, 6h, 12h, 24h).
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

            if (prefs.profile.onboardingCompleted) {
                val coachResult = container.aiCoachService.generateAndStoreBriefing(
                    trigger = com.example.data.ai.OpenRouterCoachService.TRIGGER_BACKGROUND_SYNC,
                    forceRefresh = isManualBackgroundTest
                )
                if (coachResult is com.example.data.ai.AiCoachGenerationResult.Success &&
                    prefs.notificationsEnabled &&
                    prefs.notifyAiCoach
                ) {
                    val now = System.currentTimeMillis()
                    val lastNotified = prefs.lastAiCoachNotifiedMillis ?: 0L
                    val cooldownPassed = (now - lastNotified) >=
                        com.example.data.ai.OpenRouterCoachService.BACKGROUND_SYNC_COOLDOWN_MILLIS
                    if (isManualBackgroundTest || (coachResult.isFreshlyGenerated && cooldownPassed)) {
                        com.example.data.notifications.QoreNotificationHelper.postAiCoachBriefing(
                            context = applicationContext,
                            title = coachResult.briefing.notificationTitle,
                            shortMessage = coachResult.briefing.notificationMessage,
                            expandedText = coachResult.briefing.formatForExpandedNotification()
                        )
                        container.preferences.setLastAiCoachNotifiedMillis(now)
                    }
                }
            }

            com.example.widget.QoreWidgetUpdater.updateAll(applicationContext)

            Result.success()
        } catch (_: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val KEY_DAYS_BACK = "days_back"
        const val KEY_ONE_TIME = "one_time"
        const val DEFAULT_BG_DAYS_BACK = 7L
    }
}
