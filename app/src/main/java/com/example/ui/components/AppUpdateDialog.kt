package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.data.update.GithubReleaseInfo
import com.example.data.update.GithubUpdateHelper
import com.example.data.update.UpdateStage
import com.example.data.update.UpdateUiState
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class SecurityCheckStatus {
    PENDING,
    CHECKING,
    PASSED,
    FAILED
}

private data class SecurityCheckItem(
    val title: String,
    val detail: String,
    val status: SecurityCheckStatus
)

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

    // Subtle entrance animation (does not affect download coroutines or lifecycle)
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
        )
    }

    val stageAccent = when (state.stage) {
        UpdateStage.DOWNLOADING, UpdateStage.INSTALLING -> AccentSteps
        UpdateStage.PERMISSION_REQUIRED -> AccentAmber
        UpdateStage.ERROR -> AccentHeart
        else -> AccentEmerald
    }

    val stageBadgeLabel = when (state.stage) {
        UpdateStage.DOWNLOADING -> "DOWNLOADING"
        UpdateStage.VERIFYING -> "SECURITY CHECK"
        UpdateStage.READY_TO_INSTALL -> "VERIFIED & READY"
        UpdateStage.INSTALLING -> "SYSTEM INSTALLER"
        UpdateStage.INSTALLED -> "COMPLETE"
        UpdateStage.PERMISSION_REQUIRED -> "PERMISSION NEEDED"
        UpdateStage.ERROR -> "ATTENTION"
        else -> if (release.mandatory) "REQUIRED UPDATE" else "UPDATE AVAILABLE"
    }

    val stageHeading = when (state.stage) {
        UpdateStage.DOWNLOADING -> "Downloading QorePulse Update"
        UpdateStage.VERIFYING -> "Verifying Update Package"
        UpdateStage.READY_TO_INSTALL -> "Ready to Install"
        UpdateStage.INSTALLING -> "Confirm Installation"
        UpdateStage.INSTALLED -> "Update Complete"
        UpdateStage.PERMISSION_REQUIRED -> "Allow App Installs"
        UpdateStage.ERROR -> "Update Could Not Complete"
        else -> "Update Available"
    }

    val dateStr = remember(release.publishedAtMillis) {
        if (release.publishedAtMillis > 0L) {
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
                .format(Date(release.publishedAtMillis))
        } else null
    }
    val metaSubtitle = listOfNotNull(
        release.apkSizeBytes.takeIf { it > 0L }?.let { GithubUpdateHelper.formatBytes(it) },
        dateStr,
        if (release.mandatory) "Required" else "Signed release"
    ).joinToString(" · ")

    Dialog(
        onDismissRequest = {
            if (canDismiss) onLater()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss
        )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .graphicsLayer {
                    val p = enterProgress.value
                    alpha = p
                    val scale = 0.94f + 0.06f * p
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            FrostedGlassSurface(
                shape = RoundedCornerShape(30.dp),
                borderWidth = 1.dp,
                elevation = if (c.isDark) 20.dp else 14.dp,
                elevated = true,
                accentTint = stageAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 400.dp)
                    .testTag("update_dialog")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        stageAccent.copy(alpha = if (c.isDark) 0.16f else 0.11f),
                                        Color.Transparent
                                    ),
                                    startY = 0f,
                                    endY = size.height * 0.42f
                                )
                            )
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp)
                    ) {
                        // Branded Header
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .border(
                                        width = 1.dp,
                                        color = stageAccent.copy(alpha = 0.30f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.img_app_logo),
                                    contentDescription = "QorePulse logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .padding(2.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Surface(
                                    color = stageAccent.copy(alpha = if (c.isDark) 0.22f else 0.13f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(0.5.dp, stageAccent.copy(alpha = 0.40f))
                                ) {
                                    Text(
                                        text = stageBadgeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.7.sp
                                        ),
                                        color = stageAccent,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = stageHeading,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = c.ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (metaSubtitle.isNotBlank()) {
                                    Text(
                                        text = metaSubtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (release.mandatory && state.stage == UpdateStage.AVAILABLE) {
                                            AccentHeart
                                        } else {
                                            c.inkMuted
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Version comparison card
                        VersionComparisonCard(
                            state = state,
                            release = release,
                            accent = if (state.stage == UpdateStage.ERROR) c.inkMuted else AccentEmerald
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Stage-specific animated body content
                        AnimatedContent(
                            targetState = state.stage,
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 10 })
                                    .togetherWith(fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 12 })
                            },
                            label = "update_stage_content"
                        ) { stage ->
                            when (stage) {
                                UpdateStage.DOWNLOADING -> DownloadProgressSection(
                                    progress = state.downloadProgress,
                                    downloadedBytes = state.downloadedBytes,
                                    totalBytes = state.totalBytes
                                )

                                UpdateStage.VERIFYING -> VerificationSection(
                                    checks = buildSecurityChecks(state, release),
                                    headline = "Validating package integrity…",
                                    isChecking = true
                                )

                                UpdateStage.READY_TO_INSTALL -> Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    VerificationSection(
                                        checks = buildSecurityChecks(state, release),
                                        headline = "All security checks passed",
                                        isChecking = false
                                    )
                                    InstallerApprovalNote(
                                        text = "Android will open its official confirmation screen to approve this update. Your health records and settings stay intact."
                                    )
                                }

                                UpdateStage.PERMISSION_REQUIRED -> Column(
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    VerificationSection(
                                        checks = buildSecurityChecks(state, release),
                                        headline = "Package verified & ready",
                                        isChecking = false
                                    )
                                    Surface(
                                        color = c.amberBg.copy(alpha = if (c.isDark) 0.55f else 0.78f),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(0.8.dp, AccentAmber.copy(alpha = 0.42f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(13.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Security,
                                                contentDescription = null,
                                                tint = AccentAmber,
                                                modifier = Modifier
                                                    .padding(top = 1.dp)
                                                    .size(18.dp)
                                            )
                                            Text(
                                                text = "Allow QorePulse to request app installs in Android Settings once. Installation will resume automatically with system approval.",
                                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                                color = c.ink
                                            )
                                        }
                                    }
                                }

                                UpdateStage.INSTALLING -> Surface(
                                    color = c.stepsBg.copy(alpha = if (c.isDark) 0.55f else 0.78f),
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(0.8.dp, AccentSteps.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(15.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                color = AccentSteps,
                                                strokeWidth = 2.4.dp,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "Waiting for Android approval",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = c.ink
                                                )
                                                Text(
                                                    text = "QorePulse uses Android's official PackageInstaller.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = c.inkMuted
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Approve the update in Android's system dialog to finish installing. Silent installation is never performed, and all existing data is preserved.",
                                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                            color = c.inkMuted
                                        )
                                    }
                                }

                                UpdateStage.INSTALLED -> UpdateCompleteSection(release = release)

                                UpdateStage.ERROR -> UpdateErrorSection(
                                    state = state,
                                    release = release
                                )

                                else -> UpdateAvailableSection(release = release)
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Pinned action controls
                        UpdateActionButtons(
                            stage = state.stage,
                            isMandatory = release.mandatory,
                            onDownloadAndInstall = onDownloadAndInstall,
                            onInstallDownloaded = onInstallDownloaded,
                            onAllowInstallPermission = onAllowInstallPermission,
                            onRetry = onRetry,
                            onCancelDownload = onCancelDownload,
                            onLater = onLater,
                            onSkipRelease = onSkipRelease
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VersionComparisonCard(
    state: UpdateUiState,
    release: GithubReleaseInfo,
    accent: Color
) {
    val c = QoreTheme.colors
    val currentVersionText = "v${state.installedVersionName.ifBlank { "1.0" }}"
    val currentBuildText = if (state.installedVersionCode > 0) {
        "Build ${state.installedVersionCode}"
    } else {
        "Installed"
    }
    val latestVersionText = release.versionName?.let { "v$it" } ?: release.tagName
    val latestBuildText = when {
        release.versionCode != null -> "Build ${release.versionCode}"
        release.buildNumber != null -> "Build ${release.buildNumber}"
        else -> "Release"
    }

    Surface(
        color = c.cardSubtle.copy(alpha = if (c.isDark) 0.72f else 0.90f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.8.dp, c.outline.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CURRENT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        letterSpacing = 0.6.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = c.inkMuted
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = currentVersionText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentBuildText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = c.inkMuted
                )
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (c.isDark) 0.20f else 0.12f))
                    .border(0.8.dp, accent.copy(alpha = 0.32f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Updating to",
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "NEW",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        letterSpacing = 0.6.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = accent
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = latestVersionText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = latestBuildText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = c.inkMuted
                )
            }
        }
    }
}

@Composable
private fun UpdateAvailableSection(release: GithubReleaseInfo) {
    val c = QoreTheme.colors
    val notes = remember(release.body) { parseReleaseSummaryLines(release.body) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (notes.isNotEmpty()) {
            Surface(
                color = c.cardSubtle.copy(alpha = if (c.isDark) 0.56f else 0.80f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(0.6.dp, c.outline.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 176.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    Text(
                        text = "What's new",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink
                    )
                    notes.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(AccentEmerald)
                            )
                            Text(
                                text = item,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = c.inkMuted
                            )
                        }
                    }
                }
            }
        }

        Surface(
            color = c.emeraldBg.copy(alpha = if (c.isDark) 0.36f else 0.58f),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.6.dp, AccentEmerald.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = AccentEmerald,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "SHA-256, package ID, version & signing key verified before install",
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp),
                    color = c.inkMuted
                )
            }
        }
    }
}

