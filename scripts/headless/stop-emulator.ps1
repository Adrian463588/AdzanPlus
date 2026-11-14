$targetDevice = "emulator-5562"
Write-Host "Gracefully stopping $targetDevice..." -ForegroundColor Cyan
adb -s $targetDevice emu kill 2>$null
Start-Sleep -Seconds 2
Write-Host "Emulator stopped." -ForegroundColor Green
