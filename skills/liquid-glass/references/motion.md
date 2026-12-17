# Motion

Motion is material behavior, not decoration. Liquid Glass was designed with its motion, not animated afterward. Every transition should answer one of three questions: what did I touch, where did it come from, and where did it go?

## Principles

- **Respond instantly.** The first frame of contact must show a change. Waiting for a spring to "start" feels dead.
- **Flex like a gel.** The material compresses, brightens, and returns. It does not rigidly scale like a plastic button.
- **Stay interruptible.** Motion follows the gesture. If the person reverses direction or grabs the control mid-transition, the animation settles from where it is; it never blocks input.
- **Preserve origin.** Menus, sheets, and action sheets come from the control that triggered them. The origin explains the relationship.
- **Keep one floating plane.** Controls morph between states instead of flying in from off-screen. The glass plane stays coherent.
- **Light the touch.** A glow starts under the contact point and spreads through the material, brightening nearby glass subtly.
- **Cut what explains nothing.** If hiding the animation loses no meaning, it is decoration.

## The verbs

| Verb | Trigger | Duration | What it does | Reduced motion |
| --- | --- | --- | --- | --- |
| **Press flex** | Pointer/touch down | **120–180 ms** | Scales to ~0.97, brightens, glows from the contact point. | Instant brightness change; no scale. |
| **Release gel** | Pointer/touch up | **220–320 ms** | Returns with a subtle overshoot (max ~1.01) and settles. | Linear return; no overshoot. |
| **Merge / split** | Two glass shapes move within/outside the container spacing | **240–380 ms** | Shapes blend into one surface or separate, with the radius interpolating. | Crossfade the content; no shape blend. |
| **Morph** | State change between controls | **320–520 ms** | The glass plane reshapes while content crossfades; the control stays anchored. | Instant state change with a short crossfade. |
| **Materialize** | Element appears/disappears | **220–360 ms** | Lensing, rim light, and shadow ramp from zero; the element does not simply fade. | Opacity crossfade; no lens ramp. |
| **Pop from source** | Menu, sheet, action sheet opens | **260–420 ms** | Expands from the source control's rect, with transform-origin at the source. | Fade in place, anchored to the source. |
| **Recede** | Focus moves deeper or window loses focus | **240–360 ms** | Glass becomes more opaque and grows slightly; returning reverses it. | Instant tone/opacity change. |
| **Tab minimize** | Scroll down/up | **180–280 ms**, scroll-linked | The tab bar recedes, labels shrink, and the accessory becomes inline. | Snap between states. |

The durations are starting points, not laws. They are fast enough to feel responsive and slow enough to read. If a transition needs more than ~520 ms, it is probably doing too much.

## Easing

| Use | Curve | Why |
| --- | --- | --- |
| Settle / general | `cubic-bezier(0.32, 0.72, 0, 1)` | Fast start, long soft landing; reads as material settling. |
| Entrance / materialize | `cubic-bezier(0.2, 0.9, 0.2, 1)` | Confident arrival without a cartoon bounce. |
| Release overshoot | A spring with low stiffness and high damping; cap the overshoot at ~1.01 | A hint of elasticity, not a toy. |
| Exit / recede | `cubic-bezier(0.4, 0, 1, 1)` | Leaves quickly and gets out of the way. |

Do not use a single bounce curve for everything. A press is not a menu; a menu is not a sheet.

## Interruptibility

- Read the current transform/velocity when a new gesture starts; do not restart from zero.
- Let the person grab a sheet mid-flight. The sheet should follow the finger, then settle from the release velocity.
- Never lock input during a transition. If the transition is longer than ~300 ms, it must be interruptible.
- Use a spring for release, but clamp the velocity so a flick does not overshoot into absurdity.
- If a transition is interrupted by a route change or a modal, finish to a coherent state, not a random frame.

## Light response

- On press, place a radial highlight at the contact point. It should be soft, low-opacity, and slightly warmer than the rim light.
- The glow spreads through the element over ~180 ms and fades on release.
- Nearby glass can brighten slightly, as if the light traveled through the material. Keep it subtle; a halo around every control is noise.
- The specular rim can intensify on press, but do not animate the lens displacement itself; that is expensive and can look like the glass is boiling.
- On pointer devices, reduce the scale and glow compared with touch. A trackpad click is not a finger press.

## Reduced motion

Reduced motion is not "no feedback." It is "no vestibular load."

- Remove elastic overshoot, press scaling, and shape blending.
- Keep state changes legible with a short crossfade or an instant swap.
- Keep the origin relationship: a menu can still appear at the source without scaling.
- Do not replace motion with a long fade that makes the interface feel slower.
- If a transition carries meaning (e.g., a sheet expanding to full height), preserve the end state and the spatial relationship, not the travel.

## Platform mapping

**Web.** Use CSS transitions or the Web Animations API. Animate `transform` and `opacity` only. Never animate `backdrop-filter`, `filter`, `width`, `height`, or `box-shadow` on a glass surface that carries a lens; animate a wrapper or a pseudo-element instead, or detach the lens during the size transition and rebuild it after the surface settles. Tier 1 glass without a lens may resize if the result is measured. Use `prefers-reduced-motion` and an in-page toggle.

**SwiftUI.** Use springs, `withAnimation`, `.glassEffectTransition(.matchedGeometry/.materialize)`, and `GlassEffectContainer` for merge/morph. Let the system handle the material's interactive response where possible. Test with Reduce Motion.

**Design tools.** Storyboard the verbs, not just the frames. Name the trigger, duration, easing, and reduced-motion variant. Smart Animate can approximate morph and pop; do not rely on it for lensing.

## Anti-patterns

- **Infinite float.** A glass element that bobs forever. It competes with content and never settles.
- **Bounce on everything.** Cartoon overshoot on every tap. The material is gel-like, not rubber.
- **Fade-only materialization.** A flat rectangle fading in. It reads as glassmorphism, not Liquid Glass.
- **Off-screen entrances.** A menu flying in from the edge instead of growing from its source.
- **Blocking animations.** A 600 ms transition the user must wait through.
- **Animating the lens.** A moving displacement map that makes the backdrop swim.
- **Motion-only meaning.** A state change that is invisible with reduced motion.
- **Infinite ambient motion.** A drifting background is content, not the material, but it still changes contrast and violates reduced-motion expectations. Freeze it by default or gate it behind a reduced-effects setting; never let it make text contrast non-stationary.

## Sources

- [Apple HIG — Motion](https://developer.apple.com/design/human-interface-guidelines/motion)
- [WWDC25 219 — Meet Liquid Glass](https://developer.apple.com/videos/play/wwdc2025/219/)
- [WWDC25 323 — Build a SwiftUI app with the new design](https://developer.apple.com/videos/play/wwdc2025/323/)
- [Apple — Applying Liquid Glass to custom views](https://developer.apple.com/documentation/swiftui/applying-liquid-glass-to-custom-views)
