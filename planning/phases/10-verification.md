# Phase 10 — Verification & polish

## Goal

Verify each scenario from the brainstorm. If a step fails, file a follow-up step before moving on.

## Steps

- [ ] **Step 1 — Smoke build & install** — `./gradlew installDebug`. App launches; Library shows empty state.
- [ ] **Step 2 — IME enable flow** — Settings → "Enable keyboard" opens system IME settings; enable + select Reactum.
- [ ] **Step 3 — Import (Photo Picker)** — FAB → pick 3 images. Name pre-fill matches source filename. Custom-rename one. Clear one and verify save substitutes the formatted timestamp. Assign overlapping tags. Save.
- [ ] **Step 4 — Library reorder + view mode** — drag thumbnails; toggle grid/list; restart app; preference survives.
- [ ] **Step 5 — IME picker round-trip** — Gmail Compose → switch to Reactum → view-mode preference matches → tap tag chip → tap image → image attaches inline.
- [ ] **Step 6 — Clipboard fallback** — plain `EditText` test app → tap image → URI on clipboard + Snackbar.
- [ ] **Step 7 — Backspace** — type via another keyboard, switch to Reactum, tap backspace removes one char; long-press repeats until release.
- [ ] **Step 8 — Share-target import** — Photos → Share → Reactum → import flow appears with shared images.
- [ ] **Step 9 — Image detail rename** — open image, edit name; new name shows in library list view AND IME picker list view.
- [ ] **Step 10 — Delete** — delete an image; file removed from `filesDir/images/`; gone from picker.
- [ ] **Step 11 — Theme** — toggle Light/Dark/System; both surfaces recolor live. API 31+: change wallpaper → accent updates.
- [ ] **Step 12 — Tag manager** — create/rename/delete a tag; cross-refs vanish; images remain.

## Dependencies

- Phase 9: all prior phases complete and buildable
