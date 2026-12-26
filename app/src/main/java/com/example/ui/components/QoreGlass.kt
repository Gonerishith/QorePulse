package com.example.ui.components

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.QoreColors
import com.example.ui.theme.QoreTheme

/**
 * Shared Frozen Glass (frosted matte arctic glass) styling helpers.
 * Uses pure Skia vector gradients and crisp beveled rims without expensive RenderEffect blur
 * or custom-tinted RenderNode shadow passes so typography, iconography, and first-frame sync
 * stay snappy across API 26–37 and software-rendered emulators.
 */
object FrostedGlass {

    @Composable
    fun fillBrush(
        c: QoreColors = QoreTheme.colors,
        elevated: Boolean = false
    ): Brush = remember(c.glassFillTop, c.glassFillBottom, c.isDark, elevated) {
        val boost = if (elevated) 0.08f else 0f
        val topAlpha = (c.glassFillTop.alpha + boost).coerceAtMost(0.96f)
        val bottomAlpha = (c.glassFillBottom.alpha + boost).coerceAtMost(0.93f)
        val specularTop = lerp(
            c.glassFillTop.copy(alpha = topAlpha),
            Color.White.copy(alpha = topAlpha),
            if (c.isDark) 0.08f else 0.34f
        )
        val upperMid = lerp(
            c.glassFillTop.copy(alpha = topAlpha),
            c.glassFillBottom.copy(alpha = bottomAlpha),
            0.22f
        )
        Brush.verticalGradient(
            colorStops = arrayOf(
                0f to specularTop,
                0.16f to upperMid,
                1f to c.glassFillBottom.copy(alpha = bottomAlpha)
            )
        )
    }

    @Composable
    fun rimBrush(
        c: QoreColors = QoreTheme.colors,
        accentTint: Color? = null,
        accentAlpha: Float = 0.28f
    ): Brush = remember(c.glassRimTop, c.glassRimBottom, c.isDark, accentTint, accentAlpha) {
        if (accentTint != null) {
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
                    c.glassRimTop.copy(alpha = c.glassRimTop.alpha * 0.42f),
                    c.glassRimBottom.copy(
                        alpha = (c.glassRimBottom.alpha + if (c.isDark) 0.04f else 0.12f).coerceAtMost(1f)
                    )
                )
            )
        }
    }

    @Composable
    fun border(
        c: QoreColors = QoreTheme.colors,
        width: Dp = 1.dp,
        accentTint: Color? = null
    ): BorderStroke {
        val brush = rimBrush(c, accentTint)
        return remember(width, brush) { BorderStroke(width, brush) }
    }

    @Composable
    fun sheenBrush(c: QoreColors = QoreTheme.colors): Brush = remember(c.glassSheen) {
        Brush.linearGradient(
            colors = listOf(
                c.glassSheen,
                Color.Transparent,
                c.glassSheen.copy(alpha = c.glassSheen.alpha * 0.30f)
            ),
            start = Offset(0f, 0f),
            end = Offset(640f, 440f)
        )
    }
}

/**
 * Reusable Frozen Glass card surface with translucent frosted fill, built-in top specular
 * highlight, subtle diagonal ice sheen, and crisp beveled rim highlight.
 */
@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    borderWidth: Dp = 1.dp,
    @Suppress("UNUSED_PARAMETER") elevation: Dp = 8.dp,
    elevated: Boolean = false,
    accentTint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val c = QoreTheme.colors

    Surface(
        color = Color.Transparent,
        shape = shape,
        border = FrostedGlass.border(c = c, width = borderWidth, accentTint = accentTint),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                .background(FrostedGlass.fillBrush(c = c, elevated = elevated))
                .background(FrostedGlass.sheenBrush(c = c))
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
}

/**
 * Soft diffused arctic mist backdrop drawn behind top headers and cards so Frozen Glass
 * panels visibly float over cool diffused light without any expensive unbounded GPU blur
 * passes that can stall RenderThread and trigger SurfaceSyncGroup timeouts.
 */
@Composable
fun FrostedAmbientBackdrop(
    modifier: Modifier = Modifier,
    height: Dp = 260.dp
) {
    val c = QoreTheme.colors

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val w = size.width
        val h = size.height

        // Soft cool slate-blue upper left frost cloud
        val rA = w * 0.78f
        val cA = Offset(w * 0.14f, h * 0.12f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.56f else 0.68f),
                    0.28f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.38f else 0.46f),
                    0.55f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.18f else 0.22f),
                    0.80f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.06f else 0.08f),
                    1f to Color.Transparent
                ),
                center = cA,
                radius = rA
            ),
            radius = rA,
            center = cA
        )

        // Crisp glacial mist cloud upper right
        val rB = w * 0.72f
        val cB = Offset(w * 0.88f, h * 0.22f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to c.ambientFrostB.copy(alpha = if (c.isDark) 0.48f else 0.62f),
                    0.28f to c.ambientFrostB.copy(alpha = if (c.isDark) 0.32f else 0.42f),
                    0.56f to c.ambientFrostB.copy(alpha = if (c.isDark) 0.14f else 0.18f),
                    0.82f to c.ambientFrostB.copy(alpha = if (c.isDark) 0.04f else 0.06f),
                    1f to Color.Transparent
                ),
                center = cB,
                radius = rB
            ),
            radius = rB,
            center = cB
        )

        // Subtle mineral teal depth mid-center so glass surfaces refract cool light
        val rC = w * 0.68f
        val cC = Offset(w * 0.48f, h * 0.54f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to c.ambientFrostC.copy(alpha = if (c.isDark) 0.32f else 0.38f),
                    0.32f to c.ambientFrostC.copy(alpha = if (c.isDark) 0.20f else 0.24f),
                    0.60f to c.ambientFrostC.copy(alpha = if (c.isDark) 0.08f else 0.10f),
                    1f to Color.Transparent
                ),
                center = cC,
                radius = rC
            ),
            radius = rC,
            center = cC
        )

        // Soft feathered lower-right mist so deeper scroll cards still float on frosted light
        val rD = w * 0.62f
        val cD = Offset(w * 0.78f, h * 0.78f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.28f else 0.35f),
                    0.35f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.16f else 0.20f),
                    0.66f to c.ambientFrostA.copy(alpha = if (c.isDark) 0.06f else 0.08f),
                    1f to Color.Transparent
                ),
                center = cD,
                radius = rD
            ),
            radius = rD,
            center = cD
        )
    }
}
