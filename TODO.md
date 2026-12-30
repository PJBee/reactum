# TODO

1. [x] **Priority:** Migrate image loading from Coil 2.7.0 to Coil 3 (`io.coil-kt.coil3` artifacts, `coil3.*` packages; shared loader registration, image decoder/GIF path, cache behavior). Coil 2.7.0 is the final 2.x release (July 2024); latest stable is 3.7.0.
2. [x] Track pre-release audit: `planning/2026-12-28-pre-release-audit.md` (main at `a0a4679`); release-hardening workstream started on main (audit F-01 excluded: Coil 3 is on the `coil3-migration` branch in a sibling worktree).

3. [x] **Priority:** Library import and export (backup & restore): export the whole library (images + Room DB metadata/tags/order + DataStore settings) as one ZIP via SAF (user picks destination: local, Drive, Nextcloud) and restore with validation; Auto Backup/dataExtractionRules as optional complement for Google-account devices (25 MB/app cap, excludes large libraries). Open questions: DB snapshot method (VACUUM INTO vs WAL-safe close), replace-vs-merge semantics (content-hash dedupe?), schema-version manifest, optional encryption. Also dedupe on import (content hash; decide which copy keeps tags/order). Landed on `library-import-export`: ZIP + `manifest.json` (no raw DB snapshot; see `planning/2026-12-29-plan-library-import-export.md`), validate-then-restore with Cancel/Merge/Replace, SHA-256 dedupe on every import path (schema 5 + backfill). Encryption deferred; `allowBackup` posture unchanged.
4. [ ] Keyboard: user-selectable two-row (column-major) grid + size setting — post-first-release (decided 2026-12-26: one row, 144–160dp total surface; column-major keeps order→horizontal position stable across scroll)
5. [x] Keyboard: fade the horizontal image row at the ends like the tag bar

## Post-0.2

Deferred NICE items from the pre-release audit at `planning/2026-12-28-pre-release-audit.md`.

6. [x] Disk-full and storage IO import error messaging (F-34)
7. [x] Baseline profile and macrobenchmark for IME cold start and first grid render (F-21)
8. [x] Configuration cache, Gradle build caching, and Gradle daemon JVM pin (F-13)
9. [x] Gradle wrapper `distributionSha256Sum` pin (F-14)
10. [x] Clipboard timeout and clearing, and FLAG_SECURE option for the IME window (F-26)
11. [x] Localization and RTL smoke check (F-38)
12. [x] Material 3 Expressive conformance review pass (F-43)
13. [ ] F-Droid metadata and screenshots (deferred; 0.2 candidate).
14. [ ] Replace or remove the bundled seed meme fixtures once library import/export works (e.g. a private test package); `app/src/debug/assets/seed_images/ATTRIBUTION.md` is the current stopgap. Unblocked: import/export landed (item 3; `planning/2026-12-29-plan-library-import-export.md`), so seed images can now travel as a restore fixture instead of bundled debug assets.
15. [ ] Library: two-state Import FAB — extended labeled `+ Import` FAB when the library is empty (clear first-run CTA), icon-only 56dp FAB with `contentDescription = "Import images"` once the library has images (covers less of the grid while keeping import discoverability). Idea approved 2026-12-30; not in 0.2; no implementation yet.
16. [ ] Merge the theme swap branch (`theme-reveal`) into main after 0.2 — circular theme-change reveal from the tap point (root GraphicsLayer snapshot + growing clip, 700ms tap window, MotionScheme spatial spring, reduced-motion bypass, rapid-tap restart); implemented and emulator-verified on the unpushed worktree branch (commits ad8b9f1 + d08f3f5, 17 instrumented tests, visual evidence in tmp/theme-reveal/); deliberately not part of 0.2.
17. [ ] Keyboard image-row edge fade pops in when scrolling starts — make the fade state transition smoothly from the first scroll (or be present at rest when the row is scrollable) instead of appearing abruptly out of nowhere; verify both scroll directions/RTL. (Owner report 2026-12-30; post-0.2.)
18. [ ] Tag/tab bar edge fade is asymmetric — right-edge fade appears while left-edge fade does not (even after scrolling); make both edge fades symmetric and driven by actual scroll position/overflow on all tag chip rows (Library filter chips and keyboard tag bar). (Owner report 2026-12-30; post-0.2.)
19. [ ] Library import feedback: skip the import snackbar for single-image imports — a success snackbar just for one image is noise; keep summary feedback for multi-image imports/failures only (or use a lighter single-image affordance). (Owner report 2026-12-30; post-0.2; no implementation yet.)
20. [ ] Library image info sheet: animate the sheet popping up when tapping a library image tile — add a purposeful open/close motion (M3 Expressive motion/spatial spring, reduced-motion respect, masked transition) instead of it appearing without a pop. (Owner report 2026-12-30; post-0.2; no implementation yet.)