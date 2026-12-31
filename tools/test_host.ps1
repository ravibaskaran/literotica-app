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
#
# Writes a sanitized manifest to <QaDir>\host-test-manifest.json: suite/class names, cargo
# target names and counts only - no absolute paths, usernames, test stdout or credentials.
# The Cargo test target list is checked against the expected workspace targets, so a crate,
# integration test or target that disappears fails instead of silently passing.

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

# Evidence manifest. Written once QaDir is validated, including validation failures after
# that point, so a stale manifest from an earlier run can never be mistaken for this run's results.
$script:manifestPath = ""
$script:manifestWriteError = ""
$script:summary = [ordered]@{
    schema = 1
    generatedUtc = ""
    fullRun = [bool](-not $SkipRust -and -not $SkipAndroid -and $AndroidFilter -eq "")
    cargo = [pscustomobject]@{ ran = $false }
    android = [pscustomobject]@{ ran = $false }
    failures = @()
}

function Add-ManifestFailure([string]$message) {
    $script:summary.failures = @($script:summary.failures) + @([string]$message)
}

function Write-HostTestManifest {
    if ($script:manifestPath -eq "") { return $true }
    try {
        $script:summary.generatedUtc = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
        $json = $script:summary | ConvertTo-Json -Depth 8
        [IO.File]::WriteAllText($script:manifestPath, ($json + "`n"), (New-Object System.Text.UTF8Encoding($false)))
        return $true
    } catch {
        # Keep the error off the return stream: a string plus $false is truthy in PowerShell.
        $script:manifestWriteError = [string]$_.Exception.Message
        return $false
    }
}

function Stop-HostTest([string]$message, [int]$code = 1) {
    Add-ManifestFailure $message
    if ($script:manifestPath -ne "") {
        if (Write-HostTestManifest) {
            Write-Output "manifest=$($script:manifestPath)"
        } else {
            Write-Output "FAIL host test manifest write: $($script:manifestWriteError)"
        }
    }
    Write-Output "HOST TESTS: FAIL - $message"
    exit $code
}

$scriptDir = $PSScriptRoot
$repoRoot = if ($RepoRoot -ne "") { $RepoRoot } else { Split-Path -Parent $scriptDir }
if (-not (Test-Path -LiteralPath $repoRoot -PathType Container)) { Stop-HostTest "repo root not found: $repoRoot" }
Set-Location -LiteralPath $repoRoot

$qaDir = if ($QaDir -ne "") { $QaDir } else { Join-Path $repoRoot ".cache\qa" }
try { New-Item -ItemType Directory -Force -Path $qaDir -ErrorAction Stop | Out-Null } catch { Stop-HostTest "cannot create QA dir: $($_.Exception.Message)" }
if (-not (Test-Path -LiteralPath $qaDir -PathType Container)) { Stop-HostTest "QA dir is not a directory: $qaDir" }

