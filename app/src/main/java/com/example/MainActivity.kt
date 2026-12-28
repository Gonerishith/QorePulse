package com.example

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppTab
import com.example.data.model.HealthConnectAvailability
import com.example.data.notifications.QoreNotificationHelper
import com.example.data.sports.SportSessionStatus
import com.example.ui.QoreViewModel
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.FloatingPillNavBar
import com.example.ui.components.QorePullToRefreshIndicator
import com.example.ui.components.WorkoutDetailSheet
import com.example.ui.components.rememberQoreHaptics
import com.example.ui.screens.ActivityScreen
import com.example.ui.screens.AiCoachFullScreen
import com.example.ui.screens.BlePairingScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.SleepScreen
import com.example.ui.screens.SportsScreen
import com.example.ui.screens.VitalDetailScreen
import com.example.ui.screens.VitalsScreen
import com.example.ui.theme.QorePulseTheme
import com.example.ui.theme.QoreTheme
import java.time.Instant
import java.time.ZoneOffset

class MainActivity : ComponentActivity() {

    private val viewModel: QoreViewModel by viewModels {
        QoreViewModel.Factory((application as QorePulseApp).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleWidgetIntent(intent)
        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            QorePulseTheme(themeMode = prefs.themeMode) {
                QorePulseRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: android.content.Intent?) {
        val tabName = intent?.getStringExtra(com.example.widget.QoreWidgetUpdater.EXTRA_START_TAB)
        if (!tabName.isNullOrBlank()) {
            runCatching { com.example.data.model.AppTab.valueOf(tabName) }
                .getOrNull()
                ?.let { viewModel.selectTab(it) }
        }
        if (intent?.getBooleanExtra(com.example.widget.QoreWidgetUpdater.EXTRA_TRIGGER_SYNC, false) == true) {
            viewModel.triggerSync(daysBack = 30L, originLabel = "Widget")
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshHealthConnectStatus()
        viewModel.checkMidnightAndRefreshTodayHeartRate()
        viewModel.bleRepo.refreshAdapterState()
        viewModel.onAppResumedForUpdate()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QorePulseRoot(viewModel: QoreViewModel) {
    val context = LocalContext.current
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()

    val preferencesLoaded by viewModel.preferencesLoaded.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val profileMetrics by viewModel.profileMetrics.collectAsStateWithLifecycle()
    val isEditingProfile by viewModel.isEditingProfile.collectAsStateWithLifecycle()
    val isBlePairingOpen by viewModel.isBlePairingOpen.collectAsStateWithLifecycle()

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedDay by viewModel.selectedDay.collectAsStateWithLifecycle()
    val rangeMode by viewModel.rangeMode.collectAsStateWithLifecycle()
    val bounds by viewModel.currentBounds.collectAsStateWithLifecycle()
    val hcAvailability by viewModel.hcAvailability.collectAsStateWithLifecycle()
    val permissionState by viewModel.permissionState.collectAsStateWithLifecycle()
    val backgroundSyncStatus by viewModel.backgroundSyncStatus.collectAsStateWithLifecycle()
    val grantedPerms by viewModel.grantedPermissions.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val syncStageLabel by viewModel.syncStageLabel.collectAsStateWithLifecycle()
    val distinctSources by viewModel.distinctSources.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentSyncLogs.collectAsStateWithLifecycle()
    val bleState by viewModel.bleState.collectAsStateWithLifecycle()
    val archiveStats by viewModel.archiveStats.collectAsStateWithLifecycle()

    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val activityState by viewModel.activityTabState.collectAsStateWithLifecycle()
    val readinessState by viewModel.readinessState.collectAsStateWithLifecycle()
    val sleepState by viewModel.sleepTabState.collectAsStateWithLifecycle()
    val vitalsState by viewModel.vitalsTabState.collectAsStateWithLifecycle()
    val vitalsFocusSection by viewModel.vitalsFocusSection.collectAsStateWithLifecycle()
    val selectedVitalDetail by viewModel.selectedVitalDetail.collectAsStateWithLifecycle()
    val vitalDetailState by viewModel.vitalDetailState.collectAsStateWithLifecycle()
    val selectedWorkoutDetail by viewModel.selectedWorkoutDetail.collectAsStateWithLifecycle()
    val activeSportSession by viewModel.activeSportSession.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val aiCoachState by viewModel.aiCoachState.collectAsStateWithLifecycle()
    val aiCoachConfigState by viewModel.aiCoachConfigState.collectAsStateWithLifecycle()
    val showAiCoachConsentDialog by viewModel.showAiCoachConsentDialog.collectAsStateWithLifecycle()
    val isAiCoachExpanded by viewModel.isAiCoachExpanded.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showCustomDateDialog by remember { mutableStateOf(false) }
    var didAutoSyncOnLaunch by remember { mutableStateOf(false) }
    var didAutoCheckUpdates by remember { mutableStateOf(false) }
    var notificationsGranted by remember {
        mutableStateOf(QoreNotificationHelper.hasNotificationPermission(context))
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.launchActivityIntentEvent.collect { targetIntent ->
            runCatching { context.startActivity(targetIntent) }
                .onFailure { err ->
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Unable to open installer.")
                }
        }
    }

    // Re-check POST_NOTIFICATIONS and connected/paired BLE devices when opening Devices tab
    LaunchedEffect(selectedTab) {
        notificationsGranted = QoreNotificationHelper.hasNotificationPermission(context)
        if (selectedTab == AppTab.DEVICES) {
            viewModel.refreshKnownBleDevices()
        }
    }

    // Trigger deduplicated step goal notification when synced today steps hit goal
    LaunchedEffect(
        homeState.todayActivity.steps,
        prefs.notificationsEnabled,
        prefs.notifyGoalReached,
        prefs.stepGoal
    ) {
        if (prefs.notificationsEnabled && prefs.notifyGoalReached && notificationsGranted) {
            viewModel.checkAndNotifyGoalReached(context)
        }
    }

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        viewModel.onHealthPermissionsResult(granted)
    }

    val hcBackgroundPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        viewModel.onBackgroundPermissionResult(granted)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted || QoreNotificationHelper.hasNotificationPermission(context)
        viewModel.onNotificationPermissionResult(notificationsGranted)
    }

    LaunchedEffect(Unit) {
        viewModel.requestBackgroundPermissionEvent.collect {
            if (hcAvailability == HealthConnectAvailability.AVAILABLE) {
                hcBackgroundPermissionLauncher.launch(setOf(viewModel.backgroundReadPermission))
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.requestNotificationPermissionEvent.collect {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                notificationsGranted = true
                viewModel.onNotificationPermissionResult(true)
            }
        }
    }

    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            viewModel.refreshKnownBleDevices()
            viewModel.startBleScan()
        } else {
            viewModel.bleRepo.stopScan()
        }
    }

    val sportsSensorPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onSportsPermissionsUpdated()
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.bleRepo.refreshAdapterState()
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { viewModel.exportCsv(it) } }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportJson(it) } }

    fun requestHealthPermissions() {
        if (hcAvailability == HealthConnectAvailability.AVAILABLE) {
            hcPermissionLauncher.launch(viewModel.requiredPermissions)
        } else {
            runCatching {
                context.startActivity(
                    (context.applicationContext as QorePulseApp)
                        .container.healthConnectManager.createPlayStoreInstallIntent()
                )
            }
        }
    }

    // Automatically request Health Connect sync right after first-time onboarding completes
    LaunchedEffect(Unit) {
        viewModel.autoSyncPromptEvent.collect {
            if (hcAvailability == HealthConnectAvailability.AVAILABLE) {
                if (grantedPerms.isNotEmpty()) {
                    viewModel.triggerSync(daysBack = 30L)
                } else {
                    hcPermissionLauncher.launch(viewModel.requiredPermissions)
                }
            }
        }
    }

    // Automatically sync on app launch once profile exists & permissions are already granted
    LaunchedEffect(preferencesLoaded, prefs.profile.onboardingCompleted, grantedPerms) {
        if (!didAutoSyncOnLaunch &&
            preferencesLoaded &&
            prefs.profile.onboardingCompleted &&
            grantedPerms.isNotEmpty()
        ) {
            didAutoSyncOnLaunch = true
            viewModel.triggerSync(daysBack = 30L, originLabel = "Launch")
        }
    }

    // Automatically check GitHub Releases for a newer APK build on launch
    LaunchedEffect(preferencesLoaded, prefs.profile.onboardingCompleted, prefs.autoCheckUpdates, prefs.githubRepoSlug) {
        if (!didAutoCheckUpdates &&
            preferencesLoaded &&
            prefs.profile.onboardingCompleted &&
            prefs.autoCheckUpdates &&
            prefs.githubRepoSlug.isNotBlank()
        ) {
            didAutoCheckUpdates = true
            viewModel.checkForUpdates(manual = false)
        }
    }

    // Refresh AI Health & Nutrition Coach when entering the app if today's briefing is missing or stale
    var didTriggerAppOpenCoach by remember { mutableStateOf(false) }
    LaunchedEffect(preferencesLoaded, prefs.profile.onboardingCompleted) {
        if (!didTriggerAppOpenCoach && preferencesLoaded && prefs.profile.onboardingCompleted) {
            didTriggerAppOpenCoach = true
            viewModel.refreshAiCoach(
                trigger = com.example.data.ai.OpenRouterCoachService.TRIGGER_APP_OPEN,
                forceRefresh = false
            )
        }
    }

    fun startBleScanWithPermissions() {
        if (viewModel.bleRepo.hasBlePermissions()) {
            viewModel.startBleScan()
        } else {
            blePermissionLauncher.launch(viewModel.bleRepo.requiredPermissions())
        }
    }

    // Wait briefly until DataStore resolves so returning users never flash onboarding
    if (!preferencesLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(c.canvas),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = c.ink, strokeWidth = 2.5.dp)
        }
        return
    }

    // First-time user onboarding gate OR Edit Profile screen
    if (!prefs.profile.onboardingCompleted || isEditingProfile) {
        BackHandler(enabled = isEditingProfile) {
            viewModel.closeEditProfile()
        }
        ProfileSetupScreen(
            initialProfile = prefs.profile,
            initialUnitSystem = prefs.unitSystem,
            isEditingExisting = isEditingProfile,
            onSave = { savedProfile, unitSys, recSteps, recSleep ->
                viewModel.saveUserProfile(
                    profile = savedProfile,
                    unitSystem = unitSys,
                    recommendedStepGoal = recSteps,
                    recommendedSleepMinutes = recSleep,
                    isFirstTimeOnboarding = !prefs.profile.onboardingCompleted
                )
            },
            onCancel = if (isEditingProfile) ({ viewModel.closeEditProfile() }) else null
        )
        return
    }

    if (isBlePairingOpen) {
        BackHandler {
            viewModel.closeBlePairingScreen()
        }
        BlePairingScreen(
            bleState = bleState,
            hasBlePermissions = viewModel.bleRepo.hasBlePermissions(),
            unitSystem = prefs.unitSystem,
            onBack = { viewModel.closeBlePairingScreen() },
            onRequestEnableBluetooth = {
                runCatching {
                    enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                }.onFailure {
                    runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                }
            },
            onOpenBluetoothSettings = {
                runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            },
            onRequestPermissions = {
                blePermissionLauncher.launch(viewModel.bleRepo.requiredPermissions())
            },
            onToggleScan = {
                if (bleState.isScanning) viewModel.stopBleScan() else startBleScanWithPermissions()
            },
            onRefreshKnown = {
                if (viewModel.bleRepo.hasBlePermissions()) {
                    viewModel.refreshKnownBleDevices()
                } else {
                    blePermissionLauncher.launch(viewModel.bleRepo.requiredPermissions())
                }
            },
            onPairAndConnect = { device ->
                if (viewModel.bleRepo.hasBlePermissions()) {
                    viewModel.pairAndConnectBleDevice(device)
                } else {
                    blePermissionLauncher.launch(viewModel.bleRepo.requiredPermissions())
                }
            },
            onConnect = { device ->
                if (viewModel.bleRepo.hasBlePermissions()) {
                    viewModel.connectBleDevice(device)
                } else {
                    blePermissionLauncher.launch(viewModel.bleRepo.requiredPermissions())
                }
            },
            onConnectByAddress = { addr ->
                if (viewModel.bleRepo.hasBlePermissions()) {
                    viewModel.connectBleByAddress(addr)
                } else {
                    blePermissionLauncher.launch(viewModel.bleRepo.requiredPermissions())
                }
            },
            onDisconnect = { viewModel.disconnectBleDevice() },
            onTogglePauseStream = { viewModel.toggleBleStreamPaused() },
            onToggleRecordStream = { viewModel.toggleBleArchiveRecording() },
            onRefreshGatt = { viewModel.refreshBleGatt() }
        )
        return
    }

    BackHandler(enabled = selectedTab != AppTab.HOME && !isAiCoachExpanded) {
        viewModel.selectTab(AppTab.HOME)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
    ) {
        val useRail = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    containerColor = c.card,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    val railItems = listOf(
                        Triple(AppTab.HOME, "Home", Icons.Rounded.Home to Icons.Outlined.Home),
                        Triple(AppTab.ACTIVITY, "Activity", Icons.Rounded.DirectionsRun to Icons.Outlined.DirectionsRun),
                        Triple(AppTab.SPORTS, "Sports", Icons.Rounded.FitnessCenter to Icons.Outlined.FitnessCenter),
                        Triple(AppTab.SLEEP, "Sleep", Icons.Rounded.Bedtime to Icons.Outlined.Bedtime),
                        Triple(AppTab.VITALS, "Vitals", Icons.Rounded.Favorite to Icons.Outlined.FavoriteBorder),
                        Triple(AppTab.DEVICES, "Profile", Icons.Rounded.Person to Icons.Outlined.Person)
                    )
                    railItems.forEach { (tab, label, icons) ->
                        val active = tab == selectedTab
                        NavigationRailItem(
                            selected = active,
                            onClick = {
                                if (!active) haptics.tick()
                                viewModel.selectTab(tab)
                            },
                            icon = { Icon(if (active) icons.first else icons.second, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter
            ) {
                val pullRefreshState = rememberPullToRefreshState()
                PullToRefreshBox(
                    isRefreshing = isSyncing,
                    onRefresh = {
                        if (hcAvailability == HealthConnectAvailability.AVAILABLE && grantedPerms.isEmpty()) {
                            requestHealthPermissions()
                        } else {
                            viewModel.triggerSync(daysBack = 30L, originLabel = "PullRefresh")
                        }
                    },
                    state = pullRefreshState,
                    indicator = {
                        QorePullToRefreshIndicator(
                            state = pullRefreshState,
                            isRefreshing = isSyncing,
                            statusLabel = syncStageLabel,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (useRail) Modifier.widthIn(max = 840.dp) else Modifier)
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val movingForward = targetState.ordinal >= initialState.ordinal
                            val enterOffset: (Int) -> Int = { full ->
                                if (movingForward) (full * 0.06f).toInt() else -(full * 0.06f).toInt()
                            }
                            val exitOffset: (Int) -> Int = { full ->
                                if (movingForward) -(full * 0.04f).toInt() else (full * 0.04f).toInt()
                            }
                            (fadeIn(
                                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
                            ) + slideInHorizontally(
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                                initialOffsetX = enterOffset
                            ) + scaleIn(
                                initialScale = 0.985f,
                                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
                            )) togetherWith (fadeOut(
                                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
                            ) + slideOutHorizontally(
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                                targetOffsetX = exitOffset
                            ) + scaleOut(
                                targetScale = 0.99f,
                                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                            ))
                        },
                        label = "tab_directional_transition",
                        modifier = Modifier.fillMaxSize()
                    ) { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeScreen(
                                homeState = homeState,
                                profile = prefs.profile,
                                profileMetrics = profileMetrics,
                                archiveStats = archiveStats,
                                hcAvailability = hcAvailability,
                                grantedCount = grantedPerms.size,
                                stepGoal = prefs.stepGoal,
                                sleepGoalMinutes = prefs.sleepGoalMinutes,
                                unitSystem = prefs.unitSystem,
                                selectedSource = prefs.selectedSource,
                                bleState = bleState,
                                aiCoachState = aiCoachState,
                                onRequestPermissions = { requestHealthPermissions() },
                                onEditProfile = { viewModel.openEditProfile() },
                                onOpenBlePairing = { viewModel.openBlePairingScreen() },
                                onRefreshAiCoach = {
                                    viewModel.refreshAiCoach(
                                        trigger = com.example.data.ai.OpenRouterCoachService.TRIGGER_MANUAL,
                                        forceRefresh = true
                                    )
                                },
                                onAskAiCoach = { question, label ->
                                    viewModel.askAiCoach(question = question, promptLabel = label)
                                },
                                onClearAiCoachReply = {
                                    viewModel.clearAiCoachReply()
                                },
                                onExpandAiCoach = {
                                    viewModel.openAiCoachFullScreen()
                                },
                                onNavigate = { viewModel.selectTab(it) },
                                onOpenVitalDetail = { viewModel.openVitalDetail(it) }
                            )
                            AppTab.ACTIVITY -> ActivityScreen(
                                state = activityState,
                                readinessState = readinessState,
                                profileMetrics = profileMetrics,
                                selectedDay = selectedDay,
                                stepGoal = prefs.stepGoal,
                                unitSystem = prefs.unitSystem,
                                onSelectDay = { viewModel.selectDay(it) },
                                onAdjustGoal = { viewModel.adjustStepGoal(it) },
                                onWorkoutClick = { viewModel.openWorkoutDetail(it) },
                                onOpenDevices = { viewModel.selectTab(AppTab.DEVICES) },
                                onNavigateToSleep = { viewModel.selectTab(AppTab.SLEEP) },
                                onEditProfile = { viewModel.openEditProfile() },
                                onNavigateToVitalSection = { viewModel.navigateToVitalSection(it) }
                            )
                            AppTab.SPORTS -> SportsScreen(
                                sessionState = activeSportSession,
                                recentWorkouts = activityState.workouts,
                                unitSystem = prefs.unitSystem,
                                bleConnected = bleState.connectionStatus == com.example.data.ble.BleConnectionStatus.CONNECTED,
                                bleLiveBpm = bleState.liveHeartRateBpm,
                                onStartMode = { mode ->
                                    val perms = buildList {
                                        if (mode.usesSteps && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                                            !viewModel.sportsTracker.hasActivityRecognitionPermission()
                                        ) {
                                            add(Manifest.permission.ACTIVITY_RECOGNITION)
                                        }
                                        if (mode.usesGps && !viewModel.sportsTracker.hasLocationPermission()) {
                                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                        }
                                    }
                                    viewModel.startSportSession(mode)
                                    if (perms.isNotEmpty()) {
                                        sportsSensorPermissionLauncher.launch(perms.toTypedArray())
                                    }
                                },
                                onPauseSession = { viewModel.pauseSportSession() },
                                onResumeSession = { viewModel.resumeSportSession() },
                                onFinishAndSave = { viewModel.finishAndSaveSportSession() },
                                onDiscardSession = { viewModel.discardSportSession() },
                                onIncrementJump = { viewModel.incrementSportJump() },
                                onRequestSensorPermissions = { needsSteps, needsLoc ->
                                    val perms = buildList {
                                        if (needsSteps && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                            add(Manifest.permission.ACTIVITY_RECOGNITION)
                                        }
                                        if (needsLoc) {
                                            add(Manifest.permission.ACCESS_FINE_LOCATION)
                                            add(Manifest.permission.ACCESS_COARSE_LOCATION)
                                        }
                                    }
                                    if (perms.isNotEmpty()) {
                                        sportsSensorPermissionLauncher.launch(perms.toTypedArray())
                                    }
                                },
                                onWorkoutClick = { viewModel.openWorkoutDetail(it) },
                                onBack = { viewModel.selectTab(AppTab.HOME) },
                                onOpenBlePairing = { viewModel.openBlePairingScreen() }
                            )
                            AppTab.SLEEP -> SleepScreen(
                                state = sleepState,
                                selectedDay = selectedDay,
                                sleepGoalMinutes = prefs.sleepGoalMinutes,
                                unitSystem = prefs.unitSystem,
                                onSelectDay = { viewModel.selectDay(it) },
                                onAdjustSleepGoal = { viewModel.adjustSleepGoal(it) },
                                onOpenDevices = { viewModel.selectTab(AppTab.DEVICES) }
                            )
                            AppTab.VITALS -> if (selectedVitalDetail != null) {
                                VitalDetailScreen(
                                    state = vitalDetailState,
                                    unitSystem = prefs.unitSystem,
                                    onBack = { viewModel.closeVitalDetail() },
                                    onSelectRangeMode = { viewModel.selectVitalDetailRangeMode(it) },
                                    onSelectAnchorDate = { viewModel.selectVitalDetailAnchorDate(it) },
                                    onShiftPeriod = { viewModel.shiftVitalDetailPeriod(it) },
                                    onRefreshToday = { force ->
                                        viewModel.refreshTodayHeartRateIfEligible(
                                            originLabel = if (force) "HeartRateManual" else "HeartRateLive",
                                            force = force
                                        )
                                    }
                                )
                            } else {
                                VitalsScreen(
                                    state = vitalsState,
                                    userAge = prefs.profile.age,
                                    profileMetrics = profileMetrics,
                                    rangeMode = rangeMode,
                                    bounds = bounds,
                                    unitSystem = prefs.unitSystem,
                                    focusSection = vitalsFocusSection,
                                    onConsumeFocusSection = { viewModel.clearVitalFocusSection() },
                                    onSelectMode = { viewModel.selectRangeMode(it) },
                                    onShiftPeriod = { viewModel.shiftPeriod(it) },
                                    onOpenCustomPicker = { showCustomDateDialog = true },
                                    onOpenVitalDetail = { viewModel.openVitalDetail(it) }
                                )
                            }
                            AppTab.DEVICES -> DevicesScreen(
                                hcAvailability = hcAvailability,
                                permissionState = permissionState,
                                backgroundSyncStatus = backgroundSyncStatus,
                                grantedCount = grantedPerms.size,
                                totalPermCount = viewModel.requiredPermissions.size,
                                isSyncing = isSyncing,
                                distinctSources = distinctSources,
                                preferences = prefs,
                                profileMetrics = profileMetrics,
                                bleState = bleState,
                                recentLogs = recentLogs,
                                onEditProfile = { viewModel.openEditProfile() },
                                onRequestHealthPermissions = { requestHealthPermissions() },
                                onOpenHealthConnectSettings = {
                                    runCatching {
                                        context.startActivity(
                                            (context.applicationContext as QorePulseApp)
                                                .container.healthConnectManager.createHealthConnectSettingsIntent()
                                        )
                                    }
                                },
                                onInstallHealthConnect = { requestHealthPermissions() },
                                onSync = { viewModel.triggerSync(daysBack = 30L, originLabel = "Manual") },
                                onToggleBackgroundSync = { viewModel.setBackgroundSyncEnabled(it) },
                                onSelectSyncInterval = { viewModel.setSyncIntervalHours(it) },
                                onSelectSource = { viewModel.setSourceFilter(it) },
                                onOpenBlePairing = { viewModel.openBlePairingScreen() },
                                onScanBle = { startBleScanWithPermissions() },
                                onStopBleScan = { viewModel.stopBleScan() },
                                onRefreshBleKnown = {
                                    if (viewModel.bleRepo.hasBlePermissions()) {
                                        viewModel.refreshKnownBleDevices()
                                    } else {
                                        blePermissionLauncher.launch(viewModel.bleRepo.requiredPermissions())
                                    }
                                },
                                onConnectBle = { viewModel.connectBleDevice(it) },
                                onConnectBleByAddress = { addr ->
                                    if (viewModel.bleRepo.hasBlePermissions()) {
                                        viewModel.connectBleByAddress(addr)
                                    } else {
                                        blePermissionLauncher.launch(viewModel.bleRepo.requiredPermissions())
                                    }
                                },
                                onDisconnectBle = { viewModel.disconnectBleDevice() },
                                onSetThemeMode = { viewModel.setThemeMode(it) },
                                onSetUnitSystem = { viewModel.setUnitSystem(it) },
                                notificationsGranted = notificationsGranted,
                                onToggleNotifications = { enabled ->
                                    viewModel.setNotificationsEnabled(
                                        enabled = enabled,
                                        hasPermission = QoreNotificationHelper.hasNotificationPermission(context)
                                    )
                                },
                                onToggleNotifyGoal = { viewModel.setNotifyGoalReached(it) },
                                onToggleNotifySync = { viewModel.setNotifyBackgroundSync(it) },
                                onToggleNotifyAiCoach = { viewModel.setNotifyAiCoach(it) },
                                aiCoachConfigState = aiCoachConfigState,
                                onSaveAiCoachApiKey = { viewModel.saveAiCoachApiKey(it) },
                                onTestAiCoachConnection = { viewModel.testAiCoachConnection() },
                                onRemoveAiCoachApiKey = { viewModel.removeAiCoachApiKey() },
                                onManageAiCoachConsent = { viewModel.openAiCoachConsentDialog() },
                                updateState = updateState,
                                onSaveGithubRepo = { viewModel.saveGithubRepoSlug(it) },
                                onToggleAutoCheckUpdates = { viewModel.setAutoCheckUpdates(it) },
                                onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                                onOpenUpdateDialog = { viewModel.openUpdateDialog() },
                                onExportCsv = { csvExportLauncher.launch("qorepulse_export.csv") },
                                onExportJson = { jsonExportLauncher.launch("qorepulse_export.json") },
                                onClearArchive = { viewModel.clearLocalArchive() }
                            )
                        }
                    }
                }

                val isLiveSportFullscreen =
                    selectedTab == AppTab.SPORTS && activeSportSession.status != SportSessionStatus.IDLE

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            bottom = if (useRail || isLiveSportFullscreen) 20.dp else 88.dp,
                            start = 16.dp,
                            end = 16.dp
                        )
                )

                if (!useRail && !isLiveSportFullscreen) {
                    FloatingPillNavBar(
                        selectedTab = selectedTab,
                        onSelectTab = { viewModel.selectTab(it) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }

    AnimatedVisibility(
        visible = isAiCoachExpanded,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(durationMillis = 220)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(durationMillis = 180))
    ) {
        AiCoachFullScreen(
            coachState = aiCoachState,
            profile = prefs.profile,
            onClose = { viewModel.closeAiCoachFullScreen() },
            onEditProfile = { viewModel.openEditProfile() },
            onAskCoach = { question, label ->
                viewModel.askAiCoach(question = question, promptLabel = label)
            },
            onNewChat = { viewModel.startNewCoachChat() },
            onSelectSession = { sessionId -> viewModel.selectCoachSession(sessionId) },
            onDeleteSession = { sessionId -> viewModel.deleteCoachSession(sessionId) },
            onClearHistory = { viewModel.clearCoachHistory() },
            onMessageFeedback = { messageId, feedback ->
                viewModel.setCoachMessageFeedback(messageId, feedback)
            }
        )
    }

    if (showAiCoachConsentDialog) {
        com.example.ui.components.AiCoachConsentDialog(
            isConsentAccepted = aiCoachConfigState.consentAccepted,
            onAccept = { viewModel.acceptAiCoachConsent() },
            onRevoke = { viewModel.revokeAiCoachConsent() },
            onDismiss = { viewModel.dismissAiCoachConsentDialog() }
        )
    }

    if (showCustomDateDialog) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = bounds.start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            initialSelectedEndDateMillis = bounds.end.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showCustomDateDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        haptics.confirm()
                        val s = pickerState.selectedStartDateMillis
                        val e = pickerState.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            viewModel.setCustomRange(
                                start = Instant.ofEpochMilli(s).atZone(ZoneOffset.UTC).toLocalDate(),
                                end = Instant.ofEpochMilli(e).atZone(ZoneOffset.UTC).toLocalDate()
                            )
                        }
                        showCustomDateDialog = false
                    }
                ) {
                    Text("Apply", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    haptics.tick()
                    showCustomDateDialog = false
                }) {
                    Text("Cancel")
                }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                title = {
                    Text(
                        text = "Select custom date range",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 20.dp, top = 16.dp)
                    )
                },
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }

    selectedWorkoutDetail?.let { detail ->
        WorkoutDetailSheet(
            detail = detail,
            unitSystem = prefs.unitSystem,
            onDismiss = { viewModel.closeWorkoutDetail() }
        )
    }

    if (updateState.showDialog && updateState.release != null) {
        AppUpdateDialog(
            state = updateState,
            onDownloadAndInstall = { viewModel.startUpdateDownload() },
            onInstallDownloaded = { viewModel.launchDownloadedApkInstall() },
            onAllowInstallPermission = { viewModel.requestUnknownSourcesPermission() },
            onRetry = { viewModel.startUpdateDownload() },
            onCancelDownload = { viewModel.cancelUpdateDownload() },
            onLater = { viewModel.dismissUpdateDialog(skipRelease = false) },
            onSkipRelease = { viewModel.dismissUpdateDialog(skipRelease = true) }
        )
    }
}
