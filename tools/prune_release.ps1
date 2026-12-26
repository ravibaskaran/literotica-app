<#
.SYNOPSIS
    Latest-only retention for LitApp release artifacts.

.DESCRIPTION
    Operates ONLY on direct regular files in <repo>\.cache\release. Never recurses,
    never uses wildcards, and refuses subdirectories, reparse points, junctions,
    symlinks or an alternate release directory.

    Default mode is a dry run: it verifies the newest LitApp signed APK by manifest
    versionCode (not modification time), requires a complete keep set (APK, matching
    checksum manifest, R8 mapping .txt and .prt), verifies package com.litapp,
    versionCode/versionName, arm64-v8a, signer
    97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0, apksigner,
    16 KiB zipalign, and checksum values against the APK and packaged native library.
    It prints KEEP, REMOVE and UNKNOWN (untouched) files with byte totals.

    -Apply requires installation proof from the caller after adb verification:
    -InstalledDigest <sha256>. It re-enumerates, re-verifies identities and keep
    hashes, deletes confirmed superseded files with literal Remove-Item paths,
    then re-enumerates and verifies the retained set.

.PARAMETER ReleaseDir
    Optional path; must resolve to the exact scoped <repo>\.cache\release directory.
    Relative paths resolve from the repo root.

.PARAMETER Apply
    Apply deletions. Without this switch the script is a read-only dry run.

.PARAMETER ExpectedVersionCode
    Optional expected selected versionCode. 0 (default) disables the check.

.PARAMETER ExpectedVersionName
    Optional expected selected versionName. Empty (default) disables the check.

.PARAMETER InstalledDigest
    SHA-256 of the APK verified as installed on the device. Required for -Apply unless
    -InstalledVersionCode is supplied; must match the selected APK.

.PARAMETER InstalledVersionCode
    Deprecated/ignored for -Apply; retained only for command compatibility. A matching
    -InstalledDigest is always required for -Apply.

.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\prune_release.ps1

