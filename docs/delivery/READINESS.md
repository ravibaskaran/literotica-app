# Release decision

## Production decision: NO-GO for public distribution (audit 2027-01-02)

[PRODUCTION-READINESS](PRODUCTION-READINESS.md) records the read-only production audit across six workstreams with independent QA challenge concurrence. No P0 code defect was confirmed, but no public distribution is approved: **existing signed 0.6.9 candidate NO-GO for public distribution; current main `caddf346` NO-GO; general public APK distribution NO-GO; F-Droid main submission NO-GO as a planned target; self-hosted F-Droid-compatible repository plus direct signed APK CONDITIONAL GO** subject to the owner decisions and P1 fixes below. This is not a release decision, waiver or REL-01.

P1 items before public distribution: PRD-06 official public reads keep OkHttp connection recovery disabled (`LiteroticaApiClient.kt:251-262`; mechanism already reproduced by existing LitXDB test); PRD-07 unguarded reader-open core calls on Main can crash the process (`AppState.kt:8750,8767-8769`, `Repo.kt:42-45`, no exception handler); PRD-09 third-party service terms/NonFreeNet record and provider gate unrecorded; PRD-02 channel/signing/update continuity undecided; PRD-05 privacy policy, listing/screenshots/changelog and truthful availability metadata missing. P2 items include inferred reader-open main-thread stalls, missing SQLite busy timeout, CI/artifact verification asymmetry (existing 0.6.9 preflight PASS proves 44; CI at `f98e290` built the same 0.6.9 tree unsigned without packaged-APK checks), current main reusing versionCode 44 for unbuilt About, missing licence texts in APK/About, duplicate Account recovery copy B2, WebView cookie-store decision, display-name overlap, About visual/TalkBack evidence and fallback copy. Existing open gates (visual 392 x 816 dp 150% light/dark, TalkBack, password-manager Autofill, full visual, live exact LitXDB wire count, Browse transient attribution, saved-login cause observation) remain OPEN and no gate transfers.

Do not describe 0.6.9 or current main as ready, do not publish 44 or build current main as a new candidate, and do not submit to F-Droid main or IzzyOnDroid. Recommended next candidate if approved: `0.6.10` / versionCode 45 after PRD-06/07 and selected P2 decisions, with fresh review, host/build/sign/preflight and candidate-specific evidence. GitLab mirror is public at `f98e290b...` and lags GitHub main `caddf346...` by one commit until docs sync and automatic mirror update; never push/edit mirror directly. No REL-01, tag, release upload or pruning is authorized.

## 0.6.9 (44) | Consolidated maintenance release | installed on Poco with quick smoke; visual/TalkBack/Autofill/live gates OPEN; no REL-01

0.6.9 is the consolidated maintenance release at `versionCode 44` / `versionName "0.6.9"`, frozen at `e43d1beb7ce7a367e37f6d519c1d8c12a95a39f6` (tree `1ac378d6d7460bbe1f3f0687b8f36c86d02411cd`, parent `a6520cd3004c10f2a1f6a7db9f756fe25561b94c`). Its source scope carries forward the four [UX-0.6.8](UX-0.6.8.md) stories and the post-0.6.8 host-only hardening from `a554070` (fail-closed LitXDB scope persistence and local-removal rotation, `LitxdbSelectDispatch` single production selection path, saved-login clear/copy corrections, Reader paged extreme-constraint fallback and `LocalWindowInfo` lint fix), plus the 0.6.9 review corrections (Agent A P3 fixes, Agent B B1 recovery-surface fix, Agent C copy-truthfulness fix); see [UX-0.6.9](UX-0.6.9.md) and [Progress](PROGRESS.md). The signed candidate was installed in place over 0.6.8 on Poco `KRTCNJXCR4JZ55OV` with matching digest `A86C81438A53F4380CEFEA3681922B8546F4D8730DE1F02FD3E5351945C3CFC5`, versionCode 44 / 0.6.9 and preserved `firstInstallTime`; quick smoke passed and is recorded below. The previous installed artifact was signed 0.6.8 (`FAADF5FC6ABD468892D56763FD54306DEFF8E6BEC802243E9D4DC0C4DF412772`), whose evidence remains historical.

