# Implementation plan

## Account recovery, active implementation plan

Target: working native sign-in, a useful member home, persistent sessions and unambiguous sign-out. [Account audit](ACCOUNT-UX-AUDIT.md) defines states and proof. [Backlog](BACKLOG.md) owns acceptance. [OpenCode handoff](ACCOUNT-UX-OPENCODE.md) replaces the broader prompt for this run only.

| Wave | Stories | Integration decision |
|---|---|---|
| 1 | AC-01, AC-02, AC-10 | In parallel, review provider evidence, model vault presence and repair website return/errors. Freeze state/action interfaces before touching shared callers. |
| 2 | AC-03, AC-04, AC-05 | Deliver the guest/removal and logout fixes regardless of provider outcome. Add fresh login only with affirmative evidence. Merge local and active commands before connecting the form. |
| 3 | AC-06, AC-07, AC-08, AC-09 | After fresh proof, separate restore, rejection handling, challenge recovery and member navigation. Missing restart support blocks restore, not session-only login. |
| 4 | AC-11 | Integrate and repeat the entire cycle on the candidate. Start regression tests in each wave, do not defer them to wave 4. |

**Stop rule:** If AC-01 cannot establish a provider-supported identity source, record exactly what is missing and ask for provider documentation or an explicit product decision to retain guest-only scope. Do not weaken identity policy. Continue independent repairs and host coverage. A negative investigation does not unblock AC-05. Do not mark A-03/A-04 or release gates passed on copy changes. Multi-page work is unchanged and out of this run.

The [requirements](../design/REQUIREMENTS-RESET.md), [UI baseline](../design/UI-BASELINE.md) and [readiness gates](READINESS.md) remain in force.

## Phase 6.2: Native login and multi-page recovery

**Original Phase 6.2 priority:** unblock the two original journeys without treating a disabled feature as a fix. [12 stories](BACKLOG.md) · [Technical investigation and decision gates](PHASE-6.2-CONTRACTS.md) · [Acceptance](PHASE-6.2-ACCEPTANCE.md) · [OpenCode execution prompt](PHASE-6.2-OPENCODE.md).

Preflight: preserve all existing work and candidates, verify current state, establish host baseline and assign file owners. Check previous evidence before requesting anything. Use the table as a work queue, not a global barrier. A blocked account track must not stall downloads, or vice versa.

| Wave | Eligible work | Integration check |
|---|---|---|
| 1 | A-01, V-01, D-01 | Three independent workers: auth evidence, process-scoped ownership, page evidence. Freeze interfaces and agree on non-sensitive outcome types. |
| 2 | A-02, D-02, D-04 | Ship-safe Account guard, isolated parser and recovery UI. Coordinator integrates shared files. Unknown server capabilities stay disabled. |
| 3 | A-03, D-03, Q-01 | Activate each production adapter only after its own evidence gate. Run independent negative-path and wiring review regardless of external blockers. |
| 4 | A-04 | Restore and reauthenticate using only supported mechanisms. In parallel verify download persistence, isolation and regression cases. |
| 5 | Q-02 | Run approved candidate tests for available tracks separately; require both for completion. |
| 6 | Q-03 | Reconcile the tested artifact and report go/no-go. Preserve blocked rows, no implicit distribution. |

**Ownership:** coordinator owns AppState.kt, MainActivity.kt, LiteroticaApiClient.kt, LiveAccountScreen.kt, shared models, navigation, build/config, evidence, Git and physical device. Workers own assigned non-overlapping policy, coordinator, resolver and test files only. Workers submit proposed integration edits for shared paths. Serialize builds, account sessions and device testing. Reviewers must not sign off their own changes.

**Dependencies:** a completed investigation can conclude unknown. That permits guardrails, recovery, production seams and tests, not turning on an unverified adapter. Record a specific provider question or decision, continue all other work and prepare a provisional host report. Phase 6.1 H-02 and H-03, H-08, H-09 stay subject to these gates. No new dependencies, credentials in logs, website writes, guessed routes, refresh assumptions or unapproved scope change.

## Phase 6.1: Release hardening (historical schedule)

Earlier [Phase 6.1 regression matrix](PHASE-6.1-ACCEPTANCE.md) and historical schedule follow. Do not restart old waves.

**Preflight:** inspect Git and pending edits, establish a read-only baseline at the current revision, identify the saved 0.2.0 candidate and preserve all existing APKs before builds. Start a test ledger and agree on the session generation, identity outcome, vault invalidation and request ownership interfaces before parallel edits. Use existing dependencies and UI references. No feature expansion, new transport, redesign, configuration change or signing authority is implied.

