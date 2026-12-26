# Handoff: LitApp 0.4.7 (Listen hardening, native-first Account and lean QA candidate)

Latest candidate: 0.4.7 / versionCode 17 host-built signed APK, not installed; Poco was disconnected. See PROGRESS.md for candidate evidence; 0.4.6 and 0.4.5 evidence remains preserved below.

## Current 0.4.7 state

- Signed candidate: `.cache/release/litapp-0.4.7-arm64-v8a-signed.apk` (copy `litapp-arm64-v8a-signed.apk`), `4,562,751` bytes, SHA-256 `8198214EB4703107CA26738340BE1A8B4D48B56D1018F3F7FADC9ACA41F72245`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, packaged `liblitapp_ffi.so` `2,347,160` bytes SHA-256 `534AC4F90017966E16E998CC250CD1C43AF69B334223F7A917115D4F03C3B5E8`, versionCode 17 / versionName 0.4.7, arm64-v8a; aapt2, 16 KiB zipalign and apksigner OK; checksums `.cache/release/litapp-0.4.7-checksums.txt`; mapping `.cache/release/litapp-0.4.7-mapping.txt` / `.prt`.
- Host: Rust unchanged 103 passed / Clippy 0 / fmt 0; full offline Gradle chain BUILD SUCCESSFUL 4m 39s; JUnit 96 suites / 930 tests, 0 failures/errors/skipped; lint 0 errors / 25 warnings / 27 hints; unsigned release 4,544,584 bytes. FAST-01 narrow 169/930 tests (81.8% fewer) median wall 43.25s vs full 43.18s (no wall improvement; Gradle overhead).
- Review: independent QA round 1 PASS WITH FIXES; major/minor fixes applied; re-check PASS WITH FIXES with one minor retry-state issue fixed afterwards. LEAN-02 residual dead paths (`findSearchShiftsReadingAnchor`, `ReadingResumePolicy`/`buildReadingResumeModel`) await deletion approval/wiring; MX-05 four reads blocked on missing first-party evidence.
- Device/live: 0.4.7 NOT installed; Poco `KRTCNJXCR4JZ55OV` was disconnected. All 0.4.7 device/live and Listen/MX checks remain OPEN. Online/external narrative remains blocked by owner source-policy decision; neutral device material only. Latest partial device evidence is 0.4.5. DL-01 Blocked; REL-01 NO-GO.

## Historical 0.4.6 state (preserved)

## Original 0.4.5 handoff material (preserved)

Work in `E:\tmp\literotica-app` on `main`. Read `AGENTS.md` and its required files, [Progress](PROGRESS.md), [Readiness](READINESS.md), [Backlog](BACKLOG.md), [Tickets](TICKETS-0.4.4.md), [Implementation plan](IMPLEMENTATION-PLAN.md), [Native authentication evidence](NATIVE-INTEGRATION-EVIDENCE.md), [Toolchain](TOOLCHAIN.md), [UI-AUDIT-0.4.0.md](../design/UI-AUDIT-0.4.0.md), [UI-PROPOSAL-0.4.0.md](../design/UI-PROPOSAL-0.4.0.md), [ACCOUNT-COVERAGE.md](../design/ACCOUNT-COVERAGE.md) and [UI-BASELINE.md](../design/UI-BASELINE.md).

## Current 0.4.6 state