**0.6.9 frozen host and artifact verification.** `.cache/reader-run/069-final-host.log`: cargo fmt/clippy PASS; Rust 127 passed / 0 failed / 0 ignored across 12/12 targets; Android 152 suites / 1411 tests, 0 failures/errors/skips; manifest fullRun=true. `.cache/reader-run/069-final-qa.log`: QA self-test 34 checks / 0 failed. `.cache/reader-run/069-assemble-debug.log`: `:app:lintDebug :app:assembleDebug --offline` BUILD SUCCESSFUL in 9m48s; SARIF 0 errors, 33 warnings, 34 hints. `.cache/reader-run/069-assemble-release.log`: BUILD SUCCESSFUL in 7m43s. `.cache/reader-run/069-native.log`: fresh `liblitapp_ffi.so` 2,369,432 bytes SHA-256 `2554CC0B7FCF330CDC4594809AC4564881D5A25CA97C58A749C5A5CF31B4090B`. `.cache/reader-run/069-sign.log`, `.cache/reader-run/069-preflight.log` PASS for `.cache/release/litapp-0.6.9-arm64-v8a-signed.apk`: 4,800,543 bytes, SHA-256 `A86C81438A53F4380CEFEA3681922B8546F4D8730DE1F02FD3E5351945C3CFC5`; signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`; versionCode 44 / 0.6.9; R8 pg_map_id `3b5a3ea0b08c4c35c901dca3d7ec9aaba4505c8f0d3bad9942e65e414eea0b7f`; sidecars verified. Preflight scratch removed (382,016,590 bytes). Independent pre-freeze review PASS after copy-truthfulness fix. Agent B B2 duplicate recovery copy remains an open residual.

**0.6.9 installed identity and quick smoke (actual).** Installed in place over 0.6.8 on `KRTCNJXCR4JZ55OV`; installed base APK 4,800,543 bytes SHA-256 `A86C81438A53F4380CEFEA3681922B8546F4D8730DE1F02FD3E5351945C3CFC5`, versionCode 44 / 0.6.9, `firstInstallTime=2026-12-20 16:26:18` preserved. Quick smoke observed: transient initial Browse request failure then New stories loaded after cold relaunch; Library and local data preserved (In progress 28, 39 works, 8832 paragraphs, 3 bookmarks, 28 positions, 5.4 MB); saved story resumed at Page 2 of 12 with 3 loaded; Settings/Privacy labels and Back to origin worked; `LitXDB 18+ confirmation: Not confirmed`; Account showed `Session expired` sign-in form first and a bare sign-in form with Keep me signed in copy after one approved cold relaunch (observed state only; no credentials, sign-out or token inspection); Reader Pages mode with all three disclosures expanded at current physical display kept prose and Previous/Next reachable and advanced a page, then Scroll mode was restored and verified; Search showed LitXDB unavailable and prompt. App returned to launcher; display settings unchanged; temporary files deleted (10,213,814 bytes). Evidence `.cache/reader-run/069-device-smoke.md`. Historical 0.6.8 smoke stays attached to the old 0.6.8 artifact and does not transfer. Conservative LitXDB confirmation scope rotation is retained for 0.6.9: fresh Verified sign-in (including same-account fresh reauthentication), active sign-out and local removal rotate the opaque scope; cold saved-login restore/revalidation, restart and unchanged-notice upgrade preserve it. Preserving confirmation across verified same-account reauthentication remains a future privacy decision requiring owner-approved identity linkage; none exists.

| Gate | Status | Evidence or next action |
|---|---|---|
| Version approval and bump to 44 / 0.6.9 | PASS | Owner checkpoint A approval; `build.gradle.kts` 44 / 0.6.9; source freeze `e43d1be`. |
| Fresh 0.6.9 host/QA/lint/debug/release/native/sign/preflight | PASS | Results, log names, artifact identity and sidecars in Progress; host PASS, QA 34/0, debug/release lint/assemble PASS, fresh native PASS, sign and preflight PASS. |
| Signed artifact identity and digest-specific install approval | PASS | Signed digest `A86C81438A53F4380CEFEA3681922B8546F4D8730DE1F02FD3E5351945C3CFC5` reported, then owner connected phone and requested quick device tests; preflight and installed digest matched. |
| In-place install and five-minute device smoke | PASS (recorded scope) | Installed over 0.6.8 with matching digest, versionCode 44 / 0.6.9 and preserved `firstInstallTime`; quick smoke observations and `.cache/reader-run/069-device-smoke.md`. |
| Visual 392 x 816 dp / 150% light-dark, TalkBack, password-manager Autofill, full visual, live exact LitXDB wire count | OPEN | Not run for 0.6.9; keep OPEN unless separately approved and run on the 0.6.9 artifact. |
| Release decision | NO-GO / NOT REQUESTED | No REL-01, release acceptance, GitHub Release, tag, APK upload or pruning. |

## Post-0.6.8 host-only hardening baseline (source `a554070`; NOT installed; folded into 0.6.9 scope)

Host-only fixes after the signed 0.6.8 APK was installed are recorded in [Progress](PROGRESS.md): durable fail-closed LitXDB scope storage and local-removal rotation, `LitxdbSelectDispatch` extraction, saved-login clear/copy corrections, Reader paged extreme-constraint fallback and `LocalWindowInfo` lint fix. They are not contained in the installed 0.6.8 APK (`FAADF5FC...412772`); no new native build, release build, signature, install, device smoke, visual, TalkBack or live proof exists for them. The 0.6.8 APK remains the last installed artifact. No REL-01, release acceptance, GitHub Release, tag, upload or pruning is recorded. This section is baseline history; 0.6.9 candidate gate status is in the section above.

**Verified on host (final post-review tree).** `.cache/reader-run/068-post2-host.log`: cargo fmt/clippy PASS, Rust 127 passed / 0 failed / 0 ignored across 12/12 targets, Android 151 suites / 1398 tests with 0 failures/errors/skips, manifest fullRun=true. `.cache/reader-run/068-post2-qa.log`: QA self-test 34 checks / 0 failed. `.cache/reader-run/068-post2-debug.log`: debug lint and assembly BUILD SUCCESSFUL in 9m 9s; SARIF 0 errors, 33 warnings, 34 hints (0.6.7 baseline counts). Independent read-only QA review returned PASS with no material blocker. These are host records only; a future 0.6.9 candidate needs its own version approval, fresh build/sign/preflight and digest-specific owner approval before any install.

## 0.6.8 (43) | Historical last installed artifact: host-verified and Poco quick smoke; release gates OPEN; REL-01 open

Four [UX-0.6.8](UX-0.6.8.md) stories are implemented and host-verified: RD68 paged Reader disclosure overflow, AUTH68 saved-login diagnosis with privacy-safe recovery copy, LX68 `SwitchOnly` restoration and one-shot selection, and DOC68 documentation consistency. The independent QA recheck passed with no material blocker. A 0.6.8 in-place install and Poco quick smoke are recorded below; live proof, 392 x 816 dp / 150% light and dark visual checks, TalkBack and password-manager Autofill remain OPEN, and no 0.6.8 acceptance is claimed.

**Verified on host.** Rust fmt, Clippy and 127 tests across 12 targets; Android 148 suites / 1371 tests with 0 failures, errors or skips; QA self-test 34 checks / 0 failed; debug lint/assemble 0 errors, 37 warnings, 34 hints; release lint/assemble; fresh native, signing, sidecar verification and release preflight all passed. Source freeze `3804f451fbced5e0063f13ce23faff7e04ab62ef`, tree `01d547f7c1687bdfe843a833c317be44bef1132c`; signed `.cache/release/litapp-0.6.8-arm64-v8a-signed.apk` SHA-256 `FAADF5FC6ABD468892D56763FD54306DEFF8E6BEC802243E9D4DC0C4DF412772`, 4,800,543 bytes, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, native `2554CC0B7FCF330CDC4594809AC4564881D5A25CA97C58A749C5A5CF31B4090B`, R8 ID `389b424bd13cb9316a0627c6e9ec22985ff3bcc32bef738264c140761f42ff82`. Logs: `.cache/reader-run/068-final-host.log`, `068-final-qa.log`, `068-assemble-debug.log`, `068-native.log`, `068-assemble-release.log`, `068-sign.log`, `068-preflight.log`. These are 0.6.8 host results only; device and live gates are separate.

**Poco quick smoke and gates.** Installed in place on `KRTCNJXCR4JZ55OV` over 0.6.7 with matching digest `FAADF5FC6ABD468892D56763FD54306DEFF8E6BEC802243E9D4DC0C4DF412772`, versionCode 43 / 0.6.8 and preserved `firstInstallTime`. Quick smoke covered cold launch, Browse, Library, Settings/Back, Privacy copy, Account observed as `Signed in` (no sign-out or credential entry), saved Reader position, and paged Reader with all three disclosures expanded at the current physical display: prose, page indicator and Previous/Next stayed visible. Reader mode was restored to Scroll. `.cache/reader-run/068-device-smoke.md` records details. No 392 x 816 dp / 150% / light-dark override was performed, and TalkBack, password-manager Autofill, full visual, live exact wire count, logout, credential entry, age confirmation and data clearing remain OPEN. AUTH68 still has no reproduced data-loss root cause and needs owner observation without token inspection. No REL-01, GitHub Release, tag, upload or pruning.

## 0.6.7 (42) | Installed candidate with Poco smoke, NOT release-approved, REL-01 open

The five selected stories are implemented and host-checked in the 0.6.7 candidate: one-action LitXDB selection, same-work tag previews, inline Reader disclosures, truthful saved-login copy with Autofill content types, and the Settings directory. The independent reviewer's three blockers (paged Reader layout, Downloads settings destination and LX67 destination-snapshot coverage) were fixed; see [Progress](PROGRESS.md) for exact results. No earlier waiver or release decision transfers. 0.6.7 was the previous installed candidate (later replaced by 0.6.8 on the Poco); 0.6.6 was installed and verified earlier, but no REL-01 gate was recorded for either, so neither version is release-accepted and no earlier acceptance transfers.

**Verified on host.** Rust fmt, Clippy and 127 tests across 12 targets; Android 145 suites / 1327 tests with no failures, errors or skips; QA self-test 34 checks / 0 failed; debug lint/assemble with 0 errors, 33 warnings and 34 hints; fresh native, release build, signing, sidecar verification and release preflight all passed. Source freeze `885d044c2c4a1f4e1f1239d469c306bc5f399ad6`; signed `.cache/release/litapp-0.6.7-arm64-v8a-signed.apk` SHA-256 `43E6E5DA1138C652E0642FAF8E02A53284E3E6D9A4EACCADF15788AE66B9A717`, 4,800,543 bytes, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, native `2554CC0B7FCF330CDC4594809AC4564881D5A25CA97C58A749C5A5CF31B4090B`, R8 ID `44fc192c1679585e602c0c1dfb51c3e9ea47867d6b2c606c72085f4ebe4accdf`. Logs: `.cache/reader-run/067-final-host.log`, `.cache/reader-run/067-final-qa.log`, `.cache/reader-run/067-final-debug2.log`, `.cache/reader-run/067-final-release.log`, `.cache/reader-run/067-sign.log`, `.cache/reader-run/067-verify.log`, `.cache/reader-run/067-preflight.log`. These are 0.6.7 history and are not 0.6.8 passes.

**Poco smoke.** Installed in place on `KRTCNJXCR4JZ55OV`; installed base APK SHA-256 `43E6E5DA1138C652E0642FAF8E02A53284E3E6D9A4EACCADF15788AE66B9A717` matched, versionCode 42 / 0.6.7, `firstInstallTime` preserved. Settings hub, Downloads/Offline Back, Privacy copy, tag preview expansion, Reader scrolling disclosures, chapter jump and prose scroll passed; 392 x 816 dp 150% light/dark Settings, language sheet, Account label and Reader headers were readable. Temporary display overrides and reading mode were restored; see [Progress](PROGRESS.md) and `.cache/reader-run/067-device-smoke.md`.

**Open gates/findings.** Reader paged mode with all three disclosures expanded at 392 x 816 dp 150% pushes page text and Previous/Next off-screen; Account showed Sign in (saved-login restore not demonstrated; no sign-out/credentials entered, and this is observed state rather than a proven regression or fix); the device reported the LitXDB local 18+ record as `Confirmed on this device` after the test selection, which is observed device state and not proof of owner confirmation, so owner confirmation is still needed; exact wire request count, TalkBack, password-manager Autofill acceptance and full visual review remain OPEN. LX67 host tests use synthetic surfaces, and AUTH67 found no reproducible account-layer defect. No REL-01, publication, tag, upload or pruning.

## 0.6.6 (41) | Candidate only, REL-01 open

The login write-order fix, density label reflow and adaptive icon passed host checks and the candidate-specific device checks recorded in [Progress](PROGRESS.md). That makes 0.6.6 an installed and verified candidate, not an accepted or released version: no REL-01 gate was recorded. No earlier acceptance, waiver, or release decision transfers. Saved-login restore is not equivalent to fresh opt-in or overnight retention. Keep untested visual, TalkBack and live journeys open. No publication or release-set pruning.

**Verified on host.** Android and Rust tests, QA self-test, release assembly and native preflight passed. See [Progress](PROGRESS.md) for the exact signed digest and scoped evidence.

**Device update.** Installed digest matches. Fresh saved sign-in, two cold restarts, light/dark Appearance at 150% and App info icon passed. No overnight, full-route, TalkBack or release approval claim.

## 0.6.5 status (saved-login retest passed; release NO-GO)

0.6.5 / versionCode 40 is a focused saved-login recovery/error-copy update. App source: `b2dda9e6128937dc1fccd5501ce33e78460e795d`. GitHub source synchronization is separate from a public release. The approved in-place Poco update from 0.6.4 to 0.6.5 was verified against the signed preflight candidate: installed base APK SHA-256 `3CF5788FB516826A53F0184BDF3BFC698F196C4016A83B053367E35E0CB5C07C` matched. Original install time was unchanged. This is a narrow account retest, not full release acceptance. **NO REL-01 is requested or recorded.**

- **Observed on device:** signed-in state survived the update without credential entry, force-stop/relaunch confirmed a new process and signed-in state, and Read Later loaded member rows. The private retry on 0.6.4 succeeded before upgrade; the prior failure did not recur, so its underlying network cause remains unconfirmed. No sign-out, data clear, or fresh credential exchange was performed on 0.6.5.
- **Host checks:** Rust fmt, Clippy and 127 tests (12/12 targets) passed. All 1,247 Android JVM tests in 140 suites passed with no skips, failures or errors. QA harness: 34/34 passed. Debug assembly and release lint passed. Debug lint: 0 errors, 32 warnings and 33 hints. Release build, signing, native preflight, artifact recheck and synthetic single-send regression checks passed. See [progress](PROGRESS.md).
- **Acceptance still open:** fresh sign-in, other device journeys and broad smoke coverage; route-by-route visual checks at 392 x 816 dp in light/dark and large type; TalkBack; and live/provider acceptance as applicable. Account entry NATIVE-GUEST 29 and RECOVERY 36-38 changed classification/copy only; no visual comparison or live failure simulation was performed. Synthetic loopback is not device/network evidence. Prior candidate records remain historical and do not transfer acceptance to 0.6.5.
- **Decision:** **NO-GO** until the applicable exact-candidate gates are reconciled and passed. No waiver or inherited owner disposition is applied.

## 0.6.4 historical build-time status (superseded by subsequent focused smoke and 0.6.5)

0.6.4 / versionCode 39 is a focused LitXDB connectivity and search-UX candidate. Source freeze `cd90cf483ec4ad8cab65b3ddf58d212afe9c5c47` (tree `6b08704189aa1f00215599a666197b4466906ba2`); host-verified, signed and preflight-verified as a candidate only. **NOT installed**; no 0.6.4 device, live, visual or TalkBack acceptance evidence. **No REL-01 is requested or recorded for 0.6.4.** The 0.6.3 and earlier records below are historical for their own artifacts and are not inherited.

### 0.6.4 changes and policy preservation

- **Confirmed diagnosis:** 0.6.3 / 38 was installed on the Poco and smoke-tested separately. Official search returning to filtered results, signed-in collections, Reader, Library navigation and audible Listen passed, but LitXDB failed twice after local confirmation and the initial empty LitXDB state showed "Edit LitXDB filters" twice. Codex's temporary separate process using the signed APK's actual `LitxdbOkHttpTransport` (no browser, cookies, credentials, age fields, redirects, alternate servers or content captured) reproduced status 0 `ConnectException` for POST `/api/search` and GET `/api/categories` with the 0.6.3 client; enabling only connection recovery returned HTTP 200 via IPv4 for both (IPv6 first with ENETUNREACH failures, then IPv4 connected). Confirmed client connection-recovery defect.
- **Transport fix:** `LitxdbOkHttpTransport` enables bounded standard OkHttp connection recovery across system-provided addresses for the same `https://litxdb.com` origin before request delivery. A per-request guard (network interceptor after connection before request write) permits exactly one outbound HTTP request per logical call and blocks automatic retries/follow-ups after send, preserving the first response status classification for blocked 408/503 Retry-After:0/421 paths. Public no-arg constructor keeps `Dns.SYSTEM`, system TLS trust, no redirects/cookies/credentials/clearance/proxies, exact allowlist and 10 s/15 s/10 s/20 s timeouts. No IPv4 forcing, address pinning, DNS replacement, browser headers, trust relaxation or client-wide changes; Literotica/auth retry policy unchanged.
- **Failure feedback and cancellation:** typed non-sensitive transport categories (`Dns`, `Connect`, `Tls`, `Timeout`, `Cancelled`, `UnknownIo`) and practical retryable copy distinguish DNS/connect/unreachable/TLS/timeout/cancellation/unknown I/O from HTTP responses, malformed/schema, response cap and genuinely empty results; cancellation is rethrown and not published (and dropped silently by `StorySearchRequests`); `runLitxdbLookup` clears loading on cancellation and rethrows. 408 is retryable timeout; manual Retry, Retry-After parsing and explicit Switch remain. No raw exception text, addresses, queries, payloads, age status or account data in messages or logs.
- **Duplicate filter control:** one pure `LitxdbFilterActionPolicy` chooses the results-header action or the empty/all-hidden CTA, so exactly one visible accessible "Edit LitXDB filters" action renders per state; initial copy no longer names a duplicate control. Official controls, chips, selected state and touch sizes unchanged.
- **Policy preserved:** approved v2 exact-revision export permission enforcement, LitXDB notice version 2 / `LocalOnlyLitxdbAgeHandoff` / initially unchecked acknowledgement, saved-login revalidation and release safeguards unchanged; no production grant issuer/UI invented (real backups metadata-only); no live probe repeated.
- **Tests and review:** 26 new tests (15 real `LitxdbOkHttpTransport` routing/replay cases against a synthetic loopback TLS fixture with injected DNS/socket; 11 classification cases; 3 UI policy cases; plus cancellation regression suite in `StorySearchRequestsTest` counted as the fourth new suite). Old first-address failure reproduced; IPv6-working-first, IPv4-only, all-routes-down, cancellation between attempts, post-send close with two viable routes (2 connections, 1 HTTP request), blocked 408/503 Retry-After:0 follow-ups, TLS/DNS/call-deadline/read-timeout/streamed-oversize classification all deterministic and synthetic-only. Independent read-only review PASS on transport/UI; Medium cancellation-integration finding fixed and verified; final focused run 91 tests / 0 failures. Device/wire confirmation remains OPEN; synthetic tests do not prove Android DNS/IPv6/IPv4 route ordering or real litxdb.com responses.
- **Host evidence:** `.cache/reader-run/064-final-host.log`: Rust 127 passed / 0 failed / 0 ignored, targets 12/12, fmt/clippy pass; Android JVM 140 suites / 1244 tests, 0 failures/errors/skipped; `064-final-qa.log`: 34 checks, 0 failed; manifest fullRun=true. `064-assemble-debug.log` BUILD SUCCESSFUL 9m59s; lint 32 warnings + 33 hints/notes + 0 errors; fresh native `064-native.log` 2,369,432 bytes SHA-256 `2554CC0B...4090B` (3 LOAD 0x4000, JNI export verified); `064-assemble-release.log` 8m14s; `064-sign.log`; `064-preflight.log` PASS; all stage exits 0. Compared with 0.6.3 final historical counts: Rust 127 (same), Android 1212 → 1244 (+32 new tests in 4 new suites, 136 → 140 suites), QA 34 (same), lint findings unchanged. New 064 evidence is required; no prior artifact claims are inherited.
- **Open/residual:** 0.6.4 device install/in-place update and five-minute focused retest on Poco `KRTCNJXCR4JZ55OV` OPEN (plan `.cache/reader-run/acceptance-0.6.4.md`); visual at 392 x 816 dp, light/dark, large type and TalkBack OPEN (UI-BASELINE search day/night and STORY-SEARCH 05-07 references; no LitXDB-specific render target); synthetic routing proof does not replace device/wire confirmation; guard conservatively refuses a pre-write retry window (never duplicates; may require manual retry); Retry-After seconds are parsed but not surfaced in copy; cancelled lookup while filters sheet remains composed may show existing empty-suggestions copy; prior 0.6.3/0.6.2/0.6.1 artifact checks remain OPEN unless separately dispositioned. No REL-01.

