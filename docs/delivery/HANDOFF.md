# Implementation handoff

Start with the [reset intent](../design/intent.reset.md) and [canonical functional requirements](../design/REQUIREMENTS-RESET.md), then choose the next eligible slice from the [plan](IMPLEMENTATION-PLAN.md), [backlog](BACKLOG.md) and [readiness](READINESS.md). Use the [canonical UI baseline](../design/UI-BASELINE.md) to select visual references, and [Progress](PROGRESS.md) to distinguish planned work from verified behavior.

LitApp has live-wired Browse (A–Z Categories, Popular tags, Top/New/Random feeds), Story Search, native Reader with automatic resume (`RR-01`), `allowDownload`-gated offline Downloads, SAF Backup & restore (`v1`/`v2`), and optional `auth.literotica.com` member sign-in (`AndroidKeyStore` encrypted JWT) for read-only Activity and Website Lists (`LiveAccount`). Site writes and account changes stay in the phone browser on pinned `literotica.com` URLs.

**Next phase: RR-13 live-phone, device, and release-signing verification.** Code for RR-01 through RR-12 is implemented and compile/lint verified (`PROGRESS.md`). Remaining steps before Launch V1: confirm any optional interactive Cloudflare WebView policy update in `AGENTS.md`, create and confirm the Android release signing keystore, and execute [Device checks](DEVICE-TEST-CHECKLIST.md) + [Live phone checks](LIVE-PHONE-TEST-CHECKLIST.md) once a phone is connected.
