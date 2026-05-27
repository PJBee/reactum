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
    testImplementation(libs.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.koin.test.junit4)
    androidTestImplementation(libs.junit.ext)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.ui.test.junit4)
    androidTestImplementation(libs.robolectric)
    androidTestImplementation(libs.koin.android.test)
    androidTestImplementation(libs.mockk.android)
    androidTestImplementation(libs.mockk)
    debugImplementation(libs.ui.tooling)
    debugImplementation(libs.ui.test.manifest)
}
