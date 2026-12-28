import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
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
        versionCode = 1
        versionName = "0.1-dev"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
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

// Warn-only release-signing notice (design ruling 2026-12-28): a release assemble
// without keystore.properties still signs with the debug key, but the log must say so.
// Logged only when a release task is actually invoked — ordinary debug/build
// invocations reconfigure :app constantly and must not be spammed with the line.
// Config-cache note: the check reads only `gradle.startParameter` (an input captured
// for the cache key) plus configuration-time `keystoreProperties`, so enabling the
// configuration cache needs no revisit; if this block ever grows a TaskProvider or
// project-state read, move the logging into a task action instead.
if (
    gradle.startParameter.taskNames.any {
        it.substringAfterLast(':').contains("Release", ignoreCase = true)
    }
) {
    if (keystoreProperties.isEmpty()) {
        logger.warn(
            "Reactum release signing: keystore.properties not found — this release " +
                "will be signed with the DEBUG key. Fix: copy keystore.properties.example " +
                "to keystore.properties and fill in real values.",
        )
    }
    logger.lifecycle(
        "Reactum release signing: " +
            if (keystoreProperties.isNotEmpty()) "keystore.properties" else "DEBUG KEY",
    )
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

dependencies {

    implementation(project(":core"))
    implementation(project(":keyboard-ui"))
    // IME module: merged into this single APK (user decision — one installable app).
    implementation(project(":keyboard"))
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
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation(libs.reorderable)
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
