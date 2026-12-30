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
