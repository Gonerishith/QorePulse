package com.example.ui.components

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.QoreTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Smooth 3D drum-style vertical scroll wheel picker for Height & Weight on the Welcome / Profile
 * screen. The centered value pops forward in scale, opacity, and subtle perspective tilt while
 * neighbors recede smoothly, framed inside a Frozen Glass selection lens with haptic ticks.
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
    val haptics = rememberQoreHaptics()
    val scope = rememberCoroutineScope()

    val itemHeight = 44.dp
    val wheelHeight = 168.dp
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

    // Keep the parent screen's vertical scroll from hijacking drags while spinning the wheel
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

    // Track the live centered item for crisp haptic feedback and instant baseline preview updates
    LaunchedEffect(listState) {
        snapshotFlow {
            if (!listState.isScrollInProgress) return@snapshotFlow null
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) null
            else {
                val centerPx = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                visible.minByOrNull { item ->
                    abs((item.offset + item.size / 2f) - centerPx)
                }?.index
            }
        }
            .mapNotNull { idx -> idx?.let { latestValues.getOrNull(it) } }
            .distinctUntilChanged()
            .collect { value ->
                if (value != latestSelected) {
                    haptics.tick()
                    onValueChange(value)
                }
            }
    }

    // Smoothly align wheel when units switch (cm/kg <-> in/lb) or value changes externally
    LaunchedEffect(values, selectedValue) {
        val targetIdx = values.indexOf(selectedValue)
        if (targetIdx >= 0 && !listState.isScrollInProgress) {
            val info = listState.layoutInfo
            val centerPx = (info.viewportStartOffset + info.viewportEndOffset) / 2f
            val centeredIdx = info.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2f) - centerPx)
            }?.index
            if (centeredIdx != targetIdx) {
                listState.scrollToItem(targetIdx)
            }
        }
    }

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
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            c.cardSubtle.copy(alpha = if (c.isDark) 0.42f else 0.56f),
                            c.glassFillTop.copy(alpha = if (c.isDark) 0.52f else 0.68f),
                            c.cardSubtle.copy(alpha = if (c.isDark) 0.42f else 0.56f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            c.glassRimTop.copy(alpha = if (c.isDark) 0.28f else 0.85f),
                            c.glassRimBottom.copy(alpha = if (c.isDark) 0.16f else 0.45f)
                        )
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
                .nestedScroll(nestedScrollGuard)
                .testTag(testTag)
                .semantics {
                    contentDescription = "$title wheel picker, currently ${valueFormatter(selectedValue)} $unitLabel. Scroll up or down to adjust."
                }
        ) {
            // Centered Frozen Glass lens band behind the active popped-forward number
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(itemHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                accentColor.copy(alpha = if (c.isDark) 0.18f else 0.12f),
                                c.glassFillTop.copy(alpha = if (c.isDark) 0.72f else 0.86f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = accentColor.copy(alpha = if (c.isDark) 0.45f else 0.34f),
                        shape = RoundedCornerShape(14.dp)
                    )
            )

            LazyColumn(
                state = listState,
                flingBehavior = snapFling,
                contentPadding = PaddingValues(vertical = verticalPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(
                    items = values,
                    key = { _, v -> v }
                ) { index, value ->
                    val isCentered by remember(index) {
                        derivedStateOf {
                            val info = listState.layoutInfo
                            val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == index }
                            val offsetSlots = if (itemInfo != null && itemInfo.size > 0) {
                                val centerPx = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                                val itemCenterPx = itemInfo.offset + itemInfo.size / 2f
                                (itemCenterPx - centerPx) / itemInfo.size.toFloat()
                            } else {
                                (index - safeIndex).toFloat()
                            }
                            abs(offsetSlots) < 0.36f
                        }
                    }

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
                                haptics.tick()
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
                                    (index - safeIndex).toFloat()
                                }
                                val dist = abs(offsetSlots).coerceIn(0f, 2.5f)
                                val scale = (1.22f - dist * 0.24f).coerceIn(0.68f, 1.22f)
                                scaleX = scale
                                scaleY = scale
                                alpha = (1f - dist * 0.40f).coerceIn(0.18f, 1f)
                                rotationX = (-offsetSlots * 26f).coerceIn(-55f, 55f)
                                cameraDistance = 12f * density
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = formatted,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 20.sp,
                                    fontWeight = if (isCentered) FontWeight.Bold else FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (isCentered) c.ink else c.inkMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                            if (isCentered) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = unitLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = accentColor,
                                    modifier = Modifier.padding(bottom = 3.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Soft top & bottom fade masks so wheel entries melt seamlessly into the card
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                c.glassFillTop.copy(alpha = if (c.isDark) 0.72f else 0.85f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                c.glassFillBottom.copy(alpha = if (c.isDark) 0.76f else 0.88f)
                            )
                        )
                    )
            )
        }
    }
}
