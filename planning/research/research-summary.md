# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Reactum — Research Summary (Step 19)

> One-page rollup of confirmed versions, key decisions, brainstorm divergences, and open questions for Phase 1 review.

## Confirmed Versions (as of May 2026)

| Dependency | Version | Note |
|---|---|---|
| AGP | 9.2.0 | Requires JDK 17, compileSdk 36 |
| Kotlin | 2.3.21 | |
| KSP | 2.3.7 (KSP2 default) | KSP1 deprecated; Kotlin 2.3+ requires KSP2 |
| Gradle | 9.4.1 | AGP 9.2.0 compatible |
| Compose BOM | 2026.04.01 | Core modules 1.11.0, Material3 1.4.0 |
| Navigation Compose | 2.9.8 | Type-safe `@Serializable` routes (confirmed) |
| Activity Compose | 1.13.0 | `enableEdgeToEdge()`, `BackHandler` |
| Lifecycle | 2.10.0 | `lifecycle-service` for IME |
| Room | 2.8.4 (stable) | **Not** 3.0 (alpha03) |
| DataStore Preferences | 1.2.1 | 1.3.0 is alpha |
| SQLite | 2.6.2 | |
| Coil 3 | 3.4.0 | `coil-gif` auto-registered via SPI |
| kotlinx-coroutines | 1.11.0 | stable (May 8, 2026) |
| SavedState | 1.4.0 | |
| kotlinx-serialization-json | 1.11.0 | |
| sh.calvin.reorderable | 3.1.0 | `LazyVerticalGrid` support |
| **compileSdk** | **36** | Android 16 |
| **targetSdk** | **36** | Google Play requirement from Aug 2026 |
| **minSdk** | **28** | Android 9.0+ (API 28+); eliminates AnimatedImageDecoder API gap |

## Key Decisions Confirmed by Research

- **KSP2 enabled by default** — Room 2.8+ targets Kotlin 2.0+, KSP1 won't support Kotlin 2.3+ or AGP 9.x.
- **Room 2.8.4 stable** — Room 3.0 is alpha03; stick with 2.8.4 until stable.
- **coil-gif auto-registered** via SPI — no manual `.components {}` block needed just to enable GIF support.
- **Singleton ImageLoader with `Application` context** — shared across app + IME process boundaries via `SingletonImageLoader.Factory`.
- **`sh.calvin.reorderable` 3.1.0** supports `LazyVerticalGrid` with `rememberReorderableLazyGridState`.
- **`enableOnBackInvokedCallback="true"`** required on `<application>` for Android 13–15; Android 16 makes predictive back default for targetSdk 36+ apps.
- **Edge-to-edge mandatory** for targetSdk 36+ — `enableEdgeToEdge()` in each Activity; IME composables must handle `WindowInsets.ime` and `WindowInsets.systemBars`.
- **IME is exempt** from foreground service background-start restrictions on Android 12+.
- **`@Serializable` type-safe navigation** confirmed working with Navigation Compose 2.9.8.
- **Service-locator pattern** — no DI framework; `Context.imageRepository()` extensions on Application.

## Divergences from Brainstorm

- **No change** — all brainstorm decisions are consistent with research findings. The research confirms the brainstorm's architecture choices (Compose in IME via FlorisBoard pattern, Coil 3 with `coil-gif`, Room + KSP, DataStore prefs, service-locator, `sh.calvin.reorderable`, Photo Picker share-target, `commitContent()` + clipboard fallback, edge-to-edge, Material 3 dynamic color).

## Open Questions / Topics to Flag

- **Android 16 predictive back for IME picker**: **Resolved — single-screen IME with explicit `BackHandler`.** IME picker has no internal navigation (tap to insert, no detail view). `BackHandler` used only to dismiss the IME cleanly on all Android versions. System predictive back gesture also dismisses the IME automatically.
- **Edge-to-edge in IME window**: The brainstorm calls `WindowCompat.setDecorFitsSystemWindows(window.window, false)` in `onCreate()`. Research confirms `enableEdgeToEdge()` should be used instead (backwards compatible to API 21). **Action: use `enableEdgeToEdge()` in `LifecycleInputMethodService` base class.**
- **Animated WebP on API 26–27**: **Resolved — minSdk raised to 28.** `AnimatedImageDecoder` is available on API 28+, so animated WebP works natively without third-party libraries or ProGuard rules.
- **Photo picker `DISPLAY_NAME` on Android 14+**: Pixel devices may return numeric filenames (e.g., `1000004393.png`) instead of the original. Brainstorm's name pre-fill logic needs a fallback to MIME-type-based extension. **Action: ensure `ImageFileStore` or import flow appends extension from MIME type when `DISPLAY_NAME` lacks one.**
- **`@Transaction` on DAO methods**: Research confirms `@Transaction` is mandatory on DAO methods with `@Relation` queries. Brainstorm's `ImageDao` needs this on `imagesForTagsAny()` if it uses `@Relation`.
- **Compose 1.12.0 upgrade**: Compose 1.12.0 will require compileSdk 37. Brainstorm's Compose 1.11.x is correct for now, but plan for upgrade path.

## Resolved Topics

- **Animated WebP on API 26–27** — **Resolved**: minSdk raised to 28, which brings in native `AnimatedImageDecoder` support. Full animated WebP + GIF on all supported devices.
- **IME picker `BackHandler` behavior** — **Resolved**: Single-screen IME (no internal navigation). Explicit `BackHandler` for clean IME dismissal; system predictive back also handled automatically.
