package com.example.ui.screens

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.db.WorkoutSessionEntity
import com.example.data.model.Formatters
import com.example.data.model.SportCategory
import com.example.data.model.SportMetricField
import com.example.data.model.SportModeSpec
import com.example.data.model.SportShortcut
import com.example.data.model.SportsCatalog
import com.example.data.model.UnitSystem
import com.example.data.sports.ActiveSportSessionState
import com.example.data.sports.SportSessionStatus
import com.example.data.sports.SportsSessionTracker
import com.example.ui.components.ActiveSportExperience
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.CurvedSportCategoryStrip
import com.example.ui.components.FrostedAmbientBackdrop
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.SportLogos
import com.example.ui.components.SportMedia
import com.example.ui.components.rememberQoreHaptics
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.SpectrumCyan
import com.example.ui.theme.SpectrumEmerald
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun SportsScreen(
    sessionState: ActiveSportSessionState,
    recentWorkouts: List<WorkoutSessionEntity>,
    unitSystem: UnitSystem,
    bleConnected: Boolean,
    bleLiveBpm: Int?,
    onStartMode: (SportModeSpec) -> Unit,
    onPauseSession: () -> Unit,
    onResumeSession: () -> Unit,
    onFinishAndSave: () -> Unit,
    onDiscardSession: () -> Unit,
    onIncrementJump: () -> Unit,
    onRequestSensorPermissions: (needsSteps: Boolean, needsLocation: Boolean) -> Unit,
    onWorkoutClick: (WorkoutSessionEntity) -> Unit,
    onBack: () -> Unit = {},
    onOpenBlePairing: () -> Unit = {}
) {
    val c = QoreTheme.colors
    val isActive = sessionState.status != SportSessionStatus.IDLE && sessionState.mode != null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
    ) {
        AuroraHeaderWash()
        FrostedAmbientBackdrop(
            height = 420.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .alpha(if (c.isDark) 0.45f else 0.72f)
        )

        AnimatedContent(
            targetState = isActive,
            transitionSpec = {
                fadeIn(tween(240, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(180, easing = FastOutSlowInEasing))
            },
            label = "sports_mode_view_switch"
        ) { tracking ->
            if (tracking && sessionState.mode != null) {
                ActiveSportTrackerView(
                    session = sessionState,
                    mode = sessionState.mode,
                    unitSystem = unitSystem,
                    bleConnected = bleConnected,
                    onPause = onPauseSession,
                    onResume = onResumeSession,
                    onFinishAndSave = onFinishAndSave,
                    onDiscard = onDiscardSession,
                    onIncrementJump = onIncrementJump,
                    onRequestSensorPermissions = onRequestSensorPermissions,
                    onOpenBlePairing = onOpenBlePairing
                )
            } else {
                SportsCatalogBrowseView(
                    recentWorkouts = recentWorkouts,
                    unitSystem = unitSystem,
                    bleConnected = bleConnected,
                    bleLiveBpm = bleLiveBpm,
                    onStartMode = onStartMode,
                    onWorkoutClick = onWorkoutClick,
                    onBack = onBack,
                    onOpenBlePairing = onOpenBlePairing
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SportsCatalogBrowseView(
    recentWorkouts: List<WorkoutSessionEntity>,
    unitSystem: UnitSystem,
    bleConnected: Boolean,
    bleLiveBpm: Int?,
    onStartMode: (SportModeSpec) -> Unit,
    onWorkoutClick: (WorkoutSessionEntity) -> Unit,
    @Suppress("UNUSED_PARAMETER") onBack: () -> Unit,
    onOpenBlePairing: () -> Unit
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val searchFocusRequester = remember { FocusRequester() }

    var query by remember { mutableStateOf("") }
    var searchExpanded by remember { mutableStateOf(false) }
    var selectedShortcut by remember { mutableStateOf(SportShortcut.ALL) }
    var showTuneSheet by remember { mutableStateOf(false) }
    var gpsOnlyFilter by remember { mutableStateOf(false) }

    val filteredModes = remember(query, selectedShortcut, gpsOnlyFilter) {
        SportsCatalog.filterByShortcut(query, selectedShortcut).let { list ->
            if (gpsOnlyFilter) list.filter { it.usesGps } else list
        }
    }
    val quickStartModes = remember { SportsCatalog.featuredModes }
    val showQuickStart = query.isBlank() && selectedShortcut == SportShortcut.ALL && !gpsOnlyFilter

    // Auto-focus search input smoothly when user opens minimal search
    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    // Scroll back to top smoothly when switching category on the curved carousel
    LaunchedEffect(selectedShortcut) {
        if (listState.firstVisibleItemIndex > 1) {
            listState.scrollToItem(0)
        }
    }

    // Subtle tactile detent tick while scrolling across sport cards
    var lastTickIndex by remember { mutableIntStateOf(-1) }
    var lastTickMillis by remember { mutableLongStateOf(0L) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { idx ->
                val now = SystemClock.uptimeMillis()
                if (listState.isScrollInProgress && idx != lastTickIndex && now - lastTickMillis >= 56L) {
                    lastTickIndex = idx
                    lastTickMillis = now
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    } else {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                } else {
                    lastTickIndex = idx
                }
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Curved Frozen Glass Category Carousel anchored right at the top (matching reference Day/Date curve)
        CurvedSportCategoryStrip(
            selectedShortcut = selectedShortcut,
            onSelectShortcut = { shortcut ->
                selectedShortcut = shortcut
            },
            accentForShortcut = { shortcut -> shortcutAccentColor(shortcut, c.isDark) },
            iconForShortcut = { shortcut -> shortcutIconFor(shortcut) }
        )

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = 114.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            // Minimal, clean section bar with expandable Search & Sensors glass buttons
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (showQuickStart) {
                                Icon(
                                    imageVector = Icons.Outlined.StarOutline,
                                    contentDescription = null,
                                    tint = c.ink,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Quick Start",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp
                                    ),
                                    color = c.ink
                                )
                            } else {
                                Text(
                                    text = when {
                                        gpsOnlyFilter -> "GPS Routes"
                                        selectedShortcut != SportShortcut.ALL -> selectedShortcut.label
                                        else -> "Search Results"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp
                                    ),
                                    color = c.ink
                                )
                                FrostedGlassSurface(
                                    shape = RoundedCornerShape(999.dp),
                                    elevation = 2.dp,
                                    accentTint = shortcutAccentColor(selectedShortcut, c.isDark)
                                ) {
                                    Text(
                                        text = "${filteredModes.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = c.inkMuted,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassIconButton(
                                icon = if (searchExpanded || query.isNotEmpty()) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = if (searchExpanded) "Close search" else "Search sports",
                                testTag = "sports_search_toggle_btn",
                                accentTint = if (searchExpanded || query.isNotEmpty()) AccentSteps else null,
                                onClick = {
                                    haptics.tick()
                                    if (searchExpanded) {
                                        query = ""
                                        searchExpanded = false
                                    } else {
                                        searchExpanded = true
                                    }
                                }
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Tune,
                                contentDescription = "Filters and sensors",
                                testTag = "sports_tune_btn",
                                showDot = bleConnected || gpsOnlyFilter,
                                dotColor = if (bleConnected) AccentEmerald else AccentSteps,
                                onClick = {
                                    haptics.tick()
                                    showTuneSheet = true
                                }
                            )
                        }
                    }

                    // Minimal collapsible Frozen Glass search bar (hidden until tapped for premium calm layout)
                    AnimatedVisibility(
                        visible = searchExpanded,
                        enter = expandVertically(tween(200, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(160, easing = FastOutSlowInEasing)) + fadeOut(tween(120))
                    ) {
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(999.dp),
                            elevation = 4.dp,
                            accentTint = AccentSteps,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = c.inkMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (query.isEmpty()) {
                                        Text(
                                            text = "Search 84 sports...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = c.inkMuted
                                        )
                                    }
                                    BasicTextField(
                                        value = query,
                                        onValueChange = { query = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.ink),
                                        cursorBrush = SolidColor(AccentSteps),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(searchFocusRequester)
                                            .testTag("sports_search_input")
                                    )
                                }
                                if (query.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            haptics.tick()
                                            query = ""
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = c.inkMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ☆ Quick Start 2×2 Frozen Glass Grid (Walk, Run, Cycling, Hiking)
            if (showQuickStart) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        quickStartModes.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { spec ->
                                    QuickStartSportCard(
                                        spec = spec,
                                        onClick = {
                                            haptics.confirm()
                                            onStartMode(spec)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // All Sports section header beneath Quick Start
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "All Sports",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = c.ink
                        )
                        Text(
                            text = "${filteredModes.size} activities",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.inkMuted
                        )
                    }
                }
            }

            if (filteredModes.isEmpty()) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        elevation = 6.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = c.inkMuted,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No activity matches \"$query\"",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.ink
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Try Running, Cycling, Rope Skipping, Chess, Board Games, or Driving.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredModes, key = { it.id }) { spec ->
                    SportModeRowCard(
                        spec = spec,
                        onClick = {
                            haptics.confirm()
                            onStartMode(spec)
                        }
                    )
                }
            }

            if (showQuickStart && recentWorkouts.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent Sessions",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.2).sp
                        ),
                        color = c.ink,
                        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
                    )
                }
                items(recentWorkouts.take(5), key = { "recent_${it.sessionId}" }) { w ->
                    RecentSportWorkoutRow(
                        workout = w,
                        unitSystem = unitSystem,
                        onClick = {
                            haptics.tick()
                            onWorkoutClick(w)
                        }
                    )
                }
            }
        }
    }

    if (showTuneSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTuneSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = c.card
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Sports Sensors & Filter",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.ink
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "GPS Route Modes Only",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.ink
                        )
                        Text(
                            text = "Show outdoor sports that record a live map trail",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkMuted
                        )
                    }
                    Switch(
                        checked = gpsOnlyFilter,
                        onCheckedChange = {
                            haptics.tick()
                            gpsOnlyFilter = it
                        }
                    )
                }

                // Connected Watch / Band HR Sensor Card
                FrostedGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    elevation = 4.dp,
                    accentTint = if (bleConnected) AccentEmerald else AccentHeart,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (bleConnected) AccentEmerald.copy(alpha = 0.16f) else AccentHeart.copy(alpha = 0.12f))
                        ) {
                            Icon(
                                imageVector = if (bleConnected) Icons.Rounded.BluetoothConnected else Icons.Rounded.BluetoothSearching,
                                contentDescription = null,
                                tint = if (bleConnected) AccentEmerald else AccentHeart,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Watch / Band Sensors",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.ink
                            )
                            Text(
                                text = when {
                                    bleLiveBpm != null -> "Live HR streaming: $bleLiveBpm bpm"
                                    bleConnected -> "BLE connected · Waiting for heart rate"
                                    else -> "Not connected · Phone steps & GPS active"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkMuted
                            )
                        }
                        TextButton(
                            onClick = {
                                showTuneSheet = false
                                onOpenBlePairing()
                            }
                        ) {
                            Text(if (bleConnected) "Manage" else "Pair")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveSportTrackerView(
    session: ActiveSportSessionState,
    mode: SportModeSpec,
    unitSystem: UnitSystem,
    bleConnected: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinishAndSave: () -> Unit,
    onDiscard: () -> Unit,
    onIncrementJump: () -> Unit,
    onRequestSensorPermissions: (needsSteps: Boolean, needsLocation: Boolean) -> Unit,
    onOpenBlePairing: () -> Unit
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    var showFinishDialog by remember { mutableStateOf(false) }
    val (distVal, distUnit) = SportsCatalog.formatDistanceValueOnly(session.distanceMeters, unitSystem)

    ActiveSportExperience(
        session = session,
        mode = mode,
        unitSystem = unitSystem,
        bleConnected = bleConnected,
        onPause = onPause,
        onResume = onResume,
        onFinishRequest = { showFinishDialog = true },
        onIncrementJump = onIncrementJump,
        onRequestSensorPermissions = onRequestSensorPermissions,
        onOpenBlePairing = onOpenBlePairing
    )

    if (showFinishDialog) {
        AlertDialog(
            onDismissRequest = { showFinishDialog = false },
            containerColor = c.card,
            title = { Text("Finish ${mode.label}?", color = c.ink, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Duration: ${SportsCatalog.formatElapsedTimer(session.elapsedSeconds)}", color = c.ink)
                    if (SportMetricField.STEPS in mode.metrics) {
                        Text("Steps: ${SportsCatalog.formatStepsLabel(session.steps)}", color = c.ink)
                    }
                    if (SportMetricField.JUMPS in mode.metrics) {
                        Text("Jumps: ${SportsCatalog.formatStepsLabel(session.totalJumpsOrSteps)}", color = c.ink)
                    }
                    if (SportMetricField.DISTANCE in mode.metrics) {
                        Text("Distance: $distVal $distUnit", color = c.ink)
                    }
                    Text("Calories: ${SportsCatalog.formatCaloriesWhole(session.caloriesKcal)} kcal", color = c.ink)
                    session.avgHeartRateBpm?.let { Text("Avg HR: ${it.toInt()} bpm", color = c.ink) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.confirm()
                        showFinishDialog = false
                        onFinishAndSave()
                    },
                    modifier = Modifier.testTag("sports_confirm_save_btn")
                ) { Text("Save Session") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            haptics.tick()
                            showFinishDialog = false
                            onDiscard()
                        },
                        modifier = Modifier.testTag("sports_discard_btn")
                    ) { Text("Discard", color = AccentHeart) }
                    TextButton(onClick = { showFinishDialog = false }) { Text("Keep Going") }
                }
            }
        )
    }
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    accentTint: Color? = null,
    showDot: Boolean = false,
    dotColor: Color = AccentEmerald
) {
    val c = QoreTheme.colors
    FrostedGlassSurface(
        shape = CircleShape,
        elevation = 4.dp,
        accentTint = accentTint,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .testTag(testTag)
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = accentTint ?: c.ink,
                modifier = Modifier.size(20.dp)
            )
            if (showDot) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 11.dp, end = 11.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

@Composable
private fun CleanSportCardSurface(
    modifier: Modifier = Modifier,
    accentTint: Color? = null,
    content: @Composable () -> Unit
) {
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevation = 6.dp,
        accentTint = accentTint,
        modifier = modifier
    ) {
        content()
    }
}

