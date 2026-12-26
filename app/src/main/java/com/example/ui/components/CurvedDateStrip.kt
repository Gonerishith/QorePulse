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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.QoreTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

@Immutable
data class CurvedDateItemVisuals(
    val dropDp: Float,
    val alpha: Float,
    val scale: Float,
    val focusProgress: Float
)

private data class CurvedDateScrollSnapshot(
    val centeredIndex: Int?,
    val isScrolling: Boolean
)

private const val DAY_DETENT_COOLDOWN_MS = 28L
private const val DAY_SETTLE_GAP_MS = 18L

object CurvedDateStripMath {

    const val MAX_ARC_DROP_DP = 32f

    /**
     * Builds an ascending chronological list of dates ending at [maxDate] and spanning [daysBack]
     * days into the past (inclusive).
     */
    fun buildDateWindow(
        maxDate: LocalDate = LocalDate.now(),
        daysBack: Int = 180
    ): List<LocalDate> {
        val safeBack = daysBack.coerceAtLeast(0)
        return (safeBack downTo 0).map { offset -> maxDate.minusDays(offset.toLong()) }
    }

    /**
     * Builds a scroll window that always contains [selectedDate] even when picked far in the past
     * (e.g., an earlier month/year from the calendar dialog) without allocating unbounded lists.
     */
    fun buildWindowContaining(
        selectedDate: LocalDate,
        today: LocalDate = LocalDate.now(),
        daysBack: Int = 180
    ): List<LocalDate> {
        val maxDate = if (selectedDate.isAfter(today)) selectedDate else today
        val daysFromMax = ChronoUnit.DAYS.between(selectedDate, maxDate).toInt().coerceAtLeast(0)
        return if (daysFromMax <= daysBack) {
            buildDateWindow(maxDate = maxDate, daysBack = daysBack)
        } else {
            val start = selectedDate.minusDays(60)
            val end = minOf(maxDate, selectedDate.plusDays(60))
            val span = ChronoUnit.DAYS.between(start, end).toInt().coerceAtLeast(0)
            (0..span).map { offset -> start.plusDays(offset.toLong()) }
        }
    }

    /**
     * Computes concave U-arc geometry and depth attenuation as a function of distance (in slot
     * widths) from the horizontal center of the strip. Center dips lowest (+32.dp) while both left
     * and right outer corners curve clearly upward.
     */
    fun visualsForSlotOffset(offsetFromCenter: Float): CurvedDateItemVisuals {
        val dist = abs(offsetFromCenter).coerceIn(0f, 2.6f)
        val normalized = (dist / 2.2f).coerceIn(0f, 1f)
        val dropFraction = ((1.0 + cos(normalized * PI)) / 2.0).toFloat()
        val dropDp = dropFraction * MAX_ARC_DROP_DP
        val alpha = (1f - dist * 0.25f).coerceIn(0.30f, 1f)
        val scale = (1.10f - dist * 0.08f).coerceIn(0.88f, 1.10f)
        val focusProgress = (1f - (dist / 0.55f)).coerceIn(0f, 1f)
        return CurvedDateItemVisuals(
            dropDp = dropDp,
            alpha = alpha,
            scale = scale,
            focusProgress = focusProgress
        )
    }

    fun formatReadableDaySubtitle(
        date: LocalDate,
        today: LocalDate = LocalDate.now()
    ): String {
        val fullFmt = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.getDefault())
        val shortFmt = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
        return when (date) {
            today -> "Today · ${date.format(shortFmt)}"
            today.minusDays(1) -> "Yesterday · ${date.format(shortFmt)}"
            else -> date.format(fullFmt)
        }
    }
}

