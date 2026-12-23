# FERIVERBIT

FERIVERBIT is an Android floating system companion.

## Version 1.0

The first release contains:
- A draggable floating orb.
- A tap-to-open quick panel.
- Overlay-permission onboarding.
- A foreground service to keep the orb available while using other apps.
- A GitHub Actions workflow that builds, verifies, and publishes a debug APK artifact.

The notification, AI, live-activity, gesture, and custom-action engines are future development areas. They are not represented as implemented in v1.0.

## Build

The project uses:
- Kotlin 2.0.21
- Android Gradle Plugin 8.7.3
- Gradle 8.9
- JDK 17
- Android SDK 35

Run:

```bash
gradle :app:assembleDebug
```

The APK is generated at:

```
app/build/outputs/apk/debug/app-debug.apk
```

## Download and install

1. Open the repository's **Actions** tab.
2. Open the latest successful **FERIVERBIT Android Build** run.
3. Under **Artifacts**, download **FERIVERBIT-v1.0-debug**.
4. Extract the downloaded ZIP file. The APK inside is named `app-debug.apk`.
5. Open that APK on your Android phone and allow installation from that source if Android asks.

**Important:** GitHub downloads workflow artifacts as ZIP files. Do not try to install the ZIP itself. Install the extracted `app-debug.apk`.

If Android says **App not installed** while an older FERIVERBIT build is already installed, uninstall the old copy first, then install the new APK. Debug builds made on different GitHub runners can have different signing keys, so Android may reject an in-place update. Uninstalling removes the app's local data.

## Package

`com.bloxywave.feriverbit`
