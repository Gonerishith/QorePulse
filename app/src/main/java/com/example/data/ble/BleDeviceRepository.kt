package com.example.data.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.db.BleDeviceEntity
import com.example.data.db.QoreDao
import com.example.data.db.VitalSampleEntity
import com.example.data.model.BleCharacteristicSummary
import com.example.data.model.BleServiceSummary
import com.example.data.model.VitalType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class ScannedBleDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val isLikelyPebble: Boolean,
    val lastSeenMillis: Long,
    val sourceLabel: String = "Nearby",
    val isConnectedToSystem: Boolean = false,
    val bondState: Int = BluetoothDevice.BOND_NONE,
    val isConnectable: Boolean = true,
    val advertisedServices: List<String> = emptyList()
)

data class BleTelemetryPoint(
    val timestampMillis: Long,
    val heartRateBpm: Int? = null,
    val spo2Percent: Double? = null,
    val rssi: Int? = null
)

data class BleStreamPacket(
    val id: Long,
    val timestampMillis: Long,
    val characteristicUuid: String,
    val characteristicName: String,
    val decodedSummary: String,
    val hexPayload: String
)

enum class BleConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCOVERING,
    ERROR
}

data class BleUiState(
    val isSupported: Boolean = true,
    val isBluetoothEnabled: Boolean = false,
    val isScanning: Boolean = false,
    val knownDevices: List<ScannedBleDevice> = emptyList(),
    val scannedDevices: List<ScannedBleDevice> = emptyList(),
    val connectedAddress: String? = null,
    val connectedName: String? = null,
    val connectedBondState: Int = BluetoothDevice.BOND_NONE,
    val pairingAddress: String? = null,
    val connectionStatus: BleConnectionStatus = BleConnectionStatus.DISCONNECTED,
    val discoveredServices: List<BleServiceSummary> = emptyList(),
    val batteryPercent: Int? = null,
    val liveHeartRateBpm: Int? = null,
    val liveRrIntervalsMs: List<Int> = emptyList(),
    val sensorContactDetected: Boolean? = null,
    val liveSpo2Percent: Double? = null,
    val liveTemperatureC: Double? = null,
    val liveCadenceSpm: Int? = null,
    val liveSpeedMps: Double? = null,
    val liveRssi: Int? = null,
    val liveMtu: Int? = null,
    val isStreamingPaused: Boolean = false,
    val isRecordingToArchive: Boolean = false,
    val recordedSamplesCount: Int = 0,
    val streamPacketCount: Long = 0L,
    val lastPacketMillis: Long? = null,
    val telemetryHistory: List<BleTelemetryPoint> = emptyList(),
    val livePackets: List<BleStreamPacket> = emptyList(),
    val manufacturerName: String? = null,
    val modelNumber: String? = null,
    val firmwareRevision: String? = null,
    val statusMessage: String? = null
)

private sealed class GattOp {
    data class Read(val characteristic: BluetoothGattCharacteristic) : GattOp()
    data class WriteDescriptor(
        val characteristic: BluetoothGattCharacteristic,
        val descriptor: BluetoothGattDescriptor,
        val value: ByteArray
    ) : GattOp()
}

