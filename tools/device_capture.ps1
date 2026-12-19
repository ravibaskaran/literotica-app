# Capture harness for the device stories.
#
# Sets the baseline capture geometry (392 x 816 dp), opens each named route
# through the debug-only intent extra, takes a light and a dark capture via
# screencap + adb pull, and writes a manifest. Restores display settings,
# font scale, and night mode in finally.
#
#   powershell -File tools/device_capture.ps1 -Serial <device-id>
#   powershell -File tools/device_capture.ps1 -Serial <device-id> -FontScale 2.0

param(
    [string]$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe",
    [string]$Serial = "",
    [string]$Package = "com.litapp",
    [string]$Activity = ".MainActivity",
    [string]$OutDir = "",
    [string[]]$Routes = @(
        "browse", "search", "live-account", "details", "reader", "contents",
        "bookmarks", "find", "reader-settings", "library", "lists",
        "offline", "history", "privacy", "appearance", "save"
    ),
    [double]$FontScale = 1.0,
    [int]$SettleMs = 2200
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($OutDir)) {
    $OutDir = Join-Path $repoRoot ".cache\captures"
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

$device = (Adb devices | Select-String "device$" | Select-Object -First 1)
if (-not $device) { throw "no device in adb devices" }

$origFont = (Adb shell settings get system font_scale).Trim()
$manifest = @()
try {
    # Baseline geometry: 392 x 816 dp at density 320 is 784 x 1632 px.
    Adb shell wm size 784x1632 | Out-Null
    Adb shell wm density 320 | Out-Null
    Adb shell settings put system font_scale $FontScale | Out-Null
    Ensure-AwakeUnlocked

    foreach ($route in $Routes) {
        foreach ($night in @("no", "yes")) {
            $theme = if ($night -eq "yes") { "dark" } else { "light" }
            Adb shell cmd uimode night $night | Out-Null
            Start-Sleep -Milliseconds 400
            Adb shell am force-stop $Package | Out-Null
            Ensure-AwakeUnlocked
            Adb shell am start -n "$Package/$Activity" --es route $route | Out-Null
            Start-Sleep -Milliseconds $SettleMs
            $file = Join-Path $OutDir "$route-$theme.png"
            Adb shell "screencap -p /sdcard/screen.png" | Out-Null
            Adb pull /sdcard/screen.png $file | Out-Null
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
}
finally {
    Adb shell cmd uimode night no | Out-Null
    Adb shell settings put system font_scale $origFont | Out-Null
    Adb shell wm size reset | Out-Null
    Adb shell wm density reset | Out-Null
}

$manifest | ConvertTo-Json -Depth 3 | Set-Content -Encoding UTF8 (Join-Path $OutDir "manifest.json")
Write-Output "captures: $($manifest.Count) in $OutDir"
