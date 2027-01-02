# Building Reactum

You need JDK 17 and the Android SDK.

## Debug build

```bash
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It doesn't need a signing key.

Debug builds have a **Seed demo images** switch in Settings, which fills the library with sample images.

## Release build

1. Create `keystore.properties` in the repo root with your signing key details. Required properties: `storeFile` (path to the release keystore, e.g. `reactum-release.jks`), `storePassword`, `keyAlias`, `keyPassword`.
2. Run:

   ```bash
   ./gradlew :app:assembleRelease
   ```

The APK is written to `app/build/outputs/apk/release/reactum-<versionName>.apk` (the name follows `versionName`). Without a keystore, release builds fail, and so does `./gradlew build`. To test a release build without one, sign it with the debug key:

```bash
./gradlew :app:assembleRelease -PallowDebugSignedRelease=true
```

## Publishing a release

Releases are built and published by `.github/workflows/release.yml`. Push a tag
such as `v0.2` from the verified commit; the workflow checks out that tag,
restores the keystore from secrets, builds `:app:assembleRelease`, verifies the
signer is not the debug key, computes the SHA-256, and creates a GitHub Release
with the APK and its `.sha256` file. The release notes in
`docs/release-notes.md` get the computed hash written in by the workflow before
the release is created, and its bare relative doc links are rewritten to
absolute blob URLs pinned to the tag so they resolve in the release body.

**0.x release cadence (owner rule 2027-01-01):** while the version is 0.x, releases
are feature-gated, not time-gated. Cut a new minor feature release as soon as a
coherent, verified, user-visible change set lands on `main`; never hold features for
a calendar window or a fixed feature count. Patch releases (`0.x.y`) are only for
fixes worth shipping ahead of the next feature. Non-user-visible work (docs,
refactors, tests, trackers) rides along with the next feature/patch release, never
its own release. Keep coupled features together; never split dependent behavior.
Hold a release only for tightly coupled changes needing one QA pass or an open
blocker. A large feature may ship alone (e.g. 0.6's two-row keyboard); a few small related or
independent same-day changes may ship together (e.g. 0.5). Keep `main` shippable at
all times: release = version bump + concise notes + full QA + TODO cleanup + tag.

### Before tagging (pre-release checklist)

Do this before pushing the release tag:

- Set the version literals in `app/build.gradle.kts`: `versionName` follows
  the AGENTS.md scheme (`<major>.<minor>`; fix-only appends a numeric patch;
  the `-dev` suffix is debug-only), `versionCode` is a monotonic positive
  integer.
- Clean `TODO.md` before the release: prune completed `[x]` items, keep and
  verify open items, renumber the remaining items sequentially (renumber
  whenever the list is cleaned — owner rule 2026-12-30), and move deferred
  leftovers to `## Post-<version>` or `IDEAS.md`. Confirm nothing
  release-blocking remains.
- Finalize `docs/release-notes.md`: the artifact name follows `versionName`
  (`reactum-<versionName>.apk`), keep the SHA placeholder line format, and
  leave doc links bare relative — the workflow rewrites them pinned to the
  tag.
- Update the README, privacy policy, this file, and device-verification notes
  as the release requires; verify every claim against the app/manifest.
- Run final QA: `./gradlew build :app:lintRelease detekt ktlintCheck`, the
  relevant unit/instrumented batches pinned to the emulator
  (`ANDROID_SERIAL=emulator-5554`; never a phone), a release-artifact check
  (signer not debug, version matches, baseline-profile rules present), and an
  emulator smoke test where possible.
- Scan the diff for PII (no user paths, account names, device models or
  serials, IPs, hostnames), commit and push, then tag `v<versionName>` and
  push the tag.
- After the workflow runs, verify the published release: assets include the
  `.apk` and its `.sha256`, the hash matches the notes body and the downloaded
  asset, the signer is not the debug key, the version matches, and the links
  resolve. Then do the "After publishing" housekeeping.
- CI note: docs-only commits (`*.md`, `docs/**`, `planning/**`, `LICENSE`)
  skip the CI gates via `paths-ignore` in `.github/workflows/ci.yml` — no need
  to wait on CI for docs-only updates. Code/build changes still trigger
  `jvm-gates`, and tag pushes still run `release.yml`.

The workflow requires these repository secrets (Settings, Actions, Secrets):

| Secret | Contents |
| --- | --- |
| `KEYSTORE_BASE64` | The release `.jks` file, base64-encoded |
| `KEYSTORE_STORE_PASSWORD` | `storePassword` from `keystore.properties` |
| `KEYSTORE_KEY_ALIAS` | `keyAlias` from `keystore.properties` |
| `KEYSTORE_KEY_PASSWORD` | `keyPassword` from `keystore.properties` |

