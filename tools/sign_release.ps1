<#
.SYNOPSIS
    Idempotent, user-friendly release signing script for LitApp (arm64-v8a APK).

.DESCRIPTION
    1. Reuses an existing keystore (from -KeystorePath, android/keystore.properties,
       or LITAPP_KEYSTORE_PATH) or interactively creates a new PKCS12/JKS keystore
       if none exists. Never overwrites an existing keystore.
    2. Never prints, logs, or commits passwords.
    3. Zip-aligns the unsigned release APK with 16 KiB alignment (-P 16), signs it
       with APK Signature Scheme v2/v3 via apksigner, and verifies the signature
       and certificate digest.
    4. Optionally writes gitignored android/keystore.properties so future Gradle
       `:app:assembleRelease` runs sign automatically.
    5. Writes <versionName>-checksums.txt from the final signed APK (package,
       version, ABI, actual packaged native library size and SHA-256, signer).

.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\sign_release.ps1

.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\sign_release.ps1 -VerifyOnly -OutApk .\.cache\release\litapp-0.4.9-arm64-v8a-signed.apk
#>

param(
    [string]$KeystorePath = "",
    [string]$Alias = "",
    [string]$ApkPath = "",
    [string]$OutApk = "",
    [string]$DName = "CN=LitApp, O=LitApp, C=IN",
    [int]$ValidityDays = 10000,
    [switch]$WriteProperties,
    [switch]$VerifyOnly,
    [switch]$WriteChecksums,
    [switch]$Force,
    [string]$ExpectedSigner = "97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0"
)

$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot "build_env.ps1") | Out-Null

$sdk = $env:ANDROID_HOME
$javaBin = Join-Path $env:JAVA_HOME "bin"
$buildTools = Join-Path $sdk "build-tools\36.0.0"

$keytool = Join-Path $javaBin "keytool.exe"
$zipalign = Join-Path $buildTools "zipalign.exe"
$apksigner = Join-Path $buildTools "apksigner.bat"
$aapt2 = Join-Path $buildTools "aapt2.exe"

foreach ($tool in @($keytool, $zipalign, $apksigner, $aapt2)) {
    if (-not (Test-Path -LiteralPath $tool)) {
        throw "Required tool not found: $tool"
    }
}

# Defaults kept inside E:\tmp\literotica-app\.cache (gitignored).
if ([string]::IsNullOrWhiteSpace($ApkPath)) {
    $unsignedCandidate = Join-Path $repoRoot "android\app\build\outputs\apk\release\app-release-unsigned.apk"
    $defaultCandidate = Join-Path $repoRoot "android\app\build\outputs\apk\release\app-release.apk"
    $ApkPath = if (Test-Path -LiteralPath $unsignedCandidate) { $unsignedCandidate } else { $defaultCandidate }
}
if ([string]::IsNullOrWhiteSpace($OutApk)) {
    $gradleFile = Join-Path $repoRoot "android\app\build.gradle.kts"
    $gradleText = if (Test-Path -LiteralPath $gradleFile) { Get-Content -LiteralPath $gradleFile -Raw } else { "" }
    if ($gradleText -match 'versionName\s*=\s*"([^"]+)"') {
        $OutApk = Join-Path $repoRoot (".cache\release\litapp-" + $Matches[1] + "-arm64-v8a-signed.apk")
    } else {
        throw "Cannot derive versionName for the versioned release APK path; pass -OutApk explicitly."
    }
}
$outDir = Split-Path -Parent $OutApk
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

