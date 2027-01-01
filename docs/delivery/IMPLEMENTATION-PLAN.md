# Implementation and acceptance order

## Post-0.6.8 host-only hardening | proposed 0.6.9 scope; NOT installed

After the signed 0.6.8 APK was installed on the Poco, a focused host-only hardening pass addressed five workstreams without changing versionCode/versionName and without creating a new artifact: LitXDB confirmation scope durability and isolation, a single production LitXDB selection dispatch, saved-login clear/copy corrections, Reader paged extreme-constraint fallback, and the `LocalWindowInfo` lint fix. Delivery followed: read-only workstreams; orchestrator integration into `AppState.kt`, `Screens.kt` and `LitxdbTermsPreferences.kt`; focused tests; independent read-only QA review PASS; post-review fail-closed placeholder fix; final host/QA/debug gates PASS. Exact results are in [Progress](PROGRESS.md) and gates in [Readiness](READINESS.md). No new signed APK, install, device pass, visual/TalkBack/live proof or REL-01 was produced. The installed 0.6.8 APK remains the last artifact and does not contain these changes; any 0.6.9 candidate requires owner version approval, fresh build/sign/preflight and digest-specific install approval.

## 0.6.8 (43) | Host-verified and installed with quick Poco smoke; remaining visual/TalkBack/Autofill/live gates OPEN

Owner-scoped maintenance follow-up after the 0.6.7 Poco smoke, recorded as four stories in [UX-0.6.8](UX-0.6.8.md): RD68 paged Reader disclosure overflow, AUTH68 saved-login diagnosis and privacy-safe recovery, LX68 `SwitchOnly` and one-shot selection reliability, and DOC68 documentation consistency. `versionCode 43` / `versionName "0.6.8"` is frozen at `3804f451fbced5e0063f13ce23faff7e04ab62ef` (tree `01d547f7c1687bdfe843a833c317be44bef1132c`).

Delivery followed: (1) baseline `a105ebe`, version bump to 43 / 0.6.8 after showing the proposed Gradle file; (2) parallel workstreams delivered policies/analysis, orchestrator integrated `AppState.kt`, `Screens.kt`, `ReaderDisclosureUi.kt` and `LiveAccountScreen.kt`; (3) focused tests and an independent read-only QA review produced FAIL findings that were fixed and rechecked to PASS; (4) frozen host/QA gate PASS, lint/assemble, fresh arm64 native, release assembly, sign and byte-exact preflight PASS; (5) owner connected the phone and requested quick device smoke: 0.6.8 was installed in place with matching digest `FAADF5FC6ABD468892D56763FD54306DEFF8E6BEC802243E9D4DC0C4DF412772`, preserved firstInstallTime, and quick smoke passed cold launch, Library, Settings/Privacy/Account observation, saved Reader position and paged all-expanded navigation at current display; Reader mode restored to Scroll; (6) docs record and GitHub sync follow. Visual 392 x 816 dp / 150% / light-dark, TalkBack, Autofill and live wire gates remain OPEN. Host, device and live evidence stay separate; no REL-01 is recorded.

## 0.6.7 (42) | Host verified, installed on Poco; remaining gates OPEN

The five stories are implemented on main at source freeze `885d044` with new pure policy tests and AppState/route wiring; the [OpenCode execution prompt](OPENCODE-0.6.7.md) remains the release checklist. Device, live, visual and TalkBack gates are OPEN. The signed 0.6.7 APK was built, preflighted and installed in place on the Poco for the smoke record; it is not published, and installation is not acceptance. Historical device coverage does not block these host checks, and the existing release decision boundary stands.

## 0.6.6 (41) | Account, Appearance and launcher

1. Keep pre-save authorization and verify that only a current attempt can publish its completed persistence outcome. Keep expiry, rejection and opt-out policy unchanged.
2. Check LOCAL-LIBRARY Appearance with large fonts, both themes and the default badge. Verify adaptive foreground, background and monochrome layers.
3. Verify release provenance, then update in place without clearing data. Confirm installed identity, account recovery and process changes independently. Record actual outcomes in [Progress](PROGRESS.md).

## 0.6.5 | Saved-login verification (versionCode 40; focused smoke, not release approval)

