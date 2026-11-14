$avdName = "codex_psikotes_api33"
$targetDevice = "emulator-5562"

$devices = adb devices
if ($devices -match "$targetDevice\s+device") {
    Write-Host "$targetDevice is already running and ready." -ForegroundColor Green
    exit 0
}

Write-Host "Starting AVD '$avdName' in headless mode on port 5562..." -ForegroundColor Cyan
Start-Process -FilePath "emulator" -ArgumentList "-avd $avdName -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -memory 1536 -port 5562" -NoNewWindow

Write-Host "Waiting for device to boot..." -ForegroundColor Cyan
adb -s $targetDevice wait-for-device

$booted = $false
$retries = 0
while (-not $booted -and $retries -lt 60) {
    Start-Sleep -Seconds 2
    $prop = adb -s $targetDevice shell getprop sys.boot_completed 2>$null
    if ($prop -match "1") {
        $booted = $true
        break
    }
    $retries++
}

if ($booted) {
    Write-Host "Emulator $targetDevice is online and fully booted!" -ForegroundColor Green
} else {
    Write-Host "Warning: Boot completed check timed out." -ForegroundColor Yellow
}
