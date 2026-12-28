# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Public product: anyone installs it. The typer uses the IME in any text field and picks
an image from the on-keyboard grid; the curator (same person or another) manages the
image library in the companion app — import, name, tag, reorder.

## Product Purpose

Reactum is an Android keyboard that shows user-curated images in a scrollable grid
and sends the chosen image to the target app.
Picking an image inserts it into the target app (commit-content when the field accepts
images, clipboard + prompt fallback otherwise). The companion app builds the library:
photo-picker and share-in import, naming, flat tags, drag-reorder, search/filter.
Success = curation stays effortless and insertion never blocks typing.

## Positioning

The library is the user's own and stays private: images live in app-private storage
behind a signature-permission-guarded ContentProvider (`com.reactum.library`), and the
IME is a pure client. A neighboring keyboard cannot copy the grid mechanism without
rebuilding the whole curated-library pipeline; curated images in the IME grid is the
mechanism, not a theme.

## Operating Context

Android 12+ (minSdk 31). IME chosen once in the system "On-screen keyboard" picker
(shown as "Reactum"); companion app for library management; share-in from Photos into
the library (quick or review mode); preview handle bar shows the grid from any app.

## Capabilities and Constraints

- Import: photo picker multi-select (JPEG/PNG/WebP/HEIC and animated GIF); videos
  rejected at pick time (image/* filter). Animated GIFs play in the grid (Coil GIF
  decoder) and carry the auto "GIF" smart tag. Stored as original bytes + Room metadata.
- Insertion: commit-content primary; clipboard `ClipData.newUri` + prompt fallback;
  rejection toast when the field refuses images. Secure fields must not crash.
- One global drag order (`images.position`, gap-free); single active tag filter;
  names not unique; flat tags.
- Pinned strings/URIs: prompt "Image copied — long-press the field and tap Paste.";
  rejection "This field doesn't accept images."; disabled-grid "Images can't be
  inserted here"; URIs `content://com.reactum.library/images[/id[/file]]`.
- Debug-only seeder button in Settings loads demo images from
  `app/src/debug/assets/seed_images` (idempotent, by file name).
- Undecided: accessibility standard (TalkBack bar not established yet).

## Brand Commitments

Name: Reactum. License: GPLv3, open-source distribution (F-Droid-friendly; no store
billing constraints). Licensing constraint: Morphe stack researched for inspiration
only — never copy Morphe source code.

## Evidence on Hand

- Seed/demo images: `app/src/debug/assets/seed_images/` (10 memes, pulled from the old
  branch) — real content for grid demoing.
- Product/architecture truth: `planning/implementation-plan.md`, `planning/research.md`.
- No testimonials, case studies, or press exist; do not fabricate.

## Product Principles

- Curation first: the user's images are the product; the app never substitutes stock art.
- Private by construction: library data never leaves app-private storage except through
  the signature-guarded provider.
- Never block typing: insertion degrades to clipboard fallback, then an explicit
  rejection message — crash-free in every field type.
- Native citizen: system IME contracts, Material You theming, system picker naming.

## Accessibility & Inclusion

Not established yet (user decision 2026-12-20: revisit later). Current state: basic
content descriptions on grid images; no TalkBack guarantee on the grid.