/**
 * Scrollable curved Day + Date picker strip for the top of Activity & Sleep screens.
 * Both left and right corners sweep upward in a concave arc while the selected date dips to the
 * center. Tapping the open space directly under the curve (or tapping the centered active date)
 * opens a full Day / Month / Year calendar dialog.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurvedDateStrip(
    selectedDate: LocalDate,
    onSelectDate: (LocalDate) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    daysBack: Int = 180
) {
    val c = QoreTheme.colors
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var showCalendarDialog by remember { mutableStateOf(false) }

    val dates = remember(selectedDate, today, daysBack) {
        CurvedDateStripMath.buildWindowContaining(
            selectedDate = selectedDate,
            today = today,
            daysBack = daysBack
        )
    }
    val selectedIndex = remember(dates, selectedDate) {
        dates.indexOf(selectedDate).let { idx -> if (idx >= 0) idx else dates.lastIndex }
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val snapFling = rememberSnapFlingBehavior(
        lazyListState = listState,
        snapPosition = SnapPosition.Center
    )

    val latestSelectedDate by rememberUpdatedState(selectedDate)
    val latestDates by rememberUpdatedState(dates)

    var lastTickTimeMs by remember { mutableLongStateOf(0L) }
    var lastTickedIndex by remember { mutableIntStateOf(selectedIndex) }
    var lastSettledIndex by remember { mutableIntStateOf(selectedIndex) }
    var suppressScrollTicks by remember { mutableStateOf(false) }

    val triggerDayTick: () -> Unit = remember(view, haptic) {
        {
            val handled = view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            if (!handled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    val dayNameFormatter = remember { DateTimeFormatter.ofPattern("EEE", Locale.getDefault()) }
    val fullDateDescFormatter = remember { DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault()) }

    // Fire crisp 1-by-1 detent ticks as each day crosses center during drags/flings,
    // and always commit the final settled date when scrolling stops.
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
            CurvedDateScrollSnapshot(
                centeredIndex = centeredIdx,
                isScrolling = listState.isScrollInProgress
            )
        }
            .distinctUntilChanged()
            .collect { snapshot ->
                val idx = snapshot.centeredIndex ?: return@collect
                val dateAtCenter = latestDates.getOrNull(idx) ?: return@collect
                val now = SystemClock.uptimeMillis()

                if (snapshot.isScrolling) {
                    if (idx != lastTickedIndex) {
                        lastTickedIndex = idx
                        if (!suppressScrollTicks && now - lastTickTimeMs >= DAY_DETENT_COOLDOWN_MS) {
                            lastTickTimeMs = now
                            triggerDayTick()
                        }
                    }
                } else {
                    if (dateAtCenter != latestSelectedDate) {
                        onSelectDate(dateAtCenter)
                    }
                    if (idx != lastSettledIndex) {
                        if (!suppressScrollTicks && idx != lastTickedIndex && now - lastTickTimeMs >= DAY_SETTLE_GAP_MS) {
                            lastTickTimeMs = now
                            triggerDayTick()
                        }
                        lastTickedIndex = idx
                        lastSettledIndex = idx
                    }
                    suppressScrollTicks = false
                }
            }
    }

    // Keep strip centered when selectedDate changes externally (e.g., via calendar picker or cross-tab sync)
    LaunchedEffect(selectedDate, dates) {
        val targetIdx = dates.indexOf(selectedDate)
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

    val calendarInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("date_strip")
    ) {
        val itemWidth = remember(maxWidth) {
            (maxWidth / 5f).coerceIn(58.dp, 76.dp)
        }
        val sidePadding = remember(maxWidth, itemWidth) {
            ((maxWidth - itemWidth) / 2f).coerceAtLeast(0.dp)
        }
        val arcContainerHeight = 112.dp

        Box(modifier = Modifier.fillMaxWidth()) {
            // Layer 1: Feathered translucent frost shadow & mist behind the curved glass shelf (zero GPU RenderEffect blur)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(arcContainerHeight)
            ) {
                val w = size.width
                val h = size.height
                val cornerY = h * 0.50f
                val bottomDipY = h * 0.96f
                val controlY = 2f * bottomDipY - cornerY

                val shadowColor = if (c.isDark) Color.Black else Color(0xFF334155)
                val shadowPath = Path().apply {
                    moveTo(0f, cornerY + 3.dp.toPx())
                    quadraticTo(w / 2f, controlY + 5.dp.toPx(), w, cornerY + 3.dp.toPx())
                }
                drawPath(
                    path = shadowPath,
                    color = shadowColor.copy(alpha = if (c.isDark) 0.14f else 0.045f),
                    style = Stroke(width = 24.dp.toPx())
                )
                drawPath(
                    path = shadowPath,
                    color = shadowColor.copy(alpha = if (c.isDark) 0.22f else 0.065f),
                    style = Stroke(width = 14.dp.toPx())
                )
                drawPath(
                    path = shadowPath,
                    color = shadowColor.copy(alpha = if (c.isDark) 0.30f else 0.085f),
                    style = Stroke(width = 7.dp.toPx())
                )

                val frostMistPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, cornerY)
                    quadraticTo(w / 2f, controlY, 0f, cornerY)
                    close()
                }
                drawPath(
                    path = frostMistPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            c.ambientFrostA.copy(alpha = if (c.isDark) 0.34f else 0.48f),
                            c.glassFillBottom.copy(alpha = if (c.isDark) 0.22f else 0.35f),
                            Color.Transparent
                        )
                    )
                )
            }

            // Layer 2: Crisp Frozen Glass concave arc surface, specular sheen, and beveled ice lip
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(arcContainerHeight)
            ) {
                val w = size.width
                val h = size.height
                val cornerY = h * 0.50f
                val bottomDipY = h * 0.96f
                // Exact quadratic Bezier control point so midpoint at t=0.5 lands at bottomDipY
                val controlY = 2f * bottomDipY - cornerY

                val shelfPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w, 0f)
                    lineTo(w, cornerY)
                    quadraticTo(w / 2f, controlY, 0f, cornerY)
                    close()
                }

                // Milky/graphite frosted translucent glass body
                drawPath(
                    path = shelfPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            c.glassFillTop.copy(alpha = if (c.isDark) 0.62f else 0.72f),
                            c.glassFillBottom.copy(alpha = if (c.isDark) 0.52f else 0.66f),
                            c.glassFillBottom.copy(alpha = if (c.isDark) 0.74f else 0.84f)
                        )
                    )
                )

                // Subtle diagonal specular frost reflection clipped inside the curved shelf
                clipPath(shelfPath) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                c.glassSheen.copy(alpha = if (c.isDark) 0.14f else 0.48f),
                                Color.Transparent,
                                c.glassSheen.copy(alpha = if (c.isDark) 0.08f else 0.28f),
                                Color.Transparent
                            ),
                            start = Offset(w * 0.05f, 0f),
                            end = Offset(w * 0.95f, h)
                        )
                    )
                    // Subtle center frost condensation glow right beneath the active date
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                if (c.isDark) Color(0x28DCEBFF) else Color(0x66FFFFFF),
                                Color.Transparent
                            ),
                            center = Offset(w / 2f, h * 0.68f),
                            radius = w * 0.28f
                        ),
                        radius = w * 0.28f,
                        center = Offset(w / 2f, h * 0.68f)
                    )
                }

                // Soft under-lip bevel hairline for physical glass thickness
                val outerRimPath = Path().apply {
                    moveTo(0f, cornerY + 1.dp.toPx())
                    quadraticTo(w / 2f, controlY + 1.dp.toPx(), w, cornerY + 1.dp.toPx())
                }
                drawPath(
                    path = outerRimPath,
                    color = if (c.isDark) Color.Black.copy(alpha = 0.34f) else Color(0xFF94A3B8).copy(alpha = 0.24f),
                    style = Stroke(width = 1.dp.toPx())
                )

                // Luminous frosted bevel highlight running cleanly along the curved edge
                val curveLinePath = Path().apply {
                    moveTo(0f, cornerY)
                    quadraticTo(w / 2f, controlY, w, cornerY)
                }
                drawPath(
                    path = curveLinePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            c.glassRimBottom.copy(alpha = if (c.isDark) 0.16f else 0.32f),
                            c.glassRimTop.copy(alpha = if (c.isDark) 0.44f else 0.94f),
                            if (c.isDark) Color(0x66FFFFFF) else Color.White,
                            c.glassRimTop.copy(alpha = if (c.isDark) 0.44f else 0.94f),
                            c.glassRimBottom.copy(alpha = if (c.isDark) 0.16f else 0.32f)
                        )
                    ),
                    style = Stroke(width = 1.25.dp.toPx())
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LazyRow(
                    state = listState,
                    flingBehavior = snapFling,
                    contentPadding = PaddingValues(horizontal = sidePadding),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                ) {
                    itemsIndexed(
                        items = dates,
                        key = { _, date -> date.toEpochDay() }
                    ) { index, date ->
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

                        val visuals = remember(offsetSlots) {
                            CurvedDateStripMath.visualsForSlotOffset(offsetSlots)
                        }
                        val isSelected = date == selectedDate
                        val dropPx = with(density) { visuals.dropDp.dp.toPx() }
                        val weekday = remember(date) { date.format(dayNameFormatter) }
                        val readableDesc = remember(date) { date.format(fullDateDescFormatter) }
                        val interactionSource = remember { MutableInteractionSource() }

                        Box(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier
                                .width(itemWidth)
                                .height(92.dp)
                                .testTag("date_strip_item_$date")
                                .semantics {
                                    selected = isSelected
                                    contentDescription = if (date == today) {
                                        "Today, $readableDesc. Tap again to open calendar."
                                    } else {
                                        "$readableDesc. Tap again to open calendar."
                                    }
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab
                                ) {
                                    if (date != selectedDate) {
                                        lastTickTimeMs = SystemClock.uptimeMillis()
                                        triggerDayTick()
                                        suppressScrollTicks = true
                                        lastTickedIndex = index
                                        lastSettledIndex = index
                                        onSelectDate(date)
                                        scope.launch {
                                            try {
                                                listState.animateScrollToItem(index)
                                            } finally {
                                                suppressScrollTicks = false
                                            }
                                        }
                                    } else {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showCalendarDialog = true
                                    }
                                }
                        ) {
                            val isFocused = visuals.focusProgress > 0.5f
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .graphicsLayer {
                                        translationY = dropPx
                                        alpha = visuals.alpha
                                        scaleX = visuals.scale
                                        scaleY = visuals.scale
                                    }
                                    .then(
                                        if (isFocused) {
                                            Modifier
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            c.glassFillTop.copy(alpha = if (c.isDark) 0.88f else 0.92f),
                                                            c.glassFillBottom.copy(alpha = if (c.isDark) 0.68f else 0.78f)
                                                        )
                                                    )
                                                )
                                                .border(
                                                    width = 1.dp,
                                                    brush = Brush.linearGradient(
                                                        listOf(
                                                            c.glassRimTop.copy(alpha = if (c.isDark) 0.42f else 0.95f),
                                                            c.glassRimBottom.copy(alpha = if (c.isDark) 0.22f else 0.52f)
                                                        )
                                                    ),
                                                    shape = RoundedCornerShape(18.dp)
                                                )
                                        } else Modifier
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = weekday,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (isFocused) c.ink else c.inkMuted,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(1.dp))
                                Text(
                                    text = date.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 17.sp,
                                        fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isFocused) c.ink else c.inkMuted,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .size(width = 14.dp, height = 2.5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (visuals.focusProgress > 0.45f) {
                                                accentColor.copy(alpha = visuals.focusProgress)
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

            // Invisible full-width tap zone directly under the curve to open Day/Month/Year calendar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .minimumInteractiveComponentSize()
                    .fillMaxWidth()
                    .height(28.dp)
                    .testTag("date_strip_calendar_hotspot")
                    .semantics {
                        contentDescription = "Open calendar to pick date, month, and year. Current date is ${
                            selectedDate.format(fullDateDescFormatter)
                        }"
                    }
                    .clickable(
                        interactionSource = calendarInteraction,
                        indication = null,
                        role = Role.Button
                    ) {
                        triggerDayTick()
                        showCalendarDialog = true
                    }
            )
        }
    }

    if (showCalendarDialog) {
        val initialMillis = remember(selectedDate) {
            selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        DatePickerDialog(
            onDismissRequest = { showCalendarDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedMillis = datePickerState.selectedDateMillis
                        if (pickedMillis != null) {
                            val pickedDate = Instant.ofEpochMilli(pickedMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            onSelectDate(pickedDate)
                        }
                        showCalendarDialog = false
                    },
                    modifier = Modifier.testTag("date_strip_calendar_confirm")
                ) {
                    Text("Select", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCalendarDialog = false },
                    modifier = Modifier.testTag("date_strip_calendar_cancel")
                ) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(28.dp)
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = "Jump to date",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp)
                    )
                }
            )
        }
    }
}
