# Web Implementation

Two tiers. Tier 1 is the product; Tier 2 is an enhancement. Never ship a glass surface that only works with the lens.

## Tier 1 — the universal glass fallback

Every modern browser gets this. It must be legible on its own.

```css
.glass {
  --glass-tint: 255 255 255;
  --glass-tint-alpha: 0.14;
  --glass-blur: 6px;
  --glass-sat: 180%;
  --glass-ink: 12 14 20;

  position: relative;
  background: rgb(var(--glass-tint) / var(--glass-tint-alpha));
  -webkit-backdrop-filter: blur(var(--glass-blur)) saturate(var(--glass-sat)) var(--glass-lens,);
  backdrop-filter: blur(var(--glass-blur)) saturate(var(--glass-sat)) var(--glass-lens,);
  border: 1px solid rgb(255 255 255 / 0.26);
  color: rgb(var(--glass-ink));
  box-shadow:
    inset 0 1px 0 rgb(255 255 255 / 0.55),
    inset 0 -1px 0 rgb(255 255 255 / 0.18),
    inset 1px 0 0 rgb(255 255 255 / 0.25),
    inset -1px 0 0 rgb(255 255 255 / 0.25),
    0 12px 32px rgb(0 0 0 / 0.22);
}
```

Starting ranges, tuned against the actual backdrop:

| Token | Light glass | Dark glass | Notes |
| --- | --- | --- | --- |
| Tint | white, 0.10–0.30 | `rgb(30 30 34)`, 0.16–0.38 | Raise opacity until text passes; lower it until the material still reads. |
| Blur | 2–8 px | 2–8 px | Small elements need less blur; large sheets need more. |
| Saturation | 160–180% | 150–170% | Keeps the backdrop from turning gray. |
| Brightness | 1.02–1.08 | 0.78–0.88 | Light glass lifts; dark glass dims without muddying. |
| Rim | 1 px inset, 0.45–0.65 alpha | 1 px inset, 0.35–0.55 alpha | The rim is the material's silhouette. |
| Shadow | 0 10–16 px 24–40 px, 0.18–0.28 | same | Increase over text, decrease over flat light. |
| Radius | 18–28 px for floating surfaces | same | Use a capsule for touch-first controls. |

The CSS uses `var(--glass-lens,)` with an empty fallback. If no lens is attached, the declaration is just blur + saturate. If the browser does not support the lens, it ignores the empty value cleanly.

## Tier 2 — the SVG displacement lens

The lens bends the backdrop near the rim. It is a progressive enhancement for Chromium. The center stays clear; only the bevel moves.

### 1. Rounded-rect signed distance field

```js
export function roundedRectSDF(x, y, width, height, radius) {
  const r = Math.min(radius, width / 2, height / 2);
  const qx = Math.abs(x - width / 2) - (width / 2 - r);
  const qy = Math.abs(y - height / 2) - (height / 2 - r);
  return Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - r;
}
```

Negative inside, positive outside. Depth is `-sdf`.

### 2. Displacement field

For each map pixel:

- If `depth < 0` or `depth >= bevel`, write neutral `(128, 128, 128, 255)`.
- Otherwise `t = 1 - depth / bevel`, `amount = maxDisplacement * t ** falloff`.
- Compute the inward normal from the SDF gradient: sample `sdf(x ± 0.5, y)` and `sdf(x, y ± 0.5)`, normalize, and negate (sample inward).
- Encode `R = 128 + nx * amount / maxDisplacement * 127`, `G = 128 + ny * amount / maxDisplacement * 127`, `B = 128`, `A = 255`.

`scale = 2 * maxDisplacement` because `feDisplacementMap` interprets 0.5 as no offset and the channel range spans `-scale/2 .. +scale/2`.

A small `maxDisplacement` (12–24 px) and a bevel of 20–32 px are a good starting point. Larger values look like a funhouse mirror.

### 3. Filter markup

