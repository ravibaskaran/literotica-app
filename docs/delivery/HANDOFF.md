# Handoff: LitApp 0.4.1

Work in `E:\tmp\literotica-app` on `main`. Read `AGENTS.md` and its required files, [Progress](PROGRESS.md), [Readiness](READINESS.md), [Backlog](BACKLOG.md), [Implementation plan](IMPLEMENTATION-PLAN.md), [Native authentication evidence](NATIVE-INTEGRATION-EVIDENCE.md), [Toolchain](TOOLCHAIN.md), [UI-AUDIT-0.4.0.md](../design/UI-AUDIT-0.4.0.md), [UI-PROPOSAL-0.4.0.md](../design/UI-PROPOSAL-0.4.0.md), [ACCOUNT-COVERAGE.md](../design/ACCOUNT-COVERAGE.md) and [UI-BASELINE.md](../design/UI-BASELINE.md).

## Current state

- Source commit: `a95d660a13cb27b6876be75d83499152e869480b` (`feat(0.4.1): implement tactile shelf UI system and AUTH-01 lifecycle fixes`), tree-identical to local pre-sync `104a28efd284a06c34e958d8ecb6389fb2981c0b` (preserved with the pre-sync docs commit `f14857b8efd3be49a5cf95fa76d501f9e50ad5dd` on backup branch `backup/pre-sync-0.4.1-f14857b`); followed by the 0.4.1 documentation commit on `main` / `origin/main` (previous docs sync `529b97af7fb99d55de70c5d2ca1b548dd01ee922`).
- Signed testing candidate: `.cache/release/litapp-0.4.1-arm64-v8a-signed.apk` (copy `.cache/release/litapp-arm64-v8a-signed.apk`), 4,304,703 bytes, SHA-256 `DD7BE4F29FECD1FAA4AA04DD4CAD400F2C5E772DF03663866BAAD5CEB3F81050`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, versionCode 11 / versionName 0.4.1, package `com.litapp`, arm64-v8a, non-debuggable, 16 KiB zipaligned, apksigner v2/v3 verified. Packaged `liblitapp_ffi.so` 2,269,080 bytes, SHA-256 `2570512D305DC3EC674F0019E7C9DD08CEDF2A80F040DF78F0044B78BD081BDC`.
- Host evidence: Rust fmt exit 0; `cargo test --workspace --locked --offline` 97 passed; Clippy `-D warnings` exit 0, 0 warnings; native rebuild 3 LOAD segments at `0x4000`, JNI export verified; offline Gradle full chain BUILD SUCCESSFUL in 6m 47s; JUnit 74 suites / 662 tests, 0 failures/errors/skipped; lint 0 errors / 21 warnings / 34 hints; unsigned release APK 4,286,036 bytes. R8 mapping and checksums at `.cache/release/litapp-0.4.1-*`; checksums generated from the final signed APK.
- Prior candidates preserved untouched: 0.4.0 (`B020E80A...`), 0.3.2 (`2B1EF25E...`), 0.3.1 (`ABD1E3DA...`), 0.3.0 (`BD4E9D5B...`), 0.2.4, 0.2.3 and the Phase 4 baseline.

## What changed in 0.4.1

- "Tactile shelf, quiet page" implementation: `AppType` editorial roles; Account destination tones; unified `TagChip` family (Navigation / Selectable / Removable / Static); shared `SectionHeading`, `FieldLabel`, `AppButton`, `SourceBadge`, `AppStateBlock`; decorative uppercase `SectionKicker` eyebrows retired; consistent typography/controls across Browse, Tags, Search, Details, Reader, Library, Offline, Privacy, Device Lists and Settings.
- Signed-in Account dashboard: compact 2x2 colourful destination chicklets (Favorites terracotta, Read Later pine, Activity slate, My Lists plum), Continue reading, Latest activity preview, grouped Website tools, visible Sign out and session-only badge; no generic Control Panel button.
- AUTH-01A..F: password visibility lifecycle and `toString` redaction; `MemberCollectionLoadState` with Interrupted/Failed/Restricted/Challenge states; `state.memberSection` authoritative; in-session query draft preserved only until context/query changes; independent Activity/Lists loaders; logout/account-clear isolation. Tag-search Details Back restoration.
- PERF-01/UI-09: bounded cover-parameter LRU cache; lazy Advanced Search category rows (single column at >=150% font); reduced-motion gate via `rememberMotionEnabled()`; external Browser CTA removed from `CloudflareVerifyScreen`; `MemberHubModel`/`MemberCapability` retained as pure tested policy models.
- Independent QA returned PASS WITH FIXES with no P0/P1 twice; accepted P2 fixes were applied. Residual minor notes: deeper Details stack history after tag-search return, restricted-list transient copy, restore copy split across policy/dialog.

## Non-negotiable rules

- Preserve H-02 v2 SessionOnly (B): no password storage or replay, no Remember option in B, no arbitrary JWT/claim verification, no browser cookie import, no invented endpoints, no scraping, no automated anti-bot solving, no fake login or test bypass in release.
- Do not weaken download page-position integrity, backup export permissions, vault durability, account isolation or data preservation to make tests pass.
- Multi-page downloads (DL-01) remain fail-closed until authoritative returned-position evidence exists. Backup story-text export remains metadata-only until an approved independent permission mechanism exists.
- Zero new Gradle or Cargo dependencies without owner approval. Never modify `AGENTS.md`, signing credentials/keystore, `.codex-attachments/` or prior signed APKs. Do not publish a GitHub Release or upload APKs.
- Keep project scratch/evidence under `.cache/0.4.1-run/` (or the next ignored run directory); never capture private account data, credentials, cookies, tokens, reading history or private XML.
- Device serial `KRTCNJXCR4JZ55OV` only, one writer; owner enters credentials on the phone; ask before installs, setting changes, clearing data or destructive restores; never use destructive broad git commands or force-push.

## Next steps

1. Sync check: verify local `main` equals `origin/main` and remote refs after the docs push; inspect `git status` (leave `.codex-attachments/` untouched).
2. Owner design sign-off: review the 0.4.1 implementation (light/dark, 392 x 816 dp) against `.cache/0.4.0-run/design/proposal-{light,dark}.png`; promote to `docs/design/UI-BASELINE.md` only after explicit approval. Decide whether to implement the deferred expanded-width navigation rail at >=600dp.
3. When the Poco is connected and approved: install the exact 0.4.1 candidate in place, verify installed digest/signer/version, and run the remaining [Readiness](READINESS.md) matrix, especially: signed-in Account dashboard chicklets/TalkBack, collections and Activity, rotation, sign-out/offline logout/re-login, 200% font, landscape, reduced motion, 392 x 816 dp light/dark reference comparison, backup/restore file picker, single-page offline save/reopen/search/removal, RD-01/RD-02 device reproductions and Reader timing. Owner enters credentials on the phone only; restore temporary settings in a finally path.
4. Reconcile device/live evidence separately in [Progress](PROGRESS.md) and [Readiness](READINESS.md); keep DL-01 Blocked, backup metadata-only, and REL-01 not granted until all gates pass.
5. Independent device/runtime QA remains needed for Compose/AppState boundaries (no Compose UI test dependency in this build); do not claim a visual or accessibility pass from source or mockups.
