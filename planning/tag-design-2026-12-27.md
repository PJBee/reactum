# Tag manager design — settled spec (grill 2026-12-27)

Date: 2026-12-27
Status: SETTLED (user-confirmed via grilling rounds 1–2, 2026-12-27)
Implementation: IMPLEMENTED (2026-12-27) — see the workstream commit; stable-M3 motion (spring on
the kebab anchor + AnimatedVisibility spawn), no morphing-menu API exists in material3 1.5.0.

## Settled decisions

1. Manual tag rows: calm cards — name + image count; drag handle left; trailing kebab menu (Rename / Delete) with a stable-M3-1.5.0-API spring/morph open animation. No always-visible inline field or trash icon anymore.
2. Smart tags: pinned block at top of the list, read-only (sparkle icon; **user override 2026-12-27:** `primaryContainer` tint instead of tertiary — no orange accent anywhere; the sparkle icon alone carries smart identity), NO handle/menu/rename/delete (existing design decision 9 reaffirmed) — EXCEPT the per-tag "Show on keyboard" visibility Switch added 2026-12-27 (trailing, with a "Show on keyboard" caption; flips `smart_tags.hiddenOnKeyboard`, Room v4). Keyboard-only scope: a hidden tag leaves the IME chip row and the preview drawer (provider subselect + `observeKeyboardVisibleTagNames`), while the library filter bar and this manager keep listing it; matching images stay under "All". No control to move the block. **Override 2026-12-27 (same day):** the inert "Smart" section label was removed (block pinned at top with a little top padding reads intentional); smart and manual row titles align column-to-column (same leading seat: 8dp row padding + 24dp icon padded 8dp + 8dp gap); the kebab DropdownMenu is anchored UNDER its icon (own Box), not the row's top-start.
3. Manual order persists and DRIVES chip order in library + keyboard chip rows (smart block first, then manual order). Reorder handles exist only in the tag manager.
4. New tag: FAB spawns an inline editable row with an animated spawn (row materializes with field focused); rules: trim whitespace, reject empty, reject case-insensitive duplicates with inline error. New tags append to end of manual list.
5. ALL tag-creation paths (tag manager, editor sheet, import flow) must route through ONE repository entry point carrying the validation above.
6. Delete: existing count-aware confirm dialog retained (repository.deleteTag cascade via Room FK).
7. Typing paradox (Reactum as default IME covers in-app text fields): when ANY in-app text field gains focus while Reactum is the default IME, show an inline helper strip above it — copy along the lines of "Reactum is your keyboard — pick another to type" + a button opening the system IME picker (one tap). Applies app-wide: tag manager rename/new, library search, editor sheet fields.
8. Library tag bar cleanup: the edit (pencil) affordance becomes a trailing 48dp seat OUTSIDE the horizontally scrolling chip row, with a page-colored (surfaceContainer) gradient fade so chips scroll beneath it; no clipping, no floating overlay.
9. Motion budget: stable M3 1.5.0 APIs only for the morph/spawn animations; if experimental expressive APIs would buy materially more, REPORT before opting in (docs-first rule).
10. Out of scope this pass: layout/motion redesign elsewhere, tag criteria editing.

## Grill record (rounds 1–2, condensed)

- R1 Q1 kebab vs inline → user: kebab + cool opening morph.
- R1 Q2 reorder payoff → chip order.
- R1 Q3 creation rules → user: yes + animated spawn instead of dialog.
- R1 Q4 smart untouched → yes.
- R2 Q1 smart position → "fine for now" (pinned).
- R2 Q2 typing paradox → option (b) helper strip.
- R2 Q3 animation budget → stable APIs, report experimental value.
- R2 Q4 creation elsewhere → "no they should all use the same path" (single repo entry point).

Open at close: exact helper-strip copy; kebab morph implementation detail; experimental-motion value report.