.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\prune_release.ps1 `
      -Apply -InstalledDigest <64-hex sha256 of installed APK>

.NOTES
    Unknown files are reported separately and never deleted. Exit code is 0 only
    when verification succeeds and (in -Apply mode) the retained set verifies.
#>

param(
    [string]$ReleaseDir = "",
    [switch]$Apply,
    [int]$ExpectedVersionCode = 0,
    [string]$ExpectedVersionName = "",
    [string]$InstalledDigest = "",
    [int]$InstalledVersionCode = 0
)

$ErrorActionPreference = "Stop"

$repoRoot = [System.IO.Path]::GetFullPath((Split-Path -Parent $PSScriptRoot)).TrimEnd('\')
$expectedReleaseDir = [System.IO.Path]::GetFullPath((Join-Path $repoRoot ".cache\release")).TrimEnd('\')
$expectedPackage = "com.litapp"
$expectedAbi = "arm64-v8a"
$expectedSigner = "97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0"
$libEntryName = "lib/arm64-v8a/liblitapp_ffi.so"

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

function Resolve-ScopedReleaseDirectory([string]$requestedPath) {
    if (-not (Test-Path -LiteralPath (Join-Path $repoRoot ".git"))) {
        throw "repository root verification failed: missing .git under $repoRoot"
    }
    $candidate = if ([string]::IsNullOrWhiteSpace($requestedPath)) {
        $expectedReleaseDir
    } elseif ([System.IO.Path]::IsPathRooted($requestedPath)) {
        [System.IO.Path]::GetFullPath($requestedPath).TrimEnd('\')
    } else {
        [System.IO.Path]::GetFullPath((Join-Path $repoRoot $requestedPath)).TrimEnd('\')
    }
    if (-not (Test-Path -LiteralPath $candidate -PathType Container)) {
        throw "release directory not found: $candidate"
    }
    $resolved = [System.IO.Path]::GetFullPath((Resolve-Path -LiteralPath $candidate).ProviderPath).TrimEnd('\')
    if (-not $resolved.Equals($expectedReleaseDir, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "refusing release directory outside scoped path $expectedReleaseDir (got $resolved)"
    }
    Assert-NoReparseComponents $resolved $repoRoot
    return $resolved
}

function Get-DirectReleaseFiles([string]$dir) {
    $dirFull = [System.IO.Path]::GetFullPath($dir).TrimEnd('\')
    $result = @()
    foreach ($item in @(Get-ChildItem -LiteralPath $dirFull -Force)) {
        $full = [System.IO.Path]::GetFullPath($item.FullName)
        $parent = [System.IO.Path]::GetDirectoryName($full).TrimEnd('\')
        if (-not $parent.Equals($dirFull, [System.StringComparison]::OrdinalIgnoreCase)) {
            throw "release entry is not a direct child of $dirFull : $full"
        }
        $attr = [System.IO.File]::GetAttributes($full)
        if (($attr -band [System.IO.FileAttributes]::ReparsePoint) -ne 0) {
            throw "refusing reparse point/junction/symlink in release directory: $($item.Name)"
        }
        if (($attr -band [System.IO.FileAttributes]::Directory) -ne 0 -or $item.PSIsContainer) {
            throw "refusing subdirectory in release directory: $($item.Name)"
        }
        $result += $item
    }
    return @($result | Sort-Object Name)
}

function Resolve-ReleaseFilePath([string]$dir, [string]$name) {
    if ([string]::IsNullOrWhiteSpace($name) -or [System.IO.Path]::GetFileName($name) -cne $name) {
        throw "refusing unsafe release file name: $name"
    }
    $dirFull = [System.IO.Path]::GetFullPath($dir).TrimEnd('\')
    $full = [System.IO.Path]::GetFullPath((Join-Path $dirFull $name))
    $parent = [System.IO.Path]::GetDirectoryName($full).TrimEnd('\')
    if (-not $parent.Equals($dirFull, [System.StringComparison]::OrdinalIgnoreCase)) {
        throw "refusing path outside release directory: $full"
    }
    return $full
}

function Get-ApkIdentity([string]$path, [string]$label) {
    $item = Get-Item -LiteralPath $path -Force
    if ($item.Length -le 0) { throw "APK is empty: $label" }

    $badge = Invoke-Tool $aapt2 @("dump", "badging", $path)
    if ($badge.ExitCode -ne 0) {
        throw "aapt2 dump badging failed for $label (exit $($badge.ExitCode)): $($badge.Text)"
    }
    if ($badge.Text -notmatch "package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'") {
        throw "could not read package/version from $label"
    }
    $packageName = $Matches[1]
    $versionCodeText = $Matches[2]
    $versionName = $Matches[3]
    if ($packageName -cne $expectedPackage) {
        throw "unexpected package '$packageName' in $label (expected $expectedPackage)"
    }
    $versionCode = 0
    if (-not [int]::TryParse($versionCodeText, [ref]$versionCode) -or $versionCode -le 0) {
        throw "invalid versionCode '$versionCodeText' in $label"
    }
    if ([string]::IsNullOrWhiteSpace($versionName)) { throw "empty versionName in $label" }
    if ($badge.Text -notmatch "native-code: '([^']+)'") {
        throw "could not read native-code ABI from $label"
    }
    $abi = $Matches[1]
    if ($abi -cne $expectedAbi) {
        throw "unexpected ABI '$abi' in $label (expected $expectedAbi)"
    }

    $sign = Invoke-Tool $apksigner @("verify", "--print-certs", $path)
    if ($sign.ExitCode -ne 0) {
        throw "apksigner verification failed for $label (exit $($sign.ExitCode)): $($sign.Text)"
    }
    $signerMatches = [regex]::Matches($sign.Text, 'certificate SHA-256 digest:\s*([0-9a-fA-F]{64})')
    if ($signerMatches.Count -lt 1) { throw "could not read signer certificate from $label" }
    $signers = @()
    foreach ($match in $signerMatches) { $signers += $match.Groups[1].Value.ToLowerInvariant() }
    $uniqueSigners = @($signers | Sort-Object -Unique)
    if ($uniqueSigners.Count -ne 1) { throw "multiple/conflicting signer identities in $label" }
    if ($uniqueSigners[0] -cne $expectedSigner) {
        throw "signer mismatch in $label : $($uniqueSigners[0]) (expected $expectedSigner)"
    }

    $align = Invoke-Tool $zipalign @("-c", "-P", "16", "4", $path)
    if ($align.ExitCode -ne 0) {
        throw "zipalign 16 KiB check failed for $label (exit $($align.ExitCode)): $($align.Text)"
    }

    return [pscustomobject]@{
        Name = $item.Name
        FullName = $item.FullName
        Length = $item.Length
        Package = $packageName
        VersionCode = $versionCode
        VersionName = $versionName
        Abi = $abi
        Signer = $uniqueSigners[0]
        Sha256 = (Get-Sha256 $path)
    }
}

function Get-UnverifiedApkBrief([string]$path) {
    $badge = Invoke-Tool $aapt2 @("dump", "badging", $path)
    if ($badge.ExitCode -ne 0) { return $null }
    if ($badge.Text -notmatch "package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'") { return $null }
    $pkg = $Matches[1]
    $vcText = $Matches[2]
    $vn = $Matches[3]
    $vc = 0
    if (-not [int]::TryParse($vcText, [ref]$vc)) { return $null }
    return [pscustomobject]@{ Package = $pkg; VersionCode = $vc; VersionName = $vn }
}

function Get-PackagedLibInfo([string]$apkPath) {
    $zip = [System.IO.Compression.ZipFile]::OpenRead($apkPath)
    try {
        $entries = @($zip.Entries | Where-Object { $_.FullName -ceq $libEntryName })
        if ($entries.Count -ne 1) {
            throw "APK must contain exactly one $libEntryName entry (found $($entries.Count)): $apkPath"
        }
        $entry = $entries[0]
        $length = $entry.Length
        $stream = $entry.Open()
        $sha = [System.Security.Cryptography.SHA256]::Create()
        try {
            $hashBytes = $sha.ComputeHash($stream)
        } finally {
            $sha.Dispose()
            $stream.Dispose()
        }
        $hash = ([System.BitConverter]::ToString($hashBytes)).Replace("-", "").ToUpperInvariant()
        return [pscustomobject]@{ Length = $length; Sha256 = $hash }
    } finally {
        $zip.Dispose()
    }
}

function Get-ApkDexAscii([string]$path) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead($path)
    $chunks = [System.Collections.Generic.List[string]]::new()
    try {
        foreach ($entry in @($zip.Entries | Where-Object { $_.FullName -match '^classes[0-9]*\.dex$' })) {
            $stream = $entry.Open()
            try {
                $ms = New-Object IO.MemoryStream
                $stream.CopyTo($ms)
                $chunks.Add([Text.Encoding]::ASCII.GetString($ms.ToArray()))
            } finally { $stream.Dispose() }
        }
    } finally { $zip.Dispose() }
    return ($chunks -join "`n")
}

