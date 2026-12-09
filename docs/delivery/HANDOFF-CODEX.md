# Handover prompt for Codex

Copy everything below the line into Codex as its first message, or upload this file and say "read and follow this". The second half is a second prompt to use once Codex has oriented itself.

---

## Prompt 1: orient, then plan

You are taking over an in-progress Android project at `E:\tmp\literotica-app`. Work autonomously; the owner (Ravi) does not want to approve each step.

**Models:** use GPT-6.2 Sol as the orchestrator and GPT-6 Luna at high reasoning as your named subagent. The repo already has `.opencode/agents/liteapp-deepseek.md`, which binds a different model; change its `model:` line to the Luna high variant and keep the file's rules (no subagents from the child, report only what was read or run). Keep `opencode.json` pinned to the orchestrator model.

**Read these before touching anything** (in this order):
1. `AGENTS.md` (project rules, hard boundaries)
2. `docs/delivery/IMPLEMENTATION-PLAN.md` (architecture, decisions D-1 to D-15, milestones, evidence gates)
3. `docs/delivery/BACKLOG.md` (116 stories with acceptance criteria and status; the status table is near the end)
4. `docs/delivery/PROGRESS.md` (what was actually built and verified, per session)
5. `docs/delivery/TOOLCHAIN.md` (exact tool paths; they are not on PATH)
6. `docs/delivery/DEVICE-TEST-CHECKLIST.md` (device checks and the results of the first run)
7. `docs/design/ARCHITECTURE.md`, `UI-GOALS.md`, `ACCOUNT-COVERAGE.md`, `exports/screen-index.json`, `exports/design-tokens.json`, `exports/cover-vectors.json`

**What the project is:** an unofficial Android reader for the Literotica catalogue. Kotlin and Jetpack Compose UI, a Rust core (`crates/litapp-core`) reached through one hand-written JNI function (`crates/litapp-ffi`), SQLite with FTS5 in the core. The app is deliberately offline-only today: no INTERNET permission, no network code, bundled test data. All site-facing behaviour is planned but not built.

**Hard rules you must not break:**
- The app never captures post-login state: no cookies, no WebView for literotica.com, no credential form, no member name, no signed-in flag. Sign-in and every account mutation stay in the browser.
- Use fixtures for any unverified website behaviour. No live captures and no member sessions without the owner's explicit approval.
- Never describe an uninspected file, render or test result as reviewed or passed. Keep host, device and live evidence separate.
- The repo is `https://github.com/ravibaskaran/literotica-app` (private, branch `main`). Commit and push reviewed changes; keep secrets and machine-local files out of git.
- Windows: the home path contains a space, so quote every path.

**Toolchain (from `TOOLCHAIN.md`, verify before use):**
- `JAVA_HOME=C:\Users\Ravi Baskaran\AppData\Local\litapp-tools\jdk\jdk-21.0.13.1+2`
- `ANDROID_HOME=C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk`
- Build with `.\gradlew.bat` from the repo root. The Gradle 9.6.0 distribution was placed in the wrapper cache by hand because the JVM cannot reach `services.gradle.org` on this machine (curl can).
- Rust 1.99.1 via rustup; target `aarch64-linux-android`; the NDK's own clang wrappers link the library (no cargo-ndk).
- Phone: Xiaomi 2311DRK48I (Poco X6 Pro), Android 16, arm64-v8a, 4096-byte pages, connected over wireless adb. Run `adb devices`; if the device is missing, ask Ravi for the current `adb connect` address.

**Where the work stands:**
- M0 (build baseline) and the whole of M1's host work are done, and the app is installed and working on the phone.
- A first device run found five defects; all five are fixed and pushed (commit `c734e09`).
- 32 captures exist at 784 x 1632 in both themes. Five routes were compared with the baseline in both themes, six in light only, and eleven captures are still uncompared.

