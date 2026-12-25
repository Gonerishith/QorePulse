package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.DailyActivityEntity
import com.example.data.db.WorkoutSessionEntity
import com.example.data.model.Formatters
import com.example.data.model.ProfileMetrics
import com.example.data.model.ReadinessDashboardState
import com.example.data.model.UnitSystem
import com.example.data.model.VitalFocusSection
import com.example.ui.ActivityTabState
import com.example.ui.components.ActivityChartMetric
import com.example.ui.components.ActivityMetricSwitcher
import com.example.ui.components.ActivityReadinessDashboard
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.CurvedDateStrip
import com.example.ui.components.DailyActivityDetailSheet
import com.example.ui.components.MetricPillCard
import com.example.ui.components.SegmentedSpectrumRing
import com.example.ui.components.SpectrumBarChartCard
import com.example.ui.components.TrainingLoadDetailSheet
import com.example.ui.components.workoutIconFor
import com.example.ui.components.rememberQoreHaptics
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@Composable
fun ActivityScreen(
    state: ActivityTabState,
    readinessState: ReadinessDashboardState,
    profileMetrics: ProfileMetrics,
    selectedDay: LocalDate,
    stepGoal: Int,
    unitSystem: UnitSystem,
    onSelectDay: (LocalDate) -> Unit,
    onAdjustGoal: (Int) -> Unit,
    onWorkoutClick: (WorkoutSessionEntity) -> Unit,
    onOpenDevices: () -> Unit,
    onNavigateToSleep: () -> Unit,
    onEditProfile: () -> Unit,
    onNavigateToVitalSection: (VitalFocusSection) -> Unit
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var selectedMetric by remember { mutableStateOf(ActivityChartMetric.STEPS) }
    var selectedDailyRow by remember { mutableStateOf<DailyActivityEntity?>(null) }
    var showTrainingLoadSheet by remember { mutableStateOf(false) }

    val chartItemIndex = 3
    val workoutsHeaderIndex = if (state.rows.isEmpty()) 7 else 6

    val targetTotal = stepGoal.toLong()
    val progress = state.totals.steps?.let { (it.toFloat() / targetTotal.coerceAtLeast(1L)).coerceIn(0f, 1f) }
    val stepDelta = Formatters.computePercentDelta(
        state.totals.steps?.toDouble(),
        state.prevTotals.steps?.toDouble()
    )
    val calorieDelta = Formatters.computePercentDelta(
        state.totals.activeCaloriesKcal,
        state.prevTotals.activeCaloriesKcal
    )
    val distanceDelta = Formatters.computePercentDelta(
        state.totals.distanceMeters,
        state.prevTotals.distanceMeters
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
    ) {
        AuroraHeaderWash()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 0.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CurvedDateStrip(
                    selectedDate = selectedDay,
                    onSelectDate = onSelectDay,
                    accentColor = AccentSteps
                )
            }

            // Reference Readiness Gauge + 2x4 Bento Grid
            item {
                ActivityReadinessDashboard(
                    state = readinessState,
                    unitSystem = unitSystem,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onClickSleep = onNavigateToSleep,
                    onClickBasics = onEditProfile,
                    onClickStress = { onNavigateToVitalSection(VitalFocusSection.STRESS) },
                    onClickTrainingLoad = { showTrainingLoadSheet = true },
                    onClickHrv = { onNavigateToVitalSection(VitalFocusSection.HRV) },
                    onClickHeartRate = { onNavigateToVitalSection(VitalFocusSection.HEART_RATE) },
                    onClickVitals = { onNavigateToVitalSection(VitalFocusSection.VITALS) },
                    onClickActiveEnergy = {
                        selectedMetric = ActivityChartMetric.ACTIVE_CALORIES
                        scope.launch { listState.animateScrollToItem(chartItemIndex) }
                    }
                )
            }

            // Centered hero spectrum ring (Reference Screenshot 2 aesthetic)
            item {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(28.dp),
                    borderWidth = 1.dp,
                    elevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val ringCenter = state.totals.steps?.let {
                            if (it >= 10000) String.format(Locale.getDefault(), "%.1fk", it / 1000f) else Formatters.formatSteps(it)
                        } ?: Formatters.UNAVAILABLE
                        val remaining = state.totals.steps?.let { (targetTotal - it).coerceAtLeast(0L) }
                        SegmentedSpectrumRing(
                            progress = progress,
                            centerValue = ringCenter,
                            caption = when {
                                remaining == null -> "No steps yet"
                                remaining == 0L -> "Goal reached"
                                else -> "${Formatters.formatSteps(remaining)} to go"
                            },
                            size = 186.dp,
                            strokeWidth = 7.dp,
                            captionColor = if (remaining == 0L) AccentEmerald else c.inkMuted
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        // Grouped 3-column pill strip (Reference Screenshot 2)
                        Surface(
                            color = c.ghostTrack.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StripMetricCell(
                                    icon = Icons.Rounded.Route,
                                    tint = AccentSteps,
                                    value = Formatters.formatDistance(state.totals.distanceMeters, unitSystem),
                                    label = "distance",
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(30.dp)
                                        .background(c.outline)
                                )
                                StripMetricCell(
                                    icon = Icons.Rounded.LocalFireDepartment,
                                    tint = AccentAmber,
                                    value = Formatters.formatInt(state.totals.activeCaloriesKcal),
                                    label = "active kcal",
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(30.dp)
                                        .background(c.outline)
                                )
                                StripMetricCell(
                                    icon = Icons.Rounded.Whatshot,
                                    tint = AccentHeart,
                                    value = Formatters.formatInt(state.totals.totalCaloriesKcal),
                                    label = "total kcal",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Daily Step Goal Stepper (Reference Screenshot 2 control pill)
                        Surface(
                            color = c.canvas,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, c.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = {
                                        haptics.tick()
                                        onAdjustGoal(-500)
                                    },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.card)
                                        .testTag("step_goal_dec")
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease step goal", tint = c.ink)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = Formatters.formatSteps(stepGoal.toLong()),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.ink
                                    )
                                    Text(
                                        text = "Daily step goal",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.inkMuted
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptics.tick()
                                        onAdjustGoal(500)
                                    },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.activePill)
                                        .testTag("step_goal_inc")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase step goal", tint = c.onActivePill)
                                }
                            }
                        }
                    }
                }
            }

            // Signature rounded spectrum bar chart with embedded Steps / Active Calories / Distance switcher
            item {
                val activeDelta = when (selectedMetric) {
                    ActivityChartMetric.STEPS -> stepDelta
                    ActivityChartMetric.ACTIVE_CALORIES -> calorieDelta
                    ActivityChartMetric.DISTANCE -> distanceDelta
                }
                val activeDeltaLabel = Formatters.formatDeltaPill(activeDelta)?.let {
                    if ((activeDelta ?: 0.0) >= 0.0) "↗ $it vs prev" else "↘ $it vs prev"
                }
                val (headlineValue, points, emptyHint) = when (selectedMetric) {
                    ActivityChartMetric.STEPS -> Triple(
                        Formatters.formatSteps(state.totals.steps),
                        state.stepsSeries,
                        "No step records synced for this range"
                    )
                    ActivityChartMetric.ACTIVE_CALORIES -> Triple(
                        Formatters.formatInt(state.totals.activeCaloriesKcal, " kcal"),
                        state.caloriesSeries,
                        "No active calorie records synced for this range"
                    )
                    ActivityChartMetric.DISTANCE -> Triple(
                        Formatters.formatDistance(state.totals.distanceMeters, unitSystem),
                        state.distanceSeries,
                        "No distance records synced for this range"
                    )
                }
                val formatter: (Double) -> String = when (selectedMetric) {
                    ActivityChartMetric.STEPS,
                    ActivityChartMetric.ACTIVE_CALORIES -> { v ->
                        if (v >= 1000) String.format(Locale.getDefault(), "%.1fk", v / 1000) else "${v.toInt()}"
                    }
                    ActivityChartMetric.DISTANCE -> { meters ->
                        Formatters.formatDistance(meters, unitSystem)
                    }
                }

                SpectrumBarChartCard(
                    title = selectedMetric.chartTitle,
                    headlineValue = headlineValue,
                    deltaBadge = activeDeltaLabel,
                    deltaPositive = (activeDelta ?: 0.0) >= 0.0,
                    points = points,
                    valueFormatter = formatter,
                    emptyHint = emptyHint,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    headerSlot = {
                        ActivityMetricSwitcher(
                            selectedMetric = selectedMetric,
                            onSelectMetric = { selectedMetric = it }
                        )
                    }
                )
            }

            // Compact Analytics Insights Strip
            item {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    borderWidth = 1.dp,
                    elevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("activity_insights_strip")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StripMetricCell(
                            icon = Icons.Rounded.Insights,
                            tint = AccentSteps,
                            value = Formatters.formatSteps(state.avgDailySteps?.toLong()),
                            label = "avg / day",
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(32.dp)
                                .background(c.outline.copy(alpha = 0.7f))
                        )
                        StripMetricCell(
                            icon = Icons.Rounded.EmojiEvents,
                            tint = AccentAmber,
                            value = Formatters.formatSteps(state.bestDaySteps),
                            label = state.bestDayDateIso?.takeLast(5)?.let { "best ($it)" } ?: "best day",
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(32.dp)
                                .background(c.outline.copy(alpha = 0.7f))
                        )
                        StripMetricCell(
                            icon = Icons.Rounded.Timer,
                            tint = AccentEmerald,
                            value = if (state.workouts.isNotEmpty()) Formatters.formatDurationMinutes(state.totalWorkoutMinutes) else Formatters.UNAVAILABLE,
                            label = "workout time",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricPillCard(
                        icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                        iconTint = AccentSteps,
                        iconBg = c.stepsBg,
                        value = Formatters.formatDistance(state.totals.distanceMeters, unitSystem),
                        label = "Distance",
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillCard(
                        icon = Icons.Rounded.Whatshot,
                        iconTint = AccentEmerald,
                        iconBg = c.emeraldBg,
                        value = "${profileMetrics.estimatedBmrKcal} kcal",
                        label = "Est. daily BMR",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Honest empty-state guidance when no daily summaries are archived yet
            if (state.rows.isEmpty()) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        borderWidth = 1.dp,
                        elevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("activity_empty_guidance")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No activity synced yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ink
                            )
                            Text(
                                text = "Once your Pebble Qore 2 writes steps, distance, calories, or workouts to Health Connect, pull down from the top to sync or open Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkMuted
                            )
                            OutlinedButton(
                                onClick = {
                                    haptics.tick()
                                    onOpenDevices()
                                },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("activity_empty_devices_btn")
                            ) {
                                Text("Open Devices & Settings", color = c.ink)
                            }
                        }
                    }
                }
            }

            // Active Workouts synced via Health Connect (ExerciseSessionRecord)
            item {
                Text(
                    text = "Active workouts (${state.workouts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)
                )
            }
            if (state.workouts.isEmpty()) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        borderWidth = 1.dp,
                        elevation = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(c.ghostTrack)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FitnessCenter,
                                        contentDescription = null,
                                        tint = c.inkMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "No workouts synced on this day. Grant Workouts access in Devices to inspect pace, HR curve, and zones.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.inkMuted
                                )
                            }
                            if (state.rows.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        haptics.tick()
                                        onOpenDevices()
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("workouts_empty_devices_btn")
                                ) {
                                    Text("Manage Health Connect access", color = c.ink)
                                }
                            }
                        }
                    }
                }
            } else {
                items(state.workouts, key = { it.sessionId }) { workout ->
                    WorkoutRowCard(
                        workout = workout,
                        unitSystem = unitSystem,
                        onClick = { onWorkoutClick(workout) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            if (state.rows.isNotEmpty()) {
                item {
                    Text(
                        text = "Daily breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp)
                    )
                }
                items(state.rows, key = { "${it.dateIso}_${it.sourcePackage}" }) { row ->
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        borderWidth = 1.dp,
                        elevation = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .testTag("daily_row_${row.dateIso}")
                            .clickable {
                                haptics.tick()
                                selectedDailyRow = row
                            }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = row.dateIso,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.ink
                                    )
                                    Text(
                                        text = Formatters.formatSourceName(row.sourcePackage),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.inkMuted
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${Formatters.formatSteps(row.steps)} steps",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = c.ink
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = "Open daily summary",
                                        tint = c.inkMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            HorizontalDivider(color = c.outline.copy(alpha = 0.6f))
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Distance: ${Formatters.formatDistance(row.distanceMeters, unitSystem)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.inkMuted
                                )
                                Text(
                                    text = "Active: ${Formatters.formatInt(row.activeCaloriesKcal, " kcal")}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = c.inkMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedDailyRow?.let { row ->
        DailyActivityDetailSheet(
            row = row,
            stepGoal = stepGoal,
            unitSystem = unitSystem,
            onDismiss = { selectedDailyRow = null }
        )
    }

    if (showTrainingLoadSheet) {
        TrainingLoadDetailSheet(
            state = readinessState,
            onJumpToWorkouts = {
                showTrainingLoadSheet = false
                scope.launch { listState.animateScrollToItem(workoutsHeaderIndex) }
            },
            onDismiss = { showTrainingLoadSheet = false }
        )
    }
}

@Composable
private fun StripMetricCell(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
            color = c.ink,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = c.inkMuted,
            maxLines = 1
        )
    }
}

@Composable
private fun WorkoutRowCard(
    workout: WorkoutSessionEntity,
    unitSystem: UnitSystem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        borderWidth = 1.dp,
        elevation = 5.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .testTag("workout_card_${workout.sessionId}")
            .clickable {
                haptics.tick()
                onClick()
            }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(c.emeraldBg)
                    ) {
                        Icon(
                            imageVector = workoutIconFor(workout.exerciseLabel),
                            contentDescription = workout.exerciseLabel,
                            tint = AccentEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = workout.title ?: workout.exerciseLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink,
                            maxLines = 1
                        )
                        Text(
                            text = "${workout.dateIso} · ${workout.exerciseLabel} · ${Formatters.formatSourceName(workout.sourcePackage)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted,
                            maxLines = 1
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = Formatters.formatDurationMinutes(workout.durationMinutes),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = AccentEmerald
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "View workout details",
                        tint = c.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = c.outline.copy(alpha = 0.55f))
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Dist: ${Formatters.formatDistance(workout.distanceMeters, unitSystem)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = c.inkMuted
                )
                Text(
                    text = "Burn: ${Formatters.formatInt(workout.activeCaloriesKcal, " kcal")}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = c.inkMuted
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = AccentHeart,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = Formatters.formatInt(workout.avgHeartRateBpm, " bpm"),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = c.inkMuted
                    )
                }
            }
        }
    }
}
