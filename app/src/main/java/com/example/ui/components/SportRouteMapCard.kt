package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.sports.RoutePoint
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.SpectrumCyan
import com.example.ui.theme.SpectrumEmerald
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure projection helper that normalizes real latitude/longitude GPS fixes into a
 * padded [0..1] viewport coordinate space preserving true aspect ratio.
 */
object SportRouteProjection {
    data class NormalizedPoint(val x: Float, val y: Float)

    fun normalize(points: List<RoutePoint>, padding: Float = 0.14f): List<NormalizedPoint> {
        if (points.isEmpty()) return emptyList()
        if (points.size == 1) return listOf(NormalizedPoint(0.5f, 0.5f))

        val minLat = points.minOf { it.latitude }
        val maxLat = points.maxOf { it.latitude }
        val minLon = points.minOf { it.longitude }
        val maxLon = points.maxOf { it.longitude }

        val midLatRad = Math.toRadians((minLat + maxLat) * 0.5)
        val lonScale = cos(midLatRad).coerceAtLeast(0.2)

        val latSpan = (maxLat - minLat).coerceAtLeast(0.00018)
        val lonSpanScaled = ((maxLon - minLon) * lonScale).coerceAtLeast(0.00018)
        val maxSpan = max(latSpan, lonSpanScaled)
        val usable = (1f - padding * 2f).coerceIn(0.2f, 0.96f)

        val latOffset = (maxSpan - latSpan) * 0.5
        val lonOffset = (maxSpan - lonSpanScaled) * 0.5

        return points.map { pt ->
            val nx = padding + ((((pt.longitude - minLon) * lonScale) + lonOffset) / maxSpan).toFloat() * usable
            // Invert latitude so North points upward on screen
            val ny = padding + (((maxLat - pt.latitude) + latOffset) / maxSpan).toFloat() * usable
            NormalizedPoint(nx.coerceIn(0.05f, 0.95f), ny.coerceIn(0.05f, 0.95f))
        }
    }
}

/**
 * Offline-safe live GPS route map card drawn on Compose Canvas from real phone GPS fixes.
 * Requires zero third-party map API keys and shows an honest acquiring state until fixes arrive.
 */
@Composable
fun SportRouteMapCard(
    routePoints: List<RoutePoint>,
    gpsActive: Boolean,
    locationPermissionGranted: Boolean,
    lastAccuracyMeters: Float?,
    distanceText: String,
    accent: Color = AccentSteps,
    modifier: Modifier = Modifier,
    onRequestLocationPermission: () -> Unit = {}
) {
    val c = QoreTheme.colors
    val normalized = remember(routePoints) { SportRouteProjection.normalize(routePoints) }

    val pulseTransition = rememberInfiniteTransition(label = "gps_pulse")
    val haloScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gps_halo_scale"
    )
    val haloAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gps_halo_alpha"
    )

    val mapBgTop = if (c.isDark) Color(0xFF0E1B2A) else Color(0xFFEAF3FC)
    val mapBgBottom = if (c.isDark) Color(0xFF102230) else Color(0xFFDFF0F5)
    val gridColor = if (c.isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF334155).copy(alpha = 0.07f)

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        accentTint = if (gpsActive) SpectrumCyan else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("sports_route_map_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Map Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (gpsActive) Icons.Rounded.GpsFixed else Icons.Rounded.GpsOff,
                        contentDescription = null,
                        tint = if (gpsActive) AccentEmerald else c.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Live Route Map",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.ink
                    )
                }
                Surface(
                    color = if (gpsActive) AccentEmerald.copy(alpha = 0.14f) else c.cardSubtle,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    val badgeText = when {
                        !locationPermissionGranted -> "GPS Off"
                        routePoints.isEmpty() -> "Acquiring…"
                        lastAccuracyMeters != null -> "±${lastAccuracyMeters.roundToInt()}m · ${routePoints.size} pts"
                        else -> "${routePoints.size} GPS pts"
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (gpsActive && routePoints.isNotEmpty()) AccentEmerald else c.inkMuted,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // Route Canvas Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.verticalGradient(listOf(mapBgTop, mapBgBottom)))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Subtle topographic grid lines
                    val cols = 6
                    val rows = 4
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                    for (i in 1 until cols) {
                        val x = w * i / cols
                        drawLine(
                            color = gridColor,
                            start = Offset(x, 0f),
                            end = Offset(x, h),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dash
                        )
                    }
                    for (j in 1 until rows) {
                        val y = h * j / rows
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dash
                        )
                    }

                    // Soft concentric radar ring around center when waiting for first GPS fix
                    if (normalized.isEmpty()) {
                        val center = Offset(w / 2f, h / 2f)
                        drawCircle(
                            color = accent.copy(alpha = 0.08f),
                            radius = (minOf(w, h) * 0.34f),
                            center = center
                        )
                        drawCircle(
                            color = accent.copy(alpha = 0.14f),
                            radius = (minOf(w, h) * 0.18f),
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    } else {
                        val coords = normalized.map { Offset(it.x * w, it.y * h) }
                        if (coords.size >= 2) {
                            val path = Path().apply {
                                moveTo(coords.first().x, coords.first().y)
                                for (i in 1 until coords.size) {
                                    val prev = coords[i - 1]
                                    val curr = coords[i]
                                    val mid = Offset((prev.x + curr.x) * 0.5f, (prev.y + curr.y) * 0.5f)
                                    quadraticTo(prev.x, prev.y, mid.x, mid.y)
                                }
                                lineTo(coords.last().x, coords.last().y)
                            }
                            // Soft route glow halo
                            drawPath(
                                path = path,
                                color = SpectrumCyan.copy(alpha = 0.28f),
                                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            // Crisp gradient path line
                            drawPath(
                                path = path,
                                brush = Brush.linearGradient(listOf(SpectrumEmerald, SpectrumCyan, accent)),
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }

                        // Start pin (emerald)
                        val start = coords.first()
                        drawCircle(color = Color.White, radius = 7.dp.toPx(), center = start)
                        drawCircle(color = AccentEmerald, radius = 4.5.dp.toPx(), center = start)

                        // Current live position dot with animated pulse ring
                        val live = coords.last()
                        drawCircle(
                            color = accent.copy(alpha = haloAlpha),
                            radius = 8.dp.toPx() * haloScale,
                            center = live
                        )
                        drawCircle(color = Color.White, radius = 8.dp.toPx(), center = live)
                        drawCircle(color = accent, radius = 5.dp.toPx(), center = live)
                    }
                }

                // North compass badge (top-right)
                Surface(
                    color = c.card.copy(alpha = if (c.isDark) 0.72f else 0.88f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "N",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = accent
                        )
                    }
                }

                // Bottom-left distance pill when trail exists
                if (normalized.isNotEmpty()) {
                    Surface(
                        color = c.card.copy(alpha = if (c.isDark) 0.78f else 0.90f),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = null,
                                tint = AccentEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = distanceText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = c.ink
                            )
                        }
                    }
                } else {
                    // Honest waiting/permission overlay
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = if (locationPermissionGranted) {
                                "Waiting for GPS route signal…"
                            } else {
                                "GPS permission needed for route map"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = c.ink
                        )
                        if (!locationPermissionGranted) {
                            Spacer(modifier = Modifier.height(4.dp))
                            TextButton(onClick = onRequestLocationPermission) {
                                Text(
                                    text = "Enable GPS",
                                    color = AccentAmber,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Text(
                                text = "Move outdoors to draw your live path",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
