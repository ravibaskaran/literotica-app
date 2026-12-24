# Public source gate

**Approved by owner (2026-12-14) and wired in code; live handset verification open under QA-01.** Endpoint defaults live in `android/app/src/main/assets/literotica_endpoints.json` and can be overridden at runtime via `filesDir/literotica_endpoints.json`.

## Documented public endpoint pattern (from Flutter `lib/classes/api.dart` and `lib/env/consts.dart`)

Flutter uses Literotica's JSON endpoints rather than scraping HTML pages, with plain HTTP client requests (`Dio`, status < 500 accepted) and no built-in Cloudflare solver:

| Capability | Endpoint & parameters | Response model & notes |
|---|---|---|
| Categories | `GET https://literotica.com/api/3/stories/categories?params={"period":"all","language":1,"public_domain":true}` | JSON array of category objects (`Category.fromJson`). |
| Category feed (Top, New, Random) | `GET https://literotica.com/api/1/submissions?filter=[{"property":"type","value":"story"},{"property":"category_id","value":<id>}...]&appid=<app_id>&apikey=<api_key>&page=<n>&limit=25` | `CategorySearchResult` (`meta: {pages, page, limit}`, `submissions[]`, `total`). Adds `{"property":"random","value":"yes"}` or `{"property":"newonly","value":"yes"}` (mutually exclusive). Defaults live in `assets/literotica_endpoints.json` and can be overridden via `filesDir/literotica_endpoints.json` (never logged). |
| Popular tags | `GET https://literotica.com/api/3/tagsportal/top?params={"limit":500,"periodCheck":true,"period":"all","language":1}` | `TagSearchResults` containing `Tag[]` (`id`, `tag`, `is_banned`, `language`, `cnt`). |
| Story search (words, tags, author) | `GET https://literotica.com/api/3/search/stories?params={"q":"...","page":<n>,"languages":[1],...}` | `SearchResult` (`meta: {pageSize, total}`, `data: Submission[]`). Tag search sets `"where":"tags"` with comma-joined `q`. Supports `"categories":[id...]`, `"author":"<username>"`, `"popular":true`, `"winner":true`, `"editorsChoice":true`, and `"sort"` (`date asc`, `date desc`, `vote asc`, `vote desc`, `comments asc`, `comments desc`, or omitted for relevance). |
| Story reading (paged) | `GET https://literotica.com/api/3/stories/<storyURL>?params={"contentPage":<page>}` | `Story` (`meta: {pages_count}`, `submission: Submission`, `pageText`: string containing HTML/markup for that page). Story `url` in `Submission` is normalized by stripping `https://www.literotica.com/s/` or `/i/`. |
| Similar stories | `GET https://literotica.com/api/3/stories/<storyURL>/similar` | JSON array of `Submission` objects. |
| Series works | `GET https://literotica.com/api/3/series/<seriesId>/works` | JSON array of `Submission` objects; `Submission.series` also carries `meta.order` and `items`. |
| Author profile & works | `GET https://literotica.com/api/3/authors/<userId>` and `GET https://literotica.com/api/3/search/stories?params={"author":"<username>","page":<n>,...}` | `Author` (`userid`, `username`, `bio`/`biography`, counts) and `SearchResult`. |

## Discovery expansion endpoints (verified live 2026-12-20)

Bounded read-only probes against `https://literotica.com/api/3/` verified the contracts for the five requested discovery expansions:

