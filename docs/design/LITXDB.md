# LitApp | LitXDB native search research

## 0.6.7 selected change (implemented in the 0.6.7 candidate; device/live gates OPEN)

[One-tap activation and search](../../design-plans/067-search.md) supersedes only the earlier checkbox and mandatory second submit **when explicitly selecting LitXDB from Search**. A disclosed, valid current query runs once; an empty query, Privacy-only confirmation or passive restore sends nothing. Notice version 3 states the local-only confirmation and the one-action send rule; it re-prompts for re-confirmation on the next explicit selection (never at launch). All local-only age, network, provider isolation and withdrawal boundaries remain. The 0.6.0-0.6.6 observations below are historical, not the new target.

## 0.6.8 post-release confirmation lifecycle (host-only; NOT in the installed 0.6.8 APK)

Notice version 3 is unchanged between the 0.6.7 and 0.6.8 source freezes. A stored same-scope record from an older notice version shows `Updated notice needs confirmation` (`NEEDS_RECONFIRMATION`); `Not confirmed` is only `MISSING`, `DECLINED` or `INVALID`. The confirmation scope is an opaque local UUID, never derived from account identity, username, member proof or the saved-login vault.

- **Rotation is intentional:** a fresh Verified sign-in (including same-account fresh reauthentication, because retaining a record would require linking account identity without owner approval), active sign-out and local removal of a saved login (`removeSavedMemberLogin`) rotate to a new opaque scope and attempt to clear or durably deny the previous scope. If the new scope write succeeds and clearing the old scope fails, a verified tombstone denies the old scope; if both the clear and the tombstone write fail, the old affirmative record can remain orphaned on disk while in-process use is blocked. If the new scope write also fails, no durable denial can be written, so with all writes failing the old confirmation can be read again after a restart once storage recovers; this rare total-write-failure limitation is recorded for follow-up. A different account or guest in normal operation never inherits another user's confirmation.
- **Preservation is intentional:** cold saved-login restoration, foreground revalidation, process/activity restart and an application upgrade with an unchanged notice version keep the same scope and confirmation. Restoring a saved login does not rotate scope.
- **No manufacturing or transmission:** startup, restore, revalidation, preset and passive paths never confirm on the user's behalf. Confirmation occurs only on an explicit affirmative action and stays local; no age, DOB, identity, account or credential data is stored or sent.
- **Fail closed on storage failure (post-0.6.8 host fix):** `LitxdbScopeKeys` returns a scope only after `commit()` confirms the write (two attempts) and otherwise returns null; `AppState` then refuses to adopt an unpersisted scope. When rotation cannot be persisted it withdraws the old scope; when clearing the old scope fails it attempts a verified non-affirmative tombstone and otherwise blocks in-process. Withdrawal outcomes `CLEARED`/`REPLACED`/`UNSAVED` remain unchanged.
- **Observed device note:** the 0.6.8 Poco smoke showed Privacy `Not confirmed` after the 0.6.7 smoke had shown the local record and the 0.6.8 Account showed `Signed in`. Host code rules out saved-login restoration as the rotating path and rules out a v2/v3 notice label mismatch. The unproven device hypotheses are an earlier scope key that the old unchecked `commit()` did not persist, or an app-private preferences file that was absent, reset or unreadable; confirming that needs owner-approved device inspection, which is out of scope here.

These host fixes are proposed for 0.6.9 and are not contained in the signed 0.6.8 APK (`FAADF5FC...412772`).

30 December 2026 · Independent research for 0.6.0 · Owner approved 0.6.0 development

**Decision: plan native search assuming third-party use is permitted.** No operator outreach or permission milestone is required for implementation. This is the owner's planning assumption, not independently verified authorisation. The [LitXDB website](https://litxdb.com/) returned structured JSON for guest searches and filters. Use the existing Reader for verified official stories.