```html
<svg width="0" height="0" aria-hidden="true" style="position:absolute">
  <filter id="lg-lens-1"
          filterUnits="objectBoundingBox"
          primitiveUnits="userSpaceOnUse"
          x="0" y="0" width="1" height="1"
          color-interpolation-filters="sRGB">
    <feImage href="data:image/png;base64,..."
             preserveAspectRatio="none"
             result="map" />
    <feGaussianBlur in="SourceGraphic" stdDeviation="0" result="soft" />
    <feDisplacementMap in="soft" in2="map"
                       scale="36"
                       xChannelSelector="R"
                       yChannelSelector="G" />
  </filter>
</svg>
```

Apply it as the last filter function:

```css
.glass {
  --glass-lens: url(#lg-lens-1);
  backdrop-filter: blur(6px) saturate(180%) var(--glass-lens);
}
```

Important attributes:

- `filterUnits="objectBoundingBox"` and `x/y/width/height="0 0 1 1"` make the filter follow the element's box.
- `primitiveUnits="userSpaceOnUse"` keeps blur radii and displacement in CSS pixels.
- `preserveAspectRatio="none"` stretches the map to the element.
- `color-interpolation-filters="sRGB"` keeps 128 as neutral.
- `feImage` with a data URL works under a strict CSP only if `img-src data:` is allowed.

### 4. Feature detection

Use `@supports` for the baseline blur, and still gate the lens on the rendering engine:

```css
@supports (backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px)) {
  .glass { -webkit-backdrop-filter: blur(6px); backdrop-filter: blur(6px); }
}

@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  .glass { background: rgb(var(--glass-tint) / 0.92); }
}
```

`CSS.supports('backdrop-filter', 'url(#x)')` can return true in browsers that parse but do not render SVG backdrop filters. Use it as a first check, then gate on the rendering engine or a small capability test.

```js
const hasBackdrop =
  CSS.supports('backdrop-filter: blur(1px)') ||
  CSS.supports('-webkit-backdrop-filter: blur(1px)');

const likelySvgBackdrop =
  hasBackdrop &&
  /Chrome|Chromium|Edg|OPR/.test(navigator.userAgent) &&
  !/Firefox|FxiOS/.test(navigator.userAgent);
```

Do not attach the lens in Safari or Firefox. The Tier 1 glass stays. If you need refraction there, a WebGL/canvas fallback is a separate, heavier project; do not fake it with a CSS blur.

## Performance

- **Cap the map.** 256 px on the longest side is enough for most controls; 128 px for small pills. Upscaling a low-resolution map is cheaper than building a 1:1 map.
- **Debounce rebuilds.** Rebuild 120–200 ms after the last resize. While resizing, the existing map stretches; do not rebuild every frame.
- **Limit simultaneous lenses.** The demo caps at 4. Production should measure; every lens is a backdrop sample plus a displacement pass.
- **Pause offscreen and hidden.** Use `IntersectionObserver` and `document.visibilityState`.
- **Never animate `backdrop-filter`.** Animate transform and opacity of content and overlays. A moving blur or displacement is a compositor hazard.
- **Animate wrappers, not lensed glass.** If a lensed surface must resize, detach the lens for the transition, animate the surface or a wrapper, then rebuild the lens after it settles. Never stretch a stale map. Tier 1 glass without a lens may resize if the result is measured.
- **Avoid backdrop roots.** `opacity < 1`, `filter`, `mask`, `clip-path`, `mix-blend-mode`, and `will-change` on an ancestor create a backdrop root and can cut the glass off from the content behind it. Keep the glass close to the sampled content.
- **Do not put a lens on a large scrolling surface.** The cost scales with area, and the effect is least visible there.
- **Profile on a low-end phone.** Desktop Chromium is not the target.

## Accessibility and user settings

```css
@media (prefers-reduced-transparency: reduce) {
  .glass {
    background: rgb(var(--glass-tint) / 0.92);
    -webkit-backdrop-filter: none;
    backdrop-filter: none;
    box-shadow: 0 8px 24px rgb(0 0 0 / 0.24);
  }
}

@media (prefers-contrast: more) {
  .glass {
    background: rgb(var(--glass-tint) / 0.96);
    color: rgb(var(--glass-ink));
    border-width: 2px;
    border-color: currentColor;
  }
}

@media (prefers-reduced-motion: reduce) {
  .glass,
  .glass * {
    transition-duration: 0.01ms !important;
    animation-duration: 0.01ms !important;
    animation-iteration-count: 1 !important;
    scroll-behavior: auto !important;
  }
}
```

