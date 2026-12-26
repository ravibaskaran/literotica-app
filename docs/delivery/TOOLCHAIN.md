# Toolchain and host checks

Build from the repository root. Version pins come from the checked-in Gradle, Rust and native build files; do not infer installed tools from PATH.

| Component | Project pin / location |
|---|---|
| JDK | Temurin 21 at `C:\Users\Ravi Baskaran\AppData\Local\litapp-tools\jdk\jdk-21.0.13.1+2` |
| Gradle | Wrapper 9.6.0; local distribution at `C:\Users\Ravi Baskaran\AppData\Local\litapp-tools\gradle\gradle-9.6.0` |
| Application | Android Gradle Plugin 9.5.3; Kotlin Compose plugin 2.2.10; Compose BOM 2026.11.01 |
| SDK | `C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk`; compile API 37.2, target 36, minimum 26 |
| Native build | NDK 30.0.16248370; Rust 1.99.1; package ABI `arm64-v8a` |
| ADB and package inspection | SDK `platform-tools\adb.exe`; SDK `build-tools\36.0.0` for current local verification |

```powershell
# Keep Gradle, Android, Cargo target, and temp caches under E:\tmp\literotica-app\.cache
. ".\tools\build_env.ps1"

cargo fmt --all -- --check
cargo test --workspace --locked --offline
cargo clippy --workspace --all-targets --locked --offline

# Run after native/core changes or if the arm64 JNI binary needs building.
# The script builds --locked --offline and verifies every LOAD segment plus the JNI export.
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\build_native.ps1"

.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --offline
# Only for safe release checks, preserving existing signed artifacts:
.\gradlew.bat :app:lintVitalRelease :app:assembleRelease --offline
```

Run from the repo root, not android/. Output: android/app/build/outputs/apk/debug/app-debug.apk. Keep caches under .cache, credentials and signing settings untracked. Ask before installing dependencies or changing tool versions.

## Release build preflight and latest-only retention

Run after committing the source freeze and building the fresh native library from that source (locked offline arm64 release) before signing:

```powershell
. ".\tools\build_env.ps1"
$env:CARGO_TARGET_DIR = Join-Path (Get-Location) ".cache\release-preflight\native-staging" # fresh ignored target
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\build_native.ps1"
.\gradlew.bat :app:assembleRelease --offline "-Dkotlin.compiler.execution.strategy=in-process" "-Pkotlin.incremental=false"
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\sign_release.ps1" -Force -OutApk ".\.cache\release\litapp-<version>-arm64-v8a-signed.apk"
# sign_release.ps1 copies and hash-verifies actual R8 mapping.txt/mapping.prt/seeds.txt into .cache/release,
# verifies mapping.txt pg_map_id against packaged DEX, records sidecar hashes in checksums.txt, and refuses unsafe reuse.
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\release_preflight.ps1" -ApkPath ".\.cache\release\litapp-<version>-arm64-v8a-signed.apk" -ExpectedVersionCode <n> -ExpectedVersionName "<version>"
```

`tools/release_preflight.ps1` fails closed unless a fresh locked offline arm64 build from the current Rust source matches the staging `jniLibs` bytes and the actual `lib/arm64-v8a/liblitapp_ffi.so` entry inside the APK byte-for-byte, and aapt2 reports package `com.litapp`, ABI `arm64-v8a`, and expected version. No stripping is configured, so byte-exact matching is required; do not accept timestamp-only or stale copies. The APK must be built from the committed source freeze; native hash provenance is recorded in the release evidence.

Latest-only retention is automated by `tools/prune_release.ps1` (dry-run by default):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\prune_release.ps1" -ExpectedVersionCode <n> -ExpectedVersionName "<version>"
# After verifying the replacement APK, signing it and installing it with matching digest:
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\prune_release.ps1" -Apply -InstalledDigest <installed-sha256> -ExpectedVersionCode <n> -ExpectedVersionName "<version>"
```

The helper operates only on direct regular files in `.cache\release`, refuses links, reparse points, subdirectories, alternate paths, ambiguous identities, newer unverified builds and incomplete keep sets (versioned signed APK, matching checksums, matching R8 `.txt`/`.prt` mappings and generated sidecars). It selects the newest verified build by manifest versionCode, never modification time, removes superseded versions and the redundant unversioned alias, and reports unknown files separately. Never run `-Apply` before verifying the replacement APK and its in-place installation. The latest verified versioned APK is the release artifact; consumers must not rely on the unversioned alias.

## Credential-free QA commands

Repeatable host-only tests (Rust fmt/test/clippy + Android JVM unit tests, project-local caches, no device or network):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\test_host.ps1
```

Safe QA status runner (default host mode; device modes require explicit approval, never read UI text, capture screenshots/XML/logs, type credentials or change settings):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1 -Mode guest-device -ApproveDevice
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1 -Mode resume-signed-in -ApproveDevice
```

The runner writes only allowlisted build identity/scenario/outcome-code status to `.cache/qa/status.json`. Interactive UI cases without a safe black-box automation companion remain `OPEN` and owner-assisted sign-in stays on the phone only.

## Owner-approved device work only

Use the SDK above and target the Poco X6 Pro (Android 16) explicitly with `adb -s KRTCNJXCR4JZ55OV` for every command. Verify the device and original settings first. Inspect tools/device_checks.ps1 and tools/device_capture.ps1 for device targeting and use output paths outside Git. No private screenshots, XML dumps or logs.

- Force-stop com.litapp before cold launch with a route. Dismiss the keyboard before scrolling.
- Capture with `shell screencap -p /sdcard/screen.png` then `pull`, never PowerShell stdout redirection.
- With permission only: use wm size 784x1632 and wm density 320 for 392 x 816 dp. In finally restore and verify original values. Recorded Poco defaults: wm size reset (1220x2712), wm density reset (480), settings put system font_scale 1.0, cmd uimode night no. Preserve different initial settings if found.
