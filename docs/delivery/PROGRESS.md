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


## Second build session, 8 December 2026

The owner answered the open decisions (dual MIT and Apache 2.0 licence, no automated Play submission, no tablet work) and asked for the work to continue. Five screens were written by the `liteapp-deepseek` child in parallel, each in its own file, then integrated and built here.

### Core additions
Changed: `crates/litapp-core/src/store.rs`, `src/api.rs`, `tests/store_flow.rs`, `tests/api_flow.rs`
Ran: `cargo test`.
Observed: 30 host tests pass (15 unit, 2 cover vectors, 2 API contract, 11 storage flow). New core methods: `update_bookmark`, `clear_history`, `storage_stats`. `list_works` and `open_work` now also return the last access time, the chapter of the saved position and the percentage of that chapter, so a history row can read "09:18 · Chapter 2 · 38%".
Outstanding: none on the host.
Review: MiniMax.
Demo: `cargo test --test store_flow`.

### E1-S13 and E1-S14, Contents and Bookmarks
Changed: `android/app/src/main/java/com/litapp/ui/ContentsScreen.kt`, `AppState.kt`
Ran: `.\gradlew.bat assembleDebug`.
Observed: kicker and serif title, pill tabs, numbered chapter rows with Finished, Current chapter with a percentage or Unread and a trailing icon, quote blocks for bookmarks, note editing, a delete confirmation that names what is removed, and "Bookmark current position". Opening a chapter or a bookmark now lands on that paragraph, because `openReader` takes an explicit target that wins over the stored position.
Outstanding: the visual comparison, and the series section, which has no data.
Review: written by the `liteapp-deepseek` child, integrated by MiniMax.
Demo: open a work, then the contents icon in the reader.

### E1-S15, Find in story
Changed: `android/app/src/main/java/com/litapp/ui/FindScreen.kt`
Ran: `.\gradlew.bat assembleDebug`.
Observed: 250 ms debounce, case-insensitive match emphasis, quote blocks, "N matches" with a next-match action and a bottom next-match button, and three explicit states including the 50-result cap line.
Outstanding: the baseline groups two hits under one chapter heading and shows a quote only for the current match; this build repeats the chapter per row.
Review: written by the `liteapp-deepseek` child, integrated by MiniMax.
Demo: reader, then the find entry point.

### E1-S12, Reading appearance
Changed: `android/app/src/main/java/com/litapp/ui/ReaderSettings.kt`, `ReaderPalettes.kt`, `ReaderSettingsScreen.kt`, `src/test/java/com/litapp/ui/ReaderPalettesTest.kt`
Ran: `.\gradlew.bat testDebugUnitTest`.
Observed: 3 of 3 palette tests pass. Four chips (Use app theme, Paper, Sepia, Night), text size from 15 to 28 sp with a 21 sp default, line spacing and margins, and a live preview. Measured ratios: Paper 14.54:1 text, Sepia 11.01:1, Night 14.53:1, all above the 7:1 threshold, with muted, accent and rule above their thresholds.
Outstanding: the three named palettes are derived, not from the baseline, and need the owner's sign-off. The preview block uses the reader palette's own surface.
Review: written by the `liteapp-deepseek` child, integrated by MiniMax.
Demo: reader, then the appearance icon.

### E1-S18, E1-S19 and E1-S23, Save this work, Reading history and Privacy and storage
Changed: `android/app/src/main/java/com/litapp/ui/SaveDestinationSheet.kt` (composable renamed to `SaveDestinationScreen`), `HistoryScreen.kt`, `PrivacyScreen.kt`
Ran: `.\gradlew.bat assembleDebug`.
Observed: the save screen is a full screen with the device row, the public notice and, for a seeded work, an explanation instead of an enabled public action. History groups by Today, Yesterday and Earlier, filters locally, shows the time, chapter and percentage, and clears only after a confirmation that says what is kept. Privacy and storage shows real counts, a real size and the no-credentials copy.
Outstanding: local reading lists, pause history and the Downloads screen do not exist.
Review: written by the `liteapp-deepseek` child, integrated by MiniMax.
Demo: Story details, Save this work; Library, Reading history; Library, Privacy and storage.

