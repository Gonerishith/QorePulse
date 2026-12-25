package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Formatters
import com.example.data.model.ProfileAnalyzer
import com.example.data.model.UnitSystem
import com.example.data.prefs.BiologicalSex
import com.example.data.prefs.FitnessFocus
import com.example.data.prefs.UserProfile
import com.example.ui.components.AuroraHeaderWash
import com.example.ui.components.BodyMetricWheelPicker
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.rememberQoreHaptics
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSleep
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSetupScreen(
    initialProfile: UserProfile,
    initialUnitSystem: UnitSystem,
    isEditingExisting: Boolean,
    onSave: (UserProfile, UnitSystem, Int, Int) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()

    val today = remember { LocalDate.now() }
    val minDob = remember(today) { today.minusYears(110) }
    val maxDob = remember(today) { today.minusYears(10) }
    val dobFormatter = remember { DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault()) }

    val heightMetricValues = remember { (100..230).toList() }
    val weightMetricValues = remember { (25..220).toList() }
    val heightImperialValues = remember { (39..90).toList() }
    val weightImperialValues = remember { (55..485).toList() }
    val plainIntFormatter = remember { { v: Int -> v.toString() } }

    var unitSystem by remember(initialUnitSystem) { mutableStateOf(initialUnitSystem) }
    var name by remember(initialProfile) { mutableStateOf(initialProfile.name) }
    var selectedDob by remember(initialProfile) {
        mutableStateOf(UserProfile.parseDateOfBirth(initialProfile.dateOfBirthIso))
    }
    var showDobDialog by remember { mutableStateOf(false) }
    var sex by remember(initialProfile) { mutableStateOf(initialProfile.sex) }
    var focus by remember(initialProfile) { mutableStateOf(initialProfile.focus) }

    val defaultHeightCm = remember(initialProfile) {
        if (initialProfile.onboardingCompleted) initialProfile.heightCm.roundToInt().coerceIn(100, 230) else 100
    }
    val defaultWeightKg = remember(initialProfile) {
        if (initialProfile.onboardingCompleted) initialProfile.weightKg.roundToInt().coerceIn(25, 220) else 50
    }

    // Separate metric/imperial state avoids rounding bounce when spinning the Imperial wheel
    var heightMetricCm by remember(initialProfile) { mutableIntStateOf(defaultHeightCm) }
    var weightMetricKg by remember(initialProfile) { mutableIntStateOf(defaultWeightKg) }
    var heightImperialIn by remember(initialProfile) {
        mutableIntStateOf((defaultHeightCm / 2.54).roundToInt().coerceIn(39, 90))
    }
    var weightImperialLb by remember(initialProfile) {
        mutableIntStateOf((defaultWeightKg * 2.20462).roundToInt().coerceIn(55, 485))
    }

    var nameError by remember { mutableStateOf(false) }
    var dobError by remember { mutableStateOf(false) }

    val computedAge: Int? = selectedDob?.let { UserProfile.calculateAgeYears(it, today) }
    val resolvedAge: Int? = when {
        selectedDob != null -> computedAge
        isEditingExisting -> initialProfile.age
        else -> null
    }
    val currentHeightCm: Double = if (unitSystem == UnitSystem.METRIC) {
        heightMetricCm.toDouble()
    } else {
        (heightImperialIn * 2.54).coerceIn(100.0, 230.0)
    }
    val currentWeightKg: Double = if (unitSystem == UnitSystem.METRIC) {
        weightMetricKg.toDouble()
    } else {
        (weightImperialLb / 2.20462).coerceIn(25.0, 220.0)
    }

    val previewProfile = UserProfile(
        name = name.trim(),
        age = (resolvedAge ?: 25).coerceIn(10, 110),
        dateOfBirthIso = selectedDob?.toString().orEmpty(),
        sex = sex,
        heightCm = currentHeightCm,
        weightKg = currentWeightKg,
        focus = focus,
        onboardingCompleted = true
    )
    val previewMetrics = ProfileAnalyzer.calculate(previewProfile)
    val hasValidPreview = resolvedAge != null && resolvedAge in 10..110

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = c.ink,
        unfocusedBorderColor = c.outline,
        focusedContainerColor = c.card,
        unfocusedContainerColor = c.card,
        focusedTextColor = c.ink,
        unfocusedTextColor = c.ink,
        focusedLabelColor = c.ink,
        unfocusedLabelColor = c.inkMuted,
        cursorColor = c.ink
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas),
        contentAlignment = Alignment.TopCenter
    ) {
        AuroraHeaderWash()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditingExisting && onCancel != null) {
                    FrostedGlassSurface(
                        shape = CircleShape,
                        borderWidth = 1.dp,
                        elevation = 5.dp
                    ) {
                        IconButton(
                            onClick = {
                                haptics.tick()
                                onCancel()
                            },
                            modifier = Modifier.testTag("profile_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.ink)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                } else {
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
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column {
                    Text(
                        text = if (isEditingExisting) "Edit your profile" else "Welcome to QorePulse",
                        style = MaterialTheme.typography.headlineMedium,
                        color = c.ink
                    )
                    Text(
                        text = if (isEditingExisting) {
                            "Update details to recalibrate targets & analysis"
                        } else {
                            "Enter your details once so we can personalize & auto-sync"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.inkMuted
                    )
                }
            }

            // Basic Details Card
            FrostedGlassSurface(
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.dp,
                elevation = 7.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "About you",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            nameError = false
                        },
                        label = { Text("Name or username") },
                        placeholder = { Text("e.g. Rishi") },
                        singleLine = true,
                        isError = nameError,
                        supportingText = if (nameError) ({ Text("Please enter your name") }) else null,
                        shape = RoundedCornerShape(16.dp),
                        colors = textFieldColors,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val dobLabel = selectedDob?.format(dobFormatter)
                        Surface(
                            color = c.card,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                width = if (dobError) 1.5.dp else 1.dp,
                                color = if (dobError) AccentHeart else c.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .testTag("profile_dob_input")
                                .semantics {
                                    role = Role.Button
                                    contentDescription = if (dobLabel != null) {
                                        "Date of birth, $dobLabel, age $computedAge years. Tap to change."
                                    } else {
                                        "Date of birth not set. Tap to select your date of birth."
                                    }
                                }
                                .clickable {
                                    haptics.tick()
                                    dobError = false
                                    showDobDialog = true
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(c.stepsBg)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarToday,
                                        contentDescription = null,
                                        tint = AccentSteps,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Date of birth",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (dobError) AccentHeart else c.inkMuted
                                    )
                                    Text(
                                        text = dobLabel ?: "Select your date of birth",
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = if (dobLabel != null) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (dobLabel != null) c.ink else c.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (computedAge != null) {
                                    Surface(
                                        color = c.emeraldBg,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "Age $computedAge",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = AccentEmerald,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        if (dobError) {
                            Text(
                                text = "Please select your date of birth (ages 10–110)",
                                style = MaterialTheme.typography.bodySmall,
                                color = AccentHeart,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        } else if (selectedDob == null && isEditingExisting) {
                            Text(
                                text = "Current age: ${initialProfile.age} · Tap above to add your date of birth",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.inkMuted,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }

                    Text(
                        text = "Biological sex (used for BMR estimate)",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.inkMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(BiologicalSex.MALE, BiologicalSex.FEMALE, BiologicalSex.OTHER).forEach { option ->
                            val selected = sex == option
                            Surface(
                                color = if (selected) c.activePill else c.ghostTrack,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .testTag("sex_${option.name.lowercase()}")
                                    .clickable {
                                        if (!selected) haptics.tick()
                                        sex = option
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                                        color = if (selected) c.onActivePill else c.ink,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Body Measurements Card
            FrostedGlassSurface(
                shape = RoundedCornerShape(26.dp),
                borderWidth = 1.dp,
                elevation = 7.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Body metrics",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.ink
                        )
                        // Metric / Imperial pill toggle
                        Surface(
                            color = c.ghostTrack,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                UnitSystem.entries.forEach { u ->
                                    val active = u == unitSystem
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (active) c.activePill else Color.Transparent)
                                            .clickable {
                                                if (u != unitSystem) {
                                                    haptics.tick()
                                                    if (u == UnitSystem.IMPERIAL) {
                                                        heightImperialIn = (heightMetricCm / 2.54).roundToInt().coerceIn(39, 90)
                                                        weightImperialLb = (weightMetricKg * 2.20462).roundToInt().coerceIn(55, 485)
                                                    } else {
                                                        heightMetricCm = (heightImperialIn * 2.54).roundToInt().coerceIn(100, 230)
                                                        weightMetricKg = (weightImperialLb / 2.20462).roundToInt().coerceIn(25, 220)
                                                    }
                                                    unitSystem = u
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (u == UnitSystem.METRIC) "cm / kg" else "in / lb",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) c.onActivePill else c.inkMuted
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val isMetric = unitSystem == UnitSystem.METRIC
                        BodyMetricWheelPicker(
                            title = "Height",
                            unitLabel = if (isMetric) "cm" else "in",
                            values = if (isMetric) heightMetricValues else heightImperialValues,
                            selectedValue = if (isMetric) heightMetricCm else heightImperialIn,
                            onValueChange = { value ->
                                if (isMetric) heightMetricCm = value else heightImperialIn = value
                            },
                            accentColor = AccentSteps,
                            valueFormatter = plainIntFormatter,
                            testTag = "profile_height_wheel",
                            modifier = Modifier.weight(1f)
                        )
                        BodyMetricWheelPicker(
                            title = "Weight",
                            unitLabel = if (isMetric) "kg" else "lb",
                            values = if (isMetric) weightMetricValues else weightImperialValues,
                            selectedValue = if (isMetric) weightMetricKg else weightImperialLb,
                            onValueChange = { value ->
                                if (isMetric) weightMetricKg = value else weightImperialLb = value
                            },
                            accentColor = AccentEmerald,
                            valueFormatter = plainIntFormatter,
                            testTag = "profile_weight_wheel",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "Scroll up or down to set your height & weight",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Primary Focus Selector (2x2 Grid)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Primary wellness focus",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink
                )
                val rows = FitnessFocus.entries.chunked(2)
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { option ->
                            val selected = focus == option
                            val icon = when (option) {
                                FitnessFocus.GENERAL -> Icons.Rounded.SelfImprovement
                                FitnessFocus.ACTIVITY -> Icons.Rounded.DirectionsRun
                                FitnessFocus.SLEEP -> Icons.Rounded.NightsStay
                                FitnessFocus.VITALS -> Icons.Rounded.Favorite
                            }
                            val tint = when (option) {
                                FitnessFocus.GENERAL -> AccentEmerald
                                FitnessFocus.ACTIVITY -> AccentSteps
                                FitnessFocus.SLEEP -> AccentSleep
                                FitnessFocus.VITALS -> AccentHeart
                            }
                            val bg = when (option) {
                                FitnessFocus.GENERAL -> c.emeraldBg
                                FitnessFocus.ACTIVITY -> c.stepsBg
                                FitnessFocus.SLEEP -> c.sleepBg
                                FitnessFocus.VITALS -> c.heartBg
                            }
                            Surface(
                                color = if (selected) c.activePill else c.card,
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, if (selected) c.activePill else c.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(22.dp))
                                    .testTag("focus_${option.name.lowercase()}")
                                    .clickable {
                                        if (!selected) haptics.tick()
                                        focus = option
                                    }
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) Color.White.copy(alpha = 0.16f) else bg)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (selected) c.onActivePill else tint,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) c.onActivePill else c.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) c.onActivePill.copy(alpha = 0.78f) else c.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live Calculated Personal Baselines Preview (Formula Estimates)
            if (hasValidPreview) {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    borderWidth = 1.dp,
                    elevation = 7.dp,
                    accentTint = AccentEmerald,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Personalized baseline estimates",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            BaselineStat("BMI", String.format(Locale.getDefault(), "%.1f", previewMetrics.bmi), previewMetrics.bmiCategory)
                            BaselineStat("Est. BMR", "${previewMetrics.estimatedBmrKcal}", "kcal / day")
                            BaselineStat("Est. Max HR", "${previewMetrics.estimatedMaxHrBpm}", "bpm")
                        }
                        Text(
                            text = "Auto targets: ${Formatters.formatSteps(previewMetrics.recommendedSteps.toLong())} steps/day · " +
                                "${Formatters.formatDurationMinutes(previewMetrics.recommendedSleepMinutes)} sleep/night (editable anytime).",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.inkMuted
                        )
                    }
                }
            }

            // Primary Submit Button
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val ageValid = resolvedAge != null && resolvedAge in 10..110
                    nameError = cleanName.isBlank()
                    dobError = !ageValid

                    if (!nameError && !dobError) {
                        val saved = UserProfile(
                            name = cleanName,
                            age = resolvedAge!!,
                            dateOfBirthIso = selectedDob?.toString().orEmpty(),
                            sex = sex,
                            heightCm = currentHeightCm,
                            weightKg = currentWeightKg,
                            focus = focus,
                            onboardingCompleted = true
                        )
                        val derived = ProfileAnalyzer.calculate(saved)
                        haptics.confirm()
                        onSave(saved, unitSystem, derived.recommendedSteps, derived.recommendedSleepMinutes)
                    }
                },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = c.activePill,
                    contentColor = c.onActivePill
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("profile_save_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isEditingExisting) "Save Profile & Re-analyze" else "Save & Auto-Sync Health Connect",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            Text(
                text = "Stored strictly on this device. QorePulse uses your details only to personalize targets, BMR, and heart-rate zones—never uploaded or shared.",
                style = MaterialTheme.typography.labelSmall,
                color = c.inkMuted,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }
    }

    if (showDobDialog) {
        val initialDobDate = selectedDob ?: if (isEditingExisting) {
            today.minusYears(initialProfile.age.toLong()).coerceIn(minDob, maxDob)
        } else {
            today.minusYears(20).coerceIn(minDob, maxDob)
        }
        val minMillis = remember(minDob) {
            minDob.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val maxMillis = remember(maxDob) {
            maxDob.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDobDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = minDob.year..maxDob.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis in minMillis..maxMillis

                override fun isSelectableYear(year: Int): Boolean =
                    year in minDob.year..maxDob.year
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDobDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            selectedDob = picked
                            dobError = false
                            haptics.tick()
                        }
                        showDobDialog = false
                    },
                    modifier = Modifier.testTag("dob_confirm_button")
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDobDialog = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = "Date of birth",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp)
                    )
                }
            )
        }
    }
}

@Composable
private fun BaselineStat(label: String, value: String, sub: String) {
    val c = QoreTheme.colors
    Column(horizontalAlignment = Alignment.Start) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = c.inkMuted)
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = c.ink)
        Text(text = sub, style = MaterialTheme.typography.labelSmall, color = AccentAmber)
    }
}
