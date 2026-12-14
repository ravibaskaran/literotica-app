# Native Reader and member journeys

**Live-wired in `c20ee25`; live handset verification open.** Native public flows (`EndpointConfig.kt` + `LiteroticaApiClient.kt`) and read-only member Account flows (`LiveAccountScreen.kt`, `TokenVault.kt`, `AppState.kt`) are now implemented per `intent.reset.md` and `REQUIREMENTS-RESET.md`. Real handset testing with live credentials (`LIVE-PHONE-TEST-CHECKLIST.md`, RR-11) remains open.

| Route / reference | Implemented flow and boundary |
|---|---|
| Account entry (`LiveAccount`, 29–30) | Supports native `auth.literotica.com` sign-in (`TokenVault` AES-GCM encrypted JWT, no plaintext password persisted) plus explicit pinned browser launch (`https://www.literotica.com/my/`) for registration, recovery, and site writes. Expiry/sign-out clears native member lists/activity while preserving local Library data. |
| Activity (MBR-02, 31) | Within Account after verified identity, show **Published stories** with **Current** and **Archive**. Refresh and page until the eligible stream ends. Ignore unsupported event types without exposing private raw data. Loading, verified empty, denied/expired and refresh error are distinct. No broader all-activity, following or personal events feed. |
| Reading Lists (MBR-03, 32) | **Account → Reading lists** → authorized website list → searchable paginated story entries. Show visibility only if verified. Keep list and scroll on Reader/Back; distinguish unavailable work, valid empty, and failure. Never show a write affordance. |
| Reader and family navigation (LOCAL-READ/LOCAL-WORK) | Stable identity shared by public/member story opens; direct Reader on ordinary result taps. Contents addresses a part of one local work. Similar, ordered series works and author works reuse native Details and directory patterns. |
| Device saves vs site changes | Device lists and offline copies remain in Library. Website list edits and any other site mutations are browser-owned. Creator and media reference panels are not Launch V1 implementation targets. |

The member concepts [light](mockups/native-member-journeys-light.png) and [dark](mockups/native-member-journeys-dark.png) are review material. Older broad Activity or write controls in them do not define scope. Approve narrowed states using the [UI baseline](UI-BASELINE.md) before coding visual changes.

## Data and sync

- Obtain independent identity, Activity and Lists permission before implementing live flows. Member data is online-only by default; do not use it in backups, logs, captures or fixtures.
- Cancel or ignore stale work on account switch, sign-out or expiry. Current account identity and request sequence must match the response. Preserve independently eligible local downloads and lists.
- Use supported cursor semantics to avoid replay or infinite paging. An unsupported item is not a tappable story row. Test empty filtered batches, cursor boundaries and duplicate IDs.
- Use [Backlog RR-08/RR-11](../delivery/BACKLOG.md) and [live acceptance](../delivery/LIVE-PHONE-TEST-CHECKLIST.md). Website-only observations and fixture screenshots do not prove native integration.