function Verify-Apk([string]$path) {
    if (-not (Test-Path -LiteralPath $path)) {
        throw "APK not found for verification: $path"
    }
    Write-Output "Verifying alignment (16 KiB pages): $path"
    & $zipalign -c -P 16 -v 4 $path | Out-Null
    if ($LASTEXITCODE -ne 0) {
        throw "zipalign 16 KiB alignment check failed for $path"
    }
    Write-Output "Verifying signature: $path"
    $signerOutput = (& $apksigner verify --print-certs $path) -join "`n"
    if ($LASTEXITCODE -ne 0) {
        throw "apksigner verification failed for $path"
    }
    $signerMatches = [regex]::Matches($signerOutput, "certificate SHA-256 digest: ([0-9a-fA-F]{64})")
    if ($signerMatches.Count -ne 1) {
        throw "expected exactly one signer certificate in $path, found $($signerMatches.Count)"
    }
    $actualSigner = $signerMatches[0].Groups[1].Value.ToLowerInvariant()
    if ($actualSigner -cne $ExpectedSigner.ToLowerInvariant()) {
        throw "signer certificate mismatch for $path`: actual=$actualSigner expected=$($ExpectedSigner.ToLowerInvariant())"
    }
    $item = Get-Item -LiteralPath $path
    $hash = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash
    Write-Output ""
    Write-Output "Signed APK ready:"
    Write-Output "  Path:   $($item.FullName)"
    Write-Output "  Size:   $([math]::Round($item.Length / 1MB, 2)) MB ($($item.Length) bytes)"
    Write-Output "  SHA256: $hash"
}

function Write-ChecksumManifest([string]$path) {
    # Always read identity, native library and signer from the final signed APK.
    $badging = (& $aapt2 dump badging $path) -join "`n"
    if ($LASTEXITCODE -ne 0) { throw "aapt2 badging failed for $path" }
    if ($badging -notmatch "package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'") {
        throw "Could not read package metadata from $path"
    }
    $packageName = $Matches[1]
    $versionCode = $Matches[2]
    $versionName = $Matches[3]
    if ($badging -notmatch "native-code: '([^']+)'") { throw "Could not read ABI from $path" }
    $abi = $Matches[1]
    $apkItem = Get-Item -LiteralPath $path
    $apkHash = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash
    $signerOutput = (& $apksigner verify --print-certs $path) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $signerOutput -notmatch 'certificate SHA-256 digest: ([0-9a-fA-F]+)') {
        throw "Could not read signer certificate from $path"
    }
    $signer = $Matches[1].ToLowerInvariant()
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $libEntry = "lib/$abi/liblitapp_ffi.so"
    $zip = [IO.Compression.ZipFile]::OpenRead($path)
    try {
        $entry = $zip.Entries | Where-Object { $_.FullName -eq $libEntry } | Select-Object -First 1
        if ($null -eq $entry) { throw "Missing $libEntry in $path" }
        $tmpDir = Join-Path $repoRoot ".cache\tmp"
        New-Item -ItemType Directory -Force -Path $tmpDir | Out-Null
        $extracted = Join-Path $tmpDir ("checksum-liblitapp_ffi-" + [guid]::NewGuid().ToString("N") + ".so")
        try {
            if (Test-Path -LiteralPath $extracted) { Remove-Item -LiteralPath $extracted -Force }
            [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $extracted, $true)
            $libItem = Get-Item -LiteralPath $extracted
            $libHash = (Get-FileHash -LiteralPath $extracted -Algorithm SHA256).Hash
            $libLength = $libItem.Length
        } finally {
            if (Test-Path -LiteralPath $extracted) { Remove-Item -LiteralPath $extracted -Force -ErrorAction SilentlyContinue }
        }
    } finally {
        $zip.Dispose()
    }
    $manifestPath = Join-Path $outDir ("litapp-" + $versionName + "-checksums.txt")
    $manifestLines = [System.Collections.Generic.List[string]]::new()
    $manifestLines.Add("$($apkItem.Name)  $apkHash  $($apkItem.Length) bytes")
    $manifestLines.Add("liblitapp_ffi.so  $libHash  $libLength bytes")
    foreach ($side in @("mapping.txt", "mapping.prt", "seeds.txt")) {
        $sidePath = Join-Path $outDir ("litapp-" + $versionName + "-" + $side)
        if (-not (Test-Path -LiteralPath $sidePath)) { throw "Required sidecar missing for checksum manifest: $sidePath" }
        $sideItem = Get-Item -LiteralPath $sidePath
        $sideHash = (Get-FileHash -LiteralPath $sidePath -Algorithm SHA256).Hash
        $manifestLines.Add("$side  $sideHash  $($sideItem.Length) bytes")
    }
    $idsigPath = $path + ".idsig"
    if (-not (Test-Path -LiteralPath $idsigPath)) { throw "Required idsig sidecar missing: $idsigPath" }
    $idsigItem = Get-Item -LiteralPath $idsigPath
    $idsigHash = (Get-FileHash -LiteralPath $idsigPath -Algorithm SHA256).Hash
    $manifestLines.Add("idsig  $idsigHash  $($idsigItem.Length) bytes")
    $manifestLines.Add("signer $signer")
    $manifestLines.Add("package $packageName")
    $manifestLines.Add("versionCode $versionCode")
    $manifestLines.Add("versionName $versionName")
    $manifestLines.Add("abi $abi")
    $manifestLines | Set-Content -LiteralPath $manifestPath -Encoding ASCII
    Write-Output "Checksums written from final APK (including sidecars): $manifestPath"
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

