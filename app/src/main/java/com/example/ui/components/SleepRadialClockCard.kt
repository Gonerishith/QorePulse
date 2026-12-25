package com.example.ui.components

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.data.model.SleepStageBlock
import com.example.data.model.SleepStageType
import com.example.data.model.SleepSummary
import com.example.ui.theme.QoreTheme
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// Refined arctic sleep dial & bento colors (no neon magenta/pink)
private val DialDeepBlue = Color(0xFF2563EB)
private val DialRemPink = Color(0xFF06B6D4)
private val DialLightSlate = Color(0xFF7B8FA8)
private val DialAwakeLime = Color(0xFFE59848)
private val BentoLightStart = Color(0xFFE6EDF7)
private val BentoLightEnd = Color(0xFFBFCDE0)
private val BentoDeepBlue = Color(0xFF1D4ED8)
private val BentoRemPink = Color(0xFF0891B2)
private val BentoAwakeLime = Color(0xFFD98A3C)
private val BentoDarkInk = Color(0xFF0F172A)

data class SleepDialTick(
    val clockDegreesFromTop: Float,
    val stage: SleepStageType?,
    val inSleepWindow: Boolean
)

object SleepDialMath {

    const val TOTAL_TICKS = 120

    fun clockDegreesFromTop(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): Float {
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        val hour12 = (zdt.hour % 12) + (zdt.minute / 60f) + (zdt.second / 3600f)
        return ((hour12 / 12f) * 360f) % 360f
    }

    fun sweepDegrees(startMillis: Long, endMillis: Long): Float {
        val durationHours = ((endMillis - startMillis).coerceAtLeast(0L).toFloat()) / 3_600_000f
        return ((durationHours / 12f) * 360f).coerceIn(0f, 359f)
    }

    fun buildDialTicks(
        startMillis: Long,
        endMillis: Long,
        stages: List<SleepStageBlock>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<SleepDialTick> {
        if (endMillis <= startMillis) {
            return (0 until TOTAL_TICKS).map { idx ->
                SleepDialTick(
                    clockDegreesFromTop = (idx.toFloat() / TOTAL_TICKS) * 360f,
                    stage = null,
                    inSleepWindow = false
                )
            }
        }
        val startDeg = clockDegreesFromTop(startMillis, zoneId)
        val sweepDeg = sweepDegrees(startMillis, endMillis).coerceAtLeast(1f)
        val totalMs = (endMillis - startMillis).toDouble()

        return (0 until TOTAL_TICKS).map { idx ->
            val deg = (idx.toFloat() / TOTAL_TICKS) * 360f
            val offsetDeg = (deg - startDeg + 360f) % 360f
            val inWindow = offsetDeg <= sweepDeg
            val stage = if (inWindow) {
                val frac = (offsetDeg / sweepDeg).coerceIn(0f, 1f)
                val ts = startMillis + (frac * totalMs).toLong()
                stages.firstOrNull { ts in it.startEpochMillis..it.endEpochMillis }?.stage
                    ?: if (stages.isEmpty()) SleepStageType.SLEEPING else SleepStageType.LIGHT
            } else {
                null
            }
            SleepDialTick(
                clockDegreesFromTop = deg,
                stage = stage,
                inSleepWindow = inWindow
            )
        }
    }

    fun computeBedtimeStatusLabel(
        now: LocalTime,
        bedtimeMinutesFromMidnight: Int
    ): String {
        val nowMins = now.hour * 60 + now.minute
        val minsUntil = (bedtimeMinutesFromMidnight - nowMins + 1440) % 1440
        val minsSince = (nowMins - bedtimeMinutesFromMidnight + 1440) % 1440
        return when {
            minsUntil == 0 -> "Bedtime is right now"
            minsSince in 1..180 -> "Wind-down active · ${Formatters.formatDurationMinutes(minsSince)} past target"
            else -> "Starts in ${Formatters.formatDurationMinutes(minsUntil)}"
        }
    }

    fun formatMinutesOfDay(minutesFromMidnight: Int): String {
        val clamped = ((minutesFromMidnight % 1440) + 1440) % 1440
        val time = LocalTime.of(clamped / 60, clamped % 60)
        return time.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
    }

    /**
     * Returns whether a dial tick should pop up when the user presses and holds [focusedStage].
     * When a sleep session lacks granular stage records, fallback [SleepStageType.SLEEPING]
     * ticks are left unmatched unless [focusedStage] is null.
     */
    fun tickMatchesStage(tickStage: SleepStageType?, focusedStage: SleepStageType?): Boolean {
        if (focusedStage == null || tickStage == null) return false
        return tickStage == focusedStage
    }
}

private object SleepWindDownPrefs {
    private const val PREFS_NAME = "qorepulse_sleep_timer"
    private const val KEY_ENABLED = "wind_down_enabled"
    private const val KEY_BEDTIME_MINS = "wind_down_bedtime_mins"
    private const val DEFAULT_BEDTIME_MINS = 22 * 60 + 40 // 10:40 PM

