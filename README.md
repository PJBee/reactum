# Reactum

A keyboard whose keys are your own curated images.

Reactum is an Android keyboard (input method) whose key surface is a scrollable grid of
images from your personal library. Tap an image while typing and it drops into the app
you're using — chats, comments, anywhere you type. A companion app lets you build and
curate the library: import, name, tag, reorder, search.

## Status

**0.1 beta — FOSS-only first release.** Distributed as a sideload APK (and F-Droid
where available); a Play Store release is deferred. Free software under
[GPLv3](LICENSE).

## Features

- **Your images are the keys** — a scrollable grid of your curated library inside the
  keyboard, in any app.
- **Tag chips & filter** — flat tags shown in the keyboard and the app; one active
  filter at a time, with per-tag keyboard visibility.
- **Insertion that respects the field** — Android Commit Content where the field
  accepts images; a clipboard + paste-prompt fallback elsewhere; a clear message when a
  field refuses images.
- **Secure-field protection** — the grid disables itself in password fields and other
  secure inputs.
- **Companion app import** — photo picker multi-select (JPEG/PNG/WebP/HEIC, animated
  GIF) and share-in from any app (quick or review mode).
- **Library management** — naming, flat tags, drag-reorder, search/filter.
- **Theming** — brand palettes plus an optional Material You ("wallpaper colors") mode.
- **Private and offline** — no `INTERNET` permission, no accounts, no ads, no
  analytics. Your images stay in app-private storage.

## Requirements

Android 12+ (minSdk 31).

## Install (FOSS beta)

1. Download the latest release APK from the
   [Releases page](https://github.com/PJBee/reactum/releases) (`reactum-<version>.apk`).
2. Allow installing from unknown sources when prompted, and install the APK.
3. Open Reactum → **Enable Reactum**, and tick it in the system on-screen-keyboard
   picker; select it as your current keyboard.
4. Import images (photo picker or share-in) and start typing.

## Build from source

Requires JDK 17.

```sh
./gradlew build                # full build: ktlint + detekt + unit tests gate it
./gradlew :app:assembleDebug   # debug APK
```

Release builds need a signing keystore: copy `keystore.properties.example` →
`keystore.properties` with real values, then:

```sh
./gradlew :app:assembleRelease
```

Without `keystore.properties`, release builds **fail** unless you pass
`-PallowDebugSignedRelease=true`, which produces a debug-signed release APK that is
explicitly **not distributable**.

APKs land in `app/build/outputs/apk/`. Debug builds include a Settings → Developer
**"Seed demo images"** switch that loads a demo library for trying the keyboard.

## Module layout

| Module | Role |
|---|---|
| `:core` | Pure JVM models and the image-source contract — no `android.*`. |
| `:keyboard-ui` | Shared keyboard surface composables (grid, tag chips, action row). |
| `:keyboard` | The IME, as an Android library merged into `:app`. |
| `:app` | Companion app + IME — one installable APK, one package. |

## Privacy

Reactum collects nothing and has no network access at all — see the
[privacy policy](docs/privacy-policy.md). Images live in app-private storage; Android's
own backup feature (if you enable device backup) may include them in your encrypted
device backup.

## Known limitations (0.1)

- Single-row keyboard grid; a two-row (column-major) layout is planned post-first-release.
- No in-app library backup/restore export yet (Android device backup is the current story).
- TalkBack/accessibility not fully verified on the keyboard grid.
- Imports reject oversized images (50 MiB / 200 MP caps) rather than downscaling them.
- Videos are not supported (images only, incl. animated GIFs).

## Documentation

- [Device verification report](docs/device-verification.md) — real-device IME insertion
  passes.
- [UI design guide](docs/ui-design.md).
- Planning and architecture: [`planning/`](planning/).

## License

[GPLv3](LICENSE) — free as in freedom; source is this repository.
