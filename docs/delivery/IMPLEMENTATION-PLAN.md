# Implementation order: 0.4.15 release acceptance

## Current priority (supersedes older scheduling below)

1. Reverify signed and installed hashes. Preserve the current build if unchanged. Use [Readiness](READINESS.md) as the gate list, one row per applicable check and digest.
2. One Poco operator prioritises owner-entered SessionOnly login, Activity, Lists, Reader return and logout. Then verify audible local Google Listen, eligible single-page offline and metadata-only restore on approved data, Reader, timing and navigation. Parallel reviewers cover safety, account, data and packaging.
3. Owner deferred multi-page offline acquisition and online/external TTS. Do not reopen or seek approval again. Verify rejection and privacy instead. Keep online multi-page reading in scope. Fix confirmed defects only and retest any replacement artifact.
4. Run full host gates, independent final review and [REL-01](BACKLOG.md). Report missing proof and request final owner authorization only when all applicable gates pass. No automatic signing, publishing or release.



**0.4.14 checkpoint (2026-12-27):** host implementation complete for strict user-list index/detail decoding (fractional/overflow/conflicting identity fail closed; absent vs malformed fields; duplicate workId rejection; null-like text; explicit known/absent/zero `stories_count` with filtered-query count preservation), honest empty/unsupported/malformed collection states, and Details check/manual-verify/failed-job recovery intent preservation. Added credential-free host test command `tools/test_host.ps1` and safe QA runner `tools/qa_runner.ps1` (host default; device modes explicit approval; no UI text/screenshot/XML/credential collection; allowlisted `.cache/qa/status.json`; interactive UI cases remain OPEN). Host chain PASS: Rust 106/Clippy 0/fmt 0, JVM 100 suites/963 tests, lint 0 errors/25 warnings, offline full chain BUILD SUCCESSFUL 12m 14s; native build and preflight PASS byte-exact (`707CF159...8F467`); signed 0.4.14 / versionCode 24 candidate `4B543053...578A8`; source freeze `36ea6b1b8a322bd5ab86e0a15ddb74e1262a767f`. Poco disconnected: 0.4.14 not installed; device/live Collections, signed-in, Reader/Listen/offline checks OPEN. 0.4.13 and 0.4.14 six-file sets retained; latest-only retention pending installed digest proof; REL-01 NO-GO.

**0.4.13 checkpoint (2026-12-27):** native signed-in Collections implemented on host: custom story lists with valid slug resolve through the existing list-detail endpoint, unresolved metadata no longer misclassified as unsupported media, returned identity/media/item validation added, native rows cleaned of website/read-only noise and genuine external collections grouped under On Literotica. Details Check availability recovery preserves the original operation (check never downloads), multi-page availability reports limitation without usable Save, Listen sample terminology consolidated, release provenance/reuse/retention safeguards strengthened. Source freeze `4980f7e0f78d1e7077c4b75f0c3eba4e8e16f966`; signed 0.4.13 / 23 host candidate built (initial QA major M1 identity-gap fix included); Poco was disconnected, so 0.4.13 installation and signed-in Collections/Favorite Stories/Read Later/two custom-list device verification remain OPEN. Independent QA round 1 PASS WITH FIXES; M1 and minors fixed in source freeze `4980f7e`; targeted re-check PASS (no blockers/majors; remaining notes non-code only). Prior 0.4.12 installed artifact is superseded; REL-01 NO-GO.

**0.4.7 checkpoint (2026-12-26):** previous engineering waves completed for eligible host work. Listen hardening, MX-01..04, LEAN-01, FAST-01 measurement, FAST-02 consolidation and LEAN-02 safe deletions are integrated; independent QA round 1 and re-check fixes applied. MX-05 is blocked on missing first-party evidence; residual LEAN-02 dead paths (`findSearchShiftsReadingAnchor`, `ReadingResumePolicy`/`buildReadingResumeModel`) await approval/wiring. Signed 0.4.7 / 17 candidate built; 0.4.7 was installed in place on the Poco with matching digest and preserved Library; partial neutral/guest device checks passed, but signed-in and full device/live gates remain OPEN. DL-01 deferred; REL-01 NO-GO.

