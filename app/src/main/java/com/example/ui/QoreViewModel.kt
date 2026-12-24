package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.ble.BleUiState
import com.example.data.ble.ScannedBleDevice
import com.example.data.db.BleDeviceEntity
import com.example.data.db.DailyActivityEntity
import com.example.data.db.SyncLogEntity
import com.example.data.db.VitalSampleEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.health.BackgroundSyncStatus
import com.example.data.health.HealthPermissionState
import com.example.data.model.ActivityTotals
import com.example.data.model.AppTab
import com.example.data.model.DateRangeBounds
import com.example.data.model.HealthConnectAvailability
import com.example.data.model.HeartRate24hData
import com.example.data.model.MetricSeriesPoint
import com.example.data.model.PebbleCapabilityCatalog
import com.example.data.model.PebbleCapabilitySnapshot
import com.example.data.model.ProfileAnalyzer
import com.example.data.model.ProfileMetrics
import com.example.data.model.RangeMode
import com.example.data.model.ReadinessAnalyzer
import com.example.data.model.ReadinessDashboardState
import com.example.data.model.SleepStageBreakdown
import com.example.data.model.SleepSummary
import com.example.data.model.SportModeSummary
import com.example.data.model.SyncResult
import com.example.data.model.UnitSystem
import com.example.data.model.VitalFocusSection
import com.example.data.model.VitalSummary
import com.example.data.model.VitalType
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.UserProfile
import com.example.data.repository.ArchiveStats
import com.example.data.repository.HealthRepository
import com.example.ui.theme.ThemeMode
import kotlin.math.roundToInt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HomeUiState(
    val today: LocalDate = LocalDate.now(),
    val todayActivity: ActivityTotals = ActivityTotals(),
    val latestSleep: SleepSummary? = null,
    val latestRestingHr: Double? = null,
    val latestHrv: Double? = null,
    val latestSpO2: Double? = null,
    val latestTempCelsius: Double? = null,
    val latestTempIsDelta: Boolean = false,
    val weekStepsSeries: List<MetricSeriesPoint> = emptyList(),
    val availableMetricsCount: Int = 0
)

data class WorkoutDetailState(
    val workout: WorkoutSessionEntity,
    val hrBpmValues: List<Double> = emptyList(),
    val zoneShares: List<Pair<com.example.data.model.HeartRateZone, Float>> = emptyList(),
    val paceOrSpeed: Pair<String, String>? = null,
    val isLoading: Boolean = false
)

data class ActivityTabState(
    val totals: ActivityTotals = ActivityTotals(),
    val prevTotals: ActivityTotals = ActivityTotals(),
    val prevWorkoutCount: Int = 0,
    val avgDailySteps: Double? = null,
    val bestDayDateIso: String? = null,
    val bestDaySteps: Long? = null,
    val totalWorkoutMinutes: Int = 0,
    val totalWorkoutCaloriesKcal: Double? = null,
    val stepsSeries: List<MetricSeriesPoint> = emptyList(),
    val caloriesSeries: List<MetricSeriesPoint> = emptyList(),
    val distanceSeries: List<MetricSeriesPoint> = emptyList(),
    val rows: List<DailyActivityEntity> = emptyList(),
    val workouts: List<WorkoutSessionEntity> = emptyList(),
    val sportBreakdown: List<SportModeSummary> = emptyList()
)

data class SleepTabState(
    val sessions: List<SleepSummary> = emptyList(),
    val latest: SleepSummary? = null,
    val avgDurationMinutes: Int? = null,
    val prevAvgDurationMinutes: Int? = null,
    val durationSeries: List<MetricSeriesPoint> = emptyList(),
    val avgSleepScore: Int? = null,
    val stageBreakdown: SleepStageBreakdown = SleepStageBreakdown(),
    val avgOvernightHrBpm: Double? = null,
    val avgOvernightSpO2: Double? = null,
    val avgOvernightHrvMs: Double? = null,
    val avgOvernightTempDeltaC: Double? = null,
    val avgOvernightBodyTempC: Double? = null,
    val avgOvernightRespRateBrpm: Double? = null,
    val sleepDebtMinutes: Int? = null
)

