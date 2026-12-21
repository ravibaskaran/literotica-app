# Release readiness

**Launch V1 is not cleared for distribution.** Phase 1 (`RR-01`–`RR-12`), Phase 2 Discovery Expansion (`DE-01`–`DE-08`), and Phase 3 Editorial UI Redesign & Layout Density (`UI-01`–`UI-07`) are implemented, host-checked (`52/52` Rust, `40/40` Android tests), and packaged into the signed lean `arm64-v8a` release APK (`.cache/release/litapp-arm64-v8a-signed.apk`, `3,870,526` bytes / `3.69 MB`, SHA-256 `1E3E54B2E6F5C1361F94C6C303922593E83CD036CD5976CE4908647B31964B41`, 16 KiB `zipalign` + `apksigner` OK, commit `d5d121a`). Phase 4 Feature Completeness (`P4-01`–`P4-09`) is approved and queued with verified API contracts. Eligible downloadable-work E2E (`RR-02`/`RR-09`/`RR-12`), published-story Activity / Cloudflare verification if triggered (`RR-11`), signed install/upgrade + launcher icon + Phase 2/3 hub smoke & visual checks on handset (`RR-13`, `DE-08`, `UI-07`) remain open ([Progress](PROGRESS.md)).

| Required before launch | Evidence |
|---|---|
| Permitted real Browse, Search, Reader, discovery and Similar/series/author works | RR-07, RR-10: permitted source and live handset journeys |
| Verified identity, narrow published-story Activity and read-only website Lists | RR-08, RR-11: supported authorization and isolated live account tests |
| Eligible live downloads, cold offline reopen and failed refresh preserving the last valid copy | RR-09, RR-12: acquisition/retention approval and live/device checks |
| User-facing backup/restore and correct content export exclusions | RR-06, RR-09, RR-12: valid round-trip, fail/cancel rollback and signed-channel recovery |
| Automatic resume, accessibility, theme and upgrade | RR-01, RR-13: [device acceptance](DEVICE-TEST-CHECKLIST.md) on signed candidate |
| Clean build, package alignment, licensing, verified signature and intended distribution | RR-13: measured build results and explicit signing/publication approval |

Do not ship while a required gate remains open. A fixture APK, a successful browser session and static visual comparison cannot pass live acceptance.