function Test-ChecksumManifest([string]$manifestPath, [string]$apkName, $identity, $libInfo, [hashtable]$sidecarFiles) {
    $item = Get-Item -LiteralPath $manifestPath -Force
    if ($item.Length -le 0) { throw "incomplete keep set: checksum manifest is empty: $manifestPath" }
    $lines = @(Get-Content -LiteralPath $manifestPath | Where-Object { $_.Trim() -ne "" })
    if ($lines.Count -eq 0) { throw "incomplete keep set: checksum manifest has no entries: $manifestPath" }

    $entries = @{}
    foreach ($line in $lines) {
        if ($line -match '^(?<name>\S+)\s+(?<hash>[0-9A-Fa-f]{64})\s+(?<size>\d+)\s+bytes\s*$') {
            $entryName = $Matches['name']
            $entryHash = $Matches['hash'].ToUpperInvariant()
            $entrySize = [long]::Parse($Matches['size'])
            if ($entries.ContainsKey($entryName)) {
                throw "duplicate entry '$entryName' in checksum manifest $manifestPath"
            }
            $entries[$entryName] = [pscustomobject]@{ Hash = $entryHash; Size = $entrySize }
        } elseif ($line -match '^(?<key>signer|package|versionCode|versionName|abi)\s+(?<value>\S+)\s*$') {
            $key = $Matches['key']
            $value = $Matches['value']
            if ($entries.ContainsKey($key)) {
                throw "duplicate '$key' in checksum manifest $manifestPath"
            }
            $entries[$key] = $value
        } else {
            throw "unrecognized line in checksum manifest ${manifestPath}: $line"
        }
    }

    foreach ($requiredKey in @($apkName, "liblitapp_ffi.so", "mapping.txt", "mapping.prt", "seeds.txt", "idsig", "signer", "package", "versionCode", "versionName", "abi")) {
        if (-not $entries.ContainsKey($requiredKey)) {
            throw "checksum manifest $manifestPath is missing '$requiredKey'"
        }
    }
    foreach ($sidecarName in @("mapping.txt", "mapping.prt", "seeds.txt", "idsig")) {
        $sidecarPath = $sidecarFiles[$sidecarName]
        if ([string]::IsNullOrWhiteSpace($sidecarPath) -or -not (Test-Path -LiteralPath $sidecarPath)) {
            throw "required sidecar missing: $sidecarName ($sidecarPath)"
        }
        $sidecarHash = (Get-FileHash -LiteralPath $sidecarPath -Algorithm SHA256).Hash.ToUpperInvariant()
        $sidecarSize = (Get-Item -LiteralPath $sidecarPath).Length
        if ($entries[$sidecarName].Hash -cne $sidecarHash -or $entries[$sidecarName].Size -ne $sidecarSize) {
            throw "checksum manifest sidecar '$sidecarName' does not match actual file $sidecarPath"
        }
    }

    if ($entries[$apkName].Hash -cne $identity.Sha256 -or $entries[$apkName].Size -ne $identity.Length) {
        throw ("checksum manifest APK entry does not match actual $apkName : manifest=" + $entries[$apkName].Hash + " (" +
            $entries[$apkName].Size + " bytes), actual=" + $identity.Sha256 + " (" + $identity.Length + " bytes)")
    }
    if ($entries["liblitapp_ffi.so"].Hash -cne $libInfo.Sha256 -or $entries["liblitapp_ffi.so"].Size -ne $libInfo.Length) {
        throw ("checksum manifest liblitapp_ffi.so entry does not match packaged library: manifest=" +
            $entries["liblitapp_ffi.so"].Hash + " (" + $entries["liblitapp_ffi.so"].Size + " bytes), actual=" +
            $libInfo.Sha256 + " (" + $libInfo.Length + " bytes)")
    }
    if ($entries["signer"].ToLowerInvariant() -cne $identity.Signer) {
        throw "checksum manifest signer ($($entries['signer'])) does not match APK signer ($($identity.Signer))"
    }
    if ($entries["package"] -cne $identity.Package) {
        throw "checksum manifest package ($($entries['package'])) does not match APK package ($($identity.Package))"
    }
    $manifestVersionCode = 0
    if (-not [int]::TryParse($entries["versionCode"], [ref]$manifestVersionCode) -or $manifestVersionCode -ne $identity.VersionCode) {
        throw "checksum manifest versionCode ($($entries['versionCode'])) does not match APK versionCode ($($identity.VersionCode))"
    }
    if ($entries["versionName"] -cne $identity.VersionName) {
        throw "checksum manifest versionName ($($entries['versionName'])) does not match APK versionName ($($identity.VersionName))"
    }
    if ($entries["abi"] -cne $identity.Abi) {
        throw "checksum manifest abi ($($entries['abi'])) does not match APK abi ($($identity.Abi))"
    }
}

