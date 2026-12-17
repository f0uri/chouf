# Liquid Glass in شوف: the plan

Rule this follows: for every app, in-app screens use an iPhone-style Liquid Glass layer on the
chrome only - bars, buttons, sheets. Content stays solid. Never glass on glass. Read
`skills/liquid-glass/SKILL.md` and `skills/liquid-glass/references/implementation-android.md`
before touching UI code.

## What changes on screen

| Surface | Today | After |
| --- | --- | --- |
| Tab bar (الرئيسية / ريلز / آخر ما شفت) | solid card colour at 96% | glass capsule, 64 dp, floating over the content, real backdrop blur, rim + hairline + shadow |
| Reel control bar (progress, play, 10», «10, speed, time) | flat near-black bar | glass bar over the video, same contents, same order, red progress line unchanged |
| Home cards, field, recent list, update row | solid cards | unchanged: content stays solid |
| Primary «شغّل» button | solid red | unchanged: a solid red CTA is the one loud thing, and glass would soften it |

## The toolchain has to move first

`io.github.kyant0:backdrop` 2.0.2 (the library the rule names) is built against Kotlin 2.4.21 and
Compose 1.13. This project is on Kotlin 2.0.21 and Compose BOM 2024.10.01, so the dependency
cannot even resolve. Step 1 is the upgrade on its own, with the UI untouched, so a failure is the
upgrade and nothing else:

1. Kotlin 2.0.21 -> 2.4.21, compose-bom 2024.10.01 -> 2026.12.00, AGP 8.7.3 -> 9.5.3,
   Gradle wrapper 8.9 -> 9.9.4, compileSdk 35 -> 36. CI proves compile, lint and tests.
2. Add `io.github.kyant0:backdrop:2.0.2`. CI proves it resolves and the app still builds.
3. Build one glass surface - the tab bar - against the tokens in the skill's Android reference
   (fill 0.28 light / 0.32 dark, rim, hairline, shadow, 20 dp blur), and prove it renders.
4. Move the reel control bar onto the same glass. Nothing else changes.
5. Ship through the repo as usual: PR, squash merge, CI publishes, versionCode read from the APK.

## Non-negotiables from the skill

- Tier B is the honest tier here: real backdrop sampling through the library, plus the Tier A
  rim, hairline and shadow. No painted "lens" gradients.
- Legibility first: if the fill has to go past ~0.70 alpha for the labels to read, it is not glass
  any more - use the scrim, not a stronger fill.
- Tabs use `selectable(role = Role.Tab)`, 48 dp targets, 12 sp labels, and a selected pill at the
  accent's low alpha.
- One lensed bar is the budget. Cards, lists and the video itself never get the effect.
- Reduced effects: if the device or a setting cannot do blur, fall back to the Tier A solid-ish
  bar rather than shipping a sticker.
