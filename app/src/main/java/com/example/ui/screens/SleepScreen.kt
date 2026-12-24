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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WbTwilight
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
import com.example.data.model.DateRangeBounds
import com.example.data.model.Formatters
import com.example.data.model.RangeMode
import com.example.ui.SleepTabState
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.MetricPillCard
import com.example.ui.components.RangeControlHeader
import com.example.ui.components.SegmentedSpectrumRing
import com.example.ui.components.SleepBreakdownChartCard
import com.example.ui.components.SleepHypnogramCard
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
    onAdjustSleepGoal: (Int) -> Unit
) {
    val c = QoreTheme.colors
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

            if (state.sessions.isNotEmpty()) {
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
                        modifier = Modifier.fillMaxWidth()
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
                            Text(
                                text = Formatters.formatDurationMinutes(session.totalMinutes),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = AccentSleep
                            )
                        }
                    }
                }
            }
        }
    }
}
