# Implementation readiness

**Phase 6.2: NO-GO.** Native member unlock is blocked on independent subject verification; token-only restoration remains unconfirmed. Multi-page acquisition is conditional on returned position evidence. A-01, V-01, D-01 and D-04 may start without live access. [Decision log](PHASE-6.2-CONTRACTS.md) · [Required proof](PHASE-6.2-ACCEPTANCE.md).

**Phase 6.1: NO-GO for distribution.** Host hardening is implemented on `main` (`c140a9c`, review fixes `8b7b57a`, `731d32c`; planning docs `8d8677f`): H-01, H-03, H-04, H-05, H-06, H-07 Host verified; H-02 **Blocked** pending an owner-approved independent identity verification contract (private UI stays locked, guest access preserved); H-08 host wiring traced with three independent adversarial reviews and fixes, with no AppState/Robolectric runtime test; H-09 host chain green after owner-approved version bump **0.2.1 (versionCode 3)**: Rust 84 passed; JUnit 47 suites/376 tests (4 obsolete legacy validator tests removed); lint 0 errors/28 warnings/33 hints; debug/release/R8 BUILD SUCCESSFUL. **New signed candidate:** `.cache/release/litapp-arm64-v8a-signed.apk` (copy `phase6.1-litapp-arm64-v8a-signed.apk`), 4,218,686 bytes, SHA-256 `BD088C0FDEFDE31F169373F0DACD2AEE543391F839816E4249A0DD530A4454DA`, signer `97890d7f...`, aapt2 versionCode 3/versionName 0.2.1, 16 KiB zipalign + apksigner verified, packaged native lib matches `C02E90A4...`; Phase 6, Phase 5 and Phase 4 signed APKs preserved untouched. Device, live, visual, accessibility, performance and distribution gates remain OPEN. [Current backlog](BACKLOG.md) · [Required proof](PHASE-6.1-ACCEPTANCE.md).

**Phase 6:** P6-00.1/00.2/00.3, P6-08.3 and P6-09.1 Done/host-verified. Host implementation is complete for P6-01.1-01.5, P6-02.1-02.3, P6-03.1-03.4, P6-04.1-04.4, P6-05.1-05.5, P6-06.1-06.4, P6-07.1-07.3, P6-08.1-08.3 (HEAD `db125a5` plus owner-approved `versionCode=2`/`versionName=0.2.0`: Rust 84, JUnit 44 suites/322 tests, lint 0 errors/26 warnings/33 hints, full debug/release host chain BUILD SUCCESSFUL). **Signed Phase 6 candidate (host-built, pending owner handset testing):** `.cache/release/litapp-arm64-v8a-signed.apk` (copy `phase6-litapp-arm64-v8a-signed.apk`), 4,218,686 bytes, SHA-256 `BDDC908856819BF90EC4D5B018DE1CA441AADE0B321B283C415A0415F2F2E1F4`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, aapt2 versionCode 2/versionName 0.2.0, 16 KiB zipalign + apksigner verified. Phase 5 candidate preserved at `.cache/release/phase5-litapp-arm64-v8a-signed.apk`; Phase 4 baseline untouched. **Blocked:** P6-08.4 needs paired live timing samples (50% target unverified); P6-09.2 needs owner handset/live matrix on this candidate; P6-09.3 provisional. Use [acceptance](PHASE-6-ACCEPTANCE.md). Signed-in website navigation does not close RR-11 or any Phase 5 device gate.

**Launch V1 is NOT release-ready.** Phase 5 host implementation and packaging verification are complete (`P5-06.1`), but all device/live/visual/accessibility/performance gates remain OPEN or Blocked. [Acceptance](PHASE-5-ACCEPTANCE.md) requires separate host, signed-device and real-service evidence; host checks cannot pass device or live gates. No distribution authorization is implied; distribution requires a separate owner decision and the missing mandatory evidence.

## Phase 5 status summary (22 stories)

- **Done:** `P5-00.1` (candidate inventory), `P5-06.3` (evidence reconciliation only, not a release recommendation).
- **Host verified:** `P5-01.1`-`P5-01.4`, `P5-02.1`-`P5-02.4`, `P5-04.1`-`P5-04.3`, `P5-05.1`-`P5-05.4`, `P5-06.1` (all device/live/visual gates open).
- **Blocked:** `P5-00.2` (signed upgrade/core journeys), `P5-00.3` (offline/latency baselines), `P5-04.4` (latency/Reader tool device validation), `P5-06.2` (final candidate device/live validation). All require a connected handset (`KRTCNJXCR4JZ55OV`), owner-approved signed install/upgrade, approved real eligible live work and live network; `adb devices -l` is currently empty.

## Current signed Phase 5 candidate (host-built, NOT device-validated)

