package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppTab
import com.example.data.model.Formatters
import com.example.data.model.HealthConnectAvailability
import com.example.data.model.HeroTimePeriod
import com.example.data.model.ProfileAnalyzer
import com.example.data.model.ProfileMetrics
import com.example.data.model.UnitSystem
import com.example.data.prefs.UserProfile
import com.example.data.repository.ArchiveStats
import com.example.ui.HomeUiState
import com.example.ui.components.AuroraActionBanner
import com.example.ui.components.MetricPillCard
import com.example.ui.components.SegmentedSpectrumRing
import com.example.ui.components.SpectrumBarChartCard
import com.example.ui.components.SpotlightArchiveCard
import com.example.ui.components.StaggeredMetricEntrance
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
    onRequestPermissions: () -> Unit,
    onEditProfile: () -> Unit,
    onNavigate: (AppTab) -> Unit
) {
    val c = QoreTheme.colors
    val dateFmt = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
    val currentHour = LocalTime.now().hour
    val heroPeriod = Formatters.heroPeriodForHour(currentHour)
    val baseGreeting = Formatters.greetingForHour(currentHour)
    val topGreeting = if (profile.name.isNotBlank()) "$baseGreeting, ${profile.name}" else baseGreeting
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
    val stepPctText = stepsProgress?.let { "${(it * 100).toInt()}" } ?: Formatters.UNAVAILABLE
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
        // ── Atmospheric Hero + Overlapping Rounded Sheet (Zero dead space!) ───
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                // Hero backdrop extends smoothly behind the rounded sheet edge
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(374.dp)
                ) {
                    Crossfade(
                        targetState = heroBackdropRes,
                        animationSpec = tween(durationMillis = 500),
                        label = "hero_time_backdrop",
                        modifier = Modifier.fillMaxSize()
                    ) { drawableRes ->
                        val previewPainter = if (LocalInspectionMode.current) {
                            painterResource(drawableRes)
                        } else null
                        AsyncImage(
                            model = drawableRes,
                            contentDescription = heroPeriod.contentDescription,
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to HeroTopScrim,
                                    0.52f to Color(0x2A0B1C24),
                                    1f to HeroBottomScrim
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Top Bar: Compact Greeting + Date + Profile Initial Avatar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = topGreeting,
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 19.sp,
                                        lineHeight = 23.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.3).sp
                                    ),
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("hero_greeting_text")
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${homeState.today.format(dateFmt)} · ${heroPeriod.label}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp
                                    ),
                                    color = Color.White.copy(alpha = 0.84f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                                    .clickable(onClick = onEditProfile)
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

                        // Status Pill + Segmented Spectrum Ring
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = HeroGlassPill,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, HeroGlassBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .testTag("hero_status_pill")
                                        .clickable {
                                            if (isConnected) onNavigate(AppTab.DEVICES) else onRequestPermissions()
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(statusDotColor)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = statusText,
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.9f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            SegmentedSpectrumRing(
                                progress = stepsProgress,
                                centerValue = stepPctText,
                                centerUnit = if (stepsProgress != null) "%" else null,
                                caption = "Step goal",
                                size = 112.dp,
                                strokeWidth = 5.5.dp,
                                onHeroDark = true
                            )
                        }
                    }
                }

                // Rounded sheet surface overlapping bottom edge of hero cleanly
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 334.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                c.canvas,
                                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                            )
                            .padding(start = 16.dp, end = 16.dp, top = 66.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Companion Connection Card with subtle breathing glowing gradient (No manual Sync button)
                        val syncTransition = rememberInfiniteTransition(label = "hc_sync_glow")
                        val glowPulse by syncTransition.animateFloat(
                            initialValue = 0.28f,
                            targetValue = 0.62f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(
                                    durationMillis = 2600,
                                    easing = LinearEasing
                                ),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "hc_glow_alpha"
                        )
                        StaggeredMetricEntrance(index = 3) {
                            Surface(
                                color = c.card,
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(
                                    width = 1.4.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            AccentSteps.copy(alpha = glowPulse),
                                            SpectrumEmerald.copy(alpha = glowPulse * 0.9f),
                                            SpectrumCyan.copy(alpha = glowPulse * 0.7f)
                                        )
                                    )
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .shadow(
                                        elevation = if (c.isDark) 14.dp else 10.dp,
                                        shape = RoundedCornerShape(24.dp),
                                        ambientColor = SpectrumEmerald.copy(alpha = glowPulse * 0.45f),
                                        spotColor = AccentSteps.copy(alpha = glowPulse * 0.5f)
                                    )
                                    .clip(RoundedCornerShape(24.dp))
                                    .testTag("home_companion_card")
                                    .clickable {
                                        if (isConnected) onNavigate(AppTab.DEVICES) else onRequestPermissions()
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    AccentSteps.copy(alpha = if (c.isDark) 0.16f else 0.08f),
                                                    SpectrumEmerald.copy(alpha = if (c.isDark) 0.12f else 0.06f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .shadow(
                                                    elevation = 8.dp,
                                                    shape = CircleShape,
                                                    ambientColor = AccentSteps.copy(alpha = 0.4f),
                                                    spotColor = SpectrumEmerald.copy(alpha = 0.45f)
                                                )
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(
                                                            AccentSteps.copy(alpha = if (c.isDark) 0.35f else 0.22f),
                                                            SpectrumEmerald.copy(alpha = if (c.isDark) 0.30f else 0.18f)
                                                        )
                                                    )
                                                )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.HealthAndSafety,
                                                contentDescription = null,
                                                tint = if (c.isDark) Color(0xFF67E8F9) else AccentSteps,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isConnected) "Pebble Qore 2 Connected" else "Connect Health Connect",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = c.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val syncSub = if (isConnected) {
                                                "${Formatters.formatSourceName(selectedSource)} · Drag down from top to sync"
                                            } else {
                                                "Tap to authorize steps, sleep, HR, HRV, SpO₂ & temp"
                                            }
                                            Text(
                                                text = syncSub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.inkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = if (isConnected) "Open Devices & Settings" else "Connect Health Connect",
                                            tint = c.inkMuted,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (!isConnected) {
                            AuroraActionBanner(
                                icon = Icons.Rounded.HealthAndSafety,
                                message = "Grant read access to analyze your real Pebble Qore 2 data.",
                                actionLabel = "Connect",
                                onAction = onRequestPermissions,
                                actionTestTag = "home_banner_connect_btn"
                            )
                        }

                        // Today's Vitals & Energy 2x2 Grid
                        Text(
                            text = "Today's vitals & energy",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink,
                            modifier = Modifier.padding(top = 4.dp, start = 2.dp)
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
                                    onClick = { onNavigate(AppTab.VITALS) }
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
                                    onClick = { onNavigate(AppTab.VITALS) }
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
                                    onClick = { onNavigate(AppTab.VITALS) }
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

                        // Last 7 days steps chart
                        SpectrumBarChartCard(
                            title = "Last 7 days · Steps",
                            headlineValue = Formatters.formatSteps(homeState.todayActivity.steps),
                            points = homeState.weekStepsSeries,
                            valueFormatter = { v -> if (v >= 1000) String.format(Locale.getDefault(), "%.1fk", v / 1000) else "${v.toInt()}" },
                            emptyHint = "Sync Pebble Qore 2 via Health Connect to plot steps"
                        )

                        // High-contrast dark card showing REAL personalized analysis vs user profile + archive count
                        val totalArchived = archiveStats.activityDaysCount +
                            archiveStats.sleepSessionsCount + archiveStats.vitalSamplesCount
                        SpotlightArchiveCard(
                            title = "Personal Analysis",
                            subtitle = "Age ${profile.age} · BMI ${String.format(Locale.getDefault(), "%.1f", profileMetrics.bmi)} · $totalArchived archived",
                            bodyText = analysisSummary,
                            chips = listOf(
                                "Edit profile" to onEditProfile,
                                "Settings" to { onNavigate(AppTab.DEVICES) }
                            )
                        )
                    }
                }

                // 3 Floating Stat Pills straddling the hero/sheet curve seamlessly
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 290.dp, start = 16.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StaggeredMetricEntrance(index = 0, modifier = Modifier.weight(1f)) {
                        HeroQuickPill(
                            icon = Icons.Rounded.Bedtime,
                            tint = AccentSleep,
                            bg = c.sleepBg,
                            value = Formatters.formatDurationMinutes(homeState.latestSleep?.totalMinutes),
                            label = "Sleep",
                            onClick = { onNavigate(AppTab.SLEEP) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    StaggeredMetricEntrance(index = 1, modifier = Modifier.weight(1f)) {
                        HeroQuickPill(
                            icon = Icons.Rounded.Favorite,
                            tint = AccentEmerald,
                            bg = c.emeraldBg,
                            value = homeState.latestRestingHr?.let { "${it.toInt()} bpm" } ?: Formatters.UNAVAILABLE,
                            label = "Rest HR",
                            onClick = { onNavigate(AppTab.VITALS) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    StaggeredMetricEntrance(index = 2, modifier = Modifier.weight(1f)) {
                        HeroQuickPill(
                            icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                            tint = AccentSteps,
                            bg = c.stepsBg,
                            value = Formatters.formatSteps(homeState.todayActivity.steps),
                            label = "Steps",
                            onClick = { onNavigate(AppTab.ACTIVITY) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean, truncation-proof floating pill card overlapping the bottom edge of the hero
 * with soft radial top glow and luminous gradient hairline border.
 */
@Composable
private fun HeroQuickPill(
    icon: ImageVector,
    tint: Color,
    bg: Color,
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    Surface(
        color = c.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.2.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    tint.copy(alpha = if (c.isDark) 0.58f else 0.40f),
                    c.outline.copy(alpha = if (c.isDark) 0.35f else 0.32f)
                )
            )
        ),
        modifier = modifier
            .shadow(
                elevation = if (c.isDark) 12.dp else 10.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = tint.copy(alpha = if (c.isDark) 0.38f else 0.22f),
                spotColor = tint.copy(alpha = if (c.isDark) 0.42f else 0.26f)
            )
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.background(
                Brush.radialGradient(
                    colors = listOf(
                        tint.copy(alpha = if (c.isDark) 0.24f else 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(120f, 16f),
                    radius = 180f
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    bg,
                                    tint.copy(alpha = if (c.isDark) 0.35f else 0.22f)
                                )
                            )
                        )
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = c.ink,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        letterSpacing = 0.1.sp
                    ),
                    color = c.inkMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
