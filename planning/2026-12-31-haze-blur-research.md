# Haze blur polish research: library UI

Date: 2026-12-31 (research) / 2027-01-01 (implementation) · Branch: `haze-blur` · Scope: IDEAS item 7 (optional integrations: Haze blur polish), now TODO post-0.5 item 4. Research audited `:app` library surfaces against the current Haze 2 API and repo design rules (`docs/ui-design.md`); owner decisions (2027-01-01) approved the library-only exception, readability-first tint, Phase 1+2 scope, and 2.3.0 pin. **Status: Phase 1 (header) + Phase 2 (selection toolbar) implemented on this branch; Phase 3 (editor-sheet scrim) deferred, tracked in IDEAS item 13.**

## Executive summary

**Verdict: worth adding, narrowly.** Haze 2.3.0 is stable, Apache 2.0, and dependency-compatible with this repo (verified below, including the Android artifact chain). The one surface where it earns its keep is the **library header bar**: a translucent blurred strip over the scrolling image grid is the library's canonical glassmorphism recipe, and the grid is arbitrary busy imagery where a flat opaque bar is the only thing separating chrome from content today. Recommended scope is phased:

1. **Phase 1 (minimum wow):** library header bar only. `hazeSource` on the scrolling content, `hazeBlur` on a transparent header, one tinted style tuned for text contrast over memes.
2. **Phase 2 (optional):** the selection toolbar shares the same `HazeState` and blur style, so it is nearly free once Phase 1 lands.
3. **Phase 3 (owner-gated, riskiest):** blurred scrim behind `ImageEditorSheet`. M3 `ModalBottomSheet` runs in its own dialog window; Haze 2 supports cross-window sources but this is the least proven path here and should wait for owner sign-off on Phase 1 visuals.

**Not worth it:** settings bars (calm card content, no busy backdrop), the Import FAB (nothing to blur under it), dialogs (platform scrim is the M3 convention), the preview drawer (opaque by the preview-equals-IME parity rule), and the IME itself (out of scope, and blur cost inside a keyboard window is the worst place to spend it).

The main risks are contrast over arbitrary imagery (mitigated by a surface tint inside the blur style, not by dropping blur), GPU cost while the grid scrolls under a changing source (mitigated by keeping the blurred area to a 64dp strip and the default `Balanced` performance mode), and a design tension with variant C's "top bars share the canvas role, seamless" rule (an owner decision, see open questions).

## Haze: version, license, compatibility

