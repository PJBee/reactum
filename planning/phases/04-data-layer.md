# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Phase 4 — Data layer (`lib/data`)

## Goal

Implement the Room database, DAOs, file store, repository, and DataStore preferences.

## Steps

- [x] **Step 1 — `Image.kt`** — `@Entity(tableName = "image")` fields: `@PrimaryKey(autoGenerate = true) id: Long`, `fileName`, `displayName`, `importedAt: Long`, `sortOrder: Int`, `width: Int`, `height: Int`, `mimeType: String`.
- [x] **Step 2 — `Tag.kt`** — `@Entity(tableName = "tag", indices = [Index("name", unique = true)])`: `id`, `name`, `color: Int?`.
- [x] **Step 3 — `ImageTagCrossRef.kt`** — `@Entity(tableName = "image_tag", primaryKeys = ["imageId","tagId"], foreignKeys = [...cascade...])`.
- [x] **Step 4 — `ImageWithTags.kt`** — `data class` with `@Embedded image` + `@Relation(...)` `tags: List<Tag>` via junction.
- [x] **Step 5 — `ImageDao.kt`** — `@Dao`. Insert/update/delete; `observeAll(): Flow<List<ImageWithTags>>` via `@Transaction @Query`; `imagesForTagsAny(tagIds: Set<Long>): Flow<List<ImageWithTags>>` (`@Transaction @Query`, `WHERE` join + `IN(:tagIds)` `DISTINCT`). **Note:** `@Transaction` is mandatory on any DAO method that returns a type containing `@Relation` (e.g., `ImageWithTags`), per Room/KSP research — add it explicitly to `imagesForTagsAny` even though the relation is indirect through the return type. `nextSortOrder(): Int` (`SELECT COALESCE(MAX(sortOrder),-1)+1 FROM image`); `updateSortOrders(pairs: List<SortOrderUpdate>)` `@Transaction`.
- [x] **Step 6 — `TagDao.kt`** — insert/update/delete, `observeAll(): Flow<List<Tag>>`, `setTagsForImage(imageId, tagIds)` `@Transaction` (wipe + re-insert).
- [x] **Step 7 — `AppDatabase.kt`** — `@Database(entities = [Image::class, Tag::class, ImageTagCrossRef::class], version = 1, exportSchema = true)` `RoomDatabase` exposing `imageDao()`, `tagDao()`. Companion factory `build(context): AppDatabase`. **Note:** Use Room 2.8.4 (stable, not 3.0 alpha). Config KSP schema export in `build.gradle.kts`: `ksp { arg("room.schemaLocation", "$projectDir/schemas") }` and commit the generated schema JSON to version control for migration detection.
- [x] **Step 8 — `ImageFileStore.kt`** — class taking `Context`. `suspend import(source: Uri): StoredFile` returning `StoredFile(fileName, width, height, mimeType, originalDisplayName)`. Resolves display name via `contentResolver.query(source, [OpenableColumns.DISPLAY_NAME], null, null, null)?.getString(0)` then falls back to `DocumentFile.fromSingleUri(...).name`. **Pixel gotcha:** some devices (e.g., Pixel) return a numeric filename like `1000004393.png` with no original name — if the resolved display name lacks a file extension, derive it from `mimeType` via `MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)`. Decodes bounds via `BitmapFactory.Options(inJustDecodeBounds = true)`. Copies bytes to `filesDir/images/<uuid>.<ext>`. `delete(fileName)`, `fileFor(fileName): File`, `providerUriFor(fileName): Uri` via `FileProvider.getUriForFile(ctx, "app.pjb.reactum.fileprovider", fileFor(...))`.
- [x] **Step 9 — `ImageRepository.kt`** — wraps DAOs + `ImageFileStore`. Methods: `observeAll()`, `observeForTags(tagIds: Set<Long>)` (delegates to `observeAll()` when empty), `import(source: Uri, displayName: String?, tagIds: Set<Long>)` (calls fileStore; empty/null `displayName` → formatted timestamp `EEEE, M/d/yy '@' h:mm a`; insert + cross-refs in one `withTransaction`; assigns `nextSortOrder`), `rename(imageId, newDisplayName)` (same fallback), `delete(imageId)` (delete file then row in transaction), `reorder(imageId, toIndex)` (recompute affected `sortOrder`s).
- [x] **Step 10 — `AppPrefs.kt`** — DataStore Preferences wrapper. Define `enum class ThemeMode { System, Light, Dark }` and `enum class ViewMode { Grid, List }` here. Use top-level property delegate: `val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")`. **Corruption handling:** wrap flows with `.catch { emit(emptyPreferences()) }` to recover from corrupted DataStore files. **Compose integration:** use `collectAsStateWithLifecycle` (from `androidx.lifecycle:lifecycle-runtime-compose`) instead of raw `collectAsState` to respect lifecycle and avoid collecting when not visible. Nested accessors: `theme.mode: Flow<ThemeMode>` + `setMode`; `library.viewMode` + setter; `library.defaultTagId: Flow<Long?>` + setter; `library.lastTagFilter: Flow<Set<Long>>` + setter.

## Notes

- KSP2 requires `value =` parameter name on `Junction` annotation in `@Relation`. Without it, Room's KSP processor throws `MissingType`.
- `Flow<List<T>>` return types with `@Relation` cause KSP processor failures. DAO methods return `List<T>`; repository wraps in `flow {}` for reactive Layer.
- `SortOrderUpdate` moved out of `ImageDao` interface to top-level file to avoid KSP type resolution issues with nested types.
- Service locator extensions moved to `app` module to avoid circular dependency (`lib:data` → `app` → `lib:data`).

## Dependencies

- Phase 2: module skeletons (`lib/data/build.gradle.kts`)
- Phase 3: Source API types not directly used, but `lib/data` depends on `:source:api`