The exact signed candidate was installed in place over 0.6.4 on the Poco with signer, unchanged install time and installed base APK digest verified. Existing opt-in saved login remained signed in after a confirmed force-stop/relaunch; Read Later loaded member rows without credential entry. Before upgrade, saved-login retry and cold restart succeeded on 0.6.4. The earlier error was not reproduced, so its cause remains unconfirmed. No sign-out, data clear or new credential exchange was performed. Host checks and signed artifact verification passed; see [progress](PROGRESS.md). Account error visuals and live failure simulation, full visual/accessibility checks and remaining release gates stay OPEN. See `.cache/reader-run/065-poco-smoke-result.md`; no REL-01 or publication.

## 0.6.4 | LitXDB address fallback, failure feedback and single filter action

Owner authorised focused 0.6.4 / versionCode 39 fix after 0.6.3 device smoke (official search returning to filtered results, signed-in collections, Reader, Library and audible Listen passed; LitXDB failed twice after confirmation and initial empty state showed "Edit LitXDB filters" twice) and Codex's confirmed diagnosis using the signed APK's actual `LitxdbOkHttpTransport` (connection recovery disabled; IPv6 ENETUNREACH; recovery enabled returned HTTP 200 via IPv4 for search/categories). Delivery sequence used: (1) verify clean main/candidate/version baseline; (2) parallel owners for isolated transport (`LitXdbClient.kt`, new `LitxdbFailure.kt`) and UI (`SearchScreens.kt`, new `LitxdbFilterAction.kt`); (3) QA added deterministic real-OkHttp routing/replay tests with injected DNS/socket and a synthetic loopback TLS fixture (old first-address failure reproduced; IPv6-first, IPv4-only, all down, cancel between attempts, post-send close with two viable routes -> 2 connections/1 request, blocked 408/503 Retry-After:0, TLS/DNS/deadline/read-timeout/oversize), classification matrix, UI policy matrix and StorySearchRequests cancellation regression; (4) independent read-only review PASS with Medium cancellation-integration finding fixed (silent cancellation in `StorySearchRequests`, lookup loading reset/rethrow) and verified; (5) freeze `cd90cf4`, full frozen host/QA/lint chain, fresh arm64 native, debug/release/R8, sign and preflight for candidate identity in Progress/Readiness; (6) docs-only record, allowlisted disposable cleanup, fast-forward GitHub sync and Codex handoff (`Codex-0.6.4-handoff.md`, `acceptance-0.6.4.md` with five-minute focused retest). Focused Poco retest later passed live LitXDB search/filter, single filter action, result/Reader/Back and engine-state retention; Library Continue reading was limited-pass. No populated official search; Account showed Session expired but pre-install validity/save-login choice were unknown. Wire identity, full visual/accessibility and remaining release gates remain OPEN; no REL-01. Preserved approved v2 exact-revision export permission, LitXDB notice v2/LocalOnly/unchecked acknowledgement, saved-login revalidation and release safeguards; no tags/publication/pruning; prior release sets retained. Evidence: `.cache/reader-run/064-poco-smoke-result.md`.

## 0.6.3 | Focused reliability hardening after 0.6.2

Owner requested a focused release-hardening candidate (0.6.3 / versionCode 38) after Codex's independent audit, not another whole-repo refactor. Delivery sequence used: (1) baseline B0 on 0.6.2 main and ledger; (2) separate owners for backup, LitXDB/session, QA and read-only independent reviews, with coordinator owning AppState.kt, integration, builds, Git and cleanup; (3) red/characterised risks with synthetic host fake streams and injected failed reads, then smallest fixes: AppState-owned backup export with fresh-export identity check, read-back verification, bounded in-memory retry, cancel-safe preview close; restore refresh invalidation + warning + Retry without reapplying restore; reader history/progress failure notices preserving cancellation; LitXDB withdrawal CLEARED/REPLACED/UNSAVED outcomes, durable tombstone verification, explicit Retry and scope reset; QA Cargo target validation, sanitized manifest, floors and 34 selftest checks; (4) independent review findings fixed (manifest-write false PASS, t11 isolation/extra cases, post-review state gaps), then fresh read-only verification; (5) freeze `cfc8a63`, full frozen host/QA/lint chain, fresh arm64 native, debug/release/R8, sign and preflight for candidate identity in Progress/Readiness; (6) docs-only record, allowlisted disposable cleanup, fast-forward GitHub sync and Codex handoff (`Codex-0.6.3-handoff.md`, `acceptance-0.6.3.md` with the 15-minute timed plan). Device, live, visual and TalkBack gates remain OPEN; no install; no REL-01; no publication, tags or pruning; prior release sets retained. Approved v2 exact-revision export permission, LitXDB notice v2/LocalOnly handoff, saved-login revalidation and release safeguards are preserved.

