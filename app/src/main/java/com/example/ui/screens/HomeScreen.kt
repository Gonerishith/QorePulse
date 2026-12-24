package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
    totalPermCount: Int,
    stepGoal: Int,
    sleepGoalMinutes: Int,
    unitSystem: UnitSystem,
    selectedSource: String?,
    lastSyncMillis: Long?,
    isSyncing: Boolean,
    onSync: () -> Unit,
    onRequestPermissions: () -> Unit,
    onEditProfile: () -> Unit,
    onNavigate: (AppTab) -> Unit
) {
    val c = QoreTheme.colors
    val dateFmt = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())
    val baseGreeting = Formatters.greetingForHour(LocalTime.now().hour)
    val greeting = if (profile.name.isNotBlank()) "$baseGreeting,\n${profile.name}" else baseGreeting
    val initial = profile.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Q"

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
        grantedCount == 0 -> "Tap to sync band"
        homeState.availableMetricsCount > 0 -> "Synced · ${homeState.availableMetricsCount} metrics"
        else -> "Connected · Awaiting data"
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_backdrop)
    } else null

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
                    AsyncImage(
                        model = R.drawable.img_hero_backdrop,
                        contentDescription = "Morning runner atmosphere",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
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
                        // Top Bar: Pulse Wordmark + Sync + Profile Initial Avatar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val logoPreview = if (LocalInspectionMode.current) {
                                    painterResource(R.drawable.img_app_logo)
                                } else null
                                AsyncImage(
                                    model = R.drawable.img_app_logo,
                                    contentDescription = "QorePulse logo",
                                    placeholder = logoPreview,
                                    error = logoPreview,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "QorePulse",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.4).sp
                                    ),
                                    color = Color.White
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = HeroGlassPill,
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, HeroGlassBorder)
                                ) {
                                    IconButton(
                                        onClick = { if (isConnected) onSync() else onRequestPermissions() },
                                        modifier = Modifier.testTag("hero_sync_button")
                                    ) {
                                        if (isSyncing) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Sync,
                                                contentDescription = "Sync Health Connect",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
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
                        }

                        // Greeting + Segmented Spectrum Ring
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = homeState.today.format(dateFmt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = greeting,
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontSize = 28.sp,
                                        lineHeight = 32.sp
                                    ),
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    color = HeroGlassPill,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, HeroGlassBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .testTag("hero_status_pill")
                                        .clickable { if (isConnected) onSync() else onRequestPermissions() }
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
                        // Primary Companion Sync Action Card with subtle breathing glowing gradient
                        val syncTransition = rememberInfiniteTransition(label = "hc_sync_glow")
                        val glowPulse by syncTransition.animateFloat(
                            initialValue = 0.28f,
                            targetValue = 0.62f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(
                                    durationMillis = if (isSyncing) 900 else 2600,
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
                                                text = if (isConnected) "Pebble Qore 2 Sync" else "Connect Health Connect",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = c.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val syncSub = if (isConnected) {
                                                "${Formatters.formatSourceName(selectedSource)} · $grantedCount/$totalPermCount perms"
                                            } else {
                                                "Auto-sync steps, sleep, HR, HRV, SpO₂ & temp"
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
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(c.activePill)
                                                .testTag("home_primary_sync_btn")
                                                .clickable {
                                                    if (isConnected) onSync() else onRequestPermissions()
                                                }
                                        ) {
                                            if (isSyncing) {
                                                CircularProgressIndicator(
                                                    color = c.onActivePill,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.Sync,
                                                    contentDescription = if (isConnected) "Sync now" else "Connect",
                                                    tint = c.onActivePill,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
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
                        } else if (lastSyncMillis == null) {
                            AuroraActionBanner(
                                icon = Icons.Rounded.Sync,
                                message = "Pull the last 30 days into your private local archive.",
                                actionLabel = "Sync",
                                onAction = onSync,
                                actionTestTag = "home_banner_sync_btn"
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
                                "Sync now" to onSync,
                                "Edit profile" to onEditProfile,
                                "Devices" to { onNavigate(AppTab.DEVICES) }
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
