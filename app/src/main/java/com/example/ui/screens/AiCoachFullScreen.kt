package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ai.AiCoachChatMessage
import com.example.data.ai.AiCoachChatSession
import com.example.data.ai.AiCoachFeedback
import com.example.data.ai.AiCoachUiState
import com.example.data.prefs.UserProfile
import com.example.ui.components.rememberQoreHaptics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CoachBgBlack = Color(0xFF060608)
private val CoachTileSurface = Color(0xFF15161A)
private val CoachInputSurface = Color(0xFF18191E)
private val CoachVioletTop = Color(0xFF8338EC)
private val CoachVioletMid = Color(0xFF4C1D95)
private val CoachNameHighlight = Color(0xFFE0A3FF)
private val CoachBlueTop = Color(0xFF2160E8)
private val CoachBlueMid = Color(0xFF0F2F78)
private val CoachWhite = Color(0xFFF6F7FB)
private val CoachMuted = Color(0xFF9EA4B0)
private val CoachBorderSubtle = Color(0x1FFFFFFF)
private val CoachError = Color(0xFFFCA5A5)

/**
 * Full-screen AI Coach overlay opened by holding & dragging up (or tapping the header of)
 * the Home AI Coach card. Transitions smoothly from violet greeting/bento view into the
 * deep royal-blue conversation view with local history drawer, user profile avatar,
 * QorePulse logo branding, and friendly health + game-ready OpenRouter free models.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCoachFullScreen(
    coachState: AiCoachUiState,
    profile: UserProfile,
    onClose: () -> Unit,
    onEditProfile: () -> Unit,
    onAskCoach: (question: String, promptLabel: String?) -> Unit,
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onClearHistory: () -> Unit,
    onMessageFeedback: (messageId: String, feedback: AiCoachFeedback) -> Unit
) {
    val haptics = rememberQoreHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current

    var promptText by rememberSaveable { mutableStateOf("") }
    var showHistorySheet by rememberSaveable { mutableStateOf(false) }
    var showMoreMenuForId by remember { mutableStateOf<String?>(null) }

    val messages = coachState.activeMessages
    val isChatActive = messages.isNotEmpty() || coachState.isAsking
    val listState = rememberLazyListState()

    val topGlow by animateColorAsState(
        targetValue = if (isChatActive) CoachBlueTop else CoachVioletTop,
        animationSpec = tween(durationMillis = 520),
        label = "ai_coach_top_glow"
    )
    val midGlow by animateColorAsState(
        targetValue = if (isChatActive) CoachBlueMid else CoachVioletMid,
        animationSpec = tween(durationMillis = 520),
        label = "ai_coach_mid_glow"
    )

    val displayName = profile.name.trim().ifBlank { "Friend" }
    val profileInitial = profile.name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "Q"

    BackHandler {
        if (showHistorySheet) {
            showHistorySheet = false
        } else {
            onClose()
        }
    }

    LaunchedEffect(messages.size, coachState.isAsking) {
        val targetIndex = (messages.size + if (coachState.isAsking) 1 else 0) - 1
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    fun sendPrompt(overrideText: String? = null, label: String? = null) {
        val clean = (overrideText ?: promptText).trim()
        if (clean.isEmpty() || coachState.isAsking) return
        haptics.confirm()
        keyboard?.hide()
        onAskCoach(clean, label)
        if (overrideText == null) {
            promptText = ""
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to topGlow,
                    0.28f to midGlow,
                    0.56f to CoachBgBlack,
                    1.0f to CoachBgBlack
                )
            )
            .imePadding()
            .testTag("ai_coach_fullscreen_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar: draggable downward to close + History menu (left) & Profile avatar (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var totalDown = 0f
                        detectVerticalDragGestures(
                            onDragStart = { totalDown = 0f },
                            onVerticalDrag = { _, dragAmount -> totalDown += dragAmount },
                            onDragEnd = {
                                if (totalDown >= 72f) {
                                    haptics.tick()
                                    onClose()
                                }
                            }
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptics.tick()
                        showHistorySheet = true
                    },
                    modifier = Modifier.testTag("ai_coach_history_menu_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Chat history & searches",
                        tint = CoachWhite,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // Subtle swipe-down indicator bar
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable {
                            haptics.tick()
                            onClose()
                        }
                        .testTag("ai_coach_close_pill")
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.36f))
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            haptics.tick()
                            onEditProfile()
                        }
                        .testTag("ai_coach_profile_avatar")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.28f),
                                        Color.White.copy(alpha = 0.14f)
                                    )
                                )
                            )
                            .border(1.2.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                    ) {
                        Text(
                            text = profileInitial,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = CoachWhite
                        )
                    }
                }
            }

            if (!isChatActive) {
                // ── Initial Violet Welcome + Bento Prompts View (Reference Image 1) ──
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.padding(top = 26.dp)) {
                        val helloLine = buildAnnotatedString {
                            withStyle(SpanStyle(color = CoachWhite)) {
                                append("Hello ")
                            }
                            withStyle(SpanStyle(color = CoachNameHighlight)) {
                                append(displayName)
                            }
                        }
                        Text(
                            text = helloLine,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 36.sp,
                                lineHeight = 42.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.6).sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "May I help you?",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 34.sp,
                                lineHeight = 40.sp,
                                fontWeight = FontWeight.Normal,
                                letterSpacing = (-0.5).sp
                            ),
                            color = CoachWhite.copy(alpha = 0.94f)
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                    ) {
                        // Brand Row: QorePulse Logo + AI Coach (replaces "Proxima A*")
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            CoachAppLogoBadge(sizeDp = 30)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "AI Coach",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.2).sp
                                ),
                                color = CoachWhite
                            )
                        }

                        // Bento Suggestion Grid matching Screenshot 1
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Left tall card
                            Surface(
                                color = CoachTileSurface,
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, CoachBorderSubtle),
                                modifier = Modifier
                                    .weight(1.08f)
                                    .fillMaxHeight()
                                    .heightIn(min = 166.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable {
                                        sendPrompt(
                                            overrideText = "Check my synced sleep, heart rate, HRV, SpO2, temperature, and steps. Plan tomorrow's recovery and suggest simple healthy foods for me!",
                                            label = "Plan tomorrow"
                                        )
                                    }
                                    .testTag("ai_coach_bento_plan")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Plan tomorrow from my watch vitals & food picks",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 14.5.sp,
                                            lineHeight = 20.sp,
                                            fontWeight = FontWeight.Normal
                                        ),
                                        color = CoachWhite.copy(alpha = 0.92f)
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.08f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.NightlightRound,
                                            contentDescription = null,
                                            tint = CoachWhite,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // Right column: workout card + 3-icon quick action bar
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = CoachTileSurface,
                                    shape = RoundedCornerShape(22.dp),
                                    border = BorderStroke(1.dp, CoachBorderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .heightIn(min = 104.dp)
                                        .clip(RoundedCornerShape(22.dp))
                                        .clickable {
                                            sendPrompt(
                                                overrideText = "I only have 20 minutes today. Based on my sleep, heart rate, HRV, and recent workouts, suggest a great 20-minute session plus a quick snack!",
                                                label = "Only 20 min today"
                                            )
                                        }
                                        .testTag("ai_coach_bento_workout")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Only 20 min today",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = 14.sp,
                                                lineHeight = 19.sp
                                            ),
                                            color = CoachWhite.copy(alpha = 0.92f)
                                        )
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.08f))
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FitnessCenter,
                                                contentDescription = null,
                                                tint = CoachWhite,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }

                                // 3 functional health & fun icons bar (replaces non-functional upload/cam/mic)
                                Surface(
                                    color = CoachTileSurface,
                                    shape = RoundedCornerShape(18.dp),
                                    border = BorderStroke(1.dp, CoachBorderSubtle),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                sendPrompt(
                                                    overrideText = "What should I eat today based on my steps, sleep, heart rate, HRV, and SpO2?",
                                                    label = "What to eat?"
                                                )
                                            },
                                            modifier = Modifier.testTag("ai_coach_quick_food")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Restaurant,
                                                contentDescription = "Food suggestions",
                                                tint = CoachWhite.copy(alpha = 0.9f),
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                sendPrompt(
                                                    overrideText = "How was my sleep and recovery? Check my sleep stages, overnight HR, HRV, SpO2, and temperature.",
                                                    label = "Sleep check"
                                                )
                                            },
                                            modifier = Modifier.testTag("ai_coach_quick_sleep")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Bedtime,
                                                contentDescription = "Sleep and recovery check",
                                                tint = CoachWhite.copy(alpha = 0.9f),
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                sendPrompt(
                                                    overrideText = "Hey, I'm bored! Let's play a fun quick game or riddle together!",
                                                    label = "I'm bored!"
                                                )
                                            },
                                            modifier = Modifier.testTag("ai_coach_quick_game")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.SportsEsports,
                                                contentDescription = "Play a game with AI Coach",
                                                tint = CoachWhite.copy(alpha = 0.9f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (!coachState.askError.isNullOrBlank()) {
                            Text(
                                text = coachState.askError,
                                style = MaterialTheme.typography.labelSmall,
                                color = CoachError
                            )
                        } else if (!coachState.isApiKeyConfigured) {
                            Text(
                                text = com.example.data.ai.AiCoachCopy.MISSING_API_KEY_MESSAGE,
                                style = MaterialTheme.typography.labelSmall,
                                color = CoachMuted
                            )
                        } else if (!coachState.consentAccepted) {
                            Text(
                                text = "Send a message to review & allow OpenRouter data sharing.",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoachMuted
                            )
                        }
                    }
                }
            } else {
                // ── Active Royal-Blue Conversation View (Reference Image 2) ──
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    item(key = "top_spacer") {
                        Spacer(modifier = Modifier.height(64.dp))
                    }

                    itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                        val isLatestAssistant = !msg.isUser && index == messages.lastIndex
                        if (msg.isUser) {
                            UserPromptMessageRow(
                                initial = profileInitial,
                                text = msg.text
                            )
                        } else {
                            CoachReplyMessageRow(
                                message = msg,
                                showActionBar = isLatestAssistant,
                                showMoreMenu = showMoreMenuForId == msg.id,
                                onToggleMoreMenu = {
                                    showMoreMenuForId = if (showMoreMenuForId == msg.id) null else msg.id
                                },
                                onDismissMoreMenu = { showMoreMenuForId = null },
                                onThumbUp = {
                                    haptics.tick()
                                    onMessageFeedback(msg.id, AiCoachFeedback.UP)
                                },
                                onThumbDown = {
                                    haptics.tick()
                                    onMessageFeedback(msg.id, AiCoachFeedback.DOWN)
                                },
                                onEditLastPrompt = {
                                    haptics.tick()
                                    val lastUserText = messages.lastOrNull { it.isUser }?.text.orEmpty()
                                    if (lastUserText.isNotBlank()) {
                                        promptText = lastUserText
                                    }
                                },
                                onOpenHistory = {
                                    showMoreMenuForId = null
                                    showHistorySheet = true
                                },
                                onCopy = {
                                    clipboard.setText(AnnotatedString(msg.text))
                                    showMoreMenuForId = null
                                },
                                onStartNewChat = {
                                    showMoreMenuForId = null
                                    onNewChat()
                                }
                            )
                        }
                    }

                    if (coachState.isAsking) {
                        item(key = "typing_indicator") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                CoachAppLogoBadge(sizeDp = 28)
                                Text(
                                    text = "AI Coach",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = CoachWhite
                                )
                                CircularProgressIndicator(
                                    color = CoachWhite.copy(alpha = 0.8f),
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    if (!coachState.askError.isNullOrBlank()) {
                        item(key = "error_row") {
                            Text(
                                text = coachState.askError,
                                style = MaterialTheme.typography.bodySmall,
                                color = CoachError
                            )
                        }
                    }
                }
            }

            // Bottom rounded prompt input bar matching both reference images
            Surface(
                color = CoachInputSurface,
                shape = RoundedCornerShape(if (isChatActive) 28.dp else 24.dp),
                border = BorderStroke(1.dp, CoachBorderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = if (isChatActive) 38.dp else 56.dp, max = 120.dp)
                            .padding(vertical = 6.dp)
                    ) {
                        if (promptText.isEmpty()) {
                            Text(
                                text = "Enter a prompt here",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    color = CoachMuted
                                )
                            )
                        }
                        BasicTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            enabled = !coachState.isAsking,
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 15.sp,
                                color = CoachWhite,
                                lineHeight = 20.sp
                            ),
                            cursorBrush = SolidColor(CoachWhite),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = { sendPrompt() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_coach_fullscreen_input")
                        )
                    }

                    if (isChatActive && promptText.isBlank()) {
                        IconButton(
                            onClick = {
                                sendPrompt(
                                    overrideText = "What should I eat next based on my activity and sleep?",
                                    label = "What to eat?"
                                )
                            },
                            enabled = !coachState.isAsking
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restaurant,
                                contentDescription = "Ask about food",
                                tint = CoachMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                sendPrompt(
                                    overrideText = "I'm bored! Ask me a fun trivia question or play a game.",
                                    label = "I'm bored!"
                                )
                            },
                            enabled = !coachState.isAsking
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SportsEsports,
                                contentDescription = "Play a game",
                                tint = CoachMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    val canSend = promptText.isNotBlank() && !coachState.isAsking
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = canSend) { sendPrompt() }
                            .testTag("ai_coach_fullscreen_send_btn")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) Color.White else Color.White.copy(alpha = 0.14f)
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Send prompt",
                                tint = if (canSend) Color.Black else CoachMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = sheetState,
            containerColor = Color(0xFF111216),
            contentColor = CoachWhite
        ) {
            AiCoachHistorySheetContent(
                sessions = coachState.chatSessions,
                activeSessionId = coachState.activeSessionId,
                onNewChat = {
                    haptics.tick()
                    onNewChat()
                    showHistorySheet = false
                },
                onSelectSession = { id ->
                    haptics.tick()
                    onSelectSession(id)
                    showHistorySheet = false
                },
                onDeleteSession = { id ->
                    haptics.tick()
                    onDeleteSession(id)
                },
                onClearAll = {
                    haptics.confirm()
                    onClearHistory()
                }
            )
        }
    }
}

@Composable
private fun UserPromptMessageRow(
    initial: String,
    text: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
                    .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = CoachWhite
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "You",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = CoachWhite
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                lineHeight = 22.sp
            ),
            color = CoachWhite.copy(alpha = 0.9f)
        )
    }
}

@Composable
private fun CoachReplyMessageRow(
    message: AiCoachChatMessage,
    showActionBar: Boolean,
    showMoreMenu: Boolean,
    onToggleMoreMenu: () -> Unit,
    onDismissMoreMenu: () -> Unit,
    onThumbUp: () -> Unit,
    onThumbDown: () -> Unit,
    onEditLastPrompt: () -> Unit,
    onOpenHistory: () -> Unit,
    onCopy: () -> Unit,
    onStartNewChat: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoachAppLogoBadge(sizeDp = 28)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "AI Coach",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = CoachWhite
            )
        }
        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                lineHeight = 22.sp
            ),
            color = CoachWhite.copy(alpha = 0.94f)
        )

        AnimatedVisibility(visible = showActionBar, enter = fadeIn(), exit = fadeOut()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onThumbUp) {
                    Icon(
                        imageVector = if (message.feedback == AiCoachFeedback.UP) {
                            Icons.Rounded.ThumbUp
                        } else {
                            Icons.Outlined.ThumbUp
                        },
                        contentDescription = "Helpful",
                        tint = if (message.feedback == AiCoachFeedback.UP) CoachNameHighlight else CoachWhite.copy(alpha = 0.78f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onThumbDown) {
                    Icon(
                        imageVector = if (message.feedback == AiCoachFeedback.DOWN) {
                            Icons.Rounded.ThumbDown
                        } else {
                            Icons.Outlined.ThumbDown
                        },
                        contentDescription = "Not helpful",
                        tint = if (message.feedback == AiCoachFeedback.DOWN) CoachError else CoachWhite.copy(alpha = 0.78f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onEditLastPrompt) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit prompt",
                        tint = CoachWhite.copy(alpha = 0.78f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = onToggleMoreMenu,
                        modifier = Modifier.testTag("ai_coach_reply_more_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "History and options",
                            tint = CoachWhite.copy(alpha = 0.78f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = onDismissMoreMenu
                    ) {
                        DropdownMenuItem(
                            text = { Text("Search history") },
                            leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                            onClick = onOpenHistory
                        )
                        DropdownMenuItem(
                            text = { Text("Copy reply") },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                            onClick = onCopy
                        )
                        DropdownMenuItem(
                            text = { Text("New chat") },
                            leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            onClick = onStartNewChat
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoachAppLogoBadge(sizeDp: Int) {
    Image(
        painter = painterResource(id = R.drawable.img_app_logo),
        contentDescription = "QorePulse AI Coach logo",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp * 0.32f).dp))
            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape((sizeDp * 0.32f).dp))
    )
}

@Composable
private fun AiCoachHistorySheetContent(
    sessions: List<AiCoachChatSession>,
    activeSessionId: String?,
    onNewChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "History",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = CoachWhite
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (sessions.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("Clear all", color = CoachError, fontSize = 13.sp)
                    }
                }
                TextButton(onClick = onNewChat) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = CoachNameHighlight, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New chat", color = CoachNameHighlight, fontSize = 13.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(color = CoachBorderSubtle)
        Spacer(modifier = Modifier.height(10.dp))

        if (sessions.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp)
            ) {
                Text(
                    text = "No saved searches yet. Ask AI Coach about your health, food, or play a game!",
                    style = MaterialTheme.typography.bodySmall,
                    color = CoachMuted
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                itemsIndexed(sessions, key = { _, s -> s.id }) { _, session ->
                    val isActive = session.id == activeSessionId
                    val preview = session.messages.lastOrNull { !it.isUser }?.text
                        ?: session.messages.lastOrNull()?.text.orEmpty()
                    Surface(
                        color = if (isActive) Color(0xFF202534) else Color(0xFF17191F),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isActive) CoachNameHighlight.copy(alpha = 0.45f) else CoachBorderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectSession(session.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = CoachWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (preview.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = preview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CoachMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${fmt.format(Date(session.updatedAtMillis))} · ${session.messages.size / 2} turn(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoachMuted.copy(alpha = 0.78f)
                                )
                            }
                            IconButton(onClick = { onDeleteSession(session.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete conversation",
                                    tint = CoachMuted,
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
