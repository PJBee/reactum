# Reactum 0.7.1 release notes

**Version 0.7.1** · 2027-01-02 · ninth public release

Release artifact: `reactum-0.7.1.apk`
`SHA-256: 97cdda71d0ac44630b630ff0e33dbca359c760fb49fb60913cb735457a2ab242`

This is the ninth public release of Reactum, an Android keyboard that lets you send
images from your own library into any app. It is a fix-only patch on top of 0.7: the
same FOSS sideload APK, GPLv3 on GitHub. Updating from 0.7 needs no migration steps:
install over your existing install and your library, tags, order, settings, and
backup files stay compatible.

## Fixed

- **Library canvas reaches the bottom edge.** The image grid now extends to the
  physical bottom of the screen behind the transparent navigation bar, in both
  gesture and 3-button modes, instead of stopping at the nav-bar top and leaving a
  dead canvas band at the scroll end. The last row, the import button, and the
  collapsed preview handle still clear the nav controls: they keep their seat above
  the navigation bar via the system inset.
- **Settings Rows buttons form one connected pill.** The Keyboard "Rows" 1/2
  toggle now uses the same tight 2dp seam as the Theme and Grid columns groups
  (instead of an 8dp gap that broke the connected-pill silhouette), the buttons
  fill their 48dp touch slots like the Grid columns, and the selection morph is
  damped with the standard motion scheme instead of overshooting.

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
suites (236 app tests, 48 keyboard tests) passed on an Android 16 emulator on
2027-01-02, and the signed release build was checked for signer, version, and
baseline profile; an emulator smoke pass covered the full-bleed library canvas
behind the navigation bar in gesture and 3-button modes and the connected Rows
pill, in dark theme. Details, evidence, and remaining caveats:
[device verification](device-verification.md). Doc links in the published release
body are rewritten to tag-pinned absolute URLs by the release workflow.
