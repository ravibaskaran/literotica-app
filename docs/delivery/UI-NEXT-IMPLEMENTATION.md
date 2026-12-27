# Reading Desk implementation status

Implemented in the **0.4.16 / versionCode 26** host candidate (source freeze `ac4d24c`, 2026-12-27). This file records what changed and what was actually checked; it does not promote any design reference or grant distribution readiness. The 0.4.15 candidate (`69DE2CD3...97902`) and its REL-01 grant are untouched.

- Signed candidate: `.cache/release/litapp-0.4.16-arm64-v8a-signed.apk`, 4,599,615 bytes, SHA-256 `C212D3F3714BFFED634A6799767C229144A94D8117361181E4CF64668E2605E9`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, packaged lib `707CF159C31FCABFD9AE374B6E44A6512CF89C41C95C6C879E6A611D4EE8F467`, mapping pg_map_id `1c48ac0f1ac8a1ae8a3441da4af94b07fc2ab77c2f31646c006d66b7a89d35de`. Preflight PASS (`.cache/preflight-0.4.16.log`).
- Exact-0.4.16 device smoke (2026-12-27, Poco KRTCNJXCR4JZ55OV): installed in place over 0.4.15 (`adb install -r` Success; pulled base.apk SHA-256 matched `C212D3F3...605E9`; versionCode 26 / 0.4.16; firstInstallTime `2026-12-20 16:26:18` preserved; data preserved). Guest smoke passed for the New Stories lead, inline Story info and Reader Back preservation, staged Search Filters time limit and removable chip, Aa comfort sheet immediate size/theme, bottom Listen transport Pause/Stop/More (local Google en-AU voice, no service after Stop), and Search inline info; guest-device preflight PASS (`tools/qa_runner.ps1 -Mode guest-device -ApproveDevice`). Signed-in smoke (owner entered credentials directly on the phone): Home Activity, Activity Current/Archive and native Favorites/Read Later exposed Story info buttons; Current and Favorites expanded with Collapse/Read; Archive started collapsed. Known UI defect OPEN: Search row metadata duplicates the reliable duration (`author · about N min · about N min`) because `StorySelectorRow` receives both `duration` and the Unread `extraMetric`; fix by deduping identical meta parts or omitting the Unread `extraMetric`, then re-freeze/rebuild as an approved replacement (recommended 0.4.17 / versionCode 27). Not run: light/dark visual comparison, TalkBack, 200% font, landscape/rail, process death/account switch, sign-out/cold guest on 0.4.16, audible confirmation on 0.4.16. Both 0.4.16 and 0.4.15 six-file sets retained (0.4.15 remains the owner-approved REL-01 artifact; no retention until a verified replacement).

## Model configuration

- Coordinator: `opencode-go/deepseek-v4.1-flash` (this session).
- Implementation and review subagents: `opencode-go/muse-ember-1.1#xhigh` (a read-only probe returned Name Muse Ember 1.1, provider `opencode-go`, model `muse-ember-1.1`; the `#xhigh` variant was accepted by the harness with no substitution or downgrade notice). The probe could not report the resolved reasoning-effort value itself, so the exact `xhigh` setting is asserted from the requested configuration, not independently measured.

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
| NX-02 | Host done | Compact `StorySelectorRow` on Search (spine replaces cover); `LiveSubmissionRow` rows use reliable duration only; ranks, saved/period states kept | No device render comparison; large-type/landscape OPEN |
| NX-12 | Host done (inventory below) | Info button + inline panel on every wired selector; synopsis cleaned once inside the panel (blank, markup-only and null-like show "No summary available."); More/Less for long text; Collapse and primary action; no fetch | No Compose UI test dependency; no device/rotation checks |
| NX-11 | Host done | New Stories feed promotes the first valid story once as illustrated lead; lead excluded below; separate info button; hubs/paging/jump/retry untouched | No visual comparison; live/offline device checks OPEN |
| NX-01 | Host done | Always-visible duration grid removed; time-limit presets inside Filters; `Time limit +` and removable chip on results; loaded-only scope note; current sort shown; Saved and Filters retained | Search request counts on device not measured |
| NX-04 | Partial | Disclosure survives Reader/Details Back and rotation; Back only consumes the list that owns the panel; same-family replacement closes, paging keeps, other lists and account lists do not disturb it; existing search/list return state reused | Process-loss/account-switch device runs OPEN |
| NX-07 | Host done | Library/Downloads first unchanged; info wired on Library downloads, continue, queue, suggestions, local discovery, reading shelves, history, offline works, device lists, native member lists and Activity (home/Current/Archive with session-scoped keys); primary labels reflect read state | No device signed-in/restricted runs in this pass |
| NX-05 | Host done | `ReaderComfortSheet` opened from Aa: immediate text size and spacing steps, page theme independent of app theme, Done, Full settings; applies through existing `applyReaderSettings`; no history/bookmark/audio action | Device reflow/rotate checks OPEN |
| NX-08 | Host done | `ListenCompactBar` now delegates to `ListenBottomPlayer` at the bottom footer above the inset: status, Pause/Play, named Stop, More expander with speed, voice, timer, prev/next sentence, Retry, Load next page, Return to narration; blocking notices visible collapsed; no autoplay | Audible/device checks OPEN |
| NX-09 | Host done | `ReaderProgressFooter.kt`: complete text with reliable word progress shows percent and words read; partial or windowed shows page/loaded coverage only; prefix sums computed once per block list; footer bar uses the same percent | Device uneven-paragraph/partial checks OPEN; no Compose UI test |

