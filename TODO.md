# TODO

## Post-0.6

1. [ ] F-Droid metadata and screenshots (deferred; post-0.3).
2. [ ] Replace or remove the bundled seed meme fixtures once library import/export works (e.g. a private test package); `app/src/debug/assets/seed_images/ATTRIBUTION.md` is the current stopgap. Unblocked: import/export landed (`planning/2026-12-29-plan-library-import-export.md`), so seed images can now travel as a restore fixture instead of bundled debug assets.
3. [x] Library: Haze blur polish — Phase 1 library header + Phase 2 selection toolbar now; Phase 3 image-editor-sheet scrim later. Add latest Haze (`dev.chrisbanes.haze:haze`, verified 2.3.0) dependency; shared rememberHazeState, `hazeSource` on scrolling library content, `hazeEffect` on header bar + selection toolbar using readability-first theme-aware style (`surfaceContainer` tint alpha ~0.65, blur radius ~24dp, noise ~0.12) and fallback tint; library-only exception to the seamless top-bar rule approved. Preserve header geometry (64dp bar, 16dp title inset), search/active-pill/morph behavior, status-bar/title/action contrast in light/dark/Material You, selection toolbar count/actions/fold, reduced-motion; do NOT blur dialogs, FAB, tiles, settings, keyboard, or editor sheet. Landed on main 2027-01-02; Phase 3 tracked in `IDEAS.md`.
4. [ ] Keyboard: Open Reactum tile content is too small at large keyboard sizes — the flower mark (and label) should scale to fill much more of the tile instead of staying tiny in a large square; review tile content sizing/layout across Short..Tall (and 1/2-row when merged), keep stock flower mark + "Open Reactum" label/contrast/accessibility/tap target/tile geometry, preserve preview/IME parity, update tests/docs/screenshots. (Owner report 2027-01-01; next release.)

