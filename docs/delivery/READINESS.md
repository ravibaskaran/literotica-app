# Release decision

**0.4.23 (33): testing only. REL-01 is open.** The signed package and installed copy match. The owner has not authorised distribution. [Progress](PROGRESS.md) separates build checks, device identity and observed journeys.

## Candidate identity

| Check | Expected value |
|---|---|
| Package | `com.litapp`, arm64-v8a, minimum API 26 |
| Source commit | `af9e9f61bdf7860cb903cba2046b18828a9d6ffb` |
| Source tree | `ecbad7b01fb79d58f44e804d3e0d7e385be5f276` |
| Signed APK | `.cache/release/litapp-0.4.23-arm64-v8a-signed.apk`, 4,669,359 bytes |
| APK and installed base SHA-256 | `8C90098438970CD363EC71B69A19E91FDAD206FC9769F1B6A1C7031A62D71AB7` |
| Signer certificate SHA-256 | `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0` |
| Packaged liblitapp_ffi.so | 2,369,816 bytes, SHA-256 `4429F43F1966928978E580A038103AC9E7D2BA7CAB51D316CAF473A42D512627` |
| R8 mapping ID in DEX | `4a9e49ec6931bf786318d718758c3c97a816a274838d45d28dcf5f1cb8a0b495` |

## Acceptance gates on this digest

| Gate | Status | Observed result or required decision |
|---|---|---|
| DL-02 · Offline | **BLOCKED** | Bounded public catalogue check on the exact digest found no eligible single-page work; a sampled Details showed "Downloads are off for this story". No save or eligibility bypass attempted, and a disconnected pass is not claimed. Requires an owner-approved eligible work and a decision on network isolation. |
| LS-12 · Listen | **PARTIAL PASS** | Local Google en-AU (system default, installed local voice) played an approved public Library story: `Playing on this device` → `Paused` → `Playing`; owner confirmed audible Play, Pause silence and Resume. Stop removed the bar, `ListenPlaybackService` was absent and owner confirmed silence. Background, timer, route, interruption and process-death cases remain **OPEN**; online/external narration is **DEFERRED**. |
| Member lists | **PASS** | Read Later opened natively; search, clear, inline Story info, Reader open and return preserved list and panel context with no website handoff. Paging was not available for that one-page list; its observed sort set was Date added only. A native custom list opened, searched, cleared and paged Page 1 ↔ Page 2 with Previous/Next without a browser. Favorite Stories sort (Date added ↔ Title A-Z) reordered rows. |
| Local data | **PARTIAL PASS** | On the exact digest, an owner-approved temporary local list was created, renamed, used for SaveDestination add/remove/reopen persistence checks, and deleted; existing local data stayed intact. Normal rapid toggle ended in persisted state. History clear dialog Cancel closed and preserved history; destructive Clear was never tapped. Host review found non-blocking SaveDestination edge-case risks not reproduced on device (listed in [Backlog](BACKLOG.md)). Destructive confirmation, error paths and restore remain **OPEN**. |
| Reader and recovery | **PARTIAL PASS** | Scroll + Aa text size change (21 → 24 sp) preserved passage and progress; no-movement line spacing change (1.5× → 1.7×) preserved the anchor; immediate Back and reopen restored the same passage; prior appearance (21 sp, 1.5×, Match app) was restored. Interrupted retry/manual verification and challenge round trip were not naturally encountered and remain **OPEN**; outages and challenges were not provoked. |

## Scope and decisions

- **Not observed / OPEN:** signed-in process death and account switch, full challenge round trip, destructive restore, interrupted Retry/manual verification, and remaining Listen lifecycle cases. Do not interrupt the active session. Routine logout retesting is excluded by owner request.
- **WAIVED for this scope, not passes:** backup/restore handset testing, timing, temporary settings/network changes and NX-10 visual/accessibility comparisons.
- **Accepted constraints:** session-only membership, metadata-only backup, transient app-private WebView cookie-store risk, legacy over-limit presets may not reopen. See [integration](NATIVE-INTEGRATION-EVIDENCE.md).
- **DEFERRED:** multi-page offline acquisition and online/external narration or fallback. **BLOCKED:** MX-05 conditional member reads, T-06 additional runtime test dependencies, and DL-02 pending an eligible work/decision.
- **Decision:** 0.4.23 is retained with no version bump; no release-impacting blocker was reproduced in normal acceptance. REL-01 remains open for this exact digest pending owner disposition of the BLOCKED/OPEN items above. A changed build needs fresh evidence; retention, publishing and distribution remain separate owner decisions with no pruning or uploads authorised.