$script:manifestPath = Join-Path $qaDir "host-test-manifest.json"
# Drop the previous run's manifest before any check can fail, so no early exit can leave a
# manifest that describes results this run did not produce.
if (Test-Path -LiteralPath $script:manifestPath) {
    try {
        Remove-Item -LiteralPath $script:manifestPath -Force -ErrorAction Stop
    } catch {
        Stop-HostTest "cannot remove stale manifest: $($_.Exception.Message)"
    }
}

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
    if ($null -eq $fmt.ExitCode -or $fmt.ExitCode -ne 0) { Write-Output "FAIL cargo fmt (exit $($fmt.ExitCode))"; Add-ManifestFailure "cargo fmt failed"; $script:failed = $true } else { Write-Output "PASS cargo fmt" }

    # Expected workspace test targets, keyed as kind:crate:source (doctest:crate). Adding a
    # crate or integration test file is reported as a note; a target that disappears fails.
    # Update this list when a crate, target or integration test file is renamed or added.
    $expectedCargoTargets = @(
        "unittests:litapp_core:src/lib.rs",
        "unittests:litapp_ffi:src/lib.rs",
        "tests:api_flow:tests/api_flow.rs",
        "tests:cover_vectors:tests/cover_vectors.rs",
        "tests:live_partial:tests/live_partial.rs",
        "tests:long_chapter:tests/long_chapter.rs",
        "tests:reading_journal:tests/reading_journal.rs",
        "tests:recovery_backup:tests/recovery_backup.rs",
        "tests:store_flow:tests/store_flow.rs",
        "tests:upgrade_migration:tests/upgrade_migration.rs",
        "doctest:litapp_core",
        "doctest:litapp_ffi"
    )
    # Floor, not an exact count: catches mass loss without failing every added test.
    $minRustPassed = 110

    $test = Invoke-ChildProcess $cargo @("test", "--workspace", "--locked", "--offline") (Join-Path $qaDir "cargo-test.log")
    if ($null -eq $test.ExitCode -or $test.ExitCode -ne 0) {
        Write-Output "FAIL cargo test (exit $($test.ExitCode))"
        Add-ManifestFailure "cargo test exited nonzero"
        $script:summary.cargo = [pscustomobject]@{ ran = $true; exitCode = $test.ExitCode }
        $script:failed = $true
    } else {
        $joined = ($test.Output -join "`n")
        $resultLines = [regex]::Matches($joined, 'test result: ok\. (\d+) passed; (\d+) failed; (\d+) ignored')
        if ($resultLines.Count -eq 0) {
            Write-Output "FAIL cargo test (malformed output: no test result lines)"
            Add-ManifestFailure "cargo test malformed output"
            $script:summary.cargo = [pscustomobject]@{ ran = $true; exitCode = $test.ExitCode; malformed = $true }
            $script:failed = $true
        } else {
            $passed = 0; $failedCount = 0; $ignoredCount = 0
            foreach ($m in $resultLines) {
                $passed += [int]$m.Groups[1].Value
                $failedCount += [int]$m.Groups[2].Value
                $ignoredCount += [int]$m.Groups[3].Value
            }
            # Pair every "test result" line with the target announced immediately before it.
            $targets = New-Object System.Collections.Generic.List[object]
            $current = $null
            foreach ($line in $test.Output) {
                # Cargo prints "Running unittests src\lib.rs (...)" but "Running tests\api_flow.rs (...)":
                # the kind label is fused with the integration-test path by its backslash.
                if ($line -match '^\s*Running\s+(unittests\s+)?(\S+)\s+\(([^)]*)\)') {
                    $kind = if ($Matches[1]) { "unittests" } else { "tests" }
                    $source = $Matches[2] -replace '\\', '/'
                    $stem = (($Matches[3] -split '[\\/]')[-1]) -replace '\.exe$', ''
                    $crate = $stem -replace '-[0-9a-fA-F]{8,}$', ''
                    $current = [pscustomobject]@{ target = ("{0}:{1}:{2}" -f $kind, $crate, $source); kind = $kind; tests = 0; passed = 0; failed = 0; ignored = 0 }
                    $targets.Add($current)
                } elseif ($line -match '^\s*Doc-tests\s+(\S+)\s*$') {
                    $current = [pscustomobject]@{ target = ("doctest:{0}" -f $Matches[1]); kind = "doctest"; tests = 0; passed = 0; failed = 0; ignored = 0 }
                    $targets.Add($current)
                } elseif ($null -ne $current -and $line -match '^test result: (?:ok|FAILED)\. (\d+) passed; (\d+) failed; (\d+) ignored') {
                    $current.passed = [int]$Matches[1]
                    $current.failed = [int]$Matches[2]
                    $current.ignored = [int]$Matches[3]
                    $current.tests = [int]$Matches[1] + [int]$Matches[2] + [int]$Matches[3]
                    $current = $null
                }
            }
            $seenTargets = @($targets | ForEach-Object { $_.target })
            $missingTargets = @($expectedCargoTargets | Where-Object { $seenTargets -notcontains $_ })
            $extraTargets = @($seenTargets | Where-Object { $expectedCargoTargets -notcontains $_ })
            $emptyTargets = @($targets | Where-Object { $_.kind -ne "doctest" -and $_.tests -le 0 } | ForEach-Object { $_.target })
            $script:summary.cargo = [pscustomobject]@{
                ran = $true
                passed = $passed
                failed = $failedCount
                ignored = $ignoredCount
                minimumPassed = $minRustPassed
                expectedTargets = @($expectedCargoTargets)
                missingTargets = @($missingTargets)
                # .ToArray(): @($list) inside a hashtable literal throws "Argument types do not match".
                targets = $targets.ToArray()
            }
            if ($missingTargets.Count -gt 0) {
                Write-Output ("FAIL cargo test targets (missing: " + ($missingTargets -join ", ") + ")")
                Add-ManifestFailure "cargo test targets missing"
                $script:failed = $true
            }
            if ($emptyTargets.Count -gt 0) {
                Write-Output ("FAIL cargo test targets (zero tests: " + ($emptyTargets -join ", ") + ")")
                Add-ManifestFailure "cargo test target reported zero tests"
                $script:failed = $true
            }
            if ($extraTargets.Count -gt 0) {
                Write-Output ("NOTE cargo test target(s) not in the expected list: " + ($extraTargets -join ", "))
            }
            if ($passed -le 0 -or $failedCount -ne 0 -or $ignoredCount -ne 0) {
                Write-Output "FAIL cargo test (passed=$passed failed=$failedCount ignored=$ignoredCount)"
                Add-ManifestFailure "cargo test totals"
                $script:failed = $true
            } else {
                Write-Output "PASS cargo test: passed=$passed failed=$failedCount ignored=0 targets=$($targets.Count)/$($expectedCargoTargets.Count)"
                if ($script:summary.fullRun -and $passed -lt $minRustPassed) {
                    Write-Output "FAIL cargo test (passed=$passed below expected minimum $minRustPassed)"
                    Add-ManifestFailure "cargo test total below minimum"
                    $script:failed = $true
                }
            }
        }
    }

    $clippy = Invoke-ChildProcess $cargo @("clippy", "--workspace", "--all-targets", "--locked", "--offline", "--", "-D", "warnings") (Join-Path $qaDir "cargo-clippy.log")
    if ($null -eq $clippy.ExitCode -or $clippy.ExitCode -ne 0) { Write-Output "FAIL cargo clippy (exit $($clippy.ExitCode))"; Add-ManifestFailure "cargo clippy failed"; $script:failed = $true } else { Write-Output "PASS cargo clippy" }
}

