# Public source gate

**Owner permission granted for Literotica; endpoint pattern documented from `ManMike512/lit_app_flutter` (inspected via GitHub API on 2026-12-14).** Direct app Internet access and Cloudflare challenge handling still require updating `AGENTS.md` and confirming the `api/1` credential policy and Cloudflare user-approval flow before live implementation.

## Documented public endpoint pattern (from Flutter `lib/classes/api.dart` and `lib/env/consts.dart`)

Flutter uses Literotica's JSON endpoints rather than scraping HTML pages, with plain HTTP client requests (`Dio`, status < 500 accepted) and no built-in Cloudflare solver:

| Capability | Endpoint & parameters | Response model & notes |
|---|---|---|
| Categories | `GET https://literotica.com/api/3/stories/categories?params={"period":"all","language":1,"public_domain":true}` | JSON array of category objects (`Category.fromJson`). |
| Category feed (Top, New, Random) | `GET https://literotica.com/api/1/submissions?filter=[{"property":"type","value":"story"},{"property":"category_id","value":<id>}...]&appid=<app_id>&apikey=<api_key>&page=<n>&limit=25` | `CategorySearchResult` (`meta: {pages, page, limit}`, `submissions[]`, `total`). Adds `{"property":"random","value":"yes"}` or `{"property":"newonly","value":"yes"}` (mutually exclusive). Requires `appid` and `apikey` query params (not stored in tracked repo files). |
| Popular tags | `GET https://literotica.com/api/3/tagsportal/top?params={"limit":500,"periodCheck":true,"period":"all","language":1}` | `TagSearchResults` containing `Tag[]` (`id`, `tag`, `is_banned`, `language`, `cnt`). |
| Story search (words, tags, author) | `GET https://literotica.com/api/3/search/stories?params={"q":"...","page":<n>,"languages":[1],...}` | `SearchResult` (`meta: {pageSize, total}`, `data: Submission[]`). Tag search sets `"where":"tags"` with comma-joined `q`. Supports `"categories":[id...]`, `"author":"<username>"`, `"popular":true`, `"winner":true`, `"editorsChoice":true`, and `"sort"` (`date asc`, `date desc`, `vote asc`, `vote desc`, `comments asc`, `comments desc`, or omitted for relevance). |
| Story reading (paged) | `GET https://literotica.com/api/3/stories/<storyURL>?params={"contentPage":<page>}` | `Story` (`meta: {pages_count}`, `submission: Submission`, `pageText`: string containing HTML/markup for that page). Story `url` in `Submission` is normalized by stripping `https://www.literotica.com/s/` or `/i/`. |
| Similar stories | `GET https://literotica.com/api/3/stories/<storyURL>/similar` | JSON array of `Submission` objects. |
| Series works | `GET https://literotica.com/api/3/series/<seriesId>/works` | JSON array of `Submission` objects; `Submission.series` also carries `meta.order` and `items`. |
| Author profile & works | `GET https://literotica.com/api/3/authors/<userId>` and `GET https://literotica.com/api/3/search/stories?params={"author":"<username>","page":<n>,...}` | `Author` (`userid`, `username`, `bio`/`biography`, counts) and `SearchResult`. |

## Cloudflare and open gates

- Previous anonymous checks returned `HTTP 403`, and browser visits encountered an automatic Cloudflare security check. `PublicTransport.kt` already detects `Cf-Mitigated: challenge` and maps it to `VerificationRequired`.
- LitApp will not automatically bypass CAPTCHA or Cloudflare anti-bot checks. When a live request encounters a Cloudflare challenge or `403`, the app must pause and ask the user for explicit approval / browser verification.
- **Still open before RR-10 coding:** owner confirmation of the proposed `AGENTS.md` update enabling live network access, decision on how `appid`/`apikey` for `/api/1/submissions` are supplied without committing third-party secrets, and confirmation of Cloudflare fallback behavior.
