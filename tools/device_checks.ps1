# Functional device checks for Launch V1.
#
# Runs restore, reflow, large-text, landscape, and permission checks against
# the installed app and writes captures plus a JSON report under
# E:\tmp\literotica-app\.cache\checks by default. Never toggles airplane mode.
#
#   powershell -File tools/device_checks.ps1 -Serial <device-id>

param(
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [string]$Serial = "",
    [string]$Package = "com.litapp",
    [string]$Activity = ".MainActivity",
    [string]$OutDir = "",
    [int]$SettleMs = 2500
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($OutDir)) {
    $OutDir = Join-Path $repoRoot ".cache\checks"
}
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

function Adb {
    if ($Serial) { & $Adb -s $Serial @args } else { & $Adb @args }
}

function Ensure-AwakeUnlocked {
    $awake = (Adb shell dumpsys power | Select-String "mWakefulness=Awake")
    if (-not $awake) {
        Adb shell input keyevent 224 | Out-Null
        Start-Sleep -Milliseconds 700
    }
    $locked = (Adb shell "dumpsys window | grep -E 'isKeyguardShowing=true|mDreamingLockscreen=true'")
    if ($locked) {
        throw "the device is locked; unlock it and run again"
    }
}

function Shot([string]$name) {
    Ensure-AwakeUnlocked
    $file = Join-Path $OutDir "$name.png"
    Adb shell "screencap -p /sdcard/screen.png" | Out-Null
    Adb pull /sdcard/screen.png $file | Out-Null
    $size = (Get-Item $file).Length
    if ($size -lt 12000) { throw "capture $name is blank ($size bytes)" }
    return $file
}

function Launch([string]$route) {
    Adb shell am force-stop $Package | Out-Null
    Ensure-AwakeUnlocked
    Adb shell am start -n "$Package/$Activity" --es route $route | Out-Null
    Start-Sleep -Milliseconds $SettleMs
}

$report = [ordered]@{}
$originalFontScale = (Adb shell settings get system font_scale).Trim()
$originalRotation = (Adb shell settings get system user_rotation).Trim()
$originalAccelerometer = (Adb shell settings get system accelerometer_rotation).Trim()

try {
    # Baseline geometry: 392 x 816 dp at density 320.
    Adb shell wm size 784x1632 | Out-Null
    Adb shell wm density 320 | Out-Null

    # 1. Mark a position, then prove it survives a force-stop.
    Launch "bookmark-now"
    Shot "01-marked" | Out-Null
    Launch "reader"
    $report["restore_after_kill"] = Shot "02-reader-after-kill"

    # 2. The same position after a background kill.
    Adb shell input keyevent KEYCODE_HOME | Out-Null
    Start-Sleep -Milliseconds 800
    Adb shell am kill $Package | Out-Null
    Start-Sleep -Milliseconds 800
    $alive = (Adb shell ps -A | Select-String $Package)
    $report["background_kill_left_a_process"] = [bool]$alive
    Ensure-AwakeUnlocked
    Adb shell am start -n "$Package/$Activity" --es route reader | Out-Null
    Start-Sleep -Milliseconds $SettleMs
    $report["restore_after_background_kill"] = Shot "03-reader-after-background-kill"

    # 3. Reflow at 200 percent font.
    Adb shell settings put system font_scale 2.0 | Out-Null
    Launch "reader"
    $report["reader_at_200_percent"] = Shot "04-reader-font200"
    foreach ($route in @("browse", "search", "live-account", "details", "contents", "library", "lists", "offline", "privacy")) {
        Launch $route
        $report["font200_$route"] = Shot "05-font200-$route"
    }

    # 4. True landscape rotation on Android 16 / HyperOS.
    Adb shell settings put system font_scale $originalFontScale | Out-Null
    Adb shell wm fixed-to-user-rotation enabled | Out-Null
    Adb shell wm user-rotation lock 1 | Out-Null
    Start-Sleep -Milliseconds 600
    Launch "reader"
    $report["reader_landscape"] = Shot "06-reader-landscape"
}
finally {
    Adb shell wm user-rotation lock 0 | Out-Null
    Adb shell wm user-rotation free | Out-Null
    Adb shell wm fixed-to-user-rotation default | Out-Null
    Adb shell settings put system user_rotation $originalRotation | Out-Null
    Adb shell settings put system accelerometer_rotation $originalAccelerometer | Out-Null
    Adb shell settings put system font_scale $originalFontScale | Out-Null
    Adb shell wm size reset | Out-Null
    Adb shell wm density reset | Out-Null
}

# 5. Confirm INTERNET permission is granted for live Literotica requests.
$perms = (Adb shell dumpsys package $Package | Select-String "android.permission.INTERNET")
$report["requests_internet_permission"] = [bool]$perms
if (-not $perms) { throw "expected android.permission.INTERNET permission on package $Package" }

$report | ConvertTo-Json -Depth 4 | Set-Content -Encoding UTF8 (Join-Path $OutDir "report.json")
$report.GetEnumerator() | ForEach-Object { Write-Output "$($_.Key): $($_.Value)" }
