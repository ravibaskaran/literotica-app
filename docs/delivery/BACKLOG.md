# litapp backlog

Status: draft for owner review. Planning only. No code, scaffolding, package installation, build configuration or repository change has been written.
Date: 8 December 2026. Author: MiniMax M4 (orchestrator). Source: `docs/delivery/IMPLEMENTATION-PLAN.md` Rev 3. Review: `liteapp-deepseek`, 58 findings, all dispositioned in section 10.

This document implements the Backlog phase of `LITEAPP-OPENCODE.md` using the reconciled plan. Milestone IDs M0 to M6 and decision IDs D-1 to D-14 are unchanged.

## How to read this backlog

**Story fields.** Outcome, scope, exclusions, dependencies, acceptance criteria, verification method, route IDs or source sections, evidence class, status.

**IDs are identifiers, not an order.** The dependency fields and the order lists in each epic define the sequence. A story with a higher number can be required earlier.

**Evidence classes, kept separate as the playbook requires.**

| Class | Meaning | Runs where |
|---|---|---|
| host | Unit, lint, build, packaging, host-rendered goldens and static checks | Developer machine and CI |
| device | Install, launch, process death, airplane mode, real browser, captures, performance | The owner's physical phone |
| live | The real Literotica site or a real member session | An owner-approved path that is not challenged |
| doc | Planning or record-keeping output | Repository |

**Status values.** Ready, Not started, Blocked (with the blocker named), In progress, In verification, Done.

**Authorization.** Stories E0-S01 to E0-S04 execute only under the Catch-up prompt. Every other story executes only under the Build prompt, one story at a time, after Readiness names it. Nothing here authorizes coding.

**Automatic criteria.** Each acceptance criterion is marked `[auto]` when a machine can check it, `[manual]` when a person must look, `[device]` when it needs the phone, or `[live]` when it needs the site.

**Four rules that apply to every story.**

1. **Render paths.** Every `screens/...` path in this backlog is relative to `docs/design/` after E0-S01 moves the handoff. Before that story runs, the same files are at the repository root.
2. **Device dependency.** Any story with a `[device]` criterion depends on E0-S13 implicitly. Captures come from the harness in E1-S25.
3. **Token roles.** UI stories use the nine native roles from `exports/design-tokens.json` (background, onBackground, secondaryText, primary, onPrimary, selectedContainer, divider, accent, secondarySurface) and the three cover columns (paper, titleInk, motifInk). A story names the subset it changes; a story that changes none says so.
4. **Capture targets.** Device captures are taken at 392 x 816 dp at 2x: `adb shell wm size 784x1632` and `adb shell wm density 320`. Airplane mode uses `adb shell cmd connectivity airplane-mode enable`. Process termination uses `adb shell am kill <package>` or `am force-stop`.

---

## Epic overview

| Epic | Milestone | User outcome | Stories | Evidence classes |
|---|---|---|---|---|
| E0 | Catch-up and M0 | A clean checkout that builds, packages and proves the native bridge on the phone | 17 | doc, host, device |
| E1 | M1 | A guest reads a seeded story offline, bookmarks it, and restores the same passage after process death | 30 | host, device |
| E2 | M2 | A restricted destination offers the real page in the browser, and a return proves nothing | 12 | host, device, live |
| E3 | M3 | One real public work downloads durably, publishes atomically and reopens offline | 9 | host, device, live |
| E4 | M4 | The public catalogue is searchable and browsable behind per-feature contracts | 18 | host, device, live |
| E5 | M5 | Every member destination is reachable from a native directory that owns no account state | 13 | host, device, live |
| E6 | M6 | Audio, illustrated attachments, poetry, measured performance and three release channels | 17 | host, device, live |

Total: 116 stories.

## Dependency order (critical path)

1. **E0-S01 to E0-S04** (Catch-up): canonical design folder, layout record and PROGRESS.md, git, private GitHub import.
2. **E0-S05, E0-S15, E0-S16** (M0 toolchain): JDK and Gradle wrapper, Android SDK with NDK and platform-tools, Rust Android targets with cargo-ndk and the UniFFI pin.
3. **E0-S06 to E0-S12** (M0 host): Rust workspace, app shell, native build, bindings, transport boundary in two parts, CI.
4. **E0-S13, E0-S14, E0-S17** (M0 device): install and native load, one real transfer, instrumented harness.
5. **E1-S29, then E1-S01 to E1-S08** (M1 spine): app shell and navigation, seed data, cover hash, jacket, theme, storage, blocks, anchors.
6. **E1-S09 to E1-S24** (M1 routes), then **E1-S25 to E1-S28 and E1-S30** (M1 device evidence).
7. **E2**, then **E3**, then **E4**, then **E5**, then **E6**, each with its own host, device and live evidence.

No story in E1 depends on E2, and no story in E3 depends on E4. Live evidence tasks never block a host story in the same milestone.

---

## E0 · Repository and build baseline

**Implementation order:** E0-S01, E0-S02, E0-S03, E0-S04 (Catch-up), then E0-S05, E0-S15, E0-S16, E0-S06, E0-S07, E0-S08, E0-S09, E0-S10, E0-S11, E0-S12 (host), then E0-S13, E0-S14, E0-S17 (device).

### E0-S01 · Canonical design folder and baseline manifest
- **Outcome:** the design handoff has one canonical, version-controlled location and a verifiable manifest.
- **Scope:** move `INTENT.md`, `ARCHITECTURE.md`, `UI-GOALS.md`, `ACCOUNT-COVERAGE.md`, `START-HERE.md`, `UI-Reference.pdf`, `Preview.png`, `exports/` and `screens/` into `docs/design/`. Keep the playbook, `opencode.json` and `.opencode/` at the root. Capture a pre-move manifest of path, size and full SHA-256 for every moved file first, so the move can be reversed. Verify that all 82 indexed PNGs and the three export files exist and that the hashes in plan section 2.5 still match.
- **Exclusions:** no edits to handoff content; no duplicate ZIP committed. Every render path in this backlog becomes relative to `docs/design/`.
- **Depends on:** nothing. This is the first dependency-ready story.
- **Acceptance:** 1) `[auto]` every file listed in `docs/design/exports/screen-index.json` exists under `docs/design/screens/`. 2) `[auto]` the aggregate PNG manifest hash equals `3af1916941aa043bc1625f8b1710ee1addf27f61a39e163e31f0003ed67c1ce8`. 3) `[auto]` the nine file hashes in plan section 2.5 match on their first 16 hex characters, and the pre-move manifest matches every moved file in full. 4) `[manual]` the root contains no leftover copy of a moved file, and `opencode.json`, `.opencode/` and the playbook are still at the root.
- **Verification:** host script, output recorded in PROGRESS.md.
- **Evidence class:** host, with criterion 4 as doc.
- **Status:** Ready, under the Catch-up prompt.

### E0-S02 · Repository layout record, instruction pointers and PROGRESS.md
- **Outcome:** every agent and reviewer session finds the UI baseline, the folder map and the progress record.
- **Scope:** create `docs/delivery/REPO-LAYOUT.md` recording the actual structure, the reason for the divergence from the playbook map, and a status for every row of that map (present, planned, or deferred with a reason). Create the root `README.md` and the effective project-level `AGENTS.md`, since neither exists, and add a short pointer to `docs/design/` and `docs/delivery/` in each, merged with any existing project instructions. Create `docs/delivery/PROGRESS.md` with an empty, dated entry format. Patch the playbook's two `E:\tmp\liteapp` path strings to the real root with owner approval, or add a top-of-file note recording the discrepancy.
- **Exclusions:** no empty placeholder directories; no change to global configuration.
- **Depends on:** E0-S01.
- **Acceptance:** 1) `[manual]` REPO-LAYOUT.md lists every path in the playbook map with its status (present, planned, or deferred with a reason). 2) `[manual]` README.md and AGENTS.md exist and name the canonical baseline and the planning location. 3) `[manual]` PROGRESS.md exists with the entry format used by the later stories.
- **Verification:** doc.
- **Evidence class:** doc.
- **Status:** Not started.

### E0-S03 · Git initialisation and ignore rules
- **Outcome:** the project has a repository whose tracked set excludes machine-local and private material.
- **Scope:** `git init`, an initial commit of the reviewed file set, and a `.gitignore` covering build outputs, caches, `local.properties`, IDE settings, signing keys, personal screenshots and private reading data.
- **Exclusions:** no remote, no push, no history rewrite.
- **Depends on:** E0-S02.
- **Acceptance:** 1) `[auto]` `git status --porcelain` is clean after the initial commit. 2) `[auto]` a named secret scanner (for example `gitleaks detect --no-git` with its default rule set) reports no finding in the tracked set. 3) `[manual]` the tracked set contains the handoff, the planning documents and the agent wiring, and nothing else.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S04 · Private GitHub import and sync verification
- **Outcome:** the reviewed project is on a private remote with verified hashes and file set.
- **Scope:** create `ravibaskaran/literotica-app` as private with `gh repo create OWNER/literotica-app --private`; verify with `gh repo view --json nameWithOwner,url,isPrivate,defaultBranchRef`; add `origin`; stage the reviewed paths explicitly; push; verify upstream, local and remote SHAs with `git rev-parse HEAD` and `git ls-remote --exit-code --heads`; confirm that the source, planning files, canonical PDF, token and vector files and every indexed PNG are in the remote tree.
- **Exclusions:** no force push, no blanket staging, no remote README or template, no public repository.
- **Depends on:** E0-S03. Owner authorisation is recorded in plan section 13.1.
- **Acceptance:** 1) `[auto]` `gh repo view` reports `isPrivate: true` and the expected `nameWithOwner`. 2) `[auto]` local HEAD equals the remote branch SHA. 3) `[auto]` `@{u}` resolves to the intended branch. 4) `[auto]` the required file set is present in the remote tree. 5) `[manual]` any file left local is listed with a reason.
- **Verification:** host, output recorded in PROGRESS.md.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S05 · Toolchain pins: JDK and Gradle wrapper
- **Outcome:** the machine has a build JDK and a committed Gradle wrapper, with the versions pinned.
- **Scope:** install a supported JDK after checking the actual project requirements, bootstrap Gradle once, generate and commit the wrapper, and write `rust-toolchain.toml` pinning the Rust version already installed. Write the exact resolved versions to `docs/delivery/TOOLCHAIN.md`, which becomes the pin every later criterion asserts against.
- **Exclusions:** no Android SDK, no NDK, no product code. Installation is permitted only inside an approved story.
- **Depends on:** E0-S02, E0-S03, and owner approval of this story. The reported JRE does not establish a compatible build JDK.
- **Acceptance:** 1) `[auto]` `java -version` and `javac -version` both report the JDK vendor and version recorded in TOOLCHAIN.md, and the vendor is a JDK, not a JRE. 2) `[auto]` `.\gradlew.bat --version` reports exactly the Gradle version recorded in TOOLCHAIN.md. 3) `[auto]` `rust-toolchain.toml` pins the installed Rust version. 4) `[manual]` TOOLCHAIN.md and PROGRESS.md record the resolved versions.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started. First Build story.

### E0-S15 · Android SDK, Build Tools, NDK and platform-tools
- **Outcome:** the Android toolchain and `adb` are installed and pinned.
- **Scope:** install the Android SDK with platform 36, Build Tools 36.0.0, the NDK version recorded in TOOLCHAIN.md, and platform-tools. Record the resolved versions in TOOLCHAIN.md.
- **Exclusions:** no emulator image, which is not authorised.
- **Depends on:** E0-S05.
- **Acceptance:** 1) `[auto]` `sdkmanager --list_installed` shows platform 36, Build Tools 36.0.0 and the NDK version recorded in TOOLCHAIN.md. 2) `[auto]` `adb version` succeeds. 3) `[manual]` the resolved versions are recorded in TOOLCHAIN.md and PROGRESS.md.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S16 · Rust Android targets, cargo-ndk and the UniFFI pin
- **Outcome:** Rust can cross-compile for Android with a pinned binding generator.
- **Scope:** add `aarch64-linux-android` and `x86_64-linux-android`, install `cargo-ndk`, pin UniFFI 0.33.0 with a matching bindgen in one version catalog.
- **Exclusions:** no product code.
- **Depends on:** E0-S05, E0-S15.
- **Acceptance:** 1) `[auto]` `rustup target list --installed` includes both Android targets. 2) `[auto]` `cargo ndk --version` succeeds. 3) `[auto]` the UniFFI crate and bindgen versions are equal in the manifest.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S06 · Rust workspace and core skeleton
- **Outcome:** the Rust core exists as a testable workspace with no product behaviour yet.
- **Scope:** `Cargo.toml`, `Cargo.lock`, `crates/litapp-core`, `crates/litapp-ffi`, and a host test that proves the workspace builds.
- **Exclusions:** no parsing, no storage, no cover logic, no FFI exports beyond a version string.
- **Depends on:** E0-S05.
- **Acceptance:** 1) `[auto]` `cargo test`, `cargo clippy` and `cargo fmt --check` pass. 2) `[auto]` the workspace builds for the host target.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S07 · Android app shell and build variants
- **Outcome:** an installable Compose shell exists with the packaging the device checks need.
- **Scope:** `android/app` with the Gradle entry point, the `applicationId` and namespace pinned in the module, minSdk 26, compileSdk and targetSdk 36, Compose BOM 2026.11.01, a `debug` variant carrying `arm64-v8a` (and `x86_64` only if an emulator is ever authorised), and a debug-signed `release` or `benchmark` variant for the R8 smoke test. Signing keys stay out of the repository.
- **Exclusions:** no product screens and no navigation graph; the navigation scaffold is E1-S29. No bridge call.
- **Depends on:** E0-S05, E0-S15, E0-S06.
- **Acceptance:** 1) `[auto]` `.\gradlew.bat assembleDebug` succeeds. 2) `[auto]` the debug APK contains the expected ABI directory once the native library is introduced. 3) `[auto]` the debug-signed release or benchmark variant assembles. 4) `[auto]` Android lint passes. 5) `[auto]` the `applicationId` and namespace are recorded and used consistently.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S08 · Native library build, packaging and ELF alignment (S1 host half)
- **Outcome:** the Rust core compiles for Android and is packaged with 16 KiB-compatible alignment.
- **Scope:** build the cdylib for `aarch64-linux-android` and `x86_64-linux-android` with cargo-ndk, package it into the APK, and add a check that reads the ELF program headers of every shipped `.so`.
- **Exclusions:** the on-device load, which is E0-S13.
- **Depends on:** E0-S16, E0-S07.
- **Acceptance:** 1) `[auto]` both ABIs build. 2) `[auto]` every shipped `.so` has LOAD alignment of 0x4000 on arm64. 3) `[auto]` the APK contains the expected ABI set.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S09 · Bindings generation and regeneration check (S2 host half)
- **Outcome:** Kotlin bindings are generated reproducibly and checked in.
- **Scope:** choose the bindgen per D-3, generate bindings, check them into the repository, and add a check that regenerating produces no diff. Confirm whether the generated Kotlin depends on JNA and record the answer.
- **Exclusions:** the minified runtime load, which is E0-S13.
- **Depends on:** E0-S08.
- **Acceptance:** 1) `[auto]` regeneration produces no diff. 2) `[auto]` the minified variant assembles. 3) `[manual]` the bindgen choice and the JNA finding are recorded with the evidence.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S10 · Transport boundary, part 1: response record, classification, errors, cookies (S8 host half A)
- **Outcome:** Kotlin can fetch, classify and hand a bounded response record to Rust without ever holding a session.
- **Scope:** the `ResponseRecord` shape from plan section 3.1a, classification after headers with no body read for non-2xx, `Cf-Mitigated: challenge` detection (case-insensitive, also 503 with the header), the `TransportError` and `CoreError` enums with one exhaustive UI mapping, the payload cap enforced in Kotlin on decompressed bytes, and `CookieJar.NO_COOKIES` with no persistence and no import API.
- **Exclusions:** generations, staging and publish, which are E0-S11.
- **Depends on:** E0-S09.
- **Acceptance:** boundary tests 1 to 8 and 17 from plan section 8 pass `[auto]`: challenge, restricted, not found and unavailable classification with zero Rust calls and zero body bytes for non-2xx; unparseable 200 mapped to `UnsupportedMarkup`; truncated body publishes nothing; over-cap, chunked and gzipped bodies rejected with `PayloadTooLarge`; redirect chain forwards final URL, status, content type and charset with relative links resolved against the final URL; no `Cookie` header ever sent and `Set-Cookie` never stored; every error variant maps to exactly one UI state and adding a variant breaks compilation.
- **Verification:** host, fixture-backed.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S11 · Transport boundary, part 2: generations, staging and atomic publish (S8 host half B)
- **Outcome:** a revision is published atomically or not at all, and a stale response can never win.
- **Scope:** generation on every parse, stage and publish call; `StagedPart` with path, length, sha256, generation, download id and part index; staging-directory containment, length and hash verification in Rust; publish in one transaction with prior-revision retention; FTS rows updated in the same transaction.
- **Exclusions:** the download job and its UI, which are E3-S02 and E3-S04. Boundary tests 12, 15 and 16 need reader calls that do not exist yet, so they belong to E1-S07 and E3-S03.
- **Depends on:** E0-S10.
- **Acceptance:** boundary tests 9, 10, 11, 13 and 14 from plan section 8 pass `[auto]` at the storage layer: a stale-generation payload is discarded; cancel in flight makes zero stage or parse calls with no error state and no scheduled retry; mixed-generation parts refuse to publish and the old revision stays readable; an interrupted publish leaves no partial revision; an older source revision finishing last cannot replace a newer one.
- **Verification:** host, fixture-backed, with process-kill tests on the host runner.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S12 · Host CI workflow
- **Outcome:** every host check runs on every push.
- **Scope:** a GitHub Actions workflow on a Linux runner running `cargo test`, `cargo clippy`, `cargo fmt --check`, Android lint, Kotlin unit tests, `assembleDebug`, the release or benchmark variant, the ELF alignment check, the bindings regeneration check, and a check that no Google Play Services, Firebase, Crashlytics or proprietary ad or tracking SDK appears in the dependency graph. Licence acceptance with `yes | sdkmanager --licenses`.
- **Exclusions:** instrumented tests, which are a device-class check on the phone because no emulator is authorised.
- **Depends on:** E0-S04, E0-S11. The workflow is proposed until it actually runs.
- **Acceptance:** 1) `[auto]` a push to the default branch runs the workflow green. 2) `[manual]` the workflow file is reviewed for secret handling.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E0-S13 · Device check: install, launch, native load, minified cold start
- **Outcome:** the shell installs on the owner's phone and the native library loads in a minified build.
- **Scope:** record the phone model, Android version, ABI and `getconf PAGE_SIZE` for the Poco X6 Pro; complete the `adb` preflight (developer options, USB debugging, RSA authorisation and any vendor install permission); install the debug APK and the debug-signed minified variant; launch; call one Rust function; measure cold start once.
- **Exclusions:** any product behaviour; the transfer check is E0-S14.
- **Depends on:** E0-S08, E0-S09, and the owner enabling USB debugging on the phone.
- **Acceptance:** 1) `[auto]` `adb devices` lists the phone as `device`. 2) `[device]` install succeeds on the phone. 3) `[device]` the app launches and the bridge call returns a value. 4) `[device]` the minified variant launches with no reflective load failure. 5) `[device]` cold start is measured and recorded. 6) `[manual]` the authorisation method and the exact `adb` commands are recorded in PROGRESS.md.
- **Verification:** device, recorded in PROGRESS.md with the exact `adb` commands.
- **Evidence class:** device.
- **Status:** Not started. The device is a Poco X6 Pro; its page size and installed Android build are recorded when this story runs.

