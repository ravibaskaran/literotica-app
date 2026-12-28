# Reading Desk implementation status

## 0.4.18 actual Browse home closeout (2026-12-28)

Current candidate **0.4.18 / versionCode 28** (source freeze `ef5d6795ebce7e0570d1ee18842b19d801558d6e`, tree `7202c9eba8c9e4ca3f457ee7602f2efe994e22d2`) fixes the reopened 0.4.17 Home defect identified by the independent audit; 0.4.17 did NOT complete NX-11 because `Route.Browse` still opened `CategoriesScreen` and the lead existed only in `Route.NewStories`.

- **Mandatory route proof (before/after):** before the fix, `BrowseHomePolicyTest.routeBrowseUsesNewStoriesSurfaceByDefault` failed at `BrowseHomePolicyTest.kt:34` against the placeholder Categories mapping (`.cache/reader-run/failing-proof-home2.log`). After the fix, normal launch `AppState.tab = Route.Browse` + `browseHomeMode = BrowseHomeMode.New` -> `Screens.kt:430-435` -> `LiveCatalogueScreen` (`LiveCatalogueRoutes.kt:120`) -> `BrowseHomeScreen` -> `BrowseHomePolicy.surfaceFor(Route.Browse, New) = BrowseHomeSurface.NewStories` -> `NewStoriesFeed` -> `BrowseHomePolicy.leadFor/rowsAfterLead`: the first valid story is promoted once as the illustrated Reading Desk lead on the FIRST Browse screen, with the wordmark and bottom bar/rail retained and no tap on New Stories. Focused tests pass 36 (BrowseHomePolicyTest 11 + ReadingDeskPolicyTest 25, `.cache/reader-run/desk-0.4.18-focused4.log`).
- **Home tabs/hubs:** `BrowseHomeScreen` keeps the shared Search/Filters row, mode tabs New / Top Stories / Categories / Tags, and an All hubs sheet (Top Stories, Categories, Tags, Authors, Contests, Language, Story Spinner) outside the surface box so they remain reachable in loading/empty/error/offline/challenge. New default surface reuses `NewStoriesFeed` (lead once, compact rows, paging/jump, notices); Top Stories renders `LiveCategoryFeedScreen` in place (`openBrowseTopStories`, order/period preserved, `reloadLiveFeedInPlace` retry stays on Browse); Categories renders `BrowseCategoriesSurface` A-Z with real counts and opens `Route.CategoryFeed`; Tags renders `TagsHubScreen` in place with search origin `state.tab`, so Back from Search returns to the home Tags tab. Back collapses an open Story info panel first when its list owns it, then returns the selected home tab to New; `Route.NewStories` remains a legacy wrapper and its Back returns home New.
- **NX-02 density:** `StoryRowDensityPolicy` (`usesJacket` true only Spacious, `usesSpine` true only Compact) applied to `StorySelectorRow`, `LiveSubmissionRow`, `StoredRow`, `OfflineRow`, `HistoryRow`, `ListWorkRow`, `ActivityRowItem`; Compact uses the 3dp spine with 48dp min row height and 18sp/23sp serif title; Spacious keeps Jackets from density tokens. `StorySelectorPolicy.metaText` preserves coincidentally equal independent fields and omits only a duplicate reliable duration; `StorySelectorPolicy.extraMetric` dedupes the metric chip.
- **Chrome:** duplicate Account icon removed from `WordmarkBar` (bottom bar/rail supplies Account; Language on Browse and Settings kept); popular tags in the Categories hub use neutral outlined `normalTag` styling with hash label and search action; genuine selections unchanged.
- **Preserved 0.4.17 fixes:** Search single reliable duration; Offline stored-text matches inline Story info with per-hit `workId:ordinal` keys, hashed Offline/hits list key and fixed "Read" primary; ReaderComfortSheet captions remain removed; auth/member/offline/privacy/Listen code untouched.
- **Independent QA:** fresh read-only QA (ollama-cloud/deepseek-v4.1-flash:1214, OpenCode session variant max) round 1 PASS WITH FIXES with no Blocker/Major source defect, one Major verification gap (logs predated final AppState edit) and 6 Minors; fixes applied (Tags origin `state.tab`; Spinner notice visible on Categories/Tags; Top Stories gate skips legitimate empty while loading initial/category/error/challenge; StoredRow Compact 48dp + aligned styles; `extraMetric` helper/test; loading-gate helpers/tests). Follow-up recheck PASS with no Blocker/Major; remaining Minor is dead code only (`CategoriesScreen`, unused `openNewStories`/`openTopStories`/`openTagsHub`, legacy `Route.NewStories` path).
- **Host + artifact:** Rust fmt 0 / 106 tests / Clippy 0; JVM **103 suites / 1012 tests**, 0 failures/errors/skips; lint 0 errors / 55 findings; offline chain BUILD SUCCESSFUL 8m 59s (`.cache/reader-run/desk-0.4.18-host.log`); unsigned release 4,582,100 bytes; signed `.cache/release/litapp-0.4.18-arm64-v8a-signed.apk` 4,599,615 bytes SHA-256 `F7D3936BF0D6BB6B95E2B68C522C912AEE64464E74EEF93D0CF69AA680D693F9`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, packaged lib `707CF159C31FCABFD9AE374B6E44A6512CF89C41C95C6C879E6A611D4EE8F467`, R8 pg_map_id `f47054d7f08e8591a379362509cfdf60a038af4ea6dfd0ac49c46c9c7df6efae` matching packaged DEX; preflight PASS `.cache/preflight-0.4.18.log` (versionCode 28 / 0.4.18 / arm64-v8a, fresh/staging/packaged native byte-exact).
- **Device:** NOT installed or device-tested; `adb devices -l` empty at start, after build and before final report. Latest installed artifact remains 0.4.16 / versionCode 26. Four six-file sets retained (0.4.15 owner-approved REL-01 artifact, 0.4.16, 0.4.17, 0.4.18); retention NOT applied per owner approval; REL-01 OPEN for 0.4.18.

