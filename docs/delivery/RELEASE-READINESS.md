# Release readiness

**Phase 6.2 is the current gate.** Require actual verified native sign-in and recovery, process-wide vault ordering, a verified multi-page offline journey and all inherited gates. [Decision log](PHASE-6.2-CONTRACTS.md) · [Acceptance protocol](PHASE-6.2-ACCEPTANCE.md). No browser-only or partial-cache substitution. Any reduced release needs explicit scope approval.

**Phase 6.1 signed candidate checkpoint (owner-approved 0.2.1 / versionCode 3; NO-GO):** H-01, H-03, H-04, H-05, H-06 and H-07 are Host verified; H-02 is **Blocked** until an owner-approved independent identity contract exists (safe `IdentityLocked` locking is implemented; list success and JWT claims are never accepted as proof). H-08 independent adversarial reviews and fixes are recorded, with an explicit unresolved gap: no AppState/Robolectric orchestration test because `Repo` is a concrete native wrapper. H-09 host validation after cleanup: `cargo fmt` exit 0, Rust **84 passed**, JUnit **47 suites/376 tests** (4 obsolete legacy validator tests removed), lint **0 errors/28 warnings/33 hints**, full debug/release/R8 chain **BUILD SUCCESSFUL**. **Signed candidate:** `.cache/release/litapp-arm64-v8a-signed.apk` (copy `phase6.1-litapp-arm64-v8a-signed.apk`), **4,218,686 bytes**, SHA-256 **`BD088C0FDEFDE31F169373F0DACD2AEE543391F839816E4249A0DD530A4454DA`**, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, aapt2 versionCode 3/versionName 0.2.1, 16 KiB zipalign + apksigner verified; packaged native lib matches `C02E90A4FE1D4E4902635320B86432CEDF29E64CAF713CE37C25715456517C66`. Phase 6 (`BDDC9088...`), Phase 5 (`1DB6C0BF...`) and Phase 4 (`3A8401A9...`) signed APKs preserved untouched. Multi-page downloads without authoritative returned page position fail closed ("Story page position could not be verified") until the API exposes position metadata; this is a product-visible H-01 limitation. Device, live-account, visual, TalkBack, 200% font, landscape, performance, backup/restore and distribution gates remain OPEN.

**Phase 6 candidate:** require [P6-09 acceptance](PHASE-6-ACCEPTANCE.md), a per-capability native/web disposition, account isolation and regression evidence on the exact build. Preserve Phase 5 gaps below until independently resolved. No automatic signing or distribution.

**Launch V1 is NOT cleared for distribution.** Phase 1 (`RR-01`-`RR-13`), Phase 2 (`DE-01`-`DE-08`), Phase 3 (`UI-01`-`UI-07`), Phase 4 (`P4-01`-`P4-09`) and **Phase 5 host work** (`P5-00.1`-`P5-06.3` per [BACKLOG](BACKLOG.md): Done `P5-00.1`, `P5-06.3`; Host verified `P5-01.1`-`04`, `P5-02.1`-`04`, `P5-04.1`-`03`, `P5-05.1`-`04`, `P5-06.1`; Blocked `P5-00.2`, `P5-00.3`, `P5-04.4`, `P5-06.2`) are implemented and host-checked. Device, live, visual, accessibility and performance evidence is missing. **No release or distribution recommendation is made; distribution requires a separate owner decision and all open mandatory evidence.**

## Current signed Phase 5 candidate (host-built only, NOT device-validated)

- Artifact: `.cache/release/litapp-arm64-v8a-signed.apk` (candidate copy `.cache/release/phase5-litapp-arm64-v8a-signed.apk`, gitignored).
- Size / SHA-256: **`4,169,534` bytes / `3.98 MB`**, SHA-256 **`1DB6C0BF8D897EBA3FE1F65B21EA8F2E2EB69DD0F20B564B52B13CF5192F2608`**.
- Signer SHA-256: `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0` (same existing keystore as baseline); 16 KiB `zipalign` + `apksigner` OK; no credentials/keystore changes.
- Revision: production code `c261703` plus host-test-only commit `7ef8133`; zero new dependencies; no Gradle/Cargo dependency changes since `5ab0586`; no HTML scraping/invented parameters.
- Native: rebuilt `arm64-v8a` `liblitapp_ffi.so` (`2,263,832` bytes, SHA-256 `C02E90A4FE1D4E4902635320B86432CEDF29E64CAF713CE37C25715456517C66`, `LOAD` alignment `0x4000`) packaged and verified inside the signed APK.
- Host evidence: `cargo fmt --all -- --check` exit 0; `cargo test --workspace --locked --offline` **84 passed, 0 failed**; JUnit **33 suites, 158 tests, 0 failures, 0 errors, 0 skipped**; debug lint **0 errors/fatal, 20 warnings, 25 hints** (unchanged vs pre-P5-06); `lintVitalRelease`, `minifyReleaseWithR8`, `assembleDebug`/`assembleRelease` pass. Evidence in [Progress](PROGRESS.md), `android/app/build/reports/`, `android/app/build/test-results/testDebugUnitTest/` and `.cache/p5-06-*.log` (gitignored).

