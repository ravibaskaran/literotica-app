# Phase 6.2 investigation: what would unlock each feature?

[Plan](IMPLEMENTATION-PLAN.md) · [Backlog](BACKLOG.md) · [Acceptance](PHASE-6.2-ACCEPTANCE.md)

## Evidence boundary

Baseline: 0.2.1, local 89670a2. Static review of the Kotlin implementation, existing [member integration](NATIVE-INTEGRATION-EVIDENCE.md), [public integration](PUBLIC-FOCUS-SOURCE.md) and the reference Flutter reader via the project-local ghx. The reference was inspected on its default branch, not a pinned release. No live account, phone, API probing or story acquisition in this investigation. No public provider contract resolving the two unknowns was located. This is not evidence the capabilities do not exist.

## A. Native account

**Known.** LiteroticaApiClient.login submits the user-entered credentials to the existing official login flow and uses a temporary in-memory cookie jar for a separate check. It parses a returned token, then clears the cookies on the successful check path. This is authentication transport, not proof that a bearer-only restore can call that check. In AppState.verifyMemberSession both branches return an unconfirmed outcome. MemberIdentityPolicy returns Unavailable. Changing the flag alone cannot work. Sign-in currently collects credentials and can persist a token before this inevitable lock. MainActivity creates TokenVault and AppState anew, so instance-only locks do not order operations spanning recreation.

**Reference.** [Flutter API](https://github.com/ManMike512/lit_app_flutter/blob/HEAD/lib/classes/api.dart) and [login controller](https://github.com/ManMike512/lit_app_flutter/blob/HEAD/lib/controllers/login_controller.dart) show a cookie-bound check and a method named refreshToken which delegates to fetchToken. A failed check can call login again. This is not evidence of a refresh grant, an independently confirmed user ID or password-free process restart. Do not copy credential replay or token storage from that app.

**Preferred contract.** Obtain provider-supported evidence of the authenticated subject, returned by an authorized identity operation bound to the current credential, not merely a resource selected by the caller. Specify official origin, request method, authenticated transport, stable account ID, error/expiry semantics and authority for each member read. Require a separate answer for fresh sign-in and cold restore. Display only confirmed member information. MemberIdentityPolicy's existing comparison helper is usable only when supplied an actual authoritative result. Wire the success branch, mismatch rejection, transient and challenged outcomes into the real coordinator.

**Alternative for evaluation, not enabled:** if the provider documents a signed identity assertion intended for this client and the owner accepts it as the independent proof, use an established supported verifier with trusted issuer/key source, intended audience, token purpose, allowed algorithm, subject, validity and key rotation checks. Follow [JWT best current practices](https://www.rfc-editor.org/rfc/rfc8725.html). A session token is not automatically such an assertion. Signature validation alone does not prove current revocation status. Do not add packages, write cryptography, assume keys or change the identity rule without approval. If the only verified mechanism needs fresh user interaction, offer explicit sign-in; do not call it persistent login.

**Provider questions:** Does the existing check identify the authenticated member independently, or only issue a token? Which documented response binds a stable user ID to this credential? How can a native app revalidate after losing its login cookies? What is the supported expiration, revocation and renewal behavior? Which Activity and Lists reads are permitted? Request documentation or a sanitized field description only, never a credential or captured response.

**Without proof:** omit username/password controls and disable login at the state/transport entry as well as the UI. Keep guest Library and a labelled system-browser handoff, offer removal of existing encrypted login, and do not erase recoverable credentials just because the verifier is unavailable. Browser Back never proves app identity. This is a safe fallback, not resolution of H-02.

## B. Multiple pages

**Known.** The existing documented story read sends contentPage and receives meta.pages_count, submission and pageText. [Flutter Story](https://github.com/ManMike512/lit_app_flutter/blob/HEAD/lib/models/story.dart) uses [Meta](https://github.com/ManMike512/lit_app_flutter/blob/HEAD/lib/models/meta.dart), which reads only pages_count. This tells us what Flutter consumes, not every field the service returns. The [current download contract](../design/MEMBER-READING-V1.md) requires explicit eligible acquisition and complete publication.

In 0.2.1 parseReturnedPagePosition checks meta.current_page first, then meta.content_page. It can ignore a conflicting second field. These field names are parser candidates, not confirmed story API semantics; list or comment pagination does not establish story pagination. StoryDownloadSequence.finishError runs in both the queue and full fetch and blocks multiple pages without authoritative positions. The feed can therefore read online while saving fails. Do not change the final guard to accept request order.

**Preferred path:** first establish the actual response shape via approved normal app reads. Check an eligible work with at least three pages and a single-page control. Compare returned versus requested position, count, consistent work ID, version where available and permission across first, middle and last. Check distinct subsequent pages as part of standard reading, not speculative endpoint calls. A debug observer may report only enumerated field presence, integer types, normalized positions, counts, equality booleans and result categories. No bodies, URLs, raw field dumps, header values, identifiers or story hashes in logs. If the known names are absent, request a sanitized provider schema. Do not generate parameter variants.

**Decision table:**

| Evidence | Action |
|---|---|
| Authoritative ordinals on every page | Normalize the documented indexing exactly once. Require each ordinal to match the requested logical page and cover 1..N exactly. Retain count, content, permission and identity checks. |
| Documented equivalent, such as an ordered manifest of stable page IDs bound to the same work revision | Only after review and approval, verify each returned page against its manifest entry and complete coverage. No new route is assumed. Feed the same final proof decision to both callers. |
| Conflicting, mixed, invalid, repeated or changing evidence | Stop acquisition. Never fall back to a weaker rule on a bad response. Keep the prior good copy. |
| Only total count and prose available | Keep ordinary reading available and verified downloads disabled for that work. Reject early when no supported proof can be obtained. Request a supported contract. Total, request order, unique text, word counts and repeat fetches do not certify position. |

**Provider questions:** Which documented field, response metadata or manifest identifies the returned page, in what numbering scheme, and how is it bound to the requested work and revision? Can eligible works omit it? Is an approved complete-work representation available? Never infer permission to access a new endpoint.

## Decision log to complete

| Gate | Current evidence | Required to activate |
|---|---|---|
| Fresh native verification | Blocked: acquisition documented, independent subject not established | Approved identity semantics, implemented verifier and successful owner test |
| Cold restore | Blocked: no demonstrated token-only revalidation | Supported restore proof, expiry and revocation tests |
| Multiple pages | Conditional: known parser candidates, real response not confirmed | Approved position semantics or equivalent plus actual offline last-page test |

Record reference, approval, scope, date, tested build, outcome and residual limitation for each gate. A source reference is not user consent, and user consent is not evidence that a service supports an operation.
