# Library import/export implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.
>
> Location note: saved under `planning/` per repo convention (matches `planning/2026-12-28-plan-coil3-migration.md`), overriding the writing-plans default `docs/superpowers/plans/`.
>
> Execution location: execute this plan ONLY in the `reactum-library-backup` git worktree on branch `library-import-export` (created from root `main` at `7c0eb8c`). The root repo (`reactum/`) stays on `main` and is not modified until the branch is merged. Do not create or switch branches, do not operate in the root repo, and do not push. Before the first signed release build, copy the gitignored local files from the root repo into the worktree: `local.properties`, `keystore.properties`, `reactum-release.jks`.

**Goal:** Let a user export their whole library (images + metadata + tags + settings) to one ZIP backup via SAF and restore it (replace or merge) with full validation, and dedupe every import path (picker, share-in, merge-restore) on SHA-256 content hash.

**Architecture:** No new modules and no new dependencies. A new `data/backup` package owns the ZIP archive format (platform `java.util.zip` + `org.json`), validation, export, and restore (staging + validated swap). Room schema goes 4 to 5 with a nullable `contentHash` column, backfilled once at startup in the existing `LibraryStartup` pattern; `LibraryRepository.import` gains per-entry dedupe and failure counting. Settings get two rows (Export library / Import backup) in the existing Settings Library section; no new screen.

**Tech Stack:** Kotlin 2.4.21 / AGP 9.5.3, Gradle 9.9.4, Compose BOM 2026.12.00, Room 2.8.x (schema 4 to 5), Koin 4.x, DataStore 1.3, JUnit4 + Kotest 6.1.4 (JVM), androidx.test + Compose ui-test (instrumented), ktlint + detekt gate, minSdk 31, compileSdk 37.1, JVM toolchain 17.

**Spec:** `TODO.md` item 3 ("Library import and export + dedupe on import") plus the owner-agreed design decisions from the 2026-12-28/29 grilling, recorded in "Detailed design" below (they are fixed; this plan does not re-litigate them).

## Global constraints

- Worktree-only execution: branch `library-import-export` in `../reactum-library-backup`; root repo untouched until merge; never push (AGENTS.md).
- `./gradlew build` (ktlint + detekt gate it) green at every task boundary; fix formatting with `./gradlew ktlintFormat`, re-check with `./gradlew detekt ktlintCheck`. Release packaging fails without `keystore.properties` unless `-PallowDebugSignedRelease=true` is passed explicitly (AGENTS.md).
- Instrumented and manual verification: emulator `ANDROID_SERIAL=emulator-5554` ONLY; the physical phone (<device-model>) is off-limits for test runs. `:app` runs as the two AGENTS.md batches; connected runs uninstall the tested APKs and leave the library empty, so reinstall `app-debug.apk` + test APKs and re-seed before IME/manual work (AGENTS.md).
- No new dependencies: the archive uses platform `java.util.zip` and `org.json` only. Do not add kotlinx.serialization, 7z, or any compression library.
- Every magic number or formula in code carries an inline comment stating what it is and why (named constants over bare literals) (AGENTS.md).
- Scratch artifacts (extracted zips, logs, screenshots) go in `tmp/` at the repo root, never `/tmp` (AGENTS.md).
- Commit after every task via the `git-commit` skill, Conventional Commits subject; never hand-write `git commit`; never push (AGENTS.md).
- Tracker freshness (AGENTS.md): the task that lands the feature checks off `TODO.md` item 3 in the same commit, adds the item 14 cross-ref note, and appends the new test classes to the AGENTS.md data+provider batch list.
- TDD: write the failing test first for every behavior (tdd/test-driven-development skills, AGENTS.md).
- Library behavior questions: current docs first (Context7 / official docs / release notes for the resolved version), credible GitHub examples second, artifact decompile last resort with a stated source (AGENTS.md lookup order).

## Confirmed current state (at `7c0eb8c`)

### Database (schema 4)

| File | Lines | Current state |
|---|---|---|
| `app/src/main/kotlin/app/pjb/reactum/data/db/LibraryDatabase.kt` | 5-9 | `version = 4`, `exportSchema = true`, entities: images, tags, image_tags, smart_tags. |
| `app/src/main/kotlin/app/pjb/reactum/data/db/ImageEntity.kt` | 12-28 | `images` columns: id, name, relPath, mimeType, widthPx?, heightPx?, sizeBytes, position, createdAt, updatedAt, isAnimated. No content hash. No indices on `images`. |
| `app/src/main/kotlin/app/pjb/reactum/data/db/ImageEntity.kt` | 30-40 | `tags`: name (unique index), sortOrder. `image_tags` junction with CASCADE FKs. |
| `app/src/main/kotlin/app/pjb/reactum/data/db/SmartTagEntity.kt` | 12-21 | `smart_tags`: name (unique), predicate, params, hiddenOnKeyboard. `SmartTagPredicate.ANIMATED` is the only predicate (:24-30). |
| `app/src/main/kotlin/app/pjb/reactum/data/db/LibraryMigrations.kt` | 11-52 | `MIGRATION_1_2`, `MIGRATION_2_3`, `MIGRATION_3_4`; v4 is latest. v1->v2 seeds the built-in GIF smart tag (`('GIF', 'ANIMATED', '{}')`). |
| `app/src/main/kotlin/app/pjb/reactum/di/AppModules.kt` | 17-28 | `dbModule` registers the three migrations; Room DB name `reactum.db`. |
| `app/schemas/app.pjb.reactum.data.db.LibraryDatabase/` | 1.json-4.json | Exported Room schemas 1-4 exist; KSP writes to `$projectDir/schemas` (`app/build.gradle.kts:159-160`). |
| `app/src/main/kotlin/app/pjb/reactum/data/db/ImageDao.kt` | 15-139 | `insert`, `update`, `getById`, `maxPosition` (:24), `deleteByIds`, junction helpers, `rowsWithUnknownAnimation` (:136), `setAnimated` (:139). No hash queries. |

### Startup backfill pattern

| File | Lines | Current state |
|---|---|---|
| `app/src/main/kotlin/app/pjb/reactum/data/LibraryStartup.kt` | 24-47 | `run()` seeds the GIF smart tag (idempotent, `SmartTagDao.insert` is `OnConflictStrategy.IGNORE`, `SmartTagDao.kt:11-13`) then `backfillAnimated()`: one pass over `rowsWithUnknownAnimation()`, guarded by `reactum_startup` prefs flag `animatedBackfillDone` (:55-56). Unreadable files default to `false` (:38-42). |
| `app/src/main/kotlin/app/pjb/reactum/ReactumApp.kt` | 25 | `LibraryStartup` injected and run once per process, off the main thread. |

### Storage and import