## 0.6.2 | Three-cycle maintenance after 0.6.1

Owner requested one local maintenance candidate (0.6.2 / versionCode 37) after three sequential engineering cycles; 0.6.1 is not rebuilt, reinstalled or certified. Owner decision (2026-12-31, final): retain permission-based v2 local backup with independent revision-specific export permission. `REQUIREMENTS-RESET.md` and `ARCHITECTURE.md` reconciled; v1 metadata-only restore remains compatible; no production export-permission issuer exists, so v2 text is excluded by default and every real backup is metadata-only (product follow-up separate). Delivery sequence used: (1) baseline B0 at 0.6.1 main and doc reconciliation; (2) Cycle 1 whole-codebase simplification with independent read-only review; (3) Cycle 2 change-focused defect fixes with reproducing tests; (4) Cycle 3 independent whole-app review with fresh reviewers and follow-up fixes; (5) freeze, fresh arm64 native build, full host chain, debug/release assembly, sign and preflight for the exact candidate; (6) docs-only record, disposable cleanup, fast-forward GitHub sync and Codex handoff (`Codex-0.6.2-handoff.md`, `acceptance-0.6.2.md`). Device, live, visual and TalkBack gates remain OPEN; no REL-01; prior release sets retained.

## 0.6.0 | LitXDB native search and 0.5.0 carry-over

**Start here for new development.** Work from the [active 0.6.0 queue](BACKLOG.md), [12 LitXDB stories](UX-0.6.0.md), [research evidence](../design/LITXDB.md) and [execution requirements](../design/UI-BASELINE.md). Owner authorises 0.6.0 development while all 0.5.0 device and owner-assisted acceptance is deferred; do not ask for the phone, run ADB or wait for device work. Assume third-party LitXDB use is permitted for planning; no outreach, provider sign-off or external approval task is scheduled. The owner approves the narrowly scoped LitXDB search network policy in principle; the `AGENTS.md` exception remains formally unconfirmed until the full proposal is confirmed. Prepare the full proposed change in an ignored local review file and keep live LitXDB transport inactive until then.

### Delivery sequence

1. **Baseline and migration.** Verify the current branch/tree, preserve the signed 0.5.0 candidate and prior release sets, and migrate the LitXDB research, story criteria, queue and plan into the project docs before implementation. Verify the migration, commit it separately, and sync it through the authorised Git Data API fast-forward route before deleting only the four verified proposal files.
2. **Foundation.** Run in parallel: LX-01 local 18+ confirmation, disclosure, upgrade and reset state; LX-03 provider interface, capabilities and official-only regression; 0.5.0 Library/account/Reader/Listen audit and fixes. Lock shared contracts before consumers; the coordinator owns `AppState.kt`, shared contracts after freeze, integration, docs, builds, Git and cleanup.
3. **Transport and state.** Implement LX-02 isolated age handoff; split LX-04 selector/defaults/independent state, LX-05 isolated bounded client and paging, LX-10 official story resolution and LX-09 preset compatibility across non-overlapping writers. Integrate in dependency order. If no supported age handoff exists, report LX-02 accurately and keep the affected live path disabled; continue consumers with injected synthetic responses behind inactive live activation.
4. **Advanced capabilities.** Complete LX-06 rating/words/series/sorting, LX-07 grouped tags/exclusions/author/category controls, LX-08 explicit suggestions/taxonomy and LX-09 engine-scoped persistence. Verify bounds, empty, partial, throttled, unavailable, cancellation, stale completion and retry states; never silently omit constraints or claim unverified behaviour.
5. **Verification and release gates.** Run focused checks during development; one complete integrated host gate at the end (Rust fmt/test/clippy, Android JVM tests, QA script selftests, lint, debug/release assembly including R8), native arm64 rebuild from the freeze before final Android assembly, independent read-only reviewers, safe cleanup and GitHub sync. Device and live checks are deferred and remain OPEN. Target 0.6.0 / proposed versionCode 35 only if unused; signing/config changes require the recorded approval packet; no unapproved signing, upload, release or pruning.