| Wave | Stories | Safe parallel work | Integration gate |
|---|---|---|---|
| 1 | H-01, H-02, H-03 | Worker A: download sequence and queue tests. B: identity policy and approved contract review. C: vault durability and ordering tests. | Coordinator wires the production queue, serializes session and vault changes, and verifies no fallback to list-as-identity. |
| 2 | H-04, H-05, H-07 | A: request ownership and cancellation. B: pending route state after H-02/H-03. C: action policy and isolated public UI files. | Integrate lifecycle handling before route callbacks. Merge UI wiring serially. H-04 and H-07 can start sooner when slots free. |
| 3 | H-06 | Integrate section retry after H-02/H-04. Other workers can trace call sites and prepare independent regression cases. | Recheck session invalidation versus section-local errors. |
| 4 | H-08 | Split review into download/storage, auth/concurrency and navigation/actions. Reviewers must not approve their own patches. | Reproduce failures at the runtime boundary, resolve findings, rerun scoped checks. |
| 5 | H-09 | Coordinator alone runs integrated builds and candidate verification. Reviewer checks results and evidence. | Host report first; signed-device, live, performance and final decision remain separate. |

**Scheduling rule:** waves are conservative. Dispatch by backlog prerequisites and exclusive file ownership. At most three workers; one coordinator owns AppState.kt, LiveAccountScreen.kt, MainActivity.kt, LiteroticaApiClient.kt, shared models, navigation, docs, Git, build outputs and device access. Workers propose integration changes rather than editing shared files. Reassign conflicting paths or run serially. Start tests alongside fixes; H-08 is the aggregate review, not permission to delay tests. Only move past a prerequisite when its required behavior works. A missing external identity contract permits safe-state work and tests, not claims of verified login. Run available checks and report partial evidence even if final gates are blocked.

## Phase 6: Member experience and product maturity (historical schedule)

The schedule below describes the original 38 Phase 6 stories. Preserve their [acceptance protocol](PHASE-6-ACCEPTANCE.md) alongside Phase 6.1. Do not restart the original waves.

Priority: restore a valid session safely, isolate accounts, then build a reader-first Account destination. Preserve the four tabs, Downloads-first Library, existing offline eligibility and manual recovery. Do not couple public reading to member service availability. No new dependencies, native website mutations, background polling, private reading epic or redesign approval.

| Epic | Stories | Delivery outcome |
|---|---:|---|
| P6-00 Baseline and carry-forward | 3 | Lock the current candidate and distinguish unfinished tests from new work. |
| P6-01 Session reliability | 5 | A returning member keeps a valid login and understands when sign-in is necessary. |
| P6-02 Member capability contracts | 3 | Every destination has a supported data source or a clearly labelled browser handoff. |
| P6-03 Member Hub | 4 | Account becomes the starting point for a returning reader without adding a tab. |
| P6-04 Website collections | 4 | Find Favorites, Read Later and supported custom lists without confusing them with device lists. |
| P6-05 Activity and following | 5 | Discover new stories without misrepresenting a partial feed as all activity. |
| P6-06 Unified reading journey | 4 | Read, save locally and return to the same place from every supported source. |
| P6-07 Creator, settings and help | 3 | Make website tools easy to reach without handling drafts or private settings. |
| P6-08 Integrity and maintainability | 4 | Close audit risks without changing the existing storage or signing contract unnecessarily. |
| P6-09 Integrated acceptance | 3 | Prove the combined build, record gaps and keep distribution separate. |

### Parallel schedule

These waves are a conservative topological schedule, not permission to edit the same files. Short IDs use P6-. The coordinator can start a later independent task once its exact prerequisites are integrated. Give P6-01 priority over noncritical polish.

| Wave | Eligible slices after previous waves |
|---|---|
| 1 | 00.1 |
| 2 | 00.2, 00.3 |
| 3 | 01.1, 02.1, 06.1, 08.1, 08.3 |
| 4 | 01.2, 02.2, 06.2 |
| 5 | 01.3, 01.4, 02.3 |
| 6 | 01.5, 03.1, 04.1, 05.1 |
| 7 | 03.2, 08.2 |
| 8 | 03.3, 07.1, 07.2, 07.3 |
| 9 | 03.4, 04.2, 05.2, 05.4 |
| 10 | 04.3, 05.3, 05.5 |
| 11 | 04.4 |
| 12 | 06.3 |
| 13 | 06.4 |
| 14 | 08.4, 09.1 |
| 15 | 09.2 |
| 16 | 09.3 |