### 0.4.18 reopened NX matrix

| Story | 0.4.18 status | Evidence / remaining |
|---|---|---|
| NX-02 rows/density | Host done; device pending | Shared Compact spine / Spacious Jacket across story rows; meta dedupe preserved; focused tests; no device density render yet. |
| NX-11 Reading Desk home | Host done; device pending | Actual `Route.Browse` -> `BrowseHomeScreen` -> New lead first screen; tabs, All hubs, in-place Top Stories/Categories/Tags; before/after proof and QA trace; no 0.4.18 device smoke. |
| NX-12 Story info | Host done; device pending | 0.4.17 inline coverage preserved; home New rows use `NewStoriesFeed` and BrowseHome list key; no 0.4.18 device re-check. |
| NX-00/01/04/05/07/08/09/10 | Previous host evidence; NX-10 OPEN | 0.4.17 code preserved; NX-04/NX-10 device checks OPEN; owner skipped settings-dependent checks. |

## 0.4.17 historical summary

Implemented through the **0.4.17 / versionCode 27** host candidate (source freeze `e33459e1ba8b4b867f130e3e710573d9201427b9`, 2026-12-27). This file records what changed and what was actually checked; it does not promote any design reference or grant distribution readiness. The 0.4.15 candidate (`69DE2CD3...97902`) and its REL-01 grant are untouched; 0.4.16's partial device evidence remains below.