    fun load(context: Context): Pair<Boolean, Int> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        val mins = prefs.getInt(KEY_BEDTIME_MINS, DEFAULT_BEDTIME_MINS).coerceIn(0, 1439)
        return enabled to mins
    }

    fun save(context: Context, enabled: Boolean, bedtimeMinutes: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_BEDTIME_MINS, ((bedtimeMinutes % 1440) + 1440) % 1440)
            .apply()
    }
}

/**
 * Full-bleed Sleep Hero combining:
 * 1. Header with night switcher ("Last night · Mon 9 to Tue 10 Nov")
 * 2. 12-hour Circular Radial Sleep Stage Dial with bedtime & wake-up timestamps on the ring
 * 3. Asymmetric 2-column Stage Bento Grid (Light tall tile + Deep / REM / Awake stacked tiles)
 * 4. Dedicated Went to Sleep & Woke Up timing grid box
 * 5. Interactive Bedtime Wind-down Timer card with live countdown
 *
 * Strictly zero fake data: displays "—" and ghost dial when no Sleep Connect session exists.
 */
@Composable
fun SleepRadialHeroSection(
    sessions: List<SleepSummary>,
    sleepGoalMinutes: Int,
    onAdjustSleepGoal: (Int) -> Unit,
    onOpenSessionDetail: (SleepSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val context = LocalContext.current
    var selectedIdx by remember(sessions.size, sessions.firstOrNull()?.sessionId) {
        mutableIntStateOf(0)
    }
    val session = sessions.getOrNull(selectedIdx)

    val zone = remember { ZoneId.systemDefault() }
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val dialTimeFmt = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()) }

    val bedTimeText = remember(session?.startEpochMillis) {
        session?.let {
            Instant.ofEpochMilli(it.startEpochMillis).atZone(zone).format(timeFmt)
        } ?: Formatters.UNAVAILABLE
    }
    val wakeTimeText = remember(session?.endEpochMillis) {
        session?.let {
            Instant.ofEpochMilli(it.endEpochMillis).atZone(zone).format(timeFmt)
        } ?: Formatters.UNAVAILABLE
    }
    val bedDialLabel = remember(session?.startEpochMillis) {
        session?.let {
            Instant.ofEpochMilli(it.startEpochMillis).atZone(zone).format(dialTimeFmt)
        }
    }
    val wakeDialLabel = remember(session?.endEpochMillis) {
        session?.let {
            Instant.ofEpochMilli(it.endEpochMillis).atZone(zone).format(dialTimeFmt)
        }
    }

    val headerTitle = when (selectedIdx) {
        0 -> if (session != null) "Last night" else "No sleep logged"
        else -> "Sleep night"
    }
    val headerSubtitle = remember(session) {
        if (session == null) {
            "Sync Health Connect to view sleep clock"
        } else {
            val startD = Instant.ofEpochMilli(session.startEpochMillis).atZone(zone).toLocalDate()
            val endD = Instant.ofEpochMilli(session.endEpochMillis).atZone(zone).toLocalDate()
            if (startD == endD) {
                startD.format(dateFmt)
            } else {
                "${startD.format(dateFmt)} to ${endD.format(dateFmt)}"
            }
        }
    }

    val bedDateLabel = remember(session?.startEpochMillis) {
        session?.let {
            Instant.ofEpochMilli(it.startEpochMillis).atZone(zone).toLocalDate().format(dateFmt)
        } ?: "Bedtime"
    }
    val wakeInBedLabel = remember(session) {
        if (session == null) {
            "Wake up"
        } else {
            val inBedMins = ((session.endEpochMillis - session.startEpochMillis) / 60_000L).toInt().coerceAtLeast(0)
            "${Formatters.formatDurationMinutes(inBedMins)} in bed"
        }
    }

    // Wind-down timer state persisted locally
    val initialTimer = remember { SleepWindDownPrefs.load(context) }
    var windDownEnabled by remember { mutableStateOf(initialTimer.first) }
    var bedtimeMinutes by remember { mutableIntStateOf(initialTimer.second) }
    var nowTime by remember { mutableStateOf(LocalTime.now()) }

    LaunchedEffect(windDownEnabled) {
        while (windDownEnabled) {
            nowTime = LocalTime.now()
            delay(30_000L)
        }
    }

    // Active press-and-hold stage highlight (resets immediately on release or night change)
    var pressedStage by remember(selectedIdx, session?.sessionId) {
        mutableStateOf<SleepStageType?>(null)
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(30.dp),
        borderWidth = 1.dp,
        elevation = if (c.isDark) 12.dp else 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sleep_radial_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ── Header with Night Navigation ─────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        if (selectedIdx < sessions.lastIndex) {
                            haptics.tick()
                            selectedIdx++
                        }
                    },
                    enabled = selectedIdx < sessions.lastIndex,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.ghostTrack.copy(alpha = if (selectedIdx < sessions.lastIndex) 0.8f else 0.3f))
                        .testTag("sleep_prev_night_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Older sleep night",
                        tint = if (selectedIdx < sessions.lastIndex) c.ink else c.inkMuted.copy(alpha = 0.4f)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink
                    )
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        if (selectedIdx > 0) {
                            haptics.tick()
                            selectedIdx--
                        }
                    },
                    enabled = selectedIdx > 0,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(c.ghostTrack.copy(alpha = if (selectedIdx > 0) 0.8f else 0.3f))
                        .testTag("sleep_next_night_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Newer sleep night",
                        tint = if (selectedIdx > 0) c.ink else c.inkMuted.copy(alpha = 0.4f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ── 12-Hour Radial Sleep Stage Clock ─────────────────────────────
            SleepRadialClockDial(
                session = session,
                bedDialLabel = bedDialLabel,
                wakeDialLabel = wakeDialLabel,
                focusedStage = pressedStage,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (session != null) {
                            Modifier.clickable {
                                haptics.tick()
                                onOpenSessionDetail(session)
                            }
                        } else {
                            Modifier
                        }
                    )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // ── Stage Bento Grid (Light tall left + Deep / REM / Awake stacked right) ──
            SleepBentoStageGrid(
                session = session,
                pressedStage = pressedStage,
                onPressStage = { stage -> pressedStage = stage }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ── Bedtime & Wake-up Time Grid Box ──────────────────────────────
            SleepTimesGridRow(
                bedTimeText = bedTimeText,
                bedSubText = bedDateLabel,
                wakeTimeText = wakeTimeText,
                wakeSubText = wakeInBedLabel
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ── Bedtime Wind-Down Timer Card ─────────────────────────────────
            SleepWindDownTimerBar(
                enabled = windDownEnabled,
                bedtimeMinutes = bedtimeMinutes,
                statusText = if (windDownEnabled) {
                    SleepDialMath.computeBedtimeStatusLabel(nowTime, bedtimeMinutes)
                } else {
                    "Tap toggle to start bedtime countdown"
                },
                onToggle = { enabled ->
                    haptics.tick()
                    windDownEnabled = enabled
                    nowTime = LocalTime.now()
                    SleepWindDownPrefs.save(context, enabled, bedtimeMinutes)
                },
                onShiftBedtime = { delta ->
                    haptics.tick()
                    bedtimeMinutes = ((bedtimeMinutes + delta) % 1440 + 1440) % 1440
                    nowTime = LocalTime.now()
                    SleepWindDownPrefs.save(context, windDownEnabled, bedtimeMinutes)
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ── Nightly Sleep Target Stepper (preserved) ─────────────────────
            Surface(
                color = c.ghostTrack.copy(alpha = if (c.isDark) 0.55f else 0.7f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, c.outline.copy(alpha = 0.6f)),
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
                            onAdjustSleepGoal(-30)
                        },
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
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = c.ink
                        )
                        Text(
                            text = "Nightly target",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted
                        )
                    }
                    IconButton(
                        onClick = {
                            haptics.tick()
                            onAdjustSleepGoal(30)
                        },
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

@Composable
private fun SleepRadialClockDial(
    session: SleepSummary?,
    bedDialLabel: String?,
    wakeDialLabel: String?,
    focusedStage: SleepStageType?,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val zone = remember { ZoneId.systemDefault() }
    val ticks = remember(session) {
        if (session != null) {
            SleepDialMath.buildDialTicks(
                startMillis = session.startEpochMillis,
                endMillis = session.endEpochMillis,
                stages = session.stages,
                zoneId = zone
            )
        } else {
            SleepDialMath.buildDialTicks(0L, 0L, emptyList(), zone)
        }
    }

    var revealed by remember(session?.sessionId) { mutableStateOf(false) }
    LaunchedEffect(session?.sessionId) { revealed = true }
    val dialReveal by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "sleep_dial_reveal"
    )

    // Keep the most recently pressed stage alive during release animation so ticks retract smoothly
    var activeVisualStage by remember { mutableStateOf<SleepStageType?>(null) }
    LaunchedEffect(focusedStage) {
        if (focusedStage != null) {
            activeVisualStage = focusedStage
        }
    }
    val stageFocus by animateFloatAsState(
        targetValue = if (focusedStage != null) 1f else 0f,
        animationSpec = spring(
            dampingRatio = if (focusedStage != null) Spring.DampingRatioMediumBouncy else Spring.DampingRatioNoBouncy,
            stiffness = if (focusedStage != null) Spring.StiffnessMedium else Spring.StiffnessMediumLow
        ),
        label = "sleep_stage_pop_focus"
    )
    LaunchedEffect(stageFocus, focusedStage) {
        if (focusedStage == null && stageFocus <= 0.01f) {
            activeVisualStage = null
        }
    }

    val startDeg = remember(session) {
        session?.let { SleepDialMath.clockDegreesFromTop(it.startEpochMillis, zone) }
    }
    val endDeg = remember(session) {
        session?.let { SleepDialMath.clockDegreesFromTop(it.endEpochMillis, zone) }
    }

    Box(
        modifier = modifier.height(268.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(256.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension * 0.42f
            val totalTicks = ticks.size
            val activeCount = (totalTicks * dialReveal).roundToInt().coerceIn(0, totalTicks)
            val ghostColor = c.inkMuted.copy(alpha = if (c.isDark) 0.24f else 0.22f)
            val dimGhostColor = c.inkMuted.copy(alpha = if (c.isDark) 0.11f else 0.12f)
            val hasFocus = activeVisualStage != null && stageFocus > 0.01f

            ticks.forEachIndexed { idx, tick ->
                val angleRad = ((tick.clockDegreesFromTop - 90f) * (PI / 180.0))
                val cosA = cos(angleRad).toFloat()
                val sinA = sin(angleRad).toFloat()

                val isRevealed = idx <= activeCount
                val isStageMatch = hasFocus && tick.inSleepWindow && isRevealed &&
                    SleepDialMath.tickMatchesStage(tick.stage, activeVisualStage)

                val (baseLen, baseWidth, baseColor) = if (tick.inSleepWindow && isRevealed) {
                    when (tick.stage) {
                        SleepStageType.DEEP -> Triple(26.dp.toPx(), 2.8.dp.toPx(), DialDeepBlue)
                        SleepStageType.REM -> Triple(20.dp.toPx(), 2.6.dp.toPx(), DialRemPink)
                        SleepStageType.AWAKE -> Triple(12.dp.toPx(), 2.6.dp.toPx(), DialAwakeLime)
                        SleepStageType.LIGHT -> Triple(19.dp.toPx(), 2.4.dp.toPx(), DialLightSlate)
                        SleepStageType.SLEEPING, null -> Triple(18.dp.toPx(), 2.4.dp.toPx(), DialLightSlate)
                    }
                } else {
                    Triple(7.dp.toPx(), 1.4.dp.toPx(), ghostColor)
                }

                val outerPushPx: Float
                val tickLen: Float
                val tickWidth: Float
                val tickColor: Color

                if (hasFocus) {
                    val f = stageFocus.coerceIn(0f, 1f)
                    if (isStageMatch) {
                        // Matching stage lines pop outward and expand with full stage color
                        outerPushPx = 10.dp.toPx() * stageFocus
                        tickLen = baseLen + 6.dp.toPx() * stageFocus
                        tickWidth = baseWidth + 1.6.dp.toPx() * f
                        tickColor = baseColor
                    } else if (tick.inSleepWindow && isRevealed) {
                        // Non-matching sleep lines recede to faint empty-style ghost ticks
                        outerPushPx = 0f
                        tickLen = baseLen + (7.dp.toPx() - baseLen) * f
                        tickWidth = baseWidth + (1.3.dp.toPx() - baseWidth) * f
                        tickColor = lerp(baseColor, dimGhostColor, f)
                    } else {
                        outerPushPx = 0f
                        tickLen = baseLen
                        tickWidth = baseWidth
                        tickColor = lerp(ghostColor, dimGhostColor, f)
                    }
                } else {
                    outerPushPx = 0f
                    tickLen = baseLen
                    tickWidth = baseWidth
                    tickColor = baseColor
                }

                val rOuter = outerR + outerPushPx
                val rInner = rOuter - tickLen
                val startPt = Offset(
                    x = center.x + rOuter * cosA,
                    y = center.y + rOuter * sinA
                )
                val endPt = Offset(
                    x = center.x + rInner * cosA,
                    y = center.y + rInner * sinA
                )

                // Soft color halo behind popped-up ticks so the active stage reads immediately
                if (isStageMatch && stageFocus > 0.05f) {
                    drawLine(
                        color = baseColor.copy(alpha = 0.28f * stageFocus.coerceIn(0f, 1f)),
                        start = startPt,
                        end = endPt,
                        strokeWidth = tickWidth + 6.dp.toPx() * stageFocus.coerceIn(0f, 1f),
                        cap = StrokeCap.Round
                    )
                }

                drawLine(
                    color = tickColor,
                    start = startPt,
                    end = endPt,
                    strokeWidth = tickWidth,
                    cap = StrokeCap.Round
                )
            }
        }

        // Start & Wake-up time markers positioned outside the radial ring (softly dim while pressing a stage)
        val markerAlpha = (1f - 0.55f * stageFocus.coerceIn(0f, 1f))
        if (startDeg != null && bedDialLabel != null) {
            DialEdgeTimeLabel(
                text = bedDialLabel,
                clockDegreesFromTop = startDeg,
                alpha = markerAlpha,
                tag = "sleep_dial_start_time"
            )
        }
        if (endDeg != null && wakeDialLabel != null) {
            DialEdgeTimeLabel(
                text = wakeDialLabel,
                clockDegreesFromTop = endDeg,
                alpha = markerAlpha,
                tag = "sleep_dial_wake_time"
            )
        }

        // Center Duration Readout — crossfades smoothly to the held stage's duration & color
        AnimatedContent(
            targetState = focusedStage,
            transitionSpec = {
                fadeIn(tween(140)) togetherWith fadeOut(tween(120))
            },
            label = "sleep_dial_center_content"
        ) { stage ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    stage != null -> {
                        val (stageMins, stageLabel, stageColor) = when (stage) {
                            SleepStageType.LIGHT -> Triple(session?.lightMinutes, "light sleep", DialLightSlate)
                            SleepStageType.DEEP -> Triple(session?.deepMinutes, "deep sleep", DialDeepBlue)
                            SleepStageType.REM -> Triple(session?.remMinutes, "REM sleep", DialRemPink)
                            SleepStageType.AWAKE -> Triple(session?.awakeMinutes, "awake", DialAwakeLime)
                            SleepStageType.SLEEPING -> Triple(session?.totalMinutes, "asleep", c.ink)
                        }
                        if (stageMins != null) {
                            StyledDurationText(
                                minutes = stageMins,
                                numberColor = stageColor,
                                unitColor = stageColor.copy(alpha = 0.70f),
                                fontSizeSp = 36
                            )
                        } else {
                            Text(
                                text = Formatters.UNAVAILABLE,
                                fontSize = 36.sp,
                                fontWeight = FontWeight.Bold,
                                color = stageColor
                            )
                        }
                        Text(
                            text = stageLabel,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = stageColor.copy(alpha = 0.9f),
                            modifier = Modifier.testTag("sleep_dial_focused_label")
                        )
                    }

                    session != null -> {
                        val h = session.totalMinutes / 60
                        val m = session.totalMinutes % 60
                        Text(
                            text = buildAnnotatedString {
                                if (h > 0) {
                                    withStyle(SpanStyle(color = c.ink, fontWeight = FontWeight.Bold)) {
                                        append("$h")
                                    }
                                    withStyle(SpanStyle(color = c.inkMuted, fontWeight = FontWeight.Medium)) {
                                        append("h ")
                                    }
                                }
                                withStyle(SpanStyle(color = c.ink, fontWeight = FontWeight.Bold)) {
                                    append("$m")
                                }
                                withStyle(SpanStyle(color = c.inkMuted, fontWeight = FontWeight.Medium)) {
                                    append("m")
                                }
                            },
                            fontSize = 36.sp,
                            letterSpacing = (-1.0).sp,
                            modifier = Modifier.testTag("sleep_dial_center_duration")
                        )
                        Text(
                            text = "asleep",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkMuted
                        )
                    }

                    else -> {
                        Text(
                            text = Formatters.UNAVAILABLE,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.ink
                        )
                        Text(
                            text = "No sleep synced",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.inkMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DialEdgeTimeLabel(
    text: String,
    clockDegreesFromTop: Float,
    alpha: Float,
    tag: String
) {
    val c = QoreTheme.colors
    val angleRad = ((clockDegreesFromTop - 90f) * (PI / 180.0))
    val radiusDp = 123f
    val xOffset = (radiusDp * cos(angleRad)).dp
    val yOffset = (radiusDp * sin(angleRad)).dp

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = c.inkMuted,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .offset(x = xOffset, y = yOffset)
                .graphicsLayer { this.alpha = alpha }
                .testTag(tag)
        )
    }
}

private fun Modifier.stageHoldGesture(
    stage: SleepStageType,
    haptics: QoreHaptics,
    onPressStage: (SleepStageType?) -> Unit
): Modifier = this.pointerInput(stage) {
    detectTapGestures(
        onPress = {
            haptics.tick()
            onPressStage(stage)
            try {
                awaitRelease()
            } finally {
                onPressStage(null)
            }
        }
    )
}

@Composable
private fun SleepBentoStageGrid(
    session: SleepSummary?,
    pressedStage: SleepStageType?,
    onPressStage: (SleepStageType?) -> Unit
) {
    val haptics = rememberQoreHaptics()
    val totalAsleep = ((session?.deepMinutes ?: 0) + (session?.lightMinutes ?: 0) + (session?.remMinutes ?: 0))
    val lightSub = when {
        session?.lightMinutes == null -> "No stage data"
        totalAsleep > 0 && session.lightMinutes > totalAsleep / 2 -> "over half the night"
        totalAsleep > 0 -> "${((session.lightMinutes.toFloat() / totalAsleep) * 100f).roundToInt()}% of sleep"
        else -> "light sleep"
    }

    val lightScale by animateFloatAsState(
        targetValue = if (pressedStage == SleepStageType.LIGHT) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bento_light_scale"
    )
    val deepScale by animateFloatAsState(
        targetValue = if (pressedStage == SleepStageType.DEEP) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bento_deep_scale"
    )
    val remScale by animateFloatAsState(
        targetValue = if (pressedStage == SleepStageType.REM) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bento_rem_scale"
    )
    val awakeScale by animateFloatAsState(
        targetValue = if (pressedStage == SleepStageType.AWAKE) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "bento_awake_scale"
    )

    val lightAlpha by animateFloatAsState(
        targetValue = if (pressedStage != null && pressedStage != SleepStageType.LIGHT) 0.48f else 1f,
        animationSpec = tween(150),
        label = "bento_light_alpha"
    )
    val deepAlpha by animateFloatAsState(
        targetValue = if (pressedStage != null && pressedStage != SleepStageType.DEEP) 0.48f else 1f,
        animationSpec = tween(150),
        label = "bento_deep_alpha"
    )
    val remAlpha by animateFloatAsState(
        targetValue = if (pressedStage != null && pressedStage != SleepStageType.REM) 0.48f else 1f,
        animationSpec = tween(150),
        label = "bento_rem_alpha"
    )
    val awakeAlpha by animateFloatAsState(
        targetValue = if (pressedStage != null && pressedStage != SleepStageType.AWAKE) 0.48f else 1f,
        animationSpec = tween(150),
        label = "bento_awake_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .testTag("sleep_bento_grid"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left Tall Card: Light Sleep (press & hold to pop up Light lines on dial)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = lightScale
                    scaleY = lightScale
                    alpha = lightAlpha
                }
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(BentoLightStart, BentoLightEnd)
                    )
                )
                .then(
                    if (pressedStage == SleepStageType.LIGHT) {
                        Modifier.border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
                    } else Modifier
                )
                .stageHoldGesture(SleepStageType.LIGHT, haptics, onPressStage)
                .semantics {
                    contentDescription = "Light sleep ${Formatters.formatDurationMinutes(session?.lightMinutes)}. Press and hold to highlight on dial."
                }
                .testTag("sleep_bento_light")
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Light",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = BentoDarkInk
                    )
                    Text(
                        text = lightSub,
                        style = MaterialTheme.typography.labelSmall,
                        color = BentoDarkInk.copy(alpha = 0.65f)
                    )
                }
                Spacer(modifier = Modifier.height(28.dp))
                StyledDurationText(
                    minutes = session?.lightMinutes,
                    numberColor = BentoDarkInk,
                    unitColor = BentoDarkInk.copy(alpha = 0.62f),
                    fontSizeSp = 28
                )
            }
        }

        // Right Column: Deep + REM + Awake pill (press & hold any card to pop up its lines on dial)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Deep Blue Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = deepScale
                        scaleY = deepScale
                        alpha = deepAlpha
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .background(BentoDeepBlue)
                    .then(
                        if (pressedStage == SleepStageType.DEEP) {
                            Modifier.border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                        } else Modifier
                    )
                    .stageHoldGesture(SleepStageType.DEEP, haptics, onPressStage)
                    .semantics {
                        contentDescription = "Deep sleep ${Formatters.formatDurationMinutes(session?.deepMinutes)}. Press and hold to highlight on dial."
                    }
                    .testTag("sleep_bento_deep")
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Deep",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    StyledDurationText(
                        minutes = session?.deepMinutes,
                        numberColor = Color.White,
                        unitColor = Color.White.copy(alpha = 0.72f),
                        fontSizeSp = 24
                    )
                }
            }

            // REM Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = remScale
                        scaleY = remScale
                        alpha = remAlpha
                    }
                    .clip(RoundedCornerShape(20.dp))
                    .background(BentoRemPink)
                    .then(
                        if (pressedStage == SleepStageType.REM) {
                            Modifier.border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                        } else Modifier
                    )
                    .stageHoldGesture(SleepStageType.REM, haptics, onPressStage)
                    .semantics {
                        contentDescription = "REM sleep ${Formatters.formatDurationMinutes(session?.remMinutes)}. Press and hold to highlight on dial."
                    }
                    .testTag("sleep_bento_rem")
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "REM",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = Color.White.copy(alpha = 0.92f)
                    )
                    StyledDurationText(
                        minutes = session?.remMinutes,
                        numberColor = Color.White,
                        unitColor = Color.White.copy(alpha = 0.74f),
                        fontSizeSp = 24
                    )
                }
            }

            // Awake Pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = awakeScale
                        scaleY = awakeScale
                        alpha = awakeAlpha
                    }
                    .clip(RoundedCornerShape(16.dp))
                    .background(BentoAwakeLime)
                    .then(
                        if (pressedStage == SleepStageType.AWAKE) {
                            Modifier.border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                        } else Modifier
                    )
                    .stageHoldGesture(SleepStageType.AWAKE, haptics, onPressStage)
                    .semantics {
                        contentDescription = "Awake ${Formatters.formatDurationMinutes(session?.awakeMinutes)}. Press and hold to highlight on dial."
                    }
                    .testTag("sleep_bento_awake")
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Awake",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = BentoDarkInk
                    )
                    Text(
                        text = Formatters.formatDurationMinutes(session?.awakeMinutes),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = BentoDarkInk
                    )
                }
            }
        }
    }
}

