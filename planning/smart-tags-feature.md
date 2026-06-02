# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Smart Tags System — Implementation Plan

## Scope

Wire up "All" and "GIFs" as smart tags — they appear as the first two chips in the library tag row and drive filtering. No tag management UI (TagsScreen, rename/delete dialogs) is built yet.

---

## Changes

### 1. Tag entity — add `type` field

**File:** `lib/data/src/main/java/app/pjb/reactum/lib/data/entity/Tag.kt`

Add `val type: String = "user"` to the data class:

```kotlin
data class Tag(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val color: Int? = null,
    val type: String = "user",
)
```

### 2. Database migration v1 → v2

**File:** `lib/data/src/main/java/app/pjb/reactum/lib/data/db/AppDatabase.kt`

- Bump `version` from `1` to `2`
- Add `MIGRATION_1_2` that adds the `type TEXT NOT NULL DEFAULT 'user'` column to existing rows
- Wire up the migration in `Room.databaseBuilder()`

```kotlin
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tag ADD COLUMN type TEXT NOT NULL DEFAULT 'user'")
    }
}
```

**Do not insert smart tag rows into the DB.** Smart tags live only as constants (see step 3) and are prepended by the repository at runtime. Inserting them would cause `tagDao.observeAll()` to return them, producing duplicates when the repository merges the two sources.

Room will auto-generate `schemas/2.json` since `exportSchema = true` is already set.

### 3. SmartTag constants

**New file:** `lib/data/src/main/java/app/pjb/reactum/lib/data/entity/SmartTag.kt`

```kotlin
object SmartTag {
    const val TYPE = "smart"
    const val ID_ALL = -1L
    const val ID_GIFS = -2L

    val ALL  = Tag(id = ID_ALL,  name = "All",  type = TYPE)
    val GIFS = Tag(id = ID_GIFS, name = "GIFs", type = TYPE)
}
```

No Room dependency. Negative IDs will never collide with `autoGenerate` positive IDs.

### 4. TagUiModel — add `isSmart` field

**File:** `lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/model/TagUiModel.kt`

```kotlin
data class TagUiModel(val id: Long, val name: String, val isSmart: Boolean = false)
```

### 5. ImageRepository — observeTagsWithSmart

**File:** `lib/data/src/main/java/app/pjb/reactum/lib/data/repository/ImageRepository.kt`

Add:

```kotlin
fun observeTagsWithSmart(): Flow<List<Tag>> =
    tagDao.observeAll()
        .map { userTags -> listOf(SmartTag.ALL, SmartTag.GIFS) + userTags }
        .catch { emit(listOf(SmartTag.ALL, SmartTag.GIFS)) }
        .flowOn(Dispatchers.IO)
```

`tagDao.observeAll()` only returns rows with `type = 'user'` by default (no smart rows exist in the DB), so the prepended constants are never duplicated.

### 6. UiMappers — map smart tags

**File:** `app/src/main/kotlin/app/pjb/reactum/ui/mapping/UiMappers.kt`

```kotlin
fun Tag.toUiModel() = TagUiModel(id = id, name = name, isSmart = type == SmartTag.TYPE)
```

### 7. TagViewModel — guard smart tag IDs

**File:** `app/src/main/kotlin/app/pjb/reactum/ui/tags/TagViewModel.kt`

Add guards so a smart tag ID can never accidentally trigger a DB write:

```kotlin
suspend fun rename(tagId: Long, newName: String) {
    if (tagId < 0) return
    repository.renameTag(tagId, newName)
}

suspend fun delete(tagId: Long) {
    if (tagId < 0) return
    repository.deleteTag(tagId)
}
```

No need to switch `tags` to `observeTagsWithSmart()` here — TagsScreen is deferred and TagViewModel is not used by the library chip row.

### 8. LibraryViewModel — smart tag filtering

**File:** `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryViewModel.kt`

Two changes:

**a) Make `tags` reactive** — replace the one-shot `getTags()` flow with `observeTagsWithSmart()`:

```kotlin
val tags: StateFlow<List<Tag>> = repository.observeTagsWithSmart()
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
```

**b) Extend the `images` combine block** to handle smart tag semantics:

```kotlin
val images: StateFlow<List<ImageWithTags>> = combine(
    repository.observeAll(),
    _tagIds,
) { images, tagIds ->
    when {
        tagIds.isEmpty() || SmartTag.ID_ALL in tagIds -> images
        SmartTag.ID_GIFS in tagIds -> images.filter { it.image.mimeType == "image/gif" }
        else -> images.filter { iwts -> iwts.tags.any { it.id in tagIds } }
    }
}.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
```

Selection semantics: "All" and "GIFs" act as exclusive modes — selecting either overrides user-tag filters. The UI should enforce mutual exclusivity (single-select or clear-others-on-smart-select), but the VM is defensive regardless.

### 9. TagChipRow — smart tag indicator

**File:** `lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/tags/TagChipRow.kt`

No new composable parameter is needed. Each chip already receives a `TagUiModel`; use `tag.isSmart` to conditionally render a leading icon inside the `FilterChip`:

```kotlin
label = { Text(tag.name) },
leadingIcon = if (tag.isSmart) {
    { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
} else null,
```

### 10. Tests

