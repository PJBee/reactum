# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Phase 7 — Companion app shell

## Goal

Set up the application class, navigation shell, manifest, and resource files.

## Steps

- [x] **Step 1 — `ReactumApplication.kt`** — extends `Application`. Lazy singletons: `database`, `imageRepository`, `imageFileStore`, `appPrefs`, `imageSourceRegistry`. `onCreate` registers `LocalLibrarySource(imageRepository, imageFileStore)`. Implements `SingletonImageLoader.Factory` — `newImageLoader(context)` uses `context.applicationContext` to avoid Activity leaks. Top-level `Context.imageRepository()` (and similar) extension functions use `application.applicationContext` to avoid memory leaks.
- [x] **Step 2 — `Routes.kt`** — `@Serializable` destinations: routes without args use `@Serializable object` (e.g. `Library`, `Tags`); routes with args use `@Serializable data class` (e.g. `Import(uris: List<String>)`, `ImageDetail(imageId: Long)`). `List<String>` works natively via built-in `NavType` (no custom `NavType` needed). `Settings` route uses `navDeepLink<Settings>(basePath = "...")` for the deep-link path used by IME's settings activity intent.
- [x] **Step 3 — `MainActivity.kt`** — `ComponentActivity`. `enableEdgeToEdge()` called in `onCreate()` before `setContent()`. `setContent { AppTheme { AppNavHost() } }`. Reads incoming `ACTION_SEND` / `ACTION_SEND_MULTIPLE` and navigates to `Import(uris)`. Honors deep-link to `Settings` from IME.
- [x] **Step 4 — `AppNavHost.kt`** — `NavHost(startDestination = Library)`, type-safe `composable<Library>{}` etc. Use `backStackEntry.toRoute<T>()` to extract route params from back stack entries in routes with args. Stub each as `Text("TODO")`; replaced in Phase 8.
- [x] **Step 5 — `res/values/strings.xml`** — `app_name = "Reactum"` plus shared strings (empty-state messages, button labels, IME-settings instructions).
- [x] **Step 6 — `res/values/themes.xml`** — `Theme.Reactum` extending `Theme.Material3.DayNight.NoActionBar` (Compose drives real theming; this is OS-side window background).
- [x] **Step 7 — `res/xml/file_paths.xml`** — `<paths><files-path name="images" path="images/"/></paths>`.
- [x] **Step 8 — Edit `app/src/main/AndroidManifest.xml`** — `android:name=".ReactumApplication"`, `android:theme="@style/Theme.Reactum"`. Add `<activity android:name=".ui.MainActivity">` with `LAUNCHER` filter and a second filter for `ACTION_SEND` / `ACTION_SEND_MULTIPLE` with `mimeType="image/*"`. Add `<provider androidx.core.content.FileProvider android:authorities="${applicationId}.fileprovider" android:exported="false" android:grantUriPermissions="true">` referencing `@xml/file_paths`. Authority convention: `${applicationId}.fileprovider` (avoids collisions).

## Dependencies

- Phase 4: `ImageRepository`, `ImageFileStore`, `AppPrefs`, `AppDatabase`
- Phase 5: `LocalLibrarySource`
- Phase 6: `AppTheme`, `ImageGridList`, `TagChipRow`, `ViewModeToggleIcon`
- Phase 2: module skeletons (`app/build.gradle.kts`, `AndroidManifest.xml`)
- Phase 0: `research/edge-to-edge.md`, `research/navigation-typesafe.md`, `research/fileprovider-and-commitcontent.md`
