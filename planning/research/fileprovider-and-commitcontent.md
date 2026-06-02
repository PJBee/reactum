# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# FileProvider & commitContent (Step 8)

## FileProvider Setup

- **AndroidManifest.xml** — declare the provider (must be `exported="false"` or crashes; set `grantUriPermissions="true"`):
  ```xml
  <provider
      android:name="androidx.core.content.FileProvider"
      android:authorities="${applicationId}.fileprovider"
      android:exported="false"
      android:grantUriPermissions="true">
      <meta-data
          android:name="android.support.FILE_PROVIDER_PATHS"
          android:resource="@xml/file_paths" />
  </provider>
  ```
- **res/xml/file_paths.xml** — define accessible paths:
  ```xml
  <paths>
      <files-path name="images" path="images/" />
      <!-- or cache-path, external-files-path, etc. -->
  </paths>
  ```
- FileProvider **cannot be exported** (`android:exported="true"` → crash on startup). It relies on `grantUriPermissions="true"` + `context.grantUriPermission()` or `Intent.addFlags(FLAG_GRANT_READ_URI_PERMISSION)`.
- Authority convention: `${applicationId}.fileprovider` (avoids collisions).

## InputConnection.commitContent() API

- **Host-side**: IMEs call `InputConnection.commitContent()` to push rich content (images, etc.) into the host app's text field.
- **IME-side** (the path relevant to our IME): use `InputConnectionCompat.commitContent()` (androidx) for backward compat:
  ```kotlin
  val inputContentInfo = InputContentInfoCompat(uri, clipDesc, null)
  val flags = if (Build.VERSION.SDK_INT >= 25) {
      InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
  } else { 0 }
  InputConnectionCompat.commitContent(inputConnection, editorInfo, inputContentInfo, flags, null)
  ```
- `EditorInfo` must declare supported MIME types via `EditorInfoCompat.setContentMimeTypes()` (set on the IME's `onCreateInputConnection()` return).
- Returns `true` if the host accepted the content; `false` if not supported or rejected.

## Temporary Read-Permission Grants

| Mechanism | When | Notes |
|---|---|---|
| `InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION` (flag=1) | API 25+ (Android 7.1+) | Host framework auto-grants read permission to the content URI. **Ignored on API ≤24.** |
| `context.grantUriPermission(targetPkg, uri, FLAG_GRANT_READ_URI_PERMISSION)` | All APIs | Manual grant; requires knowing the target package name. Permissions persist until revoked or device reboot. |
| `Intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)` | All APIs | Works when passing URI via Intent extras (ACTION_SEND, etc.). Android 5.0+ propagates flags to extras. |

- On API ≤24, you **must** manually call `grantUriPermission()` because the flag is ignored.
- The IME process and host app are **process-isolated** — the content URI crosses process boundaries, so permission grants are essential.

## Animated WebP / GIF MIME Types

| Format | MIME type | Gmail (Android app) | Messages (GMS) | WhatsApp | Slack |
|---|---|---|---|---|---|
| GIF | `image/gif` | Supported | Supported | Supported (converted to MP4 internally) | Supported (via Giphy) |
| Animated WebP | `image/webp` | **Partial** — converts animated WebP to JPEG in email; may display inline in compose but strips animation | Supported in chat | **No** — WhatsApp stickers use `image/webp` (static only, ≤100KB, 512×512); no animated sticker support via IME | **Partial** — supports static WebP; animated WebP support uncertain per Wikipedia |

- **WhatsApp sticker-specific**: WhatsApp uses `image/webp` for static stickers only (≤512×512, ≤100KB). Animated WebP stickers are **not** supported by WhatsApp's sticker system (per official docs). Some keyboard apps use a non-standard `image/webp.wasticker` MIME type for WhatsApp sticker integration, but this is undocumented and unreliable.
- **Gmail**: WebP is supported for inline display in web Gmail, but animated WebP is **converted to JPEG** (losing animation). For email attachments, WebP is not reliably rendered.
- **Slack**: Supports `image/gif` for animated GIFs (primarily via Giphy integration). Static WebP is supported; animated WebP support is uncertain.
- **Google Messages**: Generally supports `image/gif` and `image/webp` in chat contexts.

## Gotchas

- **IME ↔ host are cross-process**: The IME runs in its own process. `content://` URIs from FileProvider require explicit permission grants — they do not inherit the IME's file access.
- **`INPUT_CONTENT_GRANT_READ_URI_PERMISSION` lifecycle**: The grant is managed by the framework and is automatically revoked when the content is consumed or the session ends. On API ≤24, you must manage grants manually (and revoke with `revokeUriPermission()`).
- **`commitContent()` is async**: The host app may not consume the content immediately. The IME should not delete the underlying file until the host confirms consumption (or until a reasonable timeout).
- **Host must declare supported MIME types**: If the host's `EditorInfo` doesn't list `image/webp` or `image/gif` via `setContentMimeTypes()`, `commitContent()` returns `false`. Check via `EditorInfoCompat.getContentMimeTypes()`.
- **FileProvider paths are relative**: `<files-path>` maps to `context.filesDir`, `<cache-path>` to `context.cacheDir`, `<external-files-path>` to `context.getExternalFilesDir(null)`. Do not use absolute paths.
- **`EditorInfo` MIME type negotiation**: The IME must set `setContentMimeTypes()` on the `EditorInfo` it returns from `onCreateInputConnection()` to advertise what it can send. The host uses this to decide whether to wrap the InputConnection with `createWrapper()` for commit content handling.

## Sources

- [InputConnection | Android Developers](https://developer.android.com/reference/android/view/inputmethod/InputConnection)
- [Image keyboard support | Android Developers](https://developer.android.com/guide/topics/text/image-keyboard)
- [FileProvider | Android Developers](https://developer.android.com/reference/androidx/core/content/FileProvider)
- [InputConnectionCompat | androidx](https://androidx.de/androidx/core/view/inputmethod/InputConnectionCompat.html)
- [Granting Permissions on a Uri in an Intent Extra (CommonsWare)](https://commonsware.com/blog/2016/08/31/granting-permissions-uri-intent-extra.html)
- [How to Publish Files Via a content Uri (CommonsWare)](https://commonsware.com/blog/2016/03/16/how-publish-files-via-content-uri.html)
- [WebP FAQ | Google for Developers](https://developers.google.com/speed/webp/faq)
- [WebP - Wikipedia](https://en.wikipedia.org/wiki/WebP)
- [WebP Browser Support in 2026 (CleverUtils)](https://cleverutils.com/webp-to-jpg/browser-support)
- [Animated Images in 2025: WebP vs APNG vs GIF (WEBP to PNG)](https://webp-to-png.tools/blog/animated-images-in-2025-webp-vs-apng-vs-gif-real-world-use-cases/)
- [Can I email: WebP](https://www.caniemail.com/features/image-webp/)
- [Android - Checking commitContent image-keyboard support (Stack Overflow)](https://stackoverflow.com/questions/42653219/android-checking-commitcontent-image-keyboard-support)
- [How to send images in input connection (Stack Overflow)](https://stackoverflow.com/questions/33893926/how-to-send-the-images-in-input-connection-in-android)
