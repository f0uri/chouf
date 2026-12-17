# Design Language

This reference decides **where** glass belongs and **how** it is composed. If a rule here conflicts with a product constraint, name the trade-off; do not quietly break the layer model.

## The layer map

Sort every element into one of four layers before choosing a material.

| Layer | Examples | Glass? |
| --- | --- | --- |
| **Content** | Cards, tables, lists, text, images, charts, forms | No. Use standard materials, fills, or plain surfaces. |
| **Navigation** | Tab bars, toolbars, sidebars, inspectors, search fields | Yes, the primary use case. |
| **Transient controls** | Menus, popovers, action sheets, half sheets, players, control clusters | Yes, when they float over content. |
| **Decoration** | Backgrounds, borders, dividers, marketing flourishes | No. Decoration is not a functional layer. |

A view can have one floating navigation layer. It can have transient controls above that. It should not have a third glass layer.

## Regular vs. clear

Liquid Glass has two variants. They are not interchangeable, and they should never be mixed in one view.

**Regular** is the default. It blurs, adjusts luminosity, and adapts to the backdrop so text stays legible. It works at any size, over any content, and anything can sit on top of it. Use it for almost everything: toolbars, tab bars, sidebars, menus, sheets, alerts, popovers.

**Clear** is highly translucent. It preserves the richness of media underneath, but it has no adaptive legibility of its own. It needs a **dimming layer** to darken the content behind it, and it only works when all three conditions are true:

1. The element sits over media-rich content (photos, video, immersive imagery).
2. The content layer is not harmed by adding a dimming layer.
3. The content on top of the glass is bold and bright enough to read.

If any condition fails, use regular. Never mix regular and clear in the same view. *(Apple-documented)*

## Never glass on glass

**Never glass on glass.** Stacking glass on glass makes the interface feel cluttered and destroys the depth model. It also breaks rendering: glass samples the content behind it, but it cannot correctly sample another piece of glass.

When an element must sit on top of glass, use:

- A fill or a tint that is part of the same material.
- Transparency and vibrancy for labels and symbols.
- A thin overlay that reads as part of the glass surface, not as a second pane.

This applies to menus on toolbars, badges on tab bars, controls inside a glass sheet, and nested cards. If you are about to nest a glass surface, stop and flatten it. *(Apple-documented)*

A transient menu may overlap the navigation layer, but it must not create a second glass pane over it. If overlap is unavoidable, use a solid or elevated menu, or dim the navigation layer; do not stack two sampled materials.

## Tint

Tint is emphasis, not palette. Apple's tinting behaves like colored glass: a chosen color generates a range of tones mapped to the brightness of the content behind it, so the hue shifts without deviating too far from the intended color. *(Apple-documented)*

Rules:

- Tint the **background** of one **primary action** per view, such as Done, Pay, or Play.
- Status indicators may carry a meaningful color; that is not the same as decorating every control.
- Do not tint all controls. When everything is tinted, nothing stands out.
- Do not use a solid fill where a tinted glass would work; it breaks the material's transparency.
- If the app needs more color, put it in the content layer, not in the navigation layer.
- Symbols on glass can carry color when the color communicates meaning. Labels should stay monochrome by default.
- In a form or settings view, content actions are not glass by default. Primary emphasis comes from layout and weight; if a tint is used on the shell, keep it to one action.

## Geometry

Apple's hardware has a consistent bezel and corner language. The software echoes it. There are three shape types: *(Apple-documented)*

- **Fixed:** a constant corner radius. Use it for compact, dense desktop controls and for surfaces that must align to a grid.
- **Capsule:** a radius equal to half the height. Use it for touch-first controls, sliders, switches, tab bars, and prominent actions.
- **Concentric:** calculate the inner radius by subtracting the padding from the parent's radius. Use it for nested containers, cards inside sheets, buttons near window edges, and controls inside toolbars.

Concentricity is not just a radius formula. It is a relationship: radii, margins, and centers align so shapes nest comfortably. Views are mathematically centered when that is right, and subtly offset when optical balance demands it.

Practical checks:

- A button at the bottom of a sheet should share the sheet's corner center.
- A card inside a rounded container should not have a visually different curvature.
- A control near a device edge should align to the display's curve, not fight it.
- Avoid pinched or flared corners. If a corner feels tense, the shape probably needs to be concentric.
- On touch-first layouts, use capsules with enough margin near the screen edge.
- On dense desktop layouts, rounded rectangles preserve horizontal space; reserve capsules for standout actions.

