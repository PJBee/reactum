# Reactum 0.3 release notes

**Version 0.3** · 2026-12-30 · third public release

Release artifact: `reactum-0.3.apk`
`SHA-256: 7bf4ad64bce5f6d27337ff148482becaf11c2d242ef4ae29c72b71bd32dbf040`

This is the third public release of Reactum, an Android keyboard that lets you send
images from your own library into any app. Like the earlier releases, it ships as a
FOSS release: sideload the APK. A Play Store release is deferred, and an F-Droid
listing is not published yet. Source is on GitHub under GPLv3.

Updating from 0.2 needs no migration steps: install the APK over your existing
install and your library, tags, order, and settings stay where they are. Backup
files made with 0.2 still restore.

## Added

- **Search your library by name.** A search action in the library header opens a
  search pill in place; type to filter images by name, and close it with the X (or
  back) to clear the query and bring the title back.
- **Theme changes animate.** Switching theme or palette plays a circular reveal that
  spreads from where you tapped.
- **Image info pops in.** Tapping a library image opens its info sheet with a
  purposeful pop instead of appearing instantly.
- **Two-state import button.** With an empty library the import button is a wide
  labeled "+ Import"; once you have images it shrinks to a small icon button
  ("Import images") that covers less of the grid.

## Changed

- **Edge fades on scrolling rows.** The fades at the edges of the library's
  tag-chip row and the keyboard's image and tag-chip rows are now symmetric and
  ease in smoothly when scrolling starts, instead of popping in or appearing on one
  side only.
- **Quieter single imports.** Importing one image no longer shows a success
  snackbar; the summary snackbar stays for multi-image imports and failures.
- **Removed since 0.2 (owner decision).** The opt-in "Block keyboard screenshots"
  setting and the clipboard-fallback hardening (automatic clear after 60 seconds and
  sensitive-clipboard marking) are gone; the clipboard fallback is a plain copy
  again. Settings and backups made with 0.2 that carry the old option still restore.

## Fixed

- **Reorder drag in a one-row library** no longer clips the lifted tile.
- **Edge fades** no longer pop in abruptly or appear asymmetrically (see Changed).
- **Search pill polish:** the open pill keeps the title's left inset, the search
  and close icons sit on the action-icon centerline with an optical alignment
  nudge, and the ephemeral tap flash on the morph is gone.

## Known issues

- The motion audit is unfinished: some instant UI actions (dialogs, chips, settings
  navigation, reorder settle) still lack purposeful motion.
- TalkBack behavior is sanity-checked only: tiles carry image-name descriptions and
  double-tap activation works, but spoken announcements and focus order are not
  exhaustively audited.
- Imports reject files over 50 MiB or 200 megapixels instead of downscaling them.
- Backup files are unencrypted plain ZIPs: anyone who can open the file can read the
  library it contains.
- The demo images bundled with debug builds keep their original baked-in dither
  pattern.

## Deferred

- A two-row (column-major) keyboard layout.
- F-Droid metadata and screenshots.
- Replacing the bundled seed meme fixtures with a restore fixture.
- The remaining motion audit.
- Import downsizing and a maximum-image-size setting.
- Video support. Images only in 0.3, including animated GIFs.
- A Play Store release.

## Verification

Unit tests (52) and the full instrumented suites (235 app, 32 keyboard) passed on an
Android 16 emulator on 2026-12-30, and the signed release build was checked for
signer, version, and baseline profile. An emulator smoke pass covered the import
button in both states, search open/type/close, the theme reveal, and the settings
version line. Details, evidence, and remaining caveats:
[device verification](device-verification.md). Doc links in the published release
body are rewritten to tag-pinned absolute URLs by the release workflow.