function Get-ReleasePlan([string]$dir, [int]$expectedVersionCode, [string]$expectedVersionName) {
    $files = Get-DirectReleaseFiles $dir
    $inventory = @()
    foreach ($file in $files) {
        $kind = "Unknown"
        $versionLabel = ""
        $mapType = ""
        $name = $file.Name
        if ($name -ieq "litapp-arm64-v8a-signed.apk") {
            $kind = "Alias"
        } elseif ($name -match '^litapp-(.+)-arm64-v8a-signed\.apk\.idsig$') {
            $kind = "Idsig"
            $versionLabel = $Matches[1]
        } elseif ($name -match '^litapp-(.+)-arm64-v8a-signed\.apk$') {
            $kind = "VersionedApk"
            $versionLabel = $Matches[1]
        } elseif ($name -match '^litapp-(.+)-checksums\.txt$') {
            $kind = "Checksums"
            $versionLabel = $Matches[1]
        } elseif ($name -match '^litapp-(.+)-mapping\.(txt|prt)$') {
            $kind = "Mapping"
            $versionLabel = $Matches[1]
            $mapType = $Matches[2].ToLowerInvariant()
        } elseif ($name -match '^litapp-(.+)-seeds\.txt$') {
            $kind = "Seeds"
            $versionLabel = $Matches[1]
        } elseif ($name -match '^(native-auth-|phase6\.2-account-).*\.apk$') {
            $kind = "LegacyApk"
        }
        $inventory += [pscustomobject]@{
            File = $file
            Name = $name
            FullName = $file.FullName
            Length = $file.Length
            Kind = $kind
            VersionLabel = $versionLabel
            MapType = $mapType
        }
    }

    $apkRecords = @()
    foreach ($entry in @($inventory | Where-Object { $_.Kind -eq "VersionedApk" -or $_.Kind -eq "LegacyApk" })) {
        $identity = Get-ApkIdentity $entry.FullName $entry.Name
        if ($entry.Kind -eq "VersionedApk" -and $identity.VersionName -cne $entry.VersionLabel) {
            throw "conflicting identity in $($entry.Name): filename version '$($entry.VersionLabel)' does not match manifest versionName '$($identity.VersionName)'"
        }
        $apkRecords += [pscustomobject]@{
            Entry = $entry
            Name = $entry.Name
            FullName = $entry.FullName
            Length = $entry.Length
            Kind = $entry.Kind
            VersionLabel = $entry.VersionLabel
            Identity = $identity
        }
    }
    if ($apkRecords.Count -eq 0) {
        throw "no recognized versioned or legacy signed LitApp APK found in $dir"
    }

    for ($i = 0; $i -lt $apkRecords.Count; $i++) {
        for ($j = $i + 1; $j -lt $apkRecords.Count; $j++) {
            if ($apkRecords[$i].Identity.VersionCode -eq $apkRecords[$j].Identity.VersionCode) {
                throw "conflicting identities: $($apkRecords[$i].Name) and $($apkRecords[$j].Name) share versionCode $($apkRecords[$i].Identity.VersionCode)"
            }
            if ($apkRecords[$i].Identity.VersionName -ceq $apkRecords[$j].Identity.VersionName) {
                throw "conflicting identities: $($apkRecords[$i].Name) and $($apkRecords[$j].Name) share versionName $($apkRecords[$i].Identity.VersionName)"
            }
        }
    }

    $latest = $apkRecords[0]
    foreach ($record in $apkRecords) {
        if ($record.Identity.VersionCode -gt $latest.Identity.VersionCode) { $latest = $record }
    }
    if ($expectedVersionCode -ne 0 -and $latest.Identity.VersionCode -ne $expectedVersionCode) {
        throw "selected newest versionCode is $($latest.Identity.VersionCode), expected $expectedVersionCode"
    }
    if (-not [string]::IsNullOrWhiteSpace($expectedVersionName) -and $latest.Identity.VersionName -cne $expectedVersionName) {
        throw "selected newest versionName is '$($latest.Identity.VersionName)', expected '$expectedVersionName'"
    }
    if ($latest.Kind -ne "VersionedApk") {
        throw "newest build is legacy '$($latest.Name)' (versionCode $($latest.Identity.VersionCode)); cannot form a canonical keep set"
    }

    $keepVersionLabel = $latest.VersionLabel
    $canonicalByLabel = @{}
    foreach ($record in $apkRecords) {
        if ($record.Kind -eq "VersionedApk") { $canonicalByLabel[$record.VersionLabel] = $record }
    }

    foreach ($unknownEntry in @($inventory | Where-Object { $_.Kind -eq "Unknown" -and $_.Name -match '\.apk$' })) {
        $brief = Get-UnverifiedApkBrief $unknownEntry.FullName
        if ($null -ne $brief -and $brief.Package -ceq $expectedPackage -and $brief.VersionCode -ge $latest.Identity.VersionCode) {
            throw ("unrecognized APK '$($unknownEntry.Name)' has package $expectedPackage and versionCode " +
                "$($brief.VersionCode) >= selected $($latest.Identity.VersionCode); resolve the newer/ambiguous build before pruning")
        }
    }

    $latestMeta = @($inventory | Where-Object {
        $_.VersionLabel -ieq $keepVersionLabel -and @("Checksums", "Mapping", "Seeds", "Idsig") -contains $_.Kind
    })
    $checksumName = "litapp-$keepVersionLabel-checksums.txt"
    $mappingTxtName = "litapp-$keepVersionLabel-mapping.txt"
    $mappingPrtName = "litapp-$keepVersionLabel-mapping.prt"
    $seedsName = "litapp-$keepVersionLabel-seeds.txt"
    $idsigName = $latest.Name + ".idsig"
    $checksumRecs = @($latestMeta | Where-Object { $_.Kind -eq "Checksums" -and $_.Name -ieq $checksumName })
    $mappingTxtRecs = @($latestMeta | Where-Object { $_.Kind -eq "Mapping" -and $_.Name -ieq $mappingTxtName })
    $mappingPrtRecs = @($latestMeta | Where-Object { $_.Kind -eq "Mapping" -and $_.Name -ieq $mappingPrtName })
    $seedsRecs = @($latestMeta | Where-Object { $_.Kind -eq "Seeds" -and $_.Name -ieq $seedsName })
    $idsigRecs = @($latestMeta | Where-Object { $_.Kind -eq "Idsig" -and $_.Name -ieq $idsigName })
    if ($checksumRecs.Count -ne 1) {
        throw "incomplete keep set: missing or duplicate $checksumName for selected $($latest.Name)"
    }
    if ($mappingTxtRecs.Count -ne 1) {
        throw "incomplete keep set: missing or duplicate $mappingTxtName for selected $($latest.Name)"
    }
    if ($mappingPrtRecs.Count -ne 1) {
        throw "incomplete keep set: missing or duplicate $mappingPrtName for selected $($latest.Name)"
    }
    if ($seedsRecs.Count -ne 1) {
        throw "incomplete keep set: missing or duplicate $seedsName for selected $($latest.Name)"
    }
    if ($idsigRecs.Count -ne 1) {
        throw "incomplete keep set: missing or duplicate $idsigName for selected $($latest.Name)"
    }
    foreach ($mappingRec in @($mappingTxtRecs[0], $mappingPrtRecs[0])) {
        if ($mappingRec.Length -le 0) {
            throw "incomplete keep set: mapping file is empty: $($mappingRec.Name)"
        }
    }
    $mappingTxtText = Get-Content -LiteralPath $mappingTxtRecs[0].FullName -Raw
    if ($mappingTxtText -notmatch 'com\.litapp\.') {
        throw "mapping provenance invalid: $($mappingTxtRecs[0].Name) does not contain LitApp classes"
    }
    $mapIdMatch = [regex]::Match($mappingTxtText, '(?m)^# pg_map_id: ([0-9a-f]{64})\s*$')
    if (-not $mapIdMatch.Success) { throw "mapping provenance invalid: $($mappingTxtRecs[0].Name) has no R8 pg_map_id" }
    $dexAscii = Get-ApkDexAscii $latest.FullName
    if (-not $dexAscii.Contains($mapIdMatch.Groups[1].Value)) {
        throw "mapping provenance invalid: mapping pg_map_id does not match packaged DEX for $($latest.Name)"
    }
    $mappingPrtAscii = [Text.Encoding]::ASCII.GetString([IO.File]::ReadAllBytes($mappingPrtRecs[0].FullName))
    if ($mappingPrtAscii -notmatch 'R8|proguard|ProGuard') {
        throw "mapping provenance invalid: $($mappingPrtRecs[0].Name) is not an R8 output"
    }

    $libInfo = Get-PackagedLibInfo $latest.FullName
    $sidecarFiles = @{
        "mapping.txt" = $mappingTxtRecs[0].FullName
        "mapping.prt" = $mappingPrtRecs[0].FullName
        "seeds.txt" = $seedsRecs[0].FullName
        "idsig" = $idsigRecs[0].FullName
    }
    Test-ChecksumManifest $checksumRecs[0].FullName $latest.Name $latest.Identity $libInfo $sidecarFiles

    $keep = @()
    $keep += [pscustomobject]@{
        Name = $latest.Name
        FullName = $latest.FullName
        Kind = $latest.Kind
        Length = $latest.Length
        Sha256 = $latest.Identity.Sha256
    }
    foreach ($meta in $latestMeta) {
        if ($meta.Length -le 0) { throw "keep-set metadata file is empty: $($meta.Name)" }
        $keep += [pscustomobject]@{
            Name = $meta.Name
            FullName = $meta.FullName
            Kind = $meta.Kind
            Length = $meta.Length
            Sha256 = (Get-Sha256 $meta.FullName)
        }
    }
    $keepNames = @{}
    foreach ($kept in $keep) { $keepNames[$kept.Name] = $true }

    $remove = @()
    $unknown = @()

    foreach ($meta in @($inventory | Where-Object { @("Checksums", "Mapping", "Seeds", "Idsig") -contains $_.Kind })) {
        if ($meta.VersionLabel -ieq $keepVersionLabel) {
            if (-not $keepNames.ContainsKey($meta.Name)) {
                throw "internal keep-set mismatch for $($meta.Name)"
            }
            continue
        }
        if (-not $canonicalByLabel.ContainsKey($meta.VersionLabel)) {
            throw "ambiguous/orphan release metadata '$($meta.Name)' has version label '$($meta.VersionLabel)' with no matching versioned APK"
        }
        $remove += [pscustomobject]@{
            Name = $meta.Name
            FullName = $meta.FullName
            Kind = $meta.Kind
            Length = $meta.Length
            Sha256 = (Get-Sha256 $meta.FullName)
        }
    }

    foreach ($record in $apkRecords) {
        if ($record.Name -ieq $latest.Name) { continue }
        $remove += [pscustomobject]@{
            Name = $record.Name
            FullName = $record.FullName
            Kind = $record.Kind
            Length = $record.Length
            Sha256 = $record.Identity.Sha256
        }
    }

    $aliasRecs = @($inventory | Where-Object { $_.Kind -eq "Alias" })
    if ($aliasRecs.Count -gt 1) { throw "ambiguous: multiple unversioned aliases found" }
    if ($aliasRecs.Count -eq 1) {
        $alias = $aliasRecs[0]
        $aliasIdentity = Get-ApkIdentity $alias.FullName $alias.Name
        if ($aliasIdentity.VersionCode -ne $latest.Identity.VersionCode -or
            $aliasIdentity.VersionName -cne $latest.Identity.VersionName -or
            $aliasIdentity.Sha256 -cne $latest.Identity.Sha256 -or
            $alias.Length -ne $latest.Length) {
            throw "unversioned alias '$($alias.Name)' does not match selected build $($latest.Name); resolve identity mismatch before pruning"
        }
        $remove += [pscustomobject]@{
            Name = $alias.Name
            FullName = $alias.FullName
            Kind = $alias.Kind
            Length = $alias.Length
            Sha256 = $aliasIdentity.Sha256
        }
    }

    foreach ($unknownEntry in @($inventory | Where-Object { $_.Kind -eq "Unknown" })) {
        $unknown += [pscustomobject]@{
            Name = $unknownEntry.Name
            FullName = $unknownEntry.FullName
            Kind = $unknownEntry.Kind
            Length = $unknownEntry.Length
        }
    }

    $keep = @($keep | Sort-Object Name)
    $remove = @($remove | Sort-Object Name)
    $unknown = @($unknown | Sort-Object Name)

    $accounted = @{}
    foreach ($entry in @($keep + $remove + $unknown)) {
        if ($accounted.ContainsKey($entry.Name)) {
            throw "internal classification error: duplicate plan entry $($entry.Name)"
        }
        $accounted[$entry.Name] = $true
    }
    foreach ($file in $files) {
        if (-not $accounted.ContainsKey($file.Name)) {
            throw "internal classification error: unclassified file $($file.Name)"
        }
    }

    $keepBytes = [long]0
    foreach ($entry in $keep) { $keepBytes += $entry.Length }
    $removeBytes = [long]0
    foreach ($entry in $remove) { $removeBytes += $entry.Length }
    $unknownBytes = [long]0
    foreach ($entry in $unknown) { $unknownBytes += $entry.Length }

    return [pscustomobject]@{
        ReleaseDir = $dir
        LatestName = $latest.Name
        LatestVersionCode = $latest.Identity.VersionCode
        LatestVersionName = $latest.Identity.VersionName
        LatestSha256 = $latest.Identity.Sha256
        LatestLength = $latest.Length
        PackagedLib = $libInfo
        Keep = $keep
        Remove = $remove
        Unknown = $unknown
        KeepBytes = $keepBytes
        RemoveBytes = $removeBytes
        UnknownBytes = $unknownBytes
    }
}

