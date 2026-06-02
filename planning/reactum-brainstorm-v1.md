# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Reactum — Initial Plan

## Context

**Reactum** (package id `app.pjb.reactum`) is a new Android project, starting from an empty repo. Goal: an Input Method Editor (IME) that, instead of letters, presents a scrollable grid of user-curated images. Selecting an image inserts it into the currently-focused input field. A companion app handles image import, ordering, and tag management.

The repo is empty (no Gradle project yet). This plan covers project bootstrap plus the v1 feature set.

## Key decisions (confirmed)

- **Insertion**: `InputConnection.commitContent()` first, clipboard fallback when the target field doesn't accept image MIME types.
- **Storage**: copy imported images into app-private storage; Room database for metadata + tags. Survives source deletion; simple to expose via `FileProvider` to receiving apps.
- **Picker UX**: horizontal tag-chip filter row + scrollable image grid below.
- **Tag filter**: OR (union) across selected chips; chips are single-select by default, long-press a chip to enter multi-select mode.
- **Animated images**: GIF and animated WebP supported in v1 via Coil 3 (`coil-gif`). Animate **everywhere an image is shown** (library, image-detail preview, import-flow carousel, IME picker). Enforced by the shared `AppAsyncImage` wrapper in `lib/compose/` — see *Shared UI primitives*.
- **Reorder**: drag-to-reorder is available in the companion app only; the IME picker is read-only ordering.
- **Import UX**: horizontal carousel of per-image cards (Material 3 carousel; current card centered, next card peeks at the right edge), with a top-of-screen "same tags" toggle and a single Save button.
- **minSdk 28**, target latest stable; Kotlin + Jetpack Compose.

## Architecture

Modeled after FlorisBoard's modular Compose-in-IME layout. Multi-module Gradle project with a Kotlin version catalog (`gradle/libs.versions.toml`):

```
app/                       Application: companion app + IME service
 ├─ ime/                   FlorisBoard-style ImeService, ImeRootView, picker UI
 ├─ ui/                    Companion app screens (library, import, tags, settings)
 └─ ReactumApplication.kt  Service-locator singletons (no DI framework)
lib/compose/               Reusable Compose plumbing: LifecycleInputMethodService base,
                           AbstractComposeView root, CompositionLocals, theming helpers
lib/data/                  Room entities/DAOs, ImageRepository, ImageFileStore,
                           DataStore prefs. Pure-Kotlin where possible.
source/api/                Pure-Kotlin contract: ImageSource, SourceResult, SourceImage,
                           Capability, ImageSourceRegistry. NO Android deps beyond
                           android.net.Uri. Future providers depend only on this.
source/local/              LocalLibrarySource — implements ImageSource over lib/data.
                           (Future: source/tenor/, source/giphy/, source/unsplash/, ...)
```

Splitting these up front (rather than deferring) keeps the IME service's compile/cold-start surface lean, matches FlorisBoard's discipline, and — critically for the plugin system — **pins the dependency direction**: future provider modules (`source/tenor/` etc.) will depend on `source/api` only, with no path to reach into `lib/data` or `app/`. Setting that fence now is much cheaper than enforcing it after the fact.

### Module dependency graph

```
app  ─►  lib/compose, lib/data, source/api, source/local
source/local  ─►  source/api, lib/data
source/<future provider>  ─►  source/api    (and nothing else in this repo)
lib/compose  ─►  (Compose, AndroidX only)
lib/data  ─►  (Room, DataStore, AndroidX only)
source/api  ─►  (kotlinx-coroutines + android.net.Uri only)
```

`app` is the only module that knows the full set of providers and registers them with `ImageSourceRegistry` at startup.

### Libraries

- **UI**: Jetpack Compose (BOM), Material 3, `LazyVerticalGrid`.
- **Navigation**: Compose Navigation with **Kotlin-serialization type-safe routes** (`@Serializable` data classes), per FlorisBoard's `Routes.kt`.
- **DI**: **None — service-locator pattern** via the `Application` subclass (`val imageRepository = lazy { ImageRepository(this) }` + `Context.imageRepository()` extensions). Avoids Hilt's KSP/build cost; FlorisBoard does the same.
- **Persistence**: Room with KSP; `androidx.datastore.preferences` for small prefs (last-selected tag filter, IME settings).
- **Image loading**: Coil 3 `AsyncImage` with `coil-gif` decoder. See *Animated images* in Key decisions for surfaces.
- **Drag-to-reorder**: `sh.calvin.reorderable` (Compose-native, supports `LazyVerticalGrid`).
- **Background work**: Kotlin coroutines + `StateFlow` + `collectAsStateWithLifecycle()`.
- **Sharing in**: `ACTION_SEND` / `ACTION_SEND_MULTIPLE` intent filter on a dedicated import activity.

