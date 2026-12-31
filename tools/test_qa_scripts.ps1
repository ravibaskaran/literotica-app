# Deterministic negative/positive checks for tools/test_host.ps1, tools/qa_runner.ps1,
# tools/sign_release.ps1 and tools/release_preflight.ps1 (stub tools only).
# All scratch files live under project-local .cache\qa-selftest\<timestamp>\ and are
# removed at the end. Nothing here touches credentials, cookies, network services,
# real signing keys, or app state.
#
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\test_qa_scripts.ps1
#   pwsh -NoProfile -File .\tools\test_qa_scripts.ps1

param(
    [string]$Only = ""
)

$ErrorActionPreference = "Continue"
$repo = Split-Path -Parent $PSScriptRoot
$qaRunner = Join-Path $PSScriptRoot "qa_runner.ps1"
$testHost = Join-Path $PSScriptRoot "test_host.ps1"
$winPs = Join-Path $env:SystemRoot "System32\WindowsPowerShell\v1.0\powershell.exe"
$stamp = (Get-Date -Format "yyyyMMdd-HHmmss-fff") + "-" + $PID
$root = Join-Path $repo ".cache\qa-selftest\$stamp"
New-Item -ItemType Directory -Force -Path $root | Out-Null
$script:results = New-Object System.Collections.Generic.List[object]
$script:selectedCases = 0
$script:knownCases = New-Object System.Collections.Generic.List[string]

function Invoke-Child([string]$exe, [string[]]$arguments) {
    $global:LASTEXITCODE = $null
    $out = & $exe @arguments 2>&1 | ForEach-Object { "$_" }
    $code = $LASTEXITCODE
    return [pscustomobject]@{ Exit = $code; Output = ($out -join "`n") }
}

function Read-Ledger([string]$qa) {
    $p = Join-Path $qa "status.json"
    if (-not (Test-Path -LiteralPath $p -PathType Leaf)) { return $null }
    try { return (Get-Content -LiteralPath $p -Raw -Encoding UTF8 | ConvertFrom-Json) } catch { return $null }
}

function Get-Scenario($ledger, [string]$id) {
    if ($null -eq $ledger) { return "" }
    $hit = @($ledger.scenarios | Where-Object { $_.id -eq $id })
    if ($hit.Count -eq 0) { return "" }
    return [string]$hit[0].code
}

function New-CaseDir([string]$name) {
    $d = Join-Path $root $name
    New-Item -ItemType Directory -Force -Path $d | Out-Null
    return $d
}

function New-FakeRepo([string]$caseDir) {
    $r = Join-Path $caseDir "repo"
    New-Item -ItemType Directory -Force -Path (Join-Path $r "gradle\wrapper") | Out-Null
    New-Item -ItemType Directory -Force -Path (Join-Path $r "android\app\build\test-results\testDebugUnitTest") | Out-Null
    Set-Content -LiteralPath (Join-Path $r "gradle\wrapper\gradle-wrapper.jar") -Value "stub" -Encoding ASCII
    Set-Content -LiteralPath (Join-Path $r "Cargo.toml") -Value "[workspace]`nmembers = []" -Encoding ASCII
    return $r
}

function New-StubCmd([string]$path, [string[]]$lines) {
    Set-Content -LiteralPath $path -Value (@("@echo off") + $lines) -Encoding ASCII
}

function Invoke-ChildEnv([string]$exe, [string[]]$arguments, [hashtable]$envVars) {
    $previous = @{}
    foreach ($key in $envVars.Keys) {
        $previous[$key] = [Environment]::GetEnvironmentVariable($key, "Process")
        [Environment]::SetEnvironmentVariable($key, [string]$envVars[$key], "Process")
    }
    try {
        return (Invoke-Child $exe $arguments)
    } finally {
        foreach ($key in $envVars.Keys) {
            [Environment]::SetEnvironmentVariable($key, $previous[$key], "Process")
        }
    }
}

function Get-FileSha256([string]$path) {
    return (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash
}

function Get-BytesSha256([byte[]]$bytes) {
    $sha = [Security.Cryptography.SHA256]::Create()
    try { return ([BitConverter]::ToString($sha.ComputeHash($bytes))).Replace("-", "") } finally { $sha.Dispose() }
}

function Get-AdbStub {
    $stub = Join-Path $root "adb-stub.cmd"
    if (-not (Test-Path -LiteralPath $stub -PathType Leaf)) {
        $lines = @(
            '@echo off',
            'if "%3"=="devices" goto devices',
            'if "%3"=="pull" goto pull',
            'if "%3"=="shell" if "%4"=="dumpsys" if "%5"=="package" goto package',
            'if "%3"=="shell" if "%4"=="pm" if "%5"=="path" goto pmpath',
            'if "%3"=="shell" if "%4"=="am" if "%5"=="start" goto amstart',
            'if "%3"=="shell" if "%4"=="pidof" goto pidof',
            'if "%3"=="shell" if "%4"=="dumpsys" if "%5"=="window" goto window',
            'exit /b 0',
            ':devices',
            'echo List of devices attached',
            'if "%QA_STUB_DEVICE_STATE%"=="none" exit /b 0',
            'echo %QA_STUB_SERIAL% device',
            'exit /b 0',
            ':pull',
            'if "%QA_STUB_PULL_FAIL%"=="1" exit /b 1',
            'if "%QA_STUB_INSTALLED_APK%"=="" exit /b 1',
            'copy /y "%QA_STUB_INSTALLED_APK%" "%~5" >nul',
            'exit /b %errorlevel%',
            ':package',
            'if "%QA_STUB_DUMP_FAIL%"=="1" exit /b 1',
            'if "%QA_STUB_DUMP_MODE%"=="missing" goto dump_missing',
            'if "%QA_STUB_DUMP_MODE%"=="wrong-package" goto dump_wrong',
            'echo Packages:',
            'echo   Package [com.litapp]:',
            'echo     versionCode=1 minSdk=26 targetSdk=36',
            'echo     versionName=0.0.1',
            'exit /b 0',
            ':dump_missing',
            'echo Packages:',
            'echo   Package [com.litapp]:',
            'echo     versionCode=1 minSdk=26 targetSdk=36',
            'exit /b 0',
            ':dump_wrong',
            'echo Packages:',
            'echo   Package [com.other]:',
            'echo     versionCode=1 minSdk=26 targetSdk=36',
            'echo     versionName=0.0.1',
            'exit /b 0',
            ':pmpath',
            'echo package:/data/app/com.litapp/base.apk',
            'exit /b 0',
            ':amstart',
            'echo Starting: Intent',
            'exit /b 0',
            ':pidof',
            'if "%QA_STUB_PROCESS_ALIVE%"=="1" echo 12345',
            'exit /b 0',
            ':window',
            'echo mCurrentFocus=Window{123 u0 com.litapp/com.litapp.MainActivity}',
            'exit /b 0'
        )
        Set-Content -LiteralPath $stub -Value $lines -Encoding ASCII
    }
    return $stub
}

function Invoke-QaDeviceCase([string]$caseDir, [string]$mode, [string]$apkPath, [hashtable]$envVars) {
    $qa = Join-Path $caseDir "qa"
    $argsList = @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $qaRunner, "-Mode", $mode, "-ApproveDevice",
        "-Serial", "TESTDEVICE000", "-QaDir", $qa, "-AdbPath", (Get-AdbStub))
    if ($apkPath -ne "") { $argsList += @("-ApkPath", $apkPath) }
    $env = @{ "QA_STUB_SERIAL" = "TESTDEVICE000" }
    foreach ($key in $envVars.Keys) { $env[$key] = $envVars[$key] }
    $res = Invoke-ChildEnv $winPs $argsList $env
    return [pscustomobject]@{ Exit = $res.Exit; Output = $res.Output; QaDir = $qa; Ledger = (Read-Ledger $qa) }
}