class BleDeviceRepository(
    private val context: Context,
    private val dao: QoreDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val bluetoothManager = context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val _state = MutableStateFlow(
        BleUiState(
            isSupported = adapter != null,
            isBluetoothEnabled = adapter?.isEnabled == true
        )
    )
    val state: StateFlow<BleUiState> = _state.asStateFlow()

    private var activeGatt: BluetoothGatt? = null
    private var scanJob: Job? = null
    private var connectTimeoutJob: Job? = null
    private var rssiPollJob: Job? = null
    private var opTimeoutJob: Job? = null
    private val gattOpQueue = ArrayDeque<GattOp>()
    private var opInFlight = false
    private val notifyCharacteristics = mutableListOf<BluetoothGattCharacteristic>()
    private val packetCounter = AtomicLong(0L)
    private var pendingConnectDevice: ScannedBleDevice? = null
    private var lastRecordedByMetric = mutableMapOf<String, Long>()
    private var receiverRegistered = false

    private val bluetoothReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val adapterState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val enabled = adapterState == BluetoothAdapter.STATE_ON
                    if (!enabled) {
                        stopScan()
                        disconnect()
                    }
                    _state.update {
                        it.copy(
                            isBluetoothEnabled = enabled,
                            statusMessage = if (enabled) {
                                "Bluetooth is on. Ready to scan for Pebble Qore 2."
                            } else {
                                "Bluetooth turned off."
                            }
                        )
                    }
                    if (enabled && hasBlePermissions()) {
                        refreshKnownDevices()
                    }
                }

                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val btDevice: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val addr = btDevice?.address ?: return
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                    val prevBondState = intent.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, BluetoothDevice.BOND_NONE)

                    _state.update { cur ->
                        val updatedScanned = cur.scannedDevices.map { d ->
                            if (d.address == addr) d.copy(bondState = bondState) else d
                        }
                        val updatedConnectedBond = if (cur.connectedAddress == addr) bondState else cur.connectedBondState
                        val nextPairing = if (bondState != BluetoothDevice.BOND_BONDING && cur.pairingAddress == addr) null else cur.pairingAddress
                        val msg = when {
                            bondState == BluetoothDevice.BOND_BONDED -> "Paired with ${pendingConnectDevice?.name ?: addr}."
                            bondState == BluetoothDevice.BOND_NONE && prevBondState == BluetoothDevice.BOND_BONDING ->
                                "Pairing declined or timed out for $addr."
                            else -> cur.statusMessage
                        }
                        cur.copy(
                            scannedDevices = updatedScanned,
                            connectedBondState = updatedConnectedBond,
                            pairingAddress = nextPairing,
                            statusMessage = msg
                        )
                    }
                    if (hasBlePermissions()) {
                        refreshKnownDevices()
                    }
                    val pending = pendingConnectDevice
                    if (bondState == BluetoothDevice.BOND_BONDED && pending != null && pending.address == addr) {
                        pendingConnectDevice = null
                        connectTo(pending.copy(bondState = BluetoothDevice.BOND_BONDED))
                    } else if (bondState == BluetoothDevice.BOND_NONE && prevBondState == BluetoothDevice.BOND_BONDING && pending?.address == addr) {
                        pendingConnectDevice = null
                    }
                }
            }
        }
    }

    init {
        registerBluetoothReceiver()
    }

    private fun registerBluetoothReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                bluetoothReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            receiverRegistered = true
        }
    }

    fun dispose() {
        stopScan()
        disconnect()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(bluetoothReceiver) }
            receiverRegistered = false
        }
    }

    fun refreshAdapterState() {
        _state.update {
            it.copy(
                isSupported = adapter != null,
                isBluetoothEnabled = adapter?.isEnabled == true
            )
        }
        if (hasBlePermissions() && adapter?.isEnabled == true) {
            refreshKnownDevices()
        }
    }

    /**
     * Queries actively connected GATT devices and system-paired (bonded) devices.
     * Essential because most fitness trackers (including PBL Qore 2) stop broadcasting
     * BLE advertisements once actively connected to their official companion app.
     */
    @SuppressLint("MissingPermission")
    fun refreshKnownDevices() {
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled || !hasBlePermissions()) return

        val found = linkedMapOf<String, ScannedBleDevice>()
        val now = System.currentTimeMillis()

        // 1. Actively connected GATT devices (sees trackers even when not advertising)
        runCatching {
            bluetoothManager?.getConnectedDevices(BluetoothProfile.GATT).orEmpty().forEach { dev ->
                val addr = dev.address ?: return@forEach
                val devName = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "Connected BLE Device"
                val bond = runCatching { dev.bondState }.getOrDefault(BluetoothDevice.BOND_NONE)
                found[addr] = ScannedBleDevice(
                    address = addr,
                    name = devName,
                    rssi = 0,
                    isLikelyPebble = isLikelyPebbleName(devName),
                    lastSeenMillis = now,
                    sourceLabel = "Connected",
                    isConnectedToSystem = true,
                    bondState = bond
                )
            }
        }

        // 2. Paired / bonded devices on the phone
        runCatching {
            btAdapter.bondedDevices.orEmpty().forEach { dev ->
                val addr = dev.address ?: return@forEach
                if (found.containsKey(addr)) return@forEach
                val devName = runCatching { dev.name }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "Paired Device"
                found[addr] = ScannedBleDevice(
                    address = addr,
                    name = devName,
                    rssi = 0,
                    isLikelyPebble = isLikelyPebbleName(devName),
                    lastSeenMillis = now,
                    sourceLabel = "Paired",
                    isConnectedToSystem = false,
                    bondState = BluetoothDevice.BOND_BONDED
                )
            }
        }

        val sorted = found.values.sortedWith(
            compareByDescending<ScannedBleDevice> { it.isLikelyPebble }
                .thenByDescending { it.isConnectedToSystem }
                .thenBy { it.name.lowercase(Locale.US) }
        )
        _state.update { it.copy(knownDevices = sorted) }
    }

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                android.Manifest.permission.BLUETOOTH_SCAN,
                android.Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun hasBlePermissions(): Boolean = requiredPermissions().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            handleScanResult(result)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach { handleScanResult(it) }
        }

        override fun onScanFailed(errorCode: Int) {
            _state.update {
                it.copy(
                    isScanning = false,
                    statusMessage = "BLE scan failed (code $errorCode)."
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleScanResult(result: ScanResult) {
        val device = result.device ?: return
        val addr = device.address ?: return
        val advName = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
            ?: runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "Unnamed BLE Device"
        val serviceUuids = result.scanRecord?.serviceUuids.orEmpty()
            .map { shortUuid(it.uuid.toString().lowercase(Locale.US)) }
            .distinct()
        val hasHealthSvc = serviceUuids.any { it in HEALTH_SERVICE_SHORT_UUIDS }
        val likely = isLikelyPebbleName(advName) || hasHealthSvc
        val connectable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) result.isConnectable else true
        val bond = runCatching { device.bondState }.getOrDefault(BluetoothDevice.BOND_NONE)

        val entry = ScannedBleDevice(
            address = addr,
            name = advName,
            rssi = result.rssi,
            isLikelyPebble = likely,
            lastSeenMillis = System.currentTimeMillis(),
            sourceLabel = if (bond == BluetoothDevice.BOND_BONDED) "Paired" else "Nearby",
            bondState = bond,
            isConnectable = connectable,
            advertisedServices = serviceUuids
        )
        _state.update { current ->
            val map = current.scannedDevices.associateBy { it.address }.toMutableMap()
            map[addr] = entry
            val sorted = map.values.sortedWith(
                compareByDescending<ScannedBleDevice> { it.isLikelyPebble }
                    .thenByDescending { it.bondState == BluetoothDevice.BOND_BONDED }
                    .thenByDescending { it.rssi }
            )
            current.copy(scannedDevices = sorted)
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        refreshAdapterState()
        val btAdapter = adapter ?: run {
            _state.update { it.copy(statusMessage = "Bluetooth LE is not supported on this device.") }
            return
        }
        if (!btAdapter.isEnabled) {
            _state.update { it.copy(statusMessage = "Turn on Bluetooth to scan for your Pebble Qore 2.") }
            return
        }
        if (!hasBlePermissions()) {
            _state.update { it.copy(statusMessage = "Bluetooth permission is required to scan.") }
            return
        }
        stopScan()
        refreshKnownDevices()
        val scanner = btAdapter.bluetoothLeScanner ?: run {
            _state.update { it.copy(statusMessage = "BLE scanner unavailable right now.") }
            return
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        _state.update {
            it.copy(
                isScanning = true,
                scannedDevices = emptyList(),
                statusMessage = "Scanning for Pebble Qore 2 & nearby BLE devices (20s)…"
            )
        }
        runCatching { scanner.startScan(null, settings, scanCallback) }
            .onFailure {
                _state.update { st ->
                    st.copy(isScanning = false, statusMessage = "Could not start scan: ${it.localizedMessage}")
                }
                return
            }

        scanJob = scope.launch {
            delay(20_000L)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanJob?.cancel()
        scanJob = null
        if (_state.value.isScanning && hasBlePermissions()) {
            runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        }
        _state.update {
            it.copy(
                isScanning = false,
                statusMessage = if (it.isScanning && it.scannedDevices.isEmpty()) {
                    "No advertising BLE devices found. Keep Pebble Qore 2 awake, or check Paired & Connected."
                } else if (it.isScanning) {
                    val pebbleMatches = it.scannedDevices.count { d -> d.isLikelyPebble }
                    if (pebbleMatches > 0) {
                        "Found ${it.scannedDevices.size} BLE device(s) ($pebbleMatches wearable match)."
                    } else {
                        "Found ${it.scannedDevices.size} nearby BLE device(s)."
                    }
                } else it.statusMessage
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun pairAndConnect(device: ScannedBleDevice) {
        if (!hasBlePermissions()) {
            _state.update { it.copy(statusMessage = "Bluetooth permission required to pair.") }
            return
        }
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled) {
            _state.update { it.copy(statusMessage = "Turn on Bluetooth before pairing.") }
            return
        }
        stopScan()
        val btDevice = runCatching { btAdapter.getRemoteDevice(device.address) }.getOrNull() ?: run {
            _state.update { it.copy(statusMessage = "Invalid Bluetooth address: ${device.address}") }
            return
        }
        val currentBond = runCatching { btDevice.bondState }.getOrDefault(BluetoothDevice.BOND_NONE)
        if (currentBond == BluetoothDevice.BOND_BONDED) {
            connectTo(device.copy(bondState = BluetoothDevice.BOND_BONDED))
            return
        }
        pendingConnectDevice = device
        _state.update {
            it.copy(
                pairingAddress = device.address,
                statusMessage = "Initiating Bluetooth pairing with ${device.name}…"
            )
        }
        val started = runCatching { btDevice.createBond() }.getOrDefault(false)
        if (!started) {
            pendingConnectDevice = null
            _state.update {
                it.copy(
                    pairingAddress = null,
                    statusMessage = "System bonding unavailable; connecting directly via GATT…"
                )
            }
            connectTo(device)
        }
    }

    fun connectByAddress(rawAddress: String, label: String? = null) {
        val normalized = BleTelemetryParser.normalizeMacAddress(rawAddress)
        if (normalized == null) {
            _state.update {
                it.copy(statusMessage = "Enter a valid MAC address like 8B:8D:3B:BF:0C:38.")
            }
            return
        }
        val display = label?.takeIf { it.isNotBlank() } ?: "Pebble Qore 2 ($normalized)"
        connectTo(
            ScannedBleDevice(
                address = normalized,
                name = display,
                rssi = 0,
                isLikelyPebble = isLikelyPebbleName(display),
                lastSeenMillis = System.currentTimeMillis(),
                sourceLabel = "Manual"
            )
        )
    }

    @SuppressLint("MissingPermission")
    fun connectTo(device: ScannedBleDevice) {
        if (!hasBlePermissions()) {
            _state.update { it.copy(statusMessage = "Bluetooth permission required to connect.") }
            return
        }
        stopScan()
        disconnect()
        val btDevice = runCatching { adapter?.getRemoteDevice(device.address) }.getOrNull() ?: run {
            _state.update { it.copy(statusMessage = "Invalid Bluetooth device address: ${device.address}") }
            return
        }
        val bondState = runCatching { btDevice.bondState }.getOrDefault(device.bondState)
        _state.update {
            it.copy(
                connectedAddress = device.address,
                connectedName = device.name,
                connectedBondState = bondState,
                pairingAddress = null,
                connectionStatus = BleConnectionStatus.CONNECTING,
                discoveredServices = emptyList(),
                batteryPercent = null,
                liveHeartRateBpm = null,
                liveRrIntervalsMs = emptyList(),
                sensorContactDetected = null,
                liveSpo2Percent = null,
                liveTemperatureC = null,
                liveCadenceSpm = null,
                liveSpeedMps = null,
                liveRssi = device.rssi.takeIf { r -> r != 0 },
                liveMtu = null,
                isStreamingPaused = false,
                streamPacketCount = 0L,
                lastPacketMillis = null,
                telemetryHistory = emptyList(),
                livePackets = emptyList(),
                manufacturerName = null,
                modelNumber = null,
                firmwareRevision = null,
                statusMessage = "Connecting to ${device.name} (${device.address})…"
            )
        }
        activeGatt = btDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        connectTimeoutJob = scope.launch {
            delay(12_000L)
            if (_state.value.connectionStatus == BleConnectionStatus.CONNECTING) {
                disconnect()
                _state.update {
                    it.copy(
                        connectionStatus = BleConnectionStatus.ERROR,
                        statusMessage = "Connection timed out for ${device.name}. Random beacons ignore GATT; if Pebble Qore 2 is active in the official app, tap it under Paired & Connected or temporarily close the official app."
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        connectTimeoutJob?.cancel()
        connectTimeoutJob = null
        rssiPollJob?.cancel()
        rssiPollJob = null
        opTimeoutJob?.cancel()
        opTimeoutJob = null
        gattOpQueue.clear()
        notifyCharacteristics.clear()
        opInFlight = false
        val gatt = activeGatt
        activeGatt = null
        if (gatt != null && hasBlePermissions()) {
            runCatching { gatt.disconnect() }
            runCatching { gatt.close() }
        }
        _state.update {
            it.copy(
                connectionStatus = BleConnectionStatus.DISCONNECTED,
                connectedAddress = null,
                connectedName = null,
                connectedBondState = BluetoothDevice.BOND_NONE,
                liveHeartRateBpm = null,
                liveRrIntervalsMs = emptyList(),
                sensorContactDetected = null,
                liveSpo2Percent = null,
                liveTemperatureC = null,
                liveCadenceSpm = null,
                liveSpeedMps = null,
                liveRssi = null,
                liveMtu = null,
                isStreamingPaused = false
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun setStreamingPaused(paused: Boolean) {
        val gatt = activeGatt ?: return
        if (_state.value.connectionStatus != BleConnectionStatus.CONNECTED || !hasBlePermissions()) return
        _state.update {
            it.copy(
                isStreamingPaused = paused,
                statusMessage = if (paused) "Live telemetry stream paused." else "Live telemetry stream active."
            )
        }
        notifyCharacteristics.forEach { ch ->
            enqueueCccdUpdate(gatt, ch, enable = !paused)
        }
        drainGattQueue(gatt)
    }

    fun setRecordingToArchive(enabled: Boolean) {
        _state.update {
            it.copy(
                isRecordingToArchive = enabled,
                statusMessage = if (enabled) {
                    "Recording live streamed vitals to local archive."
                } else {
                    "Stopped recording live vitals."
                }
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshActiveGatt() {
        val gatt = activeGatt ?: return
        if (_state.value.connectionStatus != BleConnectionStatus.CONNECTED || !hasBlePermissions()) return
        gatt.services.forEach { svc ->
            svc.characteristics.forEach { ch ->
                val chUuid = ch.uuid.toString().lowercase(Locale.US)
                val canRead = (ch.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                if (canRead && chUuid in STANDARD_READ_UUIDS) {
                    gattOpQueue.addLast(GattOp.Read(ch))
                }
            }
        }
        runCatching { gatt.readRemoteRssi() }
        if (gattOpQueue.isNotEmpty()) {
            drainGattQueue(gatt)
        } else {
            runCatching { gatt.discoverServices() }
        }
        _state.update { it.copy(statusMessage = "Refreshed GATT characteristics from ${_state.value.connectedName ?: "device"}.") }
    }

    /**
     * Triggered alongside Health Connect sync (e.g. pull-to-refresh from the top greeting header).
     * Refreshes adapter/paired state, re-reads standard GATT characteristics on an active link,
     * or initiates a lightweight GATT refresh against a connected/likely Pebble Qore 2 device.
     */
    @SuppressLint("MissingPermission")
    fun syncOnPullRefresh(): String? {
        refreshAdapterState()
        val btAdapter = adapter ?: return null
        if (!btAdapter.isEnabled || !hasBlePermissions()) {
            return null
        }

        val current = _state.value
        val gatt = activeGatt
        if (gatt != null && current.connectionStatus == BleConnectionStatus.CONNECTED) {
            refreshActiveGatt()
            val label = current.connectedName ?: "BLE device"
            return "Refreshed $label"
        }

        if (current.connectionStatus != BleConnectionStatus.CONNECTING &&
            current.connectionStatus != BleConnectionStatus.DISCOVERING
        ) {
            val preferredTarget = _state.value.knownDevices.firstOrNull {
                it.isLikelyPebble || it.isConnectedToSystem
            }
            if (preferredTarget != null) {
                connectTo(preferredTarget)
                return "Checking ${preferredTarget.name}"
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun startRssiPolling(gatt: BluetoothGatt) {
        rssiPollJob?.cancel()
        rssiPollJob = scope.launch {
            while (activeGatt == gatt && _state.value.connectionStatus == BleConnectionStatus.CONNECTED) {
                if (!_state.value.isStreamingPaused && hasBlePermissions()) {
                    runCatching { gatt.readRemoteRssi() }
                }
                delay(2_500L)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_DISCONNECTED) {
                connectTimeoutJob?.cancel()
                connectTimeoutJob = null
                rssiPollJob?.cancel()
                rssiPollJob = null
                opTimeoutJob?.cancel()
                opTimeoutJob = null
                gattOpQueue.clear()
                notifyCharacteristics.clear()
                opInFlight = false
                runCatching { gatt.close() }
                if (activeGatt == gatt) activeGatt = null
                _state.update {
                    it.copy(
                        connectionStatus = BleConnectionStatus.ERROR,
                        connectedAddress = null,
                        connectedName = null,
                        statusMessage = "BLE disconnected (GATT status $status)."
                    )
                }
                return
            }
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    connectTimeoutJob?.cancel()
                    connectTimeoutJob = null
                    _state.update {
                        it.copy(
                            connectionStatus = BleConnectionStatus.DISCOVERING,
                            statusMessage = "Connected. Negotiating MTU & discovering GATT services…"
                        )
                    }
                    // Request larger MTU cleanly; discoverServices runs immediately after or on fallback
                    val mtuRequested = runCatching { gatt.requestMtu(247) }.getOrDefault(false)
                    if (!mtuRequested) {
                        runCatching { gatt.discoverServices() }
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    connectTimeoutJob?.cancel()
                    connectTimeoutJob = null
                    rssiPollJob?.cancel()
                    rssiPollJob = null
                    opTimeoutJob?.cancel()
                    opTimeoutJob = null
                    gattOpQueue.clear()
                    notifyCharacteristics.clear()
                    opInFlight = false
                    runCatching { gatt.close() }
                    if (activeGatt == gatt) activeGatt = null
                    _state.update {
                        it.copy(
                            connectionStatus = BleConnectionStatus.DISCONNECTED,
                            connectedAddress = null,
                            connectedName = null,
                            liveHeartRateBpm = null,
                            liveRrIntervalsMs = emptyList(),
                            sensorContactDetected = null,
                            statusMessage = "Device disconnected."
                        )
                    }
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                _state.update { it.copy(liveMtu = mtu) }
            }
            runCatching { gatt.discoverServices() }
        }

        override fun onReadRemoteRssi(gatt: BluetoothGatt, rssi: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                _state.update { it.copy(liveRssi = rssi) }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.update {
                    it.copy(
                        connectionStatus = BleConnectionStatus.CONNECTED,
                        statusMessage = "Service discovery failed (status $status)."
                    )
                }
                return
            }
            gattOpQueue.clear()
            notifyCharacteristics.clear()
            opInFlight = false

            val summaries = gatt.services.map { service ->
                val svcUuid = service.uuid.toString().lowercase(Locale.US)
                val chars = service.characteristics.map { ch ->
                    val chUuid = ch.uuid.toString().lowercase(Locale.US)
                    val props = ch.properties
                    val canRead = (props and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                    val canNotify = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                    val canIndicate = (props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                    val canWrite = (props and (BluetoothGattCharacteristic.PROPERTY_WRITE or
                        BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0

                    if (canRead && chUuid in STANDARD_READ_UUIDS) {
                        gattOpQueue.addLast(GattOp.Read(ch))
                    }
                    if ((canNotify || canIndicate) && shouldAutoSubscribe(svcUuid, chUuid)) {
                        notifyCharacteristics.add(ch)
                        enqueueCccdUpdate(gatt, ch, enable = true)
                    }
                    BleCharacteristicSummary(
                        uuid = shortUuid(chUuid),
                        name = characteristicName(chUuid),
                        canRead = canRead,
                        canNotify = canNotify || canIndicate,
                        canWrite = canWrite
                    )
                }
                BleServiceSummary(
                    uuid = shortUuid(svcUuid),
                    name = serviceName(svcUuid),
                    characteristics = chars
                )
            }

            _state.update {
                it.copy(
                    connectionStatus = BleConnectionStatus.CONNECTED,
                    discoveredServices = summaries,
                    statusMessage = "Streaming ready · ${summaries.size} GATT service(s) (${notifyCharacteristics.size} live stream channel(s))."
                )
            }
            persistDeviceSnapshot(gatt.device.address, _state.value.connectedName ?: "BLE Device", null, summaries)
            drainGattQueue(gatt)
            startRssiPolling(gatt)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            completeCurrentOp(gatt)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            @Suppress("DEPRECATION")
            handleCharacteristicBytes(gatt, characteristic.uuid.toString().lowercase(Locale.US), characteristic.value, status)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            handleCharacteristicBytes(gatt, characteristic.uuid.toString().lowercase(Locale.US), value, status)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            handleNotificationBytes(gatt, characteristic.uuid.toString().lowercase(Locale.US), characteristic.value)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleNotificationBytes(gatt, characteristic.uuid.toString().lowercase(Locale.US), value)
        }
    }

    private fun shouldAutoSubscribe(serviceUuid: String, charUuid: String): Boolean {
        if (charUuid in STREAM_NOTIFY_UUIDS) return true
        // Subscribe to proprietary/vendor notification channels (e.g. Pebble Qore 2 UART/telemetry)
        // while avoiding Generic Attribute Service Changed (0x2A05)
        if (shortUuid(serviceUuid) !in STANDARD_NON_STREAM_SERVICES && shortUuid(charUuid) != "0x2A05") {
            return true
        }
        return false
    }

    private fun enqueueCccdUpdate(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        enable: Boolean
    ) {
        val descriptor = characteristic.getDescriptor(UUID.fromString(UUID_CCCD)) ?: return
        val props = characteristic.properties
        val enableValue = when {
            !enable -> BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
            (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ->
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            else -> BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        }
        gattOpQueue.addLast(GattOp.WriteDescriptor(characteristic, descriptor, enableValue))
    }

    @SuppressLint("MissingPermission")
    private fun drainGattQueue(gatt: BluetoothGatt) {
        if (opInFlight) return
        val next = gattOpQueue.removeFirstOrNull() ?: return
        opInFlight = true
        opTimeoutJob?.cancel()
        opTimeoutJob = scope.launch {
            delay(2_500L)
            if (opInFlight) {
                opInFlight = false
                drainGattQueue(gatt)
            }
        }
        val dispatched = when (next) {
            is GattOp.Read -> runCatching { gatt.readCharacteristic(next.characteristic) }.getOrDefault(false)
            is GattOp.WriteDescriptor -> runCatching {
                val enable = next.value.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) ||
                    next.value.contentEquals(BluetoothGattDescriptor.ENABLE_INDICATION_VALUE)
                gatt.setCharacteristicNotification(next.characteristic, enable)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(next.descriptor, next.value) == android.bluetooth.BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    next.descriptor.value = next.value
                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(next.descriptor)
                }
            }.getOrDefault(false)
        }
        if (!dispatched) {
            completeCurrentOp(gatt)
        }
    }

    private fun completeCurrentOp(gatt: BluetoothGatt) {
        opTimeoutJob?.cancel()
        opTimeoutJob = null
        opInFlight = false
        drainGattQueue(gatt)
    }

    private fun handleCharacteristicBytes(
        gatt: BluetoothGatt,
        uuid: String,
        value: ByteArray?,
        status: Int
    ) {
        if (status == BluetoothGatt.GATT_SUCCESS && value != null && value.isNotEmpty()) {
            when (uuid) {
                UUID_BATTERY_LEVEL -> {
                    val pct = BleTelemetryParser.parseBatteryLevel(value)
                    if (pct != null) {
                        _state.update { it.copy(batteryPercent = pct) }
                        persistDeviceSnapshot(
                            gatt.device.address,
                            _state.value.connectedName ?: "BLE Device",
                            pct,
                            _state.value.discoveredServices
                        )
                    }
                }
                UUID_MANUFACTURER -> _state.update { it.copy(manufacturerName = value.toString(Charsets.UTF_8).trim()) }
                UUID_MODEL_NUMBER -> _state.update { it.copy(modelNumber = value.toString(Charsets.UTF_8).trim()) }
                UUID_FIRMWARE_REV -> _state.update { it.copy(firmwareRevision = value.toString(Charsets.UTF_8).trim()) }
            }
        }
        completeCurrentOp(gatt)
    }

    private fun handleNotificationBytes(gatt: BluetoothGatt, uuid: String, value: ByteArray?) {
        if (value == null || value.isEmpty() || _state.value.isStreamingPaused) return
        val now = System.currentTimeMillis()
        val short = shortUuid(uuid)
        val charLabel = characteristicName(uuid)
        val hex = BleTelemetryParser.formatHexBytes(value)
        var summary = "Payload (${value.size}B)"

        when (uuid) {
            UUID_HR_MEASUREMENT -> {
                val hr = BleTelemetryParser.parseHeartRateMeasurement(value) ?: return
                summary = buildString {
                    append("${hr.bpm} bpm")
                    if (hr.rrIntervalsMs.isNotEmpty()) {
                        append(" · RR ${hr.rrIntervalsMs.first()} ms")
                    }
                }
                _state.update { cur ->
                    val nextHistory = (cur.telemetryHistory + BleTelemetryPoint(
                        timestampMillis = now,
                        heartRateBpm = hr.bpm,
                        spo2Percent = cur.liveSpo2Percent,
                        rssi = cur.liveRssi
                    )).takeLast(60)
                    cur.copy(
                        liveHeartRateBpm = hr.bpm,
                        liveRrIntervalsMs = hr.rrIntervalsMs,
                        sensorContactDetected = hr.sensorContactDetected ?: cur.sensorContactDetected,
                        telemetryHistory = nextHistory
                    )
                }
                maybeRecordLiveSample(
                    address = gatt.device.address,
                    metricType = VitalType.HEART_RATE,
                    value = hr.bpm.toDouble(),
                    unit = "bpm",
                    now = now
                )
            }

            UUID_BATTERY_LEVEL -> {
                val pct = BleTelemetryParser.parseBatteryLevel(value)
                if (pct != null) {
                    summary = "Battery $pct%"
                    _state.update { it.copy(batteryPercent = pct) }
                }
            }

            UUID_PLX_CONTINUOUS, UUID_PLX_SPOT_CHECK -> {
                val plx = BleTelemetryParser.parsePlxMeasurement(value, isContinuous = (uuid == UUID_PLX_CONTINUOUS))
                if (plx != null) {
                    summary = String.format(Locale.US, "SpO₂ %.1f%%", plx.spo2Percent) +
                        (plx.pulseRateBpm?.let { String.format(Locale.US, " · PR %.0f bpm", it) } ?: "")
                    _state.update { cur ->
                        val nextHistory = (cur.telemetryHistory + BleTelemetryPoint(
                            timestampMillis = now,
                            heartRateBpm = plx.pulseRateBpm?.toInt() ?: cur.liveHeartRateBpm,
                            spo2Percent = plx.spo2Percent,
                            rssi = cur.liveRssi
                        )).takeLast(60)
                        cur.copy(
                            liveSpo2Percent = plx.spo2Percent,
                            liveHeartRateBpm = plx.pulseRateBpm?.toInt() ?: cur.liveHeartRateBpm,
                            telemetryHistory = nextHistory
                        )
                    }
                    maybeRecordLiveSample(
                        address = gatt.device.address,
                        metricType = VitalType.SPO2,
                        value = plx.spo2Percent,
                        unit = "%",
                        now = now
                    )
                }
            }

            UUID_TEMPERATURE_MEASUREMENT, UUID_INTERMEDIATE_TEMP -> {
                val tempC = BleTelemetryParser.parseTemperatureMeasurement(value)
                if (tempC != null) {
                    summary = String.format(Locale.US, "Temp %.2f °C", tempC)
                    _state.update { it.copy(liveTemperatureC = tempC) }
                    maybeRecordLiveSample(
                        address = gatt.device.address,
                        metricType = VitalType.BODY_TEMP,
                        value = tempC,
                        unit = "°C",
                        now = now
                    )
                }
            }

            UUID_RSC_MEASUREMENT -> {
                val rsc = BleTelemetryParser.parseRscMeasurement(value)
                if (rsc != null) {
                    summary = String.format(Locale.US, "${rsc.cadenceSpm} spm · %.2f m/s", rsc.speedMetersPerSec)
                    _state.update {
                        it.copy(
                            liveCadenceSpm = rsc.cadenceSpm,
                            liveSpeedMps = rsc.speedMetersPerSec
                        )
                    }
                }
            }
        }

        val packet = BleStreamPacket(
            id = packetCounter.incrementAndGet(),
            timestampMillis = now,
            characteristicUuid = short,
            characteristicName = charLabel,
            decodedSummary = summary,
            hexPayload = hex
        )
        _state.update { cur ->
            cur.copy(
                streamPacketCount = cur.streamPacketCount + 1L,
                lastPacketMillis = now,
                livePackets = (listOf(packet) + cur.livePackets).take(40)
            )
        }
    }

    private fun maybeRecordLiveSample(
        address: String,
        metricType: VitalType,
        value: Double,
        unit: String,
        now: Long
    ) {
        if (!_state.value.isRecordingToArchive) return
        val lastAt = lastRecordedByMetric[metricType.name] ?: 0L
        if (now - lastAt < 5_000L) return
        lastRecordedByMetric[metricType.name] = now

        val dateIso = LocalDate.now().toString()
        val id = "ble_${metricType.name}_${address.replace(":", "")}_$now"
        val entity = VitalSampleEntity(
            sampleId = id,
            metricType = metricType.name,
            dateIso = dateIso,
            timestampMillis = now,
            value = value,
            unit = unit,
            sourcePackage = "ble:$address"
        )
        scope.launch(Dispatchers.IO) {
            dao.upsertVitals(listOf(entity))
            _state.update { it.copy(recordedSamplesCount = it.recordedSamplesCount + 1) }
        }
    }

    private fun persistDeviceSnapshot(
        address: String,
        name: String,
        battery: Int?,
        services: List<BleServiceSummary>
    ) {
        val rssi = _state.value.liveRssi
            ?: _state.value.scannedDevices.firstOrNull { it.address == address }?.rssi
            ?: 0
        val arr = JSONArray().apply { services.forEach { put(it.uuid) } }
        scope.launch(Dispatchers.IO) {
            dao.upsertBleDevice(
                BleDeviceEntity(
                    address = address,
                    name = name,
                    lastRssi = rssi,
                    lastSeenMillis = System.currentTimeMillis(),
                    lastBatteryPercent = battery,
                    servicesJson = arr.toString()
                )
            )
        }
    }

    companion object {
        private const val UUID_CCCD = "00002902-0000-1000-8000-00805f9b34fb"
        private const val UUID_BATTERY_LEVEL = "00002a19-0000-1000-8000-00805f9b34fb"
        private const val UUID_TEMPERATURE_MEASUREMENT = "00002a1c-0000-1000-8000-00805f9b34fb"
        private const val UUID_INTERMEDIATE_TEMP = "00002a1e-0000-1000-8000-00805f9b34fb"
        private const val UUID_HR_MEASUREMENT = "00002a37-0000-1000-8000-00805f9b34fb"
        private const val UUID_RSC_MEASUREMENT = "00002a53-0000-1000-8000-00805f9b34fb"
        private const val UUID_PLX_SPOT_CHECK = "00002a5e-0000-1000-8000-00805f9b34fb"
        private const val UUID_PLX_CONTINUOUS = "00002a5f-0000-1000-8000-00805f9b34fb"
        private const val UUID_MANUFACTURER = "00002a29-0000-1000-8000-00805f9b34fb"
        private const val UUID_MODEL_NUMBER = "00002a24-0000-1000-8000-00805f9b34fb"
        private const val UUID_FIRMWARE_REV = "00002a26-0000-1000-8000-00805f9b34fb"

        private val PEBBLE_NAME_HINTS = listOf(
            "pebble", "qore", "pbl", "pfb21", "rs25", "halo", "wellness"
        )

        private val HEALTH_SERVICE_SHORT_UUIDS = setOf(
            "0x180D", "0x1822", "0x1809", "0x1814", "0x180F"
        )

        private val STANDARD_NON_STREAM_SERVICES = setOf(
            "0x1800", "0x1801", "0x180A"
        )

        fun isLikelyPebbleName(name: String): Boolean {
            val lower = name.lowercase(Locale.US)
            return PEBBLE_NAME_HINTS.any { lower.contains(it) }
        }

        private val STANDARD_READ_UUIDS = setOf(
            UUID_BATTERY_LEVEL, UUID_MANUFACTURER, UUID_MODEL_NUMBER, UUID_FIRMWARE_REV
        )

        private val STREAM_NOTIFY_UUIDS = setOf(
            UUID_HR_MEASUREMENT,
            UUID_BATTERY_LEVEL,
            UUID_PLX_CONTINUOUS,
            UUID_PLX_SPOT_CHECK,
            UUID_TEMPERATURE_MEASUREMENT,
            UUID_INTERMEDIATE_TEMP,
            UUID_RSC_MEASUREMENT
        )

        private fun shortUuid(full: String): String =
            if (full.startsWith("0000") && full.endsWith("-0000-1000-8000-00805f9b34fb")) {
                "0x${full.substring(4, 8).uppercase(Locale.US)}"
            } else full.uppercase(Locale.US)

        private fun serviceName(uuid: String): String = when (shortUuid(uuid)) {
            "0x1800" -> "Generic Access"
            "0x1801" -> "Generic Attribute"
            "0x1809" -> "Health Thermometer"
            "0x180A" -> "Device Information"
            "0x180D" -> "Heart Rate"
            "0x180F" -> "Battery Service"
            "0x1814" -> "Running Speed & Cadence"
            "0x1816" -> "Cycling Speed & Cadence"
            "0x181A" -> "Environmental Sensing"
            "0x181C" -> "User Data"
            "0x1822" -> "Pulse Oximeter (SpO₂)"
            else -> "Vendor / Proprietary Service"
        }

        private fun characteristicName(uuid: String): String = when (shortUuid(uuid)) {
            "0x2A00" -> "Device Name"
            "0x2A19" -> "Battery Level"
            "0x2A1C" -> "Temperature Measurement"
            "0x2A1E" -> "Intermediate Temperature"
            "0x2A24" -> "Model Number"
            "0x2A26" -> "Firmware Revision"
            "0x2A29" -> "Manufacturer Name"
            "0x2A37" -> "Heart Rate Measurement"
            "0x2A53" -> "RSC Measurement"
            "0x2A5E" -> "PLX Spot-Check (SpO₂)"
            "0x2A5F" -> "PLX Continuous (SpO₂)"
            else -> "Vendor Telemetry Stream"
        }
    }
}
