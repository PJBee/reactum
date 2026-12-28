# Code-Review Remediation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.
>
> Location note: saved under `planning/` per repo convention (matches `planning/2026-12-20-reactum-execution-plan.md`), overriding the writing-plans default `docs/superpowers/plans/`.

**Goal:** Close every finding of the full-app code review (`planning/code-review-2026-12-27.md`) that is worth doing — CI, release-signing discipline, R8 keep rules, test-suite truth (deletions + JVM extraction), import security caps, negative-path tests, stale docs, and the agreed refactors — in independently shippable phases.

**Architecture:** No new modules and no behavior redesign. Changes land in existing modules along the current DAG (`:app`/`:keyboard` → `:keyboard-ui` → `:core`); the only new cross-module surface is pure-JVM constants/classification in `:core`. Every task ends green + committed; phases are ordered release-blockers → test truth → security → docs → refactors so each phase can ship alone.

**Tech Stack:** Kotlin 2.4.21 / AGP 9.5.3, Gradle 9.9.4, Compose BOM 2026.12.00, Room 2.8.x (schema 4), Koin 4.x, DataStore 1.3, JUnit4 + Kotest 6.1.4 (JVM), androidx.test + Compose ui-test (instrumented), ktlint + detekt gate, GitHub Actions.

**Spec:** `planning/code-review-2026-12-27.md` (verbatim review, pinned to `33606f5`; re-verified against HEAD `c8d829a` — stale items noted in "Review re-verification" below).

## Global Constraints

- Module DAG: `:app`/`:keyboard` → `:keyboard-ui` → `:core`; `:core` is pure JVM — MUST NOT import `android.*` (AGENTS.md).
- minSdk 31, compileSdk 37 (+minor 1), targetSdk 37; JVM toolchain 17 everywhere.
- `./gradlew build` (ktlint + detekt gate it) green at every task boundary; fix formatting with `./gradlew ktlintFormat`, re-check `./gradlew detekt ktlintCheck`.
- Instrumented tests: emulator `ANDROID_SERIAL=emulator-5554` ONLY — the physical phone is off-limits for test runs. `:app` runs as the two AGENTS.md batches (data+provider / UI); `:keyboard:connectedDebugAndroidTest` separately. Connected runs uninstall the tested APKs and leave the library empty — reinstall/re-seed after IME work.
- Every magic number/formula in code carries an inline comment (named constants over bare literals) — AGENTS.md.
- Scratch artifacts go in `tmp/` at the repo root, never `/tmp`.
- Commit after every task via the `git-commit` skill with a Conventional Commits subject; never hand-write `git commit`.
- Tracker freshness: scope changes update `TODO.md`/`IDEAS.md`/plan docs in the same commit.
- Library behavior questions: Context7/official docs first, credible GitHub examples second, artifact decompile last-resort with a stated source (AGENTS.md lookup order).

## Review re-verification (HEAD `c8d829a` vs review's `33606f5`)

- **Stale — dropped:** "Room 3→4 doesn't exist yet" (test-audit §3). `c8d829a` shipped `MIGRATION_3_4`, schema 4, `SmartTagEntity.hiddenOnKeyboard`, filtered `ImageDao` subqueries, and migration/DAO/repository/provider/tag/preview/screen tests. Nothing to do.
- **Corrected — H3 is worse than reviewed:** the review left `[UNVERIFIED]` that androidx consumer rules keep the reflective classes. Inspected the resolved AARs' `proguard.txt` in the Gradle cache (2026-12-27): `androidx.lifecycle:lifecycle-runtime-android:2.10.0`, `androidx.savedstate:savedstate-android:1.5.0`, `androidx.activity:activity:1.9.3`, `androidx.compose.ui:ui-android:1.13.1` — **none** keeps `ViewTreeLifecycleOwner` / `ViewTreeSavedStateRegistryOwner`. The comment at `app/build.gradle.kts:52-55` is wrong; explicit keep rules are required (Task 3).
- **Line drift:** `LibraryProvider.kt` (openFile now ~149-165), `LibraryScreen.kt` (hooks ~158-177), `TagManagerScreen.kt`, `DaoTest.kt` (insertAppends now :60), `ProviderContractTest.kt` (settings pins now :261+), `KeyboardPanelTest.kt` (density pin now :426), `SettingsRepository.kt` (coercion :59-62). All findings re-cited at current lines below.
- **Still valid at HEAD:** H1 (no `.github/`), H2 (debug-key fallback at `app/build.gradle.kts:58-63`), M1-M7, L1-L9, N1-N6, all test-audit items except the Room one.

## Scope check

The findings span independent subsystems (CI/infra, build signing, R8, test suite, data-layer security, docs, refactors), so writing-plans would normally suggest separate plans. **Recommendation: keep ONE plan.** The tasks share one spec, one global-constraint set, and a strict risk ordering; phases are independently shippable (each task = green build + commit), and splitting would multiply context-switching for a solo repo without reducing any task's risk. If execution stalls mid-Phase 4/5, stopping there loses nothing — Phases 1-3 are the value (Phase 5's leftover sweep is by definition last and optional in size).

## File structure (what this plan creates/changes)

