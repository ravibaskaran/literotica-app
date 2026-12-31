# Safe, repeatable LitApp QA status runner.
#
# Default mode is host-only and credential-free. It launches tools/test_host.ps1 through
# an absolute, validated shell executable (never bare PATH lookup), captures the real
# child exit code immediately and writes an allowlisted ledger to .cache/qa/.
# Device modes require -ApproveDevice and never read UI text, capture screenshots/XML/logs,
# type credentials, inspect cookies, change settings/network or reuse private responses.
# An alive process is not proof of a signed-in user: acceptance cases remain OPEN unless
# observed and recorded separately.
#
# Supported shells: Windows PowerShell 5.1 (powershell.exe) or PowerShell 7 (pwsh.exe).
#
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1 -Mode guest-device -ApproveDevice
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1 -Mode resume-signed-in -ApproveDevice
#
# Ledger: .cache/qa/status.json (latest), .cache/qa/status-<mode>.json, .cache/qa/history.jsonl.
# Exit codes: 0 = requested preflight/check passed; 1 = failure (tool, validation, ledger, digest);
#             2 = partial host run (skip/filter) or refused device mode;
#             3 = waiting for device; 4 = device preflight waiting for owner/session.

param(
    [ValidateSet("host", "guest-device", "resume-signed-in")]
    [string]$Mode = "host",
    [switch]$ApproveDevice,
    [string]$ApkPath = "",
    [string]$Serial = "KRTCNJXCR4JZ55OV",
    [string]$ShellPath = "",
    [string]$CargoPath = "",
    [string]$GradlePath = "",
    [string]$AdbPath = "",
    [string]$QaDir = "",
    [string]$RepoRoot = ""
)

$ErrorActionPreference = "Continue"
$scriptDir = $PSScriptRoot
if (-not $scriptDir) { $scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path }
$repoRoot = if ($RepoRoot -ne "") { $RepoRoot } else { Split-Path -Parent $scriptDir }
$cacheRoot = Join-Path $repoRoot ".cache"
$qaDir = if ($QaDir -ne "") { $QaDir } else { Join-Path $cacheRoot "qa" }
$statusPath = Join-Path $qaDir "status.json"
$historyPath = Join-Path $qaDir "history.jsonl"
$allowedCodes = @("PASS", "FAIL", "OPEN", "PARTIAL", "WAITING_FOR_DEVICE", "WAITING_FOR_OWNER", "SKIPPED")
$scenarios = New-Object System.Collections.Generic.List[object]

