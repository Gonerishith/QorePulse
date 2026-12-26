package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.ble.BleConnectionStatus
import com.example.data.ble.BleUiState
import com.example.data.model.AppTab
import com.example.data.model.Formatters
import com.example.data.model.HealthConnectAvailability
import com.example.data.model.HeroTimePeriod
import com.example.data.model.ProfileAnalyzer
import com.example.data.model.ProfileMetrics
import com.example.data.model.UnitSystem
import com.example.data.model.VitalDetailMetric
import com.example.data.ai.AiCoachStatus
import com.example.data.ai.AiCoachUiState
import com.example.data.prefs.UserProfile
import com.example.data.repository.ArchiveStats
import com.example.ui.HomeUiState
import com.example.ui.components.AiCoachBottomCard
import com.example.ui.components.AuroraActionBanner
import com.example.ui.components.FrostedAmbientBackdrop
import com.example.ui.components.FrostedGlass
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.MetricPillCard
import com.example.ui.components.SegmentedSpectrumRing
import com.example.ui.components.SpectrumBarChartCard
import com.example.ui.components.StaggeredMetricEntrance
import com.example.ui.components.frostedGlassFill
import com.example.ui.components.rememberQoreHaptics
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentHrv
import com.example.ui.theme.AccentSleep
import com.example.ui.theme.AccentSpO2
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.HeroBottomScrim
import com.example.ui.theme.HeroGlassBorder
import com.example.ui.theme.HeroGlassPill
import com.example.ui.theme.HeroLiveDot
import com.example.ui.theme.HeroTopScrim
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.SpectrumCyan
import com.example.ui.theme.SpectrumEmerald
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    homeState: HomeUiState,
    profile: UserProfile,
    profileMetrics: ProfileMetrics,
    archiveStats: ArchiveStats,
    hcAvailability: HealthConnectAvailability,
    grantedCount: Int,
    stepGoal: Int,
    sleepGoalMinutes: Int,
    unitSystem: UnitSystem,
    selectedSource: String?,
    bleState: BleUiState = BleUiState(),
    aiCoachState: AiCoachUiState = AiCoachUiState(),
    onRequestPermissions: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenBlePairing: () -> Unit = {},
    onRefreshAiCoach: () -> Unit = {},
    onAskAiCoach: (question: String, promptLabel: String?) -> Unit = { _, _ -> },
    onClearAiCoachReply: () -> Unit = {},
    onExpandAiCoach: () -> Unit = {},
    onNavigate: (AppTab) -> Unit,
    onOpenVitalDetail: (VitalDetailMetric) -> Unit = { onNavigate(AppTab.VITALS) }
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val dateFmt = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
    val currentHour = LocalTime.now().hour
    val heroPeriod = Formatters.heroPeriodForHour(currentHour)
    val baseGreeting = Formatters.greetingForHour(currentHour)
    val heroGreeting = if (profile.name.isNotBlank()) "$baseGreeting, ${profile.name}" else baseGreeting
    val initial = profile.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Q"

    val heroBackdropRes = when (heroPeriod) {
        HeroTimePeriod.MORNING -> R.drawable.img_hero_morning
        HeroTimePeriod.AFTERNOON -> R.drawable.img_hero_afternoon
        HeroTimePeriod.EVENING -> R.drawable.img_hero_evening
        HeroTimePeriod.NIGHT -> R.drawable.img_hero_night
    }

    val stepsProgress = homeState.todayActivity.steps?.let {
        (it.toFloat() / stepGoal.coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    val stepGoalCenterText = Formatters.formatSteps(homeState.todayActivity.steps)
    val isConnected = hcAvailability == HealthConnectAvailability.AVAILABLE && grantedCount > 0

    val statusDotColor = when {
        isConnected && homeState.availableMetricsCount > 0 -> HeroLiveDot
        isConnected -> Color(0xFFFCD34D)
        else -> Color(0xFFFCA5A5)
    }
    val statusText = when {
        hcAvailability == HealthConnectAvailability.UNAVAILABLE -> "Health Connect missing"
        hcAvailability == HealthConnectAvailability.UPDATE_REQUIRED -> "Update Health Connect"
        grantedCount == 0 -> "Connect Health Connect"
        homeState.availableMetricsCount > 0 -> "${homeState.availableMetricsCount} metrics · Pull to refresh"
        else -> "Connected · Pull down to sync"
    }

    val analysisSummary = ProfileAnalyzer.buildDailyAnalysisSummary(
        profile = profile,
        metrics = profileMetrics,
        stepsToday = homeState.todayActivity.steps,
        stepGoal = stepGoal,
        sleepMinutes = homeState.latestSleep?.totalMinutes,
        sleepGoalMinutes = sleepGoalMinutes,
        restingHr = homeState.latestRestingHr,
        totalCalories = homeState.todayActivity.totalCaloriesKcal,
        hrv = homeState.latestHrv,
        spo2 = homeState.latestSpO2
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas),
        contentPadding = PaddingValues(bottom = 112.dp)
    ) {
        // ── Atmospheric Hero + Overlapping Rounded Sheet (natural flow, zero overlaps) ───
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Crossfade(
                        targetState = heroBackdropRes,
                        animationSpec = tween(durationMillis = 500),
                        label = "hero_time_backdrop",
                        modifier = Modifier.matchParentSize()
                    ) { drawableRes ->
                        val context = LocalContext.current
                        val heroRequest = remember(drawableRes) {
                            ImageRequest.Builder(context)
                                .data(drawableRes)
                                .size(720, 720)
                                .precision(Precision.INEXACT)
                                .crossfade(false)
                                .build()
                        }
                        val previewPainter = if (LocalInspectionMode.current) {
                            painterResource(drawableRes)
                        } else null
                        AsyncImage(
                            model = heroRequest,
                            contentDescription = heroPeriod.contentDescription,
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to HeroTopScrim.copy(alpha = 0.65f),
                                    0.32f to Color(0x30091521),
                                    0.60f to Color(0x260B1C24),
                                    1f to HeroBottomScrim
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                    ) {
                        // Top Bar: Single-line greeting + date (left) beside BLE & profile buttons (right)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 20.dp, end = 20.dp, top = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp)
                            ) {
                                Text(
                                    text = heroGreeting,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontSize = if (heroGreeting.length > 20) 19.sp else 22.sp,
                                        lineHeight = 26.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.3).sp
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("hero_greeting_text")
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = homeState.today.format(dateFmt),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = Color.White.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("hero_date_text")
                                )
                            }

                            Surface(
                                color = HeroGlassPill,
                                shape = CircleShape,
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.72f)),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .testTag("hero_profile_avatar")
                                    .clickable {
                                        haptics.tick()
                                        onEditProfile()
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = initial,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Generous open sky breathing space showing the hero image cleanly
                        Spacer(modifier = Modifier.height(128.dp))

                        // Middle Hero Row: Connection Status Pill (left) beside Step Goal Ring (right)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isConnected) {
                                Surface(
                                    color = HeroGlassPill,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, HeroGlassBorder),
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .padding(end = 14.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .testTag("hero_status_pill")
                                        .clickable {
                                            haptics.tick()
                                            onNavigate(AppTab.DEVICES)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(statusDotColor)
                                        )
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                            color = Color.White,
                                            maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.9f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            SegmentedSpectrumRing(
                                progress = stepsProgress,
                                centerValue = stepGoalCenterText,
                                centerUnit = null,
                                caption = "Step goal",
                                size = 120.dp,
                                strokeWidth = 6.dp,
                                onHeroDark = true
                            )
                        }

                        // Clear gap separating the ring/status row from the 3 quick stat pills
                        Spacer(modifier = Modifier.height(22.dp))

                        // 3 Quick Stat Pills Row (strictly below the status pill & ring, never overlapping)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StaggeredMetricEntrance(index = 0, modifier = Modifier.weight(1f)) {
                                HeroQuickPill(
                                    value = Formatters.formatDurationMinutes(homeState.latestSleep?.totalMinutes),
                                    label = "Sleep",
                                    onClick = { onNavigate(AppTab.SLEEP) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("hero_pill_sleep")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DarkMode,
                                        contentDescription = null,
                                        tint = AccentSleep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            StaggeredMetricEntrance(index = 1, modifier = Modifier.weight(1f)) {
                                HeroQuickPill(
                                    value = homeState.latestRestingHr?.let { "${it.toInt()} bpm" } ?: Formatters.UNAVAILABLE,
                                    label = if (homeState.isRestingHrFromSleep) "Sleep HR" else "Resting HR",
                                    onClick = { onOpenVitalDetail(VitalDetailMetric.RESTING_HR) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("hero_pill_rest_hr")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.FavoriteBorder,
                                        contentDescription = null,
                                        tint = AccentEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            StaggeredMetricEntrance(index = 2, modifier = Modifier.weight(1f)) {
                                HeroQuickPill(
                                    value = Formatters.formatSteps(homeState.todayActivity.steps),
                                    label = "Steps",
                                    onClick = { onNavigate(AppTab.ACTIVITY) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("hero_pill_steps")
                                ) {
                                    OutlinedFootprintsIcon(
                                        tint = AccentSteps,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Rounded sheet top cap transitioning cleanly from hero photo to canvas
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    c.canvas,
                                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                                )
                                .padding(top = 10.dp, bottom = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(c.outline.copy(alpha = 0.8f))
                            )
                        }
                    }
                }

                // Main Dashboard Sheet Content floating over diffused arctic frost clouds
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.canvas)
                ) {
                    FrostedAmbientBackdrop(
                        height = 520.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Today's Vitals & Energy Frozen Glass Panel containing 2x2 frosted tiles
                        FrostedGlassSurface(
                            shape = RoundedCornerShape(28.dp),
                            borderWidth = 1.dp,
                            elevation = if (c.isDark) 12.dp else 8.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_vitals_energy_glass_panel")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Today's vitals & energy",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.ink,
                                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StaggeredMetricEntrance(index = 4, modifier = Modifier.weight(1f)) {
                                        MetricPillCard(
                                            icon = Icons.Rounded.GraphicEq,
                                            iconTint = AccentHrv,
                                            iconBg = c.hrvBg,
                                            value = Formatters.formatDecimal(homeState.latestHrv, 0, " ms"),
                                            label = "HRV",
                                            glowColor = AccentHrv,
                                            secondaryGlowColor = SpectrumCyan,
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = { onOpenVitalDetail(VitalDetailMetric.HRV_RMSSD) }
                                        )
                                    }
                                    StaggeredMetricEntrance(index = 5, modifier = Modifier.weight(1f)) {
                                        MetricPillCard(
                                            icon = Icons.Rounded.WaterDrop,
                                            iconTint = AccentSpO2,
                                            iconBg = c.spo2Bg,
                                            value = Formatters.formatDecimal(homeState.latestSpO2, 0, "%"),
                                            label = "SpO₂",
                                            glowColor = AccentSpO2,
                                            secondaryGlowColor = SpectrumEmerald,
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = { onOpenVitalDetail(VitalDetailMetric.SPO2) }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    StaggeredMetricEntrance(index = 6, modifier = Modifier.weight(1f)) {
                                        MetricPillCard(
                                            icon = Icons.Rounded.Thermostat,
                                            iconTint = AccentAmber,
                                            iconBg = c.amberBg,
                                            value = Formatters.formatTemperature(
                                                homeState.latestTempCelsius,
                                                unitSystem,
                                                homeState.latestTempIsDelta
                                            ),
                                            label = if (homeState.latestTempIsDelta) "Skin Δ" else "Body temp",
                                            glowColor = AccentAmber,
                                            secondaryGlowColor = AccentHeart,
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = { onOpenVitalDetail(VitalDetailMetric.TEMPERATURE) }
                                        )
                                    }
                                    StaggeredMetricEntrance(index = 7, modifier = Modifier.weight(1f)) {
                                        MetricPillCard(
                                            icon = Icons.Rounded.LocalFireDepartment,
                                            iconTint = AccentHeart,
                                            iconBg = c.heartBg,
                                            value = Formatters.formatInt(homeState.todayActivity.activeCaloriesKcal, " kcal"),
                                            label = "Active kcal",
                                            glowColor = AccentHeart,
                                            secondaryGlowColor = AccentAmber,
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = { onNavigate(AppTab.ACTIVITY) }
                                        )
                                    }
                                }
                            }
                        }

                        // Last 7 days steps chart
                        val shortDateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()) }
                        SpectrumBarChartCard(
                            title = "Last 7 days · Steps",
                            headlineValue = Formatters.formatSteps(homeState.todayActivity.steps),
                            points = homeState.weekStepsSeries,
                            valueFormatter = { v -> Formatters.formatSteps(v.toLong()) },
                            headlineFormatter = { v -> Formatters.formatSteps(v.toLong()) },
                            subtitleFormatter = { pt ->
                                val dayLabel = when (pt.date) {
                                    homeState.today -> "Today"
                                    homeState.today.minusDays(1) -> "Yesterday"
                                    null -> pt.subLabel
                                    else -> "${pt.subLabel}, ${pt.date.format(shortDateFmt)}"
                                }
                                "$dayLabel: ${Formatters.formatSteps(pt.value?.toLong())} steps"
                            },
                            emptyHint = "Sync Pebble Qore 2 via Health Connect to plot steps"
                        )

                        // Smoked-glass AI Coach bottom card with glowing orb, quick chips & live input
                        AiCoachBottomCard(
                            coachState = aiCoachState,
                            fallbackSummary = analysisSummary,
                            onRefreshCoach = onRefreshAiCoach,
                            onAskCoach = onAskAiCoach,
                            onClearReply = onClearAiCoachReply,
                            onExpandFullScreen = onExpandAiCoach
                        )
                    }
                }
            }
        }
    }
}

