# Audit Checklist

A pass/fail review for any Liquid Glass interface. Score first, then decide. The score is a conversation aid, not a substitute for judgment.

## The seven criteria

Score each criterion **0–2**. Total is out of 14.

| Criterion | 0 — fails | 1 — needs work | 2 — passes |
| --- | --- | --- | --- |
| **Layer clarity** | Glass is used on content, or there is no distinct functional layer. | The layer exists but grouping or hierarchy is muddy. | Glass sits on a clear navigation/transient layer above content; grouping expresses function. |
| **Optical behavior** | A flat translucent rectangle with a border. No lensing, rim, adaptive shadow, or tint response. | Some optics, but the rim/shadow/tint do not respond to the backdrop. | Edge lensing, specular rim, adaptive shadow, and tint read as one material. |
| **Restraint** | Glass everywhere; multiple tints; glass-on-glass. | Glass is mostly disciplined but one surface or tint is unnecessary. | Glass is sparse, one navigation layer, one primary tint, no glass-on-glass. |
| **Legibility** | Text fails contrast over the busiest backdrop. | Text passes in the calm region but not the busiest; tone flipping is inconsistent. | All text passes over the busiest backdrop in light and dark tone. |
| **Motion behavior** | Decorative or blocking motion; no reduced-motion path. | Motion is responsive but generic; origin or interruptibility is missing. | Flex, merge/morph, and origin explain the interaction; motion is interruptible and reducible. |
| **Geometry** | Pinched/flared corners, inconsistent radii, controls fighting the container. | Most shapes are consistent; one nested radius is visibly off. | Fixed/capsule/concentric shapes share centers; controls nest into their container. |
| **Accessibility & performance** | No reduced settings, no fallback, lenses everywhere, janky scroll. | Some settings handled, but fallback or performance is unverified. | Reduced transparency/contrast/motion work; fallback is legible; lens count is capped; scroll is smooth. |

**Decision rule:**

- **12–14:** ship. Keep the evidence.
- **8–11:** revise. Fix the lowest two criteria before shipping.
- **0–7:** remove the glass or redo the layer model. Do not polish a broken hierarchy.

## WCAG 2.2 AA checks

- **4.5:1** contrast for body text.
- **3:1** contrast for large text (≥ 24 px, or ≥ 18.66 px bold) and UI boundaries.
- **Visible focus** on every interactive control; focus must not be obscured by glass.
- **24×24 CSS px** minimum target size (prefer 44×44); exceptions follow WCAG.
- **No color-only meaning.** Pair tint/status color with a label, icon, or text.
- **Text over media:** measure against the busiest region the glass can cover, not the average or the calmest frame.
- **Zoom/reflow:** at 200% zoom, glass must not clip labels or hide controls.
- **Forced colors:** the interface remains usable when the OS overrides colors.

Record the measured ratios. "Looks fine" is not evidence.

## Glass budget checks

Each is a **working heuristic**, not an Apple rule.

- [ ] One floating navigation layer per view.
- [ ] At most two glass surfaces in a visual stack.
- [ ] No glass on glass.
- [ ] No glass on content cards, tables, lists, or long text.
- [ ] At most one tinted primary action; status tints are intentional.
- [ ] Glass covers a minority of the viewport (roughly < 15%).
- [ ] Removing the glass would hurt hierarchy; if not, remove it.
- [ ] The backdrop is not a flat color.

## Accessibility checks

- [ ] **Reduce transparency:** glass becomes frostier/opaque; text remains readable; layout does not shift.
- [ ] **Increase contrast:** ink and boundaries become more solid; the interface does not rely on a subtle rim.
- [ ] **Reduce motion:** no elastic overshoot, no press scale, no infinite motion; state changes remain clear.
- [ ] **VoiceOver / screen reader:** icon-only buttons have labels; decorative glass is not announced as content.
- [ ] **Keyboard:** every action reachable; focus order follows the visual order; Escape closes transient surfaces.
- [ ] **Touch/pointer:** both work; hover-only affordances are not required.

## Fallback and performance checks

- [ ] With the SVG lens disabled, Tier 1 blur + rim is still legible.
- [ ] Safari/Firefox do not lose the blur, text, or controls.
- [ ] No animated `backdrop-filter`; motion uses transform/opacity.
- [ ] Simultaneous lens count is capped (demo: 4; production: measure).
- [ ] Resize rebuilds the lens without a visible stale frame; debounce is in place.
- [ ] Offscreen/hidden glass pauses its sampling and animation.
- [ ] Scrolling has no long tasks over 50 ms; if it does, reduce blur, lens count, or sampling.
- [ ] `will-change` is not left on every glass element.

## Review report template

```text
Surface:
Layer:
Variant (regular/clear/none):
Backdrop:
Text/tint:
Measured contrast:
Reduced transparency:
Increased contrast:
Reduced motion:
Fallback:
Performance:
Score: __ / 14
Decision: ship / revise / remove
Notes:
```

## Sources

- [Apple HIG — Accessibility](https://developer.apple.com/design/human-interface-guidelines/accessibility)
- [Apple HIG — Materials](https://developer.apple.com/design/human-interface-guidelines/materials)
- [WCAG 2.2 — Contrast (Minimum)](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html)
- [WCAG 2.2 — Target Size (Minimum)](https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html)
