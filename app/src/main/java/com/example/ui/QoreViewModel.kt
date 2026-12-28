package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.ai.AiCoachAskResult
import com.example.data.ai.AiCoachBriefing
import com.example.data.ai.AiCoachConfigUiState
import com.example.data.ai.AiCoachConnectionStatus
import com.example.data.ai.AiCoachCopy
import com.example.data.ai.AiCoachFeedback
import com.example.data.ai.AiCoachGenerationResult
import com.example.data.ai.AiCoachReply
import com.example.data.ai.AiCoachStatus
import com.example.data.ai.AiCoachUiState
import com.example.data.ai.ApiKeyProvider
import com.example.data.ai.ApiKeyReadResult
import com.example.data.ai.ApiKeyStorageStatus
import com.example.data.ai.ApiKeyValidationResult
import com.example.data.ai.OpenRouterCoachService
import com.example.data.ai.SecretSanitizer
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
import com.example.data.model.OvernightVital7DayTrend
import com.example.data.model.PebbleCapabilityCatalog
import com.example.data.model.PebbleCapabilitySnapshot
import com.example.data.model.ProfileAnalyzer
import com.example.data.model.ProfileMetrics
import com.example.data.model.RangeMode
import com.example.data.model.ReadinessAnalyzer
import com.example.data.model.ReadinessDashboardState
import com.example.data.model.SleepOvernightAnalyzer
import com.example.data.model.SleepStageBreakdown
import com.example.data.model.SleepSummary
import com.example.data.model.SportModeSummary
import com.example.data.model.SyncResult
import com.example.data.model.UnitSystem
import com.example.data.model.VitalDetailAnalyzer
import com.example.data.model.VitalDetailMetric
import com.example.data.model.VitalDetailUiState
import com.example.data.model.VitalFocusSection
import com.example.data.model.VitalSummary
import com.example.data.model.VitalType
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.UserProfile
import com.example.data.repository.ArchiveStats
import com.example.data.repository.HealthRepository
import com.example.data.model.SportModeSpec
import com.example.data.sports.ActiveSportSessionState
import com.example.data.sports.SportsSessionTracker
import com.example.data.update.AUTO_UPDATE_INTERVAL_MILLIS
import com.example.data.update.ApkVerificationResult
import com.example.data.update.DEFAULT_UPDATES_REPO_SLUG
import com.example.data.update.GithubUpdateHelper
import com.example.data.update.UpdateInstallEvent
import com.example.data.update.UpdateInstallReceiver
import com.example.data.update.UpdateStage
import com.example.data.update.UpdateUiState
import com.example.ui.components.SleepTrendMath
import com.example.ui.components.WeeklySleepTrendPoint
import com.example.ui.theme.ThemeMode
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val today: LocalDate = LocalDate.now(),
    val todayActivity: ActivityTotals = ActivityTotals(),
    val latestSleep: SleepSummary? = null,
    val latestRestingHr: Double? = null,
    val isRestingHrFromSleep: Boolean = false,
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
    val weeklyTrendPoints: List<WeeklySleepTrendPoint> = emptyList(),
    val avgSleepScore: Int? = null,
    val stageBreakdown: SleepStageBreakdown = SleepStageBreakdown(),
    val avgOvernightHrBpm: Double? = null,
    val avgOvernightSpO2: Double? = null,
    val avgOvernightHrvMs: Double? = null,
    val avgOvernightTempDeltaC: Double? = null,
    val avgOvernightBodyTempC: Double? = null,
    val avgOvernightRespRateBrpm: Double? = null,
    val sleepDebtMinutes: Int? = null,
    val weeklyVitalTrends: List<OvernightVital7DayTrend> = emptyList()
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
    val vo2MaxSeries: List<MetricSeriesPoint> = emptyList(),
    val floorsSeries: List<MetricSeriesPoint> = emptyList(),
    val weightSeries: List<MetricSeriesPoint> = emptyList(),
    val bodyFatSeries: List<MetricSeriesPoint> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class QoreViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.healthRepository
    private val prefsRepo = container.preferences
    private val syncScheduler = container.healthSyncScheduler
    val bleRepo = container.bleRepository
    val sportsTracker: SportsSessionTracker = container.sportsTracker
    private val exportRepo = container.exportRepository
    private val updateRepo = container.githubUpdateRepository
    private val aiCoachService = container.aiCoachService
    private val aiCoachHistory = container.aiCoachHistoryRepository

    val activeSportSession: StateFlow<ActiveSportSessionState> = sportsTracker.state

    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _launchActivityIntentEvent = MutableSharedFlow<Intent>()
    val launchActivityIntentEvent: SharedFlow<Intent> = _launchActivityIntentEvent.asSharedFlow()

    private var updateDownloadJob: Job? = null

    val backgroundSyncStatus: StateFlow<BackgroundSyncStatus> = syncScheduler.periodicStatus
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BackgroundSyncStatus())

    private val _permissionState = MutableStateFlow(HealthPermissionState(availability = HealthConnectAvailability.UNAVAILABLE))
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

    private data class AiCoachRuntimeState(
        val isRefreshing: Boolean = false,
        val isAsking: Boolean = false,
        val activeReply: AiCoachReply? = null,
        val activeSessionId: String? = null,
        val askError: String? = null,
        val overrideStatus: AiCoachStatus? = null,
        val statusMessage: String? = null
    )

    private val aiKeyProvider: ApiKeyProvider = container.aiCoachApiKeyProvider
    private val _aiCoachRuntime = MutableStateFlow(AiCoachRuntimeState())
    private val _isAiCoachExpanded = MutableStateFlow(false)
    val isAiCoachExpanded: StateFlow<Boolean> = _isAiCoachExpanded.asStateFlow()
    private var hasShownEntryCoachToast = false

    private data class AiCoachConfigRuntimeState(
        val revision: Int = 0,
        val saveRevision: Int = 0,
        val isTesting: Boolean = false,
        val lastStatus: AiCoachConnectionStatus? = null,
        val statusDetail: String? = null,
        val errorMessage: String? = null,
        val infoMessage: String? = null
    )

    private val _aiCoachConfigRuntime = MutableStateFlow(AiCoachConfigRuntimeState())
    private val _showAiCoachConsentDialog = MutableStateFlow(false)
    val showAiCoachConsentDialog: StateFlow<Boolean> = _showAiCoachConsentDialog.asStateFlow()
    private var pendingAiCoachAction: (() -> Unit)? = null

    val aiCoachConfigState: StateFlow<AiCoachConfigUiState> = combine(
        preferences,
        _aiCoachConfigRuntime
    ) { prefs, runtime ->
        val storageStatus = aiKeyProvider.getStorageStatus()
        val persistedVerified = prefs.aiCoachKeyStatus
            ?.let { raw -> runCatching { AiCoachConnectionStatus.valueOf(raw) }.getOrNull() }
        val resolvedConnection = when {
            runtime.isTesting -> AiCoachConnectionStatus.TESTING
            storageStatus == ApiKeyStorageStatus.NOT_CONFIGURED -> AiCoachConnectionStatus.NOT_CONFIGURED
            storageStatus == ApiKeyStorageStatus.CORRUPTED -> AiCoachConnectionStatus.CONFIGURATION_ERROR
            runtime.lastStatus != null -> runtime.lastStatus
            persistedVerified == AiCoachConnectionStatus.CONNECTED -> AiCoachConnectionStatus.CONNECTED
            persistedVerified == AiCoachConnectionStatus.INVALID_API_KEY -> AiCoachConnectionStatus.INVALID_API_KEY
            else -> AiCoachConnectionStatus.UNTESTED
        }
        val corruptedDetail = if (storageStatus == ApiKeyStorageStatus.CORRUPTED) {
            (aiKeyProvider.readKey() as? ApiKeyReadResult.Corrupted)?.reason
                ?: "Saved API key could not be decrypted. Please re-enter your OpenRouter API key."
        } else null
        AiCoachConfigUiState(
            storageStatus = storageStatus,
            connectionStatus = resolvedConnection,
            statusDetail = runtime.statusDetail ?: corruptedDetail,
            isTesting = runtime.isTesting,
            consentAccepted = prefs.aiCoachConsentAccepted,
            consentUpdatedMillis = prefs.aiCoachConsentUpdatedMillis,
            errorMessage = runtime.errorMessage,
            infoMessage = runtime.infoMessage,
            saveRevision = runtime.saveRevision
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AiCoachConfigUiState(storageStatus = aiKeyProvider.getStorageStatus())
    )

    val aiCoachState: StateFlow<AiCoachUiState> = combine(
        preferences,
        _aiCoachRuntime,
        aiCoachHistory.sessions,
        _aiCoachConfigRuntime
    ) { prefs, runtime, sessions, _ ->
        val cached = AiCoachBriefing.fromJson(prefs.aiCoachBriefingJson)
        val storageStatus = aiKeyProvider.getStorageStatus()
        val keyConfigured = storageStatus == ApiKeyStorageStatus.CONFIGURED
        val resolvedStatus = when {
            runtime.isRefreshing && cached == null -> AiCoachStatus.LOADING
            runtime.overrideStatus != null && cached == null -> runtime.overrideStatus
            cached != null -> AiCoachStatus.READY
            storageStatus == ApiKeyStorageStatus.CORRUPTED -> AiCoachStatus.KEY_ERROR
            !keyConfigured -> AiCoachStatus.MISSING_API_KEY
            !prefs.aiCoachConsentAccepted -> AiCoachStatus.CONSENT_REQUIRED
            else -> AiCoachStatus.IDLE
        }
        val resolvedMessage = runtime.statusMessage ?: when (resolvedStatus) {
            AiCoachStatus.MISSING_API_KEY -> AiCoachCopy.MISSING_API_KEY_MESSAGE
            AiCoachStatus.CONSENT_REQUIRED -> "Review & allow OpenRouter data sharing before using AI Coach."
            AiCoachStatus.KEY_ERROR ->
                (aiKeyProvider.readKey() as? ApiKeyReadResult.Corrupted)?.reason
                    ?: "Saved API key could not be decrypted. Please re-enter it in AI Coach Settings."
            else -> null
        }
        val activeSession = runtime.activeSessionId?.let { id -> sessions.firstOrNull { it.id == id } }
        AiCoachUiState(
            status = resolvedStatus,
            briefing = cached,
            statusMessage = resolvedMessage,
            isRefreshing = runtime.isRefreshing,
            isAsking = runtime.isAsking,
            activeReply = runtime.activeReply,
            askError = runtime.askError,
            isApiKeyConfigured = keyConfigured,
            consentAccepted = prefs.aiCoachConsentAccepted,
            activeSessionId = activeSession?.id,
            activeMessages = activeSession?.messages.orEmpty(),
            chatSessions = sessions
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AiCoachUiState(isApiKeyConfigured = aiCoachService.isApiKeyConfigured())
    )

    private val _isEditingProfile = MutableStateFlow(false)
    val isEditingProfile: StateFlow<Boolean> = _isEditingProfile.asStateFlow()

    private val _isBlePairingOpen = MutableStateFlow(false)
    val isBlePairingOpen: StateFlow<Boolean> = _isBlePairingOpen.asStateFlow()

    private val _autoSyncPromptEvent = MutableSharedFlow<Unit>()
    val autoSyncPromptEvent: SharedFlow<Unit> = _autoSyncPromptEvent.asSharedFlow()

    private val _selectedTab = MutableStateFlow(AppTab.HOME)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _vitalsFocusSection = MutableStateFlow<VitalFocusSection?>(null)
    val vitalsFocusSection: StateFlow<VitalFocusSection?> = _vitalsFocusSection.asStateFlow()

    private val _selectedVitalDetail = MutableStateFlow<VitalDetailMetric?>(null)
    val selectedVitalDetail: StateFlow<VitalDetailMetric?> = _selectedVitalDetail.asStateFlow()

    private val _vitalDetailRangeMode = MutableStateFlow(RangeMode.WEEK)
    val vitalDetailRangeMode: StateFlow<RangeMode> = _vitalDetailRangeMode.asStateFlow()

    private val _vitalDetailAnchorDate = MutableStateFlow(LocalDate.now())
    val vitalDetailAnchorDate: StateFlow<LocalDate> = _vitalDetailAnchorDate.asStateFlow()

    private val _currentToday = MutableStateFlow(LocalDate.now())
    private val _isRefreshingHeartRate = MutableStateFlow(false)
    private val _lastHeartRateRefreshMillis = MutableStateFlow<Long?>(null)
    private var lastAutoHeartRateRefreshAtMs: Long = 0L

    private val _selectedDay = MutableStateFlow(LocalDate.now())
    val selectedDay: StateFlow<LocalDate> = _selectedDay.asStateFlow()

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

    private val _hcAvailability = MutableStateFlow(HealthConnectAvailability.UNAVAILABLE)
    val hcAvailability: StateFlow<HealthConnectAvailability> = _hcAvailability.asStateFlow()

    private val _grantedPermissions = MutableStateFlow<Set<String>>(emptySet())
    val grantedPermissions: StateFlow<Set<String>> = _grantedPermissions.asStateFlow()

    val requiredPermissions: Set<String> = repo.healthConnect.readPermissions
    val backgroundReadPermission: String = repo.healthConnect.backgroundReadPermission

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncStageLabel = MutableStateFlow<String?>(null)
    val syncStageLabel: StateFlow<String?> = _syncStageLabel.asStateFlow()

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
            val explicitRhr = vitalMap[VitalType.RESTING_HR]?.latestValue
            val sleepFallbackRhr = if (explicitRhr == null) {
                HealthRepository.computeSleepRestingHrFallback(vitals, latestSleep)
            } else null
            val rhr = explicitRhr ?: sleepFallbackRhr
            val isRhrFromSleep = explicitRhr == null && sleepFallbackRhr != null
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
                isRestingHrFromSleep = isRhrFromSleep,
                latestHrv = hrv,
                latestSpO2 = spo2,
                latestTempCelsius = tempVal,
                latestTempIsDelta = tempIsDelta,
                weekStepsSeries = series,
                availableMetricsCount = count
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    // ── Reactive Activity Tab State (Driven by CurvedDateStrip selectedDay) ───
    val activityTabState: StateFlow<ActivityTabState> = combine(
        _selectedDay, selectedSourceFlow
    ) { day, src -> day to src }
        .flatMapLatest { (day, src) ->
            val dayIso = day.toString()
            val dayBounds = DateRangeBounds(day, day)
            val prevDayBounds = DateRangeBounds(day.minusDays(1), day.minusDays(1))
            val trailingWeekBounds = DateRangeBounds(day.minusDays(6), day)
            combine(
                repo.observeActivities(trailingWeekBounds, src),
                repo.observeActivities(prevDayBounds, src),
                repo.observeWorkouts(dayBounds, src),
                repo.observeVitals(dayBounds, src)
            ) { weekRows, prevRows, workouts, vitals ->
                val dayRows = weekRows.filter { it.dateIso == dayIso }
                val totals = HealthRepository.aggregateActivityTotals(dayRows, workouts, vitals)
                val byDateSteps = weekRows.groupBy { it.dateIso }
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
                    stepsSeries = HealthRepository.buildActivitySeries(weekRows, RangeMode.WEEK, trailingWeekBounds) { it.steps?.toDouble() },
                    caloriesSeries = HealthRepository.buildActivitySeries(weekRows, RangeMode.WEEK, trailingWeekBounds) { it.activeCaloriesKcal },
                    distanceSeries = HealthRepository.buildActivitySeries(weekRows, RangeMode.WEEK, trailingWeekBounds) { it.distanceMeters },
                    rows = dayRows.sortedByDescending { it.dateIso },
                    workouts = workouts,
                    sportBreakdown = HealthRepository.computeSportsBreakdown(workouts)
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActivityTabState())

    // ── Reactive Sleep Tab State (Driven by CurvedDateStrip selectedDay) ──────
    val sleepTabState: StateFlow<SleepTabState> = combine(
        _selectedDay, selectedSourceFlow
    ) { day, src -> day to src }
        .flatMapLatest { (day, src) ->
            val dayIso = day.toString()
            val prevDayBounds = DateRangeBounds(day.minusDays(1), day.minusDays(1))
            val trailingWeekBounds = DateRangeBounds(day.minusDays(6), day)
            val extendedVitalsBounds = DateRangeBounds(day.minusDays(7), day)
            combine(
                repo.observeSleepSummaries(trailingWeekBounds, src),
                repo.observeSleepSummaries(prevDayBounds, src),
                repo.observeVitals(extendedVitalsBounds, src),
                preferences
            ) { weekRawSessions, prevSessions, vitals, prefs ->
                val dayRawSessions = weekRawSessions.filter { it.dateIso == dayIso }
                val sessions = HealthRepository.enrichSleepSummaries(
                    sessions = dayRawSessions,
                    vitalSamples = vitals,
                    sleepGoalMinutes = prefs.sleepGoalMinutes
                )
                val avg = if (sessions.isNotEmpty()) sessions.map { it.totalMinutes }.average().toInt() else null
                val prevAvg = if (prevSessions.isNotEmpty()) prevSessions.map { it.totalMinutes }.average().toInt() else null
                val byDateWeek = weekRawSessions.groupBy { it.dateIso }
                val series = (0..6).map { offset ->
                    val d = trailingWeekBounds.start.plusDays(offset.toLong())
                    val list = byDateWeek[d.toString()].orEmpty()
                    MetricSeriesPoint(
                        key = d.toString(),
                        label = d.dayOfWeek.name.take(1),
                        subLabel = d.toString(),
                        value = if (list.isNotEmpty()) list.maxOf { it.totalMinutes }.toDouble() else null,
                        date = d
                    )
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

                val weeklyTrend = SleepTrendMath.buildWeeklyPoints(
                    endDate = day,
                    sessions = weekRawSessions
                )

                val weeklyVitalTrends = SleepOvernightAnalyzer.buildWeeklyComparisonTrends(
                    endDate = day,
                    weekSessions = weekRawSessions,
                    weekVitals = vitals
                )

                SleepTabState(
                    sessions = sessions,
                    latest = sessions.firstOrNull(),
                    avgDurationMinutes = avg,
                    prevAvgDurationMinutes = prevAvg,
                    durationSeries = series,
                    weeklyTrendPoints = weeklyTrend,
                    avgSleepScore = if (scores.isNotEmpty()) scores.average().roundToInt() else null,
                    stageBreakdown = HealthRepository.computeSleepBreakdown(sessions),
                    avgOvernightHrBpm = if (hrVals.isNotEmpty()) hrVals.average() else null,
                    avgOvernightSpO2 = if (spo2Vals.isNotEmpty()) spo2Vals.average() else null,
                    avgOvernightHrvMs = if (hrvVals.isNotEmpty()) hrvVals.average() else null,
                    avgOvernightTempDeltaC = if (skinTempVals.isNotEmpty()) skinTempVals.average() else null,
                    avgOvernightBodyTempC = if (bodyTempVals.isNotEmpty()) bodyTempVals.average() else null,
                    avgOvernightRespRateBrpm = if (respVals.isNotEmpty()) respVals.average() else null,
                    sleepDebtMinutes = debtMin,
                    weeklyVitalTrends = weeklyVitalTrends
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
                        preferredDate = bounds.end,
                        allowFallbackToLatestDay = bounds.start != bounds.end,
                        minuteResolution = bounds.start == bounds.end,
                        today = LocalDate.now()
                    ),
                    stressSeries = stressSeries,
                    restingHrSeries = toSeries(VitalType.RESTING_HR),
                    hrvSeries = toSeries(VitalType.HRV_RMSSD),
                    spo2Series = toSeries(VitalType.SPO2),
                    tempSeries = toSeries(VitalType.BODY_TEMP).ifEmpty { toSeries(VitalType.SKIN_TEMP_DELTA) },
                    respiratorySeries = toSeries(VitalType.RESPIRATORY_RATE),
                    vo2MaxSeries = toSeries(VitalType.VO2_MAX),
                    floorsSeries = toSeries(VitalType.FLOORS_CLIMBED),
                    weightSeries = toSeries(VitalType.WEIGHT),
                    bodyFatSeries = toSeries(VitalType.BODY_FAT)
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VitalsTabState())

    private data class VitalDetailQuery(
        val metric: VitalDetailMetric?,
        val mode: RangeMode,
        val anchor: LocalDate,
        val source: String?,
        val unitSystem: UnitSystem,
        val today: LocalDate,
        val hcStatusMessage: String?,
        val isRefreshing: Boolean,
        val lastRefreshedMillis: Long?
    )

    // ── Reactive Drill-Down Vital Detail State (Day / Week / Month / Year + 7d + Donut) ───
    val vitalDetailState: StateFlow<VitalDetailUiState> = combine(
        combine(
            _selectedVitalDetail,
            _vitalDetailRangeMode,
            _vitalDetailAnchorDate,
            selectedSourceFlow,
            preferences.map { it.unitSystem }
        ) { metric, mode, anchor, src, unitSystem ->
            Triple(Triple(metric, mode, anchor), src, unitSystem)
        },
        combine(
            _currentToday,
            _permissionState,
            _isRefreshingHeartRate,
            _lastHeartRateRefreshMillis
        ) { today, permState, isRefreshing, lastRefreshed ->
            Pair(Pair(today, permState.heartRateStatusMessage()), Pair(isRefreshing, lastRefreshed))
        }
    ) { primary, meta ->
        val (metricModeAnchor, src, unitSystem) = primary
        val (metric, mode, anchor) = metricModeAnchor
        val (todayAndMsg, refreshInfo) = meta
        VitalDetailQuery(
            metric = metric,
            mode = mode,
            anchor = anchor,
            source = src,
            unitSystem = unitSystem,
            today = todayAndMsg.first,
            hcStatusMessage = todayAndMsg.second,
            isRefreshing = refreshInfo.first,
            lastRefreshedMillis = refreshInfo.second
        )
    }.flatMapLatest { q ->
        val metric = q.metric ?: return@flatMapLatest kotlinx.coroutines.flow.flowOf(VitalDetailUiState())
        val mode = q.mode
        val anchor = q.anchor
        val src = q.source
        val unitSystem = q.unitSystem
        val today = q.today
        val bounds = VitalDetailAnalyzer.boundsFor(mode, anchor)
        val last7Bounds = DateRangeBounds(today.minusDays(6), today)
        val refreshedLabel = q.lastRefreshedMillis?.let { ms ->
            java.time.Instant.ofEpochMilli(ms)
                .atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("h:mm:ss a", java.util.Locale.getDefault()))
        }

        when (metric) {
            VitalDetailMetric.HEART_RATE -> {
                val queryBounds = if (mode == RangeMode.DAY) {
                    // Pad by ±1 day so timezone/DST shifts never hide samples belonging to the local day window
                    DateRangeBounds(bounds.start.minusDays(1), bounds.end.plusDays(1))
                } else bounds
                combine(
                    repo.observeVitalsByType(VitalType.HEART_RATE, queryBounds, src),
                    repo.observeVitalsByType(VitalType.HEART_RATE, last7Bounds, src),
                    repo.observeVitalsByType(VitalType.RESTING_HR, queryBounds, src)
                ) { periodSamples, last7Samples, rhrSamples ->
                    VitalDetailAnalyzer.compute(
                        metric = metric,
                        rangeMode = mode,
                        bounds = bounds,
                        today = today,
                        periodSamples = periodSamples,
                        last7DaysSamples = last7Samples,
                        unitSystem = unitSystem,
                        restingHrSamples = rhrSamples,
                        hcStatusMessage = q.hcStatusMessage,
                        isRefreshing = q.isRefreshing,
                        lastRefreshedLabel = refreshedLabel
                    )
                }
            }
            VitalDetailMetric.STRESS -> combine(
                repo.observeVitalsByType(VitalType.HRV_RMSSD, bounds, src),
                repo.observeVitalsByType(VitalType.RESTING_HR, bounds, src),
                repo.observeVitalsByType(VitalType.HRV_RMSSD, last7Bounds, src),
                repo.observeVitalsByType(VitalType.RESTING_HR, last7Bounds, src)
            ) { hrvP, rhrP, hrv7, rhr7 ->
                VitalDetailAnalyzer.compute(
                    metric = metric,
                    rangeMode = mode,
                    bounds = bounds,
                    today = today,
                    periodSamples = VitalDetailAnalyzer.buildStressSamples(hrvP, rhrP),
                    last7DaysSamples = VitalDetailAnalyzer.buildStressSamples(hrv7, rhr7),
                    unitSystem = unitSystem
                )
            }
            VitalDetailMetric.TEMPERATURE -> combine(
                repo.observeVitalsByType(VitalType.BODY_TEMP, bounds, src),
                repo.observeVitalsByType(VitalType.SKIN_TEMP_DELTA, bounds, src),
                repo.observeVitalsByType(VitalType.BODY_TEMP, last7Bounds, src),
                repo.observeVitalsByType(VitalType.SKIN_TEMP_DELTA, last7Bounds, src)
            ) { bodyP, deltaP, body7, delta7 ->
                val useDelta = bodyP.isEmpty() && body7.isEmpty() && (deltaP.isNotEmpty() || delta7.isNotEmpty())
                VitalDetailAnalyzer.compute(
                    metric = metric,
                    rangeMode = mode,
                    bounds = bounds,
                    today = today,
                    periodSamples = if (useDelta) deltaP else bodyP,
                    last7DaysSamples = if (useDelta) delta7 else body7,
                    unitSystem = unitSystem,
                    isTemperatureDelta = useDelta
                )
            }
            else -> {
                val vitalType = metric.vitalType ?: VitalType.HRV_RMSSD
                combine(
                    repo.observeVitalsByType(vitalType, bounds, src),
                    repo.observeVitalsByType(vitalType, last7Bounds, src)
                ) { periodSamples, last7Samples ->
                    VitalDetailAnalyzer.compute(
                        metric = metric,
                        rangeMode = mode,
                        bounds = bounds,
                        today = today,
                        periodSamples = periodSamples,
                        last7DaysSamples = last7Samples,
                        unitSystem = unitSystem
                    )
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VitalDetailUiState())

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
        reconcilePendingAppUpdate()
        observeInstallEvents()
        observeSportsTelemetryInputs()
        viewModelScope.launch { aiCoachHistory.load() }
    }

    private fun observeSportsTelemetryInputs() {
        viewModelScope.launch {
            bleRepo.state.collect { ble ->
                sportsTracker.ingestBleTelemetry(ble)
            }
        }
        viewModelScope.launch {
            preferences.collect { prefs ->
                sportsTracker.updateProfileMetrics(
                    weightKg = prefs.profile.weightKg,
                    heightCm = prefs.profile.heightCm
                )
            }
        }
    }

    fun selectTab(tab: AppTab) {
        if (tab == AppTab.VITALS) {
            _selectedVitalDetail.value = null
        }
        _selectedTab.value = tab
    }

    fun navigateToVitalSection(section: VitalFocusSection) {
        when (section) {
            VitalFocusSection.HEART_RATE -> openVitalDetail(VitalDetailMetric.HEART_RATE)
            VitalFocusSection.STRESS -> openVitalDetail(VitalDetailMetric.STRESS)
            VitalFocusSection.HRV -> openVitalDetail(VitalDetailMetric.HRV_RMSSD)
            VitalFocusSection.VITALS -> {
                _selectedVitalDetail.value = null
                _vitalsFocusSection.value = VitalFocusSection.VITALS
                _selectedTab.value = AppTab.VITALS
            }
        }
    }

    fun clearVitalFocusSection() {
        _vitalsFocusSection.value = null
    }

    fun openVitalDetail(metric: VitalDetailMetric) {
        val today = LocalDate.now()
        _currentToday.value = today
        _selectedVitalDetail.value = metric
        _vitalDetailRangeMode.value = if (metric == VitalDetailMetric.HEART_RATE) RangeMode.DAY else RangeMode.WEEK
        _vitalDetailAnchorDate.value = today
        _selectedTab.value = AppTab.VITALS
        if (metric == VitalDetailMetric.HEART_RATE) {
            refreshTodayHeartRateIfEligible(originLabel = "HeartRateOpen", force = false)
        }
    }

    fun closeVitalDetail() {
        _selectedVitalDetail.value = null
    }

    fun selectVitalDetailRangeMode(mode: RangeMode) {
        val today = LocalDate.now()
        _currentToday.value = today
        _vitalDetailRangeMode.value = mode
        if (_vitalDetailAnchorDate.value.isAfter(today)) {
            _vitalDetailAnchorDate.value = today
        }
        if (_selectedVitalDetail.value == VitalDetailMetric.HEART_RATE &&
            mode == RangeMode.DAY &&
            _vitalDetailAnchorDate.value == today
        ) {
            refreshTodayHeartRateIfEligible(originLabel = "HeartRateDay", force = false)
        }
    }

    fun selectVitalDetailAnchorDate(date: LocalDate) {
        val today = LocalDate.now()
        _currentToday.value = today
        val clamped = if (date.isAfter(today)) today else date
        _vitalDetailAnchorDate.value = clamped
        if (_selectedVitalDetail.value == VitalDetailMetric.HEART_RATE &&
            _vitalDetailRangeMode.value == RangeMode.DAY &&
            clamped == today
        ) {
            refreshTodayHeartRateIfEligible(originLabel = "HeartRateToday", force = false)
        }
    }

    fun shiftVitalDetailPeriod(forward: Boolean) {
        val step = if (forward) 1L else -1L
        val current = _vitalDetailAnchorDate.value
        val next = when (_vitalDetailRangeMode.value) {
            RangeMode.DAY -> current.plusDays(step)
            RangeMode.WEEK -> current.plusWeeks(step)
            RangeMode.MONTH -> current.plusMonths(step)
            RangeMode.YEAR -> current.plusYears(step)
            RangeMode.CUSTOM -> current.plusWeeks(step)
        }
        val today = LocalDate.now()
        _currentToday.value = today
        _vitalDetailAnchorDate.value = if (forward && next.isAfter(today)) today else next
    }

    /**
     * Checks whether the calendar date rolled past midnight and refreshes today's heart rate
     * when the Heart Rate daily screen is active and viewing Today.
     */
    fun checkMidnightAndRefreshTodayHeartRate() {
        val today = LocalDate.now()
        val prevToday = _currentToday.value
        if (today != prevToday) {
            _currentToday.value = today
            if (_vitalDetailAnchorDate.value == prevToday && _selectedVitalDetail.value == VitalDetailMetric.HEART_RATE) {
                _vitalDetailAnchorDate.value = today
            }
        }
        refreshTodayHeartRateIfEligible(originLabel = "HeartRateResume", force = false)
    }

    /**
     * Lightweight, cooldown-gated Health Connect refresh for Today's heart rate readings.
     * Never runs for historical dates, never spawns background polling, and respects
     * Health Connect availability & HeartRateRecord permission state gracefully.
     */
    fun refreshTodayHeartRateIfEligible(
        originLabel: String = "HeartRateLive",
        force: Boolean = false
    ) {
        val today = LocalDate.now()
        _currentToday.value = today
        if (_selectedVitalDetail.value != VitalDetailMetric.HEART_RATE ||
            _vitalDetailRangeMode.value != RangeMode.DAY ||
            _vitalDetailAnchorDate.value != today
        ) {
            return
        }
        if (_isSyncing.value || _isRefreshingHeartRate.value) return

        val now = System.currentTimeMillis()
        if (!force && (now - lastAutoHeartRateRefreshAtMs) < 60_000L) {
            return
        }

        viewModelScope.launch {
            _isRefreshingHeartRate.value = true
            try {
                val state = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    repo.healthConnect.getPermissionState()
                }
                _permissionState.value = state
                _hcAvailability.value = state.availability
                _grantedPermissions.value = state.grantedPermissions.filter { it != backgroundReadPermission }.toSet()

                val statusMsg = state.heartRateStatusMessage()
                if (statusMsg != null) {
                    if (force) {
                        _snackbarEvents.emit(statusMsg)
                    }
                    return@launch
                }

                lastAutoHeartRateRefreshAtMs = System.currentTimeMillis()
                val result = repo.syncFromHealthConnect(daysBack = 1L, originLabel = originLabel)
                _lastSyncResult.value = result
                _lastHeartRateRefreshMillis.value = result.timestampMillis
                if (result.recordsSynced > 0) {
                    com.example.widget.QoreWidgetUpdater.updateAllAsync(container.application)
                }
                if (force && result.status == com.example.data.model.SyncStatus.ERROR) {
                    _snackbarEvents.emit(result.message)
                }
            } finally {
                _isRefreshingHeartRate.value = false
            }
        }
    }

    fun selectDay(date: LocalDate) {
        _selectedDay.value = date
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
            val state = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                repo.healthConnect.getPermissionState()
            }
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
                _syncStageLabel.value = "Syncing BLE & Health Connect…"
                val bleNote = runCatching { bleRepo.syncOnPullRefresh() }.getOrNull()
                if (!bleNote.isNullOrBlank()) {
                    _syncStageLabel.value = "BLE ($bleNote) · Health Connect…"
                }
                val result = repo.syncFromHealthConnect(daysBack, originLabel)
                _lastSyncResult.value = result
                val state = repo.healthConnect.getPermissionState()
                _permissionState.value = state
                _hcAvailability.value = state.availability
                _grantedPermissions.value = state.grantedPermissions.filter { it != backgroundReadPermission }.toSet()
                com.example.widget.QoreWidgetUpdater.updateAllAsync(container.application)
                val fullMsg = if (!bleNote.isNullOrBlank()) "${result.message} ($bleNote)" else result.message
                _snackbarEvents.emit(fullMsg)
                if (preferences.value.profile.onboardingCompleted) {
                    val coachTrigger = if (originLabel == "Launch") {
                        OpenRouterCoachService.TRIGGER_APP_OPEN
                    } else {
                        OpenRouterCoachService.TRIGGER_MANUAL
                    }
                    refreshAiCoach(trigger = coachTrigger, forceRefresh = false)
                }
            } finally {
                _isSyncing.value = false
                _syncStageLabel.value = null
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

    fun setNotifyAiCoach(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyAiCoach(enabled) }
    }

    fun saveAiCoachApiKey(rawKey: CharArray) {
        val copy = rawKey.copyOf()
        viewModelScope.launch {
            try {
                val res = aiKeyProvider.saveKey(copy)
                res.fold(
                    onSuccess = {
                        // Never mark a key Connected merely because it was saved
                        prefsRepo.setAiCoachKeyStatus(AiCoachConnectionStatus.UNTESTED.name)
                        _aiCoachConfigRuntime.value = AiCoachConfigRuntimeState(
                            revision = _aiCoachConfigRuntime.value.revision + 1,
                            saveRevision = _aiCoachConfigRuntime.value.saveRevision + 1,
                            isTesting = false,
                            lastStatus = AiCoachConnectionStatus.UNTESTED,
                            statusDetail = "Key encrypted and saved locally. Tap Test Connection to verify.",
                            errorMessage = null,
                            infoMessage = "API key saved securely."
                        )
                        _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                            overrideStatus = null,
                            statusMessage = null,
                            askError = null
                        )
                        _snackbarEvents.emit("OpenRouter API key saved securely on this device.")
                    },
                    onFailure = { err ->
                        val safeMsg = SecretSanitizer.sanitize(err.message, copy)
                            .ifBlank { "Unable to save API key." }
                        _aiCoachConfigRuntime.value = _aiCoachConfigRuntime.value.copy(
                            revision = _aiCoachConfigRuntime.value.revision + 1,
                            errorMessage = safeMsg,
                            infoMessage = null
                        )
                    }
                )
            } finally {
                java.util.Arrays.fill(copy, '\u0000')
            }
        }
    }

    fun removeAiCoachApiKey() {
        viewModelScope.launch {
            val res = aiKeyProvider.removeKey()
            res.fold(
                onSuccess = {
                    prefsRepo.setAiCoachKeyStatus(null)
                    _aiCoachConfigRuntime.value = AiCoachConfigRuntimeState(
                        revision = _aiCoachConfigRuntime.value.revision + 1,
                        isTesting = false,
                        lastStatus = AiCoachConnectionStatus.NOT_CONFIGURED,
                        statusDetail = AiCoachCopy.MISSING_API_KEY_MESSAGE,
                        errorMessage = null,
                        infoMessage = "API key removed. Your AI Coach history and health data remain intact."
                    )
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        overrideStatus = null,
                        statusMessage = null,
                        askError = null
                    )
                    _snackbarEvents.emit("API key removed. Local health records and chat history are preserved.")
                },
                onFailure = { err ->
                    _aiCoachConfigRuntime.value = _aiCoachConfigRuntime.value.copy(
                        revision = _aiCoachConfigRuntime.value.revision + 1,
                        errorMessage = SecretSanitizer.sanitize(err.message)
                            .ifBlank { "Could not remove saved API key." }
                    )
                }
            )
        }
    }

    fun testAiCoachConnection() {
        if (_aiCoachConfigRuntime.value.isTesting) return
        viewModelScope.launch {
            _aiCoachConfigRuntime.value = _aiCoachConfigRuntime.value.copy(
                isTesting = true,
                errorMessage = null,
                infoMessage = null,
                statusDetail = "Contacting OpenRouter to verify your key (no health data sent)…"
            )
            val result = aiCoachService.testConnection()
            when (result) {
                is ApiKeyValidationResult.Connected -> {
                    prefsRepo.setAiCoachKeyStatus(AiCoachConnectionStatus.CONNECTED.name)
                    _aiCoachConfigRuntime.value = _aiCoachConfigRuntime.value.copy(
                        revision = _aiCoachConfigRuntime.value.revision + 1,
                        isTesting = false,
                        lastStatus = AiCoachConnectionStatus.CONNECTED,
                        statusDetail = result.summary,
                        errorMessage = null,
                        infoMessage = null
                    )
                }
                is ApiKeyValidationResult.InvalidApiKey -> {
                    prefsRepo.setAiCoachKeyStatus(AiCoachConnectionStatus.INVALID_API_KEY.name)
                    _aiCoachConfigRuntime.value = _aiCoachConfigRuntime.value.copy(
                        revision = _aiCoachConfigRuntime.value.revision + 1,
                        isTesting = false,
                        lastStatus = AiCoachConnectionStatus.INVALID_API_KEY,
                        statusDetail = null,
                        errorMessage = result.message,
                        infoMessage = null
                    )
                }
                is ApiKeyValidationResult.InsufficientCreditsOrLimit -> {
                    prefsRepo.setAiCoachKeyStatus(AiCoachConnectionStatus.CONFIGURATION_ERROR.name)
                    _aiCoachConfigRuntime.value = _aiCoachConfigRuntime.value.copy(
                        revision = _aiCoachConfigRuntime.value.revision + 1,
                        isTesting = false,
                        lastStatus = AiCoachConnectionStatus.CONFIGURATION_ERROR,
                        statusDetail = null,
                        errorMessage = result.message,
                        infoMessage = null
                    )
                }
                is ApiKeyValidationResult.NetworkUnavailable -> {
                    _aiCoachConfigRuntime.value = _aiCoachConfigRuntime.value.copy(
                        revision = _aiCoachConfigRuntime.value.revision + 1,
                        isTesting = false,
                        lastStatus = AiCoachConnectionStatus.NETWORK_UNAVAILABLE,
                        statusDetail = null,
                        errorMessage = result.message,
                        infoMessage = null
                    )
                }
                is ApiKeyValidationResult.ServiceUnavailable -> {
                    _aiCoachConfigRuntime.value = _aiCoachConfigRuntime.value.copy(
                        revision = _aiCoachConfigRuntime.value.revision + 1,
                        isTesting = false,
                        lastStatus = AiCoachConnectionStatus.CONFIGURATION_ERROR,
                        statusDetail = null,
                        errorMessage = result.message,
                        infoMessage = null
                    )
                }
                is ApiKeyValidationResult.ConfigurationError -> {
                    prefsRepo.setAiCoachKeyStatus(AiCoachConnectionStatus.CONFIGURATION_ERROR.name)
                    _aiCoachConfigRuntime.value = _aiCoachConfigRuntime.value.copy(
                        revision = _aiCoachConfigRuntime.value.revision + 1,
                        isTesting = false,
                        lastStatus = AiCoachConnectionStatus.CONFIGURATION_ERROR,
                        statusDetail = null,
                        errorMessage = result.message,
                        infoMessage = null
                    )
                }
            }
        }
    }

    fun openAiCoachConsentDialog() {
        _showAiCoachConsentDialog.value = true
    }

    fun dismissAiCoachConsentDialog() {
        pendingAiCoachAction = null
        _showAiCoachConsentDialog.value = false
    }

    fun acceptAiCoachConsent() {
        viewModelScope.launch {
            prefsRepo.setAiCoachConsent(accepted = true)
            _showAiCoachConsentDialog.value = false
            _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                overrideStatus = null,
                statusMessage = null,
                askError = null
            )
            val action = pendingAiCoachAction
            pendingAiCoachAction = null
            action?.invoke()
        }
    }

    fun revokeAiCoachConsent() {
        pendingAiCoachAction = null
        _showAiCoachConsentDialog.value = false
        viewModelScope.launch {
            prefsRepo.setAiCoachConsent(accepted = false)
            _snackbarEvents.emit("AI Coach data sharing paused. Local history remains stored on this device.")
        }
    }

    fun refreshAiCoach(
        trigger: String = OpenRouterCoachService.TRIGGER_APP_OPEN,
        forceRefresh: Boolean = false
    ) {
        if (!preferences.value.profile.onboardingCompleted) return
        if (_aiCoachRuntime.value.isRefreshing) return
        viewModelScope.launch {
            val prev = _aiCoachRuntime.value
            _aiCoachRuntime.value = prev.copy(
                isRefreshing = true,
                askError = null,
                overrideStatus = AiCoachStatus.LOADING,
                statusMessage = "Analyzing vitals, sleep & food coaching…"
            )
            when (val res = aiCoachService.generateAndStoreBriefing(trigger = trigger, forceRefresh = forceRefresh)) {
                is AiCoachGenerationResult.Success -> {
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        isRefreshing = false,
                        activeReply = if (forceRefresh) null else _aiCoachRuntime.value.activeReply,
                        overrideStatus = AiCoachStatus.READY,
                        statusMessage = null
                    )
                    if (!hasShownEntryCoachToast || trigger == OpenRouterCoachService.TRIGGER_MANUAL) {
                        hasShownEntryCoachToast = true
                        val headline = res.briefing.headline.ifBlank { res.briefing.notificationMessage }
                        if (headline.isNotBlank()) {
                            _snackbarEvents.emit("${res.briefing.greeting}: $headline")
                        }
                    }
                }
                AiCoachGenerationResult.MissingApiKey -> {
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        isRefreshing = false,
                        overrideStatus = AiCoachStatus.MISSING_API_KEY,
                        statusMessage = AiCoachCopy.MISSING_API_KEY_MESSAGE
                    )
                }
                AiCoachGenerationResult.ConsentRequired -> {
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        isRefreshing = false,
                        overrideStatus = AiCoachStatus.CONSENT_REQUIRED,
                        statusMessage = "Review & allow OpenRouter data sharing before using AI Coach."
                    )
                    if (trigger == OpenRouterCoachService.TRIGGER_MANUAL) {
                        pendingAiCoachAction = {
                            refreshAiCoach(trigger = trigger, forceRefresh = forceRefresh)
                        }
                        _showAiCoachConsentDialog.value = true
                    }
                }
                is AiCoachGenerationResult.KeyError -> {
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        isRefreshing = false,
                        overrideStatus = AiCoachStatus.KEY_ERROR,
                        statusMessage = res.message
                    )
                    if (forceRefresh) {
                        _snackbarEvents.emit(res.message)
                    }
                }
                AiCoachGenerationResult.InsufficientData -> {
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        isRefreshing = false,
                        overrideStatus = AiCoachStatus.INSUFFICIENT_DATA,
                        statusMessage = "Sync steps, sleep, or vitals so AI Coach can personalize guidance."
                    )
                }
                is AiCoachGenerationResult.Error -> {
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        isRefreshing = false,
                        overrideStatus = AiCoachStatus.ERROR,
                        statusMessage = res.message
                    )
                    if (forceRefresh) {
                        _snackbarEvents.emit("AI Coach: ${res.message}")
                    }
                }
            }
        }
    }

    fun openAiCoachFullScreen() {
        _isAiCoachExpanded.value = true
    }

    fun closeAiCoachFullScreen() {
        _isAiCoachExpanded.value = false
    }

    fun startNewCoachChat() {
        _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
            activeSessionId = null,
            activeReply = null,
            askError = null
        )
    }

    fun selectCoachSession(sessionId: String) {
        val target = aiCoachHistory.sessions.value.firstOrNull { it.id == sessionId } ?: return
        val lastBot = target.messages.lastOrNull { !it.isUser }
        val lastUser = target.messages.lastOrNull { it.isUser }
        _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
            activeSessionId = target.id,
            activeReply = if (lastBot != null && lastUser != null) {
                AiCoachReply(
                    promptLabel = lastUser.promptLabel ?: "Coach reply",
                    question = lastUser.text,
                    answer = lastBot.text,
                    timestampMillis = lastBot.timestampMillis
                )
            } else null,
            askError = null
        )
    }

    fun deleteCoachSession(sessionId: String) {
        viewModelScope.launch {
            aiCoachHistory.deleteSession(sessionId)
            if (_aiCoachRuntime.value.activeSessionId == sessionId) {
                startNewCoachChat()
            }
        }
    }

    fun clearCoachHistory() {
        viewModelScope.launch {
            aiCoachHistory.clearAll()
            startNewCoachChat()
        }
    }

    fun setCoachMessageFeedback(messageId: String, feedback: AiCoachFeedback) {
        val sessionId = _aiCoachRuntime.value.activeSessionId ?: return
        val currentMsg = aiCoachHistory.sessions.value
            .firstOrNull { it.id == sessionId }
            ?.messages
            ?.firstOrNull { it.id == messageId }
        val toggled = if (currentMsg?.feedback == feedback) null else feedback
        viewModelScope.launch {
            aiCoachHistory.setMessageFeedback(sessionId, messageId, toggled)
        }
    }

    fun askAiCoach(question: String, promptLabel: String? = null) {
        val clean = question.trim()
        if (clean.isEmpty() || _aiCoachRuntime.value.isAsking) return
        viewModelScope.launch {
            val activeId = _aiCoachRuntime.value.activeSessionId
            val existingHistory = activeId?.let { id ->
                aiCoachHistory.sessions.value.firstOrNull { it.id == id }?.messages
            }.orEmpty()

            _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                isAsking = true,
                askError = null
            )
            when (val res = aiCoachService.askCoach(
                question = clean,
                promptLabel = promptLabel,
                conversationHistory = existingHistory
            )) {
                is AiCoachAskResult.Success -> {
                    if (com.example.data.ai.isInvalidAssistantText(res.reply.answer)) {
                        _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                            isAsking = false,
                            askError = "OpenRouter returned an empty response. Please try again."
                        )
                    } else {
                        val savedSession = aiCoachHistory.appendExchange(
                            sessionId = activeId,
                            userText = clean,
                            promptLabel = promptLabel,
                            assistantText = res.reply.answer,
                            timestampMillis = res.reply.timestampMillis
                        )
                        _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                            isAsking = false,
                            activeSessionId = savedSession.id,
                            activeReply = res.reply,
                            askError = null
                        )
                    }
                }
                AiCoachAskResult.MissingApiKey -> {
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        isAsking = false,
                        askError = AiCoachCopy.MISSING_API_KEY_MESSAGE
                    )
                }
                AiCoachAskResult.ConsentRequired -> {
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        isAsking = false,
                        askError = "Allow OpenRouter data sharing to continue."
                    )
                    pendingAiCoachAction = {
                        askAiCoach(question = clean, promptLabel = promptLabel)
                    }
                    _showAiCoachConsentDialog.value = true
                }
                is AiCoachAskResult.KeyError -> {
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        isAsking = false,
                        askError = res.message
                    )
                }
                is AiCoachAskResult.Error -> {
                    _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
                        isAsking = false,
                        askError = res.message
                    )
                }
            }
        }
    }

    fun clearAiCoachReply() {
        _aiCoachRuntime.value = _aiCoachRuntime.value.copy(
            activeReply = null,
            askError = null
        )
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

    // ── Production OTA Updater (Public Manifest + SHA-256 + Cert Verification) ─
    private fun observeInstallEvents() {
        viewModelScope.launch {
            UpdateInstallReceiver.events.collect { event ->
                when (event) {
                    is UpdateInstallEvent.UserConfirmationRequired -> {
                        _updateState.value = _updateState.value.copy(
                            stage = UpdateStage.INSTALLING,
                            showDialog = true,
                            statusNote = "Confirm installation in Android dialog…"
                        )
                        _launchActivityIntentEvent.emit(event.confirmIntent)
                    }

                    UpdateInstallEvent.Success -> {
                        val tag = _updateState.value.release?.tagName
                        if (!tag.isNullOrBlank()) {
                            prefsRepo.markInstalledRelease(tag)
                        }
                        updateRepo.cleanupCachedApks()
                        _updateState.value = _updateState.value.copy(
                            stage = UpdateStage.INSTALLED,
                            downloadedApkPath = null,
                            statusNote = "Updated to ${tag ?: "latest version"}",
                            errorMessage = null
                        )
                        _snackbarEvents.emit("QorePulse updated successfully.")
                    }

                    is UpdateInstallEvent.Failure -> {
                        _updateState.value = _updateState.value.copy(
                            stage = UpdateStage.ERROR,
                            showDialog = true,
                            errorMessage = event.message,
                            statusNote = "Installation did not complete"
                        )
                    }
                }
            }
        }
    }

    private fun reconcilePendingAppUpdate() {
        viewModelScope.launch {
            val prefs = prefsRepo.preferences.first()
            val pendingTag = prefs.pendingInstallTag
            val startedMs = prefs.pendingInstallStartedMillis
            val (installedCode, installedName, appUpdatedAt) =
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    updateRepo.cleanupCachedApks()
                    Triple(
                        updateRepo.getInstalledVersionCode(),
                        updateRepo.getInstalledVersionName(),
                        if (!pendingTag.isNullOrBlank() && startedMs != null) {
                            updateRepo.getAppLastUpdateTimeMillis()
                        } else {
                            0L
                        }
                    )
                }
            if (!pendingTag.isNullOrBlank() && startedMs != null) {
                if (appUpdatedAt >= startedMs) {
                    prefsRepo.markInstalledRelease(pendingTag)
                } else if (System.currentTimeMillis() - startedMs > 24L * 60L * 60L * 1000L) {
                    prefsRepo.setPendingInstall(null, null)
                }
            }
            _updateState.value = _updateState.value.copy(
                repoSlug = prefs.githubRepoSlug.ifBlank { DEFAULT_UPDATES_REPO_SLUG },
                installedVersionCode = installedCode,
                installedVersionName = installedName
            )
        }
    }

    fun saveGithubRepoSlug(rawInput: String) {
        viewModelScope.launch {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) {
                prefsRepo.setGithubRepoSlug(DEFAULT_UPDATES_REPO_SLUG)
                val (installedCode, installedName) =
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        updateRepo.getInstalledVersionCode() to updateRepo.getInstalledVersionName()
                    }
                _updateState.value = UpdateUiState(
                    repoSlug = DEFAULT_UPDATES_REPO_SLUG,
                    installedVersionCode = installedCode,
                    installedVersionName = installedName,
                    statusNote = "Reset to $DEFAULT_UPDATES_REPO_SLUG"
                )
                _snackbarEvents.emit("Reset update source to $DEFAULT_UPDATES_REPO_SLUG.")
                return@launch
            }
            val normalized = GithubUpdateHelper.normalizeRepoSlug(trimmed)
            if (normalized == null) {
                _snackbarEvents.emit("Enter a valid GitHub repo (e.g. Gonerishith/QorePulse).")
                return@launch
            }
            prefsRepo.setGithubRepoSlug(normalized)
            _updateState.value = _updateState.value.copy(
                repoSlug = normalized,
                statusNote = "Saved $normalized",
                errorMessage = null
            )
            checkForUpdates(manual = true)
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoCheckUpdates(enabled)
        }
    }

    fun checkForUpdates(manual: Boolean) {
        val currentStage = _updateState.value.stage
        if (currentStage == UpdateStage.CHECKING ||
            currentStage == UpdateStage.DOWNLOADING ||
            currentStage == UpdateStage.VERIFYING ||
            currentStage == UpdateStage.INSTALLING
        ) {
            if (manual && currentStage != UpdateStage.CHECKING) {
                _updateState.value = _updateState.value.copy(showDialog = true)
            }
            return
        }
        viewModelScope.launch {
            val prefs = prefsRepo.preferences.first()
            val (installedCode, installedName) =
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    updateRepo.getInstalledVersionCode() to updateRepo.getInstalledVersionName()
                }
            val slug = GithubUpdateHelper.normalizeRepoSlug(prefs.githubRepoSlug)
                ?: DEFAULT_UPDATES_REPO_SLUG

            _updateState.value = _updateState.value.copy(
                stage = UpdateStage.CHECKING,
                errorMessage = null,
                statusNote = "Checking for updates…",
                repoSlug = slug,
                installedVersionCode = installedCode,
                installedVersionName = installedName
            )

            updateRepo.fetchLatestRelease(slug)
                .onSuccess { release ->
                    prefsRepo.setLastUpdateCheckMillis(System.currentTimeMillis())
                    val appUpdatedAt = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        updateRepo.getAppLastUpdateTimeMillis()
                    }
                    val available = GithubUpdateHelper.isUpdateAvailable(
                        release = release,
                        appLastUpdateTimeMillis = appUpdatedAt,
                        installedTag = prefs.installedReleaseTag,
                        skippedTag = prefs.skippedReleaseTag,
                        ignoreSkipped = manual,
                        installedVersionCode = installedCode
                    )
                    if (available) {
                        _updateState.value = UpdateUiState(
                            stage = UpdateStage.AVAILABLE,
                            release = release,
                            showDialog = true,
                            statusNote = "Update ready: ${release.title}",
                            repoSlug = slug,
                            installedVersionCode = installedCode,
                            installedVersionName = installedName
                        )
                    } else {
                        val upToDateLabel = "Up to date (v$installedName)"
                        _updateState.value = UpdateUiState(
                            stage = UpdateStage.IDLE,
                            release = null,
                            showDialog = false,
                            statusNote = upToDateLabel,
                            repoSlug = slug,
                            installedVersionCode = installedCode,
                            installedVersionName = installedName
                        )
                        if (manual) {
                            _snackbarEvents.emit("You're on the latest version (v$installedName).")
                        }
                    }
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Unable to reach update server."
                    _updateState.value = _updateState.value.copy(
                        stage = UpdateStage.IDLE,
                        statusNote = msg,
                        errorMessage = msg,
                        repoSlug = slug
                    )
                    if (manual) {
                        _snackbarEvents.emit(msg)
                    }
                }
        }
    }

    fun openUpdateDialog() {
        if (_updateState.value.release != null) {
            _updateState.value = _updateState.value.copy(showDialog = true)
        }
    }

    fun dismissUpdateDialog(skipRelease: Boolean) {
        val rel = _updateState.value.release
        if (rel?.mandatory == true) return
        if (skipRelease && rel != null) {
            viewModelScope.launch {
                prefsRepo.setSkippedReleaseTag(rel.tagName)
            }
            _updateState.value = UpdateUiState(
                stage = UpdateStage.IDLE,
                release = null,
                showDialog = false,
                statusNote = "Skipped ${rel.tagName}",
                repoSlug = _updateState.value.repoSlug,
                installedVersionCode = _updateState.value.installedVersionCode,
                installedVersionName = _updateState.value.installedVersionName
            )
        } else {
            _updateState.value = _updateState.value.copy(showDialog = false)
        }
    }

    fun startUpdateDownload() {
        val rel = _updateState.value.release ?: return
        if (_updateState.value.stage == UpdateStage.DOWNLOADING ||
            _updateState.value.stage == UpdateStage.VERIFYING
        ) return

        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _updateState.value = _updateState.value.copy(
                stage = UpdateStage.DOWNLOADING,
                showDialog = true,
                downloadProgress = 0f,
                downloadedBytes = 0L,
                totalBytes = rel.apkSizeBytes,
                errorMessage = null,
                verificationNote = null
            )

            updateRepo.downloadApk(rel) { downloaded, total ->
                val progress = if (total > 0L) {
                    (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                } else 0f
                _updateState.value = _updateState.value.copy(
                    downloadProgress = progress,
                    downloadedBytes = downloaded,
                    totalBytes = total
                )
            }.onSuccess { apkFile ->
                _updateState.value = _updateState.value.copy(
                    stage = UpdateStage.VERIFYING,
                    downloadProgress = 1f,
                    statusNote = "Verifying SHA-256 checksum & signing certificate…"
                )

                when (val verification = updateRepo.verifyDownloadedApk(
                    apkFile = apkFile,
                    expectedSha256 = rel.sha256,
                    expectedMinVersionCode = rel.versionCode
                )) {
                    is ApkVerificationResult.Invalid -> {
                        _updateState.value = _updateState.value.copy(
                            stage = UpdateStage.ERROR,
                            downloadedApkPath = null,
                            errorMessage = verification.reason,
                            statusNote = "Update verification failed"
                        )
                    }

                    is ApkVerificationResult.Valid -> {
                        prefsRepo.setPendingInstall(rel.tagName, System.currentTimeMillis())
                        val shortHash = verification.sha256Hex.take(12)
                        if (updateRepo.canRequestPackageInstalls()) {
                            _updateState.value = _updateState.value.copy(
                                stage = UpdateStage.READY_TO_INSTALL,
                                downloadedApkPath = apkFile.absolutePath,
                                verificationNote = "Verified SHA-256 ($shortHash…) & signing certificate",
                                statusNote = "Ready to install ${rel.tagName}"
                            )
                            launchVerifiedInstaller(apkFile)
                        } else {
                            _updateState.value = _updateState.value.copy(
                                stage = UpdateStage.PERMISSION_REQUIRED,
                                downloadedApkPath = apkFile.absolutePath,
                                verificationNote = "Verified SHA-256 ($shortHash…) & signing certificate",
                                statusNote = "Grant install permission to finish"
                            )
                        }
                    }
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _updateState.value = _updateState.value.copy(
                    stage = UpdateStage.ERROR,
                    errorMessage = err.localizedMessage ?: "Failed to download update APK."
                )
            }
        }
    }

    private suspend fun launchVerifiedInstaller(apkFile: File) {
        _updateState.value = _updateState.value.copy(
            stage = UpdateStage.INSTALLING,
            statusNote = "Opening Android installer confirmation…"
        )
        updateRepo.commitPackageInstallerSession(apkFile)
            .onFailure {
                // Graceful fallback to FileProvider ACTION_VIEW installer
                runCatching {
                    _launchActivityIntentEvent.emit(updateRepo.createInstallIntent(apkFile))
                }.onFailure { err ->
                    _updateState.value = _updateState.value.copy(
                        stage = UpdateStage.ERROR,
                        errorMessage = err.localizedMessage ?: "Unable to start Android package installer."
                    )
                }
            }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        updateRepo.cleanupCachedApks()
        _updateState.value = _updateState.value.copy(
            stage = UpdateStage.AVAILABLE,
            downloadProgress = 0f,
            downloadedBytes = 0L,
            verificationNote = null,
            showDialog = _updateState.value.release?.mandatory == true
        )
    }

    fun requestUnknownSourcesPermission() {
        viewModelScope.launch {
            _launchActivityIntentEvent.emit(updateRepo.createUnknownSourcesSettingsIntent())
        }
    }

    fun launchDownloadedApkInstall() {
        val path = _updateState.value.downloadedApkPath
        val file = path?.let { File(it) }
        if (file == null || !file.exists()) {
            _updateState.value = _updateState.value.copy(
                stage = UpdateStage.AVAILABLE,
                downloadedApkPath = null,
                errorMessage = null
            )
            startUpdateDownload()
            return
        }
        if (updateRepo.canRequestPackageInstalls()) {
            viewModelScope.launch {
                launchVerifiedInstaller(file)
            }
        } else {
            _updateState.value = _updateState.value.copy(stage = UpdateStage.PERMISSION_REQUIRED)
        }
    }

    fun onAppResumedForUpdate() {
        val state = _updateState.value
        if (state.stage == UpdateStage.PERMISSION_REQUIRED && updateRepo.canRequestPackageInstalls()) {
            val path = state.downloadedApkPath
            val file = path?.let { File(it) }
            if (file != null && file.exists()) {
                _updateState.value = state.copy(
                    stage = UpdateStage.READY_TO_INSTALL,
                    statusNote = "Ready to install"
                )
                viewModelScope.launch {
                    launchVerifiedInstaller(file)
                }
                return
            }
        }

        // Foreground interval check (every 6 hours) without spamming active dialogs
        if (state.stage == UpdateStage.IDLE && !state.showDialog) {
            viewModelScope.launch {
                val prefs = prefsRepo.preferences.first()
                if (!prefs.profile.onboardingCompleted || !prefs.autoCheckUpdates) return@launch
                val lastCheck = prefs.lastUpdateCheckMillis ?: 0L
                val now = System.currentTimeMillis()
                if (now - lastCheck >= AUTO_UPDATE_INTERVAL_MILLIS) {
                    checkForUpdates(manual = false)
                }
            }
        }
    }

    // BLE pairing screen & telemetry stream actions
    fun openBlePairingScreen() {
        bleRepo.refreshAdapterState()
        _isBlePairingOpen.value = true
    }

    fun closeBlePairingScreen() {
        bleRepo.stopScan()
        _isBlePairingOpen.value = false
    }

    fun refreshKnownBleDevices() = bleRepo.refreshKnownDevices()
    fun startBleScan() = bleRepo.startScan()
    fun stopBleScan() = bleRepo.stopScan()
    fun pairAndConnectBleDevice(device: ScannedBleDevice) = bleRepo.pairAndConnect(device)
    fun connectBleDevice(device: ScannedBleDevice) = bleRepo.connectTo(device)
    fun connectBleByAddress(address: String) = bleRepo.connectByAddress(address)
    fun disconnectBleDevice() = bleRepo.disconnect()
    fun refreshBleGatt() = bleRepo.refreshActiveGatt()
    fun toggleBleStreamPaused() = bleRepo.setStreamingPaused(!bleState.value.isStreamingPaused)
    fun toggleBleArchiveRecording() = bleRepo.setRecordingToArchive(!bleState.value.isRecordingToArchive)

    // ── Sports Mode Live Tracking ─────────────────────────────────────────────
    fun startSportSession(mode: SportModeSpec) {
        val profile = preferences.value.profile
        sportsTracker.startSession(
            mode = mode,
            weightKg = profile.weightKg,
            heightCm = profile.heightCm
        )
    }

    fun pauseSportSession() = sportsTracker.pauseSession()
    fun resumeSportSession() = sportsTracker.resumeSession()
    fun incrementSportJump() = sportsTracker.incrementManualJump(1L)
    fun onSportsPermissionsUpdated() = sportsTracker.onPermissionsUpdated()

    fun finishAndSaveSportSession() {
        val entity = sportsTracker.finishAndBuildEntity() ?: return
        viewModelScope.launch {
            runCatching {
                repo.saveTrackedWorkout(entity)
                _snackbarEvents.emit("Saved ${entity.exerciseLabel} session (${entity.durationMinutes}m).")
            }.onFailure { err ->
                _snackbarEvents.emit(err.localizedMessage ?: "Could not save workout session.")
            }
        }
    }

    fun discardSportSession() {
        sportsTracker.discardSession()
        viewModelScope.launch {
            _snackbarEvents.emit("Workout discarded.")
        }
    }

    override fun onCleared() {
        updateDownloadJob?.cancel()
        sportsTracker.dispose()
        bleRepo.dispose()
        super.onCleared()
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return QoreViewModel(container) as T
        }
    }
}
