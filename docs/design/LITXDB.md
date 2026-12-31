# LitApp | LitXDB native search research

30 December 2026 · Independent research for 0.6.0 · Owner approved 0.6.0 development

**Decision: plan native search assuming third-party use is permitted.** No operator outreach or permission milestone is required for implementation. This is the owner's planning assumption, not independently verified authorisation. The [LitXDB website](https://litxdb.com/) returned structured JSON for guest searches and filters. Use the existing Reader for verified official stories.

**Terms and switching:** ask each user once in LitApp's own terms to confirm "I'm 18 or older" and explain the automatic handoff. Acceptance alone stays on the device. Choosing LitXDB triggers only the affirmative status where supported, without another LitApp prompt. Neither exact age nor birth date is collected. Searching is a separate action. The browser evidence below does not show how LitXDB accepts an age confirmation. LX-02 verifies this rather than assuming a field exists.

[User stories and acceptance criteria](../delivery/UX-0.6.0.md) · [Sequenced backlog](../delivery/BACKLOG.md) · [Implementation and test plan](../delivery/IMPLEMENTATION-PLAN.md)

## Evidence from the browser

Method: isolated signed-out session, normal search controls and passive inspection of the resulting requests. No direct replay, login, browser credentials, app traffic, story text or stored raw network captures. Observations apply to this session, not guaranteed service behaviour. [About](https://litxdb.com/about) establishes discovery as the site's purpose. No message was sent.

| Browser action | Observed call | Proposed native use |
|---|---|---|
| Search, change filters, change sort, next page | POST /api/search, HTTP 200 | Bounded search and paging |
| Populate categories | GET /api/categories, HTTP 200 | Category selection |
| Type a tag | GET /api/tags?q=…, HTTP 200 | Optional tag suggestions |
| Type an author prefix | GET /api/authors?q=…, HTTP 200 | Optional author suggestions |

The three lookup responses contained name and count fields. Suggestion calls can disclose partial input. Do not mirror account, activity, replay, analytics or timing requests. Test standalone behaviour separately.

### Tested search changes

| Change | Request observation | Response observation |
|---|---|---|
| First page, no keyword | v = 1, page = 0, page_size = 25, sort = ["rating"] | 23 of 25 rows had an official story URL with matching slug. Two were flagged hosted and did not match. |
| Keyword lighthouse | q = "lighthouse" | 283 total; 25 of 25 sampled URLs matched |
| Add 4-9 pages | words.min = 12250, words.max = 33249 | 113 total |
| Select newest | sort = ["newest"] | 113 total |
| Next | page = 1, same filters | 25 returned, 113 total |
| Minimum four stars | min_rating = 4, page reset to 0 | 112 total |
| Include all chapters | words.series = true | 102 total |
| Tag groups and category | Two include groups with distinct logic; categories.include = ["Romance"] | Valid empty result with total 0 |
| Change sort and exclude tag | sort = ["views"], tags.exclude = ["winter"] | Search request observed |

[Reopen the public example](https://litxdb.com/#s=lighthouse&pages=4-9&sort=newest). The URL fragment describes browser state. It is not the search API. Counts can change. A single observed page preset does **not** establish a general conversion rule, actual Literotica page counts or offline eligibility. Prefer exact word bounds initially.

### Example of observed request shape

Normalised from a single UI-generated request. This is evidence, not a command to replay. No credentials or operational headers are included.

~~~json
{
  "v": 1,
  "q": "lighthouse",
  "tags": {
    "include": [
      {"tags": ["ocean"], "logic": "and"},
      {"tags": ["travel"], "logic": "or"}
    ],
    "exclude": ["winter"]
  },
  "authors": {"include": [], "exclude": []},
  "categories": {"include": ["Romance"], "exclude": []},
  "min_rating": 4,
  "words": {"min": 12250, "max": 33249, "series": true},
  "sort": ["views"],
  "page": 0,
  "page_size": 25
}
~~~

**Response:** total and results plus optional search metadata. Observed item keys include slug, url, site, title, description, author, category, tags, rating, rating_count, views, favorites, word_count, series_words, published, chapter, hosted and gone. Treat provider data as untrusted hints. Discard irrelevant fields and provider tracking identifiers. A story_text flag is not evidence of an authorised prose API.

**Not established:** permission, supported endpoint/version, guest access outside a browser, age requirements, mandatory attribution, rate limits, retention, update frequency, language coverage, exact keyword semantics, logic between groups, nonempty author selections, nonempty category exclusions and every sort variant. No comparison of search quality is claimed.

## Build order

1. Begin LX-01 (one-time local confirmation) and LX-03 (provider abstraction) together. No third-party application or account required to start.
2. Validate the actual age mechanism inside LX-02. Never invent a request, replay a browser cookie or bypass a provider check. Keep normal project rules for the scoped network change, live verification and release. The current AGENTS.md remains unchanged until the narrow LitXDB network policy exception is explicitly confirmed; keep live provider transport inactive until then.
3. Deliver the native selector and search behind eligibility checks. Test the unavailable case without affecting official search or the Library.

## 0.6.0 implementation status and staged enablement (frozen candidate fe2d4da)

- `LX-01` local confirmation record, versioned disclosure and scope storage are implemented; UI entry points exist in Privacy and Saved searches (initially unchecked confirmation). No age number, DOB, identity or account data is stored; backup excludes app preferences.
- `LX-02` production remains fail-closed: `litxdbProviderEnabled=false`, `LITXDB_LIVE_NETWORK_POLICY_APPROVED=false`, `UnsupportedLitxdbAgeHandoff`. A real age-handoff mechanism is **not verified**; no endpoint or field was invented. Withdrawal clears and blocks immediately; no transmission occurs on acceptance, decline, restore, switch or preset open.
- `LX-03..LX-10` provider seam, isolated client/parser, LitXDB filter UI, explicit lookups, engine-scoped preset codec and official resolution are host-implemented and unit-tested. Official Literotica search remains the default and is unchanged.
- Live enablement remains **BLOCKED** until all of the following are separately approved and recorded: the narrow `AGENTS.md` network-policy exception (applied with owner approval 2026-12-31), a verified supported age-handoff mechanism (see investigation below), network/provider policy approval, explicit provider enablement, and normal release/device checks. Do not enable by editing a runtime flag, bypass a gate or replay a browser request/cookie.
- Rollback: keep the provider disabled (`litxdbProviderEnabled=false` / no transport), withdraw local 18+ confirmation, clear the provider search state and switch back to Literotica without touching Library data. Production flags must remain false in any build that has not passed the enablement approvals.

## Age handoff investigation (2026-12-31, public read-only evidence)

- The deployed public LitXDB bundle (`https://litxdb.com/assets/index-*.js` and `api-*.js`, inspected read-only without sending requests) shows a **local-only 18+ gate**: the page checks `localStorage['litx.adult']`; the "I'm 18 or older" button writes `Date.now()` to that localStorage value and makes no fetch, cookie or server call. The approved search/lookup API calls carry only JSON and browser-generated tracking headers (`x-litx-session`, `x-litx-source`), with no age header, query field or cookie. No code sends `litx.adult` to the API.
- The bundle also calls `GET /api/access`; a `451` means a regional ID-law block ("litxdb isn't available where you are"). `/api/access` is **not** in the approved app endpoint allowlist and is not an age-confirmation mechanism.
- **Conclusion:** the only non-invented candidate matching public evidence is `LitXdbAgeHandoffMode.LocalOnly` (`LocalOnlyLitxdbAgeHandoff`). `AgeOnlyRequest` and `DeferredFirstRequest` have no public evidence and must not be implemented without a written operator contract. Confidence is high for the client code and medium for server behavior because no API request or operator confirmation was obtained.
- **Recommended implementation before live enablement:** keep production disabled until the owner approves new copy and notice version; change `LITXDB_DISCLOSURE_TEXT` to say the 18+ gate is local and no confirmation, exact age or DOB is sent (bump `LITXDB_NOTICE_VERSION` to 2 because it is a material disclosure change); wire `LocalOnlyLitxdbAgeHandoff` only with explicit enablement; add tests that selection/restore/first action make zero network calls, never set `conveyed=true`, never offer retry and never log age/query. `LocalOnly` means local gating only, not a claimed receipt.
- **Questions for the LitXDB operator (owner to send; app and agents must not send them):** (1) Is the 18+ check purely local, and do the four approved endpoints require or accept any age header/parameter/body field/cookie or a native-client handoff, or should a native client gate locally and send nothing? (2) Are direct native requests to those four endpoints permitted without a browser, and what terms/attribution/rate-limit/User-Agent/API-key requirements apply? (3) Are `x-litx-session`/`x-litx-source` required or optional? (4) How should clients detect the regional 451/403 block without calling `/api/access`? (5) How will future server-side age enforcement be announced? (6) Is `POST /c` the operator contact channel and can these answers be confirmed in writing?
- **Do not:** invent `/api/age` or any field/header/cookie, replay `litx.adult` or browser cookies, call `/api/access` or the contact form from the app/agent, use a search request as a handshake, or bypass `403`/`451`/challenges/ID checks.

