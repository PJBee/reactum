# TODO

- [x] **Priority:** Migrate image loading from Coil 2.7.0 to Coil 3 (`io.coil-kt.coil3` artifacts, `coil3.*` packages; shared loader registration, image decoder/GIF path, cache behavior). Coil 2.7.0 is the final 2.x release (July 2024); latest stable is 3.7.0.
- [x] Track pre-release audit: `planning/2026-12-28-pre-release-audit.md` (main at `a0a4679`); release-hardening workstream started on main (audit F-01 excluded: Coil 3 is on the `coil3-migration` branch in a sibling worktree).

- [ ] **Priority:** Library import and export (backup & restore): export the whole library (images + Room DB metadata/tags/order + DataStore settings) as one ZIP via SAF (user picks destination: local, Drive, Nextcloud) and restore with validation; Auto Backup/dataExtractionRules as optional complement for Google-account devices (25 MB/app cap, excludes large libraries). Open questions: DB snapshot method (VACUUM INTO vs WAL-safe close), replace-vs-merge semantics (content-hash dedupe?), schema-version manifest, optional encryption. Also dedupe on import (content hash; decide which copy keeps tags/order).
- [ ] Keyboard: user-selectable two-row (column-major) grid + size setting — post-first-release (decided 2026-12-26: one row, 144–160dp total surface; column-major keeps order→horizontal position stable across scroll)
- [ ] Keyboard: fade the horizontal image row at the ends like the tag bar

## Post-0.1

Deferred NICE items from the pre-release audit at `planning/2026-12-28-pre-release-audit.md`.

- [ ] Disk-full and storage IO import error messaging (F-34)
- [ ] Baseline profile and macrobenchmark for IME cold start and first grid render (F-21)
- [ ] Configuration cache, Gradle build caching, and Gradle daemon JVM pin (F-13)
- [ ] Gradle wrapper `distributionSha256Sum` pin (F-14)
- [ ] Clipboard timeout and clearing, and FLAG_SECURE option for the IME window (F-26)
- [ ] Localization and RTL smoke check (F-38)
- [ ] Material 3 Expressive conformance review pass (F-43)
- [ ] F-Droid metadata and screenshots (deferred; 0.2 candidate).
- [ ] Replace or remove the bundled seed meme fixtures once library import/export works (e.g. a private test package); `app/src/debug/assets/seed_images/ATTRIBUTION.md` is the current stopgap.