### Host screens brought to the baseline structure
Changed: `android/app/src/main/java/com/litapp/ui/Screens.kt`
Ran: `.\gradlew.bat assembleDebug assembleRelease`, `.\gradlew.bat testDebugUnitTest`.
Observed: the wordmark bar with appearance and account entries for top-level routes, a back arrow for sub-screens, a bottom bar with icons and a selected pill, Explore with a continue-reading card and a two-column jacket grid, Story details with a hero card, chips and the save row, Library with shelves and hairlines, and a reader with its own five-control bar, a work and chapter kicker, the chapter title, a progress bar and a "Chapter N of M · P% · K min left" line. The reader body is 21 sp by default, matching the baseline.
Outstanding: the overflow menu is omitted because this build has no overflow actions; a few icons differ from the baseline because only the Compose core icon set is used; Story details has no synopsis, rating, series, download, feedback or share rows.
Review: MiniMax.
Demo: install the APK.

### Dependencies and licence
Changed: `android/app/build.gradle.kts`, `LICENSE-MIT`, `LICENSE-APACHE-2.0`, `Cargo.toml`, `README.md`, `docs/delivery/TOOLCHAIN.md`
Ran: `.\gradlew.bat :app:dependencies --configuration debugCompileClasspath`, `.\gradlew.bat assembleDebug assembleRelease`.
Observed: `androidx.compose.material:material-icons-core:1.7.8` resolves, because Compose Material 3 does not bring the icon set. The workspace licence field is `MIT OR Apache-2.0` and both licence files are in the repository root.
Outstanding: none.
Review: MiniMax.
Demo: `git show --stat HEAD`.

### Build evidence after the session
- `cargo test`: 30 tests pass.
- `.\gradlew.bat testDebugUnitTest`: 7 tests pass (4 theme, 3 reader palettes).
- `.\gradlew.bat assembleDebug`: 23,588,650 bytes, arm64-v8a, minSdk 26, targetSdk 36, compileSdk 37, `liblitapp_ffi.so` 3,002,400 bytes, `assets/seed.json` 31,548 bytes, no runtime permission beyond the AndroidX-generated receiver permission.
- `.\gradlew.bat assembleRelease`: 4,730,340 bytes, R8 minified, debug-signed.
- ELF alignment of the packaged library: every LOAD segment is 0x4000.
- Nothing was run on the phone and no emulator was configured.

## Third build session, 9 December 2026

The owner asked to continue with the next set of stories, using subagents in parallel. Three screens were written by the `liteapp-deepseek` child, each in its own file, and the core, state and host wiring were done here.

### Core: local lists, offline collection and cross-work search
Changed: `crates/litapp-core/src/store.rs`, `src/api.rs`, `src/lib.rs`, `tests/store_flow.rs`, `tests/api_flow.rs`
Ran: `cargo test`, `cargo fmt --all`, `cargo clippy --all-targets`.
Observed: 32 host tests pass (15 unit, 2 cover vectors, 2 API contract, 13 storage flow). Schema migration 2 adds `local_list` and `local_list_item`, device-only, with a primary key on the pair so a duplicate add is rejected. New methods: `list_lists`, `create_list`, `rename_list`, `delete_list`, `move_list`, `add_to_list`, `remove_from_list`, `list_items`, `search_all`. `list_works` gains an `offline` collection, meaning "has stored text". The work projection is now one shared query used by every list.
Outstanding: clippy reports one dead private method (`meta_set`), which is kept for the next migration that needs it.
Review: MiniMax.
Demo: `cargo test --test store_flow`.

### E1-S17, Reading lists
Changed: `android/app/src/main/java/com/litapp/ui/DeviceListsScreen.kt`, `AppState.kt`, `Models.kt`, `Repo.kt`, `Screens.kt`
Ran: `.\gradlew.bat assembleDebug`.
Observed: kicker, serif title, a create button with a name dialog that refuses a blank name, list rows with rename, move up, move down and a delete confirmation that says the works are kept, the selected list's works with a remove action, and an add-a-work picker that reports "Already in this list" for a duplicate. Opening a work from a list now returns to the list, because details remembers where it came from.
Outstanding: counts read "N works" rather than "N recordings", because a list row carries no content type; the visual comparison.
Review: written by the `liteapp-deepseek` child, integrated by MiniMax.
Demo: Library, Reading lists.

