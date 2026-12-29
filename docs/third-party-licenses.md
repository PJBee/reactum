# Third-party licenses

Reactum itself is licensed under GPLv3 (`LICENSE` in the repository root).
The runtime libraries below are included in the APK and are licensed as
stated. License facts were checked against the POM files of the resolved
artifacts in the Gradle cache; the reorderable license was checked against
its GitHub repository metadata.

## Apache License, Version 2.0

All of the following are licensed under Apache-2.0:

- AndroidX and Jetpack libraries: `androidx.activity`, `androidx.compose.ui`,
  `androidx.compose.material3`, `androidx.compose.material:material-icons-extended`,
  `androidx.core`, `androidx.datastore`, `androidx.lifecycle`,
  `androidx.navigation`, `androidx.room`, `androidx.savedstate`
- Coil 3 (`io.coil-kt.coil3:coil-compose`, `io.coil-kt.coil3:coil-gif`)
- Koin 4 (`io.insert-koin:koin-android`)
- Kotlin and Kotlinx Coroutines (`kotlin-stdlib`, `kotlinx-coroutines-*`)
- Reorderable (`sh.calvin.reorderable:reorderable`)

The full Apache License, Version 2.0 text is available at
<https://www.apache.org/licenses/LICENSE-2.0.txt>.

Test-only dependencies (JUnit, Kotest, AndroidX test libraries) are not
shipped in the release APK.

The seed images under `app/src/debug/assets/seed_images/` are debug-only
fixtures and are not covered by the project's GPLv3; see their
`ATTRIBUTION.md` in that directory. They are not packaged in release builds.
