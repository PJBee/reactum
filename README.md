<img src="design/reactum-logo.svg" width="96" alt="Reactum logo" />

# Reactum

When words aren't enough, drop a reaction.

Reactum is a keyboard for Android that puts your own pictures one tap away while
you type. Collect the reaction images, GIFs, and photos you actually use, then
drop any of them into a chat, a note, or any other app with a text field. Your
pictures stay on your phone: no account, no internet access, no ads.

## What you can do

- Pick an image from any app. Tap a text field, the Reactum strip appears, and
  one tap drops the picture into the field wherever the app accepts images.
  Elsewhere Reactum copies the image and prompts you to paste it.
- Build your own library in the Reactum app: import pictures from your photos
  or share them in from other apps, then name, tag, reorder, and search them.
- Filter the grid by tag. The tags you switch on show up as chips in the keyboard.
- Password fields hide the grid, so images never get inserted there.
- Reactum asks for no internet access and contains no accounts, ads, or
  analytics.

## Get started

Reactum runs on Android 12 or newer. 0.1 is the first public release, and the
`reactum-0.1.apk` will be published on the
[Releases page](https://github.com/PJBee/reactum/releases).

1. Download `reactum-0.1.apk` from the Releases page.
2. Install the APK. Android asks you to allow installs from this source.
3. Open Reactum, tap **Enable Reactum**, and select Reactum in the keyboard
   picker.
4. Import pictures with the photo picker, or share an image into Reactum from
   another app.
5. Tap a text field anywhere and tap an image in the Reactum strip.

To go back to your previous keyboard, open the keyboard switcher (the globe or
keyboard icon in the navigation bar) and pick another keyboard.

## Using Reactum

- The tags you pick in the library appear as chips in the keyboard. Tap a chip
  to see only that tag's images.
- Animated GIFs play in the grid and carry a "GIF" tag you can filter by.
- Imports reject files over 50 MiB or 200 megapixels instead of shrinking them.
- Videos are not supported (yet). Reactum handles images only, animated GIFs included.

## Your privacy

Reactum never sends anything off your phone. It declares no internet
permission, has no accounts, ads, or analytics, and keeps your images in
app-private storage. The one exception is Android's own backup: if you enabled
device backup, Android may include the library in your encrypted backup. Full
details in the [privacy policy](docs/privacy-policy.md).

## Known limitations

- The keyboard shows a single row of images. A two-row layout is planned.
- There is no in-app library backup or restore export yet. Android device
  backup is the current option.
- TalkBack on the grid is not fully verified. Grid images carry basic content
  descriptions.

## More help

- [Release notes](docs/release-notes.md): what shipped in 0.1.
- [Device verification](docs/device-verification.md): where and how the
  keyboard was tested on real devices.
- [Privacy policy](docs/privacy-policy.md).
- [Issues](https://github.com/PJBee/reactum/issues): report bugs and request
  features.

Reactum is free, open-source software under [GPLv3](LICENSE).

<details>
<summary>For developers</summary>

[![CI](https://img.shields.io/github/actions/workflow/status/PJBee/reactum/ci.yml?branch=main&style=flat-square)](https://github.com/PJBee/reactum/actions/workflows/ci.yml)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue?style=flat-square)](LICENSE)

### Build from source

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

### Project layout

- `:core`: pure JVM models and the image-source contract, no Android imports.
- `:keyboard-ui`: the shared keyboard grid, tag chips, and action row.
- `:keyboard`: the IME itself, an Android library merged into the app.
- `:app`: the installable APK, companion app and keyboard in one package.

### Planning and research

- `planning/implementation-plan.md`: architecture, phases, and stack pins.
- `planning/research.md`: research notes on IMEs and licensing.
- [UI design guide](docs/ui-design.md).

</details>
