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
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.db.BleDeviceEntity
import com.example.data.db.QoreDao
import com.example.data.model.BleCharacteristicSummary
import com.example.data.model.BleServiceSummary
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
import java.util.UUID

data class ScannedBleDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val isLikelyPebble: Boolean,
    val lastSeenMillis: Long,
    val sourceLabel: String = "Nearby",
    val isConnectedToSystem: Boolean = false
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
    val connectionStatus: BleConnectionStatus = BleConnectionStatus.DISCONNECTED,
    val discoveredServices: List<BleServiceSummary> = emptyList(),
    val batteryPercent: Int? = null,
    val liveHeartRateBpm: Int? = null,
    val manufacturerName: String? = null,
    val modelNumber: String? = null,
    val firmwareRevision: String? = null,
    val statusMessage: String? = null
)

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
    private val readQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private var isReading = false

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
                found[addr] = ScannedBleDevice(
                    address = addr,
                    name = devName,
                    rssi = 0,
                    isLikelyPebble = isLikelyPebbleName(devName),
                    lastSeenMillis = now,
                    sourceLabel = "Connected",
                    isConnectedToSystem = true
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
                    isConnectedToSystem = false
                )
            }
        }

        val sorted = found.values.sortedWith(
            compareByDescending<ScannedBleDevice> { it.isLikelyPebble }
                .thenByDescending { it.isConnectedToSystem }
                .thenBy { it.name.lowercase() }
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
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val addr = device.address ?: return
            val advName = result.scanRecord?.deviceName
                ?: runCatching { device.name }.getOrNull()
                ?: "Unnamed BLE Device"
            val likely = isLikelyPebbleName(advName)
            val entry = ScannedBleDevice(
                address = addr,
                name = advName,
                rssi = result.rssi,
                isLikelyPebble = likely,
                lastSeenMillis = System.currentTimeMillis(),
                sourceLabel = "Nearby"
            )
            _state.update { current ->
                val map = current.scannedDevices.associateBy { it.address }.toMutableMap()
                map[addr] = entry
                val sorted = map.values.sortedWith(
                    compareByDescending<ScannedBleDevice> { it.isLikelyPebble }
                        .thenByDescending { it.rssi }
                )
                current.copy(scannedDevices = sorted)
            }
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
                statusMessage = "Scanning for nearby BLE devices (15s)…"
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
            delay(15_000L)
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
                    "No BLE devices found. Keep the band awake and nearby."
                } else if (it.isScanning) {
                    "Found ${it.scannedDevices.size} nearby BLE device(s)."
                } else it.statusMessage
            )
        }
    }

    fun connectByAddress(rawAddress: String, label: String? = null) {
        val normalized = rawAddress.trim().uppercase().replace('-', ':')
        val macRegex = Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){5}$")
        if (!macRegex.matches(normalized)) {
            _state.update {
                it.copy(statusMessage = "Enter a valid MAC address like 8B:8D:3B:BF:0C:38.")
            }
            return
        }
        val display = label?.takeIf { it.isNotBlank() } ?: "BLE Device ($normalized)"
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
        _state.update {
            it.copy(
                connectedAddress = device.address,
                connectedName = device.name,
                connectionStatus = BleConnectionStatus.CONNECTING,
                discoveredServices = emptyList(),
                batteryPercent = null,
                liveHeartRateBpm = null,
                manufacturerName = null,
                modelNumber = null,
                firmwareRevision = null,
                statusMessage = "Connecting to ${device.name} (${device.address})…"
            )
        }
        activeGatt = btDevice.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        connectTimeoutJob = scope.launch {
            delay(10_000L)
            if (_state.value.connectionStatus == BleConnectionStatus.CONNECTING) {
                disconnect()
                _state.update {
                    it.copy(
                        connectionStatus = BleConnectionStatus.ERROR,
                        statusMessage = "Connection timed out for ${device.name}. Random beacons ignore GATT; if your PBL Qore 2 is open in the official app, tap it under Connected & Paired or temporarily force-close the official app."
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        connectTimeoutJob?.cancel()
        connectTimeoutJob = null
        readQueue.clear()
        isReading = false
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
                liveHeartRateBpm = null
            )
        }
    }

    @SuppressLint("MissingPermission")
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_DISCONNECTED) {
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
                            statusMessage = "Connected. Discovering GATT services…"
                        )
                    }
                    runCatching { gatt.discoverServices() }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    connectTimeoutJob?.cancel()
                    connectTimeoutJob = null
                    runCatching { gatt.close() }
                    if (activeGatt == gatt) activeGatt = null
                    _state.update {
                        it.copy(
                            connectionStatus = BleConnectionStatus.DISCONNECTED,
                            connectedAddress = null,
                            connectedName = null,
                            liveHeartRateBpm = null,
                            statusMessage = "Device disconnected."
                        )
                    }
                }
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
            readQueue.clear()
            val summaries = gatt.services.map { service ->
                val svcUuid = service.uuid.toString().lowercase()
                val chars = service.characteristics.map { ch ->
                    val chUuid = ch.uuid.toString().lowercase()
                    val props = ch.properties
                    val canRead = (props and BluetoothGattCharacteristic.PROPERTY_READ) != 0
                    val canNotify = (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                    val canWrite = (props and (BluetoothGattCharacteristic.PROPERTY_WRITE or
                        BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
                    if (canRead && chUuid in STANDARD_READ_UUIDS) {
                        readQueue.addLast(ch)
                    }
                    if (canNotify && chUuid == UUID_HR_MEASUREMENT) {
                        enableNotification(gatt, ch)
                    }
                    BleCharacteristicSummary(
                        uuid = shortUuid(chUuid),
                        name = characteristicName(chUuid),
                        canRead = canRead,
                        canNotify = canNotify,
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
                    statusMessage = "Discovered ${summaries.size} GATT service(s)."
                )
            }
            persistDeviceSnapshot(gatt.device.address, _state.value.connectedName ?: "BLE Device", null, summaries)
            drainReadQueue(gatt)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            @Suppress("DEPRECATION")
            handleCharacteristicBytes(gatt, characteristic.uuid.toString().lowercase(), characteristic.value, status)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            handleCharacteristicBytes(gatt, characteristic.uuid.toString().lowercase(), value, status)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            handleNotificationBytes(characteristic.uuid.toString().lowercase(), characteristic.value)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleNotificationBytes(characteristic.uuid.toString().lowercase(), value)
        }
    }

    @SuppressLint("MissingPermission")
    private fun drainReadQueue(gatt: BluetoothGatt) {
        if (isReading) return
        val next = readQueue.removeFirstOrNull() ?: return
        isReading = true
        val ok = runCatching { gatt.readCharacteristic(next) }.getOrDefault(false)
        if (!ok) {
            isReading = false
            drainReadQueue(gatt)
        }
    }

    private fun handleCharacteristicBytes(
        gatt: BluetoothGatt,
        uuid: String,
        value: ByteArray?,
        status: Int
    ) {
        isReading = false
        if (status == BluetoothGatt.GATT_SUCCESS && value != null && value.isNotEmpty()) {
            when (uuid) {
                UUID_BATTERY_LEVEL -> {
                    val pct = value[0].toInt() and 0xFF
                    _state.update { it.copy(batteryPercent = pct) }
                    persistDeviceSnapshot(
                        gatt.device.address,
                        _state.value.connectedName ?: "BLE Device",
                        pct,
                        _state.value.discoveredServices
                    )
                }
                UUID_MANUFACTURER -> _state.update { it.copy(manufacturerName = value.toString(Charsets.UTF_8).trim()) }
                UUID_MODEL_NUMBER -> _state.update { it.copy(modelNumber = value.toString(Charsets.UTF_8).trim()) }
                UUID_FIRMWARE_REV -> _state.update { it.copy(firmwareRevision = value.toString(Charsets.UTF_8).trim()) }
            }
        }
        drainReadQueue(gatt)
    }

    private fun handleNotificationBytes(uuid: String, value: ByteArray?) {
        if (uuid == UUID_HR_MEASUREMENT && value != null && value.size >= 2) {
            val flags = value[0].toInt()
            val bpm = if ((flags and 0x01) == 0) {
                value[1].toInt() and 0xFF
            } else if (value.size >= 3) {
                (value[1].toInt() and 0xFF) or ((value[2].toInt() and 0xFF) shl 8)
            } else return
            _state.update { it.copy(liveHeartRateBpm = bpm) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableNotification(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
        runCatching {
            gatt.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(UUID.fromString(UUID_CCCD)) ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }
        }
    }

    private fun persistDeviceSnapshot(
        address: String,
        name: String,
        battery: Int?,
        services: List<BleServiceSummary>
    ) {
        val rssi = _state.value.scannedDevices.firstOrNull { it.address == address }?.rssi ?: 0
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
        private const val UUID_HR_MEASUREMENT = "00002a37-0000-1000-8000-00805f9b34fb"
        private const val UUID_MANUFACTURER = "00002a29-0000-1000-8000-00805f9b34fb"
        private const val UUID_MODEL_NUMBER = "00002a24-0000-1000-8000-00805f9b34fb"
        private const val UUID_FIRMWARE_REV = "00002a26-0000-1000-8000-00805f9b34fb"

        private val PEBBLE_NAME_HINTS = listOf(
            "pebble", "qore", "pbl", "pfb21", "rs25", "halo", "wellness"
        )

        fun isLikelyPebbleName(name: String): Boolean {
            val lower = name.lowercase()
            return PEBBLE_NAME_HINTS.any { lower.contains(it) }
        }

        private val STANDARD_READ_UUIDS = setOf(
            UUID_BATTERY_LEVEL, UUID_MANUFACTURER, UUID_MODEL_NUMBER, UUID_FIRMWARE_REV
        )

        private fun shortUuid(full: String): String =
            if (full.startsWith("0000") && full.endsWith("-0000-1000-8000-00805f9b34fb")) {
                "0x${full.substring(4, 8).uppercase()}"
            } else full.uppercase()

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
            "0x2A24" -> "Model Number"
            "0x2A26" -> "Firmware Revision"
            "0x2A29" -> "Manufacturer Name"
            "0x2A37" -> "Heart Rate Measurement"
            "0x2A5E" -> "PLX Spot-Check (SpO₂)"
            "0x2A5F" -> "PLX Continuous (SpO₂)"
            else -> "Vendor Characteristic"
        }
    }
}
