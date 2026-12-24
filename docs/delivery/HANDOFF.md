# OpenCode prompt: native authentication

Work in E:\tmp\literotica-app on main. Use DeepSeek 4.1 Flash. Implement the eligible fixes, not another investigation or APK. Use the current working tree, including local documentation edits. Check status and changes since e41fbd9. Preserve user edits, attachments and artifacts.

Read AGENTS.md and its required files, then docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md and TOOLCHAIN.md. Follow the NA rows of BACKLOG.md. NA-01 is complete: neither fresh identity nor password-free restart is established. Unless new authoritative evidence is supplied, **deliver NA-02 through NA-05 and stop before activation**.

Dispatch three parallel workers, one writer per file:

1. NA-02, session policy: distinguish unavailable, fresh-only and restart-capable. Enforce candidate → verify current identity → accept → optionally persist. Reject bad expiry, mismatches and stale results. No private reads before verification.
2. NA-03, HTTP client: isolate temporary cookies per attempt. Test cancellation, overlapping attempts and late logout. Preserve pinned origins, bounded requests and manual challenge handling.
3. NA-04, vault: distinguish a signed-out marker from confirmed deletion. Make retry durable and safe across restart and account switch. Keep local removal separate from server logout.

You own AppState.kt, LiveAccountScreen.kt, shared interfaces and integration. Agree interfaces before dispatch. Name route and light/dark references before UI changes. Then assign NA-05 to QA: exercise actual production wiring, including failure, rotation, process death, no saves in session-only mode, and logout during verification. Add regression tests that fail on the old behaviour. Have a fresh reviewer trace UI → transport → vault → UI and fix findings. If parallelism is unavailable, work serially.

Only with approved independent identity and read scope implement NA-06. Prefer A (NA-07, password-free restart) with separate revalidation proof. Otherwise deliver B (verified process-only login) if fresh proof exists. Follow NA-08/09 for acceptance. No flag-only activation, stored passwords, browser imports, credential replay or private logs. Never treat decoded claims or a successful list request as verification.

Run offline unit tests, lint, debug assembly and diff checks. Run Rust checks if touched. Report actual command results, not prior totals. Update BACKLOG.md and PROGRESS.md without overwriting signed-build evidence with host results. No unrelated changes, new dependencies, account/device use, signing, version bump, commits or pushes without approval.

Finish with changed files, tests, open risks, reachable mode (A/B/neither) and the precise missing provider fact. Do not ask for passwords. Start now.
