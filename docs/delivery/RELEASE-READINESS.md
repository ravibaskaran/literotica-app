# Release readiness

**Phase 5 candidate addendum:** retain all applicable gates below. For a build containing Phase 5, additionally require P5-06.1 to P5-06.3 under the [acceptance protocol](PHASE-5-ACCEPTANCE.md). Do not apply the old signed hash, measurements or handset results to a new build. No distribution authorization is implied.

**Launch V1 is not cleared for distribution.** Phase 1 (`RR-01`–`RR-12`), Phase 2 Discovery Expansion (`DE-01`–`DE-08`), Phase 3 Editorial UI Redesign & Layout Density (`UI-01`–`UI-07`), and Phase 4 Feature Completeness (`P4-01`–`P4-09`) are implemented, host-checked (`52/52` prior unchanged Rust tests, `86/86` Android unit tests in 22 suites, lint `0` errors), and packaged into the signed lean `arm64-v8a` release APK (`.cache/release/litapp-arm64-v8a-signed.apk`, `3,919,678` bytes / `3.74 MB`, SHA-256 `3A8401A96D3674B6D1CEDA201E20397199C489B5D9A5571EF4A5A82799B717DF`, signer SHA-256 `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, 16 KiB `zipalign` + `apksigner` OK, built at `2fb5a42` / code `34d037d`). Eligible downloadable-work E2E (`RR-02`/`RR-09`/`RR-12`), published-story Activity / Cloudflare verification if triggered (`RR-11`), live Phase 4 response checks, and signed install/upgrade + launcher icon + Phase 2/3/4 hub smoke & `392 x 816 dp` visual checks on handset (`RR-13`, `DE-08`, `UI-07`, `P4-09`) remain open ([Progress](PROGRESS.md)).

| Required before launch | Evidence |
|---|---|
| Permitted real Browse, Search, Reader, discovery and Similar/series/author works | RR-07, RR-10: permitted source and live handset journeys |
| Verified identity, narrow published-story Activity and read-only website Lists | RR-08, RR-11: supported authorization and isolated live account tests |
| Eligible live downloads, cold offline reopen and failed refresh preserving the last valid copy | RR-09, RR-12: acquisition/retention approval and live/device checks |
| User-facing backup/restore and correct content export exclusions | RR-06, RR-09, RR-12: valid round-trip, fail/cancel rollback and signed-channel recovery |
| Automatic resume, accessibility, theme and upgrade | RR-01, RR-13: [device acceptance](DEVICE-TEST-CHECKLIST.md) on signed candidate |
| Clean build, package alignment, licensing, verified signature and intended distribution | RR-13: measured build results and explicit signing/publication approval |

Do not ship while a required gate remains open. A fixture APK, a successful browser session and static visual comparison cannot pass live acceptance.
