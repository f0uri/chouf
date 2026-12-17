# Liquid Glass Skill

An agent skill for designing with Apple's Liquid Glass as a **material system**, not as glassmorphism.

Most "Liquid Glass" tutorials stop at `backdrop-filter: blur()` and a white border. That is a translucent rectangle. It has no lensing, no specular rim, no adaptive shadow, no liquid motion, and no layer discipline. This repo teaches the judgment first, then the optics and motion, then the implementation.

```
Light  →  the material bends light, catches it, and tints like stained glass
Layer  →  glass floats above content; regular by default; never glass on glass
Liquid →  it flexes, merges, morphs, materializes, and pops from its source
```

## What it is

- A `SKILL.md` an agent can load to audit a design, decide where glass belongs, specify optics and motion, and ship it.
- Deep references for philosophy, design language, motion, web implementation, SwiftUI, Android/Compose, and audit.
- A dependency-free browser demo that implements the rules, including an SVG displacement lens.
- A research analysis that separates **Apple-documented** claims from **working heuristics**.

## What it is not

- A glassmorphism component pack.
- A pixel-perfect clone of iOS or macOS.
- A native iOS/macOS sample app.
- A claim of Apple affiliation. "Liquid Glass" is Apple's term, used descriptively.

## The three lenses

| Lens | The question | What it controls |
| --- | --- | --- |
| **Light** | Does it look like light is moving through a material? | Edge lensing, specular rim, adaptive shadow, stained-glass tint, thickness, light/dark adaptation. |
| **Layer** | Is the glass in the functional layer, above content? | Content vs. navigation, regular vs. clear, no glass-on-glass, grouping, concentric geometry, tint discipline. |
| **Liquid** | Does motion explain the material and the interaction? | Press flex, gel release, merge/split, morph, materialize, pop-from-source, recede, scroll behavior. |

## Install

Copy the skill into your agent's skills directory:

```bash
mkdir -p ~/.config/opencode/skills/liquid-glass
cp -R SKILL.md references ~/.config/opencode/skills/liquid-glass/
```

Or clone the repo and point the agent at `SKILL.md`:

```bash
git clone https://github.com/omarahmedZa/liquid-glass-skill.git
```

The skill is written for any agent that can read Markdown. The web, SwiftUI, and Android/Compose references are implementation appendices; the three lenses are platform-independent.

## Use it

Example prompts:

- "Apply Liquid Glass to this dashboard. Audit the layers first and tell me what should stay opaque."
- "Review this glass UI. Score it against the seven criteria and show what to remove."
- "Add a floating player and a collapsing tab bar in the style of Liquid Glass, with a reduced-motion path."
- "Make this marketing page feel like Apple's new material without turning the content cards into glass."

The skill works through the platform, the content layer, the functional layer, and the accessibility constraints before writing code. That is intentional.

## Repository map

```
SKILL.md                       The operating system of the skill
references/
  philosophy.md                Why the material exists and what is documented vs. inferred
  design-language.md           Where glass belongs, variants, tint, geometry, navigation
  motion.md                    The verbs, timings, easing, and reduced-motion behavior
  implementation-web.md        CSS fallback, SVG lens, performance, media queries
  implementation-apple.md      SwiftUI API map, snippets, and version notes
  implementation-android.md    Compose constraints, tiers, tokens, and accessibility
  android/LiquidGlass.kt       Reference Compose shader implementation (not compiled here)
  audit-checklist.md           The seven-criteria review and WCAG 2.2 AA checks
  sources.md                   Annotated evidence and links
demo/                          Static browser lab and reference implementation
docs/research/
  liquid-glass-analysis.md     The research analysis and evidence table
  accessibility-report.md      Measured contrast, reduced settings, performance
  lighthouse.json              Machine-readable Lighthouse report
  skill-usability-test.md      A fresh-agent test, the gaps it found, and the fixes
docs/superpowers/              Design and implementation plan
```

