plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.bloxywave.feriverbit"
    compileSdk = 35

    defaultConfig {
        // Fresh install identity avoids update/signature conflicts with older FERIVERBIT packages.
        applicationId = "com.bloxywave.feriverbit.camera"
        minSdk = 23
        targetSdk = 32
        versionCode = 6
        versionName = "1.5"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