function Get-MappingId([string]$mappingPath) {
    $match = [regex]::Match((Get-Content -LiteralPath $mappingPath -Raw), '(?m)^# pg_map_id: ([0-9a-f]{64})\s*$')
    if (-not $match.Success) { throw "mapping.txt has no R8 pg_map_id: $mappingPath" }
    return $match.Groups[1].Value
}

function Assert-MappingMatchesApk([string]$apkPath, [string]$mappingPath) {
    $id = Get-MappingId $mappingPath
    $dexAscii = Get-ApkDexAscii $apkPath
    if (-not $dexAscii.Contains($id)) {
        throw "mapping.txt pg_map_id $id does not match packaged DEX R8 pg-map-id for $apkPath"
    }
    Write-Output "R8 mapping pg_map_id matches packaged DEX: $id"
}

function Get-ApkVersionName([string]$path) {
    $badging = (& $aapt2 dump badging $path) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $badging -notmatch "versionName='([^']+)'") {
        throw "Could not read versionName from $path"
    }
    return $Matches[1]
}

function Get-ApkNativeLibInfo([string]$path) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead($path)
    try {
        $entries = @($zip.Entries | Where-Object { $_.FullName -like "lib/*/liblitapp_ffi.so" })
        if ($entries.Count -ne 1) {
            throw "Expected exactly one lib/*/liblitapp_ffi.so in $path (found $($entries.Count))"
        }
        $entry = $entries[0]
        $ms = New-Object IO.MemoryStream
        $stream = $entry.Open()
        try { $stream.CopyTo($ms) } finally { $stream.Dispose() }
        $libBytes = $ms.ToArray()
        $sha = [Security.Cryptography.SHA256]::Create()
        try { $libHash = ([BitConverter]::ToString($sha.ComputeHash($libBytes))).Replace("-", "") } finally { $sha.Dispose() }
        return [pscustomobject]@{ EntryName = $entry.FullName; Hash = $libHash; Length = [long]$libBytes.Length }
    } finally {
        $zip.Dispose()
    }
}

function Get-ReleaseManifestEntry([string]$manifestPath, [string]$entryName) {
    if (-not (Test-Path -LiteralPath $manifestPath)) { throw "Required checksum manifest missing: $manifestPath" }
    $found = $null
    foreach ($line in @(Get-Content -LiteralPath $manifestPath | Where-Object { $_.Trim() -ne "" })) {
        if ($line -match '^(?<name>\S+)\s+(?<hash>[0-9A-Fa-f]{64})\s+(?<size>\d+)\s+bytes\s*$') {
            if ($Matches['name'] -ceq $entryName) {
                if ($null -ne $found) { throw "Duplicate checksum manifest entry '$entryName': $manifestPath" }
                $found = [pscustomobject]@{ Hash = $Matches['hash'].ToUpperInvariant(); Size = [long]::Parse($Matches['size']) }
            }
        }
    }
    return $found
}

