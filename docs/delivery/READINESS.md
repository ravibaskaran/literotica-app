# Release checks

**NO-GO for distribution.** Signed 0.4.9 / 19 is installed in place on Poco `KRTCNJXCR4JZ55OV` with matching digest (`F85824E7…48F25`), host gates passed, native preflight passed, and partial exact-0.4.9 device checks passed. Remaining exact-0.4.9 gates: single-page offline device flow (no eligible public single-page work found in live API samples; all sampled `allow_download` are 0 so app correctly showed author-disabled), full local Listen route/timer/focus/service matrix, remaining signed-in negative/paging/return paths and RD-01/RD-02 device reproductions. Historical 0.4.8 / 18 is **superseded/NO-GO** (stale packaged native library and embedded revision `aa41264`); do not run more acceptance on 0.4.8. Its partial observations remain historical only. See [Progress](PROGRESS.md), [Tickets](TICKETS-0.4.4.md) and [Backlog](BACKLOG.md). The handset waiver below overrides generic checklist references including rotation, large type, TalkBack, motion and rendered comparisons. Do not reopen or count them as passed.

## 0.4.9 acceptance checklist (signed digest `F85824E7AED225D935A40C3A95E1F412F7D8161409866C3A146A93A282848F25`)

Key: `0.4.9 / versionCode 19 / com.litapp / arm64-v8a / APK SHA-256 F85824E7AED225D935A40C3A95E1F412F7D8161409866C3A146A93A282848F25 / signer 97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0 / packaged liblitapp_ffi.so 707CF159C31FCABFD9AE374B6E44A6512CF89C41C95C6C879E6A611D4EE8F467`. Source freeze `cbda530b35e18a3a877247fe8b4913ab51f17461`; APK `META-INF/version-control-info.textproto` records that revision. Native rebuilt fresh from that source: 2,351,896 bytes, 3 LOAD segments 0x4000, JNI export verified. Stale 0.4.8 rejected by preflight (`534A` vs fresh `707C`); 0.4.9 accepted byte-exact for staging and APK entry. 0.4.8 mapping files were absent and were not invented; 0.4.9 mappings copied from actual build outputs.

| Item | Status | Evidence and next action |
|---|---|---|
| Native provenance and preflight | PASS (host) | `tools/build_native.ps1` fresh locked offline arm64 build from `cbda530`; `tools/release_preflight.ps1` PASS on signed 0.4.9; stale 0.4.8 rejection exit 1; packaged unsigned and signed lib 707C byte-exact; preflight and stale logs under `.cache/release-0.4.9/`. |
| Host chain and artifact | PASS (host) | Rust fmt 0, Clippy 0, 106 tests passed; JVM 97 suites / 941 tests, 0 failures/errors/skips; lint 0 errors / 25 warnings; full offline chain BUILD SUCCESSFUL 14m 36s; unsigned 4,549,324 bytes; signed 4,566,847 bytes; 16 KiB zipalign/apksigner verified; checksums `.cache/release/litapp-0.4.9-checksums.txt`; mappings `.cache/release/litapp-0.4.9-mapping.txt/.prt` + seeds. Independent pre-device QA PASS WITH FIXES (no blocker; tooling/docs fixes applied; app source unchanged). |
| Install exact 0.4.9 in place preserving data | PASS (device) | `adb -s KRTCNJXCR4JZ55OV install -r` Success; installed `base.apk` SHA-256 matched `F85824E7…48F25`; versionCode 19 / 0.4.9; firstInstallTime preserved; Library preserved; Reader opened. |
| Local Google Listen LS-12 | PASS (partial device) | Owner entered credentials on phone and confirmed audible local Google narration on 0.4.9; Listen reached Playing with local Google en-AU-language voice; Pause/Stop controls present; service absent after Stop. OPEN: consent/revocation, route/headphones-only, timers, focus, lock-screen/headset, service loss/restart, provider failure/exhaustion (host tests exist). Online/external DEFERRED. |
| Signed-in SessionOnly and MX/RD/QA-01 | PASS (partial device) | Owner sign-in showed Signed in / Session only; early Favorites shortcut opened Favorite Stories directly without Interrupted/Retry (AC-03); Read Later opened; Activity Current/Archive loaded with no false New on Archive; sign-out returned guest with Signed out notice and Library preserved. OPEN: My Lists, paging/query/sort on member lists, Reader/Series return, expiry/negative paths, re-login, cold-restart guest, RD-01/RD-02. |
| DL-02 single-page offline | BLOCKED/OPEN | Public search/detail API samples returned `allow_download=0` for all sampled works (877 search items plus sampled details), and app correctly showed author-disabled on sampled single-page stories; no eligible public single-page work was available to save. Host refusal/validation tests pass. Re-test when an eligible work exists; do not bypass eligibility. |
| Backup/restore QA-03 | WAIVED | Owner declined device backup/restore; host metadata-only transactional validation passes. |
| Reader timing QA-02, temporary settings/network | WAIVED | Owner declined. |
| Visual/accessibility device comparisons | WAIVED | Existing owner handset waiver; host regressions preserved. |
| Deferred DL-01/multi-page/OF-02/online+external TTS/LS-03/failover | DEFERRED | Scope decision final; safety guards retained. |
| MX-05 conditional reads; T-06 runtime UI test tooling | BLOCKED/DEFERRED | Missing first-party evidence / dependency approval. |
| Independent post-device QA and REL-01 | OPEN | Final QA on device evidence pending; owner-only REL-01 after remaining applicable gates. |
| Latest-only release retention | PASS (applied) | `.cache/release` now contains only 0.4.9 versioned APK, `.idsig`, checksums, mapping `.txt`/`.prt`, seeds (6 files, 63,236,747 bytes); removed 49 superseded files, reclaimed 649,253,231 bytes; unversioned alias removed manually after identity verification before the prune apply run; prune then removed 49 superseded files; unknown 0; `.cache/release` only; signing/Git/user files untouched. |

