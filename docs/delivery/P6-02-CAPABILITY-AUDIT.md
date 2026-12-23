# P6-02.1 Member capability audit

**Historical audit:** H-02 reopens independent identity verification. Do not treat list availability as authenticated identity. Use the [current acceptance matrix](PHASE-6.1-ACCEPTANCE.md).

**Scope:** read-only host audit of the existing login, session, identity, published-story Activity and Website Lists implementation plus the approved Phase 6 documents. No live account, app run, browser storage inspection, endpoint probing or private response capture was used. This report records sanitized behavior and gaps only.

## 1. Login, verification and stored session

**Current code path (trace):**

1. `LiveAccountScreen` collects username and password in memory and calls `AppState.signInMember`. Password state is cleared before the request; no password is written to disk.
2. `LiteroticaApiClient.login(username, password)` clears the in-memory auth cookie jar, then `POST`s JSON `{ "login": ..., "password": ... }` to `https://auth.literotica.com/login`.
3. On HTTP 200 it `GET`s `https://auth.literotica.com/check?timestamp=<epochSeconds>` with the same in-memory cookie jar. The cookie jar is cleared immediately after the check call, whether or not a token was returned.
4. The response body is treated as a raw JWT and passed to `parseJwtSession(jwt, fallbackUsername)`. The client splits on `.`, Base64-decodes the payload claim, requires numeric `sub > 0`, reads `exp` (default `0`), and reads `username`, then `name`, then the entered username as fallbacks. There is no local signature verification in this parser.
5. `AppState.signInMember` stores the resulting `MemberSession` in memory and saves it through `TokenVault.save`, which encrypts the JWT, `userId`, `username` and `exp` with AndroidKeyStore AES-GCM. No password or cookie is stored in the vault.

**Supported:** native sign-in against `auth.literotica.com`, JWT acquisition via `/check`, encrypted vault persistence, sign-out `POST` to `auth.literotica.com/session/logout` with the JWT `Authorization` header, and local clearing even if logout fails. Browser sign-in is independent.

**Unknown / gap:** no document or code path defines a token refresh or renewal endpoint. There is no documented way to exchange an expired or near-expiry JWT without re-entering credentials. No browser-to-app session transfer is documented or allowed.

## 2. Expiry, restoration and failure semantics

**Current code path (trace):**

- `MemberSession.isExpired(nowEpochSeconds)` returns true only when `expiresAtEpochSeconds > 0` and `now >= exp`. A missing or zero `exp` claim is therefore not locally treated as expired.
- On `AppState` initialization, a vaulted session is restored only if it is not expired; otherwise `TokenVault.clear()` runs and `memberSession` stays null.
- Before Activity, list-index and list-entry loads, `AppState` checks `session.isExpired()` and clears member private state with a re-login message when expired.
- A `401` from Activity or list loads clears member private state and shows the session-expired message.
- `signOutMember` clears member state locally first, then calls remote logout with the previous JWT. Local Library data is untouched. `clearMemberPrivateState` clears session, Activity, list index, selected list, list entries and errors, and clears the vault.
- `403` / Cloudflare challenges surface a manual verification flow plus an explicit pinned browser link; there is no automatic challenge bypass.

**Supported:** local expiry check when `exp` is present and positive, vault restore guard, 401 invalidation, local sign-out, private member state clearing, preservation of local Library.

**Unknown / gap:** missing `exp` handling is permissive; no clock-skew policy, refresh, grace period or server-side session revocation confirmation is documented. `LiveAccountScreen`/`AppState` do not confirm session validity with a documented server identity call beyond `/check` at login. This remains a P6-01 reliability area.

## 3. Identity confirmation

**Current code path (trace):**

- Identity fields come from the decoded JWT payload (`sub`, `exp`, `username`/`name`) with the entered username as fallback.
- `LiveAccountScreen` displays `session.username` or `Member #<userId>`.
- No separate documented identity endpoint or server-confirmed profile response is used to confirm that the decoded claims belong to the signed-in member.

