# Member reading and offline access

Live member reading belongs to the phone browser. Opening a website link does not download a story to LitApp, grant an app session or authorize retention. Native member reading and refresh stay gated on a permitted source and separate scope approval.

Reader and Library remain native for local content. A future download must verify eligibility, canonical source URL, attribution and part order, publish complete checked generations atomically, and keep failed refreshes from replacing valid copies. A future reconnect refresh uses the canonical original URL only where permitted and approved.

**Completed downloads do not expire.** Once an eligible copy is fully saved, Reader opens it from local storage without checking the source URL or requiring a site session. A missing or inaccessible source, including HTTP 404 or 410, only stops refresh; it does not hide, expire, or replace the last valid copy. A reader can remove a copy explicitly. This local behavior does not grant permission to acquire or retain site content.

Keep local bookmarks, notes, reading history, app settings and device lists independent. Account switch and sign-out do not erase them. See [backlog](../delivery/BACKLOG.md) and [local data recovery](../delivery/LOCAL-DATA-RECOVERY.md).