**What is pending, in priority order:**
1. Close the open device checks: compare the 11 uncompared captures (`C:\Users\Ravi Baskaran\AppData\Local\Temp\opencode\captures`), get the rotation check to run (the phone stayed at ROTATION_0), and do a real TalkBack pass.
2. Build the transport boundary, stories **E0-S10** and **E0-S11** in the backlog. They are host stories built against fixtures and they gate everything in M2 and M3.
3. **E0-S12**, the host CI workflow.
4. **E1-S04**, jacket golden images. It is blocked until a host render tool and a font family are chosen; propose options rather than picking silently.
5. M2 (browser handoff and access states), M3 (first real read and durable download), M4 (catalogue), M5 (member directory), M6 (formats and release). All need an approved live capture path, which is undecided.

**Open owner decisions (do not decide these yourself):**
- Which live-capture route to use (five options in plan section 13.3).
- Sign-off on the three derived reader palettes (Paper, Sepia, Night); the baseline gives no values for them.
- Review of the demo prose in `fixtures/prose/the-last-light.md`.

**Known traps, so you do not rediscover them:**
- `adb shell am kill` does not kill the app on this phone; use `am force-stop`.
- Waking the display with a swipe after launching the app scrolls the screen under test; `tools/device_capture.ps1` wakes and unlocks before each launch for that reason.
- Toggling airplane mode would drop the wireless adb session; the app has no INTERNET permission, so it cannot reach a network in any state.
- The 16 KiB device claim cannot be verified on this phone (4096-byte pages); only host-side ELF alignment (`0x4000`) is evidence.
- `cargo clippy` reports one dead-code warning (`meta_set` in `store.rs`), kept for the next migration.
- Offline library's chip filter resets when you leave the route; list counts read "N works" rather than "N recordings" because a list row carries no content type.

**Your first task:** read the files above, verify the toolchain and that the app still builds and installs, then report a short plan for items 1 to 3 with the exact story IDs you will take and the evidence each will produce. Do not start implementation until you have reported that plan.

---

## Prompt 2: execute (send after Codex reports its plan)

Proceed with the plan you reported, one story at a time, without asking for approval per story.

For each story:
1. Read the story's acceptance criteria and evidence class in `docs/delivery/BACKLOG.md`.
2. Implement the smallest change that satisfies them, following the existing style in the touched files.
3. Run the checks the story names (`cargo test`, `cargo fmt --all --check`, `cargo clippy --all-targets`, `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`, or the device scripts).
4. Add a section to `docs/delivery/PROGRESS.md` in the existing format: Changed, Ran, Observed, Outstanding, Review, Demo. Record only what you actually ran and observed.
5. Update the story's row in the backlog status table.
6. Commit with a conventional message and push to `main`.

Use the subagent for parallel, file-scoped work (one screen or one module per brief, with the exact file it may create and the API it must call). Integrate and build here; never let two agents edit the same file.

Stop and ask only when a decision above is needed, when a device check cannot run, or when a story's acceptance cannot be met. Report at the end: what was built, the real evidence, what remains open, and the next ready story ID.

---

## State summary for Ravi

**Done and pushed (HEAD `eb7b057`):**
- M0 host baseline: JDK 21, Gradle 9.6.0 wrapper, SDK 36, NDK r30, Rust 1.99.1, one JNI bridge, 32 Rust tests.
- M1 host work: seeded library of six works, Explore, Story details, Reader with restore and bookmarks, Contents, Find in story, Reading appearance, Library, Reading lists, Downloads, Offline library, History, Privacy and storage, Save this work, illustrated fallback. 16 Android unit tests.
- First device run: both APKs install, cold start 1299 ms debug and 287 ms release, native library loads, R8 keeps the bridge, restore works after a kill and at 200% font, no touch target under 48 dp on three routes, no INTERNET permission.
- Five device-found defects fixed (reader mark, chapter states, bar labels, missing accessible name, jacket keyline).
- Licence: dual MIT and Apache 2.0. Repo private and in sync.

**Pending:** the open device checks above, then the transport boundary, CI, jacket goldens, then M2 to M6.

**Open bugs or risks:** rotation unverified; TalkBack not run; 11 captures uncompared; the release build's screen was never viewed; no pixel diff exists, only an eye comparison.
