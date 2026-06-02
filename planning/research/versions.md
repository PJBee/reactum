# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Dependency Versions (as of May 2026)

## Core

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| AGP (Android Gradle Plugin) | 9.2.0 | April 2026 | https://developer.android.com/build/releases/agp-9-2-0-release-notes |
| Kotlin | 2.3.21 | April 23, 2026 | https://kotlinlang.org/docs/releases.html |
| KSP | 2.3.7 | April 2026 | https://github.com/google/ksp/releases |
| Gradle | 9.5.0 | May 5, 2026 | https://gradle.org/releases/ (AGP 9.2.0 minimum is 9.4.1; 9.5.0 is forward-compatible) |
| JDK | 17 | — | AGP 9.x minimum |

## Jetpack Compose

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| Compose BOM | 2026.04.01 | April 2026 | https://android-developers.googleblog.com/2026/04/jetpack-compose-april-2026-updates.html |
| Compose core modules | 1.11.0 | April 2026 | BOM mapping |
| Compose Material3 | 1.4.0 | April 2026 | https://developer.android.com/jetpack/androidx/releases/compose-material3 (BOM mapping) |
| Navigation Compose | 2.9.8 | April 22, 2026 | https://developer.android.com/jetpack/androidx/releases/navigation |
| Activity Compose | 1.13.0 | March 11, 2026 | https://developer.android.com/jetpack/androidx/releases/activity |
| Lifecycle (runtime, compiler, viewmodel, savedstate) | 2.10.0 | November 19, 2025 | https://developer.android.com/jetpack/androidx/releases/lifecycle |
| SavedState | 1.4.0 | November 5, 2025 | https://developer.android.com/jetpack/androidx/releases/savedstate |
| Foundation | 1.11.0 | April 2026 | BOM mapping |
| Ui | 1.11.0 | April 2026 | BOM mapping |
| Animation | 1.11.0 | April 2026 | BOM mapping |

## Persistence & Storage

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| Room | 2.8.4 (stable) | November 19, 2025 | https://developer.android.com/jetpack/androidx/releases/room |
| Room 3.0 | 3.0.0-alpha03 | April 8, 2026 | https://developer.android.com/jetpack/androidx/releases/room3 (NOT YET STABLE) |
| DataStore Preferences | 1.2.1 | March 11, 2026 | https://developer.android.com/jetpack/androidx/releases/datastore |
| SQLite | 2.6.2 | 2026 | https://developer.android.com/jetpack/androidx/releases/sqlite |

## Image Loading

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| Coil 3 (coil-compose, coil-network-okhttp) | 3.4.0 | February 24, 2026 | https://github.com/coil-kt/coil |
| Coil GIF (coil-gif) | 3.4.0 | February 24, 2026 | https://coil-kt.github.io/coil/gifs/ |

## Kotlin Libraries

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| kotlinx-coroutines | 1.11.0 | May 8, 2026 | https://github.com/Kotlin/kotlinx.coroutines/releases |
| kotlinx-coroutines-android | 1.11.0 | May 8, 2026 | Same |
| kotlinx-serialization-json | 1.11.0 | April 2026 | https://github.com/Kotlin/kotlinx.serialization/releases (based on Kotlin 2.3.20) |
| kotlinx-serialization-plugin | 2.3.21 | April 23, 2026 | Matches Kotlin version |

## UI/UX

| Dependency | Version | Release Date | Source |
|---|---|---|---|
| sh.calvin.reorderable | 3.1.0 | April 20, 2026 | https://github.com/Calvin-LL/Reorderable/releases |

## SDK Levels

| Setting | Value | Notes |
|---|---|---|
| compileSdk | 36 | Android 16 (API 36), required by AGP 9.x |
| targetSdk | 36 | Android 16 (API 36), Google Play requirement from Aug 2026 |
| minSdk | 28 | Android 9.0 (API 28) — AnimatedImageDecoder support |

## Notes

- **Room 3.0** is still alpha (3.0.0-alpha03 as of April 2026). Use Room 2.8.4 for stable builds. Room 2.x is in maintenance mode but will receive bug fixes until Room 3.0 stabilizes. Room 3.0 requires KSP, coroutines-only DAOs, and uses package `androidx.room3`.
- **KSP2** is enabled by default starting with KSP 2.0.0. KSP1 is deprecated and will not support Kotlin 2.3.0+ or AGP 9.0+.
- **Compose 1.12.0** will upgrade compileSdk to 37. Stay on 1.11.x for compileSdk 36.
- **Material3** 1.4.0 is stable (matches Compose BOM 2026.04.01). 1.5.0-alphaXX exists but is not stable.
- **DataStore 1.3.0** is in alpha (1.3.0-alpha07 as of April 2026, adds Tink-based encryption). Use 1.2.1 stable.
- **kotlinx-coroutines 1.11.0** is now stable (released May 8, 2026), replacing the previous 1.10.2 stable line.
- **AGP 9.2.0** requires minimum Gradle 9.4.1. Gradle 9.5.0 (May 5, 2026) is the latest stable and is forward-compatible.
- **Lifecycle 2.11.0-beta01** (April 22, 2026) bumps Compose compileSdk to 37 — stay on 2.10.0 stable for compileSdk 36 alignment.