- Signed candidate: `.cache/release/litapp-0.4.6-arm64-v8a-signed.apk` (copy `litapp-arm64-v8a-signed.apk`), `4,546,367` bytes, SHA-256 `557793BE971AC24D06050180AE56977BFD25921A449E925B93B1F86BA517BB75`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, packaged `liblitapp_ffi.so` `2,347,160` bytes SHA-256 `534AC4F90017966E16E998CC250CD1C43AF69B334223F7A917115D4F03C3B5E8`, versionCode 16 / versionName 0.4.6, arm64-v8a; aapt2, 16 KiB zipalign and apksigner OK; checksums `.cache/release/litapp-0.4.6-checksums.txt`; mapping `.cache/release/litapp-0.4.6-mapping.txt` / seeds.
- Host: Rust unchanged 103 passed / Clippy 0 / fmt 0; full offline Gradle chain BUILD SUCCESSFUL 9m 9s; JUnit 91 suites / 872 tests (138 Listen), 0 failures/errors/skipped; lint 0 errors / 23 warnings / 29 hints; unsigned release 4,528,204 bytes.
- Review: independent round 1 FAIL (provider binding API misuse; service destroy state loss) fixed; re-review PASS with no Blocker/Major; minor cleanups applied and re-tested.
- Device/live: 0.4.6 NOT installed; Poco `KRTCNJXCR4JZ55OV` was disconnected at the approved install attempt. All 0.4.6 device/live and source-policy/provider-constraint checks remain OPEN. Latest partial device evidence is 0.4.5.
- Product limitation recorded: Android public TextToSpeech API does not expose the actually bound engine; narrative is constrained to the system default engine request and non-default engines are neutral-preview-only. Default source policy allows local Google narration and limits online/external narrative pending source permission evidence. DL-01 Blocked; REL-01 NO-GO.

## Historical 0.4.5 state (preserved)

- 0.4.5 / versionCode 15 signed testing candidate: `.cache/release/litapp-0.4.5-arm64-v8a-signed.apk`, `4,546,367` bytes, SHA-256 `0D87A440627FDD0B50A76A3307105476D743DC0647062CE663A9627F81190EA1`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, packaged `liblitapp_ffi.so` `2,347,160` bytes SHA-256 `534AC4F90017966E16E998CC250CD1C43AF69B334223F7A917115D4F03C3B5E8`, versionCode 15 / versionName 0.4.5, package `com.litapp`, arm64-v8a, 16 KiB zipaligned, apksigner v2/v3 verified; checksums `.cache/release/litapp-0.4.5-checksums.txt`; R8 mapping `.cache/release/litapp-0.4.5-mapping.txt` / `.prt`. Installed in place over 0.4.4 on Poco `KRTCNJXCR4JZ55OV` (installed digest matched; data preserved).
- 0.4.5 host evidence: Rust unchanged 103 tests / Clippy 0 / fmt exit 0; offline full Gradle chain (`testDebugUnitTest`, `lintDebug`, `assembleDebug`, `lintVitalRelease`, `minifyReleaseWithR8`, `assembleRelease`) BUILD SUCCESSFUL `6m 53s`; JUnit **88 suites / 832 tests**, 0 failures/errors/skipped; lint **0 errors / 23 warnings / 29 hints**; unsigned release 4,528,204 bytes (`+65,784` bytes vs 0.4.4 unsigned; host size only).
- 0.4.5 device evidence (partial): owner-entered SessionOnly sign-in, Activity Current/Archive, Favorites 5 / Read Later 18, sign-out to guest preserving Library (In progress 9), cold restart guest; Listen local-only mode on, Google online approvals revoked, local `en-AU-language` voice narrated a public New Stories story, Play/Pause/Resume/Stop worked, foreground `ListenPlaybackService` with generic private `LitApp narration` notification (Play/Stop, no title), Stop removed bar and service. Test note: an accidental tap temporarily accepted Google online consent for one public New Stories story before force-stop; no logs/audio/credentials retained; online narrative synthesis requires separate owner approval. External engines, neutral online preview, lock screen/headset, route loss, headphones-only, timers, focus interruption, failure injection and provider exhaustion remain OPEN.
- Prior 0.4.4 candidate: `.cache/release/litapp-0.4.4-arm64-v8a-signed.apk`, 4,480,831 bytes, SHA-256 `17814C356E3517976597D220BDF9F64123CFE5055C3234D83B48EEDEE64A6D55`, preserved untouched; host 85 suites / 734 tests, lint 0/21/29.
- Source/docs commit: `35f1a90e87d25f8f1c2d3442575fe85a7824c4b6`; GitHub `main` synced at `146073250b7b7d1bf2f8afe3bb1b2bcede5adb6f` (tree `a3bc77217d0031f0cd1edad543c4040cd8432845`, matching local 35f1a90 tree); pre-sync tip preserved on `backup/pre-sync-listen-35f1a90`. Prior baseline was `b5466a3`.
- Signed testing candidate: `.cache/release/litapp-0.4.4-arm64-v8a-signed.apk` (copy `.cache/release/litapp-arm64-v8a-signed.apk`), `4,480,831` bytes, SHA-256 `17814C356E3517976597D220BDF9F64123CFE5055C3234D83B48EEDEE64A6D55`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, versionCode 14 / versionName 0.4.4, package `com.litapp`, arm64-v8a, non-debuggable, 16 KiB zipaligned, apksigner v2/v3 verified. Packaged `liblitapp_ffi.so` 2,347,160 bytes, SHA-256 `534AC4F90017966E16E998CC250CD1C43AF69B334223F7A917115D4F03C3B5E8`.
- Host evidence: Rust 103 tests passed, Clippy 0 warnings, fmt exit 0; native library unchanged; offline Gradle full chain BUILD SUCCESSFUL `6m 41s`; JUnit 85 suites / 734 tests, 0 failures/errors/skipped; lint 0 errors / 21 warnings / 29 hints; unsigned release APK `4,462,420` bytes. R8 mapping and checksums at `.cache/release/litapp-0.4.4-*`.
- Device/live: NOT run for 0.4.4. The Poco `KRTCNJXCR4JZ55OV` was not connected during this pass. Signed 0.4.2 / 12 remains the installed, partially exercised build; the last live B pass was on 0.3.2. All 0.4.4/0.4.3 device/live acceptance is OPEN; DL-01 remains Blocked; REL-01 remains open.
- Prior candidates preserved untouched: 0.4.3 (`ED587D9E...D3B7`), 0.4.2 (`E00CC373...D701`), 0.4.1 (`DD7BE4F2...`), 0.4.0 (`B020E80A...`), 0.3.2 (`2B1EF25E...`), 0.3.1 (`ABD1E3DA...`), 0.3.0 (`BD4E9D5B...`), 0.2.4, 0.2.3 and the Phase 4 baseline.
- 0.4.4 exact artifact installed in place on Poco `KRTCNJXCR4JZ55OV` (versionCode 14, installed digest matched `17814C35...6D55`) for a partial T-07/T-10 pass: owner-entered native SessionOnly sign-in, Activity Current/Archive, Lists Favorite Stories 5 / Read Later 18, page-local Title A-Z sort, Reader open/return preserving sort, sign-out to guest with Library In progress 7 preserved, cold-restart guest. Backup/restore picker, single-page offline flows, RD-01/RD-02, website Back, negative account paths, re-login and Reader timing remain open.