## Historical baseline (clearly not the current candidate)

Phase 4 signed baseline preserved untouched at `.cache/baseline/phase4-litapp-arm64-v8a-signed.apk`: **`3,919,678` bytes**, SHA-256 **`3A8401A96D3674B6D1CEDA201E20397199C489B5D9A5571EF4A5A82799B717DF`**, signer `97890d7f...`, built at `2fb5a42` / code `34d037d`; earlier host totals 22 suites/86 tests, Rust 52, lint 0 errors/17 warnings/21 hints. Historical debug-phone results (`6EB02D2A...`, `c044c85`) and earlier Phase 2-4 host checks do not validate this Phase 5 candidate. Keep host, device and live evidence separate.

## Required before launch (all open)

| Required before launch | Evidence | Status on candidate `1DB6C0BF...` |
|---|---|---|
| Signed install/upgrade, launcher, existing library/settings, four tabs, Reader resume/Find/browser Back | `RR-01`, `RR-13`, `P5-00.2`: device acceptance on signed candidate | **Blocked** (no handset attached; `adb devices -l` empty; approval needed) |
| Permitted real Browse, Search, Reader, discovery and Similar/series/author works | `RR-07`, `RR-10`, `P5-02`: live handset journeys | **Blocked** (no approved live work/network or handset) |
| Verified identity, narrow published-story Activity and read-only website Lists | `RR-08`, `RR-11`: supported authorization and isolated live account checks | **Blocked** |
| Eligible live downloads, cold offline reopen, failed refresh preserving last valid copy, backup round-trip/exclusions | `RR-06`, `RR-09`, `RR-12`, `P5-01`: approved acquisition and live/device checks | **Blocked** (`P5-00.3` open) |
| Phase 5 reader/search/library/hub journeys, offline isolation, process-death recovery | `P5-01`-`P5-05` per [PHASE-5-ACCEPTANCE.md](PHASE-5-ACCEPTANCE.md) | **Blocked** (`P5-06.2`) |
| Visual comparison, accessibility, themes and large text | `RR-13`: `392 x 816 dp` light/dark pairs per [UI-BASELINE.md](../design/UI-BASELINE.md), `Compact`/`Spacious`, `200%` font, landscape, TalkBack | **Open / Blocked** (no device captures on this candidate) |
| Performance timing protocol | `P5-00.3`, `P5-04.4`, `P5-06.2`: matched cold-open timings; target >=50% lower median | **Open / Blocked** (unverified; no percentage claimed) |
| Process-death recovery, backup round-trip and restored phone settings | [DEVICE-TEST-CHECKLIST.md](DEVICE-TEST-CHECKLIST.md), [LIVE-PHONE-TEST-CHECKLIST.md](LIVE-PHONE-TEST-CHECKLIST.md), [LOCAL-DATA-RECOVERY.md](LOCAL-DATA-RECOVERY.md) | **Open / Blocked** (handset checklists OPEN) |
| Clean build, package alignment, licensing, verified signature and intended distribution | `RR-13`: measured host results above + explicit signing/publication approval | Host packaging verified; intended distribution requires separate owner decision |

Do not ship while a required gate remains open. A fixture, a successful browser session, prior debug evidence or static visual comparison cannot pass live or signed-device acceptance. **Launch V1 is NOT release-ready.** Unblock actions: connect handset `KRTCNJXCR4JZ55OV`, approve signed install/upgrade and approved real eligible live work/live network, rerun the full [PHASE-5-ACCEPTANCE.md](PHASE-5-ACCEPTANCE.md) matrix on exact candidate `1DB6C0BF...`, record all evidence, and obtain separate owner distribution approval.

