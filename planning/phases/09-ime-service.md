# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Phase 9 — IME service

## Goal

Implement the Input Method Editor service with its picker UI, editor integration, and manifest registration.

## Steps

- [ ] **Step 1 — `res/xml/method.xml`** — `<input-method><subtype android:label="@string/app_name" android:imeSubtypeLocale="en_US" android:isAsciiCapable="false"/></input-method>`. `android:settingsActivity = ".ui.MainActivity"` (deep-links to `Settings` route via the `@Serializable` navigation system).
- [ ] **Step 2 — `ime/EditorInstance.kt`** — wraps `currentInputConnection` + `currentInputEditorInfo` (passed in). Methods: `supportsImageMime(mime: String): Boolean` via `EditorInfoCompat.getContentMimeTypes` + `ClipDescription.compareMimeTypes` (empty array means host doesn't support rich content insertion); `commitImage(uri: Uri, mime: String): Boolean` (check `getContentMimeTypes()` is non-empty before attempting `commitContent()`; `finishComposingText()`, build `InputContentInfoCompat` with `InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION` flag on API 25+; `InputConnectionCompat.commitContent(..., INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)`); `commitToClipboardFallback(uri, mime)`; `deleteBackward()`; `switchToPreviousIme()` via `InputMethodManager.switchToLastInputMethod`.
- [ ] **Step 3 — `ime/InputFeedbackController.kt`** — wraps `View.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)`. Single home for haptics.
- [ ] **Step 4 — `ime/PickerScreen.kt`** — composable (single-screen IME with no internal navigation). Reads `LocalImageRepository`, `LocalEditorInstance`. `BackHandler` to dismiss the IME cleanly on all Android versions (system predictive back gesture also dismisses automatically). State: `viewMode` from `appPrefs.library.viewMode`, `selectedTags` from `appPrefs.library.lastTagFilter` (initialized to `defaultTagId` once). Body: source-switcher row (auto-hides when `registry.sources.size == 1`), search field (only when active source has `Capability.SEARCH`), `TagChipRow` (only when `Capability.SHOW_TAG_FILTER`), `ImageGridList(viewMode, ..., onImageClick = ::onImageTap)` (no `onReorder`). Bottom toolbar: switch-IME, open-companion, `ViewModeToggleIcon`, backspace. Empty states per brainstorm. `onImageTap` launches a coroutine: `materialize` → `commitImage` → fallback to clipboard + Snackbar on `false`.
- [ ] **Step 5 — `ime/BackspaceButton.kt`** — `pointerInput` press detection: tap → `editor.deleteBackward()` + haptic; long-press → coroutine loop (initial 400 ms then ~50 ms) until release/cancel.
- [ ] **Step 6 — `ime/ImeRootView.kt`** — `class ImeRootView(context, repo, editor, feedback) : AbstractComposeView(context)`. Wires the `Local*` providers and renders `AppTheme { PickerScreen() }`.
- [ ] **Step 7 — `ime/ReactumImeService.kt`** — extends `LifecycleInputMethodService`. `onCreate`: `super.onCreate()`, `enableEdgeToEdge()` (backwards compatible to API 21; replaces `WindowCompat.setDecorFitsSystemWindows`). `onCreateInputView`: build `EditorInstance`, `InputFeedbackController`, instantiate `ImeRootView(this, imageRepository(), editor, feedback)`, call `installViewTreeOwners()` on it, return it. `onStartInputView` refreshes the editor instance; `onFinishInputView` releases.
- [ ] **Step 8 — Edit `app/src/main/AndroidManifest.xml`** — add `<service android:name=".ime.ReactumImeService" android:label="@string/app_name" android:permission="android.permission.BIND_INPUT_METHOD" android:exported="true"><intent-filter><action android:name="android.view.InputMethod"/></intent-filter><meta-data android:name="android.view.im" android:resource="@xml/method"/></service>`.

## Dependencies

- Phase 4: `ImageRepository`, `AppPrefs`
- Phase 5: `ImageSource`, `ImageSourceRegistry`, `Capability`
- Phase 6: `LifecycleInputMethodService`, `ImeComposeRoot`, `AppTheme`, `ImageGridList`, `TagChipRow`, `ViewModeToggleIcon`, `LocalImageRepository`, `LocalEditorInstance`, `LocalInputFeedbackController`
- Phase 7: `Settings` deep-link route, `app_name` string
- Phase 2: `app/build.gradle.kts`, `AndroidManifest.xml`
- Phase 0: `research/ime-best-practices.md`, `research/compose-in-ime.md`, `research/fileprovider-and-commitcontent.md`, `research/edge-to-edge.md`, `research/predictive-back.md`
