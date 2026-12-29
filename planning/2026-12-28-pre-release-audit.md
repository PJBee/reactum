# Reactum 0.1 Pre-Release Audit

- **Date:** 2026-12-28/29 (research fetched 2026-12-29; Maven metadata, GitHub release APIs, OSV queried live that day)
- **Scope:** read-only audit of `main` at `a0a4679` ("chore(deps): bump lifecycle, test-junit, kotest") + live dependency/policy research. No builds, no Gradle runs, no emulator/phone, no tracked-file edits. Version facts are from primary sources cited per section; anything not directly verified is labeled **[UNVERIFIED]**.
- **Research method:** Maven/Google `maven-metadata.xml` for every pin; GitHub Releases API for Coil/Kotlin/detekt/Action tags; OSV API for pinned-coordinate CVEs; ELF program-header parsing of the existing release native libs; repo greps. Context7 CLI was attempted but its bash shim rejected every argument form tried (`libraryName`/`query` JSON/positional) — **no Context7 docs were consulted**; primary sources above were used instead. Do not treat this report as Context7-verified.
- **Parallel work:** the Coil 3 migration is being implemented on the `coil3-migration` branch in a sibling worktree (`reactum-coil3-migration`); that work is not assessed here. This audit assessed `main` at `a0a4679`.

## Severity key

- **BLOCKER** — must fix (or consciously accept + document) before the 0.1 APK is published.
- **SHOULD-FIX** — fix before 0.1 if cheap, otherwise first patch release (0.1.1 / 0.2).
- **NICE/DEBT** — post-0.1; real, but not release-gating.
- **GOOD** — already done right; do not regress.

Every finding: defect · category · evidence · fix + effort · confidence.

---

## 1. Dependency hygiene

### Currency table (pinned → latest **stable**, 2026-12-29)

Source: `dl.google.com/dl/android/maven2/.../maven-metadata.xml`, `repo1.maven.org/maven2/.../maven-metadata.xml`, `plugins.gradle.org` metadata. "Stable" excludes alpha/beta/rc/dev/milestone.

| Pin (`gradle/libs.versions.toml`) | Pinned | Latest stable | Latest overall | Verdict |
|---|---|---|---|---|
| `agp` | 9.5.3 | **9.5.3** | 9.7.0-alpha02 | ✅ current stable |
| `kotlin` | 2.4.21 | **2.5.0** (2026-12-02) | 2.5.20-Beta1 | ⚠️ one stable behind |
| `ksp` | 2.3.16 | **2.3.16** | 2.3.16 | ✅ current |
| `composeBom` | 2026.12.00 | **2026.12.00** | 2026.12.00 | ✅ current |
| `koin` | 4.2.2 | **4.2.2** | 4.3.0-Beta1 | ✅ current stable |
| `room` | 2.8.5 | **2.8.5** | 2.8.5 | ✅ current |
| `coil` | **2.7.0** | **3.7.0** (2026-12-08) | 3.7.0 | ❌ **EOL major behind** — see F-01 |
| `reorderable` | 3.1.0 | **3.1.0** | 3.1.0 | ✅ current |
| `navigationCompose` | 2.10.2 | **2.10.2** | 2.10.2 | ✅ current |
| `datastore` | 1.3.0 | **1.3.0** | 1.4.0-alpha01 | ✅ current stable |
| `lifecycle` | 2.11.1 | **2.11.1** | 2.12.0-rc01 | ✅ current stable |
| `coroutines` | 1.11.0 | **1.11.0** | 1.12.0-rc01 | ✅ current stable |
| `kotest` | 6.3.0 | **6.3.0** | 6.3.0 | ✅ current |
| `androidxTestJunit` | 1.3.0 | **1.3.0** | 1.4.0-alpha04 | ✅ current stable |
| `androidxTestRunner` | 1.6.2 | **1.7.0** | 1.8.0-alpha04 | ⚠️ one stable behind (test-only) |
| `androidx-test:core` | 1.6.1 (inline, toml:45) | **1.7.0** | 1.8.0-alpha04 | ⚠️ one stable behind (test-only) |
| `androidx-uiautomator` | 2.3.0 | **2.4.1** | 2.4.1 | ⚠️ one stable behind (test-only) |
| `junit` | 4.13.2 | **4.13.2** | 4.13.2 | ✅ current (EOL line, but stable & adequate for JVM tests) |
| `ktlint` (Gradle plugin) | 15.0.1 | **15.0.1** | 15.0.1 | ✅ current plugin; note underlying ktlint CLI latest is 1.8.0 — plugin versioning is independent, **[UNVERIFIED]** which CLI 15.0.1 bundles |
| `detekt` | **2.0.0-alpha.8** | *none* — last 1.x stable is **v1.23.8** (2025-02-21) | 2.0.0-alpha.8 | ❌ **alpha-only gate** — see F-02 |
| `androidx-core-ktx` | 1.15.0 (test-only, toml:21) | **1.20.0** | 1.20.0 | ⚠️ five releases behind, but only `androidTestImplementation` |
| `androidx.savedstate` | 1.5.0 inline `keyboard/build.gradle.kts:46` | **1.5.0** | 1.6.0-rc01 | ✅ current stable, but bypasses the catalog |
| `material-icons-extended` | unversioned (app:152, keyboard-ui:42) | via BOM 1.7.8 | 1.7.8 | ✅ BOM-managed; implicit, not a pin |

**Summary:** 17 of 22 pins are current-stable. The baggage is exactly three things: Coil 2 (major EOL), Kotlin one-behind, detekt alpha. Everything else is either current or test-only staleness. The "inherited from Morphe without a currency audit" criticism is fair for Coil (and arguably detekt-alpha), not for the rest of the catalog — do not claim a general hygiene failure the evidence doesn't support.

