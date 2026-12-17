package com.youssef.chouf

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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

    /**
     * Whether the backdrop effects run at all.
     *
     * Off is a real state, not a test trick: the blur needs Android 12 and the lens Android 13, and
     * the JVM renderer the screenshots use cannot compile the lens shader either. With it off the
     * surface is a solid fill - legible, honest, and what an older phone shows.
     */
    val EffectsEnabled = androidx.compose.runtime.staticCompositionLocalOf { effectsSupported() }

    /**
     * Whether this device can do the backdrop effects at all.
     *
     * The blur is a platform RenderEffect and needs Android 12. The lens is a RuntimeShader, which
     * needs Android 13 and a graphics driver whose shader compiler accepts the library's SkSL - and
     * a driver that refuses it throws at draw time, which is not something a screen can catch. That
     * is why the lens is not used here: the blur and the vibrancy give the material without a
     * shader whose compilation we cannot test on his phone from here.
     */
    fun effectsSupported(): Boolean = android.os.Build.VERSION.SDK_INT >= 31

    /** The fill used when the effects are off: opaque enough to read without any blur. */
    @Composable
    fun solidTint(): Color = if (isSystemInDarkTheme()) Color(0xF21C1C1E) else Color(0xF2FFFFFF)

    /** The tint a bar carries over the content behind it. */
    @Composable
    fun tint(): Color = if (isSystemInDarkTheme()) Color(0x521E1E22) else Color(0x47FFFFFF)

    /**
     * The chosen tab's pill: the study's neutral grey, with the label and the mark carrying the
     * accent. A tinted pill was the louder read and the wrong one.
     */
    @Composable
    fun selectedPill(): Color = if (isSystemInDarkTheme()) Color(0xFF41434B) else Color(0xFFE2E8F1)
}

/**
 * Draws the backdrop under this surface and applies the effects in the order the library requires:
 * colour first, then blur, then the lens.
 */
fun Modifier.glassSurface(
    backdrop: com.kyant.backdrop.Backdrop,
    shape: Shape,
    effects: Boolean = true,
    blurRadius: Dp = 20.dp,
    lensRadius: Dp = 12.dp,
    lensDepth: Dp = 24.dp,
    surface: DrawScope.() -> Unit
): Modifier = if (effects) {
    drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurRadius.toPx())
        },
        onDrawSurface = surface
    )
} else {
    // No sampling, no blur, no lens: the fill alone, which is the tier the older devices get.
    this
        .then(Modifier.clip(shape))
        .then(Modifier.drawBehind(surface))
}
