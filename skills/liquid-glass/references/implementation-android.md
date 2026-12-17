# Android / Compose Implementation

**Reference guidance; not compiled in this repo; verify against the current SDK.** Android does not have a system Liquid Glass material. This file is the translation layer, not a claim that Compose can reproduce Apple's renderer.

The companion reference implementation is [android/LiquidGlass.kt](android/LiquidGlass.kt): a bar-sized `GraphicsLayer` capture, `RenderEffect` blur, and API 33+ AGSL lens with a Tier A fallback. It is an adapted production pattern, not a compiled sample and not Apple parity.

## The platform constraint

Compose's `Modifier.blur()` blurs the composable's **own content**, not the backdrop. There is no `backdrop-filter` equivalent in the platform UI toolkit. That means a literal port of the web recipe is impossible without a backdrop-sampling library or a platform capture path.

There are four honest tiers:

**Tier A — scrim + tint + rim (all API levels).**
A translucent fill, a scroll-edge scrim, a specular rim, a hairline border, and a shadow. No blur. Call it **frosted chrome**, not full Liquid Glass. Keep content from scrolling directly under the bar, or raise the scrim until it is legible. This is the minimum shippable tier.

**Tier B — real backdrop blur (API 31+ or a library).**
Use a backdrop-sampling library such as Haze, or an API 31+ `RenderEffect` capture, so the bar samples the content behind it. Add the Tier A rim, border, shadow, and tint. This is the closest honest approximation without writing a shader. *(Working heuristic)*

**Tier B+ — custom AGSL lens (API 33+).**
On top of Tier B, capture the **bar-sized** backdrop into a `GraphicsLayer`, blur it with `RenderEffect.createBlurEffect`, then run an AGSL `RuntimeShader` that samples the captured strip and bends it near the rim. This is real custom refraction, not a static gradient. It is still an approximation of Apple's renderer, not parity.

A production Compose app can implement this shape:

```kotlin
// Content side: record only the strip behind the bar.
Modifier
    .onGloballyPositioned { state.sourceBounds = it.boundsInRoot() }
    .drawWithContent {
        state.layer.record(IntSize(bar.width, bar.height)) {
            translate(source.left - bar.left, source.top - bar.top) {
                this@drawWithContent.drawContent()
            }
        }
        drawContent()
    }

// Bar side: frost the captured strip, then bend it with AGSL.
glassLayer.renderEffect = RenderEffect
    .createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
    .asComposeRenderEffect()

val shader = RuntimeShader(AGSL_SOURCE)
shader.setFloatUniform("size", width, height)
shader.setFloatUniform("radius", radiusPx)
shader.setFloatUniform("refraction", radiusPx * 0.16f)
// ... tint, fill, saturation, rim uniforms ...
composedLayer.renderEffect = RenderEffect
    .createRuntimeShaderEffect(shader, "content")
    .asComposeRenderEffect()
drawLayer(composedLayer)
```

Requirements and limits:

- `RenderEffect` blur is API 31+; `RuntimeShader` is API 33+. Below API 33, ship Tier B or Tier A.
- Capture only the bar-sized strip. A full-screen capture is a performance trap.
- The shader must have a content shader input (`RuntimeShader` with a `content` uniform) so it samples the captured backdrop. A shader that only paints a lens-shaped gradient is Tier C.
- Keep a Tier A fallback for shader compilation failure, reduced effects, high contrast, and unsupported devices.
- Handle premultiplied alpha in the shader; dividing by alpha avoids a gray cast on translucent panels.
- Profile on a device. Emulator frame stats are not a performance benchmark.
- One lensed bar is the budget. Do not add the shader to cards, lists, or full-page content.

*(Working heuristic: the technique is real, but the exact optics and performance are app-specific.)*

**Tier C — fake lens gradients.**
A painted "refraction" gradient on the bar. Do not. It is static, wrong under motion, and reads as a sticker. If you cannot blur or lens, ship Tier A/B and say so.

