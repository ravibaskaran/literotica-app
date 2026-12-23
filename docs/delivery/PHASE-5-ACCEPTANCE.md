# Phase 5 acceptance protocol

[Plan](IMPLEMENTATION-PLAN.md) · [Stories](BACKLOG.md) · [Toolchain](TOOLCHAIN.md) · [Progress](PROGRESS.md) · [Readiness](READINESS.md)

## Evidence and completion

Use one row per story in the backlog. Move Ready/Planned to In progress, then Host verified (list remaining gates), Blocked (reason and unblock action), or Done. Mark Done only when all applicable criteria have evidence. A baseline inventory can be complete with identified gaps; missing test results are not passes.

Append this concise record to Progress for each slice:

> ID / revision or build / changed behavior / host commands and outcomes / device build and observations / live observations / visual references and evidence location / outstanding gate and next action.

Use explicit not-run or not-applicable reasons. No private text, queries, identities, tokens, URLs containing credentials or raw responses. Keep scripts, captures and dumps outside Git. Distinguish inspection findings from reproduced failures.

## Host

From the root use the [documented environment](TOOLCHAIN.md). Run targeted checks per slice. Before candidate verification run:

~~~powershell
. ".\tools\build_env.ps1"
cargo fmt --all -- --check
cargo test --workspace --locked --offline
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --offline
.\gradlew.bat :app:lintVitalRelease :app:minifyReleaseWithR8 :app:assembleRelease --offline
~~~

Check exit codes, actual test totals, lint deltas and packaged native library. Use isolated non-content boundary tests for validation, migration, cancellation, cursors, hostile links and rollback. Never substitute fixtures for live journeys. Signing requires owner authorization; never expose signing material.

## Device and live matrix

Follow [device acceptance](DEVICE-TEST-CHECKLIST.md), [live checks](LIVE-PHONE-TEST-CHECKLIST.md) and [recovery](LOCAL-DATA-RECOVERY.md). Record the exact installed hash, signer compatibility and version before comparing builds. A debug-to-release signature mismatch is a blocker, not permission to uninstall or clear storage.

| IDs | Evidence required |
|---|---|
| P5-00 | Map RR-06/09/11/12/13, DE-08, UI-07 and P4-09 to the candidate. Check launcher, language switching, comments paging/sort, series, author actions, random discovery, Help links, account Back and owner-only Activity/verification when applicable. |
| P5-01 | Use an owner-approved eligible live work and confirm the disabled guard separately. Interrupt, pause, cancel and retry; verify Wi-Fi restriction. After force-stop and approved reboot with all connectivity off, open via Downloads and offline full-text search; read through the last page. Check failed refresh, permitted backup round-trip or explicit exclusion, then removal with history, lists, notes and bookmarks intact. |
| P5-02 | Exercise both Search entries, pinned filters, an all-hidden page, query recovery, restart, cold/warm sharing and offline existing-copy open. Negative link tests must produce no network call. |
| P5-04 | Test uncached first open, later-page resume, rapid switching, loss of connectivity, page retry, Find jump, font reflow, rotation and Back. Use the timing protocol below. |
| P5-05 | Test empty and populated Library, queue persistence and accessible reorder, completed and partial series, missing next work, estimates, excluded suggestions and no implicit network writes. |
| P5-06 | Repeat affected journeys on the exact final build. Record visual differences, data preservation, restoration of phone settings, open blockers and a separate release decision. |

Use the [UI baseline](../design/UI-BASELINE.md) before UI work: STORY-SEARCH for search, LOCAL-WORK for details/series, LOCAL-READ for Reader, LOCAL-LIBRARY for library tools and NATIVE-GUEST where specified. Resolve the exact light/dark pair and editorial overrides per route. Seek approval for unrepresented redesigns. Compare both themes at 392 x 816 dp where approved, Compact/Spacious, 200% font, landscape and TalkBack. Do not count labels alone as navigation testing.

## Timing protocol (P5-00.3, P5-04.4, P5-06.2)

Measure tap to first readable paragraph on screen, not network completion. Compare the prior candidate and new equivalent build type on the same phone, network and approved long works. Separate uncached starts, warm opens and resume. Use isolated approved test state, never clear personal data. Record page count, elapsed milliseconds, request count and failures only. Keep attempts bounded; stop on denial, rate limiting or challenge.

Target at least 50% lower median uncached time: (baseline median minus new median) / baseline median. Use at least three comparable successful pairs within authorized limits; report sample size and range. Count errors separately, do not silently discard poor runs. Compare requests for the same reading distance, including abandoned opens. No duplicate in-flight page reads or speculative fetch beyond one adjacent page. If comparable measurements are unavailable, leave the target unverified.
