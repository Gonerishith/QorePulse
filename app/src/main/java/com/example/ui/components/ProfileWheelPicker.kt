package com.example.ui.components

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.QoreTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow

private data class WheelScrollSnapshot(
    val centeredIndex: Int?,
    val isScrolling: Boolean
)

/**
 * Tactile 3D cylindrical drum wheel picker for Height & Weight on the Profile screen.
 *
 * Key motion & feedback characteristics:
 * - Zero horizontal jump jitter: [unitLabel] is anchored inside the Frozen Glass selection lens
 *   while scrolling digits stay locked along a single vertical axis with tabular numerals (`tnum`).
 * - Zero per-frame Compose recomposition during drags: smooth cosine-falloff scale, opacity,
 *   perspective tilt, and subtle cylindrical vertical compression run purely in `graphicsLayer`.
 * - Velocity-aware mechanical detent haptics using `CLOCK_TICK` (throttled during fast flings to
 *   prevent muddy buzz) with guaranteed emission and settle feedback on the final stopped value.
 */
@Composable
fun BodyMetricWheelPicker(
    title: String,
    unitLabel: String,
    values: List<Int>,
    selectedValue: Int,
    onValueChange: (Int) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    valueFormatter: (Int) -> String = { it.toString() },
    testTag: String = "body_metric_wheel"
) {
    val c = QoreTheme.colors
    val view = LocalView.current
    val fallbackHaptics = rememberQoreHaptics()
    val scope = rememberCoroutineScope()

    val itemHeight = 48.dp
    val wheelHeight = 180.dp
    val verticalPadding = (wheelHeight - itemHeight) / 2

    val safeIndex = remember(values, selectedValue) {
        values.indexOf(selectedValue).takeIf { it >= 0 } ?: 0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeIndex)
    val snapFling = rememberSnapFlingBehavior(
        lazyListState = listState,
        snapPosition = SnapPosition.Center
    )

    val latestValues by rememberUpdatedState(values)
    val latestSelected by rememberUpdatedState(selectedValue)
    val latestOnValueChange by rememberUpdatedState(onValueChange)

    var lastTickTimeMs by remember { mutableLongStateOf(0L) }
    var lastEmitTimeMs by remember { mutableLongStateOf(0L) }
    var lastTickedIndex by remember { mutableIntStateOf(safeIndex) }
    var lastSettledIndex by remember { mutableIntStateOf(safeIndex) }

    val triggerDetentTick: () -> Unit = remember(view, fallbackHaptics) {
        {
            val handled = view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (!handled) {
                fallbackHaptics.tick()
            }
        }
    }

    // Subtle visual highlight while actively dragging or flinging the drum
    val lensGlow by animateFloatAsState(
        targetValue = if (listState.isScrollInProgress) 1f else 0f,
        animationSpec = tween(durationMillis = if (listState.isScrollInProgress) 120 else 220),
        label = "wheel_lens_glow"
    )

    // Keep the parent screen's vertical scroll from hijacking drags at wheel boundaries
    val nestedScrollGuard = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset = Offset(0f, available.y)

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity
            ): Velocity = Velocity(0f, available.y)
        }
    }

    // Continuously observe both centered index and scroll state so the final settled item
    // is never dropped and fast flings emit crisp throttled mechanical detents.
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            val centeredIdx = if (visible.isEmpty()) {
                null
            } else {
                val centerPx = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                visible.minByOrNull { item ->
                    abs((item.offset + item.size / 2f) - centerPx)
                }?.index
            }
            WheelScrollSnapshot(
                centeredIndex = centeredIdx,
                isScrolling = listState.isScrollInProgress
            )
        }
            .distinctUntilChanged()
            .collect { snapshot ->
                val idx = snapshot.centeredIndex ?: return@collect
                val value = latestValues.getOrNull(idx) ?: return@collect
                val now = SystemClock.uptimeMillis()

                if (snapshot.isScrolling) {
                    if (idx != lastTickedIndex) {
                        lastTickedIndex = idx
                        if (now - lastTickTimeMs >= DETENT_HAPTIC_COOLDOWN_MS) {
                            lastTickTimeMs = now
                            triggerDetentTick()
                        }
                    }
                    // Pace live preview updates during rapid flings to keep frame times silky
                    if (value != latestSelected && now - lastEmitTimeMs >= LIVE_EMIT_THROTTLE_MS) {
                        lastEmitTimeMs = now
                        latestOnValueChange(value)
                    }
                } else {
                    // Always emit the exact settled item so the final value is never lost
                    if (value != latestSelected) {
                        lastEmitTimeMs = now
                        latestOnValueChange(value)
                    }
                    // Gentle detent confirmation if the wheel settled onto a newly selected slot
                    if (idx != lastSettledIndex) {
                        if (idx != lastTickedIndex || now - lastTickTimeMs >= SETTLE_HAPTIC_GAP_MS) {
                            lastTickTimeMs = now
                            triggerDetentTick()
                        }
                        lastTickedIndex = idx
                        lastSettledIndex = idx
                    }
                }
            }
    }

    // Align wheel silently when units switch (cm/kg <-> in/lb) or value changes externally
    LaunchedEffect(values, selectedValue) {
        val targetIdx = values.indexOf(selectedValue)
        if (targetIdx >= 0 && !listState.isScrollInProgress) {
            val info = listState.layoutInfo
            val centerPx = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            val centeredIdx = info.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2f) - centerPx)
            }?.index
            if (centeredIdx != targetIdx) {
                lastTickedIndex = targetIdx
                lastSettledIndex = targetIdx
                listState.scrollToItem(targetIdx)
            }
        }
    }

    val shape = RoundedCornerShape(20.dp)
    val lensShape = RoundedCornerShape(14.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = c.ink
            )
            Text(
                text = "($unitLabel)",
                style = MaterialTheme.typography.labelSmall,
                color = c.inkMuted
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(wheelHeight)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            c.cardSubtle.copy(alpha = if (c.isDark) 0.42f else 0.56f),
                            c.glassFillTop.copy(alpha = if (c.isDark) 0.54f else 0.70f),
                            c.cardSubtle.copy(alpha = if (c.isDark) 0.42f else 0.56f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            c.glassRimTop.copy(alpha = if (c.isDark) 0.30f else 0.88f),
                            c.glassRimBottom.copy(alpha = if (c.isDark) 0.16f else 0.46f)
                        )
                    ),
                    shape = shape
                )
                .nestedScroll(nestedScrollGuard)
                .testTag(testTag)
                .semantics {
                    contentDescription = "$title wheel picker, currently ${valueFormatter(selectedValue)} $unitLabel. Scroll up or down to adjust."
                }
        ) {
            // Centered Frozen Glass lens with stationary unit label so digits never jump sideways
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(itemHeight)
                    .clip(lensShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                accentColor.copy(alpha = (if (c.isDark) 0.18f else 0.11f) + 0.06f * lensGlow),
                                c.glassFillTop.copy(alpha = if (c.isDark) 0.72f else 0.88f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                accentColor.copy(alpha = (if (c.isDark) 0.52f else 0.40f) + 0.18f * lensGlow),
                                c.glassRimBottom.copy(alpha = if (c.isDark) 0.24f else 0.55f)
                            )
                        ),
                        shape = lensShape
                    )
            ) {
                // Subtle top specular hairline for crystalline glass depth
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (c.isDark) 0.22f else 0.75f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Text(
                    text = unitLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp
                    ),
                    color = accentColor.copy(alpha = 0.88f + 0.12f * lensGlow),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 12.dp, top = 2.dp)
                )
            }

            LazyColumn(
                state = listState,
                flingBehavior = snapFling,
                contentPadding = PaddingValues(vertical = verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 22.dp)
            ) {
                itemsIndexed(
                    items = values,
                    key = { _, v -> v }
                ) { index, value ->
                    val interaction = remember { MutableInteractionSource() }
                    val formatted = remember(value, valueFormatter) { valueFormatter(value) }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(itemHeight)
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) {
                                scope.launch {
                                    listState.animateScrollToItem(index)
                                }
                            }
                            .graphicsLayer {
                                val info = listState.layoutInfo
                                val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == index }
                                val offsetSlots = if (itemInfo != null && itemInfo.size > 0) {
                                    val centerPx = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                                    val itemCenterPx = itemInfo.offset + itemInfo.size / 2f
                                    (itemCenterPx - centerPx) / itemInfo.size.toFloat()
                                } else {
                                    (index - listState.firstVisibleItemIndex).toFloat()
                                }

                                val clamped = offsetSlots.coerceIn(-MAX_VISIBLE_SLOTS, MAX_VISIBLE_SLOTS)
                                val normalized = (abs(clamped) / MAX_VISIBLE_SLOTS).coerceIn(0f, 1f)
                                // Smooth bell curve (zero derivative at center & edges) eliminates linear kink
                                val cosineFocus = ((cos(normalized * PI.toFloat()) + 1f) / 2f)
                                val focus = cosineFocus.pow(1.4f)

                                val scale = 0.74f + 0.44f * focus
                                scaleX = scale
                                scaleY = scale
                                alpha = 0.16f + 0.84f * focus
                                rotationX = (-clamped * 24f).coerceIn(-52f, 52f)
                                // Subtle cylindrical foreshortening pulls outer rows toward the rim naturally
                                translationY = -clamped * abs(clamped) * (size.height * 0.045f)
                                cameraDistance = 14f * density
                            }
                    ) {
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 21.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = c.ink,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Soft top & bottom fade masks so wheel entries melt seamlessly into the frosted shell
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                c.glassFillTop.copy(alpha = if (c.isDark) 0.76f else 0.88f),
                                c.glassFillTop.copy(alpha = if (c.isDark) 0.28f else 0.36f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                c.glassFillBottom.copy(alpha = if (c.isDark) 0.30f else 0.38f),
                                c.glassFillBottom.copy(alpha = if (c.isDark) 0.80f else 0.90f)
                            )
                        )
                    )
            )
        }
    }
}

private const val MAX_VISIBLE_SLOTS = 2.4f
private const val DETENT_HAPTIC_COOLDOWN_MS = 32L
private const val SETTLE_HAPTIC_GAP_MS = 20L
private const val LIVE_EMIT_THROTTLE_MS = 95L
