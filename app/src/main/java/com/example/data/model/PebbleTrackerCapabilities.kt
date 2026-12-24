package com.example.data.model

enum class TrackerFeatureDomain {
    ACTIVITY_AND_SPORTS,
    SLEEP_AND_RECOVERY,
    VITALS_AND_BIOMETRICS,
    ENERGY_AND_READINESS,
    HARDWARE_BLE
}

enum class TrackerMetricAvailability {
    ACTIVE,
    PERMISSION_REQUIRED,
    AWAITING_DEVICE_SYNC
}

data class TrackerCapabilityItem(
    val id: String,
    val title: String,
    val domain: TrackerFeatureDomain,
    val metricUnit: String,
    val healthConnectPermissionLabel: String?,
    val availability: TrackerMetricAvailability,
    val latestDisplayValue: String
)

data class PebbleCapabilitySnapshot(
    val deviceFamily: String = "Pebble Qore 2 / Pebble Halo",
    val activeCount: Int = 0,
    val totalCount: Int = 0,
    val items: List<TrackerCapabilityItem> = emptyList()
)

object PebbleCapabilityCatalog {

    /**
     * Evaluates all core sessions and physiological telemetry supported by Pebble Qore 2 / Pebble Halo
     * against current Health Connect permissions and synced archive state.
     */
    fun evaluate(
        missingPermissionLabels: Set<String>,
        activityTotals: ActivityTotals,
        latestSleep: SleepSummary?,
        vitalSummaries: Map<VitalType, VitalSummary>,
        readiness: ReadinessDashboardState,
        workoutCount: Int,
        bleConnected: Boolean
    ): PebbleCapabilitySnapshot {
        fun status(permLabel: String?, hasData: Boolean): TrackerMetricAvailability = when {
            permLabel != null && permLabel in missingPermissionLabels -> TrackerMetricAvailability.PERMISSION_REQUIRED
            hasData -> TrackerMetricAvailability.ACTIVE
            else -> TrackerMetricAvailability.AWAITING_DEVICE_SYNC
        }

        val items = listOf(
            TrackerCapabilityItem(
                id = "steps",
                title = "Steps",
                domain = TrackerFeatureDomain.ACTIVITY_AND_SPORTS,
                metricUnit = "steps",
                healthConnectPermissionLabel = "Steps",
                availability = status("Steps", activityTotals.steps != null),
                latestDisplayValue = Formatters.formatSteps(activityTotals.steps)
            ),
            TrackerCapabilityItem(
                id = "calories",
                title = "Active & Total Calories",
                domain = TrackerFeatureDomain.ACTIVITY_AND_SPORTS,
                metricUnit = "kcal",
                healthConnectPermissionLabel = "Active kcal",
                availability = status("Active kcal", activityTotals.activeCaloriesKcal != null || activityTotals.totalCaloriesKcal != null),
                latestDisplayValue = Formatters.formatInt(activityTotals.activeCaloriesKcal ?: activityTotals.totalCaloriesKcal, " kcal")
            ),
            TrackerCapabilityItem(
                id = "distance",
                title = "Distance",
                domain = TrackerFeatureDomain.ACTIVITY_AND_SPORTS,
                metricUnit = "km",
                healthConnectPermissionLabel = "Distance",
                availability = status("Distance", activityTotals.distanceMeters != null),
                latestDisplayValue = Formatters.formatDistance(activityTotals.distanceMeters, UnitSystem.METRIC)
            ),
            TrackerCapabilityItem(
                id = "sports_workouts",
                title = "Sports & Workout Duration",
                domain = TrackerFeatureDomain.ACTIVITY_AND_SPORTS,
                metricUnit = "min",
                healthConnectPermissionLabel = "Workouts",
                availability = status("Workouts", workoutCount > 0),
                latestDisplayValue = if (workoutCount > 0) "$workoutCount (${Formatters.formatDurationMinutes(activityTotals.workoutMinutes)})" else Formatters.UNAVAILABLE
            ),
            TrackerCapabilityItem(
                id = "floors",
                title = "Floors Climbed",
                domain = TrackerFeatureDomain.ACTIVITY_AND_SPORTS,
                metricUnit = "floors",
                healthConnectPermissionLabel = "Floors",
                availability = status("Floors", vitalSummaries[VitalType.FLOORS_CLIMBED]?.latestValue != null),
                latestDisplayValue = Formatters.formatInt(vitalSummaries[VitalType.FLOORS_CLIMBED]?.latestValue)
            ),
            TrackerCapabilityItem(
                id = "vo2_max",
                title = "VO₂ Max",
                domain = TrackerFeatureDomain.ACTIVITY_AND_SPORTS,
                metricUnit = "mL/kg/min",
                healthConnectPermissionLabel = "VO₂ max",
                availability = status("VO₂ max", vitalSummaries[VitalType.VO2_MAX]?.latestValue != null),
                latestDisplayValue = Formatters.formatDecimal(vitalSummaries[VitalType.VO2_MAX]?.latestValue, 1)
            ),
            TrackerCapabilityItem(
                id = "sleep_duration_score",
                title = "Sleep Duration, Score & Ratio",
                domain = TrackerFeatureDomain.SLEEP_AND_RECOVERY,
                metricUnit = "pts",
                healthConnectPermissionLabel = "Sleep",
                availability = status("Sleep", latestSleep != null),
                latestDisplayValue = latestSleep?.let {
                    val dur = Formatters.formatDurationMinutes(it.totalMinutes)
                    val sc = it.sleepScore?.let { score -> " · $score pts" }.orEmpty()
                    "$dur$sc"
                } ?: Formatters.UNAVAILABLE
            ),
            TrackerCapabilityItem(
                id = "sleep_hr",
                title = "Average Heart Rate During Sleep",
                domain = TrackerFeatureDomain.SLEEP_AND_RECOVERY,
                metricUnit = "bpm",
                healthConnectPermissionLabel = "Heart rate",
                availability = status("Heart rate", latestSleep?.overnightVitals?.avgHeartRateBpm != null),
                latestDisplayValue = Formatters.formatInt(latestSleep?.overnightVitals?.avgHeartRateBpm, " bpm")
            ),
            TrackerCapabilityItem(
                id = "sleep_spo2",
                title = "Average Blood Oxygen During Sleep",
                domain = TrackerFeatureDomain.SLEEP_AND_RECOVERY,
                metricUnit = "%",
                healthConnectPermissionLabel = "SpO₂",
                availability = status("SpO₂", latestSleep?.overnightVitals?.avgSpO2Percent != null),
                latestDisplayValue = Formatters.formatDecimal(latestSleep?.overnightVitals?.avgSpO2Percent, 1, "%")
            ),
            TrackerCapabilityItem(
                id = "sleep_hrv",
                title = "Average HRV During Sleep",
                domain = TrackerFeatureDomain.SLEEP_AND_RECOVERY,
                metricUnit = "ms",
                healthConnectPermissionLabel = "HRV",
                availability = status("HRV", latestSleep?.overnightVitals?.avgHrvMs != null),
                latestDisplayValue = Formatters.formatDecimal(latestSleep?.overnightVitals?.avgHrvMs, 1, " ms")
            ),
            TrackerCapabilityItem(
                id = "sleep_temp",
                title = "Body / Skin Temp During Sleep",
                domain = TrackerFeatureDomain.SLEEP_AND_RECOVERY,
                metricUnit = "°C",
                healthConnectPermissionLabel = "Skin temp",
                availability = status(
                    "Skin temp",
                    latestSleep?.overnightVitals?.avgBodyTempCelsius != null ||
                        latestSleep?.overnightVitals?.avgSkinTempDeltaCelsius != null
                ),
                latestDisplayValue = when {
                    latestSleep?.overnightVitals?.avgBodyTempCelsius != null ->
                        Formatters.formatTemperature(latestSleep.overnightVitals.avgBodyTempCelsius, UnitSystem.METRIC, false)
                    latestSleep?.overnightVitals?.avgSkinTempDeltaCelsius != null ->
                        Formatters.formatTemperature(latestSleep.overnightVitals.avgSkinTempDeltaCelsius, UnitSystem.METRIC, true)
                    else -> Formatters.UNAVAILABLE
                }
            ),
            TrackerCapabilityItem(
                id = "heart_rate",
                title = "24h & Resting Heart Rate",
                domain = TrackerFeatureDomain.VITALS_AND_BIOMETRICS,
                metricUnit = "bpm",
                healthConnectPermissionLabel = "Heart rate",
                availability = status(
                    "Heart rate",
                    vitalSummaries[VitalType.HEART_RATE]?.latestValue != null ||
                        vitalSummaries[VitalType.RESTING_HR]?.latestValue != null
                ),
                latestDisplayValue = Formatters.formatInt(
                    vitalSummaries[VitalType.RESTING_HR]?.latestValue
                        ?: vitalSummaries[VitalType.HEART_RATE]?.latestValue,
                    " bpm"
                )
            ),
            TrackerCapabilityItem(
                id = "hrv",
                title = "Heart Rate Variability (RMSSD)",
                domain = TrackerFeatureDomain.VITALS_AND_BIOMETRICS,
                metricUnit = "ms",
                healthConnectPermissionLabel = "HRV",
                availability = status("HRV", vitalSummaries[VitalType.HRV_RMSSD]?.latestValue != null),
                latestDisplayValue = Formatters.formatDecimal(vitalSummaries[VitalType.HRV_RMSSD]?.latestValue, 1, " ms")
            ),
            TrackerCapabilityItem(
                id = "spo2",
                title = "Blood Oxygen (SpO₂)",
                domain = TrackerFeatureDomain.VITALS_AND_BIOMETRICS,
                metricUnit = "%",
                healthConnectPermissionLabel = "SpO₂",
                availability = status("SpO₂", vitalSummaries[VitalType.SPO2]?.latestValue != null),
                latestDisplayValue = Formatters.formatDecimal(vitalSummaries[VitalType.SPO2]?.latestValue, 0, "%")
            ),
            TrackerCapabilityItem(
                id = "temperature",
                title = "Body & Skin Temperature",
                domain = TrackerFeatureDomain.VITALS_AND_BIOMETRICS,
                metricUnit = "°C",
                healthConnectPermissionLabel = "Body temp",
                availability = status(
                    null,
                    vitalSummaries[VitalType.BODY_TEMP]?.latestValue != null ||
                        vitalSummaries[VitalType.SKIN_TEMP_DELTA]?.latestValue != null
                ),
                latestDisplayValue = when {
                    vitalSummaries[VitalType.BODY_TEMP]?.latestValue != null ->
                        Formatters.formatTemperature(vitalSummaries[VitalType.BODY_TEMP]?.latestValue, UnitSystem.METRIC, false)
                    vitalSummaries[VitalType.SKIN_TEMP_DELTA]?.latestValue != null ->
                        Formatters.formatTemperature(vitalSummaries[VitalType.SKIN_TEMP_DELTA]?.latestValue, UnitSystem.METRIC, true)
                    else -> Formatters.UNAVAILABLE
                }
            ),
            TrackerCapabilityItem(
                id = "respiratory_rate",
                title = "Respiratory Rate",
                domain = TrackerFeatureDomain.VITALS_AND_BIOMETRICS,
                metricUnit = "brpm",
                healthConnectPermissionLabel = "Respiratory",
                availability = status("Respiratory", vitalSummaries[VitalType.RESPIRATORY_RATE]?.latestValue != null),
                latestDisplayValue = Formatters.formatDecimal(vitalSummaries[VitalType.RESPIRATORY_RATE]?.latestValue, 1, " brpm")
            ),
            TrackerCapabilityItem(
                id = "readiness_stress_energy",
                title = "Readiness, Stress & Body Energy",
                domain = TrackerFeatureDomain.ENERGY_AND_READINESS,
                metricUnit = "%",
                healthConnectPermissionLabel = null,
                availability = if (readiness.readinessPercent != null) TrackerMetricAvailability.ACTIVE else TrackerMetricAvailability.AWAITING_DEVICE_SYNC,
                latestDisplayValue = readiness.readinessPercent?.let { "$it%" } ?: Formatters.UNAVAILABLE
            ),
            TrackerCapabilityItem(
                id = "ble_device",
                title = "BLE Live Heart Rate & Battery",
                domain = TrackerFeatureDomain.HARDWARE_BLE,
                metricUnit = "%",
                healthConnectPermissionLabel = null,
                availability = if (bleConnected) TrackerMetricAvailability.ACTIVE else TrackerMetricAvailability.AWAITING_DEVICE_SYNC,
                latestDisplayValue = if (bleConnected) "Connected" else Formatters.UNAVAILABLE
            )
        )

        return PebbleCapabilitySnapshot(
            activeCount = items.count { it.availability == TrackerMetricAvailability.ACTIVE },
            totalCount = items.size,
            items = items
        )
    }
}