function Get-Stamp { (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ") }

function Initialize-QaDir {
    try { New-Item -ItemType Directory -Force -Path $qaDir -ErrorAction Stop | Out-Null } catch { return $false }
    return (Test-Path -LiteralPath $qaDir -PathType Container)
}

function Add-Scenario([string]$id, [string]$code) {
    if ($allowedCodes -notcontains $code) { $code = "FAIL" }
    $scenarios.Add([pscustomobject]@{ Id = $id; Code = $code })
}

function Resolve-FirstFile([string]$explicit, [string[]]$candidates) {
    $list = @()
    if ($explicit -ne "") { $list += $explicit } else { $list += $candidates }
    foreach ($candidate in $list) {
        if ($candidate -and (Test-Path -LiteralPath $candidate -PathType Leaf)) {
            return (Resolve-Path -LiteralPath $candidate).Path
        }
    }
    return ""
}

function Get-HostShell {
    if ($ShellPath -ne "") { return (Resolve-FirstFile $ShellPath @()) }
    if ($env:LITAPP_QA_SHELL) { return (Resolve-FirstFile $env:LITAPP_QA_SHELL @()) }
    $candidates = @()
    try {
        $proc = [System.Diagnostics.Process]::GetCurrentProcess().MainModule.FileName
        if ($proc -and ($proc -match '(?i)(pwsh|powershell)\.exe$')) { $candidates += $proc }
    } catch { }
    $candidates += "C:\Program Files\PowerShell\7\pwsh.exe"
    if ($env:SystemRoot) { $candidates += (Join-Path $env:SystemRoot "System32\WindowsPowerShell\v1.0\powershell.exe") }
    foreach ($c in $candidates) {
        if ($c -and (Test-Path -LiteralPath $c -PathType Leaf)) { return (Resolve-Path -LiteralPath $c).Path }
    }
    return ""
}

function Get-GitCommit {
    $gitCandidates = @("C:\Program Files\Git\cmd\git.exe")
    if ($env:ProgramFiles) { $gitCandidates += (Join-Path $env:ProgramFiles "Git\cmd\git.exe") }
    $git = Resolve-FirstFile "" $gitCandidates
    if ($git -eq "") { return "" }
    $global:LASTEXITCODE = $null
    try {
        $out = & $git -C $repoRoot rev-parse HEAD 2>$null
        if ($LASTEXITCODE -eq 0 -and $out) { return ("$out".Trim()) }
    } catch { }
    return ""
}

function Write-Ledger([string]$mode, [string]$testTarget, [string]$installedSha, [string]$installedVersionCode, [string]$installedVersionName, [int]$runExit) {
    try {
        $safeScenarios = foreach ($item in $scenarios) {
            $code = [string]$item.Code
            if ($allowedCodes -notcontains $code) { $code = "FAIL" }
            [pscustomobject]@{ id = [string]$item.Id; code = $code }
        }
        $ledger = [pscustomobject]@{
            schema = 2
            updatedUtc = Get-Stamp
            mode = [string]$mode
            testTarget = [string]$testTarget
            sourceCommit = Get-GitCommit
            installedApkSha256 = [string]$installedSha
            installedVersionCode = [string]$installedVersionCode
            installedVersionName = [string]$installedVersionName
            exitCode = [int]$runExit
            scenarios = @($safeScenarios)
        }
        $json = $ledger | ConvertTo-Json -Depth 6
        Set-Content -LiteralPath $statusPath -Value $json -Encoding UTF8 -ErrorAction Stop
        $safeMode = ($mode -replace '[^A-Za-z0-9_-]', '_')
        Set-Content -LiteralPath (Join-Path $qaDir ("status-{0}.json" -f $safeMode)) -Value $json -Encoding UTF8 -ErrorAction Stop
        $line = ($ledger | ConvertTo-Json -Depth 6 -Compress)
        Add-Content -LiteralPath $historyPath -Value $line -Encoding UTF8 -ErrorAction Stop
        $parsed = Get-Content -LiteralPath $statusPath -Raw -Encoding UTF8 -ErrorAction Stop | ConvertFrom-Json -ErrorAction Stop
        if ($null -eq $parsed -or $parsed.schema -ne 2) { return $false }
        if ([string]$parsed.mode -ne [string]$mode) { return $false }
        if ([int]$parsed.exitCode -ne [int]$runExit) { return $false }
        return ($parsed.scenarios.Count -eq $scenarios.Count)
    } catch {
        return $false
    }
}

function Complete-Run([int]$exitCode, [string]$testTarget, [string]$installedSha, [string]$installedVersionCode, [string]$installedVersionName, [string]$message) {
    $ledgerOk = Write-Ledger $Mode $testTarget $installedSha $installedVersionCode $installedVersionName $exitCode
    if (-not $ledgerOk) {
        Write-Output "QA: LEDGER WRITE FAILED"
        exit 1
    }
    if ($message -ne "") { Write-Output $message }
    exit $exitCode
}

function Get-LatestSignedApk {
    $dir = Join-Path $cacheRoot "release"
    $files = @(Get-ChildItem -LiteralPath $dir -Filter "litapp-*-arm64-v8a-signed.apk" -ErrorAction SilentlyContinue)
    if ($files.Count -eq 0) { return $null }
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
        if (-not (Test-Path -LiteralPath $path -PathType Leaf)) { return $null }
        return (Get-Item -LiteralPath $path)
    }
    return (Get-LatestSignedApk)
}

# ---------- Host mode: source tests via absolute shell ----------
if ($Mode -eq "host") {
    if (-not (Initialize-QaDir)) { Write-Output "QA: HOST FAIL - QA dir unavailable"; exit 1 }
    $shell = Get-HostShell
    if ($shell -eq "") {
        Add-Scenario "HOST_SHELL_AVAILABLE" "FAIL"
        Add-Scenario "SOURCE_HOST_TESTS" "FAIL"
        Add-Scenario "DEVICE_INTERACTIVE_SCENARIOS" "OPEN"
        Complete-Run 1 "source" "" "" "" "QA: HOST FAIL - no supported absolute shell executable found"
    }
    Add-Scenario "HOST_SHELL_AVAILABLE" "PASS"
    $hostScript = Join-Path $scriptDir "test_host.ps1"
    if (-not (Test-Path -LiteralPath $hostScript -PathType Leaf)) {
        Add-Scenario "SOURCE_HOST_TESTS" "FAIL"
        Add-Scenario "DEVICE_INTERACTIVE_SCENARIOS" "OPEN"
        Complete-Run 1 "source" "" "" "" "QA: HOST FAIL - test_host.ps1 missing"
    }
    $argList = @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $hostScript, "-RepoRoot", $repoRoot)
    if ($CargoPath -ne "") { $argList += @("-CargoPath", $CargoPath) }
    if ($GradlePath -ne "") { $argList += @("-GradlePath", $GradlePath) }
    $hostQaDir = Join-Path $qaDir "host"
    try { New-Item -ItemType Directory -Force -Path $hostQaDir -ErrorAction Stop | Out-Null } catch { }
    $argList += @("-QaDir", $hostQaDir)

    $global:LASTEXITCODE = $null
    $out = @()
    try {
        $out = & $shell @argList 2>&1 | ForEach-Object { "$_" }
        $hostExit = $LASTEXITCODE
    } catch {
        $out = @($out) + @("launch error: $($_.Exception.Message)")
        $hostExit = $null
    }
    try { [IO.File]::WriteAllText((Join-Path $qaDir "host-wrapper.log"), (($out -join "`r`n") + "`r`n"), (New-Object System.Text.UTF8Encoding($false))) } catch { }
    $out | ForEach-Object { Write-Output $_ }

    if ($null -eq $hostExit) {
        Add-Scenario "SOURCE_HOST_TESTS" "FAIL"
        Add-Scenario "DEVICE_INTERACTIVE_SCENARIOS" "OPEN"
        Complete-Run 1 "source" "" "" "" "QA: HOST FAIL - host test child did not produce an exit code"
    }
    switch ([int]$hostExit) {
        0 { $code = "PASS"; $runExit = 0; $summary = "QA: HOST PASS (source tests only; not APK acceptance)" }
        2 { $code = "PARTIAL"; $runExit = 2; $summary = "QA: HOST PARTIAL PASS (source tests; skip/filter - not full coverage)" }
        default { $code = "FAIL"; $runExit = 1; $summary = "QA: HOST FAIL (source tests exit $hostExit)" }
    }
    Add-Scenario "SOURCE_HOST_TESTS" $code
    Add-Scenario "DEVICE_INTERACTIVE_SCENARIOS" "OPEN"
    Complete-Run $runExit "source" "" "" "" $summary
}

