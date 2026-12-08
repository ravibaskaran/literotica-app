# Android architecture

## Responsibilities

| Boundary | Owns |
|---|---|
| Android app with Kotlin and Jetpack Compose | Navigation, UI semantics, System/Light/Dark preference, deterministic cover drawing, media playback and Android share/browser intents. |
| Kotlin bridge and ViewModels | StateFlow, route-level state, bounded paging, typed error mapping, request identity and cancellation. Own browser launch state here. |
| Rust core through UniFFI | Ordinary HTTP for supported public resources, parsing, canonical IDs, atomic downloads, SQLite/FTS5, metadata and indexed text-window reads. |
| Installed browser, preferably a Custom Tab | Literotica login and recovery, site cookies, real manual verification, member-only data and mutations. Literotica owns its forms and account UI. |

Suggested directories: android/app, android/core-bridge, android/baselineprofile, crates/litapp-core, crates/litapp-ffi, tools/bindgen and fixtures. Keep Kotlin DTOs compact. Prefer openReader(workId) → manifest and readBlocks(revisionId, fromOrdinal, limit, byteBudget, operation) → blocks. Start with 32 blocks or 64 KiB per read. Bound both native and Kotlin caches. A jointly owned operation token cancels network reads, backoff and foreground prefetch; durable downloads belong to the job queue.

## Titles, identity and cover selection

1. Resolve the source’s stable work ID or a normalized canonical work URL. If the first fetch has only a URL, assign a persistent local cover key and alias a later discovered ID to it. Retain the cover key when the work is renamed. Titles alone collide.
2. When category is verified as Illustrated, image use is enabled, and the adapter supplies an eligible work attachment, use the first valid attachment in source order. Eligibility requires association with that same work and an approved media origin, allowed image format, bounded decoded size, and availability under network preferences. Recheck origins on redirects. Decorative banners, avatars, related works, ads and third-party trackers are ineligible.
3. Use the title jacket while the attachment loads or when metadata, permission, cache or decoding fails. Show the canonical title beside the image. If thumbnails are disabled for privacy, draw the jacket even for illustrated works. Full-size artwork is a separate explicit reader action. A series cover, when source-provided and usable, belongs to the series entity.
4. Cover version 1 uses SHA-256 to hash UTF-8 of the exact string `litapp-cover-v1\n` followed by the stable cover key. The separator is one LF byte. Take unsigned digest bytes 0, 1 and 2. Palette = byte 0 modulo 6; motif = byte 1 modulo 3; phase = byte 2. Match exports/cover-vectors.json. The title is ordinary accessible text, never an input to image synthesis.
5. Compose implements the motif with Canvas inside a clipped lower band. Place the work title in a measured text box above it. In the reference, each of 14 strokes joins 61 points. Let u range from 0 to 1 across the width and j from 0 to 13. Normalized y is 0.69 + 0.033j + offset. For folded contours, offset = 0.33 × abs(u − 0.45). For waves, offset = 0.085 × sin(π × ((1.25 + 0.45 × motifIndex) × u + phase / 255)). Clip to the lowest 29% of the jacket. Full rules and palette order are in UI-GOALS.md and exports/design-tokens.json. The example jackets are generated programmatically for every render. Recompute text when title, locale or font scale changes. Artistic seed remains stable. Cache only bounded layout computations, keyed by generator version, key, title revision, dimensions, locale and font settings.

## State and persistence

| Entity | Suggested keys and rules |
|---|---|
| work | Local work ID, unique source identity, canonical URL, cover key, current title/author/category, published revision. |
| revision / block | Stage download first. Publish complete revision in one transaction. Index (revision_id, ordinal). Keep semantic paragraph ID and text offsets for restore after reflow. Retain previous complete revision after refresh failure. |
| attachment | Work ID, source media ID, stable source order, MIME, origin, pixel size, cached path/cache revision and attribution. Store only allowed work media. |
| local_list / membership / bookmark | Device-local scope. Unique list/work pair. Bookmark stores work ID, revision, paragraph identity, offset, and optional note. A local list matching a site list’s name is still independent. |
| FTS index | Index eligible local text. Maintain insert/update/delete transactionally. Rebuild once when migrating an existing populated library. |
| pending download | State, progress, checkpoint, constraints and last error survive process death. |
| device preferences | DataStore holds app theme, reader override, typography, privacy/history and download policy. Local values do not mutate the website’s Options. |
| web destination | Transient feature key, validated target and return route. Save only the minimum app navigation anchor needed to restore state. Browser owns credentials and membership. |

## Account navigation contract

A native Account screen works before and after website sign-in. It offers Sign in or switch account and Open member control panel. Never infer signed-in identity from a Custom Tab launch, return, elapsed time, or a visually dismissed page.

