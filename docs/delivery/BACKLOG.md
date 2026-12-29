# Open work

Only unfinished work is listed. [Readiness](READINESS.md) owns the acceptance criteria and waivers. [Progress](PROGRESS.md) owns observed results.

| Priority | Item | Completion condition |
|---|---|---|
| 1 | DL-02 | Obtain an owner-approved eligible single-page work (`allow_download` explicitly allowed) and decide whether network isolation is approved; then run the full local save, reopen, stored-text search, info/exact-jump, remove-test-copy lifecycle. Otherwise record the owner's explicit disposition of the gap; do not claim a disconnected pass. |
| 1 | SaveDestination follow-up (host-confirmed, non-blocking) | Next patch: use a keyed membership snapshot so stale IDs are not actionable during a list-state reload; separate mutation failure from post-mutation read-back failure; make the saved toggle target explicit to avoid partial-write double flips; add focused stale-completion tests. Not part of the 0.4.23 build. |
| 2 | LS-12 residual lifecycle | Background, sleep timer, audio-route change, interruption and process-death cases remain unobserved on 0.4.23. Online/external narration and automatic fallback remain deferred. |
| 2 | Continuity and recovery | Interrupted New Stories retry/manual verification and full challenge round trip remain OPEN until naturally encountered. Never provoke outages or challenges. |
| 2 | Local Library edge paths | Destructive Clear-history confirmation, restore, error paths and signed-in process death/account switch require safe test state and explicit approval. |
| 2 | REL-01 | Present the exact artifact, DL-02 gap, LS-12 residual cases, OPEN items and SaveDestination follow-up to the owner for decision. Do not self-grant. |

## Not part of this release decision

- **UX follow-ups:** preserve scroll on Details, Series and Author return; make load-more failures visible; check compact density and small text. Consolidate remaining reader stepper and search-row duplication and remove unused date-sort state only when touching those paths.
- **DL-01 / OF-02:** require authoritative page identity for multi-page offline saves. Online multi-page reading is separate.
- **Listen:** online and external narration and automatic provider fallback remain deferred.
- **MX-05:** no conditional member requests without supporting endpoint evidence. **T-06:** no new Compose/runtime test dependencies without approval.
- **Operations:** release-folder pruning requires separate approval, measured installed digest and validated keep set. It is not a release test.
