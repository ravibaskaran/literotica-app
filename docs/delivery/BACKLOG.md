# Open work

## Production readiness, after 0.6.9

| ID | Priority | Outcome and acceptance |
|---|---|---|
| PRD-01 | P0 decision | **Complete 2027-01-02** ([PRODUCTION-READINESS](PRODUCTION-READINESS.md), [audit brief](OPENCODE-PRODUCTION-AUDIT.md)): six static workstreams plus fresh independent QA concurrence; no P0 code defect; existing 0.6.9 and current main NO-GO for public distribution; F-Droid main NO-GO as planned target; self-hosted F-Droid-compatible repo plus direct signed APK CONDITIONAL GO. Owner decisions remain in the report. No release by inference. |
| PRD-02 | P1 distribution | Channel and update continuity decision. F-Droid main and IzzyOnDroid are closed as planned targets (published policy/operator position; no submission). Choose self-hosted F-Droid-compatible binary repo plus direct signed APK or another owner path; record developer signing-key custody/backup/rotation and migration; prove a clean Linux source build and write exact commit/NDK/Rust/native/Gradle recipe. No Play scope. Acceptance: written channel and key decision, metadata/Builds recipe, same-key upgrade test later. |
| PRD-03 | P1 evidence | Audit reconciled session/privacy, provider/network, library/Reader and UI static evidence; open candidate-specific gates remain: 0.6.9 exact LitXDB wire count, Browse transient cause, 392 x 816 dp 150% light/dark renders, TalkBack, password-manager Autofill, full visual review, owner observation of saved-login cause. Host/device/live evidence stay separate. Acceptance: independently evidenced results or explicit owner dispositions; no gate marked passed. |
| PRD-04 | P2 About | About source is unbuilt at HEAD `caddf346`; visual/TalkBack/fallback evidence OPEN. Next approved build: verify guest access, actual version, external GitLab action, 48 dp copy action and no-handler fallback, Back to Settings, 392 x 816 dp 150% light/dark and TalkBack; add UI-BASELINE row or waiver; add pane-title/heading focus. Acceptance: renders and TalkBack tied to artifact digest; fallback copy action puts exact URL on clipboard. |
| PRD-05 | P1 listing | Add privacy policy, changelog, Fastlane metadata with real app screenshots/icon/descriptions, and truthful README availability wording (no unconfirmed repository claims). Set GitLab description/topics by owner action only (never push/edit mirror); suggested description: “Unofficial Android reader for Literotica (18+), with local reading lists, offline downloads and on-device narration.” Topics: android, kotlin, jetpack-compose, rust, ebook-reader. No store badges before listing. Acceptance: policy linked, metadata present, GitLab updated by owner, mirror lag rechecked. |
| PRD-06 | P1 defect | **Actual defect:** `LiteroticaApiClient.kt:251-262` public/member reads set retryOnConnectionFailure(false); auth enables recovery; existing transport test proves dead-first-address failure and one-request recovery. Enable bounded recovery on public GET client (pinned HTTPS/no redirects/no cookies; existing auth replay guard), add public-client test seam and dead-first host test, then device Browse pass. Acceptance: one request reaches working address; no boundary regression; existing Browse transient not claimed proven until tested. |
| PRD-07 | P1 defect | **Actual defect:** `AppState.kt:8750,8767-8769` reader-open core calls are unguarded on Main; `Repo.kt:42-45` throws; no CoroutineExceptionHandler. A core/DB error can crash on story open. Guard all reader-open reads, move blocking reads to IO, add uiScope handler backstop; acceptance: stubbed failures produce reader error state, no Main core/JNI calls, tests cover branches. |
| PRD-08 | P2 improvement | Inferred reader-open main-thread stall: `openReader` loads all blocks in 32-block JNI windows for partial/poetry/small works; every JNI call opens/migrates SQLite; history query unbounded with six subqueries. Move reads to IO, batch/bound blocks and history; acceptance: no Main core calls, bounded 3,000-block/10,000-history work, timing/StrictMode proof. |
| PRD-09 | P1 prerequisite | Third-party service terms/NonFreeNet unrecorded: Literotica embedded public defaults and optional LitXDB endpoints; `LITXDB.md:116` open questions. Owner records dated terms/provenance and approved provider gate; declare NonFreeNet and service dependency in metadata/README; no agent provider contact or new endpoints. Acceptance: dated record, accurate disclosure, approved gate. |
| PRD-10 | P2 hardening | CI/release verification gap: clean source-only build can ship APK without `liblitapp_ffi.so`; CI builds unsigned APK and never inspects packaged lib/signer/version/alignment; these checks are Windows-only preflight/sign scripts. Add Gradle packaging assertion, POSIX APK verifier in CI, clean Linux recipe; acceptance: missing `.so` fails build, verifier fails mutated APK. Existing 0.6.9 preflight PASS proves 44; `f98e290` CI covers same source tree unsigned. |
| PRD-11 | P2 defect | SQLite `Store::open` lacks `busy_timeout` (`store.rs:767-779`); concurrent writer can fail immediately and surface as save/list failure, potentially crash through PRD-07. Add bounded busy timeout and distinct busy handling; acceptance: two-connection host test proves wait or distinct busy result. Trigger not reproduced. |
| PRD-12 | P2 risk | Current main `caddf346` adds unbuilt About but still declares versionCode 44 / 0.6.9; no CI/local build for About. Same-code APK would be ambiguous. Choose next version (recommended 0.6.10 / 45), published-version assertion, run CI without `[skip ci]`; acceptance: no reused published code, CI green on About tree. |
| PRD-13 | P2 compliance | Licence texts absent from APK/About: assets hold only endpoints JSON; About/Settings promise licences but only name MIT/Apache 2.0; LICENSE files are repo-root only. MIT notice and Apache 2.0 copy needed for distribution. Bundle/show or link texts, align summary; acceptance: reachable texts/notices in APK/listing, accurate copy. |
| PRD-14 | P2 defect | B2 duplicate Account recovery copy: `LiveAccountScreen.kt:397-408,634-694,1722-1766` renders header, diagnosis and generic banner in different words; exact-string dedup cannot suppress. Non-material but ambiguous for smoke. Use single non-sensitive diagnosis and suppress generic banner when notice present, preserve actions; acceptance: one explanation per fact for expiry/rejection/offline/rate-limit/challenge, test. |
| PRD-15 | P2 privacy decision | Cloudflare WebView cookie store persists until async removal/process death (documented `shortcut:`, `CloudflareVerifyScreen.kt:292-301`); in-memory clearance, no logs/backups/LitXDB sharing. Owner decides accept platform limit or non-persistent WebView profile; acceptance: written decision and, if changed, device cookie-store check. |
| PRD-16 | P2 identity | Display name `litapp`/LitApp overlaps existing unofficial `theilluminatus/litapp` (live 2027-01-02); `com.litapp` generic and no domain basis; package collision not verified. Choose distinct display name and identity before public APK; acceptance: unique name/recorded domain basis, unbroken JNI namespace. |
| PRD-17 | P3 debt | Future hardening list from audit: Gradle wrapper/dependency integrity pins; latent auth B3/B4 and KDoc; session expiry while open; LitXDB one-tap filter/hideRead reset and 403 dead-end copy; About fallback copy/pane focus; backup-text scan and v2 export encode cost; existing 0.6.9 residuals. Each needs its own acceptance in [PRODUCTION-READINESS](PRODUCTION-READINESS.md). |