function Get-StubToolExe {
    $exe = Join-Path $root "stub-tool.exe"
    if (-not (Test-Path -LiteralPath $exe -PathType Leaf)) {
        $code = @'
using System;
using System.IO;
using System.Reflection;
class StubTool {
    static int Main(string[] args) {
        string name = Path.GetFileNameWithoutExtension(Assembly.GetExecutingAssembly().Location).ToLowerInvariant();
        string log = Environment.GetEnvironmentVariable("QA_STUB_TOOL_LOG");
        if (!string.IsNullOrEmpty(log)) {
            try { File.AppendAllText(log, name + " " + string.Join(" ", args) + Environment.NewLine); } catch { }
        }
        string exitText = Environment.GetEnvironmentVariable("QA_STUB_" + name.ToUpperInvariant() + "_EXIT");
        int code = 0;
        if (!string.IsNullOrEmpty(exitText)) int.TryParse(exitText, out code);
        if (name == "aapt2") {
            string badging = Environment.GetEnvironmentVariable("QA_STUB_BADGING");
            if (!string.IsNullOrEmpty(badging)) Console.WriteLine(badging);
        }
        return code;
    }
}
'@
        # pwsh 7 does not support Add-Type -OutputType ConsoleApplication; compile in Windows PowerShell.
        $cs = Join-Path $root "stub-tool.cs"
        $compileScript = Join-Path $root "compile-stub.ps1"
        Set-Content -LiteralPath $cs -Value $code -Encoding ASCII
        $escapedCs = $cs.Replace("'", "''")
        $escapedExe = $exe.Replace("'", "''")
        $compileCode = "`$ErrorActionPreference = 'Stop'; Add-Type -TypeDefinition (Get-Content -LiteralPath '$escapedCs' -Raw) -OutputAssembly '$escapedExe' -OutputType ConsoleApplication"
        Set-Content -LiteralPath $compileScript -Value $compileCode -Encoding ASCII
        $compile = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $compileScript)
        if ($compile.Exit -ne 0 -or -not (Test-Path -LiteralPath $exe -PathType Leaf)) {
            throw "stub tool compile failed (exit $($compile.Exit)): $($compile.Output)"
        }
    }
    return $exe
}

function New-FakeApkZip([string]$path, [string]$mappingId, [byte[]]$libBytes, [string]$extraEntry, [string]$extraText) {
    Add-Type -AssemblyName System.IO.Compression
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::Open($path, [IO.Compression.ZipArchiveMode]::Create)
    try {
        $entry = $zip.CreateEntry("classes.dex")
        $stream = $entry.Open()
        try {
            $bytes = [Text.Encoding]::ASCII.GetBytes("R8 pg-map-id $mappingId")
            $stream.Write($bytes, 0, $bytes.Length)
        } finally { $stream.Dispose() }
        $entry = $zip.CreateEntry("lib/arm64-v8a/liblitapp_ffi.so")
        $stream = $entry.Open()
        try { $stream.Write($libBytes, 0, $libBytes.Length) } finally { $stream.Dispose() }
        if ($extraEntry -ne "") {
            $entry = $zip.CreateEntry($extraEntry)
            $stream = $entry.Open()
            try {
                $bytes = [Text.Encoding]::ASCII.GetBytes($extraText)
                $stream.Write($bytes, 0, $bytes.Length)
            } finally { $stream.Dispose() }
        }
    } finally { $zip.Dispose() }
}

function New-FakeReleaseRepo([string]$caseDir, [string]$mappingId) {
    $r = Join-Path $caseDir "repo"
    New-Item -ItemType Directory -Force -Path (Join-Path $r "tools") | Out-Null
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "sign_release.ps1") -Destination (Join-Path $r "tools\sign_release.ps1")
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "build_env.ps1") -Destination (Join-Path $r "tools\build_env.ps1")

    $fakeJdk = Join-Path $caseDir "fake-jdk"
    New-Item -ItemType Directory -Force -Path (Join-Path $fakeJdk "bin") | Out-Null
    Set-Content -LiteralPath (Join-Path $fakeJdk "bin\javac.exe") -Value "stub" -Encoding ASCII
    $stubExe = Get-StubToolExe
    Copy-Item -LiteralPath $stubExe -Destination (Join-Path $fakeJdk "bin\keytool.exe")

    $fakeSdk = Join-Path $caseDir "fake-sdk"
    $buildTools = Join-Path $fakeSdk "build-tools\36.0.0"
    New-Item -ItemType Directory -Force -Path $buildTools | Out-Null
    Copy-Item -LiteralPath $stubExe -Destination (Join-Path $buildTools "zipalign.exe")
    Copy-Item -LiteralPath $stubExe -Destination (Join-Path $buildTools "aapt2.exe")
    $signer = "a" * 64
    New-StubCmd (Join-Path $buildTools "apksigner.bat") @("echo Signer #1 certificate SHA-256 digest: $signer", "exit /b 0")

    $release = Join-Path $r ".cache\release"
    New-Item -ItemType Directory -Force -Path $release | Out-Null
    $apkName = "litapp-0.0.1-arm64-v8a-signed.apk"
    $apkPath = Join-Path $release $apkName
    $libBytes = [Text.Encoding]::ASCII.GetBytes("fake-native-lib-bytes")
    New-FakeApkZip $apkPath $mappingId $libBytes "" ""

    $mappingTxt = Join-Path $release "litapp-0.0.1-mapping.txt"
    $mappingPrt = Join-Path $release "litapp-0.0.1-mapping.prt"
    $seeds = Join-Path $release "litapp-0.0.1-seeds.txt"
    Set-Content -LiteralPath $mappingTxt -Value ("# pg_map_id: $mappingId`ncom.litapp.Main -> a:`n") -Encoding ASCII
    Set-Content -LiteralPath $mappingPrt -Value "R8 proguard mapping" -Encoding ASCII
    Set-Content -LiteralPath $seeds -Value "com.litapp.Main" -Encoding ASCII
    $idsigPath = $apkPath + ".idsig"
    Set-Content -LiteralPath $idsigPath -Value "fake-idsig" -Encoding ASCII

    $manifestPath = Join-Path $release "litapp-0.0.1-checksums.txt"
    $manifestLines = @()
    $manifestLines += ("{0}  {1}  {2} bytes" -f $apkName, (Get-FileSha256 $apkPath), (Get-Item -LiteralPath $apkPath).Length)
    $manifestLines += ("liblitapp_ffi.so  {0}  {1} bytes" -f (Get-BytesSha256 $libBytes), $libBytes.Length)
    foreach ($sideName in @("mapping.txt", "mapping.prt", "seeds.txt")) {
        $sidePath = Join-Path $release ("litapp-0.0.1-" + $sideName)
        $manifestLines += ("{0}  {1}  {2} bytes" -f $sideName, (Get-FileSha256 $sidePath), (Get-Item -LiteralPath $sidePath).Length)
    }
    $manifestLines += ("idsig  {0}  {1} bytes" -f (Get-FileSha256 $idsigPath), (Get-Item -LiteralPath $idsigPath).Length)
    $manifestLines += "signer $signer"
    $manifestLines += "package com.litapp"
    $manifestLines += "versionCode 1"
    $manifestLines += "versionName 0.0.1"
    $manifestLines += "abi arm64-v8a"
    Set-Content -LiteralPath $manifestPath -Value $manifestLines -Encoding ASCII
    return [pscustomobject]@{
        Repo = $r; Release = $release; Apk = $apkPath; MappingId = $mappingId;
        FakeJdk = $fakeJdk; FakeSdk = $fakeSdk; Signer = $signer
    }
}

