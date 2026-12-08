# litapp implementation plan

Status: reconciled, with the owner's answers to nine of the ten open decisions recorded (Rev 3). Planning only. No code, scaffolding, package installation, build configuration or repository change has been written.
Date: 8 December 2026. Author: MiniMax M4 (orchestrator). Critique and focused review: `liteapp-deepseek` (ollama-cloud DeepSeek V4.1 Flash, variant max).

This document implements the Plan phase of `LITEAPP-OPENCODE.md` and the reconciliation in Prompt 2A. It replaces the "implement milestone 1 now" instruction in `START-HERE.md`, as that playbook requires.

## Revision history

| Revision | Date | Change | Delegation record |
|---|---|---|---|
| Rev 1 | 8 Dec 2026 | Initial plan from Prompt 2: evidence inventory, architecture, 12 decisions, milestones M0 to M6, 7 spikes, test strategy, pins, risks, 21 DeepSeek findings with dispositions. | `liteapp-deepseek`, session `ses_daac76c3bffebdjUMBWisKd1Iw`, ollama-cloud/deepseek-v4.1-flash variant max, outcome succeeded. |
| Rev 2 | 8 Dec 2026 | Reconciliation from Prompt 2A: owner's working decisions applied, milestone dependency gates refined, Kotlin and Rust boundary contract added, canonical UI baseline recorded, GitHub and CI recorded as proposed, decision table for the seven owner questions. | `liteapp-deepseek`, session `ses_daab40433ffe9OVqVmtWnawV7I`, focused review of the changed dependencies and the transport boundary: 19 findings, all dispositioned in section 12.2. |
| Rev 3 | 8 Dec 2026 | Owner's answers to nine of the ten open decisions recorded: phone available, agent captures with per-capture approval, private `ravibaskaran/literotica-app` confirmed, project path kept, browser-first fallback chosen, read-only member account, owner-supplied fixture prose, 16 KiB claim accepted as unevidenced, distribution undecided. | Owner decision record, no delegation. |

IDs are stable across revisions: decisions D-1 to D-14, spikes S1 to S8, milestones M0 to M6, findings F1 to F21 (first critique) and R1 to R19 (focused review).

---

## 1. Product outcome

litapp is an unofficial Android reader for the Literotica catalogue. The owner gets, in this order:

1. **A working offline reader.** A guest opens a seeded fictional story from Explore, reads it, bookmarks a passage, the process dies, and in airplane mode the same paragraph and offset come back from Library.
2. **Recognisable covers with no image service.** Every work has a deterministic typeset jacket derived from a stable key. Illustrated works may show an eligible attachment from that same work, with the jacket as the fallback.
3. **A public catalogue reader.** Search, categories, tags, filters, authors, series, awards and public feedback, each behind its own verified response contract, with distinct states for unavailable markup, no results, denied access and a confirmed challenge.
4. **Membership through the real website.** A native Account directory opens official Literotica pages in the browser that holds the site session. Credentials, account changes, votes, comments and submissions stay on the site. The app never claims to know who is signed in.
5. **Formats and resilience.** Audio, illustrated attachments, durable resumable downloads, large-text and tablet layouts, and measured performance on a physical device.

The five journeys in `INTENT.md` are the acceptance spine, split by where each half can be demonstrated:

| Journey | First usable version | Completed in |
|---|---|---|
| 1 · Identity and jacket | Explore, details, history and offline library for seeded works | M4, when search exists |
| 2 · Theme | M1 routes, cold start, System-mode device change | M2 for Account, M4 for Search |
| 3a · Illustrated, offline text with jacket fallback and reserved dimensions | M1 | M1 |
| 3b · Illustrated, eligible saved attachment | M6 | M6 |
| 4 · Save destination naming ownership | Device half in M1 | Public half in M5, with a real work and a consenting member |
| 5 · Manual verification | M2 | M5, with live routes |

**If live capture never succeeds.** The catalogue becomes browser-first (D-13). The stories that would be dropped are E4-S01 to E4-S09 and E3-S01's live half, and the journey steps that become browser-only are search, categories, tags, series, author, awards and public feedback. Journey 1's search step and journey 2's search step would then be demonstrated only through the browser. That reduced journey needs owner sign-off before it is accepted.

---

## 2. Evidence inventory

### 2.1 What exists in the project

| Item | Path | Notes |
|---|---|---|
| Product intent | `INTENT.md` | Five journeys, scope, product decisions. |
| Architecture | `ARCHITECTURE.md` | Boundaries, cover recipe, persistence, account contract, verification, performance, acceptance cases. |
| UI goals | `UI-GOALS.md` | Cover typography, theming contract, mobile patterns, review priorities. |
| Member coverage | `ACCOUNT-COVERAGE.md` | 16 website surfaces mapped to Android entries and delivery evidence. |
| Handoff entry | `START-HERE.md` | Four delivery stages, superseded on process by the playbook. |
| Playbook | `LITEAPP-OPENCODE.md` | Phase rules for this project, updated with Prompt 2A. |
| Route index | `exports/screen-index.json` | 41 routes, each with a light and dark PNG in `files`. |
| Cover vectors | `exports/cover-vectors.json` | Six key, title, palette, pattern, phase vectors. |
| Design tokens | `exports/design-tokens.json` | Native light and dark roles, six cover palettes, motifs `slowWave`, `foldedContours`, `closeWave`, 392 x 816 dp viewport. |
| Renders | `screens/*.png` | 82 PNGs at 2x (784 x 1632). All 82 indexed files exist; none missing. |
| Reference deck | `UI-Reference.pdf` | 683 KB, text layer extractable. |
| Agent wiring | `.opencode/agents/liteapp-deepseek.md`, `opencode.json` | Created in Setup. |
| Planning | `docs/delivery/IMPLEMENTATION-PLAN.md` | This document. |

There is **no application code, no Gradle or Cargo manifest, no Gradle wrapper, no test, no fixture prose and no git repository**.

### 2.2 What I inspected directly

