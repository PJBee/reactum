# Phase 2 — Module skeletons

## Goal

Each module compiles empty so later steps slot files in.

## Steps

- [ ] **Step 1 — `source/api/build.gradle.kts`** — `com.android.library` (must allow `android.net.Uri` per the brainstorm contract) + `kotlin("android")`. No other Android deps. Dep: `kotlinx-coroutines-core`. `namespace = "app.pjb.reactum.source.api"`. Empty `AndroidManifest.xml`.
- [ ] **Step 2 — `source/local/build.gradle.kts`** — `com.android.library` + `kotlin("android")`. Depends on `:source:api`, `:lib:data`. `namespace = "app.pjb.reactum.source.local"`.
- [ ] **Step 3 — `lib/data/build.gradle.kts`** — `com.android.library` + `kotlin("android")` + `ksp` (KSP2 is default since early 2025). Deps: Room 2.8.7 stable (room-runtime, room-ktx, room-compiler via `ksp`, NOT 3.0 alpha), DataStore 1.1.2 stable (datastore-preferences, NOT 1.3.0 alpha), kotlinx-coroutines. `namespace = "app.pjb.reactum.lib.data"`.
- [ ] **Step 4 — `lib/compose/build.gradle.kts`** — `com.android.library` + `kotlin("android")` + `compose-compiler` plugin. `buildFeatures.compose = true`. Deps: Compose BOM, ui, material3, foundation, lifecycle-runtime-compose, coil-compose, coil-gif (auto-registered via SPI, no manual `.components {}` block needed), sh.calvin.reorderable. Depends on `:lib:data`, `:source:api`. `namespace = "app.pjb.reactum.lib.compose"`.
- [ ] **Step 5 — `app/build.gradle.kts`** — `com.android.application` + `kotlin("android")` + `ksp` (KSP2 is default) + `kotlin-serialization` + `compose-compiler`. `applicationId = "app.pjb.reactum"`, `minSdk = 28` (not 26 — AnimatedImageDecoder requires API 28), `compileSdk` / `targetSdk` from research. Deps: all four library modules + activity-compose + navigation-compose + kotlinx-serialization-json. `namespace = "app.pjb.reactum"`.
- [ ] **Step 6 — Per-module empty `AndroidManifest.xml`** — bare `<manifest>` with no package (the gradle `namespace` covers it).
- [ ] **Step 7 — `app/src/main/AndroidManifest.xml`** — minimal `<application android:enableOnBackInvokedCallback="true">` (required for Android 13–15 predictive back; Android 16 makes it default for targetSdk 36+ so this is a safe explicit opt-in) with no components yet.

## Acceptance

`./gradlew assembleDebug` succeeds.

## Dependencies

- Phase 0: `research/versions.md` (compileSdk, targetSdk, minSdk)
- Phase 1: version catalog, settings, root build.gradle.kts
