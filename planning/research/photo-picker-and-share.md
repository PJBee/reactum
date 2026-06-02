# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Step 7 — Photo Picker and Share

## `ActivityResultContracts.PickMultipleVisualMedia`

- **Package:** `androidx.activity:activity-ktx` 1.7.0+ (for `rememberLauncherForActivityResult` Compose integration in `activity-compose`)
- **Constructor:** `PickMultipleVisualMedia(maxItems: Int)` — max items user can select (platform-enforced upper bound via `MediaStore.getPickImagesMaxLimit()`)
- **Single item:** Use `PickVisualMedia()` (not `PickMultipleVisualMedia(1)` — that throws `IllegalArgumentException: Invalid EXTRA_PICK_IMAGES_MAX value`)
- **Compose integration:**
  ```kotlin
  val pickMultipleMedia = rememberLauncherForActivityResult(PickMultipleVisualMedia(5)) { uris ->
      if (uris.isNotEmpty()) { /* process */ }
  }
  pickMultipleMedia.launch(PickVisualMediaRequest(PickVisualMedia.ImageAndVideo))
  ```
- **Media type options:** `PickVisualMedia.ImageOnly`, `VideoOnly`, `ImageAndVideo`, `SingleMimeType("image/gif")`
- **Register before STARTED:** `registerForActivityResult()` must be called before the Activity/Fragment reaches CREATED state; `.launch()` must be called after CREATED. In Compose, register at top level, launch from within a click handler (not in the same recomposition).
- **Max items is immutable** once the launcher is registered — cannot change at runtime. To make it dynamic, subclass `PickMultipleVisualMedia` and override `createIntent()` to set a mutable `maxItems` extra.

## Photo Picker Availability and Backport

- **Native availability:** Android 11 (API 30) or higher + Google System Updates via Modular System Components
- **Backport:** Android 4.4 (API 19) through Android 10, and Android Go devices on API 11–12 with Google Play services can install a backported version via GMS
- **Backport manifest entry:**
  ```xml
  <service android:name="com.google.android.gms.metadata.ModuleDependencies"
      android:enabled="false" android:exported="false"
      tools:ignore="MissingClass">
      <intent-filter>
          <action android:name="com.google.android.gms.metadata.MODULE_DEPENDENCIES" />
      </intent-filter>
      <meta-data android:name="photopicker_activity:0:required" android:value="" />
  </service>
  ```
- **Check availability:** `PickVisualMedia.isPhotoPickerAvailable(context)` returns boolean
- **Fallback:** On devices where photo picker isn't available, the contract automatically falls back to `ACTION_OPEN_DOCUMENT` (supported on API 19+)
- **Not available:** Android Go devices on API 11–12 without Play services; devices without GMS updates

## `ACTION_SEND` / `ACTION_SEND_MULTIPLE` Intent Filters

### Sending (outgoing share)
```kotlin
// Single image
val sendIntent = Intent(Intent.ACTION_SEND).apply {
    putExtra(Intent.EXTRA_STREAM, uri)
    type = "image/*"
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    clipData = ClipData.newRawUri(null, uri) // required for share sheet preview
}
startActivity(Intent.createChooser(sendIntent, null))

// Multiple images
val sendMultipleIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
    putParcelableArrayListExtra(Intent.EXTRA_STREAM, imageUris as ArrayList<Uri>)
    type = "image/*"
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
startActivity(Intent.createChooser(sendMultipleIntent, null))
```

### Receiving (intent filter in manifest)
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

- **Key gotcha:** `Intent.createChooser()` does NOT copy `EXTRA_STREAM` — it copies `ClipData`. Always set `clipData = ClipData.newRawUri(null, uri)` on `ACTION_SEND` intents for share sheet previews to work. `ShareCompat.IntentBuilder` (androidx.core 1.5.0+) handles this automatically.
- **`ACTION_SEND_MULTIPLE` caption:** Only a single `EXTRA_TEXT` is supported for the entire batch — no per-item captions.

## URI Permission Grants

- **Photo picker URIs:** The system grants temporary read permission to the returned URIs. Default: valid until device restart or app stops. For long-running work:
  ```kotlin
  context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
  ```