| Capability | Endpoint & verified parameters | Response shape & verified caveats |
|---|---|---|
| Category popular / ranked feed (Top Rated, Most Read, Most Favorited, site-wide via `categoryId = 0`) | `GET https://literotica.com/api/3/stories/popular/<categoryId>?params={"period":"today\|week\|month\|year\|all","page":<n>}` | `200 OK`, `{ meta: { submissions_count }, submissions[] }` (10 items/page; `limit` ignored). `period="alltime"` returns `400`. `type`/`sort`/`sort_by`/`order`/`order_by`/`by`/`tab`/`mode`/`filter` are ignored server-side; `api/1/submissions` ignores `popular=yes`/`sort=view_count`; `search/stories` ignores `views desc`/`favorites desc`/`rate desc`. Each submission carries `view_count`, `favorite_count`, `rate_all`, `rate_count`, `reading_lists_count`, `rank`, `comment_count`, `words_count`, `reading_time`, `allow_download`, `contests`, `contest_winner`, and `writers_pick`, enabling labeled client-side sorting over the fetched period slice. |
| Period-aware Top Tags | `GET https://literotica.com/api/3/tagsportal/top?params={"limit":500,"periodCheck":true,"period":"today\|week\|month\|year\|all","language":1}` | `200 OK`, `{ meta: { period_checks: { year, month, week, today, allperiod } }, tags[] }` (500 items). `period="day"` returns `400`. `tagsportal/search` returns `400` (route exists, param name unconfirmed), so tag search filters the loaded 500 top tags locally until a remote query shape is captured. |
| Contest winners & badges | `GET https://literotica.com/api/3/search/stories?params={"page":<n>,"languages":[1],"winner":true,"categories":[...],"sort":"..."}` | `200 OK`, `{ meta: { pageSize: 50, total }, data[] }` (`1,307` total; `55` in Mature category `26`). `contest:true` is ignored. `contests/*`, `awards` return `405`; `stories/contests`, `search/contests` return `404` (`stories/award` matches story slug `award`). Active contest rules/entries stay behind pinned browser link `https://www.literotica.com/contests/`. |
| Top authors | `GET https://literotica.com/api/3/authors/top?params={"period":"today\|week\|month\|year","page":<n>}` | `200 OK`, `{ meta: { authors_count }, users[] }` (50 items/page; `limit` ignored; `today=172`, `week/month/year=500`). **Caveat:** `period="all"` timed out during probing; omit `all` until confirmed reliable. |
| New authors | `GET https://literotica.com/api/3/authors/new?params={"page":<n>,"limit":<n>}` | `200 OK`, `{ data[] }` (respects `limit` and `page`). |
| Author search | `GET https://literotica.com/api/3/search/members?params={"q":"<non-blank>","page":<n>,"languages":[1],"user_type":"authors",...}` | `200 OK`, `{ meta: { pageSize: 50, total }, data[] }`. **Caveat:** blank `q=""` returns `500` (always require non-blank query). Verified `sex:["f"]` narrows results (`401` -> `80`). `authors/popular` returns `400`. |

## Phase 4 · Feature completeness endpoints (verified live 2026-12-21)

Bounded read-only GET probes verified exact JSON availability for the approved Phase 4 mock screens. **Never scrape HTML**; routes without public JSON endpoints stay behind honest pinned-browser links (`openPinnedSiteBrowser`).

### Verified native JSON endpoints

| Capability | Endpoint & verified parameters | Response shape & verified caveats |
|---|---|---|
| Global New Stories Hub | `GET https://literotica.com/api/3/stories/new?params={"page":<n>}` | `200 OK`, `{ meta: { submissions_count }, submissions[] }` (`826,634` observed). Supports numeric page jump. |
| Story Comments (read-only) | `GET https://literotica.com/api/3/stories/<slug>/comments?params={"page":<n>}` | `200 OK`, `{ meta: { current_page, last_page, total, per_page: 5 }, data[] }` (`id, date, rate, type, story, text, title, author`). **Caveat:** `author` can be empty/null on anonymous comments; `sort=oldest`/`sort=newest` returned identical page-1 ordering, so sort loaded slice client-side by `date` with an honest caption. |
| Series Detail metadata | `GET https://literotica.com/api/3/series/<id>` | `200 OK`, `{ success, data: { id, user_id, url, created_at, modified_at, title, language, state, description, view_count, comments_count, favorites_count, lists_count, user, work_count, introduction } }`. Pair with `api/3/series/<id>/works` for ordered parts. |
| In-Reader Quick Sheet (`Info`, `Tags`, `Series`, `Author`) | `GET https://literotica.com/api/3/stories/<slug>?params={"contentPage":<n>}` (already fetched) | `submission` already carries `tags[]` (`id, tag, is_banned`), `view_count`, `favorite_count`, `comment_count`, `reading_lists_count`, `rate_all`, `rate_count`, `is_hot`, `is_new`, `allow_download`, `enable_comments`, `words_count`, `reading_time`, `series`, `contests`, `contest_winner`, `writers_pick`, and `author`! No extra request needed for `Info`/`Tags`. |
| Category `submission_count` & 8 languages | `GET https://literotica.com/api/3/stories/categories?params={"period":"all","language":<1..8>,"public_domain":true}` | `200 OK`. Verified IDs: `1` English, `2` Español, `3` Deutsch, `4` Français, `5` Nederlands, `6` Italiano, `7` Română, `8` Português. (`9`–`11` fall back to `language: null`.) Each category returns localized `name` and real `submission_count`. |
| Language-filtered Search & Tags | `api/3/search/stories` (`"languages":[<1..8>]`) and `api/3/tagsportal/top` (`"language":<1..8>`) | `200 OK` (verified `languages:[2]` returned `1,350` Spanish stories, `firstLang=2`). **Caveat:** `api/3/stories/popular/0` with `language: 2` returned mixed-language data, so verify or filter client-side when language != `1`. |
| Random Authors | `GET https://literotica.com/api/3/authors/random?params={"page":1}` | `200 OK`, JSON array of author objects. |
| Expanded Author Profile stats | `GET https://literotica.com/api/3/authors/<uid>` (already wired) | `200 OK`, returns `userid, username, homepage, usertitle, joindate, location, biography, userpic, submissions_count, comments_count, followers_count, followings_count, favorite_stories_count, editor_status, lists`. |
| Story Spinner (random single story in category) | Reuse `api/1/submissions` with `category_id` + `{"property":"random","value":"yes"}` | Already wired; take first unvisited item and open directly in Reader. |

