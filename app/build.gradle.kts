plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val stableDebugKeystore = rootProject.file("ci/debug.keystore")

android {
    namespace = "com.bloxywave.feriverbit"
    compileSdk = 35

    defaultConfig {
        // Keep this ID stable. Changing it creates a separate app on Android.
        applicationId = "com.bloxywave.feriverbit.v2"
        minSdk = 23
        targetSdk = 32
        versionCode = 10
        versionName = "2.1"
    }

    signingConfigs {
        getByName("debug") {
            // CI restores this checked-in, dedicated debug key before building.
            // Local builds still work with Android's generated debug key if absent.
            if (stableDebugKeystore.exists()) {
                storeFile = stableDebugKeystore
                storeType = "PKCS12"
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")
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
