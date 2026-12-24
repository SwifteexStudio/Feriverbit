plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.bloxywave.feriverbit"
    compileSdk = 35

    defaultConfig {
        // Fresh install identity avoids update/signature conflicts with older FERIVERBIT packages.
        applicationId = "com.bloxywave.feriverbit.island"
        minSdk = 23
        targetSdk = 32
        versionCode = 7
        versionName = "1.6"
    }

    signingConfigs {
        getByName("debug") {
            enableV1Signing = true
            enableV2Signing = true
        }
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
