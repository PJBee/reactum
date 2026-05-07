# Phase 1 — Repo & tooling

## Goal

Bootstrap so subsequent phases compile. Use versions from `research/versions.md`.

## Steps

- [ ] **Step 1 — `.gitattributes`** — `text=auto`; mark `*.png *.jpg *.webp *.gif binary`; `gradlew text eol=lf`.
- [ ] **Step 2 — Gradle wrapper** — `gradle/wrapper/gradle-wrapper.{properties,jar}`, `gradlew`, `gradlew.bat`. Generate via `gradle wrapper --gradle-version <stable from research>`. Acceptance: `./gradlew --version`.
- [ ] **Step 3 — `gradle/libs.versions.toml`** — version catalog populated from `research/versions.md`. Group `[versions] [libraries] [plugins] [bundles]`.
- [ ] **Step 4 — `settings.gradle.kts`** — pluginManagement + dependencyResolutionManagement (`google()`, `mavenCentral()`); `rootProject.name = "Reactum"`; include `:app`, `:lib:compose`, `:lib:data`, `:source:api`, `:source:local`.
- [ ] **Step 5 — Root `build.gradle.kts`** — `apply false` for android-application, android-library, kotlin-android, kotlin-jvm, ksp, kotlin-serialization, compose-compiler plugins from the catalog.
- [ ] **Step 6 — `gradle.properties`** — AndroidX on, Jetifier off, Kotlin code style official, R8 full mode, parallel + caching on.
- [ ] **Step 7 — Extend `.gitignore`** — `.gradle/`, `build/`, `local.properties`, `.idea/`, `*.iml`, `captures/`.

## Dependencies

- Phase 0: `research/versions.md`