data class VitalsTabState(
    val summaries: Map<VitalType, VitalSummary> = emptyMap(),
    val heartRateSamples: List<VitalSampleEntity> = emptyList(),
    val heartRate24h: HeartRate24hData = HeartRate24hData(LocalDate.now()),
    val stressSeries: List<MetricSeriesPoint> = emptyList(),
    val restingHrSeries: List<MetricSeriesPoint> = emptyList(),
    val hrvSeries: List<MetricSeriesPoint> = emptyList(),
    val spo2Series: List<MetricSeriesPoint> = emptyList(),
    val tempSeries: List<MetricSeriesPoint> = emptyList(),
    val respiratorySeries: List<MetricSeriesPoint> = emptyList(),
    val vo2MaxSeries: List<MetricSeriesPoint> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class QoreViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.healthRepository
    private val prefsRepo = container.preferences
    private val syncScheduler = container.healthSyncScheduler
    val bleRepo = container.bleRepository
    private val exportRepo = container.exportRepository

    val backgroundSyncStatus: StateFlow<BackgroundSyncStatus> = syncScheduler.periodicStatus
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BackgroundSyncStatus())

    private val _permissionState = MutableStateFlow(HealthPermissionState(availability = repo.healthConnect.checkAvailability()))
    val permissionState: StateFlow<HealthPermissionState> = _permissionState.asStateFlow()

    private val _requestBackgroundPermissionEvent = MutableSharedFlow<Unit>()
    val requestBackgroundPermissionEvent: SharedFlow<Unit> = _requestBackgroundPermissionEvent.asSharedFlow()

    private val _requestNotificationPermissionEvent = MutableSharedFlow<Unit>()
    val requestNotificationPermissionEvent: SharedFlow<Unit> = _requestNotificationPermissionEvent.asSharedFlow()

    private val _selectedWorkoutDetail = MutableStateFlow<WorkoutDetailState?>(null)
    val selectedWorkoutDetail: StateFlow<WorkoutDetailState?> = _selectedWorkoutDetail.asStateFlow()

    private val _preferencesLoaded = MutableStateFlow(false)
    val preferencesLoaded: StateFlow<Boolean> = _preferencesLoaded.asStateFlow()

    val preferences: StateFlow<AppPreferences> = prefsRepo.preferences
        .onEach { _preferencesLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val profileMetrics: StateFlow<ProfileMetrics> = preferences
        .map { ProfileAnalyzer.calculate(it.profile) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ProfileAnalyzer.calculate(UserProfile())
        )

    private val _isEditingProfile = MutableStateFlow(false)
    val isEditingProfile: StateFlow<Boolean> = _isEditingProfile.asStateFlow()

    private val _autoSyncPromptEvent = MutableSharedFlow<Unit>()
    val autoSyncPromptEvent: SharedFlow<Unit> = _autoSyncPromptEvent.asSharedFlow()

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _vitalsFocusSection = MutableStateFlow<VitalFocusSection?>(null)
    val vitalsFocusSection: StateFlow<VitalFocusSection?> = _vitalsFocusSection.asStateFlow()

    private val _rangeMode = MutableStateFlow(RangeMode.WEEK)
    val rangeMode: StateFlow<RangeMode> = _rangeMode.asStateFlow()

    private val _anchorDate = MutableStateFlow(LocalDate.now())
    val anchorDate: StateFlow<LocalDate> = _anchorDate.asStateFlow()

    private val _customBounds = MutableStateFlow<DateRangeBounds?>(null)
    val customBounds: StateFlow<DateRangeBounds?> = _customBounds.asStateFlow()

    val currentBounds: StateFlow<DateRangeBounds> = combine(
        _rangeMode, _anchorDate, _customBounds
    ) { mode, anchor, custom ->
        HealthRepository.boundsFor(mode, anchor, custom)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        HealthRepository.boundsFor(RangeMode.WEEK, LocalDate.now(), null)
    )

    private val _hcAvailability = MutableStateFlow(repo.healthConnect.checkAvailability())
    val hcAvailability: StateFlow<HealthConnectAvailability> = _hcAvailability.asStateFlow()

    private val _grantedPermissions = MutableStateFlow<Set<String>>(emptySet())
    val grantedPermissions: StateFlow<Set<String>> = _grantedPermissions.asStateFlow()

    val requiredPermissions: Set<String> = repo.healthConnect.readPermissions
    val backgroundReadPermission: String = repo.healthConnect.backgroundReadPermission

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncResult = MutableStateFlow<SyncResult?>(null)
    val lastSyncResult: StateFlow<SyncResult?> = _lastSyncResult.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    val distinctSources: StateFlow<List<String>> = repo.distinctSources
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSyncLogs: StateFlow<List<SyncLogEntity>> = repo.recentSyncLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedBleDevices: StateFlow<List<BleDeviceEntity>> = repo.bleDevices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bleState: StateFlow<BleUiState> = bleRepo.state

    val archiveStats: StateFlow<ArchiveStats> = combine(
        repo.activityRowCount,
        repo.sleepRowCount,
        repo.vitalRowCount,
        repo.workoutRowCount,
        repo.earliestActivityDate
    ) { a, s, v, w, earliest ->
        ArchiveStats(a, s, v, w, earliest)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ArchiveStats())

    // ── Reactive Home State ───────────────────────────────────────────────────
    private val selectedSourceFlow = preferences.flatMapLatest { MutableStateFlow(it.selectedSource) }

    val homeState: StateFlow<HomeUiState> = selectedSourceFlow.flatMapLatest { source ->
        val today = LocalDate.now()
        val weekStart = today.minusDays(6)
        val weekBounds = DateRangeBounds(weekStart, today)
        combine(
            repo.observeActivities(weekBounds, source),
            repo.observeSleepSummaries(DateRangeBounds(today.minusDays(2), today), source),
            repo.observeVitals(DateRangeBounds(today.minusDays(2), today), source)
        ) { weekActs, sleeps, vitals ->
            val todayRows = weekActs.filter { it.dateIso == today.toString() }
            val todayTotals = HealthRepository.aggregateActivityTotals(todayRows)
            val latestSleep = sleeps.firstOrNull()
            val vitalMap = HealthRepository.summarizeVitals(vitals)
            val rhr = vitalMap[VitalType.RESTING_HR]?.latestValue
            val hrv = vitalMap[VitalType.HRV_RMSSD]?.latestValue
            val spo2 = vitalMap[VitalType.SPO2]?.latestValue
            val skinDelta = vitalMap[VitalType.SKIN_TEMP_DELTA]?.latestValue
            val bodyTemp = vitalMap[VitalType.BODY_TEMP]?.latestValue
            val tempVal = bodyTemp ?: skinDelta
            val tempIsDelta = bodyTemp == null && skinDelta != null

            val series = HealthRepository.buildActivitySeries(
                rows = weekActs,
                mode = RangeMode.WEEK,
                bounds = weekBounds,
                selector = { it.steps?.toDouble() }
            )
            val count = listOfNotNull(
                todayTotals.steps,
                todayTotals.distanceMeters,
                todayTotals.activeCaloriesKcal,
                latestSleep,
                rhr,
                hrv,
                spo2,
                tempVal
            ).size

            HomeUiState(
                today = today,
                todayActivity = todayTotals,
                latestSleep = latestSleep,
                latestRestingHr = rhr,
                latestHrv = hrv,
                latestSpO2 = spo2,
                latestTempCelsius = tempVal,
                latestTempIsDelta = tempIsDelta,
                weekStepsSeries = series,
                availableMetricsCount = count
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    // ── Reactive Activity Tab State ───────────────────────────────────────────
    val activityTabState: StateFlow<ActivityTabState> = combine(
        _rangeMode, currentBounds, selectedSourceFlow
    ) { mode, bounds, src -> Triple(mode, bounds, src) }
        .flatMapLatest { (mode, bounds, src) ->
            val prevBounds = HealthRepository.previousBounds(mode, bounds)
            combine(
                repo.observeActivities(bounds, src),
                repo.observeActivities(prevBounds, src),
                repo.observeWorkouts(bounds, src),
                repo.observeVitals(bounds, src)
            ) { rows, prevRows, workouts, vitals ->
                val totals = HealthRepository.aggregateActivityTotals(rows, workouts, vitals)
                val byDateSteps = rows.groupBy { it.dateIso }
                    .mapNotNull { (dateIso, list) ->
                        list.mapNotNull { it.steps }.maxOrNull()?.let { dateIso to it }
                    }
                val bestDay = byDateSteps.maxByOrNull { it.second }
                val avgSteps = if (byDateSteps.isNotEmpty()) byDateSteps.map { it.second }.average() else null
                val workoutCalValues = workouts.mapNotNull { it.activeCaloriesKcal }
                ActivityTabState(
                    totals = totals,
                    prevTotals = HealthRepository.aggregateActivityTotals(prevRows),
                    avgDailySteps = avgSteps,
                    bestDayDateIso = bestDay?.first,
                    bestDaySteps = bestDay?.second,
                    totalWorkoutMinutes = workouts.sumOf { it.durationMinutes },
                    totalWorkoutCaloriesKcal = if (workoutCalValues.isNotEmpty()) workoutCalValues.sum() else null,
                    stepsSeries = HealthRepository.buildActivitySeries(rows, mode, bounds) { it.steps?.toDouble() },
                    caloriesSeries = HealthRepository.buildActivitySeries(rows, mode, bounds) { it.activeCaloriesKcal },
                    distanceSeries = HealthRepository.buildActivitySeries(rows, mode, bounds) { it.distanceMeters },
                    rows = rows.sortedByDescending { it.dateIso },
                    workouts = workouts,
                    sportBreakdown = HealthRepository.computeSportsBreakdown(workouts)
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActivityTabState())

    // ── Reactive Sleep Tab State ──────────────────────────────────────────────
    val sleepTabState: StateFlow<SleepTabState> = combine(
        _rangeMode, currentBounds, selectedSourceFlow
    ) { mode, bounds, src -> Triple(mode, bounds, src) }
        .flatMapLatest { (mode, bounds, src) ->
            val prevBounds = HealthRepository.previousBounds(mode, bounds)
            val extendedVitalsBounds = DateRangeBounds(bounds.start.minusDays(1), bounds.end)
            combine(
                repo.observeSleepSummaries(bounds, src),
                repo.observeSleepSummaries(prevBounds, src),
                repo.observeVitals(extendedVitalsBounds, src),
                preferences
            ) { rawSessions, prevSessions, vitals, prefs ->
                val sessions = HealthRepository.enrichSleepSummaries(
                    sessions = rawSessions,
                    vitalSamples = vitals,
                    sleepGoalMinutes = prefs.sleepGoalMinutes
                )
                val avg = if (sessions.isNotEmpty()) sessions.map { it.totalMinutes }.average().toInt() else null
                val prevAvg = if (prevSessions.isNotEmpty()) prevSessions.map { it.totalMinutes }.average().toInt() else null
                val byDate = sessions.groupBy { it.dateIso }
                val series = if (mode == RangeMode.WEEK) {
                    (0..6).map { offset ->
                        val d = bounds.start.plusDays(offset.toLong())
                        val list = byDate[d.toString()].orEmpty()
                        MetricSeriesPoint(
                            key = d.toString(),
                            label = d.dayOfWeek.name.take(1),
                            subLabel = d.toString(),
                            value = if (list.isNotEmpty()) list.maxOf { it.totalMinutes }.toDouble() else null,
                            date = d
                        )
                    }
                } else {
                    sessions.reversed().map { s ->
                        MetricSeriesPoint(
                            key = s.sessionId,
                            label = s.dateIso.takeLast(2),
                            subLabel = s.dateIso,
                            value = s.totalMinutes.toDouble()
                        )
                    }
                }
                val scores = sessions.mapNotNull { it.sleepScore }
                val hrVals = sessions.mapNotNull { it.overnightVitals?.avgHeartRateBpm }
                val spo2Vals = sessions.mapNotNull { it.overnightVitals?.avgSpO2Percent }
                val hrvVals = sessions.mapNotNull { it.overnightVitals?.avgHrvMs }
                val skinTempVals = sessions.mapNotNull { it.overnightVitals?.avgSkinTempDeltaCelsius }
                val bodyTempVals = sessions.mapNotNull { it.overnightVitals?.avgBodyTempCelsius }
                val respVals = sessions.mapNotNull { it.overnightVitals?.avgRespiratoryRateBrpm }
                val debtMin = if (sessions.isNotEmpty()) {
                    sessions.sumOf { (prefs.sleepGoalMinutes - it.totalMinutes).coerceAtLeast(0) }
                } else null

                SleepTabState(
                    sessions = sessions,
                    latest = sessions.firstOrNull(),
                    avgDurationMinutes = avg,
                    prevAvgDurationMinutes = prevAvg,
                    durationSeries = series,
                    avgSleepScore = if (scores.isNotEmpty()) scores.average().roundToInt() else null,
                    stageBreakdown = HealthRepository.computeSleepBreakdown(sessions),
                    avgOvernightHrBpm = if (hrVals.isNotEmpty()) hrVals.average() else null,
                    avgOvernightSpO2 = if (spo2Vals.isNotEmpty()) spo2Vals.average() else null,
                    avgOvernightHrvMs = if (hrvVals.isNotEmpty()) hrvVals.average() else null,
                    avgOvernightTempDeltaC = if (skinTempVals.isNotEmpty()) skinTempVals.average() else null,
                    avgOvernightBodyTempC = if (bodyTempVals.isNotEmpty()) bodyTempVals.average() else null,
                    avgOvernightRespRateBrpm = if (respVals.isNotEmpty()) respVals.average() else null,
                    sleepDebtMinutes = debtMin
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SleepTabState())

    // ── Reactive Vitals Tab State ─────────────────────────────────────────────
    val vitalsTabState: StateFlow<VitalsTabState> = combine(
        currentBounds, selectedSourceFlow
    ) { bounds, src -> bounds to src }
        .flatMapLatest { (bounds, src) ->
            repo.observeVitals(bounds, src).combine(MutableStateFlow(Unit)) { samples, _ ->
                val summaries = HealthRepository.summarizeVitals(samples)
                fun toSeries(type: VitalType): List<MetricSeriesPoint> =
                    samples.filter { it.metricType == type.name }
                        .groupBy { it.dateIso }
                        .toSortedMap()
                        .map { (dateIso, dayList) ->
                            MetricSeriesPoint(
                                key = "${type.name}_$dateIso",
                                label = dateIso.takeLast(2),
                                subLabel = dateIso,
                                value = dayList.map { it.value }.average()
                            )
                        }
                val hrSamples = samples.filter { it.metricType == VitalType.HEART_RATE.name }
                val rhrSamples = samples.filter { it.metricType == VitalType.RESTING_HR.name }
                val avgHrv = summaries[VitalType.HRV_RMSSD]?.avgValue
                val avgRhr = summaries[VitalType.RESTING_HR]?.avgValue
                val hrvByDay = samples.filter { it.metricType == VitalType.HRV_RMSSD.name }.groupBy { it.dateIso }
                val rhrByDay = rhrSamples.groupBy { it.dateIso }
                val dayCount = java.time.temporal.ChronoUnit.DAYS.between(bounds.start, bounds.end).toInt()
                val stressSeries = if (dayCount in 0..13) {
                    (0..dayCount).map { offset ->
                        val d = bounds.start.plusDays(offset.toLong())
                        val iso = d.toString()
                        val dayHrv = hrvByDay[iso]?.map { it.value }?.average()
                        val dayRhr = rhrByDay[iso]?.map { it.value }?.average()
                        val score = ReadinessAnalyzer.computeDailyStressScore(dayHrv, avgHrv, dayRhr, avgRhr)
                        MetricSeriesPoint(
                            key = "stress_$iso",
                            label = d.dayOfWeek.getDisplayName(
                                java.time.format.TextStyle.NARROW,
                                java.util.Locale.getDefault()
                            ),
                            subLabel = iso,
                            value = score?.toDouble(),
                            date = d
                        )
                    }
                } else {
                    (hrvByDay.keys + rhrByDay.keys).toSortedSet().mapNotNull { iso ->
                        val dayHrv = hrvByDay[iso]?.map { it.value }?.average()
                        val dayRhr = rhrByDay[iso]?.map { it.value }?.average()
                        val score = ReadinessAnalyzer.computeDailyStressScore(dayHrv, avgHrv, dayRhr, avgRhr)
                        score?.let {
                            MetricSeriesPoint(
                                key = "stress_$iso",
                                label = iso.takeLast(2),
                                subLabel = iso,
                                value = it.toDouble()
                            )
                        }
                    }
                }
                VitalsTabState(
                    summaries = summaries,
                    heartRateSamples = hrSamples,
                    heartRate24h = HealthRepository.buildHeartRate24h(
                        hrSamples = hrSamples,
                        restingHrSamples = rhrSamples,
                        preferredDate = bounds.end
                    ),
                    stressSeries = stressSeries,
                    restingHrSeries = toSeries(VitalType.RESTING_HR),
                    hrvSeries = toSeries(VitalType.HRV_RMSSD),
                    spo2Series = toSeries(VitalType.SPO2),
                    tempSeries = toSeries(VitalType.BODY_TEMP).ifEmpty { toSeries(VitalType.SKIN_TEMP_DELTA) },
                    respiratorySeries = toSeries(VitalType.RESPIRATORY_RATE),
                    vo2MaxSeries = toSeries(VitalType.VO2_MAX)
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VitalsTabState())

    // ── Reactive Readiness & Bento Grid State (14-day rolling window) ─────────
    val readinessState: StateFlow<ReadinessDashboardState> = selectedSourceFlow.flatMapLatest { src ->
        val today = LocalDate.now()
        val window14d = DateRangeBounds(today.minusDays(13), today)
        val dataFlow = combine(
            repo.observeActivities(window14d, src),
            repo.observeSleepSummaries(window14d, src),
            repo.observeVitals(window14d, src),
            repo.observeWorkouts(window14d, src)
        ) { acts, sleeps, vitals, workouts ->
            arrayOf(acts, sleeps, vitals, workouts)
        }
        combine(preferences, profileMetrics, dataFlow) { prefs, metrics, arr ->
            @Suppress("UNCHECKED_CAST")
            val acts = arr[0] as List<DailyActivityEntity>
            @Suppress("UNCHECKED_CAST")
            val rawSleeps = arr[1] as List<SleepSummary>
            @Suppress("UNCHECKED_CAST")
            val vitals = arr[2] as List<VitalSampleEntity>
            @Suppress("UNCHECKED_CAST")
            val workouts = arr[3] as List<WorkoutSessionEntity>
            val enrichedSleeps = HealthRepository.enrichSleepSummaries(rawSleeps, vitals, prefs.sleepGoalMinutes)
            ReadinessAnalyzer.compute(
                today = today,
                profile = prefs.profile,
                profileMetrics = metrics,
                stepGoal = prefs.stepGoal,
                sleepGoalMinutes = prefs.sleepGoalMinutes,
                recentActivities = acts,
                recentSleeps = enrichedSleeps,
                recentVitals = vitals,
                recentWorkouts = workouts
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReadinessDashboardState())

    // ── Unified Pebble Qore 2 / Halo Capability Status ────────────────────────
    val capabilitySnapshot: StateFlow<PebbleCapabilitySnapshot> = combine(
        _permissionState,
        activityTabState,
        sleepTabState,
        vitalsTabState,
        readinessState,
        bleState
    ) { arr ->
        val perm = arr[0] as HealthPermissionState
        val act = arr[1] as ActivityTabState
        val sleep = arr[2] as SleepTabState
        val vitals = arr[3] as VitalsTabState
        val readiness = arr[4] as ReadinessDashboardState
        val ble = arr[5] as BleUiState
        PebbleCapabilityCatalog.evaluate(
            missingPermissionLabels = perm.missingForegroundLabels.toSet(),
            activityTotals = act.totals,
            latestSleep = sleep.latest,
            vitalSummaries = vitals.summaries,
            readiness = readiness,
            workoutCount = act.workouts.size,
            bleConnected = ble.connectionStatus == com.example.data.ble.BleConnectionStatus.CONNECTED
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PebbleCapabilitySnapshot())

    init {
        refreshHealthConnectStatus()
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun navigateToVitalSection(section: VitalFocusSection) {
        _vitalsFocusSection.value = section
        _selectedTab.value = AppTab.VITALS
    }

    fun clearVitalFocusSection() {
        _vitalsFocusSection.value = null
    }

    fun selectRangeMode(mode: RangeMode) {
        _rangeMode.value = mode
    }

    fun shiftPeriod(forward: Boolean) {
        val step = if (forward) 1L else -1L
        _anchorDate.value = when (_rangeMode.value) {
            RangeMode.DAY -> _anchorDate.value.plusDays(step)
            RangeMode.WEEK -> _anchorDate.value.plusWeeks(step)
            RangeMode.MONTH -> _anchorDate.value.plusMonths(step)
            RangeMode.YEAR -> _anchorDate.value.plusYears(step)
            RangeMode.CUSTOM -> _anchorDate.value
        }
    }

    fun setCustomRange(start: LocalDate, end: LocalDate) {
        val (s, e) = if (start.isAfter(end)) end to start else start to end
        _customBounds.value = DateRangeBounds(s, e)
        _rangeMode.value = RangeMode.CUSTOM
    }

    fun refreshHealthConnectStatus() {
        viewModelScope.launch {
            val state = repo.healthConnect.getPermissionState()
            _permissionState.value = state
            _hcAvailability.value = state.availability
            _grantedPermissions.value = state.grantedPermissions.filter { it != backgroundReadPermission }.toSet()
            reconcileBackgroundSchedule(state)
        }
    }

    private fun reconcileBackgroundSchedule(state: HealthPermissionState) {
        val prefs = preferences.value
        if (prefs.backgroundSyncEnabled && state.backgroundReadGranted && state.hasAnyForeground) {
            syncScheduler.schedulePeriodicSync(prefs.syncIntervalHours)
        } else if (!prefs.backgroundSyncEnabled || !state.backgroundReadGranted) {
            syncScheduler.cancelPeriodicSync()
        }
    }

    fun onHealthPermissionsResult(granted: Set<String>) {
        viewModelScope.launch {
            val state = repo.healthConnect.getPermissionState()
            _permissionState.value = state
            _hcAvailability.value = state.availability
            _grantedPermissions.value = state.grantedPermissions.filter { it != backgroundReadPermission }.toSet()
            if (state.hasAnyForeground) {
                triggerSync(daysBack = 30L, originLabel = "Manual")
            } else if (granted.isEmpty()) {
                _snackbarEvents.emit("Health Connect access was not granted.")
            }
        }
    }

    fun onBackgroundPermissionResult(granted: Set<String>) {
        viewModelScope.launch {
            val state = repo.healthConnect.getPermissionState()
            _permissionState.value = state
            if (granted.contains(backgroundReadPermission) || state.backgroundReadGranted) {
                prefsRepo.setBackgroundSyncEnabled(true)
                syncScheduler.schedulePeriodicSync(preferences.value.syncIntervalHours)
                _snackbarEvents.emit("Background sync enabled (every ${preferences.value.syncIntervalHours}h).")
            } else {
                prefsRepo.setBackgroundSyncEnabled(false)
                syncScheduler.cancelPeriodicSync()
                _snackbarEvents.emit("Background read permission was not granted.")
            }
        }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (!enabled) {
                prefsRepo.setBackgroundSyncEnabled(false)
                syncScheduler.cancelPeriodicSync()
                _snackbarEvents.emit("Background sync paused.")
                return@launch
            }
            val state = repo.healthConnect.getPermissionState()
            _permissionState.value = state
            when {
                state.availability != HealthConnectAvailability.AVAILABLE -> {
                    _snackbarEvents.emit("Install or update Health Connect first.")
                }
                !state.hasAnyForeground -> {
                    _snackbarEvents.emit("Grant foreground Health Connect permissions first.")
                }
                !state.backgroundReadSupported -> {
                    _snackbarEvents.emit("Background read is not supported by this Health Connect version.")
                }
                !state.backgroundReadGranted -> {
                    _requestBackgroundPermissionEvent.emit(Unit)
                }
                else -> {
                    prefsRepo.setBackgroundSyncEnabled(true)
                    syncScheduler.schedulePeriodicSync(preferences.value.syncIntervalHours)
                    _snackbarEvents.emit("Background sync scheduled every ${preferences.value.syncIntervalHours}h.")
                }
            }
        }
    }

    fun setSyncIntervalHours(hours: Int) {
        viewModelScope.launch {
            val clamped = hours.coerceIn(1, 24)
            prefsRepo.setSyncIntervalHours(clamped)
            if (preferences.value.backgroundSyncEnabled && _permissionState.value.backgroundReadGranted) {
                syncScheduler.schedulePeriodicSync(clamped)
                _snackbarEvents.emit("Background sync updated to every ${clamped}h.")
            }
        }
    }

    fun triggerBackgroundSyncNow() {
        syncScheduler.enqueueOneTimeSync(daysBack = 7L)
        viewModelScope.launch {
            _snackbarEvents.emit("Queued background sync worker for workouts & daily summaries.")
        }
    }

    fun triggerSync(daysBack: Long = 30L, originLabel: String = "Manual") {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val result = repo.syncFromHealthConnect(daysBack, originLabel)
                _lastSyncResult.value = result
                val state = repo.healthConnect.getPermissionState()
                _permissionState.value = state
                _hcAvailability.value = state.availability
                _grantedPermissions.value = state.grantedPermissions.filter { it != backgroundReadPermission }.toSet()
                com.example.widget.QoreWidgetUpdater.updateAllAsync(container.application)
                _snackbarEvents.emit(result.message)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun openWorkoutDetail(workout: WorkoutSessionEntity) {
        val initialPace = HealthRepository.formatWorkoutPaceOrSpeed(
            exerciseLabel = workout.exerciseLabel,
            durationMinutes = workout.durationMinutes,
            distanceMeters = workout.distanceMeters,
            unitSystem = preferences.value.unitSystem
        )
        _selectedWorkoutDetail.value = WorkoutDetailState(
            workout = workout,
            paceOrSpeed = initialPace,
            isLoading = true
        )
        viewModelScope.launch {
            val samples = repo.getHeartRateForWorkout(
                startMillis = workout.startEpochMillis,
                endMillis = workout.endEpochMillis,
                source = workout.sourcePackage
            ).ifEmpty {
                // Fall back to any HR source overlapping this exact workout session window
                repo.getHeartRateForWorkout(
                    startMillis = workout.startEpochMillis,
                    endMillis = workout.endEpochMillis,
                    source = null
                )
            }
            val bpmList = samples.map { it.value }
            val zones = HealthRepository.computeHrZonePercentages(
                hrBpmValues = bpmList,
                zones = profileMetrics.value.hrZones
            )
            _selectedWorkoutDetail.value = WorkoutDetailState(
                workout = workout,
                hrBpmValues = bpmList,
                zoneShares = zones,
                paceOrSpeed = initialPace,
                isLoading = false
            )
        }
    }

    fun closeWorkoutDetail() {
        _selectedWorkoutDetail.value = null
    }

    fun setNotificationsEnabled(enabled: Boolean, hasPermission: Boolean) {
        viewModelScope.launch {
            if (!enabled) {
                prefsRepo.setNotificationsEnabled(false)
                _snackbarEvents.emit("Notifications paused.")
            } else if (!hasPermission) {
                _requestNotificationPermissionEvent.emit(Unit)
            } else {
                prefsRepo.setNotificationsEnabled(true)
                _snackbarEvents.emit("Local notifications enabled.")
            }
        }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        viewModelScope.launch {
            prefsRepo.setNotificationsEnabled(granted)
            _snackbarEvents.emit(
                if (granted) "Notifications enabled for sync & daily goals."
                else "Notification permission was denied."
            )
        }
    }

    fun setNotifyGoalReached(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyGoalReached(enabled) }
    }

    fun setNotifyBackgroundSync(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyBackgroundSync(enabled) }
    }

    fun checkAndNotifyGoalReached(context: android.content.Context) {
        viewModelScope.launch {
            val prefs = preferences.value
            if (!prefs.notificationsEnabled || !prefs.notifyGoalReached) return@launch
            val todayIso = LocalDate.now().toString()
            if (prefs.lastStepGoalNotifiedDateIso == todayIso) return@launch
            val steps = repo.getTodayStepCount(todayIso, prefs.selectedSource) ?: return@launch
            if (steps >= prefs.stepGoal) {
                com.example.data.notifications.QoreNotificationHelper.postStepGoalReached(context, steps, prefs.stepGoal)
                prefsRepo.setLastStepGoalNotifiedDateIso(todayIso)
            }
        }
    }

    fun openEditProfile() {
        _isEditingProfile.value = true
    }

    fun closeEditProfile() {
        _isEditingProfile.value = false
    }

    fun saveUserProfile(
        profile: UserProfile,
        unitSystem: UnitSystem,
        recommendedStepGoal: Int,
        recommendedSleepMinutes: Int,
        isFirstTimeOnboarding: Boolean
    ) {
        viewModelScope.launch {
            prefsRepo.saveProfile(
                profile = profile,
                stepGoal = recommendedStepGoal,
                sleepGoalMinutes = recommendedSleepMinutes,
                unitSystem = unitSystem
            )
            _isEditingProfile.value = false
            com.example.widget.QoreWidgetUpdater.updateAllAsync(container.application)
            if (isFirstTimeOnboarding) {
                _autoSyncPromptEvent.emit(Unit)
            } else {
                _snackbarEvents.emit("Profile updated & targets recalibrated.")
                if (_grantedPermissions.value.isNotEmpty()) {
                    triggerSync(daysBack = 30L)
                }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setUnitSystem(unitSystem: UnitSystem) {
        viewModelScope.launch {
            prefsRepo.setUnitSystem(unitSystem)
            com.example.widget.QoreWidgetUpdater.updateAllAsync(container.application)
        }
    }

    fun setSourceFilter(packageName: String?) {
        viewModelScope.launch {
            prefsRepo.setSelectedSource(packageName)
            com.example.widget.QoreWidgetUpdater.updateAllAsync(container.application)
        }
    }

    fun adjustStepGoal(delta: Int) {
        viewModelScope.launch {
            prefsRepo.setStepGoal(preferences.value.stepGoal + delta)
            com.example.widget.QoreWidgetUpdater.updateAllAsync(container.application)
        }
    }

    fun adjustSleepGoal(deltaMinutes: Int) {
        viewModelScope.launch {
            prefsRepo.setSleepGoalMinutes(preferences.value.sleepGoalMinutes + deltaMinutes)
            com.example.widget.QoreWidgetUpdater.updateAllAsync(container.application)
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            runCatching { exportRepo.exportToCsv(uri) }
                .onSuccess { _snackbarEvents.emit("Exported ${it.recordCount} record(s) to CSV.") }
                .onFailure { _snackbarEvents.emit("CSV export failed: ${it.localizedMessage}") }
        }
    }

    fun exportJson(uri: Uri) {
        viewModelScope.launch {
            runCatching { exportRepo.exportToJson(uri) }
                .onSuccess { _snackbarEvents.emit("Exported ${it.recordCount} record(s) to JSON.") }
                .onFailure { _snackbarEvents.emit("JSON export failed: ${it.localizedMessage}") }
        }
    }

    fun clearLocalArchive() {
        viewModelScope.launch {
            repo.clearAllHealthArchive()
            com.example.widget.QoreWidgetUpdater.updateAllAsync(container.application)
            _snackbarEvents.emit("Local health archive cleared.")
        }
    }

    // BLE actions
    fun refreshKnownBleDevices() = bleRepo.refreshKnownDevices()
    fun startBleScan() = bleRepo.startScan()
    fun stopBleScan() = bleRepo.stopScan()
    fun connectBleDevice(device: ScannedBleDevice) = bleRepo.connectTo(device)
    fun connectBleByAddress(address: String) = bleRepo.connectByAddress(address)
    fun disconnectBleDevice() = bleRepo.disconnect()

    override fun onCleared() {
        bleRepo.stopScan()
        bleRepo.disconnect()
        super.onCleared()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return QoreViewModel(container) as T
        }
    }
}