## Historical 0.4.8 acceptance checklist (SUPERSEDED / NO-GO — stale native library; evidence retained, not qualifying)

Signed digest `20EA90547B2125197F027E6DB652C1A0ACC49CC0FC9EB9C4BBB800120277384F` embeds stale Rust native library `534AC4F9…B5E8` (2,347,160 bytes) while 0.4.8 source produces `6C0DDAB7…ABB7` (2,353,048 bytes); do not install or use 0.4.8 as a release input.

Key: `0.4.8 / versionCode 18 / com.litapp / arm64-v8a / APK SHA-256 20EA90547B2125197F027E6DB652C1A0ACC49CC0FC9EB9C4BBB800120277384F / signer 97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0 / packaged liblitapp_ffi.so 534AC4F90017966E16E998CC250CD1C43AF69B334223F7A917115D4F03C3B5E8`. Statuses: PASS, FAIL, OPEN, DEFERRED, WAIVED.

| Item | Status | Evidence and next action |
|---|---|---|
| Artifact identity, signer, aapt2 version/ABI, 16 KiB zipalign, apksigner, packaged JNI hash, checksums/mapping, prior APKs preserved | PASS (host) | `.cache/release/litapp-0.4.8-arm64-v8a-signed.apk`, 4,562,751 bytes, digest above; `litapp-0.4.8-checksums.txt`; 0.4.7 and earlier preserved. |
| Fresh host chain on exact source: Rust fmt/locked tests/Clippy; Gradle testDebugUnitTest, lintDebug, assembleDebug, lintVitalRelease, minifyReleaseWithR8, assembleRelease; XML totals | PASS (host) | `.cache/reader-run/go-host-final.log` and `go-cargo-test4.log`: Rust 104 passed, Clippy 0, fmt 0; JUnit 97 suites / 937 tests, 0 failures/errors/skips; lint 0 errors / 25 warnings / 28 hints; unsigned release 4,544,588 bytes. |
| Independent QA of final integrated diff | PASS WITH FIXES resolved (host) | QA found no Blocker; Majors (Listen regression tests, private titles, docs/evidence) closed in this candidate; minor fixes applied. Compose/AppState runtime tests remain T-06 dependent. |
| Install exact 0.4.8 in place on Poco `KRTCNJXCR4JZ55OV`, digest matched, data preserved, launch, Library/Reader preserved | PASS (device) | 2026-12-26 `adb install -r` Success; installed `base.apk` SHA-256 matched `20EA90547B2125197F027E6DB652C1A0ACC49CC0FC9EB9C4BBB800120277384F`; versionCode 18 / 0.4.8; firstInstallTime preserved (2026-12-20 16:26:18); Library In progress 9 / Saved offline 0 preserved; Reader opened. |
| Signed-in T-10/NA-09 and MX-01..04/RD-01 on 0.4.8: owner SessionOnly sign-in, Activity Current/Archive + Archive no false New, Favorites/Read Later/My Lists, search/sort/paging, early shortcut first-tap without Interrupted, Reader/Series return, sign-out preserving Library, re-login, cold guest, Back isolation, negative paths | PASS (partial device) | Owner entered credentials on phone: Signed in; Guest shell before sign-in; Home Favorites 5 / Read Later 18; Favorites shortcut opened Favorite Stories directly with loaded rows, no Interrupted/Retry (AC-03 fix); Activity Current and Archive loaded with no false New on Archive; sign-out returned guest, Library retained In progress 9; force-stop cold launch guest. Still OPEN: re-login, Read Later/My Lists open, list paging, Reader/Series return from member list, expiry/negative paths, RD-01/RD-02. |
| Single-page offline DL-02: approved eligible single-page save, force-stop/network-off reopen, full-text find/open, remove + index removal + metadata retained, forbidden/multi-page rejection, failure/denial guards | OPEN | Owner approved one public single-page work; not run in this short pass. Host negative tests pass; run exact 0.4.8 device flow. |
| Local Listen LS-12 on 0.4.8: consent/local-only, neutral preview, audible local Google narration on approved public single-page work, Pause/Resume/Stop, route/headphones-only, timers, focus, provider failure/exhaustion, service restart, no unauthorized online/external narrative, no private text leakage | PASS (partial device) / OPEN remaining | On 0.4.8 preserved story opened with Listen; reached `Listening · Playing` using Google `en-AU-language` local voice; Pause and Stop present; service absent after Stop. Audible exact-0.4.8 output was not re-confirmed by owner in this pass (0.4.7 audible narration was owner-confirmed). OPEN: audible reconfirm, consent/revocation on 0.4.8, route/headphones-only, timers, focus, provider failure/exhaustion, service restart, online/external (deferred/blocked). |
| Backup/restore QA-03 | WAIVED for this release check | Owner explicitly declined backup/restore testing; host metadata-only transactional/validation tests pass and no prose export. Not counted as device pass. |
| Visual/accessibility device comparisons | WAIVED | Existing owner handset waiver; host semantic/adaptive regressions preserved. |
| Reader timing QA-02 | WAIVED for this release check | Owner declined temporary settings/network and Reader timing; no performance percentage claimed. |
| Deferred: DL-01/T-05 authoritative page positions, multi-page DL-02, OF-02, online Google narration/positive online preview, external engines/positive previews, LS-03 and dependent failover | DEFERRED | Owner scope decision final; negative guards remain mandatory and host-tested; multi-page saves stay blocked/fail-closed. |
| MX-05 conditional reads | DEFERRED/BLOCKED | Missing first-party evidence for Following, Authors Activity Latest Works/News Updates, broader activity filters and self-profile; named website actions kept, no endpoints invented. |
| T-06/SI-08 runtime UI regression tooling | BLOCKED | Requires explicit dependency approval for Compose/Robolectric; pure helpers and production-boundary tests exist. |
| REL-01 distribution decision | OPEN (owner-only) | Requires applicable exact-0.4.8 device/live passes and explicit owner authorization; do not publish or upload. |