### Verified absent / browser-only routes (do NOT invent JSON calls)

- `api/3/languages` (`405`), `api/3/series` (`405`), `api/3/series/{list,popular,recent}` (`404`), `api/3/search/series` (`404`).
- `api/3/comments/stories` (`405`), `api/3/stories/commented` (`404`), `api/3/stories/<slug>/favorites` (`405`), `api/3/stories/<slug>/commenters` (`405`).
- `api/3/stories/random` (`404`), `api/3/stories/favorite` (`404`).
- `api/3/authors/{spotlight,productive,followed,favoritest}` (`400`), `api/3/authors/<uid>/{favorites,series}` (`405`).
- `api/3/news` (`405`), `api/3/spotlight` (`405`).

**Fallback rule:** Surface clean pinned official HTTPS browser links (`openPinnedSiteBrowser`) for Series Directory (`/series`), Story Comments Hub (`/comments/stories`), Themed Contests/Archives (`/contests/`), Author Favorites/Contact/Support, FAQ (`/faq/`), Writer's Resources, legal policies (TOS, DMCA, 2257), Report a Problem, and Print Books (`/book/`).

## Download evidence

The story request's contentPage is an input. The response's meta.pages_count is a total. Neither proves which page came back. For an approved eligible work, inspect only structural evidence on normal first, middle and last reads with the opt-in debug observer. Keep it off in release. Never log IDs, text or responses.

| Evidence | Action |
|---|---|
| Authoritative ordinals on every page | Normalize the documented indexing exactly once. Require each ordinal to match the requested logical page and cover 1..N exactly. Retain count, content, permission and identity checks. |
| Documented equivalent, such as an ordered manifest of stable page IDs bound to the same work revision | Only after review and approval, verify each returned page against its manifest entry and complete coverage. No new route is assumed. Feed the same final proof decision to both callers. |
| Conflicting, mixed, invalid, repeated or changing evidence | Stop acquisition. Never fall back to a weaker rule on a bad response. Keep the prior good copy. |
| Only total count and prose available | Keep ordinary reading available and verified downloads disabled for that work. Reject early when no supported proof can be obtained. Request a supported contract. Total, request order, unique text, word counts and repeat fetches do not certify position. |

Both queue and full-story paths use resolveStoryPagePosition. An otherwise valid single page can lack an ordinal. Missing evidence on a multi-page work stops acquisition. Always validate work, revision, permission, count and nonempty content. Retain the previous complete revision and explain recovery. Confirm which field or manifest the provider guarantees before changing the resolver. No extra requests to infer order.

See [transport boundaries](../design/ARCHITECTURE.md) and [live checks](READINESS.md).
