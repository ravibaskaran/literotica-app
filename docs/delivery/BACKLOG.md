# Open work

Only unfinished work is listed. [Readiness](READINESS.md) owns the acceptance criteria, owner dispositions and waivers. [Progress](PROGRESS.md) owns observed results.

| Priority | Item | Completion condition |
|---|---|---|
| 1 | DL-02 | Owner explicitly accepted the unverified offline-lifecycle gap on 2026-12-29 after bounded public catalogue recheck found no eligible single-page `allow_download` work; remains **BLOCKED** with no disconnected claim. Revisit only if the owner provides an eligible public single-page work and approves test scope/network isolation; then run save, reopen, stored-text search, info/exact-jump, remove-test-copy and metadata checks. |
| 1 | SaveDestination follow-up (host-confirmed, non-blocking) | Owner accepted as follow-up for a future patch; not part of 0.4.23. Next patch: keyed membership snapshot so stale IDs are not actionable during list-state reload; separate mutation failure from post-mutation read-back failure; explicit idempotent saved target; focused stale-completion tests. |
| 2 | LS-12 residual lifecycle | Owner explicitly accepted the unobserved residual lifecycle risk on 2026-12-29 (residual checks skipped). Background, sleep timer, audio-route change, interruption and process-death remain unobserved; online/external narration and automatic fallback remain deferred. |
| 2 | Continuity and recovery | Owner explicitly accepted the unobserved interrupted Retry/manual verification and full challenge round trip on 2026-12-29; test only if naturally encountered. Never provoke outages or challenges. |
| 2 | Local Library edge paths | Owner explicitly accepted unverified destructive Clear-history confirmation, restore, error paths and signed-in process death/account-switch risk on 2026-12-29; separate safe test state and approval required if revisited. |

REL-01 is recorded in [Readiness](READINESS.md) for the exact verified digest under the owner's conditional authorisation; it is not distribution or publishing permission.

## Not part of this release decision

- **UX follow-ups:** preserve scroll on Details, Series and Author return; make load-more failures visible; check compact density and small text. Consolidate remaining reader stepper and search-row duplication and remove unused date-sort state only when touching those paths.
- **DL-01 / OF-02:** require authoritative page identity for multi-page offline saves. Online multi-page reading is separate.
- **Listen:** online and external narration and automatic provider fallback remain deferred.
- **MX-05:** no conditional member requests without supporting endpoint evidence. **T-06:** no new Compose/runtime test dependencies without approval.
- **Operations:** release-folder pruning requires separate approval, measured installed digest and validated keep set. It is not a release test.
