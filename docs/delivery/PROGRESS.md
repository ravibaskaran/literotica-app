# Progress log

One entry per story, newest last. Each entry records the story ID, the changed paths, the commands actually run, the observed results, the manual or device checks still outstanding, the review outcome and a short demo.

Format:

```
## <story-id> · <title> · <date>
Changed: <paths>
Ran: <commands>
Observed: <results>
Outstanding: <manual or device checks>
Review: <who reviewed, outcome>
Demo: <how to see it>
```

---

## E0-S01 · Canonical design folder and baseline manifest · 8 Dec 2026
Changed: `docs/design/` (created and filled with the five specs, `UI-Reference.pdf`, `Preview.png`, `exports/`, `screens/`), `docs/delivery/pre-move-manifest.txt`
Ran: a PowerShell script that wrote a 92-entry pre-move manifest of path, size and full SHA-256, moved the handoff, then verified every moved file against the manifest and recomputed the aggregate PNG hash.
Observed: 0 manifest verification failures; 0 root leftovers; `LITEAPP-OPENCODE.md`, `opencode.json`, `.opencode/` and `docs/delivery/` still at the root; 82 PNGs present; aggregate manifest hash `3af1916941aa043bc1625f8b1710ee1addf27f61a39e163e31f0003ed67c1ce8`, matching the plan; 0 indexed PNGs missing.
Outstanding: none.
Review: MiniMax, criteria 1 to 4 pass.
Demo: `docs/design/screens/` holds the 82 renders; the root holds only the playbook, agent wiring, README, AGENTS.md, .gitignore and `docs/`.

## E0-S02 · Repository layout record, instruction pointers and PROGRESS.md · 8 Dec 2026
Changed: `docs/delivery/REPO-LAYOUT.md`, `README.md`, `AGENTS.md`, `docs/delivery/PROGRESS.md`
Ran: file writes only.
Observed: every playbook map row is recorded with a status; the README and AGENTS.md point at `docs/design/` and `docs/delivery/`; this log exists. The playbook file itself was left untouched, and the path discrepancy is recorded in REPO-LAYOUT.md instead.
Outstanding: none.
Review: MiniMax.
Demo: open `docs/delivery/REPO-LAYOUT.md`.

## E0-S03 · Git initialisation and ignore rules · 8 Dec 2026
Changed: `.git`, `.gitignore`
Ran: `git init -b main`, `git config --global --add safe.directory E:/tmp/literotica-app`, `git add -A`, `git commit`.
Observed: 105 files tracked, 7.0 MB, working tree clean after the commit, no secret-shaped path in the tracked set (`service.json`, keystores, `local.properties` and `.env` are absent). Git needed the safe-directory exception because the drive does not record ownership.
Outstanding: a named secret scanner was not run; the tracked set was inspected by pattern instead.
Review: MiniMax.
Demo: `git -C E:\tmp\literotica-app log --oneline -1` shows `41b8fef`.

## E0-S04 · Private GitHub import and sync verification · 8 Dec 2026
Changed: remote `origin` on `https://github.com/ravibaskaran/literotica-app.git`
Ran: `gh repo create ravibaskaran/literotica-app --private`, `gh repo view --json ...`, `git push -u origin main`, `git ls-remote`, `git ls-tree -r origin/main`.
Observed: `isPrivate: true`, default branch `main`, local HEAD `41b8fefdeaad8ea32af6dc6310994fcc2586b9d6` equals the remote branch SHA, `@{u}` resolves to `origin/main`, and the remote tree holds the playbook, `docs/design/UI-Reference.pdf`, the three export files, the plan, the backlog, the readiness report and all 82 indexed PNGs.
Outstanding: none.
Review: MiniMax.
Demo: `gh repo view ravibaskaran/literotica-app --json isPrivate`.