# ---------- Device modes ----------
if (-not $ApproveDevice) {
    Write-Output "REFUSED: device mode requires explicit -ApproveDevice"
    exit 2
}
if (-not (Initialize-QaDir)) { Write-Output "QA: device run failed - QA dir unavailable"; exit 1 }

$adb = Resolve-FirstFile $AdbPath @("C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk\platform-tools\adb.exe")
if ($adb -eq "") {
    Add-Scenario "DEVICE_CONNECTION" "WAITING_FOR_DEVICE"
    Complete-Run 3 "installedApp" "" "" "" "WAITING_FOR_DEVICE: adb not found"
}

function Invoke-AdbRaw([string[]]$arguments) {
    $global:LASTEXITCODE = $null
    $out = & $adb -s $Serial @arguments 2>&1 | ForEach-Object { "$_" }
    $code = $LASTEXITCODE
    return [pscustomobject]@{ ExitCode = $code; Output = @($out) }
}

$devices = Invoke-AdbRaw @("devices")
if ($null -eq $devices.ExitCode -or $devices.ExitCode -ne 0) {
    Add-Scenario "DEVICE_CONNECTION" "WAITING_FOR_DEVICE"
    Complete-Run 3 "installedApp" "" "" "" "WAITING_FOR_DEVICE: adb devices failed"
}
$connected = ($devices.Output -join "`n") -split "`n" | Where-Object { $_ -match ("^" + [regex]::Escape($Serial) + "\s+device$") }
if (-not $connected) {
    Add-Scenario "DEVICE_CONNECTION" "WAITING_FOR_DEVICE"
    Complete-Run 3 "installedApp" "" "" "" "WAITING_FOR_DEVICE: $Serial not in device state"
}
Add-Scenario "DEVICE_CONNECTION" "PASS"