### 0.6.4 candidate identity

| Check | Expected value |
|---|---|
| Package | `com.litapp`, arm64-v8a, minimum API 26 |
| Version | versionCode 39 / versionName `0.6.4` |
| Source freeze committed for build | `cd90cf483ec4ad8cab65b3ddf58d212afe9c5c47` |
| Source tree | `6b08704189aa1f00215599a666197b4466906ba2` |
| Signed APK | `.cache/release/litapp-0.6.4-arm64-v8a-signed.apk`, 4,767,663 bytes (same size as 0.6.3 signed, different SHA) |
| APK SHA-256 | `57B1F6A7D400EBCF84A238F0AD05583CD8785BDFA2810D44D7A1F7CD66CF8766` |
| Signer certificate SHA-256 | `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0` (matches 0.6.3) |
| Packaged liblitapp_ffi.so | 2,369,432 bytes, SHA-256 `2554CC0B7FCF330CDC4594809AC4564881D5A25CA97C58A749C5A5CF31B4090B` (native source unchanged) |
| R8 mapping ID in DEX | `ddffa284d6027e932d01c62ce8de9cf96ba7825db0b3f0af8b3bbeb224418af6` |
| Final unsigned release APK | 4,748,260 bytes |
| Sidecars | `.cache/release/litapp-0.6.4-checksums.txt`, `-mapping.txt` (59,097,077 bytes), `-mapping.prt` (5,743,612), `-seeds.txt` (113,040), `.idsig` (47,554) |
| Device/live/visual/TalkBack | OPEN; no install; no REL-01 |

