# Account coverage

**Phase 6.1 correction:** the 0.2.0 implementation uses a list response for verification. This is not independent proof of identity. H-02 requires an authorized identity contract or an explicit unresolved gate. H-03 to H-06 cover durable logout, request ordering, route recovery and isolated retries. Do not expand permissions to satisfy these tests. See the [hardening matrix](../delivery/PHASE-6.1-ACCEPTANCE.md).

## Phase 6 authenticated walkthrough and delivery contract

**Evidence:** owner signed in manually. This was a read-only navigation walkthrough, not an API investigation, app login test or grant of broader access. Only labels and workflow structure are recorded. No names, counts, titles, account identifiers, private URLs or response payloads belong in the repository.

| Observed signed-in website surface | Phase 6 decision | Stories |
|---|---|---|
| My Home > Latest Activity: All Activity, Works Activity, My Activity; My Comments entry | Keep existing Current/Archive publication subset separate. Do not label it All Activity. Use web entry for other filters and comments. | P6-05.1, 05.2 |
| My Authors Activity > Latest Works and News Updates | Distinct from Latest Activity. Native followed-only feed needs verified semantics; otherwise open the website. News Updates label observed, content availability not confirmed. | P6-05.2, 05.3, 05.5 |
| Reading Lists: Favorite Stories, Read Later, custom and other media collections (audio, poems, story games) | Promote supported story collections using stable IDs. Non-story media and edits stay on site. Local queue and lists are independent. | P6-04.1 to 04.4 |
| Favorites and Read Later: search and Date Added control; Favorites menu also showed Title A-Z and Date Published | Use supported search and pagination. Do not infer global sort support or identical options in every collection. Website bulk removal is not a local action. | P6-04.2, 04.3 |
| Following and Followers | Website first. Only add native directories with explicitly authorized read scope and proven responses. No follow/unfollow in app. | P6-05.4 |
| Works: Stories, Audios, Poems, Artworks, Story Games; My Stories showed Published, Drafts, Pending, Sent Back, search, Title A-Z and Download Story Stats | Browser creator tools. Stats action seen, not executed. No private works, exports or publishing in app. | P6-07.1 |
| Series (Beta) > Story Series > Manage Works | Creator management is not Reader series progression. Hand off to site. | P6-07.1 |
| Options: My Profile, My Options, My Notifications | Website settings links only. Local new indicators do not change notification settings. | P6-07.2 |
| Editors Program, Help, New Feedback, My Feedback and FAQ | Browser support links. Feedback destinations observed in navigation only. No composer or message inspection. | P6-07.3 |

**Capability rule:** current native scope below remains the ceiling until an authorized contract is confirmed. A visible link, a browser fragment, a public profile count or a successful browser session is not a native read contract. Do not enumerate endpoints or inspect browser storage. Unknown capability means labelled website access through the verified parent or [Control Panel root](https://www.literotica.com/my/). No hidden native requests. Record native, browser, unsupported and unverified outcomes separately.

Browser routes observed under the official /my/ parent include #/activity/all, #/activity/latest_works, #/lists, #/lists/favorite-stories, #/following, #/works/stories/published, #/series/stories, #/user/profile and #/editors/editors. Revalidate typed destinations before enabling links, never interpolate arbitrary user input. Site sign-in and app sign-in are independent.

Public references: [Control Panel](https://www.literotica.com/faq/control-panel), [My Home](https://www.literotica.com/faq/control-panel/my-home), [Favorites visibility](https://www.literotica.com/faq/control-panel/my-favorites), [Reading Lists](https://www.literotica.com/faq/control-panel/my-reading-lists), [Following](https://www.literotica.com/faq/control-panel/my-following).

## Existing native scope before Phase 6

**Today:** `LiveAccountScreen.kt` supports native `auth.literotica.com` sign-in (`TokenVault` AES-GCM encrypted JWT in `AndroidKeyStore`, with passwords kept strictly in-memory for the sign-in request), read-only published-story Activity (`Current` / `Archive`), and searchable/paginated read-only Website Lists, alongside an explicit pinned browser link (`https://www.literotica.com/my/`) for site writes, registration, recovery, and account changes.

| Capability | Launch V1 contract & current implementation |
|---|---|
| Credentials, sign-in prompt, verification, recovery, site logout | Native sign-in (`auth.literotica.com`) obtains a JWT without saving passwords to disk; registration, password recovery, and control-panel mutations stay on `literotica.com` in the browser. |
| Activity | Authorized reads only: current and archived published-story events, with pagination and refresh. Not the website's full activity surface. |
| Website Lists | Authorized read-only index and searchable, paginated entries. A read scope never enables membership or list writes. |
| Creator, Following, profile, notifications and mutations | Website-only, including publishing, feedback and list edits. No first-release native coverage. |
| Local Library | Device lists, bookmarks, positions and retained eligible copies are separate from site data. Sign-out or expiry never erases them. Backups do not contain account feed/list responses. |

RR-08 and RR-11 in the [backlog](../delivery/BACKLOG.md) define evidence and acceptance. If authorization is cancelled, expired, switched or unavailable, suppress native private content and keep the browser and local Library usable. The [member flows](NATIVE-READER-ACCOUNT-FLOWS.md) are gated, not a feature claim.
