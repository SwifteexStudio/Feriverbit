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

## Build

Kotlin 2.0.21, Android Gradle Plugin 8.7.3, Gradle 8.9, JDK 17 and Android SDK 35.

Run: gradle :app:assembleDebug

APK output: app/build/outputs/apk/debug/app-debug.apk

## Install

Download the latest successful GitHub Actions artifact named FERIVERBIT-v1.1-debug, extract the ZIP, then install app-debug.apk. If Android rejects an update because an older build used a different signing key, uninstall the older app first. This removes its local app data.

Package: com.bloxywave.feriverbit.island