| Fact | Value | Source |
|---|---|---|
| Latest version | 2.3.0, published 2026-12-16 (tag exists; no GitHub Release page, changelog entry present) | Maven Central `maven-metadata.xml` (`lastUpdated 20261216`); docs changelog "2.3.0 2026-12-16"; GitHub releases API (latest Release: 2.2.0) |
| Coordinates | `dev.chrisbanes.haze:haze`, `:haze-blur`, optional `:haze-blur-materials` (presets), `:haze-blur-material3` (M3 style factory). Glass artifacts not needed | README module table |
| License | Apache 2.0 | README license section |
| 2.3.0 requirements | Android API 24+, compile SDK 37.1+, Compose Multiplatform 1.13.0 | Changelog 2.3.0 Changed (PR #1969) |
| Repo compatibility | minSdk 31 ✓, compileSdk 37 + `compileSdkMinor = 1` = 37.1 ✓ (`app/build.gradle.kts`), BOM 2026.12.00 resolves `androidx.compose.ui:ui` 1.13.1 ✓ (cached BOM pom), Kotlin 2.5.0 ≥ Haze's stdlib 2.4.21 ✓, AGP 9.5.3 exact match (Haze `libs.versions.toml`) ✓ | Verified locally |
| No class-duplication risk | `haze-android` → `org.jetbrains.compose.ui:ui:1.13.0` → `ui-android` → `androidx.compose.ui:ui:1.13.0`; the CMP wrapper delegates to androidx on Android | Haze 2.3.0 Gradle module metadata + `ui-android-1.13.0.module` (repo1.maven.org) |
| Baseline profile | Haze bundles an Android baseline profile (extended in 2.2.0, PR #1967); the repo has a `:benchmark` producer module | Changelog 2.2.0 |

The IDEAS.md entry predates the Haze 1.x → 2.0 API break: `Modifier.haze`, `hazeChild`, `hazeEffect`, `HazeStyle`, and `HazeTint` are all gone. Everything below is the Haze 2 API as documented at chrisbanes.github.io/haze (latest = 2.3.0).

### API overview (verified against 2.3.0 docs)

Core usage is three pieces: a state, a source capture, and a blurred effect surface.

```kotlin
val hazeState = rememberHazeState()
val style = remember { HazeBlurStyle { blurRadius(24.dp); noiseFactor(0.12f) } }

Box {
    ScrollingContent(Modifier.hazeSource(hazeState))          // capture
    HeaderBar(Modifier.hazeBlur(                              // effect
        input = HazeInput.Sources(hazeState),
        style = style,
    ))
}
```

- `Modifier.hazeSource(state, zIndex = 0f, key = null)`: captures background content into a separate graphics layer (stable, not experimental).
- `Modifier.hazeBlur(input, style, performanceMode = null, expandLayerBounds = true)`: `@Stable`, no experimental annotation. `input` is `HazeInput.Sources(state)` (exact captured sources), `HazeInput.Backdrop(state)` (current-window backdrop; the recommended default, falls back to source capture because the native path is experimental and off), or `HazeInput.Content` (the modifier's own content).
- `HazeBlurStyle { ... }`: immutable, shareable, identity-compared writes: `blurRadius(Dp)`, `noiseFactor(Float, clamped 0..1)`, `alpha(0..1)`, `backgroundColor(Color)`, `colorEffects(List<HazeColorEffect>)` (`HazeColorEffect.tint` / `.colorFilter`), `fallbackColorEffect`, `blurEnabled`, `mask`, `progressive(HazeProgressive)`, `blurredEdgeTreatment`. Derive variants with `then`. Snapshot state read inside the style block redraws the node without recomposition, which is how an animated radius would work; negative radii coerce to zero.
- Presets: `HazeMaterials.ultraThin/thin/regular/thick/ultraThick(containerColor = MaterialTheme.colorScheme.surface)` (`haze-blur-materials`), and `HazeBlurStyle.Material3(containerColor, block)` (`haze-blur-material3`), built on the current M3 scheme.
- `HazeProgressive`: `verticalGradient`, `horizontalGradient`, `LinearGradient`, `RadialGradient` for gradient-strength blur (stable).
- `HazePerformanceMode`: `Default` (= fixed `Balanced`), `Quality`, `Performance`, `Fixed(qualityFraction 0..1)`. Per effect or via `LocalHazePerformanceMode`.
- Only experimental setup gotcha found: `HazeFeatureFlags.isPlatformBackdropEnabled` (native window-backdrop rendering) is experimental, off by default, and per Haze's own benchmarks has not shown a CPU benefit; leave it off and use `HazeInput.Sources`/`Backdrop` fallback semantics.

### Platform behavior at minSdk 31

Blur is enabled by default on Android 12+ (API 31 = repo minSdk) via a separate graphics layer; `haze-utils` maps to `android.graphics.RenderEffect` on API 31+. The translucent-scrim fallback and the RenderScript path apply to API ≤ 30 only, so Reactum never hits them. Failure modes that remain relevant on API 31+: a RenderScript/shader init failure falls back to a scrim (2.3.0 fix), and the cached noise shader is released on a complete memory trim (2.3.0). Haze defers source-capture requests and queues refreshes sensibly on API 31/31L (2.2.0, 2.3.0 fixes).

## Audit: where blur would and would not fit

Current treatments verified in code (`LibraryScreen.kt`, `ImageEditorSheet.kt`, `PreviewSheet.kt`, `SettingsScreen.kt`, `BackupDialogs.kt`, `Theme.kt`, `:keyboard-ui`):

- **Library header:** custom 64dp `LibraryHeaderBar`, opaque `surfaceContainer` background, seamless with the canvas (variant C §2). The grid scrolls right up to it with no depth cue. Search pill morph and magnifier travel live inside this bar.
- **Grid:** `LazyVerticalGrid` of `AsyncImage` tiles, arbitrary user imagery (memes, GIFs), reorderable, GIF badge and grip pill already carry fixed charcoal scrims because the backdrop is arbitrary.
- **Selection toolbar:** transparent row on the canvas, folds in over the grid (`AnimatedVisibility`).
- **Import FAB:** primary-filled `ExtendedFloatingActionButton` anchored bottom-end, floats over content with nothing beneath it to blur.
- **Preview drawer:** opaque panel + handle tab; the dismiss layer is deliberately scrim-less so host content stays visible.
- **Editor sheet:** M3 `ModalBottomSheet` (dialog window, platform scrim), pop-in translationY, info↔edit morph.
- **Settings:** `LargeTopAppBar` in `surfaceContainer` over a card list; calm content.
- **Dialogs:** platform `AlertDialog` + custom `BackupDialogs` shell on `surfaceContainerHigh`.
- **Theme:** brand palette default, Material You opt-in, `MotionScheme.expressive()`.

### Candidate surfaces

| Surface / file | Current | Proposed Haze treatment | Fits M3E? | Risk / effort |
|---|---|---|---|---|
| Library header bar (`LibraryScreen.kt` `LibraryHeaderBar`) | Opaque `surfaceContainer` 64dp | Transparent container + `hazeBlur(Backdrop, tinted thin style)`; `hazeSource` on the content column | Yes: depth between chrome and busy content, the recipe's exact case | Medium. Contrast over memes needs the tint; variant C "seamless bar" rule needs an owner exception; search-pill morph must keep working over a changing backdrop |
| Selection toolbar (`SelectionToolbar`) | Transparent row, folds over grid | Second effect surface sharing the same `HazeState` + style | Yes: consistent chrome language in selection mode | Low once header lands (same state, same style); folds in/out over a scrolling source |
| Editor sheet scrim (`ImageEditorSheet.kt`) | Platform `ModalBottomSheet` scrim | Blurred backdrop behind the sheet (source = library grid) | Glassmorphism over the image being edited is a nice moment | Higher: cross-window source (dialog window), M3 sheet internals; phase 3, owner-gated |
| Settings `LargeTopAppBar` (`SettingsScreen.kt`) | Opaque `surfaceContainer` | Not proposed | Content is calm cards; blur adds cost, no depth problem to solve | None (rejected) |
| Import FAB | Floating accent button | Not proposed | No bar under it; the FAB is the accent, blur would fight it | None (rejected) |
| Preview drawer (`PreviewSheet.kt`) | Opaque panel | Not proposed | Preview-equals-IME parity: the drawer must show the real opaque keyboard surface | None (rejected) |
| Dialogs (`BackupDialogs.kt`, confirm `AlertDialog`s) | Platform scrim | Not proposed | M3 convention is a tonal scrim; short-lived surfaces do not pay for capture | None (rejected) |
| IME / `:keyboard-ui` `KeyboardPanel` | Opaque `surfaceContainer` | Out of scope | Keyboard-window blur is the worst cost/benefit spot; preview parity rule | None (out of scope) |

Blur belongs on chrome, never on the grid tiles themselves: Haze's own container benchmark showed a dense scrolling grid of blurred/merged surfaces missing the 60 Hz deadline (performance guide), and every tile carrying an effect would multiply capture cost per frame.

## Design details

- **Style recipe (Phase 1):** a custom `HazeBlurStyle` rather than a bare preset, because readability over arbitrary imagery is the binding constraint: `blurRadius(24.dp)` (strong enough to erase meme detail, cheap on a 64dp strip), `noiseFactor(0.12f)` (kills banding on smooth gradients), and `colorEffects(listOf(HazeColorEffect.tint(surfaceContainer.copy(alpha ≈ 0.65f))))` so the bar keeps its variant C tonal role and the title/icons stay on a near-canvas backdrop. `containerColor`/background reads `MaterialTheme.colorScheme.surfaceContainer`, so Material You opt-in and light/dark flip for free; the style must be rebuilt when the scheme changes (presets are `@Composable` value-compared; a remembered custom style needs the color as a key, or use `HazeBlurStyle.Material3 { ... }` from `haze-blur-material3` which reads the current scheme).
- **Contrast plan:** header text is `onSurface`/`onSurfaceVariant` over the blurred + tinted backdrop; the tint alpha is the dial that guarantees 4.5:1 in both appearances and under high contrast. Verify empirically over the seed images (light, dark, high contrast, Material You on/off) before tuning; if a busy image still bleeds through, raise tint alpha before reducing radius.
- **Edge treatment:** the bar spans the full width, so `blurredEdgeTreatment` stays at the default rectangle; no soft edges needed. No progressive blur for Phase 1 (uniform is the cheaper default; a top-fade progressive variant is a possible later flourish, and on API 31/31L progressive uses gradient-mask blending, not true varying strength).
- **Motion:** the blur itself is static, no reduced-motion concern. The existing search-pill morph is unaffected (the pill is `surfaceBright`, opaque, above the blur). If a radius were ever animated (e.g. blur ramps with the toolbar fold), drive it through snapshot state read inside the remembered style block so there is no recomposition, and via an animated value that respects the platform duration scale so reduced motion snaps.
- **Semantics/a11y:** nothing changes: the header keeps its testTags (`search`, `settings`, `app-title`, `search-pill`), semantics are untouched by blur modifiers. No information becomes motion- or blur-only; the tint floor keeps text legible for low-vision users.

## Performance, memory, APK size

- **Rendering:** the source is the whole scrolling content column, so a scrolling grid invalidates the capture every frame; the blurred area is only the 64dp header strip, which bounds the per-frame cost. Start at `HazePerformanceMode.Default` (`Balanced`); upstream benchmarks put Blur at roughly 4.5 to 5.0 ms CPU P90 in `Balanced` with spare deadline margin. If the strip looks soft or scrolling janks, step to `Performance`, then `Fixed(...)`, measuring each change (Haze's own tuning order: reduce area, reduce effects, lower quality, simplify style, keep unrelated animation out of the captured source).
- **Stable vs changing source:** a stationary library (no scroll) reuses the captured output; only scrolling pays. Test scroll, reorder drag, filter changes, and the search-pill unroll, since those animate content under the bar.
- **Memory:** capture layers scale with the source bounds; the noise shader is released on memory trim (2.3.0). Not expected to be a concern for one strip, but check with the profiler on a real device since the source is a full-screen grid.
- **APK size:** `haze` + `haze-blur` (+ optionally `haze-blur-materials`) are small libraries and R8 shrinks them; exact delta to be measured at implementation. Haze ships a baseline profile, which helps the repo's existing `:benchmark` story rather than hurting it.
- **Recomposition:** styles are identity-compared, so `remember`/hoist the style; snapshot-state reads inside the style block avoid recomposing the call site. No new recomposition pressure expected beyond the capture invalidation above.
- **Verification plan (implementation turn):** existing instrumented suite stays green (semantics unchanged); emulator-5554 screenshots of the header over seed images in light/dark/high-contrast and Material You on/off, evidence in gitignored `tmp/`; frame timings from the `:benchmark` module or a GPU-profile pass on the owner's device later (emulator GPU is not representative; no device work in this research turn).

## Alternatives considered

- **M3 tonal surfaces (status quo):** already shipped, zero cost, and correct for hierarchy. It cannot produce the "content glides under translucent chrome" depth cue; that is the gap Haze fills. No M3 Expressive blur/glass API exists in material3 1.5.0 to use instead.
- **DIY `graphicsLayer` + `RenderEffect.blur`:** `RenderEffect` exists on API 31+, but blurring "what is behind the bar" requires capturing the content layer manually, plus edge treatment, noise/dither, tint compositing, fallback behavior, and cross-window handling. Haze is exactly that machinery, maintained, with a bundled baseline profile. DIY would be a worse Haze.
- **Simple translucency (alpha'd `surfaceContainer`):** the cheapest approximation, and rejected for this backdrop: translucent-without-blur over busy memes is noise that fights the title text; blur is what makes translucency readable. The grip pill and GIF badge already show how the repo hand-rolls scrims for arbitrary imagery, and both needed fixed charcoal fills because tint alone was not enough.
- **Haze Glass (`haze-glass`):** refraction-heavy, tuned for iOS-27-style containers; its container benchmark on dense scrolling grids missed 60 Hz. Blur only; Glass adds risk and artifacts with no clear win on a 64dp bar.

## Implementation plan (if owner approves)

1. **Dependencies:** `gradle/libs.versions.toml`: `haze = "2.3.0"`; libraries `haze`, `haze-blur` (and `haze-blur-material3` if the Material3 style factory is preferred over a custom tinted style). Add to `:app` only; `:keyboard-ui` and `:keyboard` stay clean.
2. **Phase 1:** restructure `LibraryScreen`'s content Box so the Scaffold padding becomes `contentPadding` on the scrolling column (Haze's scaffold-chrome recipe), put `hazeSource(hazeState)` on the content column, make `LibraryHeaderBar`'s background transparent and add `hazeBlur`. Localize the style in a small seam (e.g. `ui/library/LibraryHeaderBlur.kt`) per the repo's contained-wrapper convention. Verify the search-pill morph, magnifier travel, and `BackHandler` still behave.
3. **Phase 2:** apply the same state/style to `SelectionToolbar` (its fold animation rides the same captured source).
4. **Phase 3 (gated):** editor-sheet blurred scrim, only after cross-window source behavior is verified on device.
5. **Tests:** no semantics changes expected; existing `LibraryScreenTest`, `ReorderTest`, `ImageEditorSheetTest` must stay green; visual smoke on emulator-5554 (light/dark, high contrast, Material You, seeded busy images); frame-timing pass before merge.
6. **Tracker:** if adopted, IDEAS item 7 loses its Haze mention and the decision lands in `planning/implementation-plan.md` in the same commit (AGENTS tracker-freshness rule). This research commit does not touch trackers.
7. Rollout: commits on `haze-blur` only, owner reviews visuals on device before any merge; no push/merge from this branch's research.

## Implementation status (2027-01-01, branch `haze-blur`)

Owner decisions applied: library-only exception approved; readability-first tint; Phase 1+2 now, Phase 3 later; Haze pinned at 2.3.0 (re-verified as Maven latest, lastUpdated 2026-12-16); emulator-5554 verification sufficient with the honest perf caveat.

- **Dependencies:** `dev.chrisbanes.haze:haze` + `:haze-blur` 2.3.0 in `gradle/libs.versions.toml` and `app/build.gradle.kts` (`:app` only; `haze-blur` carries the typed `hazeBlur` modifier and style types, `haze` the source/state/Input API; both declared directly).
- **API verified at compile time (Haze 2, not the removed 1.x `hazeEffect`):** `rememberHazeState()`, `Modifier.hazeSource(state)` on the grid, `Modifier.hazeBlur(HazeInput.Sources(state), style)` on the header bar and on the chrome column (banner + tag filter + selection toolbar); style types `HazeBlurStyle { ... }` / `HazeColorEffect.tint` from `dev.chrisbanes.haze.blur`.
- **Layout restructure (required for content-under-glass):** with the old pinned-column layout, scrolling content never passed behind the header, so the glass had nothing to sample. The content Box is now full-bleed; the grid is a sibling behind the chrome column and its top `contentPadding` reserves the measured chrome height (`onGloballyPositioned` per frame, so banner/toolbar folds shift the first row in sync exactly like the old Column reflow). Resting geometry is unchanged. The chrome column carries the same glass so transit items stay hidden between chips; the header's blur modifier precedes `windowInsetsPadding` so the captured strip covers the status-bar inset.
- **Files:** new `ui/library/LibraryGlass.kt` (style seam: `rememberLibraryGlassStyle()`, keyed on `surfaceContainer` so theme flips rebuild it); `LibraryScreen.kt` (state + style + measured chrome height in `LibraryScreen`; `modifier` param on `LibraryHeaderBar`; `contentPadding` param on `LibraryGrid`; full-bleed Box, grid behind chrome, chrome column glass, header fill replaced by glass); `app/build.gradle.kts`, `gradle/libs.versions.toml`.
- **Style values (readability-first):** blur radius 24.dp, noise 0.12, `surfaceContainer` tint alpha 0.65 applied as both `colorEffects` tint and `fallbackColorEffect` (no-blur scrim stays in the same tonal family). Geometry untouched: 64dp header, status-bar insets, 16dp title inset, search pill/morph, testTags, fold animations.
- **Gates:** `detekt ktlintCheck :app:assembleDebug :core:test` green.
- **Emulator verification (emulator-5554, owner-restarted after the SEGV):** glass over scrolled content verified in light (`tmp/haze-blur/54-final-glass.png`, `59-end-final.png`), selection toolbar glass (`55`), search pill over glass (`56`), dark and Material You on the pre-restart instance (`18`, `20`). Connected suites on the restarted instance: `:app:connectedDebugAndroidTest` 230 tests / 0 failures; `:keyboard:connectedDebugAndroidTest` 41 / 0 (first keyboard run failed only because the app suite had uninstalled the app APK, so the provider probe saw no provider; reinstalling the app APK and rerunning passed). Smoke: scroll, search open/close, tag chips, selection enter/exit, IME banner CTA all behave; no crashes in logcat.
- **Emulator caveats (honest):** the restarted emulator's GPU is degraded (it SEGV'd once with texture errors); manual drags scroll roughly 1:5 of the drag distance even after cold start, so showcase scrolls needed multiple swipes; app-driven tests scroll normally. Connected-test lifecycles wiped app data mid-session (empty library), so the final state was re-seeded via the Settings switch. The enable-Reactum banner can persist despite Reactum being enabled and default (`ime list -a -s` confirms): `ImeStatus.kt` documents stale-list reads as a safe default that keeps the CTA active.
- **Phase 3 deferred:** editor-sheet blurred scrim not implemented; open questions moved to IDEAS item 13 (cross-window source verification, sheet pop-in interplay, reduced-motion scrim behavior).

## Open questions for owner

1. **Variant C exception:** the design guide says top bars share the canvas role and read seamless. A blurred translucent library header breaks that rule for one screen. Accept the library-only exception (settings stays seamless)?
2. **Look dial:** readability-first (heavier tint, near-scrim glass) vs showpiece (thinner tint, more imagery through)? Phase 1 defaults to readability-first.
3. **Scope:** header only, header + selection toolbar, or also the editor sheet scrim?
4. **Version pin:** 2.3.0 (current, tagged, changelog-only release) vs 2.2.0 (latest with a GitHub Release page)? Recommendation: 2.3.0, it fixes blur fallback and memory-trim issues directly relevant here.
5. **Perf verification device:** which real device for the frame-timing pass at implementation time (emulator GPU is not representative)?

## Sources

- Haze README, modules, download, license: https://github.com/chrisbanes/haze (main branch, fetched 2026-12-31)
- Haze docs (latest = 2.3.0): blur usage/API, material presets, Material 3 integration, platforms (Android 12+ default-on, scrim fallback ≤ API 30, `PlatformRenderEffect` = `android.graphics.RenderEffect` on API 31+), performance guide + benchmark results, recipes (scaffold chrome, nav transitions), changelog: https://chrisbanes.github.io/haze/latest/
- Haze 2.0 migration guide (Haze 1 → 2 API mapping): https://github.com/chrisbanes/haze/blob/main/docs/migrating-2.0.md
- Maven Central metadata (versions incl. 2.3.0, `lastUpdated 20261216`): https://repo1.maven.org/maven2/dev/chrisbanes/haze/haze/maven-metadata.xml
- Haze 2.3.0 Gradle module metadata (`haze-android` deps → CMP 1.13.0 → androidx ui 1.13.0) and `org.jetbrains.compose.ui:ui-android:1.13.0.module`: https://repo1.maven.org/maven2/
- Haze repo `gradle/libs.versions.toml` (AGP 9.5.3, Kotlin 2.4.21, CMP 1.13.0): https://github.com/chrisbanes/haze/blob/main/gradle/libs.versions.toml
- GitHub releases/tags API (2.3.0 tag exists, latest Release 2.2.0): https://api.github.com/repos/chrisbanes/haze/releases
- Repo: `AGENTS.md`, `docs/ui-design.md` (variant C, motion rules, §9 file map), `IDEAS.md` item 7, `gradle/libs.versions.toml` (BOM 2026.12.00), `app/build.gradle.kts` (compileSdk 37/37.1, minSdk 31), cached BOM pom (ui 1.13.1, material3 1.5.0), `LibraryScreen.kt`, `ImageEditorSheet.kt`, `PreviewSheet.kt`, `SettingsScreen.kt`, `BackupDialogs.kt`, `Theme.kt`

## Bottom fade trial (2027-01-01): dropped

Owner approved a trailing-only bottom edge fade for the library grid as a trial. Implemented
(grid-sibling overlay, `library-fade-bottom` tag, effects-spec alpha, reduced-motion snap),
gates and instrumented tests green (subset 37/0; full app suite 232/0 on the pre-wrapper
anchor), but the visual sign-off failed: the fade band anchors to the canvas bottom while the
tile viewport stops ~110px above it (drawer-handle strip zone), so the wash never overlaps the
clipped row in any scroll state — verified with a red-probe build and 2-column overflow. The
layout math is device-independent, so the feature would be invisible in production too.
Changes dropped pre-commit; branch stays at the Haze implementation. Re-trial would need the
band anchored to the grid viewport (measured inset), not the canvas bottom.
