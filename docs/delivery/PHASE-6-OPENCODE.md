# OpenCode implementation prompt: LitApp Phase 6

**Historical prompt only.** For current work use [Phase 6.1 OpenCode](PHASE-6.1-OPENCODE.md). Do not start the old queue below.

You are the implementation coordinator for LitApp in E:\tmp\literotica-app. Use the selected DeepSeek 4.1 Flash model for yourself and subagents. Implement Phase 6, not just a plan. Work until all eligible work is implemented and reviewed. Do not stop after each story. Ask only for required decisions, approvals or blockers. Do not install agent plugins or change model configuration.

## Orient and protect the baseline

Read AGENTS.md and its required documents, then docs/design/ACCOUNT-COVERAGE.md, docs/delivery/IMPLEMENTATION-PLAN.md, BACKLOG.md, PHASE-6-ACCEPTANCE.md, TOOLCHAIN.md, HANDOFF.md, PROGRESS.md, READINESS.md and RELEASE-READINESS.md. Read PHASE-5-ACCEPTANCE.md, P5-04-PERFORMANCE.md and LOCAL-DATA-RECOVERY.md before baseline work. Use actual code to check older claims.

Inspect Git status, current branch and existing edits. Use quoted absolute Windows paths for Git, node, npx and uvx, with per-command safe.directory only if necessary. Preserve the owner's planning edits, unrelated files, previous signed APKs, baseline and signing materials. No resets, cleanups, branch rewrites, overwrites or staging unrelated changes. Do not modify AGENTS.md. Show proposed configuration or instruction file contents in full and get approval before applying. Zero new dependencies.

Start with P6-00.1. The Phase 5 reference at planning was 120bc2a, not a required checkout. Verify current state. Do not restart Phase 5. Maintain the four unresolved P5 checks separately. The website walkthrough is evidence of visible UI only, not API authority, mobile sign-in persistence or live acceptance.

## Schedule parallel work

Use the 38 story rows in BACKLOG.md and dependency waves in IMPLEMENTATION-PLAN.md. Build a ready queue from the actual status and Needs columns. One coordinator owns shared files, Git, integration builds and evidence. Use up to three concurrent implementation subagents if available, then a fresh read-only reviewer. If subagents are unavailable, run the same work serially and report this. Never invent agent reviews.

- First run inventory; then host baseline and read-only evidence mapping can proceed together. After baseline, prioritize independent vault policy, capability review and download completeness. Run action policy and quality inventory as capacity permits.
- Each worker receives one story, exact allowed files, interface contract, acceptance tests and forbidden surfaces. Workers must not edit another worker's files, shared files, docs, signing/config or Git state. Use disjoint new components and tests. Return proposed shared-file changes to the coordinator. If two tasks need the same file, serialize those edits even within one wave.
- The coordinator exclusively edits AppState.kt, LiveAccountScreen.kt, MainActivity.kt, LiteroticaApiClient.kt, shared models and navigation. Integrate one change at a time. Never run concurrent builds that share outputs or let multiple agents drive a phone or site. Workers do not access private accounts.
- Before accepting a worker result, inspect its diff and run scoped checks. Have a separate reviewer challenge the combined behavior, particularly late responses, logout, partial copies, display of stale data and unsupported feature claims. Resolve findings and retest. If only evidence is missing, advance independent host work, not dependent broken functionality.

## Product and safety

Prioritize P6-01 session reliability. Reproduce the reported symptom where authorized; do not assume expiry is the cause. Separate restoration errors from absence, expiry and denial. Never store passwords, replay credentials, extract browser data or invent a refresh mechanism. Verify identity independently. Keep current native authorized reads only. Broader capability requires explicit approved scope and evidence; use the matrix's labelled website fallback otherwise. Never scrape HTML, probe endpoints, automate Cloudflare, transfer browser credentials, perform site writes or log member data.

Keep four tabs, Downloads-first Library, reader resume, Find, Contents, existing local queue and list semantics, eligible offline copies and backup compatibility. No private reading epic. Follow UI-BASELINE.md before visible changes. Do not promote a gated render or redesign without approval. Do not silently drop unsupported features or present filtered activity as the full website feed.

## Evidence and finish

For each slice: inspect, implement, test, review, fix and retest. Update BACKLOG.md and PROGRESS.md with honest status, implementation summary, checks and unresolved gates. Keep design, readiness and release documents consistent. Make focused local commits for your own changes only where authorized. No push, distribution, signing, device installation, account use, destructive recovery or system setting changes without explicit approval. Never ask for credentials in chat. Follow PHASE-6-ACCEPTANCE.md for commands and evidence. Real application journeys require approved live data, never samples.

At each wave checkpoint record completed IDs, ownership returned, integration results, blockers and next eligible tasks. Resume from those records after compaction. Batch owner questions. If blocked on the device, finish independent work and prepare a precise manual test list. Do not mark the final review complete on host results alone.

Finish with all 38 story dispositions, session diagnosis with evidence versus hypotheses, actual native versus website coverage, test totals and regressions, candidate identity if built, local changes and commits, open Phase 5 and 6 gates, owner actions and a release recommendation. Begin now.
