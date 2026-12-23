# Smart tags — criteria-driven membership (v1: "GIF")

Date: 2026-12-23 · Status: designed via grilling session (Q1–Q11 answered); pending final approval

## Intent

Tags whose membership is defined by criteria, not manual assignment: a "GIF" tag that
automatically includes every animated image. Criteria are parameter-aware so future
predicates ("larger than N MB", "landscape wider than 2:1") are data, not code.

## Decisions (settled in grilling)

1. **Derived, not materialized.** Membership is computed on the fly whenever the tag list
   or a filter is evaluated. Images never receive real tag rows for smart tags; no
   background jobs (none exist in the repo — no WorkManager).
2. **Detection: decode-based.** New `isAnimated` column on `images`, set at import via
   `ImageDecoder` (`AnimatedImageDrawable` / frameCount > 1 — the importer already decodes
   for dimensions). DB migration v1→v2 with one-time backfill of existing images.
3. **Storage: `SmartTagEntity` table now** (id, unique name, predicate type, params) —
   seeded with the "GIF" built-in; prepared for user-created smart tags later.
4. **v1 scope: one built-in, named "GIF"** (user's choice — shorter than "Animated").
   Decode-based detection also catches animated WebP/AVIF.
5. **Placement:** smart tags pinned to the FRONT of the tag list (alphabetical among
   themselves); manual tags behind in existing order.
6. **Editor:** smart tags hidden from the image editor's tag picker; their names are
   reserved — manual assignment is rejected (one source of truth: criteria).
7. **Filtering:** smart tags are fully filterable in the companion grid and the keyboard
   preview, like manual tags.
8. **Provider-side evaluation:** the ContentProvider evaluates criteria in SQL and attaches
   the smart-tag name to each matching row's `tags` column (unit-separator joined). The
   keyboard derives chips/filters from that column — it gets the "GIF" chip and filtering
   with ZERO keyboard changes. The companion UI reads the same SQL-backed source, so
   companion and keyboard can never disagree.
9. **Visual distinction:** smart-tag chips use `tertiaryContainer` / `onTertiaryContainer`
   (deeper, distinct hue vs user tags' `secondaryContainer`). TagManager shows a "Smart"
   section header with the same deeper tint on rows. Color alone is the signal.

## Approaches considered

- Derived vs materialized tags → derived (no sync bugs, no jobs; re-evaluation trivial at
  library scale).
- MIME/extension detection vs decode-based → decode-based (MIME misses animated WebP and
  can't honestly be named "Animated"; decode is nearly free at import where ImageDecoder
  already runs).
- Code-defined criteria vs DB table → DB table now (user: prepare for user-created tags).

## Goals / non-goals

- Goal: v1 "GIF" smart tag end-to-end (schema, import detection, repository, provider,
  companion UI, keyboard filtering) + parameter-aware criteria engine.
- Non-goals: user-created smart-tag UI, additional built-ins, changes to animation
  playback (Coil already animates supported formats).

## Left to the builder

- Migration backfill strategy (decode all existing images once vs lazy).
- Predicate encoding in `SmartTagEntity` (enum + params column vs JSON).
- TagManager "Smart" section UI details; chip-color application points (library chips,
  keyboard `KeyboardTagChips`).
- Tests: migration/backfill, provider cursor includes smart-tag names, editor hides smart
  tags, list ordering, keyboard filtering unchanged mechanics.
- `exportSchema = true` — update the exported schema artifact with v2.

## Risks

- Backfill cost on large libraries (bounded: one decode pass).
- Provider cursor shape unchanged (tags string) — keyboard compatibility preserved by
  design (decision 8).