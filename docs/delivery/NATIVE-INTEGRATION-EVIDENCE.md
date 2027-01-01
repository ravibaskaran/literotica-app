# Member session and verification

**H-02: Persistent (opt-in saved login).** Fresh sign-in defaults to process memory; an explicit **Keep me signed in on this device while my session is valid** opt-in stores only the session token in the OS-encrypted vault. Cold restore revalidates through the approved H-02 v2 member read before private content unlocks. [Account coverage](../design/ACCOUNT-COVERAGE.md) defines destinations. [Progress](PROGRESS.md) records what has been observed.

## Fresh sign-in

- Accept credentials only in the native form after explicit user action. Use a fresh isolated attempt against the pinned authentication origin. No password storage, background replay, browser import or credentials in diagnostics.
- Require fresh issuance, valid token structure and lifetime, and an accepted session-dependent read before promotion. A typed username, locally decoded token, generic success response, browser state or public list does not establish identity.
- Keep the active session in process memory during the process. Rotation is not a new sign-in. With explicit opt-in, persist the session JWT, user ID, username and expiry in AndroidKeyStore-backed encrypted storage; never store passwords, plaintext tokens or browser cookies.
- On cold restore, require a valid future expiry, positive user ID and an accepted bounded member read before exposing private content. A confirmed rejection or locally invalid saved login clears the saved credential durably. Transient offline, timeout, rate-limit or unavailable results keep the saved login and stay retryable. Sign-out and local removal clear the saved login without touching local Library data; a failed clear keeps its cleanup retry path.
- Fence results by session generation and operation ID. Never expose an earlier member's data after cancellation, expiry or sign-out. Local removal must not depend on remote logout succeeding. Local reading data is independent.

## Read scope

Use the existing bounded client and exact origin checks. The current and archived Activity routes are `activity/wall` and `activity/old/wall` under the official version 3 API. Accept published-story items only. Use the current member's `users/{id}/lists` index and matching list items route. Validate identity and item type before display. Do not forward authorisation to arbitrary URLs. These routes are integration constraints, not a general account API.

## Manual challenge boundary

A challenge is not an authentication success. Stop the blocked operation. Only a user-initiated, visible verification screen may handle the challenge; ordinary browsing and reading stay native. Top-level navigation is restricted to pinned official HTTPS origins. The widget host is not a general navigation destination. No automated challenge handling or inspection of third-party browsers.

`CloudflareCookieGate` orders cleanup around verification. Third-party cookies and DOM storage are disabled. Only the required clearance and matching user agent may be passed in memory to the current pinned retry; the client replaces any prior clearance map and clears it after that retry completes or fails and on sign-out/account transitions. Never export, trace or manually persist them. Android's app-private WebView store can outlive an abrupt process exit before cleanup. This residual platform risk is accepted for this scope, not proof of memory-only storage. Widget compatibility remains unverified until a natural challenge occurs.