**Supported:** account-scoped path construction uses `session.userId` for lists, and the Authorization header carries the member JWT.

**Unknown / blocker:** decoded claims alone cannot be treated as independent identity confirmation because the client does not validate the token signature and the claims are client-readable. There is no documented confirmation method in the approved evidence. A missing confirmation method is a blocker, not authority to probe endpoints, scrape HTML or claim verification. Identity confirmation should be treated as unverified beyond the login response until an approved documented method exists.

## 4. Published-story Activity

**Current code path (trace):**

- `LiteroticaApiClient.fetchActivity(jwt, archived, lastId, limit)` calls `GET` on `api/3/activity/wall` (Current) or `api/3/activity/old/wall` (Archive) with `Authorization: <jwt>`.
- Parameters: `chunked=1`, `limit` coerced to `1..50` (default `25`), and `last_id` when a non-blank cursor is supplied.
- Only rows with `action == "published-story"` and a `what` submission object are kept. Audio submissions are excluded. Each row maps to `LiveActivityRow(id, when, actorName, submission)` with `id` from row id or submission id, timestamp from `when`, actor from `who.username` or submission author.
- `AppState.loadMemberActivity` uses the last loaded row id as the next cursor, merges pages with `distinctBy { id }`, and sets `hasMore` only when the response was non-empty and the list grew.
- `LiveAccountScreen` offers Current and Archived tabs plus refresh and Load more, all within the published-story subset. It does not label this All Activity.

**Supported:** authorized read-only Current and Archived published-story events, bounded page size, cursor-style continuation, ID deduplication, audio exclusion, refresh, and stopping when a page is empty or adds no new IDs.

**Unknown / gap:** only the `published-story` event shape and the documented `last_id` continuation are known. Other event types, the meaning of an empty page that contains only unsupported events, duplicate or non-monotonic cursors, tie ordering, and server-side archive versus filter semantics are unconfirmed. The implementation stops on an empty/grown-false page; P6-05.1 still needs honest separation between raw feed progress and supported publication events.

## 5. Website Lists

**Current code path (trace):**

- `fetchUserLists(jwt, userId)` calls `GET api/3/users/<userId>/lists` with `Authorization: <jwt>` and excludes `submission_type` values `poem`, `audio`, `illustra` and `sg`. Remaining entries map to `LiveUserList(id, title, urlName, description, storiesCount, isPrivate)` where `isPrivate` is true only when `is_private == 1`.
- `fetchUserListItems(jwt, userId, listUrl, query, page)` calls `GET api/3/users/<userId>/lists/<listUrl>` with query `params` containing `s` (search), `page` and fixed `sort=dateadd`. Response parsing reads `list`, `works.data[]`, `works.meta.current_page`, `last_page` and `total`; audio items are filtered out.
- `AppState` and `LiveAccountScreen` keep list index, selected list, query, current page, last page and items in memory only; member responses are not exported in backups.

**Supported:** read-only list index for supported story submission types, search by `s`, page navigation with `current_page`/`last_page`, and read-only list entries. Visibility is represented only as the observed `is_private == 1` flag.

**Unknown / blocker for broader claims:** stable list identity and classification of Favorite Stories, Read Later and custom story lists by type/ID (not localized titles) is not yet verified in code or documentation; P6-04.1 owns that. Global sort options beyond `dateadd` (for example Title A-Z or Date Published), renamed lists, unknown privacy values, list membership writes, list creation/editing, and non-story media collections are not native-supported. Unsupported/media/edit paths must stay browser-only.

## 6. Scope and permission matrix

