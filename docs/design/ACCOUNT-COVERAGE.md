# Account scope and states

**0.3.1:** Native login is disabled in production and stays fail-closed. Host-tested hardening covers section-401 quarantine across Activity recreation, unified verification decisions for fresh sign-in/foreground retry/cold restore, explicit opt-in before any Persistent save, failed-save warnings without claiming a saved login, and expanded account lifecycle tests for guest, removal/failure, rotation, expiry, account switch and logout during verification. Authentication remains reachable as neither A nor B because independent identity proof and restart proof are blocked. A saved login is not proof of an active session. App and browser sessions are separate. [Authentication evidence](../delivery/NATIVE-INTEGRATION-EVIDENCE.md) defines what can unlock these states.

| State | Action |
|---|---|
| Checking | Show progress. No private data, login form or destructive control. Resolve failures explicitly. |
| Guest, unavailable | Short explanation, usable Library and explicit website access. Do not show removal with no saved record. |
| Locked or unreadable record | Explain the distinction, offer retry for transient errors and confirmed local-only removal. Announce outcome once. |
| Sign-in available | Native credentials with password visibility, validation, busy and cancel states. Only A offers persistence. Manual verification returns to entry, never replays passwords. |
| Verified | Show confirmed identity, scoped Activity, Favorites, Read Later and Lists. Support visible Sign out on hub and detail. |
| Denied or expired | Distinguish restricted section from invalid session. Lock private views when uncertain. Retry only the original current action. |
| Signed out | Discard private state, jobs and navigation immediately. Separate local removal from remote best-effort logout. Preserve device lists, history and saved works. |

## Control Panel boundaries

**Evidence:** owner signed in manually. This was a read-only navigation walkthrough, not an API investigation, app login test or grant of broader access. Only labels and workflow structure are recorded. No names, counts, titles, account identifiers, private URLs or response payloads belong in the repository.

| Observed signed-in website surface | App behaviour |
|---|---|
| My Home > Latest Activity: All Activity, Works Activity, My Activity; My Comments entry | Keep existing Current/Archive publication subset separate. Do not label it All Activity. Use web entry for other filters and comments. |
| My Authors Activity > Latest Works and News Updates | Distinct from Latest Activity. Native followed-only feed needs verified semantics; otherwise open the website. News Updates label observed, content availability not confirmed. |
| Reading Lists: Favorite Stories, Read Later, custom and other media collections (audio, poems, story games) | Promote supported story collections using stable IDs. Non-story media and edits stay on site. Local queue and lists are independent. |
| Favorites and Read Later: search and Date Added control; Favorites menu also showed Title A-Z and Date Published | Use supported search and pagination. Do not infer global sort support or identical options in every collection. Website bulk removal is not a local action. |
| Following and Followers | Website first. Only add native directories with explicitly authorized read scope and proven responses. No follow/unfollow in app. |
| Works: Stories, Audios, Poems, Artworks, Story Games; My Stories showed Published, Drafts, Pending, Sent Back, search, Title A-Z and Download Story Stats | Browser creator tools. Stats action seen, not executed. No private works, exports or publishing in app. |
| Series (Beta) > Story Series > Manage Works | Creator management is not Reader series progression. Hand off to site. |
| Options: My Profile, My Options, My Notifications | Website settings links only. Local new indicators do not change notification settings. |
| Editors Program, Help, New Feedback, My Feedback and FAQ | Browser support links. Feedback destinations observed in navigation only. No composer or message inspection. |

**Capability rule:** the native scope above remains the ceiling until an authorized contract is confirmed. A visible link, a browser fragment, a public profile count or a successful browser session is not a native read contract. Do not enumerate endpoints or inspect browser storage. Unknown capability means labelled website access through the verified parent or [Control Panel root](https://www.literotica.com/my/). No hidden native requests. Record native, browser, unsupported and unverified outcomes separately.

Browser routes observed under the official /my/ parent include #/activity/all, #/activity/latest_works, #/lists, #/lists/favorite-stories, #/following, #/works/stories/published, #/series/stories, #/user/profile and #/editors/editors. Revalidate typed destinations before enabling links, never interpolate arbitrary user input. Site sign-in and app sign-in are independent.

Public references: [Control Panel](https://www.literotica.com/faq/control-panel), [My Home](https://www.literotica.com/faq/control-panel/my-home), [Favorites visibility](https://www.literotica.com/faq/control-panel/my-favorites), [Reading Lists](https://www.literotica.com/faq/control-panel/my-reading-lists), [Following](https://www.literotica.com/faq/control-panel/my-following).

## Member navigation

- Account entry (`LiveAccount`, 29–30)  Supports native `auth.literotica.com` sign-in (`TokenVault` AES-GCM encrypted JWT, no plaintext password persisted) plus explicit pinned browser launch (`https://www.literotica.com/my/`) for registration, recovery, and site writes. Expiry/sign-out clears native member lists/activity while preserving local Library data.
- Activity (MBR-02, 31)  Within Account after verified identity, show **Published stories** with **Current** and **Archive**. Refresh and page until the eligible stream ends. Ignore unsupported event types without exposing private raw data. Loading, verified empty, denied/expired and refresh error are distinct. No broader all-activity, following or personal events feed.

Resolve pending section and stable list ID only for the same verified member. Keep search, sort, paging and Reader return context. Surface browser launch errors on every branch. Back never implies a website change. Keep local indicators separate from site notifications. Use the [route registry](UI-BASELINE.md) for all paired references.