**Terms and switching:** ask each user once in LitApp's own terms to confirm "I'm 18 or older" and explain that the confirmation is local to the device. Acceptance alone stays on the device. Neither exact age nor birth date is collected. Searching is a separate action. The public bundle and a live probe on 2026-12-31 show that LitXDB's 18+ gate is enforced locally in its client and the approved API endpoints require no age header, cookie, query parameter or body field.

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
2. Validate the actual age mechanism inside LX-02. Never invent a request, replay a browser cookie or bypass a provider check. The narrow LitXDB network policy exception is applied in `AGENTS.md`; Live provider transport uses the verified `LocalOnly` mode with notice version 2 and remains subject to normal release/device checks.
3. Deliver the native selector and search behind eligibility checks. Test the unavailable case without affecting official search or the Library.

## 0.6.1 implementation status and staged enablement (frozen candidate f822088)

- `LX-01` local confirmation record, versioned disclosure (notice version 2) and scope storage are implemented; UI entry points exist in Privacy and Saved searches (initially unchecked confirmation). No age number, DOB, identity or account data is stored; backup excludes app preferences.
- `LX-02` production uses the verified `LocalOnlyLitxdbAgeHandoff` mode with `litxdbProviderEnabled=true` and `litxdbNetworkPolicyApproved=true` in `MainActivity`; controller defaults remain fail-closed for callers that do not pass explicit enablement. No age endpoint or field was invented. Withdrawal clears and blocks immediately; no transmission occurs on acceptance, decline, restore, switch or preset open.
- `LX-03..LX-10` provider seam, isolated client/parser, LitXDB filter UI, explicit lookups, engine-scoped preset codec and official resolution are host-implemented and unit-tested. Official Literotica search remains the default and is unchanged.
- Live probe evidence (2026-12-31, `tools/litxdb_age_probe.py`): plain and browser-like requests to `POST https://litxdb.com/api/search` returned HTTP 200 JSON with no age header, cookie, query parameter or body field. The public bundle still writes only `localStorage['litx.adult']` locally. `x-litx-session` and `x-litx-source` are browser tracking headers; LitApp does not send or store them.
- Rollback: withdraw local 18+ confirmation, clear the provider search state and switch back to Literotica without touching Library data. The provider enablement flags live in `MainActivity`; remove or set them false to roll back a build.
- Live/device acceptance for 0.6.1 remains OPEN until exact-artifact install and checks; see `docs/delivery/READINESS.md` and `PROGRESS.md`.

## 0.6.3 device smoke and 0.6.4 diagnosis/fix

