# M3 Expressive API experiment plan

> **For agentic workers:** execute this plan task-by-task in the `reactum-m3e-prototype` git worktree on branch `m3e-prototype` (created from root `main` at `9a5b575`). Steps use checkbox (`- [ ]`) syntax for tracking.
>
> Location note: saved under `planning/` per repo convention.
>
> Execution location: prototype code lives ONLY in the sibling `../reactum-m3e-prototype` worktree (a directory next to the root repo) on branch `m3e-prototype`. The root repo stays on `main` and receives only this docs-only plan. The branch is the artifact: no auto-merge to `main`; only owner-accepted pieces are later cherry-picked into contained wrappers. Before the first release-signing build in the worktree, copy the gitignored local files from the root repo: `local.properties`, `keystore.properties`, `reactum-release.jks`.

**Goal:** Prototype all four deferred M3 Expressive APIs (AppBarWithSearch, LoadingIndicator, LinearWavyProgressIndicator, MaterialShapes) against the real Reactum surfaces they would replace, capture visual and functional evidence on an emulator, and hand the owner a per-API adopt/reject/defer recommendation backed by screenshots. Nothing touches `main` until the owner decides each API.

**Architecture:** Isolation by worktree plus debug-only containment. A debug-only "M3E preview" screen (debug source set, debug-gated nav route + debug-menu entry following the existing `KeyboardTestScreen` pattern) shows all four APIs side by side, in light and dark. The four candidate variants are ALSO swapped into the real screens on the branch (Library top bar/search, Library first-load state, backup progress dialog, empty-state hero) so screenshots are realistic, with each swap confined to a commented branch-only wrapper. Experimental opt-ins are localized per file or per call (`@OptIn`); no experimental code enters `:core`, `:keyboard`, `:keyboard-ui`, or any release-reachable path; the release variant must still build on the branch.

**Tech Stack:** Kotlin 2.5.0 / AGP 9.5.3, Gradle 9.9.4, Compose BOM `2026.12.00` (material3 1.5.0 stable, the latest stable as of 2026-12-29; 1.6.0 is alpha01 only), `androidx.graphics:graphics-shapes` transitive (no new artifacts), minSdk 31, compileSdk 37.1, JVM toolchain 17, ktlint + detekt gate. No dependency bumps.

**Spec:** the owner-agreed design from the 2026-12-29 grilling, recorded in "Agreed decisions" below (fixed; this plan does not re-litigate them).

## Global constraints

- Worktree-only prototype execution: branch `m3e-prototype` in the sibling `../reactum-m3e-prototype` worktree; root repo untouched on `main` except this plan doc; never merge the branch; never force-push.
- `./gradlew build` (ktlint + detekt gate it) and `:app:lintRelease` green on the branch at every task boundary; fix formatting with `./gradlew ktlintFormat`, re-check with `./gradlew detekt ktlintCheck`. Release packaging fails without `keystore.properties` unless `-PallowDebugSignedRelease=true` is passed explicitly (AGENTS.md), so copy the local files into the worktree first.
- Emulators: `emulator-5554` is owned by the `headed-emulator` worker (owner is viewing a headed debug build there): never touch it, never install on it, never test on it. The physical phone is off-limits. Prototype verification runs on a SEPARATE second emulator instance (`-read-only` on port 5556, `ANDROID_SERIAL=emulator-5556`). Per `~/.omp/agent/RULES.md`: always `-gpu host`, never software rendering; shut down the instance you started when done. If the AVD lock or port blocks the second instance, defer emulator screenshots and report instead of touching 5554.
- No new dependencies and no version bumps: the resolved BOM already ships all four APIs; `graphics-shapes` is transitive. Per-call `@OptIn` only, no file-wide suppression unless the file is a dedicated experimental wrapper.
- Experimental code stays in branch-only wrapper files; `:core`, `:keyboard`, `:keyboard-ui` are untouched; the debug preview screen is unreachable in release (debug source set + `BuildConfig.DEBUG` gating, same pattern as the existing debug menu at `LibraryScreen.kt:437`).
- Every magic number or formula in code carries an inline comment (named constants over bare literals) (AGENTS.md).
- Scratch artifacts (screenshots, screenrecords, logs, uiautomator dumps) go in `tmp/m3e-prototype/` at the ROOT repo (gitignored) so the owner finds them, never `/tmp` (AGENTS.md).
- Commit after every task via the `git-commit` skill, Conventional Commits subject; never hand-write `git commit`; the branch is not pushed unless the owner asks (AGENTS.md forbids pushing prototype work by default).
- Library behavior questions: current docs first (Context7 / official docs / release notes for resolved material3 1.5.0), credible GitHub examples second, artifact decompile last resort with a stated source (AGENTS.md lookup order). The resolved 1.5.0 sources are already extracted under `tmp/m3research/commonMain/androidx/compose/material3/` in the root repo for signature verification.

