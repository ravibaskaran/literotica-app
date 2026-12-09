# Capture harness for the device stories.
#
# Sets the baseline capture geometry, opens each named route through the
# debug-only intent extra, takes a light and a dark capture, and writes a
# manifest. Restores the display settings and the night mode when it finishes.
#
#   powershell -File tools/device_capture.ps1 -OutDir C:\tmp\captures
#   powershell -File tools/device_capture.ps1 -OutDir C:\tmp\captures -FontScale 2.0
#
# Requires the app installed and a device in `adb devices`.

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

$device = (Adb devices | Select-String "device$" | Select-Object -First 1)
if (-not $device) { throw "no device in adb devices" }

# Baseline geometry: 392 x 816 dp at density 320 is 784 x 1632 px.
Adb shell wm size 784x1632 | Out-Null
Adb shell wm density 320 | Out-Null
Adb shell settings put system font_scale $FontScale | Out-Null
Adb shell input keyevent KEYCODE_WAKEUP | Out-Null
Adb shell wm dismiss-keyguard | Out-Null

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
        Adb shell am start -n "$Package/$Activity" --es route $route | Out-Null
        Start-Sleep -Milliseconds $SettleMs
        $file = Join-Path $OutDir "$route-$theme.png"
        $bytes = Adb exec-out screencap -p
        [IO.File]::WriteAllBytes($file, $bytes)
        $manifest += [pscustomobject]@{
            route = $route
            theme = $theme
            file = $file
            bytes = (Get-Item $file).Length
            fontScale = $FontScale
        }
        Write-Output "captured $route $theme"
    }
}

# Restore the device.
Adb shell cmd uimode night no | Out-Null
Adb shell settings put system font_scale 1.0 | Out-Null
Adb shell wm size reset | Out-Null
Adb shell wm density reset | Out-Null

$manifest | ConvertTo-Json -Depth 3 | Set-Content -Encoding UTF8 (Join-Path $OutDir "manifest.json")
Write-Output "captures: $($manifest.Count) in $OutDir"
