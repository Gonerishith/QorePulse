package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RangeMode
import com.example.ui.theme.QoreTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

private enum class VitalHeaderTab(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

/**
 * Clean Frozen Glass curved-arc date header modeled directly on the user's reference screenshot:
 *  - Minimal single top row: back arrow + frosted `Weekly | Monthly` pill toggle + circular calendar icon
 *  - Optional sleek `Jan..Dec` month picker row revealed strictly in `Monthly` mode
 *  - Giant editorial Month name (left) + tall light Day number (right)
 *  - Horizontally scrollable frosted glass arc ribbon using an EXACT shared quadratic Bezier curve
 *    so every day label floats uniformly above the ribbon crest and every date numeral sits dead-center
 *    inside the curved glass band.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VitalCurvedDateHeader(
    rangeMode: RangeMode,
    anchorDate: LocalDate,
    onBack: () -> Unit,
    onSelectRangeMode: (RangeMode) -> Unit,
    onSelectAnchorDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now(),
    preferDayModeOnDateSelect: Boolean = false
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    var showDatePicker by remember { mutableStateOf(false) }

    // Keep toggle strictly Weekly or Monthly (Monthly stays active even while inspecting a specific day in that month)
    var activeTab by remember {
        mutableStateOf(
            if (rangeMode == RangeMode.MONTH || rangeMode == RangeMode.YEAR) {
                VitalHeaderTab.MONTHLY
            } else {
                VitalHeaderTab.WEEKLY
            }
        )
    }

    // Track the active YearMonth displayed in Monthly mode
    var displayedYearMonth by remember(anchorDate) {
        mutableStateOf(YearMonth.from(anchorDate))
    }

    val latestOnSelectDate by rememberUpdatedState(onSelectAnchorDate)
    val latestOnSelectMode by rememberUpdatedState(onSelectRangeMode)
    val latestAnchorDate by rememberUpdatedState(anchorDate)
    val latestPreferDayMode by rememberUpdatedState(preferDayModeOnDateSelect)

    val monthListState = rememberLazyListState(
        initialFirstVisibleItemIndex = (displayedYearMonth.monthValue - 1).coerceIn(0, 11)
    )

    // Scrollable date items:
    //  - WEEKLY: rolling chronological day window ending today (snaps smoothly across weeks)
    //  - MONTHLY: ALL dates of the selected month (1..endOfMonth, capped at today if current month)
    val scrollItems = remember(activeTab, displayedYearMonth, anchorDate, today) {
        if (activeTab == VitalHeaderTab.MONTHLY) {
            val ym = displayedYearMonth
            val lastDay = if (ym == YearMonth.from(today)) today.dayOfMonth else ym.lengthOfMonth()
            (1..lastDay).map { day -> ym.atDay(day) }
        } else {
            val daysBack = maxOf(180L, ChronoUnit.DAYS.between(anchorDate, today) + 30L).coerceAtMost(730L)
            (daysBack downTo 0L).map { offset -> today.minusDays(offset) }
        }
    }

    val selectedIndex = remember(scrollItems, anchorDate) {
        val idx = scrollItems.indexOf(anchorDate)
        if (idx >= 0) idx else scrollItems.lastIndex.coerceAtLeast(0)
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val snapBehavior = rememberSnapFlingBehavior(
        lazyListState = listState,
        snapPosition = SnapPosition.Center
    )
    val scope = rememberCoroutineScope()
    var programmaticJump by remember { mutableStateOf(false) }

    // Keep centered item synchronized only when externally changed (never fight user scroll)
    LaunchedEffect(activeTab, displayedYearMonth, anchorDate, scrollItems) {
        val target = scrollItems.indexOf(anchorDate).let { if (it >= 0) it else scrollItems.lastIndex.coerceAtLeast(0) }
        if (target in scrollItems.indices && !listState.isScrollInProgress) {
            val info = listState.layoutInfo
            val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
            val currentCentered = info.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }?.index
            if (currentCentered != target) {
                programmaticJump = true
                runCatching { listState.scrollToItem(target) }
                programmaticJump = false
            }
        }
    }

    // Center selected month pill when switching to Monthly
    LaunchedEffect(activeTab, displayedYearMonth) {
        if (activeTab == VitalHeaderTab.MONTHLY) {
            val mIdx = (displayedYearMonth.monthValue - 1).coerceIn(0, 11)
            runCatching { monthListState.animateScrollToItem((mIdx - 1).coerceAtLeast(0)) }
        }
    }

    // Commit centered date when user finishes scrolling the arc
    LaunchedEffect(listState, scrollItems, activeTab) {
        snapshotFlow {
            val info = listState.layoutInfo
            val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
            val centered = info.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }?.index
            centered to listState.isScrollInProgress
        }
            .distinctUntilChanged()
            .collect { (centeredIdx, isScrolling) ->
                if (!programmaticJump && !isScrolling && centeredIdx != null && centeredIdx in scrollItems.indices) {
                    val picked = scrollItems[centeredIdx]
                    if (picked != latestAnchorDate) {
                        haptics.tick()
                        latestOnSelectDate(picked)
                        latestOnSelectMode(
                            if (activeTab == VitalHeaderTab.MONTHLY || latestPreferDayMode) RangeMode.DAY else RangeMode.WEEK
                        )
                    }
                }
            }
    }

    // Soft seamless Frozen Glass arctic slate-blue canopy matching reference screenshot cleanly
    val canopyBrush = remember(c.isDark) {
        if (c.isDark) {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF33475C),
                    0.46f to Color(0xFF283B4E),
                    1f to Color(0xFF1E2E3F)
                )
            )
        } else {
            Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color(0xFF9EAFC0),
                    0.45f to Color(0xFF889DB3),
                    1f to Color(0xFF7B92AA)
                )
            )
        }
    }
    val heroGlowColor = if (c.isDark) Color(0xFF567494).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.22f)
    val capsuleFill = Color.White.copy(alpha = if (c.isDark) 0.14f else 0.22f)
    val selectedCircleColor = if (c.isDark) Color(0xFF4F6C8A) else Color(0xFF607B97)

    val monthName = remember(anchorDate) {
        anchorDate.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
    }
    val dayText = remember(anchorDate) { anchorDate.dayOfMonth.toString() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(canopyBrush)
    ) {
        // Soft atmospheric mist highlight behind the Month/Day readout (pure radial gradient, zero blur)
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(heroGlowColor, Color.Transparent),
                    center = Offset(size.width * 0.52f, size.height * 0.58f),
                    radius = size.width * 0.62f
                ),
                center = Offset(size.width * 0.52f, size.height * 0.58f),
                radius = size.width * 0.62f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 10.dp, bottom = 14.dp)
        ) {
            // Top single clean row: minimal Back button + frosted Weekly/Monthly pill + circular Calendar button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(capsuleFill)
                        .testTag("vital_detail_back_btn")
                        .clickable {
                            haptics.tick()
                            onBack()
                        }
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Back to Vitals",
                        tint = Color.White
                    )
                }

                // Exact frosted pill capsule with crisp white active pill (`Weekly | Monthly`)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(capsuleFill)
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VitalHeaderTab.entries.forEach { tab ->
                        val isSelected = tab == activeTab
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isSelected) Color.White else Color.Transparent)
                                .testTag("vital_detail_toggle_${tab.name.lowercase()}")
                                .semantics {
                                    selected = isSelected
                                    contentDescription = tab.label
                                }
                                .clickable(
                                    role = Role.Tab,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (!isSelected) {
                                        haptics.tick()
                                        activeTab = tab
                                        if (tab == VitalHeaderTab.WEEKLY) {
                                            onSelectRangeMode(RangeMode.WEEK)
                                        } else {
                                            displayedYearMonth = YearMonth.from(anchorDate)
                                            onSelectRangeMode(RangeMode.MONTH)
                                        }
                                    }
                                }
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 14.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) Color(0xFF0F172A) else Color.White.copy(alpha = 0.88f),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Circular frosted button on the right (opens date/year picker)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(capsuleFill)
                        .testTag("vital_detail_calendar_btn")
                        .clickable {
                            haptics.tick()
                            showDatePicker = true
                        }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "Choose date",
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            // Sleek horizontal Month selector strip revealed strictly in Monthly mode
            AnimatedVisibility(
                visible = activeTab == VitalHeaderTab.MONTHLY,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                val year = displayedYearMonth.year
                val currentYm = YearMonth.from(today)
                LazyRow(
                    state = monthListState,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vital_detail_month_strip")
                ) {
                    itemsIndexed(Month.entries) { idx, month ->
                        val ym = YearMonth.of(year, month)
                        val isFuture = ym.isAfter(currentYm)
                        val isSelectedMonth = ym == displayedYearMonth
                        val shortName = month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    when {
                                        isSelectedMonth -> Color.White
                                        isFuture -> Color.Transparent
                                        else -> Color.White.copy(alpha = if (c.isDark) 0.12f else 0.18f)
                                    }
                                )
                                .testTag("vital_month_chip_${idx + 1}")
                                .clickable(enabled = !isFuture) {
                                    haptics.tick()
                                    displayedYearMonth = ym
                                    val targetDate = if (ym == currentYm) {
                                        today
                                    } else {
                                        val clampedDay = anchorDate.dayOfMonth.coerceAtMost(ym.lengthOfMonth())
                                        ym.atDay(clampedDay)
                                    }
                                    onSelectAnchorDate(targetDate)
                                    onSelectRangeMode(RangeMode.MONTH)
                                }
                                .padding(horizontal = 16.dp)
                        ) {
                            Text(
                                text = shortName,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelectedMonth) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = when {
                                    isSelectedMonth -> Color(0xFF0F172A)
                                    isFuture -> Color.White.copy(alpha = 0.28f)
                                    else -> Color.White.copy(alpha = 0.92f)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(if (activeTab == VitalHeaderTab.MONTHLY) 6.dp else 18.dp))

            // Hero Editorial Month Name + Tall Light Day Number (exact reference proportions)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = monthName,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 48.sp,
                            lineHeight = 50.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-1.4).sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (anchorDate.year != today.year) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "'${anchorDate.year.toString().takeLast(2)}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White.copy(alpha = 0.72f),
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = dayText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 54.sp,
                        lineHeight = 54.sp,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-1.2).sp
                    ),
                    color = Color.White.copy(alpha = 0.96f),
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Upward-curving Frosted Glass Scrollable Day & Date Arc
            // Both Canvas ribbon and LazyRow items share the EXACT same quadratic parabola:
            //   dropY(u) = edgeDrop * u^2   where u = (itemCenterX - viewportCenterX) / (width / 2)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .testTag("vital_detail_curved_date_strip")
            ) {
                val density = LocalDensity.current
                val containerWidthPx = with(density) { maxWidth.toPx() }
                val itemWidth = 56.dp
                val itemWidthPx = with(density) { itemWidth.toPx() }
                val sidePadding = ((maxWidth - itemWidth) / 2f).coerceAtLeast(0.dp)

                val dayLabelHeight = 20.dp
                val gapAboveRibbon = 10.dp
                val ribbonHeight = 56.dp
                val edgeDrop = 16.dp

                val ribbonTopCrestPx = with(density) { (dayLabelHeight + gapAboveRibbon).toPx() }
                val ribbonHeightPx = with(density) { ribbonHeight.toPx() }
                val edgeDropPx = with(density) { edgeDrop.toPx() }

                // Exact frosted translucent curved glass ribbon
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val topY0 = ribbonTopCrestPx + edgeDropPx
                    // For quadratic Bezier with P0.y = P2.y = crest + D, crest at t=0.5 requires P1.y = crest - D
                    val topYc = ribbonTopCrestPx - edgeDropPx
                    val botY0 = topY0 + ribbonHeightPx
                    val botYc = topYc + ribbonHeightPx

                    val ribbonPath = Path().apply {
                        moveTo(0f, topY0)
                        quadraticTo(w / 2f, topYc, w, topY0)
                        lineTo(w, botY0)
                        quadraticTo(w / 2f, botYc, 0f, botY0)
                        close()
                    }
                    drawPath(
                        path = ribbonPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (c.isDark) 0.14f else 0.19f),
                                Color.White.copy(alpha = if (c.isDark) 0.08f else 0.11f)
                            ),
                            startY = ribbonTopCrestPx,
                            endY = botY0
                        )
                    )

                    val topRim = Path().apply {
                        moveTo(0f, topY0)
                        quadraticTo(w / 2f, topYc, w, topY0)
                    }
                    drawPath(
                        path = topRim,
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (c.isDark) 0.22f else 0.36f),
                                Color.Transparent
                            )
                        ),
                        style = Stroke(width = 1.dp.toPx())
                    )

                    val bottomRim = Path().apply {
                        moveTo(0f, botY0)
                        quadraticTo(w / 2f, botYc, w, botY0)
                    }
                    drawPath(
                        path = bottomRim,
                        brush = Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (c.isDark) 0.12f else 0.22f),
                                Color.Transparent
                            )
                        ),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                LazyRow(
                    state = listState,
                    flingBehavior = snapBehavior,
                    contentPadding = PaddingValues(horizontal = sidePadding),
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(
                        items = scrollItems,
                        key = { _, date -> date.toString() }
                    ) { idx, date ->
                        val itemVisual by remember(containerWidthPx, itemWidthPx, edgeDropPx) {
                            derivedStateOf {
                                val layout = listState.layoutInfo
                                val info = layout.visibleItemsInfo.firstOrNull { it.index == idx }
                                val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                                val itemCenter = if (info != null) {
                                    info.offset + info.size / 2f
                                } else {
                                    viewportCenter + (idx - listState.firstVisibleItemIndex) * itemWidthPx
                                }
                                val halfW = (containerWidthPx / 2f).coerceAtLeast(1f)
                                val u = ((itemCenter - viewportCenter) / halfW).coerceIn(-1.25f, 1.25f)
                                // EXACT match to Canvas quadratic Bezier curve height!
                                val dropPx = edgeDropPx * (u * u)
                                val alpha = (1f - (u * u) * 0.72f).coerceIn(0.24f, 1f)
                                dropPx to alpha
                            }
                        }

                        val isSelected = idx == selectedIndex
                        val dayShort = remember(date) {
                            date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3)
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(itemWidth)
                                .height(dayLabelHeight + gapAboveRibbon + ribbonHeight)
                                .graphicsLayer {
                                    translationY = itemVisual.first
                                    alpha = itemVisual.second
                                }
                                .testTag("vital_arc_item_$date")
                                .clickable(
                                    role = Role.Tab,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    haptics.tick()
                                    scope.launch {
                                        programmaticJump = true
                                        listState.animateScrollToItem(idx)
                                        programmaticJump = false
                                        latestOnSelectDate(date)
                                        latestOnSelectMode(
                                            if (activeTab == VitalHeaderTab.MONTHLY || latestPreferDayMode) RangeMode.DAY else RangeMode.WEEK
                                        )
                                    }
                                }
                        ) {
                            // Day label floating uniformly above the frosted arc crest
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.height(dayLabelHeight)
                            ) {
                                Text(
                                    text = dayShort,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.88f),
                                    maxLines = 1
                                )
                            }

                            Spacer(modifier = Modifier.height(gapAboveRibbon))

                            // Date numeral centered EXACTLY on the vertical centerline of the curved frosted ribbon
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(ribbonHeight)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) selectedCircleColor else Color.Transparent)
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 18.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = remember(anchorDate) {
            anchorDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = datePickerState.selectedDateMillis?.let { millis ->
                            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        }
                        if (picked != null) {
                            val clamped = if (picked.isAfter(today)) today else picked
                            haptics.tick()
                            displayedYearMonth = YearMonth.from(clamped)
                            onSelectAnchorDate(clamped)
                            onSelectRangeMode(
                                if (activeTab == VitalHeaderTab.MONTHLY || preferDayModeOnDateSelect) RangeMode.DAY else RangeMode.WEEK
                            )
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                Row {
                    if (anchorDate != today) {
                        TextButton(
                            onClick = {
                                haptics.tick()
                                displayedYearMonth = YearMonth.from(today)
                                onSelectAnchorDate(today)
                                onSelectRangeMode(
                                    if (preferDayModeOnDateSelect) {
                                        RangeMode.DAY
                                    } else if (activeTab == VitalHeaderTab.MONTHLY) {
                                        RangeMode.MONTH
                                    } else {
                                        RangeMode.WEEK
                                    }
                                )
                                showDatePicker = false
                            }
                        ) {
                            Text("Today")
                        }
                    }
                    TextButton(onClick = { showDatePicker = false }) {
                        Text("Cancel")
                    }
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
