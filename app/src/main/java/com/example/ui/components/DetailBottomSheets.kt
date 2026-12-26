package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.DailyActivityEntity
import com.example.data.model.Formatters
import com.example.data.model.SleepSummary
import com.example.data.model.UnitSystem
import com.example.data.repository.HealthRepository
import com.example.ui.WorkoutDetailState
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentHrv
import com.example.ui.theme.AccentSleep
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import com.example.ui.theme.SpectrumAmber
import com.example.ui.theme.StageAwake
import com.example.ui.theme.StageDeep
import com.example.ui.theme.StageLight
import com.example.ui.theme.StageRem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

fun workoutIconFor(label: String): ImageVector = when {
    label.contains("Run", ignoreCase = true) -> Icons.AutoMirrored.Rounded.DirectionsRun
    label.contains("Walk", ignoreCase = true) -> Icons.AutoMirrored.Rounded.DirectionsWalk
    label.contains("Cycl", ignoreCase = true) || label.contains("Bike", ignoreCase = true) ->
        Icons.AutoMirrored.Rounded.DirectionsBike
    label.contains("Swim", ignoreCase = true) -> Icons.Rounded.Pool
    label.contains("Hike", ignoreCase = true) || label.contains("Hik", ignoreCase = true) ->
        Icons.Rounded.Terrain
    label.contains("Yoga", ignoreCase = true) || label.contains("Pilates", ignoreCase = true) ||
        label.contains("Breath", ignoreCase = true) -> Icons.Rounded.SelfImprovement
    else -> Icons.Rounded.FitnessCenter
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutDetailSheet(
    detail: WorkoutDetailState,
    unitSystem: UnitSystem,
    onDismiss: () -> Unit
) {
    val c = QoreTheme.colors
    val w = detail.workout
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val zone = remember { ZoneId.systemDefault() }
    val startStr = remember(w.startEpochMillis) {
        Instant.ofEpochMilli(w.startEpochMillis).atZone(zone).format(timeFmt)
    }
    val endStr = remember(w.endEpochMillis) {
        Instant.ofEpochMilli(w.endEpochMillis).atZone(zone).format(timeFmt)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
                .testTag("workout_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(c.emeraldBg, AccentEmerald.copy(alpha = 0.25f)))
                        )
                ) {
                    Icon(
                        imageVector = workoutIconFor(w.exerciseLabel),
                        contentDescription = w.exerciseLabel,
                        tint = AccentEmerald,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = w.title ?: w.exerciseLabel,
                        style = MaterialTheme.typography.headlineSmall,
                        color = c.ink
                    )
                    Text(
                        text = "${w.dateIso} · $startStr – $endStr · ${Formatters.formatSourceName(w.sourcePackage)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkMuted
                    )
                }
            }

            // 2x2 Key Metrics
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SheetMetricBox(
                    icon = Icons.Rounded.Timer,
                    accent = AccentSteps,
                    bg = c.stepsBg,
                    label = "Duration",
                    value = Formatters.formatDurationMinutes(w.durationMinutes),
                    modifier = Modifier.weight(1f)
                )
                SheetMetricBox(
                    icon = Icons.Rounded.LocalFireDepartment,
                    accent = AccentAmber,
                    bg = c.amberBg,
                    label = "Active Burn",
                    value = Formatters.formatInt(w.activeCaloriesKcal, " kcal"),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SheetMetricBox(
                    icon = Icons.Rounded.Route,
                    accent = AccentEmerald,
                    bg = c.emeraldBg,
                    label = "Distance",
                    value = Formatters.formatDistance(w.distanceMeters, unitSystem),
                    modifier = Modifier.weight(1f)
                )
                val hrText = when {
                    w.avgHeartRateBpm != null && w.maxHeartRateBpm != null ->
                        "${w.avgHeartRateBpm.roundToInt()} / ${w.maxHeartRateBpm.roundToInt()}"
                    w.avgHeartRateBpm != null -> "${w.avgHeartRateBpm.roundToInt()} bpm"
                    else -> Formatters.UNAVAILABLE
                }
                SheetMetricBox(
                    icon = Icons.Rounded.Favorite,
                    accent = AccentHeart,
                    bg = c.heartBg,
                    label = if (w.maxHeartRateBpm != null) "Avg / Max HR" else "Avg HR",
                    value = hrText,
                    modifier = Modifier.weight(1f)
                )
            }

            // Optional Pace / Speed pill
            detail.paceOrSpeed?.let { (label, formatted) ->
                Surface(
                    color = c.cardSubtle,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = AccentSteps, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = c.inkMuted)
                        }
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = c.ink
                        )
                    }
                }
            }

            // In-workout HR Curve
            Surface(
                color = c.cardSubtle.copy(alpha = 0.65f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, c.outline.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Heart Rate Curve", style = MaterialTheme.typography.titleSmall, color = c.ink)
                    Spacer(modifier = Modifier.height(10.dp))
                    when {
                        detail.isLoading -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = AccentHeart, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        }
                        detail.hrBpmValues.size < 2 -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(86.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.ghostTrack.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (detail.hrBpmValues.isEmpty()) {
                                    "No overlapping heart rate samples recorded"
                                } else {
                                    "Single reading: ${detail.hrBpmValues.first().roundToInt()} bpm"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted
                            )
                        }
                        else -> {
                            val values = detail.hrBpmValues
                            val minV = values.minOrNull() ?: 50.0
                            val maxV = values.maxOrNull() ?: 160.0
                            val span = (maxV - minV).coerceAtLeast(10.0)
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(116.dp)
                            ) {
                                val pad = 8.dp.toPx()
                                val usableW = size.width - pad * 2
                                val usableH = size.height - pad * 2
                                val linePath = Path()
                                val fillPath = Path()
                                val coords = values.mapIndexed { i, v ->
                                    val x = pad + (i.toFloat() / (values.size - 1)) * usableW
                                    val y = pad + (1f - ((v - minV) / span).toFloat()) * usableH
                                    Offset(x, y)
                                }
                                linePath.moveTo(coords.first().x, coords.first().y)
                                fillPath.moveTo(coords.first().x, size.height)
                                fillPath.lineTo(coords.first().x, coords.first().y)
                                for (i in 0 until coords.lastIndex) {
                                    val midX = (coords[i].x + coords[i + 1].x) / 2f
                                    linePath.cubicTo(midX, coords[i].y, midX, coords[i + 1].y, coords[i + 1].x, coords[i + 1].y)
                                    fillPath.cubicTo(midX, coords[i].y, midX, coords[i + 1].y, coords[i + 1].x, coords[i + 1].y)
                                }
                                fillPath.lineTo(coords.last().x, size.height)
                                fillPath.close()

                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        listOf(AccentHeart.copy(alpha = 0.28f), AccentHeart.copy(alpha = 0.08f), Color.Transparent)
                                    )
                                )
                                drawPath(
                                    path = linePath,
                                    brush = Brush.verticalGradient(
                                        listOf(SpectrumAmber, AccentHeart, AccentSteps)
                                    ),
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Min ${minV.roundToInt()} bpm", style = MaterialTheme.typography.labelSmall, color = c.inkMuted)
                                Text("${values.size} samples", style = MaterialTheme.typography.labelSmall, color = c.inkMuted)
                                Text("Max ${maxV.roundToInt()} bpm", style = MaterialTheme.typography.labelSmall, color = c.inkMuted)
                            }
                        }
                    }
                }
            }

            // HR Zone Distribution Bars (strictly from real overlapping HR samples)
            if (detail.zoneShares.isNotEmpty()) {
                val zoneColors = listOf(AccentSteps, AccentEmerald, AccentAmber, AccentHeart, AccentHrv)
                Surface(
                    color = c.cardSubtle.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Heart Rate Zone Distribution", style = MaterialTheme.typography.titleSmall, color = c.ink)
                        detail.zoneShares.forEachIndexed { idx, (zoneItem, share) ->
                            val zColor = zoneColors.getOrElse(idx) { AccentHrv }
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Z${zoneItem.zone} · ${zoneItem.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.ink
                                    )
                                    Text(
                                        text = "${(share * 100f).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = zColor
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(c.ghostTrack)
                                ) {
                                    if (share > 0.01f) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(share.coerceIn(0f, 1f))
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(zColor)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyActivityDetailSheet(
    row: DailyActivityEntity,
    stepGoal: Int,
    unitSystem: UnitSystem,
    onDismiss: () -> Unit
) {
    val c = QoreTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val goalPct = row.steps?.let { ((it.toFloat() / stepGoal.coerceAtLeast(1)) * 100f).roundToInt() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
                .testTag("daily_activity_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(row.dateIso, style = MaterialTheme.typography.headlineSmall, color = c.ink)
                    Text(Formatters.formatSourceName(row.sourcePackage), style = MaterialTheme.typography.labelMedium, color = c.inkMuted)
                }
                if (goalPct != null) {
                    Surface(
                        color = if (goalPct >= 100) c.emeraldBg else c.stepsBg,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "$goalPct% of goal",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                            color = if (goalPct >= 100) AccentEmerald else AccentSteps,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = c.outline.copy(alpha = 0.55f))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SheetMetricBox(
                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    accent = AccentSteps,
                    bg = c.stepsBg,
                    label = "Steps",
                    value = Formatters.formatSteps(row.steps),
                    modifier = Modifier.weight(1f)
                )
                SheetMetricBox(
                    icon = Icons.Rounded.Route,
                    accent = AccentEmerald,
                    bg = c.emeraldBg,
                    label = "Distance",
                    value = Formatters.formatDistance(row.distanceMeters, unitSystem),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SheetMetricBox(
                    icon = Icons.Rounded.LocalFireDepartment,
                    accent = AccentAmber,
                    bg = c.amberBg,
                    label = "Active kcal",
                    value = Formatters.formatInt(row.activeCaloriesKcal, " kcal"),
                    modifier = Modifier.weight(1f)
                )
                SheetMetricBox(
                    icon = Icons.Rounded.Whatshot,
                    accent = AccentHeart,
                    bg = c.heartBg,
                    label = "Total kcal",
                    value = Formatters.formatInt(row.totalCaloriesKcal, " kcal"),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepSessionDetailSheet(
    session: SleepSummary,
    unitSystem: UnitSystem = UnitSystem.METRIC,
    onDismiss: () -> Unit
) {
    val c = QoreTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val timeFmt = remember { DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()) }
    val zone = remember { ZoneId.systemDefault() }
    val bedStr = remember(session.startEpochMillis) {
        Instant.ofEpochMilli(session.startEpochMillis).atZone(zone).format(timeFmt)
    }
    val wakeStr = remember(session.endEpochMillis) {
        Instant.ofEpochMilli(session.endEpochMillis).atZone(zone).format(timeFmt)
    }
    val breakdown = remember(session) { HealthRepository.computeSleepBreakdown(listOf(session)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .navigationBarsPadding()
                .testTag("sleep_session_detail_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(session.dateIso, style = MaterialTheme.typography.headlineSmall, color = c.ink)
                    Text(
                        text = "$bedStr – $wakeStr · ${Formatters.formatSourceName(session.sourcePackage)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkMuted
                    )
                }
                Text(
                    text = Formatters.formatDurationMinutes(session.totalMinutes),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    color = AccentSleep
                )
            }

            if (breakdown.efficiencyPercent != null) {
                Surface(color = c.emeraldBg, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        text = "Sleep efficiency: ${breakdown.efficiencyPercent}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                        color = AccentEmerald,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            SleepHypnogramCard(
                stages = session.stages,
                startMillis = session.startEpochMillis,
                endMillis = session.endEpochMillis
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SheetMetricBox(
                    icon = Icons.Rounded.NightsStay,
                    accent = StageDeep,
                    bg = c.hrvBg,
                    label = "Deep",
                    value = Formatters.formatDurationMinutes(session.deepMinutes),
                    modifier = Modifier.weight(1f)
                )
                SheetMetricBox(
                    icon = Icons.Rounded.Bedtime,
                    accent = StageLight,
                    bg = c.sleepBg,
                    label = "Light",
                    value = Formatters.formatDurationMinutes(session.lightMinutes),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                SheetMetricBox(
                    icon = Icons.Rounded.Waves,
                    accent = StageRem,
                    bg = c.spo2Bg,
                    label = "REM",
                    value = Formatters.formatDurationMinutes(session.remMinutes),
                    modifier = Modifier.weight(1f)
                )
                SheetMetricBox(
                    icon = Icons.Rounded.WbTwilight,
                    accent = StageAwake,
                    bg = c.heartBg,
                    label = "Awake",
                    value = Formatters.formatDurationMinutes(session.awakeMinutes),
                    modifier = Modifier.weight(1f)
                )
            }

            SleepSheetOvernightVitalsSection(
                session = session,
                unitSystem = unitSystem
            )
        }
    }
}

@Composable
private fun SheetMetricBox(
    icon: ImageVector,
    accent: Color,
    bg: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    Surface(
        color = c.cardSubtle.copy(alpha = if (c.isDark) 0.72f else 0.85f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, c.outline.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(bg)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (value == Formatters.UNAVAILABLE) c.inkMuted else c.ink,
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkMuted,
                    maxLines = 1
                )
            }
        }
    }
}
