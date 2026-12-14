# Native integration gate (RR-08 / E9-S01)

**Owner permission granted for Literotica; member pattern documented from `ManMike512/lit_app_flutter` (inspected via GitHub API on 2026-12-14).** Live member integration remains gated until the `AGENTS.md` boundary and sign-in/Cloudflare approach are confirmed.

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

## Boundary conflicts requiring owner decision before RR-11

- **Native login vs browser-only rule:** Flutter collects username/password in a native form (`LoginScreen`) and stores credentials/JWT in `SharedPreferences`. Current `AGENTS.md` forbids a native login form, credential/cookie capture, and direct app Internet access.
- **Cloudflare challenges:** `auth.literotica.com` and `literotica.com/api/3` can trigger Cloudflare `403` / `Cf-Mitigated: challenge` gates; no automated bypass is allowed, so user confirmation is needed on how to handle auth when Cloudflare challenges a native client.
- **Scope preservation:** Even after RR-08 opens, LitApp keeps Launch V1 member scope read-only (published-story Activity and read-only Lists), stores no credentials/private feeds in backups or fixtures, and never deletes local device Library data on sign-out.