| File | Lines | Current state |
|---|---|---|
| `app/src/main/kotlin/app/pjb/reactum/data/ImageStorage.kt` | 28-64 | `copyIn(uri): StoredImage` copies to `filesDir/images/<uuid>.<ext>` through `copyCounted` (64 KiB chunks, byte cap abort, partial-file cleanup on any failure), then `probe(uri)` decodes dimensions/animation. Caps: `DEFAULT_MAX_IMPORT_BYTES = 50 MiB` (:130), `DEFAULT_MAX_DECODE_PIXELS = 200 MP` (:134), `COPY_BUFFER_BYTES` (:137). No hashing anywhere. |
| `app/src/main/kotlin/app/pjb/reactum/data/LibraryRepository.kt` | 61-63 | `transaction(block)` = `database.withTransaction`. |
| `app/src/main/kotlin/app/pjb/reactum/data/LibraryRepository.kt` | 70-107 | `import(uris, nameFor)`: ALL uris in ONE write transaction; any failure rolls the whole batch back and deletes this call's copied files (compensation, KDoc at :64-69). Positions continue from committed `maxPosition()`. Returns `List<Long>`. |
| `app/src/main/kotlin/app/pjb/reactum/data/LibraryRepository.kt` | 123-163, 166-183, 195-215 | `createTag` (trim, case-insensitive dup, reserved smart name, append at max+1), `setTags`, `reorderTags`, `delete(ids)` (files then rows), `reorder`. |
| `app/src/main/kotlin/app/pjb/reactum/data/import/ImageImporter.kt` | 12-27 | `importFrom(uris, mode, nameOverride, tags): List<Long>` over `repository.import` + `setTags`. |

### Settings

| File | Lines | Current state |
|---|---|---|
| `app/src/main/kotlin/app/pjb/reactum/data/prefs/SettingsRepository.kt` | 38-47 | `AppSettings(theme, wallpaperColors, shareInMode, previewExpanded, gridColumns, keyboardHeightStep, seededImages)`. |
| `app/src/main/kotlin/app/pjb/reactum/data/prefs/SettingsRepository.kt` | 99-106 | DataStore keys: `theme`, `wallpaperColors`, `shareInMode`, `previewExpanded`, `gridColumns` (int), `keyboard_height_step` (int), `seededImages`. Setters coerce bounds (:69-97). `seededImages` is debug-only (seeder flag). |
| `app/src/main/kotlin/app/pjb/reactum/data/prefs/SettingsCoercion.kt` | - | Shared coercion helpers (`coerceGridColumns`, `coerceKeyboardHeightStep`, `coercedEnumOrNull`). |

### Settings UI and import entry points

| File | Lines | Current state |
|---|---|---|
| `app/src/main/kotlin/app/pjb/reactum/ui/settings/SettingsScreen.kt` | 387-415 | Library section: `SectionHeader(R.string.settings_section_library)` + ONE standalone `SettingsRow` (testTag `share-row`, `SettingsCardCorner.Single`) opening the share-mode dialog. |
| `app/src/main/kotlin/app/pjb/reactum/ui/settings/SettingsScreen.kt` | 566-586, 639-700 | `SettingsRow(corner, onClick)` + `RowText` / `RowTrailingValue(testTag)` building blocks; connected groups use `SettingsCardCorner.First/Middle/Last` (:421-455 debug group is the pattern). |
| `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryScreen.kt` | 211-214 | Picker: `ActivityResultContracts.OpenMultipleDocuments()` launcher. |
| `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryScreen.kt` | 219-229 | Import feedback: one-shot Channel events; `ImportEvent.Imported` -> snackbar `R.string.import_result` ("Imported %1$d . skipped %2$d", `strings.xml:93`), `Failed` -> `R.string.import_failed` (`strings.xml:94`). |
| `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryViewModel.kt` | 26-34, 132-153 | `ImportEvent.Imported(imported, skipped)` / `Failed`; `onPicked` catches every failure into `Failed` (batch semantics). |
| `app/src/main/kotlin/app/pjb/reactum/ui/import/ShareReceiveViewModel.kt` | 116-122 | Import runs in ViewModel; `finished`/`importFailed` flip state. |
| `app/src/main/kotlin/app/pjb/reactum/ui/import/ShareReceiveActivity.kt` | 69-79 | QUICK: non-blocking `Toast(R.string.import_failed)` on failure, then `finish()`. REVIEW: editor sheet, confirm, import, `finish()`; no result feedback today. |

### Provider / IME visibility (no cache layer)

| File | Lines | Current state |
|---|---|---|
| `app/src/main/kotlin/app/pjb/reactum/provider/LibraryProvider.kt` | 77-97, 159 | Stateless: every query builds a fresh `MatrixCursor` from DAO rows; no `notifyChange` anywhere in the repo (grep: zero hits). |
| `keyboard/src/main/kotlin/app/pjb/reactum/keyboard/LibraryClient.kt` | 132-140 | Every call does a fresh `contentResolver.query`; no caching. |
| `keyboard/src/main/kotlin/app/pjb/reactum/keyboard/ReactumKeyboardService.kt` | 56-73 | Grid, columns, height step, and theme re-query the provider on EACH input-view start. |
| `app/src/main/kotlin/app/pjb/reactum/data/source/LocalLibrarySource.kt` | 14-29 | App UI reads `repository.observeLibrary()` (Room flows): automatically reactive to DB writes. |

Consequence: after a restore, in-app UI refreshes via Room flows and the IME refreshes on its next input-view start. No invalidation code is needed; Task 8 proves it on the emulator.

### Tests and fixtures

| File | Lines | Current state |
|---|---|---|
| `app/src/androidTest/kotlin/app/pjb/reactum/data/db/LibraryMigrationTest.kt` | 27-176 | v1->v4 migration tests with `createV1Database`/`createV2Database`/`createV3Database` helpers building old schemas from the exported JSONs. |
| `app/src/androidTest/kotlin/app/pjb/reactum/data/RepositoryTest.kt` | 53-102 | `importCopiesBytesAndInsertsRowAfterMaxPosition`, sequential positions, delete, reorder, tag tests. |
| `app/src/androidTest/kotlin/app/pjb/reactum/data/import/ImageImporterTest.kt` | 64-135 | Quick/share/review import tests (date-based name, tags, positions, animation flags). |
| `app/src/androidTest/kotlin/app/pjb/reactum/ui/settings/SettingsScreenTest.kt` | 76-283 | Row-level tests by testTag (`seed-demo-switch`, `share-row`, `grid-columns-*`, ...). |
| `app/src/androidTest/kotlin/app/pjb/reactum/ui/import/ShareReceiveTest.kt` | 96-237 | QUICK date-name import, dead-URI finish, REVIEW sheet flows. |
| `app/src/androidTest/kotlin/app/pjb/reactum/UiTestFixtures.kt` | 146-225 | `seedImage`, `seedImageWithFile`, `seedMediaStore`, `openSettings`, isolated-DB helpers. |
| `app/src/test/kotlin/app/pjb/reactum/data/` | - | JVM unit-test source set exists (`testImplementation(libs.junit)`, `app/build.gradle.kts:200`). Note: `org.json` is NOT on the JVM unit-test classpath; archive-format tests must be instrumented. |

No zip/backup code, no `contentHash` anywhere (grep: zero hits), no SAF `CreateDocument`/`OpenDocument` usage yet (only `OpenMultipleDocuments` and the `ACTION_PICK_IMAGES`/`ACTION_OPEN_DOCUMENT` fallback at `LibraryScreen.kt:732-740`).

## Detailed design

### Archive format (ZIP, formatVersion 1)

One ZIP per backup, written with `java.util.zip.ZipOutputStream`, deflate at default level (images are already compressed; deflate mainly buys manifest text compression). Layout:

