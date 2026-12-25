package com.example.ui.components

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.ui.theme.QoreTheme
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val TimerDeepBlue = Color(0xFF2563EB)
private val TimerRemPink = Color(0xFF06B6D4)
private val TimerLime = Color(0xFF10B981)
private val TimerDarkInk = Color(0xFF0F172A)

enum class SleepTimerMode(val label: String) {
    STOPWATCH("Stopwatch"),
    COUNTDOWN("Countdown")
}

data class SleepStopwatchPersistState(
    val mode: SleepTimerMode = SleepTimerMode.STOPWATCH,
    val stopwatchRunning: Boolean = false,
    val stopwatchStartMillis: Long = 0L,
    val stopwatchAccumulatedMs: Long = 0L,
    val stopwatchFirstStartedMillis: Long = 0L,
    val countdownRunning: Boolean = false,
    val countdownTargetMinutes: Int = 90,
    val countdownEndMillis: Long = 0L,
    val countdownPausedRemainingMs: Long = 90L * 60_000L
)

object SleepTimerMath {

    fun computeElapsedMillis(
        isRunning: Boolean,
        startedAtMillis: Long,
        accumulatedMs: Long,
        nowMillis: Long
    ): Long {
        val activeDelta = if (isRunning && startedAtMillis > 0L) {
            (nowMillis - startedAtMillis).coerceAtLeast(0L)
        } else {
            0L
        }
        return (accumulatedMs.coerceAtLeast(0L) + activeDelta).coerceAtLeast(0L)
    }

    fun computeRemainingMillis(
        isRunning: Boolean,
        endAtMillis: Long,
        pausedRemainingMs: Long,
        nowMillis: Long
    ): Long {
        return if (isRunning && endAtMillis > 0L) {
            (endAtMillis - nowMillis).coerceAtLeast(0L)
        } else {
            pausedRemainingMs.coerceAtLeast(0L)
        }
    }

    fun formatTimerParts(totalSeconds: Long): Triple<String, String, String> {
        val clamped = totalSeconds.coerceAtLeast(0L)
        val hours = clamped / 3600L
        val mins = (clamped % 3600L) / 60L
        val secs = clamped % 60L
        return Triple(
            String.format(Locale.US, "%02d", hours),
            String.format(Locale.US, "%02d", mins),
            String.format(Locale.US, "%02d", secs)
        )
    }

    fun computeProgress(currentSeconds: Long, targetSeconds: Long): Float {
        if (targetSeconds <= 0L) return 0f
        return (currentSeconds.toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)
    }
}

private object SleepTimerPrefs {
    private const val PREFS_NAME = "qorepulse_sleep_stopwatch_prefs"
    private const val KEY_MODE = "mode"
    private const val KEY_SW_RUNNING = "sw_running"
    private const val KEY_SW_START = "sw_start"
    private const val KEY_SW_ACCUM = "sw_accum"
    private const val KEY_SW_FIRST_START = "sw_first_start"
    private const val KEY_CD_RUNNING = "cd_running"
    private const val KEY_CD_TARGET_MINS = "cd_target_mins"
    private const val KEY_CD_END = "cd_end"
    private const val KEY_CD_PAUSED_REM = "cd_paused_rem"

    fun load(context: Context): SleepStopwatchPersistState {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mode = p.getString(KEY_MODE, SleepTimerMode.STOPWATCH.name)
            ?.let { runCatching { SleepTimerMode.valueOf(it) }.getOrNull() }
            ?: SleepTimerMode.STOPWATCH
        val targetMins = p.getInt(KEY_CD_TARGET_MINS, 90).coerceIn(5, 720)
        return SleepStopwatchPersistState(
            mode = mode,
            stopwatchRunning = p.getBoolean(KEY_SW_RUNNING, false),
            stopwatchStartMillis = p.getLong(KEY_SW_START, 0L),
            stopwatchAccumulatedMs = p.getLong(KEY_SW_ACCUM, 0L),
            stopwatchFirstStartedMillis = p.getLong(KEY_SW_FIRST_START, 0L),
            countdownRunning = p.getBoolean(KEY_CD_RUNNING, false),
            countdownTargetMinutes = targetMins,
            countdownEndMillis = p.getLong(KEY_CD_END, 0L),
            countdownPausedRemainingMs = p.getLong(KEY_CD_PAUSED_REM, targetMins.toLong() * 60_000L)
        )
    }

