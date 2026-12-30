# Open work

Only unfinished work is listed. [Readiness](READINESS.md) owns the acceptance criteria, owner dispositions and waivers. [Progress](PROGRESS.md) owns observed results.

## 0.5.0 | Active delivery queue

[Approved design](../design/UI-BASELINE.md) · [Story acceptance criteria](UX-0.5.0.md) · [Execution plan](IMPLEMENTATION-PLAN.md)

P0 = foundation and primary journeys. P1 = in-scope consistency work, not optional. Gate = evidence or owner decision. Dependencies below are implementation dependencies; the [plan](IMPLEMENTATION-PLAN.md) also sequences shared files. Start with UX-01. Status reflects host evidence in Progress; device/live acceptance remains open.

| ID | Priority | Outcome | Depends on | Owner | Status |
|---|---|---|---|---|---|
| UX-01 | P0 | Shared chiclets, action roles and steppers | None | Foundation | Host verified / device open |
| UX-02 | P0 | Playback-first Listening | UX-01 | Listen | Host verified / device open |
| UX-03 | P0 | Eligible voice picker and management | UX-02 | Listen | Host verified / device open |
| UX-04 | P0 | Consent, prerequisites and safe recovery | UX-03 | Listen | Host verified / device open |
| UX-05 | P0 | Matching Aa and full settings preview | UX-01 | Reader | Host verified / device open |
| UX-06 | P0 | Wrapping typography, profiles and advanced controls | UX-05 | Reader | Host verified / device open |
| UX-07 | P1 | App theme and density selection | UX-01 | Shell | Host verified / device open |
| UX-08 | P1 | Filters, sort and picker consistency | UX-01 | Discovery | Host verified / device open |
| UX-09 | P1 | Download commands and toggle semantics | UX-01 | Shell | Host verified / device open |
| UX-10 | P1 | Empty states and startup recovery review | UX-01 | Shell | Host verified / device open |
| UX-11 | Gate | Integrated review and host verification | UX-01 through UX-10 | Independent QA | Host verified / device open |
| UX-12 | Gate | Exact build, Android checks and owner decision | UX-11 + approvals | Coordinator | Signed candidate built and preflighted; NOT installed; device OPEN |

Move implemented rows to **Host verified / device open** only with evidence. Keep remaining acceptance criteria explicit. Close a story only after its applicable checks have outcomes; distinguish waivers from passes. Keep final evidence in Progress.

Owner-approved 0.5.0 account follow-up: opt-in saved login persistence (Persistent gate, Save my login on this device, AndroidKeyStore token vault, ColdRestore member-read revalidation, durable clear on confirmed rejection or local expiry, retryable transient failures). Host verified; cold restore, opt-out process death, saved-login removal and failure/revocation paths remain device OPEN. The 0.4.23 session-only dispositions are historical and are not inherited by 0.5.0.

## Existing follow-ups | Not automatically part of 0.5.0

Keep the items below visible. Do not fold unrelated data changes or accepted 0.4.23 gaps into the settings work. Reassess relevant risks for the new artifact, especially Listen and Reader continuity.

| Priority | Item | Completion condition |
|---|---|---|
| 1 | DL-02 | Owner explicitly accepted the unverified offline-lifecycle gap on 2026-12-29 after bounded public catalogue recheck found no eligible single-page `allow_download` work; remains **BLOCKED** with no disconnected claim. Revisit only if the owner provides an eligible public single-page work and approves test scope/network isolation; then run save, reopen, stored-text search, info/exact-jump, remove-test-copy and metadata checks. |
| 1 | SaveDestination follow-up (host-confirmed, non-blocking) | Owner accepted as follow-up for a future patch; not part of 0.4.23. Next patch: keyed membership snapshot so stale IDs are not actionable during list-state reload; separate mutation failure from post-mutation read-back failure; explicit idempotent saved target; focused stale-completion tests. |
| 2 | LS-12 residual lifecycle | Owner explicitly accepted the unobserved residual lifecycle risk on 2026-12-29 (residual checks skipped). Background, sleep timer, audio-route change, interruption and process-death remain unobserved; online/external narration and automatic fallback remain deferred. |
| 2 | Continuity and recovery | Owner explicitly accepted the unobserved interrupted Retry/manual verification and full challenge round trip on 2026-12-29; test only if naturally encountered. Never provoke outages or challenges. |
| 2 | Local Library edge paths | Owner explicitly accepted unverified destructive Clear-history confirmation, restore, error paths and signed-in process death/account-switch risk on 2026-12-29. 0.5.0 adds opt-in saved-login persistence; those historical dispositions do not transfer to the new candidate, and process-death cold restore, opt-out guest behavior, sign-out/removal and transient/rejected restore paths require fresh device evidence. |

REL-01 is recorded in [Readiness](READINESS.md) for the exact verified digest under the owner's conditional authorisation; it is not distribution or publishing permission.

## Not part of this release decision

- **UX follow-ups:** preserve scroll on Details, Series and Author return; make load-more failures visible. Shared steppers, filter presentation and density checks are now in 0.5.0. Unrelated search-row refactoring and unused date-sort cleanup remain separate.
- **DL-01 / OF-02:** require authoritative page identity for multi-page offline saves. Online multi-page reading is separate.
- **Listen:** online and external narration and automatic provider fallback remain deferred.
- **MX-05:** no conditional member requests without supporting endpoint evidence. **T-06:** no new Compose/runtime test dependencies without approval.
- **Operations:** release-folder pruning requires separate approval, measured installed digest and validated keep set. It is not a release test.
