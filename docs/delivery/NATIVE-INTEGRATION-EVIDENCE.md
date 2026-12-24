# Native authentication evidence

**H-02 v2, 0.3.2 target:** use a fresh session issued directly to LitApp. 0.3.1 remains guest-only. This is an application trust decision, not a provider guarantee, a verified profile or a live pass. It replaces the blanket requirement for a separate viewer endpoint before fresh sign-in. It does not authorize trusting an arbitrary token.

## Fresh session contract

1. Only an explicit native submission starts a new generation. Use platform TLS verification, exact approved HTTPS origins and paths, bounded responses and a new isolated, cache-free client. No redirects, automatic POST retries, shared session cookies, stored credentials or password replay. Clear password UI and transient references on submit/cancel/exit. After a manual challenge require fresh user submission if needed.
2. Require a successful login response and its actual temporary session cookie context on the same attempt's check below. Clearance alone is not a login. Require both expected 200 responses and valid response shapes. Reject challenge pages, errors disguised as success, malformed credentials, missing/invalid subject, expired or contradictory data. Fail closed on ambiguity.
3. Inside the adapter bind successful issuance to this attempt, origin, generation and credential before destroying the cookie jar on every exit. Produce a non-serializable fresh result that cannot be minted from pasted, cached or restored token text. Only the current pending attempt may promote it. Invalidate stale results on cancel, switch or logout. Never log credentials, tokens, cookies, request bodies or private responses.
4. Treat the returned credential as opaque for authorization. Strictly parsed subject and expiry are routing and rejection hints only. Decoding is not signature verification. Do not assert a verified profile, infer roles or use typed username, feed actors or list owners as identity. The server controls access. Restrict native reads to the existing published-story Activity and own story Lists below, never an arbitrary user ID. Only send authorization to the exact designated endpoints.
5. Require a live session-dependent member read for acceptance, preferably Current Activity with no caller-selected user ID. Confirm the expected member response and distinguish guest fallback, challenge, restricted access and valid empty results. A generic 200, a public list or a local token decode cannot pass. Do not invent endpoints or probe other accounts. If session dependence is unclear, report it and hold release.
6. **B required:** process memory only, rotation survives, process death returns to sign-in. **A preferred:** opt-in encrypted token only, separate versioned provenance, quarantine legacy records. Restore only after supported live token-only revalidation bound to the same account, never local expiry alone. No password-based renewal. Where A cannot be shown, ship B after its own gates. See [acceptance](READINESS.md).

## What Flutter actually does

Reviewed ManMike512/lit_app_flutter main snapshot 8e3a7a3d44eed3bc867cb6f3941efe142d563304 with project ghx, not a running Flutter build. Public searches did not locate a Literotica developer contract specifying independent identity or token-only revalidation. This is not a finding that the provider lacks those capabilities. No personal account, browser data or endpoint probes were used.

| Stage | Pinned evidence | Implication for LitApp |
|---|---|---|
| Sign in | [API](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/classes/api.dart#L29-L89) attaches a cookie manager, posts the supplied credentials and on success calls check with a timestamp. It decodes the returned token's expiry. | LitApp already has this basic exchange. Flutter does not show an independent authenticated account ID check. |
| Save | [Login controller](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/controllers/login_controller.dart#L62-L92) sets logged-in state on token presence and writes the token, username and password to [preferences](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/env/global.dart). | Do not copy password storage. A token candidate must not unlock private data. |
| Restart | [Startup](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/main.dart#L53-L76) reloads all three values. [Validity check](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/controllers/login_controller.dart#L32-L61) accepts a locally unexpired token. | No fresh server identity proof on this fast path. The Flutter UI can appear signed in before any remote read succeeds. |
| Renewal | [refreshToken](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/controllers/login_controller.dart#L81-L92) calls [fetchToken](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/classes/api.dart#L59-L89). A returned non-200 can call login again. [Dio settings](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/controllers/dio_controller.dart) pass responses below 500 to this logic. | This may reuse cookies or replay a password. It is not evidence of a refresh grant. No automatic credential replay or recursive retries. |
| Reads | [Lists](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/classes/api.dart#L575-L612) uses decoded subject as the requested user ID. [Activity](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/models/activity_wall.dart) contains [event actors](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/models/activity_data.dart), not a declared signed-in viewer field. | Neither an echoed resource owner nor a feed actor verifies the viewer. Do not use private reads to bootstrap identity. |
| Logout and logs | [Logout](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/classes/api.dart#L90-L130) removes saved password and token on 200/401, not every failure. [Interceptor](https://github.com/ManMike512/lit_app_flutter/blob/8e3a7a3d44eed3bc867cb6f3941efe142d563304/lib/classes/dio_logging_intercepter.dart#L5-L23) can record headers and bodies. | Keep local-first logout and separate local removal. Never copy logging, even in debug. A refused request is not proof of server revocation. |

## Observed integration pattern, not a provider specification

Flutter authenticates via `https://auth.literotica.com/` and calls `https://literotica.com/api/3/` with an `Authorization` header carrying a raw JWT:

1. **Sign-in & JWT fetch:**
   - `POST https://auth.literotica.com/login` with JSON `{ "login": "<username>", "password": "<password>" }` and a `CookieJar`.
   - On `200`, `GET https://auth.literotica.com/check?timestamp=<epochSeconds>` using the session cookies; returns a JWT string whose claims include `sub` (`userid`) and `exp` (expiration timestamp).
   - Sign-out: `POST https://auth.literotica.com/session/logout` with `Authorization: <jwt>`.
2. **Published-story Activity (F1):**
   - Current: `GET https://literotica.com/api/3/activity/wall?params={"chunked":1,"limit":25,"last_id":<id>}` with `Authorization: <jwt>`.
   - Archived: `GET https://literotica.com/api/3/activity/old/wall?params={"chunked":1,"limit":25,"last_id":<id>}` with `Authorization: <jwt>`.
   - Client filters items to `action == "published-story"` where `what` is a story submission object (`ActivityWall.fromJson`).
3. **Read-only Website Lists (F4):**
   - Index: `GET https://literotica.com/api/3/users/<userid>/lists` with `Authorization: <jwt>`, excluding `submission_type` in `['poem', 'audio', 'illustra', 'sg']`.
   - Entries (paged & searchable): `GET https://literotica.com/api/3/users/<userid>/lists/<listUrl>?params={"s":"<searchTerm>","page":"<page>","sort":"dateadd"}` with `Authorization: <jwt>`, returning `{ list: Lists, works: { data: Submission[], links, meta } }`.

[Signed-in scope](../design/ACCOUNT-COVERAGE.md) · [Stories](BACKLOG.md)