### E0-S14 · Device check: one real transfer through the bridge
- **Outcome:** the transport boundary works on Android, not only on the host.
- **Scope:** one fixture-backed response record transferred on the phone, with cancellation and a typed error path exercised.
- **Exclusions:** any site request.
- **Depends on:** E0-S10, E0-S11, E0-S13.
- **Acceptance:** 1) `[device]` a fixture response parses and a block reads back. 2) `[device]` cancelling mid-transfer makes zero stage calls. 3) `[device]` a challenge-classified fixture produces the verification state with no Rust call.
- **Verification:** device.
- **Evidence class:** device.
- **Status:** Not started.

### E0-S17 · Instrumented test harness on the phone
- **Outcome:** instrumented tests can run on the owner's phone and be extended per milestone.
- **Scope:** an `androidTest` source set with a runner, a device-side test that opens the app and asserts a known state, and a documented command to run the suite on the phone. Later milestones extend it.
- **Exclusions:** any emulator job in CI.
- **Depends on:** E0-S07, E0-S13.
- **Acceptance:** 1) `[device]` the suite runs on the phone and reports a result. 2) `[manual]` the command is recorded in PROGRESS.md. 3) `[manual]` the suite is listed as the owner of the instrumented criteria in E1-S26, E1-S27, E3-S08, E4-S17 and E6-S05.
- **Verification:** device.
- **Evidence class:** device.
- **Status:** Not started.

---

## E1 · Offline reader

**Implementation order:** E1-S05 (theme store), then E1-S29 (app shell and navigation), then E1-S01, E1-S02, E1-S03, E1-S04, E1-S06, E1-S07 and E1-S08, then E1-S09 to E1-S24, then E1-S25, E1-S26, E1-S27, E1-S28 and E1-S30.

### E1-S29 · App shell and top-level navigation
- **Outcome:** the four top-level destinations exist and each keeps its own scroll state.
- **Scope:** the navigation graph with Explore, Search, Library and Account as top-level destinations, independent scroll and state per destination, the bottom bar off the reading surface, and a back stack that restores the previous route. Search and Account are placeholders until E4-S01 and E2-S01.
- **Exclusions:** the content of any destination.
- **Depends on:** E0-S07, E1-S05.
- **Acceptance:** 1) `[auto]` each destination restores its own scroll position after a switch and return. 2) `[auto]` the reader route is not under the bottom bar. 3) `[manual]` the shell matches the baseline chrome in both themes.
- **Verification:** host plus device capture.
- **Evidence class:** host and device.
- **Routes and renders:** 1, 5, 17, 29 chrome. The shell has no baseline render of its own; the chrome is compared against the paired renders of those four routes in E1-S30 and E2-S01.
- **Status:** Not started. Must be implemented before E1-S09.

### E1-S01 · Seed data and fixture prose ingestion
- **Outcome:** the seeded library exists with stable identities and a readable work.
- **Scope:** author short, clearly fictional, non-erotic prose for The Last Light, matching its NON-EROTIC label in the baseline renders, and ingest it as a revision with stable paragraph IDs, known offsets and recorded expected anchors, visibly labelled synthetic. The owner reviews the diff before it is used. Add the other five works as metadata with the exact cover keys `work:6`, `work:60`, `work:3`, `work:73`, `work:55`.
- **Exclusions:** explicit content of any kind; the 500-page fixture, which is E6-S05.
- **Depends on:** E0-S06, and the owner's confirmation that the agent authors the prose.
- **Acceptance:** 1) `[auto]` the six seeded works carry the exact keys from `exports/cover-vectors.json`. 2) `[auto]` every paragraph has a stable ID and a recorded expected anchor. 3) `[auto]` the work has at least 64 KiB of prose and at least 200 blocks. 4) `[device]` at 200% font on 392 x 816 dp the work spans at least 40 screenfuls. 5) `[manual]` the synthetic label is visible in the fixture and in any sample screen, and the owner has reviewed the diff.
- **Verification:** host plus one device check.
- **Evidence class:** host and device.
- **Status:** Not started, pending the owner's confirmation (plan D-11).

### E1-S02 · Cover key, hash recipe and the six vectors
- **Outcome:** cover identity is deterministic and provably matches the handoff.
- **Scope:** `coverKeyFor` with an immutable key and a separate source-identity column, the disjoint namespace for site-derived identities, and the versioned hash `SHA-256("litapp-cover-v1\n" + key)` with palette = byte 0 mod 6, motif = byte 1 mod 3, phase = byte 2.
- **Exclusions:** drawing, which is E1-S03.
- **Depends on:** E0-S06.
- **Acceptance:** 1) `[auto]` all six vectors produce the exact palette, motif and phase in `exports/cover-vectors.json`. 2) `[auto]` a renamed work keeps its key and changes only the title. 3) `[auto]` two works with the same title keep independent identities. 4) `[auto]` a URL-first work keeps its key when a source ID is discovered later.
- **Verification:** host, `cargo test`.
- **Evidence class:** host.
- **Status:** Not started.

### E1-S03 · Jacket renderer and theme-aware outline
- **Outcome:** every work has a recognisable typeset jacket drawn locally.
- **Scope:** Compose Canvas motif in a clipped lower band using the palette and motif from E1-S02, the editorial rule, the category label where space permits, a measured title box above the band, the theme-aware outline from D-8, and decorative semantics for the drawn title with one merged card description carrying title, author and state.
- **Exclusions:** illustrated attachments; regression goldens, which are E1-S04; baseline parity, which is E1-S30.
- **Depends on:** E1-S02, E1-S05.
- **Acceptance:** 1) `[auto]` the same key produces an identical palette, motif and phase in every route that shows a jacket. 2) `[auto]` an empty title, emoji, mixed scripts, RTL and a long unbroken word all render without crash or overflow. 3) `[auto]` the derived outline reaches at least 3:1 against its own paper and at least 1.5:1 against the app surface, for all six palettes in both themes. 4) `[device]` TalkBack announces the work once per card.
- **Verification:** host unit tests plus device capture.
- **Evidence class:** host and device.
- **Routes and renders:** 1, 8, 9, 17, 18, 19, 20, 21. The paired renders are cited by the stories that own those routes and compared in E1-S30; this story owns the drawing, not a screen.
- **Status:** Not started.

### E1-S04 · Jacket regression goldens on a host renderer
- **Outcome:** an unintended change to the jacket is caught on the host.
- **Scope:** a host renderer (a JVM screenshot test such as Roborazzi or Paparazzi) with the platform serif pinned, one committed golden per motif at one size in both themes, and a tolerance stated in the story. This compares our render with our own committed golden, not with the reference PNG.
- **Exclusions:** parity with `docs/design/screens/*.png`, which is E1-S30 and needs the phone; changing the handoff files.
- **Depends on:** E1-S03, E1-S05.
- **Acceptance:** 1) `[auto]` each committed golden reproduces within the stated tolerance. 2) `[auto]` an intentional change to the motif geometry fails the golden until the golden is regenerated. 3) `[manual]` the render host, the font and the tolerance are recorded.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E1-S05 · Theme system and reader palettes
- **Outcome:** System, Light and Dark apply everywhere, and the reader can override the page palette.
- **Scope:** the nine native roles for both palettes, the theme store with a synchronous read in `Application.onCreate` that sets window, splash and system bar colours before the first content frame, System mode following the device dynamically, and reader palettes Paper, Sepia and Night that override the app inside the reader only. This story owns the theme store and the cold-start mirror.
- **Exclusions:** the appearance selector UI, which is E1-S22; any change to the website's own options.
- **Depends on:** E0-S07.
- **Acceptance:** 1) `[auto]` the override is applied before the first content frame, with no flash on cold start. 2) `[auto]` a System-mode device theme change updates native screens in place, including an open dialog or sheet and the system bars. 3) `[auto]` a reader palette override does not change any non-reader route. 4) `[auto]` the override survives process death. 5) `[auto]` the WCAG contrast ratio of every text pair among the nine roles passes its threshold in both palettes, and the divider-on-background ratio is recorded.
- **Verification:** host unit tests plus device capture.
- **Evidence class:** host and device.
- **Routes and renders:** all native routes; 27 App appearance and 13 Reader settings are the control surfaces; token roles all nine. The paired renders are cited by the stories that own each route and compared in E1-S30.
- **Status:** Not started.

### E1-S06 · Storage schema, migrations and FTS5
- **Outcome:** local data has one owner and one schema with safe upgrades.
- **Scope:** the Rust-owned SQLite database with WAL and FTS5, forward-only versioned migrations applied in one transaction, tables for works, revisions, blocks, attachments, local lists and membership, bookmarks, notes, reading position, pending downloads and history. FTS insert, update and delete in the same transaction as the content change. A rebuild path for a populated library, and a committed v1 database fixture with pending downloads and staged parts so a real schema jump can be rehearsed.
- **Exclusions:** any network or site data; preferences stay in DataStore.
- **Depends on:** E0-S06.
- **Acceptance:** 1) `[auto]` a migration from an empty database and from the v1 fixture both succeed. 2) `[auto]` a migration preserves bookmarks and rebuilds searchable text. 3) `[auto]` FTS rows always match the visible revision. 4) `[auto]` a failed migration leaves the previous schema and data intact. 5) `[auto]` the v1 fixture's pending download and staged parts survive the migration.
- **Verification:** host, `cargo test`.
- **Evidence class:** host.
- **Status:** Not started.

### E1-S07 · Block model, deterministic splitting and windowed reads
- **Outcome:** prose is read in bounded windows whose identity never depends on layout.
- **Scope:** blocks with stable IDs and ordinals, deterministic splitting of pathological paragraphs at sentence or grapheme boundaries persisted per revision, `readBlocks(revisionId, fromOrdinal, limit, byteBudget)` with 32 blocks or 64 KiB per read, and the rule that the byte budget never truncates a block.
- **Exclusions:** rendering, which is E1-S11.
- **Depends on:** E1-S06.
- **Acceptance:** 1) `[auto]` splitting produces the same blocks at any font scale or width. 2) `[auto]` boundary test 15: a block larger than the budget is returned whole exactly once and the next call advances, with no empty page while blocks remain. 3) `[auto]` boundary test 16: a read during a publish sees one revision consistently, with no `SQLITE_BUSY` surfaced as a storage failure. 4) `[auto]` ordinals are stable across a re-open of the same revision.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E1-S08 · Anchor model, resolution states and locate()
- **Outcome:** a saved position survives reflow, rotation, process death and a new revision.
- **Scope:** the anchor tuple from D-4 (`revisionId`, ordinal, hash of normalised paragraph text, UTF-16 offset, first 48 characters), `locate(workId, anchor)` returning `exact`, `moved`, `clamped` or `not_found`, a `reading_position` entity, and reader copy that reflects a non-exact result.
- **Exclusions:** the reader UI, which is E1-S11; the empty-title case, which belongs to jacket rendering in E1-S03.
- **Depends on:** E1-S06, E1-S07.
- **Acceptance:** 1) `[auto]` an exact anchor resolves to the same paragraph and offset after a font change, a rotation and a process kill. 2) `[auto]` an emoji, RTL and combining-mark paragraph resolves exactly. 3) `[auto]` a paragraph containing a long unbroken word resolves exactly. 4) `[auto]` an anchor whose paragraph moved in a new revision resolves as `moved` with the correct paragraph. 5) `[auto]` an anchor past the end resolves as `clamped`. 6) `[auto]` a deleted paragraph resolves as `not_found` with the nearest ordinal offered.
- **Verification:** host, `cargo test` (spike S3).
- **Evidence class:** host.
- **Status:** Not started.

