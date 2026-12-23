# FERIVERBIT

FERIVERBIT is an Android floating system companion.

## Version 1.0

The first release contains:
- A draggable floating orb.
- A tap-to-open quick panel.
- Overlay-permission onboarding.
- A foreground service to keep the orb available while using other apps.
- A GitHub Actions workflow that builds and publishes a debug APK artifact.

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

## Package

`com.bloxywave.feriverbit`
