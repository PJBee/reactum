# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Library Screen — Plan

Build out [LibraryScreen.kt](app/src/main/kotlin/app/pjb/reactum/ui/screens/LibraryScreen.kt) with:

1. An animated FAB menu (M3 Expressive) with items "Add Image" and "Select".
2. An empty-state placeholder with icon and "+ Import" button.
3. A gallery view for when images exist: 3 columns on compact, item add/remove/reorder animated, GIFs animate inline.

Nothing is wired to handlers yet — pass `onClick = {}` and TODO comments.

---

## Components & imports

### FAB menu (M3 Expressive, stable in `compose-material3 1.5.0-alpha19`)

Use the native menu, not a hand-rolled animation. It handles the expand/collapse + scrim + staggered item animation.

```kotlin
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.animateIcon // for the morphing add→close icon
```

Icons (already in the project via `com.composables:icons-material-symbols-rounded-cmp`, see [MainScreen.kt:26-31](app/src/main/kotlin/app/pjb/reactum/ui/screens/MainScreen.kt)):

```kotlin
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Close
import com.composables.icons.materialsymbols.rounded.Image           // "Add Image" item
import com.composables.icons.materialsymbols.rounded.Check_box_outline_blank // "Select" item — already imported in MainScreen
import com.composables.icons.materialsymbols.rounded.Photo_library   // empty-state placeholder icon
```

Shape:

```kotlin
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryFabMenu(
    onAddImage: () -> Unit,
    onSelect: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    FloatingActionButtonMenu(
        expanded = expanded,
        button = {
            ToggleFloatingActionButton(
                checked = expanded,
                onCheckedChange = { expanded = it },
            ) {
                val icon = if (checkedProgress > 0.5f) MaterialSymbols.Rounded.Close
                           else MaterialSymbols.Rounded.Add
                Icon(icon, contentDescription = if (expanded) "Close menu" else "Open menu")
            }
        },
    ) {
        FloatingActionButtonMenuItem(
            onClick = { expanded = false; onAddImage() },
            icon = { Icon(MaterialSymbols.Rounded.Image, contentDescription = null) },
            text = { Text("Add Image") },
        )
        FloatingActionButtonMenuItem(
            onClick = { expanded = false; onSelect() },
            icon = { Icon(MaterialSymbols.Rounded.Check_box_outline_blank, contentDescription = null) },
            text = { Text("Select") },
        )
    }
}
```

Notes:
- `FloatingActionButtonMenu` renders a scrim and stacks `FloatingActionButtonMenuItem` rows above the FAB with built-in staggered animation. No custom `AnimatedVisibility` needed.
- `ToggleFloatingActionButton` exposes `checkedProgress` inside its scope — use it for the icon crossfade, or just swap based on `expanded`.
- `rememberSaveable` for `expanded` so rotation doesn't drop the menu state.

### Empty state

Plain Compose primitives — no new deps.

```kotlin
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
```

Shape:

```kotlin
@Composable
private fun LibraryEmptyState(onImport: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().padding(24.dp),
    ) {
        Icon(
            MaterialSymbols.Rounded.Photo_library,
            contentDescription = null,
            modifier = Modifier.size(96.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Text("Your library is empty", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Import images to get started.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onImport) {
            Icon(MaterialSymbols.Rounded.Add, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Import")
        }
    }
}
```

### Gallery (non-empty state)

Reuse the existing [ImageGridList.kt](lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/grid/ImageGridList.kt) — it already does `LazyVerticalGrid` + Coil `AsyncImage` with crossfade. Two small changes needed:

1. **3 wide on compact:** the current `GridCells.Adaptive(96.dp)` gives a variable count. To force exactly 3 on compact and adapt up on larger screens, pass column count from the screen and switch on `WindowSizeClass`:

   ```kotlin
   import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
   import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass

   val widthClass = currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass
   val columns = when (widthClass) {
       WindowWidthSizeClass.COMPACT  -> 3
       WindowWidthSizeClass.MEDIUM   -> 5
       else                          -> 7
   }
   ```

   Then add a `columns: Int` (or `columns: GridCells`) parameter to `ImageGridList`/`ImageGrid` and pass `GridCells.Fixed(columns)`. Default it to `GridCells.Adaptive(96.dp)` to keep current callers working.

   Dep check: `androidx.compose.material3:material3-adaptive` / `material3-window-size-class` — verify in [gradle/libs.versions.toml](gradle/libs.versions.toml); if not present, add it. Fallback without the dep: use `BoxWithConstraints` and pick 3/5/7 from `maxWidth` thresholds (600.dp, 840.dp).

