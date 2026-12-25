package com.example.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.QoreColors
import com.example.ui.theme.QoreTheme

/**
 * Shared Frozen Glass (frosted matte arctic glass) styling helpers.
 * Uses native blur strictly on non-text background diffusion layers on API 31+
 * so typography and iconography always stay crisp across API 26–37.
 */
object FrostedGlass {

    @Composable
    fun fillBrush(
        c: QoreColors = QoreTheme.colors,
        elevated: Boolean = false
    ): Brush {
        val boost = if (elevated) 0.08f else 0f
        return Brush.verticalGradient(
            colors = listOf(
                c.glassFillTop.copy(alpha = (c.glassFillTop.alpha + boost).coerceAtMost(0.95f)),
                c.glassFillBottom.copy(alpha = (c.glassFillBottom.alpha + boost).coerceAtMost(0.92f))
            )
        )
    }

    @Composable
    fun rimBrush(
        c: QoreColors = QoreTheme.colors,
        accentTint: Color? = null,
        accentAlpha: Float = 0.28f
    ): Brush {
        return if (accentTint != null) {
            Brush.linearGradient(
                colors = listOf(
                    accentTint.copy(alpha = if (c.isDark) accentAlpha + 0.14f else accentAlpha + 0.08f),
                    c.glassRimTop.copy(alpha = if (c.isDark) 0.26f else 0.72f),
                    c.glassRimBottom.copy(alpha = if (c.isDark) 0.18f else 0.42f),
                    accentTint.copy(alpha = if (c.isDark) accentAlpha * 0.55f else accentAlpha * 0.40f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    c.glassRimTop,
                    c.glassRimTop.copy(alpha = c.glassRimTop.alpha * 0.36f),
                    c.glassRimBottom
                )
            )
        }
    }

    @Composable
    fun border(
        c: QoreColors = QoreTheme.colors,
        width: Dp = 1.dp,
        accentTint: Color? = null
    ): BorderStroke = BorderStroke(width, rimBrush(c, accentTint))

    @Composable
    fun sheenBrush(c: QoreColors = QoreTheme.colors): Brush = Brush.linearGradient(
        colors = listOf(
            c.glassSheen,
            Color.Transparent,
            c.glassSheen.copy(alpha = c.glassSheen.alpha * 0.30f)
        ),
        start = Offset(0f, 0f),
        end = Offset(640f, 440f)
    )

    @Composable
    fun topSpecularBrush(c: QoreColors = QoreTheme.colors): Brush = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = if (c.isDark) 0.10f else 0.42f),
            0.14f to Color.White.copy(alpha = if (c.isDark) 0.03f else 0.10f),
            0.35f to Color.Transparent,
            1f to Color.Transparent
        )
    )
}

/**
 * Reusable Frozen Glass card surface with soft ambient elevation, translucent frosted fill,
 * subtle diagonal ice sheen, and crisp top-to-bottom beveled rim highlight.
 */
@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    borderWidth: Dp = 1.dp,
    elevation: Dp = 8.dp,
    elevated: Boolean = false,
    accentTint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val c = QoreTheme.colors
    val shadowColor = if (c.isDark) {
        Color.Black.copy(alpha = 0.46f)
    } else {
        Color(0xFF334155).copy(alpha = 0.10f)
    }

    Surface(
        color = Color.Transparent,
        shape = shape,
        border = FrostedGlass.border(c = c, width = borderWidth, accentTint = accentTint),
        modifier = modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = shadowColor,
            spotColor = shadowColor
        )
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(FrostedGlass.fillBrush(c = c, elevated = elevated))
                .background(FrostedGlass.sheenBrush(c = c))
                .background(FrostedGlass.topSpecularBrush(c = c))
        ) {
            content()
        }
    }
}

/**
 * Modifier for applying a Frozen Glass translucent fill + subtle specular sheen onto an existing
 * clipped container or Surface child without introducing extra nesting.
 */
@Composable
fun Modifier.frostedGlassFill(
    elevated: Boolean = false
): Modifier {
    val c = QoreTheme.colors
    return this
        .background(FrostedGlass.fillBrush(c = c, elevated = elevated))
        .background(FrostedGlass.sheenBrush(c = c))
        .background(FrostedGlass.topSpecularBrush(c = c))
}

/**
 * Soft diffused arctic mist backdrop drawn behind top headers and cards so Frozen Glass
 * panels visibly float over cool blurred light without any neon/purple aurora gradients.
 */
@Composable
fun FrostedAmbientBackdrop(
    modifier: Modifier = Modifier,
    height: Dp = 260.dp
) {
    val c = QoreTheme.colors
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(
            radius = 72.dp,
            edgeTreatment = BlurredEdgeTreatment.Unbounded
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(blurModifier)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val w = size.width
            val h = size.height

            // Soft cool slate-blue upper left frost cloud
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.72f else 0.85f),
                        0.55f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.30f else 0.36f),
                        1f to Color.Transparent
                    ),
                    center = Offset(w * 0.14f, h * 0.14f),
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = Offset(w * 0.14f, h * 0.14f)
            )

            // Crisp glacial mist cloud upper right
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to c.ambientFrostB.copy(alpha = if (c.isDark) 0.62f else 0.78f),
                        0.55f to c.ambientFrostB.copy(alpha = if (c.isDark) 0.25f else 0.32f),
                        1f to Color.Transparent
                    ),
                    center = Offset(w * 0.88f, h * 0.24f),
                    radius = w * 0.56f
                ),
                radius = w * 0.56f,
                center = Offset(w * 0.88f, h * 0.24f)
            )

            // Subtle mineral teal depth mid-center so glass surfaces refract cool light
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to c.ambientFrostC.copy(alpha = if (c.isDark) 0.42f else 0.50f),
                        0.55f to c.ambientFrostC.copy(alpha = if (c.isDark) 0.16f else 0.20f),
                        1f to Color.Transparent
                    ),
                    center = Offset(w * 0.48f, h * 0.54f),
                    radius = w * 0.54f
                ),
                radius = w * 0.54f,
                center = Offset(w * 0.48f, h * 0.54f)
            )

            // Soft feathered lower-right mist so deeper scroll cards still float on frosted light
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.36f else 0.45f),
                        0.60f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.12f else 0.15f),
                        1f to Color.Transparent
                    ),
                    center = Offset(w * 0.78f, h * 0.78f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(w * 0.78f, h * 0.78f)
            )
        }
    }
}
