# OpenCode prompt: next LitApp slice

Work in E:\tmp\literotica-app on main. Baseline is the 0.3.1 / versionCode 8 testing candidate (source commit 11e0fbe2d0c7fecb7c75e224b16b8f18c613b13e) recorded in [Progress](PROGRESS.md). Read `AGENTS.md` and its required files, [Backlog](BACKLOG.md), [Readiness](READINESS.md), [Native authentication evidence](NATIVE-INTEGRATION-EVIDENCE.md) and [Toolchain](TOOLCHAIN.md). Check the working tree and git history before editing.

This is a guest-only testing candidate, not distribution approval. Native authentication is reachable as neither A nor B:
- NA-06 is blocked on approved independent, session-bound fresh viewer proof and an approved read scope.
- NA-07 additionally needs documented password-free token revalidation after process death with expiry/revocation rules and explicit opt-in.
- DL-01 is blocked on authoritative returned page positions or an approved revision-bound equivalent for multi-page downloads.
- DEV-05 backup story-text export has no approved independent permission mechanism in 0.3.1; exports are intentionally metadata-only, and inferred old download-derived permissions were removed by migration 9. Do not add a permission grant or trust download eligibility/imported flags without approved evidence.
Do not repeat the external research, flip capability flags, accept decoded JWT claims/list success/browser login as identity, save passwords, replay credentials, import browser cookies, or probe new endpoints. If evidence is still absent, leave those rows Blocked and keep the fail-closed defaults.

0.3.1 host-verified fixes:
- Search explains unsupported audio, local exclusions, Hide read, empty pages and API errors with truthful counts, server page size and pagination.
- Find in story keeps query/results/selection/scroll per work and revision, supports repeated Previous/Next, reports local search failures and resolves windowed-story passage offsets.
- Bookmarking prefers the passive reading anchor without explicit selection, preserves explicit selections and existing bookmarks, avoids same-position duplicates and announces one accessible saved/already-saved/failed message.
- Backup export permission is independent and fail-closed; migration 9 clears old inferred permission rows; replacement/removal clears stale rows; restore keeps existing local downloads not in the backup with explicit preview/confirm copy.
- Download author-denial/challenge precedence, interrupted-job labels, cancel counters, pause error clearing and allow_download job guards are host hardened.
- Checksum manifests are generated from the final signed APK (package/version/ABI, actual packaged native size/hash, signer).

0.3.1 candidate identity: `.cache/release/litapp-0.3.1-arm64-v8a-signed.apk`, 4,255,551 bytes, SHA-256 `ABD1E3DAA821D391C764440DB7A628FB97C9C3CCB7234B930B9BF21940C61F14`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, packaged liblitapp_ffi.so 2,269,080 bytes SHA-256 `2570512D305DC3EC674F0019E7C9DD08CEDF2A80F040DF78F0044B78BD081BDC`. Host: Rust 97 passed, Clippy 0 warnings; JVM 70 suites / 617 tests; lint 0 errors / 21 warnings / 32 hints; full offline debug/release/R8 chain passed. Prior 0.3.0, 0.2.4, 0.2.3 and Phase 4 baseline APKs remain preserved.

Eligible next work:
1. Reconnect and unlock the owner handset (`KRTCNJXCR4JZ55OV`, Poco X6 Pro, Android 16; ADB `C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk\platform-tools\adb.exe`). The phone disconnected during the 0.3.1 run, so 0.3.1 was not installed or device tested. Verify the installed 0.3.0 baseline and preserve data; install 0.3.1 in place with `adb -s KRTCNJXCR4JZ55OV install -r`, verify the installed APK SHA-256, and do not uninstall on mismatch.
2. Run the [Readiness](READINESS.md) device and live matrix on the exact 0.3.1 signed APK. Start with the affected 0.3.0 observations: Search Advanced with blank Keywords + Author curious1723 (audio-only result messaging), Find in story reentry after Next match, Bookmark after scroll without selecting text, duplicate taps and feedback, backup preview/restore copy and kept local downloads. Then complete guest journeys, single-page offline copies, offline reopen/search, 392 x 816 dp light/dark, 200% font, landscape, TalkBack where safe, process-death recovery and settings restoration. Keep live account and multi-page download checks open.
3. Record sanitized device evidence against the exact 0.3.1 hashes; do not transfer host or 0.3.0 results to 0.3.1. Update [Progress](PROGRESS.md), [Readiness](READINESS.md) and [Backlog](BACKLOG.md), keeping host/device/live separate.
4. Only with new authoritative provider evidence for NA-06 and read scope, implement the shared fresh verifier path. Only with restart proof for NA-07, implement persistent A. Prefer A; implement B only with fresh proof. Otherwise deliver only independent hardening and report the exact missing provider fact once.

Rules: one writer per shared file, coordinator owns AppState.kt/LiveAccountScreen.kt/shared contracts/build files/docs, no new dependencies, no version bump or signed release without approval, preserve prior signed APKs and signing material, no device/account use or push without approval. Produce a testing candidate only when host gates pass and clearly state blocked items.

Finish with changed files, actual test/lint/Clippy results, independent review findings, reachable mode (A/B/neither), APK identity and hashes if rebuilt, and open device/live gates.
