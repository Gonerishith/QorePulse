package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.Formatters

/**
 * Manages opt-in local notifications for background Health Connect sync summaries
 * and daily step goal milestones. Strictly respects Android 13+ POST_NOTIFICATIONS
 * permission and fails silently if permission is denied or notifications are disabled.
 */
object QoreNotificationHelper {

    const val CHANNEL_SYNC = "qorepulse_sync_channel"
    const val CHANNEL_GOALS = "qorepulse_goals_channel"

    private const val NOTIFICATION_ID_SYNC = 2001
    private const val NOTIFICATION_ID_GOAL = 2002

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val syncChannel = NotificationChannel(
            CHANNEL_SYNC,
            "Health Sync",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Quiet summaries when background Health Connect sync archives new records."
        }
        val goalChannel = NotificationChannel(
            CHANNEL_GOALS,
            "Activity Goals",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Celebrations when you reach your daily step target."
        }
        manager.createNotificationChannel(syncChannel)
        manager.createNotificationChannel(goalChannel)
    }

    fun postSyncSummary(
        context: Context,
        recordsSynced: Int,
        workoutCount: Int
    ) {
        if (recordsSynced <= 0 || !hasNotificationPermission(context)) return
        ensureChannels(context)

        val text = if (workoutCount > 0) {
            "Archived $recordsSynced entries including $workoutCount workout(s)."
        } else {
            "Archived $recordsSynced new Health Connect entries locally."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_SYNC)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("QorePulse sync complete")
            .setContentText(text)
            .setContentIntent(launchAppPendingIntent(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_SYNC, notification)
        }
    }

    fun postStepGoalReached(
        context: Context,
        steps: Long,
        goal: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val notification = NotificationCompat.Builder(context, CHANNEL_GOALS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Daily step goal reached!")
            .setContentText("You reached ${Formatters.formatSteps(steps)} steps (target ${Formatters.formatSteps(goal.toLong())}).")
            .setContentIntent(launchAppPendingIntent(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_GOAL, notification)
        }
    }

    private fun launchAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
