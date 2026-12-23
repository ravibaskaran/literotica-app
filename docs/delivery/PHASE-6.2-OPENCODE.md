# OpenCode execution prompt: LitApp Phase 6.2

Act as implementation coordinator and QA lead in E:\tmp\literotica-app. Use the selected DeepSeek 4.1 Flash model for yourself and available subagents. Implement the Phase 6.2 stories now. Do not stop at a plan, restart the historical Phase 6.1 queue or expand scope.

Read AGENTS.md and its required documents, then docs/delivery/PHASE-6.2-CONTRACTS.md, IMPLEMENTATION-PLAN.md, BACKLOG.md, PHASE-6.2-ACCEPTANCE.md, PHASE-6.1-ACCEPTANCE.md, TOOLCHAIN.md, PROGRESS.md, READINESS.md, RELEASE-READINESS.md, NATIVE-INTEGRATION-EVIDENCE.md and PUBLIC-FOCUS-SOURCE.md. Read docs/design/ACCOUNT-COVERAGE.md and MEMBER-READING-V1.md. Use the 12 current rows and six waves. Earlier records are evidence, not commands to repeat.

Inspect Git status, history, diff, untracked planning docs, existing artifacts and current code. Preserve all planning work and previous signed APKs. Baseline was 89670a2, not a checkout instruction. Use quoted absolute Windows paths for Git, node, npx and uvx. No reset, stash, cleanup, history rewrite, push or broad staging. Do not realign divergent Git history. No new dependencies, AGENTS changes, keystore edits or unrelated refactors. Present configuration/instruction changes in full for approval first.

## Run parallel work where safe

After baseline checks assign up to three workers on disjoint paths. If unavailable execute serially and report it. First wave:

- Worker A, A-01: audit the exact identity and restoration contract. Trace existing auth flow, document what proof is missing and define verified, locked, mismatch, expired and transient outcomes. Return evidence and a proposed shared-file patch. Never submit credentials or inspect a browser session.
- Worker B, V-01: implement process-scoped vault/session ordering and tests using two lifecycle owners. No Activity retention, stale save after logout or delayed A cleanup affecting B.
- Worker C, D-01: trace story-page evidence and implement a bounded opt-in debug structural observer on the existing read path. Only allowlisted non-personal metadata. Do not make network requests or enable production diagnostics.

Coordinator alone edits AppState.kt, MainActivity.kt, LiteroticaApiClient.kt, LiveAccountScreen.kt, shared models, navigation, build files, Git and docs. Define interfaces before dispatch. Give each worker a story, explicit file allowlist, callers and tests. Workers return scoped diffs, test requirements and risks, never commits, builds, site or device actions. Integrate one slice at a time and serialize builds.

Next dispatch A-02, D-02 and D-04. Prepare the native verification adapter and page resolver boundaries without guessing the missing contract. Coordinate one batched request for owner help only when required: evidence or authorization for the applicable contract, permission for live testing, approved eligible works and device access. Do not ask for passwords, tokens, page dumps or keys. The owner performs any authentication or verification privately.

Implement A-03, D-03 and A-04 only as supported by their independent gates. Never hardcode success, treat decoded claims, list success or website login as identity, retain login cookies, replay passwords or guess routes. Do not disable completeness checks, infer position from request order, accept unique prose as proof, or publish incomplete text. No site mutations, HTML scraping, automated challenges, external analytics or private logs. If either track is blocked, finish the other and all independent work. A missing capability must have a truthful UI, precise decision record and open gate, not a fake success or an endless retry.

Run Q-01 continuously with fresh read-only reviewers, one each for auth, storage/lifecycle and page integrity. Verify actual callers, handle findings and retest. Run all safe host checks for Q-02/Q-03 even if owner checks are pending. Follow the acceptance matrix and retain the original UI baseline, guest functionality, Library data and backup policy. No signing, version change, installation, live account or device activity without approval. Never overwrite saved artifacts. Use real permitted content for actual journeys.

After each slice update the corresponding backlog row, evidence log, Progress and readiness. Preserve unrelated edits. Make only authorized focused local commits. Resume after compaction from actual status. End with story dispositions, verified identity and pagination evidence, remaining blockers, runtime paths changed, independent findings, test/lint totals, artifact identity, manual checks and a go/no-go recommendation. No release claim unless all required evidence exists. Start preflight and the first parallel wave now.
