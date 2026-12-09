# Capture harness for the device stories.
#
# Sets the baseline capture geometry, opens each named route through the
# debug-only intent extra, takes a light and a dark capture, and writes a
# manifest. Restores the display settings, the font scale and the night mode
# when it finishes.
#
#   powershell -File tools/device_capture.ps1 -OutDir C:\tmp\captures
#   powershell -File tools/device_capture.ps1 -OutDir C:\tmp\captures -FontScale 2.0
#
# Requires the app installed and a device in `adb devices`. The keyguard must be
# a swipe, not a PIN: the harness wakes the display and swipes the lock away.

param(
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [string]$Package = "com.litapp",
    [string]$Activity = ".MainActivity",
    [string]$OutDir = "C:\Users\Ravi Baskaran\AppData\Local\Temp\opencode\captures",
    [string[]]$Routes = @(
        "explore", "details", "details-illustrated", "reader", "contents",
        "bookmarks", "find", "reader-settings", "library", "lists",
        "downloads", "offline", "history", "privacy", "appearance", "save"
    ),
    [double]$FontScale = 1.0,
    [int]$SettleMs = 2200
)

$ErrorActionPreference = "Stop"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

function Adb { & $Adb @args }

# Wakes the display and clears a swipe keyguard. A display that is asleep or
# locked captures as black, so every capture starts from an awake, unlocked state.
function Ensure-Awake {
    for ($attempt = 0; $attempt -lt 3; $attempt++) {
        Adb shell input keyevent 224 | Out-Null
        Start-Sleep -Milliseconds 500
        Adb shell wm dismiss-keyguard | Out-Null
        Adb shell input swipe 400 1500 400 400 200 | Out-Null
        Start-Sleep -Milliseconds 700
        $locked = (Adb shell dumpsys window | Select-String "isKeyguardShowing=true")
        $awake = (Adb shell dumpsys power | Select-String "mWakefulness=Awake")
        if (-not $locked -and $awake) { return }
    }
    throw "the device is locked or asleep; unlock it and run again"
}

$device = (Adb devices | Select-String "device$" | Select-Object -First 1)
if (-not $device) { throw "no device in adb devices" }

# Baseline geometry: 392 x 816 dp at density 320 is 784 x 1632 px.
Adb shell wm size 784x1632 | Out-Null
Adb shell wm density 320 | Out-Null
Adb shell settings put system font_scale $FontScale | Out-Null
Ensure-Awake

# One bookmark and one stored position, so the bookmarks tab and the progress
# lines have real data.
Adb shell am force-stop $Package | Out-Null
Adb shell am start -n "$Package/$Activity" --es route bookmark-now | Out-Null
Start-Sleep -Milliseconds ($SettleMs + 800)
Adb shell am force-stop $Package | Out-Null

$manifest = @()
foreach ($route in $Routes) {
    foreach ($night in @("no", "yes")) {
        $theme = if ($night -eq "yes") { "dark" } else { "light" }
        Adb shell cmd uimode night $night | Out-Null
        Start-Sleep -Milliseconds 400
        Adb shell am force-stop $Package | Out-Null
        # Wake and unlock before the launch: a swipe after it would scroll the
        # screen under test.
        Ensure-Awake
        Adb shell am start -n "$Package/$Activity" --es route $route | Out-Null
        Start-Sleep -Milliseconds $SettleMs
        $file = Join-Path $OutDir "$route-$theme.png"
        # cmd redirection keeps the PNG bytes intact.
        cmd /c "`"$Adb`" exec-out screencap -p > `"$file`""
        $size = (Get-Item $file).Length
        if ($size -lt 12000) { throw "capture for $route $theme is blank ($size bytes)" }
        $manifest += [pscustomobject]@{
            route = $route
            theme = $theme
            file = $file
            bytes = $size
            fontScale = $FontScale
        }
        Write-Output "captured $route $theme ($size bytes)"
    }
}

# Restore the device.
Adb shell cmd uimode night no | Out-Null
Adb shell settings put system font_scale 1.0 | Out-Null
Adb shell wm size reset | Out-Null
Adb shell wm density reset | Out-Null

$manifest | ConvertTo-Json -Depth 3 | Set-Content -Encoding UTF8 (Join-Path $OutDir "manifest.json")
Write-Output "captures: $($manifest.Count) in $OutDir"