## 0.6.9 (44) | Consolidated maintenance release (installed on Poco with quick smoke; visual/TalkBack/Autofill/live gates OPEN)

- [x] 0.6.8 stories carried into 0.6.9 source: RD68, AUTH68, LX68 and DOC68; see [UX-0.6.8](UX-0.6.8.md). Historical 0.6.8 evidence remains attached to the installed 0.6.8 APK.
- [x] Post-0.6.8 production hardening in source at baseline `a6520cd` (from `a554070`; NOT in installed 0.6.8 APK): durable fail-closed LitXDB scope writes with local saved-login removal rotation, rotation clear/tombstone fallback, placeholder never previous scope and removed fail-open helpers; single production `LitxdbSelectDispatch` path; saved-login absent-clear and local-expiry/server/transient copy corrections; Reader paged extreme-constraint fallback; `LocalWindowInfo` lint fix; no new dependency.
- [x] 0.6.9 workstreams and reviews: Agent A three P3 fixes (startup scope retry, actual saved-login presence copy, blocked rotation after total write failure), Agent B auth/session review `SESSION-PERSISTENCE-REVIEW.md` (no first-party renewal mechanism; B1 recovery-surface fix; B2 residual open; B3/B4 latent recorded), Agent C regression coverage (`LitxdbScopePolicyTest` + extended suites) and pre-freeze review PASS after copy-truthfulness fix, Agent D docs.
- [x] Owner checkpoint A approval and version bump to `versionCode 44` / `versionName "0.6.9"`; source freeze `e43d1beb7ce7a367e37f6d519c1d8c12a95a39f6` (tree `1ac378d6d7460bbe1f3f0687b8f36c86d02411cd`). Fresh host `.cache/reader-run/069-final-host.log` PASS (Rust 127 / 12 targets, Android 152 suites / 1411 tests), QA `069-final-qa.log` 34/0, debug lint/assemble `069-assemble-debug.log` PASS (0 errors / 33 warnings / 34 hints), release `069-assemble-release.log` PASS, fresh native `069-native.log` PASS, signed artifact `A86C81438A53F4380CEFEA3681922B8546F4D8730DE1F02FD3E5351945C3CFC5`, sign `069-sign.log` and preflight `069-preflight.log` PASS; preflight scratch cleanup 382,016,590 bytes.
- [x] Checkpoint B and install: exact signed 0.6.9 artifact `A86C81438A53F4380CEFEA3681922B8546F4D8730DE1F02FD3E5351945C3CFC5` reported, owner connected phone and requested quick device tests; installed in place over 0.6.8 on Poco `KRTCNJXCR4JZ55OV` with matching installed base APK digest, versionCode 44 / 0.6.9 and preserved `firstInstallTime=2026-12-20 16:26:18`.
- [x] Focused five-minute device smoke per [UX-0.6.9](UX-0.6.9.md): observations recorded in Progress/Readiness and `.cache/reader-run/069-device-smoke.md` (Browse transient failure then loaded after cold relaunch, Library/saved position preserved, Settings/Privacy labels, Account observed without credentials, Pages mode all disclosures at current display reachable, Scroll restored, cold relaunch persistence, Search LitXDB unavailable prompt, temp cleanup). 0.6.8-era visual 392 x 816 dp / 150% light-dark, TalkBack, password-manager Autofill, full visual and live exact LitXDB wire count remain OPEN unless separately approved and run for 0.6.9.
- [x] Retain conservative LitXDB confirmation scope rotation for 0.6.9: fresh Verified sign-in (including same-account fresh reauthentication), active sign-out and local saved-login removal rotate the opaque scope; cold saved-login restore/revalidation, restart and unchanged-notice upgrade preserve it.
- [ ] Future privacy decision: preserving confirmation across verified same-account reauthentication would require owner-approved identity linkage; none exists and none is added in 0.6.9.
- [ ] Open 0.6.9 residuals: Agent B B2 duplicate/overlapping recovery copy (diagnosis clarity/smoke, not functional/security/data-loss); Agent B latent B3/B4 classification items; Agent A note on stale handoff controller `scopeKey` and fail-closed selection drop after scope retry; total-write-failure restart limitation documented in `LITXDB.md`; AppState-adapter tests mirrored, viewport tests have no Compose renderer and some simulated sections, fallback pagination minimum character budget; AppState duplicated saved-login mapping and measurement-conversion helpers; 0.6.8 saved-login/`Not confirmed` observations remain unproven.
- [ ] No REL-01, GitHub Release, tag, APK upload or pruning without separate approval.