| File | Action | Responsibility |
|---|---|---|
| `.github/workflows/ci.yml` | Create | JVM gate: ktlint + detekt + unit tests on push/PR |
| `.github/workflows/instrumented.yml` | Create | Manual-dispatch emulator runs of the AGENTS batches |
| `app/build.gradle.kts` | Modify | Warn-only signing notice + signer logging |
| `keystore.properties.example`, `AGENTS.md` | Modify | Document the new signing behavior; batch-list fix |
| `keyboard/consumer-rules.pro` | Create | R8 keeps for the two reflective androidx classes |
| `core/src/main/kotlin/app/pjb/reactum/core/FieldClassification.kt` | Create | Pure-JVM hostile-input bit math (+ mirrored InputType constants) |
| `core/src/main/kotlin/app/pjb/reactum/core/LibraryProtocol.kt` | Create | Provider authority/path/column string constants (pure JVM) |
| `core/src/test/kotlin/app/pjb/reactum/core/FieldClassificationTest.kt` | Create | JVM tests for the bit math |
| `app/src/main/kotlin/app/pjb/reactum/data/prefs/SettingsCoercion.kt` | Create | Pure coercion helpers extracted from `SettingsRepository` |
| `app/src/test/kotlin/app/pjb/reactum/data/prefs/SettingsCoercionTest.kt` | Create | First `:app` JVM test source set |
| `app/src/main/kotlin/app/pjb/reactum/data/ImageStorage.kt` | Modify | Byte cap + pixel cap + clean failure |
| `keyboard-ui/.../KeyboardGridLayout.kt`, `KeyboardPanel.kt` | Modify | Delete retained `VerticalGrid` branch |
| `app/src/main/kotlin/app/pjb/reactum/provider/LibraryContract.kt`, `LibraryProvider.kt` | Modify | Delegate to `LibraryProtocol`; KDoc on ignored query args |
| `keyboard/.../LibraryClient.kt` | Modify | Use `LibraryProtocol` constants instead of mirrored literals |
| `app/.../ui/library/LibraryScreen.kt`, `ui/settings/SettingsScreenHooks.kt` | Modify | `internal` + `BuildConfig.DEBUG`-gated test hooks |
| `planning/mvp-report.md`, `planning/implementation-plan.md`, `planning/ui-rewrite-plan.md` | Modify | Correct false claim; historical banners |
| Deleted test functions | Modify | See Task 4 (exact names listed there) |
| `app/.../ui/settings/SettingsScreen.kt`, `ui/library/LibraryScreen.kt`, `ui/tags/TagManagerScreen.kt`, `ui/library/ImageEditorSheet.kt`, `keyboard-ui/.../KeyboardPanel.kt` + new sibling files | Modify/Create | Task 13: leftover L7 Compose sub-section extractions (behavior-preserving code motion) |

## Review Focus

Input/failure classes the spec implies that no single existing task's tests cover — each pinned to its owning task below:

1. **Oversized share-in** (a 200 MB or 100-megapixel image shared from any app): import must reject cleanly with the stored library unchanged, not OOM or fill storage — Task 7.
2. **Dead/unreadable shared URI**: `copyIn` must fail with a clear error and leave no partial file or DB row — Task 7.
3. **Malformed provider file URIs** (`images/abc/file`, `images/1/file/extra`, unknown id): `openFile` returns null, never crashes or leaks a path — Task 6.
4. **Corrupt DataStore values** (garbage `theme` string, out-of-range `gridColumns`/`keyboard_height_step` ints written out-of-band): settings must never crash the IME or app — missing/null values coerce to documented defaults; corrupt out-of-range ints clamp into the valid range (garbage enum strings → default) — Task 5.
5. **Release/R8 surface**: the IME's reflective `ViewTree*Owner` tagging must survive minification or Compose silently misbehaves in release only — Task 3 (mapping.txt identity check + emulator smoke).

---

## Phase 1 — Release blockers

### Task 1: CI workflows (H1)

**Files:**
- Create: `.github/workflows/ci.yml`
- Create: `.github/workflows/instrumented.yml`
- Modify: `AGENTS.md` (Build & Test section)

**Interfaces:**
- Consumes: nothing.
- Produces: CI gate commands that later tasks' commits are validated by: `./gradlew ktlintCheck detekt test :app:assembleDebug` (push/PR) and the two `:app` connected batches + `:keyboard:connectedDebugAndroidTest` (manual dispatch).