## 0.6.3 status (historical; installed on Poco, smoke NO-GO; superseded by 0.6.4 for LitXDB failures)

0.6.3 / versionCode 38 is a focused host-verified reliability-hardening candidate. **Corrected history:** after the earlier handoff's "NOT installed" status, 0.6.3 was installed in place on the Poco (pulled `base.apk` SHA-256 `689E5EA6BB4A3583AE72BAAAD8488AB4FBF543374BFE3342A6B9D3EF7B5682CB`) and smoke-tested (`.cache/reader-run/063-poco-smoke-result.md`). Official search returning to filtered results, signed-in Favorite Stories/Read Later/custom list, Reader, Library navigation and audible Listen passed; LitXDB failed twice after confirmation and the initial empty LitXDB state showed "Edit LitXDB filters" twice. Smoke was **NO-GO** for release; 0.6.4 addresses those two failures. Full device/live/visual/TalkBack acceptance for 0.6.3 remains OPEN/partial. **No REL-01 is requested or recorded for 0.6.3.** The 0.6.2 and earlier records below are historical for their own artifacts and are not inherited.

### 0.6.3 focused changes and policy preservation

- **Backup export reliability:** the operation is owned by AppState (`requestBackupExportPreview`, `startBackupExportWrite`, `retryBackupWrite`, `cancelBackupExport`, `backupOperationBusy`), so rotation/navigation cannot cancel or duplicate it; the preview closes once the write starts. A fresh Rust export is compared with the staged preview (timestamp-masked envelope identity) before opening the destination, so permission/revision/metadata changes refresh the preview instead of exporting stale text. The writer (`BackupWritePolicy.kt`, pure Kotlin, host fake-stream tests) writes in chunks, reads the destination back where the provider permits, and distinguishes `Verified`, `WrittenUnverified`, `Failed`, `Cancelled(destinationOpened)`; copy never claims saved on failure/interruption and says the destination may be incomplete. A single bounded in-memory retry slot holds export + destination URI and is replaced/cleared by new export, restore, cancel or success. SAF truncation remains a documented provider limitation (no atomic replace promise).
- **Restore refresh:** after a committed restore the reader/list/collection/reading-state/storage snapshot is invalidated and reloaded all-or-nothing through pure `loadBackupRestoreRefresh` (injected failed-read and cancellation tests). On failure the UI shows a distinct warning plus Retry refresh; Retry never reapplies the restore. Restore success stays distinct from refresh failure.
- **Reader persistence:** openReader history touch and follow-up history list read failures no longer abort Reader; both keep Reader usable and add a truthful `ReaderPersistenceFailure.History` notice. `saveProsePosition` rethrows cancellation, keeps retrying, and shows a deduplicated `Progress` notice cleared by the next successful save. Normal return, member lists, search and local Listen paths are unchanged.
- **LitXDB withdrawal:** `withdrawOutcome()` reports `CLEARED` (erased), `REPLACED` (clear failed but a verified non-affirmative tombstone makes restart denial durable), or `UNSAVED` (nothing durable; only in-process denial, limitation tested honestly). Boolean `withdraw()` never claims erasure. Failed states show "withdrawal not saved" and explicit **Retry withdrawal** in Privacy, LitXDB settings and Saved searches; failure state resets on scope rotation/restore. Notice version 2, local-only handoff (`LocalOnlyLitxdbAgeHandoff`), initial unchecked acknowledgement, no age transmission and pinned endpoints are unchanged; saved-login revalidation tests are untouched. No new live probes were run.
- **Approved v2 backup preserved:** no change to exact current-revision `explicit:` export permission enforcement, grant clearing or restore-cannot-grant rules; no production grant issuer or UI was added (real backups remain metadata-only; v2 story text unreachable in shipped app); default exclusion and exclusion counts unchanged; no customer data in fixtures/tests.
- **QA hardening:** `tools/test_host.ps1` checks the expected 12 Cargo test targets (missing target or zero-test target fails; additions only NOTE), applies full-run floors (Rust ≥110, Android ≥120 suites / ≥1050 tests), and writes a sanitized manifest `.cache/qa/host-test-manifest.json` (suite/class names, counts, relative target source names, generic failure/floor metadata; no absolute paths, usernames or stdout) on every validated exit path; stale manifest removal is fatal and manifest write failure fails the run. `test_qa_scripts.ps1` adds t11 isolation of ignored tests and cases t13-t18 (missing/zero-test target, suite floor, sanitized manifest, stale-manifest reuse refusal and clear failure); 34 checks total. No gate weakened.

