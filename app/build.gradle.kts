plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.mrgunbot"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.mrgunbot"
        minSdk = 30
        targetSdk = 35
        versionCode = 5
        versionName = "0.5.0-dev"
    }
}

dependencies {
    implementation("com.google.mlkit:text-recognition:16.0.1")
}
