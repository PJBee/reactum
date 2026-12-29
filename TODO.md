# TODO

- [x] **Priority:** Migrate image loading from Coil 2.7.0 to Coil 3 (`io.coil-kt.coil3` artifacts, `coil3.*` packages; shared loader registration, image decoder/GIF path, cache behavior). Coil 2.7.0 is the final 2.x release (July 2024); latest stable is 3.7.0.
- [x] Track pre-release audit: `planning/2026-12-28-pre-release-audit.md` (main at `a0a4679`); release-hardening workstream started on main (audit F-01 excluded: Coil 3 is on the `coil3-migration` branch in a sibling worktree).

## 0.1 release checklist

Pre-release work from the audit at `planning/2026-12-28-pre-release-audit.md`. Completed items are checked off in the same commit as the change. Device, instrumented, and final-artifact items stay unchecked until they run against the shipped build.

- [x] Coil 3 migration merged from the `coil3-migration` branch (owner/other worker; tracked by the Priority item above).
- [x] Release artifact rebuilt from the release tag after all fixes and the Coil 3 merge, then SHA-256 and release notes regenerated from that artifact.
- [x] Instrumented test pass (both batches in AGENTS.md plus `:keyboard:connectedDebugAndroidTest`) on an emulator. Verified 2026-12-28 on emulator-5554: `:app` data/provider 69/69, `:app` UI 101/101, `:keyboard` 26/26.
- [x] Manual device pass per `docs/device-verification.md`, including the TalkBack grid pass. Phone pass 2026-12-28/29 on <device-model> (TalkBack basic pass; native password field unverified visually, FLAG_SECURE).
- [x] GitHub release secrets set up by the owner (keystore secrets documented in BUILD.md) and the first tag-triggered release run verified.
- [ ] F-Droid metadata and screenshots (deferred; 0.2 candidate).
- [x] detekt kept on 2.0.0-alpha.8 by owner decision (2026-12-28): no stable 2.x exists; do not downgrade to 1.23.8. Decision recorded in `gradle/libs.versions.toml`.
- [x] UI rewrite Phase 1 — Library + nav (contracts: `planning/ui-rewrite-plan.md` Task 1.1; gate: screenshots approved)
- [x] UI rewrite Phase 2 — onboarding/import/preview/tags/edit-sheet (plan Task 2.1–2.5; gate: screenshots approved)
- [x] UI rewrite Phase 3 — settings rebuilt from scratch (plan Task 3.1; gate: screenshots approved)
- [x] UI rewrite Phase 4 — keyboard grid surface + picker-ui dissolution (plan Task 4.1–4.2; gate: screenshots approved, then merge `ui-rewrite` → main)
- [x] Code review: fix duplicate import + misindented AnimatedContent lambdas in ImageEditorSheet.kt
- [x] Code review: strip debug scaffolding (createdAtMs + Log.i calls) from ReactumKeyboardService.kt
- [x] Code review: delete dead FALLBACK_PROMPT/REJECTED_MESSAGE constants in InsertionController.kt
- [x] Code review: delete never-instantiated KeyboardLibrarySource adapter in LibraryClient.kt
- [x] Code review: delete picker-ui duplicates TagChipRow.kt/SkeletonGrid.kt in app/ui/components — N/A: picker-ui was dissolved in the rewrite; the app-local copies are now the only source, nothing to dedupe
- [x] Code review: remove 5 dead string entries from app strings.xml — 4 removed; `about_title` is referenced by the rewritten SettingsScreen, so it stays
- [x] Code review: fix misplaced KDoc in ImageGrid.kt and PreviewPanel.kt — PreviewPanel fixed; ImageGrid half N/A (picker-ui dissolved, file gone)
- [x] Code review: unify test seed/navigation duplication into UiTestFixtures (RepositoryTest, DaoTest, LibraryScreenTest, etc.)
- [x] Code review: sweep fully-qualified inline references to imports across TagManagerScreen, SettingsScreenTest, ServiceSmokeTest, etc. — LibraryScreen.kt SemanticsProperties ref already gone in the rewrite (N/A); rest swept
- [x] Code review: replace magic numbers/strings with shared constants (72.dp grid cell, WhileSubscribed timeout, image/*, pendingDelete!!, getParcelableExtra)
- [x] Linter setup: ktlint + detekt wired into build (ktlint_official style, max_line_length 120, fix-all-now sweep), AFTER UI rewrite completes (decided 2026-12-21)
- [x] Unify grid columns: library screen and keyboard IME grid share one column-count setting (2/3/4/5 columns, user-selectable)
- [x] Round the corners of grid images in the library screen and keyboard IME grid (clip tiles to a shape token)
- [x] Consolidate to ONE installable APK (user decision: user must never install two apps): `:keyboard` → Android library merged into `:app` (package `app.pjb.reactum`); signature-permission guard degraded to an internal seam (same UID/cert — permission kept as documented boundary, plan §4); IME id `app.pjb.reactum/.keyboard.ReactumKeyboardService`; keyboard debug harness activities merge into the app debug APK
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