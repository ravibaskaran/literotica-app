# Implementation readiness

**Launch V1 is not release-ready.** The USB-connected Android 16 handset verified local list persistence and a metadata-only SAF backup/restore. Final host checks passed on the rebuilt artifacts, but the rebuilt debug APK has not yet been installed or exercised on the phone. See [Progress](PROGRESS.md) for observed evidence and hashes.

| Area | Verified | Still open |
|---|---|---|
| Host and unsigned packaging | Rust formatting and 52 workspace tests; 26 Android unit tests; debug lint/build and unsigned release vital lint/build. arm64 JNI present. | Signed packaging, update and recovery. |
| Local behavior (RR-01, RR-06) | Existing automatic resume was reported in the handoff; this run verified a local list survives force-stop and that metadata-only export/restore preserves the tested counts and list membership. | Post-fix Find entry and jump on the handset; real downloaded-copy backup/restore and signed-channel recovery. |
| Live public and offline acquisition (RR-02/03/04/05/07/09/10/12) | Prior handoff reported public Browse and Reader checks; this run observed live search reach an explicit empty state for the nominated author's work. | After the query-shape fix, retry author search; obtain observed download eligibility and verify acquisition, offline force-stop reopen, downloaded-text FTS, removal and metadata preservation. No real download or removal passed in this run. |
| Browser and member scope (RR-08/11) | Explicit Account action opened the official destination in the default browser; no credentials used. | Fully verify immediate native return state. Owner completes Member Sign-In and **Verify in app** if a real Cloudflare challenge appears. Verify read-only Activity/Lists with authorized scopes; a browser handoff is not native identity. |
| Visuals and accessibility (RR-13) | Inspected representative light/dark captures at 392 × 816 dp and a 200% Reader sample. Device display/font/night/rotation settings were restored. | Full reference comparison, usable landscape capture, TalkBack, and post-fix handset acceptance. Keyguard interrupted the landscape retest. |

**Owner-only before release:** unlock the phone when prompted for remaining debug checks; complete manual member sign-in/Cloudflare verification without sharing credentials; create and securely configure `litapp-release.jks` and gitignored `android/keystore.properties`; approve signing and distribution separately. Never commit credentials, keystores, or private evidence.

Use [Device acceptance](DEVICE-TEST-CHECKLIST.md), [Live phone checks](LIVE-PHONE-TEST-CHECKLIST.md) and [Release readiness](RELEASE-READINESS.md) before claiming Launch V1 ready.