## 0.6.8 (43) | Historical last installed artifact: host-verified and Poco quick smoke; visual/TalkBack/Autofill/live gates OPEN

- [x] P0 [RD68](UX-0.6.8.md): paged Reader disclosure overflow at 392 x 816 dp and 150% text. Aggregate bounded disclosure region, measured paged budget, policy/state tests and QA recheck passed; rendered 392 x 816 dp 150% light/dark visual check remains OPEN.
- [x] P0 [AUTH68](UX-0.6.8.md): saved-login reliability diagnosis and privacy-safe recovery model. Diagnosis model, production notice wiring, truthful local-expiry copy and synthetic tests passed; no data-loss root cause reproduced; owner observation remains OPEN.
- [x] P1 [LX68](UX-0.6.8.md): `SwitchOnly` restoration and one-shot selection reliability. Visible draft/focus restoration, `None` no-switch, policy and dispatch-builder tests passed; real device exact wire count remains OPEN. The LitXDB local 18+ record observed on 0.6.7 still needs owner confirmation.
- [x] P1 [DOC68](UX-0.6.8.md): documentation consistency. Real log names, correct 0.6.6 status, and results kept attached to their own artifacts.
- [x] P0 REL68 host build/checks: 43 / 0.6.8 identity, source freeze `3804f451fbced5e0063f13ce23faff7e04ab62ef`, host chain, fresh native, signed artifact `FAADF5FC...412772`, preflight PASS; cleanup 382,016,590 bytes.
- [x] P0 REL68 quick device smoke: installed in place on Poco over 0.6.7 with matching digest and preserved `firstInstallTime`; cold launch, Browse, Library, Settings/Back, Privacy copy, Account observed as `Signed in` without credential entry, saved Reader position and paged all-expanded navigation at current display passed; Reader mode restored to Scroll. `.cache/reader-run/068-device-smoke.md`.
- [ ] P1 remaining 0.6.8 gates: 392 x 816 dp / 150% / light-dark visual override, TalkBack, password-manager Autofill, full visual and live exact LitXDB wire count remain OPEN. No REL-01.

