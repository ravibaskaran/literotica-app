# Repeatable credential-free host source-test command for LitApp.
# Runs Rust fmt/test/clippy and the Android JVM unit-test suite using project-local
# caches via tools/build_env.ps1. No device, credentials, cookies or network calls.
# These are SOURCE tests, not acceptance tests of a built APK.
#
# Supported shells: Windows PowerShell 5.1 or PowerShell 7 (launched by absolute path;
# this script never relies on PATH for cargo/gradle).
#
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\test_host.ps1
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\test_host.ps1 -SkipRust
#
# Exit codes: 0 = every requested check passed (full when no skip/filter),
#             1 = failure or tool/validation error, 2 = partial pass (skip or filter).

param(
    [switch]$SkipRust,
    [switch]$SkipAndroid,
    [string]$AndroidFilter = "",
    [string]$CargoPath = "",
    [string]$GradlePath = "",
    [string]$RepoRoot = "",
    [string]$QaDir = ""
)

$ErrorActionPreference = "Continue"
$script:failed = $false

function Stop-HostTest([string]$message, [int]$code = 1) {
    Write-Output "HOST TESTS: FAIL - $message"
    exit $code
}

$scriptDir = $PSScriptRoot
if (-not $scriptDir) { $scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path }
$repoRoot = if ($RepoRoot -ne "") { $RepoRoot } else { Split-Path -Parent $scriptDir }
if (-not (Test-Path -LiteralPath $repoRoot -PathType Container)) { Stop-HostTest "repo root not found: $repoRoot" }
Set-Location -LiteralPath $repoRoot

$qaDir = if ($QaDir -ne "") { $QaDir } else { Join-Path $repoRoot ".cache\qa" }
try { New-Item -ItemType Directory -Force -Path $qaDir -ErrorAction Stop | Out-Null } catch { Stop-HostTest "cannot create QA dir: $($_.Exception.Message)" }
if (-not (Test-Path -LiteralPath $qaDir -PathType Container)) { Stop-HostTest "QA dir is not a directory: $qaDir" }

$buildEnv = Join-Path $scriptDir "build_env.ps1"
if (-not (Test-Path -LiteralPath $buildEnv -PathType Leaf)) { Stop-HostTest "missing tools/build_env.ps1" }
# Child scope: build_env only sets process-wide env vars and must not clobber -RepoRoot.
& $buildEnv | Out-Null

function Resolve-ToolFile([string]$explicit, [string[]]$candidates) {
    $list = @()
    if ($explicit -ne "") { $list += $explicit } else { $list += $candidates }
    foreach ($candidate in $list) {
        if ($candidate -and (Test-Path -LiteralPath $candidate -PathType Leaf)) {
            return (Resolve-Path -LiteralPath $candidate).Path
        }
    }
    return ""
}

function Invoke-ChildProcess([string]$executable, [string[]]$arguments, [string]$logPath) {
    if (-not (Test-Path -LiteralPath $executable -PathType Leaf)) {
        return [pscustomobject]@{ ExitCode = $null; Output = @("executable not found: $executable") }
    }
    $global:LASTEXITCODE = $null
    $output = @()
    try {
        $output = & $executable @arguments 2>&1 | ForEach-Object { "$_" }
        $code = $LASTEXITCODE
    } catch {
        $output = @($output) + @("launch error: $($_.Exception.Message)")
        $code = $null
    }
    if ($logPath -ne "") {
        try { [IO.File]::WriteAllText($logPath, (($output -join "`r`n") + "`r`n"), (New-Object System.Text.UTF8Encoding($false))) } catch {
            $code = $null
            $output = @($output) + @("log write failed: $($_.Exception.Message)")
        }
    }
    return [pscustomobject]@{ ExitCode = $code; Output = @($output) }
}

$skipReasons = New-Object System.Collections.Generic.List[string]