function Write-Plan($plan, [string]$heading) {
    Write-Output $heading
    Write-Output ("Release directory: {0}" -f $plan.ReleaseDir)
    Write-Output ("Latest verified build by manifest versionCode: {0} (versionCode {1}, versionName {2})" -f $plan.LatestName, $plan.LatestVersionCode, $plan.LatestVersionName)
    Write-Output ("  APK: {0} bytes, sha256 {1}" -f $plan.LatestLength, $plan.LatestSha256)
    Write-Output ("  packaged liblitapp_ffi.so: {0} bytes, sha256 {1}" -f $plan.PackagedLib.Length, $plan.PackagedLib.Sha256)
    Write-Output ("KEEP ({0} files, {1} bytes):" -f $plan.Keep.Count, $plan.KeepBytes)
    foreach ($kept in $plan.Keep) {
        Write-Output ("  KEEP    {0}  {1} bytes  sha256 {2}" -f $kept.Name, $kept.Length, $kept.Sha256)
    }
    Write-Output ("REMOVE ({0} files, {1} bytes):" -f $plan.Remove.Count, $plan.RemoveBytes)
    foreach ($removed in $plan.Remove) {
        Write-Output ("  REMOVE  {0}  {1} bytes  [{2}]" -f $removed.Name, $removed.Length, $removed.Kind)
    }
    Write-Output ("UNKNOWN (not touched, {0} files, {1} bytes):" -f $plan.Unknown.Count, $plan.UnknownBytes)
    foreach ($unknownEntry in $plan.Unknown) {
        Write-Output ("  UNKNOWN {0}  {1} bytes" -f $unknownEntry.Name, $unknownEntry.Length)
    }
}

