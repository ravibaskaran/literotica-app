# Android architecture

| Owner | Responsibility |
|---|---|
| Android app, android/app/src/main/java/com/litapp | MainActivity creates process-backed session storage. Compose screens render AppState and route intents. Use [UI baseline](UI-BASELINE.md) for references. |
| Kotlin core | Repo sends typed JSON over JNI to Rust. LiteroticaApiClient performs bounded calls using EndpointConfig, asset defaults and optional filesDir/literotica_endpoints.json. Never log configuration or account data. |
| Rust and SQLite, crates/litapp-core | Stable work and revision IDs, text anchors, Library, full-text index, validated restore and transactional replacement. Test forward migrations and rollback. |
| Membership | MemberVaultOwnerRegistry.forProcess orders encrypted TokenVault operations. MemberSessionCoordinator fences session changes. See [identity evidence](../delivery/NATIVE-INTEGRATION-EVIDENCE.md). |

## Invariants

- The queue and full-story path must enforce the same coverage decision before publishing an offline revision. Keep requested and returned positions distinct and protect the last complete copy.
- One serialized vault owner must order save, rollback and invalidation. A session generation fences account changes; a separate operation identifier fences results and cleanup within a generation. A stale failure must not invalidate a newer session.
- Fresh session issuance, token-only restoration, verified profile identity, endpoint permission and transient section availability are different states. A pending route carries only safe navigation intent and must not outlive cancellation or an incompatible account switch. Reuse one action policy from rendering through execution.
- **Page and revision ownership:** audit `fetchStoryPage`, `fetchFullStory`, `openLiveSubmission`, `downloadSelectedWork` and `store.rs` together. Retain bounded transport. Reject unsupported lengths rather than coercing them into complete works. Keep partial session pages outside the committed full-text index. Validate identity, ordering, page coverage and permission before transactional replacement. Never replace a good downloaded revision through ordinary reading.
- **Resume and concurrency:** separate Reader session generation from durable download job identity. Late replies cannot update a different work or cancelled job. Map page-relative anchors to stable existing positions; preserve legacy anchors and offer an explicit recovery path if mapping fails. Do not persist unauthorized content.
- **Shared state:** share one completion rule across search and Library. A saved position alone is not completion. Reaching a verified work end or an explicit mark-read counts; explicit unread overrides stale progress until reading resumes. Keep reading queue order separate from transfer jobs. Use stable work IDs, not titles.
- **Persistence:** use existing local ownership conventions. Test forward migration and rollback. Keep new presets, queue and derived suggestions outside existing backup payloads unless a versioned change is approved. Disclose exclusions and preserve unrelated state on restore. No private analytics.
- **Incoming links:** handle only an intentional single plain-text share. Parse strictly, require an exact approved public host and canonical HTTPS story path with one validated slug. Reject credentials, custom ports, query/fragment, encoded separators, traversal, lookalikes and other routes. Construct the request through the existing adapter, never fetch the supplied URL verbatim. No browser association claim.

## Transport

Use only the three pinned official HTTPS origins in [project rules](../../AGENTS.md). Follow the [public adapter contract](../delivery/PUBLIC-FOCUS-SOURCE.md). No HTML scraping. Keep network errors, challenges, access denials and valid empties distinct. Stop on challenge; verification is explicit and manual in a restricted WebView, not a reading or account browser. Match in-memory clearance to the user agent. Never persist clearance or import browser state. Bound retries to the original action and current session.
