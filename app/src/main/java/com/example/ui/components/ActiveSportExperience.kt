package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Formatters
import com.example.data.model.SportMetricField
import com.example.data.model.SportModeSpec
import com.example.data.model.SportsCatalog
import com.example.data.model.UnitSystem
import com.example.data.sports.ActiveSportSessionState
import com.example.data.sports.SportSessionStatus
import com.example.data.sports.SportsSessionTracker
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Unified 3-page immersive Active Sport Studio faithfully integrating all 3 reference screenshots
 * with real bundled athlete photography across ALL 84 sports modes:
 *  - Page 0 (Hero — default): Full-bleed athlete photo + editorial orange highlight title + live BPM callout + frosted focus/goal tray + glowing orange launch orb
 *  - Page 1 (Score): Diagonal-hatched orange horseshoe arc gauge + twin circular-ring frosted mini-cards + photo-backed banner card with white ↗ button
 *  - Page 2 (Track): Full-bleed dark slate topographic map canvas + glowing GPS trail (or circular hero photo portal) + giant duration timer + Kcal · Pause · BPM dock
 */
@Composable
fun ActiveSportExperience(
    session: ActiveSportSessionState,
    mode: SportModeSpec,
    unitSystem: UnitSystem,
    bleConnected: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinishRequest: () -> Unit,
    onIncrementJump: () -> Unit,
    onRequestSensorPermissions: (needsSteps: Boolean, needsLocation: Boolean) -> Unit,
    onOpenBlePairing: () -> Unit
) {
    val haptics = rememberQoreHaptics()
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    var goalMinutes by remember(mode.id) {
        mutableIntStateOf(if (mode.usesGps) 45 else 30)
    }
    var focusZone by remember(mode.id) {
        mutableStateOf(
            when {
                mode.met >= 8.0 -> SessionFocusZone.POWER
                mode.met <= 2.5 -> SessionFocusZone.BALANCE
                else -> SessionFocusZone.MINDSET
            }
        )
    }

    val isRunning = session.status == SportSessionStatus.RUNNING
    val (distVal, distUnit) = SportsCatalog.formatDistanceValueOnly(session.distanceMeters, unitSystem)
    val sportLogo = remember(mode.id) { SportLogos.logoFor(mode) }

    val pulseTransition = rememberInfiniteTransition(label = "studio_pulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.46f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (session.bleHrActive) 950 else 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "studio_halo_scale"
    )
    val haloAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (session.bleHrActive) 950 else 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "studio_halo_alpha"
    )

    BackHandler {
        haptics.tick()
        onFinishRequest()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Shared slate atmospheric background for Page 0/1; Page 2 fades in its full-bleed topographic map behind top chrome
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(StudioSkyTop, StudioSlateMid, StudioAbyssBottom)))
        )
        AnimatedVisibility(
            visible = pagerState.currentPage == 2,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(200))
        ) {
            TopographicFullBleedBackground()
        }

        // Full-bleed swipeable 3-page studio behind the floating top bar
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            when (page) {
                0 -> HeroFocusPage(
                    session = session,
                    mode = mode,
                    sportLogo = sportLogo,
                    distVal = distVal,
                    distUnit = distUnit,
                    goalMinutes = goalMinutes,
                    focusZone = focusZone,
                    bleConnected = bleConnected,
                    onSelectGoalMinutes = { goalMinutes = it },
                    onSelectFocusZone = { focusZone = it },
                    onIncrementJump = onIncrementJump,
                    onRequestSensorPermissions = onRequestSensorPermissions,
                    onOpenBlePairing = onOpenBlePairing,
                    onLaunchTrack = {
                        scope.launch { pagerState.animateScrollToPage(2) }
                    },
                    onOpenScore = {
                        scope.launch { pagerState.animateScrollToPage(1) }
                    }
                )
                1 -> ScoreAndBannerPage(
                    session = session,
                    mode = mode,
                    sportLogo = sportLogo,
                    goalMinutes = goalMinutes,
                    focusZone = focusZone,
                    unitSystem = unitSystem,
                    distVal = distVal,
                    distUnit = distUnit,
                    bleConnected = bleConnected,
                    isRunning = isRunning,
                    onIncrementJump = onIncrementJump,
                    onOpenBlePairing = onOpenBlePairing,
                    onJumpToTrack = {
                        scope.launch { pagerState.animateScrollToPage(2) }
                    }
                )
                else -> LiveTrackPage(
                    session = session,
                    mode = mode,
                    sportLogo = sportLogo,
                    unitSystem = unitSystem,
                    distVal = distVal,
                    distUnit = distUnit,
                    bleConnected = bleConnected,
                    isRunning = isRunning,
                    haloScale = haloScale,
                    haloAlpha = haloAlpha,
                    onPause = onPause,
                    onResume = onResume,
                    onFinishRequest = onFinishRequest,
                    onIncrementJump = onIncrementJump,
                    onRequestSensorPermissions = onRequestSensorPermissions,
                    onOpenBlePairing = onOpenBlePairing
                )
            }
        }

        // Floating Shared Frosted Top Bar over full-bleed photos/map (exact screenshot chrome!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StudioCircleButton(
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Finish or exit session",
                    testTag = "sports_active_back_btn",
                    onClick = {
                        haptics.tick()
                        onFinishRequest()
                    }
                )

                StudioGlassPill(
                    modifier = Modifier.clickable {
                        haptics.tick()
                        val next = (pagerState.currentPage + 1) % 3
                        scope.launch { pagerState.animateScrollToPage(next) }
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isRunning) StudioEmber else Color(0xFFFBBF24))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.1.sp
                            ),
                            color = StudioTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                StudioCircleButton(
                    icon = when (pagerState.currentPage) {
                        0 -> Icons.Rounded.Menu
                        1 -> Icons.Rounded.Map
                        else -> Icons.Rounded.Tune
                    },
                    contentDescription = "Switch workout view",
                    testTag = "sports_view_switch_btn",
                    showAccentDot = bleConnected || (mode.usesGps && session.gpsActive),
                    onClick = {
                        haptics.tick()
                        val next = (pagerState.currentPage + 1) % 3
                        scope.launch { pagerState.animateScrollToPage(next) }
                    }
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Compact 3-page switcher pills: Hero · Score · Track
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val labels = listOf("Hero", "Score", "Track")
                labels.forEachIndexed { idx, label ->
                    val selected = pagerState.currentPage == idx
                    Surface(
                        color = if (selected) StudioEmber.copy(alpha = 0.94f) else Color.Black.copy(alpha = 0.24f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                haptics.tick()
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            }
                            .testTag("sports_page_${label.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = if (selected) Color.White else StudioTextMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Page 0 — Full-Bleed Athlete Hero Focus (exact layout & visual mood of screenshot 1).
 */
@Composable
private fun HeroFocusPage(
    session: ActiveSportSessionState,
    mode: SportModeSpec,
    sportLogo: ImageVector,
    distVal: String,
    distUnit: String,
    goalMinutes: Int,
    focusZone: SessionFocusZone,
    bleConnected: Boolean,
    onSelectGoalMinutes: (Int) -> Unit,
    onSelectFocusZone: (SessionFocusZone) -> Unit,
    onIncrementJump: () -> Unit,
    onRequestSensorPermissions: (needsSteps: Boolean, needsLocation: Boolean) -> Unit,
    onOpenBlePairing: () -> Unit,
    onLaunchTrack: () -> Unit,
    onOpenScore: () -> Unit
) {
    val haptics = rememberQoreHaptics()
    val heroRes = remember(mode.id) { SportMedia.heroDrawableFor(mode) }
    val headline = remember(mode.id) { SportMedia.heroHeadlineFor(mode) }
    val needsSteps = mode.usesSteps && !session.stepPermissionGranted
    val needsLoc = mode.usesGps && !session.locationPermissionGranted

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed studio athlete hero photograph
        SportHeroImage(
            drawableRes = heroRes,
            contentDescription = "${mode.label} athlete hero",
            alignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        )

        // Smooth top slate scrim (seamlessly blends top seam of gym photo + crisp white headline contrast)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color(0xEB18334C),
                            0.42f to Color(0x9E19354F),
                            0.78f to Color(0x3619354F),
                            1f to Color.Transparent
                        )
                    )
                )
        )

        // Bottom atmospheric vignette behind frosted focus tray
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            0.45f to Color(0x66122434),
                            1f to Color(0xE00C1722)
                        )
                    )
                )
        )

        // Foreground editorial title, live telemetry callout, and bottom frosted tray
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 92.dp, bottom = 14.dp)
        ) {
            // Editorial 2-line headline with tight orange highlight rectangle (exact screenshot 1 typography!)
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                Text(
                    text = headline.first,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 35.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.8).sp,
                        lineHeight = 39.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = headline.second,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 35.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.8).sp,
                            lineHeight = 39.sp
                        ),
                        color = Color.White
                    )
                    Box(
                        modifier = Modifier
                            .background(StudioEmber, shape = RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = headline.third,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 35.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.8).sp,
                                lineHeight = 39.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Dotted ember-orange live telemetry callout pointing to frosted BPM pill (exact screenshot 1 element!)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 18.dp, bottom = 18.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .width(86.dp)
                        .height(24.dp)
                ) {
                    val cy = size.height / 2f
                    // Ringed orange origin dot
                    drawCircle(color = Color.White.copy(alpha = 0.28f), radius = 9.dp.toPx(), center = Offset(9.dp.toPx(), cy))
                    drawCircle(color = StudioEmber, radius = 5.dp.toPx(), center = Offset(9.dp.toPx(), cy))

                    // Fine dashed connector line + chevron arrow
                    val startX = 20.dp.toPx()
                    val endX = size.width - 8.dp.toPx()
                    drawLine(
                        color = Color.White.copy(alpha = 0.85f),
                        start = Offset(startX, cy),
                        end = Offset(endX, cy),
                        strokeWidth = 1.3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f),
                        cap = StrokeCap.Round
                    )
                    val arrow = Path().apply {
                        moveTo(endX - 4.dp.toPx(), cy - 4.dp.toPx())
                        lineTo(endX + 1.dp.toPx(), cy)
                        lineTo(endX - 4.dp.toPx(), cy + 4.dp.toPx())
                    }
                    drawPath(
                        path = arrow,
                        color = Color.White.copy(alpha = 0.90f),
                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                StudioGlassCard(
                    shape = RoundedCornerShape(999.dp),
                    topColor = Color(0x66DCEEFF),
                    bottomColor = Color(0x369EBCD6),
                    modifier = Modifier.clickable {
                        haptics.tick()
                        if (!session.bleHrActive) onOpenBlePairing() else onOpenScore()
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Heart rate",
                            tint = if (session.bleHrActive) Color(0xFFFF7A90) else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = session.currentHeartRateBpm?.toString() ?: Formatters.UNAVAILABLE,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Icon(
                            imageVector = sportLogo,
                            contentDescription = mode.label,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Iconic Bottom Frosted Glass Focus & Goal Tray (exact layout of screenshot 1!)
            StudioGlassCard(
                shape = RoundedCornerShape(30.dp),
                topColor = StudioTrayTop,
                bottomColor = StudioTrayBottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    // Top row of 3 focus pills: Power · Mindset · Balance
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SessionFocusZone.entries.forEach { zone ->
                            val selected = focusZone == zone
                            val icon = when (zone) {
                                SessionFocusZone.POWER -> Icons.Rounded.LocalFireDepartment
                                SessionFocusZone.MINDSET -> Icons.Rounded.Psychology
                                SessionFocusZone.BALANCE -> Icons.Rounded.SelfImprovement
                            }
                            Surface(
                                color = if (selected) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selected) Color.White.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        haptics.tick()
                                        onSelectFocusZone(zone)
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) StudioEmberSoft else StudioTextPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = zone.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp
                                        ),
                                        color = StudioTextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Inner frosted live ticker + real goal duration selector (zero fake AI chat!)
                    StudioGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        topColor = Color(0x36FFFFFF),
                        bottomColor = Color(0x18FFFFFF),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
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
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(StudioEmber)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val liveBrief = when {
                                        SportMetricField.DISTANCE in mode.metrics ->
                                            "${SportsCatalog.formatElapsedTimer(session.elapsedSeconds)} · $distVal $distUnit · ${SportsCatalog.formatCaloriesWhole(session.caloriesKcal)} kcal"
                                        SportMetricField.JUMPS in mode.metrics ->
                                            "${SportsCatalog.formatElapsedTimer(session.elapsedSeconds)} · ${SportsCatalog.formatStepsLabel(session.totalJumpsOrSteps)} jumps"
                                        else ->
                                            "${SportsCatalog.formatElapsedTimer(session.elapsedSeconds)} · ${SportsCatalog.formatCaloriesWhole(session.caloriesKcal)} kcal · ${focusZone.label}"
                                    }
                                    Text(
                                        text = liveBrief,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = StudioTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${goalMinutes}m goal",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = StudioEmberSoft
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(15, 30, 45, 60).forEach { mins ->
                                    val chosen = goalMinutes == mins
                                    Surface(
                                        color = if (chosen) StudioEmber else Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                haptics.tick()
                                                onSelectGoalMinutes(mins)
                                            }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = "${mins}m",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Bottom Action Row: [+ · BLE Watch · Sensors] + Glowing Radial Orange Launch Orb (→)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StudioCircleButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = if (SportMetricField.JUMPS in mode.metrics) "Count jump" else "View live score",
                                onClick = {
                                    haptics.tick()
                                    if (SportMetricField.JUMPS in mode.metrics) onIncrementJump() else onOpenScore()
                                }
                            )
                            StudioCircleButton(
                                icon = if (session.bleHrActive) Icons.Rounded.BluetoothConnected else Icons.Rounded.Watch,
                                contentDescription = "Pair heart rate band",
                                testTag = "sports_focus_ble_btn",
                                showAccentDot = bleConnected || session.bleHrActive,
                                onClick = {
                                    haptics.tick()
                                    onOpenBlePairing()
                                }
                            )
                            StudioCircleButton(
                                icon = Icons.Rounded.GpsFixed,
                                contentDescription = "Enable GPS and step sensors",
                                testTag = "sports_focus_perms_btn",
                                showAccentDot = mode.usesGps && session.gpsActive,
                                onClick = {
                                    haptics.tick()
                                    if (needsSteps || needsLoc) {
                                        onRequestSensorPermissions(needsSteps, needsLoc)
                                    } else {
                                        onLaunchTrack()
                                    }
                                }
                            )
                        }

                        // Glowing radial ember-orange launch orb jumping smoothly into Page 2 Live Track
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(Color(0xFFFFCA68), StudioEmber, Color(0xFFDD4B14))
                                    )
                                )
                                .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                                .semantics { contentDescription = "Open live track view" }
                                .clickable {
                                    haptics.confirm()
                                    onLaunchTrack()
                                }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Page 1 — Activity Score, Diagonal-Hatched Horseshoe Gauge & Photo-Backed Banner Card (exact match of screenshot 2).
 */
@Composable
private fun ScoreAndBannerPage(
    session: ActiveSportSessionState,
    mode: SportModeSpec,
    sportLogo: ImageVector,
    goalMinutes: Int,
    focusZone: SessionFocusZone,
    unitSystem: UnitSystem,
    distVal: String,
    distUnit: String,
    bleConnected: Boolean,
    isRunning: Boolean,
    onIncrementJump: () -> Unit,
    onOpenBlePairing: () -> Unit,
    onJumpToTrack: () -> Unit
) {
    val haptics = rememberQoreHaptics()
    val heroRes = remember(mode.id) { SportMedia.heroDrawableFor(mode) }
    val imperial = unitSystem == UnitSystem.IMPERIAL
    val elapsedMinutes = session.elapsedSeconds / 60.0
    val goalProgress = (elapsedMinutes / goalMinutes.coerceAtLeast(1).toDouble()).toFloat().coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = goalProgress,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "goal_arc_progress"
    )
    val percentInt = (goalProgress * 100f).roundToInt()

    val isPace = mode.id in setOf(
        "running", "trail_running", "marathon", "treadmill", "indoor_run",
        "walking", "power_walking", "brisk_walking", "race_walking", "hiking"
    )
    val (spdVal, spdUnit) = SportsSessionTracker.formatSpeedOrPace(
        distanceMeters = session.distanceMeters,
        elapsedSeconds = session.elapsedSeconds,
        speedMps = session.currentSpeedMps,
        isPaceMode = isPace,
        imperial = imperial
    )

    LazyColumn(
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 104.dp,
            bottom = 36.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Profile-style sport avatar + status row matching top of screenshot 2
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, Color.White.copy(alpha = 0.50f), CircleShape)
                    ) {
                        SportHeroImage(
                            drawableRes = heroRes,
                            contentDescription = mode.label,
                            alignment = Alignment.TopCenter,
                            decodeWidthPx = 160,
                            decodeHeightPx = 160,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = StudioTextPrimary
                        )
                        Text(
                            text = "${focusZone.label} focus · ${if (isRunning) "Tracking live" else "Paused"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioTextMuted
                        )
                    }
                }
                StudioCircleButton(
                    icon = if (session.bleHrActive) Icons.Rounded.BluetoothConnected else Icons.Rounded.Watch,
                    contentDescription = "Heart rate sensor",
                    showAccentDot = bleConnected || session.bleHrActive,
                    onClick = {
                        haptics.tick()
                        onOpenBlePairing()
                    }
                )
            }
        }

        // Large Frosted Glass Horseshoe Arc Card with twin circular-ring mini-cards inside
        item {
            StudioGlassCard(
                shape = RoundedCornerShape(28.dp),
                topColor = Color(0x4ADCEEFF),
                bottomColor = Color(0x208DB0CE),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = sportLogo,
                                contentDescription = null,
                                tint = StudioTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Daily Activity",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = StudioTextPrimary
                            )
                            Text(
                                text = "Keep moving toward $goalMinutes min.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // True-circle diagonal-hatched orange horseshoe gauge (zero clipping or squashing)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                    ) {
                        StudioHorseshoeGauge(
                            progress = animatedProgress,
                            hasElapsed = session.elapsedSeconds > 0,
                            modifier = Modifier.fillMaxSize()
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(top = 34.dp)
                        ) {
                            Text(
                                text = "$percentInt",
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontSize = 48.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                    lineHeight = 50.sp
                                ),
                                color = StudioTextPrimary
                            )
                            Text(
                                text = "Activity Score",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = StudioTextMuted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${session.elapsedSeconds / 60L} / $goalMinutes min",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                    fontSize = 11.sp
                                ),
                                color = StudioTextMuted.copy(alpha = 0.80f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Twin Frosted Mini-Cards with orange circular progress rings
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val leftMini = when {
                            SportMetricField.STEPS in mode.metrics -> Triple(
                                "Step\nTracker",
                                SportsCatalog.formatStepsLabel(session.steps),
                                "steps"
                            ) to (session.steps / 1000f).coerceIn(0f, 1f)
                            SportMetricField.JUMPS in mode.metrics -> Triple(
                                "Jump\nCounter",
                                SportsCatalog.formatStepsLabel(session.totalJumpsOrSteps),
                                "jumps"
                            ) to (session.totalJumpsOrSteps / 300f).coerceIn(0f, 1f)
                            else -> Triple(
                                "Calories\nBurn",
                                SportsCatalog.formatCaloriesWhole(session.caloriesKcal),
                                "kcal"
                            ) to (session.caloriesKcal.toFloat() / 300f).coerceIn(0f, 1f)
                        }

                        RingMiniGlassCard(
                            title = leftMini.first.first,
                            value = leftMini.first.second,
                            unit = leftMini.first.third,
                            progress = leftMini.second.coerceAtLeast(0.08f),
                            icon = if (SportMetricField.STEPS in mode.metrics) Icons.AutoMirrored.Rounded.DirectionsWalk else sportLogo,
                            modifier = Modifier.weight(1f)
                        )

                        RingMiniGlassCard(
                            title = "Fit\nFlow",
                            value = (session.elapsedSeconds / 60L).toString(),
                            unit = "/ $goalMinutes Min",
                            progress = animatedProgress.coerceAtLeast(0.08f),
                            icon = Icons.Rounded.Bolt,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Photo-backed Banner Card (exact "Morning Run" card with solid white ↗ circle button from screenshot 2!)
        item {
            val bannerPrimary = when {
                SportMetricField.DISTANCE in mode.metrics -> distVal to distUnit
                SportMetricField.JUMPS in mode.metrics -> SportsCatalog.formatStepsLabel(session.totalJumpsOrSteps) to "Jumps"
                SportMetricField.STEPS in mode.metrics -> SportsCatalog.formatStepsLabel(session.steps) to "Steps"
                else -> SportsCatalog.formatCaloriesWhole(session.caloriesKcal) to "Kcal"
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, StudioRimTop.copy(alpha = 0.4f), RoundedCornerShape(24.dp))
                    .clickable {
                        haptics.tick()
                        onJumpToTrack()
                    }
            ) {
                SportHeroImage(
                    drawableRes = heroRes,
                    contentDescription = "${mode.label} live banner",
                    alignment = Alignment.Center,
                    decodeWidthPx = 720,
                    decodeHeightPx = 320,
                    modifier = Modifier.fillMaxSize()
                )
                // Dark readability scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colorStops = arrayOf(
                                    0f to Color(0xC90E1E2C),
                                    0.55f to Color(0x55122536),
                                    1f to Color(0x880E1E2C)
                                )
                            )
                        )
                )
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.18f))
                                    .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = sportLogo,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                Text(
                                    text = if (SportMetricField.DISTANCE in mode.metrics) "$spdVal $spdUnit" else SportsCatalog.formatElapsedTimer(session.elapsedSeconds),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.80f)
                                )
                            }
                        }

                        // Solid warm-white circular ↗ button
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF3F6F9))
                                .semantics { contentDescription = "Open live track" }
                                .clickable {
                                    haptics.tick()
                                    onJumpToTrack()
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NorthEast,
                                contentDescription = null,
                                tint = Color(0xFF152636),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = bannerPrimary.first,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 34.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = bannerPrimary.second,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }
            }
        }

        // Compact Sensor Breakdown for ALL active telemetry fields of this mode
        item {
            StudioGlassCard(
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Live Sensors · ${mode.label}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = StudioTextPrimary
                    )
                    val rows = buildList {
                        add(Triple(Icons.Rounded.LocalFireDepartment, "Calories Burned", "${SportsCatalog.formatCaloriesWhole(session.caloriesKcal)} kcal"))
                        add(Triple(Icons.Rounded.Favorite, "Heart Rate", session.currentHeartRateBpm?.let { "$it bpm" } ?: "${Formatters.UNAVAILABLE} (Tap Pair)"))
                        if (SportMetricField.STEPS in mode.metrics) {
                            add(Triple(Icons.AutoMirrored.Rounded.DirectionsWalk, "Steps", SportsCatalog.formatStepsLabel(session.steps)))
                        }
                        if (SportMetricField.DISTANCE in mode.metrics) {
                            add(Triple(Icons.Rounded.GpsFixed, "Distance", "$distVal $distUnit"))
                            add(Triple(Icons.Rounded.Speed, if (isPace) "Pace" else "Speed", "$spdVal $spdUnit"))
                        }
                        if (SportMetricField.JUMPS in mode.metrics) {
                            add(Triple(sportLogo, "Jumps", SportsCatalog.formatStepsLabel(session.totalJumpsOrSteps)))
                        }
                    }
                    rows.forEach { (ic, lbl, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = ic,
                                    contentDescription = null,
                                    tint = StudioEmberSoft,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioTextMuted
                                )
                            }
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = StudioTextPrimary
                            )
                        }
                    }
                    if (SportMetricField.JUMPS in mode.metrics) {
                        Spacer(modifier = Modifier.height(4.dp))
                        StudioGlassPill(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptics.tick()
                                    onIncrementJump()
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = StudioEmberSoft, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Add Jump (+1)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = StudioTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