## Agreed decisions (fixed, from the 2026-12-29 grilling)

1. Prototype all four APIs individually; judge each adopt/reject/defer on visual/functional comparison on real Reactum surfaces plus screenshots, not just compilation.
2. Isolation via worktree `m3e-prototype`; no prototype code on `main`; branch is the artifact; no auto-merge; accepted pieces later cherry-picked into contained wrappers.
3. Targets: AppBarWithSearch for the Library top area/search; LoadingIndicator for the Library first-load state (replacing SkeletonGrid); LinearWavyProgressIndicator in BackupProgressDialog; MaterialShapes (`Flower`) for the EmptyState hero, tied to the app's flower mark, never gratuitous decoration. An API that does not fit gets tested in the preview screen and marked rejected.
4. No dependency bumps (BOM `2026.12.00`, material3 1.5.0); per-call `@OptIn` only.
5. Containment if accepted: one focused wrapper composable/file plus localized `@OptIn`; keep the non-experimental fallback where practical; docs, accessibility semantics, and tests accompany adoption. The prototype models this containment so adoption review is realistic.
6. Deliverables: this plan on `main`; the prototype branch; screenshots/screenrecords in root `tmp/m3e-prototype/`; a per-API recommendation table; the owner reviews screenshots and decides each API before anything touches `main`.

## Verified API facts (resolved material3 1.5.0, verified against extracted sources, 2026-12-29)

| API | Opt-in in 1.5.0 | Signatures (essentials) | Notes |
|---|---|---|---|
| `LinearWavyProgressIndicator` / `CircularWavyProgressIndicator` | NONE (ungated in the resolved artifact; `WavyProgressIndicator.kt` carries no experimental annotation) | `LinearWavyProgressIndicator(progress: () -> Float, modifier, color, trackColor, stroke, trackStroke, gapSize, stopSize, amplitude, wavelength, waveSpeed)` + indeterminate overload; defaults in `WavyProgressIndicatorDefaults` | Fixed linear size 240dp; circular uses WaveSize tokens. Emits ProgressBarRangeInfo semantics. The skill matrix (`.omp/skills/material-expressive-skill/references/api-version-matrix.md`) names these "WavyLinear/WavyCircularProgressIndicator", which is wrong; correct it if the matrix is touched (docs fix rides with adoption, not this plan). |
| `LoadingIndicator` / `ContainedLoadingIndicator` | `@ExperimentalMaterial3ExpressiveApi` on all four public overloads | `LoadingIndicator(progress: () -> Float, modifier, color, polygons)` + indeterminate `LoadingIndicator(modifier, color, polygons)`; `ContainedLoadingIndicator` adds `containerColor`/`containerShape` | `polygons` needs at least 2 items (IllegalArgumentException otherwise); defaults `LoadingIndicatorDefaults.Determinate/IndeterminateIndicatorPolygons`; implemented on Morph. |
| `AppBarWithSearch` | `@ExperimentalMaterial3Api` (NOT the expressive opt-in) | `AppBarWithSearch(state: SearchBarState, inputField: @Composable () -> Unit, modifier, navigationIcon, actions, shape, colors = SearchBarDefaults.appBarWithSearchColors(), tonalElevation, shadowElevation, contentPadding, windowInsets, scrollBehavior)` | State: `rememberSearchBarState(initialValue, animationSpecForExpand/Collapse)`; input: `SearchBarDefaults.InputField(textFieldState, searchBarState, onSearch, ...)`. `TopSearchBar` is deprecated and renamed to this. Expanded variants exist (`ExpandedFullScreenSearchBar`, `ExpandedDockedSearchBar(WithGap)`). Biggest-risk item: placement, semantics, and the IME-strip interaction. |
| `MaterialShapes` | `@ExperimentalMaterial3ExpressiveApi` on the sealed class and all helpers | 35 `RoundedPolygon` companion values including `Flower` (`MaterialShapes.kt:304`); helpers `Morph.toPath(progress, path, startAngle)`, `RoundedPolygon.toPath(startAngle)`, `RoundedPolygon.toShape(startAngle): Shape`, all `@Composable` | Use `Flower.toShape()` tied to the app's flower mark for the empty-state hero; guide `docs/ui-design.md` forbids ad-hoc decorative shapes, so meaningful use only. |

