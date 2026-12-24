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
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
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
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSleep
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ProfileSetupScreen(
    initialProfile: UserProfile,
    initialUnitSystem: UnitSystem,
    isEditingExisting: Boolean,
    onSave: (UserProfile, UnitSystem, Int, Int) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val c = QoreTheme.colors

    var unitSystem by remember(initialUnitSystem) { mutableStateOf(initialUnitSystem) }
    var name by remember(initialProfile) { mutableStateOf(initialProfile.name) }
    var ageText by remember(initialProfile) {
        mutableStateOf(if (initialProfile.onboardingCompleted) initialProfile.age.toString() else "")
    }
    var sex by remember(initialProfile) { mutableStateOf(initialProfile.sex) }
    var focus by remember(initialProfile) { mutableStateOf(initialProfile.focus) }
    var heightText by remember(initialProfile, initialUnitSystem) {
        mutableStateOf(
            if (initialProfile.onboardingCompleted) {
                if (initialUnitSystem == UnitSystem.METRIC) {
                    initialProfile.heightCm.roundToInt().toString()
                } else {
                    String.format(Locale.getDefault(), "%.1f", initialProfile.heightCm / 2.54)
                }
            } else ""
        )
    }
    var weightText by remember(initialProfile, initialUnitSystem) {
        mutableStateOf(
            if (initialProfile.onboardingCompleted) {
                if (initialUnitSystem == UnitSystem.METRIC) {
                    String.format(Locale.getDefault(), "%.1f", initialProfile.weightKg).removeSuffix(".0")
                } else {
                    String.format(Locale.getDefault(), "%.1f", initialProfile.weightKg * 2.20462).removeSuffix(".0")
                }
            } else ""
        )
    }
    var nameError by remember { mutableStateOf(false) }
    var ageError by remember { mutableStateOf(false) }
    var bodyError by remember { mutableStateOf(false) }

    val parsedAge = ageText.trim().toIntOrNull()
    val parsedHeightCm = heightText.trim().toDoubleOrNull()?.let {
        if (unitSystem == UnitSystem.METRIC) it else it * 2.54
    }
    val parsedWeightKg = weightText.trim().toDoubleOrNull()?.let {
        if (unitSystem == UnitSystem.METRIC) it else it / 2.20462
    }

    val previewProfile = UserProfile(
        name = name.trim(),
        age = (parsedAge ?: 25).coerceIn(10, 110),
        sex = sex,
        heightCm = (parsedHeightCm ?: 170.0).coerceIn(80.0, 250.0),
        weightKg = (parsedWeightKg ?: 70.0).coerceIn(25.0, 300.0),
        focus = focus,
        onboardingCompleted = true
    )
    val previewMetrics = ProfileAnalyzer.calculate(previewProfile)
    val hasValidPreview = parsedAge in 10..110 &&
        (parsedHeightCm ?: 0.0) in 80.0..250.0 &&
        (parsedWeightKg ?: 0.0) in 25.0..300.0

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
                    Surface(
                        color = c.card,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, c.outline)
                    ) {
                        IconButton(
                            onClick = onCancel,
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
            Surface(
                color = c.card,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, c.outline.copy(alpha = 0.7f)),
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

                    OutlinedTextField(
                        value = ageText,
                        onValueChange = {
                            ageText = it.filter(Char::isDigit).take(3)
                            ageError = false
                        },
                        label = { Text("Age (years)") },
                        placeholder = { Text("e.g. 24") },
                        singleLine = true,
                        isError = ageError,
                        supportingText = if (ageError) ({ Text("Enter an age between 10 and 110") }) else null,
                        shape = RoundedCornerShape(16.dp),
                        colors = textFieldColors,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_age_input")
                    )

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
                                    .clickable { sex = option }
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
            Surface(
                color = c.card,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, c.outline.copy(alpha = 0.7f)),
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
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (active) c.activePill else Color.Transparent)
                                            .clickable {
                                                if (u != unitSystem) {
                                                    val curH = heightText.toDoubleOrNull()
                                                    val curW = weightText.toDoubleOrNull()
                                                    if (curH != null) {
                                                        heightText = if (u == UnitSystem.IMPERIAL) {
                                                            String.format(Locale.getDefault(), "%.1f", curH / 2.54)
                                                        } else {
                                                            (curH * 2.54).roundToInt().toString()
                                                        }
                                                    }
                                                    if (curW != null) {
                                                        weightText = if (u == UnitSystem.IMPERIAL) {
                                                            String.format(Locale.getDefault(), "%.1f", curW * 2.20462).removeSuffix(".0")
                                                        } else {
                                                            String.format(Locale.getDefault(), "%.1f", curW / 2.20462).removeSuffix(".0")
                                                        }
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = {
                                heightText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5)
                                bodyError = false
                            },
                            label = { Text(if (unitSystem == UnitSystem.METRIC) "Height (cm)" else "Height (in)") },
                            placeholder = { Text(if (unitSystem == UnitSystem.METRIC) "172" else "68") },
                            singleLine = true,
                            isError = bodyError,
                            shape = RoundedCornerShape(16.dp),
                            colors = textFieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_height_input")
                        )
                        OutlinedTextField(
                            value = weightText,
                            onValueChange = {
                                weightText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5)
                                bodyError = false
                            },
                            label = { Text(if (unitSystem == UnitSystem.METRIC) "Weight (kg)" else "Weight (lb)") },
                            placeholder = { Text(if (unitSystem == UnitSystem.METRIC) "68" else "150") },
                            singleLine = true,
                            isError = bodyError,
                            shape = RoundedCornerShape(16.dp),
                            colors = textFieldColors,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_weight_input")
                        )
                    }
                    if (bodyError) {
                        Text(
                            text = "Please enter realistic height and weight values.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentHeart
                        )
                    }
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
                                    .clickable { focus = option }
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
                val auroraBrush = Brush.horizontalGradient(
                    colors = if (c.isDark) listOf(Color(0xFF1F2233), Color(0xFF152936), Color(0xFF132F26))
                    else listOf(Color(0xFFFDEEF3), Color(0xFFE9F2FF), Color(0xFFE0F8EE))
                )
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(auroraBrush)
                            .padding(16.dp),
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
                    val ageValid = parsedAge != null && parsedAge in 10..110
                    val bodyValid = parsedHeightCm != null && parsedHeightCm in 80.0..250.0 &&
                        parsedWeightKg != null && parsedWeightKg in 25.0..300.0
                    nameError = cleanName.isBlank()
                    ageError = !ageValid
                    bodyError = !bodyValid

                    if (!nameError && !ageError && !bodyError) {
                        val saved = UserProfile(
                            name = cleanName,
                            age = parsedAge!!,
                            sex = sex,
                            heightCm = parsedHeightCm!!,
                            weightKg = parsedWeightKg!!,
                            focus = focus,
                            onboardingCompleted = true
                        )
                        val derived = ProfileAnalyzer.calculate(saved)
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
