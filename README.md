# FERIVERBIT

FERIVERBIT is an Android camera-island control surface.

## Camera Island edition

- Detects display camera cutout geometry using Android DisplayCutout where the OS exposes it to overlay windows.
- Positions a compact island at the top-center camera area, with a safe top-center fallback on devices where overlay cutout geometry is unavailable.
- Tap the island to expand.
- Drag down to expand and swipe up to collapse.
- Animated expansion/collapse with a floating visual accent.
- A foreground service keeps the island available above other apps.

FERIVERBIT does not request camera permission and does not access the camera feed. It reads screen cutout geometry only. Android/device firmware can restrict cutout geometry for overlay windows, so exact camera alignment depends on device support.

## Build and verification

Kotlin 2.0.21, Android Gradle Plugin 8.7.3, Gradle 8.9, JDK 17 and Android SDK 35.

Run: `gradle :app:assembleDebug`

APK output: `app/build/outputs/apk/debug/app-debug.apk`

Every GitHub Actions build verifies the APK signature and package metadata, then installs and launches it on an Android 13 (API 33) emulator before publishing the artifact.

## Install

1. Open the repository's **Actions** tab.
2. Open the latest successful **FERIVERBIT Android Build** run.
3. Under **Artifacts**, download **FERIVERBIT-v1.5-camera-debug**.
4. Extract the ZIP file.
5. Install the extracted `app-debug.apk`, not the ZIP.

Package: `com.bloxywave.feriverbit.camera`

Minimum Android version: Android 6.0 (API 23).

Build version: 1.5 (version code 6). The APK uses a stable CI debug signing key and a dedicated camera package ID.

The camera-island edition uses a fresh package ID, separate from both the original FERIVERBIT app and previous camera-island builds. This prevents Android from treating it as an update to an older installation that may have a different signing certificate. Existing apps are left installed.

If Android still reports **App not installed** on a clean install, the device's exact package-installer error is needed to distinguish an OEM installer restriction from an APK issue. The GitHub Actions emulator test checks the APK independently on Android 13.
