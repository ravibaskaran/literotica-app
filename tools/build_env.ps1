# Dot-source this script before Gradle, Cargo, or Android CLI builds so caches
# and temporary artefacts stay under E:\tmp\literotica-app\.cache instead of
# spilling into C:\Users\<user>.
#
#   . .\tools\build_env.ps1

$repoRoot = Split-Path -Parent $PSScriptRoot
$cacheRoot = Join-Path $repoRoot ".cache"
$dirs = @(
    $cacheRoot,
    (Join-Path $cacheRoot "tmp"),
    (Join-Path $cacheRoot "gradle"),
    (Join-Path $cacheRoot "android"),
    (Join-Path $cacheRoot "cargo-target"),
    (Join-Path $cacheRoot "captures"),
    (Join-Path $cacheRoot "checks")
)
foreach ($d in $dirs) {
    New-Item -ItemType Directory -Force -Path $d | Out-Null
}

$env:TEMP = Join-Path $cacheRoot "tmp"
$env:TMP = Join-Path $cacheRoot "tmp"
$env:GRADLE_USER_HOME = Join-Path $cacheRoot "gradle"
$env:ANDROID_USER_HOME = Join-Path $cacheRoot "android"
$env:CARGO_TARGET_DIR = Join-Path $cacheRoot "cargo-target"

# Point to existing JDK 21 install if JAVA_HOME is unset or points to a JRE without javac.
if (-not $env:JAVA_HOME -or -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME "bin\javac.exe"))) {
    $env:JAVA_HOME = "C:\Users\Ravi Baskaran\AppData\Local\litapp-tools\jdk\jdk-21.0.13.1+2"
}
if (-not $env:ANDROID_HOME) {
    $env:ANDROID_HOME = "C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk"
}
if (-not $env:LOCALAPPDATA) {
    $env:LOCALAPPDATA = "C:\Users\Ravi Baskaran\AppData\Local"
}

Write-Output "Build caches and temp artefacts configured under $cacheRoot"