function Invoke-SignCase($fx, [string[]]$extraArgs) {
    $badging = "package: name='com.litapp' versionCode='1' versionName='0.0.1'`nnative-code: 'arm64-v8a'"
    $env = @{ "JAVA_HOME" = $fx.FakeJdk; "ANDROID_HOME" = $fx.FakeSdk; "QA_STUB_BADGING" = $badging }
    $args = @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", (Join-Path $fx.Repo "tools\sign_release.ps1"), "-OutApk", $fx.Apk, "-ExpectedSigner", $fx.Signer) + $extraArgs
    return Invoke-ChildEnv $winPs $args $env
}

function Write-XmlPayload([string]$path, [int]$tests, [int]$failures = 0, [int]$errors = 0, [int]$skipped = 0) {
    $xml = '<?xml version="1.0" encoding="UTF-8"?>' + "`r`n" +
        ("<testsuite name=`"com.litapp.Stub`" tests=`"{0}`" skipped=`"{1}`" failures=`"{2}`" errors=`"{3}`" time=`"0.001`">" -f $tests, $skipped, $failures, $errors) + "`r`n" +
        '  <testcase name="stub" classname="com.litapp.Stub" time="0.001"/>' + "`r`n" +
        '</testsuite>' + "`r`n"
    Set-Content -LiteralPath $path -Value $xml -Encoding ASCII
}

function Add-Check([string]$name, [bool]$passed, [string]$detail) {
    $script:results.Add([pscustomobject]@{ Name = $name; Passed = $passed; Detail = $detail })
    if ($passed) { Write-Output "PASS $name" } else { Write-Output "FAIL $name :: $detail" }
}

function Should-Run([string]$name) {
    $script:knownCases.Add($name)
    if ($Only -ne "" -and $Only -eq $name) { $script:selectedCases += 1 }
    return ($Only -eq "" -or $Only -eq $name)
}

# ---- R1: missing shell executable (restricted PATH simulation) ----
if (Should-Run "r1-missing-shell") {
    $case = New-CaseDir "r1-missing-shell"
    $qa = Join-Path $case "qa"
    $res = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $qaRunner, "-Mode", "host", "-ShellPath", (Join-Path $case "no-such-shell.exe"), "-QaDir", $qa)
    $ledger = Read-Ledger $qa
    $ok = ($res.Exit -eq 1) -and ($null -ne $ledger) -and ($ledger.exitCode -eq 1) -and ((Get-Scenario $ledger "HOST_SHELL_AVAILABLE") -eq "FAIL") -and ((Get-Scenario $ledger "SOURCE_HOST_TESTS") -eq "FAIL") -and ($ledger.testTarget -eq "source")
    Add-Check "r1-missing-shell" $ok ("exit=$($res.Exit) ledgerExit=$($ledger.exitCode) shell=$(Get-Scenario $ledger 'HOST_SHELL_AVAILABLE')")
}

# ---- R2: missing cargo under documented toolchain ----
if (Should-Run "r2-missing-cargo") {
    $case = New-CaseDir "r2-missing-cargo"
    $qa = Join-Path $case "qa"
    $res = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $qaRunner, "-Mode", "host", "-ShellPath", $winPs, "-CargoPath", (Join-Path $case "no-cargo.exe"), "-QaDir", $qa)
    $ledger = Read-Ledger $qa
    $ok = ($res.Exit -eq 1) -and ($null -ne $ledger) -and ($ledger.exitCode -eq 1) -and ((Get-Scenario $ledger "SOURCE_HOST_TESTS") -eq "FAIL")
    Add-Check "r2-missing-cargo" $ok ("exit=$($res.Exit) ledgerExit=$($ledger.exitCode) tests=$(Get-Scenario $ledger 'SOURCE_HOST_TESTS')")
}

# ---- R3: child process nonzero exit is propagated ----
if (Should-Run "r3-child-nonzero") {
    $case = New-CaseDir "r3-child-nonzero"
    $qa = Join-Path $case "qa"
    $stubCargo = Join-Path $case "cargo-fail.cmd"
    New-StubCmd $stubCargo @("exit /b 3")
    $stubGradle = Join-Path $case "gradle-fail.cmd"
    New-StubCmd $stubGradle @("exit /b 1")
    $res = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $qaRunner, "-Mode", "host", "-ShellPath", $winPs, "-CargoPath", $stubCargo, "-GradlePath", $stubGradle, "-QaDir", $qa)
    $ledger = Read-Ledger $qa
    $ok = ($res.Exit -eq 1) -and ($null -ne $ledger) -and ($ledger.exitCode -eq 1) -and ((Get-Scenario $ledger "SOURCE_HOST_TESTS") -eq "FAIL") -and ($res.Output -match "FAIL cargo fmt")
    Add-Check "r3-child-nonzero" $ok ("exit=$($res.Exit) ledgerExit=$($ledger.exitCode) tests=$(Get-Scenario $ledger 'SOURCE_HOST_TESTS')")
}

