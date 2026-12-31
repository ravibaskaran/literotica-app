# Working on LitApp

## Current handoff (0.6.0 signed candidate, NOT installed; live/device OPEN)

Repository: `E:\tmp\literotica-app`, branch `main`, source freeze `fe2d4daaf340728d5dc8ff9eec2cbaeba4650a0f` (tree `1464f7ff84545f7b562f61d72e7de36cf98f35e6`; GitHub remote source `e14f28ac1aef17a52f6bc39773cccfbd35a01f85`, tree-identical). Owner approved and applied the `0.6.0 / versionCode 35` bump and narrow LitXDB network-policy exception (`AGENTS.md`). Working tree docs still need the final docs commit/GitHub sync.

Signed candidate: `.cache/release/litapp-0.6.0-arm64-v8a-signed.apk` - 4,751,279 bytes, SHA-256 `AF44F14D07F2BEB118B75DDC8B7249F0E5D9DD75AED1D7E5C94CCD61B99D3848`, signer `97890d7f...eaa0`, packaged `liblitapp_ffi.so` `4429F43F...512627`, mapping `pg_map_id` `7b34c487...f3c2`, preflight PASS. Host chain PASS: Rust 119, Android 132 suites / 1170 tests, lint 65 findings / 0 errors, unsigned 4,732,260 bytes.

**Not installed:** Poco `KRTCNJXCR4JZ55OV` was not connected. Device/live checks are OPEN and planned in `.cache/reader-run/acceptance-0.6.0.md`.

**LitXDB age handoff:** public bundle evidence (2026-12-31) shows LitXDB's 18+ gate is local-only (`localStorage['litx.adult']`, no network call, no age header/cookie). Recommended path is `LocalOnly` with revised disclosure and `LITXDB_NOTICE_VERSION = 2`, subject to owner/operator confirmation; no invented endpoint or transmission. Production remains disabled and live LitXDB BLOCKED until copy/mechanism and explicit enablement are approved. Operator questions are in `docs/design/LITXDB.md`.

Start with [release readiness](READINESS.md), [observed evidence](PROGRESS.md) and [open work](BACKLOG.md). The [plan](IMPLEMENTATION-PLAN.md) gives the order and [toolchain](TOOLCHAIN.md) gives commands. Product scope starts at [intent](../design/intent.reset.md). 0.6.0 implements the [LitXDB research](../design/LITXDB.md) and [LX-01 through LX-12 acceptance stories](UX-0.6.0.md) while 0.5.0 phone acceptance is deferred; no physical device work is active.

The installed candidate is for acceptance, not replacement. Verify its digest before testing. Treat the Poco as signed in. Do not force-stop, reinstall, log out, switch accounts, clear data or change settings without explicit permission. Do not request credentials or collect private screen data. Since 0.5.0, sign-in persists after process death only when the user opts in with **Save my login on this device**; the saved session token is revalidated through the bounded member read before private content unlocks, and sign-out or removal keeps local Library data.

Keep documentation-only work separate from a build. Never carry acceptance across APKs, infer a UI pass from a process check, or publish, push or prune without approval.