function Assert-ApkPayloadMatches([string]$currentPath, [string]$signedPath) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    function Get-Fingerprints([string]$apkPath) {
        $map = @{}
        $zip = [IO.Compression.ZipFile]::OpenRead($apkPath)
        try {
            foreach ($entry in $zip.Entries) {
                if ($entry.FullName -like "META-INF/*") { continue }
                $stream = $entry.Open()
                try {
                    $sha = [Security.Cryptography.SHA256]::Create()
                    try { $hashBytes = $sha.ComputeHash($stream) } finally { $sha.Dispose() }
                } finally { $stream.Dispose() }
                $hash = ([BitConverter]::ToString($hashBytes)).Replace("-", "")
                if ($map.ContainsKey($entry.FullName)) { throw "Duplicate APK entry '$($entry.FullName)' in $apkPath" }
                $map[$entry.FullName] = "$hash/$($entry.Length)"
            }
        } finally { $zip.Dispose() }
        return [pscustomobject]@{ Map = $map }
    }
    $currentMap = (Get-Fingerprints $currentPath).Map
    $signedMap = (Get-Fingerprints $signedPath).Map
    if ($currentMap.Count -ne $signedMap.Count) {
        throw "current build APK entries differ from existing signed APK ($($currentMap.Count) vs $($signedMap.Count) entries)"
    }
    foreach ($name in $signedMap.Keys) {
        if (-not $currentMap.ContainsKey($name) -or $currentMap[$name] -cne $signedMap[$name]) {
            throw "current build APK entry '$name' differs from existing signed APK"
        }
    }
}

function Assert-CurrentBuildMatchesRelease([string]$signedPath) {
    $version = Get-ApkVersionName $signedPath
    $manifest = Join-Path $outDir ("litapp-" + $version + "-checksums.txt")
    $buildMappingDir = Join-Path $repoRoot "android\app\build\outputs\mapping\release"
    $mappingNames = @("mapping.txt", "mapping.prt", "seeds.txt")
    $hasCurrentBuild = $false
    foreach ($name in $mappingNames) {
        if (Test-Path -LiteralPath (Join-Path $buildMappingDir $name) -PathType Leaf) { $hasCurrentBuild = $true }
    }
    $currentApk = ""
    $signedFull = [IO.Path]::GetFullPath($signedPath)
    if (Test-Path -LiteralPath $ApkPath -PathType Leaf) {
        $apkFull = [IO.Path]::GetFullPath($ApkPath)
        if (-not $apkFull.Equals($signedFull, [StringComparison]::OrdinalIgnoreCase)) {
            $hasCurrentBuild = $true
            $currentApk = $apkFull
        }
    }
    if (-not $hasCurrentBuild) {
        Write-Output "No current release build outputs found; reusing internally verified release set for $signedPath."
        return
    }
    $refusePrefix = "Refusing to reuse existing signed APK '$signedPath': "
    $refuseHint = " Re-run with -Force to rebuild/re-sign from current build outputs."
    foreach ($name in $mappingNames) {
        $currentFile = Join-Path $buildMappingDir $name
        if (-not (Test-Path -LiteralPath $currentFile -PathType Leaf)) { continue }
        if ((Get-Item -LiteralPath $currentFile).Length -le 0) {
            throw ($refusePrefix + "current build $name is empty ($currentFile)." + $refuseHint)
        }
        $sidecar = Join-Path $outDir ("litapp-" + $version + "-" + $name)
        if (-not (Test-Path -LiteralPath $sidecar -PathType Leaf)) {
            throw ($refusePrefix + "existing release sidecar for $name is missing ($sidecar)." + $refuseHint)
        }
        $currentHash = (Get-FileHash -LiteralPath $currentFile -Algorithm SHA256).Hash
        $sidecarHash = (Get-FileHash -LiteralPath $sidecar -Algorithm SHA256).Hash
        if ($currentHash -ne $sidecarHash) {
            throw ($refusePrefix + "current build $name ($currentFile) differs from existing release sidecar ($sidecar)." + $refuseHint)
        }
    }
    $libEntry = Get-ReleaseManifestEntry $manifest "liblitapp_ffi.so"
    if ($null -eq $libEntry) {
        throw ($refusePrefix + "existing release manifest is missing the packaged native library entry ($manifest)." + $refuseHint)
    }
    $stagingLib = Join-Path $repoRoot "android\app\src\main\jniLibs\arm64-v8a\liblitapp_ffi.so"
    if (Test-Path -LiteralPath $stagingLib -PathType Leaf) {
        $stagingHash = (Get-FileHash -LiteralPath $stagingLib -Algorithm SHA256).Hash
        $stagingSize = (Get-Item -LiteralPath $stagingLib).Length
        if ($stagingHash -cne $libEntry.Hash -or $stagingSize -ne $libEntry.Size) {
            throw ($refusePrefix + "current staged jniLibs library ($stagingLib) differs from the packaged library recorded in the existing release manifest." + $refuseHint)
        }
    }
    if ($currentApk -ne "") {
        $currentVersion = ""
        try { $currentVersion = Get-ApkVersionName $currentApk } catch {
            throw ($refusePrefix + $_.Exception.Message + "." + $refuseHint)
        }
        if ($currentVersion -cne $version) {
            throw ($refusePrefix + "current build APK versionName '$currentVersion' differs from existing signed APK versionName '$version'." + $refuseHint)
        }
        try {
            $currentLib = Get-ApkNativeLibInfo $currentApk
            if ($currentLib.Hash -cne $libEntry.Hash -or $currentLib.Length -ne $libEntry.Size) {
                throw "current build APK packaged native library differs from the existing release manifest"
            }
            Assert-ApkPayloadMatches $currentApk $signedPath
        } catch {
            throw ($refusePrefix + $_.Exception.Message + "." + $refuseHint)
        }
    }
    Write-Output "Current release build outputs match existing signed APK provenance for $signedPath"
}