### E1-S09 · Explore
- **Outcome:** the first screen resumes a downloaded work and shows recognisable jackets.
- **Scope:** the continue-reading card component (owned here and reused by E1-S16), the seeded work list with stable keys and content types, and jacket rendering.
- **Exclusions:** categories, search and any network content.
- **Depends on:** E1-S29, E1-S01, E1-S03, E1-S05.
- **Acceptance:** 1) `[auto]` the list uses stable keys and content types. 2) `[device]` the layout matches the baseline in both themes at 392 x 816 dp. 3) `[auto]` the continue card shows chapter and percentage from the reading position.
- **Verification:** host unit test plus device capture.
- **Evidence class:** host and device.
- **Routes and renders:** 1 Explore; `screens/01-explore-light.png`, `screens/01-explore-dark.png`; token roles background, onBackground, secondaryText, primary, divider, secondarySurface.
- **Status:** Not started.

### E1-S10 · Story details and the minimal browser launch
- **Outcome:** a work's metadata is legible beside its jacket, and the two site controls work or are visibly disabled.
- **Scope:** metadata, jacket, and the independent Save, Download and Share actions. A minimal `CustomTabsIntent` launch for the Reader feedback entry, with no destination registry and no persisted return route.
- **Exclusions:** the registry, the return route and the verification states, which are E2.
- **Depends on:** E1-S09, E1-S29.
- **Acceptance:** 1) `[device]` metadata is legible beside the jacket in both themes. 2) `[device]` the feedback entry opens the official page in a Custom Tab or the default browser, and the app returns to the same screen. 3) `[manual]` if no browser handler exists, the control is visibly disabled with an explanation and the screen stays usable.
- **Verification:** device capture plus one manual launch.
- **Evidence class:** host and device.
- **Routes and renders:** 8 Story details; `screens/08-story-details-light.png`, `screens/08-story-details-dark.png`; token roles background, onBackground, secondaryText, primary, onPrimary, divider. Account matrix row 16.
- **Status:** Not started.

### E1-S11 · Reader
- **Outcome:** prose reads comfortably and restores the saved passage.
- **Scope:** block rendering with stable keys, the progress line with chapter and time left, chapter navigation, tap-to-hide controls with an accessible menu, and restore from the anchor.
- **Exclusions:** audio, poetry and illustrated attachments.
- **Depends on:** E1-S07, E1-S08, E1-S05, E1-S29.
- **Acceptance:** 1) `[auto]` scrolling 500 blocks keeps stable keys with no index reuse. 2) `[auto]` opening the reader restores the anchor or shows the non-exact copy. 3) `[device]` the reading surface has no bottom bar, and controls are reachable at 200% font.
- **Verification:** host unit test plus device capture.
- **Evidence class:** host and device.
- **Routes and renders:** 12 Reader; `screens/12-reader-light.png`, `screens/12-reader-dark.png`; token roles background, onBackground, secondaryText, divider.
- **Status:** Not started.

### E1-S12 · Reader settings
- **Outcome:** typography and page palette change without losing the place.
- **Scope:** font size, line spacing, margins, and the Paper, Sepia and Night override with a live preview; every change reflows around the saved anchor. The three reader palettes have no values in the baseline, so this story derives them, adds them to a token extension with owner sign-off, and captures an actual Sepia page and an actual Night page, not only the selector.
- **Exclusions:** website-saved reading settings, which belong to the site.
- **Depends on:** E1-S11, E1-S05.
- **Acceptance:** 1) `[auto]` a typography change restores the same paragraph and offset. 2) `[auto]` the reader palette does not affect other routes. 3) `[auto]` a local reading preference performs no site write and changes no member setting. 4) `[auto]` the three derived palettes pass the same contrast test as the native roles. 5) `[device]` paired captures exist for a Sepia reader page and a Night reader page, and the owner has signed off the token extension.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 13 Reader settings; `screens/13-reader-settings-light.png`, `screens/13-reader-settings-dark.png`; token roles all nine for the palette preview.
- **Status:** Not started.

### E1-S13 · Contents
- **Outcome:** chapters and bookmarks are navigable and the active chapter is named.
- **Scope:** the Chapters and Bookmarks tabs, chapter titles from the revision, finished, current and unread states, and the active chapter named explicitly.
- **Exclusions:** series navigation, which is E4-S05.
- **Depends on:** E1-S11, E1-S14.
- **Acceptance:** 1) `[auto]` selecting a chapter opens it and restores that chapter's anchor. 2) `[device]` logical chapter and story pagination stay independent.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 14 Contents; `screens/14-contents-light.png`, `screens/14-contents-dark.png`; token roles background, onBackground, secondaryText, selectedContainer, divider.
- **Status:** Not started.

### E1-S14 · Bookmarks and notes
- **Outcome:** a passage can be saved with an optional note and reopened later.
- **Scope:** create, list, edit and delete bookmarks and notes, each linked to a paragraph and offset, device-local only.
- **Exclusions:** any site favourite or list write.
- **Depends on:** E1-S08, E1-S11.
- **Acceptance:** 1) `[auto]` a bookmark resolves to the same paragraph and offset after a font change and a process kill. 2) `[auto]` deleting a bookmark removes it from the list and from storage. 3) `[device]` the screen states that bookmarks are device-local.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 15 Bookmarks; `screens/15-bookmarks-light.png`, `screens/15-bookmarks-dark.png`; token roles background, onBackground, secondaryText, divider.
- **Status:** Not started.

### E1-S15 · Find in story
- **Outcome:** a downloaded revision is searchable without network access.
- **Scope:** FTS5 query scoped to one work, result list with context, and a return that restores the original anchor.
- **Exclusions:** catalogue search.
- **Depends on:** E1-S06, E1-S11.
- **Acceptance:** 1) `[auto]` a query returns hits with paragraph identity. 2) `[auto]` opening a hit and returning restores the original anchor. 3) `[auto]` an empty query shows a no-results state, not an error.
- **Verification:** host.
- **Evidence class:** host.
- **Routes and renders:** 16 Find in story; `screens/16-find-in-story-light.png`, `screens/16-find-in-story-dark.png`; token roles background, onBackground, secondaryText, divider.
- **Status:** Not started.

### E1-S16 · Library
- **Outcome:** the device scope is explicit and every shelf is reachable.
- **Scope:** the continue-reading card from E1-S09, the Saved works, Reading lists, Downloads, Reading history and Bookmarks shelves, and the local-scope label.
- **Exclusions:** any account or site list content.
- **Depends on:** E1-S09, E1-S14, E1-S17, E1-S19, E1-S20.
- **Acceptance:** 1) `[auto]` each shelf shows the correct local collection. 2) `[device]` the screen states that account favourites and site lists have their own destination.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 17 Library; `screens/17-library-light.png`, `screens/17-library-dark.png`; token roles background, onBackground, secondaryText, primary, selectedContainer, divider, secondarySurface.
- **Status:** Not started. Known large story: five shelves on one screen, accepted because they share one list component.

### E1-S17 · Device lists
- **Outcome:** private local lists work and survive a website sign-out.
- **Scope:** create, rename, delete and reorder local lists; add and remove works; unique list and work pair.
- **Exclusions:** any site list, even with the same name.
- **Depends on:** E1-S06, E1-S09.
- **Acceptance:** 1) `[auto]` a local list with the same name as a site list is independent. 2) `[auto]` adding the same work twice is rejected. 3) `[auto]` lists survive a simulated site sign-out, verified here and referenced by E5-S06.
- **Verification:** host.
- **Evidence class:** host.
- **Routes and renders:** 18 Device lists; `screens/18-device-lists-light.png`, `screens/18-device-lists-dark.png`; token roles background, onBackground, secondaryText, divider.
- **Status:** Not started.

### E1-S18 · Save destination (device half)
- **Outcome:** the reader can save privately and sees the ownership before the tap.
- **Scope:** the device options (Saved works, Choose a local list) and the public option shown as instruction-only for seeded works, with a minimal browser launch to the official panel. The public-visibility copy is a string resource owned here and reused by E5-S03.
- **Exclusions:** any account write; the public half with a real work is E5-S10.
- **Depends on:** E1-S17, E1-S10.
- **Acceptance:** 1) `[auto]` a local save performs no account write and adds no site favourite. 2) `[device]` the public option names its destination and ownership before the tap, using the shared string resource. 3) `[manual]` for a seeded work the public option is instruction-only.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 19 Save destination; `screens/19-save-destination-light.png`, `screens/19-save-destination-dark.png`; token roles background, onBackground, secondaryText, primary, onPrimary, divider, secondarySurface.
- **Status:** Not started.

### E1-S19 · History
- **Outcome:** reading progress and last access are tracked separately.
- **Scope:** the history list ordered by last access, with progress from the reading position, and a clear-history action that invokes the confirmation owned by E1-S23.
- **Exclusions:** private reading history on the site.
- **Depends on:** E1-S06, E1-S08.
- **Acceptance:** 1) `[auto]` progress and last access are stored separately. 2) `[auto]` clearing history does not delete downloads or bookmarks.
- **Verification:** host.
- **Evidence class:** host.
- **Routes and renders:** 20 History; `screens/20-history-light.png`, `screens/20-history-dark.png`; token roles background, onBackground, secondaryText, divider.
- **Status:** Not started.

### E1-S20 · Downloads (ready offline)
- **Outcome:** the seeded works appear as ready offline.
- **Scope:** the ready-offline list for seeded works, with the Wi-Fi-only notice from the baseline.
- **Exclusions:** in-progress, paused and error states, which are E3-S04.
- **Depends on:** E1-S01, E1-S06.
- **Acceptance:** 1) `[auto]` every seeded work appears as ready offline. 2) `[device]` the layout matches the baseline in both themes.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 21 Downloads; `screens/21-downloads-light.png`, `screens/21-downloads-dark.png`; token roles background, onBackground, secondaryText, primary, divider, secondarySurface.
- **Status:** Not started.

### E1-S21 · Offline
- **Outcome:** offline search stays on the device and complete downloads still open.
- **Scope:** the offline state, device-scoped search, and opening a complete download.
- **Exclusions:** any network fallback.
- **Depends on:** E1-S15, E1-S16.
- **Acceptance:** 1) `[auto]` offline search returns only local text. 2) `[auto]` a complete download opens with no network. 3) `[device]` the screen explains the observed state.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 22 Offline; `screens/22-offline-light.png`, `screens/22-offline-dark.png`; token roles background, onBackground, secondaryText, divider.
- **Status:** Not started.

### E1-S22 · App appearance
- **Outcome:** one app-wide setting supplies every native colour role.
- **Scope:** the System, Light and Dark selector with a live preview, writing to the theme store owned by E1-S05.
- **Exclusions:** the store and the cold-start mirror, which are E1-S05; reader palette overrides, which are E1-S12.
- **Depends on:** E1-S05.
- **Acceptance:** 1) `[auto]` changing the setting updates every native route. 2) `[auto]` the setting survives process death and a cold start.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 27 App appearance; `screens/27-app-appearance-light.png`, `screens/27-app-appearance-dark.png`; token roles all nine.
- **Status:** Not started.

### E1-S23 · Privacy and storage
- **Outcome:** local preferences never touch the member profile.
- **Scope:** the privacy and storage screen, the thumbnails and history controls, storage usage, and the separate confirmation dialog for clearing history (owned here and invoked by E1-S19).
- **Exclusions:** any write to the website's Options.
- **Depends on:** E1-S19, E1-S22.
- **Acceptance:** 1) `[auto]` changing a local preference performs no site write. 2) `[auto]` clearing history requires its own confirmation. 3) `[device]` the screen states that local values do not edit the member profile.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 28 Privacy and storage; `screens/28-privacy-and-storage-light.png`, `screens/28-privacy-and-storage-dark.png`; token roles background, onBackground, secondaryText, divider.
- **Status:** Not started.

### E1-S24 · Illustrated work fallback (journey 3a)
- **Outcome:** an illustrated work without an eligible image reads normally with a stable layout.
- **Scope:** the illustrated work route with the title jacket fallback, reserved image dimensions so the layout does not shift, the image-preference control, and the guarantee that saved text reads immediately with no image.
- **Exclusions:** the eligible attachment path, which is E6-S12.
- **Depends on:** E1-S03, E1-S10.
- **Acceptance:** 1) `[auto]` a missing or denied image keeps the jacket and the reserved dimensions. 2) `[auto]` disabled images draw the jacket even for an illustrated work. 3) `[auto]` with the image source blocked, the first paragraph is readable within 300 ms of opening the work, measured on the phone. 4) `[device]` the layout matches the baseline in both themes.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 9 Illustrated work; `screens/09-illustrated-work-light.png`, `screens/09-illustrated-work-dark.png`; token roles background, onBackground, secondaryText, divider, secondarySurface.
- **Status:** Not started.

### E1-S25 · Screenshot capture harness
- **Outcome:** paired light and dark captures can be produced for any route on the phone.
- **Scope:** set the capture size and density, navigate to a route, capture both themes, and write the evidence paths and comparison result.
- **Exclusions:** any emulator, which is not authorised.
- **Depends on:** E0-S13, E1-S05, E1-S29.
- **Acceptance:** 1) `[device]` a capture pair exists for a named route. 2) `[manual]` the evidence path and comparison result are recorded per story.
- **Verification:** device.
- **Evidence class:** device.
- **Status:** Not started.

### E1-S26 · Reflow and process-death restore
- **Outcome:** the saved passage survives font scale, rotation and process death.
- **Scope:** 200% font scale, rotation, `am kill` between bookmark and restore, and the reading position written to storage rather than memory.
- **Exclusions:** the full journey, which is E1-S27.
- **Depends on:** E1-S08, E1-S11, E1-S14, E0-S13, E0-S17.
- **Acceptance:** 1) `[device]` the same paragraph and offset are restored after a font change to 200%. 2) `[device]` the same paragraph and offset are restored after a rotation. 3) `[device]` the same paragraph and offset are restored after `am kill` and a relaunch.
- **Verification:** device, through the instrumented harness.
- **Evidence class:** device.
- **Status:** Not started.

### E1-S27 · First-journey device acceptance
- **Outcome:** the owner's first journey works end to end on the phone.
- **Scope:** Explore, The Last Light, bookmark a known paragraph and offset, terminate the process, relaunch in airplane mode, Library, restore, and the jacket identical across Explore, details, History and Library in both themes.
- **Exclusions:** any network request.
- **Depends on:** E1-S09 to E1-S24, E1-S25, E1-S26, E0-S17.
- **Acceptance:** 1) `[device]` the journey completes with the same paragraph and offset. 2) `[device]` the jacket identity is identical across Explore, details, History and Library, and across both themes. 3) `[manual]` the exact commands are recorded.
- **Verification:** device, with airplane mode enabled.
- **Evidence class:** device.
- **Status:** Not started. This is the M1 acceptance gate.