### Provider seam and integration points

Paths are relative to `android/app/src/main/java/com/litapp` and were rechecked against the 0.5.0 source baseline.

| Current code | Minimal change |
|---|---|
| `data/StorySearch.kt` | Extend immutable `SearchSpec` and `SearchCursor` identity with engine and supported options; extend `SearchSourceCapabilities` beyond Words/Tags/Categories and represent groups and ranges explicitly. |
| `ui/AppState.kt`, `requestSearch` | Select the adapter for explicit Story Search only; separate draft and committed state by provider; track engine, language, complete spec, cursor and request generation; reject obsolete completions including switch away and back. |
| `core/LiteroticaApiClient.kt` | Wrap current `searchStories` implementation, keeping official identity, query mapping and access rules; do not repoint `EndpointConfig` or change global origin checks. |
| New search-only provider module | Isolated bounded transport, validated request mapping, response parsing and safe metadata projection; separate lookup capability; do not map to trusted/downloadable works before official resolution. |
| `ui/SearchScreens.kt` and `ui/SavedSearchesSheet.kt` | Selector and first-use notice, native conditional filters, source-labelled saved searches, visible unsupported states and Retry; explicit default or last-used choice, never both active. |
| `data/SearchPresetPayload.kt` | Backward-compatible versioned encoding; old presets default to Literotica; reject unknown or malformed data; no credentials or local history in payloads. |
| `core/SharedStoryLink.kt` and existing Reader open path | Reuse strict official URL parsing; match returned slug to parsed slug; enter normal official Reader flow only on intentional selection with the same work identity and return origin. |

Data flow: native query draft → explicit submit → selected provider → validated metadata page → local eligibility and visibility filters → shared result rows → explicit tap → official resolver → native Reader. No work is fetched merely to draw a result.

Keep Browse's entry to the shared search form consistent. A normal search honours the selected engine. Official author/category feeds and member routes retain their existing behaviour. Switching restores the prior engine's state or seeds an empty draft with visible keywords only. Provider-specific filters never transfer silently. If a saved default is unavailable, show the official engine and explain; do not send the previous query.

### Parallel lanes and ownership

| Lane | Scope | Exclusive writing area |
|---|---|---|
| Terms and handoff | LX-01, LX-02 | new LitXDB policy/store files and tests |
| Provider and transport | LX-03, LX-05, LX-10 | new search provider/client/parsing/resolution files and tests; official adapter |
| Search UI and presets | LX-04, LX-06, LX-07, LX-08, LX-09 | `SearchScreens.kt`, `SavedSearchesSheet.kt`, new LitXDB UI files, preset payload/tests |
| 0.5.0 carry-over | Proven Library/account/Reader/Listen defects | assigned narrow files and tests |
| Coordinator | `AppState.kt`, shared models/contracts after freeze, integration, docs, build, Git, cleanup | all shared integration surfaces |

Workers do not nest agents, run competing builds, touch live services or share files. Reviewers are read-only. Queue shared requests for the coordinator. Use synthetic fixtures only in CI; no real credentials, challenges, outages or provider traffic in tests.

### Verification matrix

