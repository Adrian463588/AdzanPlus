$targetDevice = "emulator-5562"
$devices = adb devices
$isAttached = $devices -match "$targetDevice\s+device"

if ($isAttached) {
    $bootCompleted = adb -s $targetDevice shell getprop sys.boot_completed 2>$null
    $model = adb -s $targetDevice shell getprop ro.product.model 2>$null
    $sdk = adb -s $targetDevice shell getprop ro.build.version.sdk 2>$null
    Write-Host "STATUS: ONLINE ($targetDevice)" -ForegroundColor Green
    Write-Host "Model: $model | API Level: $sdk | Boot Completed: $($bootCompleted.Trim())"
} else {
    Write-Host "STATUS: OFFLINE ($targetDevice not found)" -ForegroundColor Yellow
}