### E1-S28 · Accessibility and large-text sweep
- **Outcome:** every M1 route is usable at 200% font with a sane TalkBack order and visible focus.
- **Scope:** TalkBack announcement order per route, 200% font layout with stacked actions and scrollable sheets, 48 x 48 dp minimum touch targets, focus and selected-state contrast checked separately from the jacket artwork, and system inset handling. Later milestones extend the same criteria to their own routes through the shared components.
- **Exclusions:** the reader restore at 200%, which is E1-S26; the jacket semantics, which are E1-S03.
- **Depends on:** E1-S09 to E1-S24, E1-S25.
- **Acceptance:** 1) `[device]` no M1 route clips or loses an action at 200% font. 2) `[device]` TalkBack announces each card once, with title, author and state. 3) `[auto]` every interactive target is at least 48 x 48 dp. 4) `[manual]` focus and selected states are visible in both themes. 5) `[manual]` any route that fails is listed with the exact failure and a backlog item.
- **Verification:** device, using the capture harness.
- **Evidence class:** device.
- **Status:** Not started.

### E1-S30 · Paired capture sweep for all M1 routes (owns G1.6)
- **Outcome:** every M1 route has a light and dark capture compared with the baseline, with a recorded result.
- **Scope:** capture pairs for routes 1, 8, 9, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 27 and 28, compare each with its baseline pair, record the evidence path and result, and list every material difference with the route, the exact difference, the reason and the acceptance status. Include the jacket parity check against the reference crop.
- **Exclusions:** an intentional redesign, which needs owner sign-off before it becomes the baseline.
- **Depends on:** E1-S09 to E1-S24, E1-S25, E1-S04.
- **Acceptance:** 1) `[device]` 16 capture pairs exist. 2) `[manual]` each pair has a recorded comparison result. 3) `[manual]` every material difference is listed with a reason and a status, and any redesign is flagged for owner sign-off.
- **Verification:** device plus manual review.
- **Evidence class:** device.
- **Status:** Not started.

---

## E2 · Browser handoff and access states

### E2-S01 · Account directory and control panel entry
- **Outcome:** the Account screen works before and after any website sign-in, without claiming to know who is signed in.
- **Scope:** the native Account route built on the registry from E2-S03 from the start, with Open member control panel as a permanent entry to `https://www.literotica.com/my/`, the grouped destination rows, and copy that makes no sign-in claim.
- **Exclusions:** any rendered private list, count or member name; any local credential form.
- **Depends on:** E1-S05, E1-S29, E2-S03.
- **Acceptance:** 1) `[auto]` the screen copy is one string resource used in both the no-session and session states, and it contains no member-name placeholder and no wording such as "your dashboard" or "welcome". 2) `[auto]` a banned-API check finds no `WebView`, `CookieManager`, cookie or session key, or Custom Tabs validation callback in the app module, and the Account route state has no session, member or cookie field. 3) `[auto]` no WebView is used for `literotica.com`. 4) `[device]` two captures, one with no browser session and one with a session, show the same copy. 5) `[device]` the layout matches the baseline pair and every target is at least 48 x 48 dp. 6) `[manual]` the control panel entry is always present.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 29 Account; `screens/29-account-light.png`, `screens/29-account-dark.png`; token roles background, onBackground, secondaryText, primary, onPrimary, divider, secondarySurface. Account matrix rows 2 and 16.
- **Status:** Not started.

### E2-S02 · Sign in entry
- **Outcome:** sign-in and recovery happen on the official origin.
- **Scope:** the Sign in or switch account row and route 30, launching the official sign-in page with the minimal launch from E1-S10.
- **Exclusions:** any credential field in the app; any success flag after return.
- **Depends on:** E2-S01, E1-S10.
- **Acceptance:** 1) `[auto]` the app contains no password or username input for the site. 2) `[device]` the official page opens in the browser. 3) `[device]` the layout matches the baseline pair. 4) `[manual]` the screen states that sign-in is optional for local reading.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 30 Sign in; `screens/30-sign-in-light.png`, `screens/30-sign-in-dark.png`; token roles background, onBackground, secondaryText, primary, onPrimary, divider. Account matrix row 1.
- **Status:** Not started.

### E2-S03 · Destination registry and validation
- **Outcome:** every destination is a validated record, not a hard-coded string.
- **Scope:** the registry of destination key, user-facing label, official origin, verified deep link or breadcrumb, menu breadcrumb, last validation date, `sessionDependency` (none or required) and `signedOutTarget` (where a signed-out visitor lands, or "not observed"), plus a validation test. Candidate deep links are limited to the site's documented hash routes under `/my/#/`, such as `#/lists`, `#/lists/favorite-stories`, `#/lists/read-later`, `#/following` and `#/works/new/story`.
- **Exclusions:** live route validation, which is E5-S08, E5-S12 and E5-S13; the public-visibility copy for Favorites, which is a string resource owned by E1-S18.
- **Depends on:** nothing beyond E0-S06.
- **Acceptance:** 1) `[auto]` every entry has an origin, a label, and either a verified link or a breadcrumb. 2) `[auto]` a destination with only a label renders the breadcrumb instruction. 3) `[auto]` an entry without an origin fails the test. 4) `[auto]` no list destination record carries an item field. 5) `[auto]` a destination with `sessionDependency: required` and no recorded `signedOutTarget` fails the test.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E2-S04 · Custom Tab launch, fallbacks and persisted return route
- **Outcome:** the browser opens the exact requested page and the app returns to the same place.
- **Scope:** `CustomTabsIntent` with a supported browser, an explicit chooser or an "open in another browser" fallback when a Custom Tabs capable non-default browser exists, the default-browser fallback, the no-handler fallback that keeps the reader anchor, and the return route written to disk before launch and cleared on explicit cancel. This story owns the cancellation and anchor-restore mechanism.
- **Exclusions:** any success inference on return.
- **Depends on:** E2-S03, E1-S10.
- **Acceptance:** 1) `[auto]` the return route is persisted before `launchUrl`. 2) `[device]` cancelling returns to the same route and anchor. 3) `[device]` a missing URL handler does not drop the anchor. 4) `[auto]` an Activity resume event sets no success state. 5) `[device]` with the session in browser A and browser B set as default, the record states which browser opened and whether the page was signed in, and the app offers another browser or names the one it will use.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 29, 30, 36, 37, 38.
- **Status:** Not started. Known large story: three fallbacks plus persistence, accepted because they are one launch path.

### E2-S05 · Verification required
- **Outcome:** a confirmed challenge stops the native request and offers the real page.
- **Scope:** the route for a confirmed challenge, naming the destination, offering Open browser to verify, Return to library, and the available offline copy.
- **Exclusions:** any CAPTCHA wording or solving instruction; any automation.
- **Depends on:** E0-S10, E2-S04.
- **Acceptance:** 1) `[auto]` a confirmed challenge ends the native request and pauses speculative requests for that destination only. 2) `[auto]` the copy never names a CAPTCHA. 3) `[device]` the layout matches the baseline pair.
- **Verification:** host with a synthetic challenge fixture, plus device capture.
- **Evidence class:** host and device.
- **Routes and renders:** 36 Verification required; `screens/36-verification-required-light.png`, `screens/36-verification-required-dark.png`; token roles background, onBackground, secondaryText, primary, onPrimary, divider, secondarySurface.
- **Status:** Not started.

### E2-S06 · Browser return
- **Outcome:** coming back from the browser changes nothing about the app's state.
- **Scope:** the return route, the restored anchor, and the explicit Retry action, verifying the mechanism owned by E2-S04.
- **Exclusions:** any completion of a pending mutation.
- **Depends on:** E2-S04, E2-S05.
- **Acceptance:** 1) `[auto]` a return sets no signed-in, verified or completed state. 2) `[auto]` a serialised Account route state snapshot is byte-identical before and after a return. 3) `[device]` the native route, query, list position or paragraph anchor is restored after process recreation. 4) `[device]` the layout matches the baseline pair.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 37 Browser return; `screens/37-browser-return-light.png`, `screens/37-browser-return-dark.png`; token roles background, onBackground, secondaryText, primary, divider.
- **Status:** Not started.

### E2-S07 · Still restricted and the retry budget
- **Outcome:** a challenged retry ends the cycle without hiding the saved copy.
- **Scope:** the Still restricted route, one ordinary public request per explicit action, a persisted per-destination budget that resets only when the target changes, the offers to continue on the website or read the saved copy, and the path to Back to library when no cached copy exists.
- **Exclusions:** any automatic retry loop or background escalation.
- **Depends on:** E2-S05, E2-S06.
- **Acceptance:** 1) `[auto]` exactly one request is made per explicit retry. 2) `[auto]` the budget survives process death and resets only on a new target. 3) `[auto]` no background escalation occurs. 4) `[auto]` an available saved copy stays openable. 5) `[auto]` with no cached copy the only exit is Back to library. 6) `[device]` the layout matches the baseline pair.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 38 Still restricted; `screens/38-still-restricted-light.png`, `screens/38-still-restricted-dark.png`; token roles background, onBackground, secondaryText, primary, onPrimary, divider, secondarySurface.
- **Status:** Not started.

### E2-S08 · Synthetic access-state fixtures
- **Outcome:** the access states can be developed and tested without touching the site.
- **Scope:** sanitized fixtures for a normal response, a generic denial, a confirmed challenge with `Cf-Mitigated: challenge`, an unparseable 200, and an over-cap body, all visibly labelled synthetic.
- **Exclusions:** any captured real response, which is E3-S06.
- **Depends on:** E0-S10.
- **Acceptance:** 1) `[auto]` each fixture produces its distinct UI state. 2) `[auto]` a repository-wide denylist scan of fixtures, QA records and logs for `cf_clearance`, `__cf_bm`, `Set-Cookie`, `Cookie:`, `Authorization:`, the test account username and any `literotica.com/my/` URL carrying a query string returns zero matches.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E2-S09 · Device check: real Custom Tab, cancellation and force-stop restore
- **Outcome:** the browser handoff works on the phone.
- **Scope:** launch a real Custom Tab, cancel, return, rotate, force-stop, relaunch, and assert the route and anchor, verifying the mechanism owned by E2-S04.
- **Exclusions:** any live site challenge, which is E2-S10.
- **Depends on:** E2-S04, E2-S06, E0-S13.
- **Acceptance:** 1) `[device]` the tab opens the exact requested HTTPS page. 2) `[device]` cancellation restores the route and anchor. 3) `[device]` a force-stop and relaunch restores the route and anchor.
- **Verification:** device.
- **Evidence class:** device.
- **Status:** Not started.

### E2-S10 · Live check: real challenge and browser continuation
- **Outcome:** the confirmed-challenge path is observed against the real site.
- **Scope:** request a public page from the phone, observe the challenge, complete it manually in the browser, continue there, and record what the native retry does afterwards.
- **Exclusions:** any automated solving, clearance export or cookie import.
- **Depends on:** E2-S09, and owner approval for the live request.
- **Acceptance:** 1) `[live]` the observed challenge is classified as confirmed. 2) `[live]` the browser continuation works on the real origin. 3) `[live]` a native retry after a browser solve is recorded as still restricted or as succeeding, whichever is observed.
- **Verification:** live, recorded separately from fixture results.
- **Evidence class:** live.
- **Status:** Blocked: needs an owner-approved live request path.

### E2-S12 · Post-login control panel flow
- **Outcome:** a member who signs in on the website can browse their own control panel, and the app never claims to know that.
- **Scope:** the flow in plan D-16: Open member control panel opens `https://www.literotica.com/my/` in the browser that holds the session; a deep link is used only for a site-documented hash route that E5-S08 has validated signed in and across a sign-in round trip; a label-only destination shows the breadcrumb and opens the panel root; the copy says "your default browser" and offers another browser when the intent resolves; and the app reads nothing from the page.
- **Exclusions:** any DOM read, cookie read, member-name display, signed-in state, opening the login URL directly, or a guessed subroute.
- **Depends on:** E2-S01, E2-S03, E2-S04, E2-S08.
- **Acceptance:** 1) `[auto]` the control panel entry targets the panel root, and any deep link in the registry is a site-documented hash route with a recorded validation. 2) `[auto]` the app never opens the site's login URL directly. 3) `[auto]` the app reads no cookie, no DOM and no member identifier, and no route renders a member name or a private count. 4) `[auto]` the app's copy and state are identical with and without a browser session. 5) `[device]` with no session, the site shows its own login form and the same tab continues to the panel after sign-in. 6) `[device]` with an existing session, the panel opens on the member's own dashboard. 7) `[device]` with an expired session, the site shows its own sign-in and the app shows no stale state. 8) `[manual]` the default-browser copy is present wherever a member action is offered.
- **Verification:** host assertions plus device checks, with the live part recorded separately.
- **Evidence class:** host, device and live.
- **Routes and renders:** 29 Account, 30 Sign in; `screens/29-account-light.png`, `screens/29-account-dark.png`, `screens/30-sign-in-light.png`, `screens/30-sign-in-dark.png`. Account matrix rows 1 and 2.
- **Status:** Not started. The live behaviour of the site's post-login redirect is confirmed in E5-S08.

### E2-S11 · Browser outcomes leave local data untouched (owns G2.5)
- **Outcome:** no browser outcome can change device data.
- **Scope:** a test that drives every browser outcome (launch, cancel, return, no handler, challenge, still restricted) and asserts that downloads, lists, bookmarks, notes, history and preferences are unchanged.
- **Exclusions:** any site write.
- **Depends on:** E2-S04, E2-S05, E2-S06, E2-S07, E1-S06.
- **Acceptance:** 1) `[auto]` every outcome leaves the local database byte-identical. 2) `[auto]` no outcome sets a signed-in, verified or completed flag, and no `signedIn`, `memberId` or `lastVerified` key exists in SQLite or DataStore after any outcome. 3) `[auto]` the denylist scan from E2-S08 passes over the app's logs after every outcome.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

---

## E3 · First real read and durable download

### E3-S01 · Work adapter against a sanitized fixture
- **Outcome:** one public work parses into blocks with a canonical identity.
- **Scope:** the adapter for one work response, canonical ID and cover key assignment, block extraction, and typed failures for unknown markup.
- **Exclusions:** any live request; the live compatibility check is E3-S07.
- **Depends on:** E0-S10, E0-S11, E1-S06, E1-S07, E2-S08.
- **Acceptance:** 1) `[auto]` the fixture parses into stable blocks with paragraph identity. 2) `[auto]` unknown markup returns `UnsupportedMarkup`, never an empty work. 3) `[auto]` a redirect yields identity from the final URL.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E3-S02 · Download job state, checkpoint and resume
- **Outcome:** a download survives interruption and process death.
- **Scope:** the job queue with state, progress, checkpoint and last error persisted across process death; pause, resume and cancel at the job level.
- **Exclusions:** network constraint policy, which is E3-S09; the transaction guarantees, which are E0-S11; the UI states, which are E3-S04.
- **Depends on:** E0-S11, E3-S01.
- **Acceptance:** 1) `[auto]` a kill mid-part leaves a resumable checkpoint. 2) `[auto]` resume continues from the checkpoint without re-fetching completed parts. 3) `[auto]` cancel stops the job and discards staged parts.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E3-S09 · Network constraint policy, pause and resume
- **Outcome:** downloads respect the user's network policy.
- **Scope:** the Wi-Fi-only and metered policy, pausing a job when the constraint is unmet, resuming when it clears, and the persisted constraint state.
- **Exclusions:** job state and checkpoint, which are E3-S02.
- **Depends on:** E3-S02, E1-S23.
- **Acceptance:** 1) `[auto]` a job pauses when its constraint is unmet and resumes when it clears. 2) `[auto]` the constraint survives process death. 3) `[auto]` a policy change does not discard a completed revision.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E3-S03 · Atomic publish, prior-revision retention and FTS indexing
- **Outcome:** a refresh either replaces the revision completely or leaves the old one intact.
- **Scope:** the refresh path that stages a new revision, publishes it through the transaction owned by E0-S11, remaps bookmarks through the resolution states, and keeps the previous complete revision on failure.
- **Exclusions:** new transaction logic, which belongs to E0-S11.
- **Depends on:** E3-S02, E1-S06, E1-S08.
- **Acceptance:** 1) `[auto]` boundary test 12: a kill before publish leaves the old revision readable, FTS matching it, the checkpoint resumable, and a later resume publishes. 2) `[auto]` a failed refresh leaves the old revision readable. 3) `[auto]` bookmarks remap with a stated resolution state.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E3-S04 · Downloads states
- **Outcome:** in-progress, paused and error downloads are legible and controllable.
- **Scope:** the in-progress list with progress and parts, the paused state with its reason, the error state with the last error, and the ready-offline list.
- **Exclusions:** any site download concept.
- **Depends on:** E3-S02, E3-S09, E1-S20.
- **Acceptance:** 1) `[auto]` each state renders from persisted job state. 2) `[device]` the layout matches the baseline pair. 3) `[auto]` a paused job resumes when its constraint clears.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 21 Downloads; `screens/21-downloads-light.png`, `screens/21-downloads-dark.png`; token roles background, onBackground, secondaryText, primary, divider, secondarySurface.
- **Status:** Not started.

