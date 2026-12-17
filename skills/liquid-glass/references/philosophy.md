# Philosophy

Liquid Glass is not a theme. It is a material system with a job: keep controls and navigation legible while letting content remain the subject. Everything below serves that job.

## Lineage

Apple's interfaces have been moving toward light, depth, and fluidity for a long time:

- **Aqua** (Mac OS X) made translucency and gel-like controls feel physical.
- **iOS 7** brought real-time blur and layered translucency into everyday UI.
- **iPhone X** made gesture-driven, interruptible motion the baseline.
- **Dynamic Island** showed that a single floating shape could morph between states and stay anchored to its source.
- **visionOS** treated glass as a spatial material that adapts to light and surroundings.
- **Liquid Glass** combines those lessons into a digital meta-material: it bends and shapes light in real time, and it moves like a lightweight liquid.

The lineage matters because it explains the rules. The point was never "make things translucent." The point was to create hierarchy, preserve context, and make interaction feel direct.

## A digital meta-material

Liquid Glass does not try to reproduce a physical sheet of glass. It is a **meta-material**: a digital material designed around how light behaves, not around a texture.

It does three things at once:

1. **It lenses.** The rim bends the backdrop inward; the center stays clear. This is the primary way the material defines itself without becoming opaque.
2. **It catches light.** Specular highlights travel around the silhouette, and the shadow adapts to what is behind the element.
3. **It moves like a liquid.** It flexes on touch, merges with nearby glass, morphs between controls, and materializes by modulating its lensing rather than fading in.

Apple describes the material as combining "the optical properties of glass with a sense of fluidity." Those are not separate effects bolted together. The visuals and motion were designed as one system. *(Apple-documented)*

## Content-first hierarchy

Liquid Glass forms a **functional layer** above content. It is where navigation and controls live, not where content lives. The material should defer to what is underneath, not compete with it.

This is the philosophical core: **content-first**. A control earns its glass by being important enough to float, transient enough to recede, and legible enough to justify the optics. If the glass does not clarify the hierarchy, it is decoration.

Apple's guidance is explicit: don't use Liquid Glass in the content layer, use it sparingly, and never stack it on itself. The material is a layer, not a finish. *(Apple-documented)*

## Optical integrity

Apple describes the material as having **optical integrity**: when it appears or disappears, the lensing and light modulate instead of the whole element simply fading. A flat rectangle that fades in is not the same material.

This has a practical consequence for implementation. If the platform can render the optics, animate the optics. If it cannot, degrade honestly: a blur, a rim, and a shadow can be a good fallback, but do not claim it is the full material.

## Honesty

The fastest way to fail is to imitate glass with a flat translucent fill, a white border, and a drop shadow. That is glassmorphism. It has no lensing, no specular response, no adaptive shadow, and no liquid behavior.

Be honest about the medium:

- On the web, CSS and SVG can approximate the optics. Say which tier the implementation reaches.
- In SwiftUI, use the system material and standard components; do not hand-roll a fake.
- In a static design tool, treat the material as a composition study, not a texture pack.
- If the backdrop is flat, do not use glass at all. There is nothing to lens.

## What Liquid Glass serves

Apple's broader design principles explain why the material exists. Liquid Glass is not exempt from them; it is an expression of them.

| Principle | What it asks | How Liquid Glass serves it |
| --- | --- | --- |
| **Purpose** | Make something with intention; decide what not to include. | Glass is reserved for the functional layer. Most of the interface stays content. |
| **Agency** | Put people in control; make actions reversible. | Controls float where the action is; sheets and menus originate from their source; motion stays interruptible. |
| **Responsibility** | Act in people's best interest, including privacy and safety. | Legibility and accessibility settings are not optional; the material adapts or steps aside. |
| **Familiarity** | Build on what people know; be consistent. | Shared control anatomy, standard symbols, concentric geometry, and predictable placement. |
| **Flexibility** | Support different contexts and abilities. | Regular/clear variants, light/dark adaptation, reduced transparency, increased contrast, reduced motion. |
| **Simplicity** | Strip away the unnecessary; make the important obvious. | Hierarchy comes from layout and grouping, not extra borders and backgrounds. |
| **Craft** | Execute the details; iterate. | The rim, shadow, tint, and timing are the product. Sloppy optics read as cheap. |
| **Delight** | Create an emotional connection through care. | The material responds to touch with light and flex; the delight comes from precision, not confetti. |

These principles are documented in Apple's "Principles of great design" session and the Human Interface Guidelines. The mapping to Liquid Glass is our synthesis unless a row cites a specific Apple statement.

## Evidence status

This skill separates two kinds of claims:

- **Apple-documented:** directly stated or shown in Apple's HIG, developer documentation, or WWDC sessions. These are cited in [sources.md](sources.md).
- **Working heuristic:** our synthesis for applying the material outside Apple's frameworks, or for making judgment calls Apple does not specify. The glass budget, the 15% viewport heuristic, and numeric web defaults are examples.

When the two conflict, Apple's documented behavior wins for Apple platforms; the heuristic is a starting point, not a law. When a heuristic is wrong for a specific product, say so and explain the trade-off.

## Sources

- [Apple — Liquid Glass overview](https://developer.apple.com/documentation/technologyoverviews/liquid-glass)
- [Apple — Adopting Liquid Glass](https://developer.apple.com/documentation/technologyoverviews/adopting-liquid-glass)
- [Apple HIG — Materials](https://developer.apple.com/design/human-interface-guidelines/materials)
- [Apple HIG — Motion](https://developer.apple.com/design/human-interface-guidelines/motion)
- [WWDC25 219 — Meet Liquid Glass](https://developer.apple.com/videos/play/wwdc2025/219/)
- [WWDC25 356 — Get to know the new design system](https://developer.apple.com/videos/play/wwdc2025/356/)
- [WWDC26 250 — Principles of great design](https://developer.apple.com/videos/play/wwdc2026/250/)
- [Apple Newsroom — A delightful and elegant new software design](https://www.apple.com/newsroom/2025/06/apple-introduces-a-delightful-and-elegant-new-software-design/)
