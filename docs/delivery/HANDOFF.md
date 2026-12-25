# Handoff: LitApp 0.4.4

Work in `E:\tmp\literotica-app` on `main`. Read `AGENTS.md` and its required files, [Progress](PROGRESS.md), [Readiness](READINESS.md), [Backlog](BACKLOG.md), [Tickets](TICKETS-0.4.4.md), [Implementation plan](IMPLEMENTATION-PLAN.md), [Native authentication evidence](NATIVE-INTEGRATION-EVIDENCE.md), [Toolchain](TOOLCHAIN.md), [UI-AUDIT-0.4.0.md](../design/UI-AUDIT-0.4.0.md), [UI-PROPOSAL-0.4.0.md](../design/UI-PROPOSAL-0.4.0.md), [ACCOUNT-COVERAGE.md](../design/ACCOUNT-COVERAGE.md) and [UI-BASELINE.md](../design/UI-BASELINE.md).

## Current state

- Source snapshot: `4cea55fbfe1d91f24a745975afb43bd05a07894f` (`refactor(0.4.4): ...`) plus the 0.4.3 history; docs commit `7e90dddb70d874d13bd7635651cbe1da79cd3b4a`. GitHub `main` is synced as `1db5560e6bb20a241f9b2aafae6cd06d6cfb1b1d` (tree-identical to local `7e90ddd`; pre-sync local tip on `backup/pre-sync-0.4.4-7e90ddd`).
- Signed testing candidate: `.cache/release/litapp-0.4.4-arm64-v8a-signed.apk` (copy `.cache/release/litapp-arm64-v8a-signed.apk`), `4,480,831` bytes, SHA-256 `17814C356E3517976597D220BDF9F64123CFE5055C3234D83B48EEDEE64A6D55`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, versionCode 14 / versionName 0.4.4, package `com.litapp`, arm64-v8a, non-debuggable, 16 KiB zipaligned, apksigner v2/v3 verified. Packaged `liblitapp_ffi.so` 2,347,160 bytes, SHA-256 `534AC4F90017966E16E998CC250CD1C43AF69B334223F7A917115D4F03C3B5E8`.
- Host evidence: Rust 103 tests passed, Clippy 0 warnings, fmt exit 0; native library unchanged; offline Gradle full chain BUILD SUCCESSFUL `6m 41s`; JUnit 85 suites / 734 tests, 0 failures/errors/skipped; lint 0 errors / 21 warnings / 29 hints; unsigned release APK `4,462,420` bytes. R8 mapping and checksums at `.cache/release/litapp-0.4.4-*`.
- Device/live: NOT run for 0.4.4. The Poco `KRTCNJXCR4JZ55OV` was not connected during this pass. Signed 0.4.2 / 12 remains the installed, partially exercised build; the last live B pass was on 0.3.2. All 0.4.4/0.4.3 device/live acceptance is OPEN; DL-01 remains Blocked; REL-01 remains open.
- Prior candidates preserved untouched: 0.4.3 (`ED587D9E...D3B7`), 0.4.2 (`E00CC373...D701`), 0.4.1 (`DD7BE4F2...`), 0.4.0 (`B020E80A...`), 0.3.2 (`2B1EF25E...`), 0.3.1 (`ABD1E3DA...`), 0.3.0 (`BD4E9D5B...`), 0.2.4, 0.2.3 and the Phase 4 baseline.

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

Use the [ranked backlog](BACKLOG.md) and [parallel implementation plan](IMPLEMENTATION-PLAN.md) as the active queue. The [0.4.4 ticket pass](TICKETS-0.4.4.md) records the pending host/blocked/device items: T-01/T-02/T-04 are done host-side after the signed 0.4.3 APK was built, so a future signed build is needed to include them. First install 0.4.3 on the Poco with owner approval and run the open device/live matrix (signed-in Activity/Lists, backup/restore picker, single-page offline flows, RD-01/RD-02, website Back, account negative paths, Reader timing). Preserve approval and privacy rules above. Record partial outcomes against the exact build in [Progress](PROGRESS.md) and [Readiness](READINESS.md).
