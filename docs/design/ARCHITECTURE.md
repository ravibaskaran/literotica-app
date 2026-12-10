# Android architecture

Compose owns Categories, feeds, Search, Reader, Downloads and the Account entry. The Rust core and SQLite own local reading data. Browser rendering and sessions stay outside LitApp.

| Component | Responsibility | Boundary |
|---|---|---|
| Native Browse and Search | Browse’s story-search shortcut and bottom Search share one query, advanced-filter, results and paging flow. Category navigation is independent. | Current build uses bundled samples only. Only separately approved live data may replace the fixture source. See [Story Search](NATIVE-STORY-SEARCH.md). |
| Phone browser | Sign-in, control panel and any future confirmed verification | Explicit tap only. Returning preserves local navigation but does not verify sign-in or authorize a native request. |
| Deferred media | Keep existing Audio and Poetry data and developer fixtures without exposing their routes in normal navigation. | No embedded website player; media access and offline retention are separate gates |
| Native Reader and Library | Local works, covers, reading position, bookmarks, notes, device lists, search and preferences | No website mutations, cookie copying, or site logout side effects |
| Rust, JNI and SQLite | Identity, local storage, migrations, staged file integrity and reader anchors | No implicit network or browser authority |
| Future native public/member integration | Only if source, permission and acceptance gates are established | Separate rule and manifest approval before direct Internet access or approved account scopes |

## Browser boundary

The only browser destination exposed by this build is the pinned control panel. App navigation does not resolve user-supplied redirects. If no handler exists, keep the user in the app with an actionable message. Do not inspect browser cookies, infer signed-in flags, record private paths, or inject scripts. Internet and network-state permissions remain declared but unused for guest fetching. A confirmed challenge and browser return policy must be verified with any future source; see [guest recovery](LIVE-FIRST-OFFLINE-FLOW.md).

## Local data

Preserve app storage across upgrades. Save and resume only verified local generations without mixing story versions. Website sign-out does not remove local reads or preferences. Follow [Member reading and offline access](MEMBER-READING-V1.md) before implementing source-bound download, retention or reconnect refresh. Use [Canonical UI baseline](UI-BASELINE.md) for visual work.

Completed eligible copies have no app-imposed expiry and open without source validation. A failed or permanently missing source cannot invalidate the current local generation.
