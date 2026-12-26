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
import com.example.data.model.UnitSystem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
            manager.updateAppWidget(stepsIds, buildStepsRemoteViews(appContext, snapshot))
        }

        val summaryIds = manager.getAppWidgetIds(ComponentName(appContext, DailySummaryWidgetProvider::class.java))
        if (summaryIds.isNotEmpty()) {
            manager.updateAppWidget(summaryIds, buildDailySummaryRemoteViews(appContext, snapshot))
        }

        val compactIds = manager.getAppWidgetIds(ComponentName(appContext, SleepVitalsWidgetProvider::class.java))
        if (compactIds.isNotEmpty()) {
            manager.updateAppWidget(compactIds, buildSleepVitalsRemoteViews(appContext, snapshot))
        }

        val sleepScoreIds = manager.getAppWidgetIds(ComponentName(appContext, SleepScoreWidgetProvider::class.java))
        if (sleepScoreIds.isNotEmpty()) {
            manager.updateAppWidget(sleepScoreIds, buildSleepScoreRemoteViews(appContext, snapshot))
        }

        val hrIds = manager.getAppWidgetIds(ComponentName(appContext, HeartRateWidgetProvider::class.java))
        if (hrIds.isNotEmpty()) {
            manager.updateAppWidget(hrIds, buildHeartRateRemoteViews(appContext, snapshot))
        }
    }

    /**
     * Walk / Steps Liquid Glass card with diagonal-striped progress bar & glowing HR sparkline.
     */
    fun buildStepsRemoteViews(context: Context, snapshot: QoreWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_steps_goal)
        val bmp = QoreWidgetGlassRenderer.renderWalkStepsWidget(snapshot)
        views.setImageViewBitmap(R.id.widget_steps_canvas, bmp)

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

    /**
     * 2x2 Liquid Glass Mini-Bento Grid (Calories Ring, SpO2/Steps Ring, Sleep 7-Bar, Weight/HRV Curve).
     */
    fun buildDailySummaryRemoteViews(context: Context, snapshot: QoreWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_daily_summary)

        // Tile 1: Active Calories Ring (vs 500 kcal active target)
        val calVal = snapshot.activeCaloriesKcal
        val calBmp = QoreWidgetGlassRenderer.renderBentoRingTile(
            title = "Calories",
            valueText = calVal?.let { Formatters.formatInt(it) } ?: Formatters.UNAVAILABLE,
            unitText = "kcal",
            progress = ((calVal ?: 0.0) / 500.0).toFloat().coerceIn(0f, 1f),
            accentColor = 0xFFFF6B4A.toInt(),
            isDark = snapshot.isDark,
            iconKind = "flame"
        )
        views.setImageViewBitmap(R.id.widget_summary_tile_calories, calBmp)
        views.setOnClickPendingIntent(
            R.id.widget_summary_tile_calories,
            openTabPendingIntent(context, AppTab.ACTIVITY, requestCode = 103)
        )

        // Tile 2: SpO2 Ring (falls back honestly to Steps goal % if no SpO2 synced yet)
        val spo2 = snapshot.spo2Percent
        val spo2Bmp = if (spo2 != null) {
            QoreWidgetGlassRenderer.renderBentoRingTile(
                title = "SpO₂",
                valueText = "${spo2.roundToInt()}",
                unitText = "% sat",
                progress = (spo2 / 100.0).toFloat().coerceIn(0f, 1f),
                accentColor = 0xFF0EA5C6.toInt(),
                isDark = snapshot.isDark,
                iconKind = "drop"
            )
        } else {
            QoreWidgetGlassRenderer.renderBentoRingTile(
                title = "Steps",
                valueText = snapshot.stepsText,
                unitText = "${snapshot.stepProgressPercent}% goal",
                progress = (snapshot.stepProgressPercent / 100f).coerceIn(0f, 1f),
                accentColor = 0xFF0284C7.toInt(),
                isDark = snapshot.isDark,
                iconKind = "drop"
            )
        }
        views.setImageViewBitmap(R.id.widget_summary_tile_spo2, spo2Bmp)
        views.setOnClickPendingIntent(
            R.id.widget_summary_tile_spo2,
            openTabPendingIntent(context, if (spo2 != null) AppTab.VITALS else AppTab.ACTIVITY, requestCode = 106)
        )

        // Tile 3: Sleep Duration + 7-night vertical mini bar chart
        val sleepBmp = QoreWidgetGlassRenderer.renderBentoSleepBarsTile(
            durationHoursText = snapshot.sleepHoursCompactText,
            weekMinutes = snapshot.weekSleepBarMinutes,
            isDark = snapshot.isDark
        )
        views.setImageViewBitmap(R.id.widget_summary_tile_sleep, sleepBmp)
        views.setOnClickPendingIntent(
            R.id.widget_summary_tile_sleep,
            openTabPendingIntent(context, AppTab.SLEEP, requestCode = 104)
        )

        // Tile 4: Weight + trend curve (honestly falls back to HRV trend if no weight readings logged)
        val trendBmp = if (snapshot.weightKg != null) {
            val wVal = if (snapshot.unitSystem == UnitSystem.IMPERIAL) {
                snapshot.weightKg * 2.2046226
            } else {
                snapshot.weightKg
            }
            val wUnit = if (snapshot.unitSystem == UnitSystem.IMPERIAL) "lb" else "kg"
            QoreWidgetGlassRenderer.renderBentoTrendTile(
                title = "Weight",
                valueText = Formatters.formatDecimal(wVal, 1),
                unitText = wUnit,
                values = snapshot.weightTrendValues,
                accentColor = 0xFF10B981.toInt(),
                isDark = snapshot.isDark
            )
        } else {
            QoreWidgetGlassRenderer.renderBentoTrendTile(
                title = "HRV",
                valueText = snapshot.hrvMs?.let { Formatters.formatInt(it) } ?: Formatters.UNAVAILABLE,
                unitText = "ms",
                values = snapshot.hrvTrendValues,
                accentColor = 0xFF0D9488.toInt(),
                isDark = snapshot.isDark
            )
        }
        views.setImageViewBitmap(R.id.widget_summary_tile_trend, trendBmp)
        views.setOnClickPendingIntent(
            R.id.widget_summary_tile_trend,
            openTabPendingIntent(context, AppTab.VITALS, requestCode = 105)
        )

        views.setOnClickPendingIntent(
            R.id.widget_summary_root,
            openTabPendingIntent(context, AppTab.HOME, requestCode = 102)
        )
        return views
    }

    /**
     * Compact 4x1 Frozen Glass pill bar showing latest sleep + heart/recovery vitals.
     */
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

    /**
     * Liquid Glass Semicircle Sleep Score Gauge Widget (4x3 resizable).
     */
    fun buildSleepScoreRemoteViews(context: Context, snapshot: QoreWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_sleep_score)
        val bmp = QoreWidgetGlassRenderer.renderSleepScoreHero(snapshot)
        views.setImageViewBitmap(R.id.widget_sleep_score_canvas, bmp)

        views.setOnClickPendingIntent(
            R.id.widget_sleep_score_root,
            openTabPendingIntent(context, AppTab.SLEEP, requestCode = 110)
        )
        views.setOnClickPendingIntent(
            R.id.widget_sleep_score_nav_sleep,
            openTabPendingIntent(context, AppTab.SLEEP, requestCode = 111)
        )
        views.setOnClickPendingIntent(
            R.id.widget_sleep_score_nav_vitals,
            openTabPendingIntent(context, AppTab.VITALS, requestCode = 112)
        )
        views.setOnClickPendingIntent(
            R.id.widget_sleep_score_nav_activity,
            openTabPendingIntent(context, AppTab.ACTIVITY, requestCode = 113)
        )
        views.setOnClickPendingIntent(
            R.id.widget_sleep_score_sync_btn,
            syncBroadcastPendingIntent(context, requestCode = 204)
        )
        return views
    }

    /**
     * Split-Glass Heart Rate Hero Widget (2x2 resizable).
     */
    fun buildHeartRateRemoteViews(context: Context, snapshot: QoreWidgetSnapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_heart_rate)
        val bmp = QoreWidgetGlassRenderer.renderHeartRateSplitWidget(snapshot)
        views.setImageViewBitmap(R.id.widget_hr_canvas, bmp)

        views.setOnClickPendingIntent(
            R.id.widget_hr_root,
            openTabPendingIntent(context, AppTab.VITALS, requestCode = 114)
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
