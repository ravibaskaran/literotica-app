# Release readiness

**Launch V1 is not cleared for distribution.** Phase 1 (`RR-01`–`RR-12`) and Phase 2 Discovery Expansion (`DE-01`–`DE-08`) are implemented, host-checked (`52/52` Rust, `36/36` Android tests), and packaged into the signed lean `arm64-v8a` release APK (`.cache/release/litapp-arm64-v8a-signed.apk`, SHA-256 `8E7C0958D065DE1DDDF56D215BE4FB5BE581968CEB0D60E8BF16A5EF935A2E85`, 16 KiB `zipalign` + `apksigner` OK). Phase 3 Editorial UI Redesign & Layout Density (`UI-01`–`UI-07`) is owner-approved and ready to implement. Eligible downloadable-work E2E (`RR-02`/`RR-09`/`RR-12`), published-story Activity / Cloudflare verification if triggered (`RR-11`), signed install/upgrade + launcher icon + Phase 2 hub smoke checks (`RR-13`, `DE-08`), and Phase 3 UI visual checks remain open ([Progress](PROGRESS.md)).

| Required before launch | Evidence |
|---|---|
| Permitted real Browse, Search, Reader, discovery and Similar/series/author works | RR-07, RR-10: permitted source and live handset journeys |
| Verified identity, narrow published-story Activity and read-only website Lists | RR-08, RR-11: supported authorization and isolated live account tests |
| Eligible live downloads, cold offline reopen and failed refresh preserving the last valid copy | RR-09, RR-12: acquisition/retention approval and live/device checks |
| User-facing backup/restore and correct content export exclusions | RR-06, RR-09, RR-12: valid round-trip, fail/cancel rollback and signed-channel recovery |
| Automatic resume, accessibility, theme and upgrade | RR-01, RR-13: [device acceptance](DEVICE-TEST-CHECKLIST.md) on signed candidate |
| Clean build, package alignment, licensing, verified signature and intended distribution | RR-13: measured build results and explicit signing/publication approval |

Do not ship while a required gate remains open. A fixture APK, a successful browser session and static visual comparison cannot pass live acceptance.