- All six Markdown sources and all three export JSON files, read in full.
- Renders viewed: `01-explore-light`, `12-reader-dark`, `17-library-dark`, `19-save-destination-light`, `21-downloads-light`, `29-account-light`, `36-verification-required-light`, `39-attached-illustration-light`.
- Two enlarged crops of the Explore jackets (`01-explore-light`, The Last Light and The Inland Line) to inspect the motif band.
- `UI-Reference.pdf` text layer extracted to a temporary file (90,216 characters) and searched. It contains the route labels, the chapter titles for The Last Light (01 The ferry road, 02 The keeper's window, 03 A turn of the wheel) and the visible reader prose.
- **Coverage of the M1 and M2 route set:** 7 of 42 files inspected, 35 pending, and no route has both themes inspected yet (section 3.6).
- **Not inspected:** the PDF as rendered pages, and the other 74 PNGs. Route-by-route comparison is deferred to the stories that touch those routes.

### 2.3 What I verified by running commands

| Check | Result |
|---|---|
| Cover hash recipe recomputed in Python against all six vectors | 6 of 6 match exactly (for example `work:21` gives palette 0, motif 0, phase 159). |
| Motif stroke visibility computed from the `ARCHITECTURE.md` constants, clip 0.71 to 1.0 | Per-column visible strokes: `slowWave` 8 to 9, `closeWave` 7 to 9, `foldedContours` 4 to 9. Strokes 12 and 13 never enter the clip in any motif. |
| Cover palette contrast against native backgrounds | Palette 4 paper `#D5BD88` on light background is 1.71:1. Every paper on the dark background is between 1.33:1 and 2.51:1. Motif ink on paper is 3.18:1 at worst (palette 4). |
| Indexed renders present | 82 of 82 files listed in `screen-index.json` exist. |
| Live site reachability from this machine | `https://www.literotica.com/`, `/my/` and `https://search.literotica.com/` all return HTTP 403 with `Cf-Mitigated: challenge` and `Server: cloudflare`. |
| Toolchain presence (before the build) | Temurin JRE 25 only (no `javac`), no Gradle, no Android SDK, no NDK, no `adb`, no `sdkmanager`, no Android Studio, no AVD. |
| Toolchain installed during the build | Temurin JDK 21.0.13.1+2, Gradle 9.6.0 with a committed wrapper, Android platform 36 and 37.2, Build Tools 36.0.0 and 37.0.0, platform-tools 37.0.3, NDK 30.0.16248370, and the `aarch64-linux-android` Rust target. |
| Rust | rustc and cargo 1.99.1, rustup 1.29.3. `aarch64-linux-android` added; `x86_64-linux-android` not added, because no emulator is authorised. |
| Other tools | Node 26.12.1, git 2.56.1, Python 3.15.2, ImageMagick, poppler (`pdftotext`), sqlite CLI, GitHub CLI 2.106.1. |
| GitHub account and target | `gh auth status` reports account `ravibaskaran`, active, scopes `gist`, `read:org`, `repo`, `workflow`. The private repository `ravibaskaran/literotica-app` was created and synced during Catch-up; local and remote HEAD match. |
| Virtualisation | Hyper-V present, firmware virtualisation enabled, so a WHPX emulator is plausible but unproven. No emulator is authorised. |
| Disk | 430 GB free on E, 560 GB on C. |
| First build | `cargo test` passes 27 tests. `.\gradlew.bat assembleDebug` produces a 15.98 MB arm64 APK with `liblitapp_ffi.so` and `assets/seed.json`. `.\gradlew.bat assembleRelease` produces a 4.38 MB minified, debug-signed APK. `.\gradlew.bat testDebugUnitTest` passes 4 of 4 host unit tests. |

### 2.4 Genuine unknowns

1. **No public page contract can be captured from this machine.** Every Literotica request from here is a Cloudflare challenge. Adapter contracts, pagination, sort parameters and the illustrated-attachment rules are unverified.
2. **Device identified: Poco X6 Pro.** MediaTek Dimensity 8300-Ultra (ARMv9, 64-bit only), Android 14 at launch with HyperOS and up to three major OS updates, 8 or 12 GB RAM, 6.67 inch display at 1220 x 2712 and 120 Hz. The ABI is arm64-v8a only. The page size is unmeasured and expected to be 4096. The tier is mid-range, not lower-tier, so performance claims are scoped to this device. No emulator is authorised.
3. **No 16 KiB target, and the owner accepts that.** The owner has accepted that the 16 KiB device claim stays unevidenced. Host-side ELF alignment is still checked; the device check is dropped. The Poco X6 Pro is expected to report 4096 and cannot serve as the 16 KiB target.
4. **No JDK, SDK or NDK.** Resolved during the build: see section 9 and `docs/delivery/TOOLCHAIN.md`.
5. **No fixture prose.** Resolved: the agent authored original, non-erotic demo prose for The Last Light and the owner reviews the diff at handoff (D-11).
6. **UniFFI on Android from Windows.** Resolved by dropping it: the bridge is a hand-written JNI function over a JSON dispatcher (D-3).
7. **Cover band wording, constants and renders** disagree (section 5, D-9).
8. **Cover typeface is unnamed.** The baseline says no external font downloads are needed, so the platform serif is the presumed intent, but the renders use a specific serif that is not identified.
9. **Member routes** are documented by FAQ pages, not by a member session. Exact deep links, hash routes and per-member variation are unverified.
10. **Project path conflict.** The updated playbook refers to `E:\tmp\liteapp`. The actual project root is `E:\tmp\literotica-app`. No move is authorised by this phase, and the confirmed path is used throughout.

### 2.5 Canonical UI baseline record

The binding visual baseline is `UI-Reference.pdf`, the indexed light and dark PNGs under `screens/`, `UI-GOALS.md`, `exports/design-tokens.json` and `exports/cover-vectors.json`. The handoff carries no version marker, so file hashes are the revision record.

| File | Bytes | SHA-256 (first 16 hex) |
|---|---|---|
| `UI-Reference.pdf` | 683,414 | `EF4D7DB2379A41F5` |
| `exports/screen-index.json` | 11,738 | `D3B3C5275275018F` |
| `exports/design-tokens.json` | 1,454 | `36BD9FCB3F4555F5` |
| `exports/cover-vectors.json` | 699 | `B152E3BA86367DDB` |
| `INTENT.md` | 3,549 | `C5F8893CCAA678C5` |
| `ARCHITECTURE.md` | 11,430 | `C58416B070706603` |
| `UI-GOALS.md` | 7,409 | `9E12CC9B4F1CC68F` |
| `ACCOUNT-COVERAGE.md` | 7,262 | `DC4CAEFC68E8EDF0` |
| `START-HERE.md` | 2,958 | `AC7D426820C7A083` |
| All 82 indexed PNGs | not listed | aggregate `3af1916941aa043bc1625f8b1710ee1addf27f61a39e163e31f0003ed67c1ce8` |

Aggregate recipe: SHA-256 over the 82 lines `<sha256 of file>  <file name>`, sorted, joined with LF, no trailing newline. Location today: repository root, `exports/` and `screens/`. Target canonical path: `docs/design/` (section 3.2 and D-14).

---

## 3. Proposed architecture

### 3.1 Responsibility split (revised from the handoff)

| Layer | Owns |
|---|---|
| Kotlin and Jetpack Compose (`android/app`) | Navigation, UI semantics, System/Light/Dark and reader palettes, deterministic jacket drawing, image decoding, media playback, share and browser intents, DataStore preferences. |
| Kotlin ViewModels and bridge (`android/core-bridge`) | StateFlow route state, bounded paging, typed transport errors, request identity and generation, cancellation, OkHttp transport with no cookie store, response classification after headers, download job and staging orchestration, browser launch state and persisted return route. |
| Rust core through a narrow FFI (`crates/litapp-core`, `crates/litapp-ffi`) | Parsing of a bounded response record or app-owned staged part, canonical IDs, cover key and cover hash, SQLite and FTS5, revisions and blocks, atomic publication, prior-revision preservation, generation checks, windowed block reads, anchor resolution. |
| Installed browser, preferably a Custom Tab | Literotica login and recovery, site cookies, real manual verification, member-only data, every mutation. |

**Change from `ARCHITECTURE.md`, provisional:** ordinary public HTTP moves from Rust to Kotlin (decision D-2). Rust receives a response record or a staged part and returns records. This removes the TLS stack, system CA store handling, proxy and captive-portal behaviour from the cross-compiled library, keeps the shipped `.so` small, and makes network cancellation ordinary coroutine cancellation. Parsing, identity and storage stay in Rust, so adapters remain testable against sanitized fixture bytes. The change is validated by the scoped integration test in S8, not by Windows friction alone.

### 3.1a Kotlin and Rust boundary contract

**What Kotlin hands to Rust.** A response record, never bare bytes:

```
ResponseRecord { bytes, finalUrl, status, contentType, charset, generation }
StagedPart     { path, length, sha256, generation, downloadId, partIndex }
```

`finalUrl` is the URL after redirects, so Rust derives identity from the final URL and resolves relative links against it. `charset` lets Rust decode a non-UTF-8 page. `generation` is the request generation that produced the payload.

**Classification order.** Kotlin reads status and headers first. For any non-2xx response it does not read the body and makes no Rust call. It classifies there, including a confirmed challenge signalled by `Cf-Mitigated: challenge` (case-insensitive; also treat 503 with that header as a challenge). Only a 2xx response body is bounded and handed to Rust.

**Who owns what.**

| Concern | Owner |
|---|---|
| Transport, redirects, status and header classification, cancellation, request identity and generation | Kotlin |
| Cookie policy: `CookieJar.NO_COOKIES`, no persistence, no import API | Kotlin |
| Payload cap enforcement before the call, counted on decompressed bytes | Kotlin enforces, Rust defines the cap |
| Parsing, canonical IDs, cover key and hash, storage, FTS, publication, anchor resolution | Rust |
| Generation checks on parse, stage and publish | Rust |
| Staging directory containment, part length and hash verification | Rust |

**Payload and part rules.** The cap is a single number owned by Rust and enforced in Kotlin before the call, on decompressed bytes, so a chunked response with no `Content-Length` and a compression bomb are both bounded. A single-page parse passes bytes in the response record. A multi-part download passes a `StagedPart` that points at a file Kotlin wrote inside the app staging directory; Rust verifies that the path is inside staging, and that length and hash match, so parts are not copied twice through the bridge.

**Two error enums, one UI state.**

| Enum | Owner | Variants |
|---|---|---|
| `TransportError` | Kotlin | `ChallengeConfirmed`, `Restricted`, `NotFoundRemote`, `Unavailable`, `Offline`, `PayloadTooLarge` |
| `CoreError` | Rust | `NotFoundLocal`, `UnsupportedMarkup`, `StaleGeneration`, `StorageFailure`, `AnchorNotFound` |
| UI state | Kotlin | One exhaustive mapping; adding a variant must break compilation |

`Cancelled` is not an error. `ChallengeConfirmed`, `Restricted` and `Offline` can never originate in Rust, because Rust never sees the network. Local database failure and unknown markup are separate variants. `SQLITE_BUSY` during a concurrent read must not surface as a storage failure.

**Generations.** Every parse, stage and publish call carries a `generation`. Rust discards a payload whose generation is older than the current one, and refuses to publish when the staged parts span more than one generation. Publish order follows the source revision, not completion order, so an older fetch that finishes last cannot replace a newer revision.

**Interruption.** UniFFI calls are synchronous, so interruption is only possible between calls. The guarantee is: no partial revision is ever visible, a publish is one transaction, and a rollback leaves the previous complete revision and its FTS rows intact.

**Never crosses the boundary.** Credentials, cookies, challenge clearance, browser state, or any inference of signed-in identity. A browser return provides no native authentication and no clearance.

**Required boundary tests.** Eighteen tests are listed in section 8.

### 3.2 Repository layout: actual and proposed

**Actual today.** Handoff files at the repository root, `exports/`, `screens/`, `.opencode/`, `opencode.json`, `docs/delivery/`. No Gradle entry point, no Cargo workspace, no git repository.

**Proposed, following the playbook map.**

| Path | Contents |
|---|---|
| Repository root | Gradle entry point and wrapper, README, AGENTS.md, .gitignore, the playbook, root project configuration. |
| `android/app/` | Kotlin and Compose app, resources, unit and instrumented tests. |
| `android/core-bridge/` | UniFFI bindings integration and DTO mapping when introduced. |
| `android/baselineprofile/` | Baseline Profile module when introduced. |
| `Cargo.toml`, `Cargo.lock`, `crates/litapp-core/`, `crates/litapp-ffi/` | Rust workspace, core and FFI crates. |
| `docs/design/` | Canonical extracted handoff: the five Markdown specs, `UI-Reference.pdf`, `Preview.png`, `exports/` and all indexed `screens/`. |
| `docs/delivery/` | Plan, backlog, readiness report, repo layout and progress. |
| `fixtures/`, `tools/` | Shared sanitized fixtures and checked-in development scripts. |
| `.opencode/`, `.github/` | Project agents and repository automation. |

**Divergence and timing.** The handoff currently sits at the root rather than in `docs/design/`. Moving it, writing `docs/delivery/REPO-LAYOUT.md`, and adding the README and AGENTS.md pointers are Catch-up work and are not authorised in this phase. No empty placeholder directories are created now. Planned modules are documented here without being created.

### 3.3 Data flow

**Read a downloaded work.** Explore reads local works from Rust through `listWorks`. Story details calls `openWork(workId)`. Reader calls `openReader(workId)` for a manifest, then `readBlocks(revisionId, fromOrdinal, limit, byteBudget)` in windows of 32 blocks or 64 KiB, whichever comes first. The byte budget applies to whole blocks only, never truncating one, so a block larger than the budget is returned whole exactly once and offsets stay stable between calls.

**Restore a position.** A bookmark or reading position stores an anchor (D-4). On open, `locate(workId, anchor)` returns an ordinal, an offset and a resolution state. The reader scrolls to that block and offset, and the copy reflects the resolution state when it is not exact.

**Download and refresh.** Kotlin fetches parts, writes them into the app staging directory and hands Rust a `StagedPart`. Rust verifies and stages them. When all parts of one generation are staged, Rust publishes the new revision in one transaction and indexes text for FTS. If a refresh fails, the previous complete revision stays readable and the pending download keeps its checkpoint.

**Challenge.** Kotlin classifies after headers. On a confirmed challenge it ends the native request, pauses speculative requests for that destination, persists the validated target and the return anchor, and shows Verification required. Open browser to verify launches that exact HTTPS URL. Return proves nothing. Retry makes one ordinary request per explicit action.

### 3.4 FFI surface (narrow on purpose)

```
listWorks(collection, cursor, limit) -> WorkPage
openWork(workId) -> WorkSummary
openReader(workId) -> ReaderManifest
readBlocks(revisionId, fromOrdinal, limit, byteBudget) -> [Block]
locate(workId, anchor) -> AnchorResolution
saveAnchor(workId, anchor) / listAnchors(workId, cursor, limit) / deleteAnchor(anchorId)
stagePart(part: StagedPart) / publishRevision(downloadId, generation) / discardStaged(downloadId)
parseResponse(record: ResponseRecord) -> ParsedWork
searchLocal(query, scope, cursor, limit) -> SearchPage
coverKeyFor(sourceIdentity) -> CoverKey
```

Collections are queries, not tables: `listWorks` takes a collection name (library, history, downloads, local list, bookmarks) plus a cursor and a limit, so Kotlin's bounded paging has something to page against.

### 3.5 Cancellation

One model, one owner. Kotlin cancellation is the cancel: a coroutine is cancelled, OkHttp aborts the call, and no further `stagePart` or `parseResponse` calls are made. Rust never blocks on network. For long local work, Rust checks the caller's generation between chunks and stops when it changes. There is no cross-language token and no shared mutable cancellation object. Because calls are synchronous, interruption happens between calls; atomicity comes from transactions, not from pre-emption.

### 3.6 UI baseline and per-story evidence

**Binding baseline.** `UI-Reference.pdf`, the indexed light and dark PNGs, `UI-GOALS.md`, the token file and the cover vectors. Any intentional redesign needs owner sign-off before it becomes the baseline.

**Per story, before implementation.** Name the screen index ID, the specific light and dark PNGs, and the applicable token roles. Use the renders as the specification for layout, hierarchy, typography, navigation, component states and light and dark colours. Apply shared components across routes. Implement behaviour from the specs using live app state. Keep fictional text and decorative fixtures in samples or tests.

**Per story, as evidence.** Check at 392 x 816 dp where practical. Capture or inspect both themes for each changed route and compare side by side with the baseline. Record evidence paths and the comparison result. Include empty, restricted or offline states when the story changes them. Check window size, font scaling, accessibility and system insets.

**Capture spec for device day.** Emulator or device at 392 x 816 dp at 2x: `adb shell wm size 784x1632` and `adb shell wm density 320`. Airplane mode: `adb shell cmd connectivity airplane-mode enable`. Process termination: `adb shell am kill <package>` or `am force-stop`. Record the exact commands used in the story evidence.

**Differences.** Track each material difference with the affected route, the exact difference, the reason and the acceptance status. An adaptation that follows the design and accessibility specs can be documented in the story. A browser-owned sign-in, account page or verification prompt remains the live website; compare the app's launch, return and fallback screens against the renders.

**Review.** Ask DeepSeek to review implemented routes against the mapped PNGs when its provider supports image input. If neither agent can inspect the images or the Android screen, leave visual verification pending and name the exact render and app view for a person or a visual-capable reviewer. A text description alone cannot pass visual acceptance.

**Private GitHub verification (Catch-up or Sync, when authorised).** Report the repository URL, branch, upstream, local and remote commit SHAs, and confirm that the source, planning files, canonical PDF, token and vector files and every indexed PNG are present in the remote tree.

**Visual check list for M1 and M2.** 21 routes, 42 files. 7 files inspected so far, 35 pending, and no route has both themes inspected. Each story must add its own pair.

| Milestone | Route IDs | Notes |
|---|---|
| M1 | 1 Explore, 8 Story details, 9 Illustrated work (fallback only), 12 Reader, 13 Reader settings, 14 Contents, 15 Bookmarks, 16 Find in story, 17 Library, 18 Device lists, 19 Save destination (device half), 20 History, 21 Downloads (ready-offline state only), 22 Offline, 27 App appearance, 28 Privacy and storage | Route 9's eligible attachment and route 21's in-progress, paused and error states belong to M6 and M3. |
| M2 | 29 Account, 30 Sign in, 36 Verification required, 37 Browser return, 38 Still restricted | Routes 40 and 41 are browser-owned examples: reference only, never native screens. |

---

## 4. Milestones in dependency order

Scope and dependencies come first. No calendar estimates are given: the toolchain, device and site-contract unknowns dominate any date, and this phase forbids installing anything. Sizes are relative. Host checks and device checks are separate gates and get separate story IDs in the backlog. A milestone with an open device gate is **in progress, not acceptable**.

### M0 · Host build baseline (size M, prerequisite for everything)

**Scope.** Pin a compatible JDK, Gradle, AGP, SDK, Rust, NDK and UniFFI combination. Bootstrap Gradle once, generate the wrapper and commit it. Create the Compose app shell, the Rust workspace and the bridge. From a clean checkout, run the supported host checks, build the Android debug APK, and validate expected ABI packaging once the native library is introduced. Verify ELF alignment of every shipped `.so`. Add a bindings regeneration check.
**Artifacts.** `debug` with both `arm64-v8a` and `x86_64`, so the same APK installs on a phone and an emulator. A debug-signed `release` or `benchmark` variant for the R8 smoke test. Signing keys stay out of the repository. Record the exact `adb install` command per target.
**Device check, separate and possibly pending.** Install, launch, native-library loading, and the minified-release cold start.
**Tool installation.** Only through an approved M0 story under the Build prompt. The reported JRE does not establish a compatible build JDK; check the actual wrapper and project requirements before recommending installers.
**Dependencies.** Catch-up creates the repository and the first commit, so a clean checkout exists (D-12). Owner approval of the M0 story. No device is required for the host portion.
**Evidence gates.** Host: G0.1 clean-checkout host checks pass (Rust tests, clippy, fmt, Android lint, Kotlin unit tests). G0.2 debug APK builds with both ABIs. G0.3 ABI packaging validated. G0.4 ELF alignment is 0x4000 on arm64. G0.5 bindings regeneration check passes. Device: G0.6 install and launch. G0.7 native library loads in a minified release.
**Alternative outcomes.** If the native library cannot be cross-compiled on Windows, build it on Linux CI and document the constraint. If UniFFI bindings fail under R8, use a hand-written JNI surface (D-3). If no device is available, G0.6 and G0.7 stay open and M1 host work proceeds.
**Demo.** Host: `cargo test` and `./gradlew assembleDebug` from a clean checkout. Device: launch the shell and round-trip a string through Rust.

### M1 · Offline reader (size L)

**Scope.** Seeded library with original fictional text. Deterministic jackets with the six vectors as an automated test. System, Light and Dark across all native routes, applied before the first content frame. Explore, Story details, Reader, Reader settings, Contents, Bookmarks, Find in story, Library, Device lists, Save destination (device half), History, Downloads ready-offline state, Offline, App appearance, Privacy and storage. Anchor model with resolution states. FTS5 local search. Illustrated fallback with reserved image dimensions (journey 3a). 200% font scale and rotation reflow around the saved anchor. Local notes. Theme-aware jacket outline. A minimal `CustomTabsIntent` launch for the two controls that need the site (Story details feedback entry, Save destination public option), with no registry and no persisted return route; M2 adds both.
**Dependencies.** M0 host gates. Decisions D-1, D-4, D-5, D-7, D-8, D-9, D-11. **Owner-supplied prose for The Last Light** with stable paragraph IDs, known offsets and recorded expected anchors: M1 cannot start until it lands. The owner's phone for acceptance. A CI workflow for the automated portion.
**Evidence gates.** Host: G1.1 cover vectors pass. G1.2 anchor resolution unit tests pass for emoji, RTL, combining marks and a paragraph containing a long unbroken word; the empty-title case belongs to jacket rendering, not to the anchor. G1.3 block splitting is deterministic. G1.4 theme persistence and migrations pass. G1.5 FTS behaviour passes. G1.6 paired light and dark captures are compared with the baseline for every touched route. G1.7 the two site controls launch a Custom Tab or are visibly disabled with an explanation. Device: G1.8 Explore, The Last Light, bookmark a known paragraph and offset, terminate the process, relaunch in airplane mode, Library, restore the same paragraph and offset. G1.9 restore holds after reflow at 200% font and after rotation. G1.10 jacket identity is identical across themes while the outline may adapt.
**Status.** The owner's phone is the acceptance target. Until the phone is characterised and the prose lands, M1 is in progress, not acceptable; host tests proceed and G1.8 to G1.10 stay open.
**Demo.** Open The Last Light from Explore, read chapter 2, bookmark a passage, kill the app, switch to airplane mode, open Library, resume at the same sentence, then toggle Dark and 200% text and land on the same paragraph.
**Out of scope.** Any native network request, site adapters, the download queue, the full member directory, audio, the eligible illustrated attachment.

### M2 · Browser handoff and access states (size M)

**Scope.** Native Account screen with Sign in or switch account and Open member control panel. Destination registry with key, label, official origin, verified deep link or breadcrumb, and evidence date. Custom Tab launch with default-browser and no-handler fallbacks. Return route persisted before launch. Verification required, Browser return and Still restricted. One retry per explicit action with a persisted per-destination budget. Synthetic normal, generic denial and confirmed challenge cases, including the observed 403 with `Cf-Mitigated: challenge`.
**Dependencies.** M1. A device for the Custom Tab check.
**Evidence gates.** Host and instrumented with synthetic cases: G2.1 cancellation and exact position restore. G2.2 launch, rotate, force-stop, relaunch restores route and anchor. G2.3 the retry budget survives process death and resets only on a new target. G2.4 no success is inferred on return. G2.5 local data is untouched by every browser outcome. G2.6 paired render comparison for routes 29, 30, 36, 37, 38. Device and live, recorded separately: G2.7 a real Custom Tab on Android. G2.8 live-site verification results, kept distinct from fixture results.
**Status.** The owner's phone is the acceptance target for G2.7 and G2.8; until it is characterised, M2 is in progress, not acceptable.
**Demo.** From a restricted destination, tap Open browser to verify, cancel, return to the same screen and anchor, tap Retry, see Still restricted with the saved copy still openable.
**Out of scope.** Site adapters, the full member matrix, any account mutation.

### M3 · First real read and durable download (size M)

**Scope.** One public work adapter end to end: fetch, parse, canonical ID, cover key assignment, staging, atomic publish, FTS index, offline reopen. Durable download job with checkpoint, pause, resume, network constraints and last error surviving process death. Previous complete revision retained when a refresh fails. Downloads in-progress, paused and error states. Share and open-in-browser intents. Generation checks, stale-response rejection and interruption-before-publish tests.
**Named evidence task.** E3.1 capture and sanitise one approved public work response, recording endpoint, retrieval conditions, status and sanitized provenance.
**Dependencies.** M2. E3.1 before any live claim; the synthetic parser contract, checkpointing, recovery and storage proceed while E3.1 is blocked.
**Evidence gates.** Fixture-backed, part of milestone acceptance: G3.1 parser tests against sanitized fixtures, including malformed and unknown markup. G3.2 staging, publish and prior-revision retention tests. G3.3 stale-response rejection, mixed-generation refusal and interruption-before-publish tests. G3.4 interrupt a download, kill the process, resume, publish (device). G3.5 a failed refresh keeps the old revision readable (device). Live compatibility, **not** part of milestone acceptance: G3.6 the real public work parses, downloads and reopens against the captured response, owned by E3.1.
**Demo, fixture-backed.** Download the sanitized fixture work through the normal UI, kill mid-download, resume, read offline, then force a refresh failure and see the old revision stay available. The live demo is a separate E3.1 demonstration.
**Out of scope.** Catalogue breadth, audio, illustrated attachments.

### M4 · Public catalogue breadth (size L)

**Scope.** Search with scope and filters, categories, category feed with its own continuation, tags, series, author, awards, public feedback reading. Per-feature gates on verified contracts. Distinct UI for unavailable markup, no results, denied access and a confirmed challenge. Query, locale and sort bound to pagination. Stable list keys and scroll restore. **Fallback if live capture never succeeds:** the catalogue becomes browser-first, so discovery opens the official site in the browser and no native adapter ships for the unproven feature (D-13).
**Named evidence tasks.** E4.1 search, E4.2 category feed, E4.3 tags, E4.4 series, E4.5 author, E4.6 awards, E4.7 public feedback. One per live endpoint.
**Dependencies.** M3. Each feature's evidence task before that feature ships live.
**Evidence gates.** Fixture-backed, part of milestone acceptance: G4.1 fixture tests per adapter, including malformed markup. G4.2 continuation identity. G4.3 cancellation of an abandoned query cannot replace newer results. G4.4 the empty state appears only after a successful search. G4.5 a synthetic challenge fixture produces the verification route, not an empty state. Live compatibility, **not** part of milestone acceptance: G4.6 each feature's live claim, owned by its own evidence task.
**Demo, fixture-backed.** Search a synthetic term, page through fixture results, open a fixture series part, return with scroll position intact, then serve the challenge fixture and see the verification route.
**Out of scope.** Member-only data, mutations, audio.

### M5 · Member directory and device QA (size M)

**Scope.** Every `ACCOUNT-COVERAGE.md` row reachable through shared, data-driven Compose components and route configurations that preserve the distinct destinations and layouts in the supplied screens. Permanent Open member control panel entry with an accessible path. Breadcrumb text where only the label is verified. Copy that names destination and ownership before the tap. Route validation on the target Android browser with recorded URL, breadcrumb and evidence date. Consenting-member device QA across guest, existing session, expired session, second account, no browser handler, cancellation and site logout.
**Dependencies.** M4 for catalogue context. Directory route mapping and shared UI proceed independently of public response capture. A read-only member test account, with no write authorisation: mutation paths and author-workspace writes cannot be exercised and stay recorded as unverified.
**Evidence gates.** Host: G5.1 registry validation test (every entry has an origin, a label, and either a verified link or a breadcrumb). G5.2 per-screen paired render comparison for routes 29 to 35. G5.3 every account matrix row is linked to a route and to the official browser handoff. Device and live: G5.4 route validation results. G5.5 member QA record with no private data in fixtures or logs.
**Demo.** Open Account, walk the whole directory, land on the intended official page for each entry in the browser that holds the session, and return to the same native screen.
**Out of scope.** Native private-account sync, which stays a separate decision (D-6).

### M6 · Formats, scale and release (size L)

**Scope.** Audio with progress, seek, speed, sleep timer and system media controls. Illustrated attachments with full eligibility (same work, approved origin, allowed format, bounded decoded size, network preference, redirect recheck) and attribution (journey 3b). Series covers on the series entity. Poetry stanza handling. A generated 500-page fixture. Baseline Profile for cold start, downloaded work, scroll and bookmark restore. Physical measurement on the Poco X6 Pro. Release evidence for three distribution channels. No tablet work for now: the tablet story is deferred with no target milestone.
**Dependencies.** M5. The owner's phone. Each format adapter's own evidence task. The distribution decision D-15 and its licence and policy work. The 16 KiB device check is dropped by owner decision.
**Evidence gates.** Host: G6.1 instrumented tests for denied, missing and wrong-origin images, a long chapter, network loss, interrupted download and 200% text; the tablet item is dropped. Device: G6.2 cold start, time to first readable paragraph, p95 and p99 frame duration and missed deadlines on the Poco X6 Pro, whose 120 Hz display gives an 8.3 ms frame budget; the claim is scoped to that device because it is mid-range, not lower-tier. G6.3 install, upgrade and data preservation. Release: G6.4 clean-checkout build reproducibility, per-ABI packaging, known issues and a recovery procedure that preserves local reading data. 16 KiB: the owner accepts that the device claim stays unevidenced, so there is no G6.5; host-side ELF alignment (G0.4) remains the only 16 KiB evidence.
**Demo.** Play an audio work, open an illustrated work with and without an eligible attachment, scroll the 500-page fixture and read the measured frame data.
**Out of scope.** Signing, publishing and store submission, which remain separate owner actions.

### Reordering against the handoff

The handoff's four stages become six milestones plus a host build baseline. Changes and reasons:

- **A host build baseline comes first, with device checks split out.** Nothing can be built today (section 2.3), and a device is not needed to close the host portion.
- **The small Account and browser entry moves into the first usable version**, as the playbook requires, and gets its own milestone because it is the riskiest UX contract and needs no site adapter.
- **Illustrated fallback and 200% text move out of stage 4 into M1.** They are the same reflow and layout problems as the anchor, and journey 3a needs them.
- **Download checkpointing moves into M3**, the first milestone with a real download, instead of stage 4.
- **Audio, series covers, poetry, tablet and performance stay last**, because they need a second format or a physical device.
- **Correctness evidence and performance evidence are separated.** Performance claims wait for M6 and a physical device.
- **Live claims wait for named evidence tasks and are outside milestone acceptance.** Synthetic contracts, storage and recovery proceed while a live route is blocked.

---

## 5. Decisions

Each entry states the options, the recommendation, the status and what changes if the recommendation is wrong.

**D-1 · Identity and cover key.** A local work ID plus an immutable cover key. The six seeded works keep the exact keys in `exports/cover-vectors.json` (`work:21`, `work:6`, `work:60`, `work:3`, `work:73`, `work:55`) so the supplied vectors remain the acceptance test. Site-derived identities use a documented, disjoint namespace (`lit:<sourceId>`, or `url:<sha256 of canonical URL>` until an ID appears) that preserves existing data: no stored work ever has its key rewritten. A later discovered source ID is stored in its own column and never replaces the key.
*Status:* accepted as a working decision.
*Rejected alternative:* renaming seed keys to `seed:21`, which would break the supplied vectors.
*If wrong:* a key collision would give two different works the same jacket, which journey 1 forbids.

**D-2 · Transport ownership.** Kotlin (OkHttp) fetches, classifies after headers, cancels and enforces the payload cap; Rust parses, stores and publishes. Compared with `ARCHITECTURE.md`, which gives ordinary public HTTP to Rust, this moves TLS, system CA trust, proxy and captive-portal behaviour out of the cross-compiled library and makes network cancellation coroutine-native. The client uses `CookieJar.NO_COOKIES` with no persistence and no import API, so the app never becomes a second session holder and never replays a clearance cookie.
*Status:* provisional, pending the scoped integration test (S8) and S1. Windows friction alone is not a reason to remove the Rust core.
*Required evidence:* a minimal Android native-library build and load, plus a fixture-backed transfer with bounded payloads, cancellation, typed errors, clean interruption, stale-response rejection and no-cookie behaviour, with targets and the pinned NDK checked.
*If blocked:* report the exact failure, the alternatives and the trade-off before any architecture change.
*If wrong:* if a shared Rust core must also serve iOS or desktop later, transport returns to Rust and M0 grows by the TLS and NDK work in S1.

**D-3 · Bridge technology.** A hand-written JNI surface: one static Kotlin method, `Native.call(String): String`, over a JSON dispatcher in the core. No UniFFI, no bindgen, no JNA.
*Status:* decided during the M0 build on 8 December 2026, replacing the S2 spike.
*Why:* the whole surface is a dozen storage and cover calls, so codegen buys nothing and adds a bindgen, a JNA reflective load path and an R8 keep-rule problem. The JNI symbol is protected by one R8 rule, and the minified release APK builds with it.
*Cost:* JSON marshalling on both sides, and the reply keys are a contract that the host test `api_flow.rs` pins.
*If wrong:* if the surface grows past about twenty methods, move to typed bindings; the dispatcher is the only place that changes.

**D-4 · Anchor model.** An anchor is `(revisionId, ordinal, hash of normalised paragraph text, utf16Offset, first 48 characters)`. Offsets are UTF-16 code units, which is what Compose text layout uses. Resolution returns one of `exact`, `moved`, `clamped`, `not_found`, and the reader copy reflects a non-exact result ("resumed near your bookmark"). Block splitting is deterministic per revision at sentence or grapheme boundaries and is persisted, so ordinals never depend on layout. List keys are block IDs, never indices.
*Status:* accepted and implemented; host tests pass, the device restore is E1-S26.
*If wrong:* if a real source proves that paragraph identity is unstable across fetches, the hash and leading-text fields carry the anchor and the ordinal becomes a hint.

**D-5 · Storage.** One Rust-owned SQLite database with WAL and FTS5, versioned forward-only migrations, plus a `reading_position` entity alongside bookmarks. Kotlin DataStore holds preferences only. No Room.
*Status:* accepted as a working decision.
*Alternative:* Kotlin and Room for storage, which would split transactions across the FFI boundary and duplicate the schema.
*If wrong:* if Rust is dropped, storage moves to Room and the anchor logic moves to Kotlin.

**D-6 · Authorization boundary.** Browser-only for credentials and every account mutation. The native directory uses shared, data-driven Compose components and route configurations that preserve the distinct destinations and layouts in the supplied screens, with every account task and route linked to its paired renders and to the official browser handoff, and an accessible path to the full site control panel. Hard rules, enforced by review and by a test: no WebView for `literotica.com`, no local credential form, no rendered private list or count, no invented sign-in state, no cookie store or import, no completion of a pending mutation on browser return. The retry budget is persisted per destination and resets only when the user changes the target.
*Status:* accepted as a working decision.
*If wrong:* native private-account sync would need an official authorization contract, scoped identity, revocation, account switching, partitioned caches and server-confirmed mutations. That is a separate project decision, not a story.

**D-7 · Theme application.** Read the theme override once, synchronously, in `Application.onCreate`, and set the window, splash and system bar colours from it before content. A DataStore flow alone is asynchronous and flashes on cold start, which journey 2 tests.
*Status:* accepted as a working decision.
*If wrong:* a blocking read that proves too slow can be replaced by a small synchronous mirror written alongside DataStore.

**D-8 · Jacket semantics, outline, contrast and typeface.** The jacket's drawn title is decorative for accessibility; the adjacent title plus one merged card description carries work, author and state, so TalkBack announces the work once. The jacket outline is derived per palette rather than taken from a fixed role, because no fixed role works: measured against the six papers, the light `divider` role gives 1.17 to 7.61:1 and fails on palette 4, the dark `divider` role gives 1.14 to 4.36:1 and fails on four of the six papers, and the light `accent` role ranges 1.09 to 3.91:1. The outline must reach at least 3:1 against its own paper and at least 1.5:1 against the app surface, and that is an automated test. Contrast for interactive focus and selected states is checked separately from the artwork. The jacket artwork is not brightened. Typeface: the baseline says no external font downloads are needed, so the platform serif is the presumed intent; the divergence from the render's typeface is documented, and a bundled OFL serif is an owner decision because it is a new dependency.
*Status:* accepted as a working decision; typeface divergence to be documented in M1.
*Measured:* palette 4 paper on the light background is 1.71:1; all papers on the dark background are 1.33:1 to 2.51:1.
*If wrong:* if the owner wants the jacket text announced, the card description must drop the title to avoid a double announcement.

**D-9 · Cover band.** The supplied PNGs govern visual density. The SHA-256 recipe, palette order, seed keys and all six vector outputs remain binding. The wording is corrected to say the band draws 14 paths before clipping, of which at most 12 can enter the clip. Visible strokes per column, computed from the constants with the clip at 0.71 to 1.0: `slowWave` 8 to 9, `closeWave` 7 to 9, `foldedContours` 4 to 9. The accepted geometry is compared per motif against a render that contains that motif, by geometry rather than by a stroke count. `UI-GOALS.md` line 11 ("a band of 14 fine geometric lines in the lower 29%") is recorded as superseded here; the handoff files stay intact.
*Status:* provisional, pending the S4 comparison.
*Evidence:* the stroke spacing of 0.033 over 13 gaps spans 0.429 of the height, which is larger than the 0.29 clip. Strokes 12 and 13 sit above y = 1.0 for every u and never appear. My crops of the Explore jackets for `work:21` (`slowWave`) and `work:6` (`closeWave`) show 8 to 9 lines, and the `closeWave` jacket shows about twice the undulations of the `slowWave` jacket, consistent with `motifIndex` being the motif index (2 for `closeWave`) rather than a wave-family index.
*Open ambiguity:* whether `motifIndex` in the wave formula is the motif index 0 to 2 or a wave-family index 0 to 1. The renders favour the motif index. S4 settles it.
*If the comparison differs:* the owner arbitrates between the renders and the constants before the baseline changes.

**D-10 · Platform scope.** minSdk 26. The only device ABI is `arm64-v8a`: the Dimensity 8300-Ultra has no 32-bit support, so `armeabi-v7a` is out of scope. `x86_64` is added only if an emulator is ever authorised. targetSdk 36, which is what Google Play requires. compileSdk 37 with minor version 2, because the Compose 1.13 libraries require compiling against API 37.1 or later. 16 KiB page support is verified on the host: every LOAD segment of the packaged `liblitapp_ffi.so` has alignment `0x4000`.
*Status:* implemented and building.
*Evidence:* the debug APK reports minSdk 26, targetSdk 36, compileSdk 37 and native code `arm64-v8a`.
*If wrong:* a lower minSdk widens device coverage but adds desugaring and older-platform testing.

**D-11 · Fixture prose.** The agent authors short, clearly fictional, non-erotic prose for The Last Light, matching its NON-EROTIC label in the baseline renders, with stable paragraph IDs, known offsets, enough text to reflow and scroll, recorded expected anchors, and a visible synthetic label. The owner reviews the diff before it is used. The other five seeded works need metadata and jackets, not prose. A generated 500-page fixture is added in M6.
*Status:* implemented on 8 December 2026. The owner approved agent-authored prose for the local test build. The result is 28,955 characters over 57 paragraphs in four chapters, authored by the `liteapp-deepseek` child under a bounded brief and checked by the orchestrator. The fixture generator owns the IDs, offsets and expected anchors, because a reader cannot produce them. The prose is original, fictional and non-erotic, and the diff is shown at handoff.
*If wrong:* if the owner prefers to supply the text, the agent adds the IDs, offsets and anchors and reports the diff.

**D-12 · Repository, remote and CI.** Catch-up creates the repository and the first reviewed commit, so M0 has a clean checkout to build from. The private GitHub repository `ravibaskaran/literotica-app` is the intended remote; it does not exist yet and is created only under Catch-up or Sync authorisation. GitHub Actions is the proposed CI and its workflow is added by an approved story; it stays recorded as proposed until a workflow actually runs.
*Status:* recorded as proposed. Verified read-only on 8 December 2026: `gh` 2.106.1 is authenticated as `ravibaskaran` with `repo` and `workflow` scopes, and the repository does not exist.
*If wrong:* a different host or owner changes only the remote steps, not the plan.

**D-13 · Live response capture policy.** Real source-contract evidence is a dependency of the stories that ship live adapters. Use operator-approved, legitimately available public responses, or ask the site for supported access or samples if access stays challenged. The capture must be the raw response, not a rendered page: a HAR file, a "Copy as cURL" with headers, or a plain fetch from an unchallenged network, recording the status, `Content-Type` and any `Cf-Mitigated` header, with cookies stripped. A rendered browser DOM is evidence for display only, and a DOM-only capture is an explicit trigger for the browser-first fallback. Keep synthetic fixtures visibly labelled, and keep credentials, session cookies and clearance out of every file. Treat the observed 403 with `Cf-Mitigated: challenge` as an M2 test case, and complete real challenges manually on the website.
*Status:* policy accepted, with the owner decisions recorded. The agent performs each capture with the owner's approval for that capture, using a path that is not challenged. If capture never succeeds, or only ever yields a rendered DOM, the catalogue becomes browser-first: discovery opens the official site in the browser and no native adapter ships for the unproven feature.
*If wrong:* without approved evidence, M3 and M4 live claims stay blocked, and the milestones are accepted on fixture-backed gates only.

**D-15 · Distribution channels.** F-Droid and sideload are the shipping path. Play Store is deferred and not automated.
*Status:* owner decision, 8 December 2026.
*Owner's decision:* no automated Play Store submission is needed now; it can be done later. Play is therefore not a dependency of any story, and nothing in the product may depend on a Play-specific service.
*Licence:* dual licensed under MIT and Apache 2.0, at the user's option. `LICENSE-MIT` and `LICENSE-APACHE-2.0` are in the repository root and the Rust workspace declares `MIT OR Apache-2.0`.
*Play Store risk:* Google's Inappropriate Content policy states that apps must not contain or promote sexual content, including "content or services intended to be sexually gratifying", and that apps must not promote or facilitate such material. Its catalog exemption requires that titles with sexual content be a minor fraction of the overall catalog and not be actively promoted. Literotica's catalogue is predominantly adult fiction, so on the plain wording this app is unlikely to qualify for the exemption and a Play submission carries a real risk of rejection. Treat Play as at risk, do not build anything that depends on it, and keep F-Droid and sideload as the primary path.
*F-Droid requirements:* a public source repository with a FOSS licence file; FLOSS dependencies only; no Google Play Services, Firebase, Crashlytics or proprietary ad and tracking SDKs; a 100 percent FLOSS build toolchain; builds reproduced by F-Droid from source; and native features rather than a thin website wrapper, which this app satisfies with its Rust core and offline reading.
*Consequences:* the licence is in place; a dependency licence audit, a no-Play-Services check, vendored Rust dependencies and an F-Droid build recipe that covers the Rust and NDK steps are still outstanding (E6-S15).
*If wrong:* if Play rejects the app, nothing in the product changes; only the channel list does.

**D-16 · Post-login control panel flow.** The app never captures post-login state. The browser holds the session, and the app's job is to open the right page in the browser that holds it, then get out of the way.
*Verified on 8 December 2026, from the site's own FAQ and a hosted fetch of the public pages:*
- The member control panel is `https://www.literotica.com/my/`, described by the site as "the personalized home page of every registered member".
- Signed out, `/my/` renders the site's own "Login to Literotica" form, with username, password, password help, activation-code resend and sign-up. No app involvement is needed for that.
- The site's own links to member pages use a `returnTo` parameter on the login URL, for example `https://www.literotica.com/authenticate/login?returnTo=https%3A%2F%2Fwww.literotica.com%2Fmy%2F`.
- Member pages are client-side hash routes under the panel, for example `/my/#/lists`, `/my/#/lists/favorite-stories`, `/my/#/lists/read-later`, `/my/#/following` and `/my/#/works/new/story`.
- My Favorites is always public and cannot be deleted, which matches the registry copy.
- The site's chrome carries third-party links such as a webcams host. Those are never destinations and never attachments.

*Rules:* 1) Open the destination directly, never the login URL, so a member who is already signed in is not shown a login page. 2) The control panel entry opens the panel root `https://www.literotica.com/my/`. 3) A deep link is used only when it is one of the site's documented hash routes and E5-S08 has confirmed both the signed-in view and a sign-in round trip; otherwise the entry opens the panel root and shows the breadcrumb, for example "Control panel, Works, Pending". 4) Prefer the same browser profile across member actions: Custom Tabs resolve to the system default browser, so copy says "your default browser" and another browser is offered when the intent resolves. 5) Never read the page, the DOM, the cookies or the member name; never show a signed-in state; never treat a return as proof of anything. 6) With no session the site shows its own sign-in, and the same tab continues to the panel afterwards.
*Status:* accepted. The site's post-login redirect behaviour for a hash deep link is unverified and is an E5-S08 check.
*If wrong:* if a deep link does not survive a sign-in round trip, that entry falls back to the panel root plus breadcrumb.