## What changed in 0.4.5

- Added native Android `TextToSpeech` Listen mode (LS-01..LS-11): explicit Google Android TTS online/local consent (not Cloud TTS), installed-engine discovery, ordered per-language fallback preferences, one process-scoped playback controller with bounded sequential failover, foreground media playback service/MediaSession with neutral private metadata, audio focus, headphones-only fail-closed privacy gates, timers, Reader controls/highlighting/follow and Listening settings.
- New JVM tests: `ListenPolicyTest`, `ListenSegmenterTest`, `ListenPlaybackPolicyTest`. No Gradle/Cargo dependencies added; Rust unchanged (103 tests, Clippy 0).
- Independent LS-12 review rounds: one original Blocker and Majors fixed; one regression caught and fixed; final targeted re-check returned PASS with no remaining Blocker/Major. Device/live Listen acceptance remains OPEN for real external engines, lock screen/headset, route loss, headphones-only, timers, focus interruption, failure injection, provider exhaustion and full privacy/accessibility matrix.

## What changed in 0.4.4

- Library shelves: Continue reading and Reading queue remain canonical; extra shelves show only In progress, Saved not started and Completed (no duplicate Resume/Up next).
- Ponytail cleanup: removed unreferenced production helpers and the owner-approved test-only `AnnotationsPolicy.kt` module plus `AnnotationsPolicyTest.kt`; JR-01/JR-02 remain wired through `Repo`, `AppState` and `ReaderExtrasUi`.
- Version bumped to 0.4.4 / versionCode 14; no dependency, authentication, download-integrity, backup-permission or signing changes.
- Pending/blocked tickets remain listed in [TICKETS-0.4.4.md](TICKETS-0.4.4.md) (provider DL-01, dependency SI-08, device T-07..T-10).