# ---- R4: failed ledger write never signals success ----
if (Should-Run "r4-ledger-write-fail") {
    $case = New-CaseDir "r4-ledger-write-fail"
    $qa = Join-Path $case "qa"
    New-Item -ItemType Directory -Force -Path (Join-Path $qa "status.json") | Out-Null
    $stubShell = Join-Path $case "stub-shell.cmd"
    New-StubCmd $stubShell @("exit /b 0")
    $res = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $qaRunner, "-Mode", "host", "-ShellPath", $stubShell, "-QaDir", $qa)
    $ok = ($res.Exit -eq 1) -and ($res.Output -match "LEDGER WRITE FAILED")
    Add-Check "r4-ledger-write-fail" $ok ("exit=$($res.Exit) out=$($res.Output.Split("`n") | Select-Object -Last 1)")
}

# ---- R5: device mode refused without -ApproveDevice ----
if (Should-Run "r5-device-not-approved") {
    $case = New-CaseDir "r5-device-not-approved"
    $qa = Join-Path $case "qa"
    $res = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $qaRunner, "-Mode", "guest-device", "-QaDir", $qa)
    $ok = ($res.Exit -eq 2) -and ($res.Output -match "REFUSED")
    Add-Check "r5-device-not-approved" $ok ("exit=$($res.Exit)")
}

# ---- R6: no device (stub adb) -> WAITING_FOR_DEVICE exit 3 + ledger ----
if (Should-Run "r6-no-device") {
    $case = New-CaseDir "r6-no-device"
    $r = Invoke-QaDeviceCase $case "guest-device" "" @{ "QA_STUB_DEVICE_STATE" = "none" }
    $ledger = $r.Ledger
    $ok = ($r.Exit -eq 3) -and ($null -ne $ledger) -and ($ledger.schema -eq 2) -and ($ledger.exitCode -eq 3) -and ((Get-Scenario $ledger "DEVICE_CONNECTION") -eq "WAITING_FOR_DEVICE")
    Add-Check "r6-no-device" $ok ("exit=$($r.Exit) ledgerExit=$($ledger.exitCode) conn=$(Get-Scenario $ledger 'DEVICE_CONNECTION')")
}

# ---- R7: mismatched APK on connected device (stub adb) -> exit 1 + FAIL ledger ----
if (Should-Run "r7-apk-mismatch") {
    $case = New-CaseDir "r7-apk-mismatch"
    $fakeApk = Join-Path $case "wrong-apk.bin"
    $installedApk = Join-Path $case "installed-apk.bin"
    Set-Content -LiteralPath $fakeApk -Value "not a real apk" -Encoding ASCII
    Set-Content -LiteralPath $installedApk -Value "different installed apk" -Encoding ASCII
    $r = Invoke-QaDeviceCase $case "guest-device" $fakeApk @{
        "QA_STUB_DEVICE_STATE" = "connected"; "QA_STUB_DUMP_MODE" = "valid"; "QA_STUB_INSTALLED_APK" = $installedApk
    }
    $ledger = $r.Ledger
    $ok = ($r.Exit -eq 1) -and ($null -ne $ledger) -and ($ledger.schema -eq 2) -and ($ledger.exitCode -eq 1) -and
        ((Get-Scenario $ledger "INSTALLED_IDENTITY") -eq "PASS") -and
        ((Get-Scenario $ledger "INSTALLED_DIGEST_MATCH") -eq "FAIL") -and
        ([string]$ledger.installedVersionCode -eq "1") -and ([string]$ledger.installedVersionName -eq "0.0.1")
    Add-Check "r7-apk-mismatch" $ok ("exit=$($r.Exit) ledgerExit=$($ledger.exitCode) digest=$(Get-Scenario $ledger 'INSTALLED_DIGEST_MATCH') identity=$(Get-Scenario $ledger 'INSTALLED_IDENTITY')")
}

# ---- R8: missing installed metadata fails closed (never PASS with 0/empty) ----
if (Should-Run "r8-missing-installed-metadata") {
    $case = New-CaseDir "r8-missing-installed-metadata"
    $fakeApk = Join-Path $case "expected-apk.bin"
    $installedApk = Join-Path $case "installed-apk.bin"
    Set-Content -LiteralPath $fakeApk -Value "expected apk" -Encoding ASCII
    Set-Content -LiteralPath $installedApk -Value "installed apk" -Encoding ASCII
    $r = Invoke-QaDeviceCase $case "guest-device" $fakeApk @{
        "QA_STUB_DEVICE_STATE" = "connected"; "QA_STUB_DUMP_MODE" = "missing"; "QA_STUB_INSTALLED_APK" = $installedApk
    }
    $ledger = $r.Ledger
    $ok = ($r.Exit -eq 1) -and ($null -ne $ledger) -and ($ledger.schema -eq 2) -and ($ledger.exitCode -eq 1) -and
        ((Get-Scenario $ledger "INSTALLED_IDENTITY") -eq "FAIL") -and
        ((Get-Scenario $ledger "INSTALLED_DIGEST_MATCH") -eq "") -and
        ([string]$ledger.installedVersionCode -eq "") -and ([string]$ledger.installedVersionName -eq "")
    Add-Check "r8-missing-installed-metadata" $ok ("exit=$($r.Exit) ledgerExit=$($ledger.exitCode) identity=$(Get-Scenario $ledger 'INSTALLED_IDENTITY') vc=$($ledger.installedVersionCode) vn=$($ledger.installedVersionName)")
}

# ---- R9: guest-device preflight with valid stub identity and matching digest ----
if (Should-Run "r9-guest-device-stub") {
    $case = New-CaseDir "r9-guest-device-stub"
    $expectedApk = Join-Path $case "expected-apk.bin"
    $installedApk = Join-Path $case "installed-apk.bin"
    Set-Content -LiteralPath $expectedApk -Value "matching installed apk bytes" -Encoding ASCII
    Copy-Item -LiteralPath $expectedApk -Destination $installedApk -Force
    $r = Invoke-QaDeviceCase $case "guest-device" $expectedApk @{
        "QA_STUB_DEVICE_STATE" = "connected"; "QA_STUB_DUMP_MODE" = "valid";
        "QA_STUB_INSTALLED_APK" = $installedApk; "QA_STUB_PROCESS_ALIVE" = "1"
    }
    $ledger = $r.Ledger
    $ok = ($r.Exit -eq 0) -and ($null -ne $ledger) -and ($ledger.schema -eq 2) -and ($ledger.exitCode -eq 0) -and
        ((Get-Scenario $ledger "DEVICE_CONNECTION") -eq "PASS") -and
        ((Get-Scenario $ledger "INSTALLED_IDENTITY") -eq "PASS") -and
        ((Get-Scenario $ledger "INSTALLED_DIGEST_MATCH") -eq "PASS") -and
        ((Get-Scenario $ledger "APP_LAUNCH_PROCESS_ALIVE") -eq "PASS") -and
        ((Get-Scenario $ledger "APP_LAUNCH_ACTIVITY_FOREGROUND") -eq "PASS") -and
        ((Get-Scenario $ledger "GUEST_ACCOUNT_COPY_UI") -eq "OPEN")
    Add-Check "r9-guest-device-stub" $ok ("exit=$($r.Exit) ledgerExit=$($ledger.exitCode) digest=$(Get-Scenario $ledger 'INSTALLED_DIGEST_MATCH') foreground=$(Get-Scenario $ledger 'APP_LAUNCH_ACTIVITY_FOREGROUND')")
}

# ---- R10: resume-signed-in preflight with stub adb keeps acceptance cases OPEN ----
if (Should-Run "r10-resume-signed-in-stub") {
    $case = New-CaseDir "r10-resume-signed-in-stub"
    $expectedApk = Join-Path $case "expected-apk.bin"
    $installedApk = Join-Path $case "installed-apk.bin"
    Set-Content -LiteralPath $expectedApk -Value "matching installed apk bytes" -Encoding ASCII
    Copy-Item -LiteralPath $expectedApk -Destination $installedApk -Force
    $r = Invoke-QaDeviceCase $case "resume-signed-in" $expectedApk @{
        "QA_STUB_DEVICE_STATE" = "connected"; "QA_STUB_DUMP_MODE" = "valid";
        "QA_STUB_INSTALLED_APK" = $installedApk; "QA_STUB_PROCESS_ALIVE" = "1"
    }
    $ledger = $r.Ledger
    $ok = ($r.Exit -eq 0) -and ($null -ne $ledger) -and ($ledger.schema -eq 2) -and ($ledger.exitCode -eq 0) -and
        ((Get-Scenario $ledger "INSTALLED_IDENTITY") -eq "PASS") -and
        ((Get-Scenario $ledger "APP_PROCESS_PRESENT") -eq "PASS") -and
        ((Get-Scenario $ledger "SIGNED_IN_SESSION_CONFIRMED") -eq "OPEN") -and
        ([string]$ledger.installedVersionCode -eq "1")
    Add-Check "r10-resume-signed-in-stub" $ok ("exit=$($r.Exit) ledgerExit=$($ledger.exitCode) process=$(Get-Scenario $ledger 'APP_PROCESS_PRESENT') session=$(Get-Scenario $ledger 'SIGNED_IN_SESSION_CONFIRMED')")
}

# ---- T1-T7: direct test_host.ps1 stub checks (fake repo, no Rust) ----
function Invoke-TestHostStub([string]$caseName, [string]$stubBody, [string]$payloadKind, [string[]]$extraArgs) {
    $case = New-CaseDir $caseName
    $fakeRepo = New-FakeRepo $case
    $results = Join-Path $fakeRepo "android\app\build\test-results\testDebugUnitTest"
    $target = Join-Path $results "TEST-com.litapp.Stub.xml"
    $payload = Join-Path $case "payload.xml"
    if ($payloadKind -eq "valid") { Write-XmlPayload $payload 2 }
    if ($payloadKind -eq "skipped") { Write-XmlPayload $payload 2 0 0 1 }
    if ($payloadKind -eq "invalid") { Set-Content -LiteralPath $payload -Value "<testsuite" -Encoding ASCII }
    $stub = Join-Path $case "gradle-stub.cmd"
    $lines = @()
    if ($payloadKind -ne "none" -and $stubBody -ne "empty") {
        # Copy-Item preserves source mtime; refresh to "now" so only intentional stale cases are old.
        $stampExpr = if ($stubBody -eq "stale") { "[datetime]::UtcNow.AddMinutes(-10)" } else { "[datetime]::UtcNow" }
        $lines += ("`"{0}`" -NoProfile -Command `"Copy-Item -LiteralPath '{1}' -Destination '{2}' -Force; (Get-Item -LiteralPath '{2}').LastWriteTimeUtc = {3}`"" -f $winPs, $payload, $target, $stampExpr)
    }
    if ($stubBody -eq "empty") {
        $lines += ("`"{0}`" -NoProfile -Command `"New-Item -ItemType File -Path '{1}' -Force | Out-Null`"" -f $winPs, $target)
    }
    if ($stubBody -eq "fail") { $lines += "exit /b 1" } else { $lines += "exit /b 0" }
    New-StubCmd $stub $lines
    $qaPath = Join-Path $case "qa"
    $args2 = @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $testHost, "-SkipRust", "-RepoRoot", $fakeRepo, "-GradlePath", $stub, "-QaDir", $qaPath) + $extraArgs
    $r = Invoke-Child $winPs $args2
    return [pscustomobject]@{ Exit = $r.Exit; Output = $r.Output; QaDir = $qaPath }
}