**D-14 · Repository layout and canonical design folder.** Follow the playbook map in section 3.2: canonical handoff under `docs/design/`, delivery documents under `docs/delivery/`, a `docs/delivery/REPO-LAYOUT.md` record, and pointers in the root README and the effective project-level AGENTS.md. The extracted handoff is the version-controlled copy; a duplicate delivery ZIP may stay local. No empty placeholders are created, and existing build entry points, package names and manifests are preserved.
*Status:* deferred to Catch-up, which authorises layout documentation and file organisation.
*If wrong:* an equivalent existing location can serve as the canonical path, recorded in REPO-LAYOUT.md.

---

## 6. First demonstrable vertical slice

**The slice.** The seeded work The Last Light (`work:21`, palette 0, motif 0 = `slowWave`, phase 159) appears on Explore with its jacket. The reader opens chapter 2, scrolls, and bookmarks a passage. The process is terminated. Airplane mode is switched on. Library shows the work, and Resume reading lands on the same paragraph and the same offset. The jacket is identical in Explore, Story details and Library, in Light and Dark, while the outline may adapt.
**True prerequisites.**
1. Catch-up has created the repository, and M0 host gates are closed (G0.1 to G0.5).
2. Device gates G0.6 and G0.7 for the on-device acceptance.
3. Decisions D-1, D-4, D-5, D-7, D-8, D-9, D-11.
4. Owner-supplied fixture prose for The Last Light with stable paragraph IDs, known offsets and recorded expected anchors.
5. The six cover vectors as an automated test.

