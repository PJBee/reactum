plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

// Library module: merged into the single :app APK (user decision — one installable app,
// one package). No signing config here; :app owns signing for the whole APK.
android {
    namespace = "app.pjb.reactum.keyboard"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        // No targetSdk: library modules inherit the consuming app's (:app owns targetSdk 37).
        minSdk = 31

        // Propagates the R8 keeps for the reflectively-tagged ViewTree*Owner
        // classes into every consumer's (:app) minification run.
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // Disable system window animations during connected instrumentation runs
    // (same rationale as :app — AGP passes --no-window-animation to
    // `am instrument` and restores the device's animation scales afterwards).
    testOptions {
        animationsDisabled = true
    }
}

kotlin {
    jvmToolchain(17)
}

detekt {
    buildUponDefaultConfig = true
}

dependencies {

    implementation(project(":core"))
    implementation(project(":keyboard-ui"))
    implementation(libs.androidx.savedstate)
    implementation(platform(libs.compose.bom))
    implementation(libs.coil.compose)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.koin.android)
    implementation(libs.kotlinx.coroutines.android)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.kotlinx.coroutines.test)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