**Host and quick device smoke complete; not release-approved.** 0.6.8 is installed on the Poco. Visual, TalkBack, Autofill and live wire proof remain OPEN; no REL-01. See [Progress](PROGRESS.md), [Readiness](READINESS.md) and [Handoff](HANDOFF.md).

## 0.6.7 (42) | Host verified and installed on Poco; remaining gates OPEN

- [x] P0 [LX67](../../design-plans/067-search.md): one-tap local 18+ activation and one current-query submit on explicit LitXDB switch. Host policy/spec tests plus AppState wiring; device/live request-count proof remains OPEN.
- [x] P0 [AUTH67](../../design-plans/067-account.md): host diagnosis found no reproducible defect in the session layer; existing expiry/transient policy preserved, truthful copy and Android Autofill content types added. Device password-manager acceptance remains OPEN.
- [x] P1 [TAG67](../../design-plans/067-tags.md): shared same-work tag preview in eligible story info panels and Reader Info; host policy tests.
- [x] P1 [RD67](../../design-plans/067-reader.md): three inline Reader disclosures, collapsed by default in both modes; host policy tests; 392 x 816 visual/TalkBack remain OPEN.
- [x] P1 [SET67](../../design-plans/067-settings.md): defaults hub, origin-aware Back and playback-aware language changes; host policy tests; long-label visual remains OPEN.
- [x] P0 REL67 host build/checks: host, QA self-test, lint/assemble, fresh native, signed APK, sidecar verification and preflight passed; scratch cleanup complete (382,016,590 bytes); Poco in-place smoke run with paged-layout finding, account sign-in observation and LitXDB confirmation-state note recorded in Progress; TalkBack, Autofill acceptance, exact wire count and source sync remain OPEN; [Execution prompt](OPENCODE-0.6.7.md).

Prior uncompleted checks are recorded below; the owner does not want them to delay this work. They are not passes or distribution approval.

## 0.6.6 (41) | Immediate follow-up

- [x] Reflow Compact and DEFAULT and audit other constrained label/action rows.
- [x] Replace launcher artwork with wordless adaptive and monochrome layers.
- [x] Separate authorization from visible sign-in completion and freeze the save choice during submission.
- [x] Owner completed fresh saved sign-in. Two force-stop/relaunch cycles restored signed-in Account.
- [x] Verified Appearance in both themes at 150% and the installed adaptive icon in App info.
- [ ] Check natural retention over time and long language names on narrow layouts.
- [ ] Complete broader candidate-specific journeys, accessibility, independent acceptance and owner release decision. No binary publication approved.

Unchecked items are open; completed items record their context. [Readiness](READINESS.md) owns the acceptance criteria, owner dispositions and waivers. [Progress](PROGRESS.md) owns observed results.

## 0.6.5 | Saved-login verification (host checked; focused device checks passed; release OPEN)

- [x] Host: 20 focused tests; 140 JVM suites / 1247 tests; release build, signing and native preflight passed. Synthetic loopback verified route recovery and guarded POST behavior; full host results in [progress](PROGRESS.md).
- [x] Poco: exact signed 0.6.5 / versionCode 40 installed in place over 0.6.4; signer, install time and installed base APK digest matched. Existing opt-in saved login remained signed in after force-stop/relaunch; Read Later loaded member rows without credential entry.
- [ ] With owner approval, verify a fresh sign-in and any account recovery copy on 0.6.5. Do not disturb the existing account without permission. The original transient error was not reproduced.
- [ ] Verify the applicable core journeys on the installed digest and record light/dark, large text and TalkBack checks or explicit dispositions. Reconcile remaining [release gates](READINESS.md) and obtain independent acceptance review. No REL-01 or publication. Evidence: `.cache/reader-run/065-poco-smoke-result.md`.

