# Photo Picker and Share — Research Notes

## 1. `ActivityResultContracts.PickVisualMedia` / `PickMultipleVisualMedia`

- `PickVisualMedia` — single-item selection, returns `Uri?` (or `null`). Added in `androidx.activity:activity` 1.6.0.
  - Input: `PickVisualMediaRequest` built via `PickVisualMediaRequest.Builder().setMediaType(...)`.
  - Media type options: `ImageAndVideo`, `ImageOnly`, `VideoOnly`, `SingleMimeType("image/gif")`.
  - Compose integration: `rememberLauncherForActivityResult(PickVisualMedia()) { uri -> ... }`.
- `PickMultipleVisualMedia(maxItems: Int)` — multi-item selection, returns `List<Uri>`.
  - `maxItems` defaults to 1 if omitted; platform caps via `MediaStore.getPickImagesMaxLimit()`.
  - Compose: `rememberLauncherForActivityResult(PickMultipleVisualMedia(5)) { uris -> ... }`.
- `parseResult()` converts `Activity.onActivityResult` data to output type.
- `getSynchronousResult()` — optional optimization to provide result without starting activity.
- `PickVisualMediaRequest.Builder` (since 1.11.0-alpha): supports `setMaxItems()`, `isOrderedSelection` (user can reorder selection), `defaultTab` (`PhotosTab`/`VideosTab`), `accentColor`, and `setMediaCapabilitiesForTranscoding()` for HDR → SDR conversion (Android 13+).
- **HDR transcoding** (Android 13+/API 33+): Pass `MediaCapabilities` to `setMediaCapabilitiesForTranscoding()` to request automatic HDR→SDR conversion. Unsupported HDR types are transcoded to SDR. 1-minute video limit. Requires Activity 1.11.0-alpha01+.
- Source: [PickVisualMedia API ref](https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.PickVisualMedia), [Photo Picker docs](https://developer.android.com/training/data-storage/shared/photo-picker)

## 2. Photo Picker Availability and Backport

- **Native availability**: Android 11+ (API 30) with Google Play System Update (Modular System Component).
- **Backport**: Android 4.4–10 (API 19–29) + Android Go 11/12 via Google Play services module.
  - Add to `<application>` in manifest:
    ```xml
    <service android:name="com.google.android.gms.metadata.ModuleDependencies"
             android:enabled="false" android:exported="false"
             tools:ignore="MissingClass">
      <intent-filter><action android:name="com.google.android.gms.metadata.MODULE_DEPENDENCIES" /></intent-filter>
      <meta-data android:name="photopicker_activity:0:required" android:value="" />
    </service>
    ```
- **Detection**: `PickVisualMedia.isPhotoPickerAvailable(context)` — checks API level, SDK extensions, and `ACTION_SYSTEM_FALLBACK_PICK_IMAGES` intent handlers.
  - Deprecated parameterless `isPhotoPickerAvailable()` in favor of context-aware overload (since 1.7.0).
- **Fallback chain**: `MediaStore.ACTION_PICK_IMAGES` → OEM `ACTION_SYSTEM_FALLBACK_PICK_IMAGES` → `ACTION_OPEN_DOCUMENT` (API 19+).
- **Known issue**: Photo picker shows only Camera/Downloads/Screenshots folders, not user-created albums. Many developers report this as a major UX problem. (`PickMultipleVisualMedia` cannot be backported below API 33.)
- Sources: [Photo Picker docs — Device availability](https://developer.android.com/training/data-storage/shared/photo-picker#device-availability), [Esper — Backporting](https://www.esper.io/blog/android-photo-picker-backport), [IssueTracker #264952941](https://issuetracker.google.com/issues/264952941)

## 3. `ACTION_SEND` / `ACTION_SEND_MULTIPLE` — Sending and Receiving

### Sending (outgoing share)
- **Single item**:
  ```kotlin
  val sendIntent = Intent().apply {
      action = Intent.ACTION_SEND
      putExtra(Intent.EXTRA_STREAM, uri)
      type = "image/jpeg"  // be specific; use "image/*" for mixed
  }
  startActivity(Intent.createChooser(sendIntent, null))
  ```
- **Multiple items**:
  ```kotlin
  val shareIntent = Intent().apply {
      action = Intent.ACTION_SEND_MULTIPLE
      putParcelableArrayListExtra(Intent.EXTRA_STREAM, imageUris)
      type = "image/*"
  }
  startActivity(Intent.createChooser(shareIntent, null))
  ```
- On Android 14+ (API 34): `ChooserAction` custom actions can be added via `EXTRA_CHOOSER_CUSTOM_ACTIONS`.
- Sources: [Send simple data docs](https://developer.android.com/training/sharing/send)

### Receiving (intent filter)
```xml
<activity android:name=".ShareReceiverActivity">
    <intent-filter>
        <action android:name="android.intent.action.SEND" />
        <category android:name="android.intent.category.DEFAULT" />
        <data android:mimeType="image/*" />
    </intent-filter>
    <intent-filter>
        <action android:name="android.intent.action.SEND_MULTIPLE" />
        <category android:name="android.intent.category.DEFAULT" />
        <data android:mimeType="image/*" />
    </intent-filter>
</activity>
```
- In activity `onCreate()`:
  ```kotlin
  if (intent?.action == Intent.ACTION_SEND) {
      val uri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
  } else if (intent?.action == Intent.ACTION_SEND_MULTIPLE) {
      val uris = intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
  }
  ```
- **Gotcha**: `ACTION_SEND_MULTIPLE` with `image/*` may match mixed image/video shares because the OS sends `*/*` and the filter matches `image/*`. To be strict, check each URI's MIME type individually via `contentResolver.getType(uri)`.
- Sources: [Send simple data docs](https://developer.android.com/training/sharing/send), [SO #62944429](https://stackoverflow.com/questions/62944429), [ITNext — Receiving data](https://itnext.io/android-receiving-data-in-2-steps-21c49920172d)

## 4. URI Permission Grants

### `FLAG_GRANT_READ_URI_PERMISSION`
- Set on the `Intent` when sending a share intent with `EXTRA_STREAM` — grants the receiver temporary read access to the URI.
- The receiver must have a `FileProvider` or `MediaStore` URI to read.
- **Photo picker URIs are read-only and not writable.**

### `takePersistableUriPermission()`
- Call on `ContentResolver` to persist read/write access across device reboots:
  ```kotlin
  contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
  ```
- **Limit**: 128 persisted grants on Android 9 and below; 512 on Android 11+; **5,000 media grants** total for photo picker URIs (excess evicts oldest).
- **Only works with Storage Access Framework (SAF) URIs** — NOT for `ACTION_SEND` / `ACTION_PICK` / `MediaStore.ACTION_PICK_IMAGES` URIs.
  - `ACTION_SEND` recipients get transitory access only; must copy content locally for long-term access.
  - Photo picker URIs do NOT support `takePersistableUriPermission()` — access lasts until device restart or app stops.
- **Cleanup**: Call `releasePersistableUriPermission(uri, flags)` when done to free slots.
- **Android 14+ caveat**: `getParcelableExtra()` requires `EXTRA_ALLOW_MULTIPLE` flag for `ACTION_SEND_MULTIPLE` with `Uri[]`.
- Sources: [Photo Picker docs — Persist access](https://developer.android.com/training/data-storage/shared/photo-picker#persist-media-file-access), [SO #69698865](https://stackoverflow.com/questions/69698865), [IssueTracker #149315521](https://issuetracker.google.com/issues/149315521), [UriPermission API ref](https://developer.android.com/reference/android/content/UriPermission)

### `INPUT_CONTENT_GRANT_READ_URI_PERMISSION`
- Available on `InputConnection.commitContent()` — used when an IME shares content from within its window.
- Sets `FLAG_GRANT_READ_URI_PERMISSION` on the returned `InputContentInfo`.
- Source: [InputContentInfo API ref](https://developer.android.com/reference/android/view/InputContentInfo)

## 5. Reading `OpenableColumns.DISPLAY_NAME`

- Query any `content://` URI via `ContentResolver.query()`:
  ```kotlin
  fun getDisplayName(context: Context, uri: Uri): String? {
      return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
          if (cursor.moveToFirst()) {
              val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
              if (nameIndex >= 0) cursor.getString(nameIndex) else null
          } else null
      }
  }
  ```
- Passing `null` for projection returns all available columns (including `DISPLAY_NAME` and `SIZE`).
- `ContentResolver.getType(uri)` returns the MIME type for the URI.
- **Photo Picker caveat**: On Android 14+ with Pixel-like devices, the Photo Picker may return a numeric `DISPLAY_NAME` (e.g., `1000004393.png`) instead of the original filename. This is a known issue — Google confirmed getting the original filename is not guaranteed. (`IssueTracker #268079113`)
- **Workaround**: If `DISPLAY_NAME` lacks an extension, query MIME type and use `MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)` to append it.
- For `file://` URIs (non-content), fall back to `uri.lastPathSegment` or `File(uri.path!!).name`.
- Sources: [Retrieve file info docs](https://developer.android.com/training/secure-file-sharing/retrieve-info), [SO #13275007](https://stackoverflow.com/questions/13275007), [IssueTracker #268079113](https://issuetracker.google.com/issues/268079113)