# ---- Rust checks (documented user toolchain; never PATH-only) ----
if (-not $SkipRust) {
    $cargoCandidates = @()
    if ($env:USERPROFILE) { $cargoCandidates += (Join-Path $env:USERPROFILE ".cargo\bin\cargo.exe") }
    if ($env:CARGO_HOME) { $cargoCandidates += (Join-Path $env:CARGO_HOME "bin\cargo.exe") }
    $cargo = Resolve-ToolFile $CargoPath $cargoCandidates
    if ($cargo -eq "") { Stop-HostTest "cargo not found under documented user toolchain (expected %USERPROFILE%\.cargo\bin\cargo.exe)" }
    if (-not (Test-Path -LiteralPath (Join-Path $repoRoot "Cargo.toml") -PathType Leaf)) { Stop-HostTest "Cargo.toml missing" }
    Write-Output "cargo=$cargo"
    # Cargo invokes rustc by name; expose only the resolved toolchain directory to this process.
    $cargoDir = Split-Path -Parent $cargo
    if (($env:PATH -split ';') -notcontains $cargoDir) { $env:PATH = "$cargoDir;$env:PATH" }
    $env:RUST_BACKTRACE = "0"

    $fmt = Invoke-ChildProcess $cargo @("fmt", "--all", "--", "--check") (Join-Path $qaDir "cargo-fmt.log")
    if ($null -eq $fmt.ExitCode -or $fmt.ExitCode -ne 0) { Write-Output "FAIL cargo fmt (exit $($fmt.ExitCode))"; $script:failed = $true } else { Write-Output "PASS cargo fmt" }

    $test = Invoke-ChildProcess $cargo @("test", "--workspace", "--locked", "--offline") (Join-Path $qaDir "cargo-test.log")
    if ($null -eq $test.ExitCode -or $test.ExitCode -ne 0) {
        Write-Output "FAIL cargo test (exit $($test.ExitCode))"
        $script:failed = $true
    } else {
        $joined = ($test.Output -join "`n")
        $matches = [regex]::Matches($joined, 'test result: ok\. (\d+) passed; (\d+) failed; (\d+) ignored')
        if ($matches.Count -eq 0) {
            Write-Output "FAIL cargo test (malformed output: no test result lines)"
            $script:failed = $true
        } else {
            $passed = 0; $failedCount = 0; $ignoredCount = 0
            foreach ($m in $matches) {
                $passed += [int]$m.Groups[1].Value
                $failedCount += [int]$m.Groups[2].Value
                $ignoredCount += [int]$m.Groups[3].Value
            }
            if ($passed -le 0 -or $failedCount -ne 0 -or $ignoredCount -ne 0) {
                Write-Output "FAIL cargo test (passed=$passed failed=$failedCount ignored=$ignoredCount)"
                $script:failed = $true
            } else {
                Write-Output "PASS cargo test: passed=$passed failed=$failedCount ignored=0"
            }
        }
    }

    $clippy = Invoke-ChildProcess $cargo @("clippy", "--workspace", "--all-targets", "--locked", "--offline", "--", "-D", "warnings") (Join-Path $qaDir "cargo-clippy.log")
    if ($null -eq $clippy.ExitCode -or $clippy.ExitCode -ne 0) { Write-Output "FAIL cargo clippy (exit $($clippy.ExitCode))"; $script:failed = $true } else { Write-Output "PASS cargo clippy" }
}