## Historical 0.4.4 and Listen sequence

[Backlog](BACKLOG.md) owns acceptance. [Tickets](TICKETS-0.4.4.md) track the prior candidate. [Readiness](READINESS.md) gates release. No version, signing, distribution or Git publication approval is implied.

## Starting point

0.4.4 / 14 is host-tested only. Last recorded installed build: 0.4.2 / 12. Last signed-in live evidence: 0.3.2. Respect the approved UI and recorded waivers. Preserve H-02 v2 SessionOnly, metadata-only backup and fail-closed multi-page downloads. Prior reader stories already implemented on host need validation, not wholesale reimplementation. Listen supersedes the previous speech exclusion.

## Execution waves

| Wave | Work | Exit |
|---|---|---|
| 0. Baseline | Verify main, signed 0.4.4, SDK and phone. Retain T-01 to T-04 host results. Recheck T-05 and T-06 blockers once; do not add tooling without consent. | One evidence ledger per build. No fabricated passes. |
| 1. Existing candidate | With approval, in-place install and digest check for T-07. Exercise T-08 storage, offline and safe recovery; T-09 website/links/privacy; T-10 owner login, Activity/Lists and logout. Include RD-01/02 and QA-02 when eligible. | Record each observable result; if hardware or approval missing, continue host work. Never replace 0.4.4 evidence with a later build. |
| 2. Parallel foundations | A: LS-01 to LS-03 consent, inventory and pure resolver. B: LS-05 to LS-07 sentence/anchor and coverage logic. C: LS-08 to LS-10 lifecycle, routes, timer and generic metadata. D: LS-11 Compose controls using existing components. E: LS-12 negative tests and independent review. | Agree immutable playback state, commands and adapter interfaces first. Neutral preview only until recipient, privacy and output gates work. |
| 3. Integration | Wire LS-04 sequential fallback and one playback owner. Integrate LS-05 to LS-11 with Reader, settings and service. Fix reproduced baseline issues separately. | Test foreground vertical slice, then background, interruptions and recovery. No permission widening on failure. Compare same-source size with and without Listen. |
| 4. Candidate | Complete LS-12 and remaining eligible regression checks. Review, fix, retest, run full host chain, then request necessary release approvals. | Verify signed artifact if approved, repeat affected device/live tests on exact new build. REL-01 stays open until all applicable gates and express approval. |

## Parallel ownership

One writer per file. Coordinator owns integration, AppState.kt, Screens.kt, ReaderQuickSheet.kt, manifest, build files, documentation, device, signing and Git. Workers propose patches for shared files. A owns engine selection and adapter; B owns segmentation and anchor mapping; C owns playback lifecycle and service; D owns standalone Compose controls; E owns independent tests. No concurrent Gradle, signing or device sessions. Keep data contracts small, avoid dependencies and parallel state machines.

- Before UI work name the registry row and paired references. Use approved components and reserve owner sign-off for genuinely new design directions. No retroactive visual pass. Preserve Reader calm and downloads-first Library.
- Agree data contracts before parallel consumers: stable work/revision/anchor identity, member generation, query context, complete versus partial coverage, estimate provenance. For schema changes require old-database migration, failure rollback and backup compatibility tests. Do not add sensitive data to exports by default.
- Each story needs a failing reproduction or identified gap, focused tests, production integration, independent review and evidence by environment. Mark host-only or partial explicitly. Do not transfer passes across builds. Capture safe outcomes, not private materials.
- Keep scratch in ignored project-local `.cache/reader-run/`. Use [Toolchain](TOOLCHAIN.md). Obtain required approvals before changes to configuration, dependencies, device settings, signing, installs, destructive actions or publishing.
