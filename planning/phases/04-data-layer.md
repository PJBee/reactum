# Phase 4 — Data layer (`lib/data`)

## Goal

Implement the Room database, DAOs, file store, repository, and DataStore preferences.

## Steps

- [ ] **Step 1 — `Image.kt`** — `@Entity(tableName = "image")` fields: `@PrimaryKey(autoGenerate = true) id: Long`, `fileName`, `displayName`, `importedAt: Long`, `sortOrder: Int`, `width: Int`, `height: Int`, `mimeType: String`.
- [ ] **Step 2 — `Tag.kt`** — `@Entity(tableName = "tag", indices = [Index("name", unique = true)])`: `id`, `name`, `color: Int?`.
- [ ] **Step 3 — `ImageTagCrossRef.kt`** — `@Entity(tableName = "image_tag", primaryKeys = ["imageId","tagId"], foreignKeys = [...cascade...])`.
- [ ] **Step 4 — `ImageWithTags.kt`** — `data class` with `@Embedded image` + `@Relation(...)` `tags: List<Tag>` via junction.
- [ ] **Step 5 — `ImageDao.kt`** — `@Dao`. Insert/update/delete; `observeAll(): Flow<List<ImageWithTags>>` via `@Transaction @Query`; `imagesForTagsAny(tagIds: Set<Long>): Flow<List<ImageWithTags>>` (`WHERE` join + `IN(:tagIds)` `DISTINCT`); `nextSortOrder(): Int` (`SELECT COALESCE(MAX(sortOrder),-1)+1 FROM image`); `updateSortOrders(pairs: List<SortOrderUpdate>)` `@Transaction`.
- [ ] **Step 6 — `TagDao.kt`** — insert/update/delete, `observeAll(): Flow<List<Tag>>`, `setTagsForImage(imageId, tagIds)` `@Transaction` (wipe + re-insert).
- [ ] **Step 7 — `AppDatabase.kt`** — `@Database(entities = [Image::class, Tag::class, ImageTagCrossRef::class], version = 1)` `RoomDatabase` exposing `imageDao()`, `tagDao()`. Companion factory `build(context): AppDatabase`.
- [ ] **Step 8 — `ImageFileStore.kt`** — class taking `Context`. `suspend import(source: Uri): StoredFile` returning `StoredFile(fileName, width, height, mimeType, originalDisplayName)`. Resolves display name via `OpenableColumns.DISPLAY_NAME` query then falls back to `DocumentFile.fromSingleUri(...).name`. Decodes bounds via `BitmapFactory.Options(inJustDecodeBounds = true)`. Copies bytes to `filesDir/images/<uuid>.<ext>`. `delete(fileName)`, `fileFor(fileName): File`, `providerUriFor(fileName): Uri` via `FileProvider.getUriForFile(ctx, "app.pjb.reactum.fileprovider", fileFor(...))`.
- [ ] **Step 9 — `ImageRepository.kt`** — wraps DAOs + `ImageFileStore`. Methods: `observeAll()`, `observeForTags(tagIds: Set<Long>)` (delegates to `observeAll()` when empty), `import(source: Uri, displayName: String?, tagIds: Set<Long>)` (calls fileStore; empty/null `displayName` → formatted timestamp `EEEE, M/d/yy '@' h:mm a`; insert + cross-refs in one `withTransaction`; assigns `nextSortOrder`), `rename(imageId, newDisplayName)` (same fallback), `delete(imageId)` (delete file then row in transaction), `reorder(imageId, toIndex)` (recompute affected `sortOrder`s).
- [ ] **Step 10 — `AppPrefs.kt`** — DataStore Preferences wrapper. Define `enum class ThemeMode { System, Light, Dark }` and `enum class ViewMode { Grid, List }` here. Nested accessors: `theme.mode: Flow<ThemeMode>` + `setMode`; `library.viewMode` + setter; `library.defaultTagId: Flow<Long?>` + setter; `library.lastTagFilter: Flow<Set<Long>>` + setter.

## Dependencies

- Phase 2: module skeletons (`lib/data/build.gradle.kts`)
- Phase 3: Source API types not directly used, but `lib/data` depends on `:source:api`