### Findings

**F-01 — Coil 2.7.0 is the final 2.x release (July 2024); Coil 3.7.0 shipped 2026-12-08.** · BLOCKER · category: dependencies
- Evidence: `libs.versions.toml:10,34-35` (`coil-compose`, `coil-gif`); GitHub `coil-kt/coil` release API: `2.7.0` published 2024-07-17, `3.7.0` published 2026-12-08; `TODO.md` line 1 already flags this as Priority; `keyboard-ui/.../ReactumImageLoader.kt:11-16` documents the 2.x-only decoder-registration contract (`ImageDecoderDecoder` manual factory). Usage sites: `ReactumImageLoader`, `KeyboardPanel.kt:481`, `LibraryScreen.kt:584`, `ImageEditorSheet.kt:175`, `KeyboardTestScreen.kt`, plus `Coil.imageLoader(...).memoryCache?.clear()` in `ReactumKeyboardService.kt:90`.
- Fix: migrate to `io.coil-kt:coil3:*` (new group, `coil3.*` packages, `AsyncImage` from `coil3.compose`, decoder registration via `ImageLoader` factory components — **do not guess APIs; verify against Coil 3.7.0 docs + the in-flight `planning/2026-12-28-plan-coil3-migration.md` first**). Effort: **M** (half-day to 1 day including instrumented GIF/device check; the repo's own plan presumably scopes it).
- Confidence: **high** (dates/artifacts verified live).

**F-02 — Lint gate runs on detekt 2.0.0-alpha.8; no stable 2.x exists.** · BLOCKER (decision) · category: dependencies / build
- Evidence: `libs.versions.toml:19`; plugins.gradle.org metadata lists only `2.0.0-alpha.0 … alpha.8`; GitHub detekt `latest` = `v1.23.8` (2025-02-21). `config/detekt/detekt.yml` is minimal (`buildUponDefaultConfig = true` in every module).
- Fix: pick one deliberately — (a) stay on alpha.8 knowingly (acceptable for a solo app; alpha.8 is the only 2.0 line and has been current for a while), or (b) downgrade to 1.23.8 stable (risk: detekt 1.23's Kotlin support ceiling vs Kotlin 2.4.21 — **[UNVERIFIED]**, must test). Do not leave this as an accident of inheritance. Effort: **S** to decide + verify, **M** if downgrade breaks.
- Confidence: **high** on alpha-only status; **low** on downgrade compatibility.

**F-03 — Kotlin 2.4.21 vs stable 2.5.0 (2026-12-02); KSP pairing unverified.** · SHOULD-FIX · category: dependencies
- Evidence: toml:2; Kotlin `v2.5.0` published 2026-12-02. KSP 2.3.16 is latest overall; whether KSP 2.3.16 is the correct pairing for Kotlin 2.5.0 (KSP versions historically track Kotlin majors/minors) **[UNVERIFIED]** — check KSP release notes before bumping Kotlin alone.
- Fix: bump Kotlin + KSP together, re-run `detekt ktlintCheck test :app:assembleDebug`. Effort: **S** if clean. Confidence: medium.

**F-04 — No lockfiles, no dependency-verification metadata, no automation.** · SHOULD-FIX · category: build / supply chain
- Evidence: no `gradle.lockfile`, no `gradle/verification-metadata.xml`, no Renovate/Dependabot config anywhere; `gradle/` contains only `libs.versions.toml` + `wrapper/`. The Coil miss is precisely the failure mode this prevents.
- Fix (pick minimal): enable Renovate (free for public repos, understands `libs.versions.toml`) with weekly PRs grouped by library, *or* Dependabot (works for Gradle, less granular grouping). Lockfiles (`./gradlew dependencies --write-locks`) are optional for a single-developer repo — they pin transitives but add merge noise; verification metadata (`--write-verification-metadata`) is more valuable for a FOSS release artifact. Effort: **S** for bot config; **S** for verification metadata. Confidence: high (absence verified).
- Also: adopt a dated currency-audit practice — see §7 checklist. A `grep` of the catalog against Maven metadata (like this audit) takes ~10 minutes and is exactly what would have caught F-01.

**F-05 — Catalog bypasses: inline versions in module build files.** · NICE/DEBT · category: dependencies
- Evidence: `keyboard/build.gradle.kts:46` `savedstate:1.5.0`; `app/build.gradle.kts:152` + `keyboard-ui/build.gradle.kts:42` unversioned `material-icons-extended` (BOM-managed, acceptable, but invisible in the audit table above).
- Fix: move `savedstate` into the catalog; leave icons-extended (BOM is the right mechanism). Effort: **XS**. Confidence: high.

**F-06 — core-ktx staleness / transitive constraint: UNVERIFIED.** · NICE/DEBT · category: dependencies
- Evidence: catalog pins `core-ktx 1.15.0`, used only as `androidTestImplementation` (`app/build.gradle.kts:170`). Latest stable is 1.20.0. Whether any transitive (Compose BOM / AGP 9.5.3) forces a higher `strictly`/`require` constraint on the resolved graph **could not be verified without running `./gradlew :app:dependencies`** — deliberately not run (no Gradle during this audit). The premise that a 1.19-strict constraint exists in this repo was **not confirmed** by any grep (no `strictly`/`require(` anywhere).
- Fix: run `./gradlew :app:dependencies --configuration androidTestRuntimeClasspath | grep -i core-ktx` and `./gradlew :app:dependencies --configuration releaseRuntimeClasspath | grep -i core-ktx`, then decide. Bump the catalog pin to 1.20.0 if nothing forces otherwise. Effort: **XS**. Confidence: low on the constraint claim; high on pin staleness.

**F-07 — Test-only pins one stable behind (runner 1.6.2→1.7.0, test-core 1.6.1→1.7.0, uiautomator 2.3.0→2.4.1).** · NICE/DEBT · category: dependencies
- Evidence: currency table. Fix: bump all three together in one `chore(deps)` commit; run instrumented suite once. Effort: **S**. Confidence: high.

**F-08 — CVE sweep on pinned coords: clean; transitives unverified.** · GOOD / partial
- Evidence: OSV API 2026-12-29 returned **0 vulnerabilities** for coil-compose 2.7.0, room-runtime 2.8.5, koin-android 4.2.2, kotlin-stdlib 2.4.21, core-ktx 1.15.0, datastore-preferences 1.3.0, kotlinx-coroutines-core 1.11.0, navigation-compose 2.10.2. Transitive closure was not checked (needs a dependency tree). Fix: add OSV/Dependabot security alerts (free on public repos) rather than a manual sweep. Effort: **XS**.

---

## 2. Build & release engineering

**F-09 — Release notes publish a SHA-256 + artifact name the current build does not produce.** · BLOCKER · category: release engineering
- Evidence: `docs/release-notes.md:5-6` claims `reactum-0.1.apk`, SHA-256 `7ccd4de2…e044`; `app/build.gradle.kts` sets no `applicationId`/`outputFileName`, so `assembleRelease` produces `app/build/outputs/apk/release/app-release.apk` (3.8 MB seen in the existing build tree). The SHA was committed (`a032e78`) *before* the HEAD dep bump (`a0a4679`), so it is **[UNVERIFIED] stale** even if the filename were right. No release was built during this audit, so the SHA cannot be confirmed either way.
- Fix: add a `packaging`/output rename (or `tasks.register<Copy>`/assemble task producing `reactum-<versionName>.apk`), generate the SHA from the *actual* release artifact in the release workflow, and re-verify. Better: never hand-paste a hash — generate it in CI. Effort: **S**. Confidence: high on filename mismatch; medium on staleness.

**F-10 — No release workflow, no tags, no provenance.** · BLOCKER · category: release engineering / CI
- Evidence: `.github/workflows/` has only `ci.yml` + `instrumented.yml`; `git tag -l` → **0 tags**; no `gh release` automation, no checksums/sbom/provenance attestation, no versionCode-from-tag logic.
- Fix: minimal release workflow (tag `v0.1` → build signed release via injected keystore secret → `gh release create` with APK + SHA-256 + notes from `docs/release-notes.md` + `provenance` attestation if desired). Note the existing signing guard means CI release builds fail without a keystore secret — correct behavior, but the secret must be set up (owner said keys backed up; secret injection is a separate step). Effort: **M**. Confidence: high.

**F-11 — GitHub Actions pinned to mutable major tags, no `permissions:` block.** · SHOULD-FIX · category: supply chain
- Evidence: `ci.yml`/`instrumented.yml` use `actions/checkout@v4`, `actions/setup-java@v4`, `gradle/actions/setup-gradle@v4`, `reactivecircus/android-emulator-runner@v2`. Live latest releases (2026-12-29): checkout **v7.0.1**, setup-java **v6.3.0**, gradle/actions **v6.5.0**, emulator-runner **v2.38.0**. No `permissions:` in either workflow (defaults are broader than needed for a read-only CI).
- Fix: pin to full commit SHAs (`uses: actions/checkout@<sha> # v4.x`) and let Dependabot/Renovate bump them; add `permissions: contents: read`. Effort: **S**. Confidence: high.

**F-12 — CI gate omits Android lint; no dependency-review / CodeQL / secret scanning.** · SHOULD-FIX · category: CI
- Evidence: `ci.yml:24` runs only `ktlintCheck detekt test :app:assembleDebug`. No `lint`, no `dependency-submission`, no CodeQL, no secret scanning workflow (GitHub's default secret scanning is free on public repos but its on/off state in repo settings is **[UNVERIFIED]** from the filesystem).
- Fix: add `:app:lintRelease` (or `lint`) to the gate; enable Dependabot alerts + GitHub secret scanning/push protection in settings; add `gradle/actions/dependency-submission` if desired. CodeQL is low-value for a small native Kotlin app — skip or defer consciously. Effort: **S**. Confidence: high on CI content.

**F-13 — Configuration cache, Gradle caching/parallel, daemon JVM not enabled/pinned.** · NICE/DEBT · category: build performance
- Evidence: `gradle.properties` has only `jvmargs`, `useAndroidX`, `kotlin.code.style`, `nonTransitiveRClass`. No `org.gradle.configuration-cache=true`, no `org.gradle.caching=true`, no `parallel`; no `gradle/gradle-daemon-jvm.properties` (toolchain detection relies on the host JDK). The signing guard in `app/build.gradle.kts:64-68` already documents a config-cache-safety concern — enabling the cache would exercise it.
- Fix: enable configuration cache + caching (guard already written cache-safely), add a daemon-JVM toolchain file pinning JDK 17. Effort: **S**, verify with `--configuration-cache` run. Confidence: high on absence; medium on cache-cleanliness.

**F-14 — Wrapper pin is current; validation present.** · GOOD
- Evidence: `gradle/wrapper/gradle-wrapper.properties` → Gradle **9.9.4** (verified current via `services.gradle.org/versions/current` on 2026-12-29) with `validateDistributionUrl=true`; `gradle-wrapper.jar` is whitelisted in `.gitignore` (negation after `*.jar`). NICE follow-up: pin a checksum (`distributionSha256Sum`) in the wrapper properties — Gradle supports it; effort **XS**.

**F-15 — JDK/toolchain: consistent 17 everywhere.** · GOOD (with a note)
- Evidence: `jvmToolchain(17)` in all 4 modules + `compileOptions` 17 + CI `java-version: 17`. AGP 9.5.3's minimum is JDK 17, so this is coherent. **[UNVERIFIED]** whether moving to JDK 21 (current LTS) is required by any future AGP/Kotlin pin — not needed for 0.1; revisit at Kotlin 2.5.0 bump.

**F-16 — R8/minify/shrinkResources on; consumer rules for reflective IME access.** · GOOD
- Evidence: `app/build.gradle.kts:52-57` `isMinifyEnabled` + `isShrinkResources`; `keyboard/consumer-rules.pro` keeps `ViewTreeLifecycleOwner`/`ViewTreeSavedStateRegistryOwner` (reflective tagging in `ReactumKeyboardService.kt`), with a comment recording the 2026-12-27 AAR verification. Release APK is 3.8 MB (existing build tree).

**F-17 — Signing guard is genuinely good.** · GOOD
- Evidence: `app/build.gradle.kts:80-145` fails release packaging without `keystore.properties` unless `-PallowDebugSignedRelease=true`; debug-only CI tasks unaffected. `keystore.properties` and `*.jks` are gitignored; history filename sweep found only `keystore.properties.example` tracked. Local `reactum-release.jks` + `keystore.properties` exist (owner said backed up — the audit cannot and did not inspect their contents).
- Minor: `keystore.properties.example` points `storeFile=../keystore/reactum.jks` but the actual keystore sits at repo root (`./reactum-release.jks`) — template/path drift, fix the example. Effort: **XS**. Also no key-rotation/backup procedure written down; add 3 lines to `BUILD.md`.

**F-18 — minSdk 31 / targetSdk 37 / compileSdk 37+minor1: current, rationale thin.** · GOOD-ish
- Evidence: `app/build.gradle.kts:20-28`. Android 17 (API 37) developer page returns 200 (2026-12-29); minSdk 31 (Android 12) is stated in release notes ("Requires Android 12 or newer") but no in-repo rationale (which APIs need 31? — likely photo-picker/HEIC/Commit-Content maturity). Fix: one comment in `app/build.gradle.kts` recording the rationale. Effort: **XS**. Confidence: high on values; rationale **[UNVERIFIED]** from code alone.

**F-19 — 16 KB page-size: all native libs verified aligned.** · GOOD
- Evidence: ELF `PT_LOAD` `p_align` parsed for all 8 `.so` files in the existing release intermediates (`libandroidx.graphics.path.so`, `libdatastore_shared_counter.so` × 4 ABIs): all `16384`. The app ships no first-party native code (no JNI/CMake) — alignment is entirely a transitive-dependency property. **[UNVERIFIED]** whether AGP enforces it at build time (no explicit `packaging` config); re-run this check after every dependency bump — it belongs in the release checklist. Confidence: high for the checked artifact; medium as an ongoing guarantee.

**F-20 — Predictive back + edge-to-edge: implemented, not just enabled.** · GOOD
- Evidence: `MainActivity.kt:27` + `ShareReceiveActivity.kt:40` `enableEdgeToEdge()`; `ReactumNav.kt:45-57` uses Navigation 2.10 predictive pop enter/exit transitions matched to the normal pop animation. IME window insets handling **[UNVERIFIED]** in detail (IME is a separate window; no `WindowInsets` handling found in `keyboard/src/main` by grep — worth one device pass, low risk).

**F-21 — Baseline profile: present in APK, no explicit generation config.** · NICE/DEBT
- Evidence: `assets/dexopt/baseline.prof` + `baseline.profm` exist in the existing release APK, but there is no `baselineProfiles {}` block, no `:benchmark` module, no macrobenchmark. Whether AGP auto-generated those or a manual step produced them **[UNVERIFIED]**. For an IME, cold-start/onCreateInputView latency is the perf story; a macrobenchmark measuring `onCreateInputView` → first grid render would be the single highest-value perf investment post-0.1. Effort: **M**. Confidence: high on absence of benchmark module.

**F-22 — Versioning policy is sane and documented.** · GOOD
- Evidence: `AGENTS.md` versioning section + `app/build.gradle.kts:25-28` — two-component `versionName` (`0.1`), never three; `versionCode` never regresses (currently 1). Matches owner rule (2026-12-28). Keep. Note: with versionCode 1 at first public release there is no upgrade-compat trap yet; F-Droid requires versionCode monotonicity — same rule.

---

## 3. Security & privacy posture

**F-23 — Manifest exposure is minimal and correct.** · GOOD
- Evidence: `app/src/main/AndroidManifest.xml` + `keyboard/src/main/AndroidManifest.xml`. Exported: `MainActivity` (launcher), `ShareReceiveActivity` (`ACTION_SEND` image/* — required), IME service (`BIND_INPUT_METHOD`), `LibraryProvider` (`exported=true` but `android:permission="com.reactum.permission.ACCESS_LIBRARY"` signature-level). `FileProvider` not exported. No `INTERNET`, no WebView, no deep links, no broadcast receivers of one's own. Provider permission is a documented internal seam (single-package merge) — acceptable, and honestly commented.
- Residual: signature permission is only as strong as key management; if the release key is ever leaked, any app signed with it can read the library. Key hygiene is the control — see F-17.

**F-24 — `allowBackup=true` with no `dataExtractionRules`/`fullBackupContent`.** · SHOULD-FIX (decision) · category: privacy / Play
- Evidence: `app/src/main/AndroidManifest.xml:19`; `grep dataExtractionRules` → nothing. `docs/privacy-policy.md` discloses this accurately ("manifest sets allowBackup=true and defines no backup exclusions… Android may include the image library and database"). TODO.md import/export item notes the 25 MB/app Auto Backup cap. Whether `filesDir/images/` actually lands in a cloud backup (Android backs up filesDir by default unless excluded) **[UNVERIFIED]** by device test.
- Fix: decide explicitly: either add a `dataExtractionRules` file excluding nothing (current behavior, now explicit) or exclude images (privacy-positive, breaks the "library survives device change" feature). Record the decision in the manifest comment, which already exists. Effort: **XS–S**. Confidence: high on absence; medium on backup contents.

**F-25 — Debug scaffolding is properly gated.** · GOOD
- Evidence: `DebugSeeder` is in `app/src/main` but no-ops unless `BuildConfig.DEBUG` (`DebugSeeder.kt:90,121`); seed assets live in `app/src/debug/assets/` (absent from release APK — confirmed via `unzip -l`); `KeyboardTestScreen` route is registered only `if (BuildConfig.DEBUG)` (`ReactumNav.kt:83-85`) and `onOpenKeyboardTest` checks the flag. `keyboard/src/debug/` test activities are debug-source-set only. `DebugSeeder` code itself ships in release (dead-gated) — **[UNVERIFIED]** whether R8 strips it; harmless either way.
- Note: `app/src/main/kotlin/.../ui/debug/KeyboardTestScreen.kt` is in main source but unreachable in release — acceptable pattern; moving it to `src/debug` would be cleaner. NICE.

**F-26 — Clipboard fallback leaves a persistent image clip; no FLAG_SECURE anywhere.** · NICE/DEBT · category: security
- Evidence: `InsertionController.kt:35-37` `setPrimaryClip(ClipData.newUri(...))` with no timeout/clearing; grep for `FLAG_SECURE` → zero hits in app code. Hostile-field gating is strong (`FieldClassification.kt` masks class/variation bits, covers web/visible passwords, number, phone — pure-JVM tested in `:core`, plus an androidTest mirroring check against real `InputType` constants).
- Risk is low: the clip holds a content URI to the user's own image, gated by the same field classification as commitContent. Fix (optional): clear the clip after a timeout or on next insertion; consider `FLAG_SECURE` on the IME window if the owner wants screenshots blocked. Effort: **S**. Confidence: high on facts; low on whether it matters.

**F-27 — No logging/PII in production code.** · GOOD
- Evidence: grep for `android.util.Log|Timber|println` in `app|keyboard|keyboard-ui|core` (excluding build) → **zero hits**. `ReactumKeyboardService` debug `Log.i`/`createdAtMs` scaffolding was already stripped (TODO history). Provider/IME log nothing about typed text — consistent with the privacy policy's claim.

**F-28 — Secrets: none committed; history filename sweep clean.** · GOOD (with caveat)
- Evidence: `git ls-files | grep -i keystore` → only `keystore.properties.example`; history `--name-only` sweep shows no `*.jks`/secret filenames ever committed; `.gitignore` covers `*.jks`, `*.keystore`, `keystore.properties`, `local.properties`. Caveat: filename sweep cannot prove no secret *values* were ever committed inside other files (e.g. a pasted password in a doc) — full history content scan (e.g. `gitleaks`) was not run. Effort: **S** to run once pre-release. Confidence: medium.

**F-29 — Third-party license attribution: none.** · SHOULD-FIX · category: FOSS compliance
- Evidence: root `LICENSE` (GPLv3) present; **zero** `.kt` files carry license headers; no `licenses/` dir, no AboutLibraries, no NOTICE/third-party-licenses file. GPLv3 compliance for the app itself is satisfied by the LICENSE file + public source; dependency licenses (Apache-2.0/MIT) are not attributed in-app or in-repo.
- Fix: add a small `docs/third-party-licenses.md` (or AboutLibraries) listing the ~15 runtime deps + license; file headers are optional — don't churn 100+ files for a formality. Effort: **S**. Confidence: high on absence.

**F-30 — Privacy policy is accurate against the code.** · GOOD
- Evidence: `docs/privacy-policy.md` (marked release-approved 2026-12-28) matches manifest/code: no INTERNET, signature provider, `allowBackup` disclosure, secure-field disabling, no analytics. One over-claim to double-check: "no third-party SDKs" (privacy-policy.md, Data-shared section) — the app ships third-party *libraries* (Koin/Room/Coil) but no *networking/analytics* SDKs; wording is defensible but "no third-party code that receives data" is the precise claim. Effort: **XS** wording tweak. Confidence: high.

**F-31 — F-Droid readiness: not there yet (fine for sideload 0.1).** · SHOULD-FIX (if F-Droid is the 0.1 channel) · category: distribution
- Evidence: no `fastlane/` metadata, no F-Droid build metadata (`metadata/app.pjb.reactum.yml`), no screenshots, no feature graphic in repo. F-Droid Inclusion Policy (HTTP 200, 2026-12-29) requires: open source + buildable-from-source (✅), no non-free/network requirements (✅), reproducible-build verification (requires a release workflow that builds from a clean tag — F-10), metadata (title/description/icon/screenshots). Anti-features: none expected (no ads/tracking/network) — but `allowBackup` + `android:allowBackup` should be confirmed against current F-Droid anti-feature list at submission time **[UNVERIFIED]**.
- Fix: keep sideload 0.1 as the first release (matches `docs/release-notes.md` "F-Droid listing is not published yet"); prepare `fastlane/metadata/android/en-US/` + F-Droid metadata as a 0.2 task. Effort: **M**. Confidence: high on gaps.

---

## 4. Code quality & maintainability

**F-32 — No TODO/FIXME/XXX/HACK in source; suppressions are justified.** · GOOD
- Evidence: grep across `*.kt/*.kts/*.xml` (excluding build/tmp) → zero markers. 26 `@Suppress` sites, every one with an inline reason (e.g. `LibraryRepository.kt:45` TooManyFunctions "cohesive facade by design"). detekt config (`config/detekt/detekt.yml`) only relaxes two rules (Composable naming, LongParameterList) and builds on defaults.

**F-33 — Long/complex screen files remain (L7 leftovers).** · NICE/DEBT · category: maintainability
- Evidence: largest main sources: `LibraryScreen.kt` 748, `SettingsScreen.kt` 717, `TagManagerScreen.kt` 574, `KeyboardPanel.kt` 529 — all carrying `LongMethod`/`CyclomaticComplexMethod` suppressions. `IDEAS.md` tracks this explicitly ("Remaining Compose screen splits (L7 leftovers)… extract per-touch"). This is a known, deliberate trade-off, not a surprise. No action for 0.1. Confidence: high.

**F-34 — Error handling: import/compensation solid; disk-full/corrupt-file handling generic.** · SHOULD-FIX (minor) · category: robustness
- Evidence: `ImageStorage.kt:38-50` `runCatching` + cleanup + rethrow; `LibraryRepository.kt:69` compensation rollback on batch failure; `ImageImporterTest` covers corrupt/dead URIs; size caps (50 MiB / 200 MP) documented as known issues in release notes. Grep for `ENOSPC|disk full|FileSystemException` → nothing: a full disk surfaces as a generic exception, not a user-actionable message. Concurrent provider access: provider + app share one `reactum.db` file via separate `Room` builders (`AppModules.kt:21` + `LibraryProvider.kt:32`) — Room handles file locking; no explicit test of two-process contention found **[UNVERIFIED]**.
- Fix: map `IOException` from storage writes to a user-facing "storage full / import failed" state; add one disk-full-ish test if cheap. Effort: **S**. Confidence: high on absence of specific handling.

**F-35 — Database: migrations tested, schema exported, no destructive fallback.** · GOOD
- Evidence: `LibraryDatabase.kt` `version = 4, exportSchema = true`; `app/schemas/.../1.json … 4.json` committed and tracked; `LibraryMigrations.kt` 1→2, 2→3, 3→4; `LibraryMigrationTest.kt` (309 lines) exists; no `fallbackToDestructiveMigration` anywhere; no WAL (`enableWriteAheadLog` absent — acceptable for this access pattern; NICE if it ever matters).
- Note: two identical `Room.databaseBuilder` sites (Koin module + provider) — deduplication would need a shared factory; low priority, the comment explains why the provider can't use Koin. Confidence: high.

**F-36 — Flow/StateFlow discipline: ViewModels good; 6 `collectAsState()` sites should be lifecycle-aware.** · SHOULD-FIX · category: Compose
- Evidence: `LibraryViewModel`/`SettingsViewModel` use `stateIn(..., SharingStarted.WhileSubscribed(REPLAY_CACHE_MS), ...)` — good. But `MainActivity.kt:29`, `LibraryScreen.kt:199,202,203,205`, `SettingsScreen.kt:130,149`, `TagManagerScreen.kt:99-100` use plain `collectAsState()` (keeps collecting in backgrounded/destroyed-but-attached states). `ShareReceiveActivity.kt:84` correctly uses `collectAsStateWithLifecycle`.
- Fix: mechanical swap to `collectAsStateWithLifecycle` (requires `lifecycle-runtime-compose`, already a dep). Effort: **XS–S** + one instrumented run. Confidence: high.

**F-37 — Accessibility: TalkBack unverified; 11 `contentDescription = null`.** · SHOULD-FIX (disclose or verify) · category: accessibility
- Evidence: release notes Known issues already admit "TalkBack behavior on the grid is not fully verified". `contentDescription = null` ×11 (decorative icons mostly — e.g. `KeyboardPanel.kt:480`, `LibraryScreen.kt:406`); whether grid tiles expose an accessible name/label **[UNVERIFIED]** — the release-notes claim "grid images carry basic content descriptions" needs a TalkBack pass to confirm. No 48dp minimum-touch-target assertions found by grep; no accessibility test.
- Fix: one manual TalkBack pass on grid + chips + action row, fix null descriptions that carry meaning, record the result in `docs/device-verification.md` (which already tracks such caveats, e.g. Bitwarden FLAG_SECURE). Effort: **S** (device time). Confidence: high on unverified status.

**F-38 — Localization / RTL: single `values/`, `supportsRtl=true`, no other locales.** · NICE/DEBT
- Evidence: only `app/src/main/res/values/strings.xml` (105 lines) + `values-night/themes.xml`; no `values-<lang>` dirs; `android:supportsRtl="true"` in manifest; all user-facing text goes through string resources (zero hardcoded `Text("…")` in prod code — verified by grep). Acceptable for a solo 0.1; RTL layout-direction handling in Compose is largely automatic. Effort: **XS** to add a locale smoke check on a RTL device later. Confidence: high.

**F-39 — Test coverage: broad and structured; real-build insertion is the gap.** · GOOD / one gap
- Evidence: 103 `.kt` files; 27 test files — JVM (`:core` FieldClassification/Contract/TagOrdering, `:keyboard` FieldState/GridCache/KeyboardGeometry, `:app` SettingsCoercion) + instrumented (provider contract, DAO, migrations, repository, importer, settings, all major screens, KeyboardPanel/InsertionController). `AGENTS.md` documents split instrumented batches + the "system IME default" flakiness rule — a mature setup.
- Gap: commitContent/clipboard insertion against a **real third-party app** is verified by manual device passes only (`docs/device-verification.md`), not automated — inherent to IME testing, but the release checklist must require the manual insertion pass per release (it already exists as a document; make it a checklist gate). `runBlocking` in androidTests is fine (test scope). Effort: process, not code. Confidence: high.

**F-40 — Compose stability/performance: no evidence of a problem; not formally audited.** · NICE/DEBT
- Evidence: no `remember { mutableStateListOf }` in prod code except debug `KeyboardTestScreen`; `stateIn` discipline (F-36) is the main correctness signal; no baseline profile/benchmark (F-21). A `@Immutable` audit was not performed. Don't invent findings here — schedule one perf pass with the macrobenchmark work. Confidence: low (absence of evidence).

---

## 5. Android/platform best practices

**F-41 — IME-specific guidance: strong overall.** · GOOD
- Evidence: `onCreateInputView` creates the ComposeView and tags the window tree before attach (commented, with the lifecycle-owner rationale); `GridCache` delays eviction after `onFinishInputView` and clears the Coil memory cache on eviction (tested in `GridCacheTest`); `serviceScope` cancelled in `onDestroy`; `onStartInputView` refreshes classification/settings each show (fixing a real password-field freeze bug, `ReactumKeyboardService.kt:38-46` comment). Insertion via `InputConnectionCompat.commitContent` with `GRANT_READ_URI_PERMISSION` + clipboard fallback (`InsertionController.kt`). Hostile-field masking in pure JVM (`FieldClassification.kt`).
- Residuals: `onCreateInputView` builds a new ComposeView per call rather than caching one instance — acceptable (InputMethodService reuses the returned view; rebuilding only happens on recreation), but **[UNVERIFIED]** whether repeated recreation leaks; watch in perf pass. No `ContentObserver` for library changes while the IME is visible — refresh happens on next `onStartInputView`; a stale-grid window exists if the user edits the library in the companion app and returns without switching fields. NICE.

**F-42 — Coil loader: RGB565 fix landed; loader is a hand-rolled singleton.** · GOOD (pre-migration)
- Evidence: `ReactumImageLoader.kt:15-33` — `allowRgb565(false)` (animated-GIF artifact fix), GIF decoder factory registered, lazy singleton keyed by app context. This is exactly the kind of 2.x-specific wiring the Coil 3 migration must re-verify (F-01). Confidence: high.

**F-43 — Material 3 Expressive: present, unverified against guidelines.** · NICE/DEBT
- Evidence: `docs/ui-design.md` (16 KB, derived from the material-expressive skill), `MotionScheme` usage in `ReactumNav.kt`, `ExpressiveChipShapes.kt`, Material You opt-in (`wallpaperColors`). A formal Expressive-guideline conformance check was out of scope for this audit (no Context7/device pass). Don't claim compliance or non-compliance. Effort: **S** review pass post-0.1. Confidence: low.

**F-44 — `androidx.activity` is used but not pinned in the catalog.** · NICE/DEBT
- Evidence: `MainActivity`/`ShareReceiveActivity` import `androidx.activity.*` (ComponentActivity, enableEdgeToEdge, SystemBarStyle) with no direct dependency declaration — it arrives transitively via Compose BOM / lifecycle. Works, but a transitive-only reliance on a public API is fragile (BOM bump could drop it). Fix: declare `androidx.activity:activity-compose` (or `activity`) in the catalog. Effort: **XS**. Confidence: high.

---

## 6. Docs & repo hygiene

**F-45 — README/BUILD/privacy are accurate; release notes are premature.** · GOOD / one BLOCKER (F-09)
- Evidence: README (user-first, no screenshots, 0.1 naming) matches shipped features; `BUILD.md` matches the signing guard exactly; `docs/privacy-policy.md` verified against code (F-30). `docs/release-notes.md` asserts a built artifact + hash that the current tree does not reproduce (F-09) and should only be finalized at release time. `docs/store-listing.md` is explicitly DRAFT with open items (support email, screenshots) — appropriate; Play is deferred.

**F-46 — Missing SECURITY.md / issue templates / CONTRIBUTING: low priority, one cheap win.** · NICE/DEBT
- Evidence: none exist (only `.claude/.omp` skill copies). For a solo FOSS app, CONTRIBUTING is low-value; issue templates are optional. A 15-line `SECURITY.md` ("no network, no telemetry; report via Issues; release keys offline") is worth it because the app *is* an IME handling sensitive fields. Effort: **XS**. Confidence: high on absence.

**F-47 — `.gitignore`, generated files, artifacts.** · GOOD
- Evidence: `.gitignore` covers Gradle/build, keystores, `local.properties`, `tmp/`, `.DS_Store`, `.gradle/`; `git ls-files` shows no `build/`, `tmp/`, `.DS_Store`, or keystore files tracked; `app/schemas/*.json` (Room exports) *are* tracked — correct. Root `.DS_Store` exists on disk but is ignored, not tracked. `planning/`, `docs/`, `design/` are intentional project docs. The Coil 3 migration plan and work live on the `coil3-migration` branch in a sibling worktree, outside this audit's scope.

**F-48 — `AGENTS.md` accuracy.** · GOOD
- Evidence: spot-checked claims (versioning rule, signing guard, instrumented split batches, seed assets, modules) all match the code. One stale-ish item: it still describes `:app:assembleDebug` etc. accurately; the Coil 3 TODO note is in `TODO.md`, not AGENTS — fine. No action.

**F-49 — `IDEAS.md`/`TODO.md` consistency.** · GOOD
- Evidence: Coil 3 migration is Priority at top of `TODO.md`; L7 screen splits, import/export, Play deferral are consistently placed in `IDEAS.md` with open questions. No TODO/FIXME duplication between the two files detected.

**F-50 — `keystore.properties.example` path mismatch.** · NICE/DEBT
- Evidence: example says `storeFile=../keystore/reactum.jks`; the keystore actually used is `./reactum-release.jks` (repo root). A new builder following the example fails. Fix in F-17. Effort: **XS**.

---

## 7. Process lessons — what would have caught Coil-2-in-2026

The failure was not technical — Coil 2.7.0 worked. It was procedural: a version was inherited from a snapshot (Morphe's `libs.versions.toml`) and never re-audited against "what is current and supported *now*". Established Android/FOSS projects prevent this structurally, not by vigilance:

- **Now in Android** (Google's flagship Kotlin/Compose sample) runs a dedicated dependency-update cadence and treats version bumps as their own reviewed changes; its `libs.versions.toml` is updated deliberately, not inherited.
- **F-Droid** requires apps to build from a tagged, reproducible source state — a release checklist that forces "build from the tag, publish the artifact + checksum" (F-09/F-10) makes stale release notes impossible.
- **Renovate/Dependabot** (used across most OSS Android projects) turn "is this current?" from a memory question into a standing PR queue — the Coil 2 → 3 major bump would have arrived as a visible PR months ago, with the major-version flag that invites exactly the migration scoping the repo now needs.

Adopt, in order of leverage:

1. **Dependency automation** (F-04): Renovate with weekly `libs.versions.toml` PRs, major bumps labeled, grouped minors. This alone would have surfaced Coil 3, Kotlin 2.5, and the test-lib lag.
2. **A dated currency audit in the release checklist** (below): 15 minutes of Maven-metadata diffing per release — the exact exercise that produced §1's table. Record the audit date in the release notes.
3. **"Snapshot inheritance is not a version decision" rule**: any version copied from another project gets a comment in the catalog (source + date audited) until the first currency audit confirms it. Coil 2's entry would then have carried a visible "inherited, unaudited" marker.
4. **Release workflow that generates its own evidence** (F-10): artifact name, SHA-256, versionCode check, and baseline/16 KB check all produced by CI from the tag — never hand-written into `docs/release-notes.md` ahead of the build.
5. **CI gate completeness** (F-12): `lint` + `test` + `assembleDebug` + instrumented-on-dispatch; release builds only from tags with a keystore secret present.

## Recommended minimal 0.1 readiness checklist (repeatable)

- [ ] Currency audit dated: every `libs.versions.toml` pin checked against Maven/Google metadata; majors-on-alpha or EOL majors (Coil 2, detekt alpha) explicitly accepted or fixed. **Coil 3 migration merged or consciously deferred with a 0.2 commitment.**
- [ ] `./gradlew ktlintCheck detekt test :app:assembleDebug` green on CI (plus `:app:lintRelease` once F-12 lands).
- [ ] Manual instrumented run (both batches in `AGENTS.md`) green on an emulator; `:keyboard:connectedDebugAndroidTest` after reinstalling `app-debug.apk`.
- [ ] Release build from the release commit: signed (not debug-signed), R8 on, artifact named `reactum-<versionName>.apk`, SHA-256 generated from that artifact and pasted into release notes *after* the build.
- [ ] 16 KB check: all `.so` in the release APK have `PT_LOAD p_align ≥ 16384` (script in audit evidence; re-run per release).
- [ ] Device pass: fresh install → enable IME → import (photo picker + share-in) → commitContent in a real chat app → clipboard fallback → password field shows disabled grid → TalkBack grid pass (F-37).
- [ ] `versionCode` > previous published (currently 1 — first release, trivially true) and `versionName` two-component.
- [ ] No secrets in the release commit diff; `git status` clean except ignored files; tag `v0.1` created from the verified commit.
- [ ] Privacy policy + release notes re-read against the *shipped* build (no claims about artifacts that don't exist yet).

## Top 10 things to fix before releasing 0.1 (priority order)

1. **Migrate Coil 2.7.0 → Coil 3.7.0** (F-01) — the baggage that prompted this audit; EOL 2.x on a public release.
2. **Fix the release artifact story** (F-09/F-10): build produces `app-release.apk` while release notes claim `reactum-0.1.apk` + a pre-bump SHA; add a tag-triggered release workflow that names, signs, hashes, and publishes the artifact.
3. **Decide detekt 2.0.0-alpha.8 deliberately** (F-02): stay-on-alpha knowingly or downgrade to 1.23.8 — do not ship a lint gate on an unexamined alpha.
4. **Bump Kotlin 2.4.21 → 2.5.0 with its correct KSP pairing** (F-03) — one stable behind; pair, don't bump alone.
5. **Add Android lint to the CI gate** (F-12) — currently only ktlint/detekt/JVM tests gate merges.
6. **Make the dependency currency audit automatic** (F-04): Renovate/Dependabot for `libs.versions.toml` + Actions SHAs; pin Actions to SHAs + `permissions: contents: read` (F-11).
7. **Verify TalkBack on the grid** (F-37) — currently an admitted known issue; one device pass, then either fix or keep the honest disclosure.
8. **Swap the 6 `collectAsState()` sites to `collectAsStateWithLifecycle`** (F-36) — mechanical, low risk.
9. **Decide `allowBackup`/`dataExtractionRules` explicitly** (F-24) — currently default-on with no rules; privacy policy discloses it, but the choice should be written down as a decision, not a default.
10. **Generate release-note evidence after the build + clean up the signing template** (F-09/F-50) — no hand-written hashes; fix `keystore.properties.example` storeFile path.

**Explicitly not blockers (do not let perfection delay 0.1):** screen-file splits (F-33), baseline/macrobenchmark (F-21), license headers (F-29, file is enough), F-Droid metadata (F-31), configuration cache (F-13), FLAG_SECURE/clipboard-timeout (F-26).

---

*Verification note: this audit ran no Gradle commands, builds, or device operations, per the coordination constraint. Findings marked **[UNVERIFIED]** require the stated check (usually one Gradle invocation or one device pass) before they can be promoted to confirmed defects.*
