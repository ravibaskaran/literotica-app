# Safe, repeatable LitApp QA status runner.
# Default mode is host-only and credential-free. Device modes require -ApproveDevice
# and never read UI text, capture screenshots/XML/logs, type credentials, inspect
# cookies, change settings/network or reuse private responses. Cases that need
# interactive UI inspection are recorded OPEN until a safe approved black-box runner exists.
#
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1 -Mode guest-device -ApproveDevice
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1 -Mode resume-signed-in -ApproveDevice
#
# Ledger: .cache/qa/status.json (allowlisted build identity, scenario ids and outcome codes only).

param(
    [ValidateSet("host", "guest-device", "resume-signed-in")]
    [string]$Mode = "host",
    [switch]$ApproveDevice,
    [string]$ApkPath = "",
    [string]$Serial = "KRTCNJXCR4JZ55OV"
)

$ErrorActionPreference = "Continue"
$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $repoRoot
$cacheRoot = Join-Path $repoRoot ".cache"
$qaDir = Join-Path $cacheRoot "qa"
New-Item -ItemType Directory -Force -Path $qaDir | Out-Null
$adb = "C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk\platform-tools\adb.exe"
$statusPath = Join-Path $qaDir "status.json"
$allowedCodes = @("PASS", "FAIL", "OPEN", "WAITING_FOR_DEVICE", "WAITING_FOR_OWNER", "SKIPPED")

