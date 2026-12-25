# LitApp UI audit, 0.4.0 (source-only)

**Scope:** source audit at `f0936516bd9ecdb9be694bf62a70ba3ca5b9ad26` with a 0.4.0 technical fix pass. The Poco (`KRTCNJXCR4JZ55OV`) was not connected during this pass, so **no rendered, TalkBack, 200% font, landscape or dark/light visual acceptance is claimed**. Device checks remain OPEN in `READINESS.md`.

**Method:** four parallel read-only audits covered discovery/reader, library/offline, account/collections and shared components/tests. Findings were then implemented only where they were technical conformance, accessibility, state, copy or performance fixes; visually different proposals are in [UI-PROPOSAL-0.4.0.md](UI-PROPOSAL-0.4.0.md) and are **not binding until the owner signs off**.

## Audited routes

Browse, Categories, Rankings, Tags hub, Authors hub, Contests, New Stories, Story search, Advanced filters, Story details, Reader, Reader Quick Sheet, Contents, Find, Library, downloads, reading queue, device lists, save destination, history, offline search, Privacy & storage, App appearance, Language sheet, Account (checking, guest, locked, unverified, verified hub), Activity Current/Archive, Lists and a signed-in collection, plus shared navigation, banners, dialogs and buttons. Loading, empty, error, disabled, offline and challenge branches were reviewed in source.

Approved reference selectors remain those in [UI-BASELINE.md](UI-BASELINE.md): FOCUS-BROWSE / NATIVE-GUEST, STORY-SEARCH, FOCUS-READ / LOCAL-READ, LOCAL-WORK, LOCAL-LIBRARY and RECOVERY. The Account registry (`NATIVE-GUEST` / `BROWSER-ENTRY`) still contains stale browser-hosted credential/control-panel wording; the 0.4.0 proposal asks for owner sign-off on new native Account pairs.

## Fixed in the 0.4.0 technical pass (source-verified, runtime open)

