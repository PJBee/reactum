# Reactum Privacy Policy

**Status: Release version for Reactum 0.2 (2026-12-30).**

Applies to Reactum 0.2 (2026-12-30).

Reactum ("the app") is an Android keyboard (input method) and image-library manager.
This policy describes what the app does and does not do with data. Every claim below was
verified against the shipped manifest and source code on 2026-12-30.

## Summary

**Reactum collects nothing. It has no network access at all.** Your images never leave
your device except where you explicitly choose to send them (e.g. pasting into another
app), or where Android's own backup feature copies them because you enabled device
backup.

## Data the app stores

| Data | Where | Who can read it |
|---|---|---|
| Images you import (photo picker or share-in) | App-private storage (`filesDir/images/`) | Reactum only |
| Image metadata: names, tags, order | App-private Room database (`reactum.db`) | Reactum only |
| Settings (theme, wallpaper colors, share-in mode, column count, keyboard height, block-keyboard-screenshots) | App-private preferences | Reactum only |
| Backup files you export | Wherever you choose via the system file picker, outside app storage | You and whatever the destination is (the file is a plain, unencrypted ZIP) |

The in-app **Export library** / **Import backup** feature (added in 0.2) writes that
backup ZIP only when you start it, from a file you pick, and reads only from a backup
file you pick. The ZIP contains your images, metadata, and settings, and is not
encrypted — Reactum never chooses the destination and never uploads it anywhere.

- **No collection, no analytics, no crash reporting, no advertising.** The app declares
  no `INTERNET` permission and contains no networking SDK; there is nothing to phone
  home even if the network were available.
- The library is exposed to other apps only through a ContentProvider
  (`com.reactum.library`) guarded by a **signature-level permission**: only apps signed
  with the Reactum certificate (i.e. Reactum itself) can query it. System share sheets
  and file hand-offs use non-exported, per-URI grants (`grantUriPermissions`).

## The keyboard (IME) and typed text

Reactum is an input method, and Android requires IMEs to process the text you type.
Reactum's IME:

- reads only your image library (to draw the grid of images) and your settings;
- **does not read, store, or transmit your typed text anywhere**. Insertion hands the
  chosen image to the target app via the system Commit Content API, or falls back to the
  system clipboard (with a user-visible prompt) when the field cannot accept images;
- marks that fallback clipboard copy as sensitive on Android 13+ (the system hides the
  clipboard preview) and clears its own copy after 60 seconds, unless you have copied
  something else since;
- disables its grid in password and other secure fields and cannot insert there;
- optionally blanks screenshots and screen recording while its keyboard window is open
  (**Block keyboard screenshots**, default off).

Android itself may offer OS-level typing features (e.g. on-device spellcheck or your
account's typing settings); those are governed by your device's OS policy, not by
Reactum.

## Backup

Two independent paths, both opt-in:

- **In-app backup (0.2).** You export a ZIP of your library (images, metadata,
  settings) to a destination you choose via the system file picker, and restore from a
  ZIP you pick. The file is plain and unencrypted; it lives wherever you put it, under
  that destination's rules. Reactum neither creates nor reads these files on its own.
- **Android backup.** The app manifest sets `allowBackup="true"` and defines no backup
  exclusions. If you have enabled Android backup (cloud backup or device-to-device
  transfer), Android, not Reactum, may include the image library and database in your
  encrypted device backup. Turning Android backup off keeps the library strictly
  on-device.

## Data shared with third parties

None. There is no third-party code that receives data, because there is no data flow off
the device and no third-party SDK that sends data off the device.

## Children

The app does not collect data from anyone, of any age.

## Changes

Material changes to this policy will be reflected here with a new date and, where
practical, noted in the app's release notes.

## Contact

Repository: <https://github.com/PJBee/reactum>, GPLv3-licensed (see `LICENSE` in the
project root). Report problems via the
[Issues page](https://github.com/PJBee/reactum/issues).