```text
reactum-backup-2026-12-29.zip
  manifest.json
  images/<uuid>.<ext>     (mirrors the stored relPath under filesDir/images/)
```

`manifest.json` (org.json; platform API, no dependency):

```json
{
  "formatVersion": 1,
  "appVersionName": "0.1",
  "dbSchemaVersion": 5,
  "createdAt": 1893456000000,
  "counts": { "images": 2, "tags": 3 },
  "images": [
    {
      "file": "images/9f2c6f3e-0a1b-4c2d-8e5f-1a2b3c4d5e6f.png",
      "name": "doge",
      "mimeType": "image/png",
      "widthPx": 1080,
      "heightPx": 720,
      "sizeBytes": 245760,
      "position": 1,
      "createdAt": 1893400000000,
      "updatedAt": 1893400000000,
      "isAnimated": false,
      "contentHash": "9a8b7c6d5e4f3a2b1c0d9e8f7a6b5c4d3e2f1a0b9c8d7e6f5a4b3c2d1e0f9a8b"
    }
  ],
  "tags": [ { "name": "memes", "sortOrder": 1 } ],
  "imageTags": [ { "image": "images/9f2c6f3e-0a1b-4c2d-8e5f-1a2b3c4d5e6f.png", "tag": "memes" } ],
  "smartTags": [ { "name": "GIF", "predicate": "ANIMATED", "params": "{}", "hiddenOnKeyboard": false } ],
  "settings": {
    "theme": "SYSTEM",
    "wallpaperColors": false,
    "shareInMode": "REVIEW",
    "previewExpanded": false,
    "gridColumns": 3,
    "keyboardHeightStep": 2
  }
}
```

Field rules:

- `contentHash` is nullable in the manifest (legacy rows not yet backfilled export as absent and are excluded from dedupe on restore); lowercase hex SHA-256, 64 chars.
- `widthPx`/`heightPx` nullable (probe may have failed at import time).
- `settings` excludes `seededImages` (debug-only) and never carries it.
- `dbSchemaVersion` is a literal constant in the backup code (comment: mirrors `LibraryDatabase` version; bump both together). `formatVersion` is 1 for v1.
- Smart-tag `predicate` must be a known `SmartTagPredicate` name and `params` must be `"{}"` in v1; anything else rejects the archive.

### Validation rules (all before any write)

A backup is accepted only if ALL hold; the first violation aborts with a typed reason:

1. `manifest.json` exists and parses (strict JSON; malformed -> "invalid or corrupted").
2. `formatVersion <= 1` AND `dbSchemaVersion <= <current schema version>`; otherwise reject with "created by a newer Reactum".
3. Every manifest-referenced `images/...` entry exists in the ZIP; no unreferenced entries (strict: an extra entry means tampering or corruption).
4. No zip-slip: every entry name starts with `images/` and the remainder contains no `/`, no `..`, no leading separator. Entry names are used only for lookup, never for file-system writes; staged extraction rebuilds paths from the manifest `file` field.
5. Per entry: uncompressed size equals `sizeBytes`; when `contentHash` is present, SHA-256 of the bytes equals it (streaming, counted).
6. Caps (constants, each commented): `MAX_BACKUP_IMAGES = 5000` (generous phone-library bound), `MAX_BACKUP_ENTRIES = 10000` (total ZIP entries incl. manifest), `MAX_BACKUP_ENTRY_BYTES = 50 MiB` (mirrors `ImageStorage.DEFAULT_MAX_IMPORT_BYTES`), `MAX_BACKUP_TOTAL_UNCOMPRESSED_BYTES = 2 GiB` (decompression-bomb bound).
7. Known smart-tag predicate/params (above).

### Hashing and backfill (schema 5)

- `MIGRATION_4_5`: `ALTER TABLE images ADD COLUMN contentHash TEXT` + `CREATE INDEX IF NOT EXISTS index_images_contentHash ON images (contentHash)`. Not unique: pre-existing duplicate rows/files are left untouched (no auto-deletion, per agreed design).
- `ImageEntity.contentHash: String?` (default null); `images` entity gains `indices = [Index("contentHash")]`.
- `ImageStorage.copyIn` computes SHA-256 in the same streaming pass (`MessageDigest.update` per chunk inside `copyCounted`); `StoredImage` gains non-null `contentHash`. The hash is of the copied bytes, i.e. the source content.
- Startup backfill in `LibraryStartup` (same pattern as `backfillAnimated`): flag `contentHashBackfillDone` in `reactum_startup` prefs; one IO pass over `imageDao.rowsMissingContentHash()`, hashing `File(context.filesDir, relPath)` once; unreadable/missing files stay null (excluded from dedupe; the pass flag prevents re-running).
- New DAO queries: `rowsMissingContentHash()`, `setContentHash(id, hash)`, `findFirstByContentHash(hash)` (ordered by `position` ASC, LIMIT 1: the "existing copy wins" anchor).

### Dedupe on import (all paths)

`LibraryRepository.import` changes from all-or-nothing `List<Long>` to a per-entry outcome:

```kotlin
data class ImportFailure(val name: String, val reason: String)

data class ImportOutcome(
    val importedIds: List<Long>,
    val duplicatesSkipped: Int,
    val failures: List<ImportFailure>,
)
```

Per URI, inside the existing single write transaction (positions stay gap-free across committed entries):

1. `storage.copyIn(uri)` (hash computed during copy). If the URI is dead or over cap (`ImportRejectedException`, IO error), delete the copied file, record `ImportFailure`, continue with the next URI. Entry failures no longer abort the batch; this REPLACES the old "later failure rolls the whole batch back" semantics (KDoc updated; tests pinning the old behavior updated in Task 2).
2. If `imageDao.findFirstByContentHash(hash)` exists, delete the copied file, count `duplicatesSkipped`, continue. The EXISTING library copy wins: its name, tags, order, and timestamps are untouched.
3. If the hash was already seen in THIS batch, skip the same way (first occurrence wins).
4. Otherwise insert the row with `contentHash`, continue from the running position.

Picker import, share-in import (QUICK and REVIEW), and merge-restore all route through this path, so all three dedupe. Restore REPLACE mode inserts without dedupe against the (just-cleared) library; its staging validation already checked hashes.

### Export flow

1. `LibraryRepository.exportSnapshot(): LibrarySnapshot` (single read transaction): all images with tag names, all manual tags with sortOrder, all smart tags (incl. hiddenOnKeyboard), current `AppSettings` minus `seededImages`.
2. `LibraryExporter` (new, `data/backup/`): builds the ZIP into `cacheDir/reactum-export/reactum-backup-<yyyy-MM-dd>.zip` (date via `SimpleDateFormat("yyyy-MM-dd", Locale.US)`), streaming each stored file; a file that cannot be read becomes an `ExportFailure(name, reason)` entry and the export continues. Writes `manifest.json` last? No: manifest first is fine (ZIP readers are random-access), but write images first and manifest last so a truncated archive never presents a complete manifest.
3. On success, copy the temp file to the SAF destination URI (`contentResolver.openOutputStream(uri, "w")`), then delete the temp file. On cancel or copy error, delete the temp file and attempt `contentResolver.delete(uri)` for the partial destination (best effort, `runCatching`).
4. All work on `Dispatchers.IO`; the UI shows an indeterminate progress dialog with a Cancel action that cancels the job.
5. Summary dialog (Material 3 `AlertDialog`, same style as the library delete confirm at `LibraryScreen.kt:230-252`): exported image count, total size (`Formatter.formatShortFileSize`), destination display name, and any failed entries (name + reason).

