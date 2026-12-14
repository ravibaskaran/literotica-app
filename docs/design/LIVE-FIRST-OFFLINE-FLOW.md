# Guest recovery and offline reads

Live Literotica public/member endpoints and local offline downloads are wired in `LiteroticaApiClient.kt` and `AppState.kt`, while offline Library and bundled fallback data remain usable without a network. Library opens on Downloads in every network state.

## Live failure and challenge handling

| Result | App behavior |
|---|---|
| Valid response | Display native content. Apply supported filters and sorting across the returned set, including pagination. |
| Offline | Keep eligible saved content usable. Show a concise offline state and Retry where a request cannot complete. |
| HTTP 403 without challenge evidence | Report that access was denied. Stay on the same screen and allow manual Retry; no background retry or generic browser fallback. |
| Confirmed challenge | Detect `403` / `Cf-Mitigated: challenge` in `LiteroticaApiClient.kt` and display `LiveStatusBanner` with **Verify in app** (opening `CloudflareVerifyScreen.kt`, an explicit user-interactive `WebView` restricted to pinned Literotica origins that keeps `cf_clearance` + `User-Agent` strictly in memory), **Browser** fallback (`openPinnedSiteBrowser`), and manual **Retry**. Never solve or bypass challenges automatically or persist clearance cookies to disk/logs. |
| Rate limit, bad response or unavailable source | Keep saved copies intact. Show an appropriate Retry state and honor source retry limits. Do not report an empty catalogue. |

Cloudflare [documents an explicit challenge response header](https://developers.cloudflare.com/cloudflare-challenges/challenge-types/challenge-pages/detect-response/). An HTTP status alone is not enough. A browser can run the site's verification step, but the app never reads browser state, captures clearance, or replays challenge content. Do not open a browser automatically, reconnect into a denied route, or render website HTML.

Only verified source responses may refresh eligible saved works. Use the original source URL as an anchor and keep the last valid version if an update fails. See [source evidence](../delivery/PUBLIC-FOCUS-SOURCE.md) and the [Android test checklist](../delivery/LIVE-PHONE-TEST-CHECKLIST.md).