Notes:

- `prefers-reduced-transparency` has limited browser support. Treat it as progressive enhancement and also provide an in-page "reduce effects" toggle.
- Reduced transparency means **frostier or opaque**, not "remove the background and leave text floating."
- Increased contrast means solid ink and a visible boundary, not just a darker shadow.
- Reduced motion means no elastic overshoot and no press scale; keep state changes legible.

## Minimal attach snippet

```js
export function attachLens(element, options = {}) {
  if (!supportsLens()) return { update() {}, destroy() {} };

  const id = `lg-lens-${crypto.randomUUID()}`;
  const svg = ensureFilterHost();
  const filter = document.createElementNS("http://www.w3.org/2000/svg", "filter");
  // ... build feImage + feDisplacementMap from the generated map ...
  svg.appendChild(filter);
  element.style.setProperty("--glass-lens", `url(#${id})`);

  const observer = new ResizeObserver(debounce(() => rebuild(element, filter), 160));
  observer.observe(element);

  return {
    update(next = {}) {
      Object.assign(options, next);
      rebuild(element, filter);
    },
    destroy() {
      observer.disconnect();
      filter.remove();
      element.style.removeProperty("--glass-lens");
    },
  };
}
```

The full implementation lives in `demo/lens.js`. It builds the map on a canvas, encodes it as a PNG data URL, and attaches one shared `<svg>` host.

## Do not

- Do not use `filter: blur()` on the glass element. It blurs the element and its children, not the backdrop.
- Do not use a white 1 px border as the only edge. The rim needs light and thickness.
- Do not stack glass on glass. Flatten the upper layer into a fill or vibrancy.
- Do not animate the blur radius or the displacement map. It is expensive and looks like the material is boiling.
- Do not apply a lens to every surface. Four is already a lot.
- Do not use `backdrop-filter` over a flat single color and call it Liquid Glass. There is nothing to lens.
- Do not rely on `prefers-reduced-transparency` alone; provide a visible control.

## Troubleshooting

| Symptom | Likely cause | Fix |
| --- | --- | --- |
| Blur does nothing | An ancestor is a backdrop root (`opacity`, `filter`, `mask`, `clip-path`, `will-change`). | Remove the ancestor effect or move the glass out of that subtree. |
| The lens is offset | The map was built before layout settled or the filter region is wrong. | Rebuild after `requestAnimationFrame`; use `objectBoundingBox 0 0 1 1`. |
| A white hairline appears at the rim | The backdrop is sampling its own edge during a blur/displacement pass. | Clamp the filter region, keep the map neutral at the edge, or add a tiny opaque pass. |
| Text is unreadable over bright content | Tint alpha is too low or the ink is not adaptive. | Raise tint, add a local dimming layer, or change the text position. |
| Scrolling janks | Too many lenses, too much blur, or a filtered scrolling surface. | Reduce lens count, lower blur, pause offscreen elements. |
| Safari shows a broken blur | Safari parsed `url()` but does not render it. | Gate the lens on Chromium; keep Tier 1. |

## Sources

- [MDN — `backdrop-filter`](https://developer.mozilla.org/en-US/docs/Web/CSS/backdrop-filter)
- [W3C — Filter Effects](https://drafts.fxtf.org/filter-effects-1/)
- [MDN — `prefers-reduced-transparency`](https://developer.mozilla.org/en-US/docs/Web/CSS/@media/prefers-reduced-transparency)
- [WCAG 2.2 — Contrast (Minimum)](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html)
- [Hyalite](https://github.com/VII-Cae/hyalite--liquid-glass) — SDF lens map technique and Chromium caveats.
- [Glasswork](https://github.com/kubai087/glasswork) — tunable CSS glass and adaptive tint.
