# Capture harness for the device stories.
#
# Sets the baseline capture geometry (392 x 816 dp), opens each named route
# through the debug-only intent extra, takes a light and a dark capture via
# screencap + adb pull, and writes a manifest. Restores all original display,
# font scale, night mode, and rotation settings in finally.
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
if ([string]::IsNullOrWhiteSpace($Serial)) {
    throw "Explicit -Serial is required (target the Poco X6 Pro explicitly); no default device is used."
}
if (-not (Test-Path -LiteralPath $Adb -PathType Leaf)) {
    throw "adb not found: $Adb"
}
$deviceList = (& $Adb devices 2>&1) -join "`n"
if ($LASTEXITCODE -ne 0) {
    throw "adb devices failed (exit $LASTEXITCODE)"
}
if (-not ($deviceList -match ("(?m)^" + [regex]::Escape($Serial) + "\s+device\s*$"))) {
    throw "device '$Serial' is not connected in adb device state"
}
$packageFlags = ((& $Adb -s $Serial shell dumpsys package $Package 2>&1) -join "`n")
if ($LASTEXITCODE -ne 0 -or $packageFlags -notmatch '(?m)^\s*pkgFlags=\[.*\bDEBUGGABLE\b') {
    throw "installed $Package is not a debuggable build; the route intent extra is ignored on release APKs, so route captures would be false evidence"
}

$repoRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($OutDir)) {
    $OutDir = Join-Path $repoRoot ".cache\captures"
}
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$script:restoreFailures = New-Object System.Collections.Generic.List[string]

function Adb {
    & $Adb -s $Serial @args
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

function Capture-Screen([string]$file) {
    if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file -Force }
    $remote = "/data/local/tmp/litapp-screen-" + [guid]::NewGuid().ToString("N") + ".png"
    try {
        & $Adb -s $Serial shell "screencap -p $remote" | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "screencap failed (exit $LASTEXITCODE)" }
        & $Adb -s $Serial pull $remote $file 2>&1 | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "adb pull failed for $file (exit $LASTEXITCODE)" }
        if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { throw "capture was not pulled to $file" }
        return (Get-Item -LiteralPath $file).Length
    } finally {
        & $Adb -s $Serial shell rm -f $remote 2>$null | Out-Null
    }
}

function Get-SettingValue([string]$namespace, [string]$key) {
    $value = ((& $Adb -s $Serial shell settings get $namespace $key) -join "").Trim()
    if ($LASTEXITCODE -ne 0) { throw "failed to read setting $namespace/$key (exit $LASTEXITCODE)" }
    if ($value -eq "" -or $value -eq "null") { return $null }
    return $value
}

function Set-SettingValue([string]$namespace, [string]$key, $value) {
    if ($null -eq $value -or $value -eq "") {
        & $Adb -s $Serial shell settings delete $namespace $key | Out-Null
    } else {
        & $Adb -s $Serial shell settings put $namespace $key $value | Out-Null
    }
    if ($LASTEXITCODE -ne 0) { throw "failed to restore setting $namespace/$key (exit $LASTEXITCODE)" }
}

function Get-WmOriginal([string]$kind) {
    $out = ((& $Adb -s $Serial shell wm $kind) -join "`n")
    if ($LASTEXITCODE -ne 0) { throw "failed to read wm $kind (exit $LASTEXITCODE)" }
    if ($kind -eq "size") {
        if ($out -match 'Override size:\s*(\d+x\d+)') { return $Matches[1] }
        return $null
    }
    if ($out -match 'Override density:\s*(\d+)') { return $Matches[1] }
    return $null
}

function Restore-WmOriginal([string]$kind, $value) {
    if ($null -eq $value -or $value -eq "") {
        & $Adb -s $Serial shell wm $kind reset | Out-Null
    } else {
        & $Adb -s $Serial shell wm $kind $value | Out-Null
    }
    if ($LASTEXITCODE -ne 0) { throw "failed to restore wm $kind (exit $LASTEXITCODE)" }
}