- **FileProvider sharing:** When sharing via `ACTION_SEND`/`ACTION_SEND_MULTIPLE`, use `FileProvider.getUriForFile()` and add `Intent.FLAG_GRANT_READ_URI_PERMISSION` to the intent. The receiving app gets temporary read access.
- **Receiving shared content:** When your app receives a shared URI via intent, the system auto-grants read permission for the duration of the receiving activity. For background processing: call `takePersistableUriPermission()` in the receiving activity.
- **API 24+ (Android 7.0+):** `file://` URIs cannot be shared — must use `content://` URIs via FileProvider.
- **Intent flags:** `Intent.FLAG_GRANT_READ_URI_PERMISSION` and `Intent.FLAG_GRANT_WRITE_URI_PERMISSION` can be combined.

## Reading `OpenableColumns.DISPLAY_NAME`

- **Standard approach:**
  ```kotlin
  context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
          val nameIndex = cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)
          val fileName = cursor.getString(nameIndex)
      }
  }
  ```
- **Pixel device gotcha (Android 14+):** Google Photos and Pixel devices may return numeric filenames like `1000004393.png` instead of the original file name. This is a known issue (Issue Tracker #268079113, marked "Won't Fix (Intended Behavior)" by Google).
- **Workaround for missing extension:** If `DISPLAY_NAME` lacks a file extension, derive it from the MIME type:
  ```kotlin
  val mimeType = context.contentResolver.getType(uri)
  val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
  val fullName = if (fileName.contains(".")) fileName else "$fileName.$extension"
  ```
- **Workaround for numeric filename:** Query `MediaStore` using the ID portion of the URI path segment to match against `MediaStore.Images.Media._ID` and retrieve the actual `DISPLAY_NAME`. This is unreliable across devices.
- **Recommended approach for this project:** Accept the numeric filename as-is, or append extension from MIME type if missing. Do not attempt to recover the original filename — it's not guaranteed to be available.

## HDR Video Transcoding (Android 13+)

- Photo picker can auto-transcode HDR video to SDR for app compatibility
- Requires `MediaCapabilities` with supported HDR types in `PickVisualMediaRequest.Builder`
- API: `setMediaCapabilitiesForTranscoding(mediaCapabilities)` on `PickVisualMediaRequest.Builder`
- Only available on API 33+; annotated `@RequiresApi(Build.VERSION_CODES.TIRAMISU)`
- Video length limit: 1 minute for transcoding
- Pass `null` to disable transcoding entirely

## Gotchas

1. **`PickMultipleVisualMedia(1)` crashes** — use `PickVisualMedia()` for single-item selection
2. **Launcher registration timing** — must register before activity reaches CREATED; launch after CREATED. In Compose, register at top level, launch from click handler
3. **Max items is immutable** — cannot change after registration; subclass if dynamic max is needed
4. **Photo picker backport** — not all API 30+ devices have it; always test fallback to `ACTION_OPEN_DOCUMENT`
5. **Share sheet preview broken without `ClipData`** — `createChooser()` strips `EXTRA_STREAM`, only preserves `ClipData`
6. **`DISPLAY_NAME` unreliable** — Pixel devices return numeric IDs; do not rely on meaningful file names from photo picker
7. **`ACTION_SEND_MULTIPLE` has single caption** — no per-item text support in standard Android intents
8. **Animated GIF sharing** — some receivers (WhatsApp) convert GIF to MP4 internally; behavior varies by app

## Sources

- [Photo picker | App data and files — Android Developers](https://developer.android.com/training/data-storage/shared/photo-picker)
- [ActivityResultContracts.PickVisualMedia — API Reference](https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.PickVisualMedia)
- [Send simple data to other apps — Android Developers](https://developer.android.com/training/sharing/send)
- [ACTION_SEND, the Chooser, and ClipData — CommonsWare](https://commonsware.com/blog/2021/01/07/action_send-share-sheet-clipdata.html)
- [Issue #268079113: Photo picker returns garbage filename — Google Issue Tracker](https://issuetracker.google.com/issues/268079113)
- [OpenableColumns — API Reference](https://developer.android.com/reference/android/provider/OpenableColumns)
- [Implementing Photo Picker on Android + Kotlin + Jetpack Compose — ProAndroidDev](https://proandroiddev.com/implementing-photo-picker-on-android-kotlin-jetpack-compose-326e33e83b85)
