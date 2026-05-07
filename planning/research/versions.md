# Dependency Versions (as of May 2026)

## Core

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| AGP (Android Gradle Plugin) | 9.2.0 | April 2026 | https://developer.android.com/build/releases/agp-9-2-0-release-notes |
| Kotlin | 2.3.21 | May 2026 | https://kotlinlang.org/docs/releases.html |
| KSP | 2.3.7 | May 2026 | https://github.com/google/ksp |
| Gradle | 9.4.1 | April 2026 | AGP 9.2.0 compatibility |
| JDK | 17 | — | AGP 9.x minimum |

## Jetpack Compose

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| Compose BOM | 2026.04.01 | April 2026 | https://android-developers.googleblog.com/2026/04/jetpack-compose-april-2026-updates.html |
| Compose core modules | 1.11.0 | April 2026 | BOM mapping |
| Compose Material3 | 1.31.0 | April 2026 | https://developer.android.com/jetpack/androidx/releases/compose-material3 |
| Navigation Compose | 2.9.0 | April 2026 | https://developer.android.com/jetpack/androidx/releases/navigation |
| Activity Compose | 1.10.1 | March 2026 | https://developer.android.com/jetpack/androidx/releases/activity |
| Lifecycle (runtime, compiler, viewmodel, savedstate) | 2.9.0 | April 2026 | https://developer.android.com/jetpack/androidx/releases/lifecycle |
| SavedState | 1.2.0 | April 2026 | BOM mapping |
| Foundation | 1.8.1 | April 2026 | BOM mapping |
| Ui | 1.8.1 | April 2026 | BOM mapping |
| Animation | 1.8.1 | April 2026 | BOM mapping |

## Persistence & Storage

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| Room | 2.8.7 (stable) | March 2026 | https://developer.android.com/jetpack/androidx/releases/room |
| Room 3.0 | 3.0.0-alpha04 | May 2026 | https://developer.android.com/jetpack/androidx/releases/room3 (NOT YET STABLE) |
| DataStore Preferences | 1.1.2 | January 2025 | https://developer.android.com/jetpack/androidx/releases/datastore |
| SQLite | 2.5.0 | January 2025 | https://developer.android.com/jetpack/androidx/releases/sqlite |

## Image Loading

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| Coil 3 (coil-compose, coil-network-okhttp) | 3.4.0 | 2026 | https://github.com/coil-kt/coil |
| Coil GIF (coil-gif) | 3.4.0 | 2026 | https://coil-kt.github.io/coil/gifs/ |

## Kotlin Libraries

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| kotlinx-coroutines | 1.10.2 | 2025 | https://github.com/Kotlin/kotlinx.coroutines (1.11.0-rc02 is RC, not stable) |
| kotlinx-coroutines-android | 1.10.2 | 2025 | Same |
| kotlinx-serialization-json | 1.11.0 | April 2026 | https://github.com/Kotlin/kotlinx.serialization/releases (based on Kotlin 2.3.20) |
| kotlinx-serialization-plugin | 2.3.21 | May 2026 | Matches Kotlin version |

## UI/UX

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| sh.calvin.reorderable | 3.1.0 | April 2026 | https://github.com/Calvin-LL/Reorderable/releases |

## SDK Levels

| Setting | Value | Notes |
|---|---|---|
| compileSdk | 36 | Android 16 (API 36), required by AGP 9.x |
| targetSdk | 36 | Android 16 (API 36), Google Play requirement from Aug 2026 |
| minSdk | 26 | Android 8.0 (API 26) — see research/min-target-sdk.md |

## Notes

- **Room 3.0** is still alpha (3.0.0-alpha04 as of May 2026). Use Room 2.8.7 for stable builds. Room 2.x is in maintenance mode but will receive bug fixes until Room 3.0 stabilizes. Room 3.0 requires KSP, coroutines-only DAOs, and uses package `androidx.room3`.
- **KSP2** is enabled by default starting with KSP 2.0.0. KSP1 is deprecated and will not support Kotlin 2.3.0+ or AGP 9.0+.
- **Compose 1.12.0** will upgrade compileSdk to 37. Stay on 1.11.x for compileSdk 36.
- **Material3** 1.31.0 is stable. Some APIs like `@ExperimentalMaterial3Api` markers exist but the library itself is stable.
- **DataStore 1.3.0** is in alpha. Use 1.1.2 stable.
- **kotlinx-coroutines 1.11.0** is RC. Use 1.10.2 stable.
