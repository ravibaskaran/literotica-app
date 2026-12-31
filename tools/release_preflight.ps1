<#
.SYNOPSIS
    Fail-closed native-to-APK preflight for LitApp release APKs.

.DESCRIPTION
    Rebuilds litapp-ffi for arm64-v8a from the current Rust source using a fresh
    CARGO_TARGET_DIR and tools/build_native.ps1 (locked, offline release), writes
    the result into a fresh output directory, and verifies that:
      - the existing android/app/src/main/jniLibs/arm64-v8a/liblitapp_ffi.so is
        unchanged and byte-identical to the fresh build;
      - lib/arm64-v8a/liblitapp_ffi.so inside the APK is byte-identical to the
        fresh build (no stripping is configured, so byte-exact is expected);
      - aapt2 reports package com.litapp, abi arm64-v8a, and optional expected
        versionCode/versionName.
    tools/build_native.ps1 also validates the JNI export and 16 KiB LOAD alignment.

    -FreshTargetDir and -FreshOutputDir must be strict descendants of
    <repo>\.cache\release-preflight. Relative paths resolve from the repo root.
    Existing staging files are never written by this script.

.PARAMETER ApkPath
    Signed release APK to inspect. Required. Relative paths resolve from the repo root.

.PARAMETER ExpectedVersionCode
    Optional expected integer versionCode. 0 (the default) disables the check.

.PARAMETER ExpectedVersionName
    Optional expected versionName, e.g. 0.4.9. Empty (the default) disables the check.

.PARAMETER FreshTargetDir
    Optional fresh CARGO_TARGET_DIR, under <repo>\.cache\release-preflight.
    Default: <repo>\.cache\release-preflight\native

.PARAMETER FreshOutputDir
    Optional output directory for the fresh native build, under
    <repo>\.cache\release-preflight. Default: <repo>\.cache\release-preflight\jniLibs

.PARAMETER CargoPath
    Optional explicit cargo executable. Default resolution uses the documented
    user toolchain (%USERPROFILE%\.cargo\bin\cargo.exe, then CARGO_HOME), never
    bare PATH, and the resolved absolute path is forwarded to build_native.ps1.

.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\release_preflight.ps1 `
      -ApkPath .\.cache\release\litapp-0.4.9-arm64-v8a-signed.apk `
      -ExpectedVersionCode 19 -ExpectedVersionName 0.4.9

.NOTES
    Exits 0 only on PASS. Prints FAIL with hashes, sizes and the failing check on
    any error. No timestamps are accepted as provenance.
#>

param(
    [string]$ApkPath = "",
    [int]$ExpectedVersionCode = 0,
    [string]$ExpectedVersionName = "",
    [string]$FreshTargetDir = "",
    [string]$FreshOutputDir = "",
    [string]$CargoPath = "",
    [string]$ExpectedSigner = "97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0"
)

$ErrorActionPreference = "Stop"

function Resolve-CargoExecutable([string]$explicit) {
    $candidates = @()
    if ($explicit -ne "") {
        $candidates += $explicit
    } else {
        if ($env:USERPROFILE) { $candidates += (Join-Path $env:USERPROFILE ".cargo\bin\cargo.exe") }
        if ($env:CARGO_HOME) { $candidates += (Join-Path $env:CARGO_HOME "bin\cargo.exe") }
    }
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path -LiteralPath $candidate -PathType Leaf)) {
            return (Resolve-Path -LiteralPath $candidate).Path
        }
    }
    if ($explicit -ne "") { throw "cargo not found at -CargoPath: $explicit" }
    throw "cargo not found under documented user toolchain (expected %USERPROFILE%\.cargo\bin\cargo.exe); pass -CargoPath"
}

