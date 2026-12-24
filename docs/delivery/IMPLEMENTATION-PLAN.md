# Implementation order: 0.4.0

**Complete the remaining 0.3.2 gates, improve native UI conformance and prepare a signed 0.4.0 candidate.** Native authentication remains H-02 v2 SessionOnly (B); Persistent (A) is not included without an approved token-only restart proof. [Backlog](BACKLOG.md) defines acceptance. One coordinator owns shared files, device, build, signing and Git.

## 0.3.2 baseline status

0.3.2 / versionCode 9 is host built, signed, installed in place on the Poco (`KRTCNJXCR4JZ55OV`) with matching digest, and observed live for native login, Current/Archive Activity, Favorite Stories search/sort and Reader return, sign-out, re-login and cold-restart guest. The full [Readiness](READINESS.md) device matrix (visual/accessibility, 200% font, landscape, TalkBack, backup/restore, offline flows, RD-01/RD-02, timings, negative account paths) remains open; 0.3.2 is a B acceptance staging candidate, not a distribution release.

| Wave | Work | Exit |
|---|---|---|
| 1. Orient and audit | Verify Git/device state; audit every route and state in source; compare approved references; record findings in [UI-AUDIT-0.4.0.md](../design/UI-AUDIT-0.4.0.md). | Findings recorded; no uninspected screen called passed. |
| 2. Design proposal | Draft "Tactile shelf, quiet page" light/dark proposal in [UI-PROPOSAL-0.4.0.md](../design/UI-PROPOSAL-0.4.0.md); keep UI-BASELINE unchanged. | Owner sign-off requested before any visually different implementation. |
| 3. Technical implementation | UI-01 to UI-07: rotation retention, Material theme mapping, navigation/touch/tag semantics, adaptivity, state honesty/recovery, backup copy, Account accessibility; targeted pure tests. | Host tests/build pass; production callers reviewed; no auth/integrity/backup weakening. |
| 4. Device and live | When the Poco is connected and authorized: install 0.4.0 candidate, run the remaining READINESS matrix, owner-only credential entry, record sanitized evidence separately. | Device/live gates pass or stay explicitly OPEN. |
| 5. Candidate and sync | Bump to 0.4.0 / versionCode 10, run Rust/Gradle/lint/R8/native checks, sign a new artifact preserving prior APKs, update docs, clean disposable artifacts, commit and push normally. | Signed candidate identity recorded; remaining gates reported honestly; REL-01 not granted. |

Do not weaken page-evidence rules, export controls, authentication boundaries or data preservation to make tests pass. Multi-page downloads (DL-01) remain fail-closed until authoritative returned-position evidence exists.
