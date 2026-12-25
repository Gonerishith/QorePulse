package com.example.ui.components

import android.bluetooth.BluetoothDevice
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ble.BleConnectionStatus
import com.example.data.ble.BleStreamPacket
import com.example.data.ble.BleTelemetryParser
import com.example.data.ble.BleTelemetryPoint
import com.example.data.ble.BleUiState
import com.example.data.model.Formatters
import com.example.data.model.UnitSystem
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSpO2
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BleRadarScannerCard(
    isScanning: Boolean,
    isBluetoothEnabled: Boolean,
    hasPermission: Boolean,
    discoveredCount: Int,
    pebbleMatchesCount: Int,
    statusMessage: String?,
    onToggleScan: () -> Unit,
    onRefreshKnown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val pulseTransition = rememberInfiniteTransition(label = "ble_radar_pulse")
    val radarPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ble_radar_phase"
    )

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        borderWidth = 1.dp,
        elevation = 8.dp,
        accentTint = if (isScanning) AccentSteps else AccentEmerald,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(112.dp)
                    .semantics {
                        contentDescription = if (isScanning) {
                            "Bluetooth LE radar actively scanning for Pebble Qore 2"
                        } else {
                            "Bluetooth LE radar idle"
                        }
                    }
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxR = size.minDimension / 2f

                    // Static concentric sensor rings
                    listOf(0.48f, 0.74f, 0.96f).forEach { factor ->
                        drawCircle(
                            color = AccentSteps.copy(alpha = if (c.isDark) 0.18f else 0.13f),
                            radius = maxR * factor,
                            center = center,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }

                    if (isScanning) {
                        listOf(0f, 0.5f).forEach { phaseOffset ->
                            val t = (radarPhase + phaseOffset) % 1f
                            val waveRadius = maxR * (0.28f + t * 0.70f)
                            val waveAlpha = (1f - t) * 0.52f
                            drawCircle(
                                color = AccentEmerald.copy(alpha = waveAlpha),
                                radius = waveRadius,
                                center = center,
                                style = Stroke(width = 2.4.dp.toPx())
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    AccentSteps.copy(alpha = if (c.isDark) 0.34f else 0.20f),
                                    AccentEmerald.copy(alpha = if (c.isDark) 0.28f else 0.16f)
                                )
                            )
                        )
                ) {
                    Icon(
                        imageVector = if (isScanning) Icons.Rounded.BluetoothSearching else Icons.Rounded.Bluetooth,
                        contentDescription = null,
                        tint = if (isScanning) AccentEmerald else AccentSteps,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (isScanning) "Scanning for Pebble Qore 2…" else "Pebble Qore 2 Discovery",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = statusMessage ?: if (discoveredCount > 0) {
                        "$discoveredCount nearby · $pebbleMatchesCount wearable match(es)"
                    } else {
                        "Tap Scan to discover nearby Pebble Qore 2 wearables"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkMuted
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        haptics.confirm()
                        onToggleScan()
                    },
                    enabled = isBluetoothEnabled && hasPermission,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isScanning) AccentHeart else c.activePill,
                        contentColor = if (isScanning) Color.White else c.onActivePill
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ble_pairing_scan_btn")
                ) {
                    Icon(
                        imageVector = if (isScanning) Icons.Rounded.Pause else Icons.Rounded.BluetoothSearching,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isScanning) "Stop Scan" else "Scan Nearby",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        onRefreshKnown()
                    },
                    enabled = isBluetoothEnabled && hasPermission,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ble_pairing_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = c.ink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Paired", color = c.ink)
                }
            }
        }
    }
}

