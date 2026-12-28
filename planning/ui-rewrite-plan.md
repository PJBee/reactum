# UI Rewrite Implementation Plan

> Historical document — `:picker-ui` was dissolved into `:keyboard-ui`/`:app` in the 2026-12 UI rewrite; module references below are pre-dissolution.

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild every UI surface (`:app` screens + import flow, `:keyboard` panel) fresh against `docs/ui-design.md` (M3 Expressive), dissolve `:picker-ui` into per-module grid surfaces, with a per-phase screenshot approval gate.

**Architecture:** `:core` stays pure JVM (contract + models untouched). `:app` grows app-local tag-chip row, skeleton grid, and grid surfaces (library grid, preview grid). `:keyboard` grows its own expressive IME grid surface (chips + grid + skeleton local to the module). `:picker-ui` is deleted in Phase 4. Data layer, Room, provider, and ViewModels are untouched except where a task names them.

**Tech Stack:** Compose Material3 **1.5.0 stable** (BOM 2026.12.00), `MotionScheme.expressive()`, dynamic color, Coil 2.7.0, sh.calvin.reorderable 3.1.0, Navigation Compose 2.10.2, Koin 4.2.2, Room 2.8.5.

**Spec:** `docs/ui-design.md` (situation→component guide, commit 41228127b) + the settled decisions below. Guide rules are binding; prior user-guided *looks* (Photos geometry, grouped-container chrome) are inputs at most, never constraints.

## Settled decisions (do not re-litigate)

- Full UI rewrite of everything (all modules), guided by `.omp/skills/material-expressive-skill` and `docs/ui-design.md`.
- `:picker-ui` dissolves: `:keyboard` gets its own expressive IME grid surface; `:app` gets its own library grid; shared logic stays in `:core`.
- Nothing frozen (settings included). Tests: data/provider untouched; UI tests rewritten per screen in the same commit as the screen (intent coverage: persistence, navigation, dialogs, reorder).
- Phase order: **1 Library+nav → 2 onboarding/import/preview/tags/edit-sheet → 3 settings → 4 keyboard**. Gate: per-phase screenshots to the user for approval before the next phase.
- Settings (Phase 3) is rebuilt **from scratch** — the current implementation is NOT a reference to preserve; only its behavior contracts are (testTags, persistence semantics, dialog-flow intent, IME state handling, debug seeder, About link). Design every aspect fresh against the guide.
- Share-receive QUICK mode keeps silent-finish (platform convention: the share target closes); the REVIEW dialog is the confirmation surface. Decided — not a gap.
- Onboarding screen DELETED (decision 2026-12-22, user + convention): first run opens the LibraryScreen directly; no `onboardingDone` flag remains. While the Reactum IME is disabled, the library shows an inline tonal banner (`enable-keyboard-banner`, CTA `enable-keyboard-cta` → system input-method settings, same intent/source as the settings keyboard row); it persists while disabled and disappears once enabled. Empty-library hero unchanged. Task 2.1 below is superseded; its intent coverage migrated into `LibraryScreenTest`.

## Global constraints

- material3 **1.5.0 stable** only. Experimental APIs (`LoadingIndicator`, `MaterialShapes`, `AppBarWithSearch`, `Wavy*`) require Context7 verification against the resolved artifact before opt-in.
- `:app` icons: **material-icons-core set only** (extended is not an app dependency); `:keyboard` has core + extended.
- Semantic color roles only — no static hex in UI code; dynamic light/dark via `ReactumTheme`.
- Motion: theme-level `MotionScheme.expressive()`; `defaultSpatialSpec`/`defaultEffectsSpec` for custom animation; `MotionScheme.standard()` only where expressive overshoot would miscommunicate state (e.g. connected toggle-group shape morphs).
- Touch targets ≥48dp (`Modifier.minimumInteractiveComponentSize()` on compact controls); contrast 4.5:1 text / 3:1 large+non-text; never signal meaning with color alone; respect reduced motion.
- Typography: `headlineMedium` titles/heroes, `bodyLarge` row headlines, `bodyMedium` supporting, `bodySmall` footnotes.
- Every user-facing string lives in `strings.xml` — no hardcoded literals in composables.
- Destructive confirmation: `AlertDialog` with `TextButton` confirm/dismiss (guide §2/§7) — no in-hierarchy scrim fakes.
- Feedback hierarchy: inline state < component state < transient `SnackbarHost` < modal `AlertDialog`. Never a dialog for routine success.
- Preserve all existing `testTag` values and hook contracts (`LibraryScreenHooks`, `SettingsScreenHooks`) unless a task explicitly renames them.
- Scratch artifacts (screenshots, dumps) → `tmp/ui-rewrite/phase-N/` at repo root; never `/tmp`.
- Stage ONLY files the current task touched — another worker's uncommitted changes may exist in the tree.