**Ownership:** one coordinator owns AppState.kt, MainActivity.kt, LiveAccountScreen.kt, LiteroticaApiClient.kt, navigation, build/signing, Git and delivery docs. Delegate pure session policy, capability mapping, download validation, component UI and test files on disjoint paths. Agree on interfaces first. A worker needing a shared change returns a proposed diff to the coordinator. Serialize account state changes, shared UI wiring and host builds. Use a separate read-only reviewer after merges. No competing writers or independent pushes.

**Gates:** P6-00.1 precedes builds. P6-02 establishes support, not new authority. Where a contract is unavailable use only the specified website alternative. Independent device evidence may stay pending while host work advances. P6-09.1 can run alongside measurement preparation, but freeze the candidate before final timings. P6-09.2 requires the actual results; P6-09.3 cannot close early. Never recategorize older evidence as a new build pass.

## Earlier implementation and evidence

## Phase 5: Reading experience and reliability (host implemented, device gates open)

See [Phase 5 statuses](BACKLOG.md) for outstanding gates. The [acceptance protocol](PHASE-5-ACCEPTANCE.md) applies to every story. This is a follow-on roadmap, not a revision of previous release results. No private reading epic (P5-03); keep the original IDs.

| Order | Epic | Primary work | Exit |
|---|---|---|---|
| 1 | P5-00 Baseline | Candidate inventory, device, live and timing evidence | Prior gates mapped; gaps explicitly assigned |
| 2 | P5-01 Offline reliability | Kotlin acquisition, Rust/SQLite publication, queue and storage UI | Only complete eligible copies survive offline |
| 3 | P5-02 Discovery | StorySearch, SearchScreens, local preferences and validated Android share intake | Repeatable searches, reversible filters and safe native open |
| 4 | P5-04 Progressive Reader | API page reads, AppState, ReaderWindowModel and stable anchors | Useful text earlier without partial downloads or tool regressions |
| 5 | P5-05 Continuity | Local progress, ordered series, queue and Library surfaces | One-tap return and relevant local suggestions |
| 6 | P5-06 Acceptance | Host, signed device, real service and documentation checks | Evidence reconciled, separate owner distribution decision |

**Execution rule:** work in table order, one story at a time. Dependencies require verified implementation of the prerequisite behavior. If only phone, service, signing or owner evidence is missing, mark that gate pending and continue independent host work. Never skip a failed functional prerequisite. Capture 00.3 before replacing the baseline, or preserve a reproducible baseline artifact and defer comparison. P5-06.2 and final acceptance require actual evidence, not pending statuses. If a critical defect appears, fix and retest the affected slice before extending it.

**Scope controls:** keep the existing UI registry, four tabs, Downloads default, Android/Rust split, source boundaries and manual backup policy. No site mutations, private reading project, cloud synchronisation, telemetry or redesign. Estimates from the product assessment are not delivery commitments.

## Phase 1: Launch V1 implementation

| Work unit | Entry and implementation | Exit gate |
|---|---|---|
| 1. Local correctness | RR-01 connects passive prose scrolling to the existing Rust anchor store. RR-02 retains the host-tested local staging and removal core; verify real eligible offline save only after approval of the supported source and acquisition/retention scope. Do not add a sample download flow. | Resume after restart/reflow. A failed download doesn't alter the last complete copy; removing a copy doesn't erase reading data. |
| 2. Public behavior and folded UI | RR-03, RR-04, RR-05: live Search modes, Top/New/Random, Popular tags, series/author and Similar stories in native Compose surfaces. | Deterministic paging, bounded requests, useful error states and preserved Back navigation. |
| 3. Backup and restore | RR-06 core codec/import transaction can start independently. Approve the Privacy/storage entry, then wire user-selected files and restore preview. | Backup round-trip, invalid/cancel/interruption rollback and upgrade/signing-channel recovery verified. Include real download text only under approved export terms. |
| 4. Verify permissions independently | RR-07 public catalogue/search/reader/discovery; RR-08 supported authorization and member reads; RR-09 acquisition, retention and export policy. Documentation/evidence only under current rules; parallel to local work. | Approved supported contracts, sanitized evidence and exact rule/manifest changes. Website pages, copied browser sessions, Flutter endpoints and sample success cannot satisfy these gates. |
| 5. Wire approved live adapters | RR-10 public first; RR-11 scoped identity, Activity and Lists next; RR-12 eligible live acquisition after its policy gate. Reuse native UI and local Rust storage. | Real data proves public/member reading, query/paging, isolated account state, offline acquisition and safe recovery. No website writes. |
| 6. Verify and sign | RR-13 on intended signed artifact; host, device and live evidence separate. Complete accessibility, backup recovery and publication review. | Every required launch story has observed evidence. Missing source, permissions or device evidence holds launch; owner approval is required to change scope. |

