package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
import com.example.data.sports.RoutePoint
import com.example.data.sports.SportsSessionTracker
import kotlin.math.roundToInt

/**
 * Full-bleed stylized dark slate-blue topographic map backdrop matched to screenshot 3:
 * contour rings, curved roads, diagonal-hatched ridge overlay, and subtle ember waypoint pins.
 */
@Composable
internal fun TopographicFullBleedBackground(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF172C40), Color(0xFF1D3144), Color(0xFF111C28))
                )
            )
    ) {
        val w = size.width
        val h = size.height

        // Ambient soft depth washes (pure gradients, zero blur passes)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF396182).copy(alpha = 0.30f),
                    1f to Color.Transparent
                ),
                center = Offset(w * 0.25f, h * 0.20f),
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = Offset(w * 0.25f, h * 0.20f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF4F7A9C).copy(alpha = 0.26f),
                    1f to Color.Transparent
                ),
                center = Offset(w * 0.82f, h * 0.62f),
                radius = w * 0.78f
            ),
            radius = w * 0.78f,
            center = Offset(w * 0.82f, h * 0.62f)
        )

        // Organic contour / street curves spanning edge-to-edge
        val roadStroke = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        val thinStroke = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
        val roadColor = Color(0xFF0A141E).copy(alpha = 0.42f)
        val contourColor = Color.White.copy(alpha = 0.06f)

        val road1 = Path().apply {
            moveTo(-w * 0.08f, h * 0.14f)
            cubicTo(w * 0.24f, h * 0.06f, w * 0.42f, h * 0.22f, w * 0.78f, h * 0.09f)
            lineTo(w * 1.1f, h * 0.16f)
        }
        drawPath(road1, color = roadColor, style = roadStroke)

        val road2 = Path().apply {
            moveTo(w * 0.68f, -h * 0.04f)
            cubicTo(w * 0.56f, h * 0.18f, w * 0.86f, h * 0.30f, w * 0.72f, h * 0.52f)
            cubicTo(w * 0.64f, h * 0.66f, w * 0.32f, h * 0.64f, w * 0.12f, h * 0.88f)
        }
        drawPath(road2, color = roadColor, style = roadStroke)

        val road3 = Path().apply {
            moveTo(-w * 0.05f, h * 0.42f)
            cubicTo(w * 0.22f, h * 0.38f, w * 0.34f, h * 0.56f, w * 0.68f, h * 0.48f)
            lineTo(w * 1.08f, h * 0.41f)
        }
        drawPath(road3, color = roadColor, style = Stroke(width = 1.6.dp.toPx()))

        // Thick pale misty ridge roads sweeping behind the timer (matching screenshot 3's lower backdrop)
        val mistRoad = Path().apply {
            moveTo(-w * 0.08f, h * 0.66f)
            cubicTo(w * 0.18f, h * 0.60f, w * 0.26f, h * 0.82f, w * 0.58f, h * 0.76f)
            cubicTo(w * 0.78f, h * 0.72f, w * 0.88f, h * 0.86f, w * 1.08f, h * 0.79f)
        }
        drawPath(mistRoad, color = Color.White.copy(alpha = 0.08f), style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round))

        // Subtle topographic contour rings
        for (i in 0..4) {
            val scale = 0.28f + i * 0.14f
            drawCircle(
                color = contourColor,
                radius = w * scale,
                center = Offset(w * 0.46f, h * 0.38f),
                style = thinStroke
            )
        }

        // Translucent dark ridge polygon with crisp diagonal hatch lines (exact texture of screenshot 3!)
        val ridgePath = Path().apply {
            moveTo(w * 0.10f, h * 0.28f)
            lineTo(w * 0.72f, h * 0.22f)
            lineTo(w * 0.76f, h * 0.46f)
            lineTo(w * 0.56f, h * 0.58f)
            lineTo(w * 0.06f, h * 0.52f)
            close()
        }
        drawPath(ridgePath, color = Color(0xFF0A141E).copy(alpha = 0.30f))
        clipPath(ridgePath) {
            val step = 11.dp.toPx()
            var x = -h * 0.5f
            while (x < w + h * 0.5f) {
                drawLine(
                    color = Color.White.copy(alpha = 0.055f),
                    start = Offset(x, h * 0.16f),
                    end = Offset(x + h * 0.35f, h * 0.62f),
                    strokeWidth = 1.dp.toPx()
                )
                x += step
            }
        }

        // Ambient ember waypoint markers dotted gently across the dark map
        val waypoints = listOf(
            Offset(w * 0.74f, h * 0.07f),
            Offset(w * 0.16f, h * 0.56f),
            Offset(w * 0.90f, h * 0.54f),
            Offset(w * 0.91f, h * 0.80f),
            Offset(w * 0.54f, h * 0.27f)
        )
        waypoints.forEachIndexed { idx, pt ->
            val outer = if (idx == 4 || idx == 1) 12.dp.toPx() else 7.dp.toPx()
            drawCircle(color = StudioEmber.copy(alpha = 0.22f), radius = outer, center = pt)
            drawCircle(color = StudioEmber, radius = 3.5.dp.toPx(), center = pt)
            drawCircle(color = Color.White.copy(alpha = 0.75f), radius = 1.3.dp.toPx(), center = pt)
        }
    }
}

