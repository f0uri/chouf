# Sources

All links accessed **2026-12-03**. Apple's documentation is the authority for Apple-platform behavior. Independent implementations are studied for technique and prior art, not copied.

## Apple documentation

- [Liquid Glass overview](https://developer.apple.com/documentation/technologyoverviews/liquid-glass) — Apple's introduction to the material and adoption path.
- [Adopting Liquid Glass](https://developer.apple.com/documentation/technologyoverviews/adopting-liquid-glass) — controls, navigation, windows, icons, accessibility.
- [HIG — Materials](https://developer.apple.com/design/human-interface-guidelines/materials) — Liquid Glass vs. standard materials, regular/clear, legibility.
- [HIG — Color](https://developer.apple.com/design/human-interface-guidelines/color) — Liquid Glass color, tint, system colors, contrast.
- [HIG — Motion](https://developer.apple.com/design/human-interface-guidelines/motion) — purposeful motion, feedback, reduced motion.
- [HIG — App icons](https://developer.apple.com/design/human-interface-guidelines/app-icons) — layered icons, specular/refraction, filled shapes.
- [HIG — Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility) — Reduce Transparency, Increase Contrast, Reduce Motion.
- [Applying Liquid Glass to custom views](https://developer.apple.com/documentation/swiftui/applying-liquid-glass-to-custom-views) — `glassEffect`, containers, morph transitions.
- [SwiftUI `glassEffect`](https://developer.apple.com/documentation/swiftui/view/glasseffect%28_%3Ain%3A%29) — API reference.
- [SwiftUI `GlassEffectContainer`](https://developer.apple.com/documentation/swiftui/glasseffectcontainer) — grouping and sampling.
- [Apple Newsroom — A delightful and elegant new software design](https://www.apple.com/newsroom/2025/06/apple-introduces-a-delightful-and-elegant-new-software-design/) — launch framing, specular highlights, concentricity.

## WWDC sessions

- [WWDC25 219 — Meet Liquid Glass](https://developer.apple.com/videos/play/wwdc2025/219/) — lensing, material behavior, variants, tint, accessibility.
- [WWDC25 356 — Get to know the new design system](https://developer.apple.com/videos/play/wwdc2025/356/) — hierarchy, structure, concentricity, continuity.
- [WWDC25 323 — Build a SwiftUI app with the new design](https://developer.apple.com/videos/play/wwdc2025/323/) — app structure, toolbars, controls, custom glass.
- [WWDC25 310 — Build an AppKit app with the new design](https://developer.apple.com/videos/play/wwdc2025/310/) — macOS windows, toolbars, sidebar glass, containers.
- [WWDC25 284 — Build a UIKit app with the new design](https://developer.apple.com/videos/play/wwdc2025/284/) — tab bars, split views, presentations, custom glass.
- [WWDC25 220 — Say hello to the new look of app icons](https://developer.apple.com/videos/play/wwdc2025/220/) — layered icon design.
- [WWDC26 250 — Principles of great design](https://developer.apple.com/videos/play/wwdc2026/250/) — purpose, agency, responsibility, familiarity, flexibility, simplicity, craft, delight.
- [WWDC26 269 — What's new in SwiftUI](https://developer.apple.com/videos/play/wwdc2026/269/) — 2027 OS release refinements, user tint slider, resizable iPhone, toolbar overflow.

## Web platform references

- [MDN — `backdrop-filter`](https://developer.mozilla.org/en-US/docs/Web/CSS/backdrop-filter) — syntax, backdrop roots, browser support.
- [MDN — `prefers-reduced-transparency`](https://developer.mozilla.org/en-US/docs/Web/CSS/@media/prefers-reduced-transparency) — limited availability; use as progressive enhancement.
- [MDN — `prefers-reduced-motion`](https://developer.mozilla.org/en-US/docs/Web/CSS/@media/prefers-reduced-motion) — motion preference.
- [MDN — `prefers-contrast`](https://developer.mozilla.org/en-US/docs/Web/CSS/@media/prefers-contrast) — contrast preference.
- [WCAG 2.2 — Contrast (Minimum)](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html) — 4.5:1 and 3:1.
- [WCAG 2.2 — Target Size (Minimum)](https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html) — 24×24.
- [W3C — Filter Effects](https://drafts.fxtf.org/filter-effects-1/) — `feImage`, `feDisplacementMap`, filter regions.
- [Can I Use — `backdrop-filter`](https://caniuse.com/css-backdrop-filter) — current support.

## Android / Compose references

- [Android Developers — `Modifier`](https://developer.android.com/reference/kotlin/androidx/compose/ui/Modifier) — see `blur`; it blurs the element, not the backdrop.
- [Android Developers — `RenderEffect`](https://developer.android.com/reference/android/graphics/RenderEffect) — API 31+ blur/effect path.
- [Android Developers — `RuntimeShader`](https://developer.android.com/reference/android/graphics/RuntimeShader) — API 33+ AGSL shader path for a custom lens approximation.
- [Android Developers — `GraphicsLayer`](https://developer.android.com/reference/kotlin/androidx/compose/ui/graphics/layer/GraphicsLayer) — Compose layer capture.
- [Android Developers — Graphics layers in Compose](https://developer.android.com/develop/ui/compose/graphics/graphics-layer) — capture/record guidance.
- [Android Developers — Accessibility](https://developer.android.com/guide/topics/ui/accessibility) — semantics, TalkBack, touch targets.
- [Android Developers — Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3) — the standard component layer.
- [Haze — backdrop blur for Compose](https://github.com/chrisbanes/haze) — a backdrop-sampling library for Tier B.
- [Compose — `selectable`](https://developer.android.com/reference/kotlin/androidx/compose/foundation/selection/package-summary) — tab semantics that announce selection.

## Independent implementations and prior art

These are studied for technique. The demo's code is original; do not copy their code wholesale.

- [Hyalite — real refraction for the web](https://github.com/VII-Cae/hyalite--liquid-glass) — SDF lens maps, SVG displacement, bevel profiles, Chromium fallback.
- [Glasswork](https://github.com/kubai087/glasswork) — tunable CSS glass, rim refraction, adaptive tint, Safari/iOS notes.
- [nikdelvin/liquid-glass](https://github.com/nikdelvin/liquid-glass) — CSS/SVG recreation, chromatic aberration, Safari fallback.
- [Liquid Glass React](https://github.com/rdev/liquid-glass-react) — component approach and displacement filters.

## How to use this list

- For a claim about Apple behavior, cite the Apple documentation or WWDC session.
- For a web implementation detail, cite MDN, W3C, or a named independent implementation and say it is prior art.
- For a heuristic invented by this skill (glass budget, viewport percentage, timing defaults), label it **working heuristic** and explain the reasoning.
- If a source changes, update the claim before updating the link.
