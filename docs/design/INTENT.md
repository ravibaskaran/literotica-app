# Product intent

LitApp is an unofficial, WebView-free Android reader. **Browse starts at Categories and stays in LitApp through Search and Reader.** This build uses bundled samples and does not fetch Literotica directly. Live catalogue, account data and member downloads require verified source and authorization.

## Core journeys

1. **Browse and search:** Choose a category from one unpinned list, or use **Search stories**. The Browse shortcut and bottom Search tab share one [native story search](NATIVE-STORY-SEARCH.md), with native advanced controls, results and Reader. Only confirmed verification can offer a browser action; other guest failures stay native with Retry.
2. **Account:** Tap the control-panel button. Credentials, sign-in, account changes, cookies and challenges remain in the phone browser. An existing session in the same browser/profile can be reused by the browser itself.
3. **Read and organize locally:** Open Library directly to Downloads. Open a stored story and retain private bookmarks, lists, notes and position. Website lists and local lists are separate.
4. **Conditional native expansion:** A native live source and eligible downloads require independent evidence and approval. No fixtures or public links masquerade as live data or downloaded content.

Start work from the [implementation plan](../delivery/IMPLEMENTATION-PLAN.md), [backlog](../delivery/BACKLOG.md) and [canonical UI baseline](UI-BASELINE.md).
