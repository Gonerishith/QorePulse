package com.example.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.QorePulseApp
import com.example.data.model.AppTab
import com.example.data.model.HealthConnectAvailability
import com.example.data.model.SyncStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class QoreWidgetSyncReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != QoreWidgetUpdater.ACTION_SYNC_NOW) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? QorePulseApp
                if (app == null) {
                    QoreWidgetUpdater.updateAll(context)
                    return@launch
                }
                val container = app.container
                val permState = container.healthConnectManager.getPermissionState()

                if (permState.availability != HealthConnectAvailability.AVAILABLE || !permState.hasAnyForeground) {
                    val launchIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(QoreWidgetUpdater.EXTRA_START_TAB, AppTab.DEVICES.name)
                        putExtra(QoreWidgetUpdater.EXTRA_TRIGGER_SYNC, true)
                    }
                    context.startActivity(launchIntent)
                    QoreWidgetUpdater.updateAll(context)
                    return@launch
                }

                if (permState.backgroundReadGranted) {
                    val result = container.healthRepository.syncFromHealthConnect(
                        daysBack = 7L,
                        originLabel = "Widget"
                    )
                    QoreWidgetUpdater.updateAll(context)
                    if (result.status == SyncStatus.ERROR) {
                        container.healthSyncScheduler.enqueueOneTimeSync(daysBack = 7L)
                    }
                } else {
                    // Background read isn't enabled yet; open QorePulse cleanly and run foreground sync
                    val launchIntent = Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP
                        putExtra(QoreWidgetUpdater.EXTRA_START_TAB, AppTab.HOME.name)
                        putExtra(QoreWidgetUpdater.EXTRA_TRIGGER_SYNC, true)
                    }
                    context.startActivity(launchIntent)
                    QoreWidgetUpdater.updateAll(context)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
