# TODO

## Post-0.2

Deferred NICE items from the pre-release audit at `planning/2026-12-28-pre-release-audit.md` and owner reports; completed 0.2 items pruned per BUILD.md "After publishing" (release history lives in GitHub Releases). Items are renumbered when the checklist is cleaned up after a release; refer to items by title in commits/docs.

1. [ ] Keyboard: user-selectable two-row (column-major) grid + size setting — post-first-release (decided 2026-12-26: one row, 144–160dp total surface; column-major keeps order→horizontal position stable across scroll)
2. [ ] F-Droid metadata and screenshots (deferred; post-0.2).
3. [ ] Replace or remove the bundled seed meme fixtures once library import/export works (e.g. a private test package); `app/src/debug/assets/seed_images/ATTRIBUTION.md` is the current stopgap. Unblocked: import/export landed (`planning/2026-12-29-plan-library-import-export.md`), so seed images can now travel as a restore fixture instead of bundled debug assets.
4. [ ] Library: two-state Import FAB — extended labeled `+ Import` FAB when the library is empty (clear first-run CTA), icon-only 56dp FAB with `contentDescription = "Import images"` once the library has images (covers less of the grid while keeping import discoverability). Idea approved 2026-12-30; not in 0.2; no implementation yet.
5. [ ] Merge the theme swap branch (`theme-reveal`) into main after 0.2 — circular theme-change reveal from the tap point (root GraphicsLayer snapshot + growing clip, 700ms tap window, MotionScheme spatial spring, reduced-motion bypass, rapid-tap restart); implemented and emulator-verified on the unpushed worktree branch (commits ad8b9f1 + d08f3f5, 17 instrumented tests, visual evidence in tmp/theme-reveal/); deliberately not part of 0.2.
6. [ ] Keyboard image-row edge fade pops in when scrolling starts — make the fade state transition smoothly from the first scroll (or be present at rest when the row is scrollable) instead of appearing abruptly out of nowhere; verify both scroll directions/RTL. (Owner report 2026-12-30; post-0.2.)
7. [ ] Tag/tab bar edge fade is asymmetric — right-edge fade appears while left-edge fade does not (even after scrolling); make both edge fades symmetric and driven by actual scroll position/overflow on all tag chip rows (Library filter chips and keyboard tag bar). (Owner report 2026-12-30; post-0.2.)
8. [ ] Library import feedback: skip the import snackbar for single-image imports — a success snackbar just for one image is noise; keep summary feedback for multi-image imports/failures only (or use a lighter single-image affordance). (Owner report 2026-12-30; post-0.2; no implementation yet.)
9. [ ] Library image info sheet: animate the sheet popping up when tapping a library image tile — add a purposeful open/close motion (M3 Expressive motion/spatial spring, reduced-motion respect, masked transition) instead of it appearing without a pop. (Owner report 2026-12-30; post-0.2; no implementation yet.)