function Verify-ExistingReleaseSet([string]$path) {
    $version = Get-ApkVersionName $path
    $mappingTxt = Join-Path $outDir ("litapp-" + $version + "-mapping.txt")
    $mappingPrt = Join-Path $outDir ("litapp-" + $version + "-mapping.prt")
    $seeds = Join-Path $outDir ("litapp-" + $version + "-seeds.txt")
    $idsig = $path + ".idsig"
    $manifest = Join-Path $outDir ("litapp-" + $version + "-checksums.txt")
    $sidecars = @{ "mapping.txt" = $mappingTxt; "mapping.prt" = $mappingPrt; "seeds.txt" = $seeds; "idsig" = $idsig }
    foreach ($name in $sidecars.Keys) {
        $file = $sidecars[$name]
        if (-not (Test-Path -LiteralPath $file)) { throw "Existing release set missing sidecar $name : $file" }
        if ((Get-Item -LiteralPath $file).Length -le 0) { throw "Existing release sidecar is empty: $file" }
    }
    Assert-MappingMatchesApk $path $mappingTxt
    if (-not (Test-Path -LiteralPath $manifest)) { throw "Existing release set missing checksum manifest: $manifest" }
    $entries = @{}
    $knownFields = @("signer", "package", "versionCode", "versionName", "abi")
    foreach ($line in @(Get-Content -LiteralPath $manifest | Where-Object { $_.Trim() -ne "" })) {
        if ($line -match '^(?<name>\S+)\s+(?<hash>[0-9A-Fa-f]{64})\s+(?<size>\d+)\s+bytes\s*$') {
            $name = $Matches['name']
            if ($entries.ContainsKey($name)) { throw "Existing checksum manifest has duplicate entry '$name' (reuse refused): $manifest" }
            $entries[$name] = [pscustomobject]@{ Hash = $Matches['hash'].ToUpperInvariant(); Size = [long]::Parse($Matches['size']) }
        } elseif ($line -match '^(?<key>signer|package|versionCode|versionName|abi)\s+(?<value>\S+)\s*$') {
            $key = $Matches['key']
            if ($entries.ContainsKey($key)) { throw "Existing checksum manifest has duplicate '$key' (reuse refused): $manifest" }
            $entries[$key] = $Matches['value']
        } else {
            throw "Existing checksum manifest has unrecognized line (reuse refused): $manifest :: $line"
        }
    }
    $apkItem = Get-Item -LiteralPath $path
    $apkHash = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash
    $expectedKeys = @($apkItem.Name, "liblitapp_ffi.so", "mapping.txt", "mapping.prt", "seeds.txt", "idsig") + $knownFields
    foreach ($key in $expectedKeys) {
        if (-not $entries.ContainsKey($key)) { throw "Existing checksum manifest is missing '$key' (reuse refused): $manifest" }
    }
    if ($entries[$apkItem.Name].Hash -cne $apkHash -or $entries[$apkItem.Name].Size -ne $apkItem.Length) {
        throw "Existing checksum manifest APK entry does not match $path (reuse refused)"
    }
    $badging = (& $aapt2 dump badging $path) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $badging -notmatch "package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'") {
        throw "Could not read identity from $path for reuse verification"
    }
    $actualPackage = $Matches[1]; $actualCode = $Matches[2]; $actualName = $Matches[3]
    $signerOutput = (& $apksigner verify --print-certs $path) -join "`n"
    if ($LASTEXITCODE -ne 0 -or $signerOutput -notmatch 'certificate SHA-256 digest: ([0-9a-fA-F]+)') {
        throw "Could not read signer from $path for reuse verification"
    }
    $actualSigner = $Matches[1].ToLowerInvariant()
    if ($entries["package"] -cne $actualPackage -or $entries["versionCode"] -cne $actualCode -or
        $entries["versionName"] -cne $actualName -or $entries["signer"].ToLowerInvariant() -cne $actualSigner) {
        throw "Existing checksum manifest identity entries do not match $path (reuse refused)"
    }
    $libInfo = Get-ApkNativeLibInfo $path
    if ($entries["liblitapp_ffi.so"].Hash -cne $libInfo.Hash -or $entries["liblitapp_ffi.so"].Size -ne $libInfo.Length) {
        throw "Existing checksum manifest liblitapp_ffi.so entry does not match packaged library (reuse refused)"
    }
    foreach ($name in $sidecars.Keys) {
        $file = $sidecars[$name]
        $actualHash = (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash
        $actualSize = (Get-Item -LiteralPath $file).Length
        if ($entries[$name].Hash -cne $actualHash -or $entries[$name].Size -ne $actualSize) {
            throw "Existing checksum manifest sidecar entry '$name' does not match $file (reuse refused)"
        }
    }
    Write-Output "Existing release sidecar hashes, R8 map ID and APK identity verified for $path"
}

