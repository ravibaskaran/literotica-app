# Native Reader and member journeys

**Gated Launch V1 design, not shipped behavior.** The current app has fixture public flows, device reading and browser Account. Live authorization, member reads and the story source are independent gates.

| Route / reference | Target flow and behavior |
|---|---|
| Account entry (MBR-01, 29–30) | Explicit official browser action. Do not collect credentials or embed the form. A supported native authorization response and independent identity check must precede rendering any member rows. Android Back, cancellation and expiry aren't success. |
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
