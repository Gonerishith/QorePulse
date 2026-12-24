package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Schedule
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.widget.DailySummaryWidgetProvider
import com.example.widget.SleepVitalsWidgetProvider
import com.example.widget.StepsWidgetProvider
import com.example.data.ble.BleConnectionStatus
import com.example.data.ble.BleUiState
import com.example.data.ble.ScannedBleDevice
import com.example.data.db.SyncLogEntity
import com.example.data.health.BackgroundSyncStatus
import com.example.data.health.HealthPermissionState
import com.example.data.model.Formatters
import com.example.data.model.HealthConnectAvailability
import com.example.data.model.ProfileMetrics
import com.example.data.model.UnitSystem
import com.example.data.prefs.AppPreferences
import com.example.ui.components.AuroraActionBanner
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DevicesScreen(
    hcAvailability: HealthConnectAvailability,
    permissionState: HealthPermissionState,
    backgroundSyncStatus: BackgroundSyncStatus,
    grantedCount: Int,
    totalPermCount: Int,
    isSyncing: Boolean,
    distinctSources: List<String>,
    preferences: AppPreferences,
    profileMetrics: ProfileMetrics,
    bleState: BleUiState,
    recentLogs: List<SyncLogEntity>,
    onEditProfile: () -> Unit,
    onRequestHealthPermissions: () -> Unit,
    onOpenHealthConnectSettings: () -> Unit,
    onInstallHealthConnect: () -> Unit,
    onSync: () -> Unit,
    onToggleBackgroundSync: (Boolean) -> Unit,
    onSelectSyncInterval: (Int) -> Unit,
    onSelectSource: (String?) -> Unit,
    onScanBle: () -> Unit,
    onStopBleScan: () -> Unit,
    onRefreshBleKnown: () -> Unit,
    onConnectBle: (ScannedBleDevice) -> Unit,
    onConnectBleByAddress: (String) -> Unit,
    onDisconnectBle: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetUnitSystem: (UnitSystem) -> Unit,
    notificationsGranted: Boolean,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleNotifyGoal: (Boolean) -> Unit,
    onToggleNotifySync: (Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onClearArchive: () -> Unit
) {
    val c = QoreTheme.colors
    var showClearDialog by remember { mutableStateOf(false) }
    var hideUnnamedBle by remember { mutableStateOf(true) }
    var manualMacInput by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
    ) {
        AuroraHeaderWash()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Devices & Settings",
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.ink
                    )
                    Text(
                        text = "Profile, Health Connect, Pebble Qore 2 BLE & settings",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkMuted
                    )
                }
            }

            // ── User Profile Summary Card ─────────────────────────────────────
            item {
                val p = preferences.profile
                val initial = p.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Q"
                val heightDisp = if (preferences.unitSystem == UnitSystem.IMPERIAL) {
                    String.format(Locale.getDefault(), "%.0f in", p.heightCm / 2.54)
                } else {
                    "${p.heightCm.roundToInt()} cm"
                }
                val weightDisp = if (preferences.unitSystem == UnitSystem.IMPERIAL) {
                    String.format(Locale.getDefault(), "%.0f lb", p.weightKg * 2.20462)
                } else {
                    String.format(Locale.getDefault(), "%.1f kg", p.weightKg).removeSuffix(".0 kg")
                        .let { if (it.endsWith("kg")) it else "$it kg" }
                }
                Surface(
                    color = c.card,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(c.activePill)
                        ) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.titleLarge,
                                color = c.onActivePill
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p.name.ifBlank { "Your profile" },
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ink
                            )
                            Text(
                                text = "Age ${p.age} · $heightDisp · $weightDisp",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkMuted
                            )
                            Text(
                                text = "BMI ${String.format(Locale.getDefault(), "%.1f", profileMetrics.bmi)} · Est. BMR ${profileMetrics.estimatedBmrKcal} kcal",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentEmerald
                            )
                        }
                        OutlinedButton(
                            onClick = onEditProfile,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.testTag("devices_edit_profile_btn")
                        ) {
                            Text("Edit", color = c.ink)
                        }
                    }
                }
            }

            // ── Health Connect Card ───────────────────────────────────────────
            item {
                Surface(
                    color = c.card,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(c.emeraldBg)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HealthAndSafety,
                                    contentDescription = null,
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Health Connect",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.ink
                                )
                                val statusLine = when (hcAvailability) {
                                    HealthConnectAvailability.UNAVAILABLE -> "Not installed on this device"
                                    HealthConnectAvailability.UPDATE_REQUIRED -> "Update required from Play Store"
                                    HealthConnectAvailability.AVAILABLE -> "$grantedCount of $totalPermCount read permissions granted"
                                }
                                Text(
                                    text = statusLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkMuted
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        if (hcAvailability != HealthConnectAvailability.AVAILABLE) {
                            Button(
                                onClick = onInstallHealthConnect,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.activePill, contentColor = c.onActivePill),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("devices_install_hc_btn")
                            ) {
                                Text("Install / Update")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onRequestHealthPermissions,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("devices_permissions_btn")
                            ) {
                                Text("Manage Permissions", color = c.ink)
                            }
                        }

                        // Missing permissions breakdown when partial or none granted
                        if (hcAvailability == HealthConnectAvailability.AVAILABLE && permissionState.missingForegroundLabels.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                color = c.amberBg.copy(alpha = if (c.isDark) 0.55f else 0.72f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (grantedCount == 0) {
                                            "Connect Health Connect to sync daily summaries, active workouts, sleep & vitals."
                                        } else {
                                            "Missing read access: ${permissionState.missingForegroundLabels.joinToString(", ")}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.ink
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    TextButton(
                                        onClick = onOpenHealthConnectSettings,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("devices_open_hc_settings_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = c.ink,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Manage in Health Connect",
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                            color = c.ink
                                        )
                                    }
                                }
                            }
                        }

                        // Background Sync Workflow Panel (WorkManager + READ_HEALTH_DATA_IN_BACKGROUND)
                        if (hcAvailability == HealthConnectAvailability.AVAILABLE) {
                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = c.outline.copy(alpha = 0.55f))
                            Spacer(modifier = Modifier.height(12.dp))
                            val bgActive = preferences.backgroundSyncEnabled && permissionState.backgroundReadGranted
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(if (bgActive) c.emeraldBg else c.ghostTrack)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = if (bgActive) AccentEmerald else c.inkMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Background sync",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = c.ink
                                        )
                                        val bgSubtitle = when {
                                            !permissionState.backgroundReadSupported ->
                                                "Not supported on this Health Connect version"
                                            bgActive ->
                                                "Every ${preferences.syncIntervalHours}h · ${backgroundSyncStatus.stateLabel}"
                                            permissionState.backgroundReadGranted ->
                                                "Permission ready · Paused"
                                            else ->
                                                "Requires background read permission"
                                        }
                                        Text(
                                            text = bgSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (bgActive) AccentEmerald else c.inkMuted
                                        )
                                    }
                                }
                                Switch(
                                    checked = bgActive,
                                    enabled = permissionState.backgroundReadSupported && permissionState.hasAnyForeground,
                                    onCheckedChange = onToggleBackgroundSync,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = c.onActivePill,
                                        checkedTrackColor = AccentEmerald
                                    ),
                                    modifier = Modifier.testTag("devices_bg_sync_switch")
                                )
                            }

                            if (permissionState.backgroundReadSupported && permissionState.hasAnyForeground) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    listOf(1, 6, 12, 24).forEach { hrs ->
                                        FilterChip(
                                            selected = preferences.syncIntervalHours == hrs,
                                            onClick = { onSelectSyncInterval(hrs) },
                                            label = { Text("${hrs}h") },
                                            modifier = Modifier.testTag("bg_interval_${hrs}h")
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                val lastBgText = preferences.lastBackgroundSyncMillis?.let {
                                    val f = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                                    "Last background sync: ${f.format(Date(it))}"
                                } ?: "No background run yet"
                                Text(
                                    text = lastBgText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkMuted
                                )
                            }
                        }

                        // Source filter chips
                        if (distinctSources.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Data origin filter",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.inkMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = preferences.selectedSource == null,
                                    onClick = { onSelectSource(null) },
                                    label = { Text("All Sources") }
                                )
                                distinctSources.forEach { pkg ->
                                    FilterChip(
                                        selected = preferences.selectedSource == pkg,
                                        onClick = { onSelectSource(pkg) },
                                        label = { Text(Formatters.formatSourceName(pkg)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Standard BLE GATT Scanner & Diagnostics ───────────────────────
            item {
                Surface(
                    color = c.card,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(c.stepsBg)
                                ) {
                                    Icon(
                                        imageVector = when {
                                            bleState.connectionStatus == BleConnectionStatus.CONNECTED -> Icons.Rounded.BluetoothConnected
                                            bleState.isScanning -> Icons.Rounded.BluetoothSearching
                                            else -> Icons.Rounded.Bluetooth
                                        },
                                        contentDescription = null,
                                        tint = AccentSteps,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "BLE GATT Inspector",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.ink
                                    )
                                    Text(
                                        text = bleState.connectedName ?: bleState.connectionStatus.name.lowercase()
                                            .replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.inkMuted
                                    )
                                }
                            }
                            if (bleState.connectionStatus == BleConnectionStatus.CONNECTED ||
                                bleState.connectionStatus == BleConnectionStatus.CONNECTING
                            ) {
                                OutlinedButton(
                                    onClick = onDisconnectBle,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.testTag("ble_disconnect_btn")
                                ) {
                                    Text("Disconnect", color = c.ink, fontSize = 12.sp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        bleState.statusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkMuted
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        Button(
                            onClick = { if (bleState.isScanning) onStopBleScan() else onScanBle() },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.activePill, contentColor = c.onActivePill),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("ble_scan_btn")
                        ) {
                            if (bleState.isScanning) {
                                CircularProgressIndicator(
                                    color = c.onActivePill,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Stop scanning")
                            } else {
                                Icon(Icons.Rounded.BluetoothSearching, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scan nearby BLE devices")
                            }
                        }

                        // Standard GATT live readouts (Battery / Device Info / HR)
                        if (bleState.connectionStatus == BleConnectionStatus.CONNECTED) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = c.emeraldBg,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                text = bleState.batteryPercent?.let { "$it%" } ?: Formatters.UNAVAILABLE,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = c.ink
                                            )
                                            Text("Battery", style = MaterialTheme.typography.labelSmall, color = c.inkMuted)
                                        }
                                    }
                                }
                                Surface(
                                    color = c.heartBg,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = AccentHeart, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                text = bleState.liveHeartRateBpm?.let { "$it bpm" } ?: Formatters.UNAVAILABLE,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = c.ink
                                            )
                                            Text("Live HR", style = MaterialTheme.typography.labelSmall, color = c.inkMuted)
                                        }
                                    }
                                }
                            }

                            if (!bleState.manufacturerName.isNullOrBlank() ||
                                !bleState.modelNumber.isNullOrBlank() ||
                                !bleState.firmwareRevision.isNullOrBlank()
                            ) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = listOfNotNull(
                                        bleState.manufacturerName?.let { "Mfg: $it" },
                                        bleState.modelNumber?.let { "Model: $it" },
                                        bleState.firmwareRevision?.let { "FW: $it" }
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.inkMuted
                                )
                            }

                            if (bleState.discoveredServices.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Discovered GATT services (${bleState.discoveredServices.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.ink
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                bleState.discoveredServices.forEach { svc ->
                                    Surface(
                                        color = c.ghostTrack.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = "${svc.name} (${svc.uuid})",
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                                color = c.ink
                                            )
                                            Text(
                                                text = "${svc.characteristics.size} characteristic(s): " +
                                                    svc.characteristics.take(3).joinToString(", ") { it.uuid },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.inkMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Connected & Paired devices (finds PBL Qore 2 even while connected to the official app)
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Connected & Paired (${bleState.knownDevices.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.ink
                            )
                            TextButton(
                                onClick = onRefreshBleKnown,
                                modifier = Modifier.testTag("ble_refresh_known_btn")
                            ) {
                                Text(
                                    text = "Refresh",
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                    color = AccentSteps
                                )
                            }
                        }
                        if (bleState.knownDevices.isEmpty()) {
                            Text(
                                text = "Tap Refresh after granting Bluetooth permission to list devices already connected or paired to your phone.",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted
                            )
                        } else {
                            bleState.knownDevices.forEach { device ->
                                Surface(
                                    color = when {
                                        device.isLikelyPebble -> c.emeraldBg
                                        device.isConnectedToSystem -> c.stepsBg
                                        else -> c.ghostTrack.copy(alpha = 0.5f)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .testTag("ble_known_${device.address}")
                                        .clickable { onConnectBle(device) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = device.name + if (device.isLikelyPebble) " ★" else "",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = c.ink
                                            )
                                            Text(
                                                text = device.address,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.inkMuted
                                            )
                                        }
                                        Surface(
                                            color = if (device.isConnectedToSystem) AccentEmerald.copy(alpha = 0.18f) else c.card,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = device.sourceLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (device.isConnectedToSystem) AccentEmerald else c.inkMuted,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Nearby scanned devices list
                        if (bleState.scannedDevices.isNotEmpty()) {
                            val filteredNearby = if (hideUnnamedBle) {
                                bleState.scannedDevices.filter {
                                    it.name != "Unnamed BLE Device" || it.isLikelyPebble
                                }
                            } else {
                                bleState.scannedDevices
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Nearby advertising (${filteredNearby.size}/${bleState.scannedDevices.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.ink
                                )
                                FilterChip(
                                    selected = hideUnnamedBle,
                                    onClick = { hideUnnamedBle = !hideUnnamedBle },
                                    label = { Text("Hide unnamed") },
                                    modifier = Modifier.testTag("ble_hide_unnamed_chip")
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            if (filteredNearby.isEmpty()) {
                                Text(
                                    text = "Only unnamed beacons are advertising right now. Toggle 'Hide unnamed' off to inspect them, or check Connected & Paired above.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkMuted
                                )
                            } else {
                                filteredNearby.take(10).forEach { device ->
                                    Surface(
                                        color = if (device.isLikelyPebble) c.emeraldBg else c.ghostTrack.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onConnectBle(device) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = device.name + if (device.isLikelyPebble) " ★" else "",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = c.ink
                                                )
                                                Text(
                                                    text = device.address,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = c.inkMuted
                                                )
                                            }
                                            Text(
                                                text = "${device.rssi} dBm",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = c.inkMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Direct MAC connect fallback
                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = c.outline.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Connect directly by MAC address",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.ink
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = manualMacInput,
                                onValueChange = { manualMacInput = it.uppercase() },
                                placeholder = { Text("8B:8D:3B:BF:0C:38") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ble_manual_mac_input")
                            )
                            Button(
                                onClick = { onConnectBleByAddress(manualMacInput) },
                                enabled = manualMacInput.trim().length >= 17,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = c.activePill, contentColor = c.onActivePill),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("ble_manual_mac_connect_btn")
                            ) {
                                Text("Connect")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            color = c.ghostTrack.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "While PBL Qore 2 is connected to the official app it stops advertising, so it won't appear in Nearby scans — use Connected & Paired or paste its MAC address. Because Pebble Qore 2 (PFB21) has no public BLE SDK, historical steps, sleep, HRV, SpO₂ & temp sync reliably via Health Connect.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkMuted
                                )
                            }
                        }
                    }
                }
            }

            // ── Opt-in Local Notifications ───────────────────────────────────
            item {
                val notifActive = preferences.notificationsEnabled && notificationsGranted
                Surface(
                    color = c.card,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (notifActive) c.emeraldBg else c.ghostTrack)
                                ) {
                                    Icon(
                                        imageVector = if (notifActive) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                        contentDescription = null,
                                        tint = if (notifActive) AccentEmerald else c.inkMuted,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Notifications",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.ink
                                    )
                                    val statusText = when {
                                        notifActive -> "Active · Local alerts only"
                                        preferences.notificationsEnabled && !notificationsGranted -> "Permission needed — toggle to allow"
                                        else -> "Off · Optional sync & goal alerts"
                                    }
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (notifActive) AccentEmerald else c.inkMuted
                                    )
                                }
                            }
                            Switch(
                                checked = notifActive,
                                onCheckedChange = onToggleNotifications,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = c.onActivePill,
                                    checkedTrackColor = AccentEmerald
                                ),
                                modifier = Modifier.testTag("devices_notifications_switch")
                            )
                        }

                        if (notifActive) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = c.outline.copy(alpha = 0.55f))
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Background sync summary", style = MaterialTheme.typography.titleSmall, color = c.ink)
                                    Text(
                                        text = "Quiet note when new records archive in background",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.inkMuted
                                    )
                                }
                                Switch(
                                    checked = preferences.notifyBackgroundSync,
                                    onCheckedChange = onToggleNotifySync,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = c.onActivePill,
                                        checkedTrackColor = AccentSteps
                                    ),
                                    modifier = Modifier.testTag("devices_notify_sync_switch")
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Daily step goal reached", style = MaterialTheme.typography.titleSmall, color = c.ink)
                                    Text(
                                        text = "Once per day when synced steps hit your target",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.inkMuted
                                    )
                                }
                                Switch(
                                    checked = preferences.notifyGoalReached,
                                    onCheckedChange = onToggleNotifyGoal,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = c.onActivePill,
                                        checkedTrackColor = AccentEmerald
                                    ),
                                    modifier = Modifier.testTag("devices_notify_goal_switch")
                                )
                            }
                        }
                    }
                }
            }

            // ── Home Screen Widgets ───────────────────────────────────────────
            item {
                val context = LocalContext.current
                val widgetManager = remember(context) { AppWidgetManager.getInstance(context) }
                val canPin = remember(widgetManager) {
                    widgetManager?.isRequestPinAppWidgetSupported == true
                }
                var pinFeedback by remember { mutableStateOf<String?>(null) }

                Surface(
                    color = c.card,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(AccentSteps.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Widgets,
                                    contentDescription = null,
                                    tint = AccentSteps,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Home Screen Widgets",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.ink
                                )
                                Text(
                                    text = if (canPin) "Tap Add to pin a widget to your launcher"
                                    else "Long-press your home screen and choose Widgets → QorePulse",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkMuted
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        val widgetEntries = listOf(
                            Triple("Steps & Goal (2×2)", "Steps, goal progress bar, kcal & distance", StepsWidgetProvider::class.java),
                            Triple("Daily Summary (4×2)", "Steps, Sleep, Rest HR, and HRV · SpO₂ grid", DailySummaryWidgetProvider::class.java),
                            Triple("Sleep & Vitals (4×1)", "Compact latest sleep + heart metrics bar", SleepVitalsWidgetProvider::class.java)
                        )
                        widgetEntries.forEachIndexed { idx, (title, desc, providerCls) ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    color = c.outline.copy(alpha = 0.45f),
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall, color = c.ink)
                                    Text(desc, style = MaterialTheme.typography.bodySmall, color = c.inkMuted)
                                }
                                if (canPin) {
                                    OutlinedButton(
                                        onClick = {
                                            val ok = runCatching {
                                                widgetManager?.requestPinAppWidget(
                                                    ComponentName(context, providerCls),
                                                    null,
                                                    null
                                                ) == true
                                            }.getOrDefault(false)
                                            pinFeedback = if (ok) {
                                                "Launcher prompt opened for $title."
                                            } else {
                                                "Long-press your home screen to add $title."
                                            }
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("pin_widget_${idx}")
                                    ) {
                                        Text("Add", color = c.ink)
                                    }
                                }
                            }
                        }

                        if (!pinFeedback.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = pinFeedback!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentEmerald
                            )
                        }
                    }
                }
            }

            // ── Settings (Appearance, Units & Manual Sync) ────────────────────
            item {
                Surface(
                    color = c.card,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_section_card")
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink
                        )
                        Text(
                            text = "Theme, units & manual Health Connect sync",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkMuted
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("Theme", style = MaterialTheme.typography.labelMedium, color = c.inkMuted)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEach { mode ->
                                val active = preferences.themeMode == mode
                                Surface(
                                    color = if (active) c.activePill else c.ghostTrack,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .testTag("theme_${mode.name.lowercase()}")
                                        .clickable { onSetThemeMode(mode) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) c.onActivePill else c.ink
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Units", style = MaterialTheme.typography.labelMedium, color = c.inkMuted)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            UnitSystem.entries.forEach { unit ->
                                val active = preferences.unitSystem == unit
                                Surface(
                                    color = if (active) c.activePill else c.ghostTrack,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .testTag("unit_${unit.name.lowercase()}")
                                        .clickable { onSetUnitSystem(unit) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (unit == UnitSystem.METRIC) "Metric (km, °C)" else "Imperial (mi, °F)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) c.onActivePill else c.ink
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = c.outline.copy(alpha = 0.55f))
                        Spacer(modifier = Modifier.height(14.dp))

                        Text("Health Connect Sync", style = MaterialTheme.typography.titleSmall, color = c.ink)
                        val syncMetaText = preferences.lastSyncMillis?.let { ts ->
                            val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                            "Last synced ${fmt.format(Date(ts))} · Pull down anywhere to refresh"
                        } ?: "Pull down from the top on any screen or tap below to sync"
                        Text(
                            text = syncMetaText,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onSync,
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.activePill,
                                contentColor = c.onActivePill
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_sync_btn")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    color = c.onActivePill,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Syncing Health Connect…")
                            } else {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sync Health Connect")
                            }
                        }
                    }
                }
            }

            // ── Backup Export (CSV & JSON via SAF) ────────────────────────────
            item {
                AuroraActionBanner(
                    icon = Icons.Rounded.Download,
                    message = "Export your entire local Room health archive as portable CSV.",
                    actionLabel = "CSV",
                    onAction = onExportCsv,
                    actionTestTag = "export_csv_btn"
                )
            }
            item {
                Surface(
                    color = c.card,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onExportJson,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_json_btn")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp), tint = c.ink)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export JSON", color = c.ink)
                        }
                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, AccentHeart.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("clear_archive_btn")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp), tint = AccentHeart)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear archive", color = AccentHeart)
                        }
                    }
                }
            }

            // ── Recent Sync Log ───────────────────────────────────────────────
            if (recentLogs.isNotEmpty()) {
                item {
                    val fmt = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                text = "Sync history",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ink
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            recentLogs.take(6).forEachIndexed { idx, log ->
                                if (idx > 0) HorizontalDivider(color = c.outline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = log.status,
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                                            color = if (log.status == "SUCCESS") AccentEmerald else c.inkMuted
                                        )
                                        Text(
                                            text = fmt.format(Date(log.finishedAtMillis)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.inkMuted
                                        )
                                    }
                                    Text(
                                        text = log.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.inkMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear local archive?") },
            text = {
                Text("This removes all locally archived activity, sleep, vital samples, and sync logs from QorePulse. Records inside Health Connect remain untouched.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearArchive()
                    }
                ) {
                    Text("Clear", color = AccentHeart)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