if (Should-Run "t1-absent-xml") {
    $res = Invoke-TestHostStub "t1-absent-xml" "none" "none" @()
    Add-Check "t1-absent-xml" ($res.Exit -eq 1 -and $res.Output -match "Android test results missing or empty") ("exit=$($res.Exit)")
}
if (Should-Run "t2-stale-xml") {
    $res = Invoke-TestHostStub "t2-stale-xml" "stale" "valid" @()
    Add-Check "t2-stale-xml" ($res.Exit -eq 1 -and $res.Output -match "stale test result XML") ("exit=$($res.Exit)")
}
if (Should-Run "t3-empty-xml") {
    $res = Invoke-TestHostStub "t3-empty-xml" "empty" "valid" @()
    Add-Check "t3-empty-xml" ($res.Exit -eq 1 -and $res.Output -match "empty test result XML") ("exit=$($res.Exit)")
}
if (Should-Run "t4-invalid-xml") {
    $res = Invoke-TestHostStub "t4-invalid-xml" "ok" "invalid" @()
    Add-Check "t4-invalid-xml" ($res.Exit -eq 1 -and $res.Output -match "unreadable test result XML") ("exit=$($res.Exit)")
}
if (Should-Run "t5-skipped-tests") {
    $res = Invoke-TestHostStub "t5-skipped-tests" "ok" "skipped" @()
    Add-Check "t5-skipped-tests" ($res.Exit -eq 1 -and $res.Output -match "skipped=1") ("exit=$($res.Exit)")
}
if (Should-Run "t6-partial-not-pass") {
    $res = Invoke-TestHostStub "t6-partial-not-pass" "ok" "valid" @()
    $qaHonored = Test-Path -LiteralPath (Join-Path $res.QaDir "host-tests.log") -PathType Leaf
    Add-Check "t6-partial-not-pass" ($res.Exit -eq 2 -and $res.Output -match "PARTIAL PASS" -and $qaHonored) ("exit=$($res.Exit) qaDirHonored=$qaHonored")
}
if (Should-Run "t7-filtered-not-full") {
    $res = Invoke-TestHostStub "t7-filtered-not-full" "ok" "valid" @("-AndroidFilter", "com.litapp.Stub")
    Add-Check "t7-filtered-not-full" ($res.Exit -eq 2 -and $res.Output -match "PARTIAL PASS") ("exit=$($res.Exit)")
}

function Invoke-TestHostRawXml([string]$caseName, [string]$xmlText) {
    $case = New-CaseDir $caseName
    $fakeRepo = New-FakeRepo $case
    $results = Join-Path $fakeRepo "android\app\build\test-results\testDebugUnitTest"
    $target = Join-Path $results "TEST-com.litapp.Stub.xml"
    $payload = Join-Path $case "payload.xml"
    Set-Content -LiteralPath $payload -Value $xmlText -Encoding ASCII
    $stub = Join-Path $case "gradle-stub.cmd"
    New-StubCmd $stub @("`"{0}`" -NoProfile -Command `"Copy-Item -LiteralPath '{1}' -Destination '{2}' -Force; (Get-Item -LiteralPath '{2}').LastWriteTimeUtc = [datetime]::UtcNow`"" -f $winPs, $payload, $target)
    $qaPath = Join-Path $case "qa"
    $r = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $testHost, "-SkipRust", "-RepoRoot", $fakeRepo, "-GradlePath", $stub, "-QaDir", $qaPath)
    return $r
}

