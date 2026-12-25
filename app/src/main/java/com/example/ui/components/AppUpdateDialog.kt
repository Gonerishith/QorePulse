package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.update.GithubUpdateHelper
import com.example.data.update.UpdateStage
import com.example.data.update.UpdateUiState
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AppUpdateDialog(
    state: UpdateUiState,
    onDownloadAndInstall: () -> Unit,
    onInstallDownloaded: () -> Unit,
    onAllowInstallPermission: () -> Unit,
    onRetry: () -> Unit,
    onCancelDownload: () -> Unit,
    onLater: () -> Unit,
    onSkipRelease: () -> Unit
) {
    val release = state.release ?: return
    val c = QoreTheme.colors

    Dialog(
        onDismissRequest = {
            if (state.stage != UpdateStage.DOWNLOADING) {
                onLater()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = state.stage != UpdateStage.DOWNLOADING,
            dismissOnClickOutside = state.stage != UpdateStage.DOWNLOADING
        )
    ) {
        FrostedGlassSurface(
            shape = RoundedCornerShape(28.dp),
            borderWidth = 1.dp,
            elevation = 18.dp,
            elevated = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("update_dialog")
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val badgeBg = when (state.stage) {
                        UpdateStage.ERROR -> c.heartBg
                        UpdateStage.READY_TO_INSTALL -> c.emeraldBg
                        else -> c.stepsBg
                    }
                    val badgeIcon = when (state.stage) {
                        UpdateStage.ERROR -> Icons.Rounded.ErrorOutline
                        UpdateStage.PERMISSION_REQUIRED -> Icons.Rounded.Security
                        UpdateStage.READY_TO_INSTALL -> Icons.Rounded.InstallMobile
                        else -> Icons.Rounded.SystemUpdate
                    }
                    val badgeTint = when (state.stage) {
                        UpdateStage.ERROR -> AccentHeart
                        UpdateStage.READY_TO_INSTALL -> AccentEmerald
                        else -> AccentSteps
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(badgeBg)
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = badgeTint,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (state.stage) {
                                UpdateStage.DOWNLOADING -> "Downloading update…"
                                UpdateStage.READY_TO_INSTALL -> "Update ready to install"
                                UpdateStage.PERMISSION_REQUIRED -> "Allow app installs"
                                UpdateStage.ERROR -> "Update failed"
                                else -> "Update available"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = c.ink
                        )
                        val dateStr = if (release.publishedAtMillis > 0L) {
                            SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                                .format(Date(release.publishedAtMillis))
                        } else null
                        val meta = listOfNotNull(
                            release.title,
                            GithubUpdateHelper.formatBytes(release.apkSizeBytes),
                            dateStr
                        ).joinToString(" · ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Tag & repo badge row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = c.emeraldBg,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = release.tagName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = AccentEmerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (state.repoSlug.isNotBlank()) {
                        Text(
                            text = state.repoSlug,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted
                        )
                    }
                }

                // Release notes card
                val cleanedNotes = formatReleaseNotes(release.body)
                if (cleanedNotes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = c.ghostTrack.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 170.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "Release notes",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = cleanedNotes,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = c.inkMuted
                            )
                        }
                    }
                }

                // Stage-specific status / progress / errors
                when (state.stage) {
                    UpdateStage.DOWNLOADING -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        if (state.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { state.downloadProgress.coerceIn(0f, 1f) },
                                color = AccentSteps,
                                trackColor = c.ghostTrack,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        } else {
                            LinearProgressIndicator(
                                color = AccentSteps,
                                trackColor = c.ghostTrack,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val pct = (state.downloadProgress * 100f).roundToInt().coerceIn(0, 100)
                        val progressLine = if (state.totalBytes > 0L) {
                            "$pct% · ${GithubUpdateHelper.formatBytes(state.downloadedBytes)} / ${GithubUpdateHelper.formatBytes(state.totalBytes)}"
                        } else {
                            GithubUpdateHelper.formatBytes(state.downloadedBytes)
                        }
                        Text(
                            text = progressLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = c.inkMuted
                        )
                    }

                    UpdateStage.PERMISSION_REQUIRED -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = c.amberBg.copy(alpha = if (c.isDark) 0.5f else 0.75f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Android requires permission for QorePulse to install APK updates directly. Tap Allow installs below, toggle permission on, and installation will continue automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    UpdateStage.READY_TO_INSTALL -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = c.emeraldBg.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Package downloaded cleanly. Tap Install update to open Android's installer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    UpdateStage.ERROR -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = c.heartBg.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.errorMessage ?: "Could not complete update.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AccentHeart,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    else -> Unit
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action buttons
                when (state.stage) {
                    UpdateStage.DOWNLOADING -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = onCancelDownload,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_cancel_btn")
                            ) {
                                Text("Cancel", color = AccentHeart)
                            }
                            TextButton(
                                onClick = onLater,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_later_btn")
                            ) {
                                Text("Hide", color = c.inkMuted)
                            }
                        }
                    }

                    UpdateStage.PERMISSION_REQUIRED -> {
                        Button(
                            onClick = onAllowInstallPermission,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.activePill,
                                contentColor = c.onActivePill
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_allow_install_btn")
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Allow installs")
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onLater,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_later_btn")
                            ) {
                                Text("Later", color = c.inkMuted)
                            }
                        }
                    }

                    UpdateStage.READY_TO_INSTALL -> {
                        Button(
                            onClick = onInstallDownloaded,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.activePill,
                                contentColor = c.onActivePill
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_install_btn")
                        ) {
                            Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Install update")
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onLater,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_later_btn")
                            ) {
                                Text("Later", color = c.inkMuted)
                            }
                        }
                    }

                    UpdateStage.ERROR -> {
                        Button(
                            onClick = onRetry,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.activePill,
                                contentColor = c.onActivePill
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_retry_btn")
                        ) {
                            Text("Retry")
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onLater,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_later_btn")
                            ) {
                                Text("Close", color = c.inkMuted)
                            }
                        }
                    }

                    else -> {
                        Button(
                            onClick = onDownloadAndInstall,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.activePill,
                                contentColor = c.onActivePill
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_download_btn")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Update now")
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onSkipRelease,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_skip_btn")
                            ) {
                                Text("Skip", color = c.inkMuted)
                            }
                            TextButton(
                                onClick = onLater,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_later_btn")
                            ) {
                                Text("Later", color = c.ink)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatReleaseNotes(raw: String): String {
    if (raw.isBlank()) return ""
    return raw.lines()
        .map { it.trimEnd() }
        .filter { it.isNotBlank() }
        .joinToString("\n") { line ->
            line.replace("**", "")
                .replace("`", "")
                .replaceFirst(Regex("^-\\s+"), "• ")
        }
}
