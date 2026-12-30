# Reactum 0.2 release notes

**Version 0.2** · 2026-12-30 · second public release

Release artifact: `reactum-0.2.apk`
`SHA-256: 813f32b46bad618c624a9a8efa7c64f3c2f213178bd40d51f56f4ee290694586`

This is the second public release of Reactum, an Android keyboard that lets you send
images from your own library into any app. Like 0.1, it ships as a FOSS release:
sideload the APK. A Play Store release is deferred, and an F-Droid listing is not
published yet. Source is on GitHub under GPLv3.

Updating from 0.1 needs no migration steps: install the APK over your existing
install and your library, tags, order, and settings stay where they are.

## Added

- **Library backup and restore.** Export your whole library — images, names, tags,
  order, and settings — as one backup file, and pick where it goes (local storage,
  a cloud drive, anything your system file picker can reach). Restore validates the
  file first, then offers **Merge** (add what's missing, keep your current library)
  or **Replace** (start from the backup). Progress, summary, and failure dialogs
  walk you through it. The backup file is a plain, unencrypted ZIP: it stays
  wherever you put it, so choose the destination accordingly.
- **Duplicate detection.** Imports — photo picker, share-in, and backup restore —
  skip images that are already in the library, matched by content hash, and report
  how many were imported, skipped, and failed.
- **Block keyboard screenshots.** An optional setting (default off) that makes
  screenshots and screen recording come out blank while the Reactum keyboard is
  open.

## Changed

- **Library header.** The library screen now shows the app title with a settings
  action (plus a developer menu in debug builds). The 0.1 search field and name
  filtering are **removed in 0.2**; tag filtering remains. A redesigned header
  search is planned for a later release (see Known issues).
- **Visual refresh.** New loading indicator, wavy progress in the backup dialogs,
  image-row edge fade in the keyboard, and a custom brand-flower hero on the empty
  library screen.
- **Reorder drag.** Dragging now shows a visible handle pill and lifts the dragged
  tile, so it's clearer what you're moving.
- **Clipboard fallback lifetime.** When Reactum copies an image for you to paste,
  the copy is marked sensitive on Android 13+ (the system hides its clipboard
  preview) and Reactum clears its own copy after 60 seconds — unless you've copied
  something else since.
- **Keyboard empty state.** The button reads "Open Reactum".

## Fixed

- **Reorder reliability.** Drag-reorder no longer crashes mid-drag, and the order
  no longer oscillates while you drag; the new order is saved once, when the drag
  stops.
- **Import failure messages.** Running out of storage or hitting a storage error
  now says so ("Not enough storage — free up space and try again.") instead of a
  generic failure.
- **Brand flower mark.** The monochrome flower now has its true hollow center, and
  the empty-state hero has better contrast.

## Known issues

- Library text search is not available in 0.2 (see Changed). Tag chips still
  filter the library and the keyboard.
- Backup files are unencrypted plain ZIPs. Anyone who can open the file can read
  the library it contains.
- Imports reject files over 50 MiB or 200 megapixels instead of downscaling them.
- The demo images bundled with debug builds keep their original baked-in dither
  pattern; the re-encode that would remove it was reverted to preserve their
  provenance.
- TalkBack grid behavior is sanity-checked only: tiles carry image-name
  descriptions and double-tap activation works, but spoken announcements and focus
  order are not exhaustively audited.
- With **Block keyboard screenshots** on, screen captures show a blank area where
  the keyboard is; the rest of the screen is unaffected.

## Deferred

- A two-row (column-major) keyboard layout.
- Video support. Images only in 0.2, including animated GIFs.
- A Play Store release and an F-Droid listing.
- The redesigned library header search.
- A two-state Import FAB (idea approved, not implemented).

## Verification

Unit tests (40), instrumented tests (248 across data/provider, UI/Compose, and
keyboard batches on an Android 16 emulator), and a signed release build were
verified on 2026-12-30, including the library backup export/restore round-trip.
The minified release build previously passed an R8 smoke pass on an Android 16
emulator; insertion behavior was verified on a physical device (Android 17),
including Commit Content and the clipboard fallback. Details, evidence, and
remaining caveats: [device verification](device-verification.md). Doc links in
the published release body are rewritten to tag-pinned absolute URLs by the
release workflow.