### Import/restore flow

1. SAF `OpenDocument` with mime types `["application/zip", "application/octet-stream"]` (OEM file managers often report octet-stream).
2. Extract + validate into staging `cacheDir/reactum-restore/` (wiped first): parse manifest, run every validation rule above. Any failure aborts BEFORE any library write and shows the typed error ("created by a newer Reactum" vs "invalid or corrupted"). Cancel deletes the staging dir. Progress dialog with Cancel during extraction/validation.
3. Mode decision:
   - Library empty (image count 0): restore directly with REPLACE semantics, no dialog.
   - Non-empty: one `AlertDialog`: Cancel (dismiss/default), Merge, Replace. The Replace button text states it is destructive: "This deletes your current N images and tags and replaces your settings." (N = current image count).
4. REPLACE apply (exact restore):
   a. Copy every staged image file into `filesDir/images/` FIRST (same relPath). Any copy failure aborts the whole replace; the current library is untouched (nothing deleted yet).
   b. One write transaction: delete all images (files + rows, reusing the repository delete path), delete all manual tags (junctions cascade), upsert manifest smart tags (`IGNORE` on name conflict) and set their `hiddenOnKeyboard` from the manifest, ensure the built-in GIF smart tag exists, insert images with saved positions/createdAt/updatedAt/contentHash, insert tags with saved sortOrder, insert image-tag junctions from `imageTags`.
   c. Apply settings via `SettingsRepository.applyBackupSettings` (coercion happens in the existing setters).
   d. Any DB failure rolls back the transaction; staged files already copied are orphan-checked: delete files whose relPath was not committed (compensation, mirrors `import`).
5. MERGE apply (append):
   a. Copy staged files; per-file failure becomes a `RestoreFailure` entry and the entry is excluded (continue).
   b. Tag map: existing tags matched case-insensitively by name (`findByNameIgnoreCase`); matched tags reuse the existing row (name/tags/order untouched); new restored tags append after all existing tags, keeping their saved relative order (`sortOrder = existingMax + savedIndex`).
   c. One write transaction starting from committed `maxPosition()`: for each restored image (saved order), skip if its hash matches an existing row (existing wins) or was already merged in this batch; otherwise insert at the next contiguous position with saved name/metadata/timestamps/hash; junctions point at mapped tag ids.
   d. Existing library tags, settings, and smart-tag hidden state are preserved; the built-in GIF smart tag is recreated if absent (`IGNORE` insert). Settings are NOT applied in merge mode.
6. Summary dialog: Imported / Duplicates skipped / Failed counts + failed entries list (name + short reason), same `AlertDialog` style as export.
7. Post-restore visibility: nothing to implement. Room flows refresh the app UI; the IME re-queries the provider on its next input-view start (`ReactumKeyboardService.kt:56-73`); `LibraryClient` holds no cache. Task 8 verifies on the emulator that the keyboard grid shows restored images without an app restart.

### Settings mapping

| Manifest key | DataStore key (`SettingsRepository.kt:99-106`) | Apply path |
|---|---|---|
| `theme` | `theme` (string enum name) | `setTheme` |
| `wallpaperColors` | `wallpaperColors` (bool) | `setWallpaperColors` |
| `shareInMode` | `shareInMode` (string enum name) | `setShareInMode` |
| `previewExpanded` | `previewExpanded` (bool) | `setPreviewExpanded` |
| `gridColumns` | `gridColumns` (int) | `setGridColumns` (coerces to `GRID_COLUMN_OPTIONS`) |
| `keyboardHeightStep` | `keyboard_height_step` (int) | `setKeyboardHeightStep` (coerces to `KEYBOARD_HEIGHT_STEP_RANGE`) |
| `seededImages` | EXCLUDED | never exported, never applied |

`SettingsRepository` gains `suspend fun exportSettings(): BackupSettings` (from `settings.first()`) and `suspend fun applyBackupSettings(s: BackupSettings)` (delegates to the six setters).

### UI feedback and copy (new/updated strings)

| String | Copy | Used where |
|---|---|---|
| `settings_export_title` | Export library | Settings row headline |
| `settings_export_supporting` | Save your images, tags, and settings to a backup file | Settings row supporting |
| `settings_import_title` | Import backup | Settings row headline |
| `settings_import_supporting` | Restore images from a Reactum backup file | Settings row supporting |
| `export_result` | Exported %1$d images (%2$s) to %3$s | Export summary headline |
| `export_failed_entries` | %1$d image(s) could not be exported: %2$s | Export summary failed list |
| `import_newer_format` | This backup was created by a newer Reactum | Validation rejection |
| `import_invalid_backup` | This backup file is invalid or corrupted | Validation rejection |
| `restore_result` | Imported %1$d · duplicates skipped %2$d · failed %3$d | Restore summary headline |
| `restore_failed_entries` | %1$d image(s) failed: %2$s | Restore summary failed list |
| `restore_replace_confirm` | This deletes your current %1$d images and tags and replaces your settings. | Replace dialog body |
| `import_result` (UPDATE `strings.xml:93`) | Imported %1$d · duplicates skipped %2$d · failed %3$d | Picker snackbar |
| `share_quick_result` | Imported %1$d · duplicates skipped %2$d · failed %3$d | QUICK share-in toast |

Settings rows: the Library section becomes a 3-row connected group (existing `share-row` First, new `export-library-row` Middle, new `import-backup-row` Last, `SettingsCardCorner` group per the debug-group pattern at `SettingsScreen.kt:421-455`). Row logic (launchers, staging, dialogs) lives in a new `ui/settings/LibraryBackup.kt` composable helper so `SettingsScreen.kt` stays manageable; the rows pass callbacks into it.

Import feedback updates:

- Picker multi-import (`LibraryViewModel.onPicked`): snackbar keeps its one-shot Channel pattern; message becomes the updated `import_result` with imported / duplicates skipped / failed counts. `ImportEvent.Imported` carries the full `ImportOutcome` counts; `ImportEvent.Failed` remains for catastrophic (non-per-entry) failures only.
- Share-in REVIEW: result snackbar with the same counts (add a `SnackbarHost` to `ShareReceiveActivity` content; finish after the snackbar resolves). This is new feedback (REVIEW had none), matching the agreed "REVIEW keeps the snackbar, updated to report counts".
- Share-in QUICK: stays non-blocking toast + immediate `finish()`; the toast reports the same counts (`share_quick_result`), including duplicates skipped.
- Restore and export end with summary dialogs (above), not just snackbars.

### Security and privacy notes

- The backup is NOT encrypted in v1 (agreed): it contains image bytes, names, tags, and settings in plain ZIP. The destination storage (SAF: local disk, Drive, Nextcloud) protects it under that provider's own security; document this in the import row supporting text? No: keep the caveat in the plan and README-level docs only, per the deferred-encryption decision. `formatVersion` keeps the door open for an encrypted container later.
- `contentHash` is SHA-256 of image bytes: an integrity/dedupe digest, not a secret.
- Validation runs before any destructive write; staging lives in `cacheDir` (system-cleanable); no archive entry ever names a filesystem path outside staging.

