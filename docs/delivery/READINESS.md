# Release decision

**0.4.23 (33): REL-01 authorised by the owner's conditional authorisation for this exact digest.** The signed package and installed copy match. REL-01 is recorded only for digest `8C90098438970CD363EC71B69A19E91FDAD206FC9769F1B6A1C7031A62D71AB7`; it is not distribution or publishing permission, is not a waiver of OPEN/WAIVED/DEFERRED/BLOCKED items, and a changed build needs fresh evidence. Owner residual dispositions are recorded below; independent QA concurred on 2026-12-29. [Progress](PROGRESS.md) separates build checks, device identity and observed journeys.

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

| Gate | Status | Observed result or owner disposition |
|---|---|---|
| DL-02 · Offline | **BLOCKED (owner disposition recorded)** | Bounded public catalogue recheck on the exact digest checked several public single-page candidates; all showed "Downloads are off for this story". No eligible single-page `allow_download` work was found, and no save, scraping, eligibility bypass or disconnected pass was attempted. Owner explicitly accepted the unverified offline-lifecycle gap on 2026-12-29; revisit only if an eligible work is provided. |
| LS-12 · Listen | **PARTIAL PASS (owner disposition recorded)** | Local Google en-AU (system default, installed local voice) played an approved public Library story: `Playing on this device` → `Paused` → `Playing`; owner confirmed audible Play, Pause silence and Resume. Stop removed the bar, `ListenPlaybackService` was absent and owner confirmed silence. Background, timer, route, interruption and process-death cases remain unobserved OPEN; owner explicitly accepted the residual unverified lifecycle on 2026-12-29 and skipped those checks. Online/external narration and fallback remain DEFERRED. |
| Member lists | **PASS** | Read Later opened natively; search, clear, inline Story info, Reader open and return preserved list and panel context with no website handoff. Paging was not available for that one-page list; its observed sort set was Date added only. A native custom list opened, searched, cleared and paged Page 1 ↔ Page 2 with Previous/Next without a browser. Favorite Stories sort (Date added ↔ Title A-Z) reordered rows. |
| Local data | **PARTIAL PASS (owner disposition recorded)** | On the exact digest, an owner-approved temporary local list was created, renamed, used for SaveDestination add/remove/reopen persistence checks, and deleted; existing local data stayed intact. Normal rapid toggle ended in persisted state. History clear dialog Cancel closed and preserved history; destructive Clear was never tapped. Host review found non-blocking SaveDestination edge-case defects, not reproduced in normal device flow; owner explicitly accepted them as Backlog follow-up for a future patch and accepted the unverified destructive/restore/error paths on 2026-12-29. |
| Reader and recovery | **PARTIAL PASS (owner disposition recorded)** | Scroll + Aa text size change (21 → 24 sp) preserved passage and progress; no-movement line spacing change (1.5× → 1.7×) preserved the anchor; immediate Back and reopen restored the same passage; prior appearance (21 sp, 1.5×, Match app) was restored. Interrupted Retry/manual verification and full challenge round trip were not naturally encountered and remain OPEN; owner explicitly accepted this residual risk on 2026-12-29. Outages and challenges were not provoked. |
| Signed-in process death / account switch | **OPEN (owner disposition recorded)** | Not observed on this digest; owner explicitly accepted the residual risk on 2026-12-29. Routine logout retesting remains excluded by owner request. |

## Scope, dispositions and decisions

- **Owner explicit dispositions (2026-12-29):** accepted the DL-02 gap if no eligible work exists; accepted the LS-12 residual unverified lifecycle; accepted the unobserved interrupted Retry/manual verification and challenge round trip; accepted signed-in process death/account-switch risk; accepted destructive Clear-history confirmation, restore and error paths as unverified; accepted the non-blocking SaveDestination edge defects as Backlog follow-up. None of these is recorded as a test pass.
- **Not observed / OPEN:** the items listed above remain unverified on their recorded terms. Do not interrupt the active session; routine logout retesting is excluded by owner request.
- **WAIVED for this scope, not passes:** backup/restore handset testing, timing, temporary settings/network changes and NX-10 visual/accessibility comparisons.
- **Accepted constraints:** session-only membership, metadata-only backup, transient app-private WebView cookie-store risk, legacy over-limit presets may not reopen. See [integration](NATIVE-INTEGRATION-EVIDENCE.md).
- **DEFERRED:** multi-page offline acquisition and online/external narration or fallback. **BLOCKED:** MX-05 conditional member reads and T-06 additional runtime test dependencies remain outside this release decision; DL-02 remains blocked by absence of an eligible work.
- **Decision:** REL-01 is recorded for the exact verified digest above under the owner's conditional authorisation, after independent QA concurrence and verified signed/installed digest match. It is not distribution or publishing permission, and no APK upload, GitHub Release or pruning is authorised. A changed build needs fresh evidence; retention and publishing remain separate decisions.