### 0.6.3 host evidence and reviews

- Baseline `063-baseline-host.log`: Rust 126, Android 133 suites / 1174 tests, QA 28/0 (source equal to 0.6.2 main docs commit).
- Final frozen host `.cache/reader-run/063-final-host.log`: cargo fmt PASS, cargo test 127 passed / 0 failed / 0 ignored, targets 12/12, clippy PASS; Android JVM 136 suites / 1212 tests, 0 failures/errors/skipped; HOST TESTS PASS. `063-final-qa.log`: 34 checks, 0 failed, scratch cleaned. `.cache/qa/host-test-manifest.json`: fullRun=true, cargo targets 12, missing 0, passed 127; Android suites 136, tests 1212. LintDebug SARIF: 32 warnings + 33 hints + 0 errors.
- Build chain: `063-assemble-debug.log` BUILD SUCCESSFUL 8m; fresh native `063-native.log` 3 LOAD at 0x4000, JNI export verified, SHA-256 `2554CC0B...4090B` (2,369,432 bytes); `063-assemble-release.log` BUILD SUCCESSFUL 8m40s; `063-sign.log`; `063-preflight.log` PASS; `063-final-stages.txt` DEBUG=0 NATIVE=0 RELEASE=0 SIGN=0 PREFLIGHT=0. `.cache/reader-run/063-freeze.txt` records source freeze.
- Independent read-only reviews: initial app review verified logic/permission/copy (FAIL to freeze only for harness/evidence, plus low/medium fixes); initial QA tools review failed the manifest-write false PASS and t11 isolation, both fixed. Final fresh read-only verification review after all fixes and final evidence: **PASS**, no material defect. Minor non-blocking residuals: SAF truncates an existing destination on open (honest copy + retry only, no atomic replace); process-death pending picker/preview state still clears; post-restore refresh failure clears visible lists/collections/reading states and warns on Privacy only (banner is not shown on Library/History); no production export grant UI/issuer; failed withdrawal with both clear and tombstone rejected cannot deny after restart (tested limitation); AppState orchestration cancel/race paths lack a Compose/Robolectric host seam; no host JVM file read/write test (no Robolectric/instrumented dependency); reader progress notice may replace a prior start notice; a rare stale-manifest removal failure message could include raw exception text in the manifest if a later manifest write succeeds (normal failure path writes no manifest); no per-class Android suite allowlist (floors + manifest only); no selftest case forces only the final manifest write failure. Visual/device/TalkBack checks remain OPEN; Codex device plan pre-staged at `.cache/reader-run/acceptance-0.6.3.md` (NOT RUN).

