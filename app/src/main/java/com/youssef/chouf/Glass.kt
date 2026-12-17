package com.youssef.chouf

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy

/**
 * The glass on the chrome, and only on the chrome.
 *
 * Bars, buttons and sheets float over content and may sample it; cards, lists and the video itself
 * stay solid, and glass is never stacked on glass. The fill under the effect is not decoration: on
 * a device that cannot do a backdrop effect at all (the blur needs Android 12, the lens Android 13)
 * that fill is what keeps the labels legible, which is the honest fallback tier rather than a
 * pretend lens.
 */
object Glass {

    /** The tint a bar carries over the content behind it. */
    @Composable
    fun tint(): Color = if (isSystemInDarkTheme()) Color(0x521E1E22) else Color(0x47FFFFFF)

    /** The accent's low alpha, for the chosen tab's pill. */
    @Composable
    fun selectedPill(): Color =
        if (isSystemInDarkTheme()) Tokens.Red.copy(alpha = 0.24f) else Tokens.Red.copy(alpha = 0.16f)
}

/**
 * Draws the backdrop under this surface and applies the effects in the order the library requires:
 * colour first, then blur, then the lens.
 */
fun Modifier.glassSurface(
    backdrop: com.kyant.backdrop.Backdrop,
    shape: Shape,
    blurRadius: Dp = 20.dp,
    lensRadius: Dp = 12.dp,
    lensDepth: Dp = 24.dp,
    surface: DrawScope.() -> Unit
): Modifier = drawBackdrop(
    backdrop = backdrop,
    shape = { shape },
    effects = {
        vibrancy()
        blur(blurRadius.toPx())
        lens(lensRadius.toPx(), lensDepth.toPx())
    },
    onDrawSurface = surface
)