## Tokens

Starting values, to be tuned against the busiest content and measured. All numbers are **working heuristics**, not Apple values.

| Token | Light | Dark |
| --- | --- | --- |
| Bar fill (regular, untinted) | `#FFFFFF` @ 0.28 | `#1E1E22` @ 0.32 |
| Scroll-edge scrim | `#F7FBFF`, 0 → 0.88 over 32dp | `#07110E`, 0 → 0.92 over 32dp |
| Ink | `#17211D` | `#F1FAF5` |
| Rim, top / bottom | 1dp white 0.72 / 0.20 | 1dp white 0.38 / 0.10 |
| Hairline border | 1dp white 0.30 | 1dp white 0.16 |
| Outer shadow | `0 12 32` black 0.16, rising to 0.24 over content | black 0.42 → 0.52 |
| Selected pill | `primary` @ 0.16, 1dp white 0.20 inner rim | `primary` @ 0.24, 1dp white 0.14 |
| Blur (Tier B/B+) | 20dp, fixed | 20dp, fixed |
| Vibrancy overlay | `primary` @ 0.04–0.06 | `primary` @ 0.06–0.08 |

Android has no system backdrop material or one-line saturation boost equivalent to the web `saturate()` filter. A `ColorMatrix` saturation pass is possible, but it is not the same backdrop pipeline. The low-alpha primary overlay is a substitute, not the same optics. Say that in the design doc.

If the fill must exceed roughly **0.70 alpha** to make the text legible, stop calling it glass. Use a standard surface or a much stronger scrim. *(Working heuristic)*

## Geometry

- Bar: floating capsule, **64dp** tall, **12dp** horizontal inset, above the gesture inset. Radius = half the height (32dp).
- Selected pill: a capsule inside the bar; inner radius follows the parent minus the horizontal padding. Do not eyeball a second radius.
- Menus: **16dp** radius, anchored to the field. Keep Material 3 elevated menus unless Tier B blur is approved.
- Content: keep the existing Material 3 card/field shapes. The bar is the only new geometry.
- The bar is usually an app-shell component. Test every tab, not just the screen you started on.

## Motion

| Verb | Trigger | Duration | Spec | Reduced motion |
| --- | --- | --- | --- | --- |
| Press flex | touch down on a tab | **140 ms** | scale 0.97, radial glow at contact | instant brighten, no scale |
| Release gel | touch up | **260 ms** | spring, damping ~0.82, overshoot ≤ 1.01 | 100 ms linear return |
| Selected pill morph | tab change | **360 ms** | `cubic-bezier(0.32, 0.72, 0, 1)`; label/icon crossfade 160 ms | instant pill, 120 ms color crossfade |
| Pop menu | dropdown open | **300 ms** | scale 0.96 → 1 from the anchor, fade | fade in place, 120 ms |
| Scroll edge | content scrolls under the bar | **180 ms** | scrim follows scroll offset; never animate blur | instant |

Rules:

- One subtle morph is enough. Do not add merge, materialize, recede, or a bouncy icon scale just because the vocabulary exists.
- Animate transform and opacity. Never animate the blur radius, a capture, or a displacement map.
- System animator scale 0 means no elastic motion; state changes must still be clear.
- An infinite ambient background is content motion, but it still affects contrast and reduced-motion preferences. Freeze it by default, or gate it behind the reduced-effects toggle and never let it make text contrast non-stationary.

## Accessibility