/**
 * Page 2 — Full-Bleed Topographic Live Track (exact layout of screenshot 3).
 * Uses glowing ember-orange GPS route trail for outdoor modes OR circular hero photo portal for indoor modes.
 */
@Composable
internal fun LiveTrackPage(
    session: ActiveSportSessionState,
    mode: SportModeSpec,
    sportLogo: ImageVector,
    unitSystem: UnitSystem,
    distVal: String,
    distUnit: String,
    bleConnected: Boolean,
    isRunning: Boolean,
    haloScale: Float,
    haloAlpha: Float,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onFinishRequest: () -> Unit,
    onIncrementJump: () -> Unit,
    onRequestSensorPermissions: (needsSteps: Boolean, needsLocation: Boolean) -> Unit,
    onOpenBlePairing: () -> Unit
) {
    val haptics = rememberQoreHaptics()
    val needsStepPerm = mode.usesSteps && !session.stepPermissionGranted
    val needsLocPerm = mode.usesGps && !session.locationPermissionGranted
    val imperial = unitSystem == UnitSystem.IMPERIAL

    val secondaryHero = when {
        SportMetricField.DISTANCE in mode.metrics -> distVal to distUnit
        SportMetricField.JUMPS in mode.metrics -> SportsCatalog.formatStepsLabel(session.totalJumpsOrSteps) to "jumps"
        SportMetricField.STEPS in mode.metrics -> SportsCatalog.formatStepsLabel(session.steps) to "steps"
        else -> "MET ${mode.met}" to mode.subLabel
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 86.dp)
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
    ) {
        // Bold "<Sport> mode" headline
        Text(
            text = "${mode.label} mode",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp
            ),
            color = StudioTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Honest live sensor chips (zero fake social avatars)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (mode.usesGps) {
                StudioMiniChip(
                    icon = if (session.gpsActive) Icons.Rounded.GpsFixed else Icons.Rounded.GpsOff,
                    text = if (needsLocPerm) "Enable GPS" else if (session.routePoints.isNotEmpty()) "${session.routePoints.size} pts" else "GPS Ready",
                    active = session.gpsActive && !needsLocPerm,
                    onClick = if (needsLocPerm) ({ onRequestSensorPermissions(false, true) }) else null
                )
            }
            if (mode.usesSteps) {
                StudioMiniChip(
                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    text = if (needsStepPerm) "Enable Steps" else "${SportsCatalog.formatStepsLabel(session.steps)} steps",
                    active = !needsStepPerm && session.hasStepSensor,
                    onClick = if (needsStepPerm) ({ onRequestSensorPermissions(true, false) }) else null
                )
            }
            StudioMiniChip(
                icon = if (session.bleHrActive) Icons.Rounded.BluetoothConnected else Icons.Rounded.BluetoothSearching,
                text = if (session.bleHrActive) "Band HR" else if (bleConnected) "BLE Wait" else "Pair HR",
                active = session.bleHrActive,
                onClick = if (!session.bleHrActive) onOpenBlePairing else null
            )
        }

        // Center Live Canvas: GPS ember route trail OR framed circular hero photo portal
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 8.dp)
                .testTag(if (mode.usesGps) "sports_route_map_card" else "sports_live_emblem_canvas"),
            contentAlignment = Alignment.Center
        ) {
            if (mode.usesGps) {
                GpsRouteOverlayCanvas(
                    routePoints = session.routePoints,
                    lastAccuracyMeters = session.lastAccuracyMeters,
                    distLabel = "$distVal $distUnit",
                    locationGranted = session.locationPermissionGranted,
                    haloScale = haloScale,
                    haloAlpha = haloAlpha,
                    onRequestPermission = { onRequestSensorPermissions(false, true) }
                )
            } else {
                IndoorHeroPhotoPortal(
                    mode = mode,
                    sportLogo = sportLogo,
                    bpm = session.currentHeartRateBpm,
                    haloScale = haloScale,
                    haloAlpha = haloAlpha,
                    isRunning = isRunning
                )
            }
        }

        // Giant Centered Total Duration Timer
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = SportsCatalog.formatElapsedTimer(session.elapsedSeconds),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 56.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-1.6).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = StudioTextPrimary,
                maxLines = 1,
                modifier = Modifier.testTag("sports_live_timer")
            )
            Text(
                text = if (isRunning) "Total Duration" else "Session Paused",
                style = MaterialTheme.typography.labelMedium,
                color = StudioTextMuted
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Frosted circular pin/sport badge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(1.dp, StudioRimTop.copy(alpha = 0.4f), CircleShape)
            ) {
                Icon(
                    imageVector = if (SportMetricField.DISTANCE in mode.metrics) Icons.Rounded.MyLocation else sportLogo,
                    contentDescription = null,
                    tint = StudioTextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = secondaryHero.first,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = StudioTextPrimary,
                modifier = Modifier.testTag(
                    when {
                        SportMetricField.DISTANCE in mode.metrics -> "sports_metric_distance"
                        SportMetricField.JUMPS in mode.metrics -> "sports_metric_jumps"
                        SportMetricField.STEPS in mode.metrics -> "sports_metric_steps"
                        else -> "sports_metric_secondary"
                    }
                )
            )
            val subCaption = if (SportMetricField.DISTANCE in mode.metrics) {
                val isPace = mode.id in setOf(
                    "running", "trail_running", "marathon", "treadmill", "indoor_run",
                    "walking", "power_walking", "brisk_walking", "race_walking", "hiking"
                )
                val (spd, spdUnit) = SportsSessionTracker.formatSpeedOrPace(
                    distanceMeters = session.distanceMeters,
                    elapsedSeconds = session.elapsedSeconds,
                    speedMps = session.currentSpeedMps,
                    isPaceMode = isPace,
                    imperial = imperial
                )
                "${secondaryHero.second} · $spd $spdUnit"
            } else {
                secondaryHero.second
            }
            Text(
                text = subCaption,
                style = MaterialTheme.typography.labelSmall,
                color = StudioTextMuted
            )

            if (SportMetricField.JUMPS in mode.metrics) {
                Spacer(modifier = Modifier.height(8.dp))
                StudioGlassPill(
                    modifier = Modifier
                        .testTag("sports_add_jump_btn")
                        .clickable {
                            haptics.tick()
                            onIncrementJump()
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = StudioEmberSoft,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Count Jump (+1)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = StudioTextPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Iconic Bottom Floating Dock: [🔥 Kcal]  [⏸ Pause/Resume]  [♡ bpm]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StudioGlassCard(
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(62.dp)
                    .testTag("sports_metric_calories")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Calories",
                            tint = StudioEmberSoft,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Kcal",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = StudioTextMuted
                        )
                        Text(
                            text = SportsCatalog.formatCaloriesWhole(session.caloriesKcal),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = StudioTextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            if (isRunning) {
                                listOf(StudioGlassTop, StudioGlassBottom)
                            } else {
                                listOf(StudioEmber, Color(0xFFD94A14))
                            }
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        color = if (isRunning) StudioEmber.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.55f),
                        shape = CircleShape
                    )
                    .testTag("sports_pause_resume_btn")
                    .semantics {
                        contentDescription = if (isRunning) "Pause session" else "Resume session"
                    }
                    .clickable {
                        haptics.confirm()
                        if (isRunning) onPause() else onResume()
                    }
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }

            StudioGlassCard(
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(62.dp)
                    .testTag("sports_metric_bpm")
                    .clickable {
                        if (!session.bleHrActive) onOpenBlePairing()
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Heart Rate",
                            tint = if (session.bleHrActive) Color(0xFFFB7185) else StudioTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "bpm",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = StudioTextMuted
                        )
                        Text(
                            text = session.currentHeartRateBpm?.toString() ?: Formatters.UNAVAILABLE,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = StudioTextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Sleek Finish & Save pill beneath floating dock
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.10f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, StudioRimBottom),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .testTag("sports_finish_btn")
                    .clickable {
                        haptics.confirm()
                        onFinishRequest()
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = null,
                        tint = StudioEmberSoft,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Finish & Save",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = StudioTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun GpsRouteOverlayCanvas(
    routePoints: List<RoutePoint>,
    lastAccuracyMeters: Float?,
    distLabel: String,
    locationGranted: Boolean,
    haloScale: Float,
    haloAlpha: Float,
    onRequestPermission: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pad = 34.dp.toPx()

            if (routePoints.size >= 2) {
                var minLat = Double.MAX_VALUE
                var maxLat = -Double.MAX_VALUE
                var minLon = Double.MAX_VALUE
                var maxLon = -Double.MAX_VALUE
                routePoints.forEach { pt ->
                    if (pt.latitude < minLat) minLat = pt.latitude
                    if (pt.latitude > maxLat) maxLat = pt.latitude
                    if (pt.longitude < minLon) minLon = pt.longitude
                    if (pt.longitude > maxLon) maxLon = pt.longitude
                }
                val latSpan = (maxLat - minLat).coerceAtLeast(0.00025)
                val lonSpan = (maxLon - minLon).coerceAtLeast(0.00025)

                fun project(pt: RoutePoint): Offset {
                    val nx = ((pt.longitude - minLon) / lonSpan).toFloat()
                    val ny = (1.0 - (pt.latitude - minLat) / latSpan).toFloat()
                    return Offset(
                        x = pad + nx * (w - pad * 2f),
                        y = pad + ny * (h - pad * 2f)
                    )
                }

                val path = Path().apply {
                    val first = project(routePoints.first())
                    moveTo(first.x, first.y)
                    for (i in 1 until routePoints.size) {
                        val curr = project(routePoints[i])
                        lineTo(curr.x, curr.y)
                    }
                }
                // Soft ember aura + crisp glowing orange route trail
                drawPath(
                    path = path,
                    color = StudioEmber.copy(alpha = 0.28f),
                    style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(listOf(StudioEmber, StudioEmberSoft)),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Start pin (ringed orange dot matching screenshot 3!)
                val start = project(routePoints.first())
                drawCircle(color = Color(0xFF1F2D3A), radius = 13.dp.toPx(), center = start)
                drawCircle(color = StudioEmber, radius = 8.dp.toPx(), center = start)
                drawCircle(color = Color.White, radius = 3.2.dp.toPx(), center = start)

                // Current pulsing live marker
                val end = project(routePoints.last())
                drawCircle(
                    color = StudioEmber.copy(alpha = haloAlpha),
                    radius = 22.dp.toPx() * haloScale,
                    center = end
                )
                drawCircle(color = Color.White, radius = 9.dp.toPx(), center = end)
                drawCircle(color = StudioEmber, radius = 5.5.dp.toPx(), center = end)
            } else {
                // Waiting for movement: subtle pulsing origin pin centered over topographic map
                val c = Offset(w * 0.50f, h * 0.48f)
                drawCircle(
                    color = StudioEmber.copy(alpha = haloAlpha),
                    radius = 28.dp.toPx() * haloScale,
                    center = c
                )
                drawCircle(color = Color(0xFF1D2E3E), radius = 18.dp.toPx(), center = c)
                drawCircle(color = StudioEmber, radius = 10.dp.toPx(), center = c)
                drawCircle(color = Color.White, radius = 4.dp.toPx(), center = c)
            }
        }

        // Floating frosted distance & GPS accuracy pill (exact aesthetic of screenshot 3's floating km pill)
        if (locationGranted) {
            StudioGlassPill(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 4.dp)
            ) {
                Text(
                    text = if (lastAccuracyMeters != null) "$distLabel · ±${lastAccuracyMeters.roundToInt()}m" else distLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = StudioTextPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        } else {
            StudioGlassPill(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .clickable { onRequestPermission() }
            ) {
                Text(
                    text = "Tap to allow GPS route tracking",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = StudioTextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }
    }
}

/**
 * Framed circular hero photo portal for indoor / non-GPS modes resting over the dark topographic canvas.
 */
@Composable
private fun IndoorHeroPhotoPortal(
    mode: SportModeSpec,
    sportLogo: ImageVector,
    bpm: Int?,
    haloScale: Float,
    haloAlpha: Float,
    isRunning: Boolean
) {
    val heroRes = SportMedia.heroDrawableFor(mode)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        Canvas(modifier = Modifier.size(230.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            if (isRunning) {
                drawCircle(
                    color = StudioEmber.copy(alpha = haloAlpha * 0.7f),
                    radius = (size.minDimension / 2.25f) * haloScale.coerceAtMost(1.25f),
                    center = c,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = size.minDimension / 2.35f,
                center = c,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        Box(
            modifier = Modifier
                .size(168.dp)
                .clip(CircleShape)
                .border(2.dp, StudioEmber.copy(alpha = 0.80f), CircleShape)
        ) {
            SportHeroImage(
                drawableRes = heroRes,
                contentDescription = mode.label,
                alignment = Alignment.TopCenter,
                decodeWidthPx = 420,
                decodeHeightPx = 420,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0x660B1622))
                        )
                    )
            )
        }

        // Floating frosted pill anchored cleanly at bottom edge of the photo portal
        StudioGlassPill(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 158.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = sportLogo,
                    contentDescription = null,
                    tint = StudioEmberSoft,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (bpm != null) "$bpm bpm" else mode.subLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = StudioTextPrimary
                )
            }
        }
    }
}
