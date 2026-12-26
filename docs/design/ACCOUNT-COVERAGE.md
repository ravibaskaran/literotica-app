# Account scope and states

## Proposed native-first refinements (MX-01 to MX-05, not shipped)

[Backlog acceptance](../delivery/BACKLOG.md#follow-up-native-member-experience-and-lean-qa) distinguishes website-sourced data displayed natively from actions that actually leave LitApp. Prefer native supported reads and local actions. Following and Tools currently lead to browser actions. Make those secondary, never automatic. A signed-in app session does not sign the browser in. Keep website writes, unsupported media and unproven reads outside the app. No persistent login or new endpoints are authorized by these stories.

**0.4.7 host status:** MX-01..04 are implemented and host-tested (device checks OPEN): sign-in content clear and pending-route discard on failed/expired verification, per-archive and Collections parent scroll anchors with session-scoped plain remember, native-first Home/Activity/Collections and Website tools grouping, one destination/sign-in label policy, local list filter/dedupe/states, restricted/interrupted shortcut browser fallback. MX-05 remains blocked on missing first-party evidence: Following (no approved authenticated endpoint/paging/error contract), Authors Activity Latest Works/News Updates (no approved feed contract; news returns 405), broader activity filters (no endpoints for All/Works/My Activity/Comments), and member profile reads (public /authors/<uid> is not a self-profile contract). Named website actions remain; no endpoints were invented or scraped.

**0.4.13 native Collections work:** Favorite Stories and Read Later are native read-only collections and no longer wear Website/read-only labels. Custom user-created story reading lists open inside LitApp when the list index has a valid stable slug/id: explicit story/stories lists are native immediately; a valid custom list with missing or unrecognised media type is unresolved rather than confirmed non-story, and one bounded existing authenticated list-detail request resolves its contents on tap. Returned list identity is validated against the selected positive ID/slug; missing/unsafe slugs, conflicting IDs, malformed works data, missing item media type and invalid story entries fail closed. Known non-story media (poem/audio/artwork/image/story-game families) stay under the secondary On Literotica group with explicit website actions; unknown item types are never opened as stories. Native pages show only proven readable story rows with honest hidden-item counts, keep local search/sort/paging/Reader return, and never auto-open the website for pending, interrupted, restricted or failed requests. Favorite Poems remains external pending first-party poem-list evidence; website collection edits/mutation remain browser-only.

**0.4.1-0.4.2:** [H-02 v2](../delivery/NATIVE-INTEGRATION-EVIDENCE.md) native **SessionOnly (B)** session (process memory only; cold restart returns to guest); Persistent (A) is not included. The signed-in Account home is a compact native dashboard with colourful Favorites / Read Later / Activity / My Lists destination chicklets and a visible Sign out. Account navigation uses `state.memberSection` as the single authoritative section; collection loads distinguish NotRequested / Loading / Loaded / Empty / Interrupted / Failed / Restricted / ChallengeRequired so an interrupted or failed request never renders as an empty list.

| State | Action |
|---|---|
| Checking | Show progress. No private data, login form or destructive control. Resolve failures explicitly. |
| Guest | Primary native Sign in and continue reading. No generic Control Panel button, auto-launch or removal for absent records. |
| Locked or unreadable record | Explain the distinction, offer retry for transient errors and confirmed local-only removal. Announce outcome once. |
| Sign-in available | Native credentials with password visibility, validation, busy and cancel states. Only A offers persistence. Manual verification returns to entry, never replays passwords. |
| Signed in | Status, compact 2x2 destination dashboard (Favorites, Read Later, Activity, My Lists), Continue reading, Latest activity preview, grouped Website tools and visible Sign out. Every destination row carries a Website or On this device badge; never present a typed or decoded name as verified. |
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

**Capability rule:** the native scope above remains the ceiling until an authorized contract is confirmed. A visible link, a browser fragment, a public profile count or a successful browser session is not a native read contract. Do not enumerate endpoints or inspect browser storage. Hide unknown actions. Offer specific approved destinations only under secondary Website tools, never a generic parent fallback. No hidden native requests. Record native, browser, unsupported and unverified outcomes separately.

Browser routes observed under the official /my/ parent include #/activity/all, #/activity/latest_works, #/lists, #/lists/favorite-stories, #/following, #/works/stories/published, #/series/stories, #/user/profile and #/editors/editors. Revalidate typed destinations before enabling links, never interpolate arbitrary user input. Site sign-in and app sign-in are independent.

Public references: [Control Panel](https://www.literotica.com/faq/control-panel), [My Home](https://www.literotica.com/faq/control-panel/my-home), [Favorites visibility](https://www.literotica.com/faq/control-panel/my-favorites), [Reading Lists](https://www.literotica.com/faq/control-panel/my-reading-lists), [Following](https://www.literotica.com/faq/control-panel/my-following).

## Member navigation

- Account entry (29–30): explicit native submission, no password retention or replay; the form masks and clears the password after submit, cancel or failure and does not keep visibility in saved state. B lasts for this process only. A alone offers encrypted Remember after proven restart support. Website sessions remain separate. In-session collection query drafts survive rotation but never process death, logout or account switch. Activity and Lists load independently under the active generation so one failure does not block the other.
- Activity (MBR-02, 31)  Within Account after fresh sign-in or successful revalidation, show **Published stories** with **Current** and **Archive**. Refresh and page until the eligible stream ends. Ignore unsupported event types without exposing private raw data. Loading, verified empty, denied/expired and refresh error are distinct. No broader all-activity, following or personal events feed.

Resolve pending section and stable list ID only for the same active session. Keep search, sort, paging and Reader return context. Surface browser launch errors on every branch. Back never implies a website change. Keep local indicators separate from site notifications. Use the [route registry](UI-BASELINE.md) for all paired references.

## Post-audit acceptance

[AC-01 to AC-04](../delivery/BACKLOG.md) refine rather than expand read permissions. Home previews Current independently of Archive. A collection tap remains scoped to its session until resolved or cancelled. Session invalidation takes precedence over retries and late results. Recent website destinations are memory-only and cleared on session end. Local Resume is not imported website history. No persistent login without NA-07 evidence.
