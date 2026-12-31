# Release decision

## 0.6.1 status (signed candidate, NOT installed; live/device OPEN; NO-GO)

0.6.1 / versionCode 36 is host-verified, signed and preflight-verified as a candidate only. Source freeze `f822088f27fbb5561b411f84efcb1679f6cc972e` (tree `0a9f4b523dde8eabfdac66f656d5bc3254e34079`). The signed candidate is **NOT installed** and has no device/live acceptance evidence. **No REL-01 is requested or recorded for 0.6.1.** The 0.6.0 and earlier records below are historical for their own artifacts.

### 0.6.1 candidate identity

| Check | Expected value |
|---|---|
| Package | `com.litapp`, arm64-v8a, minimum API 26 |
| Version | versionCode 36 / versionName `0.6.1` |
| Source commit | `f822088f27fbb5561b411f84efcb1679f6cc972e` |
| Source tree | `0a9f4b523dde8eabfdac66f656d5bc3254e34079` |
| Signed APK | `.cache/release/litapp-0.6.1-arm64-v8a-signed.apk`, 4,751,279 bytes |
| APK SHA-256 | `C4DC046306F19C0491CB7BB153CB3B7571200BA826DDEDD5F18F63C98ACA8406` |
| Signer certificate SHA-256 | `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0` |
| Packaged liblitapp_ffi.so | 2,369,688 bytes, SHA-256 `89FBD938D6521DF585FF77EEFB0620E8F28DA7964855C76716BB8FD68B7E3BFA` |
| R8 mapping ID in DEX | `a0055b9efda64d98201556e1206dd05e3019c67444ca0fa39659434b0c7f70f5` |
| Final unsigned release APK | 4,732,132 bytes, SHA-256 `06A7611D98C22D41EE2816CCBA83E3F0A65756CDF5312F8DB5958CA8AAA740E0` |

### 0.6.1 acceptance gates

| Gate | Status | Observed result |
|---|---|---|
| Host source/tests | **PASS** | Frozen source `f822088`: Rust fmt/clippy and 119 tests; Android JVM 132 suites / 1176 tests, 0 failures/errors/skipped; lint 33 warnings / 33 hints / 0 errors; QA selftest 28 checks. Log `.cache/reader-run/061-host-chain2.log`; final native rebuild and release assemble rerun `.cache/reader-run/061-assemble-release2.log`. |
| Signed artifact/preflight | **PASS** | `.cache/release/litapp-0.6.1-arm64-v8a-signed.apk` 4,751,279 bytes, SHA-256 `C4DC0463...8406`, signer `97890d7f...eaa0`, packaged native byte-exact against fresh build, mapping/DEX provenance and sidecars verified; preflight PASS (`.cache/reader-run/061-preflight.log`) after adding the pinned signer gate. |
| Owner approvals | **APPLIED** | `AGENTS.md` narrow LitXDB network-policy exception remains applied; `android/app/build.gradle.kts` bumped to 0.6.1 / 36; 0.6.1 includes the owner-requested live LitXDB probe, verified `LocalOnly` + notice-version 2 enablement and audit fixes. |
| Install and exact-digest identity | **OPEN** | Not installed; no base.apk digest or device evidence for 0.6.1 (Poco not connected; owner said it will be connected later). |
| LitXDB live + age handoff | **HOST / PROBE PASS; DEVICE/LIVE OPEN** | `tools/litxdb_age_probe.py` sent one plain and one browser-like `POST /api/search` with no age parameter/cookie/credentials; both returned HTTP 200 JSON. Production uses `LocalOnlyLitxdbAgeHandoff`, `litxdbProviderEnabled=true`, network-policy approved, notice version 2; no age endpoint/header/cookie invented; no transmission or receipt claimed. Live UI/device acceptance remains OPEN. |
| UX/device/live acceptance | **DEFERRED / OPEN** | 0.5.0 regression and 0.6.0/0.6.1 LitXDB checks remain in `.cache/reader-run/acceptance-0.6.0.md`; no phone/ADB operation or on-device live LitXDB check ran. |
| Release decision | **NO-GO** | No REL-01 for 0.6.1; exact-candidate device/live acceptance must pass before any REL-01 request. |

### 0.6.1 audit and LitXDB gate remediation

