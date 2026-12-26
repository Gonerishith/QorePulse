package com.example.ui.components

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SportShortcut
import com.example.data.model.SportsCatalog
import com.example.ui.theme.QoreTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

private data class SportCurveSnapshot(
    val centeredIndex: Int?,
    val isScrolling: Boolean
)

private const val CATEGORY_DETENT_COOLDOWN_MS = 32L
private const val CATEGORY_SETTLE_GAP_MS = 20L

/**
 * Concave U-arc frosted-glass category carousel for Sports Mode, modeled directly after the
 * curved Day/Date strip. Uses pure multi-stop gradients & feathered shadows (no expensive
 * GPU blur passes) so scrolling stays 120fps with crisp 1-by-1 haptic detents.
 */
@Composable
fun CurvedSportCategoryStrip(
    selectedShortcut: SportShortcut,
    onSelectShortcut: (SportShortcut) -> Unit,
    accentForShortcut: (SportShortcut) -> Color,
    iconForShortcut: (SportShortcut) -> ImageVector,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val shortcuts = remember { SportShortcut.entries }
    val selectedIndex = remember(selectedShortcut) {
        shortcuts.indexOf(selectedShortcut).coerceAtLeast(0)
    }
    val countsByShortcut = remember {
        shortcuts.associateWith { shortcut ->
            SportsCatalog.filterByShortcut(query = "", shortcut = shortcut, includeQuickStartInAll = true).size
        }
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val snapFling = rememberSnapFlingBehavior(
        lazyListState = listState,
        snapPosition = SnapPosition.Center
    )

    val latestSelected by rememberUpdatedState(selectedShortcut)

    var lastTickTimeMs by remember { mutableLongStateOf(0L) }
    var lastTickedIndex by remember { mutableIntStateOf(selectedIndex) }
    var lastSettledIndex by remember { mutableIntStateOf(selectedIndex) }
    var suppressScrollTicks by remember { mutableStateOf(false) }

    val triggerTick: () -> Unit = remember(view, haptic) {
        {
            val handled = view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (!handled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    // Fire crisp 1-by-1 detent ticks while swiping across categories & commit on settle
    LaunchedEffect(listState) {
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            val centeredIdx = if (visible.isEmpty()) {
                null
            } else {
                val viewportCenterPx = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
                visible.minByOrNull { item ->
                    abs((item.offset + item.size / 2f) - viewportCenterPx)
                }?.index
            }
            SportCurveSnapshot(
                centeredIndex = centeredIdx,
                isScrolling = listState.isScrollInProgress
            )
        }
            .distinctUntilChanged()
            .collect { snapshot ->
                val idx = snapshot.centeredIndex ?: return@collect
                val target = shortcuts.getOrNull(idx) ?: return@collect
                val now = SystemClock.uptimeMillis()

                if (snapshot.isScrolling) {
                    if (idx != lastTickedIndex) {
                        lastTickedIndex = idx
                        if (!suppressScrollTicks && now - lastTickTimeMs >= CATEGORY_DETENT_COOLDOWN_MS) {
                            lastTickTimeMs = now
                            triggerTick()
                        }
                    }
                } else {
                    if (target != latestSelected) {
                        onSelectShortcut(target)
                    }
                    if (idx != lastSettledIndex) {
                        if (!suppressScrollTicks && idx != lastTickedIndex && now - lastTickTimeMs >= CATEGORY_SETTLE_GAP_MS) {
                            lastTickTimeMs = now
                            triggerTick()
                        }
                        lastTickedIndex = idx
                        lastSettledIndex = idx
                    }
                    suppressScrollTicks = false
                }
            }
    }

    // Sync carousel if category changes externally
    LaunchedEffect(selectedShortcut) {
        val targetIdx = shortcuts.indexOf(selectedShortcut)
        if (targetIdx >= 0 && !listState.isScrollInProgress) {
            val layoutInfo = listState.layoutInfo
            val viewportCenterPx = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
            val centeredIdx = layoutInfo.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2f) - viewportCenterPx)
            }?.index
            if (centeredIdx != targetIdx) {
                suppressScrollTicks = true
                lastTickedIndex = targetIdx
                lastSettledIndex = targetIdx
                try {
                    listState.animateScrollToItem(targetIdx)
                } finally {
                    suppressScrollTicks = false
                }
            }
        }
    }

    val activeAccent = accentForShortcut(selectedShortcut)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sports_curved_category_strip")
    ) {
        val itemWidth = remember(maxWidth) {
            (maxWidth / 4.2f).coerceIn(82.dp, 98.dp)
        }
        val sidePadding = remember(maxWidth, itemWidth) {
            ((maxWidth - itemWidth) / 2f).coerceAtLeast(0.dp)
        }
        val shelfHeight = 118.dp

        Box(modifier = Modifier.fillMaxWidth()) {
            // Draw frosted curved shelf spanning behind status bars down to the U-curve lip
            Canvas(
                modifier = Modifier.matchParentSize()
            ) {
                val w = size.width
                val h = size.height
                val cornerY = h - 48.dp.toPx()
                val bottomDipY = h - 4.dp.toPx()
                val controlY = 2f * bottomDipY - cornerY

                        // Soft multi-pass feathered under-lip shadow (replaces expensive RenderEffect blur)
                        val shadowWidths = floatArrayOf(22f, 12f, 5f)
                        val shadowAlphas = if (c.isDark) {
                            floatArrayOf(0.14f, 0.22f, 0.30f)
                        } else {
                            floatArrayOf(0.03f, 0.06f, 0.09f)
                        }
                        for (i in shadowWidths.indices) {
                            val sp = Path().apply {
                                moveTo(0f, cornerY + (i + 1) * 1.6.dp.toPx())
                                quadraticTo(
                                    w / 2f,
                                    controlY + (i + 1) * 2.2.dp.toPx(),
                                    w,
                                    cornerY + (i + 1) * 1.6.dp.toPx()
                                )
                            }
                            drawPath(
                                path = sp,
                                color = (if (c.isDark) Color.Black else Color(0xFF334155))
                                    .copy(alpha = shadowAlphas[i]),
                                style = Stroke(width = shadowWidths[i].dp.toPx())
                            )
                        }

                        val shelfPath = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(w, 0f)
                            lineTo(w, cornerY)
                            quadraticTo(w / 2f, controlY, 0f, cornerY)
                            close()
                        }

                        // Milky/graphite frosted translucent glass fill
                        drawPath(
                            path = shelfPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    c.glassFillTop.copy(alpha = if (c.isDark) 0.72f else 0.78f),
                                    c.glassFillBottom.copy(alpha = if (c.isDark) 0.56f else 0.68f),
                                    c.glassFillBottom.copy(alpha = if (c.isDark) 0.78f else 0.88f)
                                )
                            )
                        )

                        // Subtle diagonal ice sheen + soft accent condensation under centered pill
                        clipPath(shelfPath) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        c.glassSheen.copy(alpha = if (c.isDark) 0.16f else 0.52f),
                                        Color.Transparent,
                                        c.glassSheen.copy(alpha = if (c.isDark) 0.08f else 0.30f),
                                        Color.Transparent
                                    ),
                                    start = Offset(w * 0.04f, 0f),
                                    end = Offset(w * 0.96f, h)
                                )
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        activeAccent.copy(alpha = if (c.isDark) 0.18f else 0.14f),
                                        if (c.isDark) Color(0x20DCEBFF) else Color(0x55FFFFFF),
                                        Color.Transparent
                                    ),
                                    center = Offset(w / 2f, h - 38.dp.toPx()),
                                    radius = w * 0.34f
                                ),
                                radius = w * 0.34f,
                                center = Offset(w / 2f, h - 38.dp.toPx())
                            )
                        }

                        // Outer thickness hairline bevel
                        val outerRim = Path().apply {
                            moveTo(0f, cornerY + 1.dp.toPx())
                            quadraticTo(w / 2f, controlY + 1.dp.toPx(), w, cornerY + 1.dp.toPx())
                        }
                        drawPath(
                            path = outerRim,
                            color = if (c.isDark) Color.Black.copy(alpha = 0.36f) else Color(0xFF94A3B8).copy(alpha = 0.25f),
                            style = Stroke(width = 1.dp.toPx())
                        )

                        // Luminous top-to-bottom specular frosted curve highlight
                        val curveEdge = Path().apply {
                            moveTo(0f, cornerY)
                            quadraticTo(w / 2f, controlY, w, cornerY)
                        }
                        drawPath(
                            path = curveEdge,
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    c.glassRimBottom.copy(alpha = if (c.isDark) 0.16f else 0.34f),
                                    c.glassRimTop.copy(alpha = if (c.isDark) 0.44f else 0.94f),
                                    if (c.isDark) Color(0x66FFFFFF) else Color.White,
                                    c.glassRimTop.copy(alpha = if (c.isDark) 0.44f else 0.94f),
                                    c.glassRimBottom.copy(alpha = if (c.isDark) 0.16f else 0.34f)
                                )
                            ),
                            style = Stroke(width = 1.3.dp.toPx())
                        )
                    }

                    // Scrollable curved category items positioned below status bar
                    LazyRow(
                        state = listState,
                        flingBehavior = snapFling,
                        contentPadding = PaddingValues(horizontal = sidePadding),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 6.dp)
                            .height(shelfHeight)
                    ) {
                        itemsIndexed(
                            items = shortcuts,
                            key = { _, s -> s.name }
                        ) { index, shortcut ->
                            val offsetSlots by remember(index) {
                                derivedStateOf {
                                    val layoutInfo = listState.layoutInfo
                                    val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
                                    if (itemInfo != null && itemInfo.size > 0) {
                                        val viewportCenterPx =
                                            (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
                                        val itemCenterPx = itemInfo.offset + itemInfo.size / 2f
                                        (itemCenterPx - viewportCenterPx) / itemInfo.size.toFloat()
                                    } else {
                                        (index - selectedIndex).toFloat()
                                    }
                                }
                            }

                            val dist = abs(offsetSlots).coerceIn(0f, 2.5f)
                            val norm = (dist / 2.0f).coerceIn(0f, 1f)
                            val dropFraction = ((1.0 + cos(norm * PI)) / 2.0).toFloat()
                            val dropDp = dropFraction * 28f
                            val alphaVal = (1f - dist * 0.27f).coerceIn(0.32f, 1f)
                            val scaleVal = (1.07f - dist * 0.08f).coerceIn(0.86f, 1.07f)
                            val focus = (1f - (dist / 0.55f)).coerceIn(0f, 1f)
                            val isFocused = focus > 0.5f

                            val itemAccent = accentForShortcut(shortcut)
                            val itemIcon = iconForShortcut(shortcut)
                            val dropPx = with(density) { dropDp.dp.toPx() }
                            val count = countsByShortcut[shortcut] ?: 0
                            val interactionSource = remember { MutableInteractionSource() }

                            val shortLabel = when (shortcut) {
                                SportShortcut.MIND_BODY -> "Mind"
                                SportShortcut.BALL_RACKET -> "Ball"
                                SportShortcut.WATER_SNOW -> "Water"
                                else -> shortcut.label
                            }

                            Box(
                                contentAlignment = Alignment.TopCenter,
                                modifier = Modifier
                                    .width(itemWidth)
                                    .height(shelfHeight)
                                    .testTag("sports_shortcut_${shortcut.name.lowercase()}")
                                    .semantics {
                                        selected = shortcut == selectedShortcut
                                        contentDescription = "${shortcut.label}, $count sports"
                                    }
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        role = Role.Tab
                                    ) {
                                        if (shortcut != selectedShortcut) {
                                            lastTickTimeMs = SystemClock.uptimeMillis()
                                            triggerTick()
                                            suppressScrollTicks = true
                                            lastTickedIndex = index
                                            lastSettledIndex = index
                                            onSelectShortcut(shortcut)
                                            scope.launch {
                                                try {
                                                    listState.animateScrollToItem(index)
                                                } finally {
                                                    suppressScrollTicks = false
                                                }
                                            }
                                        }
                                    }
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .padding(top = 4.dp)
                                        .graphicsLayer {
                                            translationY = dropPx
                                            alpha = alphaVal
                                            scaleX = scaleVal
                                            scaleY = scaleVal
                                        }
                                        .then(
                                            if (isFocused) {
                                                Modifier
                                                    .clip(RoundedCornerShape(18.dp))
                                                    .background(
                                                        Brush.verticalGradient(
                                                            listOf(
                                                                c.glassFillTop.copy(alpha = if (c.isDark) 0.90f else 0.94f),
                                                                c.glassFillBottom.copy(alpha = if (c.isDark) 0.72f else 0.80f)
                                                            )
                                                        )
                                                    )
                                                    .border(
                                                        width = 1.1.dp,
                                                        brush = Brush.linearGradient(
                                                            listOf(
                                                                itemAccent.copy(alpha = if (c.isDark) 0.45f else 0.35f),
                                                                c.glassRimTop.copy(alpha = if (c.isDark) 0.46f else 0.96f),
                                                                c.glassRimBottom.copy(alpha = if (c.isDark) 0.24f else 0.54f)
                                                            )
                                                        ),
                                                        shape = RoundedCornerShape(18.dp)
                                                    )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(horizontal = 11.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        imageVector = itemIcon,
                                        contentDescription = null,
                                        tint = if (isFocused) itemAccent else c.inkMuted,
                                        modifier = Modifier.size(if (isFocused) 19.dp else 16.dp)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = shortLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = if (isFocused) 12.5.sp else 11.5.sp,
                                            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                                            letterSpacing = (-0.1).sp
                                        ),
                                        color = if (isFocused) c.ink else c.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(width = 16.dp, height = 2.6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (focus > 0.45f) {
                                                    itemAccent.copy(alpha = focus)
                                                } else {
                                                    Color.Transparent
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }
        }
    }
}