## Review focus

Input/failure classes the spec implies that no single existing test covers, each pinned to its owning task:

1. **Hostile backup** (zip-slip entry names, oversized entries, hash/size mismatch, missing files): must be rejected during validation with the current library untouched - Task 3 tests.
2. **Backup from a newer Reactum** (`formatVersion`/`dbSchemaVersion` above current): clear "created by a newer Reactum" rejection, no partial write - Task 3 test, Task 6 manual check.
3. **Duplicate images across paths** (same bytes via picker, share-in, merge-restore): skipped, existing copy wins, counted in feedback - Task 2 tests, Task 6 merge test, Task 7 QUICK toast test.
4. **Failure mid-restore** (staged file unreadable, DB error during apply): current library intact, no partial replace/merge - Task 6 tests.
5. **Fresh data visible after restore** without restart: in-app Room flows + IME next-input-view-start query show restored images - Task 8 emulator verification.

## File structure (what this plan changes)

| File | Action | Responsibility |
|---|---|---|
| `app/src/main/kotlin/app/pjb/reactum/data/db/ImageEntity.kt` | Modify | `contentHash` column + index. |
| `app/src/main/kotlin/app/pjb/reactum/data/db/LibraryMigrations.kt` | Modify | `MIGRATION_4_5`. |
| `app/src/main/kotlin/app/pjb/reactum/data/db/LibraryDatabase.kt` | Modify | version 5. |
| `app/src/main/kotlin/app/pjb/reactum/data/db/ImageDao.kt` | Modify | Hash queries (`rowsMissingContentHash`, `setContentHash`, `findFirstByContentHash`). |
| `app/src/main/kotlin/app/pjb/reactum/data/LibraryStartup.kt` | Modify | One-time content-hash backfill pass. |
| `app/src/main/kotlin/app/pjb/reactum/di/AppModules.kt` | Modify | Register `MIGRATION_4_5`; new Koin singles for backup classes. |
| `app/src/main/kotlin/app/pjb/reactum/data/ImageStorage.kt` | Modify | SHA-256 during copy; `StoredImage.contentHash`. |
| `app/src/main/kotlin/app/pjb/reactum/data/LibraryRepository.kt` | Modify | `import` -> `ImportOutcome` (dedupe, per-entry failures); `exportSnapshot()`. |
| `app/src/main/kotlin/app/pjb/reactum/data/import/ImportOutcome.kt` | Create | `ImportOutcome`, `ImportFailure`. |
| `app/src/main/kotlin/app/pjb/reactum/data/import/ImageImporter.kt` | Modify | Return `ImportOutcome`. |
| `app/src/main/kotlin/app/pjb/reactum/data/backup/BackupManifest.kt` | Create | Manifest models + org.json (de)serialization + validation rules/caps. |
| `app/src/main/kotlin/app/pjb/reactum/data/backup/BackupArchive.kt` | Create | ZIP writer (export temp) + reader/validator (staging). |
| `app/src/main/kotlin/app/pjb/reactum/data/backup/LibraryExporter.kt` | Create | Export pipeline: snapshot -> ZIP temp -> SAF copy; summary data. |
| `app/src/main/kotlin/app/pjb/reactum/data/backup/LibraryBackupImporter.kt` | Create | Restore pipeline: staging -> validate -> replace/merge apply; summary data. |
| `app/src/main/kotlin/app/pjb/reactum/data/prefs/SettingsRepository.kt` | Modify | `exportSettings()` / `applyBackupSettings()`. |
| `app/src/main/kotlin/app/pjb/reactum/ui/settings/SettingsScreen.kt` | Modify | Two new Library-section rows wired into `LibraryBackup`. |
| `app/src/main/kotlin/app/pjb/reactum/ui/settings/LibraryBackup.kt` | Create | Launchers, progress/cancel, mode dialog, summary dialogs. |
| `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryViewModel.kt` | Modify | `ImportEvent` counts from `ImportOutcome`. |
| `app/src/main/kotlin/app/pjb/reactum/ui/import/ShareReceiveViewModel.kt` | Modify | Outcome counts in state. |
| `app/src/main/kotlin/app/pjb/reactum/ui/import/ShareReceiveActivity.kt` | Modify | QUICK toast counts; REVIEW snackbar. |
| `app/src/main/res/values/strings.xml` | Modify | New/updated strings (table above). |
| `app/src/androidTest/.../data/db/LibraryMigrationTest.kt` | Modify | v4->v5 + backfill tests. |
| `app/src/androidTest/.../data/RepositoryTest.kt` | Modify | Dedupe + partial-failure import tests. |
| `app/src/androidTest/.../data/backup/BackupArchiveTest.kt` | Create | Manifest roundtrip + validation tests (instrumented; org.json needs Android). |
| `app/src/androidTest/.../data/backup/RestoreTest.kt` | Create | Replace/merge semantics + failure-isolation tests. |
| `app/src/androidTest/.../data/prefs/SettingsRepositoryTest.kt` | Modify | Settings snapshot/apply tests. |
| `app/src/androidTest/.../ui/settings/SettingsScreenTest.kt` | Modify | Export/import row tests. |
| `app/src/androidTest/.../ui/import/ShareReceiveTest.kt` | Modify | QUICK toast counts; REVIEW snackbar. |
| `app/schemas/app.pjb.reactum.data.db.LibraryDatabase/5.json` | Create (by KSP at build) | Schema 5 export. |
| `TODO.md`, `AGENTS.md` | Modify (Task 8) | Check off item 3 + item 14 cross-ref; batch list adds new test classes. |

---

### Task 1: Schema 5 contentHash + startup backfill

**Files:**
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/db/ImageEntity.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/db/LibraryMigrations.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/db/LibraryDatabase.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/db/ImageDao.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/LibraryStartup.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/di/AppModules.kt`
- Test: `app/src/androidTest/kotlin/app/pjb/reactum/data/db/LibraryMigrationTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `ImageEntity.contentHash: String?`; `ImageDao.rowsMissingContentHash(): List<ImageEntity>`, `ImageDao.setContentHash(id: Long, hash: String)`, `ImageDao.findFirstByContentHash(hash: String): ImageEntity?` (position ASC, limit 1); `MIGRATION_4_5`; schema 5 JSON exported; startup flag `contentHashBackfillDone`. Tasks 2, 3, 6 depend on these exact names.

- [ ] **Step 1: Write failing migration tests** in `LibraryMigrationTest` (same `createV*Database` pattern as `v3MigratesToV4KeepingSmartTagsVisible`, :130): `v4MigratesToV5AddsNullContentHashColumn` (existing rows get null) and `contentHashBackfillHashesReadableFilesOnce` (a seeded image file gets its SHA-256; an unreadable/missing relPath row stays null; the `contentHashBackfillDone` flag makes a second `LibraryStartup.run()` a no-op).
- [ ] **Step 2: Run** `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.pjb.reactum.data.db.LibraryMigrationTest` - expect FAIL (schema still 4).
- [ ] **Step 3: Implement** the entity field (`val contentHash: String?` with `indices = [Index("contentHash")]` on `@Entity`), `MIGRATION_4_5` (`ALTER TABLE images ADD COLUMN contentHash TEXT` + `CREATE INDEX IF NOT EXISTS index_images_contentHash ON images (contentHash)`, comment: not unique, pre-existing duplicates are left untouched by design), version 5, DAO queries, backfill pass in `LibraryStartup` (same flag pattern as `backfillAnimated`, `KEY_CONTENT_HASH_BACKFILL_DONE = "contentHashBackfillDone"`), migration registered in `AppModules.dbModule`. Confirm KSP writes `app/schemas/.../5.json`.
- [ ] **Step 4: Run the migration tests again** - expect PASS; then the full data+provider batch.
- [ ] **Step 5: Commit** via `git-commit`: `feat(data): add contentHash column with startup backfill (schema 5)`.

