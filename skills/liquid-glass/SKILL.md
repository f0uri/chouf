---
name: liquid-glass
description: Design and implement Apple-inspired Liquid Glass interfaces. Use when asked for Liquid Glass, Apple glass, the iOS 26/27 look, a frosted or translucent interface, a depth or hierarchy refresh, or a review of a glass UI. Decides where glass belongs, specifies optics, geometry, and motion, and ships accessible web, SwiftUI, or Compose implementations.
---

# Liquid Glass

Liquid Glass is a functional material layer, not a finish. It bends light, responds to touch, and floats above content. If removing it would not clarify the hierarchy, it does not belong.

This is an independent educational skill, not affiliated with Apple. "Liquid Glass" is Apple's term, used descriptively. Rules marked **Apple-documented** come from Apple's Human Interface Guidelines and WWDC material. Rules marked **working heuristic** are synthesis from those sources. Full evidence lives in [sources.md](references/sources.md).

## When to use

Use Liquid Glass when the interface has a clear floating functional layer over rich content:

- Navigation and controls that float above a scrolling canvas: tab bars, toolbars, sidebars, inspectors, search fields.
- Transient overlays that belong to a control: menus, popovers, action sheets, half sheets, media controls.
- A media-rich surface where the content should remain visible through the control, such as a player over photography or video.
- One primary action that needs emphasis without adding a loud solid fill.
- A hierarchy refresh where content should dominate and chrome should recede.

The material works best when the backdrop changes as the user scrolls. It gives the control something to lens, tint, and adapt to.

## When not to use

Do not use Liquid Glass when:

- The element is content: cards, tables, lists, long text blocks, forms, images, or data visualizations.
- It would sit on top of another glass surface. Never glass on glass.
- The backdrop is a flat single color. Glass over flat color looks gray, not alive.
- The surface carries dense text or fine detail and cannot afford adaptive tint and blur.
- There is no distinct floating functional layer. Adding one just to use glass is decoration.
- The platform or device cannot render the optics and the fallback would be a plain translucent rectangle with no rim or lens.
- The user asked for "a glass theme" rather than a hierarchy problem being solved. Clarify the goal first.

## The three lenses

Every recommendation must survive all three. If one fails, the glass is wrong.

### Light

The material is optical, not a fill.

- **Lensing.** The rim bends the backdrop inward; the center stays clear. This is what separates Liquid Glass from a translucent rectangle. *(Apple-documented)*
- **Specular highlights.** A light source defines the silhouette. Highlights respond to geometry and, where available, device motion. *(Apple-documented)*
- **Adaptive shadow.** Shadow opacity rises over text and busy content, and falls over flat, light backgrounds. *(Apple-documented)*
- **Stained-glass tint.** A tint is a range of tones mapped to the brightness behind it, not a flat color overlay. *(Apple-documented)*
- **Thickness.** Larger glass elements read thicker: deeper shadow, stronger lensing, softer scattering. *(Apple-documented)*
- **Light/dark adaptation.** Small elements flip tone with the backdrop; large elements stay stable to avoid distracting transitions. *(Apple-documented)*

**Test:** squint at the element. Can you see a bright rim, a darker inner edge, and the backdrop bending near the edge? If it reads as a flat frosted rectangle, it is glassmorphism, not Liquid Glass.

### Layer

Glass is a functional layer above content.

- **Functional layer.** Glass belongs to navigation and controls that float above content, not to content itself. *(Apple-documented)*
- **Never glass on glass.** Stacking glass on glass muddies the hierarchy. Use fills, transparency, and vibrancy for elements on top of glass. *(Apple-documented)*
- **Regular is the default.** It adapts to any backdrop and any size. **Clear** is only for media-rich content, with a dimming layer, and bold, bright content above it. Never mix variants in one view. *(Apple-documented)*
- **Tint is emphasis.** Tint the background of one primary action or a meaningful status, not every control. *(Apple-documented)*
- **Concentric geometry.** Fixed, capsule, or concentric shapes; nested radii share a center. Controls nest into the curves of their container. *(Apple-documented)*
- **Group by function and frequency.** Related actions share a glass surface; unrelated actions get separation. *(Apple-documented)*

**Test:** remove the glass mentally. If the hierarchy does not collapse, the glass was decoration. If the content cards also look like glass, the layer boundary is broken.

### Liquid

Motion is material behavior, not generic animation.

