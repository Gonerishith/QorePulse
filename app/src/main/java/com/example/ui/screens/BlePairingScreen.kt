package com.example.ui.screens

import android.bluetooth.BluetoothDevice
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ble.BleConnectionStatus
import com.example.data.ble.BleTelemetryParser
import com.example.data.ble.BleUiState
import com.example.data.ble.ScannedBleDevice
import com.example.data.model.UnitSystem
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.BleLiveTelemetryDashboard
import com.example.ui.components.BleRadarScannerCard
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.RssiSignalBars
import com.example.ui.components.rememberQoreHaptics
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme

private enum class BleScanFilter(val label: String) {
    PEBBLE_FOCUS("Pebble Qore 2"),
    NAMED_ONLY("Named BLE"),
    ALL("All Nearby")
}

@Composable
fun BlePairingScreen(
    bleState: BleUiState,
    hasBlePermissions: Boolean,
    unitSystem: UnitSystem,
    onBack: () -> Unit,
    onRequestEnableBluetooth: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRequestPermissions: () -> Unit,
    onToggleScan: () -> Unit,
    onRefreshKnown: () -> Unit,
    onPairAndConnect: (ScannedBleDevice) -> Unit,
    onConnect: (ScannedBleDevice) -> Unit,
    onConnectByAddress: (String) -> Unit,
    onDisconnect: () -> Unit,
    onTogglePauseStream: () -> Unit,
    onToggleRecordStream: () -> Unit,
    onRefreshGatt: () -> Unit
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()

    var scanFilter by remember { mutableStateOf(BleScanFilter.NAMED_ONLY) }
    var manualMacInput by remember { mutableStateOf("") }

    val filteredNearby = remember(bleState.scannedDevices, scanFilter) {
        when (scanFilter) {
            BleScanFilter.PEBBLE_FOCUS -> bleState.scannedDevices.filter { it.isLikelyPebble }
            BleScanFilter.NAMED_ONLY -> bleState.scannedDevices.filter {
                it.name != "Unnamed BLE Device" || it.isLikelyPebble || it.bondState == BluetoothDevice.BOND_BONDED
            }
            BleScanFilter.ALL -> bleState.scannedDevices
        }
    }
    val pebbleMatchesCount = remember(bleState.scannedDevices) {
        bleState.scannedDevices.count { it.isLikelyPebble }
    }
    val showTelemetryDashboard = bleState.connectionStatus == BleConnectionStatus.CONNECTED ||
        bleState.connectionStatus == BleConnectionStatus.CONNECTING ||
        bleState.connectionStatus == BleConnectionStatus.DISCOVERING

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas),
        contentAlignment = Alignment.TopCenter
    ) {
        AuroraHeaderWash()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── Header Bar ────────────────────────────────────────────────────
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        FrostedGlassSurface(
                            shape = CircleShape,
                            borderWidth = 1.dp,
                            elevation = 5.dp
                        ) {
                            IconButton(
                                onClick = {
                                    haptics.tick()
                                    onBack()
                                },
                                modifier = Modifier.testTag("ble_pairing_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = c.ink
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Pebble Qore 2 · BLE",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sub = when {
                                !bleState.isSupported -> "Bluetooth LE hardware unavailable"
                                !bleState.isBluetoothEnabled -> "Bluetooth is off"
                                !hasBlePermissions -> "Bluetooth permission required"
                                bleState.connectionStatus == BleConnectionStatus.CONNECTED ->
                                    "Live telemetry · ${bleState.connectedName ?: "Connected"}"
                                bleState.isScanning -> "Scanning nearby Bluetooth LE devices…"
                                else -> "Pair & stream real-time wearable telemetry"
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (bleState.connectionStatus == BleConnectionStatus.CONNECTED) AccentEmerald else c.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    FrostedGlassSurface(
                        shape = CircleShape,
                        borderWidth = 1.dp,
                        elevation = 5.dp
                    ) {
                        IconButton(
                            onClick = {
                                haptics.tick()
                                onOpenBluetoothSettings()
                            },
                            modifier = Modifier.testTag("ble_system_settings_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SettingsBluetooth,
                                contentDescription = "Open Bluetooth settings",
                                tint = c.ink
                            )
                        }
                    }
                }
            }

            // ── Hardware / Adapter / Permission Banner ────────────────────────
            if (!bleState.isSupported || !bleState.isBluetoothEnabled || !hasBlePermissions) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        borderWidth = 1.dp,
                        elevation = 7.dp,
                        accentTint = AccentAmber,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(c.amberBg)
                                ) {
                                    Icon(
                                        imageVector = if (!bleState.isBluetoothEnabled) Icons.Rounded.BluetoothDisabled else Icons.Rounded.Bluetooth,
                                        contentDescription = null,
                                        tint = AccentAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            !bleState.isSupported -> "Bluetooth LE not supported"
                                            !bleState.isBluetoothEnabled -> "Turn on Bluetooth"
                                            else -> "Bluetooth permission needed"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.ink
                                    )
                                    Text(
                                        text = when {
                                            !bleState.isSupported -> "This device lacks Bluetooth Low Energy hardware."
                                            !bleState.isBluetoothEnabled -> "Enable Bluetooth to scan, pair, and stream telemetry from your Pebble Qore 2."
                                            else -> "Allow Nearby Devices / Bluetooth access to discover and bond with your Pebble Qore 2 (never used for physical location)."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.inkMuted
                                    )
                                }
                            }
                            if (bleState.isSupported) {
                                Button(
                                    onClick = {
                                        haptics.confirm()
                                        if (!bleState.isBluetoothEnabled) onRequestEnableBluetooth() else onRequestPermissions()
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.activePill,
                                        contentColor = c.onActivePill
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag(
                                            if (!bleState.isBluetoothEnabled) "ble_pairing_enable_bt_btn"
                                            else "ble_pairing_grant_perm_btn"
                                        )
                                ) {
                                    Text(if (!bleState.isBluetoothEnabled) "Enable Bluetooth" else "Grant Bluetooth Permission")
                                }
                            }
                        }
                    }
                }
            }

            // ── Live Telemetry Streaming Dashboard ────────────────────────────
            if (showTelemetryDashboard) {
                item {
                    BleLiveTelemetryDashboard(
                        bleState = bleState,
                        unitSystem = unitSystem,
                        onTogglePause = onTogglePauseStream,
                        onToggleRecord = onToggleRecordStream,
                        onRefreshGatt = onRefreshGatt,
                        onDisconnect = onDisconnect
                    )
                }
            }

            // ── Animated Radar Scanner Card ───────────────────────────────────
            item {
                BleRadarScannerCard(
                    isScanning = bleState.isScanning,
                    isBluetoothEnabled = bleState.isBluetoothEnabled,
                    hasPermission = hasBlePermissions,
                    discoveredCount = bleState.scannedDevices.size,
                    pebbleMatchesCount = pebbleMatchesCount,
                    statusMessage = bleState.statusMessage,
                    onToggleScan = onToggleScan,
                    onRefreshKnown = onRefreshKnown
                )
            }

            // ── Paired & System-Connected Devices ─────────────────────────────
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Paired & Connected (${bleState.knownDevices.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink
                    )
                    if (bleState.knownDevices.any { it.isLikelyPebble }) {
                        Surface(color = c.emeraldBg, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                text = "Pebble Ready",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AccentEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (bleState.knownDevices.isEmpty()) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        borderWidth = 1.dp,
                        elevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No bonded or active system-connected devices yet. Scan nearby below or pair your Pebble Qore 2.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkMuted,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(
                    items = bleState.knownDevices,
                    key = { "known_${it.address}" }
                ) { device ->
                    BleDiscoveredDeviceCard(
                        device = device,
                        isCurrentlyConnected = bleState.connectedAddress == device.address &&
                            bleState.connectionStatus == BleConnectionStatus.CONNECTED,
                        isCurrentlyConnecting = bleState.connectedAddress == device.address &&
                            (bleState.connectionStatus == BleConnectionStatus.CONNECTING ||
                                bleState.connectionStatus == BleConnectionStatus.DISCOVERING),
                        isPairing = bleState.pairingAddress == device.address,
                        onPairAndConnect = { onPairAndConnect(device) },
                        onConnect = { onConnect(device) }
                    )
                }
            }

            // ── Nearby Advertising Devices + Filter Chips ─────────────────────
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Nearby advertising (${filteredNearby.size}/${bleState.scannedDevices.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BleScanFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = scanFilter == filter,
                                onClick = {
                                    haptics.tick()
                                    scanFilter = filter
                                },
                                label = { Text(filter.label) },
                                modifier = Modifier.testTag("ble_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredNearby.isEmpty()) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        borderWidth = 1.dp,
                        elevation = 4.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = when {
                                bleState.isScanning -> "Listening for Pebble Qore 2 advertisements…"
                                bleState.scannedDevices.isEmpty() ->
                                    "No advertising devices captured yet. Tap Scan Nearby while Pebble Qore 2 is awake and disconnected from other phones."
                                scanFilter == BleScanFilter.PEBBLE_FOCUS ->
                                    "No device explicitly matched Pebble Qore 2 yet. Switch to Named BLE or All Nearby to inspect advertising peripherals."
                                else -> "Only unnamed beacons are advertising right now. Tap All Nearby to view raw MAC beacons."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkMuted,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(
                    items = filteredNearby,
                    key = { "scan_${it.address}" }
                ) { device ->
                    BleDiscoveredDeviceCard(
                        device = device,
                        isCurrentlyConnected = bleState.connectedAddress == device.address &&
                            bleState.connectionStatus == BleConnectionStatus.CONNECTED,
                        isCurrentlyConnecting = bleState.connectedAddress == device.address &&
                            (bleState.connectionStatus == BleConnectionStatus.CONNECTING ||
                                bleState.connectionStatus == BleConnectionStatus.DISCOVERING),
                        isPairing = bleState.pairingAddress == device.address,
                        onPairAndConnect = { onPairAndConnect(device) },
                        onConnect = { onConnect(device) }
                    )
                }
            }

            // ── Direct MAC Address Fallback ───────────────────────────────────
            item {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    borderWidth = 1.dp,
                    elevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Connect directly by MAC address",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink
                        )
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
                                    .testTag("ble_pairing_mac_input")
                            )
                            Button(
                                onClick = {
                                    haptics.confirm()
                                    onConnectByAddress(manualMacInput)
                                },
                                enabled = BleTelemetryParser.normalizeMacAddress(manualMacInput) != null,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.activePill,
                                    contentColor = c.onActivePill
                                ),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("ble_pairing_mac_connect_btn")
                            ) {
                                Text("Connect")
                            }
                        }
                        Surface(
                            color = c.ghostTrack.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = c.inkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "While Pebble Qore 2 is held by the official companion app, it stops advertising and appears under Paired & Connected. Connect directly to inspect GATT services and stream live heart rate, SpO₂, battery, and proprietary packets.",
                                    style = MaterialTheme.typography.labelSmall,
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

@Composable
private fun BleDiscoveredDeviceCard(
    device: ScannedBleDevice,
    isCurrentlyConnected: Boolean,
    isCurrentlyConnecting: Boolean,
    isPairing: Boolean,
    onPairAndConnect: () -> Unit,
    onConnect: () -> Unit
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val isBonded = device.bondState == BluetoothDevice.BOND_BONDED
    val isBonding = device.bondState == BluetoothDevice.BOND_BONDING || isPairing

    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        borderWidth = 1.dp,
        elevation = if (device.isLikelyPebble || isCurrentlyConnected) 7.dp else 5.dp,
        accentTint = when {
            isCurrentlyConnected -> AccentEmerald
            device.isLikelyPebble -> AccentSteps
            else -> null
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ble_device_card_${device.address}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (device.isLikelyPebble) c.emeraldBg else c.stepsBg)
                    ) {
                        Icon(
                            imageVector = if (device.isLikelyPebble) Icons.Rounded.Watch else Icons.Rounded.Bluetooth,
                            contentDescription = null,
                            tint = if (device.isLikelyPebble) AccentEmerald else AccentSteps,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = device.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (device.isLikelyPebble) {
                                Surface(color = c.emeraldBg, shape = RoundedCornerShape(999.dp)) {
                                    Text(
                                        text = "Pebble",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = AccentEmerald,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        val detailParts = buildList {
                            add(device.address)
                            add(if (isBonded) "Paired" else device.sourceLabel)
                            if (device.advertisedServices.isNotEmpty()) {
                                add(device.advertisedServices.take(2).joinToString(", "))
                            }
                        }.joinToString(" · ")
                        Text(
                            text = detailParts,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (device.rssi != 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RssiSignalBars(rssi = device.rssi)
                        Text(
                            text = "${device.rssi} dBm",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = c.inkMuted
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isBonded && !isCurrentlyConnected) {
                    OutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onPairAndConnect()
                        },
                        enabled = !isBonding && !isCurrentlyConnecting,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, AccentSteps.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ble_pair_btn_${device.address}")
                    ) {
                        if (isBonding) {
                            CircularProgressIndicator(
                                color = AccentSteps,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pairing…", color = c.ink, fontSize = 12.sp)
                        } else {
                            Icon(Icons.Rounded.Link, contentDescription = null, tint = AccentSteps, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pair", color = c.ink, fontSize = 12.sp)
                        }
                    }
                }

                Button(
                    onClick = {
                        haptics.confirm()
                        onConnect()
                    },
                    enabled = !isCurrentlyConnected && !isCurrentlyConnecting && !isBonding && device.isConnectable,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCurrentlyConnected) AccentEmerald else c.activePill,
                        contentColor = if (isCurrentlyConnected) Color.White else c.onActivePill
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ble_connect_btn_${device.address}")
                ) {
                    if (isCurrentlyConnecting) {
                        CircularProgressIndicator(
                            color = c.onActivePill,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Connecting…", color = c.onActivePill, fontSize = 12.sp)
                    } else {
                        Text(
                            text = when {
                                isCurrentlyConnected -> "Streaming"
                                !device.isConnectable -> "Non-connectable"
                                else -> "Connect & Stream"
                            },
                            color = if (isCurrentlyConnected) Color.White else c.onActivePill,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
