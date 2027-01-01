# Reactum 0.5 release notes

**Version 0.5** · 2027-01-01 · sixth public release

Release artifact: `reactum-0.5.apk`
`SHA-256: ab68a5fc1284758eb3dc11f3b20644f351688c60364cf6c35167acf471ff68bd`

This is the sixth public release of Reactum, an Android keyboard that lets you send
images from your own library into any app. It is a keyboard-and-dialog polish release
on top of 0.4: the same FOSS sideload APK, GPLv3 on GitHub. Updating from 0.4 needs
no migration steps: install over your existing install and your library, tags, order,
settings, and backup files stay compatible.

## Added

- **Open Reactum tile at the end of the image strip.** After the last image in the
  keyboard's image scroller sits a square "Open Reactum" tile with the Reactum flower
  mark; tapping it opens the app's library without inserting anything. The tile
  follows the strip's filtering and mirrors in right-to-left layouts.
- **Import backup dialog with two option cards.** The merge/replace decision now
  shows one intro with both counts ("This backup has X images. Your library has Y
  images.") and two full-width cards: **Import** keeps the existing merge behavior
  and is the safe default, **Replace** overwrites the library. Both are led by stock
  Material icons inside the familiar backup-dialog shell.

## Changed

- **Keyboard action row: hide keyboard.** The row's left flower button is replaced by
  a hide-keyboard chevron; tapping it hides the keyboard without clearing the field's
  focus. The right side keeps the single keyboard icon (previous keyboard, with the
  long-press picker), and opening the app now lives on the strip's Open Reactum tile.
- **Info sheet wraps its content.** The read-only image sheet is capped at 75% of the
  window height and hugs its content instead of filling the screen; it scrolls only
  when the content is taller than the cap.

## Fixed

- **Info sheet drag-to-dismiss.** Dragging down from anywhere on the sheet, canvas
  included, moves and dismisses it from the first gesture; the earlier dead zone where
  a drag moved nothing is gone.
- **Debug builds:** the Test keyboard screen's picker button is right-aligned with the
  row's parameter values, equal height, and fills circularly; the keyboard row's
  action alignment matches.

## Known issues

- TalkBack behavior is sanity-checked only: tiles carry image-name descriptions and
  double-tap activation works, but spoken announcements and focus order are not
  exhaustively audited.
- Imports reject files over 50 MiB or 200 megapixels instead of downscaling them.
- Backup files are unencrypted plain ZIPs: anyone who can open the file can read the
  library it contains.
- The demo images bundled with debug builds keep their original baked-in dither
  pattern.
- The opt-in "Block keyboard screenshots" setting and the clipboard hardening from
  0.2 remain removed by owner decision; the clipboard fallback is a plain clip set.

## Deferred

- A two-row (column-major) keyboard layout.
- F-Droid metadata and screenshots.
- Replacing the bundled seed meme fixtures with a restore fixture.
- Import downsizing and a maximum-image-size setting.
- Video support. Images only, including animated GIFs.
- A Play Store release.
- Haze blur polish for the library header, selection toolbar, and editor-sheet scrim
  (dependency researched; implementation not started).

## Verification

Unit tests (55) and the instrumented suites (230 app tests, 41 keyboard tests)
passed on an Android 16 emulator on 2027-01-01, and the signed release build was
checked for signer, version, and baseline profile; an emulator smoke pass covered the
Open Reactum tile, the hide-keyboard chevron, the import dialog cards, the info
sheet's compact height and drag-to-dismiss, and the debug test screen's picker
button. Details, evidence, and remaining caveats: [device verification](device-verification.md).
Doc links in the published release body are rewritten to tag-pinned absolute URLs
by the release workflow.