## Owner-approved first release scope

Require eligible single-page offline use and local Google story narration. Defer DL-01/T-05, multi-page DL-02, OF-02, online Google and external voice acceptance (including positive previews, LS-03 and dependent failover). Do not mark deferred work passed or require those providers. Online multi-page reading, blocked-download safety, preview isolation, consent and prevention of unauthorized routing still gate release. Earlier wider matrices are historical. Scope approval is not REL-01 authorization.

## Host and packaging

Run [Toolchain](TOOLCHAIN.md). Review production callers and negative tests, database migration/rollback, lint warnings, dependencies and licenses. Check clean build, application ID, version, signer match, ABI, native library digest, alignment and release shrinking. Preserve existing APKs and keys. Signing, installation and distribution require separate approvals.

## Device and live matrix

**0.4.2 handset gate (2026-12-25, Poco `KRTCNJXCR4JZ55OV`):** installed in place over 0.3.2 with installed digest matching candidate `E00CC373...D701`, versionCode 12 / versionName 0.4.2, `firstInstallTime` preserved. Observed: preserved Library and storage counts; reading estimates; Reader position `Page 1 of 6 · 2 loaded`; bookmark saved at paragraph 1; Find in story 50 matches with loaded-pages note; guest DEV-01 unsupported-audio message; guest Account app-session-only copy, no Remember, no Control Panel; Privacy metadata-only backup copy; Browse Retry recovered after initial network failure. **Owner approved the 0.4.2 `Tactile shelf, quiet page` design as the UI baseline** and waived rendered 392 x 816 dp light/dark comparison, expanded-width rail/landscape visual review, 200% font, TalkBack, rotation and reduced-motion device checks. **Still open:** signed-in login/Activity/Lists, backup/restore file picker, single-page offline save/reopen/search/removal, RD-01 scroll anchor and RD-02 failure/retry full reproductions, website-only action Back, account negative paths and Reader timing. **0.4.1 handset gate:** not run (Poco disconnected). **0.4.0 host gate:** passed host build/tests only; not installed. **0.3.2 handset history:** baseline 0.3.0 / versionCode 7 was confirmed and 0.3.2 / versionCode 9 was installed in place with approval; installed digest matched the candidate and `firstInstallTime` was preserved. Native membership acceptance (login, session-dependent member read, sign-out, re-login, cold-restart guest) passed on that exact artifact. The remaining matrix below stays OPEN and requires owner time/targets on the current candidate.