@Composable
private fun StyledDurationText(
    minutes: Int?,
    numberColor: Color,
    unitColor: Color,
    fontSizeSp: Int
) {
    if (minutes == null) {
        Text(
            text = Formatters.UNAVAILABLE,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Bold,
            color = numberColor
        )
        return
    }
    val h = minutes / 60
    val m = minutes % 60
    Text(
        text = buildAnnotatedString {
            if (h > 0) {
                withStyle(SpanStyle(color = numberColor, fontWeight = FontWeight.Bold)) {
                    append("$h")
                }
                withStyle(SpanStyle(color = unitColor, fontWeight = FontWeight.Medium)) {
                    append("h ")
                }
            }
            if (m > 0 || h == 0) {
                withStyle(SpanStyle(color = numberColor, fontWeight = FontWeight.Bold)) {
                    append("$m")
                }
                withStyle(SpanStyle(color = unitColor, fontWeight = FontWeight.Medium)) {
                    append("m")
                }
            }
        },
        fontSize = fontSizeSp.sp,
        letterSpacing = (-0.5).sp
    )
}

@Composable
private fun SleepTimesGridRow(
    bedTimeText: String,
    bedSubText: String,
    wakeTimeText: String,
    wakeSubText: String
) {
    val c = QoreTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sleep_times_grid"),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Went to sleep box
        Surface(
            color = c.ghostTrack.copy(alpha = if (c.isDark) 0.72f else 0.8f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, c.outline.copy(alpha = 0.55f)),
            modifier = Modifier
                .weight(1f)
                .testTag("sleep_went_to_bed_box")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.NightsStay,
                        contentDescription = null,
                        tint = DialDeepBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Went to sleep",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = bedTimeText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = c.ink
                )
                Text(
                    text = bedSubText,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Woke up box
        Surface(
            color = c.ghostTrack.copy(alpha = if (c.isDark) 0.72f else 0.8f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, c.outline.copy(alpha = 0.55f)),
            modifier = Modifier
                .weight(1f)
                .testTag("sleep_woke_up_box")
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = DialAwakeLime,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Woke up",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = wakeTimeText,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = c.ink
                )
                Text(
                    text = wakeSubText,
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
private fun SleepWindDownTimerBar(
    enabled: Boolean,
    bedtimeMinutes: Int,
    statusText: String,
    onToggle: (Boolean) -> Unit,
    onShiftBedtime: (Int) -> Unit
) {
    val c = QoreTheme.colors
    val bedtimeStr = SleepDialMath.formatMinutesOfDay(bedtimeMinutes)

    Surface(
        color = c.ghostTrack.copy(alpha = if (c.isDark) 0.72f else 0.8f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sleep_wind_down_timer")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = if (enabled) BentoAwakeLime else c.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Wind down at $bedtimeStr",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = c.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = BentoDarkInk,
                        checkedTrackColor = BentoAwakeLime
                    ),
                    modifier = Modifier.testTag("sleep_wind_down_switch")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Adjust bedtime:",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = c.card,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onShiftBedtime(-15) }
                        .testTag("sleep_bedtime_dec")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text("-15m", style = MaterialTheme.typography.labelMedium, color = c.ink)
                    }
                }
                Surface(
                    color = c.card,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onShiftBedtime(15) }
                        .testTag("sleep_bedtime_inc")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text("+15m", style = MaterialTheme.typography.labelMedium, color = c.ink)
                    }
                }
            }
        }
    }
}
