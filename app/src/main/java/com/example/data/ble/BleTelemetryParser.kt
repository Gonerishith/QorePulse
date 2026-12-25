package com.example.data.ble

import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

data class HeartRateTelemetry(
    val bpm: Int,
    val sensorContactSupported: Boolean,
    val sensorContactDetected: Boolean?,
    val energyExpendedKj: Int?,
    val rrIntervalsMs: List<Int>
)

data class PlxTelemetry(
    val spo2Percent: Double,
    val pulseRateBpm: Double?
)

data class RscTelemetry(
    val speedMetersPerSec: Double,
    val cadenceSpm: Int
)

/**
 * Pure Bluetooth SIG binary payload decoders for real-time telemetry streaming.
 */
object BleTelemetryParser {

    fun parseHeartRateMeasurement(bytes: ByteArray): HeartRateTelemetry? {
        if (bytes.size < 2) return null
        val flags = bytes[0].toInt() and 0xFF
        val isUint16 = (flags and 0x01) != 0
        val contactBits = (flags shr 1) and 0x03
        val contactSupported = (contactBits and 0x02) != 0
        val contactDetected = if (contactSupported) (contactBits and 0x01) != 0 else null
        val hasEnergyExpended = (flags and 0x08) != 0
        val hasRrIntervals = (flags and 0x10) != 0

        var offset = 1
        val bpm = if (isUint16) {
            if (bytes.size < offset + 2) return null
            val v = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
            offset += 2
            v
        } else {
            val v = bytes[offset].toInt() and 0xFF
            offset += 1
            v
        }

        val energyKj = if (hasEnergyExpended && bytes.size >= offset + 2) {
            val v = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
            offset += 2
            v
        } else {
            null
        }

        val rrList = mutableListOf<Int>()
        if (hasRrIntervals) {
            while (bytes.size >= offset + 2) {
                val rawRr = (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
                offset += 2
                if (rawRr > 0) {
                    // Bluetooth HRS spec: 1/1024 second resolution -> convert to milliseconds
                    rrList.add(((rawRr * 1000.0) / 1024.0).roundToInt())
                }
            }
        }

        return HeartRateTelemetry(
            bpm = bpm,
            sensorContactSupported = contactSupported,
            sensorContactDetected = contactDetected,
            energyExpendedKj = energyKj,
            rrIntervalsMs = rrList
        )
    }

    fun parseBatteryLevel(bytes: ByteArray): Int? {
        if (bytes.isEmpty()) return null
        return (bytes[0].toInt() and 0xFF).coerceIn(0, 100)
    }

    fun parsePlxMeasurement(bytes: ByteArray, isContinuous: Boolean): PlxTelemetry? {
        // Continuous (0x2A5F): [flags(1), spo2_normal(2), pr_normal(2), ...]
        // Spot-check (0x2A5E): [flags(1), spo2(2), pr(2), ...]
        if (bytes.size < 5) return null
        val spo2 = decodeSfloat(bytes[1], bytes[2]) ?: return null
        if (spo2 !in 50.0..100.0) return null
        val pulse = decodeSfloat(bytes[3], bytes[4])?.takeIf { it in 25.0..240.0 }
        return PlxTelemetry(spo2Percent = spo2, pulseRateBpm = pulse)
    }

    fun parseTemperatureMeasurement(bytes: ByteArray): Double? {
        // HTS (0x2A1C / 0x2A1E): [flags(1), temp_ieee_float(4), ...]
        if (bytes.size < 5) return null
        val flags = bytes[0].toInt() and 0xFF
        val isFahrenheit = (flags and 0x01) != 0
        val rawTemp = decodeIeeeFloat(bytes[1], bytes[2], bytes[3], bytes[4]) ?: return null
        val celsius = if (isFahrenheit) (rawTemp - 32.0) * 5.0 / 9.0 else rawTemp
        return celsius.takeIf { it in 20.0..45.0 }
    }

    fun parseRscMeasurement(bytes: ByteArray): RscTelemetry? {
        // RSCS (0x2A53): [flags(1), speed_uint16(2 in 1/256 m/s), cadence_uint8(1)]
        if (bytes.size < 4) return null
        val rawSpeed = (bytes[1].toInt() and 0xFF) or ((bytes[2].toInt() and 0xFF) shl 8)
        val speedMps = rawSpeed / 256.0
        val cadenceSpm = bytes[3].toInt() and 0xFF
        return RscTelemetry(speedMetersPerSec = speedMps, cadenceSpm = cadenceSpm)
    }

    fun decodeSfloat(lsb: Byte, msb: Byte): Double? {
        val raw = (lsb.toInt() and 0xFF) or ((msb.toInt() and 0xFF) shl 8)
        // Special IEEE-11073 16-bit SFLOAT values (NaN=0x07FF, NRes=0x0800, +INF=0x07FE, -INF=0x0802, RFU=0x0801)
        if (raw == 0x07FF || raw == 0x0800 || raw == 0x07FE || raw == 0x0801 || raw == 0x0802) {
            return null
        }
        var mantissa = raw and 0x0FFF
        if (mantissa >= 0x0800) mantissa -= 0x1000
        var exponent = (raw shr 12) and 0x0F
        if (exponent >= 0x08) exponent -= 0x10
        return mantissa * 10.0.pow(exponent)
    }

    fun decodeIeeeFloat(b0: Byte, b1: Byte, b2: Byte, b3: Byte): Double? {
        val rawMantissa = (b0.toInt() and 0xFF) or
            ((b1.toInt() and 0xFF) shl 8) or
            ((b2.toInt() and 0xFF) shl 16)
        val exponent = b3.toInt() // signed 8-bit exponent
        // Special values in IEEE-11073 32-bit FLOAT
        if (exponent == 0 && (rawMantissa == 0x007FFFFF || rawMantissa == 0x00800000 ||
                rawMantissa == 0x007FFFFE || rawMantissa == 0x00800001 || rawMantissa == 0x00800002)
        ) {
            return null
        }
        val mantissa = if ((rawMantissa and 0x00800000) != 0) {
            rawMantissa - 0x01000000
        } else {
            rawMantissa
        }
        return mantissa * 10.0.pow(exponent)
    }

    fun formatHexBytes(bytes: ByteArray, maxBytes: Int = 20): String {
        if (bytes.isEmpty()) return "—"
        val slice = if (bytes.size > maxBytes) bytes.copyOf(maxBytes) else bytes
        val hex = slice.joinToString(" ") { String.format(Locale.US, "%02X", it.toInt() and 0xFF) }
        return if (bytes.size > maxBytes) "$hex … (${bytes.size}B)" else hex
    }

    fun normalizeMacAddress(raw: String): String? {
        val normalized = raw.trim().uppercase(Locale.US).replace('-', ':')
        val macRegex = Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){5}$")
        return normalized.takeIf { macRegex.matches(it) }
    }

    fun signalQualityLabel(rssi: Int): String = when {
        rssi == 0 -> "System"
        rssi >= -55 -> "Excellent"
        rssi >= -68 -> "Good"
        rssi >= -82 -> "Fair"
        else -> "Weak"
    }
}
