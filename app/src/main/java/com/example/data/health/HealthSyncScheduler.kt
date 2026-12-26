package com.example.data.health

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

data class BackgroundSyncStatus(
    val isScheduled: Boolean = false,
    val stateLabel: String = "Off",
    val isRunning: Boolean = false
)

/**
 * Schedules and monitors reliable periodic and one-time Health Connect background sync tasks
 * across 1h, 6h, 12h, and 24h intervals using WorkManager with REPLACE policy and robust execution constraints.
 */
class HealthSyncScheduler(context: Context) {

    private val workManager = WorkManager.getInstance(context.applicationContext)

    val periodicStatus: Flow<BackgroundSyncStatus> =
        workManager.getWorkInfosForUniqueWorkFlow(PERIODIC_WORK_NAME).map { infos ->
            val info = infos.firstOrNull { !it.state.isFinished } ?: infos.firstOrNull()
            when (info?.state) {
                WorkInfo.State.RUNNING -> BackgroundSyncStatus(
                    isScheduled = true,
                    stateLabel = "Syncing now",
                    isRunning = true
                )
                WorkInfo.State.ENQUEUED -> BackgroundSyncStatus(
                    isScheduled = true,
                    stateLabel = "Scheduled",
                    isRunning = false
                )
                WorkInfo.State.BLOCKED -> BackgroundSyncStatus(
                    isScheduled = true,
                    stateLabel = "Waiting for constraints",
                    isRunning = false
                )
                WorkInfo.State.SUCCEEDED -> BackgroundSyncStatus(
                    isScheduled = true,
                    stateLabel = "Completed",
                    isRunning = false
                )
                WorkInfo.State.FAILED -> BackgroundSyncStatus(
                    isScheduled = false,
                    stateLabel = "Last run failed",
                    isRunning = false
                )
                WorkInfo.State.CANCELLED, null -> BackgroundSyncStatus(
                    isScheduled = false,
                    stateLabel = "Off",
                    isRunning = false
                )
            }
        }

    fun schedulePeriodicSync(intervalHours: Int) {
        val clampedHours = intervalHours.coerceIn(1, 24).toLong()
        // Unconstrained or flexible constraints ensure WorkManager fires reliably on schedule
        val constraints = Constraints.Builder().build()

        val request = PeriodicWorkRequestBuilder<HealthSyncWorker>(clampedHours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .setInputData(
                workDataOf(
                    HealthSyncWorker.KEY_DAYS_BACK to HealthSyncWorker.DEFAULT_BG_DAYS_BACK,
                    HealthSyncWorker.KEY_ONE_TIME to false
                )
            )
            .addTag(WORK_TAG)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.REPLACE,
            request
        )
    }

    fun enqueueOneTimeSync(daysBack: Long = 7L) {
        val request = OneTimeWorkRequestBuilder<HealthSyncWorker>()
            .setInputData(
                workDataOf(
                    HealthSyncWorker.KEY_DAYS_BACK to daysBack,
                    HealthSyncWorker.KEY_ONE_TIME to true
                )
            )
            .addTag(WORK_TAG)
            .build()

        workManager.enqueueUniqueWork(
            ONE_TIME_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelPeriodicSync() {
        workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
    }

    companion object {
        const val PERIODIC_WORK_NAME = "qorepulse_hc_periodic_sync"
        const val ONE_TIME_WORK_NAME = "qorepulse_hc_one_time_sync"
        const val WORK_TAG = "qorepulse_hc_sync"
    }
}
