# Implementation readiness

**Current scope:** Native guest fixture flow and Downloads-first Library, with an explicit browser launch for Account. No WebView or direct site networking.

| Gate | State |
|---|---|
| Host | Browser routes, source boundary, packaged permission, Android and Rust tests, lint and debug APK verification passed. See [Progress](PROGRESS.md). |
| Android | Fixture discovery and reading, offline reopen, dark Search/Advanced and the browser handoff/return passed. TalkBack, large text, and the read-only signed-in browser session checks remain open. Live guest filters and sorts remain source-gated. |
| Native public content | E8-S06/S07 blocked by [source verification](PUBLIC-FOCUS-SOURCE.md). |
| Native Story Search | E8-S10 fixture flow implemented and handset-tested. The [live browser form inventory](../design/NATIVE-STORY-SEARCH.md) is recorded. Native live access and behavioral parity remain source-gated. |
| Native account and offline | Await [verified contracts](NATIVE-INTEGRATION-EVIDENCE.md) and separate authorization and retention decisions. |
| Distribution | [Release readiness](RELEASE-READINESS.md) records outstanding package, device and signing checks. |

Use [Backlog](BACKLOG.md) and the [canonical UI baseline](../design/UI-BASELINE.md). Do not use the phone without the owner making it available.