- **0.4.17 candidate**: `.cache/release/litapp-0.4.17-arm64-v8a-signed.apk`, 4,599,615 bytes, SHA-256 `2F0AFCEEBB78E2B76A917E0EAE65C9619306C9F2875BE43B77F62C37B0AA7AC2`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, packaged lib `707CF159C31FCABFD9AE374B6E44A6512CF89C41C95C6C879E6A611D4EE8F467` (2,351,896 bytes), R8 mapping pg_map_id `6486420e07749da49f11849fd41df6bb0dfb9fe19f09c1c43fb5ab7d931648e5` matches the packaged DEX; `tools/release_preflight.ps1` PASS (`.cache/preflight-0.4.17.log`). **NOT installed**: the Poco KRTCNJXCR4JZ55OV dropped off ADB during the build and the owner chose to finish without the device. No device, live, visual or audible claim applies to 0.4.17.
- **0.4.17 host evidence**: Rust fmt 0 / Clippy 0 / 106 tests passed; JVM **102 suites / 996 tests** (0 failures, 0 errors, 0 skipped); lint 0 errors / 55 findings (AutoboxingStateCreation 30, UseKtx 21, ChromeOsAbiSupport 1, DataExtractionRules 1, ObsoleteSdkInt 1, OldTargetApi 1); full offline chain (`testDebugUnitTest`, `lintDebug`, `assembleDebug`, `lintVitalRelease`, `minifyReleaseWithR8`, `assembleRelease`; in-process Kotlin, incremental off) BUILD SUCCESSFUL in 11m 13s (`.cache/reader-run/desk-0.4.17-host.log`); unsigned release 4,582,096 bytes.
- **0.4.17 fix delta** (owner approved the train): fixed the 0.4.16 Search row duplicate-duration defect; added sibling inline Story info to Offline stored-text matches; removed two redundant ReaderComfortSheet explanatory captions. Independent read-only QA of the delta returned PASS WITH FIXES with two Lows, both fixed: the Offline hit panel now uses the fixed primary label "Read" (a hit opens at the matched passage, not the saved reading position), and the metaText test now covers the production In-Progress string "In progress · 5 min left".
- **0.4.16 historical device smoke** (2026-12-27, Poco KRTCNJXCR4JZ55OV): installed in place over 0.4.15 (`adb install -r` Success; pulled base.apk SHA-256 matched `C212D3F3...605E9`; versionCode 26 / 0.4.16; firstInstallTime `2026-12-20 16:26:18` preserved; data preserved). Guest smoke passed for the New Stories lead, inline Story info and Reader Back preservation, staged Search Filters time limit and removable chip, Aa comfort sheet immediate size/theme, bottom Listen transport Pause/Stop/More (local Google en-AU voice, no service after Stop), and Search inline info; guest-device preflight PASS. Signed-in smoke (owner entered credentials directly on the phone): Home Activity, Activity Current/Archive and native Favorites/Read Later exposed Story info buttons; Current and Favorites expanded with Collapse/Read; Archive started collapsed. The Search row shown on 0.4.16 duplicated its reliable duration; fixed in the 0.4.17 source and awaiting device re-check. Not run on 0.4.16: light/dark visual comparison, TalkBack, 200% font, landscape/rail, process death/account switch, sign-out/cold guest, audible confirmation. 0.4.16 and 0.4.15 six-file sets retained; 0.4.17 adds a third six-file set. Retention NOT applied: 0.4.17 has no installed-digest proof and 0.4.15 remains the owner-approved REL-01 artifact.

## Model configuration

- Coordinator: `opencode-go/deepseek-v4.1-flash` (this session; OpenCode session store records provider `opencode-go`, model `deepseek-v4.1-flash`, variant `max`).
- Implementation and review subagents: requested and recorded as provider `opencode-go`, model `muse-ember-1.1`, variant `xhigh` in the OpenCode session store for every Reading Desk builder and reviewer session, with non-zero reasoning tokens recorded. No substitution or downgrade was observed. A read-only probe returned Name Muse Ember 1.1, provider `opencode-go`, model `muse-ember-1.1`.

## Shared contract

