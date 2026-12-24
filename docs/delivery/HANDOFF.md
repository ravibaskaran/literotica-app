# Handoff: LitApp 0.4.2

Work in `E:\tmp\literotica-app` on `main`. Read `AGENTS.md` and its required files, [Progress](PROGRESS.md), [Readiness](READINESS.md), [Backlog](BACKLOG.md), [Implementation plan](IMPLEMENTATION-PLAN.md), [Native authentication evidence](NATIVE-INTEGRATION-EVIDENCE.md), [Toolchain](TOOLCHAIN.md), [UI-AUDIT-0.4.0.md](../design/UI-AUDIT-0.4.0.md), [UI-PROPOSAL-0.4.0.md](../design/UI-PROPOSAL-0.4.0.md), [ACCOUNT-COVERAGE.md](../design/ACCOUNT-COVERAGE.md) and [UI-BASELINE.md](../design/UI-BASELINE.md).

## Current state

- Source commits: `9c8166d323ec941576faa687bff16bde95d73f64` (`feat(0.4.2): add adaptive rail, restore details history and clean dead code`) and `56d7f2daf4e3eca7d9338a8d8cb3423d5760feae` (`fix(0.4.2): make adaptive rail scrollable and gate restricted retry`); followed by the 0.4.2 documentation commit `3e28d57ece283a5371ea8712dcf612156ec1dedd` on local `main`.
- GitHub sync: the GitHub Git Data API synced these commits as `afd3645026b919c7cdd0565f1f3f5e4bbba3f855` (tree-identical to `3e28d57ece283a5371ea8712dcf612156ec1dedd`; pre-sync local tip preserved on `backup/pre-sync-0.4.2-3e28d57`), followed by this documentation sync commit; local `main` and `origin/main` are aligned.
- Signed testing candidate: `.cache/release/litapp-0.4.2-arm64-v8a-signed.apk` (copy `.cache/release/litapp-arm64-v8a-signed.apk`), 4,321,087 bytes, SHA-256 `E00CC37362073C09AE58B0C2CE7D7D64E9287F1AC982B412ACBA734BE270D701`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, versionCode 12 / versionName 0.4.2, package `com.litapp`, arm64-v8a, non-debuggable, 16 KiB zipaligned, apksigner v2/v3 verified. Packaged `liblitapp_ffi.so` 2,269,080 bytes, SHA-256 `2570512D305DC3EC674F0019E7C9DD08CEDF2A80F040DF78F0044B78BD081BDC`.
- Host evidence: Rust fmt exit 0; `cargo test --workspace --locked --offline` 97 passed; Clippy `-D warnings` exit 0, 0 warnings; no Rust source changed; offline Gradle full chain BUILD SUCCESSFUL in 10m 50s; JUnit 73 suites / 628 tests, 0 failures/errors/skipped; lint 0 errors / 21 warnings / 28 hints; unsigned release APK 4,302,424 bytes. R8 mapping and checksums at `.cache/release/litapp-0.4.2-*`; checksums generated from the final signed APK.
- Prior candidates preserved untouched: 0.4.1 (`DD7BE4F2...`), 0.4.0 (`B020E80A...`), 0.3.2 (`2B1EF25E...`), 0.3.1 (`ABD1E3DA...`), 0.3.0 (`BD4E9D5B...`), 0.2.4, 0.2.3 and the Phase 4 baseline.

## What changed in 0.4.2

- Adaptive width navigation: `AdaptiveLayout.kt` selects the four-destination bottom bar below 600dp and an expanded-width navigation rail at >=600dp; content is capped at 640dp and Reader prose at 560dp; `AdaptiveLayoutTest` covers the pure width-class helper.
- Details history restoration: tag search opened from Details captures and restores the originating work, Back origin and deeper details stack (`DetailsHistoryPolicy.kt` + `DetailsHistoryPolicyTest`); restricted member-list state now offers Retry.
- Code-quality cleanup: `SearchPresetCodec` is pure Kotlin (no JVM `org.json`); removed unused `MemberCapability`, `MemberHubModel`, `MemberPerformance`, test-only/dead helpers, page-fetch counters, duplicate copy and unused imports; metadata-only restore copy now explains imported old backup text is read-only on this device and never grants export permission.
- 0.4.1 features remain: `AppType` roles, unified `TagChip`, shared primitives, colourful signed-in Account destination chicklets, motion gate, cover LRU cache, lazy category rows, in-app-only challenge CTA and AUTH-01 lifecycle fixes.
- Version bumped to 0.4.2 / versionCode 12; no Rust or dependency changes; authentication, download integrity and backup permission boundaries unchanged.

## Non-negotiable rules

- Preserve H-02 v2 SessionOnly (B): no password storage or replay, no Remember option in B, no arbitrary JWT/claim verification, no browser cookie import, no invented endpoints, no scraping, no automated anti-bot solving, no fake login or test bypass in release.
- Do not weaken download page-position integrity, backup export permissions, vault durability, account isolation or data preservation to make tests pass.
- Multi-page downloads (DL-01) remain fail-closed until authoritative returned-position evidence exists. Backup story-text export remains metadata-only until an approved independent permission mechanism exists.
- Zero new Gradle or Cargo dependencies without owner approval. Never modify `AGENTS.md`, signing credentials/keystore, `.codex-attachments/` or prior signed APKs. Do not publish a GitHub Release or upload APKs.
- Keep project scratch/evidence under `.cache/0.4.2-run/` (or the next ignored run directory); never capture private account data, credentials, cookies, tokens, reading history or private XML.
- Device serial `KRTCNJXCR4JZ55OV` only, one writer; owner enters credentials on the phone; ask before installs, setting changes, clearing data or destructive restores; never use destructive broad git commands or force-push.

## Next steps

1. Sync check: verify local `main` equals `origin/main` and remote refs after the docs push; inspect `git status` (leave `.codex-attachments/` untouched).
2. Owner design sign-off: review the 0.4.1-0.4.2 implementation (light/dark, 392 x 816 dp and expanded-width rail) against the draft references; promote to `docs/design/UI-BASELINE.md` only after explicit approval.
3. When the Poco is connected and approved: install the exact 0.4.2 candidate in place, verify installed digest/signer/version, and run the remaining [Readiness](READINESS.md) matrix, especially: expanded-width rail/landscape, signed-in Account dashboard chicklets/TalkBack, collections and Activity, rotation, sign-out/offline logout/re-login, 200% font, reduced motion, 392 x 816 dp light/dark reference comparison, backup/restore file picker, single-page offline save/reopen/search/removal, RD-01/RD-02 device reproductions and Reader timing. Owner enters credentials on the phone only; restore temporary settings in a finally path.
4. Reconcile device/live evidence separately in [Progress](PROGRESS.md) and [Readiness](READINESS.md); keep DL-01 Blocked, backup metadata-only, and REL-01 not granted until all gates pass.
5. Independent device/runtime QA remains needed for Compose/AppState boundaries (no Compose UI test dependency in this build); do not claim a visual or accessibility pass from source or mockups.