**Explicitly not prerequisites.** Network access, site adapters, FTS5 and Find in story, the download queue, the full member directory, audio, illustrated attachments, the private GitHub remote.

**Why this slice.** It is the owner's stated first journey, it contains the only genuinely subtle algorithm (the anchor), and it needs no unverifiable external contract.

---

## 7. Focused validation (spikes)

Each spike is small, has a pass condition, and names what changes if it fails. Spikes that touch runtime behaviour have a host half and a device half; the host half can close without a device.

| ID | Spike | Pass condition | If it fails |
|---|---|---|---|
| S1 | Rust cdylib to Android on Windows: a 30-line crate, cargo-ndk, arm64 and x86_64. Host half: build, package, ELF alignment. Device half: load in a minified release. | Host: both ABIs build and package, LOAD alignment is 0x4000 on arm64. Device: the library loads. | Build the native library on Linux CI and document the constraint, or fall back to a Kotlin-only core with owner agreement. |
| S2 | UniFFI and R8: generate bindings, minify, measure cold start, check whether JNA is still emitted. Host half: bindings generate reproducibly and the release assembles. Device half: the minified build runs with no reflective load failure. | Host: reproducible generation and a signed minified artifact. Device: it runs. | Hand-written JNI for the narrow surface (D-3). |
| S3 | Anchor on the JVM: emoji and RTL paragraph, 200% font, rotation, process kill. | Same paragraph and offset restored in every case, with a stated resolution state. | Change the stored unit or the identity fields before any schema exists. |
| S4 | Cover golden images: render one jacket per motif at one size, match the reference crop and scale, compare geometry. Render host and font must be named first (D-8). | Within a stated tolerance, with the PNGs governing density. | Apply the D-9 correction, settle `motifIndex`, and ask the owner to arbitrate renders versus constants. |
| S5 | Real read contract: capture three public works (prose, multipart, poem) under D-13, dump block structure, re-fetch and diff. | Blocks and paragraph identity are stable enough for D-4. | Anchor on text hash and leading text; treat ordinals as hints. **Blocked from this machine: every request returns a Cloudflare challenge.** |
| S6 | Custom Tab return: launch, rotate, force-stop, relaunch, assert route and anchor. Device only. | Route and anchor restored, no success inferred. | Persist the return route before launch (already the M2 design) and re-verify. |
| S7 | Device or emulator: is a phone available, and does WHPX work here. | A device installs the app, or an emulator boots and installs it. | Device gates stay open; the host build portion of M0 can still close. Owner input pending. |
| S8 | Kotlin/OkHttp to Rust transfer: fixture-backed, with the eighteen boundary tests in section 8. Host half: everything up to the FFI boundary. Device half: the on-device load and one real transfer. | Host: all boundary tests pass. Device: the transfer works on Android. | Report the exact failure, alternatives and trade-off before changing the architecture (D-2). |