## Review focus

1. **Dialog reachability in Compose tests** — bulk-delete/tag-delete/EditSheet confirms must be real `AlertDialog`s (guide §2); `onNodeWithText`/testTag must see dialog-window content. If the test rule cannot reach them, fix the test infrastructure — never revert to a scrim fake. Pinned by LibraryScreenTest (1.1), TagManagerTest (2.4), EditSheetTest (2.5).
2. **IME APK hygiene** — connected runs UNINSTALL the tested APKs afterwards. After any `:keyboard:connectedDebugAndroidTest`, reinstall `keyboard/build/outputs/apk/debug/keyboard-debug.apk` (and re-seed the app after app-suite runs) before further IME work, or the IME vanishes from the system list and every keyboard test fails. Pinned by Phase 4 acceptance.
3. **Preview/handle-bar insets** — the handle bar and preview panel have historically sat under the nav/header bars; rewrites must keep window-inset padding and the BackHandler collapse. Pinned by PreviewPanelTest (2.3) + LibraryRecreateTest (1.1).
4. **Dynamic color / dark contrast** — semantic roles must resolve under light/dark and standard/medium/high contrast; every phase gate screenshots both schemes.
5. **Reorder + search-debounce regressions** — `rememberReorderableLazyGridState`/`ReorderableItem` wiring and `SEARCH_DEBOUNCE_MS = 300L` must survive the LibraryScreen rewrite. Pinned by ReorderTest + LibraryScreenTest (1.1).

## Branch / merge / gate rules

- Work on `ui-rewrite` (created from `main` @ 41228127b). Merge to `main` when all four phases are green AND screenshot-approved; if `main` moved meanwhile, rebase `ui-rewrite` onto `main` first.
- Per-phase gate: `./gradlew build` green → the phase's UI tests green → screenshots into `tmp/ui-rewrite/phase-N/` (light + dark, plus dialogs/empty/selection states named per phase) → sent to the user → **wait for approval** before starting the next phase.
- Screenshot pattern: `adb exec-out screencap -p > tmp/ui-rewrite/phase-N/<screen>-<mode>.png`.
- Commit per task, Conventional (`feat(ui): …`, `fix(ui): …`, `refactor: …`), staging only task files.
- Tracker freshness (AGENTS.md): scope changes update `planning/implementation-plan.md` in the same commit; a phase's final commit checks off its `TODO.md` item.

## File map

| Phase | Create | Rewrite | Delete |
|---|---|---|---|
| 1 | `app/…/ui/components/TagChipRow.kt`, `app/…/ui/components/SkeletonGrid.kt` | `app/…/ui/library/LibraryScreen.kt` | — |
| 2 | `app/…/ui/preview/PreviewGrid.kt` | `OnboardingScreen.kt`, `ImportDialog.kt`, `ShareReceiveActivity.kt`, `PreviewPanel.kt`, `HandleBar.kt`, `TagManagerScreen.kt`, `EditSheet.kt` | — |
| 3 | — | `SettingsScreen.kt` (from scratch) | — |
| 4 | `keyboard/…/KeyboardPanelTest.kt` | `keyboard/…/KeyboardPanel.kt` | `picker-ui/` module (whole), `PickerPanelTest.kt` |