### Task 2: Import-time hashing and dedupe

**Files:**
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/ImageStorage.kt`
- Create: `app/src/main/kotlin/app/pjb/reactum/data/import/ImportOutcome.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/LibraryRepository.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/import/ImageImporter.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryViewModel.kt` (compile-level wiring only; copy changes in Task 7)
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/import/ShareReceiveViewModel.kt` (compile-level wiring only)
- Test: `app/src/androidTest/kotlin/app/pjb/reactum/data/RepositoryTest.kt`
- Test: `app/src/androidTest/kotlin/app/pjb/reactum/data/import/ImageImporterTest.kt`

**Interfaces:**
- Consumes: Task 1 hash queries.
- Produces: `StoredImage.contentHash: String`; `ImportOutcome(importedIds: List<Long>, duplicatesSkipped: Int, failures: List<ImportFailure>)`; `ImportFailure(name: String, reason: String)`; `LibraryRepository.import(uris, nameFor): ImportOutcome`; `ImageImporter.importFrom(...): ImportOutcome`. Tasks 3, 6, 7 build on these.

- [ ] **Step 1: Write failing dedupe tests** in `RepositoryTest` (pattern: `importCopiesBytesAndInsertsRowAfterMaxPosition`, :53, with `UiTestFixtures.seedMediaStore`/`seedImageWithFile`): `importSkipsByteIdenticalImageAndKeepsExistingCopy` (existing name/tags/position/timestamps unchanged, `duplicatesSkipped == 1`, no new file), `importAcceptsDifferentBytesWithSameName`, `importSkipsSecondOccurrenceWithinSameBatch`, `importCountsEntryFailureAndImportsTheRest` (one dead URI -> `failures` has 1 entry, the good URI imports), `importLeavesPreExistingDuplicateRowsUntouched` (two rows sharing bytes both keep their hash after backfill; a third identical import is skipped against the lowest-position row). Update any test/KDoc that pins the old all-or-nothing rollback (the KDoc at `LibraryRepository.kt:64-69` changes with the semantics).
- [ ] **Step 2: Run** the RepositoryTest + ImageImporterTest classes on `emulator-5554` - expect FAIL.
- [ ] **Step 3: Implement**: SHA-256 in `copyCounted` (`MessageDigest.getInstance("SHA-256")`, update per chunk, digest at end; comment: integrity digest for dedupe and backup validation, not a secret); `StoredImage.contentHash`; `ImportOutcome`/`ImportFailure` in the new file; rewrite `LibraryRepository.import` per the "Dedupe on import" design (per-entry failure collection replaces batch rollback; single transaction keeps positions gap-free; copied-file deletion on skip and failure); `ImageImporter` returns the outcome; minimal wiring in `LibraryViewModel.ImportEvent` (carry counts) and `ShareReceiveViewModel` (carry counts) to keep the build green.
- [ ] **Step 4: Run both test classes** - expect PASS; then `./gradlew build` and the full data+provider batch.
- [ ] **Step 5: Commit** via `git-commit`: `feat(data): dedupe imports on SHA-256 content hash`.

### Task 3: Backup archive format (manifest, writer, validator)

**Files:**
- Create: `app/src/main/kotlin/app/pjb/reactum/data/backup/BackupManifest.kt`
- Create: `app/src/main/kotlin/app/pjb/reactum/data/backup/BackupArchive.kt`
- Test: `app/src/androidTest/kotlin/app/pjb/reactum/data/backup/BackupArchiveTest.kt`

**Interfaces:**
- Consumes: Task 1/2 hashes; `SmartTagPredicate`.
- Produces: `BackupManifest` + entry models (`BackupImageEntry`, `BackupTagEntry`, `BackupSmartTagEntry`, `BackupSettings`) with `toJson(): JSONObject` / `fromJson(JSONObject)`; `BackupArchive.write(snapshot, settings, outputStream)`; `BackupArchive.validateAndStage(zipInputStream, stagingDir): StagedBackup?` throwing `BackupRejectedException(reason: BackupRejection)` where `BackupRejection` is `NEWER_FORMAT`, `INVALID`, `MISSING_FILE`, `SIZE_MISMATCH`, `HASH_MISMATCH`, `ZIP_SLIP`, `CAP_EXCEEDED`, `UNKNOWN_PREDICATE`; cap constants per "Validation rules". Tasks 5 and 6 consume exactly these.

- [ ] **Step 1: Write failing tests** in `BackupArchiveTest` (instrumented: `org.json` is not on the JVM test classpath): `manifestRoundTripsAllFields` (incl. nullable hash/dimensions), `newerFormatVersionRejected` (`formatVersion: 2` and `dbSchemaVersion: 99` -> `NEWER_FORMAT`), `missingImageFileRejected`, `sizeMismatchRejected`, `hashMismatchRejected`, `zipSlipEntryRejected` (`images/../evil.png` and `images/a/b.png`), `entryCountCapRejected` (injectable small cap via constructor param), `unknownSmartTagPredicateRejected`, `unreferencedEntryRejected`.
- [ ] **Step 2: Run** the class on `emulator-5554` - expect FAIL.
- [ ] **Step 3: Implement** the models + org.json serialization, the writer (images first, `manifest.json` last; `images/<relPath basename>` entries), and the validator/stager (every rule from "Validation rules"; caps as commented constants; streaming size+hash verification; staging rebuilds paths from manifest `file` fields only).
- [ ] **Step 4: Run the class** - expect PASS; `./gradlew build`.
- [ ] **Step 5: Commit** via `git-commit`: `feat(data): add versioned ZIP backup archive format with validation`.

### Task 4: Settings snapshot and apply