function Get-OriginalNightMode {
    $out = ((& $Adb -s $Serial shell cmd uimode night 2>&1) -join "`n").Trim()
    if ($LASTEXITCODE -ne 0) { throw "failed to read night mode (exit $LASTEXITCODE): $out" }
    if ($out -match '(?im)^\s*Night mode:\s*([A-Za-z0-9_-]+)') { return $Matches[1] }
    if ($out -match '(?im)^\s*(yes|no|auto|custom)\s*$') { return $Matches[1] }
    throw "could not parse original night mode from: $out"
}

function Get-WmUserRotationState {
    $out = ((& $Adb -s $Serial shell wm user-rotation 2>&1) -join "`n").Trim()
    if ($LASTEXITCODE -eq 0) {
        if ($out -match '(?i)\bfree\b') { return "free" }
        if ($out -match '(?i)lock\s+(\d+)') { return "lock " + $Matches[1] }
    }
    return ""
}

function Get-FixedToUserRotationState {
    $out = ((& $Adb -s $Serial shell wm fixed-to-user-rotation 2>&1) -join "`n").Trim()
    if ($LASTEXITCODE -eq 0 -and $out -match '(?i)\benabled\b' -and $out -notmatch '(?i)\bdefault\b') { return "enabled" }
    return "default"
}

function Invoke-RestoreStep([string]$label, [scriptblock]$action) {
    try {
        & $action
        if ($LASTEXITCODE -ne 0) { $script:restoreFailures.Add("$label (exit $LASTEXITCODE)") }
    } catch {
        $script:restoreFailures.Add("$label ($($_.Exception.Message))")
    }
}

$originalFont = Get-SettingValue "system" "font_scale"
$originalRotation = Get-SettingValue "system" "user_rotation"
$originalAccelerometer = Get-SettingValue "system" "accelerometer_rotation"
$originalWmSize = Get-WmOriginal "size"
$originalWmDensity = Get-WmOriginal "density"
$originalNightMode = Get-OriginalNightMode
$originalWmUserRotation = Get-WmUserRotationState
if ([string]::IsNullOrWhiteSpace($originalWmUserRotation)) {
    if ($originalAccelerometer -eq "1") { $originalWmUserRotation = "free" }
    elseif ($originalRotation -match '^\d+$') { $originalWmUserRotation = "lock " + $originalRotation }
    else { $originalWmUserRotation = "free" }
}
$originalFixedToUser = Get-FixedToUserRotationState

$manifest = @()
$bodyError = $null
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
            $size = Capture-Screen $file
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
} catch {
    $bodyError = $_
} finally {
    Invoke-RestoreStep "wm size" { Restore-WmOriginal "size" $originalWmSize }
    Invoke-RestoreStep "wm density" { Restore-WmOriginal "density" $originalWmDensity }
    Invoke-RestoreStep "night mode" { & $Adb -s $Serial shell cmd uimode night $originalNightMode | Out-Null }
    Invoke-RestoreStep "font_scale" { Set-SettingValue "system" "font_scale" $originalFont }
    Invoke-RestoreStep "wm fixed-to-user-rotation" { & $Adb -s $Serial shell wm fixed-to-user-rotation $originalFixedToUser | Out-Null }
    Invoke-RestoreStep "wm user-rotation" {
        $parts = @($originalWmUserRotation -split '\s+' | Where-Object { $_ -ne '' })
        & $Adb -s $Serial shell wm user-rotation @parts | Out-Null
    }
    Invoke-RestoreStep "user_rotation" { Set-SettingValue "system" "user_rotation" $originalRotation }
    Invoke-RestoreStep "accelerometer_rotation" { Set-SettingValue "system" "accelerometer_rotation" $originalAccelerometer }
}
if ($null -ne $bodyError) {
    if ($script:restoreFailures.Count -gt 0) {
        Write-Output ("RESTORE FAILURES: " + ($script:restoreFailures -join "; "))
    }
    throw $bodyError
}
if ($script:restoreFailures.Count -gt 0) {
    throw ("failed to restore original device settings: " + ($script:restoreFailures -join "; "))
}

$manifest | ConvertTo-Json -Depth 3 | Set-Content -Encoding UTF8 (Join-Path $OutDir "manifest.json")
Write-Output "captures: $($manifest.Count) in $OutDir"