Tests rewritten per screen, same commit as the screen (UI split classes in AGENTS.md): Phase 1 `NavigationTest, LibraryScreenTest, ReorderTest, LibraryRecreateTest`; Phase 2 `OnboardingTest, ShareReceiveTest, PreviewPanelTest, TagManagerTest, EditSheetTest`; Phase 3 `SettingsScreenTest`; Phase 4 `KeyboardSmokeTest` (+ new `KeyboardPanelTest`), `:picker-ui` suite deleted. Data/provider classes untouched in every phase.

---

### Task 1.1: App-local components + LibraryScreen rewrite (Phase 1)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/ui/components/TagChipRow.kt` — verbatim move of `picker-ui/…/TagChipRow.kt` into package `app.reactum.ui.components`; identical behavior (`All` chip clears, `tag-chip-$tag` testTags, horizontalScroll FilterChip row).
- Create: `app/src/main/kotlin/app/reactum/ui/components/SkeletonGrid.kt` — move of `SkeletonGrid` from picker-ui `ImageGrid.kt` (12 cells, Adaptive 72dp, `surfaceVariant` 0.5 alpha).
- Rewrite: `app/src/main/kotlin/app/reactum/ui/library/LibraryScreen.kt`.
- Unchanged: `ui/nav/ReactumNav.kt` (routes/callbacks stable; onboarding gate stays until Phase 2), `LibraryViewModel.kt`, `PreviewPanel.kt`/`HandleBar.kt` (picker-ui deps remain until Phases 2/4).
- Tests (same commit): `app/src/androidTest/…/ui/library/LibraryScreenTest.kt`, `ReorderTest.kt`, `LibraryRecreateTest.kt`, `ui/NavigationTest.kt`.

**Interfaces:**
- Consumes: `LibraryViewModel` state contract (`state`, `editingId`, `importResult`, `previewSource`, `onSearch/onTagSelected/onImageTap/onImageLongPress/onReordered/bulkDelete/…`), `LocalLibrarySource.fileUri(id)`, `SettingsRepository.previewExpanded` persistence.
- Produces: `app.reactum.ui.components.TagChipRow(tags: List<String>, activeTag: String?, onTagSelected: (String?) -> Unit, modifier: Modifier)` and `app.reactum.ui.components.SkeletonGrid(modifier: Modifier)` — consumed by Phase 2 PreviewPanel; `LibraryScreen(onOpenSettings: () -> Unit, onOpenTags: () -> Unit)` signature unchanged.

**Guide rules → gaps → fixes:**
- §2 screen shell: `Scaffold(containerColor = colorScheme.surfaceContainerLow)` — gap: canvas currently untinted.
- §2 destructive confirmation: replace the in-hierarchy scrim `Surface(extraLarge)` bulk-delete fake with a real `AlertDialog` (`TextButton` confirm/dismiss; keep `confirm-delete` testTag on confirm) — gap: scrim fake (test-infra workaround, superseded by Review-focus 1).
- §5/§7 selection state: selected grid cells get a non-color signal — `Icons.Filled.Check` badge (core set) overlaid on the cell, inner node `testTag = "cell-selected"` — gap: selection was conveyed by toolbar count only.
- §1 filter chips: local `TagChipRow` replaces the `app.reactum.pickerui.TagChipRow` import; `app.reactum.pickerui.SkeletonGrid()` → `app.reactum.ui.components.SkeletonGrid()`.
- §6/strings: `SelectionToolbar` count → string resource with plural/placeholder (currently hardcoded `"$count selected"`).
- Empty state: import Button only (intent-sink hook behavior) + a `headlineMedium` hero line via string resource — gap: no heading, bare buttons. Superseded 2026-12-25: the hero's `enable_keyboard` CTA was removed (duplicate of the banner's — user-reported); the string survives in `EnableKeyboardBanner`.
- Code hygiene (coding-standards): hoist inline fully-qualified names to imports; replace the ad-hoc `CoroutineScope(Dispatchers.Main)` preview expand/collapse with `rememberCoroutineScope()` + repository call — behavior identical.
- Keep as-is (already guide-compliant): `CenterAlignedTopAppBar` + gear action, `ExtendedFAB` import, `OutlinedTextField` search with 300ms debounce, `LazyVerticalGrid` Adaptive 96dp + `ReorderableItem`, 20dp drag-handle strip (reorderable convention), all existing testTags (`search-field`, `image-cell`, `drag-handle`, `selection-count`, `bulk-delete`, `manage-tags`), nav graph.