- `ui/ReadingDesk.kt`: `StorySynopsisPolicy` (plain text; rejects blank, markup-only, null-like), `StoryDurationPolicy` (positive word count only), `StorySelectorPolicy` (labels/states), `StoryDisclosureState` (one open panel per list; list identity includes route, list, query hash, page and session generation; never raw query text), `StoryInfoButton` (separate 48 dp target), `StoryInfoPanel`, `StorySelectorRow` (compact row used by Search, spine instead of tiny jacket).
- `AppState`: private `storyDisclosure`, `storyInfoOpen`, `toggleStoryInfo`, `collapseStoryInfo`, `syncStoryInfo` (list-family reconcile: same query/filter/section replacement closes, paging appends keep, other list identities leave the panel alone), `storyInfoPanelOnTab(tab)`, `synopsisForWork(work)` (includes description only; never series/list/author text); cleared by `clearMemberContentOnly` on sign-out, expiry and account switch.
- Back handling in `Screens.kt`: Back collapses a panel only when the list currently on screen owns it; from another route (for example Reader or Details opened from History) Back navigates normally and the panel is preserved.
- Filter draft: `searchDraftAvailableTimeOption` stages the time limit inside Filters; only Apply commits it, Reset clears it, Back discards it.
- `LiveSubmissionRow` gained `(expanded, withInfo, onToggleInfo)` keeping its trailing `onOpen` lambda, so existing callers still compile and every selector shows the sibling info and panel.

## Per-story status

| Story | Host status | What exists | Not claimed |
|---|---|---|---|
| NX-00 | Partial | Reused Theme/DesignPrimitives/AdaptiveLayout; shared story selector contract above; semantic roles unchanged | No new paired renders on device; TalkBack/keyboard device checks OPEN |
| NX-02 | Host done | Compact `StorySelectorRow` on Search (spine replaces cover); `LiveSubmissionRow` rows use reliable duration only; ranks, saved/period states kept; `StorySelectorPolicy.metaText` dedupes identical metadata parts (Search duplicate-duration fix, 0.4.17) | 0.4.16 partial device smoke; focused 0.4.17 device re-check PENDING (not installed); large-type/landscape OPEN |
| NX-12 | Host done (coverage below) | Info button + inline panel on every wired selector, including Offline stored-text matches in 0.4.17; synopsis cleaned once inside the panel (blank, markup-only and null-like show "No summary available."); More/Less for long text; Collapse and primary action; no fetch | 0.4.16 partial device smoke; 0.4.17 changed surfaces awaiting device; no Compose UI test dependency |
| NX-11 | Host done | New Stories feed promotes the first valid story once as illustrated lead; lead excluded below; separate info button; hubs/paging/jump/retry untouched | No visual comparison; live/offline device checks OPEN |
| NX-01 | Host done | Always-visible duration grid removed; time-limit presets inside Filters; `Time limit +` and removable chip on results; loaded-only scope note; current sort shown; Saved and Filters retained | Search request counts on device not measured |
| NX-04 | Partial | Disclosure survives Reader/Details Back and rotation; Back only consumes the list that owns the panel; same-family replacement closes, paging keeps, other lists and account lists do not disturb it; existing search/list return state reused | Process-loss/account-switch device runs OPEN |
| NX-07 | Host done | Library/Downloads first unchanged; info wired on Library downloads, continue, queue, suggestions, local discovery, reading shelves, history, offline works, offline stored-text matches, device lists, native member lists and Activity (home/Current/Archive with session-scoped keys); primary labels reflect read state (Offline hit panel uses Read because it opens the matched passage) | 0.4.16 signed-in smoke on Home/Activity/Favorites; remaining signed-in/restricted and 0.4.17 changed-surface runs OPEN |
| NX-05 | Host done | `ReaderComfortSheet` opened from Aa: immediate text size and spacing steps, page theme independent of app theme, Done, Full settings; applies through existing `applyReaderSettings`; explanatory captions removed in 0.4.17; no history/bookmark/audio action | 0.4.16 device size/theme pass; caption removal not yet device-observed on 0.4.17; rotate checks OPEN |
| NX-08 | Host done | `ListenCompactBar` now delegates to `ListenBottomPlayer` at the bottom footer above the inset: status, Pause/Play, named Stop, More expander with speed, voice, timer, prev/next sentence, Retry, Load next page, Return to narration; blocking notices visible collapsed; no autoplay | Audible/device checks OPEN |
| NX-09 | Host done | `ReaderProgressFooter.kt`: complete text with reliable word progress shows percent and words read; partial or windowed shows page/loaded coverage only; prefix sums computed once per block list; footer bar uses the same percent | Device uneven-paragraph/partial checks OPEN; no Compose UI test |