Gating: S1, S2 and S8 host halves gate M0 host acceptance. S1, S2 and S8 device halves, with S7, gate the M0 device check. S3 and S4 gate M1. S6 gates M2. S5 gates M3 live compatibility.

---

## 8. Test and acceptance strategy

| Layer | What it proves | Runs where |
|---|---|---|
| Rust unit tests (`cargo test`) | Cover hash and vectors, anchor resolution, deterministic block splitting, parsers against sanitized fixtures, migrations, FTS behaviour, staging and atomic publish. | Host and CI, no device. |
| Kotlin unit tests | Theme resolution, ViewModel state and cancellation, destination registry validation, response classification, error mapping. | Host and CI. |
| Boundary tests | The eighteen tests below. | Host up to the FFI boundary; the on-device load is separate. |
| Golden images | One jacket per motif at one size, light and dark, on a named render host with a named font and a stated tolerance. | CI, once the render host exists. |
| Instrumented tests | The offline journey with process death, theme persistence, 200% text, rotation, save-destination semantics, retry budget, download interruption, browser return and cancellation. | Emulator or device. |
| Paired render comparison | Every changed route against its light and dark baseline PNG, with evidence paths. | Host captures plus device captures. |
| Manual device checks | Airplane mode, real Custom Tab, browser cancellation, no browser handler, TalkBack order, physical performance. | Physical device. |
| Member QA | Private routes, session states, list visibility, author workspace. | Consenting member, explicit approval for any write. |
| Live evidence tasks | One named task per live endpoint (E3.1, E4.1 to E4.7), each recording endpoint, retrieval conditions, status and sanitized provenance. | Operator-approved network. |

