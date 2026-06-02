# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Step 3 — IME best practices

## InputMethodService lifecycle

### Key lifecycle methods

| Method | When called | Purpose |
|--------|-------------|---------|
| `onCreate()` | IME is first created | One-time setup; inflate UI, init components |
| `onBind(Intent)` | System binds IME service | Return `IInputMethod` binder; called once after `onCreate()` |
| `onInitializeInputView()` | First time input view needed | Initialize the soft keyboard UI |
| `onStartInputView(EditorInfo, boolean)` | User focuses an editable in an app | `restartInput()` is called before this; `EditorInfo` contains field info |
| `onFinishInput()` | User leaves the current editable | Clear state; **do not** destroy the input view |
| `onHiddenChanged(boolean)` | IME visibility changes (user switches IME) | `true` = hidden, `false` = shown |
| `onDestroy()` | IME is being destroyed | Clean up resources |

### Important notes

- `onStartInputView()` is called **after** `restartInput()` — the app signals it's ready to receive input.
- `onFinishInput()` does **not** mean the IME is hidden — it just means the user moved focus away from the current input field. The IME may still be visible.
- `onDisplaySoftKeyboard()` / `onHideSoftKeyboard()` are called when the user shows/hides the soft keyboard.
- The IME service runs in the **same process** as the host app only if declared with `android:process` in the manifest (default is the app's process for the IME's main process, but the IME itself runs in its **own process** declared in the manifest).

