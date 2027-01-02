# Reactum 0.6 release notes

**Version 0.6** · 2027-01-01 · seventh public release

Release artifact: `reactum-0.6.apk`
`SHA-256: 3e470113c73b58da24eaab2f1c05a65192aff16e1579175a15e7f5cf0c8a81be`

This is the seventh public release of Reactum, an Android keyboard that lets you send
images from your own library into any app. It is the two-row keyboard release on top
of 0.5: the same FOSS sideload APK, GPLv3 on GitHub. Updating from 0.5 needs no
migration steps: install over your existing install and your library, tags, order,
settings, and backup files stay compatible.

## Added

- **Two-row keyboard option.** Settings → Keyboard gains a Rows setting (1 or 2,
  default 1) and the keyboard can render a two-row grid: tiles fill column by
  column, top to bottom, then scroll horizontally, with the same 4dp gaps as the
  one-row strip and the Open Reactum tile appended as the next cell in sequence.
  The setting persists with your library and settings in backups, and the app's
  preview and the debug Test keyboard screen render the same geometry as the live
  keyboard.
- **Animated preview height.** The preview sheet's height now springs between row
  counts and keyboard-size steps instead of jumping, snapping instantly when the
  system asks for reduced motion.

## Changed

- **Two-row sizing keeps tiles identical.** The two-row grid uses the same tile
  size as one row and adds exactly one tile plus one gap of height; the 45%-of-
  window cap and 48dp floor are preserved, and the Tall step shrinks both rows
  equally.
- **Trailing-edge fades, full-bleed strip, and search** behave identically in both
  row layouts.

## Fixed

- **Two-row Tall sizing.** The bottom row is no longer squashed at the largest
  keyboard size with two rows: the stale fixed grid-height cap that clipped the
  strip is gone, so both rows keep their full tile size at Tall.

## Known issues

- TalkBack behavior is sanity-checked only: tiles carry image-name descriptions and
  double-tap activation works, but spoken announcements and focus order are not
  exhaustively audited.
- Imports reject files over 50 MiB or 200 megapixels instead of downscaling them.
- Backup files are unencrypted plain ZIPs: anyone who can open the file can read the
  library it contains.
- The demo images bundled with debug builds keep their original baked-in dither
  pattern.
- The Open Reactum tile's flower mark and label stay small inside a large tile at
  big keyboard sizes; rescaling the tile content is queued.
- The opt-in "Block keyboard screenshots" setting and the clipboard hardening from
  0.2 remain removed by owner decision; the clipboard fallback is a plain clip set.

## Deferred

- A Haze blur polish pass for the library header, selection toolbar, and editor
  sheet (research and implementation live on a local branch awaiting review).
- F-Droid metadata and screenshots.
- Replacing the bundled seed meme fixtures with a restore fixture.
- Import downsizing and a maximum-image-size setting.
- Video support. Images only, including animated GIFs.
- A Play Store release.

## Verification

Unit tests (60) and the instrumented suites (234 app tests, 47 keyboard tests)
passed on an Android 16 emulator on 2027-01-01, and the signed release build was
checked for signer, version, and baseline profile; an emulator smoke pass covered
the Rows toggle, two-row column-major order and tile parity, Tall two-row equal
rows, the preview sheet's height spring, and the strip's end tile and fades.
Details, evidence, and remaining caveats: [device verification](device-verification.md).
Doc links in the published release body are rewritten to tag-pinned absolute URLs
by the release workflow.