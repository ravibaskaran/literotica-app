# Native integration gate (RR-08 / E9-S01)

**Approved by owner (2026-12-14) and wired in code; live handset verification open under RR-11.** Implemented in `TokenVault.kt`, `LiteroticaApiClient.kt`, `AppState.kt`, and `LiveAccountScreen.kt` per `AGENTS.md`.

**Phase 6.2 clarification:** the pattern below establishes authentication transport, not an independent identity assertion, refresh grant or cold restore. Member views remain locked in 0.2.1. Record authoritative evidence in the [contract log](PHASE-6.2-CONTRACTS.md) before native activation.

## Documented member pattern (from Flutter `lib/classes/api.dart` and `lib/controllers/login_controller.dart`)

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

## Implementation boundaries (enforced in code)

- **Encrypted JWT only:** `LiveAccountScreen` accepts username/password in memory for the `auth.literotica.com/login` + `/check` call and stores only the resulting JWT encrypted via `AndroidKeyStore` AES-GCM in `TokenVault.kt` (never saving plaintext passwords or cookies to disk).
- **Cloudflare challenges:** `LiteroticaApiClient.kt` surfaces `403` / `Cf-Mitigated: challenge` to `LiveAccountScreen` with **Verify in app** (`CloudflareVerifyScreen.kt`, pinned strictly to official Literotica HTTPS origins with in-memory `cf_clearance` + `User-Agent` only), manual Retry, and an explicit browser link (`literotica.com/my/`) rather than any automated bypass.
- **Scope preservation:** Member views in Launch V1 remain strictly read-only (`published-story` Activity and searchable/paginated Website Lists), store no credentials or private feeds in backups or fixtures, clear member lists/activity on sign-out or expiry, and never delete local device Library data. Live phone verification under RR-11 remains open.