Sources: [InputMethodService docs](https://developer.android.com/reference/android/inputmethodservice/InputMethodService), FlorisBoard patterns

## InputConnection / InputContentInfoCompat

### InputConnection basics

The `InputConnection` is the bridge between the IME and the host app's text field.

```kotlin
// Start typing session
val ic = startInput() // Returns InputConnection, or null if input is not available

// Commit text
ic.commitText("hello", 1) // 1 = move cursor after committed text

// Replace existing text
ic.setComposingText("helxlo", 1)
ic.commitText("hello", 1)

// Delete text
ic.deleteSurroundingText(1, 0) // delete 1 char before cursor

// Send special keys
ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
```

### `commitContent()` for rich content insertion

`commitContent()` allows the IME to insert rich content (images, files) into the host app.

```kotlin
// From IME side:
val info = InputContentInfoCompat(uri, mimeType, metaInfo)
inputConnection.commitContent(
    info,
    InputConnectionCompat.CONTENT_MIME_TYPE_IMAGE,
    null
)
```

### `InputContentInfoCompat` fields

| Field | Type | Description |
|-------|------|-------------|
| `uri` | `Uri` | Content URI pointing to the data |
| `mimeType` | `String` | MIME type of the content |
| `linkUri` | `Uri?` | Optional link associated with the content |
| `metaInfo` | `Bundle?` | Optional metadata |

### `EditorInfoCompat.getContentMimeTypes()`

Returns the MIME types the host app accepts for content insertion:

```kotlin
val mimeTypes = editorInfo.contentMimeTypes
// e.g., ["image/png", "image/jpeg", "image/gif"]
// Empty array = no content insertion supported by the app
```

### `commitContent` flag semantics

- `CONTENT_MIME_TYPE_IMAGE` — host app accepts image content via `commitContent()`
- `CONTENT_MIME_TYPE_AUDIO` — host app accepts audio content
- `CONTENT_MIME_TYPE_VIDEO` — host app accepts video content
- `CONTENT_INTENT_SENDER` — host app wants an `IntentSender` for content

The IME should check `editorInfo.contentMimeTypes` to determine what content types the host app supports before calling `commitContent()`.

### URI permission grants

When the IME provides a content URI via `commitContent()`, the host app gets read access automatically. When the IME **consumes** content from the host app (e.g., image paste), the IME must request read permission:

```kotlin
// Host app grants URI permission when calling commitContent()
// IME receives it via onInputConnectionChanged()
// IME can then use contentResolver.openInputStream(uri)

// For IME-initiated sharing back to app:
contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
```

`INPUT_CONTENT_GRANT_READ_URI_PERMISSION` — the system automatically grants this when the host app calls `commitContent()`.

### `EditorInfo` fields relevant to IMEs

| Field | Type | Purpose |
|-------|------|---------|
| `imeOptions` | `int` | IME action flags (IME_ACTION_SEND, IME_FLAG_NO_EXTRACT_UI, etc.) |
| `inputType` | `int` | Type of input (TYPE_CLASS_TEXT, TYPE_TEXT_VARIATION_PASSWORD, etc.) |
| `actionId` | `int` | ID of the IME action (from `imeOptions`) |
| `actionLabel` | `CharSequence?` | Custom label for the IME action button |
| `initialSelStart` | `int` | Initial cursor position |
| `initialSelEnd` | `int` | Initial selection end |
| `hintText` | `CharSequence?` | Placeholder text |
| `packageName` | `String?` | Package of the host app |
| `contentMimeTypes` | `String[]` | MIME types accepted for content insertion |

Sources: [InputConnection API](https://developer.android.com/reference/android/view/inputmethod/InputConnection), [EditorInfo API](https://developer.android.com/reference/android/view/inputmethod/EditorInfo)

## Edge-to-edge in IMEs

- IME windows are subject to edge-to-edge enforcement when the **host app** targets API 35+.
- The IME should handle `WindowInsets.ime` to properly position its UI above the system IME (when nested) or alongside other system UI.
- Use `WindowInsetsController` to manage system bar visibility in IME windows.
- IME composables should use `Modifier.imePadding()` and `WindowInsets.ime` for proper inset handling.
- The IME's input method window is a **subtree** of the host app's window, so edge-to-edge from the host app propagates.

Sources: [Edge-to-edge Compose](https://developer.android.com/develop/ui/compose/layouts/insets), [Edge-to-edge Views](https://developer.android.com/develop/ui/views/layout/edge-to-edge)

## Predictive back in IMEs

- **Android 15**: Predictive back animations enabled for apps that opted in (dev option removed).
- **Android 16**: Predictive back system animations **default** for apps targeting API 36+. `onBackPressed` not called unless migrated or opted out.
- IMEs are **host app windows** (subtree), so predictive back behavior is inherited from the host app's configuration.
- For IME-specific back handling: use `BackHandler` in Compose IME UI or `OnBackPressedCallback` in Views.
- IME should not independently handle predictive back — it should delegate to the host app's back stack.
- If the IME has its own navigation (e.g., settings screen), use `BackHandler` with `enabled` state to control when back is consumed.

Sources: [Predictive back gesture](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture), [behavior-changes-16](https://developer.android.com/about/versions/16/behavior-changes-16)

## IME visibility APIs

| API | Purpose |
|-----|---------|
| `InputMethodManager.showInputMethodPicker()` | Show system IME picker |
| `InputMethodManager.toggleSoftInput()` | Toggle soft keyboard visibility |
| `InputMethodManager.isActive(View)` | Check if IME is active for a view |
| `InputMethodService.showSoftInput()` | Show IME window from within IME |
| `InputMethodService.hideSoftInput()` | Hide IME window from within IME |
| `WindowInsetsController.hide(Type.ime())` | Hide IME insets (Compose) |
| `WindowInsetsController.show(Type.ime())` | Show IME insets |

## Key gotchas

1. **`onFinishInput()` is not `onDestroy()`** — the IME must keep its UI state between `onStartInputView()`/`onFinishInput()` cycles.
2. **`EditorInfo` can change mid-session** — host apps may call `updateEditorInfo()` if field properties change.
3. **`commitContent()` requires API 24+** — use `InputConnectionCompat` for backward compatibility.
4. **IME runs in its own process** — the IME process is separate from the host app process (unless explicitly configured otherwise). This means `Application` context is different.
5. **`INPUT_CONTENT_GRANT_READ_URI_PERMISSION`** is automatic — the IME does not need to manually grant read permission when committing content to the host.
6. **MIME type detection** — always check `editorInfo.contentMimeTypes` before attempting content insertion; an empty array means the host does not support rich content insertion.
7. **Predictive back delegation** — IMEs should not intercept back gestures for the host app; they should only handle back within their own UI hierarchy.