### 0.6.3 candidate identity

| Check | Expected value |
|---|---|
| Package | `com.litapp`, arm64-v8a, minimum API 26 |
| Version | versionCode 38 / versionName `0.6.3` |
| Source freeze committed for build | `cfc8a63ac23c3fc4ffaf7fc911aa8dce7915b64d` |
| Source tree | `4f1160fc5be7fc75a9c73c89c34ead9393544b67` |
| Signed APK | `.cache/release/litapp-0.6.3-arm64-v8a-signed.apk`, 4,767,663 bytes (+16,384 vs 0.6.2) |
| APK SHA-256 | `689E5EA6BB4A3583AE72BAAAD8488AB4FBF543374BFE3342A6B9D3EF7B5682CB` |
| Signer certificate SHA-256 | `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0` (matches 0.6.2) |
| Packaged liblitapp_ffi.so | 2,369,432 bytes, SHA-256 `2554CC0B7FCF330CDC4594809AC4564881D5A25CA97C58A749C5A5CF31B4090B` (unchanged native source) |
| R8 mapping ID in DEX | `729243faead7a3b5a99fe98be232a964692cab4aa7ab34c3a4bc55d3bffe63f5` |
| Final unsigned release APK | 4,748,260 bytes |
| Sidecars | `.cache/release/litapp-0.6.3-checksums.txt`, `-mapping.txt` (59,053,508 bytes), `-mapping.prt` (5,737,224), `-seeds.txt` (112,662), `.idsig` (47,554) |
| Device/live/visual/TalkBack | Installed on Poco; smoke NO-GO (official flows pass, LitXDB failed twice, duplicate filter control); visual/TalkBack/live gaps OPEN; no REL-01 |

