# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Enhance Import Card UI

## Goal

Improve the import card with: (1) tappable image placeholder that opens system image picker for single static or animated image, (2) selected image display cropped to placeholder dimensions, (3) replace-icon overlay indicator, (4) smart tag suggestions in the tag list showing which smart tags the image would belong to if saved.

## Future-Proofing: Smart Tag Criteria

Currently smart tags are hardcoded constants in `SmartTag` object ("All" and "GIFs"). When user-defined smart tags are added (e.g., "Screenshots", "Selfies"), they will need matching criteria too. To avoid scattering MIME-type checks across ViewModels:

- **Introduce `SmartTagDefinition(tag: Tag, matches: (String?) -> Boolean)`** — a wrapper that pairs a `Tag` with its matching predicate. `SmartTag.ALL` and `SmartTag.GIFS` become `SmartTagDefinition` instances; their `tag` field replaces the current bare `Tag` constants. This is preferable to adding a `matches()` method to the `Tag` data class (which is shared by user tags too) and preferable to a central `when (tagId)` switch (which wouldn't scale to user-defined tags loaded from the DB).
- **`SmartTag.definitions: List<SmartTagDefinition>`** — the authoritative list of hardcoded smart tag definitions. When user-defined smart tags arrive, they'll be stored in the DB with serialized criteria and loaded as additional `SmartTagDefinition` instances with criteria lambdas reconstructed from stored rules.
- **`ImportViewModel.getSmartTagSuggestions(index)` will iterate `SmartTag.definitions`** and collect those where `def.matches(item.mimeType)`, returning their tag IDs. No VM change needed when a new smart tag is added to `SmartTag.kt`.
- **`LibraryViewModel` will use the same `SmartTagDefinition.matches`** instead of the current `when` block with hardcoded `SmartTag.ID_GIFS` checks (deferred — see Step 7).

This way, adding a new smart tag is a single change to `SmartTag.kt` — no VM changes needed.

## Files to Modify

### 1. `lib/data/src/main/java/app/pjb/reactum/lib/data/entity/SmartTag.kt`

Introduce `SmartTagDefinition` and update `SmartTag` constants:

```kotlin
data class SmartTagDefinition(
    val tag: Tag,
    val matches: (String?) -> Boolean,
)

object SmartTag {
    const val TYPE = "smart"
    const val ID_ALL = -1L
    const val ID_GIFS = -2L

    val ALL = SmartTagDefinition(
        tag = Tag(id = ID_ALL, name = "All", type = TYPE),
        matches = { true },
    )
    val GIFS = SmartTagDefinition(
        tag = Tag(id = ID_GIFS, name = "GIFs", type = TYPE),
        matches = { mimeType ->
            mimeType?.contains("gif", ignoreCase = true) == true ||
            mimeType?.contains("video", ignoreCase = true) == true
        },
    )

    val definitions: List<SmartTagDefinition> = listOf(ALL, GIFS)
}
```

Callers that previously used `SmartTag.ALL` or `SmartTag.GIFS` as `Tag` objects now use `.tag` (e.g., `SmartTag.ALL.tag`).

### 2. `app/src/main/kotlin/app/pjb/reactum/ui/import/ImportViewModel.kt`

- Add `imageReplaced: Boolean = false` to `ImportItem` data class — tracks whether the user has actively replaced the image via the picker. Items start with `imageReplaced = false` (show placeholder UI) even though they already have a URI from the initial import; `imageReplaced = true` means show the actual image.
- Add `replaceImage(index: Int, uri: String)` — updates item's URI and sets `imageReplaced = true`
- Add `getSmartTagSuggestions(index: Int): Set<Long>` — iterates `SmartTag.definitions` and collects IDs where `def.matches(item.mimeType)` is true
  - This is future-proof: it works with any number of smart tag definitions
- Update `tagsWithSmart` to map `SmartTagDefinition.tag` (not the definition directly)
- Update `save()` to merge user-selected tagIds with smart tag suggestions: the effective tagIds should include both the user's manual selections AND the matched smart tag IDs

### 3. `app/src/main/kotlin/app/pjb/reactum/ui/import/ImportCard.kt`

- Accept new parameters: `index: Int`, `imageReplaced: Boolean`, `onImageTap: () -> Unit`, `smartTagSuggestions: Set<Long>`
- **Remove** the existing `filteredSmartTags` `remember` block (lines 42–53). This block currently hides the GIFs smart tag for non-GIF images; the new approach instead shows all smart tags and uses `suggestedIds` to highlight applicable ones with a border. The `smartTags` parameter is passed directly to `TagChipRow` without pre-filtering.
- Wrap the image area `Box` with `Modifier.clickable` (using `rememberCancellableIndicator()` for proper ripple behavior) to trigger `onImageTap`
- Inside the Box, conditionally render:
  - `imageReplaced`: `AppAsyncImage(model = item.uri, contentDescription = null, contentScale = ContentScale.Crop)` filling the Box
  - `!imageReplaced`: current broken-image icon + text, centered
- Add overlay in bottom-right corner: `Box` with `Modifier.align(Alignment.BottomEnd).padding(8.dp)` containing:
  - A `Surface` with `containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)`, `shape = RoundedCornerShape(12.dp)`, `tonalElevation = 2.dp`
  - `Icon(MaterialSymbols.Rounded.Add_A_Photo, contentDescription = stringResource(R.string.import_replace_image))`
  - `Modifier.clickable(onClick = onImageTap)` — inner clickable takes precedence over parent Box's clickable
- Update `TagChipRow` call to pass all `smartTags` (unfiltered) and `suggestedIds = smartTagSuggestions`

### 4. `lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/tags/TagChipRow.kt`

- Add optional `suggestedIds: Set<Long> = emptySet()` parameter
- For smart tag chips where `tag.id in suggestedIds`, apply a primary-colored border: `Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))`
- Smart tags remain non-interactive AssistChips (empty onClick) — the border is purely visual to indicate auto-assignment on save
- User tags remain interactive FilterChips for multi-select
- Non-breaking change: parameter is optional with default `emptySet()`

### 5. `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryViewModel.kt`

- Replace the hardcoded `when` block in the `images` combine with a call to `SmartTagDefinition.matches`:
  ```kotlin
  val images: StateFlow<List<ImageWithTags>> = combine(
      repository.observeAll(),
      _tagIds,
  ) { images: List<ImageWithTags>, tagIds: Set<Long> ->
      when {
          tagIds.isEmpty() -> images
          else -> images.filter { iwts ->
              tagIds.any { tagId ->
                  // Smart tags match by criteria; user tags match by association
                  if (tagId < 0) {
                      // Smart tag — evaluate its matches() against each image
                      // This requires access to smart tag definitions
                  } else {
                      iwts.tags.any { it.id == tagId }
                  }
              }
          }
      }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
  ```
- **Note**: This is a larger refactor that may be deferred to a separate task. For this implementation, keep the current `when` block but add a comment noting that `SmartTag.definitions` should be used when user-defined smart tags arrive. The `ImportViewModel` smart tag suggestions will still use the future-proof pattern.

### 6. `app/src/main/kotlin/app/pjb/reactum/ui/screens/ImportScreen.kt`

- Register `ActivityResultContracts.PickSingleVisualMedia(PickVisualMedia.ImageOnly)` launcher via `rememberLauncherForActivityResult`
- For multi-item import, track the tapped card index via `mutableStateOf<Int?>` — a single launcher handles all cards
- On launcher result, call `vm.replaceImage(selectedIndex, result.toString())` and reset `selectedIndex`
- Pass new parameters to each `ImportCard`: `index`, `imageReplaced = item.imageReplaced`, `onImageTap = { selectedIndex = index; launcher.launch(PickVisualMedia.ImageOnly) }`, `smartTagSuggestions = vm.getSmartTagSuggestions(index)`
- The `ReactumFloatingToolbar` `onAddImage` handler can trigger a multi-image picker (deferred for now — keep as empty lambda)

### 7. `app/src/main/res/values/strings.xml`

- Add `<string name="import_replace_image">Replace image</string>`

## Implementation Steps

### Step 1: Update `SmartTag.kt` with `SmartTagDefinition`
- Introduce `SmartTagDefinition(tag: Tag, matches: (String?) -> Boolean)`
- Convert `ALL` and `GIFS` to `SmartTagDefinition` instances
- Expose `SmartTag.definitions: List<SmartTagDefinition>`
- Update all callers of `SmartTag.ALL`/`SmartTag.GIFS` to use `.tag`

### Step 2: Update `ImportItem` and `ImportViewModel`
- Add `imageReplaced: Boolean = false` to `ImportItem`
- Add `replaceImage(index: Int, uri: String)` method
- Implement `getSmartTagSuggestions(index: Int): Set<Long>` using `SmartTag.definitions`
- Update `save()` to merge smart tag suggestions with user tag selections

### Step 3: Update `TagChipRow` to support suggested tags
- Add `suggestedIds: Set<Long> = emptySet()` parameter
- Apply primary border to suggested smart tags

### Step 4: Update `ImportCard` with image picker and replace overlay
- Remove `filteredSmartTags` remember block; pass all smart tags unfiltered
- Add tappable Box, conditional image rendering (`imageReplaced`), replace icon overlay
- Pass `suggestedIds` to `TagChipRow`

### Step 5: Wire up image picker in `ImportScreen`
- Register launcher, track tapped index, call `vm.replaceImage()`

### Step 6: Add string resource
- Add `import_replace_image` string

### Step 7: (Deferred) Update `LibraryViewModel` to use `SmartTagDefinition.matches`
- Replace hardcoded `when` block with criteria-based filtering
- This is a larger refactor; the import card smart tag suggestions will already be future-proof

## TDD Approach

### Tests for `SmartTag`
1. `ALL.matches returns true for any mime type`
2. `ALL.matches returns true for null mime type`
3. `GIFS.matches returns true for image/gif`
4. `GIFS.matches returns true for video/*`
5. `GIFS.matches returns false for image/jpeg`
6. `GIFS.matches returns false for null`

### Tests for `ImportViewModel`
1. `replaceImage updates item URI and sets imageReplaced to true`
2. `replaceImage does nothing for out of bounds index`
3. `getSmartTagSuggestions returns All tag ID for any image`
4. `getSmartTagSuggestions returns GIFs tag ID for gif mime type`
5. `getSmartTagSuggestions returns both All and GIFs for video mime type`
6. `save merges smart tag suggestions with user tagIds`
7. `save uses user tagIds when sameTagsForAll is true`

## Key Design Decisions

- **Single image picker launcher with index tracking**: One `PickSingleVisualMedia` launcher, `mutableStateOf<Int?>` tracks which card was tapped. Simpler than per-card launchers, avoids launcher lifecycle issues.
- **`imageReplaced` flag on `ImportItem`**: Distinguishes placeholder state from actual image. Items imported from the system already have URIs — `imageReplaced = false` means show the broken-image placeholder UI. When the user taps and picks a new image, `imageReplaced = true` and the URI updates to the newly picked one.
- **Smart tag matching via `SmartTagDefinition`**: Each `SmartTagDefinition` carries its own matching predicate. `ImportViewModel` iterates `SmartTag.definitions` and collects matches. Adding a new smart tag is a single change to `SmartTag.kt` — no VM changes. When user-defined smart tags arrive, they become `SmartTagDefinition` instances loaded from the DB.
- **`PickVisualMedia.ImageOnly`**: Allows all image types (static JPEG/PNG/WebP and animated GIF/animated WebP), excludes video.
- **Smart tag suggestions are visual only in the chip row**: The `suggestedIds` parameter highlights suggested tags with a border but doesn't auto-select them in the UI. However, `save()` merges smart tag suggestions into the effective tagIds so they are actually assigned on save (matching the requirement that smart tags auto-assign images with matching criteria). All smart tags are always shown (no pre-filtering by mime type); the border distinguishes applicable ones.
- **Replace icon**: `MaterialSymbols.Rounded.Add_A_Photo` in a semi-transparent `Surface` overlay at bottom-right corner.
- **Smart tag display**: Smart tags in TagChipRow are AssistChips (non-interactive). Suggested smart tags get a primary-colored border to indicate they would be auto-assigned on save. User tags remain FilterChips (interactive, multi-select).

## Atomic Implementation Steps

Each step is self-contained: file path, change, and acceptance criterion. A step can be picked up cold without reading prior steps. Run steps in roughly the listed order to avoid compile breaks (A → B → C → … ), but each step's *content* stands alone.

### A. Introduce `SmartTagDefinition` and convert `SmartTag` constants

**File**: `lib/data/src/main/java/app/pjb/reactum/lib/data/entity/SmartTag.kt`

Replace the file's contents with:

```kotlin
package app.pjb.reactum.lib.data.entity

data class SmartTagDefinition(
    val tag: Tag,
    val matches: (String?) -> Boolean,
)

object SmartTag {
    const val TYPE = "smart"
    const val ID_ALL = -1L
    const val ID_GIFS = -2L

    val ALL = SmartTagDefinition(
        tag = Tag(id = ID_ALL, name = "All", type = TYPE),
        matches = { true },
    )
    val GIFS = SmartTagDefinition(
        tag = Tag(id = ID_GIFS, name = "GIFs", type = TYPE),
        matches = { mimeType ->
            mimeType?.contains("gif", ignoreCase = true) == true ||
                mimeType?.contains("video", ignoreCase = true) == true
        },
    )

    val definitions: List<SmartTagDefinition> = listOf(ALL, GIFS)
}
```

**Done when**: file compiles in isolation; `SmartTag.ALL.tag.id == -1L` and `SmartTag.GIFS.matches("image/gif") == true`.

### B. Update `SmartTag.ALL`/`SmartTag.GIFS` callers to use `.tag`

**Files** (every reference in these files):
- `lib/data/src/main/java/app/pjb/reactum/lib/data/repository/ImageRepository.kt` (lines 125, 126)
- `app/src/test/java/app/pjb/reactum/ui/mapping/UiMappersTest.kt` (line 43)
- `app/src/test/java/app/pjb/reactum/ui/tags/SmartTagTest.kt` (lines 18, 19, 24, 25, 31, 32)

Replace every bare `SmartTag.ALL` and `SmartTag.GIFS` reference with `SmartTag.ALL.tag` and `SmartTag.GIFS.tag` respectively, except references to constants like `SmartTag.TYPE`, `SmartTag.ID_ALL`, `SmartTag.ID_GIFS` which remain unchanged.

**Done when**: project compiles; existing `SmartTagTest` and `UiMappersTest` still pass.

### C. Add `imageReplaced` to `ImportItem` and `replaceImage` to `ImportViewModel`

**File**: `app/src/main/kotlin/app/pjb/reactum/ui/import/ImportViewModel.kt`

1. Add `val imageReplaced: Boolean = false` as the last field of `ImportItem` (currently lines 24–29).
2. Add this method to `ImportViewModel` (alongside `updateDisplayName`/`updateTagIds`):

```kotlin
fun replaceImage(index: Int, uri: String) {
    if (index in _items.indices) {
        _items[index] = _items[index].copy(uri = uri, imageReplaced = true)
    }
}
```

**Done when**: `ImportItem(..., imageReplaced = true)` compiles; `vm.replaceImage(0, "content://x")` updates `vm.items[0].uri` to `"content://x"` and `vm.items[0].imageReplaced` to `true`; out-of-bounds index is a no-op.

### D. Add `getSmartTagSuggestions` to `ImportViewModel`

**File**: `app/src/main/kotlin/app/pjb/reactum/ui/import/ImportViewModel.kt`

Add this method to `ImportViewModel`:

```kotlin
fun getSmartTagSuggestions(index: Int): Set<Long> {
    if (index !in _items.indices) return emptySet()
    val mimeType = _items[index].mimeType
    return SmartTag.definitions
        .filter { it.matches(mimeType) }
        .map { it.tag.id }
        .toSet()
}
```

**Done when**: for an item with `mimeType = "image/gif"`, returns `setOf(SmartTag.ID_ALL, SmartTag.ID_GIFS)`; for `mimeType = "image/jpeg"`, returns `setOf(SmartTag.ID_ALL)`; out-of-bounds returns `emptySet()`.

### E. Update `ImportViewModel.save()` to merge smart tag suggestions

**File**: `app/src/main/kotlin/app/pjb/reactum/ui/import/ImportViewModel.kt`

Replace the body of `save()` (currently lines 135–148) with:

```kotlin
suspend fun save() {
    _items.forEachIndexed { index, item ->
        val userTagIds = if (_sameTagsForAll.value && _items.isNotEmpty()) {
            _items[0].tagIds
        } else {
            item.tagIds
        }
        val effectiveTagIds = userTagIds + getSmartTagSuggestions(index)
        repository.import(
            source = item.uri.toUri(),
            displayName = item.displayName,
            tagIds = effectiveTagIds,
        )
    }
}
```

**Done when**: `repository.import` is called with the union of user-selected tag IDs and smart tag suggestions; `sameTagsForAll = true` still uses item 0's user tagIds for every item but applies each item's own smart tag suggestions.

### F. Add `suggestedIds` parameter to `TagChipRow`

**File**: `lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/tags/TagChipRow.kt`

1. Add `suggestedIds: Set<Long> = emptySet()` as a new parameter (place after `contentPadding`).
2. In the `items(smartTags, ...)` block, wrap the `AssistChip`'s `modifier = Modifier` with a conditional primary-colored border when `tag.id in suggestedIds`:

```kotlin
modifier = if (tag.id in suggestedIds) {
    Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
} else {
    Modifier
},
```

Add imports for `androidx.compose.foundation.border` and `androidx.compose.foundation.shape.RoundedCornerShape`.

**Done when**: existing call sites compile unchanged (parameter is optional); a smart tag chip whose `id` appears in `suggestedIds` renders with a primary-colored border; user tag chips are unaffected.

### G. Remove `filteredSmartTags` and add new params to `ImportCard`

**File**: `app/src/main/kotlin/app/pjb/reactum/ui/import/ImportCard.kt`

1. Delete the `filteredSmartTags` `remember` block (currently lines 42–53).
2. Add these parameters to `ImportCard` (after `sameTagsForAll`):
   - `imageReplaced: Boolean`
   - `onImageTap: () -> Unit`
   - `smartTagSuggestions: Set<Long>`
3. Wrap the existing image-area `Box` (currently lines 61–85) with `Modifier.clickable(onClick = onImageTap)`.
4. Inside the `Box`, replace the inner `Column` with:

```kotlin
if (imageReplaced) {
    AppAsyncImage(
        model = item.uri,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )
} else {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // existing broken-image Icon + Text
    }
}
```

5. Update the `TagChipRow` call to pass `smartTags = smartTags` (no longer `filteredSmartTags`) and add `suggestedIds = smartTagSuggestions`.

Add imports: `androidx.compose.foundation.clickable`, `androidx.compose.foundation.layout.fillMaxSize`, `androidx.compose.ui.layout.ContentScale`.

**Done when**: all smart tags pass through to `TagChipRow` regardless of mime type; tapping the image area invokes `onImageTap`; when `imageReplaced = true` the card shows the URI's image cropped to the box; when `false` it shows the broken-image placeholder.

### H. Add replace-icon overlay to `ImportCard`

**File**: `app/src/main/kotlin/app/pjb/reactum/ui/import/ImportCard.kt`

Inside the same image-area `Box` (after the conditional image/placeholder content from step G), add:

```kotlin
Surface(
    modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(8.dp)
        .clickable(onClick = onImageTap),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
    shape = RoundedCornerShape(12.dp),
    tonalElevation = 2.dp,
) {
    Icon(
        imageVector = MaterialSymbols.Rounded.Add_A_Photo,
        contentDescription = stringResource(R.string.import_replace_image),
        modifier = Modifier.padding(8.dp),
    )
}
```

Add imports: `androidx.compose.material3.Surface`, `androidx.compose.foundation.shape.RoundedCornerShape`, `com.composables.icons.materialsymbols.rounded.Add_A_Photo`.

**Done when**: a semi-transparent rounded surface with the Add_A_Photo icon appears in the bottom-right of the image area; tapping it invokes `onImageTap`; the string resource `import_replace_image` exists (added in step I).

### I. Add `import_replace_image` string resource

**File**: `app/src/main/res/values/strings.xml`

Add inside `<resources>`:

```xml
<string name="import_replace_image">Replace image</string>
```

**Done when**: `R.string.import_replace_image` resolves in `ImportCard.kt`.

### J. Wire image picker launcher in `ImportScreen`

**File**: `app/src/main/kotlin/app/pjb/reactum/ui/screens/ImportScreen.kt`

In the composable body, above the existing card list:

```kotlin
var selectedIndex by remember { mutableStateOf<Int?>(null) }
val launcher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
) { uri: Uri? ->
    val idx = selectedIndex
    if (uri != null && idx != null) {
        vm.replaceImage(idx, uri.toString())
    }
    selectedIndex = null
}
```

For each `ImportCard` call, pass:
- `imageReplaced = item.imageReplaced`
- `onImageTap = { selectedIndex = index; launcher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }`
- `smartTagSuggestions = vm.getSmartTagSuggestions(index)`

Add imports: `androidx.activity.compose.rememberLauncherForActivityResult`, `androidx.activity.result.contract.ActivityResultContracts`, `androidx.activity.result.PickVisualMediaRequest`, `androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia`, `android.net.Uri`, `androidx.compose.runtime.*`.

**Done when**: tapping a card's image area opens the system photo picker (images only, including animated GIF/WebP); selecting an image updates that card to show the new image with `imageReplaced = true`; cancelling the picker leaves the card unchanged.

### K. Add `SmartTagDefinition.matches` tests

**File**: `app/src/test/java/app/pjb/reactum/ui/tags/SmartTagTest.kt`

Add these test methods to the existing class:

```kotlin
@Test fun `ALL matches returns true for any mime type`() {
    assertTrue(SmartTag.ALL.matches("image/jpeg"))
    assertTrue(SmartTag.ALL.matches("video/mp4"))
}
@Test fun `ALL matches returns true for null mime type`() {
    assertTrue(SmartTag.ALL.matches(null))
}
@Test fun `GIFS matches returns true for image gif`() {
    assertTrue(SmartTag.GIFS.matches("image/gif"))
}
@Test fun `GIFS matches returns true for video mime types`() {
    assertTrue(SmartTag.GIFS.matches("video/mp4"))
}
@Test fun `GIFS matches returns false for image jpeg`() {
    assertFalse(SmartTag.GIFS.matches("image/jpeg"))
}
@Test fun `GIFS matches returns false for null`() {
    assertFalse(SmartTag.GIFS.matches(null))
}
```

**Done when**: all six tests pass.

### L. Add `ImportViewModel` tests for `replaceImage`, `getSmartTagSuggestions`, and `save` merge

**File**: `app/src/test/java/app/pjb/reactum/ui/import/ImportViewModelTest.kt` (create if it does not exist; mirror the conventions of an existing VM test such as `LibraryViewModelBusinessLogicTest.kt`)

Test cases:

1. `replaceImage updates item URI and sets imageReplaced to true` — call `vm.replaceImage(0, "content://new")`; assert `vm.items[0].uri == "content://new"` and `vm.items[0].imageReplaced`.
2. `replaceImage does nothing for out of bounds index` — call `vm.replaceImage(99, "content://x")`; assert items unchanged.
3. `getSmartTagSuggestions returns ALL for jpeg` — item with `mimeType = "image/jpeg"`; assert result `== setOf(SmartTag.ID_ALL)`.
4. `getSmartTagSuggestions returns ALL and GIFS for gif` — item with `mimeType = "image/gif"`; assert result `== setOf(SmartTag.ID_ALL, SmartTag.ID_GIFS)`.
5. `getSmartTagSuggestions returns ALL and GIFS for video` — item with `mimeType = "video/mp4"`; assert result includes both IDs.
6. `save merges smart tag suggestions with user tagIds` — user selects tagId `5L` on a gif item; assert `repository.import` is called with `tagIds = setOf(5L, SmartTag.ID_ALL, SmartTag.ID_GIFS)`.
7. `save with sameTagsForAll uses item 0 user tagIds plus each item's own smart suggestions` — two items (one jpeg, one gif), item 0 has user tag `5L`, `sameTagsForAll = true`; assert jpeg item is imported with `setOf(5L, SmartTag.ID_ALL)` and gif item with `setOf(5L, SmartTag.ID_ALL, SmartTag.ID_GIFS)`.

**Done when**: all seven tests pass.
