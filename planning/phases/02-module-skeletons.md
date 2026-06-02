# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Phase 2 — Module skeletons

## Goal

Each module compiles empty so later steps slot files in.

## Steps

- [x] **Step 1 — `source/api/build.gradle.kts`** — `com.android.library` (must allow `android.net.Uri` per the brainstorm contract) + KSP. No other Android deps. Dep: `kotlinx-coroutines-core`. `namespace = "app.pjb.reactum.source.api"`. Empty `AndroidManifest.xml`.
- [x] **Step 2 — `source/local/build.gradle.kts`** — `com.android.library`. Depends on `:source:api`, `:lib:data`. `namespace = "app.pjb.reactum.source.local"`.
- [x] **Step 3 — `lib/data/build.gradle.kts`** — `com.android.library` + `ksp` (KSP2 is default since early 2025). Deps: Room 2.8.4 stable (room-runtime, room-ktx, room-compiler via `ksp`, NOT 3.0 alpha), DataStore 1.2.1 stable (datastore-preferences, NOT 1.3.0 alpha), kotlinx-coroutines. `namespace = "app.pjb.reactum.lib.data"`.
- [x] **Step 4 — `lib/compose/build.gradle.kts`** — `com.android.library` + `compose-compiler` plugin. `buildFeatures.compose = true`. Deps: Compose BOM, ui, material3, foundation, lifecycle-runtime-compose, coil-compose, coil-gif (auto-registered via SPI, no manual `.components {}` block needed), sh.calvin.reorderable. Depends on `:lib:data`, `:source:api`. `namespace = "app.pjb.reactum.lib.compose"`.
- [x] **Step 5 — `app/build.gradle.kts`** — `com.android.application` + `ksp` (KSP2 is default) + `kotlin-serialization` + `compose-compiler`. `applicationId = "app.pjb.reactum"`, `minSdk = 28` (not 26 — AnimatedImageDecoder requires API 28), `compileSdk` / `targetSdk` from research. Deps: all four library modules + activity-compose + navigation-compose + kotlinx-serialization-json. `namespace = "app.pjb.reactum"`.
- [x] **Step 6 — Per-module empty `AndroidManifest.xml`** — bare `<manifest>` with no package (the gradle `namespace` covers it).
- [x] **Step 7 — `app/src/main/AndroidManifest.xml`** — minimal `<application android:enableOnBackInvokedCallback="true">` (required for Android 13–15 predictive back; Android 16 makes it default for targetSdk 36+ so this is a safe explicit opt-in) with no components yet.

## Acceptance

`./gradlew assembleDebug` succeeds.

## Dependencies

- Phase 0: `research/versions.md` (compileSdk, targetSdk, minSdk)
- Phase 1: version catalog, settings, root build.gradle.kts
