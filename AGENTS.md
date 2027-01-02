# AGENTS.md

## Project Overview
- Reactum: Android keyboard (IME) whose keys are a scrollable grid of user-curated images; picking an image inserts it into the target app (Commit Content when the field accepts images, clipboard+prompt fallback).
- Companion app manages the library: import (photo picker / share-in), naming, flat tags, drag-reorder, search/filter; images copied into app-private storage + Room metadata DB, exposed over a signature-permission-guarded ContentProvider.
- Modules (single Gradle repo): `:core` (pure JVM — ImageSource plug-in contract + models, no `android.*`), `:keyboard-ui` (shared keyboard surface composable — grid + tag chips + action row; consumed by both `:keyboard` and `:app`'s preview), `:keyboard` (IME as an Android **library**, merged into `:app` — ONE installable APK / one package `app.pjb.reactum`; IME id `app.pjb.reactum/.keyboard.ReactumKeyboardService`), `:app` (companion, own library grid; depends on `:keyboard`). Details: `planning/implementation-plan.md`.

## Superpowers skills (REQUIRED — always use them)
- Before ANY response or action — including questions — check `.omp/skills/` for a matching skill and invoke it; if it might apply (≥1% chance), you MUST use it. Never skip this step, never rely on memory of a skill instead of reading it.
- **Debugging is non-negotiable:** for ANY bug, test failure, build failure, crash, or unexpected behavior — no matter how obvious it looks — invoke `systematic-debugging` and complete its Phase 1 (root-cause investigation) BEFORE proposing or writing any fix. Symptom patches are forbidden. This applies even when you are confident you know the cause; confidence is not evidence.
- Process skills before implementation skills: `brainstorming` before creative work, `systematic-debugging` before fixes, `tdd`/`test-driven-development` when building features.
- Verify with `verification-loop` / `verification-before-completion` before claiming work complete; commit only via `git-commit`.
- **Subagent concurrency (local models only):** the 2-subagent cap applies only to local-model (oMLX) agents — check `vibe_list` before spawning a local worker and queue remaining local work until the roster drops. Cloud-model workers have no cap and may run concurrently.

## Sources of truth
| Need | File |
|---|---|
| Architecture, phases, stack pins, risks | `planning/implementation-plan.md` |
| Research (IMEs, Morphe stack, licensing) | `planning/research.md` |
| Usage documentation; UI design guidance | `docs/` (M3 Expressive: `docs/ui-design.md`) |
| Build, release, benchmark, publishing | `BUILD.md` |
| Next steps | `TODO.md` |
| Deferred features | `IDEAS.md` |

## Tracker freshness (REQUIRED of every agent)
- Any change that alters scope MUST update the matching tracker IN THE SAME COMMIT:
  - Feature/decision deferred → add a one-line entry to `IDEAS.md` (include the key open question).
  - Idea promoted into scope → remove its `IDEAS.md` line and reflect it in `planning/implementation-plan.md`.
  - Work completes a `TODO.md` item → check it off `[x]` in the same commit (verify completion first, e.g. against git state).
  - Completed item discovered after the fact → check it off with a docs commit; never leave `[ ]` on done work.
- Clean `TODO.md` before each release (BUILD.md, "Before tagging"); GitHub Releases and git are the record, checked boxes are clutter.
- `TODO.md` = ad-hoc next steps only; roadmap items live in the plan's phases — do not duplicate plan phases into TODO.md.
- `IDEAS.md` = deferred backlog; do not duplicate settled plan content; prune entries that become obsolete.

## Commits
- **Questions are not work orders (owner rule 2027-01-01):** when the owner asks a question (e.g. "should we…?", "what if…?", "can we…?", "what are you implementing?"), answer first with a recommendation/tradeoffs and wait for an explicit "do it"/"go ahead"/"yes" before editing code, building/installing, moving worktrees/layouts, or changing emulator state. Never start (or dispatch) implementation from a question alone.
- Always use Conventional Commits (`feat:`, `fix:`, `chore:`, ...).
- Always commit via the `git-commit` skill; never hand-write commit messages or run `git commit` directly.
- Docs-only commits (`*.md`, `docs/**`, `planning/**`, `LICENSE`) skip CI via `.github/workflows/ci.yml` `paths-ignore` — no need to wait on CI for docs-only changes.
- **Commit after every task:** once a task (feature, fix, refactor, investigation with a result) is complete and verified, commit it immediately — don't batch unrelated work or leave verified changes uncommitted across tasks.
- **Feature branches (REQUIRED, owner rule 2027-01-01):** all new feature work starts from `main` on a new local worktree + feature branch (`git worktree add -b <slug> ../reactum-<slug> main`); keep root main clean/shippable and never implement features directly on main. Keep branches local/unpushed until owner review/merge; after merging fast-forward main, remove the worktree and delete the branch. Docs/tests/planning chores that don't change app behavior may still go straight to main after verification.

## Versioning
- `versionName` is `<major>.<minor>` for feature releases (e.g. `0.1`, `0.2`). Fix-only releases append a numeric patch starting at 1 (`0.1.1`, `0.1.2`, `0.2.1`); a `.0` patch is never used (`0.1.0` does not exist). A new minor release drops the patch. `1.0` marks the first stable release; the major is bumped only for a new product generation ("Reactum 2" becomes `2.0`, and the patch scheme continues there, e.g. `2.0.1`). This scheme is intentionally not strict SemVer because base releases omit the patch. The first release is `0.1`, and the project stays 0.x until the user declares the app stable (user rule 2026-12-28).
- `versionCode` is a literal positive integer that never regresses and increments by 1 for every published release, independent of the patch number. `versionCode` and `versionName` stay literals in `app/build.gradle.kts`: the release workflow greps the literal `versionName = "..."` and F-Droid reads static metadata.
- Tag `v<versionName>` and APK `reactum-<versionName>.apk`; Settings and the release notes show the same string.
- 0.x release cadence (owner rule 2027-01-01): feature-gated, not time-gated — cut a minor feature release as soon as a coherent, verified, user-visible change set lands on `main`; patches (`0.x.y`) only for fixes worth shipping early; non-user-visible work rides along with the next release; keep coupled features together; release = version bump + concise notes + full QA + TODO cleanup + tag. Full rule: BUILD.md "Publishing a release".
- Debug builds append `-dev` to the versionName via `versionNameSuffix` (e.g. `0.1-dev`); debug builds are not release versions and never get tags, release APK names, or release-notes entries.

## Build & Test
- **Read `BUILD.md` before build work:** before any build, release, benchmark/baseline-profile, publishing, or build-troubleshooting task, read `BUILD.md` — canonical commands, release signing/publishing steps, pre-release checklist, and post-publish housekeeping.
- Full build: `./gradlew build` (green required at every task boundary). ktlint + detekt gate the build (violations fail it); fix formatting with `./gradlew ktlintFormat`, then re-check with `./gradlew detekt ktlintCheck`.
- Pure-JVM unit tests (`:core`): `./gradlew :core:test`.
- Instrumented tests (emulator required). `:app` runs as TWO split invocations for fast iteration (UI/Compose vs data+provider; full suite still available for task boundaries):
  - Connected runs disable device system animations automatically (`testOptions.animationsDisabled = true` in `:app`/`:keyboard` — AGP passes `--no-window-animation` to `am instrument` and restores the device's animation scales afterwards); no manual adb animation settings needed, and app runtime behavior is unchanged.
  - Data + provider: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.pjb.reactum.data.DebugSeederTest,app.pjb.reactum.data.ImportFailureKindTest,app.pjb.reactum.data.RepositoryTest,app.pjb.reactum.data.backup.BackupArchiveTest,app.pjb.reactum.data.backup.LibraryExporterTest,app.pjb.reactum.data.backup.RestoreTest,app.pjb.reactum.data.db.DaoTest,app.pjb.reactum.data.db.LibraryMigrationTest,app.pjb.reactum.data.import.ImageImporterTest,app.pjb.reactum.data.prefs.SettingsRepositoryTest,app.pjb.reactum.data.source.LocalLibrarySourceTest,app.pjb.reactum.provider.ProviderContractTest`
  - UI/Compose: `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.pjb.reactum.ui.NavigationTest,app.pjb.reactum.ui.debug.KeyboardTestScreenTest,app.pjb.reactum.ui.import.ShareReceiveTest,app.pjb.reactum.ui.library.LibraryRecreateTest,app.pjb.reactum.ui.library.ReorderTest,app.pjb.reactum.ui.library.LibraryScreenTest,app.pjb.reactum.ui.library.ImageEditorSheetTest,app.pjb.reactum.ui.preview.PreviewPanelTest,app.pjb.reactum.ui.settings.SettingsScreenTest,app.pjb.reactum.ui.settings.BackupDialogsTest,app.pjb.reactum.ui.tags.TagManagerTest,app.pjb.reactum.ui.theme.ThemeRevealTest`
  - For `:app` UI test runs keep the system IME default (Reactum-as-default shows the IME on TextField focus and displaces bottom sheets → flaky); set Reactum default only for IME verification runs.
  - Full `:app` suite (boundaries): `./gradlew :app:connectedDebugAndroidTest`; also `./gradlew :keyboard:connectedDebugAndroidTest` (`:keyboard` is a library: its tests are self-instrumented — the test APK carries the library + debug manifest — and only need `app-debug.apk` installed for provider-backed tests). Live per-test names while a suite runs: `adb logcat -s TestRunner:I` (runner logs `started:`/`finished:` per test); the on-screen UI storm is otherwise unlabelled. `:app` connected runs UNINSTALL the tested APKs afterwards: reinstall `app-debug.apk` + the `:app` androidTest APK before IME work, or the IME disappears from the system keyboard list. The library is left EMPTY — seeding is opt-in via the Settings "Seed demo images" switch (`DebugSeeder`), so no re-seed step is needed.
- Debug APKs: `app/build/outputs/apk/debug/app-debug.apk` (single APK — `:keyboard` is a library, produces no APK).
- Scratch artifacts (screenshots, uiautomator dumps, extracted jars, one-off scripts) go in `tmp/` at the repo root (gitignored) — never `/tmp`.
- Launch rule (companion app): `adb install -r app/build/outputs/apk/debug/app-debug.apk` then `adb shell monkey -p app.pjb.reactum -c android.intent.category.LAUNCHER 1`.
- Benchmarks/baseline profile (`:benchmark`): see BUILD.md "Benchmarks and baseline profiles". Emulator-only runs; suppress-emulator error already configured. `:app:connectedDebugAndroidTest`-style runs uninstall the tested APK — reinstall after IME work.
- Signing: `:app` signs the single APK (debug key by default); release reads gitignored `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). When absent, release builds FAIL (including keystore-less `./gradlew build` / `assemble`, which fail at release packaging) unless `-PallowDebugSignedRelease=true` explicitly opts into a debug-signed release (logs `Reactum release signing: DEBUG KEY`); `:app:assembleDebug` and the CI gate tasks work fine without a keystore. `:keyboard` is a library and has no signing config.

## Kotlin/Android work
- Before Kotlin/Android tasks, read the relevant project skills in `.omp/skills/`: kotlin-patterns, kotlin-testing, kotlin-coroutines-flows, hexagonal-architecture, android-clean-architecture, coding-standards.
- **Geometry/magic numbers:** every magic number or formula in code carries an inline comment stating what it is and why (named constants over bare literals; derived values show their formula).

## Library docs & examples (REQUIRED)
- Mobile app libraries change quickly: NEVER rely on innate knowledge for how a library works (APIs, options, defaults, versions, deprecations).
- Look up current docs via Context7 (`mcp__context7_resolve_library_id` → `mcp__context7_query_docs`) before writing code that uses a library, and find usage examples in credible GitHub repos (official androidx/kotlin repos, etc.) before guessing at idioms.
- Lookup order (user-mandated 2026-12-27): 1. current docs first — Context7 / official site / release notes for the RESOLVED version; 2. credible GitHub examples for idioms docs don't cover; 3. decompile the artifact (Gradle-cache aar + javap) ONLY as last resort — when docs are silent/contradictory or to confirm what the exact resolved artifact ships — and say so in the report.

## UI design
- Before UI work, read `docs/ui-design.md` — situation→component selection guide for Compose material3 APIs, derived from `.omp/skills/material-expressive-skill`.
- **Motion is a default, not optional polish:** M3 Expressive motion is core to the design language. For any interaction or state change (opening/closing sheets, dialogs, menus, expanding/collapsing the search bar, selection/filter chip changes, theme/color swaps, list reorder/drop, navigation/preview transitions), consider and normally add purposeful motion using `MaterialTheme.motionScheme` spatial/effects tokens (no hand-rolled curves unless justified); snap under reduced motion (`ValueAnimator.areAnimatorsEnabled()`); verify the motion on emulator/tests. Avoid jarring instant swaps unless there is a concrete reason (owner directive 2026-12-30).