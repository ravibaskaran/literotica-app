# Release checks

**NO-GO until all required journeys pass on the intended signed artifact.** Current signed host candidate: 0.3.1 / versionCode 8 (`.cache/release/litapp-0.3.1-arm64-v8a-signed.apk`); native authentication remains unreachable (neither A nor B) and no 0.3.1 device/live pass is recorded. The handset disconnected from ADB before installation, so the 0.3.1 device matrix is OPEN; 0.3.0 device observations are context only. [Progress](PROGRESS.md) records host evidence. [Backlog](BACKLOG.md) tracks outstanding work. Separate host, device and real-site results. Neither a fixture, a browser session nor an older build proves a live pass.

## Host and packaging

Run [Toolchain](TOOLCHAIN.md). Review production callers and negative tests, database migration/rollback, lint warnings, dependencies and licenses. Check clean build, application ID, version, signer match, ABI, native library digest, alignment and release shrinking. Preserve existing APKs and keys. Signing, installation and distribution require separate approvals.

## Device and live matrix

**0.3.1 handset gate:** install `.cache/release/litapp-0.3.1-arm64-v8a-signed.apk` in place over 0.3.0 with the same signer, verify the installed SHA-256, then rerun the affected Search (author-only/audio-filtered), Find/Bookmark, backup preview/restore and download checks plus the full matrix. The phone was disconnected during this run; no 0.3.1 device result may be inferred from host tests or the earlier 0.3.0 run.

Use an approved handset and eligible real content. Stop on denial, rate limiting or challenge. Only the owner may complete manual verification. Do not induce challenges or modify the website. Mark unavailable cases open.

| Area | Required proof |
|---|---|
| Guest and discovery | Four tabs, categories/rankings, tag and author hubs, languages, both Search entries, blank-keyword author, filters, saved presets, exclusions, paging, empty/error distinction, valid and rejected shared links. Preserve results and scroll on Back. |
| Reading | Progressive open, missing pages, Find jump, Contents, resume across process death, rotation and large type, bookmarks, notes, comments, similar works, author, series, queue order and completion overrides. No duplicate in-flight reads or speculative fetch beyond one adjacent page. |
| Offline | Eligible single and multi-page copies plus forbidden work. Test interruption, retry, cancel, changed revision, missing/conflicting page and failed refresh. Force-stop, disconnect, reopen and search full text. Remove and verify search removal plus retained Library metadata. Use host cases for faults that cannot safely be produced live. |
| Account | Guest, unreadable and saved states. Removal twice, removal failure, browser unavailable and Back. After verification test Activity Current/Archive, Lists search/sort/paging, Favorites, Read Later, source return, restricted access, expiry and switching accounts. No stale data or website mutation. |
| Accessibility | Inspect [paired references](../design/UI-BASELINE.md) at 392 x 816 dp in light/dark. Include Browse, Search, Details, Reader, Library, lists, Offline, Privacy and Account. Check TalkBack labels and announcements, touch targets, keyboard, 200% font, landscape, rotation and settings restoration. |

### Membership acceptance

Host: exercise production orchestration and UI boundaries, including denied, offline, cancellation, mismatch, delayed account switch, failed write/clear and challenge return. No real credentials or private fixtures. Device: inspect paired light/dark references, accessibility, rotation and process restart. Live: owner manually signs in on an approved build, sees confirmed member home, opens permitted content and signs out. Verify local Library preservation and no private history in Back or logs.

- **A:** opt in, force-stop, reopen without entering a password, verify a live member read. Then sign out, force-stop again and confirm guest state. Check opt-out and expiry separately.
- **B:** no remember option. Sign in, rotate, read, sign out, re-login, force-stop while signed in, confirm guest state and no saved B credential. No password replay. Record B separately, leaving NA-07 and NA-09 open.
- **Neither:** no credentials collected. Complete independent hardening only. Report one missing-evidence request, not another release candidate.

### Backup and signed upgrade

Use an approved test state and the Android file picker. In 0.3.1 no approved independent export-permission mechanism exists, so story text must be excluded and exports metadata-only; verify that copy, exclusion counts, cancellation, malformed input, confirmed replacement, kept local downloads and offline reopen. Compare positions, bookmarks, notes, list memberships and exclusions. Use a verified export before changing channels. No clearing storage or uninstall without explicit permission.

1. Verify package, channel and signer; capture only nonprivate metadata. Check Library, progress, notes, lists and preferences before installation.
2. Upgrade in place without clearing data. Verify stored stories, reopen offline and test pending transfer recovery where applicable. Verify export/import on the intended signed build before a signing-channel switch.
3. Stop on failed launch, signer mismatch or apparent data loss. Keep the existing data in place, report sanitized evidence and ask before changing recovery state. Don't repeatedly retry migrations or downgrade.

For a synthetic host rehearsal, run the core `upgrade_migration` test using [Toolchain](TOOLCHAIN.md). A host migration pass does not prove Android recovery.

### Reader performance

Use the prior full-fetch baseline (3A8401A9 prefix) and progressive candidate of the same build type. Record hashes. Pair the same phone, network, order and reading distance across at least nine uncached eligible works, including single, short and long multi-page stories. Never clear personal data. Measure tap to first required paragraph laid out, not network completion. Record page count, elapsed time, requests, failures and abandoned opens, not content or identifiers.

Report sample size, median, interquartile range, range and failures for each build. Target at least 50% lower median: (baseline minus candidate) / baseline. With fewer than three comparable successful pairs or missing approvals, leave the percentage unverified.