## E0-S05 · Toolchain pins: JDK and Gradle wrapper · 8 Dec 2026
Changed: `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`, `gradlew`, `gradlew.bat`, `rust-toolchain.toml`, `docs/delivery/TOOLCHAIN.md`
Ran: downloaded and unpacked Temurin 21.0.13.1+2 and Gradle 9.6.0 into `%LOCALAPPDATA%\litapp-tools`, generated the wrapper with `gradle wrapper --gradle-version 9.6.0 --no-validate-url`, then `.\gradlew.bat --version`.
Observed: `javac 21.0.13.1`; `.\gradlew.bat --version` reports Gradle 9.6.0 on the Temurin 21.0.13.1 launcher. The wrapper could not download its own distribution from `services.gradle.org` (JVM connect timeout, while `curl` succeeds), so the distribution was placed in the wrapper cache at `~/.gradle/wrapper/dists/gradle-9.6.0-bin/42k10rwplmzkhuboz9kdazi7s/`. That is a machine-local workaround, recorded in TOOLCHAIN.md.
Outstanding: on a machine with normal JVM network access the wrapper downloads by itself.
Review: MiniMax.
Demo: `.\gradlew.bat --version`.

## E0-S15 · Android SDK, Build Tools, NDK and platform-tools · 8 Dec 2026
Changed: `%LOCALAPPDATA%\Android\Sdk` (machine-local), `local.properties` (ignored), `docs/delivery/TOOLCHAIN.md`
Ran: `sdkmanager --install platforms/android-36 build-tools/36.0.0 platform-tools ndk/30.0.16248370`, then later `platforms/android-37.2 build-tools/37.0.0`.
Observed: `adb version` reports 1.0.41 / 37.0.3; installed packages are platform 36, platform 37.2, build-tools 36.0.0 and 37.0.0, platform-tools 37.0.3 and NDK 30.0.16248370. `sdkmanager` prints a deprecation notice in favour of the newer `android` CLI.
Outstanding: none.
Review: MiniMax.
Demo: `sdkmanager --list_installed`.

## E0-S16 · Rust Android targets and the bridge choice · 8 Dec 2026
Changed: `crates/litapp-ffi/Cargo.toml`, `crates/litapp-ffi/src/lib.rs`, `tools/build_native.ps1`
Ran: `rustup target add aarch64-linux-android`, `cargo build --release --target aarch64-linux-android -p litapp-ffi`.
Observed: the arm64 library builds and links with the NDK's own `aarch64-linux-android26-clang.cmd`. `cargo-ndk` was not installed and is not needed for this path; the NDK ships the linker wrappers. UniFFI was not used: the bridge is one hand-written JNI function, `Java_com_litapp_core_Native_call`, over the JSON dispatcher, so there is no bindgen, no JNA and no R8 reflective-load risk (decision D-3 changed, see the plan).
Outstanding: the x86_64 target is not installed, because no emulator is authorised.
Review: MiniMax.
Demo: `powershell -File tools\build_native.ps1`.

## E0-S06 · Rust workspace and core skeleton · 8 Dec 2026
Changed: `Cargo.toml`, `crates/litapp-core/`, `crates/litapp-ffi/`
Ran: `cargo test`.
Observed: 27 host tests pass: 15 unit tests, 2 cover-vector tests, 8 storage-flow tests and 2 API-contract tests. `cargo clippy` and `cargo fmt --check` were not run.
Outstanding: clippy and fmt.
Review: MiniMax.
Demo: `cargo test`.

## E0-S07 · Android app shell and build variants · 8 Dec 2026
Changed: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `android/app/build.gradle.kts`, `android/app/src/main/AndroidManifest.xml`, `android/app/src/main/res/`, `android/app/proguard-rules.pro`
Ran: `.\gradlew.bat assembleDebug`, `.\gradlew.bat assembleRelease`.
Observed: the debug APK is 15,983,504 bytes and the minified, debug-signed release APK is 4,380,972 bytes. Both build. The app id is `com.litapp`, minSdk 26, targetSdk 36, compileSdk 37 with minor 2. AGP 9.5.3 has built-in Kotlin, so no Kotlin Android plugin is applied; the Compose compiler plugin is pinned to 2.2.10 to match the Kotlin version AGP brings at runtime.
Outstanding: Android lint was not run as a separate check.
Review: MiniMax.
Demo: `.\gradlew.bat assembleDebug`.

