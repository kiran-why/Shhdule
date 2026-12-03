plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "org.example.rsreuwidget"
    compileSdk = 35
    defaultConfig {
        applicationId = "org.example.rsreuwidget"
        minSdk = 26
        targetSdk = 35
        versionCode = 81
        versionName = "1.1.0-prototype.10"
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.0.1")
    implementation("org.jsoup:jsoup:1.24.1")
    implementation("androidx.work:work-runtime:2.10.1")
}
