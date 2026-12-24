package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.WorkoutSessionEntity
import com.example.data.model.DateRangeBounds
import com.example.data.model.Formatters
import com.example.data.model.ProfileMetrics
import com.example.data.model.RangeMode
import com.example.data.model.UnitSystem
import com.example.ui.ActivityTabState
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.MetricPillCard
import com.example.ui.components.RangeControlHeader
import com.example.ui.components.SegmentedSpectrumRing
import com.example.ui.components.SpectrumBarChartCard
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import java.util.Locale

@Composable
fun ActivityScreen(
    state: ActivityTabState,
    profileMetrics: ProfileMetrics,
    rangeMode: RangeMode,
    bounds: DateRangeBounds,
    stepGoal: Int,
    unitSystem: UnitSystem,
    onSelectMode: (RangeMode) -> Unit,
    onShiftPeriod: (Boolean) -> Unit,
    onOpenCustomPicker: () -> Unit,
    onAdjustGoal: (Int) -> Unit
) {
    val c = QoreTheme.colors
    val targetTotal = when (rangeMode) {
        RangeMode.DAY -> stepGoal.toLong()
        else -> (stepGoal * state.totals.recordedDays.coerceAtLeast(1)).toLong()
    }
    val progress = state.totals.steps?.let { (it.toFloat() / targetTotal.coerceAtLeast(1L)).coerceIn(0f, 1f) }
    val stepDelta = Formatters.computePercentDelta(
        state.totals.steps?.toDouble(),
        state.prevTotals.steps?.toDouble()
    )
    val deltaLabel = Formatters.formatDeltaPill(stepDelta)?.let { "↗ $it vs prev" }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas)
    ) {
        AuroraHeaderWash()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Activity",
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.ink
                    )
                    Text(
                        text = "${bounds.formatLabel()} · ${state.totals.recordedDays} active day(s) recorded",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkMuted
                    )
                }
            }

            item {
                RangeControlHeader(
                    rangeMode = rangeMode,
                    bounds = bounds,
                    onSelectMode = onSelectMode,
                    onShiftPeriod = onShiftPeriod,
                    onOpenCustomPicker = onOpenCustomPicker
                )
            }

            // Centered hero spectrum ring (Reference Screenshot 2 aesthetic)
            item {
                Surface(
                    color = c.card,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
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
                                    onClick = { onAdjustGoal(-500) },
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
                                    onClick = { onAdjustGoal(500) },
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

            // Signature rounded spectrum bar chart (Reference Screenshot 3)
            item {
                SpectrumBarChartCard(
                    title = "Steps trend",
                    headlineValue = Formatters.formatSteps(state.totals.steps),
                    deltaBadge = deltaLabel,
                    deltaPositive = (stepDelta ?: 0.0) >= 0.0,
                    points = state.stepsSeries,
                    valueFormatter = { v -> if (v >= 1000) String.format(Locale.getDefault(), "%.1fk", v / 1000) else "${v.toInt()}" }
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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

            // Active Workouts synced via Health Connect (ExerciseSessionRecord)
            item {
                Text(
                    text = "Active workouts (${state.workouts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            if (state.workouts.isEmpty()) {
                item {
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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
                                text = "No workouts synced in this range. Grant Workouts access in Devices to archive exercise sessions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkMuted
                            )
                        }
                    }
                }
            } else {
                items(state.workouts, key = { it.sessionId }) { workout ->
                    WorkoutRowCard(workout = workout, unitSystem = unitSystem)
                }
            }

            if (state.rows.isNotEmpty()) {
                item {
                    Text(
                        text = "Daily breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(state.rows, key = { "${it.dateIso}_${it.sourcePackage}" }) { row ->
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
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
                                Text(
                                    text = "${Formatters.formatSteps(row.steps)} steps",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.ink
                                )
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
    unitSystem: UnitSystem
) {
    val c = QoreTheme.colors
    Surface(
        color = c.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workout_card_${workout.sessionId}")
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
                            imageVector = Icons.Rounded.FitnessCenter,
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
                Text(
                    text = Formatters.formatDurationMinutes(workout.durationMinutes),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = AccentEmerald
                )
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
