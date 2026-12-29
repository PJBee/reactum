# Coil 3 migration implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.
>
> Location note: saved under `planning/` per repo convention (matches `planning/2026-12-28-plan-deferred-remediation-plan.md`), overriding the writing-plans default `docs/superpowers/plans/`.
>
> Execution location: execute this plan only in the git worktree at `reactum-coil3-migration` on branch `coil3-migration`. The root repo at `reactum/` stays on `main` and is not modified until the branch is merged. Do not create or switch branches, and do not operate in the root repo.

**Goal:** Migrate image loading from Coil 2.7.0 to Coil 3.7.0 with no user-visible behavior change, preserving the RGB_565 GIF fix from commit `1a474b9` and the offline, local-only network posture.

**Architecture:** Keep the existing shared-loader design. `ReactumImageLoader` stays a single explicit `ImageLoader` built once in `:keyboard-ui` and passed to every `AsyncImage`; only its Coil 3 imports, decoder registration, and `allowRgb565` import change. Do not switch to the Coil singleton (`SingletonImageLoader.Factory` in `ReactumApp`) and do not add a network artifact: the loader is passed explicitly today, `:keyboard-ui` is a library module, and every model is a local `content://` provider URI. No new modules, no Koin wiring, no cache configuration changes.

**Tech Stack:** Kotlin 2.4.21 / AGP 9.5.3, Gradle 9.9.4, Compose BOM 2026.12.00, Coil 3.7.0 (`io.coil-kt.coil3`), minSdk 31, compileSdk 37.1, JVM toolchain 17.

**Spec:** `TODO.md:3` (priority item: "Migrate image loading from Coil 2.7.0 to Coil 3 (`io.coil-kt.coil3` artifacts, `coil3.*` packages...)"). Coil 3.7.0 facts in this plan were verified 2026-12-28 against the official upgrade guide, the 3.7.0 tag sources, the 3.7.0 POMs, and the 3.7.0 release notes (see "Verified Coil 3.7.0 API mapping"); unverified items are labeled as such in "Risks and unknowns".

## Global constraints

- `./gradlew build` green at every task boundary; fix formatting with `./gradlew ktlintFormat`, re-check with `./gradlew detekt ktlintCheck` (AGENTS.md). Release packaging fails without `keystore.properties` unless `-PallowDebugSignedRelease=true` is passed explicitly (AGENTS.md).
- Commit after every task via the `git-commit` skill, Conventional Commits subject; never hand-write `git commit`; never push (AGENTS.md). Execute this plan only in the git worktree `reactum-coil3-migration` on branch `coil3-migration`. The root repo `reactum/` stays on `main` and is not modified until the branch is merged. Do not create or switch branches or operate in the root repo.
- Instrumented and manual verification: emulator `ANDROID_SERIAL=emulator-5554` ONLY. The physical phone (<device-model>) is off-limits for test runs. `:app` connected runs uninstall the tested APKs and leave the library empty; reinstall `app-debug.apk` and re-seed afterwards (AGENTS.md).
- No `INTERNET` permission and no network library: do not add `coil-network-okhttp`, `coil-network-ktor*`, `coil-network-httpengine`, or any other network fetcher. The base `coil` + `coil-compose` + `coil-gif` artifacts only.
- Every magic number or formula in code carries an inline comment stating what it is and why (AGENTS.md). This migration introduces no new magic numbers if the recommended approach is followed.
- Scratch artifacts (screenshots, extracted jars, logs) go in `tmp/` at the repo root, never `/tmp` (AGENTS.md).
- Tracker freshness: Task 4 checks off the `TODO.md:3` Coil 3 item in the same commit as the pin update, and updates `planning/implementation-plan.md` section 13 in the same commit (AGENTS.md).
- Library behavior questions: current docs first (Context7 / official docs / release notes for the resolved version), credible GitHub examples second, artifact decompile/inspection only as last resort with a stated source (AGENTS.md lookup order).

## Confirmed current state (at `a0a4679`)

### Dependency pins

| File | Lines | Current state |
|---|---|---|
| `gradle/libs.versions.toml` | 8, 34-35 | `coil = "2.7.0"`; `coil-compose = io.coil-kt:coil-compose`, `coil-gif = io.coil-kt:coil-gif` (both `version.ref = "coil"`). No base `coil` library entry; `coil-compose` pulls it transitively. |
| `app/build.gradle.kts` | 161-162 | `implementation(libs.coil.compose)` + `implementation(libs.coil.gif)`. |
| `keyboard-ui/build.gradle.kts` | 43-44 | `implementation(libs.coil.compose)` + `implementation(libs.coil.gif)`. This module owns `ReactumImageLoader`. |
| `keyboard/build.gradle.kts` | 48 | `implementation(libs.coil.compose)` only (no `coil-gif`: it gets the loader from `:keyboard-ui` and only calls `Coil.imageLoader(this)` for memory-cache eviction). |
| `app/build.gradle.kts` | 19-20, 23 | compileSdk 37, compileSdkMinor 1, minSdk 31. Same minSdk 31 in `keyboard-ui/build.gradle.kts:14` and `keyboard/build.gradle.kts:17`. |
| `app/build.gradle.kts` | 54-58 | Release `isMinifyEnabled = true`; comment claims "AGP/Room/KSP/Coil/Koin ship consumer rules". Coil consumer-rule claim is unverified (see Risks). No baseline profile exists anywhere in the repo (grep for `baseline` in `*.kts`/`*.toml`: no hits). No `proguard-rules.pro` in `:app` or `:keyboard-ui`; only `keyboard/consumer-rules.pro` (reflective `ViewTree*Owner` keeps, unrelated to Coil). |