- **Contrast:** 4.5:1 for 12sp labels, 3:1 for icons and the selected-pill boundary. Measure over the busiest content state, in light and dark, at the bottom-left and bottom-center of the screen.
- **Semantics:** use `Modifier.selectable(role = Role.Tab)` rather than `clickable`. Merge icon + label into one node and announce "More, tab, selected." `clickable` does not announce selection.
- **Targets:** at least **48dp**. The 64dp bar and 48dp menu rows pass; keep the whole tab clickable, not just the pill.
- **Type:** do not use 9sp tab labels. Raise to 12sp and let the bar grow to 72dp at large font scale, or allow ellipsis without clipping. Test font scale 1.0, 1.3, and 2.0.
- **Focus:** 2dp primary outline, 2dp offset, visible against the glass. Left-to-right D-pad/keyboard order. Back/Escape closes menus.
- **Reduced transparency / high contrast:** Android has no direct `prefers-reduced-transparency` or `prefers-contrast` equivalent. Provide an in-app **Reduce effects** toggle and a **High contrast** toggle, persisted. Reduce effects: 0.94 fill, no blur, solid 1dp border, reduced shadow. High contrast: 0.96 fill, 2dp border, full-opacity ink, bordered selected pill.
- **Color-only meaning:** selected state = pill + weight + semantics, not just the accent color.
- **TalkBack / keyboard:** every action reachable; labels on icon-only controls; decorative background not announced.
- **200% zoom / large display:** labels wrap; "Back up now," "Export CSV," and dropdown labels do not clip.

## Performance

- One blurred surface maximum on a phone. If the bar is the only glass, that is the budget.
- Do not blur a scrolling form or a list. Blur the fixed bar only; the content behind it can scroll, but the blur region is fixed.
- Tier B capture/sampling has a cost; profile on a low-end device, not the emulator.
- Pause sampling when the screen is not visible or the bar is not moving.
- The web "4 lenses" cap does not transfer. Android can have **one** custom shader lens surface at most; one blur plus one AGSL pass is already a substantial cost.

## Palette and theme

- Use one accent for the selected pill and the vibrancy overlay. Do not tint every control.
- With multiple palettes (or Material You), validate each palette's contrast; a color that passes in one theme can fail in another.
- Keep the bar's tone stable across light/dark if it is a large element. Small controls may flip; a full-width bar should not flicker between tones while scrolling.
- If the app already has a "glass" theme, remove glass from content surfaces first. Content cards, fields, and status messages become solid or near-solid. Then add one functional glass bar.

## "Clear" is not a generic theme variant

Apple's Clear is a specific Liquid Glass variant: highly translucent, only over media-rich content, with a dimming layer, and bold/bright content above it. It is **not** a synonym for "lower fill alpha."

If an app exposes a user preference called "Clear":

- Treat it as a **thin glass** appearance variant, not Apple's Clear.
- Validate contrast on every screen, including text-heavy settings and forms.
- Do not offer it as a generic theme on content-heavy screens without additional dimming and a warning.
- Keep the description honest: "thin and highly transparent; best over photos, charts, or colourful content" is fine. "Apple Clear" is not.

A production app can let people choose a thin style; that is a product choice. It should not be described as Apple's Clear variant unless all three Clear conditions are actually met.

## Existing whole-app glass themes

Some apps apply translucency to a full-page panel and to content cards. That is a **theme surface**, not the functional glass layer:

- The one true functional layer is still the floating navigation/control surface.
- A full-page panel and translucent cards do not count as additional "glass layers" in the budget, but they do carry legibility and performance cost. Keep them near-opaque (roughly ≥ 0.90 for dense text) or make them solid.
- Do not add the backdrop-capture shader to cards or lists. Capture and shader cost belongs to the fixed bar only.
- If the product deliberately wants a whole-app glass theme, say so. It is a stylistic theme, not Apple's layer model and not parity.
- The migration path is still: remove glass from content first, then add one functional glass surface.

## Migration sequence