Use an approved handset and eligible real content. Stop on denial, rate limiting or challenge. Only the owner may complete manual verification. Do not induce challenges or modify the website. Mark unavailable cases open.

| Area | Required proof |
|---|---|
| Guest and discovery | Four tabs, categories/rankings, tag and author hubs, languages, both Search entries, blank-keyword author, filters, saved presets, exclusions, paging, empty/error distinction, valid and rejected shared links. Preserve results and scroll on Back. |
| Reading | Progressive open, missing pages, Find jump, Contents, resume across process death, rotation and large type, bookmarks, notes, comments, similar works, author, series, queue order and completion overrides. No duplicate in-flight reads or speculative fetch beyond one adjacent page. |
| Offline | Eligible single-page copy plus rejection of forbidden and unsupported multi-page saves. Test interruption, retry, cancel, changed revision, missing/conflicting page and failed refresh. Force-stop, disconnect, reopen and search full text. Remove and verify search removal plus retained Library metadata. Use host cases for faults that cannot safely be produced live. |
| Account | Guest, unreadable and saved states. Removal twice, removal failure, browser unavailable and Back. After verification test Activity Current/Archive, Lists search/sort/paging, Favorites, Read Later, source return, restricted access, expiry and switching accounts. No stale data or website mutation. |
| Visual/accessibility | Owner-waived device comparisons as stated above. Preserve existing semantic and adaptive host regressions. No visual pass inferred. |

### Membership acceptance

- **Host and runtime:** prove the real production wiring reaches Sign in. Test login rejection, missing or cross-attempt cookies, challenge/HTML, malformed, stale, expired and mismatched tokens, cancellation, account switch, unavailable network, section denial, logout races and legacy vault handling. Verify no password persistence, logging or replay. Separate runtime UI results from JVM checks.
- **B required:** owner manually signs in from cold Account. No browser CTA, no Remember. Demonstrate a session-dependent member read per [H-02](NATIVE-INTEGRATION-EVIDENCE.md). Check Current/Archive, story Lists, Reader return. Sign out, confirm private Back stack gone and Library intact, reopen, sign in again, force-stop while signed in and confirm guest on restart. Repeat offline logout.
- **A if included:** also test opt-in, encrypted restart, successful same-account live revalidation before member display, offline lock, revoked/expired token, opt-out and sign-out across restart. No password replay.
- **Proof:** record sanitized stage, outcome, build SHA-256 and mode only, not account details, credentials, cookies or private content. Repeat on exact signed candidate. Without observed login, member read, logout and re-login, hold the candidate. No guest substitute.

### Backup and signed upgrade

Use an approved test state and the Android file picker. No approved independent export-permission mechanism exists in this build, so story text must be excluded and exports metadata-only; verify that copy, exclusion counts, skipped-entry preview, cancellation, malformed input, confirmed replacement, kept local downloads and offline reopen. Compare positions, bookmarks, notes, list memberships and exclusions. Use a verified export before changing channels. No clearing storage or uninstall without explicit permission.

1. Verify package, channel and signer; capture only nonprivate metadata. Check Library, progress, notes, lists and preferences before installation.
2. Upgrade in place without clearing data. Verify stored stories, reopen offline and test pending transfer recovery where applicable. Verify export/import on the intended signed build before a signing-channel switch.
3. Stop on failed launch, signer mismatch or apparent data loss. Keep the existing data in place, report sanitized evidence and ask before changing recovery state. Don't repeatedly retry migrations or downgrade.

For a synthetic host rehearsal, run the core `upgrade_migration` test using [Toolchain](TOOLCHAIN.md). A host migration pass does not prove Android recovery.

### Reader performance

Use the prior full-fetch baseline (3A8401A9 prefix) and progressive candidate of the same build type. Record hashes. Pair the same phone, network, order and reading distance across at least nine uncached eligible works, including single, short and long multi-page stories. Never clear personal data. Measure tap to first required paragraph laid out, not network completion. Record page count, elapsed time, requests, failures and abandoned opens, not content or identifiers.

