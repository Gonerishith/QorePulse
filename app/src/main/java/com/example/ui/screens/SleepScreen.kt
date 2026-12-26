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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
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
import com.example.data.model.Formatters
import com.example.data.model.SleepSummary
import com.example.data.model.UnitSystem
import com.example.ui.SleepTabState
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.CurvedDateStrip
import com.example.ui.components.CurvedDateStripMath
import com.example.ui.components.SleepBreakdownChartCard
import com.example.ui.components.SleepHypnogramCard
import com.example.ui.components.SleepOvernightVitalsSection
import com.example.ui.components.SleepRadialHeroSection
import com.example.ui.components.SleepSessionDetailSheet
import com.example.ui.components.SleepSessionTimerCard
import com.example.ui.components.SleepTrendMath
import com.example.ui.components.SleepVitals7DayTrendCard
import com.example.ui.components.SpectrumBarChartCard
import com.example.ui.components.WeeklySleepTrendCard
import com.example.ui.components.rememberQoreHaptics
import com.example.ui.theme.AccentSleep
import com.example.ui.theme.QoreTheme
import java.time.LocalDate

@Composable
fun SleepScreen(
    state: SleepTabState,
    selectedDay: LocalDate,
    sleepGoalMinutes: Int,
    unitSystem: UnitSystem = UnitSystem.METRIC,
    onSelectDay: (LocalDate) -> Unit,
    onAdjustSleepGoal: (Int) -> Unit,
    onOpenDevices: () -> Unit
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    var selectedSession by remember { mutableStateOf<SleepSummary?>(null) }
    val latest = state.latest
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
            contentPadding = PaddingValues(top = 0.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CurvedDateStrip(
                    selectedDate = selectedDay,
                    onSelectDate = onSelectDay,
                    accentColor = AccentSleep
                )
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        text = "Sleep",
                        style = MaterialTheme.typography.headlineLarge,
                        color = c.ink
                    )
                    Text(
                        text = "${CurvedDateStripMath.formatReadableDaySubtitle(selectedDay)} · ${state.sessions.size} session(s) recorded",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkMuted
                    )
                }
            }

            item {
                SleepRadialHeroSection(
                    sessions = state.sessions,
                    sleepGoalMinutes = sleepGoalMinutes,
                    onAdjustSleepGoal = onAdjustSleepGoal,
                    onOpenSessionDetail = { selectedSession = it },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Dedicated Sleep Session Stopwatch & Timer Card
            item {
                SleepSessionTimerCard(
                    sleepGoalMinutes = sleepGoalMinutes,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Sleep Stage Hypnogram
            item {
                SleepHypnogramCard(
                    stages = latest?.stages.orEmpty(),
                    startMillis = latest?.startEpochMillis ?: 0L,
                    endMillis = latest?.endEpochMillis ?: 1L,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Detailed Proportional Sleep Stage Breakdown Chart
            item {
                SleepBreakdownChartCard(
                    sessions = state.sessions,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // While Sleeping Vitals (Heart Rate, HRV, SpO2, Body/Skin Temperature)
            item {
                SleepOvernightVitalsSection(
                    sessions = state.sessions,
                    unitSystem = unitSystem,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Historical 7-Day Sleep Vitals Trend Comparison Chart
            item {
                SleepVitals7DayTrendCard(
                    trends = state.weeklyVitalTrends,
                    selectedDay = selectedDay,
                    unitSystem = unitSystem,
                    onSelectDay = onSelectDay,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Weekly Sleep Duration & Deep Sleep Trend Chart (Canvas + Average Reference Lines)
            item {
                val trendPoints = state.weeklyTrendPoints.ifEmpty {
                    SleepTrendMath.buildWeeklyPoints(selectedDay, emptyList())
                }
                WeeklySleepTrendCard(
                    points = trendPoints,
                    sleepGoalMinutes = sleepGoalMinutes,
                    selectedDay = selectedDay,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            item {
                SpectrumBarChartCard(
                    title = "Sleep duration",
                    headlineValue = Formatters.formatDurationMinutes(state.avgDurationMinutes),
                    deltaBadge = Formatters.formatDeltaPill(delta)?.let { "↗ $it vs prev" },
                    deltaPositive = (delta ?: 0.0) >= 0.0,
                    points = state.durationSeries,
                    valueFormatter = { v -> Formatters.formatDurationMinutes(v.toInt()) },
                    emptyHint = "No sleep sessions synced for this week",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (state.sessions.isEmpty()) {
                item {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        borderWidth = 1.dp,
                        elevation = 6.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("sleep_empty_guidance")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No sleep session recorded",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.ink
                            )
                            Text(
                                text = "Connect Health Connect and grant Sleep read access, then pull down from the top to sync real sleep duration, efficiency, and stage breakdowns.",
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
                                    .testTag("sleep_empty_devices_btn")
                            ) {
                                Text("Open Devices & Settings", color = c.ink)
                            }
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = "Session log",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                items(state.sessions, key = { it.sessionId }) { session ->
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        borderWidth = 1.dp,
                        elevation = 5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .testTag("sleep_session_${session.sessionId}")
                            .clickable {
                                haptics.tick()
                                selectedSession = session
                            }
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
            unitSystem = unitSystem,
            onDismiss = { selectedSession = null }
        )
    }
}
