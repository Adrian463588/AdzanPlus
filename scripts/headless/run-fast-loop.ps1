param(
    [switch]$SkipTests,
    [switch]$DebugBuild
)

$targetDevice = "emulator-5562"
$pkg = if ($DebugBuild) { "com.adzannotif.debug" } else { "com.adzannotif" }
$apkPath = if ($DebugBuild) { "app/build/outputs/apk/debug/app-debug.apk" } else { "app/build/outputs/apk/release/app-release.apk" }
$assembleTask = if ($DebugBuild) { ":app:assembleDebug" } else { ":app:assembleRelease" }

Write-Host "=== STEP 1: Fast Kotlin Compilation ===" -ForegroundColor Cyan
./gradlew :app:compileDebugKotlin
if ($LASTEXITCODE -ne 0) {
    Write-Host "Compilation failed! Stopping loop." -ForegroundColor Red
    exit 1
}

if (-not $SkipTests) {
    Write-Host "=== STEP 2: Running Unit Tests ===" -ForegroundColor Cyan
    ./gradlew testDebugUnitTest
    if ($LASTEXITCODE -ne 0) {
        Write-Host "Unit tests failed! Stopping loop." -ForegroundColor Red
        exit 1
    }
}

Write-Host "=== STEP 3: Building APK ($assembleTask) ===" -ForegroundColor Cyan
./gradlew $assembleTask
if ($LASTEXITCODE -ne 0) {
    Write-Host "APK build failed! Stopping loop." -ForegroundColor Red
    exit 1
}

Write-Host "=== STEP 4: Deploying to Headless Emulator ($targetDevice) ===" -ForegroundColor Cyan
adb -s $targetDevice install -r $apkPath
if ($LASTEXITCODE -ne 0) {
    Write-Host "Failed to install APK onto $targetDevice." -ForegroundColor Red
    exit 1
}

Write-Host "=== STEP 5: Launching Application ===" -ForegroundColor Cyan
adb -s $targetDevice shell am start -n "$pkg/com.adzannotif.MainActivity"

Start-Sleep -Seconds 2
$pidVal = adb -s $targetDevice shell pidof $pkg 2>$null
if ($pidVal) {
    Write-Host "SUCCESS: Application $pkg is running on $targetDevice with PID: $($pidVal.Trim())" -ForegroundColor Green
} else {
    Write-Host "Warning: Process not found. Checking logcat for issues..." -ForegroundColor Yellow
    adb -s $targetDevice logcat -d *:E | Select-Object -Last 20
}
