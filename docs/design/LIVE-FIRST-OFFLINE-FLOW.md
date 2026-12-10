# Guest recovery and offline reads

Guest screens and Downloads work with bundled samples without a network. There is no native live fetch or verification action in this build. Library opens on Downloads in every network state.

## When a live source is verified

| Result | App behavior |
|---|---|
| Valid response | Display native content. Apply supported filters and sorting across the returned set, including pagination. |
| Offline | Keep eligible saved content usable. Show a concise offline state and Retry where a request cannot complete. |
| HTTP 403 without challenge evidence | Report that access was denied. Stay on the same screen and allow manual Retry; no background retry or generic browser fallback. |
| Confirmed challenge | Offer **Verify in browser**. After the user completes any step there, Android Back returns to the same screen and retains selection and query. Retry is manual and only works if the source independently accepts the app request. Do not infer success or transfer cookies. |
| Rate limit, bad response or unavailable source | Keep saved copies intact. Show an appropriate Retry state and honor source retry limits. Do not report an empty catalogue. |

Cloudflare [documents an explicit challenge response header](https://developers.cloudflare.com/cloudflare-challenges/challenge-types/challenge-pages/detect-response/). An HTTP status alone is not enough. A browser can run the site's verification step, but the app never reads browser state, captures clearance, or replays challenge content. Do not open a browser automatically, reconnect into a denied route, or render website HTML.

Only verified source responses may refresh eligible saved works. Use the original source URL as an anchor and keep the last valid version if an update fails. See [source evidence](../delivery/PUBLIC-FOCUS-SOURCE.md) and the [Android test checklist](../delivery/LIVE-PHONE-TEST-CHECKLIST.md).
