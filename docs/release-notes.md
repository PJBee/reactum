# Reactum 0.7 release notes

**Version 0.7** · 2027-01-02 · eighth public release

Release artifact: `reactum-0.7.apk`
`SHA-256: a211ecd8003aae9a7508339792bdb152b171a8716044f5e076cc6097392c090d`

This is the eighth public release of Reactum, an Android keyboard that lets you send
images from your own library into any app. It is the glass library chrome and tile
polish release on top of 0.6: the same FOSS sideload APK, GPLv3 on GitHub. Updating
from 0.6 needs no migration steps: install over your existing install and your
library, tags, order, settings, and backup files stay compatible.

## Added

- **Glass library chrome.** The library header and the multi-select toolbar now blur
  the grid as it scrolls behind them, with a readability-first theme-aware tint over
  the blur (light, dark, and wallpaper colors; a tonal fallback carries the chrome
  wherever blur is unavailable). Scrolling content stays legible and the header keeps
  its 64dp bar and title inset. Dialogs, the import button, image tiles, settings, the
  keyboard, and the image editor sheet are deliberately not blurred.
- **Manage tags in the top bar.** The library's manage-tags button is now a plain
  action icon in the top bar, beside search, settings, and the debug menu. The tag
  filter row is full-width scrolling chips under the glass header, with no edge fade,
  fixed seat, or floating button.
- **Open Reactum tile content scales with keyboard size.** The action tile's flower
  mark and label now grow with the derived tile size instead of holding a fixed small
  size: the mark fills the space above the label up to about 46% of a Short tile and
  about 59% of a Tall tile on a phone-width screen, and the label scales from 11sp to
  16sp. The same sizing applies at every Short..Tall step and in both one-row and
  two-row layouts, identically in the live keyboard and the app preview.

## Changed

- **Tag chips morph in one motion.** Pressing, releasing, selecting, or deselecting a
  tag chip now animates a single corner radius across rest (12dp rounded rectangle),
  pressed (8dp), and selected (pill) instead of snapping for press and taking two
  steps to select. The morph snaps instantly under the system's reduced-motion setting.
- **Trailing-edge fades** now cover only the keyboard's tag-chip viewport and image
  strip; the library filter bar scrolls cleanly under the glass header.

## Fixed

- **Choppy tag chip press.** Pressing a selected or unselected chip no longer flashes
  back through the resting corner shape before settling (owner report 2027-01-01).
- **Tag filter fade over glass.** The library filter bar's edge gradient no longer
  reads as a bright band over the blurred header; the chip row simply clips at the
  screen edge.
- **Tiny Open Reactum tile content.** The flower mark and "Open Reactum" label no
  longer stay small inside a large tile at Medium..Tall keyboard sizes.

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
- The glass blur is GPU-rendered; emulator frame timings are not representative of a
  real phone, and a frame-timing pass on the owner's device is still pending.

## Deferred

- A blurred scrim behind the image editor sheet (Haze phase 3; needs cross-window
  capture verification on device).
- F-Droid metadata and screenshots.
- Replacing the bundled seed meme fixtures with a restore fixture.
- Import downsizing and a maximum-image-size setting.
- Video support. Images only, including animated GIFs.
- A Play Store release.

## Verification

65 unit tests (core 20, app 19, keyboard 22, keyboard-ui 4) and the instrumented
suites (234 app tests, 48 keyboard tests) passed on an Android 16 emulator on
2027-01-02, and the signed release build was checked for signer, version, and
baseline profile; an emulator smoke pass covered the Short/Tall and two-row Open
Reactum tile scaling, the preview drawer matching the live keyboard, the glass
library header and selection toolbar, the top-bar manage-tags action, and the
full-width chip row. Details, evidence, and remaining caveats:
[device verification](device-verification.md).
Doc links in the published release body are rewritten to tag-pinned absolute URLs
by the release workflow.
