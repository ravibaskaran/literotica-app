# Release checks

**NO-GO for distribution until all required journeys pass on the intended signed artifact.** Current signed testing candidate: 0.4.2 / versionCode 12 (`.cache/release/litapp-0.4.2-arm64-v8a-signed.apk`, 4,321,087 bytes, SHA-256 `E00CC37362073C09AE58B0C2CE7D7D64E9287F1AC982B412ACBA734BE270D701`, signer `97890d7f...a94eaa0`). It was host built and verified only; it was **not installed or exercised on the Poco** during the 0.4.2 pass (the handset was not connected). Latest device/live evidence remains 0.3.2 / versionCode 9 on the exact signed artifact: H-02 v2 SessionOnly (B) native login, Current/Archive Activity read, Favorite Stories list search/sort and Reader return, sign-out, re-login and cold-restart guest; guest DEV-01 search result messaging was also observed. Persistent (A) is not included. The owner approved the 0.4.2 UI baseline and waived rendered visual comparison, rail/landscape visual review, 200% font, TalkBack, rotation and reduced-motion device checks on 2026-12-25. Remaining functional matrix (signed-in login/Activity/Lists, backup/restore file picker, offline save/search/removal, RD-01/RD-02 full reproductions, website Back, account negative paths, timings) and REL-01 remain OPEN; record them on the exact candidate before any distribution decision. [Progress](PROGRESS.md) records evidence. [Backlog](BACKLOG.md) tracks outstanding work. Separate host, device, visual and live results. Neither a fixture, a browser session nor an older build proves a live pass.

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
| Accessibility | Inspect [paired references](../design/UI-BASELINE.md) at 392 x 816 dp in light/dark. Include Browse, Search, Details, Reader, Library, lists, Offline, Privacy and Account. Check TalkBack labels and announcements, touch targets, keyboard, 200% font, landscape, rotation and settings restoration. |

### Membership acceptance

- **Host and runtime:** prove the real production wiring reaches Sign in. Test login rejection, missing or cross-attempt cookies, challenge/HTML, malformed, stale, expired and mismatched tokens, cancellation, account switch, unavailable network, section denial, logout races and legacy vault handling. Verify no password persistence, logging or replay. Separate runtime UI results from JVM checks.
- **B required:** owner manually signs in from cold Account. No browser CTA, no Remember. Demonstrate a session-dependent member read per [H-02](NATIVE-INTEGRATION-EVIDENCE.md). Check Current/Archive, story Lists, Reader return and rotation. Sign out, confirm private Back stack gone and Library intact, reopen, sign in again, force-stop while signed in and confirm guest on restart. Repeat offline logout.
- **A if included:** also test opt-in, encrypted restart, successful same-account live revalidation before member display, offline lock, revoked/expired token, opt-out and sign-out across restart. No password replay.
- **Proof:** record sanitized stage, outcome, build SHA-256 and mode only, not account details, credentials, cookies or private content. Repeat on exact signed candidate. Without observed login, member read, logout and re-login, hold 0.3.2. No guest substitute.

### Backup and signed upgrade

Use an approved test state and the Android file picker. No approved independent export-permission mechanism exists in this build, so story text must be excluded and exports metadata-only; verify that copy, exclusion counts, skipped-entry preview, cancellation, malformed input, confirmed replacement, kept local downloads and offline reopen. Compare positions, bookmarks, notes, list memberships and exclusions. Use a verified export before changing channels. No clearing storage or uninstall without explicit permission.

1. Verify package, channel and signer; capture only nonprivate metadata. Check Library, progress, notes, lists and preferences before installation.
2. Upgrade in place without clearing data. Verify stored stories, reopen offline and test pending transfer recovery where applicable. Verify export/import on the intended signed build before a signing-channel switch.
3. Stop on failed launch, signer mismatch or apparent data loss. Keep the existing data in place, report sanitized evidence and ask before changing recovery state. Don't repeatedly retry migrations or downgrade.

For a synthetic host rehearsal, run the core `upgrade_migration` test using [Toolchain](TOOLCHAIN.md). A host migration pass does not prove Android recovery.

### Reader performance

Use the prior full-fetch baseline (3A8401A9 prefix) and progressive candidate of the same build type. Record hashes. Pair the same phone, network, order and reading distance across at least nine uncached eligible works, including single, short and long multi-page stories. Never clear personal data. Measure tap to first required paragraph laid out, not network completion. Record page count, elapsed time, requests, failures and abandoned opens, not content or identifiers.

Report sample size, median, interquartile range, range and failures for each build. Target at least 50% lower median: (baseline minus candidate) / baseline. With fewer than three comparable successful pairs or missing approvals, leave the percentage unverified.
