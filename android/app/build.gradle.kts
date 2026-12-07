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
        versionCode = 153
        versionName = "1.2.0"
    }
    // Keep Android resource IDs unchanged while grouping assets by feature.
    sourceSets.getByName("main").res.setSrcDirs(listOf(
        "src/main/res",
        "src/main/feature-res/pets/comrade_tux/res",
        "src/main/feature-res/pets/default_cat/res",
        "src/main/feature-res/pets/demon_1/res",
        "src/main/feature-res/pets/dino/res",
        "src/main/feature-res/pets/softpaw/res",
        "src/main/feature-res/themes/aquatic/res",
        "src/main/feature-res/themes/desert/res",
        "src/main/feature-res/themes/jungle/res",
        "src/main/feature-res/themes/shhware/res",
        "src/main/feature-res/themes/softpaw/res",
        "src/main/feature-res/themes/space/res",
        "src/main/feature-res/themes/winter/res"
    ))
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.0.1")
    implementation("org.jsoup:jsoup:1.24.1")
    implementation("androidx.work:work-runtime:2.10.1")
    implementation("io.github.erweixin:ratex-android:0.1.15")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