- Path: `.cache/release/litapp-arm64-v8a-signed.apk` (candidate copy `.cache/release/phase5-litapp-arm64-v8a-signed.apk`, both gitignored).
- Size / SHA-256: **`4,169,534` bytes / `3.98 MB`**, SHA-256 **`1DB6C0BF8D897EBA3FE1F65B21EA8F2E2EB69DD0F20B564B52B13CF5192F2608`**.
- Signer SHA-256: `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0` (existing keystore, matches baseline); 16 KiB `zipalign` and `apksigner` verify OK.
- Revision: production code HEAD `c261703` plus host-test-only commit `7ef8133`; zero new dependencies, no Gradle/Cargo dependency diffs since baseline `5ab0586`.
- Native: rebuilt `arm64-v8a` `liblitapp_ffi.so` (`2,263,832` bytes, SHA-256 `C02E90A4FE1D4E4902635320B86432CEDF29E64CAF713CE37C25715456517C66`, `LOAD` alignment `0x4000`) packaged into debug/release APKs and verified matching inside the signed APK.
- Host totals: `cargo fmt --all -- --check` exit 0; `cargo test --workspace --locked --offline` **84 passed, 0 failed** (52 lib + 2 api_flow + 2 cover_vectors + 9 live_partial + 1 long_chapter + 2 recovery_backup + 13 store_flow + 3 upgrade_migration); JUnit **33 suites, 158 tests, 0 failures, 0 errors, 0 skipped**; debug lint **0 errors/fatal, 20 warnings, 25 hints** (unchanged vs pre-P5-06; all pre-existing); `lintVitalRelease`, `minifyReleaseWithR8`, `assembleDebug`/`assembleRelease` pass. Evidence under `android/app/build/reports/`, `android/app/build/test-results/testDebugUnitTest/` and `.cache/p5-06-*.log` (gitignored).

## Historical baseline and prior evidence (not this candidate)

- Phase 4 signed baseline preserved untouched at `.cache/baseline/phase4-litapp-arm64-v8a-signed.apk`: `3,919,678` bytes, SHA-256 `3A8401A96D3674B6D1CEDA201E20397199C489B5D9A5571EF4A5A82799B717DF`, built at `2fb5a42` / code `34d037d`; earlier host totals 22 suites/86 tests, Rust 52, lint 0 errors/17 warnings/21 hints. Not the current candidate.
- Prior debug-channel handset evidence (`6EB02D2A8DA0C46255B0B10232F5EF1622BE15B490BD0EF59BFC56610D26CF1E`, `c044c85`) covered post-fix Find-in-story jump, official `/my/` Chrome handoff/Back, `392 x 816 dp` light/dark Reader/Find/200%/landscape captures, and TalkBack labels on that older debug APK. It does not validate the Phase 5 signed candidate or Phase 2-5 device/live journeys.
- Phase 1-4 code (`RR-01`-`RR-12`, `DE-01`-`DE-08`, `UI-01`-`UI-07`, `P4-01`-`P4-09`) remains implemented per [Progress](PROGRESS.md), with historical host checks recorded there.

## Still OPEN on exact candidate `1DB6C0BF...`

- Signed install/upgrade smoke, existing library/settings preservation, launcher, four tabs, Reader resume/Find/browser Back (`P5-00.2`).
- Owner-approved eligible real work download, offline cold reopen/search, backup inclusion or exclusion and removal preserving metadata; cold-open latency baselines (`P5-00.3`).
- Phase 2-5 legacy/device journeys and every Phase 5 device/live journey in [PHASE-5-ACCEPTANCE.md](PHASE-5-ACCEPTANCE.md).
- `392 x 816 dp` light/dark visual pairs (`docs/design/UI-BASELINE.md`), `Compact` vs `Spacious`, `200%` font, landscape, TalkBack, offline isolation, process-death recovery, backup round-trip, restored phone settings.
- Performance timing protocol (`P5-04.4` target >=50% lower median uncached open unverified; no percentage claimed).
- Handset checklists [DEVICE-TEST-CHECKLIST.md](DEVICE-TEST-CHECKLIST.md), [LIVE-PHONE-TEST-CHECKLIST.md](LIVE-PHONE-TEST-CHECKLIST.md) and [LOCAL-DATA-RECOVERY.md](LOCAL-DATA-RECOVERY.md) remain OPEN.

**Owner actions to unblock:** connect handset `KRTCNJXCR4JZ55OV`, approve signed install/upgrade of candidate `1DB6C0BF...`, approve an eligible real live work and live network use, then run `P5-06.2` on that exact candidate. Never uninstall/clear storage to bypass signature incompatibility. Launch remains **NOT release-ready**; no release or distribution recommendation is made.