function Assert-LatestAndKeepMatch($expected, $actual, [string]$phase) {
    if ($expected.LatestName -cne $actual.LatestName -or
        $expected.LatestVersionCode -ne $actual.LatestVersionCode -or
        $expected.LatestVersionName -cne $actual.LatestVersionName -or
        $expected.LatestSha256 -cne $actual.LatestSha256) {
        throw "$phase failed: selected latest build identity changed"
    }
    if ($expected.Keep.Count -ne $actual.Keep.Count) {
        throw "$phase failed: keep-set file count changed ($($expected.Keep.Count) -> $($actual.Keep.Count))"
    }
    for ($i = 0; $i -lt $expected.Keep.Count; $i++) {
        $left = $expected.Keep[$i]
        $right = $actual.Keep[$i]
        if ($left.Name -cne $right.Name -or $left.Length -ne $right.Length -or $left.Sha256 -cne $right.Sha256) {
            throw "$phase failed: keep-set file changed at $($left.Name) -> $($right.Name)"
        }
    }
    if ($expected.Unknown.Count -ne $actual.Unknown.Count) {
        throw "$phase failed: unknown-file set changed"
    }
    for ($i = 0; $i -lt $expected.Unknown.Count; $i++) {
        $left = $expected.Unknown[$i]
        $right = $actual.Unknown[$i]
        if ($left.Name -cne $right.Name -or $left.Length -ne $right.Length) {
            throw "$phase failed: unknown file changed at $($left.Name) -> $($right.Name)"
        }
    }
}

