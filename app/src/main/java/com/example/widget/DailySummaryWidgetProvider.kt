package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DailySummaryWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snapshot = QoreWidgetDataBuilder.loadSnapshot(context)
                val views = QoreWidgetUpdater.buildDailySummaryRemoteViews(context, snapshot)
                appWidgetManager.updateAppWidget(appWidgetIds, views)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
