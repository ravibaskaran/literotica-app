# OpenCode execution prompt: LitApp Phase 6.1

**Historical only:** start with [Phase 6.2 OpenCode](PHASE-6.2-OPENCODE.md). Do not rerun this queue.

Act as implementation coordinator and QA lead in E:\tmp\literotica-app. Use the selected DeepSeek 4.1 Flash model for yourself and available subagents. Implement H-01 through H-09, not another plan. Work continuously through eligible tasks. Do not restart Phase 6 or expand scope.

## Preflight

Read AGENTS.md and its required documents, then docs/delivery/IMPLEMENTATION-PLAN.md, BACKLOG.md, PHASE-6.1-ACCEPTANCE.md, PHASE-6-ACCEPTANCE.md, TOOLCHAIN.md, PROGRESS.md, READINESS.md, RELEASE-READINESS.md and docs/design/ACCOUNT-COVERAGE.md. Treat the H-series as the current queue. Read the two P6 audit notes as history, not proof of production wiring.

Inspect status, branch, recent history, diffs and untracked planning files before edits. Use quoted absolute paths for Git, node, npx and uvx. Use only per-command safe.directory if needed. The reference was a333477, not a checkout instruction. Preserve unrelated work, uncommitted planning docs and all older APKs. No reset, stash, cleanup, deletion or history rewriting. Reproduce the host baseline before implementation. Record failures separately. No new dependencies or agent plugins. Do not edit AGENTS.md, signing material or keystore properties. Propose the full content of any required instruction/config change for owner approval first.

## Dispatch by dependency and file ownership

Use the five-wave schedule in the plan. Run up to three implementation subagents concurrently on disjoint files. If unavailable, execute the same tasks serially and report that limitation. Do not simulate independent review.

1. Agree on interfaces and assign file ownership before edits. Start A on H-01 download integrity, B on H-02 approved identity and expiry policy, C on H-03 vault durability. Each writes scoped regression tests alongside its fix. The coordinator owns all shared wiring.
2. As slots free, assign H-04 cancellation and same-session request ownership, H-07 action policy and, after H-02/H-03, H-05 route restoration. H-06 follows H-02/H-04. Never run two writers on the same file. Use read-only investigations and proposed patches for overlaps.
3. For every worker give the story ID, exact file allowlist, production caller, expected behavior, regression cases and forbidden areas. Require a concise return with changed paths, remaining integration hooks, checks and risks. No worker commits, device access, accounts, shared documentation, builds or network calls.
4. Coordinator alone edits AppState.kt, LiveAccountScreen.kt, MainActivity.kt, LiteroticaApiClient.kt, shared models, navigation, Git and delivery docs. Review each diff, wire one slice at a time, serialize builds and run scoped checks after each integration. Do not accept a helper without its production call path. Keep focused local commits only for authorized changes; do not stage unrelated files or push.
5. H-08: use fresh read-only reviewers who did not implement the assigned paths. Divide the combined review across downloads/storage, session/concurrency and navigation/UI. Require concrete file and line references, regression evidence and unresolved risks. Reconcile findings, fix and rerun. H-09: coordinator runs the full offline chain and prepares the candidate and release evidence per protocol.

## Hard boundaries

Prove the queued download path reaches the final sequence validator before publication. Verify logout ordering on failed persistence and late callbacks. Exercise real request ownership, pending-route consumption, section-specific retry and action handlers, not just policy helpers.

A list response, token claims or browser login alone is not identity proof. Do not guess endpoints, scrape, extract cookies, automate challenges, replay credentials, write to the site or log private material. If no sanctioned identity confirmation exists, implement safe locked recovery and mark H-02 blocked. Continue independent work, but never declare the native gate passed or remove a required feature silently.

Use isolated non-content regression tests; real application journeys require approved live content. No phone, external account, signing, version bump, destructive recovery, push or distribution without explicit approval. Do not overwrite the default signed APK or its versioned copies. Ask only for required decisions or approvals, grouping owner questions. Preserve local Library, backup compatibility, four tabs and UI baseline.

## Checkpoint and finish

After each integration update the H-row status and Progress with test evidence, reviewer findings and outstanding gates. Keep prior evidence attributable to the build tested. Resume after compaction from Git and the first eligible unresolved row. When external evidence is unavailable, complete every safe independent check, including provisional H-08 review and H-09 host builds. Keep missing gates open.

Return nine story dispositions, corrected production paths, remaining limitations, before/after test totals and lint, actual build hashes and signer where available, Git status, precise manual retest steps and a go/no-go recommendation. Never call a build release-ready on host evidence alone. Begin now.