## E0-S08 · Native library build, packaging and ELF alignment · 8 Dec 2026
Changed: `android/app/src/main/jniLibs/arm64-v8a/liblitapp_ffi.so`, `tools/build_native.ps1`
Ran: `tools/build_native.ps1`, then `llvm-readelf -l` on the library extracted from the built APK.
Observed: the packaged `liblitapp_ffi.so` is 2,980,920 bytes and every LOAD segment has alignment `0x4000`, so the 16 KiB page requirement is met on the host. The APK contains exactly one ABI, `arm64-v8a`.
Outstanding: the on-device load, which is E0-S13 and needs the phone.
Review: MiniMax.
Demo: `llvm-readelf -l android\app\src\main\jniLibs\arm64-v8a\liblitapp_ffi.so`.

## E0-S09 · Bridge surface instead of generated bindings · 8 Dec 2026
Changed: `crates/litapp-ffi/src/lib.rs`, `android/app/src/main/java/com/litapp/core/Native.kt`, `android/app/proguard-rules.pro`
Ran: `cargo test`, `.\gradlew.bat assembleRelease`.
Observed: the JNI surface is a single static method, `Native.call(String): String`, kept by an R8 rule so the symbol name survives minification. The minified release APK builds with that rule in place.
Outstanding: the minified build has not been launched on a device, so the reflective-load question is answered only at build time.
Review: MiniMax.
Demo: `android/app/proguard-rules.pro`.

## E1-S01 · Seed data and demo prose · 8 Dec 2026
Changed: `fixtures/prose/the-last-light.md`, `tools/build_seed.py`, `android/app/src/main/assets/seed.json`
Ran: the seed builder, then a JSON and content check.
Observed: the prose is 28,955 characters over 57 paragraphs in four chapters (14, 15, 14 and 14 paragraphs), with a longest paragraph of 1,492 characters, one non-ASCII name and no em dashes. The seed file holds all six handoff keys in the vector order; only The Last Light carries text. Authors and categories come from the baseline: Mara Vale, Elias Reed, Ada North, R. Linden, Ivo Hart and Nora Field. A scan for explicit or violent vocabulary found nothing. The prose is original, fictional and non-erotic.
Outstanding: the owner reviews the prose diff. Two baseline-parity differences are recorded: the baseline's reader render shows the quay and lighthouse sentences in one paragraph while the fixture splits them, and the baseline's find-in-story render attributes "A lamp hanging by the door." to chapter 1 while the fixture places it in chapter 2.
Review: written by the `liteapp-deepseek` child under a bounded brief, checked by MiniMax.
Demo: open `fixtures/prose/the-last-light.md`.

## E1-S02 · Cover key, hash recipe and the six vectors · 8 Dec 2026
Changed: `crates/litapp-core/src/cover.rs`, `crates/litapp-core/tests/cover_vectors.rs`
Ran: `cargo test`.
Observed: all six handoff vectors match the documented recipe exactly, and a renamed work keeps its key.
Outstanding: none.
Review: MiniMax.
Demo: `cargo test --test cover_vectors`.

## E1-S03 · Jacket renderer and theme-aware outline · 8 Dec 2026
Changed: `android/app/src/main/java/com/litapp/ui/Cover.kt`, `Theme.kt`, `android/app/src/test/java/com/litapp/ui/ThemeTest.kt`
Ran: `.\gradlew.bat testDebugUnitTest`.
Observed: 4 of 4 host tests pass. The outline is derived per palette and reaches at least 3:1 against its own paper and 1.5:1 against the surface, or is skipped when the paper already separates by 3:1. Text roles pass 4.5:1 in both palettes.
Outstanding: every visual check. The renderer draws the baseline band geometry (14 paths before the clip) but has never been compared with a render, because no device capture was allowed in this phase.
Review: MiniMax.
Demo: install the APK and open Explore.