## 0.6.4 | LitXDB address fallback, failure feedback and single filter action (host complete; focused device smoke passed; remaining gates OPEN)

- [x] Confirmed diagnosis recorded: 0.6.3 client disabled connection recovery; IPv6 ENETUNREACH; enabling recovery returned HTTP 200 via IPv4 for search and categories; 0.6.3 smoke NO-GO and corrected history recorded.
- [x] Transport: bounded standard OkHttp recovery for same `https://litxdb.com` origin plus per-request single-write guard (network interceptor) blocking post-send retries/follow-ups (408/503 Retry-After:0/421) and preserving first-response classification; system DNS/TLS, no redirects/cookies/credentials/clearance/proxies, exact allowlist, unchanged timeouts/deadline; Literotica/auth retry untouched.
- [x] Failure feedback: typed non-sensitive categories (`Dns`, `Connect`, `Tls`, `Timeout`, `Cancelled`, `UnknownIo`) and practical copy; 408 retryable timeout; HTTP/schema/cap/empty distinct; cancellation rethrown and not published; `StorySearchRequests` drops cancellation silently; lookup loading resets on cancellation; no raw exception/address/query/payload/age/account data in messages or logs; Retry, Retry-After parsing and Switch preserved.
- [x] UI: one visible accessible LitXDB filter action per state via `LitxdbFilterActionPolicy`; duplicate header action removed in initial empty state; copy shortened; official controls/chips/selected/touch sizes unchanged.
- [x] Regression tests: 26 new tests in 4 new suites (15 real-transport synthetic loopback TLS routing/replay, 11 classification, 3 UI policy, 3 StorySearchRequests cancellation); focused 91 tests / 0 failures; independent read-only review PASS and Medium cancellation fix verified.
- [x] Frozen host/QA/lint/native/debug/release/sign/preflight all pass; Rust 127 (12/12), Android 140 suites / 1244 tests, QA 34/0, lint 32 warnings + 33 hints/notes + 0 errors; candidate 0.6.4 / 39 signed at `.cache/release/litapp-0.6.4-arm64-v8a-signed.apk` (4,767,663 bytes, SHA-256 `57B1F6A7...CF8766`), native unchanged `2554CC0B...4090B`.
- [x] Policy preserved: v2 exact-revision export permission, LitXDB notice v2/LocalOnly/unchecked acknowledgement, saved-login revalidation and release safeguards unchanged; no export grant issuer/UI invented; no live probe repeated.
- [x] Device smoke: exact 0.6.4 / versionCode 39 installed in place over verified 0.6.3; signer, unchanged install time and installed APK digest matched. One filter action, live LitXDB search, rating filter, result/Reader/Back, retained filter and engine switching passed. Limited Library Continue reading populated. Evidence: `.cache/reader-run/064-poco-smoke-result.md`.
- [ ] Device/live gaps: no populated official search in that run; session was shown expired and pre-install validity/save-login choice were unknown, so this cannot be attributed to upgrade. Wire address-family/request-count identity, 392x816 light/dark/large-type/TalkBack and other release gates remain OPEN. Synthetic routing proof is not wire confirmation; no REL-01.
- [ ] Residual product/technical items: guard conservative narrow pre-write retry window (never duplicates; manual retry may be needed); Retry-After seconds parsed but not surfaced in copy; cancelled lookup while filters sheet remains composed may show existing empty-suggestions copy; carried 0.6.3 residuals (no production export grant UI/issuer, SAF truncation no atomic replace, process-death pending backup loss, refresh warning Privacy-only, failed withdrawal tombstone limit, dead non-LocalOnly wrappers, no host JVM file/Compose runtime tests, per-class suite allowlist absent); REL-01 only after applicable gates/dispositions and independent QA agree.

## 0.6.3 | Focused reliability hardening after 0.6.2 (historical; installed on Poco, smoke NO-GO; superseded for LitXDB by 0.6.4)

