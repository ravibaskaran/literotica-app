# OpenCode prompt: next LitApp slice

Work in E:\tmp\literotica-app on main. Baseline is the 0.3.2 / versionCode 9 host-built staging candidate (source commit `952f2746f97ffc827f44e75b8c2192747c940494`) recorded in [Progress](PROGRESS.md). Read `AGENTS.md` and its required files, [Backlog](BACKLOG.md), [Readiness](READINESS.md), [Native authentication evidence](NATIVE-INTEGRATION-EVIDENCE.md) and [Toolchain](TOOLCHAIN.md). Check the working tree and git history before editing.

This is a staging candidate for owner-operated native sign-in testing, not distribution approval. H-02 v2 SessionOnly (B) is implemented and host-tested; live and device evidence is absent because the phone `KRTCNJXCR4JZ55OV` did not reconnect during the run. Persistent (A) is not included. Hold 0.3.2 until the owner completes native login, a session-dependent member read, sign-out, re-login and cold restart on the exact signed artifact. Do not store or replay passwords, accept decoded JWT claims/list success/browser login as verification, import site cookies, probe new endpoints or flip restart-proof capability flags.

0.3.2 candidate identity: `.cache/release/litapp-0.3.2-arm64-v8a-signed.apk`, 4,288,319 bytes, SHA-256 `2B1EF25EA2EAF4ACF3269F126E84DFD43244A7004656A2A85BB89DBB5BB5ED48`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, packaged liblitapp_ffi.so 2,269,080 bytes SHA-256 `2570512D305DC3EC674F0019E7C9DD08CEDF2A80F040DF78F0044B78BD081BDC`. Host: Rust 97 passed, Clippy 0 warnings; JVM 71 suites / 642 tests; lint 0 errors / 21 warnings / 33 hints; full offline debug/release/R8 chain passed. Prior signed candidates remain preserved.

Eligible next work:
1. Reconnect and unlock the owner handset (`KRTCNJXCR4JZ55OV`, Poco X6 Pro, Android 16; ADB `C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk\platform-tools\adb.exe`). With approval, establish the installed baseline and signer, install 0.3.2 in place, verify the installed digest, and run the membership acceptance matrix in [Readiness](READINESS.md).
2. Complete NA-08, SI-08 and NA-09 on the exact signed 0.3.2 artifact. Record only sanitized stage, outcome, build SHA-256 and mode; no account details, credentials, cookies or private content.
3. Continue DL-01 only with authoritative returned-position evidence; keep the resolver fail-closed otherwise. Complete DL-02 single-page device checks and QA-01/02/03.
4. Update [Progress](PROGRESS.md), [Readiness](READINESS.md) and [Backlog](BACKLOG.md) with actual device/live evidence, keeping host, device and live separate. Push only after native acceptance and with authorization.

Rules: one writer per shared file, coordinator owns AppState.kt/LiveAccountScreen.kt/shared contracts/build files/docs, no new dependencies, no version bump or signed release without approval, preserve prior signed APKs and signing material, no device/account use or push without approval. Prove host gates before a candidate and state blocked items honestly.
