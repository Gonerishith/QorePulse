package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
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
    val isBusy = state.stage == UpdateStage.DOWNLOADING ||
        state.stage == UpdateStage.VERIFYING ||
        state.stage == UpdateStage.INSTALLING
    val canDismiss = !isBusy && (!release.mandatory || state.stage == UpdateStage.INSTALLED)

    Dialog(
        onDismissRequest = {
            if (canDismiss) onLater()
        },
        properties = DialogProperties(
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss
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
                // QorePulse branded header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(androidx.compose.ui.graphics.Color.White)
                            .border(1.dp, c.outline.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_app_logo),
                            contentDescription = "QorePulse logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(38.dp)
                                .padding(2.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (state.stage) {
                                UpdateStage.DOWNLOADING -> "Downloading update…"
                                UpdateStage.VERIFYING -> "Verifying package…"
                                UpdateStage.READY_TO_INSTALL -> "Ready to install"
                                UpdateStage.INSTALLING -> "Installing update…"
                                UpdateStage.INSTALLED -> "Update installed"
                                UpdateStage.PERMISSION_REQUIRED -> "Allow app installs"
                                UpdateStage.ERROR -> "Update failed"
                                else -> "QorePulse update"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = c.ink
                        )
                        val dateStr = if (release.publishedAtMillis > 0L) {
                            SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                                .format(Date(release.publishedAtMillis))
                        } else null
                        val meta = listOfNotNull(
                            if (release.mandatory) "Required" else "Optional",
                            release.apkSizeBytes.takeIf { it > 0L }?.let { GithubUpdateHelper.formatBytes(it) },
                            dateStr
                        ).joinToString(" · ")
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (release.mandatory) AccentHeart else c.inkMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Installed version -> Latest version comparison card
                Surface(
                    color = c.ghostTrack.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Installed",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted
                            )
                            Text(
                                text = if (state.installedVersionCode > 0) {
                                    "v${state.installedVersionName.ifBlank { "1.0" }} (${state.installedVersionCode})"
                                } else {
                                    "v${state.installedVersionName.ifBlank { "1.0" }}"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = c.ink
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = AccentEmerald,
                            modifier = Modifier.size(18.dp)
                        )

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Latest",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted
                            )
                            val latestLabel = when {
                                release.versionName != null && release.versionCode != null ->
                                    "v${release.versionName} (${release.versionCode})"
                                else -> release.tagName
                            }
                            Text(
                                text = latestLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = AccentEmerald
                            )
                        }
                    }
                }

                // Release notes card
                val cleanedNotes = formatReleaseNotes(release.body)
                if (cleanedNotes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = c.ghostTrack.copy(alpha = 0.48f),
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

                // Stage-specific status / progress / verification / error cards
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
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = c.inkMuted
                        )
                    }

                    UpdateStage.VERIFYING -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            CircularProgressIndicator(
                                color = AccentEmerald,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Checking SHA-256 checksum & signing certificate…",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkMuted
                            )
                        }
                    }

                    UpdateStage.INSTALLING -> {
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = c.stepsBg.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = AccentSteps,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Confirm installation in Android's system dialog. Your fitness history and settings are preserved.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.ink
                                )
                            }
                        }
                    }

                    UpdateStage.INSTALLED -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = c.emeraldBg.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "QorePulse updated cleanly with all data preserved.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.ink
                                )
                            }
                        }
                    }

                    UpdateStage.PERMISSION_REQUIRED -> {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = c.amberBg.copy(alpha = if (c.isDark) 0.5f else 0.75f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Android requires permission for QorePulse to install verified APK updates. Tap Allow installs below, toggle permission on, and installation will continue.",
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = state.verificationNote
                                        ?: "Verified package ready. Tap Install update to confirm.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.ink
                                )
                            }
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

                    else -> {
                        if (release.sha256 != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "SHA-256 & signing key verified before install",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkMuted
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Action buttons
                when (state.stage) {
                    UpdateStage.DOWNLOADING -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (release.mandatory) Arrangement.Start else Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = onCancelDownload,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("update_cancel_btn")
                            ) {
                                Text("Cancel", color = AccentHeart)
                            }
                            if (!release.mandatory) {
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
                    }

                    UpdateStage.VERIFYING, UpdateStage.INSTALLING -> {
                        if (!release.mandatory) {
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
                                    Text("Hide", color = c.inkMuted)
                                }
                            }
                        }
                    }

                    UpdateStage.INSTALLED -> {
                        Button(
                            onClick = onLater,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.activePill,
                                contentColor = c.onActivePill
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_done_btn")
                        ) {
                            Text("Done")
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
                        if (!release.mandatory) {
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
                                    Text("Remind Me Later", color = c.inkMuted)
                                }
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
                        if (!release.mandatory) {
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
                                    Text("Remind Me Later", color = c.inkMuted)
                                }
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
                        if (!release.mandatory) {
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
                            Text("Update Now")
                        }
                        if (!release.mandatory) {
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
                                    Text("Remind Me Later", color = c.ink)
                                }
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
