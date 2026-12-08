# litapp handoff for the first device-test build

Workspace `E:\tmp\literotica-app`. The reported checkout is planned through the backlog, with no app or Git baseline built yet. Read the actual working tree and progress record before acting. The user starts the autonomous run by pasting **Autonomous build to first device test** from the root playbook.

## Start or resume in OpenCode

1. Open the checkout in a write-capable OpenCode agent with MiniMax as orchestrator and the existing named DeepSeek 4.1 Flash Max subagent. Reuse the project wiring and provider settings.
2. Read `LITEAPP-OPENCODE.md`, `docs/delivery/IMPLEMENTATION-PLAN.md`, `BACKLOG.md`, `READINESS.md` and `PROGRESS.md` when present. Preserve their story IDs and review history. Use the scope granted by the latest owner prompt. This handoff records the workflow.
3. Under the autonomous grant, complete E0-S01 to E0-S04, update readiness, then start E0-S05 and work through dependency-ready host and mixed stories. The working target is the first host-checked arm64 debug APK for the offline reader demo. Keep device-only tests pending. Preserve work and continue locally if GitHub auth blocks the push. Sync only to the verified private `ravibaskaran/literotica-app` when available.
4. At handoff, provide the APK path, checksum, source revision, exact build and adb commands, host evidence and remaining device checks. Include the expected offline restore position and the original seed prose diff. The Poco X6 Pro is the physical target. The owner will enable USB debugging and accept the Windows computer's prompt before device testing. No emulator is authorized.
5. If a session ends early, reopen the project and resume using the last reviewed commit, the backlog and PROGRESS.md. Ask for owner input when it is the remaining cause of an in-scope blocker. Store submissions, licence selection, live capture and member sessions are deferred.

## Product and evidence

litapp is an unofficial Android reader for Literotica. Site prose is presented without editorial judgments about its nature. Synthetic test data serves the offline demo. The supplied design PDF and both themes for every indexed Android route remain the visual baseline. Use the design handoff under `docs/design/` after Catch-up. Its earlier location may be the project root. Compose and Kotlin own UI and public HTTP orchestration. Rust/UniFFI owns parsing, storage, publication and anchor resolution. Account credentials and verification stay with the browser. Synthetic tests cannot establish a live endpoint contract.

For a fresh review of the project, share only the necessary design documents, plan, backlog, readiness report, progress and safe project configuration. Keep global service credentials, personal account data, cookies and unsanitized captures out of the handoff.