**Files:**
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/prefs/SettingsRepository.kt`
- Test: `app/src/androidTest/kotlin/app/pjb/reactum/data/prefs/SettingsRepositoryTest.kt`

**Interfaces:**
- Consumes: `BackupSettings` from Task 3.
- Produces: `SettingsRepository.exportSettings(): BackupSettings`, `SettingsRepository.applyBackupSettings(s: BackupSettings)` (delegates to the six existing setters). Task 5/6 consume these.

- [ ] **Step 1: Write failing tests**: `exportSettingsExcludesSeededImagesFlag` (seeded flag ON in DataStore, snapshot has no seededImages), `applyBackupSettingsRoundTripsAllSixKeys`, `applyBackupSettingsCoercesOutOfRangeValues` (gridColumns 99 -> last option; keyboardHeightStep -5 -> 0; garbage theme string -> SYSTEM via existing coercion).
- [ ] **Step 2: Run** `SettingsRepositoryTest` on `emulator-5554` - expect FAIL.
- [ ] **Step 3: Implement** the two methods; run again - PASS.
- [ ] **Step 4: Commit** via `git-commit`: `feat(data): export and apply backup settings snapshot`.

### Task 5: Export pipeline and Settings rows

**Files:**
- Create: `app/src/main/kotlin/app/pjb/reactum/data/backup/LibraryExporter.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/LibraryRepository.kt` (`exportSnapshot(): LibrarySnapshot`)
- Create: `app/src/main/kotlin/app/pjb/reactum/ui/settings/LibraryBackup.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/settings/SettingsScreen.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Modify: `app/src/main/kotlin/app/pjb/reactum/di/AppModules.kt` (Koin singles)
- Test: `app/src/androidTest/kotlin/app/pjb/reactum/data/backup/BackupArchiveTest.kt` (export writer tests)
- Test: `app/src/androidTest/kotlin/app/pjb/reactum/ui/settings/SettingsScreenTest.kt`

**Interfaces:**
- Consumes: Tasks 3+4; `LibraryRepository.exportSnapshot()`.
- Produces: `LibraryExporter.export(destinationUri: Uri, onProgress): ExportSummary(exportedImages: Int, totalBytes: Long, destinationName: String, failures: List<ExportFailure>)` (writes temp ZIP in `cacheDir/reactum-export/`, copies to SAF URI, deletes temp; cancel deletes temp and best-effort deletes the partial destination); `ExportFailure(name, reason)`; Settings rows with testTags `export-library-row` / `import-backup-row`; strings from the copy table. Task 6 reuses `LibraryBackup` for the import row.

- [ ] **Step 1: Write failing export tests**: `exportWritesManifestAndImageFiles` (seeded library -> temp output stream -> re-validate with Task 3 validator: accepted, counts match), `exportRecordsUnreadableImageAsFailure` (row whose relPath file is deleted -> failure entry, other images export), `exportSnapshotCarriesTagsOrderAndSettings` (positions, tag sortOrder, smart-tag hiddenOnKeyboard, settings minus seededImages).
- [ ] **Step 2: Run** the new tests - expect FAIL.
- [ ] **Step 3: Implement** `exportSnapshot` (single read transaction) and `LibraryExporter` per the "Export flow" design; add the two Settings rows as a First/Middle/Last connected group with the existing `share-row`; wire the `CreateDocument("application/zip")` launcher in `LibraryBackup.kt`, overriding `createIntent` to add `DocumentsContract.EXTRA_TITLE` with `reactum-backup-<yyyy-MM-dd>.zip` (comment: platform pre-fill hint; verify in Task 8 that the create dialog shows it; user-typed name is the acceptable fallback); progress dialog with Cancel; export summary `AlertDialog` per the copy table.
- [ ] **Step 4: Run** `SettingsScreenTest` + the export tests on `emulator-5554`; `./gradlew build`.
- [ ] **Step 5: Commit** via `git-commit`: `feat(settings): add library export via SAF with summary dialog`.

### Task 6: Import/restore pipeline (staging, replace, merge)

**Files:**
- Create: `app/src/main/kotlin/app/pjb/reactum/data/backup/LibraryBackupImporter.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/settings/LibraryBackup.kt` (import row, mode dialog, summary)
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/settings/SettingsScreen.kt` (only if the row wiring needs it)
- Modify: `app/src/main/res/values/strings.xml` (restore/replace strings)
- Modify: `app/src/main/kotlin/app/pjb/reactum/di/AppModules.kt`
- Test: `app/src/androidTest/kotlin/app/pjb/reactum/data/backup/RestoreTest.kt`

**Interfaces:**
- Consumes: Tasks 2-5 (`ImportOutcome` semantics for merge counting, `BackupArchive.validateAndStage`, `applyBackupSettings`).
- Produces: `LibraryBackupImporter.stage(uri): StagedBackup` (throws `BackupRejectedException`), `applyReplace(staged)` / `applyMerge(staged): RestoreSummary(imported, duplicatesSkipped, failures)` per the "Import/restore flow" design; `RestoreFailure(name, reason)`; the OpenDocument launcher (`["application/zip", "application/octet-stream"]`), empty-library direct replace, Cancel/Merge/Replace dialog, restore summary dialog.

- [ ] **Step 1: Write failing restore tests** in `RestoreTest` (build backups with the Task 3 writer from seeded libraries, stage from a temp URI):
  - Replace: `replaceRestoresExactPositionsTagsOrderAndSettings` (positions gap-free as saved, tag sortOrder as saved, smart-tag hiddenOnKeyboard as saved, all six settings applied, seededImages untouched), `replaceFailureLeavesLibraryIntact` (staged file deleted before apply -> current library unchanged), `emptyLibraryRestoresDirectlyWithoutDialog` (repository-level: applyReplace on empty library succeeds).
  - Merge: `mergeAppendsAfterExistingInSavedOrder`, `mergeMatchesTagsCaseInsensitivelyAndAppendsNewOnes`, `mergeSkipsDuplicatesExistingCopyWins` (counts), `mergePreservesExistingSettingsAndSmartTagHiddenState` (GIF recreated if absent), `mergeFailureEntriesExcludedAndCounted`.
  - Rejection: `newerFormatBackupRejectedWithClearReason` (library untouched).
- [ ] **Step 2: Run** `RestoreTest` on `emulator-5554` - expect FAIL.
- [ ] **Step 3: Implement** `LibraryBackupImporter` + the UI flow per the design (staging in `cacheDir/reactum-restore/`, wipe-first; validation before any write; mode dialog with destructive Replace text carrying the current image count; replace = copy-then-transaction with orphan-file compensation; merge per the merge algorithm; summary dialog; Cancel deletes staging).
- [ ] **Step 4: Run** `RestoreTest` + `SettingsScreenTest` on `emulator-5554`; `./gradlew build`.
- [ ] **Step 5: Commit** via `git-commit`: `feat(settings): add validated backup import with replace and merge`.

### Task 7: Import feedback counts (picker, share-in)

**Files:**
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryViewModel.kt` (`ImportEvent.Imported` carries outcome counts)
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryScreen.kt` (snackbar message)
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/import/ShareReceiveViewModel.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/import/ShareReceiveActivity.kt` (QUICK toast counts; REVIEW snackbar via added `SnackbarHost`)
- Modify: `app/src/main/res/values/strings.xml` (`import_result` update, `share_quick_result`)
- Test: `app/src/androidTest/kotlin/app/pjb/reactum/ui/import/ShareReceiveTest.kt`
- Test: `app/src/androidTest/kotlin/app/pjb/reactum/ui/library/LibraryScreenTest.kt`

**Interfaces:**
- Consumes: Task 2 `ImportOutcome`.
- Produces: updated feedback copy on all three import paths; `ImportEvent.Imported(imported: Int, duplicatesSkipped: Int, failed: Int)`.