### E3-S05 · Share and open-in-browser intents
- **Outcome:** a work can be shared or opened on the website without the app claiming anything.
- **Scope:** the Android share sheet with the canonical URL, and an open-in-browser action for the canonical page.
- **Exclusions:** any authenticated action.
- **Depends on:** E3-S01, E2-S04.
- **Acceptance:** 1) `[device]` the share sheet carries the canonical URL. 2) `[device]` open-in-browser opens the canonical page. 3) `[auto]` neither action changes local or site state.
- **Verification:** device.
- **Evidence class:** device.
- **Status:** Not started.

### E3-S06 · Evidence task E3.1: capture and sanitise one public work response
- **Outcome:** the first real contract exists as a sanitized fixture with provenance.
- **Scope:** capture one approved public work response, record the exact endpoint, retrieval conditions, status and sanitized provenance, and strip anything personal.
- **Exclusions:** credentials, cookies, clearance, private reading data.
- **Depends on:** owner approval for the capture, per plan D-13. Every request from this machine is challenged, so the approved method must avoid that path, for example an owner-run browser save or another network.
- **Acceptance:** 1) `[live]` the fixture has recorded provenance. 2) `[auto]` the fixture contains no credentials, cookies or clearance. 3) `[manual]` the fixture is visibly labelled.
- **Verification:** live.
- **Evidence class:** live.
- **Status:** Blocked: needs an owner-approved capture path.

### E3-S07 · Live compatibility check for the first real work
- **Outcome:** the adapter works against the real response, not only the fixture.
- **Scope:** parse, download, publish and reopen the captured real work.
- **Exclusions:** any claim about other works or other features.
- **Depends on:** E3-S01, E3-S06.
- **Acceptance:** 1) `[live]` the real response parses into the expected block structure. 2) `[live]` a download publishes and reopens offline.
- **Verification:** live. This gate is outside M3 acceptance (plan G3.6).
- **Evidence class:** live.
- **Status:** Blocked on E3-S06.

### E3-S08 · Device check: interrupt, kill, resume, publish
- **Outcome:** durability is observed on the phone.
- **Scope:** start a download, interrupt it, kill the process, resume, publish, then force a refresh failure and confirm the old revision stays readable.
- **Exclusions:** any live site request; the fixture path is used.
- **Depends on:** E3-S02, E3-S03, E0-S13, E0-S17.
- **Acceptance:** 1) `[device]` resume completes from the checkpoint. 2) `[device]` the published revision opens offline. 3) `[device]` a failed refresh leaves the old revision readable.
- **Verification:** device, through the instrumented harness.
- **Evidence class:** device.
- **Status:** Not started.

---

## E4 · Public catalogue

### E4-S01 · Search with scope, filters and pagination
- **Outcome:** a query travels with its scope and filters through every page, and results carry the same jacket identity as everywhere else.
- **Scope:** routes 5 and 6, query, scope and filters bound to pagination, draft filter changes applied locally, Apply resetting the remote continuation while keeping the query, and jacket identity on every result row.
- **Exclusions:** live results, which depend on E4-S10.
- **Depends on:** E3-S01, E0-S10, E1-S03.
- **Acceptance:** 1) `[auto]` the query, scope and sort are identical across pages. 2) `[auto]` Apply resets the continuation and keeps the query. 3) `[auto]` a result's jacket identity equals its jacket in Explore and details. 4) `[device]` the layouts match the baseline pairs.
- **Verification:** host with fixtures.
- **Evidence class:** host and device.
- **Routes and renders:** 5 Search, 6 Advanced filters; `screens/05-search-light.png`, `screens/05-search-dark.png`, `screens/06-advanced-filters-light.png`, `screens/06-advanced-filters-dark.png`; token roles background, onBackground, secondaryText, primary, divider, secondarySurface.
- **Status:** Not started.

### E4-S02 · Categories and category feed
- **Outcome:** the directory is browsable and its feed pages through its own continuation.
- **Scope:** route 2 as a pinned, searchable category directory, and route 3 as the feed with its own verified continuation and scroll preserved on return.
- **Exclusions:** live feeds, which depend on E4-S11. The directory itself is not gated on the feed capture.
- **Depends on:** E4-S01.
- **Acceptance:** 1) `[auto]` the directory lists its pinned destinations and filters them. 2) `[auto]` More uses the feed's own continuation token. 3) `[auto]` returning restores the scroll position. 4) `[device]` the layouts match the baseline pairs.
- **Verification:** host with fixtures.
- **Evidence class:** host and device.
- **Routes and renders:** 2 Categories, 3 Category feed; `screens/02-categories-light.png`, `screens/02-categories-dark.png`, `screens/03-category-feed-light.png`, `screens/03-category-feed-dark.png`; token roles background, onBackground, secondaryText, primary, divider, secondarySurface.
- **Status:** Not started.

### E4-S03 · Tags
- **Outcome:** selected tags are visible before the query is committed.
- **Scope:** route 4, tag selection, and the committed query carrying the tags.
- **Exclusions:** live tag data, which depends on E4-S12.
- **Depends on:** E4-S01.
- **Acceptance:** 1) `[auto]` the selected tags are shown before commit. 2) `[auto]` the committed query includes them. 3) `[device]` the layout matches the baseline pair.
- **Verification:** host with fixtures.
- **Evidence class:** host and device.
- **Routes and renders:** 4 Tags; `screens/04-tags-light.png`, `screens/04-tags-dark.png`; token roles background, onBackground, secondaryText, primary, divider, secondarySurface.
- **Status:** Not started.

### E4-S04 · No results and access-state routing
- **Outcome:** an empty result is never confused with a denial or a challenge.
- **Scope:** route 7, the empty state shown only after a successful search, and the distinct routes for unavailable markup, denied access and a confirmed challenge.
- **Exclusions:** any challenge solving.
- **Depends on:** E2-S05, E2-S08, E4-S01.
- **Acceptance:** 1) `[auto]` the empty state appears only after a successful search. 2) `[auto]` a challenge routes to Verification required, not to the empty state. 3) `[auto]` denied access routes to the generic restricted treatment. 4) `[device]` the layout matches the baseline pair.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 7 No results; `screens/07-no-results-light.png`, `screens/07-no-results-dark.png`; token roles background, onBackground, secondaryText, divider.
- **Status:** Not started.

### E4-S05 · Series
- **Outcome:** an author's sequence is navigable and a chapter keeps its own contents.
- **Scope:** route 10, the series list and order, and the distinction between series pagination and a work's own table of contents.
- **Exclusions:** series artwork, which is E6-S04; live series data, which depends on E4-S13.
- **Depends on:** E3-S01, E1-S13.
- **Acceptance:** 1) `[auto]` the series order is preserved. 2) `[auto]` a chapter's contents stay independent of the series list. 3) `[device]` the layout matches the baseline pair.
- **Verification:** host with fixtures.
- **Evidence class:** host and device.
- **Routes and renders:** 10 Series; `screens/10-series-light.png`, `screens/10-series-dark.png`; token roles background, onBackground, secondaryText, primary, divider, secondarySurface.
- **Status:** Not started.

### E4-S06 · Author
- **Outcome:** an author page is readable and following stays on the site.
- **Scope:** route 11, the public author view, the site-follow action that opens the official page, and local saved authors kept separately.
- **Exclusions:** any native follow write.
- **Depends on:** E3-S01, E2-S04.
- **Acceptance:** 1) `[auto]` a site follow opens the official page and performs no native write. 2) `[auto]` local saved authors are independent of site follows. 3) `[device]` the layout matches the baseline pair.
- **Verification:** host with fixtures.
- **Evidence class:** host and device.
- **Routes and renders:** 11 Author; `screens/11-author-light.png`, `screens/11-author-dark.png`; token roles background, onBackground, secondaryText, primary, divider, secondarySurface.
- **Status:** Not started.

### E4-S07 · Awards and contests
- **Outcome:** rankings and contests show their time range and source.
- **Scope:** route 25, the ranking list with its time range and source, and links to official contest participation.
- **Exclusions:** participation and voting, which stay on the site.
- **Depends on:** E4-S01, E2-S04.
- **Acceptance:** 1) `[auto]` each entry shows its time range and source. 2) `[auto]` participation opens the official flow. 3) `[device]` the layout matches the baseline pair.
- **Verification:** host with fixtures.
- **Evidence class:** host and device.
- **Routes and renders:** 25 Awards; `screens/25-awards-light.png`, `screens/25-awards-dark.png`; token roles background, onBackground, secondaryText, primary, divider, secondarySurface. Account matrix row 11.
- **Status:** Not started.

### E4-S08 · Public feedback
- **Outcome:** supported public feedback is readable, and every write stays on the site.
- **Scope:** route 26, reading supported public feedback, and the entries for voting, commenting and reporting that open the official page.
- **Exclusions:** any native vote, comment or report.
- **Depends on:** E3-S01, E2-S04.
- **Acceptance:** 1) `[auto]` public feedback renders from a fixture. 2) `[auto]` vote, comment and report actions open the official page and perform no native write. 3) `[device]` the layout matches the baseline pair.
- **Verification:** host with fixtures.
- **Evidence class:** host and device.
- **Routes and renders:** 26 Feedback; `screens/26-feedback-light.png`, `screens/26-feedback-dark.png`; token roles background, onBackground, secondaryText, divider. Account matrix row 16.
- **Status:** Not started.

### E4-S09 · Query identity, cancellation and scroll restore
- **Outcome:** an abandoned query can never replace newer results.
- **Scope:** request identity and generation for every catalogue query, cancellation of an abandoned query, and scroll restore on return.
- **Exclusions:** none.
- **Depends on:** E4-S01, E0-S11.
- **Acceptance:** 1) `[auto]` a cancelled query cannot replace newer results. 2) `[auto]` a stale response is discarded by generation. 3) `[auto]` returning restores the list position.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E4-S18 · Synthetic fixtures for the series, author, awards and feedback adapters (owns G4.1)
- **Outcome:** every catalogue adapter can be developed and tested without a live capture.
- **Scope:** sanitized synthetic fixtures for series, author, awards and public feedback, each visibly labelled, with malformed variants.
- **Exclusions:** any captured real response.
- **Depends on:** E2-S08, E3-S01.
- **Acceptance:** 1) `[auto]` each adapter parses its fixture and its malformed variant into the expected state. 2) `[auto]` no fixture contains credentials, cookies, clearance or private data.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E4-S10 to E4-S16 · Evidence tasks E4.1 to E4.7
One story per live endpoint. Each records the exact endpoint, retrieval conditions, status and sanitized provenance, and each owns its feature's live-compatibility claim. None of them is part of milestone acceptance.

| ID | Evidence task | Endpoint area | Feature story it unblocks | Status |
|---|---|---|---|---|
| E4-S10 | E4.1 search | public search | E4-S01 | Blocked: needs an owner-approved capture path |
| E4-S11 | E4.2 category feed | category feed and its continuation | E4-S02 | Blocked: needs an owner-approved capture path |
| E4-S12 | E4.3 tags | tag listing and tag queries | E4-S03 | Blocked: needs an owner-approved capture path |
| E4-S13 | E4.4 series | series page and ordering | E4-S05 | Blocked: needs an owner-approved capture path |
| E4-S14 | E4.5 author | public author page | E4-S06 | Blocked: needs an owner-approved capture path |
| E4-S15 | E4.6 awards | rankings and contest listings | E4-S07 | Blocked: needs an owner-approved capture path |
| E4-S16 | E4.7 public feedback | public feedback on a work | E4-S08 | Blocked: needs an owner-approved capture path |

- **Acceptance for each:** `[live]` provenance is recorded; `[auto]` the fixture contains no credentials, cookies, clearance or private reading data; `[manual]` the fixture is visibly labelled.
- **Fallback:** if a capture never succeeds, that feature follows the browser-first fallback in plan D-13, so discovery opens the official site and no native adapter ships for it.

### E4-S17 · Device check: catalogue journey
- **Outcome:** search, paging and return work on the phone against fixtures.
- **Scope:** search a fixture term, page, open a work, return with scroll intact, then serve the challenge fixture.
- **Exclusions:** any live request.
- **Depends on:** E4-S01 to E4-S09, E4-S18, E0-S13, E0-S17.
- **Acceptance:** 1) `[device]` paging keeps the query and scope. 2) `[device]` return restores the list position. 3) `[device]` the challenge fixture shows Verification required.
- **Verification:** device, through the instrumented harness.
- **Evidence class:** device.
- **Status:** Not started.

---

## E5 · Member directory and device QA

### E5-S01 · Shared directory component and route-configuration mechanism
- **Outcome:** the directory is one shared implementation that each screen configures.
- **Scope:** the shared Compose directory component and the route-configuration mechanism for routes 29 to 35, including breadcrumb rendering for label-only destinations, the 200% font, TalkBack and 48 dp touch-target behaviour that every directory screen inherits, and the per-route capture and deviation recording rule.
- **Exclusions:** per-screen content and per-screen baseline comparison, which belong to E5-S02 to E5-S06. This story claims no screen's visual acceptance.
- **Depends on:** E2-S01, E2-S03.
- **Acceptance:** 1) `[auto]` every directory row resolves to a registry entry. 2) `[auto]` no route renders a private list, count or member name. 3) `[auto]` every interactive target is at least 48 x 48 dp and no row clips at 200% font. 4) `[device]` TalkBack announces each row once. 5) `[manual]` the mechanism is documented so each screen story can record its own captures and deviations.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E5-S02 · Member activity
- **Outcome:** My Home and Following are reachable with their named locations.
- **Scope:** route 31, the entries for My Home, All Activity, Works Activity, My Activity and Following, each with a verified link or a breadcrumb, plus one capture pair and a deviation list.
- **Exclusions:** any native activity feed.
- **Depends on:** E5-S01.
- **Acceptance:** 1) `[auto]` each entry has a verified link or a breadcrumb. 2) `[device]` one capture pair exists at 784 x 1632 and 320 dpi. 3) `[manual]` every material difference from the baseline pair is listed with a reason and a status.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 31 Member activity; `screens/31-member-activity-light.png`, `screens/31-member-activity-dark.png`; token roles background, onBackground, secondaryText, primary, divider. Account matrix rows 3 and 8.
- **Status:** Not started.