### Coil surface (every usage)

| File | Lines | Usage |
|---|---|---|
| `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/ReactumImageLoader.kt` | 4-5, 22-39 | `object ReactumImageLoader` with `@Volatile` double-checked `instance`; `fun get(context: Context): ImageLoader` builds `ImageLoader.Builder(context.applicationContext).components { add(ImageDecoderDecoder.Factory()) }.allowRgb565(false).build()`. KDoc documents manual registration (coil-gif 2.x) and the RGB_565 rationale. |
| `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryScreen.kt` | 86, 96, 581-584 | `import coil.compose.AsyncImage`; library grid `AsyncImage(model = LocalLibrarySource.fileUri(row.image.id), imageLoader = ReactumImageLoader.get(LocalContext.current), contentScale = Crop)`. |
| `app/src/main/kotlin/app/pjb/reactum/ui/library/ImageEditorSheet.kt` | 58, 62, 172-176 | Info/editor preview `AsyncImage(model = previewUri, imageLoader = ReactumImageLoader.get(LocalContext.current), contentScale = Fit, height(220.dp))`. |
| `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/KeyboardPanel.kt` | 59, 478-481 | Keyboard grid tile `AsyncImage(model = imageUri(image), imageLoader = ReactumImageLoader.get(LocalContext.current), contentScale = Crop)`. `imageUri` is a `(ImageMeta) -> Uri` lambda supplied by the IME service. |
| `app/src/main/kotlin/app/pjb/reactum/ui/debug/KeyboardTestScreen.kt` | 61, 276 | Committed-thumbnails `AsyncImage(model = image.uri, contentDescription = image.label)` with **no `imageLoader` argument** (relies on the Coil 2 default loader). This call site must gain an explicit loader in Coil 3 (see mapping table). |
| `keyboard/src/main/kotlin/app/pjb/reactum/keyboard/ReactumKeyboardService.kt` | 24, 90 | `import coil.Coil`; hide-eviction `Coil.imageLoader(this).memoryCache?.clear()`. The only non-Compose Coil call. |
| Tests | `keyboard/src/test/.../GridCacheTest.kt` (87-149) | References Coil only in local variable names (`coilClears` counting the `GridCache` eviction callback). No Coil API, no fixture to migrate. No instrumented test imports Coil. |
| `app/src/main/kotlin/app/pjb/reactum/ReactumApp.kt` | 16-33 | `Application` implementing `KoinComponent` only; no Coil factory or singleton registration today. |

No `AsyncImagePainter`, `rememberAsyncImagePainter`, `SubcomposeAsyncImage`, `ImageRequest` construction, placeholder/error/fallback painters, `crossfade`, cache configuration, or `ImageLoader` injection anywhere: every call passes a raw `Uri` model plus `contentDescription`, `contentScale`, `modifier`, and (except `KeyboardTestScreen`) an explicit `imageLoader`. No Compose `@Preview` uses Coil.

### Models and network posture

All models are local provider URIs: `LocalLibrarySource.fileUri(id)` (`app/src/main/kotlin/app/pjb/reactum/data/source/LocalLibrarySource.kt:59`) builds `content://com.reactum.library/images/<id>/file` (authority from `LibraryProtocol`), and the keyboard grid uses the same shape via its `imageUri` lambda. No `file://`, `http(s)://`, drawable-resource, or byte-array models exist. `app/src/main/AndroidManifest.xml` declares no `INTERNET` permission and no `<queries>` block. This is why no network fetcher is needed: Coil 3's base artifacts fetch `content://` and `file://` URIs without a network artifact (upgrading guide, "Network Images"; verified by the local-only design, and Task 1/3 re-prove it by loading seeded content).

### The RGB_565 fix that must not regress

Commit `1a474b9` (`fix(library): disable RGB_565 decoding for animated GIFs`) added `.allowRgb565(false)` to `ReactumImageLoader`. Without it, `ImageDecoderDecoder` decoded GIF frames into 5-6-5 bitmaps; coarse-palette GIFs (seeded `chang.gif`, "Chang", `DebugSeeder.kt:41`, 728x728, palette steps of 36/85) picked up a visible ordered-dither dot lattice when downscaled to grid-tile size. It was verified on `emulator-5554` at the time (tile lattice present before, gone after). The fix is a single shared-loader setting, so the migration must preserve the equivalent setting on the Coil 3 loader that every surface uses, and Task 3 must re-verify the seeded Chang tile visually.

## Verified Coil 3.7.0 API mapping