### E1-S20, Downloads
Changed: `android/app/src/main/java/com/litapp/ui/DownloadsScreen.kt`, `Screens.kt`
Ran: `.\gradlew.bat assembleDebug`.
Observed: the ready-offline rows with jacket, title, author and a real size line ("4 chapters · 5,758 words · 38% read"). The baseline's "Wi-Fi only is enabled." callout and its in-progress rows with a progress bar are replaced by honest lines, because there is no download queue, no network permission and no progress data; drawing a bar would be fake.
Outstanding: the visual comparison.
Review: written by the `liteapp-deepseek` child, integrated by MiniMax.
Demo: Library, Downloads.

### E1-S21, Offline library
Changed: `android/app/src/main/java/com/litapp/ui/OfflineScreen.kt`, `AppState.kt`, `Models.kt`, `Repo.kt`
Ran: `.\gradlew.bat assembleDebug`.
Observed: debounced cross-work search over stored text, result rows that open the paragraph, the All, Stories, Poetry and Audio chips filtering by content type, and the three states including the 50-hit cap. The baseline's "You're offline." line is replaced by "This build reads from the device only.", because without a network permission the app cannot observe connectivity and must not claim to.
Outstanding: the chip filter resets when the route is left; the visual comparison.
Review: written by the `liteapp-deepseek` child, integrated by MiniMax.
Demo: Library, Offline library.

### E1-S24, Illustrated work fallback (journey 3a)
Changed: `android/app/src/main/java/com/litapp/ui/ImageFrame.kt`, `ImagesStore.kt`, `Screens.kt`, `src/test/java/com/litapp/ui/ImageFrameTest.kt`
Ran: `.\gradlew.bat testDebugUnitTest`.
Observed: 4 of 4 tests pass. An illustrated work shows the callout "Illustrated story · story artwork unavailable", the title jacket in a reserved frame whose aspect comes from `frameAspect`, an Illustrations row that says no eligible image is stored, and an Image preferences row that toggles images on and off. `imageFrame` returns Attachment only when an eligible source exists, images are on and the dimensions are known; every other case keeps the jacket.
Outstanding: no attachment renderer exists, because no eligible attachment is stored in this build; the eligible path is E6-S12.
Review: MiniMax.
Demo: Explore, A Map of Quiet Places.

### Build evidence after the session
- `cargo test`: 32 tests pass. `cargo fmt --all --check`: clean. `cargo clippy --all-targets`: one dead-code warning.
- `.\gradlew.bat testDebugUnitTest`: 11 tests pass (4 image frame, 3 reader palettes, 4 theme).
- `.\gradlew.bat assembleDebug`: success; the packaged library keeps 0x4000 LOAD alignment.
- Nothing was run on the phone and no emulator was configured.

## Fourth session, 9 December 2026: first device run

The owner connected the Poco X6 Pro over wireless debugging and authorised the device work. Device facts: Xiaomi 2311DRK48I, Android 16 (SDK 36), arm64-v8a only, 4096-byte pages, 1220 x 2712 at 480 dpi, 100 GB free.

### E0-S13, install, launch and native load
Ran: `adb install -r` (debug and release), `am start -W`, `dumpsys package`, `run-as com.litapp ls -l files`, `dexdump` on the release DEX.
Observed: both APKs install. The debug build starts in 1299 ms and the minified release in 287 ms. The app database exists on the device at 208,896 bytes with an SQLite 3 header, which only the native core can create. The release DEX keeps `com/litapp/core/Native` with its `<clinit>` loading `litapp_ffi` and its `call` method, so R8 does not strip the bridge. The app requests no INTERNET permission.
Outstanding: the release build's rendered screen was not viewed, because the display was locked during that check; the debug build was viewed. The 16 KiB device claim stays unevidenced: the phone reports 4096-byte pages.
Review: MiniMax.
Demo: `adb shell dumpsys package com.litapp`.

### E1-S25 and E1-S30, capture harness and paired captures
Changed: `tools/device_capture.ps1`, `ui/DebugRoutes.kt`, `MainActivity.kt`
Ran: the harness against 16 routes in both themes, twice.
Observed: 32 captures at 784 x 1632 and density 320, none blank. The harness wakes the display, clears the swipe keyguard before each launch and refuses a blank capture. Compared with the baseline by eye: Explore, Story details, Reader, Library and Reading lists in both themes; Contents, Bookmarks, Find in story, Reading appearance, Offline library and Privacy and storage in light only.
Outstanding: History, Downloads, App appearance, Save this work and the illustrated details route were captured but not compared, and the dark captures of the six light-only routes were not compared either. The comparison is by eye, so no pixel diff is claimed.
Review: MiniMax.

