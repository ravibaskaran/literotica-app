# Deterministic negative/positive checks for tools/test_host.ps1 and tools/qa_runner.ps1.
# All scratch files live under project-local .cache\qa-selftest\<timestamp>\.
# Nothing here touches credentials, cookies, network services or app state.
#
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\test_qa_scripts.ps1
#   pwsh -NoProfile -File .\tools\test_qa_scripts.ps1

param(
    [string]$Only = ""
)

$ErrorActionPreference = "Continue"
$repo = Split-Path -Parent $PSScriptRoot
$selfExe = [System.Diagnostics.Process]::GetCurrentProcess().MainModule.FileName
$qaRunner = Join-Path $PSScriptRoot "qa_runner.ps1"
$testHost = Join-Path $PSScriptRoot "test_host.ps1"
$winPs = Join-Path $env:SystemRoot "System32\WindowsPowerShell\v1.0\powershell.exe"
$stamp = (Get-Date -Format "yyyyMMdd-HHmmss-fff") + "-" + $PID
$root = Join-Path $repo ".cache\qa-selftest\$stamp"
New-Item -ItemType Directory -Force -Path $root | Out-Null
$script:results = New-Object System.Collections.Generic.List[object]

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

function Should-Run([string]$name) { return ($Only -eq "" -or $Only -eq $name) }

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

# ---- R6: no device -> WAITING_FOR_DEVICE exit 3 + ledger ----
if (Should-Run "r6-no-device") {
    $case = New-CaseDir "r6-no-device"
    $qa = Join-Path $case "qa"
    $adbReal = "C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk\platform-tools\adb.exe"
    if (Test-Path -LiteralPath $adbReal -PathType Leaf) {
        $res = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $qaRunner, "-Mode", "guest-device", "-ApproveDevice", "-Serial", "NOSUCHDEVICE000", "-QaDir", $qa)
        $ledger = Read-Ledger $qa
        $ok = ($res.Exit -eq 3) -and ($null -ne $ledger) -and ($ledger.exitCode -eq 3) -and ((Get-Scenario $ledger "DEVICE_CONNECTION") -eq "WAITING_FOR_DEVICE")
        Add-Check "r6-no-device" $ok ("exit=$($res.Exit) ledgerExit=$($ledger.exitCode) conn=$(Get-Scenario $ledger 'DEVICE_CONNECTION')")
    } else {
        Add-Check "r6-no-device" $true "SKIPPED: adb not installed on this host"
    }
}

# ---- R7: mismatched APK on connected device -> exit 1 + FAIL ledger (or WAITING_FOR_DEVICE if absent) ----
if (Should-Run "r7-apk-mismatch") {
    $case = New-CaseDir "r7-apk-mismatch"
    $qa = Join-Path $case "qa"
    $fakeApk = Join-Path $case "wrong-apk.bin"
    Set-Content -LiteralPath $fakeApk -Value "not a real apk" -Encoding ASCII
    $adbReal = "C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk\platform-tools\adb.exe"
    $connected = $false
    if (Test-Path -LiteralPath $adbReal -PathType Leaf) {
        $devOut = (& $adbReal devices 2>&1) -join "`n"
        $connected = ($devOut -match "(?m)^KRTCNJXCR4JZ55OV\s+device$")
    }
    $res = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $qaRunner, "-Mode", "guest-device", "-ApproveDevice", "-ApkPath", $fakeApk, "-QaDir", $qa)
    $ledger = Read-Ledger $qa
    if ($connected) {
        $ok = ($res.Exit -eq 1) -and ($null -ne $ledger) -and ($ledger.exitCode -eq 1) -and ((Get-Scenario $ledger "INSTALLED_DIGEST_MATCH") -eq "FAIL")
    } else {
        $ok = ($res.Exit -eq 3) -and ($null -ne $ledger) -and ($ledger.exitCode -eq 3) -and ((Get-Scenario $ledger "DEVICE_CONNECTION") -eq "WAITING_FOR_DEVICE")
    }
    Add-Check "r7-apk-mismatch" $ok ("connected=$connected exit=$($res.Exit) ledgerExit=$($ledger.exitCode) digest=$(Get-Scenario $ledger 'INSTALLED_DIGEST_MATCH') conn=$(Get-Scenario $ledger 'DEVICE_CONNECTION')")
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

function Invoke-TestHostCargoStub([string]$caseName, [string[]]$testLines) {
    $case = New-CaseDir $caseName
    $fakeRepo = New-FakeRepo $case
    $stubCargo = Join-Path $case "cargo-stub.cmd"
    $lines = @("@echo off", 'if "%1"=="test" (', '  if "%CARGO_STUB_EMPTY%"=="1" exit /b 0')
    foreach ($l in $testLines) { $lines += ("  echo " + $l) }
    $lines += @(')', 'exit /b 0')
    Set-Content -LiteralPath $stubCargo -Encoding ASCII -Value $lines
    $qaPath = Join-Path $case "qa"
    $r = Invoke-Child $winPs @("-NoProfile", "-ExecutionPolicy", "Bypass", "-File", $testHost, "-SkipAndroid", "-RepoRoot", $fakeRepo, "-CargoPath", $stubCargo, "-QaDir", $qaPath)
    return $r
}
if (Should-Run "t11-cargo-ignored-tests") {
    $res = Invoke-TestHostCargoStub "t11-cargo-ignored-tests" @("test result: ok. 5 passed; 0 failed; 1 ignored")
    Add-Check "t11-cargo-ignored-tests" ($res.Exit -eq 1 -and $res.Output -match "FAIL cargo test") ("exit=$($res.Exit)")
}
if (Should-Run "t12-cargo-malformed-output") {
    $res = Invoke-TestHostCargoStub "t12-cargo-malformed-output" @("garbage output without results")
    Add-Check "t12-cargo-malformed-output" ($res.Exit -eq 1 -and $res.Output -match "malformed output") ("exit=$($res.Exit)")
}

$failedCount = @($script:results | Where-Object { -not $_.Passed }).Count
Write-Output ("QA SELFTEST: {0} checks, {1} failed (scratch: {2})" -f $script:results.Count, $failedCount, $root)
if ($failedCount -gt 0) { exit 1 }
exit 0
