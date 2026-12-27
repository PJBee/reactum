# Reactum Phases 1–6 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build Reactum end-to-end — pure-JVM `:core` contract, Room-backed `:app` library manager with import/edit/reorder/preview, signature-guarded ContentProvider, and a Compose IME that inserts images — with every phase's §12 exit criteria verifiably met.

**Architecture:** Four-module Gradle repo, DAG `:keyboard`/`:app` → `:picker-ui` → `:core` (plan §2). `:app` owns data (Room + private-storage files) and exposes it over `com.reactum.library` ContentProvider guarded by signature permission `com.reactum.permission.ACCESS_LIBRARY`; `:keyboard` is a provider client that caches grid metadata in memory. `:core` holds the platform-neutral `ImageSource` contract (§3).

**Tech Stack:** Kotlin 2.4.21 (AGP 9.5.3 built-in Kotlin), Compose BOM 2026.12.00, KSP 2.3.16, Room 2.8.5, Koin 4.2.2, Coil 2.7.0, reorderable 3.1.0, Navigation Compose 2.10.2, DataStore 1.3.0, Gradle wrapper 9.9.4, minSdk 31 / compileSdk 37.1 / targetSdk 37. Tests: Kotest 6.1.4 + coroutines-test 1.11.0 (JVM), JUnit4 + androidx.test + Compose ui-test + Turbine 1.2.0 (instrumented).

**Spec:** `planning/implementation-plan.md` (binding, §1–§14) + `planning/2026-12-20-superpowers-execution-design.md` (process delta, rulings, builder-check calls).

## Global Constraints

- AGP 9.5.3 built-in Kotlin: NEVER apply `org.jetbrains.kotlin.android`; Compose requires `org.jetbrains.kotlin.plugin.compose` pinned to the Kotlin version.
- JVM toolchain 17 in every module (Kotlin 2.4.21 has no JDK 27 target; host JDK is 27).
- compileSdk 37 + `compileSdkMinor = 1`; targetSdk 37; minSdk 31 (Compose ui 1.13.1 requires ≥ 37.1).
- `:core` MUST NOT import `android.*` — kotlinx-coroutines only.
- Permission `com.reactum.permission.ACCESS_LIBRARY` (protectionLevel signature) declared in `:app`, used in `:keyboard`; both app modules signed with the SAME key (debug keystore by default; `keystore.properties` for release, gitignored, template `keystore.properties.example`).
- Provider authority `com.reactum.library`; namespaces: `app.reactum`, `app.reactum.keyboard`, `app.reactum.pickerui`.
- Exact strings pinned by spec: prompt "Image copied — long-press the field and tap Paste."; rejection "This field doesn't accept images."; disabled-grid message "Images can't be inserted here"; URI surfaces `content://com.reactum.library/images`, `/images/<id>`, `/images/<id>/file`.
- Never copy Morphe source code (stack only — §13 licensing). Repo is GPLv3.
- ONE global drag order (`images.position`, gap-free after reorder); single active tag filter; names not unique.
- Every task ends with a commit via the `git-commit` skill workflow; `./gradlew build` green at every task boundary.

## Review Focus

Input classes the spec implies but no single task's unit tests fully exercise — each is pinned to an owning task:

1. Field stops accepting images mid-session → `commitContent` returns false → clipboard fallback must engage (Task 18 test + Task 19 smoke).
2. Animated GIF/WebP cells: decode via platform `ImageDecoder` on API 31+, bounded to visible cells (Task 6 grid test + Task 19 smoke).
3. Large libraries: provider cursor batching + `SourceQuery.limit` honored end-to-end (Task 14 batching test).
4. Secure/password field: clipboard write rejected → "This field doesn't accept images." shown, never a crash (Task 18 test).
5. Process death restores persisted state: theme, share-in mode, preview expanded/collapsed (Task 5 + Task 13 persistence tests).

---

