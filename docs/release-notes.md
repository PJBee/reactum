# Reactum 0.1 release notes

**Version 0.1** · 2026-12-28 · first public release

Release artifact: `reactum-0.1.apk`
`SHA-256: b48256141bd860ec5736203ecfe61b79083c0a4ebdb6afa5d4a488ca973d7275`

This is the first public release of Reactum, an Android keyboard that lets you send
images from your own library into any app. It ships as a FOSS release: sideload
the APK. A Play Store release is deferred, and an F-Droid listing is not published yet.
Source is on GitHub under GPLv3.

There are no breaking changes and no migration steps: 0.1 is the first release.

## Added

- **Image keyboard grid.** The keyboard shows a scrollable grid of your library with
  tag filter chips. You choose which tags are visible in the keyboard.
- **Insertion with fallback.** Images commit directly through Android's Commit Content
  API where the field accepts them. Elsewhere Reactum copies the image and shows a
  paste prompt. A field that refuses images gets a message instead of a crash.
- **Secure-field protection.** The grid disables itself in password fields and other
  secure inputs.
- **Import and share-in.** Multi-select import from your photos (JPEG, PNG, WebP,
  HEIC, animated GIF), or share images into the library from any app in quick or
  review mode.
- **Library management.** Naming, flat tags, drag reorder, and search/filter in the
  companion app.
- **Theming.** Brand palettes, plus an optional Material You mode that follows your
  wallpaper colors.
- **No network access.** The manifest declares no `INTERNET` permission. No accounts,
  ads, or analytics. Your images leave the device only where you send them, or via
  Android's own device-backup feature if you enable it. Details:
  [privacy policy](privacy-policy.md).

## Installation

Requires Android 12 or newer.

1. Download `reactum-0.1.apk` from the
   [Releases page](https://github.com/PJBee/reactum/releases).
2. Install the APK. Android asks you to allow installs from this source.
3. Open Reactum, tap **Enable Reactum**, and select Reactum in the system
   on-screen-keyboard picker.
4. Import images with the photo picker, or share an image into Reactum from another app.
5. Focus a text field anywhere and tap an image.

## Known issues

- Imports reject files over 50 MiB or 200 megapixels instead of downscaling them.
- There is no in-app library backup or restore export. Android device backup is the
  current option.
- TalkBack grid behavior is sanity-checked only: tiles carry image-name descriptions
  and double-tap activation works, but spoken announcements and focus order are not
  exhaustively audited.

## Deferred

- A two-row (column-major) keyboard layout, planned after the first release.
- Video support. Images only in 0.1, including animated GIFs.
- A Play Store release.

## Verification

The minified release build (R8) passed a smoke pass on an Android 16 emulator: the IME
window renders in a third-party app and a web password field shows the disabled state.
Insertion behavior was verified on a physical Samsung device (Android 17), including
Commit Content in Google Messages and the clipboard fallback pasting an image.
Details, evidence, and remaining caveats: [device verification](device-verification.md).