| File | Change |
|------|--------|
| **New** `app/src/test/…/ui/tags/SmartTagTest.kt` | Verify constants: IDs, names, types |
| `UiMappersTest.kt` | Add cases: user tag maps `isSmart=false`, smart tag maps `isSmart=true` |
| `TagViewModelTest.kt` | Add tests that `delete`/`rename` no-op on negative IDs |
| `LibraryViewModelBusinessLogicTest.kt` | Add: All shows everything, GIFs filters by mimeType, user tag filter still works |
| `LibraryViewModelTest.kt` | Update mock to stub `observeTagsWithSmart()` |

### 11. Build verification

```
./gradlew :app:assembleDebug 2>&1 | grep -E "(warning|error|BUILD)" --color=never
```

---

## Implementation Order

1. Data layer: Tag entity → SmartTag constants → migration
2. Repository: `observeTagsWithSmart()`
3. UI model: `TagUiModel.isSmart` → `UiMappers`
4. ViewModels: `TagViewModel` guards → `LibraryViewModel` filtering
5. UI: `TagChipRow` icon
6. Tests
7. Build verification

---

## Todo

- [x] In `lib/data/src/main/java/app/pjb/reactum/lib/data/entity/Tag.kt`, add `val type: String = "user"` as the last field of the `Tag` data class
- [x] Create `lib/data/src/main/java/app/pjb/reactum/lib/data/entity/SmartTag.kt` with the `SmartTag` object (see step 3 for exact code)
- [x] In `lib/data/src/main/java/app/pjb/reactum/lib/data/db/AppDatabase.kt`, bump `version` to `2`, add `MIGRATION_1_2` that runs `ALTER TABLE tag ADD COLUMN type TEXT NOT NULL DEFAULT 'user'`, and pass it to `addMigrations()` in the builder
- [x] **Commit:** `feat(data): add type field to Tag and SmartTag constants with v2 migration`
- [x] In `lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/model/TagUiModel.kt`, add `val isSmart: Boolean = false` to the data class
- [x] In `lib/data/src/main/java/app/pjb/reactum/lib/data/repository/ImageRepository.kt`, add `observeTagsWithSmart()` (see step 5 for exact code)
- [x] In `app/src/main/kotlin/app/pjb/reactum/ui/mapping/UiMappers.kt`, update `Tag.toUiModel()` to pass `isSmart = type == SmartTag.TYPE`
- [x] **Commit:** `feat: surface smart tags through repository and UI model`
- [x] In `app/src/main/kotlin/app/pjb/reactum/ui/tags/TagViewModel.kt`, add `if (tagId < 0) return` guards to `rename()` and `delete()`
- [x] In `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryViewModel.kt`, replace `_tagsFlow` / `getTags()` with `repository.observeTagsWithSmart().stateIn(...)`
- [x] In `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryViewModel.kt`, replace the `images` combine block with the smart-tag-aware `when` block (see step 8 for exact code)
- [x] In `lib/compose/src/main/kotlin/app/pjb/reactum/lib/compose/tags/TagChipRow.kt`, add a `leadingIcon` to each `FilterChip` that renders Heroicons Sparkles icon when `tag.isSmart` is true (used instead of `Icons.Default.AutoAwesome` which was unavailable in `lib:compose` module)
- [x] **Commit:** `feat: wire All and GIFs smart tag filtering into LibraryViewModel and chip row`
- [x] Create `app/src/test/java/app/pjb/reactum/ui/tags/SmartTagTest.kt` — assert `SmartTag.ID_ALL == -1L`, `ID_GIFS == -2L`, `ALL.type == "smart"`, `GIFS.type == "smart"`
- [x] In `app/src/test/java/app/pjb/reactum/ui/mapping/UiMappersTest.kt`, add two test cases: a user tag maps to `isSmart=false`, a tag with `type="smart"` maps to `isSmart=true`
- [x] In `app/src/test/java/app/pjb/reactum/ui/tags/TagViewModelTest.kt`, add tests verifying that `delete(-1L)` and `rename(-1L, ...)` do not call the repository
- [x] In `app/src/test/java/app/pjb/reactum/ui/library/LibraryViewModelBusinessLogicTest.kt`, add tests: selecting `ID_ALL` shows all images, selecting `ID_GIFS` returns only gif mimeType images, selecting a user tag still filters by tag association
- [x] In `app/src/test/java/app/pjb/reactum/ui/library/LibraryViewModelTest.kt`, update the mock setup to stub `observeTagsWithSmart()` instead of (or in addition to) `getTags()`
- [x] Run `./gradlew :app:assembleDebug 2>&1 | grep -E "(warning|error|BUILD)" --color=never` and confirm `BUILD SUCCESSFUL`
- [x] **Commit:** `test: add smart tag test coverage`

---

## Key Technical Notes

- The `type` column migration uses `NOT NULL DEFAULT 'user'` so all existing tag rows are preserved as user tags.
- Smart tags exist **only as constants** in `SmartTag`. No smart-type rows are written to the DB. This keeps `tagDao.observeAll()` clean and avoids duplicate-merge bugs.
- Negative IDs (`-1L`, `-2L`) are safe: Room's `autoGenerate` starts at `1` and increments.
- `observeTagsWithSmart()` always prepends smart tags before user tags, giving them a stable position at the start of every chip row.
- The "All" smart tag acts as a filter-reset shortcut: selecting it shows the full library regardless of other `selectedTagIds`.