**Steps:**
- [ ] **Step 1: Rewrite the four UI tests against the contract above** — dialog-based bulk-delete confirm reached via testTag, `cell-selected` badge count == selection count, chip testTags unchanged, reorder/search/persistence assertions preserved. Run the UI split suite (full AGENTS.md UI class list, so untouched screens stay green): `./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.reactum.ui.NavigationTest,app.reactum.ui.import.ShareReceiveTest,app.reactum.ui.library.LibraryRecreateTest,app.reactum.ui.library.ReorderTest,app.reactum.ui.library.LibraryScreenTest,app.reactum.ui.library.EditSheetTest,app.reactum.ui.preview.PreviewPanelTest,app.reactum.ui.settings.SettingsScreenTest,app.reactum.ui.tags.TagManagerTest,app.reactum.ui.onboarding.OnboardingTest` → new assertions FAIL (scrim/count-only UI).
- [ ] **Step 2:** Create `ui/components/TagChipRow.kt` + `ui/components/SkeletonGrid.kt` (verbatim moves, new package).
- [ ] **Step 3: Rewrite `LibraryScreen.kt`** per the gap list.
- [ ] **Step 4:** Re-run the UI split suite → PASS.
- [ ] **Step 5:** `./gradlew build` → green.
- [ ] **Step 6: Gate** — screenshots to `tmp/ui-rewrite/phase1/`: library (light/dark), empty state, multi-select with badges, search active, bulk-delete AlertDialog. Send to user; wait for approval.
- [ ] **Step 7: Commit** `feat(ui): rewrite library screen on expressive guide; add app-local chip and skeleton components` — stage only Phase 1 files; check off the Phase-1 TODO.md item.

---

### Task 2.1: Onboarding rewrite (Phase 2) — SUPERSEDED 2026-12-22 (screen deleted; see settled decision above; coverage lives in `LibraryScreenTest`)

**Files:** Rewrite `app/src/main/kotlin/app/reactum/ui/onboarding/OnboardingScreen.kt`; test `app/src/androidTest/…/ui/onboarding/OnboardingTest.kt` (same commit). Strings: `app/src/main/res/values/strings.xml`.

**Interfaces:** Consumes `isReactumImeEnabled()`, `keyboardSettingsIntent()`, `importImagesIntent()` (logic unchanged). Produces: `OnboardingScreen(onFinished: () -> Unit)` signature unchanged (nav gate depends on it).

**Gaps → fixes:**
- Strings: four hardcoded literals (`"Welcome to Reactum"`, `"Enable keyboard"`, `"Import images"`, `"Get started"`) → string resources — gap: i18n floor.
- §2 shell: bare `Column` → `Scaffold(containerColor = surfaceContainerLow)` with padded content.
- §6 hierarchy: `headlineMedium` hero (keep) + `bodyMedium` supporting line under the title (new, via string resource).
- §7 persistent state: keep the enabled/disabled IME pattern exactly — `Enable keyboard` filled `Button` disabled when already enabled + inline `bodySmall` status footnote (already correct; keep testTags/strings).
- CTA hierarchy: `Import images` becomes a secondary `OutlinedButton` (gap: two equal filled buttons blur the primary action).
- `Get started` `TextButton` kept.

**Steps:** rewrite OnboardingTest against the contract (disabled-IME variant via existing override/hook pattern) → RED → rewrite screen → PASS → build → gate screenshots (light/dark, IME-enabled + IME-disabled variants) → commit `feat(ui): rebuild onboarding on expressive guide`.

### Task 2.2: Import flow — ImportDialog + ShareReceiveActivity (Phase 2)

