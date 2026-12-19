# Release readiness

**Launch V1 is not cleared for distribution.** RR-01 through RR-12 code, SAF backup/restore, interactive pinned-origin Cloudflare verification, and core handset checks on `KRTCNJXCR4JZ55OV` have passed ([Progress](PROGRESS.md)). Eligible downloadable-work E2E (`RR-02`/`RR-09`/`RR-12`), owner Member Sign-In (`RR-11`), and release keystore signing with signed upgrade verification (`RR-13`) remain open.

| Required before launch | Evidence |
|---|---|
| Permitted real Browse, Search, Reader, discovery and Similar/series/author works | RR-07, RR-10: permitted source and live handset journeys |
| Verified identity, narrow published-story Activity and read-only website Lists | RR-08, RR-11: supported authorization and isolated live account tests |
| Eligible live downloads, cold offline reopen and failed refresh preserving the last valid copy | RR-09, RR-12: acquisition/retention approval and live/device checks |
| User-facing backup/restore and correct content export exclusions | RR-06, RR-09, RR-12: valid round-trip, fail/cancel rollback and signed-channel recovery |
| Automatic resume, accessibility, theme and upgrade | RR-01, RR-13: [device acceptance](DEVICE-TEST-CHECKLIST.md) on signed candidate |
| Clean build, package alignment, licensing, verified signature and intended distribution | RR-13: measured build results and explicit signing/publication approval |

Do not ship while a required gate remains open. A fixture APK, a successful browser session and static visual comparison cannot pass live acceptance.