function Get-Stamp { (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ") }

function Get-LatestSignedApk {
    $dir = Join-Path $cacheRoot "release"
    $files = Get-ChildItem -LiteralPath $dir -Filter "litapp-*-arm64-v8a-signed.apk" -ErrorAction SilentlyContinue
    if ($null -eq $files -or $files.Count -eq 0) { return $null }
    $ranked = foreach ($file in $files) {
        if ($file.Name -match '^litapp-(\d+)\.(\d+)\.(\d+)-arm64-v8a-signed\.apk$') {
            [pscustomobject]@{
                File = $file
                Version = [version]("{0}.{1}.{2}" -f $Matches[1], $Matches[2], $Matches[3])
            }
        }
    }
    return ($ranked | Sort-Object Version -Descending | Select-Object -First 1).File
}

function Get-ExpectedApk([string]$path) {
    if ($path -ne "") {
        if (-not (Test-Path -LiteralPath $path)) { throw "APK not found: $path" }
        return (Get-Item -LiteralPath $path)
    }
    $latest = Get-LatestSignedApk
    if ($null -eq $latest) { throw "No signed APK found under .cache/release" }
    return $latest
}

function Invoke-Adb([string[]]$arguments) {
    $out = & $adb -s $Serial @arguments 2>&1
    if ($LASTEXITCODE -ne 0) { throw "adb failed: $($arguments -join ' ')" }
    return ($out -join "`n")
}

function Read-InstalledIdentity {
    $dump = Invoke-Adb @("shell", "dumpsys", "package", "com.litapp")
    $versionCode = "0"; $versionName = ""; $firstInstall = ""
    if ($dump -match 'versionCode=(\d+)') { $versionCode = $Matches[1] }
    if ($dump -match 'versionName=([^\s]+)') { $versionName = $Matches[1] }
    if ($dump -match 'firstInstallTime=([^\r\n]+)') { $firstInstall = $Matches[1].Trim() }
    $pathOut = Invoke-Adb @("shell", "pm", "path", "com.litapp")
    $apkRemote = (($pathOut -split "`n") | Where-Object { $_ -match '^package:' } | Select-Object -First 1)
    if ($null -eq $apkRemote) { throw "Installed APK path unavailable" }
    $apkRemote = $apkRemote.Trim().Substring(8)
    $tempApk = Join-Path $qaDir "installed-base.apk"
    try {
        Invoke-Adb @("pull", $apkRemote, $tempApk) | Out-Null
        $installedDigest = (Get-FileHash -LiteralPath $tempApk -Algorithm SHA256).Hash.ToLowerInvariant()
    } finally {
        if (Test-Path -LiteralPath $tempApk) { Remove-Item -LiteralPath $tempApk -Force -ErrorAction SilentlyContinue }
    }
    return [pscustomobject]@{
        VersionCode = [int]$versionCode
        VersionName = $versionName
        FirstInstallTime = $firstInstall
        InstalledDigest = $installedDigest
    }
}

function Write-Ledger([string]$buildDigest, [string]$versionCode, [string]$versionName, [string]$mode, $scenarios) {
    $safeScenarios = foreach ($item in $scenarios) {
        $code = [string]$item.Code
        if ($allowedCodes -notcontains $code) { $code = "FAIL" }
        [pscustomobject]@{ id = [string]$item.Id; code = $code }
    }
    $ledger = [pscustomobject]@{
        schema = 1
        updatedUtc = Get-Stamp
        buildSha256 = $buildDigest
        versionCode = $versionCode
        versionName = $versionName
        mode = $mode
        scenarios = @($safeScenarios)
    }
    try {
        $json = $ledger | ConvertTo-Json -Depth 5
        Set-Content -LiteralPath $statusPath -Value $json -Encoding UTF8 -ErrorAction Stop
        $safeMode = ($mode -replace '[^A-Za-z0-9_-]', '_')
        $historyPath = Join-Path $qaDir ("status-{0}.json" -f $safeMode)
        Set-Content -LiteralPath $historyPath -Value $json -Encoding UTF8 -ErrorAction Stop
        $parsed = Get-Content -LiteralPath $statusPath -Raw -Encoding UTF8 | ConvertFrom-Json
        return ($parsed.schema -eq 1)
    } catch {
        return $false
    }
}

$scenarios = New-Object System.Collections.Generic.List[object]
function Add-Scenario([string]$id, [string]$code) {
    $scenarios.Add([pscustomobject]@{ Id = $id; Code = $code })
}

if ($Mode -eq "host") {
    $apk = $null
    try { $apk = Get-ExpectedApk $ApkPath } catch { Write-Output "HOST NOTE: $($_.Exception.Message)" }
    $digest = if ($apk) { (Get-FileHash -LiteralPath $apk.FullName -Algorithm SHA256).Hash.ToLowerInvariant() } else { "" }
    & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "test_host.ps1")
    $hostExit = $LASTEXITCODE
    Add-Scenario "HOST_CREDENTIAL_FREE_TESTS" $(if ($hostExit -eq 0) { "PASS" } else { "FAIL" })
    Add-Scenario "DEVICE_INTERACTIVE_SCENARIOS" "OPEN"
    $ledgerOk = Write-Ledger $digest "" "" "host" $scenarios
    Write-Output "QA LEDGER: $statusPath"
    if ($hostExit -eq 0 -and $ledgerOk) { Write-Output "QA: HOST PASS"; exit 0 }
    if ($hostExit -eq 0 -and -not $ledgerOk) { Write-Output "QA: LEDGER WRITE FAILED"; exit 1 }
    Write-Output "QA: HOST FAIL"
    exit $hostExit
}

if (-not $ApproveDevice) {
    Write-Output "REFUSED: device mode requires explicit -ApproveDevice"
    exit 2
}
if (-not (Test-Path -LiteralPath $adb)) {
    Write-Output "WAITING_FOR_DEVICE: adb not found"
    Add-Scenario "DEVICE_CONNECTION" "WAITING_FOR_DEVICE"
    $null = Write-Ledger "" "" "" $Mode $scenarios
    exit 3
}

$deviceList = (& $adb devices 2>&1) -join "`n"
$connected = ($deviceList -split "`n") | Where-Object { $_ -match ("^" + [regex]::Escape($Serial) + "\s+device$") }
if (-not $connected) {
    Write-Output "WAITING_FOR_DEVICE: $Serial not in device state"
    Add-Scenario "DEVICE_CONNECTION" "WAITING_FOR_DEVICE"
    $null = Write-Ledger "" "" "" $Mode $scenarios
    exit 3
}
Add-Scenario "DEVICE_CONNECTION" "PASS"

$expectedApk = Get-ExpectedApk $ApkPath
$expectedDigest = (Get-FileHash -LiteralPath $expectedApk.FullName -Algorithm SHA256).Hash.ToLowerInvariant()
try {
    $installed = Read-InstalledIdentity
} catch {
    Write-Output "WAITING_FOR_DEVICE: could not read installed package identity"
    Add-Scenario "INSTALLED_IDENTITY" "WAITING_FOR_DEVICE"
    $null = Write-Ledger $expectedDigest "" "" $Mode $scenarios
    exit 3
}
$digestMatches = ($installed.InstalledDigest -eq $expectedDigest)
Add-Scenario "INSTALLED_DIGEST_MATCH" $(if ($digestMatches) { "PASS" } else { "FAIL" })
Write-Output ("Installed: versionCode={0} versionName={1} digestMatch={2} firstInstallTimePreservedField={3}" -f $installed.VersionCode, $installed.VersionName, $digestMatches, [bool]$installed.FirstInstallTime)
if (-not $digestMatches) {
    $null = Write-Ledger $expectedDigest ([string]$installed.VersionCode) $installed.VersionName $Mode $scenarios
    Write-Output "QA: INSTALLED DIGEST MISMATCH"
    exit 1
}

if ($Mode -eq "guest-device") {
    # Safe launch only; no UI text is read or captured.
    & $adb -s $Serial shell am start -n com.litapp/.MainActivity *> $null
    Start-Sleep -Seconds 2
    $pidOut = (& $adb -s $Serial shell pidof com.litapp 2>&1) -join ""
    $alive = ($LASTEXITCODE -eq 0 -and $pidOut.Trim() -ne "")
    $focusOut = (& $adb -s $Serial shell dumpsys window 2>&1) -join "`n"
    $foreground = ($focusOut -match 'mCurrentFocus=.*com\.litapp/com\.litapp\.MainActivity')
    Add-Scenario "APP_LAUNCH_PROCESS_ALIVE" $(if ($alive) { "PASS" } else { "FAIL" })
    Add-Scenario "APP_LAUNCH_ACTIVITY_FOREGROUND" $(if ($foreground) { "PASS" } else { "FAIL" })
    Add-Scenario "GUEST_ACCOUNT_COPY_UI" "OPEN"
    Add-Scenario "LIBRARY_PRIVACY_COPY_UI" "OPEN"
    Add-Scenario "GUEST_COLD_START_STATE" "OPEN"
    $null = Write-Ledger $expectedDigest ([string]$installed.VersionCode) $installed.VersionName $Mode $scenarios
    Write-Output "QA: guest-device status recorded; interactive UI cases remain OPEN (no safe UI automation attached)"
    if ($alive -and $foreground) { exit 0 } else { exit 1 }
}

# resume-signed-in: do not start, restart or inspect the UI; only confirm the exact
# artifact/process and record owner-only cases OPEN.
$pidOut = (& $adb -s $Serial shell pidof com.litapp 2>&1) -join ""
$alive = ($LASTEXITCODE -eq 0 -and $pidOut.Trim() -ne "")
Add-Scenario "SIGNED_IN_PROCESS_PRESENT" $(if ($alive) { "PASS" } else { "WAITING_FOR_OWNER" })
foreach ($id in @(
    "COLLECTIONS_FAVORITE_STORIES_NATIVE",
    "COLLECTIONS_READ_LATER_NATIVE",
    "COLLECTIONS_CUSTOM_A_NATIVE",
    "COLLECTIONS_CUSTOM_B_NATIVE",
    "COLLECTIONS_READER_OPEN_BACK_CONTEXT",
    "COLLECTIONS_SEARCH_SORT_PAGING",
    "COLLECTIONS_SIGN_OUT_ISOLATION",
    "COLLECTIONS_WEBSITE_ONLY_BOUNDARIES",
    "DETAILS_CHECK_NO_AUTO_DOWNLOAD",
    "DETAILS_MANUAL_VERIFY_THEN_CHECK",
    "READER_RD01_RD02_QA01",
    "LISTEN_LOCAL_AUDIBLE_AND_CONTROLS",
    "DL02_SINGLE_PAGE_OFFLINE_LIFECYCLE",
    "SIGNED_IN_PROCESS_DEATH_RELOGIN"
)) {
    Add-Scenario $id "OPEN"
}
$null = Write-Ledger $expectedDigest ([string]$installed.VersionCode) $installed.VersionName $Mode $scenarios
Write-Output "QA: resume-signed-in status recorded; interactive read/UI checks remain OPEN (owner-only, no safe UI automation attached)"
if ($alive) { exit 0 } else { exit 4 }
