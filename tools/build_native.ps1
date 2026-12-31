param(
  [string]$Abi = "arm64-v8a",
  [string]$Api = "26",
  [string]$OutputDir = "",
  [string]$CargoPath = ""
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot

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

$cargo = Resolve-CargoExecutable $CargoPath
$cargoDir = Split-Path -Parent $cargo
if (($env:PATH -split ';') -notcontains $cargoDir) { $env:PATH = "$cargoDir;$env:PATH" }

$cacheRoot = Join-Path $root ".cache"
$tmpDir = Join-Path $cacheRoot "tmp"
$targetDir = if ($env:CARGO_TARGET_DIR) { $env:CARGO_TARGET_DIR } else { Join-Path $cacheRoot "cargo-target" }
New-Item -ItemType Directory -Force -Path $tmpDir, $targetDir | Out-Null
$env:TEMP = $tmpDir
$env:TMP = $tmpDir
$env:CARGO_TARGET_DIR = $targetDir

$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$ndk = "$sdk\ndk\30.0.16248370"
$bin = "$ndk\toolchains\llvm\prebuilt\windows-x86_64\bin"

$triple = switch ($Abi) {
  "arm64-v8a" { "aarch64-linux-android" }
  "x86_64" { "x86_64-linux-android" }
  default { throw "unsupported abi: $Abi" }
}
$clang = Join-Path $bin "$triple$Api-clang.cmd"
if (-not (Test-Path $clang)) { throw "linker not found: $clang" }

$tripleUpper = $triple.ToUpper().Replace('-', '_')
$tripleEnv = $triple.Replace('-', '_')

$env:CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER = $null
$env:CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER = $null
Set-Item -Path "Env:CARGO_TARGET_${tripleUpper}_LINKER" -Value $clang
Set-Item -Path "Env:CC_$tripleEnv" -Value $clang
Set-Item -Path "Env:AR_$tripleEnv" -Value (Join-Path $bin "llvm-ar.exe")
# 16 KiB page support: align every LOAD segment to 16 KiB.
Set-Item -Path "Env:CARGO_TARGET_${tripleUpper}_RUSTFLAGS" -Value "-C link-arg=-Wl,-z,max-page-size=16384"

Write-Output "building $triple with $clang (cargo: $cargo)"
& $cargo build --release --locked --offline --target $triple -p litapp-ffi --manifest-path (Join-Path $root "Cargo.toml")
if ($LASTEXITCODE -ne 0) { throw "cargo build failed" }

$so = Join-Path $targetDir "$triple\release\liblitapp_ffi.so"
if (-not (Test-Path -LiteralPath $so -PathType Leaf)) { throw "missing $so" }
if ((Get-Item -LiteralPath $so).Length -le 0) { throw "fresh native library is empty: $so" }

# Verify the fresh build output before it can overwrite jniLibs or OutputDir.
$readelf = Join-Path $bin "llvm-readelf.exe"
if (-not (Test-Path -LiteralPath $readelf -PathType Leaf)) {
  throw "llvm-readelf not found for alignment verification: $readelf"
}
$headers = & $readelf -l $so
if ($LASTEXITCODE -ne 0) { throw "llvm-readelf failed for $so" }
$loadLines = @($headers | Where-Object { $_ -match '^\s*LOAD\s' })
$loadAligns = @()
foreach ($line in $loadLines) {
  $tokens = @($line -split '\s+' | Where-Object { $_ -ne '' })
  if ($tokens.Count -gt 0) { $loadAligns += $tokens[-1] }
}
$aligns = @($loadAligns | Sort-Object -Unique)
Write-Output "LOAD segments: $($loadLines.Count); alignments: $($aligns -join ', ')"
if ($Abi -eq "arm64-v8a") {
  $bad = @($loadAligns | Where-Object { $_ -ne "0x4000" })
  if ($loadLines.Count -eq 0 -or $bad.Count -gt 0) {
    throw "16 KiB alignment check failed: every LOAD segment must be 0x4000, saw $($aligns -join ', ')"
  }
}

$nm = Join-Path $bin "llvm-nm.exe"
if (-not (Test-Path -LiteralPath $nm -PathType Leaf)) {
  throw "llvm-nm not found for JNI export verification: $nm"
}
$exports = & $nm --dynamic --defined-only $so
if ($LASTEXITCODE -ne 0) { throw "llvm-nm failed for $so" }
if (-not ($exports | Select-String -Pattern '\sJava_com_litapp_core_Native_call$')) {
  throw "missing JNI export Java_com_litapp_core_Native_call"
}
Write-Output "JNI export verified: Java_com_litapp_core_Native_call"
$libraryHash = (Get-FileHash -LiteralPath $so -Algorithm SHA256).Hash
Write-Output "fresh liblitapp_ffi.so SHA-256: $libraryHash"

$out = if ([string]::IsNullOrWhiteSpace($OutputDir)) { Join-Path $root "android\app\src\main\jniLibs\$Abi" } else { $OutputDir }
New-Item -ItemType Directory -Force -Path $out | Out-Null
$dest = Join-Path $out "liblitapp_ffi.so"
$tmpCopy = Join-Path $out ("liblitapp_ffi.so.tmp-" + [guid]::NewGuid().ToString("N"))
$backup = $null
$outHash = ""
try {
  Copy-Item -LiteralPath $so -Destination $tmpCopy -Force
  $tmpHash = (Get-FileHash -LiteralPath $tmpCopy -Algorithm SHA256).Hash
  if ($tmpHash -ne $libraryHash) { throw "staged copy hash mismatch: $tmpCopy" }
  if (Test-Path -LiteralPath $dest -PathType Leaf) {
    $backup = Join-Path $out ("liblitapp_ffi.so.bak-" + [guid]::NewGuid().ToString("N"))
    [IO.File]::Replace($tmpCopy, $dest, $backup, $true)
  } else {
    Move-Item -LiteralPath $tmpCopy -Destination $dest
  }
  $outHash = (Get-FileHash -LiteralPath $dest -Algorithm SHA256).Hash
  if ($outHash -ne $libraryHash) { throw "copied native library hash mismatch at $dest" }
} catch {
  if ($null -ne $backup -and (Test-Path -LiteralPath $backup)) {
    Move-Item -LiteralPath $backup -Destination $dest -Force -ErrorAction SilentlyContinue
  }
  throw
} finally {
  if (Test-Path -LiteralPath $tmpCopy) { Remove-Item -LiteralPath $tmpCopy -Force -ErrorAction SilentlyContinue }
  if ($null -ne $backup -and (Test-Path -LiteralPath $backup)) { Remove-Item -LiteralPath $backup -Force -ErrorAction SilentlyContinue }
}
Write-Output "copied to $dest"
Write-Output "liblitapp_ffi.so SHA-256: $outHash"
Write-Output "native build ok"