if (Should-Run "t8-unexpected-root") {
    $res = Invoke-TestHostRawXml "t8-unexpected-root" '<testsuites tests="2" failures="0" errors="0" skipped="0" />'
    Add-Check "t8-unexpected-root" ($res.Exit -eq 1 -and $res.Output -match "unexpected XML root") ("exit=$($res.Exit)")
}
if (Should-Run "t9-zero-test-suite") {
    $res = Invoke-TestHostRawXml "t9-zero-test-suite" '<testsuite name="x" tests="0" failures="0" errors="0" skipped="0" />'
    Add-Check "t9-zero-test-suite" ($res.Exit -eq 1 -and $res.Output -match "zero-test suite XML") ("exit=$($res.Exit)")
}
if (Should-Run "t10-missing-attributes") {
    $res = Invoke-TestHostRawXml "t10-missing-attributes" '<testsuite name="x" tests="2"><testcase name="a" /></testsuite>'
    Add-Check "t10-missing-attributes" ($res.Exit -eq 1 -and $res.Output -match "missing failures attribute") ("exit=$($res.Exit)")
}

function New-CargoStub([string]$path, [string[]]$testLines) {
    # No parenthesized block: the echoed target lines contain "(" and ")".
    $lines = @("@echo off", 'if not "%1"=="test" exit /b 0', 'if "%CARGO_STUB_EMPTY%"=="1" exit /b 0')
    foreach ($l in $testLines) { $lines += ("echo " + $l) }
    $lines += "exit /b 0"
    Set-Content -LiteralPath $path -Encoding ASCII -Value $lines
}

# Same target/result shape as a real `cargo test --workspace` run (126 tests), with optional
# one missing target or one target that reports zero tests.
function Get-CargoStubTargetLines([string]$omitTarget = "", [string]$emptyTarget = "") {
    $specs = @(
        @("unittests", "src\lib.rs", "litapp_core", 62),
        @("tests", "tests\api_flow.rs", "api_flow", 3),
        @("tests", "tests\cover_vectors.rs", "cover_vectors", 2),
        @("tests", "tests\live_partial.rs", "live_partial", 10),
        @("tests", "tests\long_chapter.rs", "long_chapter", 1),
        @("tests", "tests\reading_journal.rs", "reading_journal", 6),
        @("tests", "tests\recovery_backup.rs", "recovery_backup", 21),
        @("tests", "tests\store_flow.rs", "store_flow", 16),
        @("tests", "tests\upgrade_migration.rs", "upgrade_migration", 4),
        @("unittests", "src\lib.rs", "litapp_ffi", 1)
    )
    $lines = @()
    foreach ($spec in $specs) {
        if ($spec[2] -eq $omitTarget) { continue }
        $count = if ($spec[2] -eq $emptyTarget) { 0 } else { $spec[3] }
        # Real cargo shape: "Running unittests src\lib.rs (...)" vs "Running tests\api_flow.rs (...)".
        $label = if ($spec[0] -eq "unittests") { "unittests " } else { "" }
        $lines += ("     Running {0}{1} (.cache\cargo-target\debug\deps\{2}-0123456789abcdef.exe)" -f $label, $spec[1], $spec[2])
        $lines += ("test result: ok. {0} passed; 0 failed; 0 ignored; 0 measured; 0 filtered out" -f $count)
    }
    $lines += "   Doc-tests litapp_core"
    $lines += "test result: ok. 0 passed; 0 failed; 0 ignored; 0 measured; 0 filtered out"
    $lines += "   Doc-tests litapp_ffi"
    $lines += "test result: ok. 0 passed; 0 failed; 0 ignored; 0 measured; 0 filtered out"
    return $lines
}

function Invoke-TestHostCargoStub([string]$caseName, [string[]]$testLines) {
    $case = New-CaseDir $caseName
    $fakeRepo = New-FakeRepo $case
    $stubCargo = Join-Path $case "cargo-stub.cmd"
    New-CargoStub $stubCargo $testLines
    $qaPath = Join-Path $case "qa"
    $r = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $testHost, "-SkipAndroid", "-RepoRoot", $fakeRepo, "-CargoPath", $stubCargo, "-QaDir", $qaPath)
    return $r
}
if (Should-Run "t11-cargo-ignored-tests") {
    $ignoredLines = @(Get-CargoStubTargetLines)
    $replaced = $false
    for ($i = 0; $i -lt $ignoredLines.Count; $i++) {
        if (-not $replaced -and $ignoredLines[$i] -match '^test result: ok\. 62 passed; 0 failed; 0 ignored') {
            $ignoredLines[$i] = "test result: ok. 61 passed; 0 failed; 1 ignored; 0 measured; 0 filtered out"
            $replaced = $true
        }
    }
    $res = Invoke-TestHostCargoStub "t11-cargo-ignored-tests" $ignoredLines
    Add-Check "t11-cargo-ignored-tests" ($res.Exit -eq 1 -and $res.Output -match "ignored=1" -and $res.Output -notmatch "missing: ") ("exit=$($res.Exit)")
}
if (Should-Run "t12-cargo-malformed-output") {
    $res = Invoke-TestHostCargoStub "t12-cargo-malformed-output" @("garbage output without results")
    Add-Check "t12-cargo-malformed-output" ($res.Exit -eq 1 -and $res.Output -match "malformed output") ("exit=$($res.Exit)")
}

