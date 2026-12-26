package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Signature studio palette matched directly to the 3 frosted slate + ember orange reference screens
internal val StudioEmber = Color(0xFFFF6B2C)
internal val StudioEmberSoft = Color(0xFFFF9654)
internal val StudioSkyTop = Color(0xFF1A3852)
internal val StudioSlateMid = Color(0xFF142535)
internal val StudioAbyssBottom = Color(0xFF0C151F)
internal val StudioGlassTop = Color(0x46DCEEFF)
internal val StudioGlassBottom = Color(0x1FA6C4DE)
internal val StudioTrayTop = Color(0x9E3E5B74)
internal val StudioTrayBottom = Color(0xB8213547)
internal val StudioRimTop = Color(0x6CFFFFFF)
internal val StudioRimBottom = Color(0x1EFFFFFF)
internal val StudioTextPrimary = Color(0xFFF8FAFC)
internal val StudioTextMuted = Color(0xC2DCE8F4)

internal enum class SessionFocusZone(val label: String, val cue: String) {
    POWER("Power", "High output intervals & strong drive"),
    MINDSET("Mindset", "Steady rhythm & dialed-in breathing"),
    BALANCE("Balance", "Easy aerobic pace & calm form")
}

/**
 * Bundled sport hero image loader via Coil 2 with LocalInspectionMode preview guard.
 */
@Composable
internal fun SportHeroImage(
    @DrawableRes drawableRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    decodeWidthPx: Int = 720,
    decodeHeightPx: Int = 1280
) {
    val context = LocalContext.current
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
    val request = androidx.compose.runtime.remember(drawableRes, decodeWidthPx, decodeHeightPx) {
        ImageRequest.Builder(context)
            .data(drawableRes)
            .size(decodeWidthPx, decodeHeightPx)
            .precision(Precision.INEXACT)
            .crossfade(false)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        alignment = alignment,
        modifier = modifier
    )
}

@Composable
internal fun StudioGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    topColor: Color = StudioGlassTop,
    bottomColor: Color = StudioGlassBottom,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(listOf(StudioRimTop, StudioRimBottom)),
                shape = shape
            ),
        content = content
    )
}

@Composable
internal fun StudioGlassPill(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    StudioGlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        topColor = Color(0x3CDCEEFF),
        bottomColor = Color(0x1B9EC0DC),
        content = content
    )
}

@Composable
internal fun StudioCircleButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String? = null,
    size: Dp = 48.dp,
    iconSize: Dp = 21.dp,
    showAccentDot: Boolean = false,
    tint: Color = StudioTextPrimary,
    onClick: () -> Unit
) {
    val target = if (size < 48.dp) 48.dp else size
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(target)
            .clip(CircleShape)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .semantics { this.contentDescription = contentDescription }
            .clickable { onClick() }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x42DCEEFF), Color(0x1D8FB0CA))
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(listOf(StudioRimTop, StudioRimBottom)),
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
        if (showAccentDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(StudioEmber)
                    .border(1.5.dp, StudioSkyTop, CircleShape)
            )
        }
    }
}

@Composable
internal fun StudioMiniChip(
    icon: ImageVector,
    text: String,
    active: Boolean,
    onClick: (() -> Unit)? = null
) {
    val bg = if (active) StudioEmber.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.12f)
    val border = if (active) StudioEmber.copy(alpha = 0.72f) else StudioRimBottom
    val iconTint = if (active) StudioEmberSoft else StudioTextPrimary
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, border),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp
                ),
                color = StudioTextPrimary,
                maxLines = 1
            )
        }
    }
}

/**
 * True-circle diagonal-striped horseshoe gauge matched cleanly to the center reference screen.
 * Solves radius from BOTH width and height so the arc can never squash into an ellipse, clips
 * slanted stripes strictly inside the rounded ribbon silhouette, and anchors the glowing white
 * tip dot dead-center on the active ember-orange progress tip.
 */