- [x] Backup export reliability: AppState-owned rotation/navigation-safe write with busy guard, fresh-export identity check before opening destination, chunked write + provider read-back verification, honest verified/unverified/failed/interrupted copy, bounded in-memory retry, preview closed once write starts; host fake-stream tests.
- [x] Restore refresh failure distinct from committed restore: stale reader/lists/collections/reading states cleared, all-or-nothing reload, warning + Retry refresh without reapplying restore, injected failed-read/cancellation tests.
- [x] Reader history/progress persistence failures no longer abort Reader; cancellation rethrown; non-disruptive truthful notices; next success clears progress notice.
- [x] LitXDB withdrawal outcomes CLEARED/REPLACED/UNSAVED with durable tombstone verification, restart durable-denial test and honest UNSAVED limitation; explicit Retry withdrawal in Privacy/LitXDB settings/Saved searches; failure state resets on scope rotation/restore.
- [x] Approved v2 export permission enforcement and LitXDB notice v2/LocalOnly/saved-login revalidation preserved; no production grant issuer added; no new live probes.
- [x] QA: 12-target Cargo validation, full-run floors, sanitized host manifest, stale manifest removal fatal/write failure fatal, 34 selftest checks; TOOLCHAIN updated.
- [ ] Open device/product items carried: no production export-permission grant UI or issuer (v2 text unreachable in production); SAF truncates destination on open (no atomic replace; honest copy + Retry only); process-death pending backup picker/preview loss; post-restore refresh warning lives on Privacy only; failed withdrawal with both clear and tombstone rejected cannot deny after restart (tested limitation); dead non-LocalOnly handoff retry wrappers; no host JVM file/Compose runtime coverage; per-class Android suite allowlist not kept (floors + manifest only); reader progress notice may replace a prior start notice.
- [ ] Device/live acceptance for 0.6.3 exact candidate: subsequently installed and smoke-tested (`.cache/reader-run/063-poco-smoke-result.md`) with official flows passing and LitXDB failing twice plus duplicate filter control; smoke NO-GO; 0.6.4 addresses both; remaining 0.6.3 visual/TalkBack/live gaps OPEN; no REL-01.

## 0.6.2 | Three-cycle maintenance after 0.6.1 (host complete; device/live OPEN)

Owner decision (2026-12-31, final): retain permission-based v2 local backup with independent revision-specific export permission; no production export-permission issuer exists, so v2 text is excluded by default and every real backup is metadata-only. `docs/design/REQUIREMENTS-RESET.md` and `docs/design/ARCHITECTURE.md` reconciled; prior policy-conflict notes marked resolved.

- [x] Policy reconciled and historical notes resolved (no production grant source invented; product follow-up for a future consent flow is separate).
- [x] Cycle 1 whole-codebase simplification (Rust, Android data/Compose/Reader/Listen, QA tools) with independent review.
- [x] Cycle 2 change-focused defect fixes and deterministic host regressions (grant clear on replacement, restore cover-key collision prediction, LitXDB transport error mapping, backup error/copy fixes, QA `-Only` false-green fix).
- [x] Cycle 3 independent review and fixes (restore previously-authorised regression, 513 restore bound, metadata budget export/write refusals, strict backup DTO counts, LitXDB terms prompt only for TermsRequired, disabled Confirm colour, backup errors/copy/retained pending state, history write refusal no longer crashes reader open).
- [ ] Open product/device items carried: no production export-permission grant UI or issuer (v2 text unreachable in production; describe separately); restore refresh ordering still swallows a post-commit read failure; export file write remains composition-scoped and unverified on device; failed non-LocalOnly handoff retry wrappers are dead code (unreachable under shipped LocalOnly); withdrawal tombstone failure blocks only in-process (documented); process-death pending backup state loss; export file read/write and rotation need device checks.
- [ ] Device/live acceptance for 0.6.2 exact candidate (`.cache/reader-run/acceptance-0.6.2.md`) and REL-01 only after all gates pass or explicit dispositions.

## 0.6.0 | Active LitXDB and carry-over delivery queue

[Research](../design/LITXDB.md) · [12 acceptance stories](UX-0.6.0.md) · [Execution plan](IMPLEMENTATION-PLAN.md)

Owner authorised 0.6.0 development while all 0.5.0 phone and owner-assisted acceptance is deferred. No phone, ADB, install or real-account work is in scope for this queue. Assume third-party LitXDB search/metadata use is permitted for planning; no outreach, partnership, provider sign-off or external approval task is scheduled. The narrow LitXDB search network policy exception is applied in `AGENTS.md` with owner approval; live provider transport uses the verified local-only 18+ gate with notice version 2. LX-01 and LX-03 can start together; lock shared contracts before consumers. Status reflects host evidence in Progress; live and device checks remain open.

P0 = minimum safe native search. P1 = advanced discovery. Dependencies are internal work order only; normal project change controls, testing and release authority still apply.
Status note (0.6.1 candidate): Source frozen at f822088, full offline chain and signed preflight recorded in Progress/Readiness. 0.6.1 / versionCode 36 wires the verified `LocalOnly` 18+ gate and notice version 2 after a live probe found no age parameter required by the approved endpoints. NOT installed; device/live OPEN. Do not treat host implementation or unit tests as a live or release pass.


