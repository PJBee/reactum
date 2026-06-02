# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Phase 10 — Verification & polish

## Goal

Verify each scenario from the brainstorm. If a step fails, file a follow-up step before moving on.

## Steps

- [ ] **Step 1 — Smoke build & install** — `./gradlew installDebug`. App launches; Library shows empty state. minSdk = 28 (Android 9.0+); no need to test on API 26–27 devices.
- [ ] **Step 2 — IME enable flow** — Settings → "Enable keyboard" opens system IME settings; enable + select Reactum.
- [ ] **Step 3 — Import (Photo Picker)** — FAB → pick 3 images. Name pre-fill matches source filename. Custom-rename one. Clear one and verify save substitutes the formatted timestamp. Assign overlapping tags. Save. Pick an animated WebP file and verify it plays (native `AnimatedImageDecoder` on API 28+). Pick a GIF and verify it animates (coil-gif auto-registered via SPI). Pick a Pixel device image with numeric filename (e.g. `1000004393.png`) and verify MIME-type-based extension fallback works.
- [ ] **Step 4 — Library reorder + view mode** — drag thumbnails; toggle grid/list; restart app; preference survives.
- [ ] **Step 5 — IME picker round-trip** — Gmail Compose → switch to Reactum → view-mode preference matches → tap tag chip → tap image → image attaches inline. On Android 13–15 (opt-in predictive back): enable "Predictive back animations" dev option, swipe back gesture, verify IME dismisses cleanly via `BackHandler`. On Android 16+ (default predictive back): same swipe back gesture; system predictive back animation should dismiss IME automatically.
- [ ] **Step 6 — Clipboard fallback** — plain `EditText` test app → tap image → URI on clipboard + Snackbar.
- [ ] **Step 7 — Backspace** — type via another keyboard, switch to Reactum, tap backspace removes one char; long-press repeats until release.
- [ ] **Step 8 — Share-target import** — Photos → Share → Reactum → import flow appears with shared images.
- [ ] **Step 9 — Image detail rename** — open image, edit name; new name shows in library list view AND IME picker list view.
- [ ] **Step 10 — Delete** — delete an image; file removed from `filesDir/images/`; gone from picker.
- [ ] **Step 11 — Theme** — toggle Light/Dark/System; both surfaces recolor live. API 31+: change wallpaper → accent updates. Confirm edge-to-edge rendering: content draws behind status bar and navigation bar; system bars are transparent (gesture nav) or translucent scrim (3-button nav); no black bars on any API level.
- [ ] **Step 12 — Edge-to-edge rendering** — `enableEdgeToEdge()` called in Activity `onCreate()`. On API 28+: content extends behind system bars; status bar and navigation bar are transparent (gesture nav) or translucent scrim (3-button nav). IME composables handle `WindowInsets.ime` and `WindowInsets.systemBars` without double padding. No black bars on any API level.
- [ ] **Step 13 — Tag manager** — create/rename/delete a tag; cross-refs vanish; images remain.

## Dependencies

- Phase 9: all prior phases complete and buildable