function Assert-RemoveSetMatch($expected, $actual, [string]$phase) {
    if ($expected.Remove.Count -ne $actual.Remove.Count) {
        throw "$phase failed: removal-set file count changed ($($expected.Remove.Count) -> $($actual.Remove.Count))"
    }
    for ($i = 0; $i -lt $expected.Remove.Count; $i++) {
        $left = $expected.Remove[$i]
        $right = $actual.Remove[$i]
        if ($left.Name -cne $right.Name -or $left.Length -ne $right.Length -or
            ([string]::IsNullOrWhiteSpace($left.Sha256) -eq $false -and $left.Sha256 -cne $right.Sha256)) {
            throw "$phase failed: removal-set file changed at $($left.Name) -> $($right.Name)"
        }
    }
}

function Assert-KeepFilesUnchanged($plan) {
    foreach ($kept in $plan.Keep) {
        $path = Resolve-ReleaseFilePath $plan.ReleaseDir $kept.Name
        $attr = Get-AttributesOrNull $path
        if ($null -eq $attr -or (($attr -band [System.IO.FileAttributes]::Directory) -ne 0) -or
            (($attr -band [System.IO.FileAttributes]::ReparsePoint) -ne 0)) {
            throw "keep file missing or not a direct regular file immediately before apply: $($kept.Name)"
        }
        $item = Get-Item -LiteralPath $path -Force
        if ($item.Length -ne $kept.Length) {
            throw "keep file size changed immediately before apply: $($kept.Name)"
        }
        $hash = Get-Sha256 $path
        if ($hash -cne $kept.Sha256) {
            throw "keep file hash changed immediately before apply: $($kept.Name)"
        }
    }
}