Keep the release keystore and its passwords offline, outside the repository.
The secrets above are the only copy that can build a release from CI.

The final release notes are regenerated from the artifact built for the tag,
not written ahead of the build: after the workflow runs, check the published
`.sha256` and update the hash line in `docs/release-notes.md` from it.

### After publishing

Housekeeping once the release is published and its body and asset hash are
verified:

- If anything completed during release verification, prune it from `TODO.md`
  with the same rules as the pre-release checklist (delete the `[x]` lines,
  renumber the rest). Release history lives in GitHub Releases and git, not in
  TODO checkboxes.
- Leave the version literals in `app/build.gradle.kts` alone right after
  publishing. Bump `versionName` and `versionCode` only when starting work on
  the next release.
- Add or update the notes for the next release in `docs/release-notes.md`.

## Feature branches

New feature work starts from `main` on a new local worktree + feature branch
(`git worktree add -b <slug> ../reactum-<slug> main`); keep root `main` clean and
shippable. Branches stay local until owner review/merge; after merging, fast-forward
`main`, remove the worktree, delete the branch. Docs/tests/planning chores that
don't change app behavior may go straight to `main`. Full rule: AGENTS.md "Commits".

## Checks

Run these before sending a change:

```bash
./gradlew ktlintCheck detekt test
```

`./gradlew ktlintFormat` fixes most formatting errors.

Instrumented (`connectedDebugAndroidTest`) runs for `:app` and `:keyboard` disable device system animations for the duration of the run (`testOptions.animationsDisabled = true`); the device's animation scales are restored afterwards.

## Benchmarks and baseline profiles

The `:benchmark` module (AndroidX Benchmark 1.5.0) produces the release baseline
profile and the IME cold-start macrobenchmark. Both run against an emulator
(`ANDROID_SERIAL` pin recommended); macrobenchmark refuses emulators unless the
documented `androidx.benchmark.suppressErrors=EMULATOR` escape hatch is set
(already configured in the module) — emulator numbers are directional and
regression-tracking only, never absolute.

- **Baseline profile** (release variant, non-minified):
  `ANDROID_SERIAL=<device> ./gradlew :app:generateReleaseBaselineProfile`
  writes `app/src/release/generated/baselineProfiles/baseline-prof.txt`
  (`saveInSrc = true`; never auto-regenerated during release assembly). Commit
  the file when regenerating; verify with
  `rg -c "app/pjb/reactum" app/build/intermediates/merged_art_profile/release/mergeReleaseArtProfile/baseline-prof.txt`
  after `./gradlew :app:assembleRelease` (app rules > 0).
- **Macrobenchmark** (benchmark variant of the app; `StartupTimingMetric` cannot
  measure an IME service, so this uses `FrameTimingMetric` + perfetto traces):
  `ANDROID_SERIAL=<device> ./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.enabledRules=Macrobenchmark`
  Results: `benchmark/build/outputs/androidTest-results/connected/benchmarkRelease/`
  and `…/connected_android_test_additional_output/benchmarkRelease/` (JSON +
  perfetto traces). The tests set Reactum as the default IME and restore the
  previous one afterwards; connected runs uninstall the tested APK — reinstall
  `app-debug.apk` afterwards.
- The profiled journey is a cold IME open with an **empty library** (the
  generator runs on the release variant; `DebugSeeder` is debug-only and seed
  data never ships). Image decoding is async and lands after the first frame,
  so it is out of scope for both the profile and the benchmark.

## Build performance

Configuration cache (`org.gradle.configuration-cache`) and the build cache (`org.gradle.caching`) are enabled in `gradle.properties`. The Gradle daemon runs on Temurin 17, pinned by `gradle/gradle-daemon-jvm.properties` to match `jvmToolchain(17)` and CI.

Configuration cache entries are stored in `.gradle/configuration-cache`; build cache entries in `~/.gradle/caches/build-cache-1`. Both are regenerable. If a build reports configuration cache problems, check `build/reports/problems/problems-report.html`, then run `./gradlew --stop` and delete `.gradle/configuration-cache` for a fresh entry.

## Project layout

- `:app`: the Reactum app. It includes the keyboard, so there is one APK.
- `:keyboard`: the keyboard service.
- `:keyboard-ui`: the keyboard's interface, also used for the preview in the app.
- `:core`: shared models, with no Android code.
- `:benchmark`: baseline profile producer + macrobenchmarks (never ships).

The [implementation plan](planning/implementation-plan.md) covers the architecture, and the [UI design guide](docs/ui-design.md) covers the interface. Runtime dependency licenses are listed in [docs/third-party-licenses.md](docs/third-party-licenses.md).
