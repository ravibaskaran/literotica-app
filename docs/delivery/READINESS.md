# Release checks

**NO-GO for distribution.** Signed 0.4.7 / 17 is a host-built, independently reviewed testing candidate; installed in place on Poco `KRTCNJXCR4JZ55OV` with matching digest and preserved data, but device/live acceptance remains partial and OPEN. Latest complete prior evidence is 0.4.5 / 15. See [Progress](PROGRESS.md) for hashes, [Tickets](TICKETS-0.4.4.md) for pending blocked/device items and [Backlog](BACKLOG.md) for open gates. The handset waiver below overrides generic checklist references including rotation, large type, TalkBack, motion and rendered comparisons. Do not reopen or count them as passed.

## Host and packaging

Run [Toolchain](TOOLCHAIN.md). Review production callers and negative tests, database migration/rollback, lint warnings, dependencies and licenses. Check clean build, application ID, version, signer match, ABI, native library digest, alignment and release shrinking. Preserve existing APKs and keys. Signing, installation and distribution require separate approvals.

## Device and live matrix

**0.4.2 handset gate (2026-12-25, Poco `KRTCNJXCR4JZ55OV`):** installed in place over 0.3.2 with installed digest matching candidate `E00CC373...D701`, versionCode 12 / versionName 0.4.2, `firstInstallTime` preserved. Observed: preserved Library and storage counts; reading estimates; Reader position `Page 1 of 6 · 2 loaded`; bookmark saved at paragraph 1; Find in story 50 matches with loaded-pages note; guest DEV-01 unsupported-audio message; guest Account app-session-only copy, no Remember, no Control Panel; Privacy metadata-only backup copy; Browse Retry recovered after initial network failure. **Owner approved the 0.4.2 `Tactile shelf, quiet page` design as the UI baseline** and waived rendered 392 x 816 dp light/dark comparison, expanded-width rail/landscape visual review, 200% font, TalkBack, rotation and reduced-motion device checks. **Still open:** signed-in login/Activity/Lists, backup/restore file picker, single-page offline save/reopen/search/removal, RD-01 scroll anchor and RD-02 failure/retry full reproductions, website-only action Back, account negative paths and Reader timing. **0.4.1 handset gate:** not run (Poco disconnected). **0.4.0 host gate:** passed host build/tests only; not installed. **0.3.2 handset history:** baseline 0.3.0 / versionCode 7 was confirmed and 0.3.2 / versionCode 9 was installed in place with approval; installed digest matched the candidate and `firstInstallTime` was preserved. Native membership acceptance (login, session-dependent member read, sign-out, re-login, cold-restart guest) passed on that exact artifact. The remaining matrix below stays OPEN and requires owner time/targets on the current candidate.


Use an approved handset and eligible real content. Stop on denial, rate limiting or challenge. Only the owner may complete manual verification. Do not induce challenges or modify the website. Mark unavailable cases open.

| Area | Required proof |
|---|---|
| Guest and discovery | Four tabs, categories/rankings, tag and author hubs, languages, both Search entries, blank-keyword author, filters, saved presets, exclusions, paging, empty/error distinction, valid and rejected shared links. Preserve results and scroll on Back. |
| Reading | Progressive open, missing pages, Find jump, Contents, resume across process death, rotation and large type, bookmarks, notes, comments, similar works, author, series, queue order and completion overrides. No duplicate in-flight reads or speculative fetch beyond one adjacent page. |
| Offline | Eligible single and multi-page copies plus forbidden work. Test interruption, retry, cancel, changed revision, missing/conflicting page and failed refresh. Force-stop, disconnect, reopen and search full text. Remove and verify search removal plus retained Library metadata. Use host cases for faults that cannot safely be produced live. |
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

For new features require focused automated tests plus applicable functional evidence: resume after layout change, return from Find, partial versus complete search, interrupted offline refresh, annotation migration without prose export, opt-out/reset of derived data and fallback estimates. Do not treat conditional NA-07 as required for SessionOnly. DL-01 remains a distribution blocker under current scope.

## Follow-up MX/LEAN/FAST acceptance (0.4.7 host candidate; device/live OPEN)