# ---- T13-T17: cargo target validation and sanitized per-suite manifest ----
if (Should-Run "t13-cargo-target-missing") {
    $res = Invoke-TestHostCargoStub "t13-cargo-target-missing" (Get-CargoStubTargetLines -omitTarget "recovery_backup")
    Add-Check "t13-cargo-target-missing" ($res.Exit -eq 1 -and $res.Output -match "missing: tests:recovery_backup") ("exit=$($res.Exit)")
}
if (Should-Run "t14-cargo-target-zero-tests") {
    $res = Invoke-TestHostCargoStub "t14-cargo-target-zero-tests" (Get-CargoStubTargetLines -emptyTarget "long_chapter")
    Add-Check "t14-cargo-target-zero-tests" ($res.Exit -eq 1 -and $res.Output -match "zero tests: tests:long_chapter") ("exit=$($res.Exit)")
}
if (Should-Run "t15-android-suite-floor") {
    $case = New-CaseDir "t15-android-suite-floor"
    $fakeRepo = New-FakeRepo $case
    $resultsDir = Join-Path $fakeRepo "android\app\build\test-results\testDebugUnitTest"
    $target = Join-Path $resultsDir "TEST-com.litapp.Stub.xml"
    $payload = Join-Path $case "payload.xml"
    Write-XmlPayload $payload 2
    $stubGradle = Join-Path $case "gradle-stub.cmd"
    New-StubCmd $stubGradle @("`"{0}`" -NoProfile -Command `"Copy-Item -LiteralPath '{1}' -Destination '{2}' -Force; (Get-Item -LiteralPath '{2}').LastWriteTimeUtc = [datetime]::UtcNow`"" -f $winPs, $payload, $target)
    $stubCargo = Join-Path $case "cargo-stub.cmd"
    New-CargoStub $stubCargo (Get-CargoStubTargetLines)
    $qaPath = Join-Path $case "qa"
    $r = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $testHost, "-RepoRoot", $fakeRepo, "-CargoPath", $stubCargo, "-GradlePath", $stubGradle, "-QaDir", $qaPath)
    $manifest = $null
    $mp = Join-Path $qaPath "host-test-manifest.json"
    if (Test-Path -LiteralPath $mp -PathType Leaf) { try { $manifest = Get-Content -LiteralPath $mp -Raw -Encoding UTF8 | ConvertFrom-Json } catch { $manifest = $null } }
    $targetCount = -1
    $suiteCount = -1
    if ($null -ne $manifest) { $targetCount = @($manifest.cargo.targets).Count; $suiteCount = @($manifest.android.suites).Count }
    $ok = ($r.Exit -eq 1) -and ($r.Output -match "below expected minimum") -and ($null -ne $manifest) -and
        ($manifest.fullRun -eq $true) -and ($targetCount -eq 12) -and ($suiteCount -eq 1)
    Add-Check "t15-android-suite-floor" $ok ("exit=$($r.Exit) targets=$targetCount suites=$suiteCount")
}
if (Should-Run "t16-manifest-sanitized") {
    $res = Invoke-TestHostStub "t16-manifest-sanitized" "ok" "valid" @()
    $mp = Join-Path $res.QaDir "host-test-manifest.json"
    $raw = ""
    $manifest = $null
    if (Test-Path -LiteralPath $mp -PathType Leaf) {
        $raw = Get-Content -LiteralPath $mp -Raw -Encoding UTF8
        try { $manifest = $raw | ConvertFrom-Json } catch { $manifest = $null }
    }
    $ok = ($res.Exit -eq 2) -and ($null -ne $manifest) -and ($manifest.fullRun -eq $false) -and
        ($manifest.cargo.ran -eq $false) -and (@($manifest.android.suites).Count -eq 1) -and
        ([string]$manifest.android.suites[0].name -eq "com.litapp.Stub") -and ([int]$manifest.android.suites[0].tests -eq 2) -and
        ($raw -notmatch [regex]::Escape($root)) -and ($raw -notmatch [regex]::Escape($env:USERPROFILE))
    Add-Check "t16-manifest-sanitized" $ok ("exit=$($res.Exit) manifestBytes=$($raw.Length)")
}
if (Should-Run "t17-stale-manifest-not-reused") {
    $case = New-CaseDir "t17-stale-manifest-not-reused"
    $fakeRepo = New-FakeRepo $case
    $qa = Join-Path $case "qa"
    New-Item -ItemType Directory -Force -Path $qa | Out-Null
    $mp = Join-Path $qa "host-test-manifest.json"
    Set-Content -LiteralPath $mp -Value '{"schema":1,"fullRun":true,"android":{"ran":true,"suiteCount":133,"suites":[{"name":"com.stale.OldTest","tests":1}]}}' -Encoding ASCII
    $stub = Join-Path $case "gradle-stub.cmd"
    New-StubCmd $stub @("exit /b 0")
    $r = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $testHost, "-SkipRust", "-RepoRoot", $fakeRepo, "-GradlePath", $stub, "-QaDir", $qa)
    $raw = ""
    $manifest = $null
    if (Test-Path -LiteralPath $mp -PathType Leaf) {
        $raw = Get-Content -LiteralPath $mp -Raw -Encoding UTF8
        try { $manifest = $raw | ConvertFrom-Json } catch { $manifest = $null }
    }
    $ok = ($r.Exit -eq 1) -and ($r.Output -match "Android test results missing or empty") -and ($null -ne $manifest) -and
        ($manifest.android.ran -eq $false) -and ($raw -notmatch "com\.stale\.OldTest")
    Add-Check "t17-stale-manifest-not-reused" $ok ("exit=$($r.Exit) ran=$($manifest.android.ran)")
}
if (Should-Run "t18-stale-manifest-clear-failure") {
    $case = New-CaseDir "t18-stale-manifest-clear-failure"
    $fakeRepo = New-FakeRepo $case
    $qa = Join-Path $case "qa"
    $mp = Join-Path $qa "host-test-manifest.json"
    New-Item -ItemType Directory -Force -Path $mp | Out-Null
    Set-Content -LiteralPath (Join-Path $mp "keep.txt") -Value "x" -Encoding ASCII
    $r = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $testHost, "-SkipRust", "-SkipAndroid", "-RepoRoot", $fakeRepo, "-QaDir", $qa)
    $ok = ($r.Exit -eq 1) -and ($r.Output -match "cannot remove stale manifest")
    Add-Check "t18-stale-manifest-clear-failure" $ok ("exit=$($r.Exit)")
}

# ---- S1-S3: sign_release.ps1 fast-path reuse refusal/verification (stub tools) ----
if (Should-Run "s1-sign-reuse-mapping-mismatch") {
    $case = New-CaseDir "s1-sign-reuse-mapping-mismatch"
    $fx = New-FakeReleaseRepo $case ("1" * 64)
    $mappingDir = Join-Path $fx.Repo "android\app\build\outputs\mapping\release"
    New-Item -ItemType Directory -Force -Path $mappingDir | Out-Null
    Set-Content -LiteralPath (Join-Path $mappingDir "mapping.txt") -Value ("# pg_map_id: " + ("2" * 64) + "`ncom.litapp.Other -> b:`n") -Encoding ASCII
    $beforeHash = Get-FileSha256 $fx.Apk
    $res = Invoke-SignCase $fx @()
    $afterHash = Get-FileSha256 $fx.Apk
    $ok = ($res.Exit -eq 1) -and ($res.Output -match "Refusing to reuse existing signed APK") -and
        ($res.Output -match "-Force") -and ($res.Output -match "current build mapping\.txt") -and ($beforeHash -eq $afterHash)
    Add-Check "s1-sign-reuse-mapping-mismatch" $ok ("exit=$($res.Exit) unchanged=$($beforeHash -eq $afterHash)")
}

if (Should-Run "s2-sign-reuse-no-current-build") {
    $case = New-CaseDir "s2-sign-reuse-no-current-build"
    $fx = New-FakeReleaseRepo $case ("3" * 64)
    $res = Invoke-SignCase $fx @()
    $ok = ($res.Exit -eq 0) -and ($res.Output -match "No current release build outputs found") -and
        ($res.Output -match "Existing release sidecar hashes")
    Add-Check "s2-sign-reuse-no-current-build" $ok ("exit=$($res.Exit)")
}

