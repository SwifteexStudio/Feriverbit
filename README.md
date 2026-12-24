# FERIVERBIT

FERIVERBIT is an Android camera-island control surface.

## Features

- Detects the display camera cutout when Android exposes its geometry to overlay windows.
- Uses a top-center fallback on devices where overlay cutout geometry is unavailable.
- Double-tap the island to expand or collapse it.
- Swipe upward to hide the island.
- Animated expansion and collapse.
- Clock, weather, live indicator, visual accent and status-message options.
- Foreground notification while the island service is active.

FERIVERBIT does not request camera permission or access the camera feed. It reads display cutout geometry only. Exact alignment depends on Android and device firmware support.

## Build configuration

- Kotlin 2.0.21
- Android Gradle Plugin 8.7.3
- Gradle 8.9
- JDK 17
- Compile SDK 35
- Minimum Android: 6.0 (API 23)
- Package: `com.bloxywave.feriverbit.v2`
- Version: 2.1 (version code 10)

**Do not change the application ID** unless you intentionally want Android to treat FERIVERBIT as a completely separate app.

## GitHub Actions build

Every push to `main` and every manual workflow dispatch:

1. Restores the stable CI signing key.
2. Builds the debug APK.
3. Verifies the APK signature, package ID and minimum SDK.
4. Installs the APK on an Android 13 emulator.
5. Launches FERIVERBIT and confirms that Android registered the package.
6. Publishes `FERIVERBIT.apk` as a GitHub Release asset only after the emulator test passes.

The CI signing key is stored in `ci/debug.keystore.b64` and is used consistently so future builds can update this installation instead of failing with a signing-certificate mismatch. This is a dedicated debug/test key, not a Play Store production signing key.

## Download and install

1. Open the repository's **Releases** page: https://github.com/SwifteexStudio/Feriverbit/releases
2. Open the newest release.
3. Download **FERIVERBIT.apk**.
4. Open the downloaded APK on your Android phone and allow installation from that source if Android asks.

Do not install the ZIP/source code. The correct file is the APK asset named `FERIVERBIT.apk`.

## Diagnose a phone-specific installation failure (Windows)

If Android still displays only **App not installed**, the phone's Package Manager error is needed. Enable USB debugging, connect the phone to a Windows PC and authorize it. Install Android SDK Platform-Tools, then run this in PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\diagnose-install.ps1 "C:\Path\To\FERIVERBIT.apk"
```

The script reports Android version and supported CPU ABIs, attempts installation without uninstalling anything, and captures Package Manager logs if installation fails. Share the complete output, especially any `INSTALL_FAILED_...` message.