# ---- Android JVM unit tests ----
if (-not $SkipAndroid) {
    $gradle = Resolve-ToolFile $GradlePath @((Join-Path $repoRoot "gradlew.bat"))
    if ($gradle -eq "") { Stop-HostTest "gradlew.bat not found" }
    $wrapperJar = Join-Path $repoRoot "gradle\wrapper\gradle-wrapper.jar"
    if (-not (Test-Path -LiteralPath $wrapperJar -PathType Leaf)) { Stop-HostTest "gradle-wrapper.jar not found" }
    Write-Output "gradle=$gradle"

    $resultsDir = Join-Path $repoRoot "android\app\build\test-results\testDebugUnitTest"
    # Floors, not exact counts, and enforced on a full run only (a partial/filtered run already
    # exits 2). They catch mass loss without failing every added suite or test.
    $minAndroidSuites = 120
    $minAndroidTests = 1050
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
        Add-ManifestFailure "android unit tests exited nonzero"
        $script:failed = $true
    } else {
        $xmls = @()
        if (Test-Path -LiteralPath $resultsDir -PathType Container) {
            $xmls = @(Get-ChildItem -LiteralPath $resultsDir -Filter "TEST-*.xml" -ErrorAction SilentlyContinue)
        }
        if ($xmls.Count -eq 0) { Stop-HostTest "Android test results missing or empty" }
        $suites = 0; $tests = 0; $failures = 0; $errors = 0; $skipped = 0
        $suiteList = New-Object System.Collections.Generic.List[object]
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
            # Class name only; the file name is a fallback and also carries no directory.
            $suiteName = $root.GetAttribute("name")
            if ([string]::IsNullOrWhiteSpace($suiteName)) { $suiteName = ($file.BaseName -replace '^TEST-', '') }
            $suiteList.Add([pscustomobject]@{ name = $suiteName; tests = $pt; failures = $pf; errors = $pe; skipped = $ps })
            $suites += 1; $tests += $pt; $failures += $pf; $errors += $pe; $skipped += $ps
        }
        if ($suites -le 0 -or $tests -le 0) { Stop-HostTest "no executed Android tests in results" }
        $script:summary.android = [pscustomobject]@{
            ran = $true
            suiteCount = $suites
            testCount = $tests
            failures = $failures
            errors = $errors
            skipped = $skipped
            filtered = [bool]($AndroidFilter -ne "")
            minimumSuites = $minAndroidSuites
            minimumTests = $minAndroidTests
            suites = @($suiteList | Sort-Object name)
        }
        if ($script:summary.fullRun -and ($suites -lt $minAndroidSuites -or $tests -lt $minAndroidTests) -and
            $failures -eq 0 -and $errors -eq 0 -and $skipped -eq 0) {
            Write-Output "FAIL Android unit tests (suites=$suites tests=$tests below expected minimum $minAndroidSuites/$minAndroidTests)"
            Add-ManifestFailure "android suites or tests below expected minimum"
            $script:failed = $true
        } elseif ($failures -ne 0 -or $errors -ne 0 -or $skipped -ne 0) {
            Write-Output "FAIL Android unit tests: suites=$suites tests=$tests failures=$failures errors=$errors skipped=$skipped"
            Add-ManifestFailure "android failures, errors or skipped tests"
            $script:failed = $true
        } else {
            Write-Output "PASS Android unit tests: suites=$suites tests=$tests failures=0 errors=0 skipped=0"
        }
    }
}

if ($SkipRust) { $skipReasons.Add("rust") }
if ($SkipAndroid) { $skipReasons.Add("android") }
if ($AndroidFilter -ne "") { $skipReasons.Add("filtered:$AndroidFilter") }

if (Write-HostTestManifest) {
    Write-Output "manifest=$($script:manifestPath)"
} else {
    Write-Output "FAIL host test manifest write: $($script:manifestWriteError)"
    $script:failed = $true
}

if ($script:failed) { Write-Output "HOST TESTS: FAIL"; exit 1 }
if ($skipReasons.Count -gt 0) {
    Write-Output ("HOST TESTS: PARTIAL PASS (" + ($skipReasons -join ", ") + ") - not a full source run")
    exit 2
}
Write-Output "HOST TESTS: PASS"
exit 0