| ID | Priority | Deliverable | Dependencies | Status |
|---|---|---|---|---|
| LX-01 | P0 | One-time 18+ confirmation, disclosure, upgrade and reset | None | Host implemented, notice version 2, UI entry in Privacy/Saved searches / device & live OPEN |
| LX-02 | P0 | Isolated age handoff on selection, protocol validation and withdrawal | LX-01 | Host implemented with verified LocalOnly gate (live probe 2026-12-31: HTTP 200, no age parameter) / live & device OPEN |
| LX-03 | P0 | Provider abstraction with official regression coverage | None | Host implemented (Literotica provider wrapper + official request path) / device OPEN |
| LX-04 | P0 | Selector, defaults and independent engine state | LX-02, LX-03 | Host implemented / live + device OPEN |
| LX-05 | P0 | Isolated client, bounded paging and errors | LX-02, LX-03 | Host client/parser/paging implemented; live probe reached /api/search; device/live acceptance OPEN |
| LX-06 | P0 | Rating, words, series and sorting | LX-04, LX-05 | Host UI + validation implemented / live + device OPEN |
| LX-07 | P1 | Tag groups, author/category controls, exclusions | LX-06 | Host UI implemented (author filtering unconfirmed/disabled) / live + device OPEN |
| LX-08 | P1 | Optional explicit suggestions and taxonomy | LX-05 | Host explicit lookup UI implemented / live + device OPEN |
| LX-09 | P0 | Engine-scoped presets and local preferences | LX-03, LX-04; extend for LX-07 if enabled | Host codec/summary/default preference implemented / device OPEN |
| LX-10 | P0 | Official resolution and Library identity | LX-03, LX-05 | Host resolver + explicit open implemented / live + device OPEN |
| LX-11 | QA | Integrated privacy, regression and device review | All P0 and enabled P1 rows | Host policies/tests reviewed; device/live OPEN |
| LX-12 | Release | Staged enablement, rollback and decision | LX-11 | Host candidate built; device/live acceptance and REL-01 OPEN |

**Not planned for LitXDB:** combined search, LitXDB accounts or uploads, cloud history, archive reading, provider audio, HTML extraction, a private proxy, automated challenges, new download eligibility or changes to account, member and offline search. **If the required age handoff is unsupported:** keep that path unavailable, record the specific behaviour and continue other implementation and synthetic tests. Never transmit an invented age field or count a local confirmation as a remote acceptance.

0.6.0 also absorbs reproducible 0.5.0 carry-over defects in the same source line (SaveDestination membership/read-back/retry, Details/Series/Author scroll return, load-more failure visibility, account persistence/Reader/Listen regressions). Do not retrofit them into the frozen 0.5.0 candidate or issue a 0.5.x build.

## 0.5.0 | Signed candidate and deferred device acceptance (history)

[Approved design](../design/UI-BASELINE.md) · [Story acceptance criteria](UX-0.5.0.md) · [Execution plan](IMPLEMENTATION-PLAN.md)

0.5.0 / versionCode 34 was built, signed and preflighted on source freeze `850dfcb` (remote source `1ce2fb2`, tree-identical); it is not installed and has no device/live evidence. All 0.5.0 phone and owner-assisted acceptance is deferred to the end of 0.6.0. No REL-01 is requested or recorded for 0.5.0; its historical dispositions are not inherited.

P0 = foundation and primary journeys. P1 = in-scope consistency work, not optional. Gate = evidence or owner decision. Dependencies below are implementation dependencies; the [plan](IMPLEMENTATION-PLAN.md) also sequences shared files. Start with UX-01. Status reflects host evidence in Progress; device/live acceptance remains open.

