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
        versionCode = 7
        versionName = "0.7.0-dev"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("com.google.mlkit:text-recognition:16.0.1")
}
