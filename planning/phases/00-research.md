# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Phase 0 — Research modern Android app design & best practices

## Goal

Pin down concrete, current-as-of-2026 guidance for the choices the brainstorm makes. Each step is one targeted lookup → one notes file in `planning/research/`. Notes files are short (≤ 1 page), bullet-form, with source URLs. They feed every later phase.

For each step: WebSearch + WebFetch primary sources (developer.android.com, m3.material.io, android.googlesource.com, Compose release notes, library README/CHANGELOG). Distill to a notes file. Do not invent practices — if a topic is unsettled, say so.

## Steps

- [x] **Step 1 — `research/versions.md`** — current stable versions for: AGP, Kotlin, KSP, Compose BOM, Material3, Activity-Compose, Navigation-Compose, Lifecycle, Room, DataStore, Coil 3 (+ coil-gif), kotlinx-coroutines, kotlinx-serialization, sh.calvin.reorderable. One row per dep with version + release date + link. This file drives `gradle/libs.versions.toml`.
- [x] **Step 2 — `research/min-target-sdk.md`** — confirm `minSdk = 28` is correct (AnimatedImageDecoder support); latest stable `compileSdk` / `targetSdk`; behavior changes in the latest two API levels that affect IMEs, FileProvider, foreground activities from background, and edge-to-edge.
- [x] **Step 3 — `research/ime-best-practices.md`** — `InputMethodService` lifecycle, `InputConnection` / `InputContentInfoCompat`, `EditorInfoCompat.getContentMimeTypes`, `commitContent` flag semantics, edge-to-edge in IMEs, predictive back in IMEs, IME visibility APIs. Cross-reference FlorisBoard `~/Projects/florisboard/` for their patterns; cite specific files.
- [x] **Step 4 — `research/compose-in-ime.md`** — wiring `LifecycleOwner` / `ViewModelStoreOwner` / `SavedStateRegistryOwner` to a non-Activity window; `setViewTreeXxxOwner` extensions; `AbstractComposeView` inside an IME window; common gotchas (window tokens, recomposition on rotation, theme propagation).
- [x] **Step 5 — `research/material3-design.md`** — current Material 3 (Material You) guidance for: dynamic color on API 31+, fallback palettes, Material 3 Expressive components if relevant, segmented buttons, `FilterChip`, top app bar variants. Note any Compose `material3` APIs marked experimental.
- [x] **Step 6 — `research/material3-carousel.md`** — Material 3 carousel API in Compose (`HorizontalUncontainedCarousel`, `HorizontalMultiBrowseCarousel`, item shapes, snap behavior). Confirm it's stable in the chosen Compose version; otherwise pick fallback (`HorizontalPager`).
- [x] **Step 7 — `research/photo-picker-and-share.md`** — `ActivityResultContracts.PickMultipleVisualMedia`, photo-picker availability/back-port; `ACTION_SEND` / `ACTION_SEND_MULTIPLE` intent filters with `image/*`; URI permission grants; reading `OpenableColumns.DISPLAY_NAME`.
- [x] **Step 8 — `research/fileprovider-and-commitcontent.md`** — `FileProvider` setup for `commitContent`, temporary read-permission grants, `INPUT_CONTENT_GRANT_READ_URI_PERMISSION`, animated WebP / GIF MIME types accepted by Gmail / Messages / WhatsApp / Slack as of 2026.
- [x] **Step 9 — `research/coil3-animated.md`** — Coil 3 setup (`ImageLoader.Builder`), `coil-gif` / `AnimatedImageDecoder` registration, recommended pattern for sharing one `ImageLoader` across app + IME process boundaries (same process, but different `Context`s).
- [x] **Step 10 — `research/room-ksp.md`** — current Room + KSP wiring, schema export, `@Transaction` patterns, `Flow`-returning queries, junction tables with `@Relation`, multi-table reactive queries. Confirm KSP2 status.
- [x] **Step 11 — `research/datastore-prefs.md`** — `androidx.datastore.preferences` patterns: typed wrappers, `DataStore<Preferences>` singleton scope, `collectAsStateWithLifecycle` integration.
- [x] **Step 12 — `research/navigation-typesafe.md`** — Navigation-Compose type-safe routes via `@Serializable`, deep links to `@Serializable` destinations, passing `List<String>` args.
- [x] **Step 13 — `research/edge-to-edge.md`** — `enableEdgeToEdge()`, `SystemBarStyle.auto(...)`, status/nav bar contrast, IME insets via `WindowInsets.ime`.
- [x] **Step 14 — `research/predictive-back.md`** — `enableOnBackInvokedCallback`, `BackHandler` in Compose, IME-side back gesture handling.
- [x] **Step 15 — `research/reorderable-grids.md`** — `sh.calvin.reorderable` API for `LazyVerticalGrid` (`rememberReorderableLazyGridState`), drag-handle vs. long-press initiation, haptics integration.
- [x] **Step 16 — `research/florisboard-references.md`** — concrete file paths in `~/Projects/florisboard/` to mirror: `LifecycleInputMethodService.kt`, `ImeRootView.kt`, `EditorInstance.kt`, `Routes.kt`, theming. One bullet per file with the lesson taken.
- [x] **Step 17 — `research/service-locator.md`** — service-locator vs Hilt/Koin tradeoffs in 2026; idiomatic `Context.xxx()` extensions; testing patterns; known pitfalls (leaked `Application` references in long-lived flows).
- [x] **Step 18 — `research/accessibility.md`** — `contentDescription` requirements for image-only UI, TalkBack expectations on a custom IME, focus order, minimum touch targets.
- [x] **Step 19 — `research/research-summary.md`** — one-page rollup: confirmed versions, any decisions that diverge from the brainstorm, open questions to flag to the user before Phase 1. Coding only starts once this file is reviewed.

## Acceptance

Every notes file exists, `research-summary.md` lists no blocking unknowns. If a topic returns "unsettled" or contradicts the brainstorm, surface it (don't paper over it).