## Data model (Room)

```
Image(id, fileName, displayName, importedAt, sortOrder, width, height, mimeType)
Tag(id, name, color?)
ImageTagCrossRef(imageId, tagId)   // many-to-many
```

`displayName` is the user-facing label, **mandatory and non-null**. The import form pre-fills it with the **source file's original filename, including extension** (e.g. `cat.jpg`), resolved via `DocumentFile.fromSingleUri(...).name` or the `OpenableColumns.DISPLAY_NAME` query on the source URI. The user may overwrite it before saving, but the field can never be empty — empty input falls back to a formatted import timestamp like `Friday, 5/8/26 @ 7:35 pm` (locale-aware via `DateTimeFormatter` pattern `EEEE, M/d/yy '@' h:mm a`). If the source URI yields no resolvable filename (rare, e.g. some share-targets), the timestamp is used as the initial pre-fill instead. Editable later from the image detail screen with the same non-empty constraint and same fallback. Distinct from `fileName`, which is the on-disk `<uuid>.<ext>` we control.

Repository exposes `Flow<List<ImageWithTags>>` and a filtered query `imagesForTagsAny(tagIds: Set<Long>)` — **OR semantics** across the supplied tag IDs (union). Empty set returns all images. Results are ordered by global `sortOrder` ascending; `sortOrder` is a single global integer per image (not per-tag), so reordering inside a filtered view still updates the global order — predictable but means filtered reorder shifts positions in the unfiltered list too.

## File storage

- On import: read source URI → decode bounds → copy bytes into `filesDir/images/<uuid>.<ext>` → insert Room row.
- On insert into target app: expose via a `FileProvider` with authority `app.pjb.reactum.fileprovider` (URIs of the form `content://app.pjb.reactum.fileprovider/images/<uuid>.<ext>`) and grant temporary read permission in the `commitContent` call.
- On delete: remove file then Room row inside a transaction.

## Shared UI primitives (`lib/compose/`)

Widgets used by both the companion app and the IME picker live here so each surface's screen code is thin assembly. Pure-Compose, depending only on `lib/data` types and `source/api` for `SourceImage`.

- **`AppTheme { content }`** — Material 3 wrapper. Picks dynamic color on Android 12+, hand-tuned static palette on API 26–30. Reads `AppPrefs.theme.mode` as `StateFlow` so toggling propagates without restart. Full policy in *Theming*.
- **`AppAsyncImage(model, modifier)`** — Coil 3 `AsyncImage` wrapper preconfigured with the `coil-gif` decoder. Single chokepoint guaranteeing GIF / animated WebP animate everywhere images are shown.
- **`ImageGridList(viewMode, images, onImageClick, onReorder? = null, selection? = null)`** — the canonical grid-or-list image widget. `Grid` renders a `LazyVerticalGrid` of `AppAsyncImage` thumbnails; `List` renders a `LazyColumn` of rows (`AppAsyncImage` + `displayName` + inline tag chips). Optional `onReorder` enables `sh.calvin.reorderable` drag handles (companion app passes it; IME picker omits it for read-only ordering). Optional `selection` enables multi-select for bulk actions.
- **`TagChipRow(tags, selectedIds, onSelectionChanged)`** — `FilterChip` row implementing the OR / single-select-default / long-press-for-multi-select behavior from *Tag filter*.
- **`ViewModeToggleIcon(viewMode, onToggle)`** — top-app-bar icon that flips `Icons.Filled.GridView` ↔ `Icons.Filled.ViewList` and writes `AppPrefs.library.viewMode` (the shared key the IME picker also reads).

## IME service

Mirrors FlorisBoard's lifecycle/Compose plumbing — see `app/src/main/kotlin/dev/patrickgold/florisboard/ime/lifecycle/LifecycleInputMethodService.kt` and `ime/window/ImeRootView.kt` in `~/Projects/florisboard/`.

