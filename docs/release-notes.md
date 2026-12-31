# Reactum 0.3.1 release notes

**Version 0.3.1** · 2026-12-30 · fourth public release

Release artifact: `reactum-0.3.1.apk`
`SHA-256: 1cad77f5e7a99267a2f6a22165a56e0517b3cd1914277901e7f06828e3c42256`

This is the fourth public release of Reactum, an Android keyboard that lets you send
images from your own library into any app. It is a fix-only release on top of 0.3:
the same FOSS sideload APK, GPLv3 on GitHub. Updating from 0.3 needs no migration
steps: install over your existing install and your library, tags, order, settings,
and backup files stay compatible.

## Fixed

- **Library header dead space is gone.** On the release build, the empty strip
  between the search magnifier and the settings gear could trap taps: tapping it
  raised the keyboard even though nothing was focused there, because the hidden
  collapsed search field could still take focus. The header actions now hug the
  gear, and the empty space is inert.

## Changed

- **Tag management action icon.** The library header's tag action now shows a stock
  tag glyph instead of a pencil, matching the icon set.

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
- Video support. Images only, including animated GIFs.
- A Play Store release.

## Verification

Unit tests (52) and the instrumented suites (236 app tests across the data and
UI/Compose batches, 32 keyboard) passed on an Android 16 emulator on 2026-12-30,
and the signed release build was checked for signer, version, and baseline
profile; an emulator smoke pass covered the inert header gap, the tag action, and
search open/close. Details, evidence, and remaining caveats:
[device verification](device-verification.md). Doc links in the published release
body are rewritten to tag-pinned absolute URLs by the release workflow.