Maintain a registry of destination key, user-facing label, official origin, verified deep link if available, menu breadcrumb and last validation. First implementation uses **https://www.literotica.com/my/** for the control panel. Where only the label is verified, display the breadcrumb (for example “Control panel → Works → Pending”) and open the panel with that instruction. Use an exact subroute only after confirming it actually reaches the intended view on-device. Some website routes use client-side navigation. A help article URL is a source of evidence, not a management URL.

Use AndroidX Browser CustomTabsIntent with a supported installed browser. Offer the default external browser on missing Custom Tabs support, browser incompatibility or a user preference. Handle a missing URL handler without dropping the reader anchor. Prefer the same browser profile across member actions. Do not supply a local username/password form or set an app flag claiming sign-in succeeded. After logout on the official site, on-device items persist. Site cookies and third-party sign-in state remain under the browser’s controls.

Native private-account sync is a separate integration decision: require an official supported authorization contract, scoped identity, revocation, account switching, account-partitioned caches and server-confirmed mutations before implementing it. Browser-only V1 meets membership management by letting the member use the live website. It does not populate native screens with private account data.

## Manual verification and return

| Event | Outcome |
|---|---|
| Confirmed challenge response, including cf-mitigated: challenge | End the native request, pause speculative requests for that destination, preserve canonical target and reader state. Show Verification required. |
| Access denied without that signal | Generic restricted-page treatment with Open on website. Avoid naming a CAPTCHA or prescribing a solve. |
| Reader selects Open browser to verify | Open the actual validated HTTPS page that was requested using the browser session. If the site presents a CAPTCHA, the user completes it personally on the real origin. |
| Website succeeds | Continue the intended reading or account operation in the same browser. Successful verification applies according to that browser and site. |
| User closes/cancels | Restore the native route, query, list position or paragraph anchor. An Activity resume event supplies no evidence of success. |
| User taps Retry in litapp | Make one ordinary public request on that explicit action. If challenged again, offer Continue on website or Read saved copy. No automatic retry loop. |
| Offline, no browser, or site still declines | Explain the observed state; keep accessible downloads available. No cached copy → Back to library. |

The integration has no challenge automation, credential interception, session-cookie import, clearance export or browser-to-Rust token bridge. A website solve is useful on its own even if the native transport continues to be challenged. A public browser return never completes a pending mutation automatically.

## Catalogue, performance and release

- Keep adapters independent for search, category feed, story, series and illustrated attachments. Use sanitized fixtures for the raw supported response; a rendered DOM fixture documents UI behaviour only. Bind pagination to query/locale/sort. A category’s More button needs its own supported continuation.
- Keep network, database, image decoding and FTS outside composition. Use stable LazyColumn keys and content types, split pathological paragraphs at text-safe boundaries and restore the logical anchor across recomposition. Keep cover geometry lightweight; do not allocate a bitmap per row per frame.
- Package one Rust shared library per shipped ABI and generate bindings with a matching, pinned UniFFI version. Validate minified release startup, 16 KiB native-page compatibility, and FFI cancellation. Include a Baseline Profile journey for cold start → downloaded work → scroll → bookmark restore.
- Performance acceptance: measure cold start, time to first readable paragraph, p95/p99 frame duration and missed deadlines on a physical lower-tier arm64 device. Use a 500-page fixture, large text, fast scrolling and theme switching. At 120 Hz the display budget is about 8.3 ms. Static renders provide no measured frame rate.

## Acceptance cases Codex should automate

- Same cover key yields identical palette/motif/phase in browse, details and downloads, after app restart and across themes. Renaming updates cover text. Duplicate titles have independent identities. Handle empty titles, emoji, mixed scripts, RTL, 200% font scale and a long unbroken word.
- Ordinary work with an unrelated page image → title jacket. Illustrated work with eligible attachment → attachment. Failed decode, wrong origin, disabled images, or offline cache miss → stable jacket. Network and decoding cannot block first prose.
- Previously completed download remains readable after an interrupted refresh. Migration preserves bookmarks and rebuilds searchable text. Cancelling an abandoned query cannot replace the new search results.
- Local Save never adds a site Favorite. Site sign-out never deletes local downloads. Custom tab dismissal never marks a web save/vote/submission complete.
- Simulate challenge → browser launch → cancel, and challenge → browser return → retry still restricted. Assert one request per explicit retry, no background escalation, proper destination validation, and anchor restoration after process recreation.

References: [Android Custom Tabs](https://developer.chrome.com/docs/android/custom-tabs), [Cloudflare challenge response](https://developers.cloudflare.com/cloudflare-challenges/challenge-types/challenge-pages/detect-response/), [Cloudflare solve issues](https://developers.cloudflare.com/cloudflare-challenges/troubleshooting/challenge-solve-issues/), [Android Compose Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3).
