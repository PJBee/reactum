# Phase 8 — Companion app screens

## Goal

Implement all app screens and wire them into the navigation host.

## Steps

- [ ] **Step 1 — `ui/library/LibraryScreen.kt`** — observes `LibraryViewModel`. App bar: `ViewModeToggleIcon`, overflow → "Tag manager", "Settings". FAB launches `PickMultipleVisualMedia`, navigates to `Import(uris.map(Uri::toString))`. Body: `TagChipRow` over `ImageGridList(onReorder = vm::reorder, selection = vm.selection)`. Empty state when `images.isEmpty()`.
- [ ] **Step 2 — `ui/library/LibraryViewModel.kt`** — exposes `images`, `tags`, `viewMode`, `selectedTagIds` as `StateFlow`. Methods: `setViewMode`, `setSelectedTags`, `reorder`, `bulkDelete`, `bulkAddTag`.
- [ ] **Step 3 — `ui/import/ImportScreen.kt`** — input: `List<Uri>` from route arg. Top: "same tags for all" toggle. Body: Material 3 carousel (per `research/material3-carousel.md`) of `ImportCard`s. Bottom: Save → `vm.save()` → `popBackStack()`.
- [ ] **Step 4 — `ui/import/ImportCard.kt`** — single composable: `AppAsyncImage(uri)`, `OutlinedTextField(displayName)`, `TagChipRow` for tag assignment.
- [ ] **Step 5 — `ui/import/ImportViewModel.kt`** — takes `List<Uri>`. Per-URI resolves source filename via `ContentResolver.query(uri, [DISPLAY_NAME])`. State: `MutableStateFlow<List<ImportItem>>`, `sameTagsForAll: StateFlow<Boolean>`. Save iterates `repository.import(...)` in one coroutine.
- [ ] **Step 6 — `ui/detail/ImageDetailScreen.kt`** — args: `imageId`. Loads single `ImageWithTags`. Shows large `AppAsyncImage`, inline-editable display name (saves on focus loss / IME action), tag chip row toggling assignment, delete with confirm dialog.
- [ ] **Step 7 — `ui/tags/TagManagerScreen.kt`** — list of tags, FAB to create, swipe-to-delete with confirm, tap to rename inline.
- [ ] **Step 8 — `ui/tags/TagViewModel.kt`** — flows + create/rename/delete via `TagDao`.
- [ ] **Step 9 — `ui/settings/SettingsScreen.kt`** — three controls: "Enable keyboard" → `Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)`; theme mode (segmented button bound to `AppPrefs.theme.mode`); default tag filter (dropdown of tags + "None").
- [ ] **Step 10 — Wire stubs** — replace each `Text("TODO")` in `AppNavHost.kt` with the real screen call.

## Dependencies

- Phase 4: `ImageRepository`, `ImageFileStore`, `AppPrefs`, `ImageWithTags`, `TagDao`, `Tag`
- Phase 5: `LocalLibrarySource`
- Phase 6: `AppTheme`, `AppAsyncImage`, `ImageGridList`, `TagChipRow`, `ViewModeToggleIcon`, `SelectionState`
- Phase 7: `Routes`, `AppNavHost`, `AppPrefs`
- Phase 0: `research/material3-carousel.md`, `research/photo-picker-and-share.md`