### E1-S26, reflow and process-death restore
Changed: `tools/device_checks.ps1`, `ui/Screens.kt`, `ui/ChapterState.kt`, `src/test/.../ChapterStateTest.kt`
Ran: the check script; captures at 100 percent, 200 percent and after a kill.
Observed: the marked paragraph and character are restored after `am force-stop` and relaunch, and again at a 200 percent system font scale. `am kill` did not kill the process on this device, so the reliable kill is `am force-stop`. The device did not rotate for the landscape check (`user_rotation` left the display at ROTATION_0), so rotation is unverified on this phone.
Outstanding: the rotation check.
Review: MiniMax.

### E1-S28, accessibility and large text (partial)
Ran: captures at 200 percent for six routes, and `uiautomator dump` on Explore, Reader and Contents.
Observed: no route clipped or lost an action at 200 percent. No clickable node was under 48 dp on the three dumped routes (11, 4 and 6 clickable nodes). Contents announces each chapter once, for example "Chapter 1, The ferry road, current chapter, 20 percent read". The reading appearance control had no accessible name and now has one.
Outstanding: TalkBack itself was not run; only the accessibility tree was inspected. The other routes were not dumped.
Review: MiniMax.

### Defects the device run found, all fixed in c734e09
1. The reader drew a grey box and a rule around the restored position and split the paragraph, so the text reflowed around the mark. It now marks one character inside the paragraph.
2. Contents marked every chapter after the current one as finished. The rule is now a tested pure function: 7 unit tests.
3. The bottom bar labels broke mid-word at 200 percent ("Acco / unt"). They now use a dp-derived size.
4. The reading appearance control had no accessible name.
5. The jacket drew a black keyline the baseline does not have, and its title was smaller than the baseline. Both corrected.

### Build evidence after the session
- `cargo test`: 32 tests pass. `cargo fmt --all --check`: clean. `cargo clippy --all-targets`: one dead-code warning.
- `.\gradlew.bat testDebugUnitTest`: 16 tests pass (7 chapter state, 4 image frame, 3 reader palettes, 2 theme).
- `.\gradlew.bat assembleDebug`: success. `assembleRelease`: built and installed in the previous step.
- Commits: 212ebf6 (harness), c734e09 (device fixes). Both pushed; local and remote SHA match.
- The device settings changed for the run were restored: font scale, rotation, display size and density, and the screen timeout.

## Codex fixture transport session, 9 December 2026

- **E0-S10, host:** Added the anonymous OkHttp response boundary, loopback-only MockWebServer fixtures, and a synthetic Rust parser through the existing JNI dispatcher. Tests cover header-first challenge/restriction classification, no cookie replay or automatic 503 retry, redirects, truncated and oversized bodies, decompressed limits, cancellation and typed failures. The fixture parser derives identity in Rust; Kotlin resolves relative links against the final response URL. No app route starts the transport.
- **E0-S11, host:** SQLite migration 3 adds generation-scoped staging. Rust checks file containment, length and SHA-256 before staging, then replaces text and full-text search in one transaction. A child process is killed at the pre-commit checkpoint; reopening shows the previous complete revision and index, and retry publishes the staged update. Stale and mixed generations, incomplete parts and out-of-order source revisions cannot replace current text.
- **E0-S12, host only:** The owner-approved `.github/workflows/host-ci.yml` is present locally. Reviewed the read-only token permissions and checked the Bash steps with `bash -n`. No GitHub run, commit or push performed. Linux packaging and a green default-branch check remain open.
- **Evidence:** 37 Rust and 21 Kotlin tests passed. Rust format and Clippy checks passed (the existing `meta_set` warning remains). The arm64 native library rebuilt, showed `0x4000` LOAD alignment and exported `Java_com_litapp_core_Native_call`. Android debug and minified release APKs built, both without `INTERNET` permission. `lintDebug` passed after replacing the pre-existing `LocalContext` cast in `Screens.kt` with `LocalActivity`. No phone changes, visual checks, real site requests, member sessions or outreach.

### Pre-push review

- The core now rejects synthetic parts carrying another work's canonical URL at parse, stage and publication. Each HTTP call has a total timeout in addition to the body-size limit.
- Database migration rechecks the schema version under an immediate SQLite transaction, so concurrent opens do not race to apply the same migration. The version-2 upgrade test preserves a pre-existing local list.
- The workflow review confirmed read-only repository access and no live-site, deployment or publication steps. Hosted execution is tracked separately from local checks.