2. **Animated item placement:** wrap the grid item in `Modifier.animateItem()` (replaces the older `animateItemPlacement()` in current Compose Foundation) so add/remove/reorder transitions animate. Apply on the root `Modifier` of `ImageGridItem` inside `gridItems(...) { image -> ... }`:

   ```kotlin
   Box(modifier = Modifier.animateItem().padding(2.dp)...)
   ```

   The grid already passes stable `key = { it.id }` at [ImageGridList.kt:105](lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/grid/ImageGridList.kt) — animation requires this, and it's already done.

3. **GIFs animate:** [app/build.gradle.kts](app/build.gradle.kts) already pulls `libs.coil.gif`. Coil 3 animates GIFs by default as long as the `GifDecoder.Factory()` is registered on the ImageLoader. Confirm in the Koin module ([di/AppModule.kt](app/src/main/kotlin/app/pjb/reactum/di/AppModule.kt)) that the `ImageLoader` adds `add(GifDecoder.Factory())` (or `AnimatedImageDecoder.Factory()` on API 28+). If not, add it — without that step, GIFs render as a static first frame.

4. **Mapping:** `viewModel.images: StateFlow<List<ImageWithTags>>` → `.map { it.toUiModel() }` via [UiMappers.kt](app/src/main/kotlin/app/pjb/reactum/ui/mapping/UiMappers.kt) at the screen call site (or `remember(images) { images.map { it.toUiModel() } }`). Pass the existing `viewMode` from the VM — it'll already be `ViewMode.Grid` by default.

Call shape inside `LibraryScreen`:

```kotlin
ImageGridList(
    images = remember(images) { images.map { it.toUiModel() } },
    viewMode = viewModeState,
    columns = GridCells.Fixed(columns),
    // selection/onImageClick/onReorder = null for now — not wired
)
```

---

## Screen structure

[LibraryScreen.kt](app/src/main/kotlin/app/pjb/reactum/ui/screens/LibraryScreen.kt) currently just renders centered text. Update it to:

1. Collect `images` from the existing `LibraryViewModel` via `koinViewModel()` so the empty branch reflects real state. Use `collectAsStateWithLifecycle()` on `viewModel.images`.
2. Wrap in a `Box(Modifier.fillMaxSize().padding(paddingValues))`.
3. Branch: empty → `LibraryEmptyState`, non-empty → `ImageGridList` (see above).
4. Overlay the FAB menu in the bottom-right via `Modifier.align(Alignment.BottomEnd).padding(16.dp)`.

**FAB placement decision:** put the FAB *inside* `LibraryScreen` (using `Box` alignment), not in `MainScreen`'s `Scaffold.floatingActionButton`, because:
- Only the Library tab should show it; `MainScreen`'s scaffold is shared across all three tabs.
- The menu's scrim should overlay only the library content area, not the bottom navigation bar.
- Keeps `MainScreen` thin and consistent with the current per-tab composition pattern at [MainScreen.kt:120-134](app/src/main/kotlin/app/pjb/reactum/ui/screens/MainScreen.kt).

Trade-off: the FAB will sit above the bottom nav bar — pad the bottom by `paddingValues.calculateBottomPadding() + 16.dp` so it clears it.

---

## Signature changes

[LibraryScreen.kt:14-26](app/src/main/kotlin/app/pjb/reactum/ui/screens/LibraryScreen.kt) — add callbacks (all default to `{}` for now since nothing is wired):