## NX-12 selector coverage (every eligible surface)

Status classes: **verified** (host + observed on device), **awaiting device**, **defect** (confirmed defect), **N/A** (not a story selector, reason). Device observations are on exact 0.4.16 only; 0.4.17 is host-verified and NOT installed, so its changed surfaces and all unobserved rows remain awaiting device.

| Surface / selector | Implementation | Status | Evidence / reason |
|---|---|---|---|
| Search results | `SearchResultRow` -> `StorySelectorRow` + sibling `StoryInfoButton`/`StoryInfoPanel` | awaiting device (defect fixed in 0.4.17 source) | 0.4.16 device: inline info expanded with Collapse/Read, but row meta duplicated the duration. `StorySelectorPolicy.metaText` now dedupes identical parts; host unit test covers Unread duplicate, production In-Progress status, saved/winner and blank metric. 0.4.17 not installed. |
| New Stories lead | `NewStoriesScreen` lead with sibling info button + panel | verified (0.4.16 device) | Lead shown once, STORY label, true author, reliable duration, separate 48dp info; expanded to synopsis, Collapse and Read. |
| New Stories rows | `LiveSubmissionRow` (withInfo) | awaiting device | Row info buttons listed on 0.4.16; row expansion not individually opened. |
| Category feeds (ranked/unranked) | `LiveSubmissionRow` | awaiting device | Wired; no 0.4.16 device check. |
| Series works | `LiveSubmissionRow` in Series route | awaiting device | Wired; no 0.4.16 device check. |
| Author works | `LiveSubmissionRow` in Author route | awaiting device | Wired; no 0.4.16 device check. |
| Contests winners | `LiveSubmissionRow` | awaiting device | Wired; no 0.4.16 device check. |
| Story Details similar works | `LiveSubmissionRow` | awaiting device | Wired; no 0.4.16 device check. |
| Native member collection list items | `LiveSubmissionRow` in member list detail | verified partial (0.4.16 device) | Favorite Stories and Read Later opened natively with Story info buttons; Favorites expanded with Collapse/Read. Other pages/lists awaiting device. |
| Account Home Activity preview | compact member row + info panel | verified partial (0.4.16 device) | Home showed Story info button(s); preview expansion observed (`expanded` state); action details not separately recorded. |
| Account Activity Current | compact member row + info panel | verified (0.4.16 device) | Buttons present; Current expanded with Collapse/Read action label visible. |
| Account Activity Archive | compact member row + info panel | verified partial (0.4.16 device) | Buttons present; Archive started collapsed; archive expansion not reopened. |
| Library Downloads | `StoredRow` + info button/panel | awaiting device | Wired; no 0.4.16 download present to expand. |
| Library Continue reading | `ContinueReadingRow` + info button/panel | awaiting device | Wired; no 0.4.16 expansion check. |
| Library Reading queue | `ReadingQueueRow` + info button/panel | awaiting device | Wired; no 0.4.16 expansion check. |
| Library Suggestions | `ReadingSuggestionRow` + info button/panel | awaiting device | Wired; no 0.4.16 expansion check. |
| Library Local discovery | discovery row + info button/panel | awaiting device | Wired; no 0.4.16 expansion check. |
| Library Reading shelves | shelf row + info button/panel | awaiting device | Wired; no 0.4.16 expansion check. |
| History | `HistoryScreen` row + info button/panel | awaiting device | Wired; no 0.4.16 expansion check. |
| Offline works | `StoredRow` + info button/panel | awaiting device | Wired; no 0.4.16 expansion check. |
| Offline stored-text matches | `OfflineHitRow` + sibling info button/panel (new in 0.4.17) | awaiting device | Wired with per-hit instance keys (`workId:ordinal`) and Offline/hits list key; synopsis from local work metadata or "No summary available."; host compile/focused test only. |
| Device lists items | `DeviceListsScreen` row + info button/panel | awaiting device | Wired; no 0.4.16 device check. |
| Reader quick sheet | existing `ReaderQuickSheet` synopsis | N/A (existing surface, not a list row) | Story opened in Reader already has its own info route; inline list panels are covered above. |
| Authors hub directory rows | author tiles | N/A | Destination rows are not story selectors. |
| Tags hub tag tiles | tag tiles | N/A | Topics, not story selects. |
| Series/collection containers, list headers | navigation only | N/A | Not story rows. |
| Contents chapter rows | reader navigation | N/A | Not story selectors. |
| Comments | comment rows | N/A | Comment content, not story selectors. |
| Unsupported-media notices | text rows | N/A | Not openable stories. |

