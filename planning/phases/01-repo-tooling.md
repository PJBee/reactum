# SPDX-FileCopyrightText: 2026 PJB.ee
# SPDX-License-Identifier: GPL-3.0-or-later

# Phase 1 — Repo & tooling

## Goal

Bootstrap so subsequent phases compile. Use versions from `research/versions.md`.

## Steps

- [x] **Step 1 — `.gitattributes`** — `text=auto`; mark `*.png *.jpg *.webp *.gif binary`; `gradlew text eol=lf`.
- [x] **Step 2 — Gradle wrapper** — `gradle/wrapper/gradle-wrapper.{properties,jar}`, `gradlew`, `gradlew.bat`. Generate via `gradle wrapper --gradle-version <stable from research>`. Acceptance: `./gradlew --version`.
- [x] **Step 3 — `gradle/libs.versions.toml`** — version catalog populated from `research/versions.md`. Group `[versions] [libraries] [plugins] [bundles]`. Include `minSdk = "28"` (AnimatedImageDecoder support) and explicit `compileSdk = 36`, `targetSdk = 36` entries.
- [x] **Step 4 — `settings.gradle.kts`** — pluginManagement + dependencyResolutionManagement (`google()`, `mavenCentral()`); `rootProject.name = "Reactum"`; include `:app`, `:lib:compose`, `:lib:data`, `:source:api`, `:source:local`.
- [x] **Step 5 — Root `build.gradle.kts`** — `apply false` for android-application, android-library, kotlin-jvm, ksp, kotlin-serialization, compose-compiler plugins from the catalog. (`kotlin-android` removed — AGP 9.0 bundles Kotlin natively.)
- [x] **Step 6 — `gradle.properties`** — AndroidX on, Jetifier off, Kotlin code style official, R8 full mode, parallel + caching on, `ksp.useKSP2=true` (KSP2 stable since early 2025).
- [x] **Step 7 — Extend `.gitignore`** — `.gradle/`, `build/`, `local.properties`, `.idea/`, `*.iml`, `captures/`.

## Dependencies

- Phase 0: `research/versions.md`
