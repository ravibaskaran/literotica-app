# Phase 6 acceptance protocol

[Plan](IMPLEMENTATION-PLAN.md) | [Backlog](BACKLOG.md) | [Member matrix](../design/ACCOUNT-COVERAGE.md) | [Prior protocol](PHASE-5-ACCEPTANCE.md) | [Toolchain](TOOLCHAIN.md)

## Status and evidence

Ready or Planned > In progress > Host verified (pending gates listed) > Done. Use Blocked with reason and next action when the required behavior cannot proceed. For every story record ID, revision, changed behavior, checks and results, independent reviewer, device and live status, evidence location and next gate in [Progress](PROGRESS.md). Use not applicable only with justification. Do not mark conditional native capabilities implemented when the delivered route is browser-only. A specified browser alternative can satisfy its navigation story once tested; it cannot substitute for required native identity, Activity or supported list reads.

Retain only non-sensitive evidence. Do not log credentials, account identifiers, claims, headers, cookies, private responses, content, list names, personal counts, reading history or recovery documents. Safe diagnostics: coarse reason, operation, session generation, status class and duration. Keep captures, dumps and scripts outside the repository, avoid private screens. No scraping, probing, replay of browser sessions or automated challenge handling.

## Host gates

Record before and after totals. Run scoped checks per story, and the complete offline suite at baseline and integration. Use PowerShell from the root per Toolchain. Check exit codes after each command, resolve tools via documented absolute paths if not in PATH. Never fall back to online dependency changes silently.

~~~powershell
. ".\tools\build_env.ps1"
cargo fmt --all -- --check
cargo test --workspace --locked --offline
$flags = @('--offline', '-Dkotlin.compiler.execution.strategy=in-process', '-Pkotlin.incremental=false')
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug @flags
# If Rust changed, rebuild native before packaging:
# powershell -NoProfile -ExecutionPolicy Bypass -File ".\tools\build_native.ps1"
.\gradlew.bat :app:assembleDebug :app:lintVitalRelease :app:minifyReleaseWithR8 :app:assembleRelease @flags
~~~

Verify JUnit totals, lint deltas, native arm64 library inclusion and alignment, release version, signature and exact file hash where authorized. Preserve .cache/baseline/, .cache/signing/, existing signed APKs and keystore properties. Never overwrite Phase 4 or 5. A local debug build is not signed-upgrade evidence.

## Regression matrix

| Area | Automated checks without real personal data | Required real behavior |
|---|---|---|
| P6-01 vault and login | Absent, unreadable, invalidated and expired states; write failure; time changes; logout during restore; concurrency; corrupt legacy record; no secrets in diagnostics | Owner signs in on phone. Leave and return, recreate activity, force-stop, restart and approved reboot while token valid. Confirm verified identity and destination without gratuitous login. Test expiry only when legitimately observable. |
| P6-01 error handling | Delayed A response after switch to B, stale 401, simultaneous requests, cancellation, failed logout, verification callback after sign-out | Network loss preserves recoverable session, hides unverified private data and keeps Library usable. Reconnect once. Verify actual logout persists. Any challenge remains owner-interactive. Second account only if separately authorized. |
| P6-02/03 scope and navigation | Unsupported capability never calls a guessed route; no secret in external URL; late callback ignored; guest launch independent of auth | Check guest/member transitions, failed section retry, browser signed in and signed out, Back and return destination. Browser success alone cannot sign in the app. |
| P6-04/05 lists and feed | Renamed/unsupported list, unknown privacy, empty versus filtered, duplicate cursor, ties, unknown events, account-scoped markers | Verify only authorized reading-list types, supported sorts and publication filters against the real account. Confirm unsupported views clearly open website. No site mutation. |
| P6-06/07 integration | Shared action policy, permission denial, mismatched identity, queue deduplication, unavailable browser | Read from a website list and activity, resume, return to context, explicitly save locally and check after sign-out. Check creator/settings parent destinations without editing or opening private drafts. |
| P6-08/09 integrity | Wrong or absent page identity, replay, missing coverage, cancellation, rollback, stale cache, migration and backup exclusions | Verify an eligible live download, incomplete refresh protection, offline search and last page, removal preserving metadata and approved backup recovery. Compare account and Reader timing evidence. |

Use non-content deterministic tests for state and boundaries. App journeys use real approved content only. If a scenario cannot safely be reproduced, report the gap rather than forcing a failure on a real account.

## Device, UI and release

1. Carry P5-00.2, P5-00.3, P5-04.4 and P5-06.2 forward by candidate. Follow [device checks](DEVICE-TEST-CHECKLIST.md), [live checks](LIVE-PHONE-TEST-CHECKLIST.md), [data recovery](LOCAL-DATA-RECOVERY.md) and [performance protocol](P5-04-PERFORMANCE.md). Keep Phase 4 baseline, Phase 5 candidate and Phase 6 results separate. Do not downgrade or destroy data for measurements.
2. Owner approval is required before install/upgrade, signing, account interaction, connectivity or display changes, reboot, backup replacement and any destructive action. Check package and signer first. Target only Poco KRTCNJXCR4JZ55OV with the documented adb path and explicit serial. Force-stop before cold route launch. Dismiss keyboard before scrolling. Capture via shell screencap -p /sdcard/screen.png then pull, never stdout redirection. Restore initial settings in cleanup and verify.
3. [UI baseline](../design/UI-BASELINE.md) controls render selection. Name the approved pair before coding. BROWSER-ENTRY/NATIVE-GUEST governs current entry, NATIVE-ACCOUNT is gated, not automatically approved by the walkthrough. Use LOCAL-READ, LOCAL-LIBRARY and LOCAL-WORK for corresponding integrations. Seek sign-off for missing or redesigned states, continue independent logic. Check both themes, 392 x 816 dp, Compact/Spacious, 48 dp targets, tabular counts, 200% text, landscape and actual TalkBack navigation.
4. Keep the Reader target of at least 50% lower median tap-to-first-readable-paragraph time against Phase 4 with at least three comparable successful live pairs, range, request counts and failures. Missing comparable evidence remains open. Also report cold restore time and duplicate request counts separately. Do not infer native performance from desktop browser timings.
5. Reconcile [readiness](READINESS.md) and [release gates](RELEASE-READINESS.md) with the final build. Distinguish findings, verified fixes, browser fallback and unresolved items. No release claim while mandatory gates remain open. Distribution requires a separate decision.