$expectedApk = Get-ExpectedApk $ApkPath
if ($null -eq $expectedApk) {
    Add-Scenario "EXPECTED_APK_PRESENT" "FAIL"
    Complete-Run 1 "installedApp" "" "" "" "QA: EXPECTED APK NOT FOUND"
}
$expectedDigest = (Get-FileHash -LiteralPath $expectedApk.FullName -Algorithm SHA256).Hash.ToLowerInvariant()

$dump = Invoke-AdbRaw @("shell", "dumpsys", "package", "com.litapp")
$installedPackage = ""; $versionCode = ""; $versionName = ""; $firstInstall = ""
if ($null -ne $dump.ExitCode -and $dump.ExitCode -eq 0) {
    $dumpText = $dump.Output -join "`n"
    $packageBlock = ""
    if ($dumpText -match '(?ms)^\s*Package \[([^\]]+)\][^\r\n]*\r?\n(.*?)(?=^\s*Package \[|\z)') {
        $installedPackage = $Matches[1].Trim()
        $packageBlock = $Matches[2]
    }
    if (-not [string]::IsNullOrEmpty($packageBlock)) {
        if ($packageBlock -match '(?m)\bversionCode=(\d+)') { $versionCode = $Matches[1] }
        if ($packageBlock -match '(?m)\bversionName=([^\s]+)') { $versionName = $Matches[1] }
        if ($packageBlock -match 'firstInstallTime=([^\r\n]+)') { $firstInstall = $Matches[1].Trim() }
    }
}
$parsedVersionCode = 0
$metadataValid = ($null -ne $dump.ExitCode -and $dump.ExitCode -eq 0 -and
    $installedPackage -ceq "com.litapp" -and
    [int]::TryParse($versionCode, [ref]$parsedVersionCode) -and $parsedVersionCode -gt 0 -and
    -not [string]::IsNullOrWhiteSpace($versionName))
if (-not $metadataValid) {
    Add-Scenario "INSTALLED_IDENTITY" "FAIL"
    Complete-Run 1 "installedApp" "" "" "" "QA: FAIL - installed package metadata unavailable or invalid (expected com.litapp with versionCode/versionName)"
}
$pathOut = Invoke-AdbRaw @("shell", "pm", "path", "com.litapp")
$apkRemote = ($pathOut.Output | Where-Object { $_ -match '^package:' } | Select-Object -First 1)
if ($null -eq $apkRemote -or [string]::IsNullOrWhiteSpace($apkRemote)) {
    Add-Scenario "INSTALLED_IDENTITY" "WAITING_FOR_DEVICE"
    Complete-Run 3 "installedApp" "" "" "" "WAITING_FOR_DEVICE: installed package identity unavailable"
}
$apkRemote = "$apkRemote".Trim().Substring(8)
$tempApk = Join-Path $qaDir "installed-base.apk"
$installedDigest = ""
try {
    $pull = Invoke-AdbRaw @("pull", $apkRemote, $tempApk)
    if ($null -ne $pull.ExitCode -and $pull.ExitCode -eq 0 -and (Test-Path -LiteralPath $tempApk -PathType Leaf)) {
        $installedDigest = (Get-FileHash -LiteralPath $tempApk -Algorithm SHA256).Hash.ToLowerInvariant()
    }
} finally {
    if (Test-Path -LiteralPath $tempApk -PathType Leaf) { Remove-Item -LiteralPath $tempApk -Force -ErrorAction SilentlyContinue }
}
if ($installedDigest -eq "") {
    Add-Scenario "INSTALLED_IDENTITY" "WAITING_FOR_DEVICE"
    Complete-Run 3 "installedApp" "" $versionCode $versionName "WAITING_FOR_DEVICE: could not hash installed base.apk"
}
Add-Scenario "INSTALLED_IDENTITY" "PASS"
$digestMatches = ($installedDigest -eq $expectedDigest)
Add-Scenario "INSTALLED_DIGEST_MATCH" $(if ($digestMatches) { "PASS" } else { "FAIL" })
Write-Output ("Installed: versionCode={0} versionName={1} digestMatch={2} firstInstallTimePresent={3}" -f $versionCode, $versionName, $digestMatches, [bool]$firstInstall)
if (-not $digestMatches) {
    Complete-Run 1 "installedApp" $installedDigest $versionCode $versionName "QA: INSTALLED DIGEST MISMATCH"
}