## Run the demo

```bash
python3 -m http.server 4173
# open http://localhost:4173/demo/
```

No build step and no dependencies. The demo uses ES modules, so it needs a static server rather than `file://`.

What to try:

1. Scroll the content. The tab bar minimizes, the player becomes inline, and the scroll edge effect keeps the toolbar legible.
2. Press Share. The sheet anchors its horizontal origin to the Share button, rises from the bottom edge, focuses its close control, and traps focus.
3. Press More. The menu pops from its button with the source as the transform origin.
4. Press the sparkle. The action cluster expands into the same glass surface; no second pane is added.
5. Toggle **Refraction lens** off. The SVG lens is removed; the CSS blur + rim fallback remains.
6. Toggle **Clear** and **Off**. Clear shows the dimming layer; Off removes the material entirely.
7. Toggle **Reduce transparency**, **Increase contrast**, and **Reduce motion**. The interface remains coherent.
8. Switch the backdrop between Mixed, Light, and Dark. The small elements flip tone; the sheet stays stable and raises its tint instead.

## Demo screenshots

| Default | Light backdrop |
| --- | --- |
| ![Default mixed backdrop](docs/research/screenshots/desktop-final.jpeg) | ![Light backdrop](docs/research/screenshots/desktop-light.jpeg) |

| Compact tab bar + inline player | Pop-from-source menu |
| --- | --- |
| ![Compact tab bar](docs/research/screenshots/desktop-compact.jpeg) | ![Menu](docs/research/screenshots/desktop-menu.jpeg) |

| Half sheet | Mobile |
| --- | --- |
| ![Half sheet](docs/research/screenshots/desktop-sheet.jpeg) | ![Mobile](docs/research/screenshots/mobile-final.jpeg) |

[See the full gallery with captions](docs/research/screenshots/README.md), including the full sheet, action cluster, and mobile controls drawer.

## Browser support

- **Chromium:** full Tier 1 glass plus the Tier 2 SVG displacement lens.
- **Safari and Firefox:** Tier 1 glass (blur, tint, rim, shadow). The lens is intentionally not attached because those engines do not render SVG filters inside `backdrop-filter`.
- **Reduced settings:** `prefers-reduced-transparency`, `prefers-contrast`, and `prefers-reduced-motion` are supported, with in-page toggles because `prefers-reduced-transparency` has limited browser support.

## Evidence

Claims in the skill are labelled:

- **Apple-documented:** directly stated or shown in Apple's HIG, developer documentation, or WWDC sessions. See [`references/sources.md`](references/sources.md).
- **Working heuristic:** synthesis for applying the material outside Apple's frameworks or for judgment calls Apple does not specify. The glass budget, the 15% viewport heuristic, and the web timing/tint defaults are examples.

The research analysis includes an evidence table with short quotes and links. The demo's Lighthouse scores are 1.00 accessibility, 1.00 best practices, and 1.00 SEO; Lighthouse cannot see text over the canvas/backdrop-filter, so the glass/text ratios are measured by the in-page report. The measured contrast table is in [`docs/research/accessibility-report.md`](docs/research/accessibility-report.md).

## Limitations

- The web lens is an approximation of Apple's real-time renderer. It is convincing, not identical.
- The demo samples the aurora at a low resolution to choose tone and tint. Real content scrolling under the glass can change the result.
- The accessibility report is a demo-level check, not a formal conformance audit. A production release should add automated tooling and manual screen-reader/device testing.
- SwiftUI snippets are reference snippets, not compiled in this repo. Verify them against the current SDK.

## License and disclaimer

MIT. See [`LICENSE`](LICENSE).

This is an independent educational project. It is **not affiliated with Apple**. "Liquid Glass" and "Apple" are trademarks of Apple Inc., used here descriptively. No Apple assets, SF Symbols, wallpapers, or proprietary code are included.
