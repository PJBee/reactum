# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Phase 6 — Shared Compose primitives (`lib/compose`)

## Goal

Build the shared Compose components that both the companion app and IME use. Order matters — `Theme` and `AppAsyncImage` first.

## Steps

- [x] **Step 1 — `Theme.kt`** — `@Composable AppTheme(themeMode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit)`. `Build.VERSION.SDK_INT >= 31` → dynamic color; else static `LightColors` / `DarkColors` `private val`. Wrap in `MaterialTheme`.
- [x] **Step 2 — `AppAsyncImage.kt`** — wrapper over Coil 3 `AsyncImage`. Params: `model`, `modifier`, `contentDescription`, `contentScale`. Internally uses `LocalReactumImageLoader` (CompositionLocal), defaulting to a process-singleton `ImageLoader` created via `SingletonImageLoader.Factory` on `Application` class with `context.applicationContext`. `coil-gif` is auto-registered via SPI — no manual decoder registration needed. Optional API-conditional branch (API 28+ → `AnimatedImageDecoder.Factory`, else `GifDecoder.Factory`) only if desired.
- [x] **Step 3 — `ViewModeToggleIcon.kt`** — `IconButton` flipping `Icons.Filled.GridView` ↔ `Icons.Filled.ViewList`. Params: `viewMode: ViewMode`, `onToggle: (ViewMode) -> Unit`.
- [x] **Step 4 — `TagChipRow.kt`** — `LazyRow` of `FilterChip`. Params: `tags: List<Tag>`, `selectedIds: Set<Long>`, `multiSelect: Boolean`, `onSelectionChanged: (Set<Long>) -> Unit`, `onLongPressChip: (Long) -> Unit`. Single-select replaces selection; multi-select toggles. Long-press → `onLongPressChip` (host flips `multiSelect`). Use `combinedClickable`.
- [x] **Step 5 — `SelectionState.kt`** — `data class SelectionState(selectedIds: Set<Long>, onToggle: (Long) -> Unit)`.
- [x] **Step 6 — `ImageGridList.kt`** — top-level `@Composable` switching on `viewMode`. Sub-composables `ImageGrid` (`LazyVerticalGrid(GridCells.Adaptive(96.dp))`) and `ImageRowList` (`LazyColumn` with thumbnail + `displayName` + read-only chip row). Optional `onReorder: ((from: Int, to: Int) -> Unit)?` enables `sh.calvin.reorderable` 3.1.0: use `rememberReorderableLazyGridState(lazyGridState) { from, to -> ... }` with `.reorderable(state)` modifier on `LazyVerticalGrid`. `onMove` receives `LazyGridItemInfo` with **linear indices** (not row/col pairs); must reorder the underlying list accordingly. Optional `selection: SelectionState?` toggles checkmark overlays + click semantics.
- [x] **Step 7 — `LifecycleInputMethodService.kt`** — `abstract class` extending `InputMethodService`, implementing `LifecycleOwner`, `ViewModelStoreOwner`, `SavedStateRegistryOwner`. Use `ServiceLifecycleDispatcher(this)` from `androidx.lifecycle:lifecycle-service` (not manual `LifecycleRegistry`) — override `onCreate` → `lifecycleDispatcher.onServicePreSuperOnCreate()` + `super.onCreate()` + `savedStateRegistryController.performRestore(null)`; `onBindInput` → `lifecycleDispatcher.onServicePreSuperOnBind()` + `super.onBindInput()`; `onDestroy` → `lifecycleDispatcher.onServicePreSuperOnDestroy()` + `super.onDestroy()`. Call `enableEdgeToEdge()` in `onCreate()` (IME must do this itself — host Activity's `enableEdgeToEdge()` does not propagate to IME window). In `onCreateInputView()`, call `setViewCompositionStrategy(DisposeOnViewTreeLifecycleDestroyed())` on the ComposeView. Set the three view-tree owners (`ViewTreeLifecycleOwner`, `ViewTreeViewModelStoreOwner`, `ViewTreeSavedStateRegistryOwner`) on the **decor view** (`window?.decorView`), NOT on the ComposeView itself. `SavedStateRegistryController.performRestore(null)` must be called before the first `onCreateInputView()`. Dependencies: `androidx.lifecycle:lifecycle-common`, `lifecycle-viewmodel`, `lifecycle-service`, `savedstate`.
- [x] **Step 8 — `ImeComposeRoot.kt`** — `class ImeComposeRoot(context) : AbstractComposeView(context)`. Define `LocalImageRepository`, `LocalEditorInstance`, `LocalInputFeedbackController` (`staticCompositionLocalOf`). `Content()` wraps `AppTheme { CompositionLocalProvider(...) { picker() } }`. Expose `var picker: @Composable () -> Unit`.

## Dependencies

- Phase 2: module skeletons (`lib/compose/build.gradle.kts`)
- Phase 3: `source/api` dependency
- Phase 4: `AppPrefs` (ThemeMode, ViewMode), `Tag` entity types
- Phase 0: `research/material3-design.md`, `research/compose-in-ime.md`, `research/coil3-animated.md`, `research/reorderable-grids.md`
