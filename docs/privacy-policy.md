# Reactum Privacy Policy

**Status: release version for the Reactum 0.1 FOSS beta. Owner sign-off is still
required before publishing or linking this policy anywhere.**

Last updated: 2026-12-28

Reactum ("the app") is an Android keyboard (input method) and image-library manager.
This policy describes what the app does and does not do with data. Every claim below was
verified against the shipped manifest and source code on 2026-12-28.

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
| Settings (theme, share-in mode, column count) | App-private preferences | Reactum only |

- **No collection, no analytics, no crash reporting, no advertising.** The app declares
  no `INTERNET` permission and contains no networking SDK; there is nothing to phone
  home even if the network were available.
- The library is exposed to other apps only through a ContentProvider
  (`com.reactum.library`) guarded by a **signature-level permission** — only apps signed
  with the Reactum certificate (i.e. Reactum itself) can query it. System share sheets
  and file hand-offs use non-exported, per-URI grants (`grantUriPermissions`).

## The keyboard (IME) and typed text

Reactum is an input method, and Android requires IMEs to process the text you type.
Reactum's IME:

- reads only your image library (to draw the grid of image keys) and your settings;
- **does not read, store, or transmit your typed text anywhere** — insertion hands the
  chosen image to the target app via the system Commit Content API, or falls back to the
  system clipboard (with a user-visible prompt) when the field cannot accept images;
- disables its grid in password and other secure fields and cannot insert there.

Android itself may offer OS-level typing features (e.g. on-device spellcheck or your
account's typing settings); those are governed by your device's OS policy, not by
Reactum.

## Backup

The app manifest sets `allowBackup="true"` and defines no backup exclusions. If you have
enabled Android backup (cloud backup or device-to-device transfer), Android — not
Reactum — may include the image library and database in your encrypted device backup.
Turning Android backup off keeps the library strictly on-device.

## Data shared with third parties

None. There is no third-party code that receives data, because there is no data flow off
the device and no third-party SDKs.

## Children

The app does not collect data from anyone, of any age.

## Changes

Material changes to this policy will be reflected here with a new date and, where
practical, noted in the app's release notes.

## Contact

Repository: <https://github.com/PJBee/reactum> — report issues via the
[Issues page](https://github.com/PJBee/reactum/issues).
(Repository: GPLv3-licensed; see `LICENSE` in the project root.)