0. **Confirm the decision.** If the project's spec, brand system, or prior design decision explicitly rejects Liquid Glass, stop and confirm before changing the shell. A platform gap is not permission to reverse a product decision.
1. **Remove first.** Strip translucent alpha from content surfaces; use solid `surfaceContainer` (or ≥ 0.92) for cards, fields, and messages. This fixes legibility before adding anything.
2. **Build one surface.** A single `GlassBar` composable/token set: fill, scrim, rim, border, shadow, and a `blurAvailable` flag. No per-screen glass.
3. **Restructure the shell.** Let content draw behind the floating bar; add bottom content padding so the last item clears it; keep FAB clearance.
4. **Motion and semantics.** Press flex/release gel, selected-pill morph, `selectable(role = Tab)`, 12sp labels.
5. **Menus.** Keep Material 3 unless Tier B blur is approved. If a menu must overlap the nav bar, use a solid/elevated menu or dim the nav; do not stack two glass surfaces.
6. **Accessibility toggles.** Add Reduce effects and High contrast to the appearance screen and persist them.
7. **Freeze the background.** Static gradient by default; gate ambient motion behind reduced effects and animator scale.
8. **Verify and document.** Screenshots of every tab, measured ratios, device/API list, glass budget checklist, and audit score.

## When the named surfaces do not exist

The skill's dashboard example names a filter bar and a command palette. A settings form has neither. That is fine:

- The settings form is **content**. It gets no glass.
- The only persistent glass is the app-shell navigation bar.
- Do not invent a filter bar or command palette to satisfy an example.
- Transient menus may use glass only if Tier B blur ships; otherwise keep Material 3 menus.
- If a menu can overlap the nav bar, avoid stacking. Use a solid menu or dim the nav.

## What Android cannot honestly claim

- Apple's exact renderer, material parameters, or pixel parity.
- The system's per-layer adaptive material and framework-level behavior.
- Specular highlights that respond to device motion and ambient light.
- A framework-provided "Liquid Glass" material.
- That a custom shader is the same material rather than an approximation.

What Android **can** claim with a custom path:

- A coherent functional layer, one accent, a legible bar.
- A real backdrop blur on API 31+.
- An API 33+ AGSL lens approximation of edge refraction.
- A specular rim, a scroll edge, 48dp targets, reduced-effects/high-contrast toggles, and a measured contrast report.

That is the honest ceiling. Do not market the custom shader as Apple parity.

## Validation note

This reference was exercised against a production Compose app on an API 35 emulator:

- A `GraphicsLayer` captured the bar-sized strip; `RenderEffect` blurred it; an AGSL `RuntimeShader` bent it near the rim. The bar rendered with the custom lens.
- Regular/Clear styles, Reduce effects, and High contrast toggles changed the surface without crashing; the app's unit tests passed.
- The app's full-page translucent panel and translucent cards were treated as a theme surface, not as additional functional glass layers.
- Emulator frame stats were poor for both the shader path and the Tier A fallback (about 91% janky, 50th percentile ~77–85 ms). That is an emulator limitation, not a performance verdict. Do not use emulator frame stats for sign-off; profile on a real device.
- The app's Clear style was available on a text-heavy settings screen. It is a thin theme variant, not Apple's Clear; the naming caveat above applies.

The app is a test bed, not a claim of Apple parity.

## Sources

- [Android Developers — `Modifier`](https://developer.android.com/reference/kotlin/androidx/compose/ui/Modifier) (see `blur`)
- [Android Developers — `RenderEffect`](https://developer.android.com/reference/android/graphics/RenderEffect)
- [Android Developers — `RuntimeShader`](https://developer.android.com/reference/android/graphics/RuntimeShader)
- [Android Developers — `GraphicsLayer`](https://developer.android.com/reference/kotlin/androidx/compose/ui/graphics/layer/GraphicsLayer)
- [Android Developers — Graphics layers in Compose](https://developer.android.com/develop/ui/compose/graphics/graphics-layer)
- [Android Developers — Accessibility](https://developer.android.com/guide/topics/ui/accessibility)
- [Android Developers — Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3)
- [Haze — backdrop blur for Compose](https://github.com/chrisbanes/haze)
- [Compose — `selectable`](https://developer.android.com/reference/kotlin/androidx/compose/foundation/selection/package-summary)
