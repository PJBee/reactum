plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "app.pjb.reactum.source.api"
    compileSdk = 37

    defaultConfig {
        minSdk = 28
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

}

dependencies {
    implementation(libs.coroutines.core)
}