- [ ] **Step 1: Write `.github/workflows/ci.yml`** — triggers `push` to `main` + `pull_request`; `concurrency` cancel-in-progress per ref; job `jvm-gates` on `ubuntu-latest`: `actions/checkout@v4` → `actions/setup-java@v4` (temurin, `java-version: 17` — matches `jvmToolchain(17)`; host/CI never needs JDK 27) → `gradle/actions/setup-gradle@v4` (default dependency+build caching) → `run: ./gradlew ktlintCheck detekt test :app:assembleDebug`. `test` aggregates the JVM suites (`:core:test`, `:keyboard:test`, and `:app` unit tests once Task 5 adds them); no emulator, no signing.
- [ ] **Step 2: Write `.github/workflows/instrumented.yml`** — `workflow_dispatch` ONLY (no cron: GitHub-hosted emulator runs are slow/flaky and AGENTS.md's batch side effects — APK uninstall, empty library, IME-default fragility — need a human present). Job uses `reactivecircus/android-emulator-runner@v2` (latest 2.38.0; api-level 35, x86_64, `script:` block) running, in order: the AGENTS data+provider batch, the AGENTS UI/Compose batch, then `./gradlew :app:assembleDebug` + `adb install -r app/build/outputs/apk/debug/app-debug.apk` (the `:app` connected batches uninstall it; provider-backed `:keyboard` tests need it installed), then `./gradlew :keyboard:connectedDebugAndroidTest`. No `export ANDROID_SERIAL` needed inside the script: the runner injects `ANDROID_SERIAL=emulator-5554` itself, and each `script:` line runs in a separate `sh -c`, so an export would not persist anyway.
- [ ] **Step 3: Fix the AGENTS.md batch list** — the data+provider batch is missing `app.pjb.reactum.data.db.LibraryMigrationTest` (exists since before `c8d829a`; verified absent from AGENTS.md:42). Add it after `...data.db.DaoTest`. Note in the commit body that CI now encodes these commands.
- [ ] **Step 4: Verify** — `./gradlew ktlintCheck detekt test :app:assembleDebug` passes locally (proves the CI command line); `actionlint` if available, else YAML-parse both files. No Gradle test behavior changed.
- [ ] **Step 5: Commit** via `git-commit` skill: `ci: add JVM gate workflow and manual instrumented workflow`.

### Task 2: Warn on debug-signed release builds (H2)

**Files:**
- Modify: `app/build.gradle.kts` (signing block ~:37-63)
- Modify: `keystore.properties.example`
- Modify: `AGENTS.md` (Signing line)

**Interfaces:**
- Consumes: nothing.
- Produces: build-log line `Reactum release signing: <keystore.properties|DEBUG KEY>` (always, `logger.lifecycle`); when `keystore.properties` is absent, an additional `logger.warn` naming the debug key and the fix.

Behavior decision (user-approved 2026-12-28): **warn-only, never fail.** A release assemble/bundle without `keystore.properties` still signs with the debug key, but the build log must state it explicitly. No `GradleException`, no `-PallowDebugSignedRelease` property, no new Gradle property of any kind. `./gradlew build` stays green on a keystore-less clone (it assembles the debug-signed release variant). Debug builds are untouched (they always use the debug key). Cost if wrong: a debug-signed release could ship carrying only a warning in the log — accepted by the user.

- [ ] **Step 1: Implement warn + signer logging** in `app/build.gradle.kts` — keep the existing debug-key fallback for `signingConfig`, and make the choice visible in the build log (no `tasks.matching`/`doFirst` guard, no thrown exceptions):

```kotlin
// after the signingConfig resolution in buildTypes.release (or adjacent to it):
if (keystoreProperties.isEmpty()) {
    logger.warn(
        "Reactum release signing: keystore.properties not found — this release " +
            "will be signed with the DEBUG key. Fix: copy keystore.properties.example " +
            "to keystore.properties and fill in real values."
    )
}
logger.lifecycle("Reactum release signing: " +
    if (keystoreProperties.isNotEmpty()) "keystore.properties" else "DEBUG KEY")
```

Exact placement is the implementer's call as long as both lines run on every release configuration of `:app` (a `gradle.properties`-less clone must not crash — no provider access on absent files).

Also update the stale comment at :52-55 (it claims consumer rules keep the reflective classes — disproven in Task 3; reword to point at `keyboard/consumer-rules.pro`).

- [ ] **Step 2: Verify both keystore states + full build** — with the keystore temporarily moved away (or on a keystore-less state): `./gradlew :app:assembleRelease` SUCCEEDS and the log contains the warning line plus `Reactum release signing: DEBUG KEY`. With the real `keystore.properties` present (exists locally, gitignored): `./gradlew :app:assembleRelease` logs `Reactum release signing: keystore.properties` and no warning. `./gradlew build` green in both states; `./gradlew :app:assembleDebug` unaffected. Restore `keystore.properties` before finishing.
- [ ] **Step 3: Update docs in the same commit** — `keystore.properties.example` header (replace "fall back to the shared debug key" with: absent → build succeeds but logs an explicit warning and signs with the debug key; provide real values for distributable releases) and AGENTS.md Signing line (replace "falling back to the debug key when absent" with the warn behavior).
- [ ] **Step 4: Commit** via `git-commit`: `build: warn on debug-signed release builds`.

### Task 3: R8 keep rules for reflective IME owner tagging (H3)

**Files:**
- Create: `keyboard/consumer-rules.pro`
- Modify: `keyboard/build.gradle.kts` (`defaultConfig { consumerProguardFiles("consumer-rules.pro") }`)

**Interfaces:**
- Consumes: nothing.
- Produces: consumer rules propagated into the `:app` R8 run; verification artifact `app/build/outputs/mapping/release/mapping.txt`.

Keep-rule source (stated per AGENTS lookup order): **Gradle-cache AAR inspection**, 2026-12-27 — `proguard.txt` inside `lifecycle-runtime-android:2.10.0`, `savedstate-android:1.5.0`, `activity:1.9.3`, `ui-android:1.13.1` contains no keep for the two classes (they exist in the AARs' `classes.jar` but are unkept); R8 renames unkept reachable classes, so `Class.forName("androidx.lifecycle.ViewTreeLifecycleOwner")` in `ReactumKeyboardService.reflectStatic` (:151-165, reflective strings verified at HEAD) would fail in release. Docs were not consulted because this is an artifact-shipped-facts question, which the lookup order assigns to decompile/inspect.

- [ ] **Step 1: Write `keyboard/consumer-rules.pro`**:

```
# ReactumKeyboardService resolves these by name (Class.forName) to tag the IME
# window tree; R8 would otherwise rename them. No androidx consumer rule keeps
# them (verified against the resolved AARs' proguard.txt, 2026-12-27).
-keep class androidx.lifecycle.ViewTreeLifecycleOwner { <methods>; }
-keep class androidx.savedstate.ViewTreeSavedStateRegistryOwner { <methods>; }
```

- [ ] **Step 2: Wire it** — `consumerProguardFiles("consumer-rules.pro")` in `keyboard/build.gradle.kts` `defaultConfig`. Library module keeps no signing config (unchanged).
- [ ] **Step 3: Automated verification** — `./gradlew :app:assembleRelease` (succeeds with or without `keystore.properties` — Task 2 is warn-only; locally it signs with the real keystore), then `grep "ViewTree" app/build/outputs/mapping/release/mapping.txt` must show identity mappings (`androidx.lifecycle.ViewTreeLifecycleOwner -> androidx.lifecycle.ViewTreeLifecycleOwner:`), not obfuscated names.
- [ ] **Step 4: Emulator smoke (manual, record result)** — `ANDROID_SERIAL=emulator-5554 adb install -r app/build/outputs/apk/release/app-release.apk`; set Reactum default IME, type in a normal text field (Compose renders = owner tagging worked) and in a password field (grid disabled). Reinstall `app-debug.apk` + test APKs afterwards (release install clobbers debug; connected runs uninstall). Append the pass to `docs/device-verification.md` as a release-R8 entry (same commit).
- [ ] **Step 5: Commit** via `git-commit`: `build: keep reflective ViewTree owner classes under R8`.

## Phase 2 — Test-suite truth

### Task 4: Delete tautological and duplicate tests (M1-M3, audit §4)

**Files:**
- Modify: `keyboard/src/androidTest/kotlin/app/pjb/reactum/keyboard/LibraryClientTest.kt`
- Modify: `core/src/test/kotlin/app/pjb/reactum/core/ContractTest.kt`
- Modify: `app/src/androidTest/kotlin/app/pjb/reactum/data/db/DaoTest.kt`
- Modify: `app/src/androidTest/kotlin/app/pjb/reactum/ui/library/ReorderTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: none (deletions only; kept tests own the invariants — no new assertions needed because `ProviderContractTest.settingsQueryReflectsStored*` (:261+), `RepositoryTest.importCopiesBytesAndInsertsRowAfterMaxPosition` (:53), and `RepositoryTest.reorderPersistsGapFreePositions` (:91) already pin them concretely).

Exact deletions (names verified at HEAD):
- [ ] **Step 1: `LibraryClientTest`** — delete `darkThemeResolvesNullOrBoolean` (:52-56, `dark == null || true || false`) and `wallpaperColorsReturnsValidBoolean` (:64-68, `flag == true || false`). KEEP `gridColumnsReturnsProviderValue` and `limitIsHonored` with an added KDoc line: plumbing smoke only — concrete values are owned by `ProviderContractTest.settingsQueryReflectsStored*` (the :keyboard suite cannot seed the app DB).
- [ ] **Step 2: `ContractTest`** — delete case `"fake source round-trips meta through query and resolve"` and the now-unused `private class FakeImageSource`. Keep the mime cases, the `limit 200` default pin (add KDoc "contract decision, not an implementation detail"), and `ImageMeta defaults smartTags`.
- [ ] **Step 3: `DaoTest`** — delete `insertAppendsPositionViaMaxPositionPlusOne` (:60-68; it computes its own expected value — the append policy lives in `LibraryRepository.import` and is covered by `RepositoryTest`). Keep `updatePositionsMakesPositionsGapFreeAfterMoveToFront` as the DAO unit.
- [ ] **Step 4: `ReorderTest`** — delete `repositoryReorderRenumbersGapFreeAndPersists` (:44-65; duplicate of `RepositoryTest.reorderPersistsGapFreePositions`). Keep the two UI-level drag tests.
- [ ] **Step 5: Verify** — `./gradlew :core:test` (ContractTest) and `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.pjb.reactum.data.db.DaoTest,app.pjb.reactum.ui.library.ReorderTest` + `:keyboard:connectedDebugAndroidTest` (LibraryClientTest) — all green.
- [ ] **Step 6: Commit** via `git-commit`: `test: delete tautological and duplicate assertions`.

### Task 5: JVM extraction — field classification + settings coercion (M7, audit §3.6)

**Files:**
- Create: `core/src/main/kotlin/app/pjb/reactum/core/FieldClassification.kt`
- Create: `core/src/test/kotlin/app/pjb/reactum/core/FieldClassificationTest.kt`
- Modify: `keyboard/src/main/kotlin/app/pjb/reactum/keyboard/FieldState.kt`
- Modify: `keyboard/src/androidTest/kotlin/app/pjb/reactum/keyboard/FieldStateTest.kt` (shrink to constant-parity)
- Create: `app/src/main/kotlin/app/pjb/reactum/data/prefs/SettingsCoercion.kt`
- Create: `app/src/test/kotlin/app/pjb/reactum/data/prefs/SettingsCoercionTest.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/prefs/SettingsRepository.kt`
- Modify: `app/src/androidTest/kotlin/app/pjb/reactum/data/prefs/SettingsRepositoryTest.kt`
- Modify: `app/build.gradle.kts` (add `testImplementation(libs.junit)`)

**Interfaces:**
- Consumes: nothing.
- Produces:
  - `core`: `object InputTypeFlags` — `const val MASK_CLASS = 0xf`, `MASK_VARIATION = 0xff0`, `CLASS_TEXT = 1`, `VARIATION_PASSWORD = 0x80`, `VARIATION_WEB_PASSWORD = 0xe0`, `VARIATION_VISIBLE_PASSWORD = 0x90`, `CLASS_NUMBER = 2`, `CLASS_PHONE = 3` (each commented "mirrors android.text.InputType, stable since API 1"); `fun isHostileInputType(inputType: Int): Boolean` (exact copy of the current `FieldState.kt:20-33` when-logic). Correction 2026-12-28: the original brief's hex values (`0xff0000`/`0x11`/`0x12`/`0x13`) were wrong; the shipped values are the real `android.text.InputType` constants verified against the android-37.1 `android.jar`, and the parity androidTest (`mirroredConstantsMatchAndroidTextInputType`) pins each constant to the platform value.
  - `:app` prefs: `internal fun coerceGridColumns(stored: Int?): Int`, `internal fun coerceKeyboardHeightStep(stored: Int?): Int`, `internal fun <reified T : Enum<T>> String?.coercedEnumOrNull(): T?` (move existing `toEnumOrNull`); `SettingsRepository`'s read path calls them. Semantics (reconciled 2026-12-28 with the shipped implementation, replacing the original "behavior identical" wording): missing/null → documented default; out-of-range corrupt ints clamp into the valid range (matching the write-side `coerceIn`); garbage enum strings → default — never crash.

- [ ] **Step 1: Write failing JVM tests** `FieldClassificationTest` (Kotest `StringSpec`, matching `ContractTest` style) covering all 8 current `FieldStateTest` cases at the `isHostileInputType` level: password/web-password/visible-password → true; number, number+password-variation, phone → true; plain text, email → false; text + flag-bit noise (`or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS` equivalents via raw ints) → still classified by mask.
- [ ] **Step 2: Run `./gradlew :core:test`** — expect FAIL (symbol not found).
- [ ] **Step 3: Implement `FieldClassification.kt`** in `:core` (pure JVM; mirrored constants with the parity guarantee documented in KDoc + the androidTest parity test in Step 5 guarding drift). Rewire `keyboard/.../FieldState.kt`: delete the private `isHostileInputType`, call `app.pjb.reactum.core.isHostileInputType`.
- [ ] **Step 4: Run `./gradlew :core:test`** — PASS.
- [ ] **Step 5: Shrink `FieldStateTest`** to a single parity test `mirroredConstantsMatchAndroidTextInputType` asserting each `InputTypeFlags` constant equals the `android.text.InputType` value (this is the drift guard for the mirror; the behavioral cases now live on JVM). Run `ANDROID_SERIAL=emulator-5554 ./gradlew :keyboard:connectedDebugAndroidTest`.
- [ ] **Step 6: Write failing coercion tests** `SettingsCoercionTest` (JUnit4, new `app/src/test` source set): `coerceGridColumns(null)==3`, `(9)==5`, `(0)==2`, `(4)==4`; `coerceKeyboardHeightStep(null)==2`, `(7)==3`, `(-1)==0`; `coercedEnumOrNull` garbage→null, valid→enum. Add `testImplementation(libs.junit)` to `:app`.
- [ ] **Step 7: Run `./gradlew :app:testDebugUnitTest`** — FAIL (not defined). Implement `SettingsCoercion.kt`, rewire `SettingsRepository` read path (:55-62) to use it. Run again — PASS. CI's `test` task now includes these automatically (Task 1).
- [ ] **Step 8: DataStore corruption test (instrumented)** — add `corruptThemeStringFallsBackToSystem` to `SettingsRepositoryTest`: write raw `stringPreferencesKey("theme") = "not-a-mode"` through the test DataStore, assert `settings.first().theme == ThemeMode.SYSTEM`. Run the data+provider AGENTS batch. Justification (AGENTS "new tests only on request" tension): explicitly requested by review audit §3.5.
- [ ] **Step 9: Commit** via `git-commit`: `test: move field classification and settings coercion to JVM tests`.

### Task 6: Provider `openFile` negative-path tests (audit §3.3)

**Files:**
- Modify: `app/src/androidTest/kotlin/app/pjb/reactum/provider/ProviderContractTest.kt`

**Interfaces:**
- Consumes: `LibraryContract.fileUri` (existing).
- Produces: none.

Justification: explicitly requested (audit §3.3) — the guard clauses at `LibraryProvider.openFile` (:149-165) have only the happy path tested (:250).

- [ ] **Step 1: Add three tests** — `openFileRejectsNonNumericId`, `openFileRejectsExtraSegments`, `openFileRejectsUnknownId`; build each URI from `LibraryContract.AUTHORITY` plus the raw malformed path shape (`images/abc/file`, `images/1/file/extra`, `images/999999/file`) so an authority rename can't make the test pass vacuously. Assertion premise (corrected 2026-12-28 — the original brief's `assertThrows(FileNotFoundException)` was stale): `ContentResolver.openFileDescriptor` is `@Nullable` and returns **null** when the provider declines (verified against device API 36 and AOSP `android-12..main`), so tests assert a null descriptor with a narrow FNF tolerance (some API levels/paths surface FNF instead).
- [ ] **Step 2: Run** the data+provider AGENTS batch (`ANDROID_SERIAL=emulator-5554`) — expect FAIL on the unknown-id case only if guards are broken; all three should pass immediately against current guards (they pin behavior, red-proof by temporarily flipping `FILE_URI_SEGMENTS` check if desired — optional).
- [ ] **Step 3: Commit** via `git-commit`: `test: cover provider openFile reject paths`.

### Task 7: Import size caps + failure-path tests (M5, audit §3.4)

**Files:**
- Modify: `app/src/main/kotlin/app/pjb/reactum/data/ImageStorage.kt`
- Modify: `app/src/androidTest/kotlin/app/pjb/reactum/data/import/ImageImporterTest.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/di/AppModules.kt` only if the constructor change breaks the Koin definition (default args keep it source-compatible — check, likely no change).

**Interfaces:**
- Consumes: nothing.
- Produces: `ImageStorage(context: Context, maxImportBytes: Long = DEFAULT_MAX_IMPORT_BYTES, maxDecodePixels: Long = DEFAULT_MAX_DECODE_PIXELS)`; constants `DEFAULT_MAX_IMPORT_BYTES = 50L * 1024 * 1024` (comment: 50 MiB — generous for phone photos, bounds storage + decode memory for share-in from any app) and `DEFAULT_MAX_DECODE_PIXELS = 200_000_000L` (comment: ~200 MP ceiling so real 200 MP phone cameras still import; a decoded ARGB bitmap is ~4 B/px, and the 50 MiB byte cap already bounds compressed input); new `class ImportRejectedException(message: String) : Exception(message)` in the same file.

- [ ] **Step 1: Write failing tests** in `ImageImporterTest` (injectable small caps via the new constructor args on a locally-built `ImageStorage`):
  - `importRejectsFileOverByteCap` — seed a fixture larger than a 1 KiB cap → `ImportRejectedException`, `imageDao().observeAll().first()` empty, `filesDir/images` has no leftover file (partial-file cleanup asserted).
  - `importRejectsImageOverPixelCap` — cap `maxDecodePixels` below the fixture's real dimensions → `ImportRejectedException`, DB empty.
  - `importFailsOnDeadUri` — `Uri.parse("content://app.pjb.reactum.nonexistent/images/1")` → exception propagates (current `FileNotFoundException` behavior wrapped or kept — keep FNF, assert type), DB unchanged, no partial file.
- [ ] **Step 2: Run** `ANDROID_SERIAL=emulator-5554 ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=app.pjb.reactum.data.import.ImageImporterTest` — FAIL (caps not implemented).
- [ ] **Step 3: Implement** — `copyIn`: copy in 64 KiB chunks through a counting loop, delete the target and throw `ImportRejectedException` past `maxImportBytes`; `probe`: use `ImageDecoder.decodeDrawable(source) { decoder, info -> if (info.size.x * info.size.y > maxDecodePixels) throw ... }` via the header listener (dimensions read before decode — no `setTargetSize`, so stored metadata stays truthful). Dead-URI path already throws FNF — keep, and ensure the partial-target cleanup covers it.
- [ ] **Step 4: Run the same batch** — PASS. Then the full data+provider batch.
- [ ] **Step 5: Commit** via `git-commit`: `feat(data): cap import size and pixels with clean rejection`.

### Task 8: Test hygiene — brittle pins (N2-N4)

**Files:**
- Modify: `keyboard/src/androidTest/kotlin/app/pjb/reactum/keyboard/KeyboardPanelTest.kt`
- Modify: `app/src/androidTest/kotlin/app/pjb/reactum/ui/library/ReorderTest.kt`
- Modify: `keyboard/src/androidTest/kotlin/app/pjb/reactum/keyboard/ServiceSmokeTest.kt`

**Interfaces:** none.

- [ ] **Step 1: `KeyboardPanelTest` :426** — replace `assertEquals(24f * 3f, probe.height, 2f)` with the sibling-test pattern (`target.resources.displayMetrics.density`, see :362): `24f * density`.
- [ ] **Step 2: `ReorderTest` :74-80** — replace `repeat(50) { Thread.sleep(100) }` polling with `composeTestRule.waitUntil(timeoutMillis = 5_000) { ... }` around the same predicate.
- [ ] **Step 3: `ServiceSmokeTest` :33-43** — add one warm-up `onCreateInputView` pass before timing, and raise the budget to `2_000` ms with an inline comment (CI-loaded machines; the 500 ms pin was an emulator-local artifact). Keep the test name or rename to `...Under2s` — rename, and update the class KDoc.
- [ ] **Step 4: Verify** — `:keyboard:connectedDebugAndroidTest` + the UI batch containing `ReorderTest`, `ANDROID_SERIAL=emulator-5554`.
- [ ] **Step 5: Commit** via `git-commit`: `test: de-flaky density pin, sleep polling, and bind budget`.

## Phase 3 — Docs truth (M6)

### Task 9: Correct stale claims and banner historical plans

**Files:**
- Modify: `planning/mvp-report.md`
- Modify: `planning/implementation-plan.md`
- Modify: `planning/ui-rewrite-plan.md`

**Interfaces:** none.

- [ ] **Step 1: `mvp-report.md` :22** — replace "ProviderContractTest (incl. ungranted-client denial)" with: provider guard verified by design (signature-level permission, same-cert test apps cannot exercise denial in-package) + `ProviderProbeTest` positive path; denial remains a manual/structural check (also fix the :59 checklist item wording if it implies an automated test).
- [ ] **Step 2: `:picker-ui` references** (verified counts at HEAD: `implementation-plan.md` ×13, `ui-rewrite-plan.md` ×16) — do NOT rewrite history: add a one-line banner under each file's title: "> Historical document — `:picker-ui` was dissolved into `:keyboard-ui`/`:app` in the 2026-12 UI rewrite; module references below are pre-dissolution." `TODO.md`'s picker-ui lines are already checked off — leave them.
- [ ] **Step 3: Verify** — `grep -c "ungranted-client denial" planning/mvp-report.md` → 0; banners render (manual read). No code touched; `./gradlew detekt ktlintCheck` unaffected but run per task-boundary rule only if any Kotlin file was touched (none).
- [ ] **Step 4: Commit** via `git-commit`: `docs(planning): correct provider denial claim, banner historical plans`.

## Phase 4 — Refactors

### Task 10: Delete the retained `VerticalGrid` branch (L4)

**Files:**
- Modify: `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/KeyboardGridLayout.kt` (delete file)
- Modify: `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/KeyboardPanel.kt`
- Modify: `keyboard/src/androidTest/kotlin/app/pjb/reactum/keyboard/KeyboardPanelTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `KeyboardPanel`/`KeyboardSkeleton`/`GridContent` lose the `gridLayout: KeyboardGridLayout` parameter entirely (callers at `KeyboardPanel.kt:121,231,259` and the `keyboard/.../KeyboardPanel.kt:35` wrapper drop the arg; `gridColumns` stays — still consumed by preview + future two-row design).

- [ ] **Step 1: Delete** `KeyboardGridLayout.kt`; remove both `KeyboardGridLayout.VerticalGrid ->` branches (`KeyboardPanel.kt:556-576, 648-...`) and the parameter + import + KDoc mentions (:92-94, :118, :319, :539-541).
- [ ] **Step 2: Update `KeyboardPanelTest`** — delete the VerticalGrid-seam test (:168-184 area, `gridLayout = KeyboardGridLayout.VerticalGrid`); its gridColumns coverage intent is preserved by the preview-side geometry tests.
- [ ] **Step 3: Verify** — `./gradlew build` (compile + lint gate) then `ANDROID_SERIAL=emulator-5554 ./gradlew :keyboard:connectedDebugAndroidTest` and the `:app` UI batch (preview parity tests). Git history preserves the branch; the TODO.md two-row design re-adds a grid deliberately.
- [ ] **Step 4: Commit** via `git-commit`: `refactor(keyboard-ui): delete retained VerticalGrid branch`.

### Task 11: Provider contract constants to `:core` (L3, N5, L1-KDoc)

**Files:**
- Create: `core/src/main/kotlin/app/pjb/reactum/core/LibraryProtocol.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/provider/LibraryContract.kt`
- Modify: `app/src/main/kotlin/app/pjb/reactum/provider/LibraryProvider.kt`
- Modify: `keyboard/src/main/kotlin/app/pjb/reactum/keyboard/LibraryClient.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `object LibraryProtocol` (pure JVM, strings only): `AUTHORITY = "com.reactum.library"`, `IMAGES_PATH = "images"`, `SETTINGS_PATH = "settings"`, `FILE_SEGMENT = "file"`, `COL_ID`, `COL_GRID_COLUMNS = "grid_columns"`, `COL_THEME`, `COL_WALLPAPER_COLORS`, `COL_KEYBOARD_HEIGHT_STEP`, `COL_SMART_TAGS`, `COL_NAME`, `COL_MIME`, `COL_TAGS`, `COL_POSITION`, `COL_WIDTH`, `COL_HEIGHT`, `CHUNK = 256` (values copied verbatim from current `LibraryContract`). `LibraryContract` keeps its `Uri` builders but delegates names/values to `LibraryProtocol`; `LibraryClient` deletes its mirrored literals (:45-63) and references `LibraryProtocol`. `DebugSeeder.PROVIDER_AUTHORITY` (FileProvider authority) is a different constant — untouched.

- [ ] **Step 1: Create `LibraryProtocol`** with a KDoc noting it is the single source for both sides of the provider seam (IME cannot depend on `:app`).
- [ ] **Step 2: Rewire** `LibraryContract` + `LibraryClient`; add the L1 KDoc to `LibraryProvider.query` (:43-58): "projection/sortOrder/selection other than the literal `\"limit\"` selection are intentionally ignored; callers must not pass them (silent wrong results)."
- [ ] **Step 3: Verify** — `./gradlew build`; `:core:test` (LibraryClientTest's `fileUriMapsStringOnly` pins the URI shape); data+provider batch (ProviderContractTest asserts column names end-to-end).
- [ ] **Step 4: Commit** via `git-commit`: `refactor: move provider protocol constants to :core`.

### Task 12: Test hooks — internal + debug-gated (M4)

**Files:**
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryScreen.kt` (hooks object :158-177 + read sites :328-338, :433, :837-884)
- Modify: `app/src/main/kotlin/app/pjb/reactum/ui/settings/SettingsScreenHooks.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: both hook objects become `internal`; every read goes through `internal inline fun <T> debugHook(read: () -> T): T? = if (BuildConfig.DEBUG) read() else null`.

Mechanics (verified feasible): `:app` androidTest is a friend compilation of main, so `internal` members are reachable from tests; tests run against the debug variant, where `BuildConfig.DEBUG` is a compile-time constant `true` — the `if` folds away. In release, `BuildConfig.DEBUG` is `false`, so R8 eliminates every hook read and the objects become unreferenced (shrunk). No DI/Koin surgery, no source-set splits, no impossible mechanics.

- [ ] **Step 1: Convert** both objects to `internal`, add `debugHook` (same file as each object), rewire all read sites (LibraryScreen :328-338, :433, :837-884; SettingsScreen intentSink site).
- [ ] **Step 2: Verify** — `./gradlew :app:assembleDebug` + the UI batch classes that use hooks (`NavigationTest,LibraryScreenTest,ImageEditorSheetTest,SettingsScreenTest,TagManagerTest`), `ANDROID_SERIAL=emulator-5554`; `./gradlew :app:assembleRelease` compiles (release path type-checks with hooks gated; warn-only signing per Task 2).
- [ ] **Step 3: Commit** via `git-commit`: `refactor(app): gate test hooks behind BuildConfig.DEBUG and internal visibility`.

## Phase 5 — Final

### Task 13: Leftover L7 Compose extractions

**Files:**
- Modify (only leftovers that still carry blanket suppressions after Tasks 1-12): `app/src/main/kotlin/app/pjb/reactum/ui/settings/SettingsScreen.kt` (:131, :611), `app/src/main/kotlin/app/pjb/reactum/ui/library/LibraryScreen.kt` (:185, :688), `app/src/main/kotlin/app/pjb/reactum/ui/tags/TagManagerScreen.kt` (:96, :509), `app/src/main/kotlin/app/pjb/reactum/ui/library/ImageEditorSheet.kt` (:69), `keyboard-ui/src/main/kotlin/app/pjb/reactum/keyboardui/KeyboardPanel.kt` (:109, :350) — line numbers verified at HEAD `fc32ebb`, re-verify before editing
- Create: sibling files for each extracted sub-composable (e.g. `SettingsScreen`'s ShareModeDialog morph → its own file)

**Interfaces:**
- Consumes: nothing (pure code motion within/between existing modules; no signature changes to screens).
- Produces: fewer or equal blanket `@Suppress("LongMethod","CyclomaticComplexMethod")` sites; extracted sub-composables live in focused files.

Policy (user-approved 2026-12-28): per-touch splits happen opportunistically — Tasks 10/12 may extract a sub-section only for a screen/area they already touch, never as mandated work here. This task sweeps whatever suppressions remain. Where the review already names a concrete candidate, use it: the `SettingsScreen` ShareModeDialog morph (review's L7 cites `SettingsScreen.kt:600-760` as already a self-contained composable; HEAD suppression at :611 "one cohesive morphing dialog") → its own file; the banner/chips row in `LibraryScreen`. For the rest, verify current HEAD line numbers/constructs before naming candidates — extract only already-cohesive sub-composables (behavior-preserving code motion).

- [ ] **Step 1: Inventory** — `grep -n '@Suppress("LongMethod"'` across the five files; anything Tasks 10/12 already resolved is out of scope here. For each leftover, pick cohesive extraction candidates (verify at HEAD; the two named above first).
- [ ] **Step 2: Extract** — move each candidate sub-composable (plus its private helpers/state holders used only by it) into its own file in the same package; no behavior, parameter, or signature changes. Remove a suppression ONLY where the remaining code no longer triggers detekt — never add or keep suppressions to hide regressions. If a leftover cannot be extracted safely within this plan, record a ledger ruling and add an `IDEAS.md` line instead of forcing it.
- [ ] **Step 3: Verify** — `./gradlew ktlintFormat`, then `./gradlew build` (ktlint + detekt gate; detekt fails if a removed suppression was load-bearing); then the relevant Compose UI androidTest batch (settings/library/tag/editor/preview classes) with `ANDROID_SERIAL=emulator-5554`.
- [ ] **Step 4: Commit** via `git-commit`: `refactor: extract leftover Compose sub-sections` (or per-file split commits as appropriate).

## Deferred / accepted as-is

| Finding | Rationale (one line) |
|---|---|
| L2 `runBlocking` per provider page | Binder threads, 200-row default limit; restructure not worth the risk at current scale. |
| L5 single-impl `ImageSource` | Cheap intent-documenting contract; keep, stop growing (review's own call). |
| L6 `ImageImporter` pass-through | 28 lines, gives tests a target; folding into the repository is churn without benefit. |
| L7 Compose file splits (974/886-line screens) | No functional defect; per-touch policy (user-approved 2026-12-28): split opportunistically when a feature/workstream next touches that screen, leftovers swept in Task 13. Tasks 10/12 may do a split only for a screen/area they already touch — not mandatory. |
| L8 version `0.1-dev`/code 1 | Pre-release hygiene note; no code change now. First release is FOSS-only (user decision 2026-12-28); versionCode-never-regresses policy becomes relevant at the later Play Store release. |
| L9 `allowBackup=true` | Documented decision, no secrets stored; FOSS-only first release (user decision 2026-12-28) — revisit `dataExtractionRules` at the later Play submission. |
| N1 minSdk-31 comment | Verified correct — no action. |
| N6 comment volume | Genuinely "why"-oriented; praise, not a finding. |
| Audit §4 testTag trim | Low value, cross-suite churn; skipped. |
| Audit §3 permission-denial / real-app insertion tests | Impossible in-package / inherently manual; `docs/device-verification.md` is the instrument (Task 3 extends it). |
| Room 3→4 migration gap | Stale — shipped in `c8d829a`. |

## Triage map (every finding accounted for)

| Finding | Disposition |
|---|---|
| H1 no CI | Task 1 |
| H2 debug-key release fallback | Task 2 |
| H3 R8 reflective keeps | Task 3 (corrected: keeps genuinely required) |
| M1 LibraryClientTest tautologies | Task 4 |
| M2 ContractTest fake round-trip | Task 4 |
| M3 DaoTest self-referential append | Task 4 |
| M4 hooks in production sources | Task 12 |
| M5 unbounded import | Task 7 |
| M6 stale docs | Task 9 |
| M7 JVM-side logic untested | Task 5 |
| L1 provider ignores projection/sortOrder | Task 11 (KDoc; behavior accepted) |
| L2 runBlocking on binder | Deferred |
| L3 constant duplication | Task 11 |
| L4 VerticalGrid dead branch | Task 10 |
| L5 single-impl ImageSource | Deferred |
| L6 ImageImporter pass-through | Deferred |
| L7 complexity suppressions / big files | Task 13 (leftover sweep; per-touch policy for opportune splits) |
| L8 version hygiene | Deferred (noted) |
| L9 allowBackup | Deferred (noted) |
| N1 minSdk comment | No action (verified correct) |
| N2 hardcoded density | Task 8 |
| N3 Thread.sleep polling | Task 8 |
| N4 500ms bind budget | Task 8 |
| N5 three authority strings | Task 11 (library ones); FileProvider authority intentionally separate |
| N6 comment volume | No action |
| Audit §3.1 CI runner | Task 1 |
| Audit §3.2 release smoke | Task 3 |
| Audit §3.3 openFile negatives | Task 6 |
| Audit §3.4 import failures | Task 7 |
| Audit §3.5 DataStore corruption | Task 5 |
| Audit §3.6 FieldState on JVM | Task 5 |
| Audit §3 denial/insertion tests | Deferred (manual instrument) |
| Audit §3 Room 3→4 | Stale — dropped |
| Audit §4 reorder duplicates | Task 4 |
| Audit §4 settings-seam duplicates | Task 4 |
| Audit §4 position-append duplicate | Task 4 |
| Audit §4 tag ordering (keep all three) | No action (review says keep) |
| Audit §4 testTag trim | Deferred |
| Top 10 recs 1-10 | Tasks 1, 2, 3, 4, 5, 7, 9, 11+10 (rec 8; L5 half deferred), Task 13 (rec 9 leftover sweep), 6+8 (rec 10) |