**Current gate: final handset and live verification (`RR-12` / `RR-13` / `DE-08` / `UI-07` / `P4-09`).** Phases 1 through 4, adaptive editorial launcher icon, and release keystore signing (`litapp-arm64-v8a-signed.apk`, `3.74 MB`, `3A8401A9...`) are complete on host (built at `2fb5a42`, code `34d037d`). Remaining before Launch V1: exercise a substitute eligible downloadable work on device (`RR-02`/`RR-09`/`RR-12`), verify published-story Activity and Cloudflare `"Verify in app"` if triggered (`RR-11`), verify live Phase 4 responses (8 languages, comments, series metadata, Story Spinner, Random Authors, Author external links, Help & Archives), and run signed install/upgrade + `392 x 816 dp` visual/a11y checks on handset. Follow [Readiness](READINESS.md) and record observed device/live results in [Progress](PROGRESS.md).

## Phase 2 · Discovery Expansion (`DE-01`–`DE-08`, host-implemented & signed 2026-12-20)

Owner-approved scope (keeping the 4-tab bottom bar unchanged). All endpoint contracts and caveats are verified in [Public source](PUBLIC-FOCUS-SOURCE.md). Host QA (`36/36` Android tests) and signed `arm64-v8a` APK (`8E7C0958...`) are complete at `292fb11`; handset smoke/visual checks remain open.

| Work unit | Stories | Dependencies | Exit gate |
|---|---|---|---|
| 1. Shared infra & Browse shortcuts | `DE-01`: `LivePeriod`, submission metric fields, `EndpointConfig` consistency, in-memory TTL cache + cancellation, and Browse 4-chip row (**Top stories**, **Tags**, **Contests**, **Authors**). | None (reuses existing `apiV3BaseUrl` and `CloudflareVerifyScreen`). | Clean compile, unit tests for new model parsers and TTL cache, and paired light/dark visual check at `392 x 816 dp`. |
| 2. Category Rankings (Top Rated, Most Read, Most Favorited) | `DE-02` (`stories/popular/{categoryId}` API + paging/dedupe) and `DE-03` (mode/period chips, transparent client-side metric sorting, `categoryId = 0` **Top stories** entry, row metrics). | `DE-01`. | Mode/period switching cancels stale calls, shows honest `today = 0` empty state, labels client-side slice sorting clearly, and preserves state on Reader → Back. |
| 3. Top Tags Hub & Date Filter | `DE-04` (period-aware `tagsportal/top` + `meta.period_checks` + local search over 500 tags + multi-tag selection handoff to `where="tags"`). | `DE-01`. | Single-tap tag jump and 2+ multi-tag selection both work; `period_checks` hides/explains unavailable periods; Back preserves Tags Hub state. |
| 4. Authors Hub | `DE-05` (`authors/top`, `authors/new`, `search/members` API + models) and `DE-06` (`AuthorsHubScreen` tabs + `LiveAuthorScreen` return-route preservation). | `DE-01`. | `Top` omits unstable `period="all"`, `Find authors` guards blank `q`, `sex` filter verified, and Back from `LiveAuthorScreen` returns to `AuthorsHub` (or `Details` when opened from Details). |
| 5. Contests Hub & Badges | `DE-07` (`contest_winner` / `contests` badges on Details & rows, `ContestsScreen` backed by `search/stories?winner=true`, and pinned browser link to `https://www.literotica.com/contests/`). | `DE-01`. | Category/sort filtering and pagination work for Contest winners; pinned browser handoff leaves no writes in LitApp and Back preserves screen state. |
| 6. QA, Device Visuals & Release | `DE-08`: host unit tests, `lintVitalRelease`, lean `arm64-v8a` build + re-sign with existing keystore, and `392 x 816 dp` light/dark/`200%`/landscape/TalkBack verification. | `DE-02`–`DE-07`. | Host QA and signed APK done; handset verification open. |