Exact return/back, long-text More/Less, full synopsis cleaning and no-side-effect toggle coverage are host-tested in `ReadingDeskPolicyTest`; device observations for rotation, process death, account switch/expiry, long synopsis and Back inside Details remain OPEN.

## 0.4.17 fix delta (owner-approved train)

- `StorySelectorPolicy.metaText` dedupes identical meta parts so the Search row no longer prints the reliable duration twice (Unread estimate equal to duration); distinct In-Progress/Completed/saved/winner parts are preserved. Test added (`meta_text_dedupes_identical_duration_and_keeps_distinct_status`).
- Offline stored-text matches now have the same sibling 48dp Story info button and inline panel as other story selectors, using instance keys including the hit ordinal so two matches of one work never share a panel toggle.
- `ReaderComfortSheet` explanatory captions removed ("Changes apply at once..." and "Page only...") per the project copy rule; controls and immediate behaviour unchanged.

## Independent QA

- 0.4.16 implementation rounds (muse-ember-1.1 xhigh, read-only): round 1 FAIL (1 Blocker, 4 Majors) -> fixed; round 2 PASS WITH FIXES (2 Majors, 3 Minors) -> fixed; final confirmation PASS WITH FIXES with 2 Minors (catalogue Back mapping; Read label for in-progress panels) -> both fixed and host chain re-run green.
- 0.4.17 fix-delta QA (fresh muse-ember-1.1 xhigh, read-only on 836e9e5 + uncommitted delta): PASS WITH FIXES, no blocker/major; 2 Lows, both fixed before freeze: Offline hit panel primary label now fixed "Read" because opening a hit jumps to the matched passage; production In-Progress meta string case added. QA verified the duplicate-duration dedupe, sibling 48dp info target, hashed Offline hits list key, per-hit instance keys, no side effects on toggle, caption removal safety and that no other eligible story selector is omitted.

## Verification run in this pass

- Focused pre-freeze run: `:app:testDebugUnitTest --tests ReadingDeskPolicyTest --tests ReaderProgressFooterPolicyTest` PASS in 4m 36s; ReadingDeskPolicyTest 20 tests, 0 failures/errors (`.cache/reader-run/desk-fix-focused.log`).
- Full offline host chain for 0.4.17 / versionCode 27 (source freeze `e33459e1ba8b4b867f130e3e710573d9201427b9`): cargo fmt 0, cargo test 106 passed, cargo clippy -D warnings 0; Gradle testDebugUnitTest, lintDebug, assembleDebug, lintVitalRelease, minifyReleaseWithR8, assembleRelease; in-process Kotlin, incremental off: **BUILD SUCCESSFUL in 11m 13s** (`.cache/reader-run/desk-0.4.17-host.log`).

## Remaining

- 0.4.17 is host + preflight verified only: install exact candidate in place when the Poco is connected, confirm pulled digest `2F0AFCEE...7AC2` / versionCode 27, run changed-surface smoke (Search row single duration, offline stored-text match info if offline text exists, comfort sheet captions), then apply latest-only retention after installed-digest proof and request owner REL-01 for exact 0.4.17.
- Device, live, visual, TalkBack, 200% font, landscape/rail, process-death/account-switch and audible checks remain OPEN (owner skipped settings-dependent device overrides; no visual/accessibility claim on 0.4.17).
- Compose runtime UI tests remain blocked on dependency approval (T-06); policy tests and compile checks are the host evidence.
- Existing constraints unchanged: DL-01 multi-page downloads blocked, online/external TTS deferred, protected 0.4.15 artifact and its REL-01 grant unchanged.