**Files:** Rewrite `app/src/main/kotlin/app/reactum/ui/import/ImportDialog.kt`, `app/src/main/kotlin/app/reactum/ui/import/ShareReceiveActivity.kt`; test `app/src/androidTest/…/ui/import/ShareReceiveTest.kt` (same commit).

**Interfaces:**
- `ImportDialog(allTags: List<String>, onConfirm: (name: String, tags: List<String>) -> Unit, onDismiss: () -> Unit)` — signature gains `allTags` (caller supplies).
- ShareReceiveActivity loads `themeMode` + `allTags` from `SettingsRepository`/`LibraryRepository` before showing the dialog (mirrors MainActivity's `settingsRepository.settings.collectAsState` pattern).

**Gaps → fixes:**
- §1 selection-in-edit-form: comma-separated tags text field → `FilterChip`s for existing library tags (toggle selection) + keep an `OutlinedTextField` for new tags (merged on confirm) — gap: free-text tags where the guide prescribes chips. Chip testTags: `import-tag-chip-$tag`; keep `import-name`.
- Theme: hardcoded `ThemeMode.SYSTEM` → read `ThemeMode` from `SettingsRepository` (gap: share dialog ignores the user's theme).
- Keep: `AlertDialog` chrome, QUICK silent-finish (settled), date-based naming.

**Steps:** rewrite ShareReceiveTest (chips + new-tag merge + theme sourcing) → RED → rewrite both files → PASS → build → gate screenshots (review dialog light/dark) → commit `feat(ui): chip-based tag entry in share-receive import dialog; honor theme setting`.

### Task 2.3: Preview panel + handle bar (Phase 2)

**Files:** Create `app/src/main/kotlin/app/reactum/ui/preview/PreviewGrid.kt`; rewrite `PreviewPanel.kt`, `HandleBar.kt`; test `app/src/androidTest/…/ui/preview/PreviewPanelTest.kt` (same commit).

**Interfaces:** Consumes Phase-1 `ui/components/TagChipRow` + `SkeletonGrid`; produces `PreviewGrid(images: List<ImageMeta>, loading: Boolean, enabled: Boolean, disabledMessage: String, onImageTap: (ImageMeta) -> Unit, modifier: Modifier)` (app-local keyboard-style grid: `LazyVerticalGrid` Adaptive 72dp, Coil `AsyncImage` via `LocalLibrarySource.fileUri`, `contentDescription = image.name`).

**Gaps → fixes:**
- Dissolve dependency: `PickerPanel`/`TagChipRow` imports → local `PreviewGrid` + `components.TagChipRow` (activeTag null; taps no-op as today) + skeleton while `!loaded`.
- §7 disabled overlay: keep alpha 0.4 + centered message, styled `bodyMedium`/`onSurfaceVariant`.
- §6: header `"Preview keyboard"` text → `bodyMedium`.
- §8 touch floor: `HandleBar` clickable row gains `Modifier.minimumInteractiveComponentSize()` (48dp hit target; 28dp visual strip preserved).
- Keep: `PANEL_HEIGHT_DP = 300`, testTags (`preview-panel`, `preview-collapse`, `handle-bar`, `handle-bar-expand`), inset padding, BackHandler collapse + DataStore persistence (Review-focus 3).

**Steps:** rewrite PreviewPanelTest → RED → implement → PASS → build → gate screenshots (preview expanded/collapsed, light/dark) → commit `feat(ui): app-local preview grid; 48dp handle-bar target`.

### Task 2.4: Tag manager rewrite (Phase 2)

**Files:** Rewrite `app/src/main/kotlin/app/reactum/ui/tags/TagManagerScreen.kt`; test `app/src/androidTest/…/ui/tags/TagManagerTest.kt` (same commit).

**Interfaces:** Consumes `LibraryRepository.observeTags()`, `renameTag`, `deleteTag` (cascade via FK) unchanged. Produces: `TagManagerScreen(onBack: () -> Unit)` unchanged.

**Gaps → fixes:**
- §2: `TopAppBar` → `LargeTopAppBar` (settings-style screen).
- §2: bare `LazyColumn` of floating rows → grouped list treatment designed fresh per the guide (canvas tint `surfaceContainerLow`; row separation per guide §2 — the current Photos-style single-container geometry is an input, not a constraint; rows ≥72dp, 16dp side margins).
- Keep: inline rename `OutlinedTextField` + save `TextButton` + delete `IconButton` per row, quantity-plural delete `AlertDialog` (`confirm-delete` testTag), testTags (`tag-row-*`, `tag-rename-*`, `tag-save-*`, `tag-delete-*`).

**Steps:** rewrite TagManagerTest → RED → rewrite screen → PASS → build → gate screenshots (light/dark, delete dialog) → commit `feat(ui): rebuild tag manager on grouped-list guide pattern`.

### Task 2.5: Edit sheet verification pass (Phase 2)

**Files:** `app/src/main/kotlin/app/reactum/ui/library/EditSheet.kt`; test `app/src/androidTest/…/ui/library/EditSheetTest.kt`.

**Contract:** EditSheet is already near-compliant (§1 chips-in-sheet, §2 destructive `AlertDialog`). Rewrite pass: keep `ModalBottomSheet` + name field + `FilterChip` row + new-tag field + Button/TextButton row + delete `AlertDialog`; normalize typography/spacing to §6 and confirm ≥48dp targets; keep all testTags (`edit-name`, `edit-tag-chip-$tag`, `edit-new-tag`, `edit-confirm`, `edit-cancel`, `edit-delete`, `confirm-delete`). No behavior change expected → EditSheetTest runs unchanged; rewrite assertions only if the pass changes a contract.

**Steps:** run EditSheetTest → green (or rewrite if drifted) → tidy screen file → build → gate screenshots (sheet + delete dialog, light/dark) → commit `refactor(ui): edit sheet expressiveness pass`.

**Phase 2 gate:** build + full UI split green → screenshots (onboarding ×2 IME states, share-receive dialog, preview expanded/collapsed, tag manager, edit sheet + delete dialog; light/dark each) → user approval.

---

### Task 2.6: Unified import/edit sheet with info mode (Phase 2 extension, approved 2026-12-21)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/ui/library/ImageEditorSheet.kt` (mode `INFO` | `CREATE`).
- Rewrite: `LibraryScreen.kt` (cell tap → INFO sheet), `ShareReceiveActivity.kt` (REVIEW → CREATE sheet), `ShareReceiveTest.kt`, `LibraryScreenTest.kt`.
- Delete: `EditSheet.kt`, `ImportDialog.kt`, `EditSheetTest.kt` → replaced by `ImageEditorSheetTest.kt`; AGENTS.md UI-split class list updated.

**Settled design (user answers 6-9, 2026-12-21):** ONE `ModalBottomSheet` surface with aspect-fit preview (Coil `AsyncImage`, GIFs native, `contentDescription`), name field, tag `FilterChip` row, new-tag field. INFO mode is read-only (name text, disabled chips, `[Edit]`/`[Delete]`) and morphs **in place** into the editable form (option c: no close/reopen, no stacked sheets). Delete keeps its `AlertDialog` (`confirm-delete`). Share-receive REVIEW opens CREATE mode (preview of the shared URI, Import confirm → existing `ImageImporter` path); QUICK stays silent-finish.

**testTags:** keep `edit-name`, `edit-tag-chip-$tag`, `edit-new-tag`, `edit-confirm`, `edit-cancel`, `confirm-delete`; add `info-sheet`, `info-edit`, `info-delete`.

**Steps:** rewrite/replace the three test classes → implement the sheet → wire callers → per-class runs green → build → gate screenshots `tmp/ui-rewrite/phase-2/`: `infosheet-{light,dark}`, `editor-morph-{light,dark}`, `sharereceive-sheet-light` → commit `feat(ui): unified import/edit sheet with info mode` (tracker lines in same commit).

### Task 3.1: Settings rebuilt from scratch (Phase 3)

**Files:** Rewrite `app/src/main/kotlin/app/reactum/ui/settings/SettingsScreen.kt` **from scratch**; test `app/src/androidTest/…/ui/settings/SettingsScreenTest.kt` (same commit, rewritten against the behavior contracts below). `SettingsViewModel.kt` unchanged.

**Contract — behavior to preserve (the ONLY carry-overs):**
- All testTags: `settings-screen`, `theme-system|light|dark`, `share-row`, `share-indicator`, `share-quick|share-review`, `enable-keyboard`, `seed-demo`, `about-github`, `about-version`.
- Persistence semantics: theme + share-in mode through `SettingsViewModel`/`SettingsRepository`.
- Dialog-flow intent: share-in mode is single-choice, **select-to-apply-and-close** (radio rows, no confirm button).
- IME state: `SettingsScreenHooks.imeEnabledOverride` / `isReactumImeEnabled()`; enabled state = inline supporting text + disabled `Button` (guide §7 persistent state), never a dialog.
- Debug seeder row (DEBUG only) + snackbar result; About row = repo link + version footnote.

**Design freedom (user clarification 2026-12-21):** the current implementation is NOT a reference. Prior user-guided looks — Photos geometry, the single rounded grouped container, 72dp rows, footer anatomy — are **inputs at most, not constraints**. Design every aspect fresh with M3 Expressive best practices per `docs/ui-design.md` + `.omp/skills/material-expressive-skill`: selection controls per §1 (connected `ToggleButton` group for theme — 3 fixed options — with `Role.RadioButton` semantics and `standard()` motion dampening; radio dialog for share mode), chrome/shell per §2, motion per §3, shapes per §4, color roles per §5, type per §6, feedback per §7, a11y floors per §8. Any layout that reads as a distinct, expressive settings surface is acceptable if it satisfies the guide's rules; the grouped-container pattern is one option among equally guide-compliant ones.

**Steps:**
- [ ] **Step 1:** Rewrite SettingsScreenTest against the behavior contracts (same testTags/flows; drop assertions that pin the old visual geometry). Run it → RED where the new design diverges, green for preserved behavior.
- [ ] **Step 2:** Rebuild `SettingsScreen.kt` from scratch per the design-freedom contract.
- [ ] **Step 3:** Run SettingsScreenTest → PASS; then `./gradlew build` → green.
- [ ] **Step 4: Gate** — screenshots to `tmp/ui-rewrite/phase3/`: settings light/dark, share dialog, IME-enabled + IME-disabled rows, (DEBUG) seed snackbar. Send to user; wait for approval.
- [ ] **Step 5: Commit** `feat(ui): rebuild settings screen from scratch on M3 Expressive guide` — stage only Phase 3 files; check off the Phase-3 TODO.md item.

---

### Task 4.1: Keyboard expressive IME grid surface (Phase 4)

**Files:** Rewrite `keyboard/src/main/kotlin/app/reactum/keyboard/KeyboardPanel.kt`; create `keyboard/src/androidTest/…/KeyboardPanelTest.kt`; rewrite `KeyboardSmokeTest.kt` if it pins old panel internals. `ReactumKeyboardService.kt` unchanged (verify imports only).

**Interfaces:** Consumes `ImageMeta`, `LibraryClient.fileUri(refId)`, `FieldState`. Produces: `KeyboardPanel(images, tags, activeTag, fieldState, loading, onTagSelected, onImageTap, onBackspace, onOpenApp, onSwitchIme)` — signature unchanged; local composables `KeyboardTagChips`, `KeyboardGrid`, `KeyboardSkeleton` private to the file.

**Gaps → fixes (fresh expressive IME surface, no picker-ui):**
- Drop `app.reactum.pickerui.PickerPanel` import; host locally: `KeyboardTagChips` (FilterChip row + `All` chip, same selection behavior/testTags), `KeyboardGrid` (`LazyVerticalGrid` Adaptive 72dp, `key = refId`, Coil `AsyncImage`, `contentDescription = image.name`, built-in ripple press feedback per §3 — prefer component built-ins, no hand-rolled motion), `KeyboardSkeleton` (12 cells).
- Disabled branch (hostile inputTypes): keep message-only rendering, restyle `bodyMedium`/`onSurfaceVariant`, keep `disabled-message` testTag; never attempt insertion (unchanged).
- Empty branch: message + **labeled** open-app action (gap: bare `ExitToApp` IconButton; keep `open-app-empty` testTag).
- `ActionRow` kept: 3 `IconButton`s (built-in 48dp targets), contentDescriptions, testTags `action-backspace|action-open-app|action-switch-ime`.
- Service contract preserved: cheap `onCreateInputView` skeleton path, `onStartInputView` reload, delayed `onFinishInputView` eviction (Review-focus 2 + plan §8 guardrails).
- New `KeyboardPanelTest.kt` (Compose): chip filter selection, grid order = list order, disabled/empty/loading states — replaces the deleted `:picker-ui` `PickerPanelTest` coverage.

**Steps:** write/rewrite keyboard UI tests → RED → rewrite KeyboardPanel.kt → `./gradlew :keyboard:connectedDebugAndroidTest` → PASS → **reinstall** `keyboard-debug.apk` (connected runs uninstall it) → build → gate screenshots (grid light/dark, chips, disabled field, empty) → commit `feat(keyboard): expressive IME grid surface, picker-ui dep dropped`.

### Task 4.2: picker-ui dissolution (Phase 4)

**Files:** delete `picker-ui/` (whole module); modify `settings.gradle.kts` (remove `include(":picker-ui")`), `app/build.gradle.kts` + `keyboard/build.gradle.kts` (remove `implementation(project(":picker-ui"))`), `AGENTS.md` (module table row + remove the `:picker-ui:connectedDebugAndroidTest` command line), `planning/implementation-plan.md` (§15 dissolution note; §2 module-table note).

**Steps:**
- [ ] **Step 1:** `git rm -r picker-ui`; remove the module from `settings.gradle.kts` and both `build.gradle.kts` files.
- [ ] **Step 2:** Verify zero references: `grep -rn "pickerui\|picker-ui" --include='*.kt' --include='*.kts' app keyboard core settings.gradle.kts` → empty.
- [ ] **Step 3:** `./gradlew build` → green; keyboard suite green; reinstall `keyboard-debug.apk` + re-seed app.
- [ ] **Step 4:** Tracker/AGENTS.md updates per the file list. **Staging caveat:** if `AGENTS.md` still carries another worker's uncommitted edits, defer the AGENTS.md edit to a follow-up docs commit after that worker lands — never stage their changes.
- [ ] **Step 5: Gate + merge** — keyboard screenshots approved → rebase `ui-rewrite` onto `main` if needed → merge to `main` → check off the Phase-4 TODO.md item; commit `refactor: dissolve picker-ui into keyboard and app grid surfaces`.

---

## Risks

| Risk | Mitigation |
|---|---|
| IME test hygiene: connected runs uninstall APKs; keyboard disappears from the system list | Reinstall `keyboard-debug.apk` (+ re-seed app) after every connected run before IME work — exact commands in AGENTS.md; pinned in Task 4.1/4.2 steps |
| Dialog-window semantics unreachable from Compose test rules (would tempt a scrim-fake regression) | Fix test infrastructure, never the guide (Review-focus 1); real `AlertDialog`s required everywhere |
| Peer-worker dirty tree: `AGENTS.md`/test files carry uncommitted edits | Stage only task files; Phase 4 defers contested doc edits (Task 4.2 Step 4) |
| Experimental API drift on material3 1.5.0 | Context7 verification before any experimental opt-in (Global constraints) |
| Keyboard cold-start regression: skeleton path must stay provider-free | `onCreateInputView` contract untouched (Task 4.1); service file not rewritten |
| Preview/handle-bar inset regressions (historical bug class) | Keep inset padding + BackHandler; gate screenshots cover expanded/collapsed |
| Reorder/search-debounce breakage during LibraryScreen rewrite | ReorderTest + LibraryScreenTest rewritten first, RED-before-green (Task 1.1) |

## Tracker updates (this plan commit)

- `planning/implementation-plan.md`: new §15 with the four rewrite phases + gate rules.
- `TODO.md`: four phase items pointing here (checked off by each phase's final commit).
- `IDEAS.md`: untouched — nothing new deferred by this plan.