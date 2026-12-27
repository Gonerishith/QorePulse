package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiCoachConfigUiState
import com.example.data.ai.AiCoachConnectionStatus
import com.example.data.ai.AiCoachCopy
import com.example.data.ai.ApiKeyStorageStatus
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.AccentSteps
import com.example.ui.theme.QoreTheme
import java.util.Arrays

@Composable
fun AiCoachSettingsSection(
    configState: AiCoachConfigUiState,
    onSaveApiKey: (CharArray) -> Unit,
    onTestConnection: () -> Unit,
    onRemoveApiKey: () -> Unit,
    onManageConsent: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current

    // Key entry state is intentionally NOT rememberSaveable so raw key input is never written to SavedStateHandle
    var keyInput by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var isReplacing by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }

    val hasKeyInStore = configState.isKeyStored
    val isCorrupted = configState.storageStatus == ApiKeyStorageStatus.CORRUPTED
    val showInputForm = !hasKeyInStore || isReplacing || isCorrupted

    // Once a key save/replace completes, immediately collapse & wipe local input state
    LaunchedEffect(configState.saveRevision) {
        if (configState.saveRevision > 0 && hasKeyInStore && isReplacing) {
            isReplacing = false
            keyInput = ""
            showKey = false
        }
    }

    // Prevent screenshots/recents capture while the user is actively entering or revealing an API key
    DisposableEffect(showInputForm, showKey, keyInput.isNotEmpty()) {
        val shouldSecure = showInputForm && (showKey || keyInput.isNotEmpty())
        val activity = context.findHostActivity()
        if (shouldSecure && activity != null) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (shouldSecure && activity != null) {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        borderWidth = 1.dp,
        elevation = 7.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_coach_api_config_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = c.ink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "AI Coach API Configuration",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.ink
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            // Connection Status Pill
            val (statusBg, statusFg) = when (configState.connectionStatus) {
                AiCoachConnectionStatus.CONNECTED -> AccentEmerald.copy(alpha = 0.16f) to AccentEmerald
                AiCoachConnectionStatus.TESTING -> AccentSteps.copy(alpha = 0.16f) to AccentSteps
                AiCoachConnectionStatus.INVALID_API_KEY,
                AiCoachConnectionStatus.CONFIGURATION_ERROR -> AccentHeart.copy(alpha = 0.16f) to AccentHeart
                AiCoachConnectionStatus.NETWORK_UNAVAILABLE -> AccentHeart.copy(alpha = 0.12f) to AccentHeart
                AiCoachConnectionStatus.UNTESTED,
                AiCoachConnectionStatus.NOT_CONFIGURED -> c.ghostTrack to c.inkMuted
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("ai_coach_connection_status_badge")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        when (configState.connectionStatus) {
                            AiCoachConnectionStatus.CONNECTED -> Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = statusFg,
                                modifier = Modifier.size(14.dp)
                            )
                            AiCoachConnectionStatus.TESTING -> CircularProgressIndicator(
                                color = statusFg,
                                strokeWidth = 1.8.dp,
                                modifier = Modifier.size(12.dp)
                            )
                            AiCoachConnectionStatus.INVALID_API_KEY,
                            AiCoachConnectionStatus.NETWORK_UNAVAILABLE,
                            AiCoachConnectionStatus.CONFIGURATION_ERROR -> Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = statusFg,
                                modifier = Modifier.size(14.dp)
                            )
                            else -> Icon(
                                Icons.Rounded.WifiFind,
                                contentDescription = null,
                                tint = statusFg,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = configState.connectionStatus.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusFg
                        )
                    }
                }
            }

            val detailText = configState.errorMessage
                ?: configState.statusDetail
                ?: configState.infoMessage
                ?: if (hasKeyInStore) {
                    "Encrypted key stored on this device. Tap Test Connection to verify it."
                } else {
                    AiCoachCopy.MISSING_API_KEY_MESSAGE
                }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = detailText,
                style = MaterialTheme.typography.bodySmall,
                color = if (configState.errorMessage != null) AccentHeart else c.inkMuted,
                modifier = Modifier.testTag("ai_coach_status_detail_text")
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (hasKeyInStore && !isReplacing && !isCorrupted) {
                Surface(
                    color = c.ghostTrack,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, c.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "OpenRouter API Key",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.inkMuted
                            )
                            Text(
                                text = "••••••••••••••••••••••••",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = c.ink
                            )
                            Text(
                                text = "Hidden after saving · Protected by Android Keystore",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            keyInput = ""
                            showKey = false
                            isReplacing = true
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ai_coach_replace_key_btn")
                    ) {
                        Text("Replace API Key", color = c.ink, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.tick()
                            confirmRemove = true
                        },
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, AccentHeart.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ai_coach_remove_key_btn")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = AccentHeart,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Remove", color = AccentHeart, maxLines = 1)
                    }
                }
            } else {
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text("OpenRouter API Key") },
                    placeholder = { Text("sk-or-v1-...") },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false
                    ),
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                haptics.tick()
                                showKey = !showKey
                            },
                            modifier = Modifier.testTag("ai_coach_toggle_key_visibility")
                        ) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showKey) "Hide API key" else "Show API key",
                                tint = c.inkMuted
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_coach_api_key_input")
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            haptics.confirm()
                            keyboard?.hide()
                            val chars = keyInput.toCharArray()
                            // Immediately clear Compose text field and mask toggle before dispatching
                            keyInput = ""
                            showKey = false
                            onSaveApiKey(chars)
                            Arrays.fill(chars, '\u0000')
                        },
                        enabled = keyInput.isNotBlank() && !configState.isTesting,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.activePill,
                            contentColor = c.onActivePill
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("ai_coach_save_key_btn")
                    ) {
                        Text("Save API Key")
                    }
                    if (isReplacing) {
                        OutlinedButton(
                            onClick = {
                                haptics.tick()
                                keyInput = ""
                                showKey = false
                                isReplacing = false
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_coach_cancel_replace_btn")
                        ) {
                            Text("Cancel", color = c.ink)
                        }
                    } else if (isCorrupted) {
                        OutlinedButton(
                            onClick = {
                                haptics.tick()
                                confirmRemove = true
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("ai_coach_remove_key_btn")
                        ) {
                            Text("Clear", color = AccentHeart)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    haptics.confirm()
                    onTestConnection()
                },
                enabled = hasKeyInStore && !configState.isTesting,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = c.ghostTrack,
                    contentColor = c.ink
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ai_coach_test_connection_btn")
            ) {
                if (configState.isTesting) {
                    CircularProgressIndicator(
                        color = c.ink,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Testing Connection…", color = c.ink)
                } else {
                    Icon(
                        Icons.Rounded.WifiFind,
                        contentDescription = null,
                        tint = if (hasKeyInStore) c.ink else c.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Test Connection")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "You need your own OpenRouter account to use AI Coach. Depending on the models you use, OpenRouter usage may incur charges under your account.",
                style = MaterialTheme.typography.labelSmall,
                color = c.inkMuted
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        haptics.tick()
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AiCoachCopy.OPENROUTER_KEYS_URL))
                            context.startActivity(intent)
                        }
                    }
                    .padding(vertical = 8.dp, horizontal = 2.dp)
                    .testTag("ai_coach_openrouter_link")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = AiCoachCopy.OPENROUTER_KEYS_URL,
                        style = MaterialTheme.typography.labelMedium.copy(
                            textDecoration = TextDecoration.Underline
                        ),
                        color = AccentSteps
                    )
                    Icon(
                        imageVector = Icons.Rounded.OpenInNew,
                        contentDescription = "Open OpenRouter API Keys in browser",
                        tint = AccentSteps,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = c.outline.copy(alpha = 0.55f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (configState.consentAccepted) AccentEmerald else c.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "OpenRouter Data Sharing",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.ink
                        )
                        Text(
                            text = if (configState.consentAccepted) {
                                "Allowed · Sends request context to OpenRouter"
                            } else {
                                "Paused · Consent required before first AI request"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        haptics.tick()
                        onManageConsent()
                    },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ai_coach_manage_consent_btn")
                ) {
                    Text("Review", color = c.ink)
                }
            }
        }
    }

    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = {
                Text("Remove API Key?", style = MaterialTheme.typography.titleLarge, color = c.ink)
            },
            text = {
                Text(
                    text = "This removes your encrypted OpenRouter API key from this device. Your AI Coach history, workouts, sleep records, and health archive will remain intact.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.inkMuted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.confirm()
                        confirmRemove = false
                        isReplacing = false
                        keyInput = ""
                        showKey = false
                        onRemoveApiKey()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentHeart,
                        contentColor = c.onActivePill
                    ),
                    modifier = Modifier.testTag("ai_coach_confirm_remove_key_btn")
                ) {
                    Text("Remove Key")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) {
                    Text("Cancel", color = c.inkMuted)
                }
            }
        )
    }
}

private fun Context.findHostActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
