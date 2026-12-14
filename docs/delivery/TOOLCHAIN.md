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
$env:JAVA_HOME = "C:\Users\Ravi Baskaran\AppData\Local\litapp-tools\jdk\jdk-21.0.13.1+2"
$env:ANDROID_HOME = "C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk"
$env:LOCALAPPDATA = "C:\Users\Ravi Baskaran\AppData\Local"

cargo fmt --all -- --check
cargo test --workspace --locked --offline

# Run after native/core changes or if the arm64 JNI binary needs building.
powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\build_native.ps1"

& "<repo-root>\gradlew.bat" :app:lintDebug :app:assembleDebug --offline
```

Run `.\gradlew.bat :app:testDebugUnitTest` only when specifically validating host unit fixtures, and omit `--offline` once network dependencies are cached or updated. The debug APK is `android/app/build/outputs/apk/debug/app-debug.apk`. Do not add machine-local settings or signing keystores to Git. Device and release validation remain separate.
