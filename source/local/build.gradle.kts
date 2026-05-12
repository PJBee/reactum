plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "app.pjb.reactum.source.local"
    compileSdk = 36

    defaultConfig {
        minSdk = 28
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

}

dependencies {
    implementation(project(":source:api"))
    implementation(project(":lib:data"))
    implementation(libs.coroutines.core)
}
