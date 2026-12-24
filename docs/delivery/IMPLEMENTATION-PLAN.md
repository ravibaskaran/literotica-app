# Implementation order: 0.3.2

**Deliver working native sign-in, not another guest-only build.** The 0.3.1 handoff and older playbook describe the previous independent-viewer gate. Use [H-02 v2](NATIVE-INTEGRATION-EVIDENCE.md) for the fresh session. No change to project security boundaries. [Backlog](BACKLOG.md) defines story acceptance.

| Wave | Work | Exit |
|---|---|---|
| 1. Trace | Recheck NA-02 to NA-05. Trace cold Account through production injection, login guard, transport, coordinator, AppState, member requests and logout. Identify paired UI references. | Regression shows why 0.3.1 cannot sign in. Define a fresh-only result distinct from restore. |
| 2. Vertical slice | NA-06, SI-01 to SI-03. Wire production Sign in through login/check to Current Activity, with basic sign-out and cancellation from day one. | Run host negatives, then prioritize an approved owner-operated live smoke test before polishing. No separate viewer endpoint prerequisite. |
| 3. Finish member journeys | SI-04 to SI-08. Parallelize collection navigation, lifecycle/recovery and runtime tests behind one integration owner. Assess NA-07 separately. | Production controls and reads pass host/runtime checks. Omit A when token-only restart cannot be proved. |
| 4. Device | NA-08. Owner enters credentials on device only. Run [membership acceptance](READINESS.md) on an internal test build with production logic. | B works end to end. If blocked, retain diagnostic work privately, report sanitized failing stage and request only the missing action. No guest release. |
| 5. Candidate | NA-09. After required approvals, version, sign, verify package and installed digest, repeat acceptance on the exact artifact. | Record A or B accurately. No promotion for missing or failed native login. Distribution separately requires REL-01. |

In parallel: RD-01, RD-02, Search, metadata-only backup, DL-01/02 and QA-01/02/03. Do not weaken page evidence or export controls to unblock account work. One owner integrates shared AppState changes and controls device, build, signing and Git. Record actual results in [Progress](PROGRESS.md), not inferred passes.

**0.3.2 host checkpoint:** waves 1 to 3 are host implemented and the signed 0.3.2 staging candidate is staged (see [Progress](PROGRESS.md)). Wave 4 (NA-08) and wave 5 (NA-09) are open: the handset did not reconnect, so no live login, member read, logout or re-login is recorded. Hold 0.3.2 until those device steps pass; A remains omitted.