Report sample size, median, interquartile range, range and failures for each build. Target at least 50% lower median: (baseline minus candidate) / baseline. With fewer than three comparable successful pairs or missing approvals, leave the percentage unverified.

## Regression evidence for changed features

Before REL-01 report each applicable [story](BACKLOG.md) by build digest, environment, outcome and remaining gaps. Verify AC-01 expiry during a list request, AC-02 Archive → Home and AC-03 a shortcut tapped before the index arrives. Recheck the exact signed build after fixes. Preserve owner-only login, controlled backup restore and the no-private-captures rule.

For new features require focused automated tests plus applicable functional evidence: resume after layout change, return from Find, partial versus complete search, interrupted offline refresh, annotation migration without prose export, opt-out/reset of derived data and fallback estimates. Do not treat conditional NA-07 as required for SessionOnly. DL-01 is deferred. A false complete save still blocks release.

## Follow-up MX/LEAN/FAST acceptance (0.4.7 historical; superseded by 0.4.9)

- MX-01..04: host implemented and independently reviewed after fixing shortcut dead-tap and session-state findings. Historical 0.4.7 partial device checks observed owner SessionOnly sign-in, Activity Current/Archive rows, Favorites 5 / Read Later 18, shortcut interruption defect (fixed in 0.4.8), Retry, page sort/filter, Back and sign-out preserving Library; preserved Library/Reader and guest Account shell also observed. Historical 0.4.8/0.4.7 results do not transfer to 0.4.9; see the 0.4.9 checklist above.
- MX-05: Blocked on missing first-party evidence for Following endpoint/paging/error contract, Authors Activity Latest Works/News Updates feed contract (news 405), broader activity filter endpoints and self-profile read contract; named website actions kept.
- LEAN-01: single `LiveUserList.toRawMemberList`; one destination grouping/handoff label policy; host tests updated. LEAN-02: safe dead paths removed; `findSearchShiftsReadingAnchor` and `ReadingResumePolicy`/`buildReadingResumeModel` remain pending deletion approval/wiring (proven dead production paths, tests retained).
- FAST-01: measured on final code: full forced median 43.18s (96 suites/930 tests) vs representative narrow 43.25s (11 suites/169 tests, 81.8% fewer cases; 80.6% fewer than baseline 872, at most 174 target); no real wall-time improvement due Gradle overhead. Earlier baseline: 23.04s/872 vs 19.62s/138.
- FAST-02: merged 18 equivalent cases in batches B1/B3/B4/B5/B6/B7 with assertions retained; no skips, loops or CI weakening; full release gate remains mandatory.

## Listen acceptance (0.4.7 historical; superseded by 0.4.9)

Historical 0.4.7 / 17: local-only settings seen; owner later confirmed audible local Google narration, Pause/Resume/Stop and service stop on 0.4.7. Exact-0.4.9 local narration/listening checks are recorded in the 0.4.9 checklist; unsafe-to-induce lifecycle checks remain OPEN. Use neutral material unless the owner separately approves specific local story testing. Record outcomes only, never private captures, audio, identifiers or text.

| Check | Required evidence |
|---|---|
| Consent and discovery | First use decline, local-only, local grant, revoke, provider change. Confirm no text before consent. Test absent Google, missing voice data, unsupported locale, removed engine and unexpectedly substituted default. No unapproved recipient. |
| Real routing | Confirm audible Reader narration with a downloaded local Google voice and permission. Verify selected route and progress, reject wrong/default changes, saved online preferences and external substitution. Never send story text to deferred routes. No live external engine required. |
| Resilience | Simulate init failure, timeout, local voice loss mid-sentence, failed speak call, late callbacks and all choices exhausted. Check bounded retries, no overlap, no switching on focus loss, no skipped text, no unapproved online fallback. With network disabled and approval, test a ready local voice on a complete eligible local copy. |
| Continuity | Test long Unicode passages, ranges present/absent, reading → listening → reading, manual scroll, jumps, page breaks, partial coverage, cancellation, timer, changed revision and restart. No invented completion or background fetch. |
| Media and privacy | Verify focus denied, phone interruption, screen lock, headset controls, wired/Bluetooth loss, speaker protection, generic lock-screen metadata, explicit stop, process death and no autoplay. Check released player/service and no private text in stored or exported data. |
| Cost and release | No cloud key, billing, voice assets or unapproved dependencies. Record same-source compressed APK delta, cold/warm start and observed playback gaps for the eligible local route with neutral material. Compare to LS-11 target; report limitations. Separate JVM, device, live and external-provider evidence. |