@Composable
private fun DownloadProgressSection(
    progress: Float,
    downloadedBytes: Long,
    totalBytes: Long
) {
    val c = QoreTheme.colors
    val hasKnownTotal = totalBytes > 0L
    val clampedProgress = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "ota_download_progress"
    )
    val percentInt = (clampedProgress * 100f).roundToInt().coerceIn(0, 100)

    Surface(
        color = c.cardSubtle.copy(alpha = if (c.isDark) 0.65f else 0.85f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.8.dp, AccentSteps.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            // Animated circular progress indicator showing strictly actual download progress
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(86.dp)
            ) {
                if (hasKnownTotal) {
                    val trackColor = c.outline.copy(alpha = 0.45f)
                    Canvas(modifier = Modifier.size(86.dp)) {
                        val strokePx = 7.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(AccentSteps, AccentEmerald, AccentSteps)
                            ),
                            startAngle = -90f,
                            sweepAngle = animatedProgress * 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "$percentInt%",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = c.ink
                    )
                } else {
                    CircularProgressIndicator(
                        color = AccentSteps,
                        trackColor = c.outline.copy(alpha = 0.45f),
                        strokeWidth = 6.dp,
                        modifier = Modifier.size(74.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = AccentSteps,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = if (hasKnownTotal) {
                        "${GithubUpdateHelper.formatBytes(downloadedBytes)} of ${GithubUpdateHelper.formatBytes(totalBytes)}"
                    } else if (downloadedBytes > 0L) {
                        "${GithubUpdateHelper.formatBytes(downloadedBytes)} downloaded"
                    } else {
                        "Connecting securely over HTTPS…"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = c.ink
                )
                Text(
                    text = "Downloaded APK will be verified before installation",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted,
                    textAlign = TextAlign.Center
                )
            }

            if (hasKnownTotal) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    color = AccentSteps,
                    trackColor = c.outline.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            } else {
                LinearProgressIndicator(
                    color = AccentSteps,
                    trackColor = c.outline.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}

@Composable
private fun VerificationSection(
    checks: List<SecurityCheckItem>,
    headline: String,
    isChecking: Boolean
) {
    val c = QoreTheme.colors
    val hasFailure = checks.any { it.status == SecurityCheckStatus.FAILED }
    val borderColor = when {
        hasFailure -> AccentHeart.copy(alpha = 0.40f)
        isChecking -> AccentSteps.copy(alpha = 0.30f)
        else -> AccentEmerald.copy(alpha = 0.35f)
    }

    Surface(
        color = c.cardSubtle.copy(alpha = if (c.isDark) 0.64f else 0.88f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.8.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        color = AccentEmerald,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (hasFailure) Icons.Rounded.ErrorOutline else Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = if (hasFailure) AccentHeart else AccentEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (hasFailure) AccentHeart else c.ink
                )
            }

            checks.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(20.dp)
                    ) {
                        when (item.status) {
                            SecurityCheckStatus.CHECKING -> CircularProgressIndicator(
                                color = AccentSteps,
                                strokeWidth = 1.8.dp,
                                modifier = Modifier.size(14.dp)
                            )
                            SecurityCheckStatus.PASSED -> Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Passed",
                                tint = AccentEmerald,
                                modifier = Modifier.size(17.dp)
                            )
                            SecurityCheckStatus.FAILED -> Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Failed",
                                tint = AccentHeart,
                                modifier = Modifier.size(17.dp)
                            )
                            SecurityCheckStatus.PENDING -> Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(c.outline)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (item.status == SecurityCheckStatus.FAILED) AccentHeart else c.ink
                        )
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstallerApprovalNote(text: String) {
    val c = QoreTheme.colors
    Surface(
        color = c.stepsBg.copy(alpha = if (c.isDark) 0.40f else 0.65f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.6.dp, AccentSteps.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(11.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = AccentSteps,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(15.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 16.sp),
                color = c.inkMuted
            )
        }
    }
}

@Composable
private fun UpdateCompleteSection(release: GithubReleaseInfo) {
    val c = QoreTheme.colors
    val badgeScale = remember { Animatable(0.65f) }
    LaunchedEffect(Unit) {
        badgeScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    Surface(
        color = c.emeraldBg.copy(alpha = if (c.isDark) 0.48f else 0.72f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.8.dp, AccentEmerald.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(52.dp)
                    .graphicsLayer {
                        scaleX = badgeScale.value
                        scaleY = badgeScale.value
                    }
                    .clip(CircleShape)
                    .background(AccentEmerald.copy(alpha = if (c.isDark) 0.28f else 0.18f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Update complete",
                    tint = AccentEmerald,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "Updated to ${release.versionName?.let { "v$it" } ?: release.tagName}",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = c.ink
            )
            Text(
                text = "All health records, AI Coach history, and preferences were preserved.",
                style = MaterialTheme.typography.bodySmall,
                color = c.inkMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun UpdateErrorSection(
    state: UpdateUiState,
    release: GithubReleaseInfo
) {
    val c = QoreTheme.colors
    val err = state.errorMessage ?: "Could not complete the update."
    val isVerificationFailure = isSecurityVerificationError(err)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = c.heartBg.copy(alpha = if (c.isDark) 0.56f else 0.80f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(0.8.dp, AccentHeart.copy(alpha = 0.40f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(13.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = AccentHeart,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = if (isVerificationFailure) {
                            "Installation blocked for safety"
                        } else {
                            "Update could not finish"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AccentHeart
                    )
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = c.ink
                    )
                }
            }
        }

        if (isVerificationFailure) {
            VerificationSection(
                checks = buildSecurityChecks(state, release),
                headline = "Security check status",
                isChecking = false
            )
        }
    }
}

@Composable
private fun UpdateActionButtons(
    stage: UpdateStage,
    isMandatory: Boolean,
    onDownloadAndInstall: () -> Unit,
    onInstallDownloaded: () -> Unit,
    onAllowInstallPermission: () -> Unit,
    onRetry: () -> Unit,
    onCancelDownload: () -> Unit,
    onLater: () -> Unit,
    onSkipRelease: () -> Unit
) {
    val c = QoreTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        when (stage) {
            UpdateStage.DOWNLOADING -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isMandatory) Arrangement.Start else Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("update_cancel_btn")
                    ) {
                        Text("Cancel Download", color = AccentHeart, fontWeight = FontWeight.SemiBold)
                    }
                    if (!isMandatory) {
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
                if (!isMandatory) {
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
                        containerColor = AccentEmerald,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("update_done_btn")
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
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
                        .height(50.dp)
                        .testTag("update_allow_install_btn")
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Allow Installs", fontWeight = FontWeight.SemiBold)
                }
                if (!isMandatory) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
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
                        containerColor = AccentEmerald,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("update_install_btn")
                ) {
                    Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Install Update", fontWeight = FontWeight.SemiBold)
                }
                if (!isMandatory) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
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
                        .height(50.dp)
                        .testTag("update_retry_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Retry", fontWeight = FontWeight.SemiBold)
                }
                if (!isMandatory) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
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
                        containerColor = AccentEmerald,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("update_download_btn")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Update Now", fontWeight = FontWeight.SemiBold)
                }
                if (!isMandatory) {
                    Spacer(modifier = Modifier.height(4.dp))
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
                            Text("Skip version", color = c.inkMuted, style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(
                            onClick = onLater,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("update_later_btn")
                        ) {
                            Text("Remind Me Later", color = c.ink, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

private fun isSecurityVerificationError(message: String): Boolean {
    val lower = message.lowercase(Locale.US)
    return lower.contains("checksum") ||
        lower.contains("sha-256") ||
        lower.contains("security check") ||
        lower.contains("incompatible update package") ||
        lower.contains("not a valid android apk") ||
        lower.contains("version code") ||
        lower.contains("signing certificate")
}

private fun buildSecurityChecks(
    state: UpdateUiState,
    release: GithubReleaseInfo
): List<SecurityCheckItem> {
    val err = state.errorMessage.orEmpty().lowercase(Locale.US)
    val passedAll = state.stage == UpdateStage.READY_TO_INSTALL ||
        state.stage == UpdateStage.PERMISSION_REQUIRED ||
        state.stage == UpdateStage.INSTALLING ||
        state.stage == UpdateStage.INSTALLED
    val checking = state.stage == UpdateStage.VERIFYING

    val shaFailed = state.stage == UpdateStage.ERROR && (err.contains("checksum") || err.contains("sha-256"))
    val pkgFailed = state.stage == UpdateStage.ERROR && (err.contains("incompatible update package") || err.contains("not a valid android apk"))
    val verFailed = state.stage == UpdateStage.ERROR && err.contains("version code")
    val certFailed = state.stage == UpdateStage.ERROR && err.contains("signing certificate")

    fun resolve(failed: Boolean, priorFailed: Boolean): SecurityCheckStatus = when {
        passedAll -> SecurityCheckStatus.PASSED
        checking -> SecurityCheckStatus.CHECKING
        failed -> SecurityCheckStatus.FAILED
        state.stage == UpdateStage.ERROR && priorFailed -> SecurityCheckStatus.PENDING
        state.stage == UpdateStage.ERROR -> SecurityCheckStatus.PASSED
        else -> SecurityCheckStatus.PENDING
    }

    val shaDetail = when {
        shaFailed -> "Checksum mismatch — invalid APK rejected"
        passedAll && release.sha256 != null -> "Verified (${release.sha256.take(12)}…)"
        passedAll -> "Calculated and recorded locally"
        release.sha256 != null -> "Expected ${release.sha256.take(12)}…"
        else -> "Validating archive integrity"
    }

    val pkgDetail = if (pkgFailed) {
        "Package ID did not match ${BuildConfig.APPLICATION_ID}"
    } else {
        BuildConfig.APPLICATION_ID
    }

    val verDetail = when {
        verFailed -> "Rejected non-newer version code"
        release.versionCode != null -> "Upgrade from ${state.installedVersionCode} to ${release.versionCode}"
        else -> "Monotonic version check enforced"
    }

    val certDetail = when {
        certFailed -> "Signing key did not match installed app"
        passedAll -> "Matches permanent release certificate"
        else -> "Verified against installed app key"
    }

    return listOf(
        SecurityCheckItem(
            title = "SHA-256 checksum",
            detail = shaDetail,
            status = resolve(shaFailed, priorFailed = false)
        ),
        SecurityCheckItem(
            title = "Package ID",
            detail = pkgDetail,
            status = resolve(pkgFailed, priorFailed = shaFailed)
        ),
        SecurityCheckItem(
            title = "Version upgrade",
            detail = verDetail,
            status = resolve(verFailed, priorFailed = shaFailed || pkgFailed)
        ),
        SecurityCheckItem(
            title = "Signing certificate",
            detail = certDetail,
            status = resolve(certFailed, priorFailed = shaFailed || pkgFailed || verFailed)
        )
    )
}

private fun parseReleaseSummaryLines(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return raw.lines()
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .map { line ->
            line.replace("**", "")
                .replace("`", "")
                .replaceFirst(Regex("^[-*•]\\s+"), "")
                .trim()
        }
        .filter { it.isNotBlank() }
        .ifEmpty {
            raw.lines()
                .map { it.trim().replace(Regex("^#+\\s*"), "").replace("**", "") }
                .filter { it.isNotBlank() }
        }
}
