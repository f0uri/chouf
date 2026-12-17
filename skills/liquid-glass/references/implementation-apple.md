# Apple Implementation

**Reference snippets; not compiled in this repo; verify against the current SDK.** This is an API map, not a buildable sample app.

## Version note

Liquid Glass shipped with iOS 26, iPadOS 26, macOS Tahoe 26, watchOS 26, and tvOS 26. The 2027 OS releases (iOS 27-era) refine the appearance and add controls such as a user tint slider, inactive-window dimming, resizable iPhone windows, and toolbar overflow behavior. This reference is current as of **December 2026**. Check the current SwiftUI/UIKit/AppKit documentation before shipping; API names and availability can change.

## Standard components first

Most of the material comes for free. Start here before writing a custom glass view:

- `NavigationSplitView` for sidebar/inspector layouts.
- `TabView` for top-level navigation; `.tabBarMinimizeBehavior(.onScrollDown)` for the collapsing tab bar.
- Toolbars with `.toolbar { ... }` and `ToolbarSpacer` for grouping.
- Sheets, popovers, menus, alerts, and action sheets.
- `.buttonStyle(.glass)` and `.buttonStyle(.glassProminent)` for glass buttons.
- `.searchable` with the platform-appropriate placement; a `Tab(role: .search)` for a dedicated search tab.
- `.backgroundExtensionEffect()` for edge-to-edge content behind a sidebar or inspector.
- `.scrollEdgeEffectStyle(_:for:)` for the soft/hard scroll boundary.

If a standard component already produces the behavior, do not rebuild it. The system handles adaptation, accessibility settings, and performance better than a custom imitation.

## Custom glass

Use `.glassEffect(_:in:)` only for a custom element that belongs in the functional layer.

```swift
Text("Hello, World!")
    .font(.title)
    .padding()
    .glassEffect()
```

```swift
Text("Hello, World!")
    .font(.title)
    .padding()
    .glassEffect(.regular.tint(.orange).interactive(), in: .rect(cornerRadius: 16))
```

- The default is the regular variant in a capsule shape.
- `.tint(_:)` is for emphasis, not decoration.
- `.interactive()` gives the same responsive flex, bounce, and shimmer as standard glass controls. Use it on custom controls and containers with interactive elements.
- Apply the effect after the modifiers that affect the view's appearance.
- Do not put a glass effect on a content card. The material belongs to the functional layer.

## Grouping and morphing

Nearby glass effects should share a `GlassEffectContainer`. The container shares sampling, improves performance, and lets shapes blend and morph.

```swift
GlassEffectContainer(spacing: 40.0) {
    HStack(spacing: 40.0) {
        Image(systemName: "scribble.variable")
            .frame(width: 80, height: 80)
            .glassEffect()
            .glassEffectID("pencil", in: namespace)

        if isExpanded {
            Image(systemName: "eraser.fill")
                .frame(width: 80, height: 80)
                .glassEffect()
                .glassEffectID("eraser", in: namespace)
        }
    }
}
```

- `spacing` controls how close effects must be before they blend. If the container spacing is larger than the layout spacing, effects blend at rest.
- `.glassEffectID(_:in:)` gives each effect a stable identity so SwiftUI morphs the same shape across hierarchy changes.
- `.glassEffectTransition(.matchedGeometry)` is the default for effects within the container's spacing; `.materialize` is for effects farther apart or simpler transitions.
- Use `withAnimation` around the state change.
- Keep the number of effects and containers small; grouping is also a performance tool.

## Geometry and concentricity

- Use `Capsule` for touch-first controls.
- Use `ConcentricRectangle` (or the container-concentric corner configuration) when a shape must nest inside a rounded container.
- Calculate nested radii from the parent radius minus the padding; do not eyeball them.
- Use the container-concentric configuration for buttons at the bottom of sheets, controls inside toolbars, and cards inside rounded surfaces.
- Check that the shape follows the window/device curve on iPad and Mac.

Exact initializer names for concentric corners are version-sensitive; prefer the Xcode autocomplete and the current SwiftUI docs over copied snippets.

## Edge-to-edge and scroll behavior

- `.backgroundExtensionEffect()` mirrors and blurs adjacent content under a sidebar or inspector without covering the original.
- `.scrollEdgeEffectStyle(.soft, for: .top)` or `.hard` chooses the boundary style. Use one per view; do not stack them.
- Use safe areas and layout guides so content and window controls adapt to arbitrary window sizes.
- Let content scroll under the floating bars; the scroll edge effect keeps the bars legible.
- For tab bars, decide whether to minimize on scroll and how the accessory view collapses inline.

## Controls and toolbars

- Group related toolbar items; keep primary actions separate.
- Use standard symbols for common actions and always provide accessibility labels.
- Prefer monochrome symbols; use tint for meaning.
- Do not mix text and icon items in the same shared glass background.
- Use `.sharedBackgroundVisibility` to separate an item into its own group without a background.
- Use the extra-large control size for the most important action, not for everything.
- On macOS, the mini/small/medium sizes keep rounded rectangles for density; large and extra-large can use capsules.

## Accessibility

Test the interface with the system settings, not just the simulator defaults:

- **Reduce Transparency:** the material should become frostier or opaque; text remains readable.
- **Increase Contrast:** ink and boundaries become more solid; do not rely on a subtle rim.
- **Reduce Motion:** remove elastic overshoot and press scaling; keep state changes clear.
- **VoiceOver:** icon-only buttons have labels; decorative glass is not announced as content.
- **Differentiate Without Color:** tint is never the only carrier of meaning.

Avoid custom backgrounds that block the system material or the scroll edge effect. If you add a custom background, verify that it does not interfere with the system's adaptation.

## Migration audit

1. Build with the current SDK and run on the current OS. See what adopts automatically.
2. Remove custom backgrounds and borders from bars, sheets, popovers, and controls.
3. Check toolbar grouping and primary-action placement.
4. Check sheet corners and content near the edges.
5. Check sidebar/inspector content safe areas and background extension.
6. Check every custom glass element for `.interactive()` where appropriate.
7. Check `GlassEffectContainer` grouping and morph IDs.
8. Test Reduce Transparency, Increase Contrast, and Reduce Motion.
9. Test light/dark and a busy backdrop.
10. Profile scrolling and window resizing.

## Sources

- [Apple — Adopting Liquid Glass](https://developer.apple.com/documentation/technologyoverviews/adopting-liquid-glass)
- [Apple — Applying Liquid Glass to custom views](https://developer.apple.com/documentation/swiftui/applying-liquid-glass-to-custom-views)
- [SwiftUI `glassEffect`](https://developer.apple.com/documentation/swiftui/view/glasseffect%28_%3Ain%3A%29)
- [SwiftUI `GlassEffectContainer`](https://developer.apple.com/documentation/swiftui/glasseffectcontainer)
- [WWDC25 323 — Build a SwiftUI app with the new design](https://developer.apple.com/videos/play/wwdc2025/323/)
- [WWDC26 269 — What's new in SwiftUI](https://developer.apple.com/videos/play/wwdc2026/269/)
