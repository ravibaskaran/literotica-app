# LitApp implementation order after 0.4.2

[Ranked stories](BACKLOG.md) define scope and acceptance. [Readiness](READINESS.md) controls distribution. [Progress](PROGRESS.md) records results. No release number, distribution approval or new visual baseline is implied.

## Starting point

0.4.2 / 12 is installed and digest-matched on the Poco. Guest checks are partial, latest signed-in live acceptance is 0.3.2. Keep H-02 v2 SessionOnly, metadata-only backup, page safeguards and the approved [UI baseline](../design/UI-BASELINE.md). Do not reopen waived checks. Text-to-speech is outside scope.

## Execution waves

Priorities govern selection; waves govern dependencies. Start P0 first. Follow a blocked item with the highest eligible independent work. Do not wait on the phone to write tests or silently close a blocked item.

| Wave | Parallel work packages | Integration exit |
|---|---|---|
| 0. Establish evidence | Verify HEAD, actual installed build and capability limits. QA-04 test inventory; inspect existing DL-01 and NA-07 evidence once. Capture baseline QA-02 only if approved. | Record artifact identity, reproducible gaps and external blockers. No speculative endpoint probes. |
| 1. Protect users | Membership: AC-01, AC-02, AC-03 then SI-08. Reader: RD-01, RD-02. Data: DL-02 single-page and QA-03. QA: QA-01, QA-02 and NA-09 with one device operator. | Reproduce findings, verify fixes, record unavailable live checks. QA-03 precedes migrations on real data. Keep REL-01 open. |
| 2. Reading foundations | Reader: RC-01 then RC-02 and RC-03. Offline: OF-01, OF-03; OF-02 only after DL-01. Design: UX-07, UX-08. Library: LB-01 using the agreed resume contract. | One anchor contract and one authoritative local reading model; no changes to download permission, page proof or metadata ownership. |
| 3. Personal reading | Appearance: TY-01 then TY-02. Library: LB-02. Membership: AC-04 and separately gated NA-07. Navigation: FN-01, FN-02 after RC-02. | Test reflow, local/website isolation and return from every jump. Serialize readers of changed layout contracts behind their owner. |
| 4. Local enhancements | Discovery: DS-01, DS-02 using existing estimates. Journal: JR-01 then JR-02. Insights: IN-01 then IN-02; integrate calibrated estimates last. | Test opt-out, deletion, migration and export boundaries. No cross-account imports. No telemetry. |
| 5. Candidate decision | Independent diff review, repair, recheck, host chain and approved exact-build device checks. Reconcile all P0 outcomes including NA-09, DL-02, QA-01 to QA-04, RD-01 and RD-02. | REL-01 is evaluated per candidate, not granted by completing the roadmap. List blockers and remaining optional scope separately. |

## Ownership and evidence

- Coordinator owns AppState.kt, Screens.kt, shared navigation, schema/version sequencing, JNI contracts, build configuration, integration, docs, device and Git. Assign each other file to one writer per wave. Serialize shared Reader and design primitives changes. No parallel Gradle or database migration writers.
- Before UI work name the registry row and paired references. Use approved components and reserve owner sign-off for genuinely new design directions. No retroactive visual pass. Preserve Reader calm and downloads-first Library.
- Agree data contracts before parallel consumers: stable work/revision/anchor identity, member generation, query context, complete versus partial coverage, estimate provenance. For schema changes require old-database migration, failure rollback and backup compatibility tests. Do not add sensitive data to exports by default.
- Each story needs a failing reproduction or identified gap, focused tests, production integration, independent review and evidence by environment. Mark host-only or partial explicitly. Do not transfer passes across builds. Capture safe outcomes, not private materials.
- Keep scratch in ignored project-local `.cache/reader-run/`. Use [Toolchain](TOOLCHAIN.md). Obtain required approvals before changes to configuration, dependencies, device settings, signing, installs, destructive actions or publishing.