**Boundary tests (S8).**

1. `403` with `Cf-Mitigated: challenge` (case-insensitive, also 503 with it): zero body bytes read, `ChallengeConfirmed`, no Rust call, no `stagePart`, speculative requests for that destination paused, other destinations unaffected.
2. `403` without the header (also 401 and 451): `Restricted`, not `ChallengeConfirmed`, no CAPTCHA wording.
3. 404, 429 and 5xx: `NotFoundRemote` or `Unavailable`, no parse call, no retry beyond the explicit action.
4. 200 with unparseable content (challenge shell, unknown markup): `UnsupportedMarkup`, never an empty catalogue, a partial work summary or a storage failure.
5. Truncated body or connection reset mid-body: no parse, no publish, `Unavailable`.
6. Over-cap body, chunked, no `Content-Length`, gzipped: rejected after decompression with `PayloadTooLarge`, zero Rust calls, bounded memory.
7. Redirect chain: final URL, status, content type and charset forwarded; identity from the final URL; relative links resolve against it.
8. No cookies: `Set-Cookie` ignored, no `Cookie` header on the next request, no clearance import.
9. Stale response: a response from generation N arriving after N+1 was issued is discarded; UI and store keep N+1.
10. Cancel in flight: the OkHttp call is cancelled, zero stage or parse calls after cancel, no error state, no scheduled retry.
11. Cross-generation parts: publish refuses, the old revision stays readable, staged parts are kept for one generation or discarded, never mixed.
12. Kill before publish: `openReader` returns the old revision, FTS matches it, the checkpoint survives, resume publishes.
13. Kill during publish or an injected commit failure: no partial revision; visible text and FTS agree.
14. Concurrent publish: an older source revision finishing last cannot replace a newer one.
15. Oversized block: `readBlocks` returns a block larger than the byte budget whole and once; the next call advances; no empty page while blocks remain.
16. Read during publish: readers on revision N see N consistently; no `SQLITE_BUSY` surfaced as a storage failure.
17. Typed error table: every variant maps to exactly one UI state; `ChallengeConfirmed` and `Offline` are not producible by Rust; adding a variant breaks compilation.
18. Search and list paging: cursor plus limit is stable, and a cancelled query cannot replace newer results.

**Automatable acceptance cases** (from `ARCHITECTURE.md`): identical palette, motif and phase for one key across browse, details and downloads, after restart and across themes; renaming updates cover text only; duplicate titles keep independent identities; empty titles, emoji, mixed scripts, RTL, 200% font and a long unbroken word; ordinary work with an unrelated page image falls back to the jacket; failed decode, wrong origin, disabled images and offline cache miss keep a stable jacket; a completed download survives an interrupted refresh; migration preserves bookmarks and rebuilds searchable text; a cancelled query cannot replace newer results; a local Save never adds a site Favorite; site sign-out never deletes local downloads; Custom Tab dismissal never marks a web action complete; challenge, browser launch and cancel restores the anchor; challenge, browser return and retry stays restricted with exactly one request per explicit retry and no background escalation.

**Not automatable here:** live site contracts, private routes, a real challenge, member mutations, physical performance, accessibility on a real device, the 16 KiB device check.

**Data rules for tests.** No account information, cookies, private reading history or submission content in fixtures or logs. Fixtures are sanitized raw responses and are visibly labelled when synthetic. A rendered DOM fixture documents UI behaviour only.

---

## 9. Windows developer setup and reproducible pins

Installed and verified on 8 December 2026 during the M0 build baseline. The authoritative record is `docs/delivery/TOOLCHAIN.md`; this table is the plan's copy.

| Component | Pin | Note |
|---|---|---|
| JDK | Temurin 21.0.13.1+2 (LTS) | Installed under `%LOCALAPPDATA%\litapp-tools`. AGP 9.5 lists JDK 17 as minimum; the machine's JRE 25 is not used. |
| Gradle | 9.6.0 via the committed wrapper | The distribution had to be placed in the wrapper cache by hand, because a JVM cannot reach `services.gradle.org` from this machine. |
| Android Gradle Plugin | 9.5.3 | AGP 9 has built-in Kotlin, so no Kotlin Android plugin is applied. |
| Kotlin | 2.2.10, brought in at runtime by AGP 9.5 | Compose compiler plugin pinned to the same version. |
| Compose | BOM 2026.11.01 (Compose 1.13.x, Material 3 1.5.0) | Requires compileSdk 37.1 or later. |
| DataStore | not used yet | Preferences arrive with E1-S22's store, which currently uses SharedPreferences for the synchronous cold-start read. |
| compileSdk | 37, minor 2 | |
| targetSdk | 36 | Play requirement from 31 August 2026. |
| Build Tools | 36.0.0 and 37.0.0 | |
| NDK | 30.0.16248370 (r30) | Used directly through its clang wrappers; `cargo-ndk` is not installed and not needed. |
| Rust | 1.99.1 with `rust-toolchain.toml`, plus `aarch64-linux-android` | `x86_64-linux-android` is not installed, because no emulator is authorised. |
| Bridge | hand-written JNI over a JSON dispatcher (D-3) | No UniFFI, no bindgen, no JNA. |
| Rust crates | `rusqlite` 0.43.0 (bundled SQLite), `sha2` 0.11.3, `serde` and `serde_json` 1.x, `jni` 0.21.1 | |
| Device | Poco X6 Pro: arm64-v8a, Android 14 with HyperOS, 120 Hz | Mid-range tier. Page size to be measured with `getconf PAGE_SIZE`, expected 4096. No emulator is authorised. |
| 16 KiB target | None identified | Owner accepts the device claim as unevidenced; host ELF alignment is the evidence. |
| GitHub CLI | 2.106.1, authenticated as `ravibaskaran` | Private remote `ravibaskaran/literotica-app` created and synced. |

