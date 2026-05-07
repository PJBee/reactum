# Phase 7 — Companion app shell

## Goal

Set up the application class, navigation shell, manifest, and resource files.

## Steps

- [ ] **Step 1 — `ReactumApplication.kt`** — extends `Application`. Lazy singletons: `database`, `imageRepository`, `imageFileStore`, `appPrefs`, `imageSourceRegistry`. `onCreate` registers `LocalLibrarySource(imageRepository, imageFileStore)`. Top-level `Context.imageRepository()` (and similar) extensions.
- [ ] **Step 2 — `Routes.kt`** — `@Serializable` destinations: `Library`, `Import(uris: List<String>)`, `ImageDetail(imageId: Long)`, `Tags`, `Settings`. `Settings` declares a deep-link path used by IME's settings activity intent.
- [ ] **Step 3 — `MainActivity.kt`** — `ComponentActivity`, `enableEdgeToEdge()`, `setContent { AppTheme { AppNavHost() } }`. Reads incoming `ACTION_SEND` / `ACTION_SEND_MULTIPLE` and navigates to `Import(uris)`. Honors deep-link to `Settings` from IME.
- [ ] **Step 4 — `AppNavHost.kt`** — `NavHost(startDestination = Library)`, type-safe `composable<Library>{}` etc. Stub each as `Text("TODO")`; replaced in Phase 8.
- [ ] **Step 5 — `res/values/strings.xml`** — `app_name = "Reactum"` plus shared strings (empty-state messages, button labels, IME-settings instructions).
- [ ] **Step 6 — `res/values/themes.xml`** — `Theme.Reactum` extending `Theme.Material3.DayNight.NoActionBar` (Compose drives real theming; this is OS-side window background).
- [ ] **Step 7 — `res/xml/file_paths.xml`** — `<paths><files-path name="images" path="images/"/></paths>`.
- [ ] **Step 8 — Edit `app/src/main/AndroidManifest.xml`** — `android:name=".ReactumApplication"`, `android:theme="@style/Theme.Reactum"`. Add `<activity android:name=".ui.MainActivity">` with `LAUNCHER` filter and a second filter for `ACTION_SEND` / `ACTION_SEND_MULTIPLE` with `mimeType="image/*"`. Add `<provider androidx.core.content.FileProvider authorities="app.pjb.reactum.fileprovider" exported="false" grantUriPermissions="true">` referencing `@xml/file_paths`.

## Dependencies

- Phase 4: `ImageRepository`, `ImageFileStore`, `AppPrefs`, `AppDatabase`
- Phase 5: `LocalLibrarySource`
- Phase 6: `AppTheme`, `ImageGridList`, `TagChipRow`, `ViewModeToggleIcon`
- Phase 2: module skeletons (`app/build.gradle.kts`, `AndroidManifest.xml`)
- Phase 0: `research/edge-to-edge.md`, `research/navigation-typesafe.md`, `research/fileprovider-and-commitcontent.md`
