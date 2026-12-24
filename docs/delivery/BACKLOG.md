# Implementation backlog

## 0.3.2 epic: sign in and read as a member

[H-02 v2](NATIVE-INTEGRATION-EVIDENCE.md) · [Order](IMPLEMENTATION-PLAN.md) · [Proof](READINESS.md). B is the required process-only session. A adds optional encrypted restart. No guest-only 0.3.2.

| Story | Priority | Needs | Acceptance criteria | Status |
|---|---|---|---|---|
| NA-01 Review H-02 | P0 | None | Separate fresh issuance from verified profile and token-only restart. | Decision updated, not live proof |
| NA-02 Separate candidate and verified states | P0 | None | Split fresh and restore capabilities. Require current-generation session proof before acceptance, saving or reads. Reject missing/invalid expiry. No stuck checking, stale promotion, fallback-name identity or save in B. | Host verified 2026-12-24; H-02 v2 wiring host tested |
| NA-03 Isolate authentication transport | P0 | None | Per-attempt temporary cookies, bounded pinned requests, clear on every exit. Late logout and overlapping attempts cannot share or erase each other's cookies. No password retention, replay or secret logging. | Host verified 2026-12-24; clearance-only seeding added |
| NA-04 Make sign-out results precise | P1 | None | Distinguish deletion from durable signed-out marker, allow safe cleanup retry across restart. Separate local forget from best-effort remote logout. No stale retry clears a newer credential. | Host verified 2026-12-24 |
| NA-05 Prove production wiring | P0 | NA-02, NA-03, NA-04 | Exercise actual production orchestration and controls, not a parallel model. Cover failure, lifecycle, account switch, absence of vault writes in B, and guest regression. Keep live gate separate. | Host tested at production boundaries; AppState/Compose runtime and device/live gate open |
| NA-06 Native exchange | P0 | NA-01, NA-05 | Implement H-02 v2 through the production client, coordinator and AppState. Only fresh bound success promotes B. No verifier stub, saved password, arbitrary token promotion or B vault save. | Host verified 2026-12-24; device/live proof open |
| SI-01 Sign in | P0 | NA-06 | From cold Account, enter login and masked password, reveal accessibly, submit once, cancel or recover. Never restore the password. Keep guest reading. No generic Control Panel action on any branch. | Host verified 2026-12-24; live device form/login observed, full matrix open |
| SI-02 Member home | P0 | SI-01 | Show signed-in status, Activity, Favorites, Read Later, custom Lists and Sign out. No unverified identity or false saved indicator. Distinguish local and website data. | Host verified 2026-12-24; live device hub observed |
| SI-03 Published stories | P0 | SI-02 | Current and Archive: load, page, refresh, handle empty, partial, denied and retry. Filter to supported story events. Ignore stale replies. | Host verified 2026-12-24; live Current/Archive observed, negative matrix open |
| SI-04 Website collections | P0 | SI-02 | Resolve Favorites, Read Later and custom story lists by stable IDs, not names. Search, page and offer only supported sort. No website mutations. | Host verified 2026-12-24; live Favorite Stories search/sort observed |
| SI-05 Return to source | P0 | SI-03, SI-04 | Open Details or Reader and return to same section, list, query, order and position. Discard private return intent on logout, expiry or switch. | Host verified 2026-12-24; live Reader return observed; Details/scroll matrix open |
| SI-06 Sign out and switch | P0 | SI-02 | Immediately hide member data, invalidate work and clear session, including on offline logout. Report removal vs pending cleanup vs failure. Preserve local Library. Re-login cannot reveal previous account data. | Host verified 2026-12-24; live sign-out/re-login/cold guest observed; offline/switch matrix open |
| SI-07 Recover safely | P0 | SI-06 | Separate bad credentials, offline, timeout, manual challenge, section denial and expired session. Lock rejected credentials, offer explicit retry or re-entry. No retry loop or stuck progress. | Host verified 2026-12-24; full recovery matrix open |
| SI-08 Runtime coverage | P0 | SI-05, SI-07 | Exercise production AppState and rendered Compose controls through success and negative transitions including rotation, concurrent logout, stale responses, Back and process recreation. | Partial: live device success paths and cold restart observed; automated AppState/Compose, rotation, negative and visual matrix open |
| NA-08 Prove B | P0 | SI-08 | Owner completes native login, session-dependent read, sign-out, re-login and cold restart on device. No password retention, Remember option or saved B token. | Device/live verified for B 2026-12-24 on exact signed 0.3.2 artifact |
| NA-07 Remember session | P1 | NA-06 | Only if supported, opt in to encrypted token-only restart. Revalidate same account before private display. Handle revoked, offline, corrupt, legacy and expired records safely. | Conditional, unproven; A not included |
| NA-09 Candidate proof | P0 | NA-08 | Repeat B on exact signed artifact. If A included also require NA-07 and full A matrix. Record build and evidence separately. | B verified on exact signed 0.3.2 artifact 2026-12-24 (installed digest matches); A not included; REL-01 distribution open |
| RD-01 Bookmark anchor | P1 | None | Tap A, scroll to B, bookmark, reopen at B. Keep deliberate active selection and prevent duplicates. | Host fixed 2026-12-24; device reproduction open |
| RD-02 Find retry | P1 | None | Retry unchanged query after failure. Separate empty results, preserve match on return and invalidate stale work. | Host fixed 2026-12-24; device reproduction open |

## Other required work, independent of authentication

| ID | Required result | Status |
|---|---|---|
| DL-01 | Establish authoritative returned positions on an approved eligible multi-page work. Apply [page rules](PUBLIC-FOCUS-SOURCE.md) consistently in queue and full fetch. | Blocked on evidence; resolver fails closed for unapproved aliases |
| DL-02 | Verify single and multi-page download, interruption, retry, offline search, refresh rollback, export eligibility and removal on device. | Single-page checks open; multi needs DL-01 |
| QA-01 | Run visual, accessibility, guest, search, share, Reader, queue and navigation regressions on the exact build. | Partial: guest DEV-01 search result messaging observed on 0.3.2; visual/accessibility/Reader/queue/share/navigation matrix open |
| QA-02 | Compare first-paragraph timing to the full-fetch baseline using the paired protocol. | Live baseline required |
| QA-03 | Prove backup, controlled restore and signed upgrade without data loss. | Owner/device required |
| REL-01 | Check final artifact and reconcile NA-09, DL and QA evidence, approvals, unresolved warnings and independent review. | No distribution approval |

[Readiness](READINESS.md) owns the full test matrix. Update this queue only when state changes. Keep test results in [Progress](PROGRESS.md).