function Publish-ReleaseMappings([string]$path) {
    $mappingDir = Join-Path $repoRoot "android\app\build\outputs\mapping\release"
    $gradleFile = Join-Path $repoRoot "android\app\build.gradle.kts"
    $gradleText = if (Test-Path -LiteralPath $gradleFile) { Get-Content -LiteralPath $gradleFile -Raw } else { "" }
    if ($gradleText -notmatch 'versionName\s*=\s*"([^"]+)"') {
        throw "Cannot derive versionName for R8 mapping publication."
    }
    $version = $Matches[1]
    $srcTxt = Join-Path $mappingDir "mapping.txt"
    $srcPrt = Join-Path $mappingDir "mapping.prt"
    $srcSeeds = Join-Path $mappingDir "seeds.txt"
    foreach ($src in @($srcTxt, $srcPrt, $srcSeeds)) {
        if (-not (Test-Path -LiteralPath $src)) {
            throw "R8 output missing for provenance: $src. Run :app:assembleRelease before signing."
        }
        if ((Get-Item -LiteralPath $src).Length -le 0) { throw "R8 output is empty: $src" }
    }
    if ((Get-Content -LiteralPath $srcTxt -Raw) -notmatch 'com\.litapp\.') { throw "mapping.txt does not contain LitApp classes: $srcTxt" }
    if ((Get-Content -LiteralPath $srcSeeds -Raw) -notmatch 'com\.litapp\.') { throw "seeds.txt does not contain LitApp classes: $srcSeeds" }
    $prtAscii = [Text.Encoding]::ASCII.GetString([IO.File]::ReadAllBytes($srcPrt))
    if ($prtAscii -notmatch 'R8|proguard|ProGuard') { throw "mapping.prt is not an R8 output: $srcPrt" }
    Assert-MappingMatchesApk $path $srcTxt
    $pairs = @(
        @($srcTxt, "mapping.txt"),
        @($srcPrt, "mapping.prt"),
        @($srcSeeds, "seeds.txt")
    )
    foreach ($pair in $pairs) {
        $dest = Join-Path $outDir ("litapp-" + $version + "-" + $pair[1])
        Copy-Item -LiteralPath $pair[0] -Destination $dest -Force
        $srcHash = (Get-FileHash -LiteralPath $pair[0] -Algorithm SHA256).Hash
        $destHash = (Get-FileHash -LiteralPath $dest -Algorithm SHA256).Hash
        if ($srcHash -ne $destHash) { throw "R8 artifact copy hash mismatch for $dest" }
        Write-Output "R8 provenance copied: $dest ($srcHash)"
    }
}