if ($Mode -eq "guest-device") {
    # Launch/preflight only. No UI text is read, captured or logged.
    $launch = Invoke-AdbRaw @("shell", "am", "start", "-n", "com.litapp/.MainActivity")
    Start-Sleep -Seconds 2
    $pidOut = Invoke-AdbRaw @("shell", "pidof", "com.litapp")
    $alive = ($null -ne $pidOut.ExitCode -and $pidOut.ExitCode -eq 0 -and (($pidOut.Output -join "").Trim() -ne ""))
    $focusOut = Invoke-AdbRaw @("shell", "dumpsys", "window")
    $focusText = if ($null -ne $focusOut.Output) { $focusOut.Output -join "`n" } else { "" }
    $foreground = ($null -ne $focusOut.ExitCode -and $focusOut.ExitCode -eq 0 -and $focusText -match 'mCurrentFocus=.*com\.litapp/com\.litapp\.MainActivity')
    Add-Scenario "DEVICE_APK_PREFLIGHT" "PASS"
    Add-Scenario "APP_LAUNCH_PROCESS_ALIVE" $(if ($alive) { "PASS" } else { "FAIL" })
    Add-Scenario "APP_LAUNCH_ACTIVITY_FOREGROUND" $(if ($foreground) { "PASS" } else { "FAIL" })
    Add-Scenario "GUEST_ACCOUNT_COPY_UI" "OPEN"
    Add-Scenario "LIBRARY_PRIVACY_COPY_UI" "OPEN"
    Add-Scenario "GUEST_COLD_START_STATE" "OPEN"
    $ok = ($alive -and $foreground -and $null -ne $launch.ExitCode -and $launch.ExitCode -eq 0)
    $code = if ($ok) { 0 } else { 1 }
    Complete-Run $code "installedApp" $installedDigest $versionCode $versionName "QA: guest-device preflight $(if ($ok) { 'completed' } else { 'failed' }); acceptance UI cases remain OPEN (no safe UI automation attached)"
}

# resume-signed-in: do not start, stop or inspect the UI; process presence is not proof of a signed-in user.
$pidOut = Invoke-AdbRaw @("shell", "pidof", "com.litapp")
$alive = ($null -ne $pidOut.ExitCode -and $pidOut.ExitCode -eq 0 -and (($pidOut.Output -join "").Trim() -ne ""))
Add-Scenario "DEVICE_APK_PREFLIGHT" "PASS"
Add-Scenario "APP_PROCESS_PRESENT" $(if ($alive) { "PASS" } else { "WAITING_FOR_OWNER" })
Add-Scenario "SIGNED_IN_SESSION_CONFIRMED" "OPEN"
foreach ($id in @(
    "ACTIVITY_CURRENT_ARCHIVE_STATE",
    "COLLECTIONS_CUSTOM_A_NATIVE",
    "COLLECTIONS_CUSTOM_B_NATIVE",
    "COLLECTIONS_READER_OPEN_BACK_CONTEXT",
    "COLLECTIONS_SEARCH_SORT_PAGING",
    "COLLECTIONS_PARTIAL_FAILED_RESTRICTED_STATES",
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
$code = if ($alive) { 0 } else { 4 }
Complete-Run $code "installedApp" $installedDigest $versionCode $versionName "QA: resume-signed-in preflight recorded (process presence only, not signed-in confirmation); interactive checks remain OPEN"
