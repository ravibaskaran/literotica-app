# LitApp production readiness audit

Act as release audit lead in E:\tmp\literotica-app, main. Use DeepSeek 4.1 Flash 1214 for the orchestrator and parallel subagents. Resolve the configured model ID, never guess it or silently substitute. If unavailable, report the limitation. Work to a decision, not a new version.

## Scope and evidence

1. Read AGENTS.md and its required design and delivery documents, then HANDOFF, TOOLCHAIN, docs/design/SESSION-PERSISTENCE-REVIEW.md and the current README. Verify branch, worktree, local HEAD, origin/main, live GitHub main and public GitLab mirror separately. Note any mirror lag. Protect unrelated files. Stop writes on divergent history.
2. Audit TWO targets separately: signed 0.6.9 (44), source e43d1beb7ce7a367e37f6d519c1d8c12a95a39f6, APK SHA-256 A86C81438A53F4380CEFEA3681922B8546F4D8730DE1F02FD3E5351945C3CFC5; and current main including unbuilt Settings > About. Diff from freeze. Inspect existing 069 logs, sidecars, preflight and smoke notes locally if available. Verify artifact identity read-only. Missing evidence is UNKNOWN, not a failure or pass. Do not transfer evidence across commits or infer a clean install from an upgrade.
3. Default STATIC ONLY. No Gradle, Cargo build/test, CI dispatch, APK creation, version bump, signing, ADB, emulator, device, live service requests, account actions, age confirmation or private-data inspection. Public project, policy and dependency metadata reads are fine. No secrets, personal paths, queries, histories or account details in reports. Do not install tools or change configuration.
4. Owner targets F-Droid and comparable independent channels, not Google Play. App code MIT OR Apache-2.0; third-party rights excluded. GitHub is upstream. GitLab is an automatic mirror and public source link, never push or edit its repository directly.

## Parallel read-only review

Launch these independent workers concurrently, queue in waves if needed. Each returns at most five ranked findings plus coverage, evidence gaps and linked file:line references at the target revision. No worker writes files, operates remotes or builds. The lead owns edits.

A. Sessions and privacy. Trace opt-in versus session-only, encrypted persistence, restart, expiry, malformed expiry, transient retry, rejection, sign-out and Library preservation. Trace duplicated recovery text B2 and verify B3/B4 from original notes. Distinguish an expired session from actual data loss. Do not claim renewal or infer a cause from a sign-in form. Check redaction, backup exclusions, Autofill and Android backup rules.

B. Provider and network boundaries. Trace actual AppState dispatch, explicit one-tap switch/confirm with valid visible query, no passive sends, stale responses, withdrawal, local-only age gate and scope changes. Fresh verified sign-in rotates even for the same account; cold revalidation preserves. Inspect bounded routes, HTTPS, fallback, redirects, credential isolation, challenge handling, error recovery and cancellation. Do not treat a harness as a live wire count. Investigate the transient Browse failure without assuming a cause.

C. Library, Reader and reliability. Review migrations, interrupted downloads, offline reads, v2 export permission for exact work/revision, stale/denied grants, restore validation and failure atomicity. Trace position restoration, paged disclosure constraints, large libraries, blocking UI work, pagination, narration lifecycle and offline failures. Check Rust/JNI errors and release shrinking assumptions.

D. UI and accessibility. Audit guest and signed-in navigation, Settings, About external link and fallback, Reader, Listen, Search and Account against UI-BASELINE. Review focus, semantics, wrapping, touch targets, dark contrast and narrow layouts. Leave 392 x 816 dp at 150% light/dark, full visual, TalkBack and password-manager acceptance OPEN without exact evidence. Static checks are not renders.

E. Distribution. Read current official policies, cite dated URLs and distinguish requirements from recommendations:
https://f-droid.org/en/docs/Inclusion_Policy/
https://f-droid.org/en/docs/Anti-Features/
https://f-droid.org/en/docs/Submitting_to_F-Droid_Quick_Start_Guide/
Check adult-content eligibility and disclosure, non-free network services, optional Google speech dependency versus bundled code, service terms, attribution, fonts/icons, dependencies, licence provenance, anti-features, source access, issue tracker, privacy policy and listing metadata. Compare main F-Droid with one realistic alternative under its own published rules. Flag unknowns for maintainers, never assume eligibility or redistribute stories. No submission.

F. Release engineering. Compare host-ci.yml, Gradle and Cargo inputs, wrappers, lockfiles, Linux clean-source build steps, native staging, ABI/API coverage, 16 KB alignment, binary provenance, verification, signing and updates. Distinguish repeatable instructions from proven reproducible builds. Evaluate repository signing versus developer signing and update continuity without touching keys. Identify exact missing metadata, source refs and recipe steps. No tags or publication.

## Decision and completion

Cross-check every proposed blocker against production code and counterevidence. Have a fresh independent QA worker challenge the top findings and verdicts before recording them. A material defect needs a credible reachable path to privacy or consent breach, data loss, crash, broken primary workflow or unusable installation. A cosmetic issue, untested gate, packaging task or expired session alone is not one. If confirmed, document trigger, impact, smallest fix and regression proof; pause for owner approval before code changes, build or any device action. Continue unrelated audit work.

Create or update docs/delivery/PRODUCTION-READINESS.md with separate GO / CONDITIONAL / NO-GO verdicts for the exact candidate, current source and each distribution channel. Include a coverage matrix, evidence type (static, host, device, live), commit, confidence, risk, mitigation and residual owner decisions. Do not mark a required open gate passed. Update existing PRD stories in BACKLOG, IMPLEMENTATION-PLAN, READINESS, PROGRESS and HANDOFF without duplicating evidence. Each open item needs priority, dependency, acceptance criteria and smallest next check. Preserve history. Correct README only for verified discrepancies.

Check links, whitespace, scoped diff, accidental machine data and secrets. Return a proposed docs-only commit and ask before changing shared systems. If approved, fast-forward GitHub main only using the approved workflow, with [skip ci] when no build is allowed. Verify local, origin, live upstream and GitLab mirror SHA plus README blob independently. Report lag, never force, branch, prune, delete, tag, publish, upload, modify mirror settings or grant REL-01.

Finish with a short executive decision, ranked blockers versus optional improvements, checks actually performed, docs changed, decisions required, and one copy-ready Codex continuation prompt with exact revisions, evidence paths, remaining gates and authorised next step.
