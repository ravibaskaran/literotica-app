# Android architecture

Compose owns UI and navigation; Rust owns domain logic and local persistence; SQLite owns durable reading data. [Requirements Reset](REQUIREMENTS-RESET.md) defines Launch V1; [Readiness](../delivery/READINESS.md) distinguishes build behavior from unapproved integration targets.

## Phase 6.2 planned boundaries

Use a process-scoped owner for vault ordering and session invalidation, without holding an Activity. Keep the verifier capability independent of login transport; a supported sign-in path does not prove restoration. Bind confirmation to the active generation and expected principal. Separate temporary credentials from verified persisted sessions. For downloads distinguish requested page, returned evidence and total. Carry the same verified sequence decision into both publication paths. See [contract investigation](../delivery/PHASE-6.2-CONTRACTS.md).

## Phase 6.1 invariants (required, not yet verified)

- The queue and full-story path must enforce the same coverage decision before publishing an offline revision. Keep requested and returned positions distinct and protect the last complete copy.
- One serialized vault owner must order save, rollback and invalidation. A session generation fences account changes; a separate operation identifier fences results and cleanup within a generation. A stale failure must not invalidate a newer session.
- Identity proof, endpoint permission and transient section availability are different states. A pending route carries only safe navigation intent and must not outlive cancellation or an incompatible account switch. Reuse one action policy from rendering through execution.

See [hardening acceptance](../delivery/PHASE-6.1-ACCEPTANCE.md) for the production paths and tests.

## Phase 6 boundaries (planned)

Keep a single session owner between TokenVault, approved member transport and Compose. Separate encrypted restoration, identity confirmation, network availability, expiry and account authorization. A JWT payload alone is not fresh identity proof. A storage exception is not a user logout. No automatic renewal unless a supported authorized flow exists.

Serialize restore and refresh. Tag private requests and pending callbacks with session generation and request identity. Check before applying success, failure or cancellation; an older rejection must not log out a new member. Invalidate before asynchronous logout, prevent a pending save from undoing it and never retain private data in navigation state, diagnostics or backup. Scope seen markers by member; keep existing local reading data independent.

Use typed capability decisions and browser destinations per [account matrix](ACCOUNT-COVERAGE.md). Keep session, collection and activity coordination out of the central AppState where practical. Shared story actions reuse existing domain policy. No additional dependency, transport origin or change to the visual baseline.

## Phase 5 design constraints (planned)

- **Page and revision ownership:** audit `fetchStoryPage`, `fetchFullStory`, `openLiveSubmission`, `downloadSelectedWork` and `store.rs` together. Retain bounded transport. Reject unsupported lengths rather than coercing them into complete works. Keep partial session pages outside the committed full-text index. Validate identity, ordering, page coverage and permission before transactional replacement. Never replace a good downloaded revision through ordinary reading.
- **Resume and concurrency:** separate Reader session generation from durable download job identity. Late replies cannot update a different work or cancelled job. Map page-relative anchors to stable existing positions; preserve legacy anchors and offer an explicit recovery path if mapping fails. Do not persist unauthorized content.
- **Shared state:** define completion once in P5-02.2 and reuse in P5-05.1. A saved position alone is not completion. Reaching a verified work end or an explicit mark-read counts; explicit unread overrides stale progress until reading resumes. Keep reading queue order separate from transfer jobs. Use stable work IDs, not titles.
- **Persistence:** use existing local ownership conventions. Test forward migration and rollback. Keep new presets, queue and derived suggestions outside existing backup payloads unless a versioned change is approved. Disclose exclusions and preserve unrelated state on restore. No private analytics.
- **Incoming links:** handle only an intentional single plain-text share. Parse strictly, require an exact approved public host and canonical HTTPS story path with one validated slug. Reject credentials, custom ports, query/fragment, encoded separators, traversal, lookalikes and other routes. Construct the request through the existing adapter, never fetch the supplied URL verbatim. No browser association claim.

## Current components

| Component | Responsibility | Boundary |
|---|---|---|
| Native Browse, Search and Reader | Shared story Search, category feeds, Phase 2 discovery hubs (Top Stories rankings, Top Tags, Authors, Contests), Phase 3 Editorial UI & `LayoutDensity` (`Compact` default / `Spacious`), Reader, local resume, Similar/Series/Author works, and host-implemented Phase 4 completeness (`P4-01`–`P4-09`: 8 languages, New Stories, Story Comments, Reader Quick Sheet, Series metadata, Random Authors, Help & Editorial) | Direct HTTPS requests go only to pinned `literotica.com` / `auth.literotica.com` origins via `EndpointConfig` (`assets/literotica_endpoints.json` + runtime `filesDir/literotica_endpoints.json` override) and `LiteroticaApiClient`. Routes without public JSON endpoints stay pinned-browser links. Handset verification is open under `RR-10`, `DE-08`, and `UI-07`. |
| Phone browser & verification WebView | Site writes (list edits, comments, ratings, following, registration, password recovery) stay in the default phone browser; manual Cloudflare challenges may open an interactive `WebView` (`CloudflareVerifyScreen.kt`) strictly on pinned Literotica origins | Browser links open only pinned HTTPS destinations (`www.literotica.com`, `literotica.com`, `auth.literotica.com`). The interactive `WebView` passes only in-memory clearance (`cf_clearance` + `User-Agent`) to `LiteroticaApiClient`, never saves cookies to disk/backups/logs, and never runs for normal reading, search, or account screens. |
| Member adapter | Native `auth.literotica.com` sign-in (`TokenVault` AES-GCM encrypted JWT in `AndroidKeyStore`, no plaintext password saved) and read-only Activity / Website Lists | Scope reads by account, discard stale responses on expiry or switch, and keep raw private payloads out of device data, diagnostics, and backup. No launch site writes. |
| Rust, JNI and SQLite | Stable work identities, text anchors, history/local lists, verified download revisions, validation and restore transaction | Kotlin sends typed JSON through JNI. App-private local storage isolates saved works from site sign-out/expiry and removes inactive revision bodies when clearing downloads. |
| Backup and offline | Compose SAF `CreateDocument`/`OpenDocument` flow in `PrivacyScreen.kt`; validated Rust `v1`/`v2` format and atomic SQLite restore | Supports metadata-only `v1` and metadata + eligible `downloaded_revision` `v2` (up to 16 MiB) with preview and explicit exclusions. Preserve the last valid copy on failed download/refresh. Backup and site sign-out are independent. |
| Media | Existing audio/poetry data and fixtures retained | No production media routes or live retention commitment in Launch V1. |

A supported native authorization return is a future verified contract, not an inferred browser redirect. Do not intercept website links or treat browser UI behavior as proof of support. Authenticated acquisition, retention and export are separately approved even when reading is allowed. [Recovery](LIVE-FIRST-OFFLINE-FLOW.md) defines failure behavior; [Member reading](MEMBER-READING-V1.md) defines offline copy rules.
