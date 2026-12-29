# Verification record · 0.4.23

Evidence below belongs to the [candidate and digest in Readiness](READINESS.md). This page records observations, not release permission.

## Host

- Locked offline build: Rust formatting and Clippy clean, 119 Rust tests passed. Android: 115 JVM suites, 987 tests, no failures, errors or skips. Lint: 0 errors, 58 findings (count recorded from the host run; the lint report was cleaned and is coordinator-attested). Debug, release lint, R8 and release assembly succeeded. Tooling self-test: 28 checks passed.
- Independent rerun recorded (attested; no separate rerun log was retained; local JUnit XML corroborates 115 suites / 987 tests): Rust formatting, Clippy with warnings denied, 119 Rust tests and 987 JVM tests passed. The JVM suite groups related cases.
- APK signature, expected signer, package, ABI, 16 KiB alignment, six-file checksum set and mapping identifier in DEX independently rechecked and match. Source freeze to reviewed GitHub tip differs only in documentation. Release preflight recorded matching freshly built, staged and packaged native bytes.
- Independent test-coverage review (`f8c3907..af9e9f6`): consolidation preserved critical behavior in authentication proof/sign-out failure, download integrity, Reader ownership/reflow, interrupted New Stories retry and Listen consent. Removed scenarios trace to current production-seam assertions; no missing critical coverage found. One non-critical assertion (Paused-state field preservation across stop reasons) is no longer explicit, while production uses `state.copy`.
- Independent SaveDestination review: confirmed edge-case risks only - stale membership snapshot can remain actionable during a list-state reload, post-mutation read-back failure is reported as an update failure, and a saved-toggle partial failure can flip the wrong way on retry. List add/remove operations are idempotent, `busyKey` blocks duplicate submissions, and no wrong list mutation was confirmed in normal flow. Owner accepted as non-blocking follow-up for a future patch; no code changed for 0.4.23.
- Independent final QA reviewer: concurred on 2026-12-29 that REL-01 may be recorded for this exact digest once the owner dispositions and REL-01 wording are recorded; artifact, source, logs, installed-digest harness record and gate wording verified read-only.
- Local records: `.cache/reader-run/evidence/ui-audit-0.4.23-host.log`, `.cache/reader-run/evidence/preflight-0.4.23.log` and `.cache/release/litapp-0.4.23-checksums.txt`. These are not repository assets.

## Device

Poco X6 Pro, Android 16. In-place installation preserved the recorded first-install time and existing Library. Read-only recheck before and after acceptance (coordinator-observed; harness JSON records the installed digest) confirmed version code 33, version name 0.4.23, signed artifact digest `8C900984…D71AB7` equal to pulled base APK, first-install time `2026-12-20 16:26:18`, and app data preserved. The guest and member preflights in `.cache/qa/status-guest-device.json` and `.cache/qa/status-resume-signed-in.json` verify package and process state, **not** screen interactions.

**Operator-observed guest smoke:** normal Browse opened the illustrated lead, info panel, modes and hubs. Reader opened, appearance and action menus worked, and Find returned matches. Listening settings discovered voices. Library, local tools, Privacy, guest Account, Authors, Search, saved-search and create-list dialogs opened. The Library survived a guest cold start. Dialog display does not verify submission.

## Live member session

**Operator-observed journeys on exact 0.4.23 (sanitized):** the owner entered credentials directly on the phone and the active session was preserved throughout; no force-stop, reinstall, logout, account switch, data clear, network/system settings change, website write or challenge automation occurred.

- **Member collections:** Read Later opened natively; search and clear executed; inline Story info expanded without navigation; Reader opened and Back restored the same list and expanded panel; no browser launch. Paging was not available for that one-page list and only the Date added sort option was observed. A native custom list opened, searched, cleared and paged Page 1 ↔ Page 2 with Previous/Next, with no browser launch. Favorite Stories sort (Date added ↔ Title A-Z) reordered rows.
- **Local data:** an owner-approved temporary local list was created, renamed, used to verify SaveDestination membership add/remove/reopen persistence and normal rapid-double-tap behavior, then deleted; existing local data stayed intact. History clear dialog Cancel closed the dialog and preserved history; destructive Clear was not tapped. No stale toggle or wrong mutation was observed during the normal checks; host-only edge-case risks are recorded above.
- **LS-12 local narration:** on an approved public Library story, default system Google engine with installed local en-AU voice reached `Playing on this device`, `Paused`, `Playing`; owner confirmed audible Play, Pause silence and Resume. Stop removed the player, `ListenPlaybackService` was absent, app process stayed alive and owner confirmed silence. No audio, notifications, story text or account data captured; no online/external consent granted. Owner skipped the residual lifecycle checks and explicitly accepted that unverified residual risk on 2026-12-29.
- **Reader reflow and position:** scrolled to a mid-story passage, changed Aa text size (21 → 24 sp) with anchor and progress unchanged; changed line spacing without movement (1.5× → 1.7×) with anchor unchanged; immediate Back and reopen restored the same passage; prior appearance (21 sp, 1.5×, Match app) restored. Page theme remained unchanged.
- **DL-02 offline:** bounded public catalogue recheck on the exact digest checked several public single-page candidates; all showed "Downloads are off for this story". No eligible single-page `allow_download` work was found; no download was attempted and no disconnected pass is claimed. Owner explicitly accepted the unverified gap on 2026-12-29; gate remains BLOCKED.
- **Not observed / owner disposition:** interrupted Retry/manual verification, full challenge round trip, signed-in process death/account switch, remaining Listen lifecycle cases (background, timer, route, interruption) and destructive Clear/restore/error paths remain unobserved; owner explicitly accepted these and the SaveDestination follow-up as recorded residual risks on 2026-12-29. Existing waivers/deferrals remain unchanged. No private titles, identifiers, counts, tokens, story text or captures are recorded.

## Cleanup

- Removed 13 verified disposable scratch directories (finished QA self-test temp runs and old unreferenced/native audit and 0.4.9 staging build targets): **1,144,597,218 bytes** reclaimed.
- Skipped active `.cache/tmp` (in use by Gradle/Kotlin daemons), UI/browser-data directories, old device APK evidence, zero-byte expected output directories, caches, all nine `.cache/release` six-file sets, signing material, JNI library, evidence, ledgers, recovery bundles, user files and `.codex-attachments`.

See [remaining checks](READINESS.md#acceptance-gates-on-this-digest).
