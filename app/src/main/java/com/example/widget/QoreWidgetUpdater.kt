package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.model.AppTab
import com.example.data.model.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object QoreWidgetUpdater {

    const val EXTRA_START_TAB = "com.example.widget.EXTRA_START_TAB"
    const val EXTRA_TRIGGER_SYNC = "com.example.widget.EXTRA_TRIGGER_SYNC"
    const val ACTION_SYNC_NOW = "com.example.widget.ACTION_SYNC_NOW"

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun updateAllAsync(context: Context) {
        val appContext = context.applicationContext
        widgetScope.launch {
            updateAll(appContext)
        }
    }

    suspend fun updateAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        val snapshot = runCatching { QoreWidgetDataBuilder.loadSnapshot(appContext) }.getOrNull() ?: return

        val stepsIds = manager.getAppWidgetIds(ComponentName(appContext, StepsWidgetProvider::class.java))
        if (stepsIds.isNotEmpty()) {
            val views = buildStepsRemoteViews(appContext, snapshot)
            manager.updateAppWidget(stepsIds, views)
        }

        val summaryIds = manager.getAppWidgetIds(ComponentName(appContext, DailySummaryWidgetProvider::class.java))
        if (summaryIds.isNotEmpty()) {
            val views = buildDailySummaryRemoteViews(appContext, snapshot)
            manager.updateAppWidget(summaryIds, views)
        }

        val compactIds = manager.getAppWidgetIds(ComponentName(appContext, SleepVitalsWidgetProvider::class.java))
        if (compactIds.isNotEmpty()) {
            val views = buildSleepVitalsRemoteViews(appContext, snapshot)
            manager.updateAppWidget(compactIds, views)
        }
    }

    fun buildStepsRemoteViews(context: Context, snapshot: QoreWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_steps_goal)
        views.setTextViewText(R.id.widget_steps_value, snapshot.stepsText)
        views.setTextViewText(R.id.widget_steps_goal, snapshot.stepGoalText)
        views.setTextViewText(R.id.widget_steps_badge, snapshot.stepGoalBadgeText)
        views.setProgressBar(R.id.widget_steps_progress, 100, snapshot.stepProgressPercent, false)
        views.setTextViewText(R.id.widget_steps_kcal, snapshot.activeCaloriesText)
        views.setTextViewText(
            R.id.widget_steps_distance,
            if (snapshot.hasAnyData) snapshot.distanceText else snapshot.syncStatusText
        )

        views.setOnClickPendingIntent(
            R.id.widget_steps_root,
            openTabPendingIntent(context, AppTab.ACTIVITY, requestCode = 101)
        )
        views.setOnClickPendingIntent(
            R.id.widget_steps_sync_btn,
            syncBroadcastPendingIntent(context, requestCode = 201)
        )
        return views
    }

    fun buildDailySummaryRemoteViews(context: Context, snapshot: QoreWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_daily_summary)
        views.setTextViewText(R.id.widget_summary_sync_status, "· ${snapshot.syncStatusText}")
        views.setTextViewText(R.id.widget_summary_steps_val, snapshot.stepsText)
        views.setTextViewText(R.id.widget_summary_steps_sub, snapshot.stepGoalBadgeText)
        views.setTextViewText(R.id.widget_summary_sleep_val, snapshot.sleepDurationText)
        views.setTextViewText(R.id.widget_summary_sleep_sub, snapshot.sleepSubText)
        views.setTextViewText(R.id.widget_summary_heart_label, snapshot.heartLabel)
        views.setTextViewText(R.id.widget_summary_heart_val, snapshot.heartValueText)
        views.setTextViewText(
            R.id.widget_summary_kcal_sub,
            if (snapshot.activeCaloriesText != Formatters.UNAVAILABLE) {
                "${snapshot.activeCaloriesText} active"
            } else {
                "Active kcal ${Formatters.UNAVAILABLE}"
            }
        )
        views.setTextViewText(R.id.widget_summary_recovery_label, snapshot.recoverySubText)
        views.setTextViewText(R.id.widget_summary_recovery_val, snapshot.recoveryValueText)
        views.setTextViewText(
            R.id.widget_summary_distance_sub,
            if (snapshot.distanceText != Formatters.UNAVAILABLE) {
                snapshot.distanceText
            } else {
                "Distance ${Formatters.UNAVAILABLE}"
            }
        )

        views.setOnClickPendingIntent(
            R.id.widget_summary_root,
            openTabPendingIntent(context, AppTab.HOME, requestCode = 102)
        )
        views.setOnClickPendingIntent(
            R.id.widget_summary_tile_steps,
            openTabPendingIntent(context, AppTab.ACTIVITY, requestCode = 103)
        )
        views.setOnClickPendingIntent(
            R.id.widget_summary_tile_sleep,
            openTabPendingIntent(context, AppTab.SLEEP, requestCode = 104)
        )
        views.setOnClickPendingIntent(
            R.id.widget_summary_tile_heart,
            openTabPendingIntent(context, AppTab.VITALS, requestCode = 105)
        )
        views.setOnClickPendingIntent(
            R.id.widget_summary_tile_recovery,
            openTabPendingIntent(context, AppTab.VITALS, requestCode = 106)
        )
        views.setOnClickPendingIntent(
            R.id.widget_summary_sync_btn,
            syncBroadcastPendingIntent(context, requestCode = 202)
        )
        return views
    }

    fun buildSleepVitalsRemoteViews(context: Context, snapshot: QoreWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_sleep_vitals)
        views.setTextViewText(R.id.widget_compact_sleep_val, snapshot.sleepDurationText)

        val vitalsDisplay = when {
            snapshot.heartValueText != Formatters.UNAVAILABLE &&
                snapshot.recoveryValueText != Formatters.UNAVAILABLE ->
                "${snapshot.heartValueText} · ${snapshot.recoveryValueText}"
            snapshot.heartValueText != Formatters.UNAVAILABLE ->
                snapshot.heartValueText
            snapshot.recoveryValueText != Formatters.UNAVAILABLE ->
                snapshot.recoveryValueText
            else -> Formatters.UNAVAILABLE
        }
        val vitalsLabel = when {
            snapshot.heartValueText != Formatters.UNAVAILABLE &&
                snapshot.recoveryValueText != Formatters.UNAVAILABLE ->
                "${snapshot.heartLabel} · ${snapshot.recoverySubText}"
            snapshot.heartValueText != Formatters.UNAVAILABLE ->
                snapshot.heartLabel
            snapshot.recoveryValueText != Formatters.UNAVAILABLE ->
                snapshot.recoverySubText
            else -> snapshot.heartLabel
        }
        views.setTextViewText(R.id.widget_compact_vitals_label, vitalsLabel)
        views.setTextViewText(R.id.widget_compact_vitals_val, vitalsDisplay)

        views.setOnClickPendingIntent(
            R.id.widget_compact_root,
            openTabPendingIntent(context, AppTab.HOME, requestCode = 107)
        )
        views.setOnClickPendingIntent(
            R.id.widget_compact_sleep_tile,
            openTabPendingIntent(context, AppTab.SLEEP, requestCode = 108)
        )
        views.setOnClickPendingIntent(
            R.id.widget_compact_vitals_tile,
            openTabPendingIntent(context, AppTab.VITALS, requestCode = 109)
        )
        views.setOnClickPendingIntent(
            R.id.widget_compact_sync_btn,
            syncBroadcastPendingIntent(context, requestCode = 203)
        )
        return views
    }

    fun openTabPendingIntent(
        context: Context,
        tab: AppTab,
        requestCode: Int,
        triggerSync: Boolean = false
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_START_TAB, tab.name)
            putExtra(EXTRA_TRIGGER_SYNC, triggerSync)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun syncBroadcastPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, QoreWidgetSyncReceiver::class.java).apply {
            action = ACTION_SYNC_NOW
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