## 0.6.2 status (signed candidate, NOT installed; live/device OPEN; NO-GO)

0.6.2 / versionCode 37 is host-verified, signed and preflight-verified as a candidate only. Source freeze `25146bc6c2f1af8a582e0629716249d00519e11d` (tree `e4c31a91a5b06544b9620a76ac2589c22053a086`); later docs-only changes do not alter build inputs. The signed candidate is **NOT installed** and has no device, live, visual or TalkBack acceptance evidence. **No REL-01 is requested or recorded for 0.6.2.** The 0.6.1 and earlier records below are historical for their own artifacts.

### 0.6.2 approved policy and enforcement

- Owner decision (2026-12-31, final): retain permission-based v2 local backup with independent, revision-specific export permission (`work_export_permission:<work_id> = explicit:<downloaded_revision_id>`). `docs/design/REQUIREMENTS-RESET.md` and `docs/design/ARCHITECTURE.md` reconciled; v1 metadata-only restore remains compatible; backups remain bounded to 16 MiB / 512 downloaded works.
- Enforcement evidence (host, source review and tests): Rust export selects text only after an exact current-downloaded-revision grant match; missing, denied, legacy-allowed, inferred, malformed, stale and mismatched values exclude text while retaining metadata; replacement/removal/import clear grants; restore cannot grant re-export (tested with a previously authorised target); grants are never serialised; no credentials, private feeds, device paths or anchor excerpts appear in backups. The real app export path returns payload plus preview from one Rust call and Privacy writes that captured payload; the file picker chooses only a destination.
- **Production grant-source limitation:** no trusted production issuer or UI exists for export permission (`record_explicit_export_permission` is called only by tests; JNI/Repo/AppState expose no bridge). Therefore no download is exportable in the shipped app and every real v2 backup is metadata-only. Reading, saving, downloading, listening, picking a file or restoring never infers permission. A future explicit per-download consent flow is a separate product decision; no grant source was invented.
- Host chain evidence under `.cache/reader-run/`: `062-host-chain.log` (Rust fmt/test 126 passed/clippy; Android 133 suites / 1174 tests), `062-qa-selftest.log` (28/0), `062-native.log` (fresh arm64 build `2554CC0B...4090B`), `062-assemble-debug.log`, `062-assemble-release.log`, `062-sign.log`, `062-preflight.log` PASS, `062-android-stages.txt` all 0, plus cycle logs `062-c1-*`, `062-c2-*`, `062-c3-*` and `.cache/reader-run/ledger-0.6.2.md`. LintDebug SARIF: 32 warnings + 33 hints + 0 errors.
- Independent reviews (read-only): C1 diff review PASS; C2 verification PASS; Cycle 3 fresh backup and journeys/QA reviews found no C1/C2 defect and confirmed enforcement above. Remaining non-blocking findings: post-commit restore refresh failure is swallowed (visible library may stay stale); export write is composition-scoped and destination truncation can leave an incomplete file on failure; no read-back verification of saved file; process-death pending picker state loss; dead non-LocalOnly handoff retry wrappers; withdrawal tombstone failure blocks only in-process; no host JVM test for file read/write (no Robolectric/instrumented dependency); metadata budget refusal on history write now degrades rather than crashing reader open; a future export-grant UI must also revisit reachability of v2 text.

