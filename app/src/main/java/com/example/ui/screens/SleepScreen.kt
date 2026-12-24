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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DateRangeBounds
import com.example.data.model.Formatters
import com.example.data.model.RangeMode
import com.example.data.model.SleepSummary
import com.example.ui.SleepTabState
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.MetricPillCard
import com.example.ui.components.RangeControlHeader
import com.example.ui.components.SegmentedSpectrumRing
import com.example.ui.components.SleepBreakdownChartCard
import com.example.ui.components.SleepHypnogramCard
import com.example.ui.components.SleepSessionDetailSheet
import com.example.ui.components.SpectrumBarChartCard
import com.example.ui.theme.AccentSleep
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.StageAwake
import com.example.ui.theme.StageDeep
import com.example.ui.theme.StageLight
import com.example.ui.theme.StageRem

@Composable
fun SleepScreen(
    state: SleepTabState,
    rangeMode: RangeMode,
    bounds: DateRangeBounds,
    sleepGoalMinutes: Int,
    onSelectMode: (RangeMode) -> Unit,
    onShiftPeriod: (Boolean) -> Unit,
    onOpenCustomPicker: () -> Unit,
    onAdjustSleepGoal: (Int) -> Unit,
    onSync: () -> Unit,
    onOpenDevices: () -> Unit
) {
    val c = QoreTheme.colors
    var selectedSession by remember { mutableStateOf<SleepSummary?>(null) }
    val latest = state.latest
    val progress = latest?.let { (it.totalMinutes.toFloat() / sleepGoalMinutes.coerceAtLeast(60)).coerceIn(0f, 1f) }
    val delta = Formatters.computePercentDelta(
        state.avgDurationMinutes?.toDouble(),
        state.prevAvgDurationMinutes?.toDouble()
    )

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
                        text = "Sleep",
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.ink
                    )
                    Text(
                        text = "${bounds.formatLabel()} · ${state.sessions.size} session(s) recorded",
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
                        SegmentedSpectrumRing(
                            progress = progress,
                            centerValue = Formatters.formatDurationMinutes(latest?.totalMinutes),
                            caption = latest?.let { Formatters.formatSourceName(it.sourcePackage) } ?: "No sleep logged",
                            size = 180.dp,
                            strokeWidth = 7.dp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        // Target sleep duration stepper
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
                                    onClick = { onAdjustSleepGoal(-30) },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.card)
                                        .testTag("sleep_goal_dec")
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease sleep target", tint = c.ink)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = Formatters.formatDurationMinutes(sleepGoalMinutes),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.ink
                                    )
                                    Text(
                                        text = "Nightly target",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.inkMuted
                                    )
                                }
                                IconButton(
                                    onClick = { onAdjustSleepGoal(30) },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(c.activePill)
                                        .testTag("sleep_goal_inc")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase sleep target", tint = c.onActivePill)
                                }
                            }
                        }
                    }
                }
            }

            // Sleep Stage Hypnogram
            item {
                SleepHypnogramCard(
                    stages = latest?.stages.orEmpty(),
                    startMillis = latest?.startEpochMillis ?: 0L,
                    endMillis = latest?.endEpochMillis ?: 1L
                )
            }

            // Detailed Proportional Sleep Stage Breakdown Chart
            item {
                SleepBreakdownChartCard(sessions = state.sessions)
            }

            item {
                SpectrumBarChartCard(
                    title = "Average sleep duration",
                    headlineValue = Formatters.formatDurationMinutes(state.avgDurationMinutes),
                    deltaBadge = Formatters.formatDeltaPill(delta)?.let { "↗ $it vs prev" },
                    deltaPositive = (delta ?: 0.0) >= 0.0,
                    points = state.durationSeries,
                    valueFormatter = { v -> Formatters.formatDurationMinutes(v.toInt()) },
                    emptyHint = "No sleep sessions synced in this range"
                )
            }

            if (state.sessions.isEmpty()) {
                item {
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sleep_empty_guidance")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No sleep sessions synced",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ink
                            )
                            Text(
                                text = "Connect Health Connect and grant Sleep read access so QorePulse can archive real sleep duration, efficiency, and stage breakdowns.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkMuted
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = onSync,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = c.activePill, contentColor = c.onActivePill),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sleep_empty_sync_btn")
                                ) {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync now")
                                }
                                OutlinedButton(
                                    onClick = onOpenDevices,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sleep_empty_devices_btn")
                                ) {
                                    Text("Open Devices", color = c.ink)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = "Session log",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink
                    )
                }
                items(state.sessions, key = { it.sessionId }) { session ->
                    Surface(
                        color = c.card,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .testTag("sleep_session_${session.sessionId}")
                            .clickable { selectedSession = session }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = session.dateIso,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.ink
                                )
                                Text(
                                    text = "${Formatters.formatSourceName(session.sourcePackage)} · " +
                                        if (session.hasStages) "Stages included" else "Duration only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkMuted
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = Formatters.formatDurationMinutes(session.totalMinutes),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = AccentSleep
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Open sleep night details",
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

    selectedSession?.let { session ->
        SleepSessionDetailSheet(
            session = session,
            onDismiss = { selectedSession = null }
        )
    }
}