### E5-S03 · Member lists
- **Outcome:** My Favorites and Lists are reachable, with visibility stated before the tap.
- **Scope:** route 32, the entries for My Favorites, Read Later and custom lists, the public-visibility statement rendered from the string resource owned by E1-S18, and the statement that device lists are separate even when names match.
- **Exclusions:** any native list content or list write.
- **Depends on:** E5-S01, E1-S18.
- **Acceptance:** 1) `[auto]` the Favorites entry states that the list is public before navigation, using the shared string resource. 2) `[auto]` the registry record for a list has no item field, and no route renders list contents. 3) `[device]` one capture pair with a deviation list.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 32 Member lists; `screens/32-member-lists-light.png`, `screens/32-member-lists-dark.png`; token roles background, onBackground, secondaryText, primary, divider. Account matrix rows 6 and 7.
- **Status:** Not started.

### E5-S04 · Author workspace
- **Outcome:** Works, New work, My Series, Editors and Contests are reachable from one directory.
- **Scope:** route 33 and the entries for each authoring surface, with the note that available actions depend on the member and work type.
- **Exclusions:** any native authoring, draft list or submission.
- **Depends on:** E5-S01.
- **Acceptance:** 1) `[auto]` each entry resolves to a registry record. 2) `[device]` one capture pair with a deviation list.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 33 Author workspace; `screens/33-author-workspace-light.png`, `screens/33-author-workspace-dark.png`; token roles background, onBackground, secondaryText, primary, divider. Account matrix rows 5, 9, 10 and 11.
- **Status:** Not started.

### E5-S05 · Manage works
- **Outcome:** a status directory can name a destination before opening the site.
- **Scope:** route 34, the status choices (Published, Drafts, Pending, Sent Back) as launch directories with breadcrumbs where no deep link is verified, and the statement that the site confirms every submission.
- **Exclusions:** any rendered draft list; any submission from the app.
- **Depends on:** E5-S01, E5-S04.
- **Acceptance:** 1) `[auto]` each status choice is a registry record with a link or breadcrumb. 2) `[auto]` no route renders private drafts. 3) `[device]` one capture pair with a deviation list.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 34 Manage works; `screens/34-manage-works-light.png`, `screens/34-manage-works-dark.png`; token roles background, onBackground, secondaryText, primary, divider. Account matrix row 5.
- **Status:** Not started.

### E5-S06 · Member settings
- **Outcome:** profile, options, store, help and logout are reachable, with public fields flagged before the handoff.
- **Scope:** route 35, the entries for My Profile, My Options, Toy Store, Help and Sign out of Literotica, the note that a profile field may be public, and the note that local device data stay under Library and Settings after logout.
- **Exclusions:** any native profile edit; any store session in the app.
- **Depends on:** E5-S01.
- **Acceptance:** 1) `[auto]` each entry resolves to a registry record. 2) `[auto]` a field that may be public is flagged before the handoff. 3) `[auto]` a simulated site logout leaves local downloads, lists, bookmarks and history intact, referencing the guarantee verified in E1-S17 and re-verified in E5-S09. 4) `[device]` one capture pair with a deviation list.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 35 Member settings; `screens/35-member-settings-light.png`, `screens/35-member-settings-dark.png`; token roles background, onBackground, secondaryText, primary, divider. Account matrix rows 4, 12, 13, 14 and 15.
- **Status:** Not started.

### E5-S07 · Registry validation and breadcrumb fallback
- **Outcome:** no destination can ship without an origin, a label and a link or breadcrumb.
- **Scope:** the validation test across every account matrix row, and the breadcrumb rendering for label-only destinations.
- **Exclusions:** live route validation, which is E5-S08, E5-S12 and E5-S13.
- **Depends on:** E2-S03, E5-S01.
- **Acceptance:** 1) `[auto]` every account matrix row maps to at least one registry entry. 2) `[auto]` a missing origin or label fails the test.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E5-S08 · Route validation, account rows 1 to 5
- **Outcome:** the sign-in, control panel, My Home, Options and Works destinations are confirmed or downgraded.
- **Scope:** open each of those destinations in the phone's browser with the read-only member account, record the exact URL, breadcrumb and evidence date, and downgrade any destination that does not reach the intended view.
- **Exclusions:** any write, any private data in the record.
- **Depends on:** E5-S07, the read-only member account, and owner approval.
- **Acceptance:** 1) `[live]` every entry in this group has a recorded signed-in landed path, a recorded signed-out landed path (or "not observed"), a breadcrumb and an evidence date. 2) `[live]` an entry that does not reach the intended view when signed in, or does not survive a sign-in round trip, is downgraded to the panel root plus breadcrumb. 3) `[auto]` the record contains no member data, no query string and no fragment beyond the registry value. 4) `[manual]` if the read-only account is reader-only, the Works entries are recorded as launch directories that could not be confirmed to reach an authoring view.
- **Verification:** live.
- **Evidence class:** live.
- **Status:** Blocked: needs an owner-approved live session.

### E5-S12 · Route validation, account rows 6 to 11
- **Outcome:** the Favorites, Lists, Following, My Series, Editors and Contests destinations are confirmed or downgraded.
- **Scope:** the same validation for account matrix rows 6 to 11.
- **Exclusions:** any write.
- **Depends on:** E5-S07, the read-only member account, and owner approval.
- **Acceptance:** 1) `[live]` every entry in this group has a recorded signed-in landed path, a recorded signed-out landed path (or "not observed"), a breadcrumb and an evidence date. 2) `[live]` an entry that does not reach the intended view when signed in, or does not survive a sign-in round trip, is downgraded to the panel root plus breadcrumb. 3) `[auto]` the record contains no member data and no query string.
- **Verification:** live.
- **Evidence class:** live.
- **Status:** Blocked: needs an owner-approved live session.

### E5-S13 · Route validation, account rows 12 to 16
- **Outcome:** the profile, store, help, logout and community destinations are confirmed or downgraded.
- **Scope:** the same validation for account matrix rows 12 to 16, including the external store and the community destinations.
- **Exclusions:** any write, any purchase.
- **Depends on:** E5-S07, the read-only member account, and owner approval.
- **Acceptance:** 1) `[live]` every entry in this group has a recorded signed-in landed path, a recorded signed-out landed path (or "not observed") and an evidence date. 2) `[live]` the external store opens as a separate website, and any entry that does not survive a sign-in round trip is downgraded to the panel root plus breadcrumb. 3) `[auto]` the record contains no member data and no query string.
- **Verification:** live.
- **Evidence class:** live.
- **Status:** Blocked: needs an owner-approved live session.

### E5-S09 · Member QA session states
- **Outcome:** the directory behaves the same across session states.
- **Scope:** guest, existing browser session, expired session, second account, no browser handler, real cancellation, site logout and offline local restore, with the read-only account, plus a re-test of the challenge path against a real work if E3-S06 has produced a fixture.
- **Exclusions:** any mutation, any private data in fixtures or logs.
- **Depends on:** E5-S08, E0-S13.
- **Acceptance:** 1) `[device]` each session state reaches the same native screen and the same copy. 2) `[live]` for guest, existing session, expired session, second account, a different default browser and post-logout, the record names the URL reached and the visible page heading, and the tester states whether the member dashboard appeared. 3) `[device]` a site logout leaves local data intact. 4) `[auto]` the record contains no account identifier and passes the E2-S08 denylist scan.
- **Verification:** device and live.
- **Evidence class:** device and live.
- **Status:** Not started. Write paths stay unverified because no write authorisation exists.

### E5-S10 · Save destination public half with a real work (journey 4)
- **Outcome:** the public half of journey 4 is exercised with a real work and names its ownership before the tap.
- **Scope:** the Save destination sheet for a real, non-seeded work: the canonical URL, the public-visibility copy for My Favorites, the private device option, and the launch to the official Favorites page.
- **Exclusions:** any native write. The site-side add is not performed, because no write authorisation exists.
- **Depends on:** E1-S18, E5-S03, E3-S07.
- **Acceptance:** 1) `[auto]` the sheet performs no account write and adds no site favourite. 2) `[device]` the sheet names My Favorites as public and the device save as private before the tap. 3) `[device]` the launch opens the official Favorites page, and a signed-in member reaches and can read their own Favorites list. 4) `[manual]` the record states that the site-side add and remove were not performed, because no write authorisation exists, and that the add path stays unverified.
- **Verification:** device plus live launch.
- **Evidence class:** device and live.
- **Routes and renders:** 19 Save destination; `screens/19-save-destination-light.png`, `screens/19-save-destination-dark.png`.
- **Status:** Not started. It depends on E3-S07, which is blocked on live capture; if capture never succeeds, this journey step is browser-only and needs owner sign-off.

### E5-S11 · Journey 5 live re-test against a real work
- **Outcome:** the manual-verification journey is confirmed against a real work, including the offline-copy path.
- **Scope:** reach a restricted real work, choose Open browser to verify, complete the check by hand, stay in the browser to read, return, retry once, and confirm that an existing offline copy still opens.
- **Exclusions:** any automated solving, clearance export or cookie import.
- **Depends on:** E2-S10, E3-S07, E5-S09.
- **Acceptance:** 1) `[live]` the challenge path is observed on a real work. 2) `[live]` the record names the page the tester continued on in the browser and what they did there. 3) `[live]` the offline copy opens after a blocked retry. 4) `[manual]` the result is recorded separately from fixture results.
- **Verification:** live.
- **Evidence class:** live.
- **Status:** Blocked: needs an owner-approved live request path.

---

## E6 · Formats, scale and release

### E6-S01 · Poetry
- **Outcome:** stanza breaks and intentional lines survive, with wrapping available for accessibility.
- **Scope:** route 23, stanza-preserving blocks in the block model, and a wrapping option.
- **Exclusions:** any change to the prose block model beyond line-break preservation.
- **Depends on:** E1-S07, E1-S11.
- **Acceptance:** 1) `[auto]` stanza breaks survive a font change and a rotation. 2) `[auto]` the anchor resolves within a stanza. 3) `[device]` the layout matches the baseline pair.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 23 Poetry; `screens/23-poetry-light.png`, `screens/23-poetry-dark.png`; token roles background, onBackground, secondaryText, divider.
- **Status:** Not started.

### E6-S02 · Audio
- **Outcome:** a supported audio work plays with real controls.
- **Scope:** route 24, progress, seek, speed, sleep timer, system media controls, and the anchor for the audio position.
- **Exclusions:** unsupported sources; any download of audio without a verified contract.
- **Depends on:** E3-S01, E1-S11, and the audio evidence task E6-S10.
- **Acceptance:** 1) `[device]` playback, seek, speed and sleep timer work. 2) `[device]` system media controls appear. 3) `[auto]` an unsupported source shows a distinct state, not an error.
- **Verification:** device plus fixture.
- **Evidence class:** host and device.
- **Routes and renders:** 24 Audio; `screens/24-audio-light.png`, `screens/24-audio-dark.png`; token roles background, onBackground, secondaryText, primary, divider.
- **Status:** Not started.

### E6-S03 · Attachment eligibility predicate and tests
- **Outcome:** an attachment is eligible only when every rule holds.
- **Scope:** the eligibility predicate (category verified as Illustrated, same work, approved origin, allowed format, bounded decoded size, network preference, redirect recheck, first valid attachment in source order), the synthetic attachment fixture that stands in for an eligible attachment, and the predicate's tests against that fixture.
- **Exclusions:** caching, decoding, attribution UI and the full-size action, which are E6-S12 and E6-S13; any live contract, which is E6-S10.
- **Depends on:** E1-S24, E3-S01.
- **Acceptance:** 1) `[auto]` an attachment from another work is ineligible. 2) `[auto]` an ordinary work that is not verified as Illustrated is ineligible even when it carries an eligible-looking image, so the jacket is used. 3) `[auto]` when several attachments are eligible, the first in source order wins. 4) `[auto]` a decorative banner, avatar, related work, ad or tracker is ineligible. 5) `[auto]` a wrong origin after a redirect is ineligible. 6) `[auto]` an oversized decoded image is ineligible. 7) `[auto]` a disabled image preference makes every attachment ineligible.
- **Verification:** host, synthetic fixture.
- **Evidence class:** host.
- **Status:** Not started.

### E6-S12 · Eligible attachment cache, decode, attribution and offline reopen (journey 3b)
- **Outcome:** an eligible image is saved with the work and appears offline.
- **Scope:** the attachment cache path, decode with a bounded size, attribution text, and offline reopen with the saved image, using the synthetic positive fixture from E6-S03.
- **Exclusions:** the eligibility rules and the fixture, which are E6-S03; the full-size reader action, which is E6-S13.
- **Depends on:** E6-S03, E3-S02, E1-S24.
- **Acceptance:** 1) `[auto]` a cached attachment reopens offline with the work. 2) `[auto]` a failed decode falls back to the jacket with reserved dimensions. 3) `[auto]` a cache miss offline falls back to the jacket. 4) `[auto]` the first paragraph is readable within a stated bound while the image source is blocked. 5) `[device]` attribution is visible and the layout matches the baseline pair.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Routes and renders:** 9 Illustrated work (positive path), 39 Attached illustration; `screens/39-attached-illustration-light.png`, `screens/39-attached-illustration-dark.png`. Route 9's only baseline render is the fallback state, so route 39 is the binding reference for the positive state; any adaptation from that reference is recorded for owner sign-off.
- **Status:** Not started.

### E6-S13 · Full-size artwork reader action
- **Outcome:** full-size artwork is a separate, explicit reader action.
- **Scope:** the reader action that opens the full-size attachment, with its own back behaviour and no automatic full-size load.
- **Exclusions:** any change to the jacket or the inline image.
- **Depends on:** E6-S12, E1-S11.
- **Acceptance:** 1) `[device]` the full-size view opens only on an explicit action. 2) `[device]` back returns to the same anchor. 3) `[auto]` the inline image is never the full-size asset.
- **Verification:** device.
- **Evidence class:** device.
- **Status:** Not started.

### E6-S04 · Series covers
- **Outcome:** a source-provided series cover belongs to the series entity.
- **Scope:** the series cover when the source supplies a usable one, with the jacket fallback. This is an entity story, not a route story.
- **Exclusions:** artwork management, which stays on the site.
- **Depends on:** E4-S05, E6-S12.
- **Acceptance:** 1) `[auto]` a series cover attaches to the series, never to a work. 2) `[auto]` a missing cover falls back to the jacket.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E6-S05 · 500-page fixture and long-chapter behaviour
- **Outcome:** very long text scrolls and restores without pathologically long paragraphs.
- **Scope:** a generated 500-page fixture with stable paragraph keys, deterministic splitting of pathological paragraphs, and windowed reads under fast scrolling.
- **Exclusions:** any performance claim, which is E6-S08.
- **Depends on:** E1-S07, E1-S11, E0-S17.
- **Acceptance:** 1) `[auto]` fast scrolling through the fixture keeps stable keys. 2) `[auto]` a pathological paragraph is split deterministically. 3) `[auto]` the anchor resolves after a jump to the end and back. 4) `[device]` the instrumented suite covers a long chapter, network loss and an interrupted download.
- **Verification:** host plus device, through the instrumented harness.
- **Evidence class:** host and device.
- **Status:** Not started.