- Verified local-only LitXDB gate: notice version 2 copy states local confirmation only; `LocalOnlyLitxdbAgeHandoff` wired in `MainActivity`; public bundle and live probe recorded in `docs/design/LITXDB.md`; probe script retained at `tools/litxdb_age_probe.py`.
- LitXDB defects fixed: chip removal preserves committed query; cold start with LitXDB default clears official-only filters; in-flight OkHttp call cancels on cancel/switch/withdraw; failed sign-in no longer invalidates active handoff; LitXDB result open reports official Search challenge/retry through `liveReaderError`; confirmation clears stale engine notice; failed withdrawal writes a durable tombstone and blocks new repositories after restart.
- Reader/account/catalogue defects fixed: paginated restore uses passive position; explicit selection wins over older passive target on reflow; vertical-only restore wait avoids paginated hang; signed-in vault cleanup preserves unsaved warning and fence publication is version-guarded; AuthorsHub failed reload blocks misleading load-more; keyed list state updates LRU and category feed keys include language; SaveDestination cancellation rethrows; BlockText disposal uses latest callback.
- Search/accessibility fixes: `TonalField` applies the focus requester to the real input; Search rotation no longer cancels a pending search; Save-login checkbox merges its visible label for TalkBack.
- Release tooling fixes: `release_preflight.ps1` and `sign_release.ps1` enforce the pinned signer (`-ExpectedSigner` default `97890d7f...eaa0`); signing reads root `keystore.properties` first (Gradle's path) with legacy `android/keystore.properties` fallback; `sign_release.ps1 -WriteProperties` writes root; `qa_runner.ps1` forwards `-RepoRoot`; device capture scripts refuse non-debuggable APKs; slug validation is strict; Cloudflare clearance replaces prior data and clears after retry/account transitions.
- Known policy conflict requiring owner decision: `docs/design/REQUIREMENTS-RESET.md` and `ARCHITECTURE.md` describe metadata-only backup, while v2 backup includes downloaded story text only for works with explicit local export permission and the Privacy UI reports it. This build did not remove that existing v2 feature; reconcile the policy or remove the feature with owner sign-off.

## 0.6.0 status (signed candidate, NOT installed; live/device OPEN; NO-GO)

0.6.0 / versionCode 35 is host-verified, signed and preflight-verified as a candidate only. Source freeze `fe2d4daaf340728d5dc8ff9eec2cbaeba4650a0f` (tree `1464f7ff84545f7b562f61d72e7de36cf98f35e6`). The signed candidate is **NOT installed** and has no device/live acceptance evidence; the Poco was not connected. **No REL-01 is requested or recorded for 0.6.0.** The 0.5.0 and 0.4.23 records below are historical for their own artifacts.

### 0.6.0 candidate identity

| Check | Expected value |
|---|---|
| Package | `com.litapp`, arm64-v8a, minimum API 26 |
| Version | versionCode 35 / versionName `0.6.0` |
| Source commit | `fe2d4daaf340728d5dc8ff9eec2cbaeba4650a0f` |
| Source tree | `1464f7ff84545f7b562f61d72e7de36cf98f35e6` |
| Remote source commit (tree-identical) | `e14f28ac1aef17a52f6bc39773cccfbd35a01f85` |
| Signed APK | `.cache/release/litapp-0.6.0-arm64-v8a-signed.apk`, 4,751,279 bytes |
| APK SHA-256 | `AF44F14D07F2BEB118B75DDC8B7249F0E5D9DD75AED1D7E5C94CCD61B99D3848` |
| Signer certificate SHA-256 | `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0` |
| Packaged liblitapp_ffi.so | 2,369,816 bytes, SHA-256 `4429F43F1966928978E580A038103AC9E7D2BA7CAB51D316CAF473A42D512627` |
| R8 mapping ID in DEX | `7b34c487a7bd4c41aa2048ede49a1231603e1df2aaea62202d084b4ea0f8f3c2` |

### 0.6.0 acceptance gates

| Gate | Status | Observed result |
|---|---|---|
| Host source/tests | **PASS** | Frozen source `fe2d4da`: Rust fmt/clippy and 119 tests; Android JVM 132 suites / 1170 tests, 0 failures/errors/skipped; lint 65 findings, 0 errors; unsigned release 4,732,260 bytes; QA selftest 28 checks. Log `.cache/reader-run/060-host-chain2.log`. |
| Signed artifact/preflight | **PASS** | `.cache/release/litapp-0.6.0-arm64-v8a-signed.apk` 4,751,279 bytes, SHA-256 `AF44F14D...D3848`, signer `97890d7f...eaa0`, packaged native byte-exact, mapping/DEX provenance and sidecars verified; preflight PASS (`.cache/reader-run/060-preflight.log`). |
| Owner approvals | **APPLIED** | `AGENTS.md` narrow LitXDB network-policy exception applied and `android/app/build.gradle.kts` bumped to 0.6.0 / 35 with owner approval. Live provider remains disabled. |
| Install and exact-digest identity | **OPEN** | Not installed; no base.apk digest or device evidence for 0.6.0 (Poco not connected). |
| LitXDB live + age handoff | **BLOCKED** | Public bundle investigation indicates a local-only `litx.adult` gate; `LocalOnly` is recommended after owner/operator confirmation and notice-version 2 copy. Production remains `litxdbProviderEnabled=false`, `LITXDB_LIVE_NETWORK_POLICY_APPROVED=false`, `UnsupportedLitxdbAgeHandoff`; no live request or age endpoint was made/added. |
| UX/device/live acceptance | **DEFERRED / OPEN** | 0.5.0 regression and 0.6.0 LitXDB checks remain in `.cache/reader-run/acceptance-0.6.0.md`; no phone/ADB operation or live LitXDB check ran. |
| Release decision | **NO-GO** | No REL-01 for 0.6.0; exact-candidate device/live acceptance must pass before any REL-01 request. |

## 0.5.0 status (signed candidate, NOT installed; device OPEN; NO-GO)

0.5.0 / versionCode 34 is host-verified, signed and preflight-verified as a candidate only (see [Progress](PROGRESS.md)). Source freeze `850dfcb51f6c2d1a95ea34e4b107ae82354592d3` (tree `281b0033f47a0a15649d923dc7ee09dcae248728`). The signed candidate is **NOT installed** and has no device/live acceptance evidence; the Poco was not connected and device testing is deferred until the owner reconnects it. **No REL-01 is requested or recorded for 0.5.0.** The 0.4.23 record below is historical evidence for its own digest and is not permission for this build.

### 0.5.0 candidate identity

| Check | Expected value |
|---|---|
| Package | `com.litapp`, arm64-v8a, minimum API 26 |
| Version | versionCode 34 / versionName `0.5.0` |
| Source commit | `850dfcb51f6c2d1a95ea34e4b107ae82354592d3` |
| Source tree | `281b0033f47a0a15649d923dc7ee09dcae248728` |
| Remote source commit (tree-identical) | `1ce2fb2936d3cfbc02fc74290244800e57420be0` |
| Signed APK | `.cache/release/litapp-0.5.0-arm64-v8a-signed.apk`, 4,685,743 bytes |
| APK SHA-256 | `ED7FECCCB40B409D163F8C07CF96CD5DC4E706CC74EDDE2A8B9E6E4AEAE583D8` |
| Signer certificate SHA-256 | `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0` |
| Packaged liblitapp_ffi.so | 2,369,816 bytes, SHA-256 `4429F43F1966928978E580A038103AC9E7D2BA7CAB51D316CAF473A42D512627` |
| R8 mapping ID in DEX | `2d6222c5cffb50907ae82034afd59f79870014c5c51d7ca2537f2a9ed3d4f01e` |

### 0.5.0 acceptance gates

| Gate | Status | Observed result |
|---|---|---|
| Host source/tests | **PASS** | Rust fmt/clippy and 119 tests; Android JVM 123 suites / 1053 tests, 0 failures/errors/skipped; lint 58 findings, 0 errors; QA script selftest 28 checks. Logs `.cache/reader-run/audit-0.5.0-host-final.log`, `.cache/reader-run/audit-0.5.0-qa-selftest.log`. |
| Signed artifact/preflight | **PASS** | Native rebuilt from frozen source; signed candidate 4,685,743 bytes; packaged native byte-exact; mapping/DEX provenance and sidecars verified; preflight PASS (`.cache/reader-run/audit-0.5.0-preflight.log`). |
| Install and exact-digest identity | **OPEN** | Not installed; no base.apk digest or device evidence for 0.5.0. |
| UX-01 through UX-11 | **Host PASS / device OPEN** | Settings, choice roles, Listen, Reader, Discovery and Shell changes host verified; device visual, 392x816, large-type, TalkBack, rotation and behavior checks remain OPEN. |
| Account saved login | **Host PASS / device OPEN** | Persistent opt-in gate, remember checkbox, encrypted token-vault write, ColdRestore member-read revalidation, durable clear on confirmed rejection/local expiry, retryable transient failures, opt-out never writes vault; device cold restore, opt-out process death, removal, failure/revocation paths remain OPEN. |
| Other device/live journeys | **OPEN** | DL-02, LS-12 residual lifecycle, Reader recovery, local data, member lists and process-death/account-switch evidence are not transferred from 0.4.23; historical owner dispositions are not inherited. |
| Release decision | **NO-GO** | REL-01 not requested or recorded for 0.5.0. Independent QA passed the code and docs after fixes; exact-candidate device acceptance must pass before any REL-01 request. |

**0.4.23 (33): REL-01 authorised by the owner's conditional authorisation for this exact digest (historical).** The signed package and installed copy match. REL-01 is recorded only for digest `8C90098438970CD363EC71B69A19E91FDAD206FC9769F1B6A1C7031A62D71AB7`; it is not distribution or publishing permission, is not a waiver of OPEN/WAIVED/DEFERRED/BLOCKED items, and a changed build needs fresh evidence. Owner residual dispositions are recorded below; independent QA concurred on 2026-12-29. [Progress](PROGRESS.md) separates build checks, device identity and observed journeys.

## 0.4.23 candidate identity (historical)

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

## 0.4.23 acceptance gates (historical)

| Gate | Status | Observed result or owner disposition |
|---|---|---|
| DL-02 · Offline | **BLOCKED (owner disposition recorded)** | Bounded public catalogue recheck on the exact digest checked several public single-page candidates; all showed "Downloads are off for this story". No eligible single-page `allow_download` work was found, and no save, scraping, eligibility bypass or disconnected pass was attempted. Owner explicitly accepted the unverified offline-lifecycle gap on 2026-12-29; revisit only if an eligible work is provided. |
| LS-12 · Listen | **PARTIAL PASS (owner disposition recorded)** | Local Google en-AU (system default, installed local voice) played an approved public Library story: `Playing on this device` → `Paused` → `Playing`; owner confirmed audible Play, Pause silence and Resume. Stop removed the bar, `ListenPlaybackService` was absent and owner confirmed silence. Background, timer, route, interruption and process-death cases remain unobserved OPEN; owner explicitly accepted the residual unverified lifecycle on 2026-12-29 and skipped those checks. Online/external narration and fallback remain DEFERRED. |
| Member lists | **PASS** | Read Later opened natively; search, clear, inline Story info, Reader open and return preserved list and panel context with no website handoff. Paging was not available for that one-page list; its observed sort set was Date added only. A native custom list opened, searched, cleared and paged Page 1 ↔ Page 2 with Previous/Next without a browser. Favorite Stories sort (Date added ↔ Title A-Z) reordered rows. |
| Local data | **PARTIAL PASS (owner disposition recorded)** | On the exact digest, an owner-approved temporary local list was created, renamed, used for SaveDestination add/remove/reopen persistence checks, and deleted; existing local data stayed intact. Normal rapid toggle ended in persisted state. History clear dialog Cancel closed and preserved history; destructive Clear was never tapped. Host review found non-blocking SaveDestination edge-case defects, not reproduced in normal device flow; owner explicitly accepted them as Backlog follow-up for a future patch and accepted the unverified destructive/restore/error paths on 2026-12-29. |
| Reader and recovery | **PARTIAL PASS (owner disposition recorded)** | Scroll + Aa text size change (21 → 24 sp) preserved passage and progress; no-movement line spacing change (1.5× → 1.7×) preserved the anchor; immediate Back and reopen restored the same passage; prior appearance (21 sp, 1.5×, Match app) was restored. Interrupted Retry/manual verification and full challenge round trip were not naturally encountered and remain OPEN; owner explicitly accepted this residual risk on 2026-12-29. Outages and challenges were not provoked. |
| Signed-in process death / account switch | **OPEN (owner disposition recorded)** | Not observed on this digest; owner explicitly accepted the residual risk on 2026-12-29. Routine logout retesting remains excluded by owner request. |

## 0.4.23 scope, dispositions and decisions (historical)

- **Owner explicit dispositions (2026-12-29):** accepted the DL-02 gap if no eligible work exists; accepted the LS-12 residual unverified lifecycle; accepted the unobserved interrupted Retry/manual verification and challenge round trip; accepted signed-in process death/account-switch risk; accepted destructive Clear-history confirmation, restore and error paths as unverified; accepted the non-blocking SaveDestination edge defects as Backlog follow-up. None of these is recorded as a test pass.
- **Not observed / OPEN:** the items listed above remain unverified on their recorded terms. Do not interrupt the active session; routine logout retesting is excluded by owner request.
- **WAIVED for this scope, not passes:** backup/restore handset testing, timing, temporary settings/network changes and NX-10 visual/accessibility comparisons.
- **Accepted constraints:** opt-in saved login, backup excludes app preferences and includes downloaded story text only for works with explicit export permission (policy conflict with REQUIREMENTS-RESET/ARCHITECTURE remains for owner decision), transient app-private WebView cookie-store risk, legacy over-limit presets may not reopen. See [integration](NATIVE-INTEGRATION-EVIDENCE.md).
- **DEFERRED:** multi-page offline acquisition and online/external narration or fallback. **BLOCKED:** MX-05 conditional member reads and T-06 additional runtime test dependencies remain outside this release decision; DL-02 remains blocked by absence of an eligible work.
- **Decision:** REL-01 is recorded for the exact verified digest above under the owner's conditional authorisation, after independent QA concurrence and verified signed/installed digest match. It is not distribution or publishing permission, and no APK upload, GitHub Release or pruning is authorised. A changed build needs fresh evidence; retention and publishing remain separate decisions.

