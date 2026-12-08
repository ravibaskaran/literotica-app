# Toolchain pins

Recorded 8 December 2026 during the M0 build baseline. Every later story asserts against this file.

## Host

| Component | Pinned version | Location |
|---|---|---|
| JDK | Temurin 21.0.13.1+2 (LTS) | `C:\Users\Ravi Baskaran\AppData\Local\litapp-tools\jdk\jdk-21.0.13.1+2` |
| Gradle | 9.6.0 (wrapper committed, distribution primed locally) | `C:\Users\Ravi Baskaran\AppData\Local\litapp-tools\gradle\gradle-9.6.0` |
| Rust | 1.99.1, pinned in `rust-toolchain.toml` | system rustup |
| Android targets | `aarch64-linux-android` | rustup |

## Android SDK

| Component | Pinned version |
|---|---|
| SDK root | `C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk` (also in `local.properties`, which is not tracked) |
| Platform | `platforms/android-36` |
| Build Tools | `build-tools/36.0.0` |
| Platform Tools | `platform-tools` 37.0.3 |
| NDK | `ndk/30.0.16248370` (r30) |

## Build plugins and libraries

| Component | Pinned version | Note |
|---|---|---|
| Android Gradle Plugin | 9.5.3 | AGP 9 has built-in Kotlin, so no `org.jetbrains.kotlin.android` plugin |
| Kotlin Gradle plugin | 2.2.10 | Brought in at runtime by AGP 9.5 |
| Compose compiler plugin | `org.jetbrains.kotlin.plugin.compose` 2.2.10 | Must match the Kotlin version |
| Compose BOM | 2026.11.01 | |
| material-icons-core | managed by the BOM (1.7.8) | Compose Material 3 does not bring the icon set; the baseline uses icons on every navigation and list row |
| activity-compose | 1.13.0 | |
| JUnit | 4.13.2 | Host unit tests |

## Rust crates

| Crate | Version |
|---|---|
| `rusqlite` | 0.43.0 with the `bundled` feature (SQLite compiled in, no system library) |
| `sha2` | 0.11.3 |
| `serde`, `serde_json` | 1.x |
| `jni` | 0.21.1 |

## Commands

```powershell
$env:JAVA_HOME = "C:\Users\Ravi Baskaran\AppData\Local\litapp-tools\jdk\jdk-21.0.13.1+2"
$env:ANDROID_HOME = "C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk"

# Native library for arm64, with the 16 KiB alignment check
powershell -NoProfile -ExecutionPolicy Bypass -File tools\build_native.ps1

# Host checks and APK
cargo test
.\gradlew.bat assembleDebug
```

## Notes

- `.\gradlew.bat` needs the Gradle distribution in the wrapper cache. This machine cannot download from `services.gradle.org` from a JVM, so the distribution was placed in `~/.gradle/wrapper/dists/gradle-9.6.0-bin/42k10rwplmzkhuboz9kdazi7s/`. A machine with normal network access downloads it automatically.
- The Dimensity 8300-Ultra in the Poco X6 Pro has no 32-bit support, so `armeabi-v7a` is out of scope and only `arm64-v8a` is packaged.
- `local.properties` is machine-local and ignored by Git.
