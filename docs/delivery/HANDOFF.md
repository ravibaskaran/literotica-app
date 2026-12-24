# OpenCode prompt: next LitApp slice

Work in E:\tmp\literotica-app on main. Baseline is the 0.3.0 / versionCode 7 testing candidate recorded in [Progress](PROGRESS.md). Read `AGENTS.md` and its required files, [Backlog](BACKLOG.md), [Readiness](READINESS.md), [Native authentication evidence](NATIVE-INTEGRATION-EVIDENCE.md) and [Toolchain](TOOLCHAIN.md). Check the working tree and git history before editing.

This is a guest-only testing candidate, not distribution approval. Native authentication is reachable as neither A nor B:
- NA-06 is blocked on approved independent, session-bound fresh viewer proof and an approved read scope.
- NA-07 additionally needs documented password-free token revalidation after process death with expiry/revocation rules and explicit opt-in.
- DL-01 is blocked on authoritative returned page positions or an approved revision-bound equivalent for multi-page downloads.
Do not repeat the external research, flip capability flags, accept decoded JWT claims/list success/browser login as identity, save passwords, replay credentials, import browser cookies, or probe new endpoints. If evidence is still absent, leave those rows Blocked and keep the fail-closed defaults.

Eligible next work:
1. Run the [Readiness](READINESS.md) device and live matrix on the exact 0.3.0 signed APK. Complete ordinary guest journeys, single-page offline copies, export eligibility/exclusion checks, accessibility, 392 x 816 dp light/dark inspection and process-death recovery. Keep live account and multi-page download checks open.
2. Exercise on a device the host-tested 0.3.0 hardening: section 401 quarantine surviving Activity recreation, opt-in consent and failed-save warning across rotation (only when a verifier/restart proof is later approved; production stays Unavailable), and backup export permission/exclusion counts with mixed eligible and legacy copies.
3. Run QA-01, QA-02 and QA-03 on an owner-approved handset and eligible content; record sanitized evidence. Do not claim a pass from host tests, fixtures or an older APK.
4. Only with new authoritative provider evidence for NA-06 and read scope, implement the shared fresh verifier path. Only with restart proof for NA-07, implement persistent A. Prefer A; implement B only with fresh proof. Otherwise deliver only independent hardening and report the exact missing provider fact once.

Rules: one writer per shared file, coordinator owns AppState.kt/LiveAccountScreen.kt/shared contracts/build files/docs, no new dependencies, no version bump or signed release without approval, preserve prior signed APKs and signing material, no device/account use or push without approval. Produce a testing candidate only when host gates pass and clearly state blocked items.

Finish with changed files, actual test/lint/Clippy results, independent review findings, reachable mode (A/B/neither), APK identity and hashes if rebuilt, and open device/live gates.