# ---- Android JVM unit tests ----
if (-not $SkipAndroid) {
    $gradle = Resolve-ToolFile $GradlePath @((Join-Path $repoRoot "gradlew.bat"))
    if ($gradle -eq "") { Stop-HostTest "gradlew.bat not found" }
    $wrapperJar = Join-Path $repoRoot "gradle\wrapper\gradle-wrapper.jar"
    if (-not (Test-Path -LiteralPath $wrapperJar -PathType Leaf)) { Stop-HostTest "gradle-wrapper.jar not found" }
    Write-Output "gradle=$gradle"

    $resultsDir = Join-Path $repoRoot "android\app\build\test-results\testDebugUnitTest"
    if (Test-Path -LiteralPath $resultsDir -PathType Container) {
        $old = @(Get-ChildItem -LiteralPath $resultsDir -Filter "TEST-*.xml" -ErrorAction SilentlyContinue)
        foreach ($f in $old) {
            try { Remove-Item -LiteralPath $f.FullName -Force -ErrorAction Stop } catch { Stop-HostTest "cannot remove stale test result: $($f.Name)" }
        }
        $left = @(Get-ChildItem -LiteralPath $resultsDir -Filter "TEST-*.xml" -ErrorAction SilentlyContinue)
        if ($left.Count -gt 0) { Stop-HostTest "stale XML could not be cleared" }
    }
    $runStartUtc = [DateTime]::UtcNow

    $gradleArgs = @(":app:testDebugUnitTest", "--rerun", "--offline", "-Dkotlin.compiler.execution.strategy=in-process", "-Pkotlin.incremental=false")
    if ($AndroidFilter -ne "") { $gradleArgs += @("--tests", $AndroidFilter) }
    $gradleResult = Invoke-ChildProcess $gradle $gradleArgs (Join-Path $qaDir "host-tests.log")
    if ($null -eq $gradleResult.ExitCode -or $gradleResult.ExitCode -ne 0) {
        Write-Output "FAIL Android unit tests (exit $($gradleResult.ExitCode))"
        $script:failed = $true
    } else {
        $xmls = @()
        if (Test-Path -LiteralPath $resultsDir -PathType Container) {
            $xmls = @(Get-ChildItem -LiteralPath $resultsDir -Filter "TEST-*.xml" -ErrorAction SilentlyContinue)
        }
        if ($xmls.Count -eq 0) { Stop-HostTest "Android test results missing or empty" }
        $suites = 0; $tests = 0; $failures = 0; $errors = 0; $skipped = 0
        foreach ($file in $xmls) {
            if ($file.Length -le 0) { Stop-HostTest "empty test result XML: $($file.Name)" }
            if ($file.LastWriteTimeUtc -lt $runStartUtc) { Stop-HostTest "stale test result XML: $($file.Name)" }
            $doc = New-Object System.Xml.XmlDocument
            $doc.XmlResolver = $null
            try { $doc.Load($file.FullName) } catch { Stop-HostTest "unreadable test result XML: $($file.Name)" }
            $root = $doc.DocumentElement
            # PowerShell's XML adapter exposes element attributes as properties; LocalName is the element name.
            if ($null -eq $root -or $root.LocalName -ne "testsuite") { Stop-HostTest "unexpected XML root in $($file.Name)" }
            $pt = 0; $pf = 0; $pe = 0; $ps = 0
            if (-not [int]::TryParse($root.GetAttribute("tests"), [ref]$pt)) { Stop-HostTest "missing tests attribute in $($file.Name)" }
            if (-not [int]::TryParse($root.GetAttribute("failures"), [ref]$pf)) { Stop-HostTest "missing failures attribute in $($file.Name)" }
            if (-not [int]::TryParse($root.GetAttribute("errors"), [ref]$pe)) { Stop-HostTest "missing errors attribute in $($file.Name)" }
            if (-not [int]::TryParse($root.GetAttribute("skipped"), [ref]$ps)) { Stop-HostTest "missing skipped attribute in $($file.Name)" }
            if ($pt -le 0) { Stop-HostTest "zero-test suite XML: $($file.Name)" }
            $suites += 1; $tests += $pt; $failures += $pf; $errors += $pe; $skipped += $ps
        }
        if ($suites -le 0 -or $tests -le 0) { Stop-HostTest "no executed Android tests in results" }
        if ($failures -ne 0 -or $errors -ne 0 -or $skipped -ne 0) {
            Write-Output "FAIL Android unit tests: suites=$suites tests=$tests failures=$failures errors=$errors skipped=$skipped"
            $script:failed = $true
        } else {
            Write-Output "PASS Android unit tests: suites=$suites tests=$tests failures=0 errors=0 skipped=0"
        }
    }
}

if ($SkipRust) { $skipReasons.Add("rust") }
if ($SkipAndroid) { $skipReasons.Add("android") }
if ($AndroidFilter -ne "") { $skipReasons.Add("filtered:$AndroidFilter") }

if ($script:failed) { Write-Output "HOST TESTS: FAIL"; exit 1 }
if ($skipReasons.Count -gt 0) {
    Write-Output ("HOST TESTS: PARTIAL PASS (" + ($skipReasons -join ", ") + ") - not a full source run")
    exit 2
}
Write-Output "HOST TESTS: PASS"
exit 0