### E6-S06 · Tablet layout and bounded measure
- **Outcome:** a tablet gets a navigation rail and a bounded reading measure.
- **Scope:** the navigation rail, the bounded reader measure, and layout checks at a tablet width.
- **Exclusions:** a separate tablet design; the baseline renders are phone-sized.
- **Depends on:** E1-S29, E1-S11.
- **Acceptance:** 1) `[device]` the rail appears at tablet width and the bottom bar does not. 2) `[device]` the reading measure stays bounded. 3) `[manual]` the adaptation is documented in the story.
- **Verification:** device. No tablet work for now, so this story has no target milestone.
- **Evidence class:** device.
- **Status:** Deferred by owner decision: no tablet work for now.

### E6-S07 · Baseline Profile
- **Outcome:** cold start, scroll and bookmark restore are covered by a Baseline Profile.
- **Scope:** `android/baselineprofile`, a journey covering cold start, a downloaded work, scrolling and bookmark restore.
- **Exclusions:** any performance claim before E6-S08.
- **Depends on:** E1-S11, E1-S27.
- **Acceptance:** 1) `[auto]` the profile module builds and the profile is packaged. 2) `[device]` a Macrobenchmark run with `CompilationMode.BaselineProfile` reports a cold-start delta against the no-profile run. 3) `[device]` `adb shell dumpsys package <pkg>` shows the profile artifact.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Status:** Not started.

### E6-S08 · Physical performance measurement
- **Outcome:** performance claims come from a measured physical device.
- **Scope:** cold start, time to first readable paragraph, p95 and p99 frame duration, missed deadlines and memory, using the 500-page fixture, large text, fast scrolling and theme switching, on the Poco X6 Pro, whose 120 Hz display gives an 8.3 ms frame budget. Tools are named: Macrobenchmark `StartupTimingMetric` for cold start, `FrameTimingMetric` for frame percentiles, and `adb shell dumpsys gfxinfo` for the count of frames over budget. Time to first readable paragraph is defined as the interval from launch to the first block being composed and readable, with the paragraph identity recorded.
- **Exclusions:** any claim derived from static renders or code inspection; any lower-tier claim, because this device is mid-range.
- **Depends on:** E6-S05, E6-S07, E1-S27.
- **Acceptance:** 1) `[device]` p95 and p99 frame duration in milliseconds, the count of frames over 8.3 ms and over 16.6 ms from `dumpsys gfxinfo`, cold start from `StartupTimingMetric`, and time to first readable paragraph are recorded per named device and build. 2) `[manual]` the device tier is recorded and the claim is scoped to that device. 3) `[manual]` any metric that could not be measured stays open.
- **Verification:** device.
- **Evidence class:** device.
- **Status:** Not started.

### E6-S09 · Release evidence: build reproducibility, ABI packaging and known issues
- **Outcome:** a release candidate can be judged on build evidence.
- **Scope:** clean-checkout build reproducibility, per-ABI packaging, the known-issues list, and the release artifact inventory.
- **Exclusions:** upgrade, data preservation and the recovery procedure, which are E6-S14; signing, publishing and store submission, which are separate owner actions.
- **Depends on:** E0-S12, E6-S08.
- **Acceptance:** 1) `[auto]` a clean checkout builds the release artifact. 2) `[auto]` the artifact contains the expected ABI set. 3) `[manual]` the known-issues list is written.
- **Verification:** host.
- **Evidence class:** host.
- **Status:** Not started.

### E6-S14 · Upgrade, data preservation and the rehearsed recovery procedure
- **Outcome:** an upgrade preserves local reading data, and recovery is rehearsed.
- **Scope:** install over a previous build, migrate the v1 database fixture to the release schema including pending downloads and the staging directory, verify that downloads, lists, bookmarks, notes, history and preferences survive, and write and rehearse a recovery procedure that preserves local reading data.
- **Exclusions:** signing and publishing; cross-channel switching, which is E6-S17.
- **Depends on:** E6-S09, E1-S06.
- **Acceptance:** 1) `[device]` an upgrade preserves every local entity. 2) `[auto]` the v1 fixture migrates to the release schema with its pending download and staged parts intact. 3) `[manual]` the recovery procedure is written and rehearsed once. 4) `[manual]` the result is recorded in PROGRESS.md.
- **Verification:** device plus manual.
- **Evidence class:** device.
- **Status:** Not started.

### E6-S10 · Evidence tasks for audio and illustrated attachments
- **Outcome:** the two format adapters have real contracts with provenance.
- **Scope:** capture and sanitise one supported audio source response and one illustrated work response with its attachment rules, recording endpoint, retrieval conditions, status and sanitized provenance.
- **Exclusions:** credentials, cookies, clearance, private data.
- **Depends on:** owner approval per capture.
- **Acceptance:** 1) `[live]` provenance is recorded for both. 2) `[auto]` neither fixture contains credentials, cookies or clearance.
- **Verification:** live.
- **Evidence class:** live.
- **Status:** Blocked: needs an owner-approved capture path.

### E6-S15 · Licence, dependency audit and F-Droid build recipe
- **Outcome:** the project can be built and published by F-Droid from source.
- **Scope:** add the owner's chosen FOSS licence file, audit every dependency for a compatible licence, confirm that no Google Play Services, Firebase, Crashlytics or proprietary ad and tracking SDK is present, vendor the Rust dependencies with `cargo vendor` and prove an offline build with `Cargo.lock`, and write the F-Droid build recipe and metadata including the Rust and NDK steps so their infrastructure can reproduce the build.
- **Exclusions:** any F-Droid submission itself, which is an owner action.
- **Depends on:** E0-S12, E6-S09.
- **Acceptance:** 1) `[auto]` a licence file exists and every dependency licence is compatible with it. 2) `[auto]` no proprietary tracking, advertising or analytics dependency is present. 3) `[auto]` `cargo build --offline` succeeds from the vendored sources with `Cargo.lock` committed. 4) `[manual]` the F-Droid recipe and metadata cover the Rust and NDK build steps. 5) `[manual]` the recipe is rehearsed once in a clean environment.
- **Verification:** host plus manual.
- **Evidence class:** host and doc.
- **Status:** In progress. The owner chose a dual MIT and Apache 2.0 licence on 8 December 2026; `LICENSE-MIT`, `LICENSE-APACHE-2.0` and the Rust workspace field `MIT OR Apache-2.0` exist. The dependency audit, vendored crates, offline build proof and the F-Droid recipe are still outstanding.

### E6-S16 · Play Store policy review, age gate and store readiness
- **Outcome:** the owner has a recorded decision on whether to attempt a Play Store listing, and the store-facing artefacts exist for whichever channels are used.
- **Scope:** record the policy position from plan D-15, decide whether to attempt a submission, decide whether an age gate or content warning is required for sideload and F-Droid as well, record the three signing authorities (Play App Signing, the F-Droid key, the owner's sideload key) and the fact that installs are not cross-upgradable, and produce the privacy policy, data-safety answers and store metadata that a listing needs.
- **Exclusions:** any submission, which is an owner action.
- **Depends on:** the recorded decision in plan D-15.
- **Acceptance:** 1) `[manual]` the decision and its reasoning are recorded in the plan and in PROGRESS.md. 2) `[manual]` the fallback channel list is recorded. 3) `[auto]` no code path depends on a Play-specific service. 4) `[manual]` the age gate decision, privacy policy and data-safety answers exist.
- **Verification:** doc.
- **Evidence class:** doc.
- **Status:** Partly decided. The owner decided on 8 December 2026 that no automated Play submission is needed now and that it can be done later, so F-Droid and sideload are the shipping path. The age gate, privacy policy, data-safety answers and store metadata are still outstanding.

### E6-S17 · Local data export, import and cross-channel switch
- **Outcome:** a reader can move their device data to a build from another channel without losing it.
- **Scope:** export and import of downloads, lists, bookmarks, notes, history, reading positions and preferences to a file the user controls, plus a switch test between two differently signed builds that uses that export.
- **Exclusions:** any cloud sync; any account data, which is not in the app.
- **Depends on:** E6-S14, E1-S06.
- **Acceptance:** 1) `[auto]` an export and import round trip preserves every local entity. 2) `[device]` a switch from one signing authority to another, using the export, loses nothing. 3) `[manual]` the procedure is documented in the recovery section.
- **Verification:** host plus device.
- **Evidence class:** host and device.
- **Status:** Not started.

### E6-S11 · Distribution decision record
- **Outcome:** the release path is recorded rather than assumed.
- **Scope:** record the three channels from plan D-15 (Play Store, F-Droid, sideload) and the consequences for release evidence, and point E6-S09, E6-S15 and E6-S16 at them.
- **Exclusions:** any publishing action.
- **Depends on:** the owner's decision (recorded).
- **Acceptance:** 1) `[manual]` the channel list and its consequences are recorded in the plan and in PROGRESS.md. 2) `[manual]` E6-S09 reflects it.
- **Verification:** doc.
- **Evidence class:** doc.
- **Status:** Not started. The channel decision is made; the licence and policy work is in E6-S15 and E6-S16.

---

## Coverage table 1: every route in `exports/screen-index.json`

41 routes. Native means the app renders it; browser means the website owns it. E1-S30 owns the paired capture evidence for every M1 route; each E2 and E5 story owns its own captures.

| ID | Route | Story | Milestone | Responsibility |
|---|---|---|---|---|
| 1 | Explore | E1-S09, E1-S29 | M1 | Native |
| 2 | Categories | E4-S02 | M4 | Native pinned directory; the feed continuation is gated on E4-S11 |
| 3 | Category feed | E4-S02 | M4 | Native, gated on E4-S11 |
| 4 | Tags | E4-S03 | M4 | Native, gated on E4-S12 |
| 5 | Search | E4-S01, E1-S29 | M4 | Native, gated on E4-S10 |
| 6 | Advanced filters | E4-S01 | M4 | Native, gated on E4-S10 |
| 7 | No results | E4-S04 | M4 | Native |
| 8 | Story details | E1-S10 | M1 | Native; the feedback entry launches the browser |
| 9 | Illustrated work | E1-S24, E6-S12 | M1, M6 | Native; fallback in M1, eligible attachment in M6 |
| 10 | Series | E4-S05 | M4 | Native, gated on E4-S13; the series cover is E6-S04, an entity not a route |
| 11 | Author | E4-S06 | M4 | Native; a site follow opens the browser |
| 12 | Reader | E1-S11 | M1 | Native |
| 13 | Reader settings | E1-S12 | M1 | Native |
| 14 | Contents | E1-S13 | M1 | Native |
| 15 | Bookmarks | E1-S14 | M1 | Native |
| 16 | Find in story | E1-S15 | M1 | Native |
| 17 | Library | E1-S16, E1-S29 | M1 | Native |
| 18 | Device lists | E1-S17 | M1 | Native |
| 19 | Save destination | E1-S18, E5-S10 | M1, M5 | Native sheet; the public option launches the browser |
| 20 | History | E1-S19 | M1 | Native |
| 21 | Downloads | E1-S20, E3-S04 | M1, M3 | Native |
| 22 | Offline | E1-S21 | M1 | Native |
| 23 | Poetry | E6-S01 | M6 | Native |
| 24 | Audio | E6-S02 | M6 | Native, gated on E6-S10 |
| 25 | Awards | E4-S07 | M4 | Native; participation opens the browser |
| 26 | Feedback | E4-S08 | M4 | Native read; votes, comments and reports open the browser |
| 27 | App appearance | E1-S22 | M1 | Native |
| 28 | Privacy and storage | E1-S23 | M1 | Native |
| 29 | Account | E2-S01, E1-S29 | M2 | Native directory; every destination opens the browser |
| 30 | Sign in | E2-S02 | M2 | Native entry; the official origin owns credentials |
| 31 | Member activity | E5-S02 | M5 | Native directory; destinations open the browser |
| 32 | Member lists | E5-S03 | M5 | Native directory; list visibility belongs to the site |
| 33 | Author workspace | E5-S04 | M5 | Native directory; authoring opens the browser |
| 34 | Manage works | E5-S05 | M5 | Native directory; submissions are confirmed on the site |
| 35 | Member settings | E5-S06 | M5 | Native directory; profile edits and logout happen on the site |
| 36 | Verification required | E2-S05 | M2 | Native; the browser shows the real page |
| 37 | Browser return | E2-S06 | M2 | Native |
| 38 | Still restricted | E2-S07 | M2 | Native |
| 39 | Attached illustration | E6-S12 | M6 | Native; the fixture image is a synthetic stand-in |
| 40 | Official sign-in | none | n/a | Browser-owned example; reference only, never a native screen |
| 41 | Member control panel | none | n/a | Browser-owned example; reference only, never a native screen |

## Coverage table 2: every row of `ACCOUNT-COVERAGE.md`

16 rows. All verification uses the read-only member account; no write authorisation exists.

| Website surface | Android entry | Story | Verification method |
|---|---|---|---|
| Sign in / Sign Up | Account, Sign in or switch account | E2-S02, E2-S12, E5-S08 | Device launch plus the post-login flow check and live route validation that the official form and recovery load; no credential field in the app `[device][live]` |
| Control Panel | Account, Open member control panel | E2-S01, E2-S12, E5-S08 | Device launch to `https://www.literotica.com/my/` plus the post-login flow check and a recorded URL and evidence date `[device][live]` |
| My Home | Account, My Home | E5-S02, E5-S08 | Route validation with breadcrumb fallback `[live]` |
| Options | Account, Profile and options, My Options | E5-S06, E5-S08 | Route validation; no native edit `[live]` |
| Works / New Story | Account, Author workspace, Works or New work | E5-S04, E5-S05, E5-S08 | Route validation; submissions stay on the site and stay unverified `[live]` |
| My Favorites | Account, My Favorites and Lists, My Favorites | E5-S03, E5-S12 | Route validation; public visibility stated before the tap `[auto][live]` |
| Lists | Account, My Favorites and Lists | E5-S03, E5-S12 | Route validation; device lists proven independent `[auto][live]` |
| Following | Account, Following | E5-S02, E5-S12 | Route validation `[live]` |
| My Series | Account, Author workspace, My Series | E5-S04, E5-S12 | Route validation; series artwork belongs to the series `[live]` |
| Editors | Account, Author workspace, Editors | E5-S04, E5-S12 | Route validation `[live]` |
| Contests | Account, Author workspace, Contests; Explore, Awards | E5-S04, E4-S07, E5-S12 | Route validation plus the awards fixture `[auto][live]` |
| My Profile | Account, Profile and options, My Profile | E5-S06, E5-S13 | Route validation; public fields flagged before the handoff `[auto][live]` |
| Toy Store | Account, Profile and options, Toy Store | E5-S06, E5-S13 | External website; the browser owns the store session `[live]` |
| Help | Account, Profile and options, Help | E5-S06, E5-S13 | Route validation `[live]` |
| Logout | Account, Profile and options, Sign out of Literotica | E5-S06, E5-S09, E5-S13 | Device check that local downloads, lists, bookmarks and history survive `[device][auto]` |
| Other member interactions | Story details, Reader feedback; Account, community destinations | E1-S10, E4-S08, E5-S01, E5-S13 | Device launch plus the public feedback fixture; every write opens the site `[device][auto]` |

## Implementation status after the second build (8 December 2026)

