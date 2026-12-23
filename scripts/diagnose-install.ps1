param(
    [Parameter(Mandatory = $true, Position = 0)]
    [string]$ApkPath
)

$ErrorActionPreference = "Stop"

if (-not (Test-Path -LiteralPath $ApkPath -PathType Leaf)) {
    throw "APK not found: $ApkPath"
}

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) {
    throw "adb was not found. Install Android SDK Platform-Tools and add its platform-tools folder to PATH."
}

$ApkPath = (Resolve-Path -LiteralPath $ApkPath).Path
$PackageId = "com.bloxywave.feriverbit.camera"

Write-Host "`n=== FERIVERBIT device diagnostics ===" -ForegroundColor Cyan
Write-Host "APK: $ApkPath"
Get-Item -LiteralPath $ApkPath | Select-Object Name, Length, LastWriteTime | Format-List

Write-Host "`n=== Connected devices ===" -ForegroundColor Cyan
& adb devices -l
if ($LASTEXITCODE -ne 0) { throw "adb devices failed." }

$deviceState = & adb get-state 2>&1
if ($LASTEXITCODE -ne 0 -or ($deviceState -join "").Trim() -ne "device") {
    throw "No single authorized Android device is ready. Enable USB debugging and authorize this computer."
}

Write-Host "`n=== Phone compatibility ===" -ForegroundColor Cyan
Write-Host "Android API: $((& adb shell getprop ro.build.version.sdk) -join '')"
Write-Host "Android release: $((& adb shell getprop ro.build.version.release) -join '')"
Write-Host "Supported ABIs: $((& adb shell getprop ro.product.cpu.abilist) -join '')"
Write-Host "Device: $((& adb shell getprop ro.product.manufacturer) -join '') $((& adb shell getprop ro.product.model) -join '')"

Write-Host "`n=== Existing FERIVERBIT package ===" -ForegroundColor Cyan
& adb shell pm path $PackageId

Write-Host "`n=== Installing without uninstalling existing data ===" -ForegroundColor Cyan
$installOutput = & adb install -r $ApkPath 2>&1
$installExitCode = $LASTEXITCODE
$installOutput | ForEach-Object { Write-Host $_ }

if ($installExitCode -eq 0) {
    Write-Host "`nINSTALL SUCCEEDED." -ForegroundColor Green
    & adb shell dumpsys package $PackageId | Select-String "versionName=|versionCode=|primaryCpuAbi="
    exit 0
}

Write-Host "`nINSTALL FAILED. The Package Manager error above is the diagnostic we need." -ForegroundColor Red
Write-Host "No app was uninstalled and no app data was intentionally deleted."
exit $installExitCode