## NX-12 selector inventory

Wired: Search results; New Stories lead and rows; category feeds (ranked/unranked); Series works; Author works; Contests winners; member list items; Details similar stories; account Activity rows (Home preview, Current, Archive); Library downloads, continue reading, reading queue, suggestions, local discovery, reading shelves; History; Offline works; device lists items.

Not a story selector: author directory rows (Authors hub), tag tiles, series/collection containers, list headers, chapter/contents rows, comments (not story rows), unsupported-media notices.

## Independent QA

- Round 1 (muse-ember-1.1 xhigh, read-only): FAIL with 1 Blocker and 4 Majors. Fixed: Back no longer consumed in Reader; panel cleans synopsis inside; Activity and Library shelf rows restructured as sibling targets; disclosure reconcile stops other lists closing the origin panel; Filters time limit staged with the draft and cleared by Reset.
- Round 2: PASS WITH FIXES (2 Majors, 3 Minors). Fixed: Back now consumes only the panel on the current list; reconcile compares list family (route + identity) so Library sections and account lists stay independent; shelf/Activity panels show Read or Resume; Listen notice filtered per part, not after joining; unused progress locals and import removed.
- Final confirmation on the round-2 fixes: PASS WITH FIXES, only 2 Minors: catalogue Back mapping used a catch-all else branch, and several panels still hardcoded Read for in-progress works. Both fixed: explicit tab-to-list mapping in `storyInfoPanelOnTab`, and `AppState.storyPrimaryLabel(workId)` now feeds the primary label of `LiveSubmissionRow`, History, Offline, device lists, discovery, Continue, queue and shelves/Activity panels. The re-run after those edits is recorded in the delivery report.

## Verification run in this pass

- `:app:compileDebugKotlin` + `:app:compileDebugUnitTestKotlin`: PASS.
- Focused: `ReadingDeskPolicyTest` 19 tests, `ReaderProgressFooterPolicyTest` 12 tests: PASS.
- Full offline host chain for 0.4.16 / versionCode 26 (cargo fmt, cargo test 106 passed, cargo clippy -D warnings; Gradle testDebugUnitTest, lintDebug, assembleDebug, lintVitalRelease, minifyReleaseWithR8, assembleRelease; in-process Kotlin, incremental off): **BUILD SUCCESSFUL in 11m 6s** (`.cache/reader-run/desk-0.4.16-host.log`).
- JVM: 102 suites / 995 tests, 0 failures, 0 errors, 0 skipped. Rust 106 passed, Clippy 0, fmt 0.
- Lint: 55 findings (AutoboxingStateCreation 30, UseKtx 21, ChromeOsAbiSupport 1, DataExtractionRules 1, ObsoleteSdkInt 1, OldTargetApi 1), no errors.
- `tools/test_host.ps1` was PASS (Rust 106, JVM 102/995) before the last label-only edits; the full offline chain above was re-run on the final tree including those edits.
- Not run: signing, install, device checks, visual comparison (signing result is recorded in PROGRESS/READINESS and the delivery report).

## Remaining

- Device, live, visual and accessibility checks on a new candidate require owner approval for version, signing, installation and retention; none ran here.
- Compose runtime UI tests remain blocked on dependency approval (T-06); policy tests and compile checks are the host evidence.
- Existing known constraints unchanged: DL-01 multi-page downloads blocked, online/external TTS deferred, protected 0.4.15 artifact unchanged.