## What changed in 0.4.3

- P0 account intent: AC-01 binds list intent to the session generation before suspension; AC-02 separates Home Current activity from Archive loading/errors and keeps Archive position; AC-03 resolves deferred Home collection shortcuts after index load with explicit missing state.
- Reader continuity: RC-01 one local resume model; RC-02 bounded per-work jump history stored in schema 10 with Return to where I was; RC-03 verified-end series continuation offer with order/gap/last/manual-unread handling and no auto-advance.
- Navigation and Find: FN-01 coverage/loaded-pages messaging and complete-offline-only mode; FN-02 accessible Reader timeline with chapters/bookmarks/progress, preview, jump and RC-02 return.
- Typography: TY-01 day/night profiles with font family/weight, paragraph/word/character spacing, alignment, contrast-safe custom colours, preview, reset, save and preference migration; TY-02 paginated mode preserving the same anchor across reflow/profile/restart, separate display/provider pages, footer loading/failure/challenge recovery and at most one adjacent prefetch.
- Library and discovery: LB-01 fixed Library shelves (Resume, Up next, In progress, Saved not started, Completed) and LB-02 short/long reads, unfinished series, recently completed and frequent author shelves; DS-01 opt-in explainable local discovery with hide/reset and cold-start fallback; DS-02 available-time filters over loaded results preserving applied filters and Back.
- Journal and insights: JR-01 anchored highlights/notes without copied prose, unresolved-on-revision state, edit/delete/return; JR-02 journal aggregation/search and preview with text-only Share; IN-01 opt-in local active reading sessions and weekly/monthly/author/category/completed summaries; IN-02 calibrated estimates applied consistently to Library, Details, Search, Continue and queue, suppressing partial/completed cases. Privacy copy names the new excluded local data.
- SQLite schema version 10 adds highlights, reading jumps and reading sessions; backup metadata export remains metadata-only and excludes them. No Gradle or Cargo dependency changes; authentication, download integrity and backup permission boundaries unchanged.

## Non-negotiable rules

- Preserve H-02 v2 SessionOnly (B): no password storage or replay, no Remember option in B, no arbitrary JWT/claim verification, no browser cookie import, no invented endpoints, no scraping, no automated anti-bot solving, no fake login or test bypass in release.
- Do not weaken download page-position integrity, backup export permissions, vault durability, account isolation or data preservation to make tests pass.
- Multi-page downloads (DL-01) remain fail-closed until authoritative returned-position evidence exists. Backup story-text export remains metadata-only until an approved independent permission mechanism exists.
- Zero new Gradle or Cargo dependencies without owner approval. Never modify `AGENTS.md`, signing credentials/keystore, `.codex-attachments/` or prior signed APKs. Do not publish a GitHub Release or upload APKs.
- Keep project scratch/evidence under `.cache/0.4.3-run/` (or the next ignored run directory); never capture private account data, credentials, cookies, tokens, reading history or private XML.
- Device serial `KRTCNJXCR4JZ55OV` only, one writer; owner enters credentials on the phone; ask before installs, setting changes, clearing data or destructive restores; never use destructive broad git commands or force-push.

## Next work

Start with the exact signed **0.4.5 / 15** on the Poco, not 0.4.4. Finish [T-07 to T-10](TICKETS-0.4.4.md) and [LS-12 Listen acceptance](READINESS.md) with [execution waves](IMPLEMENTATION-PLAN.md). Keep owner-only actions separate; do not request login in chat. Google Android online first, ordered approved external fallbacks, no Cloud TTS API. Record outcomes per artifact in [Progress](PROGRESS.md) and [Readiness](READINESS.md).