    fun save(context: Context, state: SleepStopwatchPersistState) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, state.mode.name)
            .putBoolean(KEY_SW_RUNNING, state.stopwatchRunning)
            .putLong(KEY_SW_START, state.stopwatchStartMillis)
            .putLong(KEY_SW_ACCUM, state.stopwatchAccumulatedMs)
            .putLong(KEY_SW_FIRST_START, state.stopwatchFirstStartedMillis)
            .putBoolean(KEY_CD_RUNNING, state.countdownRunning)
            .putInt(KEY_CD_TARGET_MINS, state.countdownTargetMinutes)
            .putLong(KEY_CD_END, state.countdownEndMillis)
            .putLong(KEY_CD_PAUSED_REM, state.countdownPausedRemainingMs)
            .apply()
    }
}

/**
 * Dedicated Sleep Session Stopwatch & Timer Card styled after the reference sleep dial & bento UI.
 * Persists wall-clock start/end timestamps locally so elapsed & countdown durations stay accurate
 * across tab switches or app restarts.
 */
@Composable
fun SleepSessionTimerCard(
    sleepGoalMinutes: Int,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }

    var timerState by remember { mutableStateOf(SleepTimerPrefs.load(context)) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val anyRunning = timerState.stopwatchRunning || timerState.countdownRunning
    LaunchedEffect(anyRunning, timerState.mode) {
        if (anyRunning) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                if (timerState.countdownRunning &&
                    SleepTimerMath.computeRemainingMillis(
                        true,
                        timerState.countdownEndMillis,
                        timerState.countdownPausedRemainingMs,
                        nowMillis
                    ) <= 0L
                ) {
                    val finished = timerState.copy(
                        countdownRunning = false,
                        countdownEndMillis = 0L,
                        countdownPausedRemainingMs = 0L
                    )
                    timerState = finished
                    SleepTimerPrefs.save(context, finished)
                    haptics.confirm()
                }
                delay(500L)
            }
        }
    }

    fun updateState(newState: SleepStopwatchPersistState) {
        timerState = newState
        nowMillis = System.currentTimeMillis()
        SleepTimerPrefs.save(context, newState)
    }

    val isStopwatch = timerState.mode == SleepTimerMode.STOPWATCH
    val elapsedMs = SleepTimerMath.computeElapsedMillis(
        isRunning = timerState.stopwatchRunning,
        startedAtMillis = timerState.stopwatchStartMillis,
        accumulatedMs = timerState.stopwatchAccumulatedMs,
        nowMillis = nowMillis
    )
    val remainingMs = SleepTimerMath.computeRemainingMillis(
        isRunning = timerState.countdownRunning,
        endAtMillis = timerState.countdownEndMillis,
        pausedRemainingMs = timerState.countdownPausedRemainingMs,
        nowMillis = nowMillis
    )

    val displaySeconds = if (isStopwatch) elapsedMs / 1000L else (remainingMs + 999L) / 1000L
    val isCurrentModeRunning = if (isStopwatch) timerState.stopwatchRunning else timerState.countdownRunning
    val isCountdownComplete = !isStopwatch && !timerState.countdownRunning && remainingMs == 0L
    val hasStopwatchProgress = isStopwatch && elapsedMs > 0L

    val targetSeconds = if (isStopwatch) {
        sleepGoalMinutes.coerceAtLeast(30) * 60L
    } else {
        timerState.countdownTargetMinutes.coerceAtLeast(1) * 60L
    }
    val progressRatio = if (isStopwatch) {
        SleepTimerMath.computeProgress(displaySeconds, targetSeconds)
    } else {
        val elapsedInCountdown = (targetSeconds - displaySeconds).coerceAtLeast(0L)
        SleepTimerMath.computeProgress(elapsedInCountdown, targetSeconds)
    }

    val statusLabel: String
    val statusBg: Color
    val statusFg: Color
    when {
        isCurrentModeRunning -> {
            statusLabel = "Running"
            statusBg = TimerLime
            statusFg = TimerDarkInk
        }
        isCountdownComplete -> {
            statusLabel = "Complete"
            statusBg = TimerRemPink
            statusFg = TimerDarkInk
        }
        hasStopwatchProgress || (!isStopwatch && remainingMs < timerState.countdownTargetMinutes * 60_000L) -> {
            statusLabel = "Paused"
            statusBg = TimerRemPink.copy(alpha = 0.22f)
            statusFg = TimerRemPink
        }
        else -> {
            statusLabel = "Ready"
            statusBg = c.ghostTrack
            statusFg = c.inkMuted
        }
    }

    val cardBg = if (c.isDark) Color(0xFF0E1119) else c.card
    val cardBorder = if (c.isDark) Color(0xFF23293A) else c.outline.copy(alpha = 0.7f)

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(30.dp),
        border = BorderStroke(1.dp, cardBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("sleep_stopwatch_timer_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(TimerDeepBlue.copy(alpha = if (c.isDark) 0.25f else 0.14f))
                    ) {
                        Icon(
                            imageVector = if (isStopwatch) Icons.Rounded.Timer else Icons.Rounded.HourglassBottom,
                            contentDescription = null,
                            tint = TimerDeepBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Sleep Stopwatch & Timer",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isStopwatch) "Track real time in bed" else "Nap & cycle countdown",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Mode Switcher Pill (Stopwatch / Countdown)
            Surface(
                color = c.ghostTrack.copy(alpha = if (c.isDark) 0.72f else 0.8f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, c.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SleepTimerMode.entries.forEach { mode ->
                        val active = timerState.mode == mode
                        val bg by animateColorAsState(
                            targetValue = if (active) c.activePill else Color.Transparent,
                            animationSpec = tween(180),
                            label = "timer_mode_bg"
                        )
                        val fg by animateColorAsState(
                            targetValue = if (active) c.onActivePill else c.inkMuted,
                            animationSpec = tween(180),
                            label = "timer_mode_fg"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(bg)
                                .semantics { selected = active }
                                .testTag("sleep_timer_mode_${mode.name.lowercase()}")
                                .clickable(role = Role.Tab) {
                                    if (!active) haptics.tick()
                                    updateState(timerState.copy(mode = mode))
                                }
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = fg
                            )
                        }
                    }
                }
            }

            // Radial Tick Dial Readout
            SleepTimerRadialReadout(
                totalSeconds = displaySeconds,
                progressRatio = progressRatio,
                isRunning = isCurrentModeRunning,
                isComplete = isCountdownComplete,
                subtitle = when {
                    isCountdownComplete -> "Timer finished"
                    isStopwatch && isCurrentModeRunning -> "Session active"
                    isStopwatch && hasStopwatchProgress -> "Session paused"
                    isStopwatch -> "Tap Start when going to bed"
                    isCurrentModeRunning -> "Counting down"
                    else -> "${Formatters.formatDurationMinutes(timerState.countdownTargetMinutes)} preset"
                }
            )

            // Reference-style 2-tile Context Row (Started / Target or Preset / Est. Wake)
            val leftLabel: String
            val leftValue: String
            val rightLabel: String
            val rightValue: String

            if (isStopwatch) {
                leftLabel = "Started"
                leftValue = if (timerState.stopwatchFirstStartedMillis > 0L) {
                    Instant.ofEpochMilli(timerState.stopwatchFirstStartedMillis).atZone(zone).format(timeFmt)
                } else {
                    Formatters.UNAVAILABLE
                }
                rightLabel = "Est. wake (${Formatters.formatDurationMinutes(sleepGoalMinutes)})"
                rightValue = if (timerState.stopwatchFirstStartedMillis > 0L) {
                    Instant.ofEpochMilli(
                        timerState.stopwatchFirstStartedMillis + sleepGoalMinutes.toLong() * 60_000L
                    ).atZone(zone).format(timeFmt)
                } else {
                    Formatters.UNAVAILABLE
                }
            } else {
                leftLabel = "Duration"
                leftValue = Formatters.formatDurationMinutes(timerState.countdownTargetMinutes)
                rightLabel = if (timerState.countdownRunning) "Ends at" else "If started now"
                rightValue = Instant.ofEpochMilli(nowMillis + remainingMs).atZone(zone).format(timeFmt)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TimerInfoTile(
                    label = leftLabel,
                    value = leftValue,
                    accentColor = TimerDeepBlue,
                    modifier = Modifier.weight(1f)
                )
                TimerInfoTile(
                    label = rightLabel,
                    value = rightValue,
                    accentColor = if (isCountdownComplete) TimerRemPink else TimerLime,
                    modifier = Modifier.weight(1f)
                )
            }

            // Countdown Presets (20m Power Nap / 45m / 90m Cycle / 8h Goal)
            if (!isStopwatch) {
                val presets = listOf(
                    20 to "20m Nap",
                    45 to "45m",
                    90 to "90m Cycle",
                    sleepGoalMinutes.coerceIn(60, 720) to Formatters.formatDurationMinutes(sleepGoalMinutes)
                ).distinctBy { it.first }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (mins, label) ->
                        val active = timerState.countdownTargetMinutes == mins && !timerState.countdownRunning
                        Surface(
                            color = if (active) TimerDeepBlue else c.ghostTrack.copy(alpha = if (c.isDark) 0.7f else 0.85f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(
                                1.dp,
                                if (active) TimerDeepBlue else c.outline.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("sleep_countdown_preset_$mins")
                                .clickable {
                                    haptics.tick()
                                    updateState(
                                        timerState.copy(
                                            countdownRunning = false,
                                            countdownTargetMinutes = mins,
                                            countdownEndMillis = 0L,
                                            countdownPausedRemainingMs = mins.toLong() * 60_000L
                                        )
                                    )
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (active) Color.White else c.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Primary Controls Row (Start/Pause + Reset)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val primaryLabel = when {
                    isCurrentModeRunning -> "Pause"
                    isStopwatch && hasStopwatchProgress -> "Resume"
                    !isStopwatch && isCountdownComplete -> "Restart"
                    !isStopwatch && remainingMs < timerState.countdownTargetMinutes * 60_000L -> "Resume"
                    else -> "Start"
                }

                Button(
                    onClick = {
                        haptics.confirm()
                        val now = System.currentTimeMillis()
                        if (isStopwatch) {
                            if (timerState.stopwatchRunning) {
                                val newAccum = SleepTimerMath.computeElapsedMillis(
                                    isRunning = true,
                                    startedAtMillis = timerState.stopwatchStartMillis,
                                    accumulatedMs = timerState.stopwatchAccumulatedMs,
                                    nowMillis = now
                                )
                                updateState(
                                    timerState.copy(
                                        stopwatchRunning = false,
                                        stopwatchStartMillis = 0L,
                                        stopwatchAccumulatedMs = newAccum
                                    )
                                )
                            } else {
                                val firstStart = if (timerState.stopwatchFirstStartedMillis > 0L) {
                                    timerState.stopwatchFirstStartedMillis
                                } else {
                                    now
                                }
                                updateState(
                                    timerState.copy(
                                        stopwatchRunning = true,
                                        stopwatchStartMillis = now,
                                        stopwatchFirstStartedMillis = firstStart
                                    )
                                )
                            }
                        } else {
                            if (timerState.countdownRunning) {
                                val rem = SleepTimerMath.computeRemainingMillis(
                                    isRunning = true,
                                    endAtMillis = timerState.countdownEndMillis,
                                    pausedRemainingMs = timerState.countdownPausedRemainingMs,
                                    nowMillis = now
                                )
                                updateState(
                                    timerState.copy(
                                        countdownRunning = false,
                                        countdownEndMillis = 0L,
                                        countdownPausedRemainingMs = rem
                                    )
                                )
                            } else {
                                val remToUse = if (remainingMs > 0L) {
                                    remainingMs
                                } else {
                                    timerState.countdownTargetMinutes.toLong() * 60_000L
                                }
                                updateState(
                                    timerState.copy(
                                        countdownRunning = true,
                                        countdownEndMillis = now + remToUse,
                                        countdownPausedRemainingMs = remToUse
                                    )
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCurrentModeRunning) TimerRemPink else TimerLime,
                        contentColor = TimerDarkInk
                    ),
                    modifier = Modifier
                        .weight(1.5f)
                        .height(48.dp)
                        .testTag("sleep_timer_primary_btn")
                ) {
                    Icon(
                        imageVector = if (isCurrentModeRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                OutlinedButton(
                    onClick = {
                        haptics.confirm()
                        if (isStopwatch) {
                            updateState(
                                timerState.copy(
                                    stopwatchRunning = false,
                                    stopwatchStartMillis = 0L,
                                    stopwatchAccumulatedMs = 0L,
                                    stopwatchFirstStartedMillis = 0L
                                )
                            )
                        } else {
                            updateState(
                                timerState.copy(
                                    countdownRunning = false,
                                    countdownEndMillis = 0L,
                                    countdownPausedRemainingMs = timerState.countdownTargetMinutes.toLong() * 60_000L
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, c.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("sleep_timer_reset_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = c.ink,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.ink
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepTimerRadialReadout(
    totalSeconds: Long,
    progressRatio: Float,
    isRunning: Boolean,
    isComplete: Boolean,
    subtitle: String
) {
    val c = QoreTheme.colors
    val animatedProgress by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "timer_ring_progress"
    )
    val (hh, mm, ss) = remember(totalSeconds) { SleepTimerMath.formatTimerParts(totalSeconds) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(182.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension * 0.46f
            val totalTicks = 72
            val filledTicks = (totalTicks * animatedProgress).roundToInt().coerceIn(0, totalTicks)

            for (i in 0 until totalTicks) {
                val deg = (i.toFloat() / totalTicks) * 360f
                val rad = ((deg - 90f) * (PI / 180.0))
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()

                val isActive = i < filledTicks || (isComplete && i == 0)
                val (len, strokeW, color) = when {
                    isComplete -> Triple(15.dp.toPx(), 2.5.dp.toPx(), TimerRemPink)
                    isActive -> {
                        val tickAccent = when {
                            i < totalTicks / 3 -> TimerDeepBlue
                            i < (totalTicks * 2) / 3 -> TimerRemPink
                            else -> TimerLime
                        }
                        Triple(15.dp.toPx(), 2.5.dp.toPx(), tickAccent)
                    }
                    else -> Triple(
                        7.dp.toPx(),
                        1.4.dp.toPx(),
                        c.inkMuted.copy(alpha = if (c.isDark) 0.28f else 0.24f)
                    )
                }

                drawLine(
                    color = color,
                    start = Offset(center.x + outerR * cosA, center.y + outerR * sinA),
                    end = Offset(center.x + (outerR - len) * cosA, center.y + (outerR - len) * sinA),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (isComplete) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = TimerRemPink,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = c.ink, fontWeight = FontWeight.Bold)) {
                        append(hh)
                    }
                    withStyle(SpanStyle(color = c.inkMuted, fontWeight = FontWeight.Medium)) {
                        append(":")
                    }
                    withStyle(SpanStyle(color = c.ink, fontWeight = FontWeight.Bold)) {
                        append(mm)
                    }
                    withStyle(SpanStyle(color = c.inkMuted, fontWeight = FontWeight.Medium)) {
                        append(":")
                    }
                    withStyle(
                        SpanStyle(
                            color = if (isRunning) TimerLime else c.inkMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    ) {
                        append(ss)
                    }
                },
                fontSize = 30.sp,
                letterSpacing = (-0.5).sp,
                modifier = Modifier.testTag("sleep_timer_readout")
            )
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

@Composable
private fun TimerInfoTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    Surface(
        color = c.ghostTrack.copy(alpha = if (c.isDark) 0.72f else 0.8f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