## Thickness

Larger glass elements should read thicker, not just bigger. *(Apple-documented)* In practice, increase shadow spread/offset and lens strength modestly while keeping the specular rim thin.

Working heuristic: when an element is more than roughly twice the size of a small control in both dimensions, scale its shadow blur/offset by about 1.2–1.5× and its lens displacement by about 1.2–1.4×. Keep the rim at one or two pixels; scaling it turns the edge into a gray band. If the platform has no lens (for example, Compose without a backdrop path), convey thickness with shadow and rim only. Do not fake refraction with a painted gradient.

## Grouping

Hierarchy comes from layout and grouping, not from extra borders and backgrounds. *(Apple-documented)*

- Group actions that are related or affect the same part of the interface.
- Keep groups consistent across screens and platforms.
- Do not group symbols with text in the same glass container; they can read as one button.
- Primary actions stay separate and may be tinted.
- If a bar is crowded, remove something or move secondary actions into a menu. Do not shrink the glass until it is unreadable.
- Use fixed spacers to separate groups; use flexible spacers only when you want the group to share a background.

## Navigation

Navigation is the clearest home for Liquid Glass because it is persistent and must float above content.

**Tab bars.** On iPhone, the tab bar floats above content and can minimize on scroll. The search tab lives in its own section at the trailing end. An accessory view can sit above the bar, then become inline when the bar minimizes. *(Apple-documented)*

**Sidebars and inspectors.** On iPad and Mac, sidebars float above content; inspectors sit edge-to-edge alongside it. Content can extend beneath a sidebar with a background extension effect that mirrors and blurs the adjacent content without covering it. *(Apple-documented)*

**Toolbars.** Group items by function. A primary action stays separate. Use standard icons for common actions, and always provide an accessibility label. Hide the entire toolbar item when hiding, not just its content. *(Apple-documented)*

**Search.** Search belongs where the platform expects it: bottom on iPhone, top-trailing on iPad and Mac, or a dedicated search tab in a multi-tab app. Do not invent a new position for visual novelty. *(Apple-documented)*

## Scroll edge

A **scroll edge effect** separates floating UI from scrolling content. It is not a decorative overlay and it does not block content; it clarifies where the UI and content meet. *(Apple-documented)*

There are two styles:

- **Soft:** a gradual fade and blur. The default, best for most iOS and iPadOS cases and for interactive glass controls.
- **Hard:** a stronger, more opaque boundary. Best for macOS, pinned table headers, text-heavy controls, or cases that need extra separation.

Rules:

- Use one style per view. Do not mix or stack them.
- Do not use a scroll edge effect where there is no floating UI; it is not a vignette.
- In split views, each pane can have its own effect, but keep their heights aligned.
- Use a hard style when pinned accessory views need a clear boundary from scrolling content.
- Keep the effect tied to the actual overlap; it should appear and disappear as content moves, not as a permanent decoration.

## Sheets, menus, and modality

- Half sheets are inset from the display edge so content can peek through from beneath. When a half sheet expands to full height, it becomes more opaque and anchors to the edge. *(Apple-documented)*
- Menus, popovers, and action sheets originate from the control that triggered them. An action sheet should be anchored to its source, not always slide up from the bottom. *(Apple-documented)*
- Use a dimming layer to signal modality when a task interrupts the main flow. When a task happens in parallel, let the glass create separation without a heavy scrim.
- When focus moves deeper, the material can become more opaque and grow slightly; when focus returns, it recedes. *(Apple-documented)*
- Check content near the rounded corners of sheets; the increased radius can clip controls that were positioned for a rectangular sheet.
- Remove custom sheet and popover backgrounds that interfere with the system material.

## Icons and typography

- Prefer monochrome symbols in toolbars and navigation. Color should communicate meaning, not decoration. *(Apple-documented)*
- Use standard glyphs for common actions. If there is no clear shorthand, use a text label.
- Do not repeat or tweak icons for closely related actions; introduce the group with one symbol and let text do the rest.
- Use title-style capitalization for section headers; lists and forms now optimize for legibility rather than all-caps.
- Keep labels concise. Glass is not a license for verbose chrome.
- Typography should feel like the same "music key" as the material: clear, calm, and confident, not competing with the backdrop.

## Platform translation

