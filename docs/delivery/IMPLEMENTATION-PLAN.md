# Implementation order: 0.4.2

**Continue the approved "Tactile shelf, quiet page" implementation with the adaptive navigation rail, restore the deeper Details stack after tag search, clean dead code, verify independently, and prepare a signed 0.4.2 / versionCode 12 candidate.** Native authentication remains H-02 v2 SessionOnly (B); Persistent (A) is not included without an approved token-only restart proof. [Backlog](BACKLOG.md) defines acceptance; [Readiness](READINESS.md) owns the device/live matrix. One coordinator owns shared files, device, build, signing and Git.

## 0.4.1 baseline status

0.4.1 / versionCode 11 was host built and verified only and was not installed on the Poco (`KRTCNJXCR4JZ55OV` was not connected). Source commit `a95d660a13cb27b6876be75d83499152e869480b`, candidate `.cache/release/litapp-0.4.1-arm64-v8a-signed.apk` (4,304,703 bytes, SHA-256 `DD7BE4F29FECD1FAA4AA04DD4CAD400F2C5E772DF03663866BAAD5CEB3F81050`); evidence preserved in [Progress](PROGRESS.md). Latest live evidence remains 0.3.2 SessionOnly (B) acceptance on the exact signed artifact.

| Wave | Work | Exit |
|---|---|---|
| 1. Orient | Verify Git/device state; audit remaining 0.4.1 follow-ups and dead code in source. | Findings recorded; Poco disconnected. |
| 2. Adaptive rail | Implement `AdaptiveLayout.kt` width classes; rail at `>=600dp`, bottom bar below; 640dp content cap, 560dp Reader prose cap; pure tests. | Source compiles; `AdaptiveLayoutTest` passes; device visual open. |
| 3. Details history and cleanup | Restore deeper Details stack after tag search (`DetailsHistoryPolicy.kt`); pure Kotlin `SearchPresetCodec`; remove unused policy models/test-only helpers/counters/duplicate copy; clarify metadata-only restore copy; restricted-list Retry. | Focused tests pass; no auth/download/backup weakening. |
| 4. Independent review | Read-only review of the 0.4.2 diff; resolve confirmed findings and re-check affected paths. | No unresolved blocker/major; findings recorded in [Progress](PROGRESS.md). |
| 5. Candidate and sync | Rust fmt/test/clippy; Gradle debug/lint/R8/release; sign 0.4.2 / versionCode 12 preserving prior APKs; update docs; clean disposable artifacts; commit and push normally. | Signed candidate identity recorded; remaining device/live gates OPEN; REL-01 not granted. |

Do not weaken page-evidence rules, export controls, authentication boundaries or data preservation to make tests pass. Multi-page downloads (DL-01) remain fail-closed until authoritative returned-position evidence exists. Device `KRTCNJXCR4JZ55OV` was not connected during the 0.4.2 pass, so no 0.4.2 install, rendered visual, expanded-width rail, TalkBack, 200% font, landscape, backup/restore, offline or account device check is claimed; those remain OPEN in [Readiness](READINESS.md).

**0.4.2 checkpoint:** source committed at `56d7f2daf4e3eca7d9338a8d8cb3423d5760feae`; signed 0.4.2 / versionCode 12 testing candidate `.cache/release/litapp-0.4.2-arm64-v8a-signed.apk` (4,321,087 bytes, SHA-256 `E00CC37362073C09AE58B0C2CE7D7D64E9287F1AC982B412ACBA734BE270D701`, signer `97890d7f...a94eaa0`, packaged liblitapp_ffi.so `2570512D...81BDC`). Host gates passed (Rust 97 / Clippy 0; JUnit 73 suites / 628 tests; lint 0 errors / 21 warnings / 28 hints; debug and release/R8 chains). Device/live was not run because the Poco was not connected; UI-BASELINE promotion and REL-01 remain open. See [Progress](PROGRESS.md).