/**
 * Horizontal capsule stat pill matching the Sleep / Resting HR / Steps bar:
 * solid crisp surface, subtle shadow, outlined icon on the left, bold value above muted label.
 */
@Composable
private fun HeroQuickPill(
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        borderWidth = 1.dp,
        elevation = if (c.isDark) 10.dp else 7.dp,
        elevated = false,
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable {
                haptics.tick()
                onClick()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            icon()
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = c.ink,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        lineHeight = 13.sp,
                        letterSpacing = 0.sp
                    ),
                    color = c.inkMuted,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OutlinedFootprintsIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.45.dp.toPx()
        val stroke = Stroke(width = strokePx)
        val w = size.width
        val h = size.height

        // Left footprint (slightly higher)
        rotate(degrees = -7f, pivot = Offset(w * 0.28f, h * 0.44f)) {
            drawOval(
                color = tint,
                topLeft = Offset(w * 0.14f, h * 0.12f),
                size = androidx.compose.ui.geometry.Size(w * 0.27f, h * 0.36f),
                style = stroke
            )
            drawOval(
                color = tint,
                topLeft = Offset(w * 0.17f, h * 0.54f),
                size = androidx.compose.ui.geometry.Size(w * 0.21f, h * 0.20f),
                style = stroke
            )
        }

        // Right footprint (slightly lower)
        rotate(degrees = 7f, pivot = Offset(w * 0.72f, h * 0.56f)) {
            drawOval(
                color = tint,
                topLeft = Offset(w * 0.59f, h * 0.24f),
                size = androidx.compose.ui.geometry.Size(w * 0.27f, h * 0.36f),
                style = stroke
            )
            drawOval(
                color = tint,
                topLeft = Offset(w * 0.62f, h * 0.66f),
                size = androidx.compose.ui.geometry.Size(w * 0.21f, h * 0.20f),
                style = stroke
            )
        }
    }
}