- **Press flex.** On touch or pointer down, the material flexes, brightens, and glows from the contact point. *(Apple-documented)*
- **Release gel.** It returns with a subtle, elastic settle, not a cartoon bounce. *(Apple-documented)*
- **Merge and split.** Nearby glass shapes blend when they come within a spacing threshold and separate when they move apart. *(Apple-documented)*
- **Morph.** Controls shape-shift between states on a single floating plane; a menu opens from the control that owns it. *(Apple-documented)*
- **Materialize.** Elements appear by modulating lensing and light, not by fading a flat rectangle. *(Apple-documented)*
- **Pop from source.** Menus, sheets, and action sheets originate from the control that triggered them. *(Apple-documented)*
- **Recede.** When focus moves deeper, glass becomes more opaque and grows slightly; when focus returns, it recedes. *(Apple-documented)*
- **Scroll behavior.** Tab bars minimize, toolbars stay legible through a scroll edge effect, and content remains the star. *(Apple-documented)*

**Test:** cover the animation and ask what it explained. If the answer is "nothing", cut it. If reduced motion makes the state unclear, the motion was carrying meaning it should not carry alone.

## Workflow

Do not write code before Steps 0–4 are answered.

**Step 0 — Read the room.** Platform, audience, brand, existing design system, content type, performance constraints, accessibility requirements. State what must not change. If an existing spec, brand system, or prior decision explicitly rejects Liquid Glass, stop and confirm before changing it; the skill is not permission to reverse a product decision.

**Step 1 — Map the layers.** List content, navigation, transient controls, and decoration. Mark glass candidates. If there is no distinct floating functional layer, stop and say so.

**Step 2 — Choose the material.** For each candidate: none, regular, or clear; tint or no tint; shape; grouping. Record why. Regular is the default; clear must meet all three conditions in [design-language.md](references/design-language.md).

**Step 3 — Specify the optics.** Blur and saturation, lens behavior, rim light, shadow, tint mapping, light/dark adaptation, and thickness. Give implementable values, not adjectives.

**Step 4 — Specify the motion.** Use verbs: flex, merge, morph, materialize, pop, recede. Define trigger, duration, easing, and reduced-motion behavior. No infinite decorative motion.

**Step 5 — Implement.** Web: CSS first, SVG lens second, fallback always. SwiftUI: standard components first, `glassEffect` only for custom elements. Design tool: layer recipes and tokens.

**Step 6 — Verify.** WCAG 2.2 AA contrast, reduced transparency, increased contrast, reduced motion, fallback, performance, and the glass budget.

**Step 7 — Document.** Tokens, rationale, do/don't examples, measured contrast, and the conditions under which the glass should be removed.

## Glass budget

These are **working heuristics**, not Apple rules. They prevent the most common failure: glass everywhere.

1. At most one floating navigation layer per view.
2. At most two glass surfaces in a visual stack.
3. Never glass on glass.
4. No glass on content cards, tables, lists, or long text blocks.
5. At most one tinted primary action per view; status tints are the exception.
6. Glass should cover a minority of the viewport. If it covers more than roughly 15%, the hierarchy is probably inverted.
7. If removing the glass does not hurt hierarchy, remove it.
8. If the backdrop is flat, do not use glass; there is nothing to lens.
9. Count cost, not just area. A full-width bar can be under 15% of the viewport and still be the largest blur surface; cap the large surfaces and the number of visible layers.

## Portable application

The three lenses are platform-independent. Translate them, do not copy pixels.

| Target | Apply it like this |
| --- | --- |
| **Dashboard** | Glass on global navigation, the filter bar, and a command palette. Never on data cards, tables, or charts. Data legibility wins over material. |
| **Marketing page** | Glass on a floating nav or a single CTA over photography or video. Never on content sections, pricing tables, or long copy. Always ship the blur + rim fallback. |
| **Mobile app** | Standard navigation and controls first. Custom glass only for a floating control cluster, player, or transient overlay. Respect safe areas and concentric corners. |
| **Static or print design** | Use Light, Layer, and Liquid as composition rules: edge light, depth order, and a motion storyboard. Do not fake refraction without a backdrop; use it as a material study, not a texture. |
| **Design critique** | Run the seven-criteria audit in [audit-checklist.md](references/audit-checklist.md). Propose removals before additions. Cite the rule and the evidence. |

## Web quick rules

- **Tier 1 first.** Every browser gets blur, saturation, tint, inset rim light, outer shadow, and a hairline border. If that alone is not legible, fix the tint or the layout before adding a lens.
- **Tier 2 is progressive enhancement.** Chromium gets an SVG displacement lens (`feImage` + `feDisplacementMap`) through `backdrop-filter: url(#id)`. Safari and Firefox keep Tier 1.
- **Never animate `backdrop-filter`.** Animate transform and opacity of content and overlays. A moving lens is a performance trap.
- **Respect the user.** Handle `prefers-reduced-transparency`, `prefers-contrast`, and `prefers-reduced-motion`. Provide an in-page path that mirrors them.
- **Cap the cost.** Limit simultaneous lenses, debounce resize rebuilds, pause when the page is hidden, and never put a lens on a large scrolling surface.
- **Avoid backdrop-root traps.** `opacity`, `filter`, `mask`, `clip-path`, and `will-change` on an ancestor can cut the backdrop off. Keep glass close to the content it samples.
- **Ink is not pure black or white.** Use a vibrant tone that picks up the backdrop, and verify contrast over the busiest region, not the calm one.

