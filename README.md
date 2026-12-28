<img src="design/reactum-logo.svg" width="96" alt="Reactum logo" />

# Reactum

*Your images are the keyboard keys.*

Reactum is an Android keyboard where the keys are a scrollable grid of images from your
own curated library. Tap a picture while typing and it drops straight into the app you're
using — chats, comments, anywhere you type. A companion app builds the library: import,
name, tag, reorder, search.

[![CI](https://img.shields.io/github/actions/workflow/status/PJBee/reactum/ci.yml?branch=main&style=flat-square)](https://github.com/PJBee/reactum/actions/workflows/ci.yml)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3DDC84?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
[![Release](https://img.shields.io/badge/0.1-FOSS%20beta-orange?style=flat-square)](https://github.com/PJBee/reactum/releases)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue?style=flat-square)](LICENSE)

[Features](#features) • [Install](#install) • [Build from source](#build-from-source) • [Privacy](#privacy) • [Known limitations](#known-limitations)

> [!NOTE]
> Reactum 0.1 is the first public release, and it's a **FOSS-only beta**: install the
> APK from the [Releases page](https://github.com/PJBee/reactum/releases) or via F-Droid.
> A Play Store release is planned for later.

## Features

- **Image keyboard grid** — a scrollable grid of your library inside the keyboard, in
  any app, with tag filter chips and per-tag keyboard visibility.
- **Insertion that respects the field** — Android Commit Content where the field accepts
  images, clipboard + paste-prompt fallback elsewhere, and a clear message when a field
  refuses images. It never blocks typing and never crashes.
- **Secure-field protection** — the grid disables itself in password fields and other
  secure inputs.
- **Effortless import** — photo picker multi-select (JPEG/PNG/WebP/HEIC, animated GIF)
  or share-in from any app, in quick or review mode.
- **Library management** — naming, flat tags, drag-reorder, search and filter. The grid
  you arrange is the grid the keyboard shows.
- **Theming** — brand palettes plus an optional Material You ("wallpaper colors") mode.
- **Private and offline** — no internet permission at all: no accounts, no ads, no
  analytics.

## Install

Requires Android 12 or newer.

1. Download the release APK from the
   [Releases page](https://github.com/PJBee/reactum/releases).
2. Install it — allow *install from unknown sources* when Android asks.
3. Open Reactum, tap **Enable Reactum**, tick it in the system on-screen-keyboard
   picker, and select it as your current keyboard.
4. Import images with the photo picker — or share a picture into Reactum from any app.
5. Focus a text field anywhere and tap an image.

## Build from source

Requires JDK 17.

```bash
./gradlew build                # full build — ktlint, detekt, and unit tests gate it
./gradlew :app:assembleDebug   # debug APK
```

> [!TIP]
> Debug builds include a **Settings → Developer → "Seed demo images"** switch that
> loads a demo library — handy for trying the keyboard before curating your own.

Release builds need a signing keystore: copy `keystore.properties.example` to
`keystore.properties` with real values, then run `./gradlew :app:assembleRelease`.
APKs land in `app/build/outputs/apk/`.

> [!IMPORTANT]
> Without `keystore.properties`, release builds fail on purpose. The escape hatch
> `-PallowDebugSignedRelease=true` produces a debug-signed release APK that is
> explicitly **not distributable**.

## Project layout

| Module | Role |
|---|---|
| `:core` | Pure JVM models and the image-source contract — no `android.*`. |
| `:keyboard-ui` | Shared keyboard surface composables (grid, tag chips, action row). |
| `:keyboard` | The IME, as an Android library merged into `:app`. |
| `:app` | Companion app + IME — one installable APK, one package. |

## Privacy

Reactum collects nothing and has **no network access at all** — there is no `INTERNET`
permission in the manifest. Your images stay in app-private storage, guarded by a
signature-level ContentProvider; nothing leaves your device except where you choose to
send it (or via Android's own device-backup feature, if you enable it).

Details: [privacy policy](docs/privacy-policy.md).

## Known limitations

- Single-row keyboard grid; a two-row (column-major) layout is planned post-first-release.
- No in-app library backup/restore export yet (Android device backup is the current story).
- TalkBack/accessibility not fully verified on the keyboard grid.
- Imports reject oversized images (50 MiB / 200 MP caps) rather than downscaling them.
- Videos are not supported — images only, including animated GIFs.

## Documentation

- [Release notes](docs/release-notes.md) — what's in 0.1 and how to verify the build.
- [Device verification report](docs/device-verification.md) — real-device IME insertion passes.
- [UI design guide](docs/ui-design.md).
- [Planning & architecture](planning/) — implementation plan, research, deferred ideas.

Found a bug? [Open an issue](https://github.com/PJBee/reactum/issues).