@Composable
fun BleLiveTelemetryDashboard(
    bleState: BleUiState,
    unitSystem: UnitSystem,
    onTogglePause: () -> Unit,
    onToggleRecord: () -> Unit,
    onRefreshGatt: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    var showServicesTab by remember { mutableStateOf(false) }

    val isConnected = bleState.connectionStatus == BleConnectionStatus.CONNECTED
    val isConnecting = bleState.connectionStatus == BleConnectionStatus.CONNECTING ||
        bleState.connectionStatus == BleConnectionStatus.DISCOVERING

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        borderWidth = 1.dp,
        elevation = 9.dp,
        accentTint = if (isConnected) AccentEmerald else AccentSteps,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ble_live_telemetry_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row: connection identity + disconnect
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
                            .background(if (isConnected) c.emeraldBg else c.stepsBg)
                    ) {
                        Icon(
                            imageVector = if (isConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.BluetoothSearching,
                            contentDescription = null,
                            tint = if (isConnected) AccentEmerald else AccentSteps,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = bleState.connectedName ?: "Pebble Qore 2",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (bleState.connectedBondState == BluetoothDevice.BOND_BONDED) {
                                Surface(color = c.emeraldBg, shape = RoundedCornerShape(999.dp)) {
                                    Text(
                                        text = "Paired",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = AccentEmerald,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        val metaLine = buildList {
                            bleState.connectedAddress?.let { add(it) }
                            bleState.liveRssi?.let { add("$it dBm (${BleTelemetryParser.signalQualityLabel(it)})") }
                            bleState.liveMtu?.let { add("MTU $it") }
                        }.joinToString(" · ")
                        Text(
                            text = metaLine.ifBlank {
                                if (isConnecting) "Negotiating GATT link…" else "Streaming"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        onDisconnect()
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ble_pairing_disconnect_btn")
                ) {
                    Text("Disconnect", color = AccentHeart, fontSize = 12.sp)
                }
            }

            if (!bleState.manufacturerName.isNullOrBlank() ||
                !bleState.modelNumber.isNullOrBlank() ||
                !bleState.firmwareRevision.isNullOrBlank()
            ) {
                Text(
                    text = listOfNotNull(
                        bleState.manufacturerName,
                        bleState.modelNumber,
                        bleState.firmwareRevision?.let { "FW $it" }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted
                )
            }

            if (isConnected) {
                // 2x2 Real-time Telemetry Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val hrSub = when (bleState.sensorContactDetected) {
                        true -> "On-wrist · ${bleState.liveRrIntervalsMs.firstOrNull()?.let { "RR ${it}ms" } ?: "Live"}"
                        false -> "Check wrist fit"
                        null -> bleState.liveRrIntervalsMs.firstOrNull()?.let { "RR ${it} ms" } ?: "Heart rate"
                    }
                    TelemetryMetricTile(
                        icon = Icons.Rounded.Favorite,
                        iconTint = AccentHeart,
                        bgTint = c.heartBg,
                        value = bleState.liveHeartRateBpm?.let { "$it bpm" } ?: Formatters.UNAVAILABLE,
                        label = hrSub,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMetricTile(
                        icon = Icons.Rounded.BatteryChargingFull,
                        iconTint = AccentEmerald,
                        bgTint = c.emeraldBg,
                        value = bleState.batteryPercent?.let { "$it%" } ?: Formatters.UNAVAILABLE,
                        label = "Battery",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tertiaryValue = when {
                        bleState.liveSpo2Percent != null -> String.format(Locale.getDefault(), "%.0f%%", bleState.liveSpo2Percent)
                        bleState.liveTemperatureC != null -> Formatters.formatTemperature(bleState.liveTemperatureC, unitSystem)
                        else -> Formatters.UNAVAILABLE
                    }
                    val tertiaryLabel = when {
                        bleState.liveSpo2Percent != null -> "Live SpO₂"
                        bleState.liveTemperatureC != null -> "Skin / Body Temp"
                        else -> "SpO₂ / Temp"
                    }
                    TelemetryMetricTile(
                        icon = Icons.Rounded.WaterDrop,
                        iconTint = AccentSpO2,
                        bgTint = c.spo2Bg,
                        value = tertiaryValue,
                        label = tertiaryLabel,
                        modifier = Modifier.weight(1f)
                    )
                    val streamValue = if (bleState.liveCadenceSpm != null) {
                        "${bleState.liveCadenceSpm} spm"
                    } else {
                        "${bleState.streamPacketCount} pkts"
                    }
                    val streamLabel = if (bleState.isStreamingPaused) {
                        "Stream paused"
                    } else if (bleState.liveCadenceSpm != null) {
                        "Cadence · ${bleState.streamPacketCount} pkts"
                    } else {
                        "Telemetry packets"
                    }
                    TelemetryMetricTile(
                        icon = if (bleState.liveCadenceSpm != null) Icons.Rounded.Speed else Icons.Rounded.Sensors,
                        iconTint = AccentSteps,
                        bgTint = c.stepsBg,
                        value = streamValue,
                        label = streamLabel,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Real-time Heart Rate Waveform Chart
                LiveTelemetryWaveformCard(
                    history = bleState.telemetryHistory,
                    isPaused = bleState.isStreamingPaused
                )

                // Stream Control Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            onTogglePause()
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ble_pairing_pause_btn")
                    ) {
                        Icon(
                            imageVector = if (bleState.isStreamingPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = null,
                            tint = c.ink,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (bleState.isStreamingPaused) "Resume" else "Pause", color = c.ink, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            haptics.confirm()
                            onToggleRecord()
                        },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (bleState.isRecordingToArchive) AccentHeart else c.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ble_pairing_record_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FiberManualRecord,
                            contentDescription = null,
                            tint = if (bleState.isRecordingToArchive) AccentHeart else c.inkMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (bleState.isRecordingToArchive) {
                                "Rec (${bleState.recordedSamplesCount})"
                            } else {
                                "Record HR"
                            },
                            color = if (bleState.isRecordingToArchive) AccentHeart else c.ink,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            onRefreshGatt()
                        },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ble_pairing_gatt_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh GATT",
                            tint = c.ink,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Inspector Mode Toggle: Live Packets vs GATT Services
                HorizontalDivider(color = c.outline.copy(alpha = 0.45f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !showServicesTab,
                        onClick = {
                            haptics.tick()
                            showServicesTab = false
                        },
                        label = { Text("Live Stream (${bleState.livePackets.size})") },
                        modifier = Modifier.testTag("ble_tab_stream_packets")
                    )
                    FilterChip(
                        selected = showServicesTab,
                        onClick = {
                            haptics.tick()
                            showServicesTab = true
                        },
                        label = { Text("GATT Services (${bleState.discoveredServices.size})") },
                        modifier = Modifier.testTag("ble_tab_gatt_services")
                    )
                }

                if (!showServicesTab) {
                    LivePacketsFeed(packets = bleState.livePackets)
                } else {
                    if (bleState.discoveredServices.isEmpty()) {
                        Text(
                            text = "No GATT services reported yet.",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            bleState.discoveredServices.forEach { svc ->
                                Surface(
                                    color = c.ghostTrack.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = "${svc.name} (${svc.uuid})",
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                            color = c.ink
                                        )
                                        Text(
                                            text = svc.characteristics.joinToString(" · ") { ch ->
                                                val flags = buildList {
                                                    if (ch.canRead) add("R")
                                                    if (ch.canNotify) add("N")
                                                    if (ch.canWrite) add("W")
                                                }.joinToString("/")
                                                "${ch.name} [${flags.ifEmpty { "—" }}]"
                                            },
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
    }
}

@Composable
private fun TelemetryMetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    bgTint: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    Surface(
        color = bgTint.copy(alpha = if (c.isDark) 0.72f else 0.90f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = c.ink,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LiveTelemetryWaveformCard(
    history: List<BleTelemetryPoint>,
    isPaused: Boolean
) {
    val c = QoreTheme.colors
    val hrPoints = remember(history) { history.mapNotNull { it.heartRateBpm } }

    Surface(
        color = c.ghostTrack.copy(alpha = if (c.isDark) 0.45f else 0.58f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Real-time heart rate stream",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = c.ink
                )
                val summaryText = if (hrPoints.isNotEmpty()) {
                    "Min ${hrPoints.min()} · Avg ${hrPoints.average().toInt()} · Max ${hrPoints.max()} bpm"
                } else if (isPaused) {
                    "Paused"
                } else {
                    "Waiting for HR notifications…"
                }
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (hrPoints.isNotEmpty()) AccentHeart else c.inkMuted
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (hrPoints.size < 2) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                ) {
                    Text(
                        text = if (hrPoints.size == 1) {
                            "Receiving live heart rate (${hrPoints.first()} bpm)… plotting waveform"
                        } else {
                            "Heart rate waveform streams automatically once Pebble Qore 2 broadcasts 0x2A37 notifications."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkMuted
                    )
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(82.dp)
                        .semantics { contentDescription = "Live heart rate telemetry waveform" }
                ) {
                    val w = size.width
                    val h = size.height
                    val minVal = (hrPoints.min() - 6).coerceAtLeast(30).toFloat()
                    val maxVal = (hrPoints.max() + 6).coerceAtLeast(minVal.toInt() + 15).toFloat()
                    val span = (maxVal - minVal).coerceAtLeast(10f)
                    val stepX = w / (hrPoints.size - 1).coerceAtLeast(1)

                    val linePath = Path()
                    val fillPath = Path()
                    var lastOffset = Offset.Zero

                    hrPoints.forEachIndexed { idx, bpm ->
                        val x = idx * stepX
                        val normY = ((bpm - minVal) / span).coerceIn(0f, 1f)
                        val y = h - 8.dp.toPx() - normY * (h - 16.dp.toPx())
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, h)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                        lastOffset = Offset(x, y)
                    }
                    fillPath.lineTo(lastOffset.x, h)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            listOf(
                                AccentHeart.copy(alpha = 0.28f),
                                AccentHeart.copy(alpha = 0.02f)
                            )
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = AccentHeart,
                        style = Stroke(
                            width = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawCircle(
                        color = AccentHeart.copy(alpha = 0.28f),
                        radius = 7.dp.toPx(),
                        center = lastOffset
                    )
                    drawCircle(
                        color = AccentHeart,
                        radius = 3.5.dp.toPx(),
                        center = lastOffset
                    )
                }
            }
        }
    }
}

@Composable
private fun LivePacketsFeed(packets: List<BleStreamPacket>) {
    val c = QoreTheme.colors
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    if (packets.isEmpty()) {
        Text(
            text = "No telemetry packets received yet. Keep the Pebble Qore 2 worn snug and awake on wrist.",
            style = MaterialTheme.typography.labelSmall,
            color = c.inkMuted
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        packets.take(8).forEach { pkt ->
            Surface(
                color = c.ghostTrack.copy(alpha = 0.52f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${pkt.characteristicName} (${pkt.characteristicUuid})",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = timeFmt.format(Date(pkt.timestampMillis)),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = c.inkMuted
                        )
                    }
                    Text(
                        text = pkt.decodedSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentEmerald
                    )
                    Text(
                        text = pkt.hexPayload,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        ),
                        color = c.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun RssiSignalBars(
    rssi: Int,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val activeBars = when {
        rssi == 0 -> 3
        rssi >= -55 -> 4
        rssi >= -68 -> 3
        rssi >= -82 -> 2
        else -> 1
    }
    val activeColor = when (activeBars) {
        4, 3 -> AccentEmerald
        2 -> AccentAmber
        else -> AccentHeart
    }
    Canvas(
        modifier = modifier
            .size(width = 20.dp, height = 14.dp)
            .semantics { contentDescription = "Signal strength ${BleTelemetryParser.signalQualityLabel(rssi)}" }
    ) {
        val barWidth = size.width / 7f
        val gap = barWidth
        for (i in 0 until 4) {
            val hFactor = (i + 1) / 4f
            val barHeight = size.height * hFactor
            val x = i * (barWidth + gap)
            val y = size.height - barHeight
            drawRoundRect(
                color = if (i < activeBars) activeColor else c.outline,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}