- **`LifecycleInputMethodService`** (in `lib/compose/`) — abstract base class extending `InputMethodService` and implementing `LifecycleOwner`, `ViewModelStoreOwner`, `SavedStateRegistryOwner`. Provides `installViewTreeOwners()` to attach the three owners to the input window's decor view so Compose, ViewModels, and rememberSaveable all work.
- **`ReactumImeService`** (in `app/ime/`) — extends `LifecycleInputMethodService`. In `onCreateInputView()`, calls `installViewTreeOwners()`, then returns an `ImeRootView` (an `AbstractComposeView` subclass) whose `Content()` provides CompositionLocals (`LocalImageRepository`, `LocalEditorInstance`, `LocalInputFeedbackController`), wraps the tree in `MaterialTheme` with dynamic color (Android 12+), and renders the `PickerScreen`.
- **Edge-to-edge**: `WindowCompat.setDecorFitsSystemWindows(window.window, false)` in `onCreate()`.
- **EditorInstance** — small wrapper around `currentInputConnection` + `currentInputEditorInfo`. Reads `EditorInfoCompat.getContentMimeTypes(editorInfo)` to decide commitContent vs. clipboard fallback (mirrors FlorisBoard's `EditorInstance.kt`).
- **Picker UI**: `TagChipRow` at top, then `ImageGridList(viewMode, images, onImageClick = ::insert)` — `onReorder` omitted, so picker is read-only ordering. Toolbar: switch-to-previous-IME button, open-companion-app shortcut, `ViewModeToggleIcon`, **backspace button**. (All composables from *Shared UI primitives*.)
- **Empty states**: zero images → "No images yet" message + "Open companion app" button. Tag filter selected with zero matches → "No matches for [tag]" + clear-filter button.
- **Open-companion-app shortcut**: from the IME service, `startActivity(Intent(this, MainActivity::class.java).addFlags(FLAG_ACTIVITY_NEW_TASK))`. The OS will dismiss the IME and bring up the activity (over the lockscreen if device is unlocked, else after unlock).
- **Backspace button**: deletes the character (or selection) before the cursor. Tap → `inputConnection.deleteSurroundingText(1, 0)` when no selection, or `inputConnection.commitText("", 1)` when there is one. Long-press → repeat-delete on a coroutine timer (initial 400 ms delay, then ~50 ms cadence) until release; cancel on `ACTION_UP` / `ACTION_CANCEL`. Provides haptic feedback via `performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)`.
- **Insertion path**:
  1. Build `InputContentInfoCompat(uri, ClipDescription("image", arrayOf(mimeType)), null)`.
  2. `inputConnection.finishComposingText()`.
  3. `InputConnectionCompat.commitContent(ic, editorInfo, info, INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)`.
  4. If it returns `false` or the editor advertises no image MIME → put the URI on `ClipboardManager` and show an in-IME snackbar telling the user to paste.

## Companion app screens

1. **Library** — `ImageGridList(viewMode, images, onImageClick, onReorder, selection)` with all options enabled: drag-to-reorder, multi-select for bulk tag/delete. Top-app-bar holds `ViewModeToggleIcon` + a FAB to import. (Composables from *Shared UI primitives*.)
2. **Import flow** — launched from FAB (Photo Picker via `ActivityResultContracts.PickMultipleVisualMedia`) or via share-intent (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`, URIs read from `EXTRA_STREAM`). Both entry points hand off to the same `ImportScreen` composable. Layout: a **horizontal Material 3 carousel** of per-image cards — current card centered, next card peeks at the right edge so the user knows there's more. Each card shows the image preview, the **name field** (defaulting/fallback per Data model), and a tag selector. Above the carousel: a "same tags for all" toggle that applies one tag set across every image. A single Save button at the bottom commits all images in one transaction.
3. **Image detail** — preview, **rename** (inline-editable display name), edit tags, delete.
4. **Tag manager** — list of tags, create/rename/delete (deleting a tag removes cross-refs but keeps images).
5. **Settings** — instructions to enable the IME (link to system settings via `Settings.ACTION_INPUT_METHOD_SETTINGS`), theme mode (Light / Dark / System), default tag filter (a single tag pre-selected when the IME picker opens — empty by default means "show all"). Same `MainActivity` is used as the IME's `settingsActivity` referenced from `method.xml`, deep-linked to the Settings route.

## Critical files to create

Build / config:
- `settings.gradle.kts`, root `build.gradle.kts`, `gradle/libs.versions.toml`.
- `app/build.gradle.kts`, `lib/compose/build.gradle.kts`, `lib/data/build.gradle.kts`, `source/api/build.gradle.kts`, `source/local/build.gradle.kts`.
- `app/src/main/AndroidManifest.xml` — `<service>` for IME with `BIND_INPUT_METHOD` permission and `android.view.im` intent filter; share-target activity (`ACTION_SEND` / `SEND_MULTIPLE`); `FileProvider`; `android:enableOnBackInvokedCallback="true"` on the application.
- `app/src/main/res/xml/method.xml` — IME metadata (subtype, settings activity).
- `app/src/main/res/xml/file_paths.xml` — `<files-path name="images" path="images/"/>`.

`lib/compose/` (IME plumbing + shared UI primitives):
- `LifecycleInputMethodService.kt` — base class implementing the three owner interfaces.
- `ImeComposeRoot.kt` — `AbstractComposeView` helper + CompositionLocals.
- `Theme.kt` — `AppTheme` Material 3 wrapper with dynamic-color fallback.
- `AppAsyncImage.kt` — Coil 3 wrapper with `coil-gif` decoder.
- `ImageGridList.kt` — shared grid/list image widget.
- `TagChipRow.kt` — shared filter-chip row.
- `ViewModeToggleIcon.kt` — top-app-bar grid/list toggle.

App / IME (`app/`):
- `ReactumApplication.kt` — service-locator singletons + `Context.imageRepository()` extensions.
- `ime/ReactumImeService.kt`, `ime/ImeRootView.kt`, `ime/PickerScreen.kt`, `ime/EditorInstance.kt`.
- `ui/MainActivity.kt`, `ui/Routes.kt` (serializable routes), `ui/library/`, `ui/import/`, `ui/tags/`, `ui/settings/`.

Data (`lib/data/`):
- `AppDatabase.kt`, `Image.kt`, `Tag.kt`, `ImageTagCrossRef.kt`, `ImageDao.kt`, `TagDao.kt`.
- `ImageRepository.kt` — exposes `Flow<List<ImageWithTags>>` and `imagesForTagsAny(Set<Long>)`.
- `ImageFileStore.kt` — copies imports into `filesDir/images/<uuid>.<ext>`.
- `AppPrefs.kt` — DataStore Preferences wrapper.

Plugin contract (`source/api/`):
- `ImageSource.kt`, `SourceResult.kt`, `SourceImage.kt`, `Capability.kt`, `ImageSourceRegistry.kt`.

Built-in provider (`source/local/`):
- `LocalLibrarySource.kt` — implements `ImageSource` over `ImageRepository`.

## Image-source plugin system

V1 ships with one source — the user's local library — but the data model and UI seams are designed so future sources (Tenor, Giphy, Unsplash, custom HTTP, etc.) drop in without touching the picker or the IME service.

### Interface (`source/api/`)

```kotlin
interface ImageSource {
    val id: String                    // stable: "local", "tenor", ...
    val displayName: String
    val icon: ImageVector?
    val capabilities: Set<Capability> // SEARCH, BROWSE, SHOW_TAG_FILTER
    suspend fun search(query: String, page: Int = 0): SourceResult
    suspend fun browse(page: Int = 0): SourceResult = search("", page)
    /** Resolve [item] to a content:// URI ready for commitContent / clipboard. */
    suspend fun materialize(item: SourceImage): Uri
}

data class SourceResult(val items: List<SourceImage>, val nextPage: Int?)
data class SourceImage(
    val sourceId: String,
    val remoteId: String,
    val previewUri: Uri,        // for grid thumbnail (already loadable by Coil)
    val mimeType: String,
    val attribution: String? = null,   // required for Tenor/Giphy/Unsplash TOS
)
```

`materialize()` is the single seam for "I have a search result, give me a URI to insert." For `LocalLibrarySource` it's a no-op that returns the existing FileProvider URI. For remote sources it downloads bytes (suspending) into `cacheDir/remote/<sha>.<ext>` and returns a FileProvider URI over that cache file. Cache eviction is LRU on size (e.g. 200 MB cap); local library files are untouched.

`Capability.SHOW_TAG_FILTER` is purely a UI hint to the picker — only `LocalLibrarySource` advertises it. Remote sources advertise `SEARCH` and/or `BROWSE` instead, and the picker shows a search field for them.

A central `ImageSourceRegistry` (singleton on the `Application`, FlorisBoard-style) holds the active sources. `LocalLibrarySource` wraps `ImageRepository` and is always registered.

### Selection → insertion

The picker's tap handler is source-agnostic:
1. `val uri = activeSource.materialize(item)` (suspends; shows progress for remote sources).
2. Build `InputContentInfoCompat(uri, ClipDescription("image", arrayOf(item.mimeType)), null)`.
3. Hand off to the same `commitContent` / clipboard fallback path used everywhere else.

### Plugin loading strategy

- **v1**: built-in providers only, registered in code at app startup. No dynamic loading.
- **v2 candidates** (decide later): in-process providers compiled into the app behind a feature flag, *or* separate signed APKs discovered via `PackageManager.queryIntentServices()` with a custom `<intent-filter>` (the path FlorisBoard's spell-checker / extension system uses). The `ImageSource` interface is intentionally pure-Kotlin + URIs to keep the IPC boundary trivial when we get there.

### v1 scope

`LocalLibrarySource` is the only registered source. The picker shows a horizontal **source switcher** (icon row) above the tag chips that auto-hides when only one source is registered, so v1 surfaces no extra chrome. A search field appears when the active source advertises `Capability.SEARCH`; tag chips appear when it advertises `Capability.SHOW_TAG_FILTER`. No network code and no provider settings UI in v1.

## Theming (Material You)

Both the companion app and the IME picker use **Material 3 with dynamic color** (Material You).

- **Android 12+ (API 31+)**: `dynamicLightColorScheme(context)` / `dynamicDarkColorScheme(context)` — pulls from system wallpaper accent.
- **API 26–30 fallback**: a hand-tuned static `lightColorScheme()` / `darkColorScheme()` brand palette in `lib/compose/Theme.kt`.
- **Light/dark/auto** is a user-selectable preference stored in DataStore (`AppPrefs.theme.mode`):
  - `System` (default) — `isSystemInDarkTheme()` picks per OS setting.
  - `Light` / `Dark` — forced.
  - Surfaced in companion-app Settings as a single segmented-button or dropdown control.
- **IME picker** reads the same preference so the keyboard stays consistent with the app, regardless of the host editor's theme. Re-collected as a `StateFlow` so toggling in the app updates the IME without a service restart.
- Status / nav bar handling in the companion app uses `enableEdgeToEdge()` (AndroidX Activity) with `SystemBarStyle.auto(...)` so bar icon contrast follows the resolved theme.

## Verification (end-to-end)

1. Install on a device/emulator (API 26+). Enable the IME in system settings, switch to it.
2. Companion app: import 3+ images via Photo Picker. Confirm the name field is pre-filled with each source file's original filename (e.g. `cat.jpg`); leave one as-is, give the others custom names; clear one and verify it falls back to the formatted timestamp (e.g. `Friday, 5/8/26 @ 7:35 pm`) on save; assign overlapping tags; reorder. Toggle library between grid and list view — names appear in list view, view-mode preference survives an app restart. Switch to the IME, toggle its view-mode — names appear there too, and the choice round-trips with the companion app's preference. Open an image, rename it, confirm the new name shows in both the library and the IME picker (in list view).
3. Open Gmail compose / Messages: switch keyboard → tap tag chip → tap image → image attaches inline (commitContent path).
4. Open a plain `EditText` test app: image URI lands on clipboard with a toast (fallback path). Type some text via another keyboard, switch to ours, tap backspace — last character is removed; long-press — characters delete continuously until release.
5. Share an image from Photos → companion app appears as share target → tag form → image visible in library.
6. Delete an image in the library → file removed from `filesDir/images/`, gone from IME picker.
7. Toggle Settings → Theme between Light / Dark / System; confirm both companion app and IME picker recolor immediately. On Android 12+, change the device wallpaper and verify the accent color updates in both surfaces.

## Wishlist

Out-of-scope items live in [wishlist.md](wishlist.md).