Stack facts: Compose BOM `2026.12.00` resolves material3 1.5.0 (latest stable 2026-12-29; developer.android.com updated 2026-12-16). `MotionScheme.expressive()` is already active (`ui/theme/Theme.kt:72`). `docs/ui-design.md:5` currently claims the `Wavy*` indicators are experimental in 1.5.0, which the artifact contradicts (ungated); flag in the report, fix only with adoption.

## Candidate surfaces (current code at `9a5b575`)

| API | Surface | Current code |
|---|---|---|
| AppBarWithSearch | Library top area + search | `TopAppBar` at `ui/library/LibraryScreen.kt:262-296` (title + debug menu + settings icon); search pill in the content column at `:342` via `SearchField` (`ui/library/LibrarySearchField.kt`, testTag `search-field`, 300ms debounce `SEARCH_DEBOUNCE_MS` `LibraryScreen.kt:691`); IME-helper strip above the focused field `:333-341` |
| LoadingIndicator | Library first-load state | `LibraryScreen.kt:360-361`: `if (state.loading && state.images.isEmpty()) SkeletonGrid()`; `ui/components/SkeletonGrid.kt` static gray cells (12 cells, `surfaceVariant` 50% alpha); loading flag from `ui/library/LibraryViewModel.kt:45,122` |
| LinearWavyProgressIndicator | Backup progress dialog | `ui/settings/LibraryBackup.kt:273-290` `BackupProgressDialog` with `LinearProgressIndicator(progress = { progress })` at `:283`; invoked for export `:186-189` and restore `:218-221`; the only progress indicator in the app |
| MaterialShapes | Empty-state hero | `EmptyState()` at `ui/library/LibraryScreen.kt:678-689` (headline text only, `empty_library_hero`); keyboard empty/disabled states at `keyboard-ui` `KeyboardPanel.kt:178-186,208-224`; settings footer `:865-867` |

Affected tests: `LibraryScreenTest.kt` (`searchFieldSitsBelowTopAppBar` at `:564-578` needs rewrite/retirement for the AppBarWithSearch variant; IME-strip test `:91-97`; typing-filters test `:110-113`); `SettingsScreenTest.kt:158-163` (backup rows). Branch-local test updates are expected and documented, not adopted silently.

## Experiment tasks

### Task 1: worktree and build setup

- [x] Create worktree: `git worktree add -b m3e-prototype ../reactum-m3e-prototype main` from the root repo.
- [x] Copy `local.properties`, `keystore.properties`, `reactum-release.jks` from root into the worktree (gitignored; verify the keystore path resolves; never print secrets).
- [x] Baseline: `./gradlew build` and `:app:lintRelease` green before any prototype code.

### Task 2: debug-only M3E preview screen

