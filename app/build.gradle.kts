plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.enrolsheet"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.example.enrolsheet"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // Bundled (offline) Latin text recognizer
    implementation("com.google.mlkit:text-recognition:16.0.1")
}
