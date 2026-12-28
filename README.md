<img src="design/reactum-logo.svg" width="96" alt="Reactum logo" />

# Reactum

A keyboard whose keys are your own images.

[![CI](https://img.shields.io/github/actions/workflow/status/PJBee/reactum/ci.yml?branch=main&style=flat-square)](https://github.com/PJBee/reactum/actions/workflows/ci.yml)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue?style=flat-square)](LICENSE)

Reactum is an Android keyboard (input method) that shows a scrollable grid of images
from your personal library wherever you type. Tap an image and it goes into the field:
Android's Commit Content API when the field accepts images, or the system clipboard
with a paste prompt when it does not. A companion app manages the library: import,
name, tag, reorder, search.

> [!NOTE]
> 0.1 is the first public release and a FOSS-only beta. Install the APK from the
> [Releases page](https://github.com/PJBee/reactum/releases) or get it from F-Droid;
> a Play Store release is deferred. The source is on GitHub under
> [GPLv3](LICENSE), and bugs go to the [Issues page](https://github.com/PJBee/reactum/issues).

## Features

- The keyboard surface is a grid of your library with tag filter chips, and you choose
  which tags are visible in the keyboard.
- Images commit directly where the field accepts them. Elsewhere Reactum copies the
  image and shows a paste prompt. A field that refuses images gets a message, not a
  crash.
- The grid disables itself in password fields and other secure inputs. The
  classification is covered by instrumented tests and was confirmed on a physical
  device for web password fields (see [device verification](docs/device-verification.md)).
- Import via photo picker multi-select (JPEG, PNG, WebP, HEIC, animated GIF) or
  share-in from any app, in quick or review mode.
- The companion app handles naming, flat tags, drag reorder, and search/filter.
- Theming covers brand palettes plus an optional Material You mode that follows your
  wallpaper colors.
- The manifest declares no `INTERNET` permission. There are no accounts, ads, or
  analytics.

## Install

Requires Android 12 or newer.

1. Download `reactum-0.1.apk` from the
   [Releases page](https://github.com/PJBee/reactum/releases).
2. Install the APK. Android asks you to allow installs from this source.
3. Open Reactum, tap **Enable Reactum**, and select Reactum in the system
   on-screen-keyboard picker.
4. Import images with the photo picker, or share an image into Reactum from another app.
5. Focus a text field anywhere and tap an image.

## Build from source

Requires JDK 17.

```bash
./gradlew build                # compiles, then runs ktlint, detekt, and unit tests
./gradlew :app:assembleDebug   # debug APK
```

Release builds read a signing keystore from `keystore.properties`. Copy
`keystore.properties.example` to that name, fill in real values, then run
`./gradlew :app:assembleRelease`. APKs land in `app/build/outputs/apk/`.

> [!IMPORTANT]
> Without `keystore.properties`, release builds fail. The flag
> `-PallowDebugSignedRelease=true` produces a debug-signed release APK for local
> testing only; it is not distributable.

> [!TIP]
> Debug builds add a **Settings → Developer → Seed demo images** switch that loads a
> demo library, useful before you curate your own.

## Project layout

| Module | Role |
|---|---|
| `:core` | Pure JVM models and the image-source contract. No `android.*` imports. |
| `:keyboard-ui` | Shared keyboard surface composables: grid, tag chips, action row. |
| `:keyboard` | The IME, as an Android library merged into `:app`. |
| `:app` | Companion app plus IME. One installable APK, one package. |

## Privacy

Reactum has no network access: the manifest declares no `INTERNET` permission and the
app ships no networking SDK. Images stay in app-private storage, and the library
ContentProvider is guarded by a signature-level permission. The one exception is
Android's own backup feature: if you enable device backup, Android may include the
library in your encrypted backup. Full details in the
[privacy policy](docs/privacy-policy.md).

## Known limitations

- The keyboard grid is a single row. A two-row (column-major) layout is planned after
  the first release.
- There is no in-app library backup or restore export yet. Android device backup is
  the current option.
- TalkBack behavior on the grid is not fully verified; key icons carry basic content
  descriptions.
- Imports reject files over 50 MiB or 200 megapixels instead of downscaling them.
- Videos are not supported. Images only, including animated GIFs.

## Documentation

- [Release notes](docs/release-notes.md): what shipped in 0.1 and how to verify it.
- [Device verification](docs/device-verification.md): real-device insertion passes and
  the release R8 smoke pass.
- [UI design guide](docs/ui-design.md).
- [Planning and architecture](planning/): implementation plan and research notes.
