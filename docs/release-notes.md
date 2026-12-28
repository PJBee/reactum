# Reactum 0.1 — FOSS Beta Release Notes

**Version:** 0.1 · **Date:** 2026-12-28 · **Status:** beta (first public release)

**Release artifact:** `reactum-0.1.apk`
`SHA-256: (filled in from release build)`

Reactum is a keyboard whose keys are your own curated images: build a personal library
of pictures and drop them into any app straight from the keyboard. This is the first
public release, distributed as a FOSS beta (sideload APK / F-Droid); a Play Store
release is deferred. Free software under GPLv3.

## What's in 0.1

- **Image keyboard grid** — a scrollable grid of your library inside the keyboard, in
  any app; pick an image to insert it.
- **Insertion with Commit Content + clipboard fallback** — images commit directly where
  the field accepts them; elsewhere Reactum copies the image and prompts you to paste.
  Fields that refuse images get a clear message — never a crash.
- **Secure-field protection** — the grid disables itself in password and other secure
  fields.
- **Import & share-in** — multi-select import from your photos (JPEG/PNG/WebP/HEIC,
  animated GIF) or share images into the library from any app, in quick or review mode.
- **Library management** — naming, flat tags, drag-reorder, search and filter.
- **Per-tag keyboard visibility** — choose which tags appear as filter chips in the
  keyboard.
- **Theming** — brand palettes plus an optional Material You ("wallpaper colors") mode.
- **Private by construction** — no internet permission at all: no accounts, no ads, no
  analytics, nothing leaves your device except where you choose to send it (or via
  Android's own device-backup feature, if you enable it). See
  [docs/privacy-policy.md](privacy-policy.md).

## Installation & first run

Requires Android 12 or newer.

1. Download `reactum-0.1.apk` from the
   [Releases page](https://github.com/PJBee/reactum/releases).
2. Install it — allow "install from unknown sources" if Android asks.
3. Open Reactum and tap **Enable Reactum**, then tick Reactum in the system
   on-screen-keyboard picker and select it as your current keyboard.
4. Import images with the photo picker, or share a picture into Reactum from any app.
5. Focus a text field anywhere and tap an image to insert it.

## Known limitations

- Single-row keyboard grid; a two-row (column-major) layout is planned post-first-release.
- No in-app library backup/restore export yet (Android device backup is the current story).
- TalkBack/accessibility not fully verified on the keyboard grid.
- Imports reject oversized images (50 MiB / 200 MP caps) rather than downscaling them.
- Videos are not supported (images only, incl. animated GIFs).

## Verification

The minified release build passed an R8 smoke pass (IME window renders in a third-party
app, password fields correctly disabled), and the insertion behaviour was verified by
manual device checklists. Details, evidence, and remaining caveats live in
[docs/device-verification.md](device-verification.md).
