import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

val keystoreProperties =
    Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.exists()) file.inputStream().use { load(it) }
    }

android {
    namespace = "app.pjb.reactum"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        minSdk = 31
        targetSdk = 37
        // Keep versionCode and versionName as literals (release workflow greps the
        // literal versionName; F-Droid reads static metadata). versionCode never
        // regresses and increments by 1 per published release, independent of the
        // minor and patch number. versionName is <major>.<minor> for feature
        // releases; fix-only releases append a numeric patch starting at 1
        // (0.1, 0.1.1, 0.1.2, ...). Never a .0 patch suffix (no 0.1.0).
        versionCode = 9
        versionName = "0.7.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Disable system window animations during connected instrumentation runs:
    // AGP passes --no-window-animation to `am instrument` and restores the
    // device's animation scales afterwards. UI tests otherwise idle-wait on
    // 1x window/transition animations; app runtime behavior is unchanged.
    testOptions {
        animationsDisabled = true
    }

    signingConfigs {
        create("release") {
            if (keystoreProperties.isNotEmpty()) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Debug builds carry a -dev versionNameSuffix (e.g. 0.1-dev) so a
            // debug install is visibly distinct from a release. The release
            // versionName literal stays untouched for the workflow grep/tag/APK name.
            versionNameSuffix = "-dev"
        }
        release {
            // mvp-report gap 5: R8 + resource shrinking on release (debug untouched —
            // debuggable + faster iteration). Keep rules: AGP/Room/KSP/Coil/Koin ship
            // consumer rules; the in-repo reflective access (IME service's ViewTree*Owner
            // tagging) is NOT kept by the androidx consumer rules — see
            // keyboard/consumer-rules.pro for the explicit keeps.
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig =
                if (keystoreProperties.isNotEmpty()) {
                    signingConfigs.getByName("release")
                } else {
                    signingConfigs.getByName("debug")
                }
        }
    }
}

// Strict release-signing guard (user decision 2026-12-28, supersedes the
// warn-only ruling of the same date): a release APK/bundle fails the build when
// keystore.properties is absent, unless the caller explicitly opts into a
// throwaway debug-signed release with -PallowDebugSignedRelease=true.
//
// Mechanism: a dedicated guard task (`verifyReleaseSigning`) that the release
// packaging tasks (assembleRelease, bundleRelease, installRelease,
// packageRelease) depend on — so `./gradlew build` / `assemble` (root
// included: they depend on :app's guarded tasks) fail too, while debug-only
// invocations (:app:assembleDebug, the CI gate `ktlintCheck detekt test
// :app:assembleDebug`) never pull it in and stay silent. `test`/
// `testReleaseUnitTest` compile release code but never package or sign it, so
// they are deliberately not guarded. The guard task runs before any packaging
// action, so nothing is built before the failure, and it runs at most once per
// build (announce-once falls out of the task graph, no dedupe state needed).
//
// Config-cache note: the guard task's action captures only plain Booleans
// (keystoreProperties presence + the `allowDebugSignedRelease` gradle property
// copied into locals) and prints via kotlin.io.println — no script objects,
// no logger — so the configuration cache can serialize it.
val hasReleaseKeystore = keystoreProperties.isNotEmpty()
val allowDebugSignedRelease =
    providers.gradleProperty("allowDebugSignedRelease").orNull?.toBoolean() == true

val verifyReleaseSigning =
    tasks.register("verifyReleaseSigning") {
        val hasKeystore = hasReleaseKeystore
        val allowDebug = allowDebugSignedRelease
        doFirst {
            if (!hasKeystore && !allowDebug) {
                throw GradleException(
                    "Release builds require keystore.properties. Create " +
                        "keystore.properties in the repo root and fill in real storeFile, " +
                        "storePassword, keyAlias and keyPassword values, or for a throwaway " +
                        "debug-signed release pass -PallowDebugSignedRelease=true.",
                )
            }
            if (hasKeystore) {
                println("Reactum release signing: keystore.properties")
            } else {
                println(
                    "WARNING: Reactum release signing: keystore.properties absent — building a " +
                        "DEBUG-signed release via the explicit -PallowDebugSignedRelease=true " +
                        "opt-in. Not distributable.",
                )
                println("Reactum release signing: DEBUG KEY")
            }
        }
    }

tasks
    .matching { it.name in setOf("assembleRelease", "bundleRelease", "installRelease", "packageRelease") }
    .configureEach { dependsOn(verifyReleaseSigning) }

// Release APKs are named reactum-<versionName>.apk (e.g. reactum-0.1.apk) so the
// artifact on disk matches the name the release notes and workflow publish.
// Uses the lazy Variant API (AGP 9): outputFileName is a Property wired from
// the variant's own versionName, so no eager variant query is needed.
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            output.outputFileName.set(output.versionName.map { "reactum-$it.apk" })
        }
    }
}

kotlin {
    jvmToolchain(17)
}

detekt {
    buildUponDefaultConfig = true
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Baseline profile (TODO 7 / F-21): generated by the :benchmark producer module
// (BaselineProfileRule), stored under src/release/generated/baselineProfiles and
// packaged into the release APK. Never auto-regenerated during release assembly —
// CI/release builds stay device-free (regenerate manually per BUILD.md).
baselineProfile {
    saveInSrc = true
    automaticGenerationDuringBuild = false
}

dependencies {

    implementation(project(":core"))
    implementation(project(":keyboard-ui"))
    // IME module: merged into this single APK (user decision — one installable app).
    implementation(project(":keyboard"))
    baselineProfile(project(":benchmark"))
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    // Smart-tag sparkle identity icon (AutoAwesome) lives in material-icons-extended.
    implementation("androidx.compose.material:material-icons-extended")

    implementation(libs.navigation.compose)
    implementation(libs.koin.android)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // ComponentActivity / enableEdgeToEdge / SystemBarStyle: declare the public
    // Activity API directly instead of relying on transitive availability.
    implementation(libs.androidx.activity.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.reorderable)
    // Library chrome glass blur (TODO post-0.5 #4): haze core + typed blur modifier.
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.kotlinx.coroutines.core)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.uiautomator)
    androidTestImplementation(libs.androidx.core.ktx)
    androidTestImplementation(libs.kotlinx.coroutines.test)

    // First :app JVM unit-test source set (review M7: pure coercion logic off-emulator).
    testImplementation(libs.junit)
}