```kotlin
fun LibraryScreen(
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues = PaddingValues(0.dp),
    onNavigateToImport: (uris: List<String>) -> Unit,
    onNavigateToImageDetail: (imageId: Long) -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
    onAddImage: () -> Unit = {},   // TODO: launch photo picker
    onStartSelection: () -> Unit = {}, // TODO: enter selection mode
    onImportClicked: () -> Unit = {},  // TODO: same flow as "Add Image"?
    // existing pass-through params left intact
    onToggleOverflowMenu: () -> Unit = {},
    isOverflowMenuExpanded: Boolean = false,
    onDismissOverflowMenu: () -> Unit = {},
    onDeleteSelected: () -> Unit = {},
    viewMode: ViewMode? = null,
    onToggleViewMode: () -> Unit = {},
    selectionSelectedCount: Int = 0,
)
```

No changes needed at the [MainScreen.kt:123-127](app/src/main/kotlin/app/pjb/reactum/ui/screens/MainScreen.kt) call site — new params have defaults.

---

## Suggestions / open questions

- **"+ Import" vs "Add Image":** these likely do the same thing (open photo picker). Worth confirming — if so, the FAB's "Add Image" item and the empty-state button should call the same handler when wired. Leaving as two distinct lambdas in the signature keeps options open.
- **Tonal scrim:** `FloatingActionButtonMenu` draws its own scrim. If you want the bottom nav bar visible *through* the scrim, that requires moving the FAB to `Scaffold.floatingActionButton` — flagging the trade-off here.
- **Tests:** existing [LibraryViewModelTest.kt](app/src/test/java/app/pjb/reactum/ui/library/LibraryViewModelTest.kt) is unaffected. Worth adding a Compose UI test that asserts the empty state is visible when `images` is empty and the FAB menu items appear on expand — but only after handlers exist.
- **Accessibility:** `contentDescription` on the toggle should announce state change ("Open menu" / "Close menu" as shown above). Item icons can be `null` since the text label is read.

---

## Todo list

Each step is atomic and self-contained: it names the file, the symbol, and the change. No step depends on conversation context to execute.

### Preflight checks

1. In `gradle/libs.versions.toml`, check whether `androidx.compose.material3:material3-window-size-class` (or `material3-adaptive`) is declared. If not, add an alias for it and add `implementation(libs.compose.material3.window.size.class)` to `app/build.gradle.kts`. Sync Gradle.
2. In `app/src/main/kotlin/app/pjb/reactum/di/AppModule.kt`, locate the Koin `ImageLoader` definition. If it does not register a GIF decoder, add `.components { add(coil3.gif.AnimatedImageDecoder.Factory()) }` (API 28+, which matches `minSdk = 28` in `app/build.gradle.kts`). If no `ImageLoader` is defined in Koin, skip — Coil uses a default loader and the `coil-gif` artifact registers `AnimatedImageDecoder` automatically on API 28+.

### Extend `ImageGridList` to accept a column count

