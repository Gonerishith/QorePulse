package com.example.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class UpdateInstallEvent {
    data class UserConfirmationRequired(val confirmIntent: Intent) : UpdateInstallEvent()
    data object Success : UpdateInstallEvent()
    data class Failure(val statusCode: Int, val message: String) : UpdateInstallEvent()
}

/**
 * Receives installation status callbacks from Android's [PackageInstaller] session API
 * for the explicit, non-exported QorePulse OTA update intent.
 * Never performs silent installation: always forwards [STATUS_PENDING_USER_ACTION] to the UI
 * so Android displays its official system confirmation dialog.
 */
class UpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_INSTALL_STATUS) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val rawMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    _events.tryEmit(UpdateInstallEvent.UserConfirmationRequired(confirmIntent))
                } else {
                    _events.tryEmit(
                        UpdateInstallEvent.Failure(
                            status,
                            "Android could not open the update confirmation screen."
                        )
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                _events.tryEmit(UpdateInstallEvent.Success)
            }

            else -> {
                val friendly = mapInstallFailureMessage(status, rawMessage)
                _events.tryEmit(UpdateInstallEvent.Failure(status, friendly))
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_STATUS = "com.example.update.ACTION_INSTALL_STATUS"

        private val _events = MutableSharedFlow<UpdateInstallEvent>(extraBufferCapacity = 8)
        val events: SharedFlow<UpdateInstallEvent> = _events.asSharedFlow()

        fun mapInstallFailureMessage(status: Int, rawMessage: String?): String = when (status) {
            PackageInstaller.STATUS_FAILURE_ABORTED ->
                "Installation was cancelled. Your data and current version are unchanged."
            PackageInstaller.STATUS_FAILURE_CONFLICT ->
                "This update conflicts with the installed app signature or version. Existing data was preserved."
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                "This update package is incompatible with your device."
            PackageInstaller.STATUS_FAILURE_INVALID ->
                "The downloaded update package is invalid or corrupted."
            PackageInstaller.STATUS_FAILURE_STORAGE ->
                "Not enough free storage space to install this update."
            PackageInstaller.STATUS_FAILURE_BLOCKED ->
                "Installation was blocked by Android security settings."
            else -> rawMessage?.takeIf { it.isNotBlank() }
                ?: "Update installation failed (code $status). Your existing data is safe."
        }
    }
}
