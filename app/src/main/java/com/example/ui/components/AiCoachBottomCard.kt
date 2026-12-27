package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.AiCoachQuickPrompts
import com.example.data.ai.AiCoachStatus
import com.example.data.ai.AiCoachUiState
import com.example.ui.theme.SpectrumCyan
import kotlin.math.cos
import kotlin.math.sin

private val CoachSurfaceTop = Color(0xFF14161B)
private val CoachSurfaceBottom = Color(0xFF060709)
private val CoachChipFill = Color(0xFF1A1D24)
private val CoachChipActiveFill = Color(0xFF282D38)
private val CoachPrimaryText = Color(0xFFF4F6FA)
private val CoachMutedText = Color(0xFF9EA5B2)
private val CoachInputBg = Color(0xFFFFFFFF)
private val CoachInputText = Color(0xFF111827)
private val CoachInputHint = Color(0xFF7B828E)
private val CoachSendButtonBg = Color(0xFF16181D)
private val CoachErrorTint = Color(0xFFFCA5A5)

/**
 * Smoked-glass bottom AI Coach card tailored for the Home screen.
 * Displays the iridescent coach orb, personalized daily insight (with expandable food picks),
 * interactive quick-prompt pills, and a live "Ask your coach anything..." OpenRouter input bar.
 */
