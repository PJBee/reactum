<img src="design/reactum-logo.svg" width="96" alt="Reactum logo" />

# Reactum

When words aren't enough, drop a reaction.

[![CI](https://img.shields.io/github/actions/workflow/status/PJBee/reactum/ci.yml?branch=main&style=flat-square)](https://github.com/PJBee/reactum/actions/workflows/ci.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue?style=flat-square)](LICENSE)

Reactum is an Android keyboard for sending images from your own library to any
app. Import any picture you want, moving or still, into Reactum.
Tap on one and it drops into the field you are typing in, through Android's Commit
Content API where the app accepts images. Where the app does not, Reactum
copies the image and prompts you to paste it.

You build the library in the companion app, which ships in the same APK. Import
JPEG, PNG, WebP, HEIC, or animated GIFs through the photo picker, or share an
image in from any app, then name, tag, reorder, and search them. The keyboard
shows the tags you switch on as filter chips, and the theming covers a brand
palette or an optional Material You mode that follows your wallpaper colors.
Password fields and other secure inputs disable the grid entirely.

0.1 is the first public release and a FOSS beta under [GPLv3](LICENSE). It is
distributed as a sideloaded APK, and a Play Store release is deferred. The
source lives on GitHub, and bugs go to the [Issues
page](https://github.com/PJBee/reactum/issues).

## Install

Reactum runs on Android 12 or newer. The 0.1 beta APK will be published on the
[Releases page](https://github.com/PJBee/reactum/releases) with its
[release notes](docs/release-notes.md).

1. Download `reactum-0.1.apk` from the Releases page.
2. Install the APK. Android asks you to allow installs from this source.
3. Open Reactum, tap **Enable Reactum**, and select Reactum in the system
   on-screen-keyboard picker.
4. Import images with the photo picker, or share an image into Reactum from
   another app.
5. Focus a text field anywhere and tap an image.

## Build from source

You need JDK 17. This command runs the linters, static analysis, and unit
tests, then builds the debug APK, and it needs no signing keys:

```bash
./gradlew ktlintCheck detekt test :app:assembleDebug
```

A plain `./gradlew build` also packages a release APK, and it fails without a
keystore. To release-build, copy `keystore.properties.example` to
`keystore.properties` with your values. To try a release build without one,
pass `-PallowDebugSignedRelease=true`; that APK is debug-signed, for local
testing only. APKs land in `app/build/outputs/apk/`.

Debug builds add a **Settings → Developer → Seed demo images** switch that
loads a demo library, useful before you curate your own.

## Project layout

- `:core`: pure JVM models and the image-source contract, no Android imports.
- `:keyboard-ui`: the shared keyboard grid, tag chips, and action row.
- `:keyboard`: the IME itself, an Android library merged into the app.
- `:app`: the installable APK, companion app and keyboard in one package.

## Privacy

The manifest declares no `INTERNET` permission, and the app ships no
networking code, accounts, ads, or analytics. Images live in app-private storage
behind a ContentProvider guarded by a signature-level permission. The one
exception is Android's own backup: if you enable device backup, Android may
include the library in your encrypted backup. Full details in the [privacy
policy](docs/privacy-policy.md).

## Known limitations

- The keyboard grid is a single row. A two-row layout is planned after 0.1.
- There is no in-app library backup or restore export. Android device backup is
  the current option.
- TalkBack on the grid is not fully verified. Grid images carry basic content
  descriptions.
- Imports reject files over 50 MiB or 200 megapixels instead of downscaling
  them.
- Videos are not supported. Images only, animated GIFs included.

## Docs

- [Release notes](docs/release-notes.md): what shipped in 0.1 and how it was
  verified.
- [Device verification](docs/device-verification.md): real-device insertion
  passes and the release R8 smoke pass.
- [UI design guide](docs/ui-design.md).
- [planning/](planning/): implementation plans, research notes, and design
  proposals.
