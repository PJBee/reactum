// SPDX-FileCopyrightText: 2026 PJB.ee
// SPDX-License-Identifier: GPL-3.0-or-later

import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "app.pjb.reactum"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.pjb.reactum"
        minSdk = 28
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        // Robolectric-backed Compose UI tests run on the JVM and need the merged
        // Android resources/manifest available.
        unitTests.isIncludeAndroidResources = true
    }

}

// `./gradlew :app:seedTestData` installs the debug app on a connected
// device/emulator and runs only the SeedTestData instrumentation to populate the
// real app database with sample reaction images and tags.
//
// We deliberately do NOT depend on connectedDebugAndroidTest: that task
// uninstalls both APKs (and therefore the freshly seeded data) once it finishes.
// Instead we install the app via installDebug, install the test APK, and invoke
// `am instrument` directly so everything stays on the device afterwards.
tasks.register("seedTestData") {
    group = "reactum"
    description = "Install the app on a connected device and seed its DB with sample images and tags."
    dependsOn("installDebug", "assembleDebugAndroidTest")
    doLast {
        val props = Properties()
        val localProps = rootProject.file("local.properties")
        if (localProps.exists()) localProps.inputStream().use { props.load(it) }
        val sdkDir: String = props.getProperty("sdk.dir")
            ?: System.getenv("ANDROID_HOME")
            ?: error("Android SDK location not found (set sdk.dir in local.properties or ANDROID_HOME)")

        val adb = File(sdkDir, "platform-tools/adb").absolutePath
        val testApk = layout.buildDirectory
            .file("outputs/apk/androidTest/debug/app-debug-androidTest.apk")
            .get().asFile.absolutePath
        val testAppId = "${android.defaultConfig.applicationId!!}.test"
        val runner = android.defaultConfig.testInstrumentationRunner
            ?: error("testInstrumentationRunner not configured")

        fun adb(vararg args: String) {
            val cmd = listOf(adb) + args
            val exit = ProcessBuilder(cmd).inheritIO().start().waitFor()
            if (exit != 0) throw GradleException("Command failed ($exit): ${cmd.joinToString(" ")}")
        }

        val appId = android.defaultConfig.applicationId
            ?: error("applicationId not configured")
        adb("shell", "pm", "clear", appId)
        adb("install", "-r", "-t", testApk)
        adb(
            "shell", "am", "instrument", "-w",
            "-e", "class", "app.pjb.reactum.seed.SeedTestData",
            "$testAppId/$runner",
        )
    }
}

dependencies {
    // Internal modules
    implementation(project(":lib:data"))
    implementation(project(":lib:compose"))
    implementation(project(":source:api"))
    implementation(project(":source:local"))

    // Compose
    platform(libs.compose.bom)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material.symbols.rounded)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel)

    // Navigation
    implementation(libs.navigation.compose)

    // Lifecycle
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.viewmodel.savedstate)

    // Coil
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)

    // Material
    implementation(libs.material)

    // Reorderable
    implementation(libs.reorderable)

    // Serialization
    implementation(libs.serialization.json)

    // Coroutines
    implementation(libs.coroutines.android)

    // DataStore
    implementation(libs.datastore.preferences)

    // Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)

    // DocumentFile
    implementation(libs.documentfile)

    // Koin
    implementation(libs.koin.android)
    implementation(libs.koin.android.compose)

    // Core KTX
    implementation(libs.core.ktx)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.junit.ext)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.koin.test.junit4)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.ui.test.junit4)
    testImplementation(libs.ui.test.manifest)
    androidTestImplementation(libs.junit.ext)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.ui.test.junit4)
    androidTestImplementation(libs.koin.android.test)
    androidTestImplementation(libs.mockk.android)
    androidTestImplementation(libs.mockk)
    debugImplementation(libs.ui.tooling)
    debugImplementation(libs.ui.test.manifest)
}