| Surface | Evidence status | Native delivery | Unknown or blocker |
|---|---|---|---|
| Sign-in via `auth.literotica.com` + `/check` | Documented and implemented | Native auth, encrypted JWT only | No refresh/renew endpoint documented |
| Expiry / 401 / logout | Implemented in client/state | Native state clearing and best-effort logout | Missing/zero `exp`, clock skew and server revocation confirmation undocumented |
| Identity confirmation | JWT claims parsed from `/check` | Display only; not independent confirmation | Decoded claims alone are insufficient; no documented confirmation endpoint; missing confirmation is a blocker, no probing |
| Published Activity Current / Archive | Documented and implemented | Native read-only | Only `published-story` events and `last_id` pagination semantics confirmed |
| Activity All / Works / My Activity / My Comments | Website walkthrough only | Browser | No authorized native scope or response meaning |
| Authors Activity Latest Works | Website walkthrough only | Conditional native default off; browser unless verified followed-only | No authorized followed-only scope, source, response meaning, isolation or live evidence |
| Authors Activity News Updates | Label observed, content unconfirmed | Browser | No scope, no confirmed content availability, no observed fragment |
| Website Lists index and supported entries | Documented and implemented | Native read-only | Stable type/ID classification for Favorite Stories and Read Later unverified |
| Favorite Stories / Read Later / custom story lists | Existing lists endpoint, walkthrough labels | Native read-only story lists; browser fallback for missing/edited/unsupported | Classification by stable IDs, renamed lists, exact shortcut routes and privacy semantics unverified |
| Non-story media collections and list edits | Walkthrough only | Browser | No native scope; no list write scope |
| Following / Followers | Walkthrough only | Browser-first; conditional native default off | No authorized read scope, proven responses, pagination or separate Followers route |
| Works creator tools (Published, Drafts, Pending, Sent Back, stats) | Walkthrough only | Browser | No native scope; stats action seen but not executed; only Published fragment observed |
| Series (Beta) management | Walkthrough only | Browser | Creator management is not Reader series progression |
| Profile / Options / Notifications | Walkthrough only | Browser | No native settings/notification scope; only Profile fragment observed |
| Editors Program / Help / FAQ / Feedback | Walkthrough and public HelpDirectory links | Browser | Feedback destinations observed in navigation only; no composer or message inspection |
| Published story read / open / queue / local save / download policy | Existing local app behavior | Native local actions | Never a site write; download eligibility still follows existing policy |
| Site writes, comments, ratings, following, feedback, list mutations | Explicitly out of Launch V1 | Unavailable natively; browser-only | No native write permission |

## 7. Browser handoff constraints confirmed

- Verified Control Panel root: `https://www.literotica.com/my/`.
- Observed official `/my/` fragments recorded in `docs/design/ACCOUNT-COVERAGE.md` line 21 are the only control-panel fragments approved for typed browser destinations: `#/activity/all`, `#/activity/latest_works`, `#/lists`, `#/lists/favorite-stories`, `#/following`, `#/works/stories/published`, `#/series/stories`, `#/user/profile`, `#/editors/editors`.
- Destinations without an observed route must use the typed Control Panel root or an already verified public HelpDirectory URL (for example `https://www.literotica.com/faq/`), never an invented fragment or arbitrary user input.
- Unknown or missing capabilities fall back to the labelled Control Panel root; no hidden native request is made and no endpoint is probed.

## 8. Blockers and next gates

1. **Identity confirmation blocker:** no approved independent confirmation method; do not treat decoded JWT claims as verified identity and do not probe endpoints.
2. **Renewal unknown:** no documented refresh/renew contract; continue to require re-login after expiry and never invent a refresh call.
3. **Broader activity and author-update scopes missing:** latest-works followed-only scope, Following/Followers reads, full All Activity, Works Activity, My Activity, My Comments and News Updates have no authorized native contract.
4. **List classification gap:** stable IDs/types for Favorite Stories and Read Later and full sort/privacy semantics remain for P6-04.1; unsupported media and edits stay browser-only.
5. **Creator/settings/support/feedback remain browser-only:** only observed fragments and verified public HelpDirectory links may be used.
6. **Sanitization:** this audit contains no credentials, tokens, cookies, account identifiers, private URLs, counts, titles, reading history or response payloads.