| Check | Expected outcome |
|---|---|
| Existing search regression | Same official requests, sort, draft semantics, paging and Back with LitXDB disabled; `StorySearchQueryShapeTest`, `SearchRecoveryTest`, `SearchPresetsAndExclusionsTest`, `SearchListPositionTest` starting points |
| Terms and upgrade | Unchecked, declined, corrupt, previous terms, user change and missing state never imply 18+; affirmative record survives restart; reset/withdrawal preserve Library |
| Selection and transmission | Zero transmissions on accept, restore, rotation or preset load; exactly one age-only confirmation operation for a deliberate new selection when supported; no implicit search |
| Privacy and isolation | Zero traffic after withdrawal; exact destinations; no credentials, exact age, DOB, Library state or history leave the app; no saved-login fields cross into LitXDB |
| Response handling | Missing fields, malformed JSON, excessive bytes, rate limiting, access challenge, server failure, duplicate links, unsupported-only rows and incorrect totals produce bounded recovery |
| Identity | Strict canonical official HTTPS `/s/` URL plus matching slug; hosted/gone/mismatched results rejected; same official work shares progress/bookmarks; extend `SharedStoryLinkTest` for mismatches and lookalikes; archives do not gain Reader, Listen or download eligibility |
| Persistence and presets | Legacy presets remain Literotica; new engine/options round-trip; corrupt/unknown/disabled-provider payloads fail safely; presets never execute on another engine; extend `SearchPresetCodecTest` for legacy, new, corrupt, unsupported, disabled-provider and switch-during-response cases |
| UI and accessibility | Pair light/dark terms, switching, unavailable and search states with Reading Desk Search and STORY-SEARCH references; reuse approved 0.5.0 controls; no extra destination or repeat LitApp age dialog. Verify 392 x 816 dp light/dark, narrow, large type, TalkBack, switching, draft Back, restored scroll, errors, empty vs unsupported rows and action roles (device checks deferred OPEN) |
| Rollback | Disable LitXDB, cancel pending calls, ignore late results, retain inactive presets, default safely to official search with no automatic requests or Library changes |

### Current verification and approvals

- **Host:** run locked offline Rust `fmt`/`test`/`clippy`, Android JVM tests via `tools/test_host.ps1`, then offline `lintDebug` and debug/release assembly plus `tools/test_qa_scripts.ps1`. Record actual counts, failures, lint delta, missing coverage and logs.
- **Production build:** freeze reviewed source, rebuild native arm64 from that freeze before Android assembly, run release lint/R8/assemble, sign only with approval to a fresh versioned path, then verify package/version, signer, native bytes, mappings, sidecars, checksums and preflight. No device work, upload or pruning.
- **Device/live:** deferred for 0.6.0. Prepare one combined future phone checklist covering 0.5.0 regressions and 0.6.0 features; it is a checklist, not authority to run it. When later permitted, a small live check validates the age handoff separately from one neutral search, one filter change and a next page, requires valid structured fields, consistent paging and matching canonical story links, and verifies one approved original resolves without bulk fetches, private captures or browser-only credentials.
- **Evidence rule:** use the then-current [toolchain](TOOLCHAIN.md), build policy and version-specific evidence rules. Never attach private data or claim browser observations demonstrate native access.

## 0.5.0 | Listening and Reader consistency (historical delivery record; device deferred)

**Historical record for the signed 0.5.0 candidate.** Work from the [backlog](BACKLOG.md), [0.5.0 stories](UX-0.5.0.md) and [approved visual registry](../design/UI-BASELINE.md); the [review](../design/SETTINGS-UX-REVIEW.md) is supporting research. 0.5.0 phone acceptance is deferred to the end of 0.6.0; no REL-01 is recorded and its dispositions are not inherited.

### Delivery sequence

1. **Establish the starting point.** Check the actual branch, HEAD, changed and untracked files. Protect local work, including the approved study, review and delivery notes. Check the native version and existing artifact names. The owner selected **0.5.0**. Android version code **34** is proposed after 33, not reserved. Recheck source, release ledgers and existing artifacts for collisions before proposing it. If unavailable, ask for the next unused higher code. Do not edit Gradle without the required full-file proposal and confirmation. Continue independent source work while waiting.
2. **Foundation, UX-01.** Agree on control signatures, roles, density rules and shared stepper behaviour before consumers change. One writer owns DesignPrimitives.kt and any new shared control file. In parallel, read-only workers map Listen safety, Reader anchor/profile invariants and the app-wide call sites. Inspect both theme references before changing each route. Run a focused compile/check at this boundary.
3. **Feature work, UX-02 through UX-10.** After UX-01, use the four independent lanes below. Each lane owns its tests and works in story order. Preserve a working app at each boundary. Do not expose half-wired actions or discard working capabilities when splitting a screen.
4. **Integrate, UX-11.** Wait for writers to finish. Resolve requested shared changes centrally, then run focused checks. Assign independent read-only review of the integrated diff across lanes. Fix material issues and rerun. Perform the full host verification below once on the integrated tree, repeat after relevant changes. Update the backlog and record only observed evidence under a distinct 0.5.0 heading in [Progress](PROGRESS.md). Keep the existing release record intact.
5. **Candidate, UX-12.** Stop at each unapproved gate below. Host-only completion is useful, but it is not a verified 0.5.0 APK. Current state: signed 0.5.0 / versionCode 34 candidate built and preflighted from freeze `850dfcb`; NOT installed and device OPEN (owner will reconnect the Poco later).