Sources, checked 2026-12-28: official upgrade guide `https://github.com/coil-kt/coil/blob/main/docs/upgrading_to_coil3.md`; 3.7.0 tag sources on GitHub (`coil-core/src/commonMain/kotlin/coil3/ImageLoader.kt`, `coil-core/src/androidMain/kotlin/coil3/request/imageRequests.android.kt`, `coil-gif/src/main/java/coil3/gif/AnimatedImageDecoder.kt`, `coil/src/commonMain/kotlin/coil3/SingletonImageLoader.kt`, `coil-compose-core/src/commonMain/kotlin/coil3/compose/AsyncImage.kt`, `docs/image_loaders.md`, `coil-gif/README.md`, `CHANGELOG.md` at tag `3.7.0`); Maven POMs for `coil`, `coil-compose`, `coil-gif` 3.7.0; GitHub release `https://github.com/coil-kt/coil/releases/tag/3.7.0` (published 2026-12-08, not a prerelease). Lookup order followed: docs and tagged sources first; no decompile was needed.

| Concern | Coil 2.7.0 (current) | Coil 3.7.0 | Evidence |
|---|---|---|---|
| Group / version | `io.coil-kt`, `coil = "2.7.0"` | `io.coil-kt.coil3`, `coil = "3.7.0"` | Upgrade guide "Maven Coordinates"; 3.7.0 POMs (groupId `io.coil-kt.coil3`). |
| Artifacts | `io.coil-kt:coil-compose`, `io.coil-kt:coil-gif` | `io.coil-kt.coil3:coil-compose`, `io.coil-kt.coil3:coil-gif`. Base `coil` (which depends on `coil-core`) arrives transitively via `coil-compose`. No separate `coil`/`coil-core` catalog entry is needed; keep the two existing entries and only change group and version. | Upgrade guide; `coil-compose-3.7.0.pom` runtime deps `coil` + `coil-compose-core`. |
| Network artifact | (OkHttp bundled in `coil`) | **None added.** `coil-core` no longer loads network images by default; the network artifacts are separate. Local `content://`/`file://` loading needs none. | Upgrade guide "Network Images". |
| Packages | `coil.*`, `coil.compose.*`, `coil.decode.*` | `coil3.*`, `coil3.compose.*`, `coil3.gif.*`, `coil3.request.*` | Upgrade guide "Maven Coordinates and Package Name". |
| `AsyncImage` import | `import coil.compose.AsyncImage` | `import coil3.compose.AsyncImage` | Upgrade guide "Compose". |
| `AsyncImage` signature | `imageLoader` parameter had a Coil 2 default (`Coil.imageLoader`) | `imageLoader: ImageLoader` is a **required** parameter in both 3.7.0 overloads (with `placeholder`/`error`/`fallback` callbacks, and with `transform`/`onState`). No default-loader overload exists in `coil-compose-core` 3.7.0. | `AsyncImage.kt` at tag `3.7.0` (both overloads). Consequence: `KeyboardTestScreen.kt:276` must gain `imageLoader = ReactumImageLoader.get(LocalContext.current)`; the other three call sites already pass one, so their bodies are unchanged apart from the import. |
| `AsyncImage` behavior notes | `AsyncImagePainter.state` was a plain property | `AsyncImagePainter.state` is now a `StateFlow`; `modelEqualityDelegate` moved to `LocalAsyncImageModelEqualityDelegate`. Neither is used in this repo (no painter usage), so no call-site change. | Upgrade guide "Compose". |
| `ImageLoader` / Builder | `import coil.ImageLoader`; `ImageLoader.Builder(context)` | `import coil3.ImageLoader`; `ImageLoader.Builder(context)` (Android `Context` is a `PlatformContext` alias). `components {}`, `memoryCache {}`, `diskCache {}` methods unchanged. | Tagged `ImageLoader.kt`. |
| `allowRgb565` | `ImageLoader.Builder.allowRgb565(false)` (member, default true in Coil 2) | **Extension function** `fun ImageLoader.Builder.allowRgb565(enable: Boolean)` in `coil3.request` (`imageRequests.android.kt`), default `Extras.Key(default = false)`. The 3.7.0 Builder has no `allowRgb565` member. `AnimatedImageDecoder` maps `options.allowRgb565` to `ImageDecoder.MEMORY_POLICY_LOW_RAM` when true, `MEMORY_POLICY_DEFAULT` when false. | `imageRequests.android.kt:319-346` and `AnimatedImageDecoder.kt:112-116` at tag `3.7.0`. Consequence: keep `.allowRgb565(false)` with `import coil3.request.allowRgb565`. It is now redundant with the default, but keeping it explicit preserves the `1a474b9` intent and guards a future default flip; dropping it is an acceptable alternative only if the KDoc is updated to say the default is relied on. This plan keeps it. |
| GIF decoder | `coil.decode.ImageDecoderDecoder.Factory()` via `coil-gif` 2.x, manual registration required | `coil.decode.ImageDecoderDecoder` is **removed**. Replacement is `coil3.gif.AnimatedImageDecoder.Factory()` (API 28+ `ImageDecoder` path) or `coil3.gif.GifDecoder.Factory()` (all API levels, slower). `coil-gif` 3.x is auto-registered via the service loader (`META-INF/services/coil3.util.DecoderServiceLoaderTarget` in the artifact; first-party decoders are auto-added unless `serviceLoaderEnabled(false)`). The `coil-gif` README documents the manual `AnimatedImageDecoder` registration as optional. | `coil-gif/README.md` at tag `3.7.0`; upgrade guide "General" (service loader); repo tree at tag `3.7.0`. Consequence: register `AnimatedImageDecoder.Factory()` explicitly and unconditionally (minSdk 31 >= 28, so no `GifDecoder` branch), matching the current explicit-registration pattern instead of relying on the service loader. |
| Singleton | `coil.Coil.imageLoader(context)` | `coil3.SingletonImageLoader.get(context)`; configuration via `SingletonImageLoader.Factory` on `Application` or `SingletonImageLoader.setSafe {}`. | Upgrade guide "Multiplatform"; `SingletonImageLoader.kt` at tag `3.7.0`. Consequence: only `ReactumKeyboardService.kt:90` changes, to `SingletonImageLoader.get(this).memoryCache?.clear()` (or to `ReactumImageLoader.get(this)`; see Task 1 note). The shared-loader path stays explicit and does not use the singleton. |
| Caches (defaults) | Coil 2 defaults | `ImageLoader.Builder.build()` defaults: memory cache `MemoryCache.Builder().maxSizePercent(application)`, disk cache a shared process-wide `singletonDiskCache()`. No cache configuration is needed for this migration. | Tagged `ImageLoader.kt`, `build()` defaults. |
| Cache-key behavior | File last-write timestamp added to file cache keys | No longer added by default (main-thread disk read avoidance); re-enable with `addLastModifiedToFileCacheKey(true)` if ever needed. Consequence: after upgrade, existing disk-cache entries keyed by the old scheme may miss once and be repopulated. Harmless; no action. | Upgrade guide "General". |
| `maxBitmapSize` | No cap | Output dimensions enforced below 4096x4096 by default; configurable via `ImageLoader`/`ImageRequest.Builder.maxBitmapSize`. Seeded GIFs (728x728) are unaffected. | Upgrade guide "General". |
| minSdk | 2.7.0 fine on 31 | **24** (raised in 3.7.0, CHANGELOG PR #3579). Reactum minSdk 31 satisfies it with margin. | `CHANGELOG.md` at tag `3.7.0`, first entry. |
| Kotlin / Compose floor | Kotlin 2.4.21, Compose BOM 2026.12.00 | 3.7.0 CHANGELOG: minimum Kotlin language version 2.3; built with Kotlin 2.5.0, Compose Multiplatform 1.13.0, compileSdk 37.1. Repo Kotlin 2.4.21 exceeds the language floor; the 2.5.0 stdlib dependency is a resolution/compatibility check for Task 1, not a reason to bump Kotlin. | `CHANGELOG.md` at tag `3.7.0`; `coil-3.7.0.pom` (`kotlin-stdlib` 2.5.0). |
| `android.resource://` names | Supported | Removed; pass `R.drawable.*` IDs directly. No such models in this repo (all provider URIs). | Upgrade guide "General". |
| R8 / consumer rules | `app/build.gradle.kts` comment claims Coil ships consumer rules | **Unverified.** The 3.7.0 source tree shows proguard rules only under `coil-core/src/jvmMain` (JVM artifact). Whether the Android `coil`/`coil-compose` AARs ship `proguard.txt` consumer rules is an artifact fact. Task 2 step 3 inspects the resolved AARs (last-resort source per AGENTS.md lookup order) and Task 4 corrects the `app/build.gradle.kts` comment to match what is found. | Source tree at tag `3.7.0`; AAR inspection deferred to execution. |
| `crossfade` | Not used | `ImageRequest.Builder.crossfade` extension exists; not used today. No change. | `coil-compose` README via Context7. |

Approaches considered (brainstorming record):

1. **Recommended: keep `ReactumImageLoader`, migrate its internals.** Smallest diff, keeps the GIF/RGB_565 behavior on one code path, and `:keyboard-ui` keeps owning the loader it already owns. The Coil docs themselves warn that libraries should not set the singleton, which is what a `SingletonImageLoader.Factory` migration would require in `:app` plus a new import path for the IME.
2. **Singleton via `ReactumApp : SingletonImageLoader.Factory`.** Cleaner for the five implicit-loader call sites, but there are only four explicit ones and one implicit one, so the gain is one argument. It also makes `ReactumKeyboardService`'s eviction depend on singleton initialization timing and moves a library concern into the app entrypoint. Rejected.
3. **Per-call-site `ImageLoader` construction.** Rejected: loses the shared memory/disk caches and reintroduces the RGB_565 decision at every call site.

## File structure (what this plan changes)

| File | Action | Responsibility |
|---|---|---|
| `gradle/libs.versions.toml` | Modify | `coil` 3.7.0; group `io.coil-kt.coil3` for `coil-compose` and `coil-gif`. |
| `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/ReactumImageLoader.kt` | Modify | Coil 3 imports, `AnimatedImageDecoder.Factory()`, `coil3.request.allowRgb565` import, KDoc updated (auto-registration note, default-false note). |
| `keyboard/src/main/kotlin/app/pjb/reactum/keyboard/ReactumKeyboardService.kt` | Modify | `Coil.imageLoader(this)` to `SingletonImageLoader.get(this)` (Task 1 note). |
| `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryScreen.kt` | Modify | Import only. |
| `app/src/main/kotlin/app/pjb/reactum/ui/library/ImageEditorSheet.kt` | Modify | Import only. |
| `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/KeyboardPanel.kt` | Modify | Import only. |
| `app/src/main/kotlin/app/pjb/reactum/ui/debug/KeyboardTestScreen.kt` | Modify | Import plus explicit `imageLoader` argument. |
| `TODO.md` | Modify (Task 4) | Check off the Coil 3 priority item. |
| `planning/implementation-plan.md` | Modify (Task 4) | Section 13 pin row to Coil 3.7.0; fix the stale `§6` line 166 pin if it is still read as current (it sits in a historical document; add the pin update only, do not rewrite history). |
| `app/build.gradle.kts` | Modify only if Task 2 step 3 disproves the consumer-rules comment | Correct the comment; no build logic change expected. |

No files created or deleted. `planning/research.md` is Morphe research (a snapshot of Morphe's stack), not a Reactum pin, so it is intentionally left unchanged. `README.md` and `BUILD.md` do not mention Coil.

---

### Task 1: Version catalog, shared loader, and IME eviction call

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/ReactumImageLoader.kt`
- Modify: `keyboard/src/main/kotlin/app/pjb/reactum/keyboard/ReactumKeyboardService.kt`

**Interfaces:**
- Consumes: nothing from other tasks.
- Produces: `ReactumImageLoader.get(context: Context): coil3.ImageLoader` (same signature and singleton semantics) built with `AnimatedImageDecoder` and `allowRgb565(false)`; `SingletonImageLoader.get(this)` eviction in the IME service. Task 2 depends on these exact imports and signatures.

- [ ] **Step 1: Verify dependency resolution before editing any source**

Run: `./gradlew :app:dependencies --configuration debugRuntimeClasspath | grep -i coil`
Expected: `io.coil-kt:coil-compose:2.7.0` etc. (baseline). Then apply Step 2's catalog change only, and re-run the same command plus `./gradlew :keyboard-ui:dependencies --configuration debugRuntimeClasspath | grep -i coil`. Expected: `io.coil-kt.coil3:coil-compose:3.7.0`, `io.coil-kt.coil3:coil:3.7.0`, `io.coil-kt.coil3:coil-core:3.7.0`, `io.coil-kt.coil3:coil-compose-core:3.7.0`, `io.coil-kt.coil3:coil-gif:3.7.0`. If resolution fails or `kotlin-stdlib:2.5.0` conflicts with the Kotlin 2.4.21 plugin in a way that blocks compilation, stop and report the exact error before editing source: that is an open decision, not something to paper over with a Kotlin bump inside this migration.

- [ ] **Step 2: Edit `gradle/libs.versions.toml`**

Change `coil = "2.7.0"` to `coil = "3.7.0"`, and both library modules from `io.coil-kt:coil-compose` / `io.coil-kt:coil-gif` to `io.coil-kt.coil3:coil-compose` / `io.coil-kt.coil3:coil-gif`. Keep the key names (`coil-compose`, `coil-gif`) and `version.ref = "coil"` unchanged so the three module build files need no edits. Add no network artifact and no base `coil` entry.

- [ ] **Step 3: Rewrite `ReactumImageLoader.kt`**

Replace the imports and builder with the Coil 3 equivalents, keeping the class shape, `@Volatile` double-checked locking, `context.applicationContext`, and `.allowRgb565(false)`:

```kotlin
import android.content.Context
import coil3.ImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.request.allowRgb565

object ReactumImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader =
        instance
            ?: synchronized(this) {
                instance
                    ?: ImageLoader
                        .Builder(context.applicationContext)
                        .components { add(AnimatedImageDecoder.Factory()) }
                        .allowRgb565(false)
                        .build()
                        .also { instance = it }
            }
}
```

Update the KDoc: `coil-gif` 3.x auto-registers its decoder through the service loader, but the factory is registered explicitly here because minSdk 31 is always on the API 28+ `AnimatedImageDecoder` path and explicit registration does not depend on service-loader behavior under R8. State that `allowRgb565` is an extension in `coil3.request`, defaults to `false` in Coil 3, and is kept explicit to preserve the `1a474b9` fix. Keep the RGB_565 dithering explanation (Chang, palette steps, 8-8-8 depth) verbatim in substance.

- [ ] **Step 4: Fix the IME eviction call**

In `ReactumKeyboardService.kt`, replace `import coil.Coil` with `import coil3.SingletonImageLoader` and change `Coil.imageLoader(this).memoryCache?.clear()` to `SingletonImageLoader.get(this).memoryCache?.clear()`.

Note: `SingletonImageLoader.get(this)` creates Coil's **default** singleton loader if no factory was set, which is not the same instance `ReactumImageLoader` builds. The eviction therefore would not clear the shared loader's memory cache. Prefer instead `ReactumImageLoader.get(this).memoryCache?.clear()` (import `app.pjb.reactum.keyboardui.ReactumImageLoader`), which preserves the current behavior of evicting the loader the grid actually uses. Use `ReactumImageLoader.get(this)` unless Step 5 shows a compile problem with that import; do not keep `SingletonImageLoader` here. (The `SingletonImageLoader` mapping row above is recorded for completeness; this task's decision is the explicit shared loader.)

- [ ] **Step 5: Compile the migrated modules**

Run: `./gradlew :keyboard-ui:compileDebugKotlin :keyboard:compileDebugKotlin`
Expected: BUILD SUCCESSFUL. (`:app` still fails on its four `coil.compose` imports; that is Task 2.)

- [ ] **Step 6: Commit via the git-commit skill**

Stage the three files only. Subject: `build(deps): migrate Coil to 3.7.0 and rewire shared loader`. No push.

### Task 2: App and keyboard-ui call-site imports

**Files:**
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryScreen.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/library/ImageEditorSheet.kt`
- Modify: `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/KeyboardPanel.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/debug/KeyboardTestScreen.kt`

**Interfaces:**
- Consumes: `ReactumImageLoader.get(context)` from Task 1.
- Produces: all `AsyncImage` call sites on `coil3.compose.AsyncImage` with explicit loaders.

- [ ] **Step 1: Change the three import-only call sites**

In each of `LibraryScreen.kt:96`, `ImageEditorSheet.kt:62`, and `KeyboardPanel.kt:59`, replace `import coil.compose.AsyncImage` with `import coil3.compose.AsyncImage`. No other change in these files: model, `contentDescription`, `contentScale`, `modifier`, and the explicit `imageLoader = ReactumImageLoader.get(LocalContext.current)` are all valid in Coil 3.

- [ ] **Step 2: Fix `KeyboardTestScreen.kt`**

Replace the import with `coil3.compose.AsyncImage`, add `import app.pjb.reactum.keyboardui.ReactumImageLoader`, and add `imageLoader = ReactumImageLoader.get(LocalContext.current)` to the `AsyncImage` call at line 276 (Coil 3 has no default-loader overload, see mapping table). Keep the existing `model`, `contentDescription`, `modifier`, and `size` arguments.

- [ ] **Step 3: Compile and lint the app**

Run: `./gradlew :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin detekt ktlintCheck`
Expected: BUILD SUCCESSFUL. Then run `rg -n 'import coil\.|coil\.compose|coil\.decode|Coil\.imageLoader' --include='*.kt' app keyboard keyboard-ui` and expect zero hits (all remaining `coil` text should be `coil3` or prose comments).

- [ ] **Step 4: Verify Coil R8 consumer rules against the resolved AARs**

Run: find the resolved `coil-3.7.0.aar`, `coil-compose-3.7.0.aar`, `coil-compose-core-3.7.0.aar`, and `coil-gif-3.7.0.aar` under `~/.gradle/caches` (or `./gradlew :app:dependencies --configuration releaseRuntimeClasspath | grep coil3` to confirm resolution), unzip each into `tmp/coil3-aar-check/`, and check for a `proguard.txt` entry. Record what each AAR actually ships. This is an artifact fact, so AAR inspection is the correct source here (AGENTS.md lookup order, last resort for shipped facts). If any AAR ships rules, leave `app/build.gradle.kts:54-58` alone. If none does, Task 4 corrects the comment; do not add keep rules speculatively (Task 3's release mapping check is the real guard).

- [ ] **Step 5: Commit via the git-commit skill**

Stage the four files only. Subject: `refactor(ui): move AsyncImage call sites to coil3`. No push.

### Task 3: Build gate, instrumented batches, and manual emulator verification

**Files:**
- No planned file changes. Any fix required by a failure in this task gets its own commit via the `git-commit` skill with a `fix:` subject; if everything passes, this task produces no commit.

**Interfaces:**
- Consumes: the migrated loader and call sites from Tasks 1 and 2.
- Produces: evidence that the migration preserves GIF quality, animation, and the offline local loading path.

- [ ] **Step 1: Full build gate**

Run: `./gradlew build`
Expected: BUILD SUCCESSFUL (ktlint + detekt green, unit tests pass). If the release packaging guard stops the build for a missing `keystore.properties`, run `./gradlew build -PallowDebugSignedRelease=true` and confirm the log prints `Reactum release signing: DEBUG KEY`; do not use that flag anywhere else.

- [ ] **Step 2: Instrumented batches on `emulator-5554` only**

Run the two AGENTS.md `:app` batches with `ANDROID_SERIAL=emulator-5554` (data + provider, then UI/Compose), followed by `ANDROID_SERIAL=emulator-5554 ./gradlew :keyboard:connectedDebugAndroidTest`. Expected: all green. Connected runs uninstall the tested APKs, so reinstall `app-debug.apk` (`adb install -r app/build/outputs/apk/debug/app-debug.apk`) and re-seed the library (Settings "Seed demo images") before Step 3.

- [ ] **Step 3: Release R8 check**

Run `./gradlew :app:assembleRelease` (with `-PallowDebugSignedRelease=true` only if `keystore.properties` is absent, and confirm the signer is the debug key in that case). Then `grep -n 'ViewTree' app/build/outputs/mapping/release/mapping.txt` must still show identity mappings (pre-existing keep rules untouched by this migration). Check `logcat` after an emulator install of the release APK for `ClassNotFoundException` or Coil `NoClassDefFoundError`; install the debug APK again afterwards.

- [ ] **Step 4: Manual visual verification (seeded Chang, emulator-5554 only)**

Seed the demo library, open the library grid, and screenshot the Chang tile at 2x crop into `tmp/` (compare against the pre-fix/post-fix captures already in `tmp/emu-03-grid.png` and `tmp/emu-05-fixed-grid.png` if present). Expected: the seeded `chang.gif` tile shows no ordered-dither dot lattice; the tile animates. Then verify animation in the ImageEditorSheet preview (`Fit`, 220.dp) and in the keyboard grid (set Reactum as default IME only for this check, focus a normal text field, then restore the previous default IME, e.g. Google). Expected: GIFs animate in all three surfaces and static images render unchanged. Also confirm a cold launch after clearing the disk cache still loads (cache-key change repopulates, does not break loading).

- [ ] **Step 5: Empty and error states**

Open the library with no images (fresh seed cleared) and confirm the empty state still renders (no Coil call on that path). Confirm no call site regressed to a broken image: every grid tile in Step 4 loads from `content://com.reactum.library/images/<id>/file`. No placeholder/error painter exists in the current code, so the expected behavior is unchanged: a failed load leaves a blank tile, same as Coil 2.7.0. Do not add placeholder or error painters in this migration.

- [ ] **Step 6: Record the result**

Append the Chang/verification outcome to the task report or `docs/device-verification.md` only if a run log entry is warranted; do not edit historical run logs. If Step 4 or Step 5 fails, stop and debug with the `systematic-debugging` skill before changing code: a dither regression means `allowRgb565` was not applied to the loader actually used; a static GIF means the decoder registration was lost.

### Task 4: Tracker, pin, and comment updates

**Files:**
- Modify: `TODO.md`
- Modify: `planning/implementation-plan.md`
- Modify: `app/build.gradle.kts` (only if Task 2 step 4 disproved the consumer-rules comment)

**Interfaces:**
- Consumes: the completed migration (Tasks 1 to 3 verified).
- Produces: tracker and pin state matching shipped code.

- [ ] **Step 1: Check off the tracker item**

Change `TODO.md:3` from `- [ ]` to `- [x]` (keep the text). Do not reorder or delete other items.

- [ ] **Step 2: Update the stack pin**

In `planning/implementation-plan.md` section 13, change the `coil-compose` row from `2.7.0` to `3.7.0` and rewrite its note to: "Grid image loading/caching; animated GIF/WebP via `coil-gif` `AnimatedImageDecoder` on API 28+ (minSdk 31); shared loader in `keyboard-ui` with `allowRgb565(false)` (RGB_565 dither fix, commit `1a474b9`)." Also update the `§6` line 166 pin `coil-compose 2.7.0` to `3.7.0` (one token, no other edits to that historical section). Leave `planning/research.md` unchanged (Morphe snapshot) and leave `README.md`/`BUILD.md` unchanged (no Coil mention).

- [ ] **Step 3: Correct the consumer-rules comment if needed**

Only if Task 2 step 4 found no Coil AAR shipping `proguard.txt`, edit the comment at `app/build.gradle.kts:54-58` to remove the claim that Coil ships consumer rules and state what was found instead. If the AARs do ship rules, make no edit.

- [ ] **Step 4: Commit via the git-commit skill**

Stage the touched files only. Subject: `docs(planning): pin Coil 3.7.0 and close TODO migration item`. No push.

## Risks and unknowns

| Risk | Mitigation / what to verify first |
|---|---|
| `allowRgb565` default flip or wrong import silently re-enables RGB_565. | Default verified `false` in 3.7.0 tagged source; Task 1 keeps `.allowRgb565(false)` explicit and Task 3 step 4 visually re-checks the Chang tile (the exact regression `1a474b9` fixed). |
| `AnimatedImageDecoder` registration lost under the service-loader-only model, or R8 strips the service file. | Task 1 registers the factory explicitly (no service-loader dependency). Task 3 steps 3 and 4 check release mapping/logcat and GIF animation in a debug build; the release install in step 3 is the R8 guard. |
| Kotlin 2.4.21 plugin vs Coil 3.7.0's Kotlin 2.5.0 stdlib dependency breaks compilation or Compose compiler behavior. | Task 1 step 1 resolves dependencies before any source edit and stops on failure instead of bumping Kotlin. Language floor is 2.3, so 2.4.21 should be acceptable; this is the single most likely compile blocker. |
| Compose BOM 2026.12.00 vs Coil 3.7.0 built against Compose Multiplatform 1.13.0 / Kotlin 2.5.0. | Task 1 dependency resolution and Task 3 full build surface any incompatibility. No Compose API change is expected: `AsyncImage` call sites are unchanged apart from import and one explicit loader. |
| Disk-cache key change (no last-modified) causes a one-time repopulation or a stale image after editing. | Documented Coil 3 behavior; Task 3 step 4 verifies a cold-cache load. Editing an image creates a new row/URI in this app, so stale-by-key is not a current path. |
| Memory behavior with `allowRgb565(false)` retained: full 8-8-8 frames cost more memory per frame. | Same cost as the `1a474b9` fix already shipped; animated tiles are bounded to visible grid rows. No cache size change is made. |
| `SingletonImageLoader.get(this)` in the service would evict the wrong loader if kept. | Task 1 step 4 uses `ReactumImageLoader.get(this)` for eviction instead; the mapping row is documentation only. |
| Coil 3 consumer rules absent, and R8 misbehaves only in release. | Task 2 step 4 inspects the resolved AARs; Task 3 step 3 runs a release build, mapping check, and emulator install. No speculative keep rules are added. |
| Unverified: whether `coil-gif` auto-registration survives `Builder.components {}` (explicit registration replaces the registry). | Task 1 registers explicitly, so the plan does not depend on the answer. |
| Unverified: exact default disk-cache directory for Android in 3.7.0. | Not needed: no cache configuration is made and the shared singleton disk cache is used either way. |

## Verification matrix / acceptance criteria

| Criterion | How it is proven |
|---|---|
| No Coil 2 artifacts or packages remain | `rg 'io\.coil-kt:(coil|coil-compose|coil-gif)\|import coil\.'` finds nothing in `gradle/`, `app/`, `keyboard/`, `keyboard-ui/` (excluding `/build/`); dependency tree shows only `io.coil-kt.coil3:*` 3.7.0. |
| GIF dithering fix preserved | Task 3 step 4: seeded Chang tile is dither-free at 2x crop on `emulator-5554`, matching the `1a474b9` post-fix state. |
| GIF animation works on all surfaces | Task 3 step 4: animation in library grid, ImageEditorSheet preview, and keyboard grid. |
| Local-only loading intact | Task 3 steps 2 and 4: instrumented batches green; seeded `content://` images load with no network artifact and no `INTERNET` permission added. |
| Full build green | Task 3 step 1: `./gradlew build` (or the explicit `-PallowDebugSignedRelease=true` variant, with the debug-key log line confirmed). |
| Release R8 safe | Task 3 step 3: `ViewTree` identity mappings in `mapping.txt`; no `ClassNotFoundException`/`NoClassDefFoundError` in release logcat. |
| Tracker and pins truthful | Task 4: `TODO.md:3` checked off; `planning/implementation-plan.md` section 13 and line 166 pin Coil 3.7.0. |
| No behavior added | Diff touches only the files in "File structure"; no placeholder/error/crossfade/cache changes. |

## Open decisions

1. **Kotlin bump if Task 1 step 1 fails.** If Coil 3.7.0 will not compile against the Kotlin 2.4.21 plugin, the options are (a) bump Kotlin (and KSP, which matches Kotlin) in a separate commit, or (b) hold at a Coil 3 release built with Kotlin 2.4.x. The plan does not pre-decide; Task 1 stops and reports. This is the only decision that can change the migration's scope.
2. **Keep or drop the now-redundant `.allowRgb565(false)`.** This plan keeps it explicit. Dropping it (relying on the verified `false` default) is acceptable only with a KDoc update; decide at Task 1 review, not during editing.
3. **Whether `KeyboardTestScreen` should use the shared loader or the Coil singleton.** This plan uses the shared loader for consistency with every other surface. A singleton would also work but would split the debug surface onto a different loader instance.

## Self-review

- Spec coverage: every surface found by the Coil grep has a task (loader, service eviction, three import-only call sites, one explicit-loader fix, tests confirmed untouched). `TODO.md:3` and the section 13 pin are Task 4. Offline posture is a global constraint and a Task 3 criterion.
- Step scan: each step names one file or one command with an expected result; the only judgment call (Step 4 Task 1, shared loader vs singleton for eviction) is resolved in the step text with a compile fallback.
- Type consistency: `ReactumImageLoader.get(context: Context): coil3.ImageLoader` is used identically in Tasks 1, 2, and 3; version `3.7.0` and group `io.coil-kt.coil3` are used identically everywhere.
- Review Focus: the five riskiest inputs (RGB_565 dither, GIF decoder registration, Kotlin/stdlib resolution, disk-cache repopulation, release R8) each have a named verification step; empty/error states are pinned in Task 3 step 5.
- Proportion: five tasks, seven files, one version bump. The bulk of the document is the verified mapping table and the current-state inventory, which is the evidence the executor needs to avoid re-deriving Coil 3 facts from memory.