if ($VerifyOnly) {
    Verify-Apk $OutApk
    Verify-ExistingReleaseSet $OutApk
    if ($WriteChecksums) { Write-ChecksumManifest $OutApk }
    exit 0
}

# Idempotent fast path: if target signed APK already exists and verifies, reuse it unless -Force.
if (-not $Force -and (Test-Path -LiteralPath $OutApk)) {
    Write-Output "Existing output found at $OutApk. Checking signature (use -Force to re-sign)..."
    & $apksigner verify $OutApk 2>$null
    if ($LASTEXITCODE -eq 0) {
        Verify-Apk $OutApk
        Verify-ExistingReleaseSet $OutApk
        Assert-CurrentBuildMatchesRelease $OutApk
        if ($WriteChecksums) { Write-ChecksumManifest $OutApk }
        exit 0
    }
    Write-Output "Existing output is unsigned or invalid; re-signing."
}

if (-not (Test-Path -LiteralPath $ApkPath)) {
    throw "Input APK not found: $ApkPath. Run .\gradlew.bat :app:assembleRelease first."
}

# Load optional root keystore.properties (Gradle's signing path) without printing
# secret values. Fall back to the legacy android/keystore.properties location.
$rootPropsPath = Join-Path $repoRoot "keystore.properties"
$propsPath = if (Test-Path -LiteralPath $rootPropsPath) { $rootPropsPath } else { Join-Path $repoRoot "android\keystore.properties" }
$props = @{}
if (Test-Path -LiteralPath $propsPath) {
    Get-Content -LiteralPath $propsPath | ForEach-Object {
        if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*)\s*$') {
            $props[$Matches[1]] = $Matches[2]
        }
    }
}

if ([string]::IsNullOrWhiteSpace($KeystorePath)) {
    $KeystorePath = if ($props["storeFile"]) { $props["storeFile"] }
        elseif ($env:LITAPP_KEYSTORE_PATH) { $env:LITAPP_KEYSTORE_PATH }
        else { Join-Path $repoRoot ".cache\signing\litapp-release.jks" }
}
if ([string]::IsNullOrWhiteSpace($Alias)) {
    $Alias = if ($props["keyAlias"]) { $props["keyAlias"] }
        elseif ($env:LITAPP_KEY_ALIAS) { $env:LITAPP_KEY_ALIAS }
        else { "litapp-release" }
}

$ksDir = Split-Path -Parent $KeystorePath
if ($ksDir) { New-Item -ItemType Directory -Force -Path $ksDir | Out-Null }