| Parallel lane | In order | Exclusive writing area under android/app/src | Test emphasis |
|---|---|---|---|
| Listen | UX-02, UX-03, UX-04 | ListenUi.kt, ListenBottomPlayer.kt only if needed, new Listen UI helpers | Eligibility, order, stale selections, consent, follow, timer, explicit Play |
| Reader | UX-05, UX-06 | ReaderComfortSheet.kt, ReaderSettingsScreen.kt, local preview helpers | Step boundaries, typography, overrides, profiles, reflow |
| Discovery | UX-08 | CatalogueScreens.kt, SearchScreens.kt, AuthorsHubScreen.kt, ContestsScreen.kt, LiveAccountScreen.kt | Filter drafts, sort, clear, return, roles |
| Shell | UX-07, UX-09, UX-10 | Screens.kt, DeviceListsScreen.kt, HistoryScreen.kt | Appearance, transfer states, empty-state distinctions |

The coordinator owns AppState.kt, cross-cutting contracts, build files, documentation, Git and shared build outputs. Queue shared-file requests with exact function and rationale. Never run concurrent Gradle, Cargo, signing or device jobs in this checkout. No new infrastructure or general refactors. Use existing tests such as ListenEligibilityCopyTest, ListenConsentPersistenceTest, ListenPlaybackControllerTest, ReaderTypographyProfilesTest, ReaderPalettesTest, ThemeTest and DownloadFailurePolicyTest as starting points, not as proof of UI behaviour.

### Verification and approvals

- **Host:** follow [Toolchain](TOOLCHAIN.md) from the repository root. Run the locked offline Rust checks and Android JVM tests via tools/test_host.ps1, then offline lintDebug and assembleDebug, plus tools/test_qa_scripts.ps1. Respect native build prerequisites. Verify link targets, diffs, new files and test/lint reports. Record actual failures and unavailable prerequisites. Recheck the approved version after any build-file edit. No new test dependencies without approval.
- **Production build:** obtain separate approvals for config, commit/freeze and signing. Freeze reviewed source, rebuild the native arm64 library from that freeze before Android assembly, run release lint and assembly, sign to an unused path, then verify package/version, signer, native bytes, mappings, sidecars, checksums and preflight. Never overwrite a signed set. A debug build on old metadata is not a 0.5.0 release candidate.
- **Device and live:** ask before installation, operating the phone, changing settings or accessing live data. Preserve the signed-in session. One authorised operator verifies the installed digest and executes UX-12 on that exact artifact. Use the registry pairs, approved non-private states and safe evidence paths. Keep blocked observations explicit. Restore any approved temporary overrides. Never automate a challenge.
- **Release:** ask the owner to decide against the new digest and unresolved items. No inherited waivers, distribution, upload, push or cleanup authority. Keep previous evidence and unrelated follow-ups intact.

## Existing candidate acceptance procedure

For acceptance of an already approved test candidate, not the start of implementation:

1. **Identify the build.** Compare local source, the [release record](READINESS.md) and installed base APK. A documentation change alone does not need a rebuild.
2. **Close the highest-priority [backlog](BACKLOG.md) items.** One operator controls the phone. Batch non-destructive member checks in the existing session. Record only observed results. A missing voice, eligible story or second page is a specific prerequisite, not a reason to simulate a pass.
3. **Fix only reproducible defects.** Identify the affected [route and theme pair](../design/UI-BASELINE.md), preserve user state, add a focused failing regression where feasible and review the integrated fix independently. Honour [account](../design/ACCOUNT-COVERAGE.md), [source](PUBLIC-FOCUS-SOURCE.md) and [storage](../design/ARCHITECTURE.md) boundaries.
4. **Only if production changes:** obtain version, signing and installation approvals, freeze the source and follow the [toolchain](TOOLCHAIN.md). Rebuild the native library before Android assembly. Verify signed package, native bytes, sidecars and installed digest. Repeat applicable checks against that artifact.
5. **Decide.** Update [evidence](PROGRESS.md) and Readiness separately. Ask for owner approval only when applicable gaps have outcomes. Do not turn a waiver into a test pass.
