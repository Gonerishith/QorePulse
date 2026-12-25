package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Lightweight, permission-free haptic feedback wrapper built on Compose's
 * [LocalHapticFeedback], automatically respecting the user's system touch-vibration setting.
 */
class QoreHaptics(private val delegate: HapticFeedback) {
    /** Subtle tactile tick for navigation tabs, switches, steppers, chips, and chart selections. */
    fun tick() {
        delegate.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    /** Stronger confirmation pulse for primary actions, sync/timer starts, resets, and completions. */
    fun confirm() {
        delegate.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

@Composable
fun rememberQoreHaptics(): QoreHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { QoreHaptics(feedback) }
}