### 0.6.2 candidate identity

| Check | Expected value |
|---|---|
| Package | `com.litapp`, arm64-v8a, minimum API 26 |
| Version | versionCode 37 / versionName `0.6.2` |
| Source freeze committed for build | `25146bc6c2f1af8a582e0629716249d00519e11d` |
| Source tree | `e4c31a91a5b06544b9620a76ac2589c22053a086` |
| Signed APK | `.cache/release/litapp-0.6.2-arm64-v8a-signed.apk`, 4,751,279 bytes (same size as 0.6.1 signed, different SHA) |
| APK SHA-256 | `E5C0CA41003F0749788CB04DE26C0469A751F3C1EB3DCE7DB6ED5FCA0C1867F2` |
| Signer certificate SHA-256 | `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0` (matches 0.6.1 signer) |
| Packaged liblitapp_ffi.so | 2,369,432 bytes, SHA-256 `2554CC0B7FCF330CDC4594809AC4564881D5A25CA97C58A749C5A5CF31B4090B` |
| R8 mapping ID in DEX | `0352938b175eefeedf840b35ffc1b74742e1591d717676075b65d396cdf35b88` |
| Final unsigned release APK | 4,731,876 bytes |
| Sidecars | `.cache/release/litapp-0.6.2-checksums.txt`, `-mapping.txt`/`-mapping.prt`/`-seeds.txt`, `.idsig` |
| Device/live/visual/TalkBack | OPEN; no install; no REL-01 |

## 0.6.1 status (signed candidate, NOT installed; live/device OPEN; NO-GO)

Note (0.6.2 documentation pass): the 0.6.1 recorded freeze commit `f822088f27fbb5561b411f84efcb1679f6cc972e` is a dangling object; the reachable published source commit `2545e9a4a44ceaa96d43ae408e2174fd6a7059a9` has the identical tree `0a9f4b523dde8eabfdac66f656d5bc3254e34079`. Historical 0.6.1 test outcomes below are unchanged.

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
- Known policy conflict requiring owner decision (RESOLVED by owner decision 2026-12-31, implemented in 0.6.2): `docs/design/REQUIREMENTS-RESET.md` and `ARCHITECTURE.md` described metadata-only backup, while v2 backup includes downloaded story text only for works with explicit local export permission and the Privacy UI reports it. Owner approved retaining v2 with independent revision-specific export permission; docs reconciled. The 0.6.1 build did not remove that existing v2 feature.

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
- **Accepted constraints:** opt-in saved login, backup excludes app preferences and includes downloaded story text only for works with explicit export permission (policy conflict with REQUIREMENTS-RESET/ARCHITECTURE resolved by owner decision 2026-12-31 in 0.6.2: v2 retained), transient app-private WebView cookie-store risk, legacy over-limit presets may not reopen. See [integration](NATIVE-INTEGRATION-EVIDENCE.md).
- **DEFERRED:** multi-page offline acquisition and online/external narration or fallback. **BLOCKED:** MX-05 conditional member reads and T-06 additional runtime test dependencies remain outside this release decision; DL-02 remains blocked by absence of an eligible work.
- **Decision:** REL-01 is recorded for the exact verified digest above under the owner's conditional authorisation, after independent QA concurrence and verified signed/installed digest match. It is not distribution or publishing permission, and no APK upload, GitHub Release or pruning is authorised. A changed build needs fresh evidence; retention and publishing remain separate decisions.
