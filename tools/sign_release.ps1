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

.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\sign_release.ps1

.EXAMPLE
    powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\sign_release.ps1 -VerifyOnly -OutApk .\.cache\release\litapp-arm64-v8a-signed.apk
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
    [switch]$Force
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

foreach ($tool in @($keytool, $zipalign, $apksigner)) {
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
    $OutApk = Join-Path $repoRoot ".cache\release\litapp-arm64-v8a-signed.apk"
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
    & $apksigner verify --print-certs $path
    if ($LASTEXITCODE -ne 0) {
        throw "apksigner verification failed for $path"
    }
    $item = Get-Item -LiteralPath $path
    $hash = (Get-FileHash -LiteralPath $path -Algorithm SHA256).Hash
    Write-Output ""
    Write-Output "Signed APK ready:"
    Write-Output "  Path:   $($item.FullName)"
    Write-Output "  Size:   $([math]::Round($item.Length / 1MB, 2)) MB ($($item.Length) bytes)"
    Write-Output "  SHA256: $hash"
}

if ($VerifyOnly) {
    Verify-Apk $OutApk
    exit 0
}

# Idempotent fast path: if target signed APK already exists and verifies, reuse it unless -Force.
if (-not $Force -and (Test-Path -LiteralPath $OutApk)) {
    Write-Output "Existing output found at $OutApk. Checking signature (use -Force to re-sign)..."
    & $apksigner verify $OutApk 2>$null
    if ($LASTEXITCODE -eq 0) {
        Verify-Apk $OutApk
        exit 0
    }
    Write-Output "Existing output is unsigned or invalid; re-signing."
}

if (-not (Test-Path -LiteralPath $ApkPath)) {
    throw "Input APK not found: $ApkPath. Run .\gradlew.bat :app:assembleRelease first."
}

# Load optional android/keystore.properties without printing secret values.
$propsPath = Join-Path $repoRoot "android\keystore.properties"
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

# Step 1: Create keystore only if missing (idempotent, never overwrites).
if (-not (Test-Path -LiteralPath $KeystorePath)) {
    $confirmPass = Read-PlainSecret "Confirm new keystore password (hidden)"
    if ($storePass -ne $confirmPass) {
        throw "Passwords did not match. Keystore was not created."
    }
    Write-Output "Creating new RSA-4096 PKCS12 keystore at $KeystorePath (alias: $Alias)..."
    & $keytool -genkeypair -v `
        -keystore $KeystorePath `
        -storetype PKCS12 `
        -alias $Alias `
        -keyalg RSA `
        -keysize 4096 `
        -validity $ValidityDays `
        -dname $DName `
        -storepass $storePass `
        -keypass $keyPass
    if ($LASTEXITCODE -ne 0) {
        throw "keytool failed to create keystore."
    }
    Write-Output "Back up $KeystorePath and its password offline. Future app updates require the exact same key."
} else {
    Write-Output "Reusing existing keystore at $KeystorePath (alias: $Alias)."
}

# Step 2: Zipalign to 16 KiB boundary inside .cache\tmp.
$alignedApk = Join-Path $repoRoot ".cache\tmp\litapp-aligned.apk"
if (Test-Path -LiteralPath $alignedApk) {
    Remove-Item -LiteralPath $alignedApk -Force
}
Write-Output "Aligning APK to 16 KiB pages..."
& $zipalign -f -P 16 4 $ApkPath $alignedApk
if ($LASTEXITCODE -ne 0) {
    throw "zipalign failed."
}

# Step 3: Sign with apksigner (v2/v3 enabled by default for minSdk 26+).
Write-Output "Signing APK..."
& $apksigner sign `
    --ks $KeystorePath `
    --ks-key-alias $Alias `
    --ks-pass "pass:$storePass" `
    --key-pass "pass:$keyPass" `
    --out $OutApk `
    $alignedApk
if ($LASTEXITCODE -ne 0) {
    throw "apksigner sign failed."
}

if (Test-Path -LiteralPath $alignedApk) {
    Remove-Item -LiteralPath $alignedApk -Force
}

# Step 4: Optionally write gitignored android/keystore.properties for Gradle release signing.
if ($WriteProperties) {
    $escapedStore = $KeystorePath.Replace('\', '\\')
    @(
        "storeFile=$escapedStore"
        "storePassword=$storePass"
        "keyAlias=$Alias"
        "keyPassword=$keyPass"
    ) | Set-Content -LiteralPath $propsPath -Encoding UTF8
    Write-Output "Wrote gitignored $propsPath"
}

Verify-Apk $OutApk