- [x] New preview screen in the debug source set (`app/src/debug/kotlin/.../ui/debug/M3EPreviewScreen.kt`) showing all four APIs: AppBarWithSearch demo bar (reuses the real library wrapper), LoadingIndicator determinate + indeterminate (+ Contained variant), LinearWavyProgressIndicator determinate + indeterminate, MaterialShapes `Flower` static hero + animated Flower-to-Sunny morph, with a light/dark toggle (dynamic color skipped).
- [x] Reachable only in debug: nav route in `ReactumNav.kt` guarded like the existing `ROUTE_KEYBOARD_TEST` (registered via a debug-source-set startup provider + `M3EPreviewHook`), entry as a third `DropdownMenuItem` in the library debug menu (`DebugMenuAction`, testTag `debug-menu-m3e-preview`), all inside `BuildConfig.DEBUG` paths. Release APK verified to contain no preview screen or provider.
- [x] Compose `@Preview` function for the preview screen (IDE preview; light).
- [x] Semantics check: progress indicators expose ProgressBarRangeInfo (verified in resolved 1.5.0 source: `LoadingIndicator.kt:290-297`, `WavyProgressIndicator.kt:178-188`); the search demo keeps text/testTag semantics (testTag + persistent contentDescription on the input field); decorative shapes are not announced (no contentDescription on the hero/morph).
- [x] Commit.

### Task 3: AppBarWithSearch variant (highest risk)

- [x] Wrapper file `ui/library/LibrarySearchBarVariant.kt` (branch-only, commented): `AppBarWithSearch` with `rememberSearchBarState`, `SearchBarDefaults.InputField`, the existing `search-field` testTag, 300ms debounce via `snapshotFlow` + `collectLatest` wired to `viewModel::onSearch`, IME search action commits immediately, settings/debug actions preserved, `ExperimentalMaterial3Api` opt-in localized to the wrapper.
- [x] Swap into `LibraryScreen`: the `TopAppBar` (title dropped, no title slot on the component) + in-column `SearchField` replaced by the variant behind a commented branch-only swap; tag chip row stays in the content column below the bar.
- [x] Decide and document: IME-strip behavior preserved by contract (focus callback + `search-focused` testTag unchanged, confirmed green on-device); the app-name title is sacrificed (the component has no title); filtering identical (same VM path, same debounce, confirmed on-device via `typingSearchFiltersByName`).
- [x] Update `LibraryScreenTest.kt` branch-locally: `searchFieldSitsBelowTopAppBar` rewritten as `searchFieldSharesTopBarRowWithSettingsAction` (the search field is now part of the bar; the old inset assertion no longer applies); typing/IME-strip tests kept as-is.
- [x] Screenshots captured on a cloned headless emulator (Task 7 workaround): `tmp/m3e-prototype/appbar-populated-light.png` (populated grid under the bar), `appbar-filtering-light.png` (query + filtered result + clear button), `shapes-emptystate-light.png` (empty state). IME-visible capture limited: the headless clone's soft-keyboard window does not render in screencaps under `input tap` focus (selection popup intercepts); `appbar-ime-reactum-light.png` shows the strip region with Reactum selected, and the strip contract is covered by the green instrumented test.
- [x] Commit.

### Task 4: LoadingIndicator variant

- [x] Wrapper file `ui/components/LibraryLoadingVariant.kt` (branch-only): indeterminate `LoadingIndicator` replacing `SkeletonGrid()` at the first-load branch, opt-in localized, ProgressBarRangeInfo semantics verified in source, `SkeletonGrid` kept in the file for A/B fallback.
- [x] First-load is fast on a seeded library: preview screen carries the determinate + indeterminate + contained evidence; no production latency added.
- [x] Screenshots: preview screen covers determinate + indeterminate + contained (`preview-light.png`, `preview-dark.png`); real first-load was too fast to catch on the seeded clone, per the plan's fallback.
- [x] Commit.

### Task 5: LinearWavyProgressIndicator variant

- [x] Wrapper swap in `LibraryBackup.kt`: `LinearWavyProgressIndicator(progress = { progress })` in `BackupProgressDialog`, no opt-in needed (ungated), comment noting the ungated status and the fixed 240dp container width.
- [x] Screenshots: the real export dialog flashed in under a second on the 9-file seeded library (recording `wavy-export-dialog.mp4` caught only the SAF save picker); the preview screen carries the determinate + indeterminate wavy evidence (`preview-light.png`, `preview-dark.png`). Export flow itself verified end-to-end (backup zip produced).
- [x] Note in the report: `docs/ui-design.md:5` and the skill api-version-matrix naming/gating corrections ride with adoption.
- [x] Commit.

