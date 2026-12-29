# Android architecture

| Owner | Responsibility |
|---|---|
| Compose and AppState | Navigation, UI state, request ownership and cancellation. UI events delegate to the owner instead of directly fetching or writing data. |
| Kotlin client | Bounded JSON requests to pinned origins. EndpointConfig uses asset defaults and an optional local override at `filesDir/literotica_endpoints.json`. [Public reads](../delivery/PUBLIC-FOCUS-SOURCE.md) and [member sessions](../delivery/NATIVE-INTEGRATION-EVIDENCE.md) have distinct permissions. |
| Repo and JNI | Typed requests and bounded responses across the Rust bridge. Report errors without payloads or secret material. |
| Rust core and SQLite | Durable Library, revision identity, anchors, reading state, annotations, full-text search, transfer jobs and transactional metadata restore. |
| Android speech | One playback owner, Android TextToSpeech, audio focus, media session and foreground playback service. No embedded speech model or saved audio. |

## State invariants

- **Reader:** the latest valid open owns navigation, errors and loading. Page loads check work, revision and Reader epoch. A selection generation fences explicit jumps. Persist an accepted viewport, not the initial render. Flush a pending valid scroll before reflow; restore paragraph and UTF-16 offset and establish a new baseline. Keep bookmarks distinct from passive progress.
- **Discovery:** preserve the visible page until a response succeeds. Keep the failed target separately for Retry. An interrupted retry can restore the target but must not revive expired challenge state. Reject responses from obsolete requests or languages.
- **Search:** validate a saved query both ways before persistence. Limits: 16 KiB encoded, 500 query characters, 50 items per filter collection, 120 characters per item. Invalid legacy presets are not silently broadened. A shared link must be one canonical HTTPS story link with a safe slug; reconstruct the request through the adapter.
- **Privacy:** session and operation ownership guard member reads. Keep list disclosures transient, keyed by the owning surface and stable work identity. No private account content in diagnostic or backup data.
- **Storage:** stable work IDs are not titles. Publish only validated complete revisions, fenced by transfer generation. Refresh failure preserves the last good copy. Completion requires an explicit action or verified end. Reading queue and transfer queue are separate. Validate ownership, size, collisions and references before atomic restore. Metadata backup is not an export of prose.
- **Listen:** bind utterances to the current work, revision and playback generation. A preview cannot authorise narration. Require permission, verified local voice and explicit Play; respect focus loss, route constraints, timer, stop and revocation. No automatic restart or transmission to a fallback engine.

See [requirements](REQUIREMENTS-RESET.md) for user-visible behaviour and [toolchain](../delivery/TOOLCHAIN.md) for the native build and verification order.
