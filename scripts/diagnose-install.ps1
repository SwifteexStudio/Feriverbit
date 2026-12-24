param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$ApkPath
)

$ErrorActionPreference = "Stop"
$PackageId = "com.bloxywave.feriverbit.v2"

if (-not (Test-Path -LiteralPath $ApkPath -PathType Leaf)) {
    throw "APK not found: $ApkPath"
}
if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    throw "adb was not found. Install Android SDK Platform-Tools and add its platform-tools folder to PATH."
}

$ApkPath = (Resolve-Path -LiteralPath $ApkPath).Path

Write-Host "`n=== FERIVERBIT install diagnostics ===" -ForegroundColor Cyan
Get-Item -LiteralPath $ApkPath | Select-Object Name, Length, LastWriteTime | Format-List
Get-FileHash -LiteralPath $ApkPath -Algorithm SHA256 | Format-List

Write-Host "`n=== Connected device ===" -ForegroundColor Cyan
& adb devices -l
if ($LASTEXITCODE -ne 0) { throw "adb devices failed." }
$deviceState = (& adb get-state 2>&1) -join ""
if ($LASTEXITCODE -ne 0 -or $deviceState.Trim() -ne "device") {
    throw "Connect one Android phone, enable USB debugging, and authorize this computer."
}

Write-Host "`n=== Phone compatibility ===" -ForegroundColor Cyan
Write-Host "Android API: $((& adb shell getprop ro.build.version.sdk) -join '')"
Write-Host "Android release: $((& adb shell getprop ro.build.version.release) -join '')"
Write-Host "Supported ABIs: $((& adb shell getprop ro.product.cpu.abilist) -join '')"
Write-Host "Device: $((& adb shell getprop ro.product.manufacturer) -join '') $((& adb shell getprop ro.product.model) -join '')"

Write-Host "`n=== FERIVERBIT package before install ===" -ForegroundColor Cyan
& adb shell pm list packages | Select-String -Pattern "feriverbit"
& adb shell pm path $PackageId

Write-Host "`n=== Install attempt (no uninstall, no data wipe) ===" -ForegroundColor Cyan
$installOutput = & adb install -r $ApkPath 2>&1
$installExitCode = $LASTEXITCODE
$installOutput | ForEach-Object { Write-Host $_ }

if ($installExitCode -eq 0) {
    Write-Host "`nINSTALL SUCCEEDED." -ForegroundColor Green
    & adb shell dumpsys package $PackageId | Select-String "versionName=|versionCode=|primaryCpuAbi="
    exit 0
}

Write-Host "`nINSTALL FAILED. Capturing Package Manager diagnostics..." -ForegroundColor Red
Write-Host "Package ID expected by this build: $PackageId"
& adb logcat -d -t 500 -s PackageManager:W PackageInstaller:W installd:W
Write-Host "`nNo app was uninstalled and no app data was intentionally deleted."
exit $installExitCode
