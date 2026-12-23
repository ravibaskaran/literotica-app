# Implementation plan

**Launch V1 requires real live public and authorized member journeys plus verified device backup/restore.** Phase 1 (`RR-01`–`RR-12`), Phase 2 Discovery Expansion (`DE-01`–`DE-08`), Phase 3 Editorial UI Redesign & Layout Density (`UI-01`–`UI-07`), and Phase 4 Feature Completeness (`P4-01`–`P4-09`) are implemented, host-checked (`52/52` prior unchanged Rust tests, `86/86` Android unit tests in 22 suites, lint `0` errors), and packaged into the signed lean `arm64-v8a` release APK (`3A8401A96D3674B6D1CEDA201E20397199C489B5D9A5571EF4A5A82799B717DF`, built at `2fb5a42` / code `34d037d`). The [Requirements Reset](../design/REQUIREMENTS-RESET.md) owns scope, the [Backlog](BACKLOG.md) owns story acceptance, and the [UI baseline](../design/UI-BASELINE.md) selects visual references.

## Phase 5: Reading experience and reliability (planned)

Start at [P5-00.1 in the backlog](BACKLOG.md). The [acceptance protocol](PHASE-5-ACCEPTANCE.md) applies to every story. This is a follow-on roadmap, not a revision of previous release results. No private reading epic (P5-03); keep the original IDs.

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
