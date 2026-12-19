# Public source gate

**Approved by owner (2026-12-14) and wired in code; live handset verification open under RR-10.** Endpoint defaults live in `android/app/src/main/assets/literotica_endpoints.json` and can be overridden at runtime via `filesDir/literotica_endpoints.json`.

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

## Cloudflare and open gates

- Current `AGENTS.md` permits pinned HTTPS requests (`https://literotica.com`, `https://www.literotica.com`, and `https://auth.literotica.com`) and prohibits automated CAPTCHA/Cloudflare bypass. `LiteroticaApiClient.kt` detects `403` / `Cf-Mitigated: challenge` and surfaces `LiveStatusBanner` with **Verify in app** (`CloudflareVerifyScreen.kt`, strictly pinned to official Literotica HTTPS origins, in-memory `cf_clearance` + `User-Agent` only), manual Retry, and an explicit browser link (`openPinnedSiteBrowser`).
- **Next gate:** Complete eligible downloadable-work live checks (`LIVE-PHONE-TEST-CHECKLIST.md`, RR-10/RR-12) and owner-only Cloudflare challenge verification if prompted.