| Principle | Web | SwiftUI | Design tool |
| --- | --- | --- | --- |
| **Lensing** | SVG displacement map through `backdrop-filter: url(#id)`; fallback to blur + rim. | `.glassEffect()` with a shape; the system renders the optics. | Use a refraction/lens plugin if available; otherwise compose edge highlights and a blurred backdrop, and label it a study. |
| **Specular rim** | Inset `box-shadow` highlights plus a hairline border; optional gradient stroke. | Provided by the system material. | Inner shadow + gradient stroke; keep it one or two pixels. |
| **Adaptive shadow** | Sample backdrop luminance and adjust shadow opacity/ink. | System behavior. | Create light/dark variants and a "busy backdrop" variant. |
| **Tint** | `background: rgb(... / alpha)` with a tint mapped to sampled luminance. | `.tint(color)` on the glass effect. | Stained-glass color tokens with light/dark variants. |
| **Geometry** | `border-radius`, `corner-shape`, nested radii calculated from padding. | `ConcentricRectangle`, `.containerConcentric`, `Capsule`. | Shared radius tokens; nest with padding math. |
| **Motion** | CSS transitions/WAAPI on transform and opacity; no animated `backdrop-filter`. | Springs, `withAnimation`, `glassEffectTransition`. | Smart Animate or prototype transitions; storyboard the verbs. |
| **Accessibility** | `prefers-reduced-transparency`, `prefers-contrast`, `prefers-reduced-motion`. | System settings; test Reduce Transparency, Increase Contrast, Reduce Motion. | Variants for reduced transparency and increased contrast; annotate motion. |

## Portable application

**Dashboard.** Glass on global navigation, the filter bar, and a command palette. Never on data cards, tables, or charts. Data legibility wins over material. If the dashboard is mostly numbers on a flat background, skip the glass entirely. If the named surfaces do not exist (for example, a settings form with only a bottom bar), use the navigation layer only; do not invent a filter bar or command palette to satisfy the example.

**Marketing page.** Glass on a floating nav or a single CTA over photography or video. Never on content sections, pricing tables, or long copy. Always ship the blur + rim fallback, and make sure the CTA still reads on a slow connection and a low-end phone.

**Static or print design.** Use Light, Layer, and Liquid as composition rules: edge light, depth order, and a motion storyboard. Do not fake refraction without a backdrop; use it as a material study, not a texture. A poster can reference the material through light and layering without pretending to be an interactive surface.

**Design critique.** Run the seven-criteria audit in [audit-checklist.md](audit-checklist.md). Propose removals before additions. Cite the rule and the evidence. If the design uses glass as a theme, say so and show what the hierarchy would look like without it.

## Anti-patterns

- **Glass cards.** A content card with blur and a white border. This is glassmorphism, not Liquid Glass, and it breaks the layer model.
- **Glass on glass.** A menu on a toolbar, a badge on a tab bar, a card on a sheet. Flatten it.
- **Rainbow tints.** Every control tinted a different color. Nothing stands out; the interface becomes noise.
- **Blur without a rim.** A translucent rectangle with no lensing, no specular edge, and no adaptive shadow. It reads as frosted plastic.
- **Nested shadows.** Multiple drop shadows stacked to fake depth. One shadow, adapted to the backdrop, is enough.
- **A white 1px border as the only edge.** The rim should carry light and thickness, not just outline the box.
- **Permanent scroll edge effects.** A gradient that never changes with scroll. The effect exists to clarify an overlap; if there is no overlap, remove it.
- **Flat backdrops.** Glass over a solid color has nothing to lens. Use a standard material or a plain surface.
- **Motion as decoration.** Endless floating, wobbling, or bouncing. The material should respond, not perform.

## Sources

- [Apple HIG — Materials](https://developer.apple.com/design/human-interface-guidelines/materials)
- [Apple HIG — Color](https://developer.apple.com/design/human-interface-guidelines/color)
- [Apple — Adopting Liquid Glass](https://developer.apple.com/documentation/technologyoverviews/adopting-liquid-glass)
- [Apple — Applying Liquid Glass to custom views](https://developer.apple.com/documentation/swiftui/applying-liquid-glass-to-custom-views)
- [WWDC25 219 — Meet Liquid Glass](https://developer.apple.com/videos/play/wwdc2025/219/)
- [WWDC25 356 — Get to know the new design system](https://developer.apple.com/videos/play/wwdc2025/356/)