## E1-S05 · Theme system and synchronous cold-start read · 8 Dec 2026
Changed: `android/app/src/main/java/com/litapp/ui/Theme.kt`, `ThemeStore.kt`, `MainActivity.kt`
Ran: `.\gradlew.bat testDebugUnitTest`.
Observed: the override is read synchronously in `onCreate` and applied to the window background, status bar and navigation bar before any content is composed. System mode follows the device configuration.
Outstanding: the no-flash check and the System-mode live change are device checks.
Review: MiniMax.
Demo: Appearance in the app.

## E1-S06 · Storage schema, migrations and FTS5 · 8 Dec 2026
Changed: `crates/litapp-core/src/store.rs`
Ran: `cargo test`.
Observed: SQLite with WAL and FTS5, one forward-only migration applied in a transaction, and eight storage-flow tests covering idempotent seeding, reopening, the byte budget, anchors, bookmarks, saved works, history and search.
Outstanding: the v1 database fixture that E6-S14 will migrate from is not committed yet.
Review: MiniMax.
Demo: `cargo test --test store_flow`.

## E1-S07 · Block model, deterministic splitting and windowed reads · 8 Dec 2026
Changed: `crates/litapp-core/src/blocks.rs`, `store.rs`
Ran: `cargo test`.
Observed: splitting is deterministic and layout-independent, a block larger than the budget is returned whole once, and the window advances.
Outstanding: none on the host.
Review: MiniMax.
Demo: `cargo test`.

## E1-S08 · Anchor model, resolution states and locate() · 8 Dec 2026
Changed: `crates/litapp-core/src/anchor.rs`, `store.rs`
Ran: `cargo test`.
Observed: exact, moved, clamped and not-found resolutions all behave as specified, including an emoji and RTL paragraph and a UTF-16 offset.
Outstanding: the on-device restore is E1-S26.
Review: MiniMax.
Demo: `cargo test --test store_flow`.

## E1-S29, E1-S09, E1-S11, E1-S16, E1-S19, E1-S22 · First-build screens · 8 Dec 2026
Changed: `android/app/src/main/java/com/litapp/ui/AppState.kt`, `Screens.kt`, `MainActivity.kt`, `android/app/src/main/java/com/litapp/core/Repo.kt`, `data/Models.kt`
Ran: `.\gradlew.bat assembleDebug`, `.\gradlew.bat testDebugUnitTest`.
Observed: the app has four top-level destinations with Search and Account as placeholders, an Explore list with a continue-reading card, a details screen with Read and Save on device, a reader with tap-to-mark, bookmarking and restore from the stored anchor, a Library with four shelves, and an Appearance screen with System, Light and Dark. Bookmarks, reading position, saved works and history are stored in SQLite through the core.
Outstanding: every device check in `docs/delivery/DEVICE-TEST-CHECKLIST.md`. The reader has no progress line, no chapter navigation and no typography controls; Contents, Find in story, Bookmarks list, Device lists, Save destination sheet, Privacy and storage, Downloads screen, Offline screen and the illustrated fallback are not in this build.
Review: MiniMax.
Demo: install the APK.

## Not in this build, by design or by scope
- **E0-S10 and E0-S11, the transport boundary.** The owner asked for an offline first APK with fixtures, so no HTTP client, response record, generation, staging or publish path exists yet.
- **E0-S12, host CI.** No workflow file exists.
- **E0-S13, E0-S14, E0-S17 and every device story.** The owner asked not to use the phone in this phase.
- **E1-S04, jacket golden images.** Needs a render host decision.
- **E1-S10, the browser launch.** Seeded works have no Literotica URL, so the feedback entry and Share are omitted rather than dead controls (plan finding F10).
- **E1-S12 to E1-S15, E1-S17, E1-S18, E1-S20 to E1-S21, E1-S23 to E1-S25, E1-S28 and E1-S30.** Not implemented.