### Task 6: MaterialShapes empty-state hero

- [x] Wrapper file `ui/library/EmptyStateHero.kt` (branch-only): `MaterialShapes.Flower.toShape()` as a 96dp hero above the `EmptyState()` headline (tied to the app's flower mark, `docs/ui-design.md` §8), shape not announced by TalkBack (no semantics), headline preserved; text-only hero is the fallback (one call to revert).
- [x] Screenshots: empty library with the Flower hero (`shapes-emptystate-light.png`); dark variant of the hero rides the preview screen toggle (`preview-dark.png` shows the dark palette; the real-surface dark hero was not captured separately, noted as a limitation).
- [x] Commit.

### Task 7: emulator verification and evidence

- [x] Concurrent instance workaround: `-read-only` is unusable while the owner's 5554 instance runs without it, so a temporary cloned AVD (`Pixel_10_Pro_m3e`, copy of the original plus `.ini`) ran headless on port 5556 with `-gpu host`; the original AVD and 5554 were never touched, and the clone was deleted afterwards.
- [x] `ANDROID_SERIAL=emulator-5556`: branch debug + androidTest APKs installed; `LibraryScreenTest` + `SettingsScreenTest` ran green: 37 tests, 0 failures, 0 errors, including the rewritten `searchFieldSharesTopBarRowWithSettingsAction`, `typingSearchFiltersByName`, and `imeHelperStripShowsAboveFocusedSearchField`. System IME kept default for the run (AGENTS.md).
- [x] Captures into ROOT `tmp/m3e-prototype/`: preview light/dark, morph frames + record, empty-state hero, populated grid, filtering, IME-region shots, export recording; files untracked.
- [x] Clone emulator shut down (service stop) and the temporary AVD files deleted; 5554 verified alive afterwards.
- [x] Commit test/evidence notes; screenshots themselves stay untracked in root `tmp/`.

### Task 8: recommendation report

- [x] Per-API table: recommendation (adopt/reject/defer), rationale, UX/visual observations, risk, diff size, containment notes if adopted, docs corrections needed.
- [x] Test/check results, emulator limitations, decisions made during implementation (all kept reversible), what remains before any `main` adoption.
- [x] Deliver to the owner; the owner decides each API; nothing merges automatically. (Owner reviewed the screenshots directly — "m3e prototypes look good" — and adopted all four; no separate report file was written.)

## Outcome / adopted (2026-12-29, `main`)

The owner approved all four APIs from the prototype screenshots. Each was re-implemented on `main` as its own focused commit behind a contained wrapper (no merge of `m3e-prototype` — the branch is based on older `main`, and its backup-dialog swap targeted the pre-redesign `LibraryBackup.kt`; the progress indicator now lives in `BackupDialogs.kt`):

- `feat(library): adopt M3 Expressive search app bar` — `AppBarWithSearch` wrapper `LibrarySearchAppBar.kt`; the old `TopAppBar` + in-column `SearchField` are gone (SearchField removed as dead code). The component has no title slot, so the library screen title is dropped (owner-accepted tradeoff). `search-field` tag, debounce, clear button, and IME-strip contract preserved; `searchFieldSitsBelowTopAppBar` rewritten as `searchFieldSharesTopBarRowWithSettingsAction`.
- `feat(library): use M3 Expressive loading indicator` — indeterminate `LoadingIndicator` wrapper `LibraryLoadingIndicator.kt`; `SkeletonGrid` removed (no other callers/tests).
- `feat(settings): use wavy progress in backup dialog` — `LinearWavyProgressIndicator` inline in `BackupDialogs.kt` (ungated in 1.5.0; fixed 240dp container width).
- `feat(library): use MaterialShapes empty-state hero` — static `MaterialShapes.Flower` wrapper `EmptyStateHero.kt`; the morph stays out of production (preview-only evidence; gratuitous motion behind static copy, guide §3). Follow-ups: owner rejected the 8-petal Flower, then six petals, then settled on SEVEN with a tip at north; every `RoundedPolygon`/`toShape` orientation route measured a no-op or degenerate on device, so the hero was drawn as a CUSTOM Canvas seven-petal bloom. Final (owner, 2026-12-29): the custom bloom read as a gear and was retired; the hero now renders the shared monochrome logo drawable `ic_reactum_flower` (fixed hollow hub) at 96dp tinted `primaryContainer` — one brand-mark source of truth, its 18° lean kept as-is, no experimental opt-in.

The debug-only M3E preview screen, nav route, manifest provider, and debug-menu entry were NOT adopted (evaluation-only artifacts). Docs: `docs/ui-design.md` records the adoption and corrects the `Wavy*` gating claim (ungated, not experimental); the untracked skill matrix `.omp/skills/material-expressive-skill/references/api-version-matrix.md` naming (`LinearWavyProgressIndicator`/`CircularWavyProgressIndicator`, not `WavyLinear/WavyCircularProgressIndicator`) was corrected locally. The `m3e-prototype` branch is kept for the record, unpushed.

## Screenshot and verification matrix

| Surface | Before (main) | After (branch) | Light | Dark | Extra states |
|---|---|---|---|---|---|
| Preview screen | n/a | M3E preview screen | yes | yes | tabs/side-by-side of all four APIs |
| Library top area + search | TopAppBar + pill | AppBarWithSearch variant | yes | yes | empty, populated, filtering, IME visible (if reproducible) |
| Library first-load | SkeletonGrid | LoadingIndicator variant | yes | yes | determinate + indeterminate (preview) |
| Backup dialog | LinearProgressIndicator | LinearWavyProgressIndicator | yes | yes | determinate mid-export, indeterminate (preview) |
| Empty state | headline text | Flower hero variant | yes | yes | keyboard empty mark if adopted later |

## Per-API decision rubric (owner applies after review)

- **Adopt:** clear visual/functional win on the real surface; semantics and accessibility preserved or improved; containment wrapper is small and the opt-in stays localized; fallback preserved or the old API cleanly retired; docs/test updates identified.
- **Reject:** no meaningful win, or the win is cosmetic noise on this surface; semantics regress; containment cost outweighs benefit; or the API misfits the surface (test in preview, mark rejected).
- **Defer:** promising but blocked by a real constraint (e.g. AppBarWithSearch breaks the IME strip or a core test cannot be kept green without a rewrite the owner will not accept); record the blocker and re-evaluate at the next BOM/material3 step.

## Reversibility and cleanup rules

- The branch is the artifact; `main` receives only this plan doc. No auto-merge, no force-push.
- Every real-surface swap is a commented, single-site branch-only change with a wrapper file, so reverting is one commit per surface.
- If an API is adopted later: cherry-pick only the wrapper + swap into `main` behind the containment model (Task 5 of the agreed decisions), with docs, semantics, and tests in the same commit; fix `docs/ui-design.md:5` (Wavy gating) and the skill matrix naming in that adoption commit, not before.
- If the experiment ends with no adoptions: the branch is kept for the record or deleted on the owner's word; the worktree is removed with `git worktree remove`.

## Risks and unknowns

- AppBarWithSearch is the biggest risk: search placement changes the IME-strip logic, `searchFieldSitsBelowTopAppBar`, and filter-bar layout; the `ExperimentalMaterial3Api` gate (not expressive) means adoption cost is lower than the other three, but the UI rewrite may not be.
- Library first-load is too fast to screenshot naturally on a seeded library; evidence leans on the preview screen unless a debug-only delay hook is added (production paths stay untouched).
- LinearWavyProgressIndicator is ungated but visually heavier than the plain linear indicator in a small dialog; 240dp fixed width may not fit the AlertDialog text column; capture and judge.
- The second read-only emulator instance may hit AVD lock or port issues; fallback is preview-screen-only evidence plus JVM/instrumented checks, reported honestly.
- Dynamic color verification is optional; if toggling Material You on the test emulator is complex, report light/dark only.

## Open decisions

None. All design decisions are settled in "Agreed decisions"; every API's adopt/reject/defer outcome is the owner's, after reviewing the evidence.