**Clean-build environment.** `local.properties` stays ignored; clean builds use `ANDROID_HOME` or `ANDROID_SDK_ROOT`. CI accepts licences with `yes | sdkmanager --licenses`. Record the exact `adb install` command per target in the story evidence.

**Windows notes.**
- The home directory path contains a space (`C:\Users\Ravi Baskaran`). Install the SDK and NDK under a space-free path, or verify in M0 that every tool tolerates it.
- Use absolute paths for node, npx and git in background services.
- `sqlite` CLI, ImageMagick and poppler are already available for inspection work.

**CI, proposed.** GitHub Actions on a Linux runner, added by an approved story after Catch-up creates the repository: `cargo test`, `cargo clippy`, `cargo fmt --check`, Android lint, Kotlin unit tests, `assembleDebug` and the release or benchmark variant, the ELF alignment check on every shipped `.so`, and a bindings regeneration check. Instrumented tests are a device-class check on the owner's phone, not a CI job, because no emulator is authorised. A Windows job is optional and covers only the developer path. CI stays recorded as proposed until a workflow actually runs.

---

## 10. Migrations, interruption recovery and release evidence

| Concern | Approach | First matters in |
|---|---|---|
| Schema migrations | Forward-only, versioned in Rust, applied in one transaction. Rebuild the FTS index once when migrating a populated library. Map existing bookmarks to the new revision through the anchor resolution states. | M1 (empty database), M3 (real revisions) |
| Interruption recovery | Stage parts, publish a complete revision in one transaction, keep the previous complete revision on failure, persist download state, checkpoint, constraints and last error across process death. | M3 |
| Stale responses and mixed generations | Reject a payload whose generation is older than the current one, and refuse to publish parts that span generations, before any staging or publish. | M3, M4 |
| Browser interruption | Persist destination key, validated target and return anchor before launch; clear on explicit cancel; never infer success on resume. | M2 |
| Process death | Reading position and bookmarks live in SQLite, not in memory. Return route lives on disk. | M1, M2 |
| Release evidence | Minified release cold start, ELF alignment, per-ABI packaging, install and upgrade on device, data preservation across upgrade, physical performance, known issues, recovery procedure that preserves local reading data. | M6 |
| 16 KiB evidence | Host-side ELF alignment only; the owner accepts that the device claim stays unevidenced. | M0 host gates, accepted limitation |

---

## 11. Risks

| Risk | Impact | Mitigation | Retired by |
|---|---|---|---|
| Rust to Android on Windows fails or is slow | Blocks the native core | S1 host half in M0, Linux CI alternative, documented fallback | M0 host gates, device check for the load |
| UniFFI Kotlin bindings break under R8, or JNA adds alignment risk | Release builds fail or crash at runtime | S2 with a debug-signed minified artifact, hand-written JNI fallback | M0 device check, not the host gates |
| Kotlin transport boundary proves harder than expected | Architecture change | S8 with an exact failure report before any change | M0 |
| No device or emulator | No device, airplane-mode or performance evidence | S7, owner input; host gates close without it | Every device gate |
| No 16 KiB target | The 16 KiB device claim cannot be evidenced | Owner accepts the claim as unevidenced; host-side ELF alignment (G0.4) is the only 16 KiB evidence | Accepted limitation |
| Site contracts cannot be captured from this machine (verified 403 challenge) | M3 and M4 live claims blocked | D-13 policy, named evidence tasks, fixture-backed acceptance in the meantime | E3.1 and E4.1 to E4.7 |
| Capture never succeeds | No native catalogue | Browser-first fallback: discovery opens the official site, no native adapter ships for the unproven feature | D-13, M4 |
| Cover band constants, wording and renders disagree | Jackets may not match the baseline | S4 per motif with a named render host and font, owner arbitration | M1 |
| Cover typeface unnamed | Title wrapping and density may differ from the renders | Platform serif with a documented divergence, or an approved OFL serif | M1 |
| Anchor drift when a revision changes | Journey 1 fails | D-4 resolution states, S3, S5 | M1, M3 |
| Fixture prose does not exist | M1 cannot start | Owner supplies the prose for The Last Light (D-11) | Owner delivery, before M1 |
| Member routes vary or are client-side | Directory entries land on the wrong page | Registry with breadcrumb fallback and evidence dates, device validation | M5 |
| Read-only member account only | Mutation paths and author-workspace writes cannot be exercised | Record those paths as unverified; no write authorisation requested | Accepted limitation, M5 |
| Cloudflare challenge persists after a browser solve | Native access stays restricted | Designed for: one retry per action, browser continuation, saved copy | M2 |
| Repository layout and private GitHub import are still pending | Clean-checkout and CI checks depend on them | Catch-up, authorised separately, before M0 | Catch-up |
| Release ABI set undecided | Release packaging | D-10 provisional, decided after device evidence | M6 |
| Distribution channels | Play Store, F-Droid and sideload | F-Droid needs a licence, FLOSS dependencies and a reproducible build recipe; Play carries a sexual-content policy risk (D-15) | D-15, E6-S11, E6-S15, E6-S16 |
| Tablet layout | No tablet work for now | Deferred with no target milestone | Owner decision |
| Play Store rejection | The app may never be listable on Play | Treat Play as at risk, keep F-Droid and sideload primary, depend on nothing Play-specific | Owner decision, then E6-S16 |
| Scope creep from bespoke account screens | Copy maintenance, implied native account UI | Shared data-driven components with per-screen acceptance | M5 |

---

## 12. DeepSeek critique: disposition

### 12.1 First delegation (Prompt 2 critique)

The child agent (`liteapp-deepseek`, session `ses_daac76c3bffebdjUMBWisKd1Iw`) produced 21 findings. I verified the ones that carry a factual claim.

| Finding | Disposition | Reason |
|---|---|---|
| F1 No toolchain milestone | Accepted | Confirmed independently: no JDK, Gradle, SDK, NDK or adb. M0 added, now split into host and device gates. |
| F2 Rust owns HTTP | Accepted as D-2 | Material change from the handoff, provisional and validated by S8. |
| F3 Unspecified release checks (JNA, R8, readelf, 16 KiB device) | Accepted | Now S1, S2 and M6 evidence. UniFFI docs confirm a JNA dependency section for Kotlin, and the changelog lists an experimental JNI bindgen. |
| F4 Per-ABI packaging and bindgen pinning | Accepted | D-10, section 9, bindings checked in with a regeneration check. |
| F5 Operation token has no owner | Accepted | Section 3.5 replaces it with coroutine cancellation plus a generation counter. |
| F6 Offset unit undefined | Accepted | D-4 stores UTF-16 code units. |
| F7 Semantic paragraph ID undefined, ordinal-based reads | Accepted with modification | D-4 adds text hash, leading text and resolution states. |
| F8 Block splitting depends on layout | Accepted | Splitting is deterministic per revision and persisted; keys are block IDs. |
| F9 No reading position entity, no locate call | Accepted | Added to D-5 and the FFI surface. |
| F10 Seed keys should be namespaced `seed:` | Rejected in part | Renaming would break the six supplied vectors. D-1 keeps `work:N` for seeds and uses a disjoint namespace for site-derived identities, preserving existing data. The instruction-only public option for seeded works is accepted. |
| F11 Seven bespoke directory screens | Accepted with modification | D-6 uses shared data-driven components and route configurations that preserve the distinct destinations and layouts, with per-screen acceptance. |
| F12 Return route must be written before launch | Accepted | M2 design. |
| F13 App cannot choose the browser holding the session | Accepted | Copy says "your default browser"; offer another browser when the intent resolves; never assume a warm tab. |
| F14 Retry budget has no reset rule | Accepted | D-6 persists it per destination. |
| F15 Cover geometry cannot show 14 lines in 29% | Accepted, arithmetic verified | D-9, now PNG-governed with per-motif counts. |
| F16 Cover key alias can change the jacket | Accepted | D-1 makes the key immutable and stores the source ID separately. |
| F17 Jacket contrast and double announcement | Accepted, contrast verified | D-8, with a theme-aware outline and separate contrast checks for interactive states. |
| F18 Theme flash on cold start | Accepted | D-7. |
| F19 Stage 4 is a dumping ground | Accepted | Reordered into M1, M3 and M6. |
| F20 Stage 1 performance evidence impossible here | Accepted | Correctness and performance evidence separated; performance moves to M6. |
| F21 START-HERE and playbook disagree | Accepted | The playbook governs; noted at the top. |

The child did not build, install, view renders or access the network, and asserted no version numbers. I supplied the toolchain and version facts in sections 2.3 and 9.

### 12.2 Second delegation (Prompt 2A focused review)

The child agent (`liteapp-deepseek`, session `ses_daab40433ffe9OVqVmtWnawV7I`) reviewed the six reconciliation changes and produced 19 findings. It read the Rev 1 file, because it started before the rewrite, so its findings target the six changes as briefed plus Rev 1 text. I re-checked findings 1, 2, 15 and 17 against the reconciled text: all four still applied.