Full recipe: [implementation-web.md](references/implementation-web.md).

## Apple quick rules

- **Standard components first.** `NavigationSplitView`, `TabView`, toolbars, sheets, and `.buttonStyle(.glass)` / `.glassProminent` already adopt the material.
- **Custom elements:** `.glassEffect(.regular.tint(...).interactive(), in: shape)`.
- **Group nearby effects:** `GlassEffectContainer(spacing:)` shares sampling and enables fluid morphs.
- **Morph and materialize:** `.glassEffectID(_:in:)` and `.glassEffectTransition(.matchedGeometry/.materialize)`.
- **Concentric geometry:** `ConcentricRectangle`, `.containerConcentric`, capsules for touch-first layouts.
- **Edge-to-edge:** `.backgroundExtensionEffect()`, `.scrollEdgeEffectStyle(_:for:)`, and safe areas.
- **Current as of December 2026.** The APIs are iOS 26+/macOS Tahoe 26+; the 2027 OS releases (iOS 27-era) refine the appearance and add a user tint slider. Verify against the current SDK before shipping.

Full map: [implementation-apple.md](references/implementation-apple.md).

## Android quick rules

- **No system material.** Android/Compose has no framework-provided Liquid Glass; `Modifier.blur` blurs the element's own content, not the backdrop. Do not fake a lens gradient.
- **Tier A first.** Scrim + tint + rim + border + shadow on all API levels. Call it frosted chrome, not full Liquid Glass.
- **Tier B with a backdrop path.** Haze-style sampling or an API 31+ `RenderEffect` capture; one blurred surface maximum.
- **Tier B+ is a custom AGSL lens (API 33+).** Capture the bar-sized strip into a `GraphicsLayer`, blur it with `RenderEffect`, then bend it with a `RuntimeShader`. This is real custom refraction, but still an approximation, not Apple parity. Fall back to Tier B/A below API 33 or when effects are reduced.
- **One functional layer.** The app-shell nav bar is the usual candidate. Content cards, forms, and fields stay solid or near-solid.
- **Accessibility is in-app.** There is no direct `prefers-reduced-transparency` / `prefers-contrast` equivalent; ship Reduce effects and High contrast toggles. Use `selectable(role = Role.Tab)`, 48dp targets, 12sp labels, and TalkBack labels.
- **No parity.** Android can honestly claim a coherent functional layer, a custom lens approximation, and measured contrast; it cannot claim Apple's exact renderer, framework-level adaptation, or device-motion highlights. A "Clear" theme is not Apple's Clear unless the three media/dimming/bold-content conditions are met.

Full map: [implementation-android.md](references/implementation-android.md).

## Verification

Before calling the work done:

- **Contrast:** WCAG 2.2 AA. 4.5:1 for body text, 3:1 for large text and UI boundaries. Measure over the busiest backdrop, in light and dark tone.
- **Focus and targets:** visible focus on every control; at least 24×24 CSS px, preferably 44×44.
- **Reduced transparency:** glass becomes frostier or opaque; text remains readable; layout does not shift.
- **Increased contrast:** text and boundaries become more solid; no reliance on a subtle rim.
- **Reduced motion:** no elastic overshoot, no press scale, no infinite motion; state changes remain clear.
- **Fallback:** with the lens disabled or unsupported, the interface is still legible and coherent.
- **Performance:** no long tasks during scroll; lens count capped; no animated `backdrop-filter`.
- **Glass budget:** every item passes; the remove-the-glass test still leaves a clear hierarchy.
- **Evidence:** record the measured ratios and the browser/device used.

## References

- [philosophy.md](references/philosophy.md) — why Liquid Glass exists, what it is made of, and what is documented vs. inferred.
- [design-language.md](references/design-language.md) — where glass belongs, variants, tint, geometry, navigation, and anti-patterns.
- [motion.md](references/motion.md) — flex, merge, morph, materialize, pop, recede, timing, and reduced motion.
- [implementation-web.md](references/implementation-web.md) — CSS fallback, SVG lens, performance, and accessibility media queries.
- [implementation-apple.md](references/implementation-apple.md) — SwiftUI API map, snippets, and version notes.
- [implementation-android.md](references/implementation-android.md) — Compose constraints, tiers, tokens, motion, and accessibility.
- [audit-checklist.md](references/audit-checklist.md) — the seven-criteria review and WCAG 2.2 AA checks.
- [sources.md](references/sources.md) — annotated evidence, links, and access dates.
