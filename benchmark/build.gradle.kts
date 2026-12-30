plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

// Macrobenchmark + Baseline Profile producer module (TODO 7 / audit F-21): a
// com.android.test module that instruments :app. It never ships; the generated
// baseline profile lands in app/src/release/generated/baselineProfiles (saveInSrc)
// and is packaged into the release APK by :app. Benchmarks run against the debug
// variant (debuggable → profileable); generation runs against a non-minified
// release-style variant per the AndroidX Baseline Profile plugin.
android {
    namespace = "app.pjb.reactum.benchmark"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        minSdk = 31
        // Macrobenchmark refuses emulators by default; this repo has no physical test
        // devices, so runs are emulator-only and the error is suppressed (documented
        // escape hatch; numbers are directional/regression-only — see BUILD.md).
        testInstrumentationRunnerArguments["androidx.benchmark.suppressErrors"] = "EMULATOR"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // The app module these benchmarks/profiles target.
    targetProjectPath = ":app"
}

kotlin {
    jvmToolchain(17)
}

detekt {
    buildUponDefaultConfig = true
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.uiautomator)
}
