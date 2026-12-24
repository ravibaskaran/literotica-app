# Native authentication evidence

**Native transport exists. Neither mode is ready to enable.** A means verified app sign-in with password-free restart while valid. B means verified app sign-in for this process only, including ordinary screen recreation, with explicit sign-in after process death. The only extra requirement for A is a safe persisted-session lifecycle. B cannot substitute for missing fresh identity evidence. Website access is neither mode.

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

## What evidence would change the result?

Ask for a provider-authored specification or sanctioned, non-sensitive field description. No raw request/response, password, screenshot of personal data, token or cookie. No need for browser login: a successful Control Panel session cannot establish what the app's credential authorizes.

1. **Fresh (A and B):** Does the supported native exchange provide a separate authenticated viewer identity bound to this session? If so, which official origin, method, credential type, stable ID field, failure semantics and permitted read scopes? Verify the expected subject against that authority. Never infer identity from the submitted username, decoded token, check success or list ownership. If proof depends on temporary login cookies, verify within the same isolated attempt before clearing them.
2. **Restart (A only):** Can the same authority revalidate an unexpired app token without cookies or a password after process death? Specify expiry, rejection, revocation, logout and any supported renewal. **A does not require automatic refresh** if valid tokens can be revalidated and expiry returns to explicit sign-in. Do not promise indefinite login. Never retain login cookies to simulate this.
3. **Alternative evidence:** only evaluate a provider-designated identity assertion for this client with approved trust, audience, lifetime, rotation and revocation rules per [RFC 8725](https://www.rfc-editor.org/rfc/rfc8725.html). No inferred issuer, keys, algorithms or custom crypto. This is not evidence such an assertion exists.
4. **Authorization:** record approved read scope separately. No private endpoint enabled without that scope. Provider evidence permits a reviewed implementation, not a release pass. Owner performs the live acceptance journey later.

## Existing transport, not permission to activate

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

## 0.3.1 independent coverage note

0.3.1 keeps production fail-closed (`Unavailable`, neither A nor B). It adds production-boundary tests for explicit Persistent opt-out staying process-memory only across rotation with zero vault writes, failed local removal retaining honest presence and retrying without remote logout, expired quarantined sessions being dropped, removal confirmation copy/scope, and production defaults keeping both verifier and restart-proof gates false. No credentials, tokens, cookies, claims, endpoints or flags were added or activated; NA-06 and NA-07 remain blocked.

## Baseline gaps found at e41fbd9 (host hardening implemented in 0.2.4 and 0.3.0; activation still blocked)

Paths below were relative to android/app/src/main/java/com/litapp at e41fbd9. The fail-closed guards, per-attempt transport isolation, strict JWT candidate parsing, verified-before-save orchestration, session-only memory path and durable/pending vault cleanup are implemented and host tested. 0.3.0 adds a process-scoped `MemberSessionStateController` so a section-401 quarantine survives Activity recreation without promoting Verified or permitting private reads, unified verification decisions for fresh sign-in/foreground retry/cold restore with distinct transport capabilities, explicit opt-in before any Persistent save with opt-out/SessionOnly performing no vault write, and failed-save warning/presence persistence across rotation. The missing provider evidence below still blocks activation; fresh identity proof and read scope (NA-06) and password-free restart revalidation (NA-07) remain absent.

- account/MemberLoginGuard.kt:25, MemberIdentityPolicy.kt:33-34 and ui/AppState.kt:3106-3138 currently force unconfirmed. Replace the single capability assumption with separate fresh and restore support, default unavailable. Keep existing defenses at UI, transport and vault. A build flag is never proof of an individual session.
- core/LiteroticaApiClient.kt:147,213-214,899-939 shares a cookie jar across attempts and clears it on logout too. A late logout could interrupt a new exchange. Isolate by attempt, retain pinned transport protections, clear in finally and test interleaving. parseJwtSession at :1274 decodes claims only, accepts missing expiry as zero and falls back to typed username. Reject invalid lifetime/subject for activation and never treat a fallback label as identity.
- ui/AppState.kt:3293-3341 assigns and attempts to save before verifying. Hold a candidate privately, verify, check generation, then promote and optionally persist. A storage failure must not claim persistence. B must skip storage entirely, not return while Verifying because save is prohibited. Keep B alive across rotation without serializing credentials. Preserve legacy removal and avoid silently reviving another account.
- ui/AppState.kt:3038-3104,3141-3171,3255-3267: quarantine restored tokens until verified. Distinguish expiry, rejection, transient outage and denied section. Reject stale responses after logout, including a check that completes during a different sign-in. Never dispatch a known expired token.
- core/TokenVault.kt:265-275 and account/MemberLogoutPolicy.kt: a marker can prevent restore without confirmed deletion. Distinguish logically signed out from physically removed. Keep a retry path for outstanding cleanup. Never imply browser logout.

[Acceptance](READINESS.md) separates the two modes. [Account coverage](../design/ACCOUNT-COVERAGE.md) owns read scope and browser boundaries.