| ID | Priority | Outcome | Depends on | Owner | Status |
|---|---|---|---|---|---|
| UX-01 | P0 | Shared chiclets, action roles and steppers | None | Foundation | Host verified / device open |
| UX-02 | P0 | Playback-first Listening | UX-01 | Listen | Host verified / device open |
| UX-03 | P0 | Eligible voice picker and management | UX-02 | Listen | Host verified / device open |
| UX-04 | P0 | Consent, prerequisites and safe recovery | UX-03 | Listen | Host verified / device open |
| UX-05 | P0 | Matching Aa and full settings preview | UX-01 | Reader | Host verified / device open |
| UX-06 | P0 | Wrapping typography, profiles and advanced controls | UX-05 | Reader | Host verified / device open |
| UX-07 | P1 | App theme and density selection | UX-01 | Shell | Host verified / device open |
| UX-08 | P1 | Filters, sort and picker consistency | UX-01 | Discovery | Host verified / device open |
| UX-09 | P1 | Download commands and toggle semantics | UX-01 | Shell | Host verified / device open |
| UX-10 | P1 | Empty states and startup recovery review | UX-01 | Shell | Host verified / device open |
| UX-11 | Gate | Integrated review and host verification | UX-01 through UX-10 | Independent QA | Host verified / device open |
| UX-12 | Gate | Exact build, Android checks and owner decision | UX-11 + approvals | Coordinator | Signed candidate built and preflighted; NOT installed; device OPEN |

Move implemented rows to **Host verified / device open** only with evidence. Keep remaining acceptance criteria explicit. Close a story only after its applicable checks have outcomes; distinguish waivers from passes. Keep final evidence in Progress.

Owner-approved 0.5.0 account follow-up: opt-in saved login persistence (Persistent gate, Save my login on this device, AndroidKeyStore token vault, ColdRestore member-read revalidation, durable clear on confirmed rejection or local expiry, retryable transient failures). Host verified; cold restore, opt-out process death, saved-login removal and failure/revocation paths remain device OPEN. The 0.4.23 session-only dispositions are historical and are not inherited by 0.5.0.

## Existing follow-ups | 0.5.0/prior context; 0.6.0 carry-over lane owns reproducible fixes

Keep the items below visible. Reproducible defects in SaveDestination, Details/Series/Author scroll return and load-more failure visibility belong to the 0.6.0 carry-over lane; the rows below preserve prior dispositions, device-only gaps and accepted scope. Do not fold unrelated data changes or accepted 0.4.23 gaps into the settings work. Reassess relevant risks for the new artifact, especially Listen and Reader continuity.

| Priority | Item | Completion condition |
|---|---|---|
| 1 | DL-02 | Owner explicitly accepted the unverified offline-lifecycle gap on 2026-12-29 after bounded public catalogue recheck found no eligible single-page `allow_download` work; remains **BLOCKED** with no disconnected claim. Revisit only if the owner provides an eligible public single-page work and approves test scope/network isolation; then run save, reopen, stored-text search, info/exact-jump, remove-test-copy and metadata checks. |
| 1 | SaveDestination follow-up (host-confirmed, non-blocking) | Owner accepted as follow-up for a future patch; not part of 0.4.23. Next patch: keyed membership snapshot so stale IDs are not actionable during list-state reload; separate mutation failure from post-mutation read-back failure; explicit idempotent saved target; focused stale-completion tests. |
| 2 | LS-12 residual lifecycle | Owner explicitly accepted the unobserved residual lifecycle risk on 2026-12-29 (residual checks skipped). Background, sleep timer, audio-route change, interruption and process-death remain unobserved; online/external narration and automatic fallback remain deferred. |
| 2 | Continuity and recovery | Owner explicitly accepted the unobserved interrupted Retry/manual verification and full challenge round trip on 2026-12-29; test only if naturally encountered. Never provoke outages or challenges. |
| 2 | Local Library edge paths | Owner explicitly accepted unverified destructive Clear-history confirmation, restore, error paths and signed-in process death/account-switch risk on 2026-12-29. 0.5.0 adds opt-in saved-login persistence; those historical dispositions do not transfer to the new candidate, and process-death cold restore, opt-out guest behavior, sign-out/removal and transient/rejected restore paths require fresh device evidence. |

REL-01 is recorded in [Readiness](READINESS.md) for the exact verified digest under the owner's conditional authorisation; it is not distribution or publishing permission.

## Not part of the 0.5.0 release decision

- **UX follow-ups:** preserve scroll on Details, Series and Author return; make load-more failures visible (0.6.0 carry-over lane). Shared steppers, filter presentation and density checks are now in 0.5.0. Unrelated search-row refactoring and unused date-sort cleanup remain separate.
- **DL-01 / OF-02:** require authoritative page identity for multi-page offline saves. Online multi-page reading is separate.
- **Listen:** online and external narration and automatic provider fallback remain deferred.
- **MX-05:** no conditional member requests without supporting endpoint evidence. **T-06:** no new Compose/runtime test dependencies without approval.
- **Operations:** release-folder pruning requires separate approval, measured installed digest and validated keep set. It is not a release test.
