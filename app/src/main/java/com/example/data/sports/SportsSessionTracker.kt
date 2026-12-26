package com.example.data.sports

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.data.ble.BleUiState
import com.example.data.db.WorkoutSessionEntity
import com.example.data.model.SportCategory
import com.example.data.model.SportModeSpec
import com.example.data.model.SportsCatalog
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt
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

enum class SportSessionStatus {
    IDLE,
    RUNNING,
    PAUSED
}

data class RoutePoint(
    val latitude: Double,
    val longitude: Double,
    val timestampMillis: Long,
    val speedMps: Double? = null
)

data class ActiveSportSessionState(
    val mode: SportModeSpec? = null,
    val status: SportSessionStatus = SportSessionStatus.IDLE,
    val startedAtEpochMillis: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val steps: Long = 0L,
    val manualJumps: Long = 0L,
    val distanceMeters: Double = 0.0,
    val isDistanceFromGps: Boolean = false,
    val currentSpeedMps: Double? = null,
    val currentHeartRateBpm: Int? = null,
    val avgHeartRateBpm: Double? = null,
    val maxHeartRateBpm: Int? = null,
    val caloriesKcal: Double = 0.0,
    val liveCadenceSpm: Int? = null,
    val routePoints: List<RoutePoint> = emptyList(),
    val lastAccuracyMeters: Float? = null,
    val hasStepSensor: Boolean = false,
    val stepPermissionGranted: Boolean = false,
    val locationPermissionGranted: Boolean = false,
    val gpsActive: Boolean = false,
    val bleHrActive: Boolean = false
) {
    val totalJumpsOrSteps: Long
        get() = steps + manualJumps
}

/**
 * Hardware-backed live workout tracker.
 * - Uses monotonic SystemClock.elapsedRealtime() for exact pause/resume timer tracking.
 * - Uses Android SensorManager (TYPE_STEP_COUNTER / TYPE_STEP_DETECTOR) when available & granted.
 * - Uses Android LocationManager GPS provider for outdoor distance/speed when granted.
 * - Reads live Heart Rate & Speed from the connected BLE wearable (BleDeviceRepository); never invents fake BPM.
 * - Calculates calories deterministically via Compendium MET × user weight (kg) × duration (hours).
 */
