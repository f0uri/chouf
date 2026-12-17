// SPDX-License-Identifier: MIT
//
// Reference implementation for the liquid-glass skill; not compiled in this repo.
// Copy into your app (for example ui/liquidglass/LiquidGlass.kt) and adjust the package.
//
// Real-time liquid glass for Compose. Requires AndroidX Compose 1.7+.
// - Real capture, native blur, and AGSL refraction on API 33+.
// - Tier A frosted chrome on API < 33, Reduce effects, or shader failure.
//
// Usage:
//   1. val backdrop = rememberLiquidGlassBackdrop()
//   2. Content panel: Modifier.liquidGlassSource(backdrop)
//   3. Bar: Modifier.liquidGlassBarBackground(backdrop, renderer, style, radiusPx) {
//          drawFrostedFallback(style, radiusPx)
//      }
//   4. Let content scroll behind the bar; add bottom padding to scrollables.
//
// IMPORTANT: capture uses `layer.record(size) { ... }` (a DrawScope member), never
// `layer.record(density, layoutDirection, size, block)`. The four-argument call records an
// empty layer because it does not retarget the outer DrawScope's canvas.

package com.example.liquidglass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Immutable
data class LiquidGlassStyle(
    val dark: Boolean = false,
    val clear: Boolean = false,
    val highContrast: Boolean = false,
    val reduceEffects: Boolean = false,
    /** Palette accent used by the tint. */
    val tint: Color = Color(0xFF0F766E),
    /** Surface colour mixed over the backdrop. */
    val fill: Color = Color.White,
)

@Stable
class LiquidGlassBackdropState internal constructor(
    internal val strip: GraphicsLayer,
    internal val composed: GraphicsLayer,
) {
    var sourceBounds by mutableStateOf(Rect.Zero)
    var barBounds by mutableStateOf(Rect.Zero)
}

@Composable
fun rememberLiquidGlassBackdrop(): LiquidGlassBackdropState {
    val strip = rememberGraphicsLayer()
    val composed = rememberGraphicsLayer()
    return remember(strip, composed) { LiquidGlassBackdropState(strip, composed) }
}

fun Modifier.liquidGlassSource(state: LiquidGlassBackdropState?): Modifier {
    if (state == null) return this
    return this
        .onGloballyPositioned { state.sourceBounds = it.boundsInRoot() }
        .drawWithContent {
            val source = state.sourceBounds
            val bar = state.barBounds
            if (bar.width >= 1f && bar.height >= 1f && source.width >= 1f && source.height >= 1f) {
                val stripSize = IntSize(bar.width.roundToInt(), bar.height.roundToInt())
                // Two-argument member extension: retargets this DrawScope into the layer.
                state.strip.record(stripSize) {
                    translate(
                        left = source.left - bar.left,
                        top = source.top - bar.top,
                    ) {
                        this@drawWithContent.drawContent()
                    }
                }
            }
            drawContent()
        }
}

fun Modifier.liquidGlassBarBackground(
    backdrop: LiquidGlassBackdropState?,
    renderer: LiquidGlassRenderer,
    style: LiquidGlassStyle,
    cornerRadiusPx: Float,
    fallback: DrawScope.() -> Unit,
): Modifier = this
    .onGloballyPositioned { backdrop?.barBounds = it.boundsInRoot() }
    .drawBehind {
        val strip = backdrop?.strip
        val effect = if (
            backdrop != null &&
            strip != null &&
            !style.reduceEffects &&
            strip.size.width > 0f &&
            strip.size.height > 0f
        ) {
            renderer.createEffect(
                widthPx = size.width.roundToInt(),
                heightPx = size.height.roundToInt(),
                style = style,
                radiusPx = cornerRadiusPx,
            )
        } else {
            null
        }

        if (effect != null && strip != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val composed = backdrop.composed
            val drawn = runCatching {
                val blurPx = cornerRadiusPx * if (style.clear) 0.09f else 0.28f
                strip.renderEffect = RenderEffect.createBlurEffect(
                    blurPx,
                    blurPx,
                    android.graphics.Shader.TileMode.CLAMP,
                ).asComposeRenderEffect()
                composed.record(IntSize(size.width.roundToInt(), size.height.roundToInt())) {
                    drawLayer(strip)
                }
                composed.topLeft = IntOffset.Zero
                composed.renderEffect = effect.asComposeRenderEffect()
                drawLayer(composed)
            }.isSuccess
            if (drawn) return@drawBehind
        }

        fallback()
    }

