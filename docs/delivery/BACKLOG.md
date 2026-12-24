# Implementation backlog

## Native authentication: next work queue

[Investigation and proof matrix](NATIVE-INTEGRATION-EVIDENCE.md) · [Plan](IMPLEMENTATION-PLAN.md) · [OpenCode](HANDOFF.md). Dependencies are prerequisites, not approval to access an account.

| Story | Priority | Needs | Acceptance criteria | Status |
|---|---|---|---|---|
| NA-01 Evaluate new evidence | P0 | None | Record fresh identity, permitted reads and password-free restore separately. Flutter snapshot traced. Reopen only for new authoritative evidence. | Investigated: neither supported by current evidence |
| NA-02 Separate candidate and verified states | P0 | None | Split fresh and restore capabilities. Require verified current-generation identity before acceptance, saving or reads. Reject missing/invalid expiry. No stuck checking, stale promotion, fallback-name identity or save in B. | Host verified 2026-12-24; activation blocked |
| NA-03 Isolate authentication transport | P0 | None | Per-attempt temporary cookies, bounded pinned requests, clear on every exit. Late logout and overlapping attempts cannot share or erase each other's cookies. No password retention, replay or secret logging. | Host verified 2026-12-24 |
| NA-04 Make sign-out results precise | P1 | None | Distinguish deletion from durable signed-out marker, allow safe cleanup retry across restart. Separate local forget from best-effort remote logout. No stale retry clears a newer credential. | Host verified 2026-12-24 |
| NA-05 Prove production wiring | P0 | NA-02, NA-03, NA-04 | Exercise actual production orchestration and controls, not a parallel model. Cover failure, lifecycle, account switch, absence of vault writes in B, and guest regression. Keep live gate separate. | Host tested at production boundaries; AppState/Compose runtime and device/live gate open |
| NA-06 Verify fresh sign-in (shared A/B) | P0 | NA-01, NA-05 | With approved fresh proof, integrate verifier and authorize only approved reads. No private flash. Test rejection, expiry, manual challenge and re-login. B retains memory across rotation only, clears on logout/process death. | Blocked: fresh proof and read scope |
| NA-07 Add password-free restart (A) | P0 | NA-06 | With supported revalidation, opt in to encrypted storage of verified credentials. Revalidate without login cookies or password. Opt-out, expiry, revocation, offline and failed save are explicit. | Blocked: restart proof |
| NA-08 Validate core and B fallback | P0 | NA-06 | Exercise the B journey on an approved device build, including no persistence after process death. Do not mark persistent login complete. | Open |
| NA-09 Validate A and release evidence | P0 | NA-07, NA-08 | Run A matrix on exact candidate, including opt-out, logout, second restart and re-login. Reconcile identity, restart and end-to-end proof; preserve unrelated release gates. | Open |
### 0.3.1 defect fixes (2026-12-24)

Host-tested additions: search distinguishes unsupported media, local exclusions, hidden read results, empty pages and API errors while preserving server totals and pagination; Find in story preserves query, results, selected match and list position for the same work/revision with Previous/Next wrapping and windowed-story passage precision; bookmarking prefers the passive reading anchor when no explicit selection exists, avoids same-position duplicates and announces saved/already-saved feedback; backup story-text export has no approved independent permission mechanism in this build, migration 9 removes old download-derived permission rows, replacement/removal clears stale permission rows, export stays metadata-only with separate exclusion counts, and restore keeps local downloads absent from the backup with explicit preview/confirm copy; download author-denial precedence, interrupted-job labels, cancel counters and pause error clearing are hardened; checksum manifests are generated from the final signed APK rather than copied values. Host evidence only: production auth remains fail-closed (neither A nor B), DL-01 stays blocked, and the device/live matrix remains open.

### 0.3.0 host hardening (2026-12-24)

Host-tested additions: section-401 quarantine survives Activity recreation without promoting Verified or fetching private content; fresh sign-in, foreground retry and cold restore use one verification decision with distinct transport capabilities; Persistent requires explicit opt-in and committed save, opt-out/SessionOnly make no vault write and failed saves keep a warning across rotation; local backup story-text export requires independent per-work/revision permission with permission/count/validation/size exclusion counts and re-import never grants permission; multi-page downloads fail closed consistently in queue and full-fetch; dead vault/parser APIs removed and overlapping account tests consolidated. Host evidence only: production remains fail-closed Unavailable (neither A nor B), DL-01 stays blocked, and the device/live matrix is open.

## Other required work, not part of the authentication run

| ID | Required result | Status |
|---|---|---|
| DL-01 | Establish authoritative returned positions on an approved eligible multi-page work. Apply [page rules](PUBLIC-FOCUS-SOURCE.md) consistently in queue and full fetch. | Blocked on evidence |
| DL-02 | Verify single and multi-page download, interruption, retry, offline search, refresh rollback, export eligibility and removal on device. | Single-page checks open; multi needs DL-01 |
| QA-01 | Run visual, accessibility, guest, search, share, Reader, queue and navigation regressions on the exact build. | Owner/device required |
| QA-02 | Compare first-paragraph timing to the full-fetch baseline using the paired protocol. | Live baseline required |
| QA-03 | Prove backup, controlled restore and signed upgrade without data loss. | Owner/device required |
| REL-01 | Check final artifact and reconcile NA-09, DL and QA evidence, approvals, unresolved warnings and independent review. | No distribution approval |

[Readiness](READINESS.md) owns the full test matrix. Update this queue only when state changes. Keep test results in [Progress](PROGRESS.md).