$exitCode = 1
try {
    if ($ExpectedVersionCode -lt 0) { throw "-ExpectedVersionCode must be 0 (unset) or positive" }
    if ($InstalledVersionCode -lt 0) { throw "-InstalledVersionCode must be 0 (unset) or positive" }
    if (-not [string]::IsNullOrWhiteSpace($InstalledDigest) -and $InstalledDigest -notmatch '^[0-9a-fA-F]{64}$') {
        throw "-InstalledDigest must be a 64-hex SHA-256 digest"
    }
    if ($Apply -and [string]::IsNullOrWhiteSpace($InstalledDigest)) {
        throw "refusing -Apply without matching installed digest proof: supply -InstalledDigest <sha256> from adb verification"
    }

    $scopedDir = Resolve-ScopedReleaseDirectory $ReleaseDir
    . (Join-Path $PSScriptRoot "build_env.ps1") | Out-Null
    $buildTools = Join-Path $env:ANDROID_HOME "build-tools\36.0.0"
    $aapt2 = Join-Path $buildTools "aapt2.exe"
    $zipalign = Join-Path $buildTools "zipalign.exe"
    $apksigner = Join-Path $buildTools "apksigner.bat"
    foreach ($tool in @($aapt2, $zipalign, $apksigner)) {
        if (-not (Test-Path -LiteralPath $tool)) { throw "Required tool not found: $tool" }
    }
    Add-Type -AssemblyName System.IO.Compression.FileSystem

    $plan = Get-ReleasePlan $scopedDir $ExpectedVersionCode $ExpectedVersionName

    if (-not [string]::IsNullOrWhiteSpace($InstalledDigest)) {
        if ($InstalledDigest.ToUpperInvariant() -cne $plan.LatestSha256) {
            throw ("installed digest $($InstalledDigest.ToUpperInvariant()) does not match selected APK " +
                "$($plan.LatestName) sha256 $($plan.LatestSha256)")
        }
        Write-Output "Installation proof: installed digest matches selected APK."
    }

    if (-not $Apply) {
        Write-Plan $plan "=== DRY RUN: latest-only release retention (no files changed) ==="
        Write-Output "DRY RUN: review KEEP/REMOVE/UNKNOWN above. Re-run with -Apply and -InstalledDigest after installation proof."
        $exitCode = 0
    } else {
        Write-Plan $plan "=== INITIAL PLAN (read-only) ==="
        Write-Output "Re-enumerating and re-verifying release directory before apply..."
        $replan = Get-ReleasePlan $scopedDir $ExpectedVersionCode $ExpectedVersionName
        Assert-LatestAndKeepMatch $plan $replan "pre-apply recheck"
        Assert-RemoveSetMatch $plan $replan "pre-apply recheck"
        Assert-KeepFilesUnchanged $replan
        Write-Output "Pre-apply recheck passed: keep-set hashes and file identities unchanged."

        $removed = @()
        $exceptions = @()
        $bytesReclaimed = [long]0
        foreach ($entry in $replan.Remove) {
            $targetPath = Resolve-ReleaseFilePath $scopedDir $entry.Name
            try {
                $attr = Get-AttributesOrNull $targetPath
                if ($null -eq $attr) { throw "file disappeared before removal" }
                if (($attr -band [System.IO.FileAttributes]::Directory) -ne 0 -or
                    ($attr -band [System.IO.FileAttributes]::ReparsePoint) -ne 0) {
                    throw "refusing non-regular or reparse removal target"
                }
                $item = Get-Item -LiteralPath $targetPath -Force
                if ($item.Length -ne $entry.Length) { throw "size changed before removal" }
                if (-not [string]::IsNullOrWhiteSpace($entry.Sha256)) {
                    $currentHash = Get-Sha256 $targetPath
                    if ($currentHash -cne $entry.Sha256) { throw "hash changed before removal (possible same-size substitution)" }
                }
                Remove-Item -LiteralPath $targetPath -Force
                $removed += $entry
                $bytesReclaimed += $entry.Length
                Write-Output ("  removed {0} ({1} bytes)" -f $entry.Name, $entry.Length)
            } catch {
                $message = "{0}: {1}" -f $entry.Name, $_.Exception.Message
                $exceptions += $message
                Write-Output ("  ERROR removing {0}" -f $message)
            }
        }

        $retainedPlan = Get-ReleasePlan $scopedDir $ExpectedVersionCode $ExpectedVersionName
        Write-Output ("APPLY summary: removed {0} files, bytes reclaimed {1}; keep set {2} files, {3} bytes; unknown retained {4} files" -f $removed.Count, $bytesReclaimed, $retainedPlan.Keep.Count, $retainedPlan.KeepBytes, $retainedPlan.Unknown.Count)
        Write-Output "Retained files:"
        foreach ($kept in $retainedPlan.Keep) {
            Write-Output ("  RETAINED {0}  {1} bytes  sha256 {2}" -f $kept.Name, $kept.Length, $kept.Sha256)
        }
        foreach ($unknownEntry in $retainedPlan.Unknown) {
            Write-Output ("  RETAINED UNKNOWN {0}  {1} bytes" -f $unknownEntry.Name, $unknownEntry.Length)
        }
        if ($exceptions.Count -gt 0) {
            Write-Output ("APPLY exceptions ({0}):" -f $exceptions.Count)
            foreach ($exception in $exceptions) { Write-Output ("  EXCEPTION: " + $exception) }
        }
        if ($retainedPlan.Remove.Count -ne 0) {
            $left = (@($retainedPlan.Remove | ForEach-Object { $_.Name })) -join ", "
            throw "retained-set verification failed: superseded files still present: $left"
        }
        Assert-LatestAndKeepMatch $plan $retainedPlan "post-apply retained-set verification"
        if ($exceptions.Count -gt 0) {
            throw "apply finished with $($exceptions.Count) removal exception(s)"
        }
        Write-Output "PASS: latest-only release retention applied; retained set verified."
        $exitCode = 0
    }
} catch {
    Write-Output ("FAIL: " + $_.Exception.Message)
    $exitCode = 1
}
exit $exitCode