fun DrawScope.drawFrostedFallback(style: LiquidGlassStyle, cornerRadiusPx: Float) {
    val fillAlpha = when {
        style.highContrast -> 0.96f
        style.reduceEffects -> 0.94f
        else -> 0.82f
    }
    val base = if (style.dark) Color(0xFF1E1E22) else Color.White
    drawRoundRect(
        color = base.copy(alpha = fillAlpha),
        cornerRadius = CornerRadius(cornerRadiusPx),
    )
    drawRoundRect(
        color = style.tint.copy(alpha = if (style.dark) 0.08f else 0.06f),
        cornerRadius = CornerRadius(cornerRadiusPx),
    )
    drawLine(
        color = Color.White.copy(alpha = if (style.dark) 0.45f else 0.8f),
        start = Offset(cornerRadiusPx, 1f),
        end = Offset(size.width - cornerRadiusPx, 1f),
        strokeWidth = 1.dp.toPx(),
    )
    drawLine(
        color = Color.Black.copy(alpha = if (style.dark) 0.35f else 0.08f),
        start = Offset(cornerRadiusPx, size.height - 1f),
        end = Offset(size.width - cornerRadiusPx, size.height - 1f),
        strokeWidth = 1.dp.toPx(),
    )
}

class LiquidGlassRenderer {
    private var shader: RuntimeShader? = null

    fun createEffect(
        widthPx: Int,
        heightPx: Int,
        style: LiquidGlassStyle,
        radiusPx: Float,
    ): RenderEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (widthPx <= 0 || heightPx <= 0) return null
        return try {
            createApi33Effect(widthPx, heightPx, style, radiusPx)
        } catch (t: Throwable) {
            android.util.Log.w("LiquidGlass", "Shader unavailable; using fallback", t)
            null
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun createApi33Effect(
        widthPx: Int,
        heightPx: Int,
        style: LiquidGlassStyle,
        radiusPx: Float,
    ): RenderEffect {
        val shader = shader ?: RuntimeShader(SHADER).also { shader = it }
        val fill = if (style.dark) Color(0xFF14171A) else style.fill
        shader.setFloatUniform("size", widthPx.toFloat(), heightPx.toFloat())
        shader.setFloatUniform("radius", radiusPx)
        shader.setFloatUniform("lensWidth", radiusPx * 0.62f)
        shader.setFloatUniform(
            "refraction",
            radiusPx * if (style.clear) 0.24f else 0.16f,
        )
        shader.setFloatUniform("saturation", if (style.highContrast) 1f else 1.30f)
        shader.setFloatUniform("tintColor", style.tint.red, style.tint.green, style.tint.blue)
        shader.setFloatUniform(
            "tintAmount",
            if (style.highContrast) 0.04f else if (style.clear) 0.06f else 0.10f,
        )
        shader.setFloatUniform("fillColor", fill.red, fill.green, fill.blue)
        shader.setFloatUniform(
            "fillAmount",
            when {
                style.highContrast -> if (style.dark) 0.55f else 0.50f
                style.clear -> if (style.dark) 0.10f else 0.14f
                else -> if (style.dark) 0.24f else 0.20f
            },
        )
        shader.setFloatUniform("rimColor", 1f, 1f, 1f)
        shader.setFloatUniform("rimStrength", if (style.dark) 0.50f else 0.80f)
        shader.setFloatUniform("edgeShade", if (style.dark) 0.88f else 0.985f)
        return RenderEffect.createRuntimeShaderEffect(shader, "content")
    }

    private companion object {
        const val SHADER = """
            uniform shader content;
            uniform float2 size;
            uniform float radius;
            uniform float lensWidth;
            uniform float refraction;
            uniform float saturation;
            uniform float3 tintColor;
            uniform float tintAmount;
            uniform float3 fillColor;
            uniform float fillAmount;
            uniform float3 rimColor;
            uniform float rimStrength;
            uniform float edgeShade;

            half4 main(float2 coord) {
                float2 halfSize = size * 0.5;
                float2 p = coord - halfSize;
                float2 q = abs(p) - (halfSize - float2(radius, radius));
                float dist = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
                float inside = -dist;
                float topness = 1.0 - clamp(coord.y / max(size.y, 1.0), 0.0, 1.0);

                float lens = 1.0 - smoothstep(0.0, lensWidth, inside);
                float2 n = normalize(p + float2(0.0001, 0.0001));
                float2 s = clamp(coord + n * lens * lens * refraction, float2(0.0), size);

                // Input shaders are premultiplied; undo that so a translucent panel
                // samples at its real luminance instead of turning grey.
                float4 src = content.eval(s);
                float3 c = src.rgb / max(src.a, 0.001);
                float luma = dot(c, float3(0.2126, 0.7152, 0.0722));
                c = mix(float3(luma, luma, luma), c, saturation);

                float depth = smoothstep(0.0, lensWidth * 1.3, inside);
                c *= mix(edgeShade, 1.0, depth);
                c = mix(c, tintColor, tintAmount);
                c = mix(c, fillColor, fillAmount);

                float rim = 1.0 - smoothstep(0.0, 2.6, abs(inside));
                c = mix(c, rimColor, rim * rimStrength * mix(0.30, 1.0, topness));

                float sheen = 1.0 - smoothstep(0.0, 0.30, coord.y / max(size.y, 1.0));
                c += sheen * 0.05;

                return half4(half3(clamp(c, 0.0, 1.0)), 1.0);
            }
        """
    }
}