| Finding | Disposition | Reason |
|---|---|---|
| R1 M3 and M4 still claim live evidence in acceptance and demos | Accepted | M3 and M4 now have fixture-backed gates inside acceptance and a separate live-compatibility gate outside it; demos are fixture-backed. |
| R2 M0 host split contradicts the S1, S2 and S7 gate lines | Accepted | Spikes now have host and device halves, gating is stated per half, section 6 and the risk table are corrected. |
| R3 M1 and M2 acceptance and CI depend on a device and a repository | Accepted | M1 and M2 are marked in progress, not acceptable, with named dependencies; the emulator command set is in section 3.6. |
| R4 S4 golden images have no render host and no font | Accepted | D-8 names the typeface decision, S4 requires a named render host, font and tolerance, and the vectors stay the deterministic test while the PNGs stay the visual one. |
| R5 The 16 KiB check has no target | Accepted | Recorded as an unknown and a risk; the owner then accepted that the device claim stays unevidenced, so the M6 device task is dropped and host-side ELF alignment is the only evidence. |
| R6 Classification before dispatch is ambiguous, and the bounded response omits metadata | Accepted | Section 3.1a defines a response record with final URL, status, content type, charset and generation, and classifies after headers with no body read for non-2xx. |
| R7 Stale-response rejection has no request identity, and downloads can mix revisions | Accepted | Every parse, stage and publish call carries a generation; publish refuses mixed generations; interruption is defined as between calls plus transaction rollback. |
| R8 The typed error enum mixes owners and conflates failures | Accepted | Two enums, `TransportError` and `CoreError`, with `UnsupportedMarkup`, `PayloadTooLarge`, `StaleGeneration` and `NotFoundLocal`; `Cancelled` is not an error. |
| R9 The bounded payload has no owner, number, decompression rule or part contract | Accepted | Rust owns the cap, Kotlin enforces it on decompressed bytes before the call, and parts are passed as a staged-part record with path, length, hash and generation. |
| R10 OkHttp cookie behaviour is unspecified | Accepted | D-2 and D-6 require `CookieJar.NO_COOKIES`, no persistence and no import API, with tests 8 in section 8. |
| R11 The FFI surface cannot list collections or page search | Accepted | `listWorks(collection, cursor, limit)` added, `searchLocal` takes a cursor, `listAnchors` is paged. |
| R12 The device check has no installable artifact | Accepted | `debug` carries both ABIs and a debug-signed release or benchmark variant exists for the R8 smoke test; signing keys stay out of the repository. |
| R13 A clean checkout needs a repository that Catch-up creates | Accepted | D-12 now puts the repository and first commit in Catch-up, with M0 building on that baseline. |
| R14 Wrapper bootstrap and clean-build environment are unstated | Accepted | Section 9 names the bootstrap, `ANDROID_HOME` or `ANDROID_SDK_ROOT`, and licence acceptance in CI. |
| R15 The M1 and M2 set is 20 routes and 40 files, 6 inspected, no route with both themes | Accepted, verified | 21 routes and 42 files once route 21's ready-offline state is counted; 7 inspected, 35 pending; capture spec and reviewer rule recorded. |
| R16 Journey 3 and journey 1 are claimed too early | Accepted | Section 1 splits journey 3 into 3a and 3b and states that journey 1 completes in M4. |
| R17 The 8 to 9 stroke wording is wrong for folded contours | Accepted, verified by computation | Per-motif counts recorded in D-9, with the extra fact that strokes 12 and 13 never enter the clip. |
| R18 M1's Story details and Save destination depend on the M2 browser entry | Accepted | M1 now includes a minimal `CustomTabsIntent` launch with no registry, and G1.7 covers it. |
| R19 D-11 authors prose for six works | Accepted | D-11 authors prose for The Last Light only; the other five are metadata and jackets. |

The child opened no PNG and no PDF page, ran no build, and did not verify the toolchain versions. Its aggregate PNG manifest hash differs from mine, so I recorded my own with the recipe in section 2.5.

---

## 13. Owner questions: working decisions and what stays open

### 13.1 Decision table for the seven questions

| Question | Working decision | Status | Rationale | Impact | Required evidence |
|---|---|---|---|---|---|
| Android device and emulator | A physical phone is available and is the test target. No emulator is authorised yet. | Owner decision | A device is unnecessary to close the host build portion of M0. | Device gates G0.6, G0.7, G1.8 to G1.10, G2.7, G3.4, G3.5, G5.4, G5.5 and the M6 device gates can now be planned; the phone's model, Android version, ABI and page size must be recorded at M0. | Device run logs and the recorded target. |
| Rust core and HTTP | Retain Rust and UniFFI. Validate Kotlin and OkHttp as the transport without treating Windows friction as a reason to remove Rust. | Provisional, pending S1 and S8 | Keeps parsing, identity, storage and FTS in one testable core; removes TLS from the native library. | M0 scope and the boundary contract in section 3.1a. | Minimal Android native-library build and load; the eighteen boundary tests; targets and pinned NDK checked. |
| Fixture prose | The owner supplies the prose for The Last Light, with stable paragraph IDs, known offsets and recorded expected anchors. | Owner decision; M1 is blocked until it lands | The handoff supplies visual examples and cover vectors, not a prose fixture. | M1 cannot start without it. | The supplied prose, plus the recorded anchors and a visible synthetic label. |
| Cover strokes and contrast | The supplied PNGs govern visual density. The recipe, palette order, seed keys and six vectors stay binding. Wording corrected to 14 paths before clipping. Theme-aware outline where the jacket blends. No brightening. | Provisional, pending S4 | A build can pass every vector test and still not match the renders. | Jacket implementation and golden-image tests. | Golden images per motif on a named render host with a named font and tolerance, compared by geometry after matching the reference crop and scale; boundary visibility checked with the supplied palettes; contrast for focus and selected states checked separately. |
| Member directory | Shared, data-driven Compose components and route configurations that preserve the distinct destinations and layouts in the supplied screens. | Accepted | Avoids copy drift and an implied native account UI while keeping every screen's acceptance checks. | M5 scope and per-screen evidence. | Every account task and route linked to its paired renders and the official browser handoff; an accessible path to the full control panel; per-screen acceptance results. |
| Public response capture | The agent performs each capture with the owner's approval for that capture, using a path that is not challenged, for example an owner-run browser save or another network. If capture never succeeds, the catalogue becomes browser-first. | Owner decision | Every request from this machine is challenged, so the approved method must avoid that path. | M3 and M4 live claims, which sit outside milestone acceptance; the fallback changes M4 scope. | Exact endpoint, retrieval conditions, status and sanitized provenance per evidence task; synthetic fixtures visibly labelled; no credentials, cookies or clearance in fixtures. |
| Platform, repository and CI | minSdk 26 provisionally, arm64-v8a for physical validation, x86_64 for emulator validation, debug carrying both. Private GitHub `ravibaskaran/literotica-app` confirmed and authorised for Catch-up or Sync; GitHub Actions as proposed CI. Project path stays `E:\tmp\literotica-app`. | Provisional for platform; remote confirmed; CI proposed | Matches the owner's account and the confirmed path. | M0 packaging, Catch-up and Sync. | SDK and ABI choices confirmed against the installed project, libraries and intended device; release ABIs chosen after evidence; CI recorded as proposed until a workflow runs; GitHub privacy and sync verified in Catch-up or Sync. |

### 13.2 What remains open

1. **Fixture prose for The Last Light.** The owner said they did not understand this item. It is the story text the seeded work needs, so the reader has something to read and the anchor tests have paragraphs to point at. Recommendation: the agent authors short, clearly fictional, non-erotic prose that matches the baseline's NON-EROTIC label for The Last Light, with stable paragraph IDs and known offsets, and the owner reviews the diff. This needs the owner's yes, because the earlier answer was that the owner supplies it.
2. **Live capture path.** The steps are in section 13.3.
3. **Play Store policy risk.** A submission is likely to be rejected under the sexual content policy (D-15). The owner decides whether to attempt Play at all or to treat F-Droid and sideload as the plan.
4. **Licence choice.** F-Droid requires a FOSS licence file. The owner picks, for example GPLv3 or Apache 2.0.
5. **Emulator.** Not authorised. Needed only if the phone cannot cover a check.
6. **Write authorisation for member QA.** Not granted. Mutation paths and author-workspace writes stay unverified.

Closed by the owner on 8 December 2026: device (Poco X6 Pro, arm64-v8a, Android 14, 120 Hz), live capture (the agent captures with per-capture approval, browser-first fallback), GitHub remote (private `ravibaskaran/literotica-app`), project path (keep `E:\tmp\literotica-app`), member account (read-only), fixture prose (the owner supplies it, now under discussion), 16 KiB (the claim is accepted as unevidenced), distribution (Play Store, F-Droid and sideload), tablet (none for now).

### 13.3 What needs to be done to get a live capture path

Every request from this machine returns HTTP 403 with `Cf-Mitigated: challenge`, so no public response can be captured here. One of these has to happen before any live evidence task can start:

1. **Owner-run browser save.** On the Poco X6 Pro or a computer whose browser is not challenged, open a public work page signed out, save the page as HTML, and hand over the file. The agent sanitises it and records provenance. No cookies, no account, no clearance.
2. **A different network.** Run the capture from a network that the site does not challenge, with the agent doing the capture after the owner approves that specific capture.
3. **Ask the site.** Request supported access or sample responses from Literotica. Slow, but it produces the cleanest evidence.
4. **Device-side capture through the app's own browser handoff.** Open the page in a Custom Tab on the phone, complete any check by hand, and save the page from that tab. The app itself never reads the page; this is the owner saving a file, not the app capturing data.
5. **A hosted fetch service.** On 8 December 2026 a hosted fetch service reached the site's public FAQ, login and panel-root pages while this machine was challenged. Whether it can reach a work page is unknown, and any capture through it still needs the owner's approval and recorded provenance.

Whichever path is used, each capture needs the endpoint, the retrieval conditions, the status and the sanitized provenance recorded, and nothing personal in the file.

---

## 14. Proposed first milestone and next prompt

**M0, the host build baseline**, gated by the S1, S2 and S8 host halves, with device gates G0.6 and G0.7 pending a device. It retires the largest unknown on this machine and makes every later claim possible.

**Blocked input.** M1 cannot start until the owner supplies the prose for The Last Light (D-11).

**Order.** Catch-up first, authorised separately: canonical design folder, `docs/delivery/REPO-LAYOUT.md`, README and AGENTS.md pointers, git initialisation and the private GitHub import. M0 then runs on that baseline and adds only build files.

**Next prompt (Backlog only).**

```text
Read LITEAPP-OPENCODE.md and the saved implementation plan. Run Backlog only using the reconciled plan. Turn it into dependency-ordered epics and testable vertical stories, cross-reference every route and member destination, and identify the first ready story. Keep host build, device validation and live-site evidence separate. Planning documents only.
```
