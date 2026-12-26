# Implementation order: 0.4.6 follow-up

## Current priority (supersedes older scheduling below)

1. Freeze the signed host baseline, record FAST-01 measurements and reproduce MX-01 plus Listen privacy/service risks. No current device acceptance. Owner-only approvals remain separate.
2. In parallel, work on Listen hardening, MX-02 navigation and MX-03/MX-04 native surfaces. One integrator owns AppState and LiveAccountScreen. Apply LEAN-01 with these changes, not as a second rewrite. Check the Account registry light/dark references first and seek approval before any redesign.
3. Run FAST-02 and LEAN-02 in small reviewed batches after replacement coverage exists. Investigate MX-05 only where new authoritative evidence is available. A blocked read is not permission to scrape.
4. Independently audit the integrated diff. Rebench FAST-01, run full host gates and eligible LS-12, T-07..T-10, RD-01/02 on the exact approved build. Separate host, device and live results. DL-01 remains blocked and REL-01 NO-GO. See [acceptance](BACKLOG.md#follow-up-native-member-experience-and-lean-qa).

**0.4.7 checkpoint (2026-12-26):** steps 1-4 completed for the eligible host scope. Listen hardening, MX-01..04, LEAN-01, FAST-01 measurement, FAST-02 consolidation and LEAN-02 safe deletions are integrated; independent QA round 1 and re-check fixes applied. MX-05 is blocked on missing first-party evidence; residual LEAN-02 dead paths (`findSearchShiftsReadingAnchor`, `ReadingResumePolicy`/`buildReadingResumeModel`) await approval/wiring. Signed 0.4.7 / 17 candidate built; 0.4.7 was installed in place on the Poco with matching digest and preserved Library; partial neutral/guest device checks passed, but signed-in and full device/live gates remain OPEN. DL-01 Blocked; REL-01 NO-GO.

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
