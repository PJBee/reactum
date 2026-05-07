# Phase 6 — Shared Compose primitives (`lib/compose`)

## Goal

Build the shared Compose components that both the companion app and IME use. Order matters — `Theme` and `AppAsyncImage` first.

## Steps

- [ ] **Step 1 — `Theme.kt`** — `@Composable AppTheme(themeMode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit)`. `Build.VERSION.SDK_INT >= 31` → dynamic color; else static `LightColors` / `DarkColors` `private val`. Wrap in `MaterialTheme`.
- [ ] **Step 2 — `AppAsyncImage.kt`** — wrapper over Coil 3 `AsyncImage`. Params: `model`, `modifier`, `contentDescription`, `contentScale`. Internally uses `LocalReactumImageLoader` (CompositionLocal), defaulting to a process-singleton `ImageLoader` with `coil-gif` `GifDecoder.Factory` + `AnimatedImageDecoder.Factory` registered (API 28+ branch).
- [ ] **Step 3 — `ViewModeToggleIcon.kt`** — `IconButton` flipping `Icons.Filled.GridView` ↔ `Icons.Filled.ViewList`. Params: `viewMode: ViewMode`, `onToggle: (ViewMode) -> Unit`.
- [ ] **Step 4 — `TagChipRow.kt`** — `LazyRow` of `FilterChip`. Params: `tags: List<Tag>`, `selectedIds: Set<Long>`, `multiSelect: Boolean`, `onSelectionChanged: (Set<Long>) -> Unit`, `onLongPressChip: (Long) -> Unit`. Single-select replaces selection; multi-select toggles. Long-press → `onLongPressChip` (host flips `multiSelect`). Use `combinedClickable`.
- [ ] **Step 5 — `SelectionState.kt`** — `data class SelectionState(selectedIds: Set<Long>, onToggle: (Long) -> Unit)`.
- [ ] **Step 6 — `ImageGridList.kt`** — top-level `@Composable` switching on `viewMode`. Sub-composables `ImageGrid` (`LazyVerticalGrid(GridCells.Adaptive(96.dp))`) and `ImageRowList` (`LazyColumn` with thumbnail + `displayName` + read-only chip row). Optional `onReorder: ((from: Int, to: Int) -> Unit)?` enables `sh.calvin.reorderable`. Optional `selection: SelectionState?` toggles checkmark overlays + click semantics.
- [ ] **Step 7 — `LifecycleInputMethodService.kt`** — `abstract class` extending `InputMethodService`, implementing `LifecycleOwner`, `ViewModelStoreOwner`, `SavedStateRegistryOwner`. `LifecycleRegistry`, `ViewModelStore`, `SavedStateRegistryController`. `onCreate` → `performAttach()` + `performRestore(null)` + lifecycle `CREATED`; `onStartInput` → `STARTED`/`RESUMED`; `onFinishInput` → `STARTED`; `onDestroy` → `DESTROYED` + `viewModelStore.clear()`. Provide `protected fun View.installViewTreeOwners()` that sets the three view-tree owners.
- [ ] **Step 8 — `ImeComposeRoot.kt`** — `class ImeComposeRoot(context) : AbstractComposeView(context)`. Define `LocalImageRepository`, `LocalEditorInstance`, `LocalInputFeedbackController` (`staticCompositionLocalOf`). `Content()` wraps `AppTheme { CompositionLocalProvider(...) { picker() } }`. Expose `var picker: @Composable () -> Unit`.

## Dependencies

- Phase 2: module skeletons (`lib/compose/build.gradle.kts`)
- Phase 3: `source/api` dependency
- Phase 4: `AppPrefs` (ThemeMode, ViewMode), `Tag` entity types
- Phase 0: `research/material3-design.md`, `research/compose-in-ime.md`, `research/coil3-animated.md`, `research/reorderable-grids.md`
