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
cargo clippy --workspace --all-targets --locked --offline -- -D warnings

# Run after native/core changes or if the arm64 JNI binary needs building.
# The script builds --locked --offline and verifies every LOAD segment plus the JNI export.
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\build_native.ps1"

.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --offline
# Only for safe release checks, preserving existing signed artifacts:
.\gradlew.bat :app:lintVitalRelease :app:assembleRelease --offline
```

Run from the repo root, not android/. Output: android/app/build/outputs/apk/debug/app-debug.apk. Keep caches under .cache, credentials and signing settings untracked. Ask before installing dependencies or changing tool versions.

## Approved release builds

Only with approval: freeze the source, then rebuild native code from that freeze before assembling Android. Replace placeholders with the approved unused version. Never overwrite a signed set.

```powershell
. ".\tools\build_env.ps1"
$env:CARGO_TARGET_DIR = Join-Path (Get-Location) ".cache\release-preflight\native-staging" # fresh ignored target
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\build_native.ps1"
.\gradlew.bat :app:assembleRelease --offline "-Dkotlin.compiler.execution.strategy=in-process" "-Pkotlin.incremental=false"
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\sign_release.ps1" -OutApk ".\.cache\release\litapp-<version>-arm64-v8a-signed.apk"
# sign_release.ps1 copies and hash-verifies actual R8 mapping.txt/mapping.prt/seeds.txt into .cache/release,
# verifies mapping.txt pg_map_id against packaged DEX, records sidecar hashes in checksums.txt, and refuses unsafe reuse.
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\release_preflight.ps1" -ApkPath ".\.cache\release\litapp-<version>-arm64-v8a-signed.apk" -ExpectedVersionCode <n> -ExpectedVersionName "<version>"
```

`tools/release_preflight.ps1` fails closed unless a fresh locked offline arm64 build from the current Rust source matches the staging `jniLibs` bytes and the actual `lib/arm64-v8a/liblitapp_ffi.so` entry inside the APK byte-for-byte, and aapt2 reports package `com.litapp`, ABI `arm64-v8a`, and expected version. No stripping is configured, so byte-exact matching is required; do not accept timestamp-only or stale copies. The APK must be built from the committed source freeze; native hash provenance is recorded in the release evidence.

## Retention

Separate owner approval is mandatory before deleting artifacts. Latest-only retention is supported by `tools/prune_release.ps1` (dry-run by default):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\prune_release.ps1" -ExpectedVersionCode <n> -ExpectedVersionName "<version>"
# After verifying the replacement APK, signing it and installing it with matching digest:
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\prune_release.ps1" -Apply -InstalledDigest <installed-sha256> -ExpectedVersionCode <n> -ExpectedVersionName "<version>"
```

The helper operates only on direct regular files in `.cache\release`, refuses links, reparse points, subdirectories, alternate paths, ambiguous identities, newer unverified builds and incomplete keep sets (versioned signed APK, matching checksums, matching R8 `.txt`/`.prt` mappings and generated sidecars). It selects the newest verified build by manifest versionCode, never modification time, removes superseded versions and the redundant unversioned alias, and reports unknown files separately. Never run `-Apply` before verifying the replacement APK and its in-place installation. The latest verified versioned APK is the release artifact; consumers must not rely on the unversioned alias.

## Credential-free QA commands

Repeatable host SOURCE tests (Rust fmt/test/clippy + Android JVM unit tests, project-local caches, no device or network). These are source tests, not acceptance tests of a built APK:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\test_host.ps1
pwsh -NoProfile -File .\tools\test_host.ps1
```

`test_host.ps1` resolves Cargo from the documented user toolchain (`%USERPROFILE%\.cargo\bin\cargo.exe`, or `-CargoPath`) and the wrapper from the repo (or `-GradlePath`), never from PATH. It clears stale JUnit XML first, refuses absent/empty/stale/unreadable XML, zero totals, failures, errors and skips, and exits `0` only for a full pass, `2` for a partial run (`-SkipRust`, `-SkipAndroid`, `-AndroidFilter`), `1` for any failure or tool/validation error. It writes a sanitized manifest (`.cache\qa\host-test-manifest.json`; `.cache\qa\host\host-test-manifest.json` via `qa_runner.ps1`) with suite/class names, counts, relative target source names and generic failure/floor metadata only (no absolute paths, usernames or test stdout), checks the expected Cargo test target list and zero-test targets, and applies full-run floors of 120 Android suites, 1050 Android tests and 110 Rust passes.

Safe QA status runner (default host mode; device modes require explicit `-ApproveDevice`; never reads UI text, captures screenshots/XML/logs, types credentials or changes settings):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1 -Mode guest-device -ApproveDevice
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\qa_runner.ps1 -Mode resume-signed-in -ApproveDevice
```

Host mode launches `test_host.ps1` through an absolute, validated shell executable (current supported shell, `%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe` or `C:\Program Files\PowerShell\7\pwsh.exe`); override with `-ShellPath` or `LITAPP_QA_SHELL`. The child exit code is captured immediately; a missing shell, missing Cargo/Gradle, non-zero child exit, partial host run or failed ledger write never returns success. Ledgers are schema 2 (`mode`, `testTarget`, `sourceCommit`, installed APK identity in device modes, `exitCode`, allowlisted scenarios) in `.cache/qa/status.json`, `.cache/qa/status-<mode>.json` and `.cache/qa/history.jsonl`. Device modes record only digest/version/process/foreground preflight; an alive process is not proof of a signed-in user and interactive UI cases stay `OPEN`.

Negative/positive checks for the scripts (34 checks: 33 named cases plus scratch-cleanup; isolated scratch under `.cache\qa-selftest\<timestamp>\`; stub shells/gradles/cargo/adb and stub signing/preflight tools for failure injection, including no-device, metadata-mismatch, guest-device/resume preflight, ignored-test isolation, missing/zero-test Cargo targets, suite floors, sanitized manifest, stale-manifest clean failure and stale-build refusal cases). The stub cases do not require a connected phone; no UI text, app launch, network, cookies or credentials are used:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\test_qa_scripts.ps1
pwsh -NoProfile -File .\tools\test_qa_scripts.ps1
```

## Owner-approved device work only

Check [readiness](READINESS.md) first. Do not use a guest runner, reinstall, capture private content, or change settings while a member is signed in. Runner preflights verify process and artifact state, not UI interactions.

Use the SDK above and target the Poco X6 Pro (Android 16) explicitly with `adb -s KRTCNJXCR4JZ55OV` for every command. Verify the device and original settings first. Inspect tools/device_checks.ps1 and tools/device_capture.ps1 for device targeting and use output paths outside Git. No private screenshots, XML dumps or logs.

- Preserve active member sessions. Only on an approved guest cold-launch test, force-stop com.litapp before launching a route. Dismiss the keyboard before scrolling.
- Capture with `shell screencap -p` to a temporary `/data/local/tmp` path then `pull`, never PowerShell stdout redirection; the scripts delete the remote file and target PNG before pulling and clean up in finally.
- `tools/device_checks.ps1` and `tools/device_capture.ps1` require an explicit `-Serial` matching a connected device and capture/restore night mode, wm size, wm density, font scale and rotation state in finally. With permission only: use wm size 784x1632 and wm density 320 for 392 x 816 dp. Recorded Poco defaults: wm size reset (1220x2712), wm density reset (480), settings put system font_scale 1.0, cmd uimode night no. Preserve different initial settings if found.
