package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ai.AiCoachCopy
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.AccentHeart
import com.example.ui.theme.QoreTheme

@Composable
fun AiCoachConsentDialog(
    isConsentAccepted: Boolean,
    onAccept: () -> Unit,
    onRevoke: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = QoreTheme.colors
    val haptics = rememberQoreHaptics()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Data sharing disclosure",
                tint = if (isConsentAccepted) AccentEmerald else c.ink,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "AI Coach Data Sharing",
                style = MaterialTheme.typography.titleLarge,
                color = c.ink
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = AiCoachCopy.PRIVACY_DISCLOSURE_MESSAGE,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (isConsentAccepted) {
                        "Consent is currently active. You can revoke it anytime to pause sending requests to OpenRouter."
                    } else {
                        "Requests will not be sent to OpenRouter until you allow data sharing. Connection tests never send health data."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.inkMuted
                )
            }
        },
        confirmButton = {
            if (isConsentAccepted) {
                Button(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.activePill,
                        contentColor = c.onActivePill
                    ),
                    modifier = Modifier.testTag("ai_coach_consent_keep_btn")
                ) {
                    Text("Keep Allowed")
                }
            } else {
                Button(
                    onClick = {
                        haptics.confirm()
                        onAccept()
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentEmerald,
                        contentColor = c.onActivePill
                    ),
                    modifier = Modifier.testTag("ai_coach_consent_accept_btn")
                ) {
                    Text("Allow & Continue")
                }
            }
        },
        dismissButton = {
            if (isConsentAccepted) {
                TextButton(
                    onClick = {
                        haptics.tick()
                        onRevoke()
                    },
                    modifier = Modifier.testTag("ai_coach_consent_revoke_btn")
                ) {
                    Text("Revoke Consent", color = AccentHeart)
                }
            } else {
                TextButton(
                    onClick = {
                        haptics.tick()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("ai_coach_consent_decline_btn")
                ) {
                    Text("Not Now", color = c.inkMuted)
                }
            }
        }
    )
}
