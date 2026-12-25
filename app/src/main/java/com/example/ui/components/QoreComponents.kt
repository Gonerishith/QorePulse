package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppTab
import com.example.data.model.DateRangeBounds
import com.example.data.model.RangeMode
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.SpectrumAmber
import com.example.ui.theme.SpectrumCyan
import com.example.ui.theme.SpectrumEmerald
import com.example.ui.theme.SpectrumLime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Diffused arctic frost ambient haze drawn at the top of light/dark screens so Frozen Glass
 * cards and bars float gently over soft blurred cool light.
 */
@Composable
fun AuroraHeaderWash(modifier: Modifier = Modifier) {
    FrostedAmbientBackdrop(modifier = modifier, height = 520.dp)
}

/**
 * Signature segmented spectrum ring (inspired by Reference Screenshots 1 & 2).
 * Draws 8 sleek rounded arc segments with Amber -> Lime -> Emerald -> Cyan spectrum fill.
 * When [progress] is null (unavailable data), renders faint dashed segments without misleading zero fill.
 */
@Composable
fun SegmentedSpectrumRing(
    progress: Float?,
    centerValue: String,
    centerUnit: String? = null,
    caption: String,
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    strokeWidth: Dp = 5.5.dp,
    onHeroDark: Boolean = false,
    captionColor: Color? = null
) {
    val c = QoreTheme.colors
    val animatedProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.85f),
        label = "ring_progress"
    )

    val valueColor = if (onHeroDark) Color.White else c.ink
    val mutedColor = if (onHeroDark) Color.White.copy(alpha = 0.72f) else c.inkMuted
    val trackColor = if (onHeroDark) Color.White.copy(alpha = 0.24f) else c.ghostTrack
    val resolvedCaptionColor = captionColor ?: mutedColor
    val spectrumColors = listOf(SpectrumAmber, SpectrumLime, SpectrumEmerald, SpectrumCyan)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx + 6.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val segments = 8
            val gapDeg = 9f
            val segSweep = (360f - segments * gapDeg) / segments
            val startOffset = -85f

            // Subtle frosted dark disc on bright hero photos so white digits & arc stay crisp
            if (onHeroDark) {
                drawCircle(
                    color = Color(0x6E0B1A26),
                    radius = (this.size.minDimension / 2f) - 1.dp.toPx(),
                    center = Offset(this.size.width / 2f, this.size.height / 2f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f),
                    radius = (this.size.minDimension / 2f) - 1.dp.toPx(),
                    center = Offset(this.size.width / 2f, this.size.height / 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Subtle outer halo ring (Reference Screenshot 2 touch)
            drawArc(
                color = if (onHeroDark) Color.White.copy(alpha = 0.22f) else c.outline.copy(alpha = 0.55f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset - strokePx * 1.15f, inset - strokePx * 1.15f),
                size = Size(arcSize.width + strokePx * 2.3f, arcSize.height + strokePx * 2.3f),
                style = Stroke(width = 1.dp.toPx())
            )

            // Draw segment tracks
            for (i in 0 until segments) {
                val segStart = startOffset + i * (segSweep + gapDeg)
                drawArc(
                    color = trackColor,
                    startAngle = segStart,
                    sweepAngle = segSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Draw filled spectrum segments when data exists
            if (progress != null && animatedProgress > 0.01f) {
                val totalFilled = animatedProgress * segments
                for (i in 0 until segments) {
                    val segFraction = (totalFilled - i).coerceIn(0f, 1f)
                    if (segFraction <= 0f) continue
                    val segStart = startOffset + i * (segSweep + gapDeg)
                    val colorIdx = (i.toFloat() / (segments - 1)) * (spectrumColors.size - 1)
                    val c0 = spectrumColors[colorIdx.toInt().coerceAtMost(spectrumColors.lastIndex)]
                    val c1 = spectrumColors[(colorIdx.toInt() + 1).coerceAtMost(spectrumColors.lastIndex)]
                    drawArc(
                        brush = Brush.linearGradient(listOf(c0, c1)),
                        startAngle = segStart,
                        sweepAngle = segSweep * segFraction,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                // Endpoint dot marker (Reference Screenshot 2 touch)
                val fullSegs = totalFilled.toInt().coerceAtMost(segments - 1)
                val rem = (totalFilled - fullSegs).coerceIn(0f, 1f)
                val angleDeg = startOffset + fullSegs * (segSweep + gapDeg) + segSweep * rem
                val rad = angleDeg * (PI / 180.0)
                val r = arcSize.width / 2f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val dx = cx + r * cos(rad).toFloat()
                val dy = cy + r * sin(rad).toFloat()
                drawCircle(
                    color = if (onHeroDark) Color.White else c.ink,
                    radius = strokePx * 0.55f,
                    center = Offset(dx, dy)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = if (size >= 160.dp) 22.dp else 12.dp)
        ) {
            val numberFontSize = when {
                size >= 170.dp && centerValue.length <= 5 -> 40.sp
                size >= 170.dp -> 28.sp
                centerValue.length <= 3 -> 26.sp
                centerValue.length <= 5 -> 21.sp
                else -> 17.sp
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = centerValue,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = numberFontSize,
                        lineHeight = numberFontSize * 1.05f,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-0.6).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = valueColor,
                    maxLines = 1,
                    softWrap = false
                )
                if (!centerUnit.isNullOrBlank()) {
                    Text(
                        text = centerUnit,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = if (size >= 160.dp) 14.sp else 11.sp
                        ),
                        color = mutedColor,
                        modifier = Modifier.padding(
                            start = 1.dp,
                            bottom = if (size >= 160.dp) 6.dp else 3.dp
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = caption.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (size >= 160.dp) 10.sp else 8.5.sp,
                    letterSpacing = 0.9.sp
                ),
                color = resolvedCaptionColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Floating pill navigation bar inspired by Reference Screenshot 1.
 * Respects WindowInsets.navigationBars and keeps >= 48.dp touch targets on every tab.
 */
@Composable
fun FloatingPillNavBar(
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val items = listOf(
        Triple(AppTab.HOME, "Home", Icons.Rounded.Home to Icons.Outlined.Home),
        Triple(AppTab.ACTIVITY, "Activity", Icons.Rounded.DirectionsRun to Icons.Outlined.DirectionsRun),
        Triple(AppTab.SLEEP, "Sleep", Icons.Rounded.Bedtime to Icons.Outlined.Bedtime),
        Triple(AppTab.VITALS, "Vitals", Icons.Rounded.Favorite to Icons.Outlined.FavoriteBorder),
        Triple(AppTab.DEVICES, "Profile", Icons.Rounded.Person to Icons.Outlined.Person)
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        FrostedGlassSurface(
            shape = RoundedCornerShape(999.dp),
            borderWidth = 1.dp,
            elevation = if (c.isDark) 20.dp else 14.dp,
            elevated = true,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .fillMaxWidth()
            ) {
                val pillSize = 48.dp
                val selectedIdx = items.indexOfFirst { it.first == selectedTab }.coerceAtLeast(0)
                val stepWidth = if (items.size > 1) (maxWidth - pillSize) / (items.size - 1) else 0.dp
                val indicatorOffset by animateDpAsState(
                    targetValue = stepWidth * selectedIdx,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "nav_indicator_offset"
                )

                // Gliding active circular pill behind the selected tab icon
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .size(pillSize)
                        .clip(CircleShape)
                        .background(c.activePill)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { (tab, label, icons) ->
                        val selected = tab == selectedTab
                        val iconTint by animateColorAsState(
                            targetValue = if (selected) c.onActivePill else c.ink,
                            animationSpec = tween(durationMillis = 200),
                            label = "nav_tint"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.08f else 0.96f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "nav_icon_scale"
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(pillSize)
                                .clip(CircleShape)
                                .testTag("nav_${tab.route}")
                                .semantics { contentDescription = label }
                                .clickable(role = Role.Tab) {
                                    if (tab != selectedTab) haptics.tick()
                                    onSelectTab(tab)
                                }
                        ) {
                            Icon(
                                imageVector = if (selected) icons.first else icons.second,
                                contentDescription = label,
                                tint = iconTint,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Smooth staggered entrance animation (fade + subtle spring rise + gentle scale-in)
 * for primary Health Connect dashboard cards.
 */
@Composable
fun StaggeredMetricEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    delayStepMs: Long = 65L,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * delayStepMs)
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
        ) + slideInVertically(
            animationSpec = spring(
                dampingRatio = 0.80f,
                stiffness = Spring.StiffnessMediumLow
            ),
            initialOffsetY = { it / 3 }
        ) + scaleIn(
            initialScale = 0.94f,
            animationSpec = spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    ) {
        content()
    }
}

/**
 * Compact pill stat card matching Reference Screenshot 1 & 3.
 * Supports optional glowing gradient border & soft corner radial aura for primary Home cards.
 */
@Composable
fun MetricPillCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    subBadge: String? = null,
    subBadgeColor: Color = iconTint,
    glowColor: Color? = null,
    secondaryGlowColor: Color? = glowColor,
    onClick: (() -> Unit)? = null
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val cardBorder = if (glowColor != null) {
        FrostedGlass.border(c = c, width = 1.dp, accentTint = glowColor)
    } else {
        FrostedGlass.border(c = c, width = 1.dp)
    }

    val shadowColor = if (glowColor != null) {
        glowColor.copy(alpha = if (c.isDark) 0.22f else 0.12f)
    } else {
        if (c.isDark) Color.Black.copy(alpha = 0.40f) else Color(0xFF334155).copy(alpha = 0.08f)
    }

    val surfaceModifier = modifier
        .shadow(
            elevation = if (glowColor != null) 9.dp else 5.dp,
            shape = RoundedCornerShape(22.dp),
            ambientColor = shadowColor,
            spotColor = shadowColor
        )
        .clip(RoundedCornerShape(22.dp))
        .then(
            if (onClick != null) Modifier.clickable {
                haptics.tick()
                onClick()
            } else Modifier
        )

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(22.dp),
        border = cardBorder,
        modifier = surfaceModifier
    ) {
        Box(
            modifier = Modifier
                .frostedGlassFill()
                .then(
                    if (glowColor != null) {
                        Modifier.background(
                            Brush.radialGradient(
                                colors = listOf(
                                    glowColor.copy(alpha = if (c.isDark) 0.12f else 0.07f),
                                    Color.Transparent
                                ),
                                center = Offset(48f, 44f),
                                radius = 220f
                            )
                        )
                    } else Modifier
                )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (glowColor != null) {
                                Brush.linearGradient(
                                    listOf(
                                        iconBg,
                                        glowColor.copy(alpha = if (c.isDark) 0.35f else 0.22f)
                                    )
                                )
                            } else {
                                Brush.linearGradient(listOf(iconBg, iconBg))
                            }
                        )
                ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = c.ink,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = c.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subBadge.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = subBadge,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            ),
                            color = subBadgeColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        }
    }
}

/**
 * Floating range segmented picker (Day / Week / Month / Year / Custom) inspired by Reference Screenshot 3.
 */
@Composable
fun RangeControlHeader(
    rangeMode: RangeMode,
    bounds: DateRangeBounds,
    onSelectMode: (RangeMode) -> Unit,
    onShiftPeriod: (Boolean) -> Unit,
    onOpenCustomPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    Column(modifier = modifier.fillMaxWidth()) {
        // Floating Frozen Glass pill switcher
        FrostedGlassSurface(
            shape = RoundedCornerShape(999.dp),
            borderWidth = 1.dp,
            elevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RangeMode.entries.forEach { mode ->
                    val active = mode == rangeMode
                    val bg by animateColorAsState(
                        targetValue = if (active) c.activePill else Color.Transparent,
                        label = "range_bg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (active) c.onActivePill else c.inkMuted,
                        label = "range_fg"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(bg)
                            .testTag("range_${mode.name.lowercase()}")
                            .clickable {
                                haptics.tick()
                                if (mode == RangeMode.CUSTOM) onOpenCustomPicker()
                                else onSelectMode(mode)
                            }
                    ) {
                        Text(
                            text = when (mode) {
                                RangeMode.DAY -> "1D"
                                RangeMode.WEEK -> "Week"
                                RangeMode.MONTH -> "Month"
                                RangeMode.YEAR -> "Year"
                                RangeMode.CUSTOM -> "Range"
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                            color = fg,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }

        // Date window stepper
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    haptics.tick()
                    onShiftPeriod(false)
                },
                enabled = rangeMode != RangeMode.CUSTOM,
                modifier = Modifier.testTag("period_prev_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous period",
                    tint = if (rangeMode != RangeMode.CUSTOM) c.ink else c.inkMuted.copy(alpha = 0.4f)
                )
            }
            Text(
                text = bounds.formatLabel(),
                style = MaterialTheme.typography.titleSmall,
                color = c.inkMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        haptics.tick()
                        onOpenCustomPicker()
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
            IconButton(
                onClick = {
                    haptics.tick()
                    onShiftPeriod(true)
                },
                enabled = rangeMode != RangeMode.CUSTOM,
                modifier = Modifier.testTag("period_next_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next period",
                    tint = if (rangeMode != RangeMode.CUSTOM) c.ink else c.inkMuted.copy(alpha = 0.4f)
                )
            }
        }
    }
}

/**
 * Refined Frozen Glass action banner for sync/source status.
 */
@Composable
fun AuroraActionBanner(
    icon: ImageVector,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    actionTestTag: String = "banner_action_btn"
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    FrostedGlassSurface(
        shape = RoundedCornerShape(999.dp),
        borderWidth = 1.dp,
        elevation = 8.dp,
        elevated = true,
        accentTint = AccentSteps,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(c.stepsBg.copy(alpha = if (c.isDark) 0.78f else 0.88f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = c.ink,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = c.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = c.activePill,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .testTag(actionTestTag)
                    .clickable {
                        haptics.confirm()
                        onAction()
                    }
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = c.onActivePill,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

/**
 * High-contrast dark bottom summary card adapted from Reference Screenshot 3.
 * Displays real local archive & source integrity summary plus quick action pills.
 */
@Composable
fun SpotlightArchiveCard(
    title: String,
    subtitle: String,
    bodyText: String,
    chips: List<Pair<String, () -> Unit>>,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val darkGlassRim = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (c.isDark) 0.28f else 0.22f),
            Color.White.copy(alpha = 0.08f),
            SpectrumCyan.copy(alpha = if (c.isDark) 0.20f else 0.16f)
        )
    )
    val darkGlassFill = Brush.verticalGradient(
        colors = listOf(
            c.spotlightCard.copy(alpha = if (c.isDark) 0.86f else 0.90f),
            c.spotlightCard.copy(alpha = if (c.isDark) 0.72f else 0.82f)
        )
    )
    val darkGlassSheen = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.12f),
            Color.Transparent,
            Color.White.copy(alpha = 0.03f)
        ),
        start = Offset(0f, 0f),
        end = Offset(620f, 420f)
    )
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, darkGlassRim),
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (c.isDark) 14.dp else 10.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color(0xFF0A1624).copy(alpha = 0.30f),
                spotColor = Color(0xFF0A1624).copy(alpha = 0.30f)
            )
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(darkGlassFill)
                .background(darkGlassSheen)
                .padding(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(34.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.spotlightMuted.copy(alpha = 0.45f))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.16f),
                                    Color.White.copy(alpha = 0.06f)
                                )
                            )
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Insights,
                        contentDescription = null,
                        tint = SpectrumCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSpotlightCard
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = c.spotlightMuted
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyMedium,
                color = c.onSpotlightCard.copy(alpha = 0.9f)
            )
            if (chips.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    chips.forEach { (label, action) ->
                        Surface(
                            color = Color.White.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    haptics.tick()
                                    action()
                                }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                color = c.onSpotlightCard,
                                modifier = Modifier.padding(PaddingValues(horizontal = 14.dp, vertical = 10.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Smooth spring-driven glassmorphic pull-to-refresh capsule indicator designed to glide
 * cleanly below the status bar when pulling down from the top greeting header.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QorePullToRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    statusLabel: String?,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptic = LocalHapticFeedback.current
    val rawFraction = if (isRefreshing) 1f else state.distanceFraction.coerceIn(0f, 1.35f)
    val clampedProgress = rawFraction.coerceIn(0f, 1f)

    var thresholdHapticFired by remember { mutableStateOf(false) }
    var wasRefreshing by remember { mutableStateOf(isRefreshing) }
    LaunchedEffect(isRefreshing) {
        if (wasRefreshing && !isRefreshing) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasRefreshing = isRefreshing
    }
    LaunchedEffect(rawFraction >= 1f, isRefreshing) {
        if (!isRefreshing && rawFraction >= 1f && !thresholdHapticFired) {
            thresholdHapticFired = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        } else if (rawFraction < 0.85f && !isRefreshing) {
            thresholdHapticFired = false
        }
    }

    val revealAlpha by animateFloatAsState(
        targetValue = when {
            isRefreshing -> 1f
            rawFraction > 0.04f -> ((rawFraction - 0.04f) / 0.35f).coerceIn(0f, 1f)
            else -> 0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "ptr_alpha"
    )

    val pillScale by animateFloatAsState(
        targetValue = when {
            isRefreshing -> 1f
            rawFraction > 0.04f -> (0.88f + 0.12f * clampedProgress)
            else -> 0.84f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ptr_scale"
    )

    val maxDropPx = with(LocalDensity.current) { 52.dp.toPx() }
    val hiddenOffsetPx = with(LocalDensity.current) { -18.dp.toPx() }
    val targetOffsetY = when {
        isRefreshing -> with(LocalDensity.current) { 12.dp.toPx() }
        rawFraction > 0.02f -> hiddenOffsetPx + (maxDropPx - hiddenOffsetPx) * (rawFraction / 1.35f).coerceIn(0f, 1f)
        else -> hiddenOffsetPx
    }
    val animatedOffsetY by animateFloatAsState(
        targetValue = targetOffsetY,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "ptr_offset"
    )

    if (revealAlpha <= 0.01f && !isRefreshing) return

    val infiniteTransition = rememberInfiniteTransition(label = "ptr_spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ptr_spin_angle"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ptr_pulse_alpha"
    )

    val isReady = !isRefreshing && rawFraction >= 1f
    val borderColors = if (isRefreshing || isReady) {
        listOf(AccentSteps, SpectrumEmerald, SpectrumCyan)
    } else {
        listOf(
            AccentSteps.copy(alpha = 0.55f),
            SpectrumEmerald.copy(alpha = 0.45f),
            c.outline.copy(alpha = 0.5f)
        )
    }

    val labelText = when {
        isRefreshing -> statusLabel ?: "Syncing BLE & Health…"
        isReady -> "Release to sync BLE & Health"
        else -> "Pull to sync BLE & Health"
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(999.dp),
        borderWidth = 1.dp,
        elevation = if (c.isDark) 18.dp else 14.dp,
        elevated = true,
        accentTint = if (isRefreshing || isReady) SpectrumEmerald else AccentSteps,
        modifier = modifier
            .graphicsLayer {
                translationY = animatedOffsetY
                alpha = revealAlpha
                scaleX = pillScale
                scaleY = pillScale
            }
            .testTag("pull_to_refresh_indicator")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(26.dp)
            ) {
                Canvas(modifier = Modifier.size(26.dp)) {
                    val strokePx = 2.6.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = c.ghostTrack,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    val sweep = if (isRefreshing) 275f else (300f * clampedProgress).coerceAtLeast(18f)
                    val rotation = if (isRefreshing) spinAngle else (-90f + clampedProgress * 120f)
                    rotate(degrees = rotation) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(
                                    AccentSteps,
                                    SpectrumEmerald,
                                    SpectrumCyan,
                                    AccentEmerald,
                                    AccentSteps
                                )
                            ),
                            startAngle = 0f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
                Icon(
                    imageVector = if (isRefreshing) Icons.Rounded.Sync else Icons.Rounded.BluetoothSearching,
                    contentDescription = "BLE and Health Connect sync progress",
                    tint = if (isRefreshing || isReady) {
                        AccentEmerald.copy(alpha = if (isRefreshing) pulseAlpha else 1f)
                    } else {
                        AccentSteps
                    },
                    modifier = Modifier.size(13.dp)
                )
            }

            AnimatedContent(
                targetState = labelText,
                transitionSpec = {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(120))
                },
                label = "ptr_label_transition"
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