The owner authorised an autonomous build to the first device test, then answered the open decisions and asked for the work to continue. Catch-up, readiness, the M0 host baseline and the M1 screen set are done on the host. The phone was never used. Evidence is in `docs/delivery/PROGRESS.md`; the device checklist is `docs/delivery/DEVICE-TEST-CHECKLIST.md`.

| Story | Status | Evidence |
|---|---|---|
| E0-S01 to E0-S04 | Done | Manifest verification, layout record, git, private remote with matching SHAs |
| E0-S05, E0-S15 | Done | JDK 21.0.13.1, Gradle 9.6.0 wrapper, SDK 36 and 37.2, Build Tools, platform-tools, NDK r30 |
| E0-S16 | Done with a deviation | `cargo-ndk` not installed; the NDK clang wrappers are used directly. UniFFI dropped for hand-written JNI (D-3) |
| E0-S06 to E0-S09 | Done | 30 host tests; debug and minified release APKs build; packaged `.so` has 0x4000 LOAD alignment |
| E0-S10, E0-S11 | Not started | The build is offline only, by owner instruction |
| E0-S12 | Not started | No CI workflow yet |
| E0-S13, E0-S14, E0-S17 | Not started | The phone was not used in this phase |
| E1-S01 | Done, owner review pending | 28,955 characters, 57 paragraphs, four chapters, non-erotic, authors from the baseline |
| E1-S02, E1-S05, E1-S06, E1-S07, E1-S08, E1-S09, E1-S22, E1-S29 | Done on the host | Cover vectors 6 of 6; storage, blocks and anchors tested; theme unit tests 4 of 4 |
| E1-S03 | Partial | Renderer and derived outline exist and pass contrast tests; no comparison with a render |
| E1-S10 | Partial | Story details, Read and Save exist; the browser launch, Share, rating, series and feedback rows are omitted because seeded works have no site identity |
| E1-S11 | Done on the host | Reader with kicker, chapter title, tap-to-mark, bookmark, restore, progress line and reading appearance |
| E1-S12 | Done on the host, owner sign-off pending | Four palette chips, text size, line spacing and margins, with a live preview; the three named palettes are derived, not from the baseline |
| E1-S13 | Done on the host | Contents with chapter numbers, status, percentage and a working chapter jump |
| E1-S14 | Done on the host | Bookmarks tab with quote blocks, note editing, delete confirmation and "Bookmark current position" |
| E1-S15 | Done on the host | Find in story with debounce, emphasised matches, next match and the three states |
| E1-S16 | Partial | Library shelves exist and reach Reading lists, Downloads, Offline library, history and privacy; there is no audio shelf |
| E1-S17 | Done on the host | Reading lists with create, rename, reorder, delete, add and remove, and a duplicate add refused |
| E1-S18 | Partial | The "Save this work" screen names both destinations and never enables a public action for a seeded work; adding to a local list from that screen is not wired |
| E1-S19 | Done on the host | Reading history with day groups, local search, per-row progress and a clear-history confirmation |
| E1-S20 | Done on the host | Downloads lists every work with stored text, with a real size line and no fake progress |
| E1-S21 | Done on the host | Offline library with device-only search, content-type chips and the three states |
| E1-S23 | Done on the host | Privacy and storage with real counts, size and the no-credentials copy |
| E1-S24 | Done on the host | Illustrated fallback with the reserved frame, the callout and the image preference; 4 host tests pass |
| E0-S13 | Done on the device | Debug and release APKs install; cold start 1299 ms debug, 287 ms release; the native library loads and creates the database; R8 keeps the bridge |
| E1-S25, E1-S30 | Done on the device, comparison partly open | 32 paired captures at 784 x 1632; five routes compared in both themes and six in light; five routes and the remaining dark captures still need a comparison |
| E1-S26 | Mostly done on the device | Restore after a process kill and at 200 percent font is proven; rotation could not be forced on this phone |
| E1-S27 | Mostly done on the device | The offline read, mark, kill and restore path is proven; airplane mode was not toggled because the app requests no INTERNET permission and wireless adb would drop |
| E1-S28 | Partly done on the device | 200 percent captures and an accessibility dump on three routes; TalkBack itself was not run |
| E1-S04 | Not started | Needs a host render tool and a font decision |
| E2 to E6 | Not started | |

**Next dependency-ready stories: E0-S10 and E0-S11, the transport boundary**, which everything in M2 and M3 depends on. They are host stories and can be built against fixtures without a network. After them, E0-S12 (host CI) becomes ready. E1-S04 needs a host render tool and a font decision before it can start.

## Deferred items

| Item | Reason | Target |
|---|---|---|
| Native private-account sync | Requires an official authorization contract, scoped identity, revocation, account switching and partitioned caches; a separate decision | No milestone; owner decision |
| 16 KiB device verification | No 16 KiB target exists and the owner accepted the claim as unevidenced | Dropped; host ELF alignment remains |
| Member write-path QA | No write authorisation exists | Stays unverified in M5 |
| Emulator-based instrumented CI | No emulator is authorised | Revisit only if the phone cannot cover a check |
| Store submission, signing and publishing | Separate owner actions | After M6 |
| Tablet verification | No tablet work for now (owner decision) | Deferred, no target milestone |
| Play Store listing | Likely rejection under the sexual content policy (plan D-15) | Owner decision in E6-S16; F-Droid and sideload are the primary path |
| Series artwork management | Site-owned | Never native |
| Lower-tier performance device | The Poco X6 Pro is mid-range | E6-S08 scopes the claim to that device |

## First dependency-ready story

**E0-S01, canonical design folder and baseline manifest.** It has no dependencies and is the first step of the Catch-up phase.

- **Authorization:** the Catch-up prompt, not the Build prompt.
- **Demonstration:** after the move, a host script prints that all 82 indexed PNGs exist under `docs/design/screens/`, that the aggregate manifest hash is `3af1916941aa043bc1625f8b1710ee1addf27f61a39e163e31f0003ed67c1ce8`, and that the nine file hashes in plan section 2.5 match. The root no longer holds a moved file.

**First Build story: E0-S05, toolchain pins for the JDK and Gradle wrapper.** It depends only on owner approval.

- **Demonstration:** `javac -version` reports a JDK, `./gradlew --version` reports exactly the pinned Gradle version, and `rust-toolchain.toml` pins the installed Rust version. The resolved versions are recorded in PROGRESS.md.

## Order of prompts after this backlog

1. **Catch-up**, which executes E0-S01 to E0-S04 and creates the folder structure and the private remote that Readiness checks. The playbook's Catch-up prompt opens with "Implementation has already started", which is false for this greenfield tree, so use this adapted wording:

```text
Read LITEAPP-OPENCODE.md at the root of E:\tmp\literotica-app. This project has not started implementation; run Catch-up for a new project. Establish the canonical design folder and repository layout, write docs/delivery/REPO-LAYOUT.md, create the root README.md, the project-level AGENTS.md and docs/delivery/PROGRESS.md, initialise Git, and import the reviewed project into my private GitHub repository literotica-app. Verify private visibility, upstream, matching commit hashes and the required files on GitHub. Report findings and any unverified checks.
```

2. **Readiness (prompt 4)**, which then checks the UI baseline, folder structure and private GitHub sync, and names the first Build story. If Readiness runs before Catch-up, expect Blocked with E0-S01 to E0-S04 named.
3. **Build (prompt 5)** for E0-S05, then one story at a time.

## Open items that affect this backlog

1. The fixture prose for The Last Light blocks E1-S01 and therefore all of M1. The owner said they did not understand the request; the recommendation is that the agent authors short non-erotic prose for review (plan section 13.2, item 1).
2. The device is a Poco X6 Pro (arm64-v8a, Android 14, 120 Hz). Its page size and installed build are recorded in E0-S13.
3. Distribution is Play Store, F-Droid and sideload. The licence choice blocks E6-S15 and the Play policy decision blocks E6-S16.
4. No tablet work for now, so E6-S06 is deferred with no target milestone.
5. If the read-only member account is reader-only rather than an author account, the author-workspace destinations in E5-S04 and E5-S05 can be validated only as launch directories, not as reached authoring views.
6. Every live evidence task is blocked until an owner-approved capture path that is not challenged exists (plan section 13.3).

---

## 10. DeepSeek review: disposition

The child agent (`liteapp-deepseek`, session `ses_daa9fa1fcffeeEerUupr0ZcYYm`) reviewed the first draft and produced 58 findings. It read the draft before the three Library cycles were fixed, so finding 1 was already resolved when its report arrived.

| # | Area | Finding | Disposition | Action |
|---|---|---|---|---|
| 1 | Cycles | E1-S16 with S17, S19, S20 | Already fixed | The three cycles were removed before the report; the checker reports zero cycles. |
| 2 | Dependencies | E1-S04 render host trap | Accepted | E1-S04 is now a host regression golden against our own committed image; baseline parity moved to E1-S30; E1-S05 added to its dependencies. |
| 3 | Dependencies | E0-S11 quotes tests 12 and 15 | Accepted | Tests 12, 15 and 16 moved to E3-S03 and E1-S07; E0-S11 keeps 9, 10, 11, 13, 14. |
| 4 | Dependencies | E0-S13 depends on E0-S11 unnecessarily | Accepted | E0-S13 now depends on E0-S08 and E0-S09 only. |
| 5 | Dependencies | E2-S02 depends on E2-S04 | Accepted | E2-S02 now uses the minimal launch from E1-S10. |
| 6 | Journeys | Journey 4 public half missing | Accepted | New E5-S10. |
| 7 | Journeys | No app shell or navigation story | Accepted | New E1-S29, first in the E1 order. |
| 8 | Journeys | Journey 2 claimed complete in M1 | Accepted | Plan journey table corrected; E1-S05 gained a dialog, sheet and system-bar criterion. |
| 9 | Journeys | Journey 3b positive path missing | Accepted | New E6-S12 with positive criteria; E6-S03 narrowed to the predicate and no longer depends on the live task. |
| 10 | Journeys | Journey 1 search identity unowned | Accepted | E4-S01 gained a jacket identity criterion. |
| 11 | Journeys | Journey 5 live re-test and no-cached-copy path | Accepted | New E5-S11; E2-S07 gained the no-cached-copy criterion. |
| 12 | Journeys | Site-saved reading settings independence | Accepted | E1-S12 gained a no-site-write criterion. |
| 13 | Duplicates | E0-S11 against E3-S02 and E3-S03 | Accepted | E3-S02 and E3-S03 narrowed to the job and refresh layers and reference E0-S11. |
| 14 | Duplicates | E5-S01 against E5-S02 to E5-S06 | Accepted | E5-S01 now owns only the mechanism; each screen story owns its captures and deviation list. |
| 15 | Duplicates | E1-S05 against E1-S22 | Accepted | E1-S05 owns the store and the cold-start mirror; E1-S22 owns the selector only. |
| 16 | Duplicates | E1-S19 against E1-S23 | Accepted | E1-S23 owns the confirmation; E1-S19 invokes it. |
| 17 | Duplicates | E1-S18 against E5-S03 copy | Accepted | The public-visibility copy is one string resource owned by E1-S18 and reused by E5-S03, which keeps E1 free of any E2 dependency. |
| 18 | Duplicates | Continue card, cancellation restore, logout safety | Accepted | Single owners named in E1-S09, E2-S04 and E5-S06; the others verify. |
| 19 | Duplicates | E2-S01 rebuilt by E5-S01 | Accepted | E2-S01 consumes the E2-S03 registry from the start. |
| 20 | Orphans | Render paths break after E0-S01 | Accepted | Rule 1 in "How to read" and E0-S01 exclusions. |
| 21 | Orphans | Route 8 and route 10 mis-attributed | Accepted | Coverage table 1 corrected. |
| 22 | Orphans | Sign-in row has no live owner | Accepted | E5-S08 added to that row. |
| 23 | Orphans | Routes 2 and 3 over-gated | Accepted with modification | Route 2 is a pinned directory and is not gated on the feed capture; route 3 stays gated. |
| 24 | Orphans | Coverage otherwise correct | Confirmed | No action. |
| 25 | Size | E5-S08 too large | Accepted | Split into E5-S08, E5-S12 and E5-S13 by account row group. |
| 26 | Size | E0-S05 too large | Accepted | Split into E0-S05, E0-S15 and E0-S16. |
| 27 | Size | E6-S03 too large | Accepted | Split into E6-S03, E6-S12 and E6-S13. |
| 28 | Size | E3-S02 too large | Accepted | Split into E3-S02 and E3-S09. |
| 29 | Size | E6-S09 too large | Accepted | Split into E6-S09 and E6-S14. |
| 30 | Size | E5-S01, E4-S01, E1-S16, E2-S04 | Accepted as documented exceptions | Each names why it stays whole. |
| 31 | Evidence | E1-S04 class wrong | Accepted | Covered by finding 2. |
| 32 | Evidence | Fifteen M1 stories carry device criteria without E0-S13 | Accepted | Rule 2 in "How to read". |
| 33 | Evidence | E6-S08 needs a lower-tier device | Accepted | The owner's phone is the target, its tier is recorded, and the claim is scoped to it; added to open items. |
| 34 | Evidence | Live tasks marked Not started | Accepted, with one correction | All live tasks are now Blocked with the reason. The child's reading that only the owner can capture is rejected in part: the owner chose agent capture with per-capture approval, and the real constraint is the challenged path, not the actor. |
| 35 | Evidence | E0-S01 class | Accepted | Now host, with criterion 4 as doc. |
| 36 | Evidence | E2-S01 session criterion, E1-S01 threshold, E6-S07 observability | Accepted | Replaced with a string-resource assertion, a numeric threshold, and a Macrobenchmark plus `dumpsys` check. |
| 37 | Evidence | Plan CI still lists emulator instrumented tests | Accepted | Plan section 9 corrected. |
| 38 | Gates | G1.6 has no owner | Accepted | New E1-S30. |
| 39 | Gates | G2.6 missing for routes 29, 30, 38 | Accepted | Baseline-layout criteria added to E2-S01, E2-S02 and E2-S07. |
| 40 | Gates | G6.1 has no owner | Accepted | New E0-S17 owns the instrumented suite; the tablet item stays blocked in E6-S06. |
| 41 | Gates | G1.2 and E1-S08 disagree | Accepted | Plan G1.2 corrected; E1-S08 gained the long-unbroken-word case. |
| 42 | Gates | G2.5, G4.1 and ungated stories | Accepted | New E2-S11 and E4-S18; every story now names its gate where one exists. |
| 43 to 52 | Criteria | Untestable criteria and missing token roles | Accepted | Concrete replacements applied, and rule 3 in "How to read" covers token roles for every UI story. |
| 53 | First story | E0-S01 confirmed | Confirmed | No action. |
| 54 | First story | E0-S05 omits adb | Accepted | `adb` is in E0-S15 with an `adb version` criterion. |
| 55 | Prompt order | Readiness before Catch-up deadlocks | Accepted | Order is now Catch-up, Readiness, Build, with the consequence of running Readiness first stated. |
| 56 | Prompt order | README and AGENTS.md do not exist | Accepted | E0-S02 creates them. |
| 57 | Prompt order | PROGRESS.md has no creator | Accepted | E0-S02 creates it. |
| 58 | Prompt order | Catch-up prompt assumes implementation started | Accepted | Adapted Catch-up wording supplied. |

The child opened no PNG and no PDF page, ran no build, and did not recompute any hash. Its coverage confirmation matches my own check: 41 routes and 16 account rows are mapped, and no story claims routes 40 or 41.