@Composable
private fun QuickStartSportCard(
    spec: SportModeSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val context = LocalContext.current
    val (_, iconTint) = sportPaletteFor(spec, c.isDark)
    val heroRes = remember(spec.id) { SportMedia.heroDrawableFor(spec) }
    val heroRequest = remember(heroRes) {
        ImageRequest.Builder(context)
            .data(heroRes)
            .size(360, 180)
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(heroRes) else null

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF152636),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.40f), Color.White.copy(alpha = 0.12f))
            )
        ),
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(22.dp))
            .testTag("sports_quick_${spec.id}")
            .clickable { onClick() }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = heroRequest,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Sleek horizontal slate-glass readability scrim keeping photography vivid on the right
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0f to Color(0xDF122434),
                                0.58f to Color(0xB8162B3D),
                                1f to Color(0x5A162B3D)
                            )
                        )
                    )
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                ) {
                    Icon(
                        imageVector = sportIconFor(spec),
                        contentDescription = spec.label,
                        tint = if (c.isDark) iconTint else Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (spec.id == "walking") "Walk" else if (spec.id == "running") "Run" else spec.label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = spec.subLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SportModeRowCard(
    spec: SportModeSpec,
    onClick: () -> Unit
) {
    val c = QoreTheme.colors
    val (iconBg, iconTint) = sportPaletteFor(spec, c.isDark)
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        elevation = 5.dp,
        accentTint = iconTint.copy(alpha = if (c.isDark) 0.7f else 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .testTag("sports_mode_${spec.id}")
            .semantics { contentDescription = "Start ${spec.label}" }
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBg)
            ) {
                Icon(
                    imageVector = sportIconFor(spec),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(23.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.label,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = spec.subLabel,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = c.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (spec.usesGps) {
                        Box(
                            modifier = Modifier
                                .size(3.5.dp)
                                .clip(CircleShape)
                                .background(c.inkMuted.copy(alpha = 0.45f))
                        )
                        Text(
                            text = "GPS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.4.sp
                            ),
                            color = iconTint.copy(alpha = 0.85f)
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open ${spec.label}",
                tint = c.inkMuted.copy(alpha = 0.65f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun LiveSportMetricTile(
    label: String,
    value: String,
    unit: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val c = QoreTheme.colors
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        accentTint = accent,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = if (c.isDark) 0.22f else 0.14f))
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = c.ink,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.inkMuted,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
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
private fun SensorStatusChip(
    label: String,
    active: Boolean,
    onClick: (() -> Unit)? = null
) {
    val c = QoreTheme.colors
    Surface(
        color = if (active) AccentEmerald.copy(alpha = 0.15f) else c.cardSubtle,
        shape = RoundedCornerShape(999.dp),
        modifier = if (onClick != null) {
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable { onClick() }
        } else {
            Modifier
        }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = if (active) AccentEmerald else if (onClick != null) AccentSteps else c.inkMuted,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun RecentSportWorkoutRow(
    workout: WorkoutSessionEntity,
    unitSystem: UnitSystem,
    onClick: () -> Unit
) {
    val c = QoreTheme.colors
    FrostedGlassSurface(
        shape = RoundedCornerShape(20.dp),
        elevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = workout.title ?: workout.exerciseLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val distPart = workout.distanceMeters?.let { " · ${Formatters.formatDistance(it, unitSystem)}" }.orEmpty()
                val kcalPart = workout.activeCaloriesKcal?.let { " · ${it.toInt()} kcal" }.orEmpty()
                Text(
                    text = "${workout.dateIso} · ${Formatters.formatDurationMinutes(workout.durationMinutes)}$distPart$kcalPart",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = Formatters.formatSourceName(workout.sourcePackage),
                style = MaterialTheme.typography.labelSmall,
                color = AccentSteps
            )
        }
    }
}

private fun shortcutAccentColor(shortcut: SportShortcut, isDark: Boolean): Color = when (shortcut) {
    SportShortcut.ALL -> if (isDark) Color(0xFF93C5FD) else Color(0xFF0F172A)
    SportShortcut.OUTDOOR -> if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    SportShortcut.INDOOR -> if (isDark) Color(0xFF4ADE80) else Color(0xFF16A34A)
    SportShortcut.CARDIO -> if (isDark) Color(0xFFFB923C) else Color(0xFFEA580C)
    SportShortcut.MIND_BODY -> if (isDark) Color(0xFFC084FC) else Color(0xFF7C3AED)
    SportShortcut.WATER_SNOW -> if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    SportShortcut.BALL_RACKET -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    SportShortcut.GAMES -> if (isDark) Color(0xFF2DD4BF) else Color(0xFF0D9488)
    SportShortcut.DRIVE -> if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)
}

private fun shortcutIconFor(shortcut: SportShortcut): ImageVector = when (shortcut) {
    SportShortcut.ALL -> Icons.Rounded.GridView
    SportShortcut.OUTDOOR -> SportLogos.Running
    SportShortcut.INDOOR -> SportLogos.Strength
    SportShortcut.CARDIO -> SportLogos.CardioFlame
    SportShortcut.MIND_BODY -> SportLogos.Yoga
    SportShortcut.WATER_SNOW -> SportLogos.Swimming
    SportShortcut.BALL_RACKET -> SportLogos.Basketball
    SportShortcut.GAMES -> SportLogos.Chess
    SportShortcut.DRIVE -> SportLogos.Driving
}

/**
 * Translucent pastel rounded-square icon palette inspired by the QorePulse Frozen Glass dashboard.
 */
private fun sportPaletteFor(spec: SportModeSpec, isDark: Boolean): Pair<Color, Color> = when (spec.id) {
    "walking", "pool_swimming", "open_water_swimming", "power_walking", "brisk_walking", "race_walking" ->
        if (isDark) Color(0x333B82F6) to Color(0xFF93C5FD) else Color(0x382563EB) to Color(0xFF1D4ED8)
    "running", "trail_running", "marathon", "rope_skipping", "hiit", "boxing", "kickboxing", "jumping_jacks" ->
        if (isDark) Color(0x33F97316) to Color(0xFFFDBA74) else Color(0x36EA580C) to Color(0xFF9A3412)
    "cycling", "road_cycling", "mountain_biking", "badminton", "tennis", "pickleball" ->
        if (isDark) Color(0x3322C55E) to Color(0xFF86EFAC) else Color(0x3416A34A) to Color(0xFF15803D)
    "hiking", "mountaineering", "basketball", "cricket", "orienteering", "golf" ->
        if (isDark) Color(0x33EAB308) to Color(0xFFFDE047) else Color(0x3CD97706) to Color(0xFF854D0E)
    "spinning_bike", "elliptical", "treadmill", "indoor_run", "rowing_machine", "stationary_bike" ->
        if (isDark) Color(0x3314B8A6) to Color(0xFF5EEAD4) else Color(0x340D9488) to Color(0xFF0F766E)
    "yoga", "pilates", "stretching", "meditation", "tai_chi" ->
        if (isDark) Color(0x33A855F7) to Color(0xFFD8B4FE) else Color(0x327C3AED) to Color(0xFF6B21A8)
    "volleyball", "surfing", "kayaking", "paddleboarding", "skiing", "snowboarding", "ice_skating" ->
        if (isDark) Color(0x330EA5E9) to Color(0xFF7DD3FC) else Color(0x340284C7) to Color(0xFF0E7490)
    else -> when (spec.category) {
        SportCategory.OUTDOOR_CARDIO -> if (isDark) Color(0x333B82F6) to Color(0xFF93C5FD) else Color(0x342563EB) to Color(0xFF1D4ED8)
        SportCategory.INDOOR_GYM -> if (isDark) Color(0x3314B8A6) to Color(0xFF5EEAD4) else Color(0x340D9488) to Color(0xFF0F766E)
        SportCategory.WATER_SNOW -> if (isDark) Color(0x330EA5E9) to Color(0xFF7DD3FC) else Color(0x340284C7) to Color(0xFF0E7490)
        SportCategory.BALL_RACKET -> if (isDark) Color(0x3322C55E) to Color(0xFF86EFAC) else Color(0x3416A34A) to Color(0xFF166534)
        SportCategory.COMBAT_MIND -> if (isDark) Color(0x33A855F7) to Color(0xFFD8B4FE) else Color(0x327C3AED) to Color(0xFF6B21A8)
        SportCategory.DANCE_REC -> if (isDark) Color(0x336366F1) to Color(0xFFA5B4FC) else Color(0x324F46E5) to Color(0xFF3730A3)
        SportCategory.INDOOR_GAMES -> if (isDark) Color(0x3314B8A6) to Color(0xFF5EEAD4) else Color(0x340D9488) to Color(0xFF0F766E)
        SportCategory.TRAVEL_COMMUTE -> if (isDark) Color(0x336366F1) to Color(0xFFA5B4FC) else Color(0x324F46E5) to Color(0xFF3730A3)
    }
}

private fun sportIconFor(spec: SportModeSpec): ImageVector = SportLogos.logoFor(spec)
