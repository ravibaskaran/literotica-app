# Working on LitApp

## Current handoff (0.6.1 signed candidate, NOT installed; live/device OPEN)

Repository: `E:\tmp\literotica-app`, branch `main`, source freeze `f822088f27fbb5561b411f84efcb1679f6cc972e` (tree `0a9f4b523dde8eabfdac66f656d5bc3254e34079`). Version `0.6.1 / versionCode 36`. Owner approved 0.6.1 including the live LitXDB probe, verified `LocalOnly` + notice-version 2 enablement and audit fixes. Tools-only fallback commit (signing reads root `keystore.properties` first, legacy `android/keystore.properties` fallback) follows the source freeze without changing app code.

Signed candidate: `.cache/release/litapp-0.6.1-arm64-v8a-signed.apk` - 4,751,279 bytes, SHA-256 `C4DC046306F19C0491CB7BB153CB3B7571200BA826DDEDD5F18F63C98ACA8406`, signer `97890d7f...eaa0`, packaged `liblitapp_ffi.so` `89FBD938...3BFA` (2,369,688 bytes), mapping `pg_map_id` `a0055b9e...70f5`, preflight PASS. Host chain PASS: Rust 119, Android 132 suites / 1176 tests, lint 33 warnings / 33 hints / 0 errors.

**Not installed:** Poco `KRTCNJXCR4JZ55OV` was not connected; owner will connect later. Device/live checks are OPEN and planned in `.cache/reader-run/acceptance-0.6.0.md` (apply to 0.6.1 exact digest). No REL-01 for 0.6.1.

**LitXDB age handoff:** live probe on 2026-12-31 (`tools/litxdb_age_probe.py`) sent one plain and one browser-like `POST /api/search` with no age parameter/cookie/credentials; both returned HTTP 200 JSON. Public bundle confirms local-only `localStorage['litx.adult']` gate. Production uses `LocalOnlyLitxdbAgeHandoff`, provider/network enabled in `MainActivity`, notice version 2; confirmation stays on device; no transmission/receipt claimed; no age endpoint/header/cookie invented. Operator questions remain in `docs/design/LITXDB.md` if written confirmation is wanted.

Start with [release readiness](READINESS.md), [observed evidence](PROGRESS.md) and [open work](BACKLOG.md). The [plan](IMPLEMENTATION-PLAN.md) gives the order and [toolchain](TOOLCHAIN.md) gives commands. Product scope starts at [intent](../design/intent.reset.md). 0.6.1 implements the [LitXDB research](../design/LITXDB.md) and [LX-01 through LX-12 acceptance stories](UX-0.6.0.md) with the verified local-only 18+ gate; 0.5.0 and 0.6.1 phone acceptance is deferred until the owner connects the Poco.

The installed candidate is for acceptance, not replacement. Verify its digest before testing. Treat the Poco as signed in. Do not force-stop, reinstall, log out, switch accounts, clear data or change settings without explicit permission. Do not request credentials or collect private screen data. Since 0.5.0, sign-in persists after process death only when the user opts in with **Save my login on this device**; the saved session token is revalidated through the bounded member read before private content unlocks, and sign-out or removal keeps local Library data.

Keep documentation-only work separate from a build. Never carry acceptance across APKs, infer a UI pass from a process check, or publish, push or prune without approval.