function Get-Sha256([string]$path) {
    return (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash.ToUpperInvariant()
}

function Get-AttributesOrNull([string]$path) {
    try {
        return [System.IO.File]::GetAttributes($path)
    } catch [System.IO.FileNotFoundException] {
        return $null
    } catch [System.IO.DirectoryNotFoundException] {
        return $null
    }
}

function Resolve-RepoPath([string]$path) {
    if ([System.IO.Path]::IsPathRooted($path)) {
        return [System.IO.Path]::GetFullPath($path).TrimEnd('\')
    }
    return [System.IO.Path]::GetFullPath((Join-Path $repoRoot $path)).TrimEnd('\')
}

function Assert-NoReparseComponents([string]$fullPath, [string]$rootPath) {
    $root = [System.IO.Path]::GetFullPath($rootPath).TrimEnd('\')
    $full = [System.IO.Path]::GetFullPath($fullPath).TrimEnd('\')
    $rootAttr = Get-AttributesOrNull $root
    if ($null -eq $rootAttr) { throw "path root not found: $root" }
    if (($rootAttr -band [System.IO.FileAttributes]::ReparsePoint) -ne 0) {
        throw "refusing reparse point/link at repository root: $root"
    }
    if (-not $full.StartsWith($root + '\', [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "path is outside repository root: $full"
    }
    $relative = $full.Substring($root.Length).TrimStart('\')
    $current = $root
    foreach ($segment in @($relative -split '[\\/]+' | Where-Object { $_ -ne '' })) {
        $current = Join-Path $current $segment
        $attr = Get-AttributesOrNull $current
        if ($null -ne $attr -and (($attr -band [System.IO.FileAttributes]::ReparsePoint) -ne 0)) {
            throw "refusing reparse point/junction/symlink in path: $current"
        }
    }
}

function Assert-StrictDescendant([string]$fullPath, [string]$basePath, [string]$label) {
    $full = [System.IO.Path]::GetFullPath($fullPath).TrimEnd('\')
    $base = [System.IO.Path]::GetFullPath($basePath).TrimEnd('\')
    if (-not $full.StartsWith($base + '\', [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "$label must be under $base (got $full)"
    }
    return $full
}

function Assert-NoReparseTree([string]$dirPath) {
    $attr = Get-AttributesOrNull $dirPath
    if ($null -eq $attr) { return }
    if (($attr -band [System.IO.FileAttributes]::ReparsePoint) -ne 0) {
        throw "refusing reparse point/link at $dirPath"
    }
    if (($attr -band [System.IO.FileAttributes]::Directory) -eq 0) {
        throw "expected directory at $dirPath"
    }
    $stack = New-Object System.Collections.Stack
    $stack.Push($dirPath)
    while ($stack.Count -gt 0) {
        $current = $stack.Pop()
        foreach ($item in @(Get-ChildItem -LiteralPath $current -Force)) {
            if (($item.Attributes -band [System.IO.FileAttributes]::ReparsePoint) -ne 0) {
                throw "refusing reparse point/link inside fresh directory: $($item.FullName)"
            }
            if ($item.PSIsContainer) { $stack.Push($item.FullName) }
        }
    }
}

function Reset-FreshDirectory([string]$fullPath, [string]$label) {
    $attr = Get-AttributesOrNull $fullPath
    if ($null -ne $attr) {
        Assert-NoReparseTree $fullPath
        Remove-Item -LiteralPath $fullPath -Recurse -Force
    }
    New-Item -ItemType Directory -Force -Path $fullPath | Out-Null
}

function Test-FileBytesEqual([string]$leftPath, [string]$rightPath) {
    $left = [System.IO.File]::ReadAllBytes($leftPath)
    $right = [System.IO.File]::ReadAllBytes($rightPath)
    if ($left.Length -ne $right.Length) { return $false }
    for ($i = 0; $i -lt $left.Length; $i++) {
        if ($left[$i] -ne $right[$i]) { return $false }
    }
    return $true
}

function Invoke-Tool([string]$toolPath, [string[]]$arguments) {
    $oldPreference = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        $lines = @(& $toolPath @arguments 2>&1 | ForEach-Object { $_.ToString() })
        $exitCode = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $oldPreference
    }
    return [pscustomobject]@{ ExitCode = $exitCode; Text = ($lines -join "`n") }
}

$exitCode = 1
try {
    if ($ExpectedVersionCode -lt 0) { throw "-ExpectedVersionCode must be 0 (unset) or positive" }

    $repoRoot = [System.IO.Path]::GetFullPath((Split-Path -Parent $PSScriptRoot)).TrimEnd('\')
    $toolsDir = Join-Path $repoRoot "tools"
    if (-not [System.IO.Path]::GetFullPath($PSScriptRoot).TrimEnd('\').Equals($toolsDir, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "script must run from the repository tools directory: $PSScriptRoot"
    }
    foreach ($marker in @(".git", "Cargo.toml", "android\app\build.gradle.kts", "tools\build_native.ps1")) {
        if (-not (Test-Path -LiteralPath (Join-Path $repoRoot $marker))) {
            throw "repository root verification failed: missing $marker under $repoRoot"
        }
    }
    $repoAttr = Get-AttributesOrNull $repoRoot
    if ($null -eq $repoAttr -or (($repoAttr -band [System.IO.FileAttributes]::ReparsePoint) -ne 0)) {
        throw "repository root is missing or a reparse point: $repoRoot"
    }
    Write-Output "Repository root verified: $repoRoot"

    if ([string]::IsNullOrWhiteSpace($ApkPath)) { throw "-ApkPath is required" }
    $apkFull = Resolve-RepoPath $ApkPath
    if (-not (Test-Path -LiteralPath $apkFull -PathType Leaf)) { throw "APK not found: $apkFull" }
    $apkAttr = Get-AttributesOrNull $apkFull
    if (($apkAttr -band [System.IO.FileAttributes]::ReparsePoint) -ne 0) {
        throw "refusing reparse point/link as APK: $apkFull"
    }
    $apkItem = Get-Item -LiteralPath $apkFull -Force
    if ($apkItem.Length -le 0) { throw "APK is empty: $apkFull" }

    $stagingPath = Join-Path $repoRoot "android\app\src\main\jniLibs\arm64-v8a\liblitapp_ffi.so"
    if (-not (Test-Path -LiteralPath $stagingPath -PathType Leaf)) {
        throw "staging native library is missing: $stagingPath"
    }
    Assert-NoReparseComponents $stagingPath $repoRoot
    $stagingItemBefore = Get-Item -LiteralPath $stagingPath -Force
    $stagingHashBefore = Get-Sha256 $stagingPath
    $stagingLengthBefore = $stagingItemBefore.Length
    $stagingWriteTimeTicksBefore = $stagingItemBefore.LastWriteTimeUtc.Ticks

    $preflightBase = Join-Path $repoRoot ".cache\release-preflight"
    $targetInput = if ([string]::IsNullOrWhiteSpace($FreshTargetDir)) { Join-Path $preflightBase "native" } else { Resolve-RepoPath $FreshTargetDir }
    $outputInput = if ([string]::IsNullOrWhiteSpace($FreshOutputDir)) { Join-Path $preflightBase "jniLibs" } else { Resolve-RepoPath $FreshOutputDir }
    $targetFull = Assert-StrictDescendant $targetInput $preflightBase "-FreshTargetDir"
    $outputFull = Assert-StrictDescendant $outputInput $preflightBase "-FreshOutputDir"
    if ($targetFull.Equals($outputFull, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "-FreshTargetDir and -FreshOutputDir must be different directories"
    }
    if ($targetFull.StartsWith($outputFull + '\', [System.StringComparison]::OrdinalIgnoreCase) -or
        $outputFull.StartsWith($targetFull + '\', [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "-FreshTargetDir and -FreshOutputDir must not be nested"
    }
    Assert-NoReparseComponents $targetFull $repoRoot
    Assert-NoReparseComponents $outputFull $repoRoot

    . (Join-Path $PSScriptRoot "build_env.ps1") | Out-Null
    $aapt2 = Join-Path (Join-Path $env:ANDROID_HOME "build-tools\36.0.0") "aapt2.exe"
    if (-not (Test-Path -LiteralPath $aapt2)) { throw "Required tool not found: $aapt2" }
    $buildNative = Join-Path $PSScriptRoot "build_native.ps1"
    if (-not (Test-Path -LiteralPath $buildNative)) { throw "Required tool not found: $buildNative" }
    $resolvedCargo = Resolve-CargoExecutable $CargoPath
    Write-Output "cargo=$resolvedCargo"

    Write-Output "Resetting fresh target/output directories under $preflightBase"
    Reset-FreshDirectory $targetFull "-FreshTargetDir"
    Reset-FreshDirectory $outputFull "-FreshOutputDir"

    $previousCargoTarget = $env:CARGO_TARGET_DIR
    try {
        $env:CARGO_TARGET_DIR = $targetFull
        Write-Output "Building fresh arm64-v8a release native library (CARGO_TARGET_DIR=$targetFull)..."
        & $buildNative -Abi "arm64-v8a" -Api "26" -OutputDir $outputFull -CargoPath $resolvedCargo
    } finally {
        if ($null -eq $previousCargoTarget) {
            Remove-Item Env:CARGO_TARGET_DIR -ErrorAction SilentlyContinue
        } else {
            $env:CARGO_TARGET_DIR = $previousCargoTarget
        }
    }

    $freshPath = Join-Path $outputFull "liblitapp_ffi.so"
    if (-not (Test-Path -LiteralPath $freshPath -PathType Leaf)) {
        throw "fresh native build did not produce $freshPath"
    }
    $freshItem = Get-Item -LiteralPath $freshPath -Force
    $freshHash = Get-Sha256 $freshPath
    $freshLength = $freshItem.Length

    $stagingItemAfter = Get-Item -LiteralPath $stagingPath -Force
    $stagingHashAfter = Get-Sha256 $stagingPath
    Write-Output "Fresh native build: $freshPath"
    Write-Output "  size:   $freshLength bytes"
    Write-Output "  sha256: $freshHash"
    Write-Output "jniLibs staging:    $stagingPath"
    Write-Output "  size:   $($stagingItemAfter.Length) bytes"
    Write-Output "  sha256: $stagingHashAfter"

    if ($stagingHashAfter -ne $stagingHashBefore -or $stagingItemAfter.Length -ne $stagingLengthBefore -or
        $stagingItemAfter.LastWriteTimeUtc.Ticks -ne $stagingWriteTimeTicksBefore) {
        throw "jniLibs staging was modified during preflight; build_native must leave staging untouched"
    }
    if ($stagingItemAfter.Length -ne $freshLength -or $stagingHashAfter -ne $freshHash -or
        -not (Test-FileBytesEqual $stagingPath $freshPath)) {
        throw ("staging native library is stale or differs from fresh build (no stripping configured; byte-exact required): " +
            "staging=$stagingHashAfter ($($stagingItemAfter.Length) bytes), fresh=$freshHash ($freshLength bytes)")
    }
    Write-Output "Staging matches fresh native build (byte-exact)."

    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $entryName = "lib/arm64-v8a/liblitapp_ffi.so"
    $extractPath = Join-Path $env:TEMP ("release-preflight-" + [guid]::NewGuid().ToString("N") + ".so")
    $apkLibHash = ""
    $apkLibLength = 0
    $zip = [System.IO.Compression.ZipFile]::OpenRead($apkFull)
    try {
        $entries = @($zip.Entries | Where-Object { $_.FullName -ceq $entryName })
        if ($entries.Count -ne 1) {
            throw "APK must contain exactly one $entryName entry (found $($entries.Count)): $apkFull"
        }
        try {
            [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entries[0], $extractPath, $true)
            $extractedItem = Get-Item -LiteralPath $extractPath -Force
            $apkLibLength = $extractedItem.Length
            $apkLibHash = Get-Sha256 $extractPath
            $bytesEqual = Test-FileBytesEqual $extractPath $freshPath
        } finally {
            if (Test-Path -LiteralPath $extractPath) { Remove-Item -LiteralPath $extractPath -Force }
        }
    } finally {
        $zip.Dispose()
    }
    Write-Output "APK packaged library: $entryName in $apkFull"
    Write-Output "  size:   $apkLibLength bytes"
    Write-Output "  sha256: $apkLibHash"
    if ($apkLibLength -ne $freshLength -or $apkLibHash -ne $freshHash -or -not $bytesEqual) {
        throw ("APK packaged $entryName does not match fresh native build; no stripping is configured, so byte-exact match is expected: " +
            "apk=$apkLibHash ($apkLibLength bytes), fresh=$freshHash ($freshLength bytes)")
    }
    Write-Output "APK packaged library matches fresh native build (byte-exact)."

    $apksigner = Join-Path (Join-Path $env:ANDROID_HOME "build-tools\36.0.0") "apksigner.bat"
    if (-not (Test-Path -LiteralPath $apksigner)) { throw "Required tool not found: $apksigner" }
    $signerCheck = Invoke-Tool $apksigner @("verify", "--print-certs", $apkFull)
    if ($signerCheck.ExitCode -ne 0) {
        throw "apksigner verification failed (exit $($signerCheck.ExitCode)): $($signerCheck.Text)"
    }
    $signerMatches = [regex]::Matches($signerCheck.Text, "certificate SHA-256 digest: ([0-9a-fA-F]{64})")
    if ($signerMatches.Count -ne 1) {
        throw "expected exactly one signer certificate in APK, found $($signerMatches.Count)"
    }
    $actualSigner = $signerMatches[0].Groups[1].Value.ToLowerInvariant()
    if ($actualSigner -cne $ExpectedSigner.ToLowerInvariant()) {
        throw "APK signer certificate mismatch: actual=$actualSigner expected=$($ExpectedSigner.ToLowerInvariant())"
    }
    Write-Output "APK signer: $actualSigner"

    $badging = Invoke-Tool $aapt2 @("dump", "badging", $apkFull)
    if ($badging.ExitCode -ne 0) {
        throw "aapt2 dump badging failed (exit $($badging.ExitCode)): $($badging.Text)"
    }
    if ($badging.Text -notmatch "package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'") {
        throw "could not read package/version metadata from APK via aapt2: $apkFull"
    }
    $packageName = $Matches[1]
    $versionCodeText = $Matches[2]
    $versionName = $Matches[3]
    if ($packageName -cne "com.litapp") {
        throw "APK package is '$packageName', expected 'com.litapp'"
    }
    $parsedVersionCode = 0
    if (-not [int]::TryParse($versionCodeText, [ref]$parsedVersionCode) -or $parsedVersionCode -le 0) {
        throw "APK versionCode is invalid: '$versionCodeText'"
    }
    if ([string]::IsNullOrWhiteSpace($versionName)) { throw "APK versionName is empty" }
    if ($badging.Text -notmatch "native-code: '([^']+)'") {
        throw "could not read native-code ABI from APK via aapt2: $apkFull"
    }
    $abi = $Matches[1]
    if ($abi -cne "arm64-v8a") {
        throw "APK native-code ABI is '$abi', expected 'arm64-v8a'"
    }
    if ($ExpectedVersionCode -ne 0 -and $parsedVersionCode -ne $ExpectedVersionCode) {
        throw "APK versionCode is $parsedVersionCode, expected $ExpectedVersionCode"
    }
    if (-not [string]::IsNullOrWhiteSpace($ExpectedVersionName) -and $versionName -cne $ExpectedVersionName) {
        throw "APK versionName is '$versionName', expected '$ExpectedVersionName'"
    }
    Write-Output "APK identity: package=$packageName versionCode=$parsedVersionCode versionName=$versionName abi=$abi"

    $apkHash = Get-Sha256 $apkFull
    $apkLengthFinal = (Get-Item -LiteralPath $apkFull -Force).Length
    Write-Output ("PASS: release preflight for {0} ({1} bytes, sha256 {2}, versionCode {3}, versionName {4})" -f $apkFull, $apkLengthFinal, $apkHash, $parsedVersionCode, $versionName)
    Write-Output ("PASS: fresh native liblitapp_ffi.so sha256 {0} ({1} bytes) matches staging and APK packaged bytes" -f $freshHash, $freshLength)
    $exitCode = 0
} catch {
    Write-Output ("FAIL: " + $_.Exception.Message)
    $exitCode = 1
}
exit $exitCode