function Read-PlainSecret([string]$prompt) {
    $secure = Read-Host -Prompt $prompt -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

$storePass = if ($props["storePassword"]) { $props["storePassword"] }
    elseif ($env:LITAPP_KEYSTORE_PASSWORD) { $env:LITAPP_KEYSTORE_PASSWORD }
    else { Read-PlainSecret "Enter keystore password (hidden)" }

if ([string]::IsNullOrWhiteSpace($storePass) -or $storePass.Length -lt 6) {
    throw "Keystore password must be at least 6 characters."
}

$keyPass = if ($props["keyPassword"]) { $props["keyPassword"] }
    elseif ($env:LITAPP_KEY_PASSWORD) { $env:LITAPP_KEY_PASSWORD }
    else { $storePass }

# Passwords are handed to tools via short-lived environment variables, never process argv.
$storeEnvName = "LITAPP_SIGN_STORE_PASS_" + [guid]::NewGuid().ToString("N")
$keyEnvName = "LITAPP_SIGN_KEY_PASS_" + [guid]::NewGuid().ToString("N")

# Step 1: Create keystore only if missing (idempotent, never overwrites).
if (-not (Test-Path -LiteralPath $KeystorePath)) {
    $confirmPass = Read-PlainSecret "Confirm new keystore password (hidden)"
    if ($storePass -ne $confirmPass) {
        throw "Passwords did not match. Keystore was not created."
    }
    Write-Output "Creating new RSA-4096 PKCS12 keystore at $KeystorePath (alias: $Alias)..."
    Set-Item -Path ("Env:" + $storeEnvName) -Value $storePass
    Set-Item -Path ("Env:" + $keyEnvName) -Value $keyPass
    try {
        & $keytool -genkeypair -v `
            -keystore $KeystorePath `
            -storetype PKCS12 `
            -alias $Alias `
            -keyalg RSA `
            -keysize 4096 `
            -validity $ValidityDays `
            -dname $DName `
            -storepass:env $storeEnvName `
            -keypass:env $keyEnvName
        if ($LASTEXITCODE -ne 0) {
            throw "keytool failed to create keystore."
        }
    } finally {
        Remove-Item -Path ("Env:" + $storeEnvName) -ErrorAction SilentlyContinue
        Remove-Item -Path ("Env:" + $keyEnvName) -ErrorAction SilentlyContinue
    }
    Write-Output "Back up $KeystorePath and its password offline. Future app updates require the exact same key."
} else {
    Write-Output "Reusing existing keystore at $KeystorePath (alias: $Alias)."
}

# Step 2: Zipalign to 16 KiB boundary inside .cache\tmp.
$alignedApk = Join-Path $repoRoot (".cache\tmp\litapp-aligned-" + [guid]::NewGuid().ToString("N") + ".apk")
try {
    Write-Output "Aligning APK to 16 KiB pages..."
    & $zipalign -f -P 16 4 $ApkPath $alignedApk
    if ($LASTEXITCODE -ne 0) {
        throw "zipalign failed."
    }

    # Step 3: Sign with apksigner (v2/v3 enabled by default for minSdk 26+).
    Write-Output "Signing APK..."
    Set-Item -Path ("Env:" + $storeEnvName) -Value $storePass
    Set-Item -Path ("Env:" + $keyEnvName) -Value $keyPass
    try {
        & $apksigner sign `
            --ks $KeystorePath `
            --ks-key-alias $Alias `
            --ks-pass ("env:" + $storeEnvName) `
            --key-pass ("env:" + $keyEnvName) `
            --out $OutApk `
            $alignedApk
        if ($LASTEXITCODE -ne 0) {
            throw "apksigner sign failed."
        }
    } finally {
        Remove-Item -Path ("Env:" + $storeEnvName) -ErrorAction SilentlyContinue
        Remove-Item -Path ("Env:" + $keyEnvName) -ErrorAction SilentlyContinue
    }
} finally {
    if (Test-Path -LiteralPath $alignedApk) {
        Remove-Item -LiteralPath $alignedApk -Force -ErrorAction SilentlyContinue
    }
}

# Step 4: Optionally write gitignored root keystore.properties for Gradle release signing.
if ($WriteProperties) {
    $escapedStore = $KeystorePath.Replace('\', '\\')
    @(
        "storeFile=$escapedStore"
        "storePassword=$storePass"
        "keyAlias=$Alias"
        "keyPassword=$keyPass"
    ) | Set-Content -LiteralPath $rootPropsPath -Encoding UTF8
    Write-Output "Wrote gitignored $rootPropsPath"
}

Verify-Apk $OutApk
Publish-ReleaseMappings $OutApk
Write-ChecksumManifest $OutApk