- MX-01..04: host implemented and independently reviewed after fixing shortcut dead-tap and session-state findings; 0.4.7 device checks remain OPEN except preserved Library/Reader and guest Account shell. MX-01 sign-in clear/pending-route discard, MX-02 per-archive/parent anchors with session-scoped plain remember, MX-03 native-first tabs and website-tools grouping/destination labels, MX-04 local list filter/dedupe/states. Device checks remain OPEN; 0.4.7 device pass confirmed preserved Library/Reader and guest Account shell only.
- MX-05: Blocked on missing first-party evidence for Following endpoint/paging/error contract, Authors Activity Latest Works/News Updates feed contract (news 405), broader activity filter endpoints and self-profile read contract; named website actions kept.
- LEAN-01: single `LiveUserList.toRawMemberList`; one destination grouping/handoff label policy; host tests updated. LEAN-02: safe dead paths removed; `findSearchShiftsReadingAnchor` and `ReadingResumePolicy`/`buildReadingResumeModel` remain pending deletion approval/wiring (proven dead production paths, tests retained).
- FAST-01: measured on final code: full forced median 43.18s (96 suites/930 tests) vs representative narrow 43.25s (11 suites/169 tests, 81.8% fewer cases; 80.6% fewer than baseline 872, at most 174 target); no real wall-time improvement due Gradle overhead. Earlier baseline: 23.04s/872 vs 19.62s/138.
- FAST-02: merged 18 equivalent cases in batches B1/B3/B4/B5/B6/B7 with assertions retained; no skips, loops or CI weakening; full release gate remains mandatory.

## Listen acceptance (0.4.7 host candidate; device/live OPEN)

All LS checks remain OPEN for complete acceptance. 0.4.7 / 17 is host-built, independently reviewed after fixing 0.4.5/0.4.6 audit findings, and has 96 suites / 930 JVM tests with production-controller fakes. 0.4.7 was installed in place on Poco `KRTCNJXCR4JZ55OV` on 2026-12-26 with matching digests and preserved Library; exact 0.4.7 partial device evidence: Library In progress 9 preserved, Reader opened preserved story, Listening settings local-only On / online preview off / what-will-play local Google en-AU-language, neutral local preview tapped without crash (not audibly verified), guest Account app-session-only/no Remember/no Control Panel, cold launch guest. 0.4.7 signed-in MX/Activity/Lists was not performed; prior 0.4.5 device evidence remains local-only Google narration/playback/service. For 0.4.7, open items include full Listen/route/focus/timer/lock-screen/provider/lifecycle checks, source-policy/local Google narration, neutral online preview, non-default engine neutral-preview-only/provider constraint behavior, external engines, network-loss failover, audio routes/headphones-only, lock screen/headset, timers, focus, service failure/notification-disabled, service-gone resume restart, consent retry, provider exhaustion and full LS-12 matrix. Owner approved neutral material only; online/external narrative remains blocked without source permission evidence. Respect existing waivers. Use neutral text for engine, privacy and route tests. No recorded audio, story text, private captures, notification details or identity in evidence.

| Check | Required evidence |
|---|---|
| Consent and discovery | First use decline, local-only, grant, revoke, provider change. Confirm no text before consent. Test absent Google, no network voice, missing voice data, unsupported locale, removed engine and unexpectedly substituted default. No unapproved recipient. |
| Real routing | On a capable device select a Google network-required voice online. Separately prove Google local and at least two user-approved external engine choices, including reordered priority, disabled entry and missing provider. Record capability and selected route, not proof of server execution. Missing engines remain unverified; no automatic installation. |
| Resilience | Simulate init failure, timeout, network loss mid-sentence, failed speak call, late callbacks and all choices exhausted. Check bounded retries, no overlap, no switching on focus loss, no skipped text, no unapproved online fallback. With network disabled and approval, test a ready local voice on a complete eligible local copy. |
| Continuity | Test long Unicode passages, ranges present/absent, reading → listening → reading, manual scroll, jumps, page breaks, partial coverage, cancellation, timer, changed revision and restart. No invented completion or background fetch. |
| Media and privacy | Verify focus denied, phone interruption, screen lock, headset controls, wired/Bluetooth loss, speaker protection, generic lock-screen metadata, explicit stop, process death and no autoplay. Check released player/service and no private text in stored or exported data. |
| Cost and release | No cloud key, billing, voice assets or unapproved dependencies. Record same-source compressed APK delta, cold/warm start and observed playback gaps per engine with neutral material. Compare to LS-11 target; report limitations. Separate JVM, device, live and external-provider evidence. |