if (Should-Run "s3-sign-reuse-staging-mismatch") {
    $case = New-CaseDir "s3-sign-reuse-staging-mismatch"
    $fx = New-FakeReleaseRepo $case ("4" * 64)
    $mappingDir = Join-Path $fx.Repo "android\app\build\outputs\mapping\release"
    New-Item -ItemType Directory -Force -Path $mappingDir | Out-Null
    foreach ($sideName in @("mapping.txt", "mapping.prt", "seeds.txt")) {
        Copy-Item -LiteralPath (Join-Path $fx.Release ("litapp-0.0.1-" + $sideName)) -Destination (Join-Path $mappingDir $sideName) -Force
    }
    $stagingDir = Join-Path $fx.Repo "android\app\src\main\jniLibs\arm64-v8a"
    New-Item -ItemType Directory -Force -Path $stagingDir | Out-Null
    Set-Content -LiteralPath (Join-Path $stagingDir "liblitapp_ffi.so") -Value "different staging native lib" -Encoding ASCII
    $res = Invoke-SignCase $fx @()
    $ok = ($res.Exit -eq 1) -and ($res.Output -match "Refusing to reuse existing signed APK") -and
        ($res.Output -match "current staged jniLibs library") -and ($res.Output -match "-Force")
    Add-Check "s3-sign-reuse-staging-mismatch" $ok ("exit=$($res.Exit)")
}

if (Should-Run "s5-sign-reuse-current-apk-payload-mismatch") {
    $case = New-CaseDir "s5-sign-reuse-current-apk-payload-mismatch"
    $fx = New-FakeReleaseRepo $case ("5" * 64)
    $currentApk = Join-Path $case "current-release.apk"
    New-FakeApkZip $currentApk $fx.MappingId ([Text.Encoding]::ASCII.GetBytes("fake-native-lib-bytes")) "res/raw/extra.txt" "different resource"
    $res = Invoke-SignCase $fx @("-ApkPath", $currentApk)
    $ok = ($res.Exit -eq 1) -and ($res.Output -match "Refusing to reuse existing signed APK") -and
        ($res.Output -match "current build APK entr") -and ($res.Output -match "-Force")
    Add-Check "s5-sign-reuse-current-apk-payload-mismatch" $ok ("exit=$($res.Exit)")
}

# ---- S4: release_preflight.ps1 forwards absolute cargo path and fails closed on stale staging ----
if (Should-Run "s4-release-preflight-cargo-forward-stale-staging") {
    $case = New-CaseDir "s4-release-preflight-cargo-forward-stale-staging"
    $r = Join-Path $case "repo"
    New-Item -ItemType Directory -Force -Path (Join-Path $r "tools") | Out-Null
    New-Item -ItemType Directory -Force -Path (Join-Path $r ".git") | Out-Null
    New-Item -ItemType Directory -Force -Path (Join-Path $r "android\app\src\main\jniLibs\arm64-v8a") | Out-Null
    Set-Content -LiteralPath (Join-Path $r "Cargo.toml") -Value "[workspace]" -Encoding ASCII
    Set-Content -LiteralPath (Join-Path $r "android\app\build.gradle.kts") -Value "// stub" -Encoding ASCII
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "release_preflight.ps1") -Destination (Join-Path $r "tools\release_preflight.ps1")
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot "build_env.ps1") -Destination (Join-Path $r "tools\build_env.ps1")
    Set-Content -LiteralPath (Join-Path $r "android\app\src\main\jniLibs\arm64-v8a\liblitapp_ffi.so") -Value "staging-lib" -Encoding ASCII
    Set-Content -LiteralPath (Join-Path $r "fresh-lib.bin") -Value "fresh-lib-different" -Encoding ASCII
    $stubBuildNative = @'
param([string]$Abi, [string]$Api, [string]$OutputDir, [string]$CargoPath)
$repo = Split-Path -Parent $PSScriptRoot
Set-Content -LiteralPath (Join-Path $repo "cargo-forwarded.txt") -Value $CargoPath -Encoding ASCII
New-Item -ItemType Directory -Force -Path $OutputDir | Out-Null
Copy-Item -LiteralPath (Join-Path $repo "fresh-lib.bin") -Destination (Join-Path $OutputDir "liblitapp_ffi.so") -Force
'@
    Set-Content -LiteralPath (Join-Path $r "tools\build_native.ps1") -Value $stubBuildNative -Encoding ASCII
    $apkPath = Join-Path $case "dummy.apk"
    Set-Content -LiteralPath $apkPath -Value "dummy apk placeholder" -Encoding ASCII
    $fakeSdk = Join-Path $case "fake-sdk"
    $buildTools = Join-Path $fakeSdk "build-tools\36.0.0"
    New-Item -ItemType Directory -Force -Path $buildTools | Out-Null
    Set-Content -LiteralPath (Join-Path $buildTools "aapt2.exe") -Value "stub" -Encoding ASCII
    $fakeCargo = Join-Path $case "cargo.exe"
    Set-Content -LiteralPath $fakeCargo -Value "stub" -Encoding ASCII
    $res = Invoke-ChildEnv $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", (Join-Path $r "tools\release_preflight.ps1"), "-ApkPath", $apkPath, "-CargoPath", $fakeCargo) @{ "ANDROID_HOME" = $fakeSdk }
    $marker = Join-Path $r "cargo-forwarded.txt"
    $expectedCargo = (Resolve-Path -LiteralPath $fakeCargo).Path
    $forwarded = if (Test-Path -LiteralPath $marker -PathType Leaf) { (Get-Content -LiteralPath $marker -Raw).Trim() } else { "" }
    $ok = ($res.Exit -eq 1) -and ($res.Output -match "FAIL: staging native library is stale or differs") -and ($forwarded -eq $expectedCargo)
    Add-Check "s4-release-preflight-cargo-forward-stale-staging" $ok ("exit=$($res.Exit) forwarded=$forwarded")
}

$cleanupOk = $false
$cleanupDetail = ""
try {
    if (Test-Path -LiteralPath $root) {
        [IO.Directory]::Delete($root, $true)
    }
    $cleanupOk = -not (Test-Path -LiteralPath $root)
    if ($cleanupOk) {
        $parent = Split-Path -Parent $root
        if ((Test-Path -LiteralPath $parent) -and @(Get-ChildItem -LiteralPath $parent -Force -ErrorAction SilentlyContinue).Count -eq 0) {
            [IO.Directory]::Delete($parent, $false)
        }
    }
} catch {
    $cleanupDetail = $_.Exception.Message
}
Add-Check "scratch-cleanup" $cleanupOk $cleanupDetail

if ($Only -ne "" -and $script:selectedCases -eq 0) {
    Write-Output ("QA SELFTEST: FAIL - no case matched -Only '{0}'; nothing was run. Valid cases: {1}" -f $Only, ($script:knownCases -join ", "))
    exit 1
}

$failedCount = @($script:results | Where-Object { -not $_.Passed }).Count
Write-Output ("QA SELFTEST: {0} checks, {1} failed (scratch cleaned: {2})" -f $script:results.Count, $failedCount, $cleanupOk)
if ($failedCount -gt 0) { exit 1 }
exit 0