| Route / area | Severity | Category | Finding | Change / source |
|---|---|---|---|---|
| Global / rotation | P0 | State preservation | `AppState` was created with plain `remember`, so Activity recreation lost Reader, Search and Account context. | `MainActivity` retains one process-in-memory `AppState` across configuration changes only (`onRetainCustomNonConfigurationInstance`), closing on finish/process death; never persisted. Startup `load()` is now `loadOnce()` so a retained state does not re-run interruption recovery on rotation, and a cancelled vault restore can retry. Source-verified and QA-reviewed; device rotation check open. |
| Global theming | P1 | Platform conformance | Material 3 controls, dialogs, ripples and sheets used default Material colors instead of the LitApp palette. | `Theme.kt` `materialColorScheme(palette, dark)` maps legacy and surface-container roles, wrapped once at `AppRoot`; `ThemeTest` covers both themes. Runtime appearance and device visual check open. |
| Bottom navigation | P1 | Accessibility / large text | Tabs had no `Role.Tab`/selected state; labels forced `12.dp.toSp()` so 200% font did not scale; destinations were uneven. | `Screens.kt` `BottomBar` uses `selectable(role = Role.Tab)`, merged labels, `12.sp` with two-line support and weighted destinations. |
| Shared controls | P1 | Touch targets | `FlowChip` 42dp, segmented period tabs 40dp, sticky primary 46dp, Contests browser 42dp, Browse Filters nested/below 48dp. | `DesignPrimitives.kt` enforces 48dp minimums, real selected semantics and two-line chip labels; `CatalogueScreens.kt` splits Search and Filters into sibling 48dp controls. |
| Browse search copy | P2 | Copy honesty | Hint promised tags/authors but opened story-only search. | Hint is "Search stories". |
| IME / filters | P1 | Adaptivity | Keyboard could hide the pinned Advanced Search actions. | Root app column calls `imePadding()`; Find/History/DeviceLists/Offline use `LocalDensityTokens.gutter`. |
| Contests | P2 | Recovery | Browser failure was silent and the action used a Unicode arrow at 42dp. | Captures `openPinnedSiteBrowser` Boolean, shows a polite live-region error and uses `LitIcons.Globe` in a 48dp target. |
| Library download jobs | P1 | Progress feedback | Active downloads showed only text; no visual progress semantics. | `Screens.kt` adds a 4dp progress bar using pure `downloadJobProgress` with percentage/preparing semantics; test added. |
| Library remove copy | P1 | Functionality / resilience | "Remove copy" disappeared when storage usage reporting was unavailable. | `StoredRow` always exposes removal for offline rows; bytes remain optional. |
| Reading queue | P2 | Performance | `queue.indexOf(item)` was O(n²) per composition. | `itemsIndexed` supplies the index. |
| Save destination | P1 | Copy honesty | An unsaved work said "Private · available offline" even though saving a flag is not a download. | Copy now says saving a local flag does not download story text. |
| History | P1 | Copy honesty | Promised a pause control that does not exist. | Row is "Clear reading history · Remove local history only"; uses density gutter. |
| Privacy & storage | P1 | Copy / disclosure | Backup copy implied downloaded stories were included; "Reading storage figures." was incomplete; backup scope omitted queue/presets/suggestions/cache preferences. | `PrivacyScreen.kt` metadata-only copy reconciled, explicit included/not-included note, polite loading copy, dialogs scroll with bounded height. |
| Restore preview | P1 | Preview integrity | Skipped entry counts were hidden before confirmation. | `restoreSkippedDetail` renders skipped history/positions/bookmarks/saved/list items; test added. |
| Offline library | P1 | Performance / recovery | FTS ran synchronously on the UI thread; debounce showed a blank area; failures escaped the effect. | `AppState.searchEverywhere` runs on `Dispatchers.IO` with generation/query guards, `Loading`/`Error` state and Retry; `OfflineScreen` announces "Searching stored text…" and failure. |
| Device lists | P1 | Resilience / adaptivity | Fixed 20dp gutter ignored Spacious density; refresh/mutations had no inline recovery. | Uses density gutter, load error banner with Retry, guarded delete/remove/add errors. |
| Reader / Find | P2 | Large text | Matches count and Previous/Next sat in one fixed row; Find used a fixed 16dp gutter. | Matches stack above 48dp Previous/Next; density gutter. |
| New Stories | P2 | State coverage | Page-1 empty state promised retry/page 1 without a control. | Empty state shows Retry on page 1 and "Go to page 1" on later pages. |
| Series / Author | P2 | Empty vs challenge | Challenge state could also show "No works"/"No stories". | Empty copy is suppressed while a challenge URL is active. |
| Tags / Authors hubs | P1 | Large text | Sort/gender controls were in fixed non-wrapping rows. | `FlowRow` wrapping with 48dp chips. |
| Account surface | P1 | State integrity / copy | Empty Activity/Lists copy could appear before a successful load; Checking copy said "Checking saved login" in SessionOnly; pending route used raw enum name; side-by-side Activity tabs/Refresh risked clipping; `AccountTextField` had no 48dp minimum. | Empty copy is gated on `memberActivityLoaded` / `memberListsAreLoaded()` and challenge clearing; copy is "Checking account status" and friendly destination labels; tabs/refresh stack and wrap; tabs use `Role.Tab` selected semantics; text field has 48dp minimum. |
| Account row semantics | P1 | Accessibility | `WebsiteRow` omitted source label; `LiveSubmissionRow` omitted the saved badge from its merged description; badge said only "Saved". | Merged descriptions include source/saved/winner/metric; badge says "Saved on this device". |
| Browser challenge CTA | P1 | Conformance | `LiveStatusBanner` offered a browser fallback that cannot return clearance while in-app verification exists. | Only "Verify in app" is offered when an in-app verifier exists; browser fallback remains only when no in-app path exists. |
| Cloudflare error | P2 | Accessibility | Browser failure was plain text. | Polite live-region message. |
| Startup | P2 | Performance | Initial `listWorks`/download database reads ran on the main dispatcher. | `AppState.load()` batches those reads on `Dispatchers.IO`. |

## Independent QA review

An independent read-only QA pass on the 0.4.0 tree returned **PASS WITH FIXES**. Fixed before the candidate: startup `load()` re-running interruption recovery on rotation (now `loadOnce()`), cancelled vault restore not retryable (now reset on cancellation), remaining Material surface-container roles, Account section scroll sharing, Device Lists error title/dialog coupling, and FlowChip duplicate selected wording. No protected auth, vault, backup, download or signing files changed. Remaining observations are the device-open items and follow-ups below.

## Open findings and owner decisions

### 0.4.1 implementation status (2026-12-24)