@Composable
fun AiCoachBottomCard(
    coachState: AiCoachUiState,
    fallbackSummary: String,
    onRefreshCoach: () -> Unit,
    onAskCoach: (question: String, promptLabel: String?) -> Unit,
    onClearReply: () -> Unit,
    onExpandFullScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = rememberQoreHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    var inputText by rememberSaveable { mutableStateOf("") }
    var showFullDetails by rememberSaveable { mutableStateOf(false) }
    var dragOffsetPx by remember { mutableStateOf(0f) }

    val activeReply = coachState.activeReply
    val briefing = coachState.briefing
    val isBusy = coachState.isAsking || (coachState.isRefreshing && briefing == null)

    val cardRim = remember {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.08f),
                SpectrumCyan.copy(alpha = 0.22f)
            )
        )
    }
    val cardFill = remember {
        Brush.verticalGradient(
            colors = listOf(CoachSurfaceTop, CoachSurfaceBottom)
        )
    }
    val cardSheen = remember {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.09f),
                Color.Transparent,
                Color(0xFFC4B5FD).copy(alpha = 0.04f)
            ),
            start = Offset(0f, 0f),
            end = Offset(640f, 440f)
        )
    }

    fun submitQuestion() {
        val trimmed = inputText.trim()
        if (trimmed.isEmpty() || coachState.isAsking) return
        haptics.confirm()
        keyboard?.hide()
        onAskCoach(trimmed, null)
        inputText = ""
        onExpandFullScreen()
    }

    val subtitleText = when {
        coachState.isAsking -> "Thinking…"
        activeReply != null -> activeReply.promptLabel
        coachState.isRefreshing -> "Updating insight…"
        briefing != null -> "Daily insight"
        coachState.status == AiCoachStatus.MISSING_API_KEY -> "Daily insight · Setup needed"
        else -> "Daily insight"
    }

    val bodyText = when {
        activeReply != null -> activeReply.answer
        briefing != null -> {
            val lead = briefing.greeting.trim()
            val punch = briefing.headline.trim().ifBlank { briefing.notificationMessage.trim() }
            when {
                lead.isNotEmpty() && punch.isNotEmpty() && !punch.startsWith(lead, ignoreCase = true) ->
                    "$lead! $punch"
                punch.isNotEmpty() -> punch
                briefing.healthInsight.isNotBlank() -> briefing.healthInsight
                else -> fallbackSummary
            }
        }
        coachState.status == AiCoachStatus.LOADING ->
            "Analyzing your steps, sleep, heart rate, HRV & SpO₂ to build today's plan…"
        else -> fallbackSummary
    }

    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(30.dp),
        border = BorderStroke(1.dp, cardRim),
        shadowElevation = 14.dp,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = dragOffsetPx.coerceIn(-48f, 0f)
            }
            .testTag("home_ai_coach_card")
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(30.dp))
                .background(cardFill)
                .background(cardSheen)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Draggable top grab handle + header to hold & drag up into full-screen AI Coach
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var totalDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                totalDrag += dragAmount
                                if (totalDrag < 0f) {
                                    dragOffsetPx = (totalDrag * 0.45f).coerceAtLeast(-48f)
                                }
                            },
                            onDragEnd = {
                                if (totalDrag <= -52f) {
                                    haptics.confirm()
                                    onExpandFullScreen()
                                }
                                dragOffsetPx = 0f
                            },
                            onDragCancel = {
                                dragOffsetPx = 0f
                            }
                        )
                    }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable {
                            haptics.tick()
                            onExpandFullScreen()
                        }
                        .testTag("ai_coach_drag_handle")
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.34f))
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Header: Iridescent Orb + AI Coach title/subtitle + Refresh or Close reply button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptics.tick()
                            onExpandFullScreen()
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AiCoachGlowOrb(
                        isActive = isBusy,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Coach",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = CoachPrimaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            color = CoachMutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                if (activeReply != null) {
                    IconButton(
                        onClick = {
                            haptics.tick()
                            onClearReply()
                        },
                        modifier = Modifier.testTag("ai_coach_clear_reply_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Back to daily insight",
                            tint = CoachMutedText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            haptics.tick()
                            onRefreshCoach()
                        },
                        enabled = !coachState.isRefreshing && !coachState.isAsking,
                        modifier = Modifier.testTag("ai_coach_refresh_btn")
                    ) {
                        if (coachState.isRefreshing) {
                            CircularProgressIndicator(
                                color = CoachPrimaryText,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh daily insight",
                                tint = CoachMutedText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Main concise coaching message
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = CoachPrimaryText.copy(alpha = 0.94f),
                modifier = Modifier.testTag("ai_coach_body_text")
            )

            // Expandable detail toggle when a full daily briefing (with food picks) is available
            if (activeReply == null && briefing != null &&
                (briefing.suggestedFoods.isNotEmpty() || briefing.healthInsight.isNotBlank())
            ) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            haptics.tick()
                            showFullDetails = !showFullDetails
                        }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                        .testTag("ai_coach_details_toggle")
                ) {
                    Text(
                        text = if (showFullDetails) "Hide foods & details" else "View foods & details",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = SpectrumCyan.copy(alpha = 0.9f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showFullDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = SpectrumCyan.copy(alpha = 0.9f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                AnimatedVisibility(
                    visible = showFullDetails,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(140))
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 4.dp)
                    ) {
                        if (briefing.healthInsight.isNotBlank()) {
                            Text(
                                text = briefing.healthInsight,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                ),
                                color = CoachPrimaryText.copy(alpha = 0.78f)
                            )
                        }
                        if (briefing.activityAdvice.isNotBlank()) {
                            Text(
                                text = "Activity: ${briefing.activityAdvice}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp
                                ),
                                color = CoachPrimaryText.copy(alpha = 0.8f)
                            )
                        }
                        if (briefing.nutritionSummary.isNotBlank()) {
                            Text(
                                text = "Nutrition: ${briefing.nutritionSummary}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp
                                ),
                                color = CoachPrimaryText.copy(alpha = 0.8f)
                            )
                        }
                        if (briefing.suggestedFoods.isNotEmpty()) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                briefing.suggestedFoods.take(4).forEach { food ->
                                    Surface(
                                        color = Color.White.copy(alpha = 0.06f),
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.1f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                            Text(
                                                text = "${food.mealTiming} · ${food.foodName}",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = CoachPrimaryText
                                            )
                                            val meta = listOf(food.portionNote, food.benefitReason)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" — ")
                                            if (meta.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontSize = 11.5.sp,
                                                        lineHeight = 16.sp
                                                    ),
                                                    color = CoachMutedText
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

            // Inline progress indicator when asking OpenRouter
            AnimatedVisibility(visible = coachState.isAsking) {
                LinearProgressIndicator(
                    color = SpectrumCyan,
                    trackColor = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                )
            }

            // Subtle error / setup hint (only when relevant)
            val feedbackMessage = coachState.askError ?: when {
                briefing == null && activeReply == null && (
                    coachState.status == AiCoachStatus.MISSING_API_KEY ||
                        coachState.status == AiCoachStatus.CONSENT_REQUIRED ||
                        coachState.status == AiCoachStatus.KEY_ERROR
                    ) -> coachState.statusMessage
                else -> null
            }
            if (!feedbackMessage.isNullOrBlank() && !coachState.isAsking) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = feedbackMessage,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    ),
                    color = if (coachState.askError != null) CoachErrorTint else CoachMutedText,
                    modifier = Modifier.testTag("ai_coach_feedback_text")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Optimized quick-prompt capsule chips row ("Plan tomorrow", "Only 20 min today", "Weight stuck?", ...)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AiCoachQuickPrompts.defaults.forEach { item ->
                    val isSelected = activeReply?.promptLabel == item.label
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = !coachState.isAsking) {
                                haptics.tick()
                                keyboard?.hide()
                                onAskCoach(item.prompt, item.label)
                            }
                            .testTag("ai_coach_chip_${item.id}")
                    ) {
                        Surface(
                            color = if (isSelected) CoachChipActiveFill else CoachChipFill,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) {
                                    SpectrumCyan.copy(alpha = 0.5f)
                                } else {
                                    Color.White.copy(alpha = 0.14f)
                                }
                            )
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    letterSpacing = 0.sp
                                ),
                                color = CoachPrimaryText.copy(alpha = if (coachState.isAsking) 0.55f else 0.94f),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Crisp full-width white input pill ("Ask your coach anything...") + dark circular send arrow
            Surface(
                color = CoachInputBg,
                shape = RoundedCornerShape(999.dp),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_coach_input_container")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp)
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = "Ask your coach anything...",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Normal
                                ),
                                color = CoachInputHint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            singleLine = true,
                            enabled = !coachState.isAsking,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.5.sp,
                                color = CoachInputText,
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(CoachSendButtonBg),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = { submitQuestion() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_coach_text_input")
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val canSend = inputText.isNotBlank() && !coachState.isAsking
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = canSend) { submitQuestion() }
                            .testTag("ai_coach_send_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend || coachState.isAsking) {
                                        CoachSendButtonBg
                                    } else {
                                        CoachSendButtonBg.copy(alpha = 0.85f)
                                    }
                                )
                        ) {
                            if (coachState.isAsking) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Send question to AI Coach",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Multi-color iridescent pastel orb matching the AI Coach avatar in the reference.
 */
@Composable
private fun AiCoachGlowOrb(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "ai_coach_orb")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive) 2800 else 7500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_angle"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val r = (minOf(w, h) / 2f) * if (isActive) pulse else 1f
        val rad = Math.toRadians(angle.toDouble())
        val cx = w / 2f
        val cy = h / 2f

        // Base iridescent sphere
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFF9A8D4), // soft rose pink
                    Color(0xFFFDE68A), // warm cream-peach
                    Color(0xFF99F6E4), // soft mint-cyan
                    Color(0xFFA5B4FC)  // airy periwinkle
                ),
                start = Offset(cx + (cos(rad) * r).toFloat(), cy + (sin(rad) * r).toFloat()),
                end = Offset(cx - (cos(rad) * r).toFloat(), cy - (sin(rad) * r).toFloat())
            ),
            radius = r,
            center = Offset(cx, cy)
        )

        // Subtle cyan lower highlight for 3D glass depth
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF5EEAD4).copy(alpha = 0.65f),
                    Color.Transparent
                ),
                center = Offset(cx + r * 0.25f, cy + r * 0.35f),
                radius = r * 0.95f
            ),
            radius = r,
            center = Offset(cx, cy)
        )

        // Soft top-left specular gleam
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.52f),
                    Color.Transparent
                ),
                center = Offset(cx - r * 0.28f, cy - r * 0.32f),
                radius = r * 0.65f
            ),
            radius = r,
            center = Offset(cx, cy)
        )
    }
}