### Task 1: Gradle scaffold (Phase 1)

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat`, `keystore.properties.example`
- Create: `core/build.gradle.kts`, `picker-ui/build.gradle.kts`, `keyboard/build.gradle.kts`, `app/build.gradle.kts` (+ `src/main/AndroidManifest.xml` each; `core/src/main/kotlin/app/reactum/core/` no manifest needed)
- Modify: `AGENTS.md` (Build & Test section per tracker rule), `.gitignore` (wrapper-jar negation, `keystore.properties`, `.kotlin/`)

**Interfaces:**
- Produces: module skeleton with namespaces above; catalog aliases: `kotlinx-coroutines-core`, `compose-bom`, `androidx-compose-ui`, `androidx-compose-material3`, `androidx-compose-ui-tooling`, `androidx-compose-ui-tooling-preview`, `koin-android`, `room-runtime`, `room-ktx`, `room-compiler`, `coil-compose`, `reorderable`, `navigation-compose`, `datastore-preferences`; plugins `android-application`, `android-library`, `kotlin-jvm`, `compose-compiler`, `ksp`. Test deps (added now, unused until later tasks): `kotest-runner-junit5`, `kotest-assertions-core`, `kotlinx-coroutines-test`, `androidx-test-junit`, `androidx-test-runner`, `compose-ui-test-junit4`, `turbine`, `room-testing`.

- [ ] **Step 1: Generate wrapper** — `gradle wrapper --gradle-version 9.9.4`; Expected: `gradlew` + `gradle/wrapper/` exist.
- [ ] **Step 2: Write build files** with exact values: catalog pins per Global Constraints + Tech Stack (AGP 9.5.3, Kotlin 2.4.21, KSP 2.3.16, BOM 2026.12.00, Koin 4.2.2, Room 2.8.5, Coil 2.7.0, reorderable 3.1.0, nav 2.10.2, DataStore 1.3.0, coroutines 1.11.0; Kotest 6.1.4, Turbine 1.2.0, androidx.test junit 1.2.1 / runner 1.6.2 — if any test-lib pin fails to resolve, bump to latest available and note it). `:core` = `kotlin-jvm` + `jvmToolchain(17)` + coroutines only. Android modules = AGP plugin + `compose-compiler`, `jvmToolchain(17)`, compileSdk 37/37.1, minSdk 31, targetSdk 37 (app modules), compose enabled, compileOptions 17. `:app`/`:keyboard` signing: `signingConfigs.release` from gitignored `keystore.properties` when present, else fall back to `signingConfigs.debug` for release (design ruling 2). `:app` deps: picker-ui + compose ui/material3/nav/koin/room-runtime/room-ktx/datastore/coil/reorderable + `ksp(libs.room.compiler)` (applied in Task 3); `:keyboard`: picker-ui + compose + koin + coroutines-android; `:picker-ui`: `api(project(":core"))` + compose ui/material3/tooling-preview.
- [ ] **Step 3: Manifests** — `:app`: `<permission android:name="com.reactum.permission.ACCESS_LIBRARY" android:protectionLevel="signature"/>` + `<application/>`. `:keyboard`: `<uses-permission android:name="com.reactum.permission.ACCESS_LIBRARY"/>` + `<application/>`. Delete Phase-1-era marker files if present.
- [ ] **Step 4: Verify build** — `./gradlew build`; Expected: BUILD SUCCESSFUL.
- [ ] **Step 5: Verify signing gate (static)** — `apksigner verify --print-certs` on both debug APKs: Expected: identical certificate SHA-256; `aapt2 dump xmltree` on app APK: Expected: ACCESS_LIBRARY permission element present; keyboard APK: uses-permission present. (Design call 1: runtime grant resolution is Task 15.)
- [ ] **Step 6: adb launch rule** — add to AGENTS.md Build & Test: `adb install -r app/build/outputs/apk/debug/app-debug.apk` then `adb shell monkey -p app.reactum -c android.intent.category.LAUNCHER 1` (launcher activity lands in Task 5; install-only until then).
- [ ] **Step 7: Update AGENTS.md + .gitignore, commit** — Build & Test section (full build, `:core:build`, debug APKs, launch rule, signing note); remove the "no build system" note. `git add` by path; commit `build: scaffold Gradle multi-module project`.

*Config-only task: TDD-exempt per the TDD skill's configuration-files exception (design call 5). Verification is Steps 4–5.*

---

### Task 2: `:core` ImageSource contract (Phase 2)

**Files:**
- Create: `core/src/main/kotlin/app/reactum/core/ImageSource.kt`, `SourceQuery.kt`, `ImageMeta.kt`, `ImagePayload.kt`, `MimeAcceptance.kt`
- Test: `core/src/test/kotlin/app/reactum/core/ContractTest.kt`
- Modify: `core/build.gradle.kts` (Kotest + coroutines-test test deps)

**Interfaces:**
- Produces (exact, from spec §3): `interface ImageSource { val sourceId: String; suspend fun query(q: SourceQuery): List<ImageMeta>; suspend fun resolve(refId: String): ImagePayload? }`; `data class SourceQuery(tags: List<String> = emptyList(), nameContains: String? = null, limit: Int = 200)`; `data class ImageMeta(refId, sourceId, name, mimeType, tags: List<String>, widthPx: Int? = null, heightPx: Int? = null)`; `data class ImagePayload(refId: String, mimeType: String)`; `sealed interface FieldAcceptance { data object Accepts; data object Rejects; data object Unknown }` + `fun mimeAcceptsImages(contentMimeTypes: List<String>): FieldAcceptance` (empty → Unknown; any entry matching `image/*` semantics via simple prefix/wildcard match → Accepts; else Rejects).
- Delete `CoreMarker.kt`.

- [ ] **Step 1: RED** — ContractTest (Kotest StringSpec, `runTest`): "query defaults to limit 200"; "fake source round-trips meta through query and resolve"; "mimeAcceptsImages([image/png]) is Accepts"; "mimeAcceptsImages([image/*, text/plain]) is Accepts"; "mimeAcceptsImages([text/plain]) is Rejects"; "mimeAcceptsImages([]) is Unknown". Assert per names; run `./gradlew :core:test`; Expected: FAIL (unresolved references).
- [ ] **Step 2: Implement** the five files verbatim from §3 signatures + `mimeAcceptsImages` (wildcard `image/*` and `image/<subtype>` match; case-insensitive).
- [ ] **Step 3: GREEN** — `./gradlew :core:test`; Expected: PASS, 6/6.
- [ ] **Step 4: Purity check** — `./gradlew -q :core:dependencies --configuration compileClasspath`; Expected: kotlin-stdlib + coroutines only, no `androidx.*`/`com.android.*`.
- [ ] **Step 5: Commit** — `feat(core): add ImageSource contract, models, and mime acceptance classifier`.

---

### Task 3: Room schema v1 + DAOs (Phase 2)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/data/db/ImageEntity.kt`, `TagEntity.kt`, `ImageTagCrossRef.kt`, `ImageDao.kt`, `TagDao.kt`, `LibraryDatabase.kt`
- Test: `app/src/androidTest/kotlin/app/reactum/data/db/DaoTest.kt`
- Modify: `app/build.gradle.kts` (KSP plugin, `room-compiler`, `androidTestImplementation` junit/room-testing/kotlinx-coroutines-test/turbine, `testOptions`/schema export dir `app/schemas/`)

**Interfaces:**
- Produces: `@Entity(tableName="images") ImageEntity(id: Long = 0 autoGenerate, name: String, relPath: String, mimeType: String, widthPx: Int?, heightPx: Int?, sizeBytes: Long, position: Int, createdAt: Long, updatedAt: Long)`; `@Entity(tableName="tags") TagEntity(id: Long = 0, name: String unique)`; `@Entity(tableName="image_tags", primaryKeys=["imageId","tagId"]) ImageTagCrossRef(imageId: Long, tagId: Long)` with FKs `ON DELETE CASCADE`; `ImageDao`: `insert(ImageEntity): Long`, `update`, `getById(id): ImageEntity?`, `observeAll(): Flow<List<ImageEntityWithTags>>` (ORDER BY position ASC), `search(q: String): Flow<List<…>>` (name LIKE, position ASC), `byTag(tag: String): Flow<List<…>>` (position ASC), `maxPosition(): Int?`, `updatePositions(entries: List<Pair<Long,Int>>) @Transaction`, `deleteByIds(ids: List<Long>)`; `TagDao`: `insert(name): Long` (IGNORE on conflict), `observeAll(): Flow<List<TagEntity>>` (name ASC), `rename(id: Long, name: String)`, `delete(id: Long)`, `tagsForImage(imageId): Flow<List<String>>`; `@Database(version=1, exportSchema=true) LibraryDatabase` with `imageDao()`, `tagDao()`. `ImageEntityWithTags` = `@Embedded ImageEntity` + `tags: List<String>` via `@Junction(ImageTagCrossRef)`.

- [ ] **Step 1: RED** — DaoTest (instrumented, in-memory DB per test): "insert appends position via maxPosition+1"; "observeAll emits in position order"; "search filters by name substring"; "byTag returns only tagged images in position order"; "updatePositions makes positions gap-free after moving id 3 to front"; "deleteByIds cascades image_tags rows"; "tag rename propagates to byTag"; "tag delete cascades junction rows". Write assertions against the signatures above; `./gradlew :app:connectedDebugAndroidTest`; Expected: FAIL (compile).
- [ ] **Step 2: Implement** entities/DAOs/database per Interfaces; KSP wiring; `room.schema.location` → `app/schemas/`.
- [ ] **Step 3: GREEN** — re-run connected tests; Expected: PASS 8/8. Verify `app/schemas/.../1.json` exists (schema v1 export = §12 criterion).
- [ ] **Step 4: Commit** — `feat(app): add Room schema v1 with images, tags, and junction DAOs`.

---

### Task 4: Storage + repository + LocalLibrarySource (Phase 2)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/data/ImageStorage.kt`, `LibraryRepository.kt`, `source/LocalLibrarySource.kt`
- Test: `app/src/androidTest/kotlin/app/reactum/data/RepositoryTest.kt`, `source/LocalLibrarySourceTest.kt`

**Interfaces:**
- Consumes: Task 3 DAOs; Task 2 contract.
- Produces: `class ImageStorage(context)`: `suspend fun copyIn(uri: Uri): StoredImage` — streams bytes into `filesDir/images/<uuid>.<ext>` (ext from mimeType), reads `sizeBytes`, dimensions via `ImageDecoder` (API 31+ path); `data class StoredImage(relPath: String, mimeType: String, widthPx: Int?, heightPx: Int?, sizeBytes: Long)`; `suspend fun delete(relPath: String)`. `class LibraryRepository(context, storage, imageDao, tagDao)`: `suspend fun import(uris: List<Uri>, nameFor: (Uri)->String? = {null}): List<Long>` (position = maxPosition+1 incrementing; name = provided or original filename), `rename(id, name)`, `setTags(id, tags: List<String>)` (creates missing tags), `delete(ids: List<Long>)` (DB + storage files), `reorder(orderedIds: List<Long>)` (gap-free renumber), `observeLibrary(): Flow<List<ImageEntityWithTags>>`, `search(q)`, `byTag(tag)`, `observeTags()`, `renameTag`, `deleteTag`. `class LocalLibrarySource(context) : ImageSource` — `sourceId = "local"`; `query(q)` → repository (tags AND → single-tag for v1: first tag; nameContains → search; limit applied); `resolve(refId)` → `ImagePayload(refId, mimeType)`; `fun fileUri(id: Long): Uri = Uri.parse("content://com.reactum.library/images/$id/file")`.

- [ ] **Step 1: RED** — RepositoryTest (instrumented, in-memory DB + temp filesDir): "import copies bytes and inserts row with position after max"; "import assigns sequential positions for a multi-Uri list"; "delete removes DB rows and files"; "reorder persists gap-free positions"; "setTags creates tags on the fly". LocalLibrarySourceTest: "query maps entity to ImageMeta with sourceId local and refId as id string"; "resolve returns payload with row mimeType"; "query applies limit". Run connected; Expected: FAIL.
- [ ] **Step 2: Implement** per signatures.
- [ ] **Step 3: GREEN** — connected tests PASS; `./gradlew build` green.
- [ ] **Step 4: Commit** — `feat(app): add image storage, library repository, and LocalLibrarySource adapter`.

---

### Task 5: App skeleton — Koin, MainActivity, navigation, DataStore settings, theme (Phase 3)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/ReactumApp.kt` (Application, Koin start), `MainActivity.kt`, `ui/nav/ReactumNav.kt`, `ui/library/LibraryScreen.kt` (placeholder route target), `ui/settings/SettingsScreen.kt` (placeholder), `data/prefs/SettingsRepository.kt`, `di/AppModules.kt`, `res/values/strings.xml`, theme in `ui/theme/Theme.kt`
- Modify: `app/src/main/AndroidManifest.xml` (application name, MainActivity launcher), `app/build.gradle.kts` (nav-compose already in Task 1)
- Test: `app/src/androidTest/kotlin/app/reactum/ui/NavigationTest.kt`, `data/prefs/SettingsRepositoryTest.kt`

**Interfaces:**
- Consumes: Tasks 1–4.
- Produces: `SettingsRepository` (DataStore Preferences 1.3.0): `val settings: Flow<AppSettings>`, `suspend fun setTheme(t: ThemeMode)`, `setShareInMode(m: ShareInMode)`, `setPreviewExpanded(b: Boolean)`; `enum class ThemeMode { SYSTEM, LIGHT, DARK }`; `enum class ShareInMode { QUICK, REVIEW }`; `data class AppSettings(theme: ThemeMode = SYSTEM, shareInMode: ShareInMode = QUICK, previewExpanded: Boolean = false)`. Nav routes: `"library"`, `"settings"`. `Theme.kt`: `ReactumTheme(themeMode)` using `dynamicColorScheme()` + `darkTheme = when(themeMode)`. Koin modules: `dbModule` (LibraryDatabase, DAOs), `repoModule` (ImageStorage, LibraryRepository, LocalLibrarySource, SettingsRepository), `vmModule`.

- [ ] **Step 1: RED** — SettingsRepositoryTest (instrumented): "default settings are SYSTEM/QUICK/collapsed"; "setTheme persists across repository recreation". NavigationTest (Compose ui-test): "library screen shows at start"; "gear navigates to settings and back". Run; Expected: FAIL.
- [ ] **Step 2: Implement** skeleton per signatures; MainActivity hosts NavHost; LibraryScreen placeholder (will be Task 7); gear icon → settings route only (no bottom nav, §9).
- [ ] **Step 3: GREEN** — tests PASS; build green.
- [ ] **Step 4: Commit** — `feat(app): add app skeleton with navigation, Koin, DataStore settings, dynamic theme`.

---

### Task 6: `:picker-ui` shared panel (Phase 3, consumed by Tasks 13 & 16+)

**Files:**
- Create: `picker-ui/src/main/kotlin/app/reactum/pickerui/PickerPanel.kt` (replace marker), `TagChipRow.kt`, `ImageGrid.kt`
- Modify: `picker-ui/build.gradle.kts` (coil-compose, compose ui-tooling test dep)
- Test: `picker-ui/src/androidTest/kotlin/app/reactum/pickerui/PickerPanelTest.kt`

**Interfaces:**
- Consumes: Task 2 models; coil-compose.
- Produces (§6): `@Composable fun PickerPanel(images: List<ImageMeta>, tags: List<String>, activeTag: String?, enabled: Boolean, disabledMessage: String, onTagSelected: (String?) -> Unit, onImageTap: (ImageMeta) -> Unit, modifier: Modifier = Modifier)` — chip row (FilterChip per tag + "All") over `LazyVerticalGrid` (Coil `AsyncImage`, cells square, contentDescription = name; animated formats render natively via ImageDecoder path — no extra artifact), empty-state message; `enabled=false` → grid grayed + non-tappable, `disabledMessage` shown ("Images can't be inserted here" passed by caller). Grid order = list order (caller passes position-ASC).

- [ ] **Step 1: RED** — PickerPanelTest (Compose ui-test with fake `ImageMeta` lists): "renders one cell per image"; "tapping a cell invokes onImageTap with that meta"; "selecting a tag chip invokes onTagSelected(tag)"; "All chip invokes onTagSelected(null)"; "enabled=false shows disabledMessage and cells do not invoke onImageTap". Run; Expected: FAIL.
- [ ] **Step 2: Implement** per signature.
- [ ] **Step 3: GREEN** — PASS 5/5; build green.
- [ ] **Step 4: Commit** — `feat(picker-ui): implement shared tag-chip and image-grid panel`.

---

### Task 7: Library screen — grid, search, tag filter, FAB, empty state (Phase 3)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/ui/library/LibraryViewModel.kt`, rewrite `LibraryScreen.kt`
- Test: `app/src/androidTest/kotlin/app/reactum/ui/library/LibraryScreenTest.kt`

**Interfaces:**
- Consumes: Task 4 repository, Task 6 panel concepts (library grid is its own management grid, not PickerPanel), Task 5 nav.
- Produces: `LibraryViewModel`: `val state: StateFlow<LibraryUiState>`; `data class LibraryUiState(images: List<ImageEntityWithTags>, tags: List<String>, activeTag: String?, query: String, multiSelect: Boolean = false, selectedIds: Set<Long> = emptySet(), loading: Boolean)`; `onSearch(q)`, `onTagSelected(tag: String?)`, `onImageTap(id)`, `enterMultiSelect()`, `toggleSelection(id)`, `exitMultiSelect()`. Screen: LazyVerticalGrid (Coil, position ASC), search field (debounced 300ms), tag chip row mirroring keyboard (§6/§9), extended FAB "Import" (pipeline wired in Task 8 — button present, click launches picker intent), empty state: "Enable Reactum keyboard" (opens `Settings.ACTION_INPUT_METHOD_SETTINGS`) + "Import images".

- [ ] **Step 1: RED** — LibraryScreenTest (Compose ui-test, seeded in-memory DB via Koin override): "grid shows images in position order"; "typing search filters by name"; "selecting tag filters to tagged images in position order"; "empty library shows enable-keyboard and import buttons"; "FAB click fires ACTION_PICK_IMAGES intent" (intent capture via test hook). Run; Expected: FAIL.
- [ ] **Step 2: Implement** per signature.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(app): add library screen with grid, search, tag filter, FAB, and empty state`.

---

### Task 8: Import pipeline — photo picker + share-receive (Phase 3)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/data/import/ImageImporter.kt`, `ui/import/ImportDialog.kt` (review mode), `ShareReceiveActivity.kt`
- Modify: `app/src/main/AndroidManifest.xml` (ShareReceiveActivity: `SEND` + `image/*` intent filter, exported), `LibraryViewModel` (picker result handling), `strings.xml`
- Test: `app/src/androidTest/kotlin/app/reactum/data/import/ImageImporterTest.kt`, `ui/import/ShareReceiveTest.kt`

**Interfaces:**
- Consumes: Task 4 `LibraryRepository.import`, `ImageStorage`.
- Produces: `class ImageImporter(repository)`: `suspend fun importFrom(uris: List<Uri>, mode: ShareInMode, nameOverride: String? = null)` — QUICK: immediate, name = original filename (picker) or `yyyy-MM-dd HH-mm-ss` (share-receive quick); REVIEW: caller shows ImportDialog (name + tags) before calling with nameOverride/tags. Picker: `ActivityResultContracts.OpenMultipleDocuments`-style via `ACTION_PICK_IMAGES` (MIME `image/*`, multiple). Share-receive: read `Intent.EXTRA_STREAM` (single URI), mode from SettingsRepository; accepted formats JPEG/PNG/WebP/GIF/HEIC — videos excluded by `image/*` filter semantics (§9).

- [ ] **Step 1: RED** — ImageImporterTest (instrumented, fake content URIs over temp files): "quick import copies bytes and inserts with original-filename name"; "share-receive quick import uses date-based name"; "review import applies nameOverride and tags"; "importing 3 URIs appends sequential positions". ShareReceiveTest: "SEND image/* intent lands in ShareReceiveActivity and imports per mode setting". Run; Expected: FAIL.
- [ ] **Step 2: Implement** per signature.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(app): add photo-picker and share-receive import pipelines`.

---

### Task 9: Edit sheet + tag manager (Phase 3)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/ui/library/EditSheet.kt`, `ui/tags/TagManagerScreen.kt` (+ nav route `"tags"`, gear-adjacent entry from library tag row)
- Modify: `LibraryViewModel`/`LibraryScreen` (tap → bottom sheet)
- Test: `app/src/androidTest/kotlin/app/reactum/ui/library/EditSheetTest.kt`, `ui/tags/TagManagerTest.kt`

**Interfaces:**
- Consumes: Task 4 `rename`, `setTags`, `delete`, `renameTag`, `deleteTag`, `observeTags`.
- Produces: `EditSheet(imageId)`: rename field (persists on confirm), tag toggle chips (existing tags + "create" inline), delete button (DB + file via repository). `TagManagerScreen`: list of tags, inline rename, delete (cascade junction rows).

- [ ] **Step 1: RED** — EditSheetTest: "tap image opens sheet with current name"; "rename persists to repository"; "toggling a tag updates image tags"; "creating a new tag from the sheet attaches it"; "delete removes the image". TagManagerTest: "rename updates all images' chip labels"; "delete removes tag everywhere". Run; Expected: FAIL.
- [ ] **Step 2: Implement**.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(app): add edit sheet and tag manager`.

---

### Task 10: Drag-reorder (Phase 3)

**Files:**
- Modify: `LibraryScreen.kt`/`LibraryViewModel` (reorderable integration), repository `reorder` (Task 4)
- Test: extend `LibraryScreenTest.kt` or new `ReorderTest.kt`

**Interfaces:**
- Consumes: `sh.calvin.reorderable` 3.1.0 (`rememberDraggableContainer`, `dragHandle`), Task 4 `reorder(orderedIds)`.
- Produces: drag handle per cell; on drop, ViewModel computes the new id order and calls `reorder`; persistence verified across DB reload. ONE global order; tag views reuse it (§5/§9).

- [ ] **Step 1: RED** — "moving item to front renumbers positions gap-free and persists" (repository-level test with real order list); "UI exposes drag handles on every cell". Run; Expected: FAIL.
- [ ] **Step 2: Implement**.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(app): add drag-reorder with gap-free position persistence`.

---

### Task 11: Bulk delete (Phase 3)

**Files:**
- Modify: `LibraryScreen.kt`/`LibraryViewModel` (multi-select mode + delete action bar)
- Test: extend `LibraryScreenTest.kt`

**Interfaces:**
- Consumes: Task 4 `delete(ids)`; Task 7 `multiSelect`/`selectedIds` state.
- Produces: multi-select entry (long-press), selection toolbar with count + delete; delete removes DB rows + files for all selected; exits multi-select. v1 scope: DELETE only (§9).

- [ ] **Step 1: RED** — "long-press enters multi-select"; "selecting two and deleting removes both rows and files"; "bulk delete exits selection mode". Run; Expected: FAIL.
- [ ] **Step 2: Implement**.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(app): add multi-select bulk delete`.

---

### Task 12: Settings screen (Phase 3)

**Files:**
- Rewrite: `app/src/main/kotlin/app/reactum/ui/settings/SettingsScreen.kt` (+ `SettingsViewModel.kt`)
- Test: `app/src/androidTest/kotlin/app/reactum/ui/settings/SettingsScreenTest.kt`

**Interfaces:**
- Consumes: Task 5 `SettingsRepository`/`AppSettings`.
- Produces (§9): theme selector (System/Light/Dark) → live `ReactumTheme`; share-in mode (Quick/Review); "Enable keyboard" shortcut → `ACTION_INPUT_METHOD_SETTINGS`; about/version (BuildConfig). No preview control here (§9) — superseded 2026-12-27: the Settings screen now hosts the shared preview drawer (live updates from its controls).

- [ ] **Step 1: RED** — "changing theme persists to DataStore and reflects in composition"; "share-in mode round-trips"; "enable-keyboard row fires the settings intent". Run; Expected: FAIL.
- [ ] **Step 2: Implement**.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(app): add settings screen with theme, share-in mode, and keyboard shortcut`.

---

### Task 13: Preview panel + bottom handle bar (Phase 3)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/ui/preview/PreviewPanel.kt`, `ui/preview/HandleBar.kt`
- Modify: `LibraryScreen.kt` (handle bar strip, panel host), nav/back handling
- Test: `app/src/androidTest/kotlin/app/reactum/ui/preview/PreviewPanelTest.kt`

**Interfaces:**
- Consumes: Task 6 `PickerPanel`, Task 4 `LocalLibrarySource` (in-process DAO-backed per design call 2), Task 5 `previewExpanded` persistence.
- Produces (§9): handle bar = slim persistent bottom strip (~24–32dp): grab handle + keyboard icon + "Preview keyboard"; tap expands panel to keyboard height; drag-down/chevron/Back collapses BEFORE exiting library (overlay back handling); state persists in DataStore (process-death restore = Review Focus 5); panel renders real PickerPanel fed by `LocalLibrarySource.query(SourceQuery())` (position ASC) with tap → no-op in preview (or toast); landscape: panel may collapse to toggle-only, handle bar stays reachable.

- [ ] **Step 1: RED** — "handle bar visible when collapsed"; "tap expands panel rendering real library images"; "Back collapses panel before exiting screen"; "expanded state survives activity recreation". Run; Expected: FAIL.
- [ ] **Step 2: Implement**.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(app): add preview panel with persistent bottom handle bar`.

---

### Task 14: ContentProvider (Phase 4)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/provider/LibraryProvider.kt`, `app/reactum/provider/LibraryContract.kt` (URIs + column names)
- Modify: `app/src/main/AndroidManifest.xml` (provider: authority `com.reactum.library`, `permission=ACCESS_LIBRARY`, `exported=true`, `grantUriPermissions=true`)
- Test: `app/src/androidTest/kotlin/app/reactum/provider/ProviderContractTest.kt`

**Interfaces:**
- Consumes: Tasks 3–4 (DAOs, storage files).
- Produces (§4): `LibraryContract`: `AUTHORITY="com.reactum.library"`, matcher paths `/images`, `/images/#`, `/images/#/file`; columns `_ID`, `name`, `mime_type`, `tags` (group_concat), `position`, `width_px`, `height_px`. `query` on `/images`: cursor batching (chunked projection read, `limit` honored from query arg when present); `/images/<id>`: single row; `open` on file URI: `ParcelFileDescriptor.open(File(filesDir/images/relPath))` with type = row mimeType.

- [ ] **Step 1: RED** — ProviderContractTest (instrumented, `context.contentResolver` against seeded provider): "metadata query returns rows in position order with concatenated tags"; "limit is honored"; "single-row fetch returns one row"; "open file URI returns bytes matching stored file with row mimeType"; "batching: 500 seeded rows query without exceeding chunk size" (assert via cursor count + no OOM). Run; Expected: FAIL.
- [ ] **Step 2: Implement**.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(app): add signature-guarded library ContentProvider`.

---

### Task 15: Keyboard-side probe + denial evidence (Phase 4)

**Files:**
- Create: `keyboard/src/androidTest/kotlin/app/reactum/keyboard/ProviderProbeTest.kt`
- Modify: `keyboard/build.gradle.kts` (androidTest deps: androidx.test junit/runner/kotlinx-coroutines-test)

**Interfaces:**
- Consumes: Task 14 provider; same debug signing key (design call 1: static gate done in Task 1; this is the runtime gate).
- Produces: instrumentation test running as the keyboard package (holds ACCESS_LIBRARY via signature match): queries `content://com.reactum.library/images`, asserts non-empty cursor with expected columns; DB seeded by the `:app` SeedTest (Step 1) — reproducible, no adb seeding.

- [ ] **Step 1: Seed** — add a `SeedTest` to `:app` androidTest inserting 3 rows via `LibraryRepository` (instrumented, real DB); run `./gradlew :app:connectedDebugAndroidTest --tests "*SeedTest*"` BEFORE the probe. (`adb content insert` cannot seed: the shell uid holds no signature permission — design call 6.)
- [ ] **Step 2: RED→GREEN** — probe test passes when both APKs installed with shared debug key: `./gradlew :keyboard:assembleDebug :keyboard:connectedDebugAndroidTest`; Expected: PASS (cursor non-empty, columns as Task 14 contract).
- [ ] **Step 3: Denial evidence** — `adb shell content query --uri content://com.reactum.library/images` (shell uid holds no signature permission); Expected: SecurityException/denial logged; capture output into ledger.
- [ ] **Step 4: Commit** — `test(keyboard): add provider probe instrumentation test`.

---

### Task 16: IME skeleton (Phase 5)

**Files:**
- Create: `keyboard/src/main/kotlin/app/reactum/keyboard/ReactumKeyboardService.kt`, `keyboard/src/main/res/xml/method.xml`, `keyboard/src/main/res/values/strings.xml`
- Modify: `keyboard/src/main/AndroidManifest.xml` (service: `.ReactumKeyboardService`, `BIND_INPUT_METHOD`, exported, intent-filter `android.view.InputMethod`, meta-data `android.view.im` → `@xml/method`)
- Test: `keyboard/src/androidTest/kotlin/app/reactum/keyboard/ServiceSmokeTest.kt`

**Interfaces:**
- Consumes: Tasks 1, 6.
- Produces (§8 lean path): `ReactumKeyboardService : InputMethodService`; `onCreateInputView(): View` returns a ComposeView hosting a skeleton (chip placeholder + grid placeholder) with NO provider/DB work; `method.xml`: `<input-method android:supportsSwitchingToNextInputMethod="true">` with one keyboard-mode subtype.

- [ ] **Step 1: RED** — ServiceSmokeTest (instrumented): "service binds and onCreateInputView returns a non-null view under 500ms" (timing assertion = lean path); Expected: FAIL.
- [ ] **Step 2: Implement**; enable for manual runs: `adb shell ime enable app.reactum.keyboard/app.reactum.keyboard.ReactumKeyboardService`.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(keyboard): add IME service skeleton with lean initial view`.

---

### Task 17: Provider client + grid cache + lifecycle (Phase 5)

**Files:**
- Create: `keyboard/src/main/kotlin/app/reactum/keyboard/LibraryClient.kt`, `keyboard/src/main/kotlin/app/reactum/keyboard/GridCache.kt`
- Test: `keyboard/src/androidTest/kotlin/app/reactum/keyboard/LibraryClientTest.kt`, `GridCacheTest.kt` (JVM via Robolectric-free pure logic where possible; provider-backed parts instrumented)

**Interfaces:**
- Consumes: Task 14 provider; Task 2 models.
- Produces (§8): `LibraryClient(context)`: `suspend fun query(tag: String?, limit: Int = 200): List<ImageMeta>` (ContentResolver → cursor → ImageMeta; `fileUri(id)` = `content://com.reactum.library/images/<id>/file` string mapping only); `GridCache`: in-memory `List<ImageMeta>` + tags, loaded lazily on first panel show, reused on subsequent shows, evicted on hide (with delayed release after a few seconds hidden); Coil memory-cache clear/trim on eviction.

- [ ] **Step 1: RED** — LibraryClientTest (instrumented against seeded provider): "query returns metas in position order"; "query with tag filters"; "limit honored". GridCacheTest: "first show loads, second show hits cache (no second provider call — counter)"; "hide evicts payload". Run; Expected: FAIL.
- [ ] **Step 2: Implement**.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(keyboard): add provider client, lazy grid cache, and hide eviction`.

---

### Task 18: Insertion logic + field classification (Phase 5)

**Files:**
- Create: `keyboard/src/main/kotlin/app/reactum/keyboard/InsertionController.kt`, `keyboard/src/main/kotlin/app/reactum/keyboard/FieldState.kt`
- Test: `core/src/test/kotlin/app/reactum/core/MimeAcceptanceTest.kt` (extend Task 2 suite only if gaps), `keyboard/src/androidTest/kotlin/app/reactum/keyboard/InsertionControllerTest.kt`, `keyboard/src/androidTest/kotlin/app/reactum/keyboard/FieldStateTest.kt`

**Interfaces:**
- Consumes: Task 2 `FieldAcceptance`/`mimeAcceptsImages`; Task 17 `fileUri`.
- Produces (§7 exact): `FieldState`: `sealed interface { data object AcceptsImages; data object ClipboardFallback; data object Disabled }` + `fun fieldState(contentMimeTypes: List<String>, inputType: Int): FieldState` — hostile inputTypes (`TYPE_TEXT_VARIATION_PASSWORD`, `TYPE_WEB_PASSWORD`, `TYPE_NUMBER`, `TYPE_NUMBER_VARIATION_PASSWORD`, `TYPE_PHONE`) → Disabled; `mimeAcceptsImages` Accepts → AcceptsImages; else ClipboardFallback. `InsertionController`: `suspend fun commit(ic: InputConnection, editorInfo: EditorInfo, uri: Uri, name: String, mime: String): InsertResult` — primary: `InputConnectionCompat.commitContent(ic, editorInfo, InputContentInfoCompat(uri, ClipDescription(name, arrayOf(mime)), null), INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)`; returns false → fallback: `ClipboardManager.setPrimaryClip(ClipData.newUri(...))` + prompt "Image copied — long-press the field and tap Paste."; clipboard rejected → "This field doesn't accept images."; `sealed interface InsertResult { Committed; CopiedWithPrompt; Rejected }`.

- [ ] **Step 1: RED** — FieldStateTest: "password inputType is Disabled"; "number inputType is Disabled"; "image/* contentMimeTypes is AcceptsImages"; "empty mimes is ClipboardFallback". InsertionControllerTest (instrumented against a test field hook): "commitContent success returns Committed"; "commitContent false falls through to clipboard with prompt"; "clipboard rejection returns Rejected". Run; Expected: FAIL.
- [ ] **Step 2: Implement** per signature.
- [ ] **Step 3: GREEN** — PASS; build green.
- [ ] **Step 4: Commit** — `feat(keyboard): add insertion controller with commitContent primary and clipboard fallback`.

---

### Task 19: Keyboard panel integration + action row + smoke (Phase 5)

**Files:**
- Modify: `ReactumKeyboardService.kt` (host `PickerPanel` in ComposeView, wire GridCache/LibraryClient/InsertionController), `keyboard/src/main/kotlin/app/reactum/keyboard/ActionRow.kt`
- Test: manual emulator smoke + `keyboard/src/androidTest/.../KeyboardSmokeTest.kt` where automatable

**Interfaces:**
- Consumes: Tasks 6, 16–18.
- Produces (§6): chips + grid rendered from cache; tap → InsertionController (Disabled → no insertion, grid disabled state); action row: backspace (`InputConnection.deleteSurroundingText`), "open companion app" (explicit intent to `:app` MainActivity), previous-keyboard (`switchToNextInputMethod(false)`); empty state message + Open app.

- [ ] **Step 1: Automatable** — FieldState-driven disabled rendering: Compose/instrumentation assertion that Disabled state shows "Images can't be inserted here" and cells don't fire insertion.
- [ ] **Step 2: Device smoke (§12 exit)** — enable + set IME on emulator-5554; test fields come from a debug harness (EditText activities in the `:keyboard` androidTest APK with configurable `contentMimeTypes`/`inputType`, or any real image-accepting field): image-accepting field → image inserts (primary path); plain text field → fallback prompt appears; password field → disabled grid + message. Capture screenshots/logs into ledger.
- [ ] **Step 3: GREEN** — build green; smoke evidence recorded.
- [ ] **Step 4: Commit** — `feat(keyboard): wire picker panel, insertion, and action row into the IME`.

---

### Task 20: Cold-start optimization + measurement (Phase 6)

**Files:**
- Modify: `ReactumKeyboardService.kt`, `GridCache.kt` (§8: cache views across invocations, delayed hide release, first-frame-only prefetch)
- Test: ledger-measured (manual): `adb shell am start- service` timing + logcat first-frame timestamps

**Interfaces:**
- Consumes: Tasks 16–19.
- Produces (§8 + §12): initial view cheap (Task 16 holds); provider query + Coil warm only on first show; grid cache + views reused; hide evicts (delayed a few seconds); cold-start path measured (first frame without provider/DB wait) with numbers in ledger.

- [ ] **Step 1: Implement** view caching + delayed eviction.
- [ ] **Step 2: Measure** — cold IME invoke on emulator: logcat timestamps from `onCreateInputView` to first frame (invoke via `adb shell am start-service` or keyboard switch; no provider query on cold path); Expected: no provider query on cold path (log evidence); numbers into ledger.
- [ ] **Step 3: Commit** — `perf(keyboard): cache views, lazy-load grid, evict on hide`.

---

### Task 21: Theming verification + onboarding (Phase 6)

**Files:**
- Create: `app/src/main/kotlin/app/reactum/ui/onboarding/OnboardingScreen.kt` (+ nav route, first-run flag in SettingsRepository/DataStore)
- Modify: theme wiring verification

**Interfaces:**
- Consumes: Tasks 5, 12.
- Produces (§10/§12): onboarding = enable-keyboard CTA + import CTA, shown once; Material You dynamic color verified light/dark/system on emulator-5554 (screenshots into ledger); accent color deferred (IDEAS.md already covers).

- [ ] **Step 1: RED** — "onboarding shows on first run only"; "both CTAs fire correct intents". Run; Expected: FAIL.
- [ ] **Step 2: Implement**; **Step 3: manual theme verification** — light/dark/system screenshots; Expected: recorded.
- [ ] **Step 4: GREEN** — build green.
- [ ] **Step 5: Commit** — `feat(app): add onboarding and verify Material You theming`.

---

## Self-Review Notes (author)

- Spec coverage: §2/§3 (Tasks 1–2), §4 (14–15), §5 (3, 10), §6 (6, 16, 19), §7 (18–19), §8 (16–17, 20), §9 (5, 7–13), §10 (5, 21), §11 test kinds (all tasks), §12 exit criteria (task boundaries), §13 pins (Global Constraints), §14 risks R1–R7 (Tasks 14/17/18/20 + Review Focus).
- Gaps checked: multi-tag deferral already in IDEAS.md (no task); dedupe deferred (no task); videos excluded by MIME semantics (Task 8); HEIC accepted via `image/*` (Task 8).
- Type consistency: `ImageMeta`/`SourceQuery` signatures identical across Tasks 2/4/6/17; `LibraryRepository` method names consistent in Tasks 7–13.