## Phase 3 · Editorial UI Redesign, Chicklets & Layout Density (`UI-01`–`UI-07`, host-implemented & signed at `d5d121a`)

All 7 slices implemented (`24b273c`–`3d6d273`), `40/40` Android unit tests green (including WCAG AA chicklet contrast), `lintDebug`/`lintVitalRelease`/`minifyReleaseWithR8`/`assembleRelease` green, and signed APK ready (`1E3E54B2E6F5C1361F94C6C303922593E83CD036CD5976CE4908647B31964B41`). Handset `392 x 816 dp` visual checks remain open.

## Phase 4 · Feature Completeness (`P4-01`–`P4-09`, host-implemented & signed at `2fb5a42` / code `34d037d`)

All 9 slices implemented (`4773ef0`, `7fe49ac`, `9a5b01e`, `bfb11b4`, `05a86fc`, `08c0082`, `968c3ce`, `f70f09c`, cleanup `34d037d`), `86/86` Android unit tests green (22 suites), `cargo fmt` / `lintDebug` (0 errors) / `lintVitalRelease` / `minifyReleaseWithR8` / `assembleRelease` green, and signed APK ready (`3A8401A96D3674B6D1CEDA201E20397199C489B5D9A5571EF4A5A82799B717DF`, `3.74 MB`). Full API contracts and verified `404`/`405` absent routes live in [Public source](PUBLIC-FOCUS-SOURCE.md); acceptance criteria live in [Backlog](BACKLOG.md); visual specs live in [UI-BASELINE.md](../design/UI-BASELINE.md). **No HTML scraping; zero new dependencies.** Handset `392 x 816 dp` visual/a11y and live checks remain open.

| Work unit | Stories | Dependencies | Exit gate |
|---|---|---|---|
| 1. 8 Languages | `P4-01`: `LitLanguage` (`1..8`), synchronous persistence in `ThemeStore`, thread into Categories (`submission_count`), Tags, Search; native-script-first `LanguageSheet.kt`. | None. | Unit tests green; switching language reloads Browse/Tags and clears stale feed/search caches cleanly. |
| 2. Global New Stories & Page Jump | `P4-02`: `fetchNewStories(page)` (`api/3/stories/new`) + `NewStoriesScreen.kt` with numeric Page # jump and Back preservation. | `P4-01`. | Parser/clamp tests green; stale requests cancelled. |
| 3. Reader Quick Sheet & Story Comments | `P4-03` (`ReaderQuickSheet.kt`: `Info`, `Tags`, `Series` + `Next Part`, `Share`, inline Author, Page # jump) then `P4-04` (`fetchStoryComments`, `StoryCommentsScreen.kt`, anonymous-safe, client `date` sort, browser handoff). | None (`P4-04` follows `P4-03`). | Never disturbs RR-01 resume anchor; anonymous comment & date-sort tests green. |
| 4. Series Meta, Story Spinner & Random Authors | `P4-05` (`fetchSeriesMeta` `api/3/series/<id>`), `P4-06` (category `submission_count`, Story Spinner via `random=yes`, `fetchRandomAuthors`, `Random` tab in `AuthorsHubScreen`). | `P4-01` for `P4-06`. | Unit tests green; zero fake counts; non-fatal meta fetch. |
| 5. Author Profile Extras & Help/Editorial Hub | `P4-07` (`LiveAuthorScreen` existing stats/bio/external handoffs) and `P4-08` (`HelpAndEditorialScreen.kt` grouping Series Dir, Comments Hub, Contests Archives, FAQ 8 categories, Writer's Resources, TOS/DMCA/2257, Report, Books via `openPinnedSiteBrowser`). | None. | Zero scraped HTML; all browser links pinned HTTPS (except explicit external homepage prompt). |
| 6. Deprecation Cleanup, QA & Release | `P4-09`: `AutoMirrored` cleanup in remaining 5 UI files (`Contents`, `Find`, `History`, `Offline`, `SaveDestination`), full host tests/lint/R8/release build + `.\tools\sign_release.ps1 -Force`, update `PROGRESS.md`/`READINESS.md`, push `main`. | `P4-01`–`P4-08`. | All host tests green, signed APK updated in `.cache/release/`, `git status` clean. |

**Status:** Host implementation, independent QA, distribution audit, and re-sign complete. Keep handset checks explicitly open until run on device.
