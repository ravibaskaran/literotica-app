# Repeatable credential-free host test command for LitApp.
# Runs Rust fmt/test/clippy and the Android JVM unit-test suite using project-local
# caches via tools/build_env.ps1. No device, credentials, cookies or network calls.
#
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\test_host.ps1
#   powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\test_host.ps1 -SkipRust

param(
    [switch]$SkipRust,
    [switch]$SkipAndroid,
    [string]$AndroidFilter = ""
)

$ErrorActionPreference = "Continue"
$repoRoot = Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $repoRoot
. (Join-Path $PSScriptRoot "build_env.ps1") | Out-Null
$qaDir = Join-Path $repoRoot ".cache\qa"
New-Item -ItemType Directory -Force -Path $qaDir | Out-Null
$log = Join-Path $qaDir "host-tests.log"
$failed = $false

if (-not $SkipRust) {
    $env:RUST_BACKTRACE = "0"
    & cargo fmt --all -- --check *> (Join-Path $qaDir "cargo-fmt.log")
    if ($LASTEXITCODE -ne 0) { Write-Output "FAIL cargo fmt"; $failed = $true } else { Write-Output "PASS cargo fmt" }
    & cargo test --workspace --locked --offline *> (Join-Path $qaDir "cargo-test.log")
    if ($LASTEXITCODE -ne 0) { Write-Output "FAIL cargo test"; $failed = $true } else { Write-Output "PASS cargo test" }
    & cargo clippy --workspace --all-targets --locked --offline -- -D warnings *> (Join-Path $qaDir "cargo-clippy.log")
    if ($LASTEXITCODE -ne 0) { Write-Output "FAIL cargo clippy"; $failed = $true } else { Write-Output "PASS cargo clippy" }
}

if (-not $SkipAndroid) {
    $resultsDir = Join-Path $repoRoot "android\app\build\test-results\testDebugUnitTest"
    if (Test-Path -LiteralPath $resultsDir) {
        Get-ChildItem -LiteralPath $resultsDir -Filter "TEST-*.xml" -ErrorAction SilentlyContinue | Remove-Item -Force -ErrorAction SilentlyContinue
    }
    $gradleArgs = @(":app:testDebugUnitTest", "--rerun", "--offline", "-Dkotlin.compiler.execution.strategy=in-process", "-Pkotlin.incremental=false")
    if ($AndroidFilter -ne "") {
        $gradleArgs += "--tests"
        $gradleArgs += $AndroidFilter
    }
    & .\gradlew.bat @gradleArgs *> $log
    if ($LASTEXITCODE -ne 0) {
        Write-Output "FAIL Android unit tests"
        $failed = $true
    } else {
        $xmls = Get-ChildItem -Path (Join-Path $repoRoot "android\app\build\test-results\testDebugUnitTest") -Filter "TEST-*.xml" -ErrorAction SilentlyContinue
        $suites = 0; $tests = 0; $failures = 0; $errors = 0; $skipped = 0
        foreach ($file in $xmls) {
            $suite = [xml](Get-Content -LiteralPath $file.FullName -Encoding UTF8)
            $suites += 1
            $tests += [int]$suite.testsuite.tests
            $failures += [int]$suite.testsuite.failures
            $errors += [int]$suite.testsuite.errors
            $skipped += [int]$suite.testsuite.skipped
        }
        Write-Output "PASS Android unit tests: suites=$suites tests=$tests failures=$failures errors=$errors skipped=$skipped"
        if ($failures -ne 0 -or $errors -ne 0) { $failed = $true }
    }
}

if ($failed) { Write-Output "HOST TESTS: FAIL"; exit 1 }
Write-Output "HOST TESTS: PASS"
exit 0