- **0.6.3 / 38 smoke (historical; `.cache/reader-run/063-poco-smoke-result.md`):** 0.6.3 was installed in place on the Poco (pulled base.apk SHA-256 `689E5EA6BB4A3583AE72BAAAD8488AB4FBF543374BFE3342A6B9D3EF7B5682CB`), after which official search returning to its filtered results, signed-in collections, Reader, Library navigation and audible Listen passed. LitXDB failed twice after the local confirmation (generic request failure on first attempt and Retry), and the initial empty LitXDB state showed "Edit LitXDB filters" twice. No screenshots or content captured; smoke was NO-GO for release.
- **Confirmed root cause (Codex, on-device separate process using the signed APK's actual `LitxdbOkHttpTransport`, no browser, no content captured):** the isolated client set `retryOnConnectionFailure(false)`, disabling connection recovery. IPv6 routes failed (`ENETUNREACH`); the same transport with only connection recovery enabled returned HTTP 200 via IPv4 for both `POST /api/search` and `GET /api/categories` (socket trace: IPv6 first, failures, then IPv4 connected). This is a client connection-recovery defect, not an age or policy issue.
- **0.6.4 fix:** `LitxdbOkHttpTransport` enables bounded standard OkHttp connection recovery across system-provided addresses for the same `https://litxdb.com` origin before request delivery. A per-request replay guard (network interceptor after connection, before request write) permits exactly one outbound HTTP request per logical call, refusing automatic retries/follow-ups after send while preserving the first response classification (e.g. 408/503 Retry-After:0 challenged follow-up returns the real status; no second request). Public no-arg constructor keeps `Dns.SYSTEM`, system TLS trust, no redirects/cookies/credentials/clearance/proxies, exact allowlist and 10 s/15 s/10 s/20 s timeouts. No IPv4 forcing, address pinning, DNS replacement, browser headers or client-wide changes; Literotica/auth retry policy unchanged.
- **Failure feedback:** transport errors map to typed non-sensitive categories (`Dns`, `Connect`, `Tls`, `Timeout`, `Cancelled`, `UnknownIo`) with practical retryable copy, distinct from HTTP responses, malformed/schema, response cap and genuinely empty results; cancellation is rethrown and not published (or dropped silently by search request ownership); no raw exception text, addresses, queries, payloads, age status or account data in messages or logs. 408 is a retryable timeout; manual Retry, Retry-After parsing and explicit Switch remain.
- **UI:** one `LitxdbFilterActionPolicy` selects either the results-header action or the empty/all-hidden CTA, so exactly one visible accessible "Edit LitXDB filters" action renders per state (initial state previously rendered two); initial copy no longer names a duplicate control. Official controls, chips, selected state and touch sizes unchanged. Visual/TalkBack/semantics remain device-only/OPEN.
- **Host evidence:** 26 new tests (real `LitxdbOkHttpTransport` routing against a synthetic loopback TLS server with injected DNS/socket, reproduction of old first-address failure, IPv6-first/IPv4-only/all-routes-down, cancellation between attempts, post-send close with two viable routes proving one HTTP request, blocked 408/503 Retry-After:0 follow-up, TLS/DNS/deadline/read-timeout/oversize classification, pure UI policy matrix, StorySearchRequests cancellation silence). Focused 91 tests pass; frozen host chain passes Rust 127 (12/12 targets), Android 140 suites / 1244 tests, QA 34/0. Device/wire confirmation on the Poco and real `litxdb.com` responses remain OPEN; no live probe was repeated.

## Age handoff investigation (2026-12-31, public read-only evidence and local probe)

- The deployed public LitXDB bundle (`https://litxdb.com/assets/index-*.js` and `api-*.js`) shows a **local-only 18+ gate**: the page checks `localStorage['litx.adult']`; the "I'm 18 or older" button writes `Date.now()` to that localStorage value and makes no fetch, cookie or server call. The approved search/lookup API calls carry only JSON and browser-generated tracking headers (`x-litx-session`, `x-litx-source`), with no age header, query field or cookie. No code sends `litx.adult` to the API.
- Live probe `tools/litxdb_age_probe.py` sent one plain and one browser-like `POST /api/search` request with no cookies, credentials, age fields or retries; both returned HTTP 200 JSON. This confirms no age parameter is technically required by the approved endpoint. It does not establish operator permission or terms.
- The bundle also calls `GET /api/access`; a `451` means a regional ID-law block ("litxdb isn't available where you are"). `/api/access` is **not** in the approved app endpoint allowlist and is not an age-confirmation mechanism.
- **Conclusion:** the non-invented implementation matching observed and live behaviour is `LitXdbAgeHandoffMode.LocalOnly` (`LocalOnlyLitxdbAgeHandoff`) with notice version 2. `AgeOnlyRequest` and `DeferredFirstRequest` have no public evidence and must not be implemented without a written operator contract.
- **Production implementation:** disclosure says the 18+ check is local and no confirmation, exact age or DOB is sent; `LocalOnlyLitxdbAgeHandoff` is wired in `MainActivity` only with explicit enablement; tests verify selection/restore/first action make zero network calls, never set `conveyed=true`, never offer retry and never log age/query. `LocalOnly` means local gating only, not a claimed receipt.
- **Operator questions (owner to send; app and agents must not send them):** (1) Is the 18+ check purely local, and do the four approved endpoints require or accept any age header/parameter/body field/cookie? (2) Are direct native requests permitted without a browser, and what terms/attribution/rate-limit/User-Agent/API-key requirements apply? (3) Are `x-litx-session`/`x-litx-source` required or optional? (4) How should clients detect the regional 451/403 block without calling `/api/access`? (5) How will future server-side age enforcement be announced? (6) Is `POST /c` the operator contact channel and can these answers be confirmed in writing?
- **Do not:** invent `/api/age` or any field/header/cookie, replay `litx.adult` or browser cookies, call `/api/access` or the contact form from the app/agent, use a search request as a handshake, or bypass `403`/`451`/challenges/ID checks.

