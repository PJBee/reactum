# Reactum 0.4 release notes

**Version 0.4** · 2026-12-31 · fifth public release

Release artifact: `reactum-0.4.apk`
`SHA-256: 1b3cb59a591e847e915c4b1092529d831740cd9d5de4fdd9d8926d6e120bc78d`

This is the fifth public release of Reactum, an Android keyboard that lets you send
images from your own library into any app. It is a motion and polish release on top
of 0.3.1: the same FOSS sideload APK, GPLv3 on GitHub. Updating from 0.3.1 needs no
migration steps: install over your existing install and your library, tags, order,
settings, and backup files stay compatible.

## Added

- **A motion pass across the app.** Chip selection now morphs between its shapes on
  every chip row (library filters, tag manager, keyboard tag bar), selection
  toolbars, banners, and badges fold in and out, list and grid reflows glide instead
  of snapping, renaming a tag morphs its row, the empty library fades through, and
  the keyboard's helper strip slides and fades. Dialogs stay at the platform
  default, and everything snaps instantly when the system asks for reduced motion.
- **Keyboard action row: previous keyboard.** The row's app button is gone and
  backspace is gone too. A "Previous keyboard" button sits on the right: tap it to
  return to the input method you used before, or long-press to open the system
  keyboard picker. An "Open Reactum" flower button takes the left seat and opens
  the app's library.
- **Debug builds:** the Test keyboard screen gains an input-method picker button
  (compact, right-aligned) and retracts the keyboard when you leave the screen.

## Changed

- **Full-bleed image strip.** The keyboard's image strip now runs edge to edge with
  its own inner padding, and horizontal rows fade at the trailing edge only (soft
  24dp fade on the keyboard, 40dp in the library) instead of on both sides.
- **Import and share summaries.** The result line reads "Imported · Skipped ·
  Failed" with capitalized labels, and the skipped count is terser.
- **Settings backup row** is named "Back up library and settings" to match what the
  backup file actually contains (library, tags, order, and settings).

## Fixed

- **Keyboard height.** The image strip's row slot is sized to one strip row, so the
  keyboard no longer reserves extra height when the strip is empty or filtered.
- **Edge fades.** Trailing-only fades replaced the earlier both-sides fades, which
  could dim the first and last tiles at rest.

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
- Keyboard action-row follow-ups: an "Open Reactum" tile at the end of the image
  strip, then swapping the row's flower button for a hide-keyboard button.

## Verification

Unit tests (55) and the instrumented suites (226 app tests, 34 keyboard tests)
passed on an Android 16 emulator on 2026-12-31, and the signed release build was
checked for signer, version, and baseline profile; an emulator smoke pass covered
the action row, the compact keyboard, the image strip, and the debug picker.
Details, evidence, and remaining caveats: [device verification](device-verification.md).
Doc links in the published release body are rewritten to tag-pinned absolute URLs
by the release workflow.