- [ ] **Step 1: Write failing tests**: `ShareReceiveTest.quickImportToastReportsDuplicateCounts` (share the same bytes twice via QUICK; second run toasts `share_quick_result` with duplicates skipped 1), `ShareReceiveTest.reviewImportShowsResultSnackbar` (REVIEW confirm -> snackbar with counts before finish), `LibraryScreenTest` picker import with a duplicate file -> snackbar shows `import_result` counts. Update the existing QUICK/review tests whose assertions change (finish timing for REVIEW now follows snackbar resolution).
- [ ] **Step 2: Run** both test classes - expect FAIL.
- [ ] **Step 3: Implement** the copy updates and wiring; run again - PASS; `./gradlew build`.
- [ ] **Step 4: Commit** via `git-commit`: `feat(ui): report duplicate and failure counts on import paths`.

### Task 8: Gates, emulator verification, trackers, merge prep

**Files:**
- Modify: `TODO.md` (check off item 3; item 14 cross-ref note)
- Modify: `AGENTS.md` (data+provider batch list adds `app.pjb.reactum.data.backup.BackupArchiveTest`, `app.pjb.reactum.data.backup.RestoreTest`)
- Test: none new (verification task).

**Interfaces:**
- Consumes: everything above.
- Produces: verified feature + truthful trackers; merge notes for `main`.

- [ ] **Step 1: Full gates** - `./gradlew build`, `./gradlew :app:lintRelease`, `./gradlew detekt ktlintCheck`. If release packaging needs the keystore, copy `keystore.properties` + `reactum-release.jks` from the root repo (or pass `-PallowDebugSignedRelease=true` and confirm the debug-key log line).
- [ ] **Step 2: Instrumented batches on `emulator-5554` ONLY** - the AGENTS data+provider batch (now including the two new backup test classes) and the UI batch, then `:keyboard:connectedDebugAndroidTest`. Reinstall `app-debug.apk` + test APKs afterwards (connected runs uninstall); keep the system IME default for UI runs.
- [ ] **Step 3: Manual round-trip verification (emulator-5554)**:
  1. Seed the library, add tags/reorder, hide the GIF smart tag on keyboard, change theme/gridColumns.
  2. Settings -> Export library -> save via SAF (confirm the create dialog shows the suggested `reactum-backup-<date>.zip` name; note the actual behavior), verify the summary dialog (counts, size, destination).
  3. Clear the library, Import backup -> empty-library direct replace -> verify grid, order, tags, smart-tag hidden state, theme, grid columns all restored; open the IME (set Reactum default only for this check, restore Google IME after) and confirm the grid shows restored images without restart.
  4. Re-import the same backup over a non-empty library -> Merge/Replace dialog appears; Merge -> verify duplicates skipped and existing copy wins; verify the QUICK share-in toast counts a duplicate.
  5. Corrupt the zip (flip a byte in `tmp/`) -> Import -> "invalid or corrupted", library untouched.
  6. Restore emulator state (reinstall debug + test APKs, seed switch OFF, Google IME default).
- [ ] **Step 4: Trackers** - `TODO.md` item 3 -> `[x]` (verify against git state first); item 14 gets the cross-ref note that seed-fixture replacement is now unblocked by import/export (see this plan). `AGENTS.md` batch list updated in the same commit.
- [ ] **Step 5: Commit** via `git-commit`: `docs(planning): close library import/export TODO and batch list`.
- [ ] **Step 6: Merge notes** - before merging `library-import-export` into `main`, rebase onto current `main` (expect conflicts in `TODO.md`, `strings.xml`, `AGENTS.md` batch list, `LibraryRepository.kt`/`ImageDao.kt` if main moved); run the full verification matrix on `main` after merge. Do not push from this worktree.

## Risks and unknowns

| Risk | Mitigation / what to verify first |
|---|---|
| Per-entry failure tolerance changes the tested batch-rollback invariant of `LibraryRepository.import`. | Task 2 updates the KDoc and any test pinning all-or-nothing behavior in the same commit; `RepositoryTest.importCountsEntryFailureAndImportsTheRest` pins the new semantics. |
| `DocumentsContract.EXTRA_TITLE` may not pre-fill the SAF create dialog on all OEMs. | Task 5 adds it as a hint; Task 8 step 3.2 records actual behavior; user-typed filename is the accepted fallback (non-blocking). |
| `org.json` unavailable in JVM unit tests. | Archive-format tests are instrumented (`BackupArchiveTest`); the AGENTS batch list is updated in Task 8. |
| Startup backfill cost on large libraries (hash every file once). | One IO pass guarded by the `contentHashBackfillDone` flag, same pattern as the shipped animated backfill; caps bound the archive side. |
| Pre-existing duplicate rows share one hash after backfill; dedupe anchors on the lowest position. | Documented ("existing copy wins"); `importLeavesPreExistingDuplicateRowsUntouched` pins that no auto-deletion happens. |
| Merge position continuity under a concurrent import. | Merge runs in one write transaction from the committed `maxPosition()`; SQLite serializes writers (existing `transaction` KDoc, `LibraryRepository.kt:55-61`). |
| REVIEW share-in now lingers until the result snackbar resolves (new feedback). | Intended per agreed design #5; `ShareReceiveTest` review tests updated in Task 7; QUICK timing is unchanged. |
| Room schema export and migration test need the v4 JSON to exist before the v5 build. | `app/schemas/.../4.json` is committed; `createV4Database` helper mirrors the existing `createV3Database` pattern. |
| Worktree lacks gitignored signing files, so `./gradlew build` (release packaging) fails until copied. | Global constraints + Task 8 step 1 name the exact files to copy; `-PallowDebugSignedRelease=true` is the fallback with the log-line check. |

## Verification matrix / acceptance criteria

| Criterion | How it is proven |
|---|---|
| Export produces a valid v1 backup | Task 5 tests: writer output re-validated by the Task 3 validator; manual round-trip in Task 8 step 3. |
| Hostile/invalid/corrupt/newer backups rejected before any write | Task 3 validation tests + Task 6 `newerFormatBackupRejectedWithClearReason` + Task 8 step 3.5 (corrupt zip). |
| Replace restores exact metadata, order, tags, smart-tag state, settings (excl. seededImages) | Task 6 replace tests + Task 8 step 3.3 manual check. |
| Merge appends, dedupes (existing wins), merges tags case-insensitively, preserves settings/hidden state | Task 6 merge tests + Task 8 step 3.4. |
| Failure mid-import leaves the library intact | Task 6 failure tests (`replaceFailureLeavesLibraryIntact`, merge failure entries) + Task 2 partial-failure import test. |
| All import paths dedupe on SHA-256 and report counts | Task 2 repository tests; Task 7 picker/QUICK/REVIEW feedback tests; Task 8 step 3.4. |
| Post-restore data visible without restart | Task 8 step 3.3 IME check (provider is stateless; IME re-queries per input-view start, `ReactumKeyboardService.kt:56-73`). |
| Build/lint green | Task 8 step 1: `./gradlew build`, `:app:lintRelease`, `detekt ktlintCheck`. |
| Instrumented suites green on emulator-5554 only | Task 8 step 2 (both AGENTS batches + `:keyboard`). |
| Trackers truthful | Task 8 step 4: `TODO.md` item 3 checked, item 14 cross-ref, AGENTS batch list updated. |

## Open decisions

None. The archive container (ZIP + org.json), hashing location (copy stream), staging-then-swap restore, merge semantics, settings mapping, and feedback surfaces are all fixed by the agreed design above. The only platform-behavior unknown (`EXTRA_TITLE` pre-fill) has an accepted fallback and is verified, not decided, in Task 8.