3. In `lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/grid/ImageGridList.kt`, add a parameter `columns: GridCells = GridCells.Adaptive(96.dp)` to the public `ImageGridList` composable. Forward it to the private `ImageGrid` composable.
4. In the same file, add the matching `columns: GridCells` parameter to the private `ImageGrid` composable and pass it to `LazyVerticalGrid(columns = columns, …)` in place of the hardcoded `GridCells.Adaptive(96.dp)`.
5. In the same file, inside the `gridItems(images, key = { it.id }) { image -> … }` block of `ImageGrid`, change the root `Modifier` of `ImageGridItem` so it begins with `Modifier.animateItem()` before the existing `.padding(2.dp).clip(...).combinedClickable(...)` chain. Add the matching import for `androidx.compose.foundation.lazy.grid.LazyGridItemScope.animateItem` (it's an extension on the item scope, so the modifier must be declared inside the `gridItems` lambda, not at the call site).

### Build the empty state composable

6. Create a new private `@Composable` function `LibraryEmptyState(onImport: () -> Unit)` at the bottom of `app/src/main/kotlin/app/pjb/reactum/ui/screens/LibraryScreen.kt`. It renders a vertically centered `Column` (fillMaxSize, padding 24.dp, center alignment) containing: an `Icon` using `MaterialSymbols.Rounded.Photo_library` (size 96.dp, tint `MaterialTheme.colorScheme.onSurfaceVariant`), 16.dp `Spacer`, a `Text` "Your library is empty" (`titleMedium`), 8.dp `Spacer`, a `Text` "Import images to get started." (`bodyMedium`, onSurfaceVariant), 24.dp `Spacer`, and a `Button(onClick = onImport)` whose content is an `Icon` (`MaterialSymbols.Rounded.Add`), 8.dp `Spacer`, `Text("Import")`.

### Build the FAB menu composable

7. At the top of `LibraryScreen.kt`, add the file-level annotation `@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)`.
8. Create a new private `@Composable` function `LibraryFabMenu(onAddImage: () -> Unit, onSelect: () -> Unit)` in `LibraryScreen.kt`. It holds a `rememberSaveable { mutableStateOf(false) }` for `expanded`, renders a `FloatingActionButtonMenu(expanded = expanded, button = { … })`, with the `button` slot containing a `ToggleFloatingActionButton(checked = expanded, onCheckedChange = { expanded = it })` whose content is an `Icon` switching between `MaterialSymbols.Rounded.Close` (when `expanded`) and `MaterialSymbols.Rounded.Add`, with `contentDescription` "Close menu" / "Open menu".
9. Inside the `FloatingActionButtonMenu` content slot from step 8, add two `FloatingActionButtonMenuItem` rows:
   - icon `MaterialSymbols.Rounded.Image`, text "Add Image", onClick `{ expanded = false; onAddImage() }`.
   - icon `MaterialSymbols.Rounded.Check_box_outline_blank`, text "Select", onClick `{ expanded = false; onSelect() }`.

### Wire the screen body

10. In `LibraryScreen.kt`, update the `LibraryScreen` function signature to add (with defaults so existing callers compile unchanged): `viewModel: LibraryViewModel = koinViewModel()`, `onAddImage: () -> Unit = {}`, `onStartSelection: () -> Unit = {}`, `onImportClicked: () -> Unit = {}`. Leave the existing parameters in place.
11. In the body of `LibraryScreen`, collect state with `val images by viewModel.images.collectAsStateWithLifecycle()` and `val viewModeState by viewModel.viewMode.collectAsStateWithLifecycle()`. Add the necessary imports for `collectAsStateWithLifecycle`, `koinViewModel`, `LibraryViewModel`, `getValue`.
12. In `LibraryScreen` body, compute the column count: read `currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass` and map COMPACT → 3, MEDIUM → 5, else → 7, stored as `val columns: Int`. If step 1 determined the window-size-class artifact is unavailable, instead wrap the gallery branch in `BoxWithConstraints` and derive `columns` from `maxWidth`: `<600.dp` → 3, `<840.dp` → 5, else 7.
13. Replace the existing `Box { Text("Library") }` body with a `Box(modifier = Modifier.padding(paddingValues).fillMaxSize())` that contains:
    - When `images.isEmpty()`: call `LibraryEmptyState(onImport = onImportClicked)`.
    - When `images.isNotEmpty()`: call `ImageGridList(images = images.map { it.toUiModel() }, viewMode = viewModeState, columns = GridCells.Fixed(columns))`. Wrap the `.map { it.toUiModel() }` in `remember(images) { … }`. Import `ImageWithTags.toUiModel` from `app.pjb.reactum.ui.mapping.UiMappers`.
    - In both cases, overlay a `Box(Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp))` containing `LibraryFabMenu(onAddImage = onAddImage, onSelect = onStartSelection)`.

### Verify

14. Run `./gradlew :app:compileDebugKotlin` and resolve any unresolved imports or unused-parameter warnings before continuing.
15. Run `./gradlew :app:assembleDebug`, install on a device/emulator, and on the Library tab confirm: (a) with an empty DB the placeholder icon + "Import" button appear; (b) tapping the FAB expands a menu with "Add Image" and "Select" above it and dims only the library area (not the bottom nav); (c) tapping outside the menu collapses it; (d) after importing images via the existing import flow, the gallery shows 3 columns on a phone and items animate in.
16. Run `./gradlew test` to confirm `LibraryViewModelTest` still passes (no VM changes were made, so it should).