class SportsSessionTracker(private val context: Context) : SensorEventListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val locationManager = context.getSystemService(LocationManager::class.java)

    private val stepCounterSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val stepDetectorSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

    private val _state = MutableStateFlow(ActiveSportSessionState())
    val state: StateFlow<ActiveSportSessionState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var lastResumeElapsedMs: Long = 0L
    private var accumulatedElapsedMs: Long = 0L
    private var lastWeightKg: Double = 70.0
    private var lastHeightCm: Double = 170.0

    // Step sensor baseline tracking (TYPE_STEP_COUNTER is cumulative since device boot)
    private var initialStepCounterValue: Long? = null
    private var stepsBeforePause: Long = 0L
    private var liveStepsSinceResume: Long = 0L
    private var stepListenerRegistered = false

    // GPS tracking state
    private var lastLocation: Location? = null
    private var gpsDistanceMeters: Double = 0.0
    private var locationListenerRegistered = false

    // Real BLE heart rate accumulation for avg/max BPM
    private var hrSampleSum: Double = 0.0
    private var hrSampleCount: Int = 0
    private var hrMax: Int? = null
    private var lastBleHrBpm: Int? = null
    private var lastBleSpeedMps: Double? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (_state.value.status != SportSessionStatus.RUNNING) return
            // Filter wildly inaccurate fixes so GPS jitter doesn't inflate distance
            if (location.hasAccuracy() && location.accuracy > 35f) return

            val prev = lastLocation
            var shouldAppendPoint = prev == null
            if (prev != null) {
                val delta = prev.distanceTo(location).toDouble()
                val elapsedSec = ((location.time - prev.time) / 1000.0).coerceAtLeast(0.5)
                val impliedSpeed = delta / elapsedSec
                // Accept reasonable movement above noise floor and below extreme GPS jumps
                if (delta >= 2.0 && impliedSpeed <= 65.0) {
                    gpsDistanceMeters += delta
                    shouldAppendPoint = true
                }
            }
            lastLocation = location
            val liveSpeed = if (location.hasSpeed() && location.speed >= 0.3f) {
                location.speed.toDouble()
            } else {
                lastBleSpeedMps
            }
            val accuracy = if (location.hasAccuracy()) location.accuracy else null
            _state.update { cur ->
                val updatedPoints = if (shouldAppendPoint) {
                    val next = cur.routePoints + RoutePoint(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        timestampMillis = location.time,
                        speedMps = liveSpeed
                    )
                    if (next.size > 2000) next.takeLast(2000) else next
                } else {
                    cur.routePoints
                }
                cur.copy(
                    distanceMeters = gpsDistanceMeters,
                    isDistanceFromGps = true,
                    currentSpeedMps = liveSpeed,
                    routePoints = updatedPoints,
                    lastAccuracyMeters = accuracy,
                    gpsActive = true
                )
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) {
            _state.update { it.copy(gpsActive = false) }
        }
    }

    fun hasActivityRecognitionPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun startSession(
        mode: SportModeSpec,
        weightKg: Double,
        heightCm: Double
    ) {
        stopSensorsAndTimer()

        lastWeightKg = weightKg
        lastHeightCm = heightCm
        accumulatedElapsedMs = 0L
        lastResumeElapsedMs = SystemClock.elapsedRealtime()
        initialStepCounterValue = null
        stepsBeforePause = 0L
        liveStepsSinceResume = 0L
        lastLocation = null
        gpsDistanceMeters = 0.0
        hrSampleSum = 0.0
        hrSampleCount = 0
        hrMax = null

        val hasStepSensor = stepCounterSensor != null || stepDetectorSensor != null
        val stepGranted = hasActivityRecognitionPermission()
        val locGranted = hasLocationPermission()

        _state.value = ActiveSportSessionState(
            mode = mode,
            status = SportSessionStatus.RUNNING,
            startedAtEpochMillis = System.currentTimeMillis(),
            elapsedSeconds = 0L,
            steps = 0L,
            manualJumps = 0L,
            distanceMeters = 0.0,
            isDistanceFromGps = mode.usesGps && locGranted,
            currentSpeedMps = lastBleSpeedMps,
            currentHeartRateBpm = lastBleHrBpm,
            avgHeartRateBpm = null,
            maxHeartRateBpm = null,
            caloriesKcal = 0.0,
            liveCadenceSpm = null,
            routePoints = emptyList(),
            lastAccuracyMeters = null,
            hasStepSensor = hasStepSensor,
            stepPermissionGranted = stepGranted,
            locationPermissionGranted = locGranted,
            gpsActive = false,
            bleHrActive = lastBleHrBpm != null
        )

        registerSensorsForMode(mode)
        startTimerLoop()
    }

    fun pauseSession() {
        val current = _state.value
        if (current.status != SportSessionStatus.RUNNING) return

        val nowElapsed = SystemClock.elapsedRealtime()
        accumulatedElapsedMs += (nowElapsed - lastResumeElapsedMs).coerceAtLeast(0L)
        stepsBeforePause = current.steps
        liveStepsSinceResume = 0L
        initialStepCounterValue = null
        lastLocation = null

        stopSensorsAndTimer()

        _state.update {
            it.copy(
                status = SportSessionStatus.PAUSED,
                elapsedSeconds = accumulatedElapsedMs / 1000L,
                gpsActive = false
            )
        }
    }

    fun resumeSession() {
        val current = _state.value
        val mode = current.mode ?: return
        if (current.status != SportSessionStatus.PAUSED) return

        lastResumeElapsedMs = SystemClock.elapsedRealtime()
        initialStepCounterValue = null
        liveStepsSinceResume = 0L
        lastLocation = null

        _state.update {
            it.copy(
                status = SportSessionStatus.RUNNING,
                stepPermissionGranted = hasActivityRecognitionPermission(),
                locationPermissionGranted = hasLocationPermission()
            )
        }

        registerSensorsForMode(mode)
        startTimerLoop()
    }

    fun onPermissionsUpdated() {
        val cur = _state.value
        val mode = cur.mode ?: return
        val stepGranted = hasActivityRecognitionPermission()
        val locGranted = hasLocationPermission()
        _state.update {
            it.copy(
                stepPermissionGranted = stepGranted,
                locationPermissionGranted = locGranted
            )
        }
        if (cur.status == SportSessionStatus.RUNNING) {
            registerSensorsForMode(mode)
        }
    }

    fun updateProfileMetrics(weightKg: Double, heightCm: Double) {
        lastWeightKg = weightKg
        lastHeightCm = heightCm
    }

    fun ingestBleTelemetry(bleState: BleUiState) {
        val bpm = bleState.liveHeartRateBpm
        val speed = bleState.liveSpeedMps
        lastBleHrBpm = bpm
        lastBleSpeedMps = speed

        val current = _state.value
        if (current.status == SportSessionStatus.IDLE) return

        if (current.status == SportSessionStatus.RUNNING && bpm != null && bpm in 30..240) {
            hrSampleSum += bpm.toDouble()
            hrSampleCount += 1
            if (hrMax == null || bpm > hrMax!!) {
                hrMax = bpm
            }
        }

        val avgHr = if (hrSampleCount > 0) hrSampleSum / hrSampleCount else null
        _state.update {
            it.copy(
                currentHeartRateBpm = bpm,
                avgHeartRateBpm = avgHr,
                maxHeartRateBpm = hrMax,
                liveCadenceSpm = bleState.liveCadenceSpm,
                bleHrActive = bpm != null,
                currentSpeedMps = if (it.gpsActive && it.currentSpeedMps != null) it.currentSpeedMps else speed
            )
        }
    }

    fun incrementManualJump(delta: Long = 1L) {
        if (_state.value.status == SportSessionStatus.IDLE) return
        _state.update {
            it.copy(manualJumps = (it.manualJumps + delta).coerceAtLeast(0L))
        }
    }

    fun finishAndBuildEntity(): WorkoutSessionEntity? {
        val current = _state.value
        val mode = current.mode ?: return null
        val totalMs = if (current.status == SportSessionStatus.RUNNING) {
            accumulatedElapsedMs + (SystemClock.elapsedRealtime() - lastResumeElapsedMs).coerceAtLeast(0L)
        } else {
            accumulatedElapsedMs
        }
        val elapsedSec = (totalMs / 1000L).coerceAtLeast(1L)
        val endMillis = System.currentTimeMillis()
        val startMillis = current.startedAtEpochMillis.takeIf { it > 0L } ?: (endMillis - totalMs)
        val durationMin = (elapsedSec / 60L).toInt().coerceAtLeast(1)

        val calories = SportsCatalog.estimateCaloriesKcal(mode.met, lastWeightKg, elapsedSec)
        val distMeters = current.distanceMeters.takeIf { it > 0.0 }

        val titleParts = buildList {
            add(mode.label)
            if (mode.id == "rope_skipping" && current.totalJumpsOrSteps > 0L) {
                add("${current.totalJumpsOrSteps} jumps")
            } else if (mode.usesSteps && current.steps > 0L) {
                add("${SportsCatalog.formatStepsLabel(current.steps)} steps")
            }
            if (current.isDistanceFromGps && distMeters != null) {
                add("GPS")
            }
        }

        val entity = WorkoutSessionEntity(
            sessionId = "qore_sport_${UUID.randomUUID()}",
            dateIso = LocalDate.now().toString(),
            startEpochMillis = startMillis,
            endEpochMillis = endMillis,
            durationMinutes = durationMin,
            exerciseType = mode.exerciseTypeCode,
            exerciseLabel = mode.label,
            title = titleParts.joinToString(" · "),
            activeCaloriesKcal = calories.takeIf { it > 0.0 },
            distanceMeters = distMeters,
            avgHeartRateBpm = current.avgHeartRateBpm,
            maxHeartRateBpm = current.maxHeartRateBpm?.toDouble(),
            sourcePackage = context.packageName,
            updatedAtMillis = endMillis
        )

        discardSession()
        return entity
    }

    fun discardSession() {
        stopSensorsAndTimer()
        accumulatedElapsedMs = 0L
        initialStepCounterValue = null
        stepsBeforePause = 0L
        liveStepsSinceResume = 0L
        lastLocation = null
        gpsDistanceMeters = 0.0
        hrSampleSum = 0.0
        hrSampleCount = 0
        hrMax = null
        _state.value = ActiveSportSessionState()
    }

    fun dispose() {
        stopSensorsAndTimer()
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (_state.value.status == SportSessionStatus.RUNNING) {
                val nowElapsed = SystemClock.elapsedRealtime()
                val totalMs = accumulatedElapsedMs + (nowElapsed - lastResumeElapsedMs).coerceAtLeast(0L)
                val sec = totalMs / 1000L
                val mode = _state.value.mode
                val kcal = if (mode != null) {
                    SportsCatalog.estimateCaloriesKcal(mode.met, lastWeightKg, sec)
                } else {
                    0.0
                }
                _state.update { cur ->
                    val strideDist = if (mode != null && mode.usesSteps && !cur.isDistanceFromGps && cur.steps > 0L) {
                        val isRun = mode.id in RUNNING_MODE_IDS || mode.category == SportCategory.OUTDOOR_CARDIO && mode.met >= 8.0
                        cur.steps * SportsCatalog.estimateStrideMeters(lastHeightCm, isRunning = isRun)
                    } else {
                        cur.distanceMeters
                    }
                    cur.copy(
                        elapsedSeconds = sec,
                        caloriesKcal = kcal,
                        distanceMeters = if (cur.isDistanceFromGps) gpsDistanceMeters else strideDist
                    )
                }
                delay(500L)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerSensorsForMode(mode: SportModeSpec) {
        val sm = sensorManager
        if (sm != null && mode.usesSteps && hasActivityRecognitionPermission() && !stepListenerRegistered) {
            val sensor = stepCounterSensor ?: stepDetectorSensor
            if (sensor != null) {
                stepListenerRegistered = sm.registerListener(
                    this,
                    sensor,
                    SensorManager.SENSOR_DELAY_UI
                )
            }
        }

        val lm = locationManager
        if (lm != null && mode.usesGps && hasLocationPermission() && !locationListenerRegistered) {
            val provider = when {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                else -> null
            }
            if (provider != null) {
                runCatching {
                    lm.requestLocationUpdates(
                        provider,
                        1500L,
                        2.0f,
                        locationListener,
                        Looper.getMainLooper()
                    )
                    locationListenerRegistered = true
                    _state.update { it.copy(gpsActive = true) }
                }
            }
        }
    }

    private fun stopSensorsAndTimer() {
        timerJob?.cancel()
        timerJob = null
        if (stepListenerRegistered) {
            runCatching { sensorManager?.unregisterListener(this) }
            stepListenerRegistered = false
        }
        if (locationListenerRegistered) {
            runCatching { locationManager?.removeUpdates(locationListener) }
            locationListenerRegistered = false
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || _state.value.status != SportSessionStatus.RUNNING) return
        when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val raw = event.values.firstOrNull()?.toLong() ?: return
                val base = initialStepCounterValue
                if (base == null) {
                    initialStepCounterValue = raw
                    return
                }
                liveStepsSinceResume = (raw - base).coerceAtLeast(0L)
                val totalSteps = stepsBeforePause + liveStepsSinceResume
                applyStepUpdate(totalSteps)
            }
            Sensor.TYPE_STEP_DETECTOR -> {
                liveStepsSinceResume += 1L
                val totalSteps = stepsBeforePause + liveStepsSinceResume
                applyStepUpdate(totalSteps)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun applyStepUpdate(totalSteps: Long) {
        val mode = _state.value.mode ?: return
        _state.update { cur ->
            val isRun = mode.id in RUNNING_MODE_IDS || mode.met >= 8.0
            val strideDist = if (mode.usesSteps && !cur.isDistanceFromGps) {
                totalSteps * SportsCatalog.estimateStrideMeters(lastHeightCm, isRunning = isRun)
            } else {
                cur.distanceMeters
            }
            cur.copy(
                steps = totalSteps,
                distanceMeters = strideDist
            )
        }
    }

    companion object {
        private val RUNNING_MODE_IDS = setOf("running", "trail_running", "marathon", "treadmill", "indoor_run")

        fun formatSpeedOrPace(
            distanceMeters: Double,
            elapsedSeconds: Long,
            speedMps: Double?,
            isPaceMode: Boolean,
            imperial: Boolean
        ): Pair<String, String> {
            val effectiveSpeed = speedMps?.takeIf { it > 0.25 } ?: if (elapsedSeconds >= 5L && distanceMeters >= 10.0) {
                distanceMeters / elapsedSeconds.toDouble()
            } else {
                null
            }
            if (effectiveSpeed == null) {
                return "—" to if (isPaceMode) (if (imperial) "/mi" else "/km") else (if (imperial) "mph" else "km/h")
            }
            return if (isPaceMode) {
                val unitMeters = if (imperial) 1609.344 else 1000.0
                val secPerUnit = (unitMeters / effectiveSpeed).roundToInt().coerceIn(60, 3599)
                val mm = secPerUnit / 60
                val ss = secPerUnit % 60
                "%d:%02d".format(mm, ss) to if (imperial) "/mi" else "/km"
            } else {
                val converted = if (imperial) effectiveSpeed * 2.236936 else effectiveSpeed * 3.6
                "%.1f".format(converted) to if (imperial) "mph" else "km/h"
            }
        }
    }
}
