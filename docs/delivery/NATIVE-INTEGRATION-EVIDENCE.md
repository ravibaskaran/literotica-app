# Member session and verification

**H-02: SessionOnly.** This is the production trust boundary. [Account coverage](../design/ACCOUNT-COVERAGE.md) defines destinations. [Progress](PROGRESS.md) records what has been observed.

## Fresh sign-in

- Accept credentials only in the native form after explicit user action. Use a fresh isolated attempt against the pinned authentication origin. No password storage, background replay, browser import or credentials in diagnostics.
- Require fresh issuance, valid token structure and lifetime, and an accepted session-dependent read before promotion. A typed username, locally decoded token, generic success response, browser state or public list does not establish identity.
- Keep the active session in process memory. Rotation is not a new sign-in. Process death returns to guest. Do not enable token restoration without a supported independent token-only revalidation contract.
- Fence results by session generation and operation ID. Never expose an earlier member's data after cancellation, expiry or sign-out. Local removal must not depend on remote logout succeeding. Local reading data is independent.

## Read scope

Use the existing bounded client and exact origin checks. The current and archived Activity routes are `activity/wall` and `activity/old/wall` under the official version 3 API. Accept published-story items only. Use the current member's `users/{id}/lists` index and matching list items route. Validate identity and item type before display. Do not forward authorisation to arbitrary URLs. These routes are integration constraints, not a general account API.

## Manual challenge boundary

A challenge is not an authentication success. Stop the blocked operation. Only a user-initiated, visible verification screen may handle the challenge; ordinary browsing and reading stay native. Top-level navigation is restricted to pinned official HTTPS origins. The widget host is not a general navigation destination. No automated challenge handling or inspection of third-party browsers.

`CloudflareCookieGate` orders cleanup around verification. Third-party cookies and DOM storage are disabled. Only the required clearance and matching user agent may be passed in memory to the current pinned retry. Never export, trace or manually persist them. Android's app-private WebView store can outlive an abrupt process exit before cleanup. This residual platform risk is accepted for this scope, not proof of memory-only storage. Widget compatibility remains unverified until a natural challenge occurs.
