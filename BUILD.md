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

The APK is written to `app/build/outputs/apk/release/reactum-0.1.apk` (the name follows `versionName`). Without a keystore, release builds fail, and so does `./gradlew build`. To test a release build without one, sign it with the debug key:

```bash
./gradlew :app:assembleRelease -PallowDebugSignedRelease=true
```

## Publishing a release

Releases are built and published by `.github/workflows/release.yml`. Push a tag
such as `v0.1` from the verified commit; the workflow checks out that tag,
restores the keystore from secrets, builds `:app:assembleRelease`, verifies the
signer is not the debug key, computes the SHA-256, and creates a GitHub Release
with the APK and its `.sha256` file. The release notes in
`docs/release-notes.md` get the computed hash written in by the workflow before
the release is created, and its bare relative doc links are rewritten to
absolute blob URLs pinned to the tag so they resolve in the release body.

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

- Prune the completed release-checklist items from `TODO.md`: delete the
  checked `[x]` lines and keep the open ones, moving deferred leftovers to
  `## Post-0.1` or `IDEAS.md` as appropriate. Release history lives in GitHub
  Releases and git, not in TODO checkboxes.
- Leave the version literals in `app/build.gradle.kts` alone right after
  publishing. Bump `versionName` and `versionCode` only when starting work on
  the next release.
- Add or update the notes for the next release in `docs/release-notes.md`.

## Checks

Run these before sending a change:

```bash
./gradlew ktlintCheck detekt test
```

`./gradlew ktlintFormat` fixes most formatting errors.

## Build performance

Configuration cache (`org.gradle.configuration-cache`) and the build cache (`org.gradle.caching`) are enabled in `gradle.properties`. The Gradle daemon runs on Temurin 17, pinned by `gradle/gradle-daemon-jvm.properties` to match `jvmToolchain(17)` and CI.

Configuration cache entries are stored in `.gradle/configuration-cache`; build cache entries in `~/.gradle/caches/build-cache-1`. Both are regenerable. If a build reports configuration cache problems, check `build/reports/problems/problems-report.html`, then run `./gradlew --stop` and delete `.gradle/configuration-cache` for a fresh entry.

## Project layout

- `:app`: the Reactum app. It includes the keyboard, so there is one APK.
- `:keyboard`: the keyboard service.
- `:keyboard-ui`: the keyboard's interface, also used for the preview in the app.
- `:core`: shared models, with no Android code.

The [implementation plan](planning/implementation-plan.md) covers the architecture, and the [UI design guide](docs/ui-design.md) covers the interface. Runtime dependency licenses are listed in [docs/third-party-licenses.md](docs/third-party-licenses.md).