@Composable
internal fun StudioHorseshoeGauge(
    progress: Float,
    hasElapsed: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val strokeW = 20.dp.toPx()
        val halfW = strokeW / 2f
        val glowPad = 10.dp.toPx()
        val startAngle = 155f
        val sweepTotal = 230f
        val endAngle = startAngle + sweepTotal
        val bottomSin = sin((endAngle - 360f) * (PI / 180.0)).toFloat() // sin(25°) ≈ 0.4226f

        // Compute the largest true circular radius fitting cleanly inside both width and height
        val maxRFromW = (w - strokeW - glowPad * 2f) / 2f
        val maxRFromH = (h - strokeW - glowPad * 2f) / (1f + bottomSin)
        val radius = minOf(maxRFromW, maxRFromH).coerceAtLeast(16.dp.toPx())

        // Vertically center the horseshoe's actual visual bounding box (top cap to bottom tips)
        val cx = w / 2f
        val cy = h / 2f + radius * (1f - bottomSin) / 2f

        val outerR = radius + halfW
        val innerR = (radius - halfW).coerceAtLeast(1f)
        val outerRect = Rect(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
        val innerRect = Rect(cx - innerR, cy - innerR, cx + innerR, cy + innerR)

        val startRad = startAngle * (PI / 180.0)
        val endRad = endAngle * (PI / 180.0)
        val startCapCenter = Offset(
            x = (cx + radius * cos(startRad)).toFloat(),
            y = (cy + radius * sin(startRad)).toFloat()
        )
        val endCapCenter = Offset(
            x = (cx + radius * cos(endRad)).toFloat(),
            y = (cy + radius * sin(endRad)).toFloat()
        )
        val startCapRect = Rect(
            startCapCenter.x - halfW, startCapCenter.y - halfW,
            startCapCenter.x + halfW, startCapCenter.y + halfW
        )
        val endCapRect = Rect(
            endCapCenter.x - halfW, endCapCenter.y - halfW,
            endCapCenter.x + halfW, endCapCenter.y + halfW
        )

        // Exact closed rounded horseshoe ribbon path (zero protruding hatch lines!)
        val trackPath = Path().apply {
            arcTo(rect = outerRect, startAngleDegrees = startAngle, sweepAngleDegrees = sweepTotal, forceMoveTo = true)
            arcTo(rect = endCapRect, startAngleDegrees = endAngle, sweepAngleDegrees = 180f, forceMoveTo = false)
            arcTo(rect = innerRect, startAngleDegrees = endAngle, sweepAngleDegrees = -sweepTotal, forceMoveTo = false)
            arcTo(rect = startCapRect, startAngleDegrees = startAngle + 180f, sweepAngleDegrees = 180f, forceMoveTo = false)
            close()
        }

        // 1. Subtle frosted translucent ribbon base
        drawPath(
            path = trackPath,
            color = Color.White.copy(alpha = 0.14f)
        )

        // 2. Crisp diagonal stripes clipped strictly inside the rounded horseshoe track
        clipPath(trackPath) {
            val spacing = 11.dp.toPx()
            val stripeW = 4.5.dp.toPx()
            val topY = cy - outerR - 8.dp.toPx()
            val botY = cy + outerR * bottomSin + strokeW + 8.dp.toPx()
            val span = botY - topY
            val slantDx = span * 0.62f
            var x = cx - outerR - slantDx
            val maxX = cx + outerR + slantDx
            while (x <= maxX) {
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(x, botY),
                    end = Offset(x + slantDx, topY),
                    strokeWidth = stripeW
                )
                x += spacing
            }
        }

        // 3. Active ember-orange progress arc using the exact same circle geometry
        val clamped = progress.coerceIn(0f, 1f)
        val activeSweep = sweepTotal * clamped
        val arcTopLeft = Offset(cx - radius, cy - radius)
        val arcSize = Size(radius * 2f, radius * 2f)

        if (activeSweep > 0.1f) {
            drawArc(
                brush = Brush.horizontalGradient(listOf(StudioEmber, StudioEmberSoft)),
                startAngle = startAngle,
                sweepAngle = activeSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }

        // 4. Glowing white tip dot anchored dead-center on the exact active arc endpoint
        if (activeSweep > 0.1f || hasElapsed) {
            val tipAngle = startAngle + activeSweep
            val tipRad = tipAngle * (PI / 180.0)
            val dotCenter = Offset(
                x = (cx + radius * cos(tipRad)).toFloat(),
                y = (cy + radius * sin(tipRad)).toFloat()
            )
            // Halo + solid orange ring + crisp white center dot (always cleanly aligned!)
            drawCircle(
                color = StudioEmberSoft.copy(alpha = 0.42f),
                radius = 12.dp.toPx(),
                center = dotCenter
            )
            drawCircle(
                color = StudioEmber,
                radius = 8.dp.toPx(),
                center = dotCenter
            )
            drawCircle(
                color = Color.White,
                radius = 4.8.dp.toPx(),
                center = dotCenter
            )
        }
    }
}

@Composable
internal fun RingMiniGlassCard(
    title: String,
    value: String,
    unit: String,
    progress: Float,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    StudioGlassCard(
        shape = RoundedCornerShape(22.dp),
        topColor = Color(0x42DCEEFF),
        bottomColor = Color(0x18A6C4DE),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(46.dp)
                ) {
                    Canvas(modifier = Modifier.size(46.dp)) {
                        val sw = 3.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.22f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = sw)
                        )
                        drawArc(
                            brush = Brush.verticalGradient(listOf(StudioEmber, StudioEmberSoft)),
                            startAngle = -90f,
                            sweepAngle = 360f * progress.coerceIn(0f, 1f),
                            useCenter = false,
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = StudioTextPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Medium,
                        lineHeight = 16.sp,
                        fontSize = 13.sp
                    ),
                    color = StudioTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = StudioTextPrimary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = StudioTextMuted,
                    modifier = Modifier.padding(bottom = 2.dp),
                    maxLines = 1
                )
            }
        }
    }
}
