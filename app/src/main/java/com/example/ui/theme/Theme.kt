package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class QoreColors(
    val isDark: Boolean,
    val canvas: Color,
    val card: Color,
    val cardSubtle: Color,
    val ink: Color,
    val inkMuted: Color,
    val outline: Color,
    val ghostTrack: Color,
    val activePill: Color,
    val onActivePill: Color,
    val spotlightCard: Color,
    val onSpotlightCard: Color,
    val spotlightMuted: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassRimTop: Color,
    val glassRimBottom: Color,
    val glassSheen: Color,
    val ambientFrostA: Color,
    val ambientFrostB: Color,
    val ambientFrostC: Color,
    val stepsBg: Color,
    val sleepBg: Color,
    val heartBg: Color,
    val emeraldBg: Color,
    val amberBg: Color,
    val spo2Bg: Color,
    val hrvBg: Color
)

private val LightQoreColors = QoreColors(
    isDark = false,
    canvas = LightCanvas,
    card = LightSurface,
    cardSubtle = LightSurfaceVariant,
    ink = LightInk,
    inkMuted = LightInkMuted,
    outline = LightOutline,
    ghostTrack = LightGhostTrack,
    activePill = LightInk,
    onActivePill = Color.White,
    spotlightCard = LightDarkCard,
    onSpotlightCard = LightDarkCardOn,
    spotlightMuted = LightDarkCardMuted,
    glassFillTop = GlassFillTopLight,
    glassFillBottom = GlassFillBottomLight,
    glassRimTop = GlassRimTopLight,
    glassRimBottom = GlassRimBottomLight,
    glassSheen = GlassSheenLight,
    ambientFrostA = AmbientFrostALight,
    ambientFrostB = AmbientFrostBLight,
    ambientFrostC = AmbientFrostCLight,
    stepsBg = AccentStepsBgLight,
    sleepBg = AccentSleepBgLight,
    heartBg = AccentHeartBgLight,
    emeraldBg = AccentEmeraldBgLight,
    amberBg = AccentAmberBgLight,
    spo2Bg = AccentSpO2BgLight,
    hrvBg = AccentHrvBgLight
)

private val DarkQoreColors = QoreColors(
    isDark = true,
    canvas = DarkCanvas,
    card = DarkSurface,
    cardSubtle = DarkSurfaceVariant,
    ink = DarkInk,
    inkMuted = DarkInkMuted,
    outline = DarkOutline,
    ghostTrack = DarkGhostTrack,
    activePill = DarkInk,
    onActivePill = DarkCanvas,
    spotlightCard = DarkHighlightCard,
    onSpotlightCard = DarkHighlightCardOn,
    spotlightMuted = DarkHighlightCardMuted,
    glassFillTop = GlassFillTopDark,
    glassFillBottom = GlassFillBottomDark,
    glassRimTop = GlassRimTopDark,
    glassRimBottom = GlassRimBottomDark,
    glassSheen = GlassSheenDark,
    ambientFrostA = AmbientFrostADark,
    ambientFrostB = AmbientFrostBDark,
    ambientFrostC = AmbientFrostCDark,
    stepsBg = AccentStepsBgDark,
    sleepBg = AccentSleepBgDark,
    heartBg = AccentHeartBgDark,
    emeraldBg = AccentEmeraldBgDark,
    amberBg = AccentAmberBgDark,
    spo2Bg = AccentSpO2BgDark,
    hrvBg = AccentHrvBgDark
)

val LocalQoreColors = staticCompositionLocalOf { LightQoreColors }

private val LightColorScheme = lightColorScheme(
    primary = LightInk,
    onPrimary = Color.White,
    secondary = SpectrumEmerald,
    onSecondary = Color.White,
    tertiary = AccentSleep,
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightInkMuted,
    outline = LightOutline,
    outlineVariant = LightGhostTrack
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkInk,
    onPrimary = DarkCanvas,
    secondary = SpectrumEmerald,
    onSecondary = DarkCanvas,
    tertiary = StageLight,
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    outline = DarkOutline,
    outlineVariant = DarkGhostTrack
)

val QoreShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

@Composable
fun QorePulseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val qoreColors = if (darkTheme) DarkQoreColors else LightQoreColors

    CompositionLocalProvider(LocalQoreColors provides qoreColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = QoreShapes,
            content = content
        )
    }
}

object QoreTheme {
    val colors: QoreColors
        @Composable get() = LocalQoreColors.current
}