The owner's 0.4.1 assignment directed implementation of the [UI-PROPOSAL-0.4.0.md](UI-PROPOSAL-0.4.0.md) direction. **Implemented in 0.4.1 (source and host tests):**

- `AppType` editorial roles in `Theme.kt`; `SectionHeading`, `FieldLabel`, `AppButton`, `SourceBadge` and unified `TagChip` (Navigation / Selectable / Removable / Static) in `DesignPrimitives.kt`; decorative uppercase `SectionKicker` eyebrows replaced across screens.
- Signed-in Account dashboard: compact 2x2 colourful `HubChickletCard` destinations (Favorites terracotta, Read Later pine, Activity slate, My Lists plum), Continue reading, Latest activity preview, grouped Website tools, session-only badge; guest form rebuilt with `CredentialFormState` masking/clearing policy.
- AUTH-01A password visibility masked after submit/cancel/failure and not rememberSaved; AUTH-01B `MemberCollectionLoadState` (NotRequested/Loading/Loaded/Empty/Interrupted/Failed/Restricted/ChallengeRequired) with interrupted-load handling; AUTH-01C `state.memberSection` authoritative; AUTH-01D `memberListQueryDraft` in-memory; AUTH-01E independent Activity/Lists loaders; AUTH-01F draft and load flags cleared on logout/account clear.
- `Cover.kt` bounded LRU parameter cache; reduced motion via `rememberMotionEnabled()` (system animator scale); `CloudflareVerifyScreen` external Browser CTA removed (in-app Verify in app + Done & retry only); Advanced Search category sheet virtualized as chunked lazy rows; `MemberHubModel`/`MemberCapability` reviewed and retained as pure tested policy models with no production caller yet (removed as unused in 0.4.2).
- Bottom navigation selected semantics, 56dp min height, `sp`-scaling labels; detail tags navigate to search; offline/backup metadata-only copy reconciled; `AppState` retained across configuration changes via `onRetainCustomNonConfigurationInstance` (process death still resets to guest).

**0.4.1 independent QA:** first read-only review returned PASS WITH FIXES (no Blocker/P0 or Major/P1); accepted P2 findings were fixed (tag-search Back restoration, signed-in sign-out note, Home list failure copy and zero counts, duplicate inline retry, restricted-state flags, dead code, TagsHub selection semantics, FlowChip accent/actions, single-column category sheet at large font, metadata-only backup copy/detail, password redaction) and a targeted re-check returned PASS WITH FIXES with no remaining P0/P1. Residual minor notes (deeper Details stack history after tag-search return, restore copy nuance, restricted-list transient copy) were recorded in [Progress](../delivery/PROGRESS.md); 0.4.2 restores the deeper Details stack and adds Retry to the restricted-list state. The review was static source only; it did not run Gradle, Cargo or device checks.

**0.4.2 follow-up (host):** expanded-width navigation rail at `>=600dp` with 640dp content cap and 560dp Reader prose cap (`AdaptiveLayout.kt` + tests); deeper Details stack restoration after tag search (`DetailsHistoryPolicy.kt` + tests); pure Kotlin `SearchPresetCodec` (no `org.json` on the JVM path); metadata-only restore copy clarification; dead-code consolidation (removed unused `MemberCapability`, `MemberHubModel`, `MemberPerformance`, test-only helpers, page-fetch counters, redundant copy and unused imports). Device and visual evidence is not claimed.

**Owner decision 2026-12-25:** the "Tactile shelf, quiet page" 0.4.2 design is approved as the binding baseline in `docs/design/UI-BASELINE.md`. The owner waived rendered light/dark 392 x 816 dp comparison, expanded-width rail/landscape visual review, TalkBack, 200% font, rotation and reduced-motion device checks. Still open on device/live: backup/restore file picker, single-page offline save/reopen/search/removal, RD-01/RD-02 full reproductions, website-only action Back and account negative paths. Multi-page offline download (DL-01) remains Blocked on authoritative returned-page-position evidence and was not weakened.

### Device and live checks OPEN

Every rendered visual comparison (392 × 816 dp light/dark), TalkBack order/roles/announcements, 200% font, landscape/rotation, reduced animation, restore/backup file picker, single-page offline save/reopen/search/removal, RD-01/RD-02 handset reproductions and Account negative paths remains **OPEN**. Multi-page offline download (DL-01) remains Blocked on authoritative returned-page-position evidence and was not weakened.
