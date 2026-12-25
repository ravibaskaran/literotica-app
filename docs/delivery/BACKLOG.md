# Implementation backlog

## 0.4.2 epic: adaptive rail, Details history and code-quality cleanup

Owner follow-up 2026-12-24 continued the approved UI implementation without promoting `UI-BASELINE.md`. Host changes only; device/live/visual checks remain OPEN and no authentication, download, backup or data-preservation rule was weakened.

| ID | Required result | Status |
|---|---|---|
| UI-10 Adaptive width navigation | Expanded width `>=600dp` uses a four-destination navigation rail; content capped at 640dp and Reader prose at 560dp; compact keeps the bottom bar; pure width-class helper tested. | Host verified (`AdaptiveLayoutTest`, rail scrollable, top-level only); expanded-width rail/landscape visual check waived by owner 2026-12-25 |
| UI-11 Details history stack | Tag search opened from Details restores the originating Details work, Back origin and deeper details stack; other origins do not capture. | Host tested (`DetailsHistoryPolicyTest`); full device reproduction open |
| UI-12 Code-quality cleanup | Pure Kotlin `SearchPresetCodec` without JVM `org.json`; remove unused `MemberCapability`, `MemberHubModel`, `MemberPerformance` and test-only/dead helpers, page-fetch counters, duplicate copy and unused imports; keep metadata-only backup copy honest. | Host verified; focused tests pass; metadata-only Privacy copy observed on Poco 0.4.2 2026-12-25 |
| QA-0.4.2 Independent review | Read-only review of the 0.4.2 diff; resolve confirmed findings and re-check affected paths. | PASS WITH FIXES; fixes applied (rail scroll and top-level-only rail, gated restricted-list Retry, consolidated browser copy, corrected docs, extra codec test); targeted re-check PASS with no new Blocker/Major; static review only, device/visual open |
| REL-0.4.2 Candidate | Version 0.4.2 / versionCode 12 signed candidate; Rust/Gradle/lint/R8/native checks; docs, cleanup, push. | Host candidate `.cache/release/litapp-0.4.2-arm64-v8a-signed.apk` (4,321,087 bytes, SHA-256 `E00CC37362073C09AE58B0C2CE7D7D64E9287F1AC982B412ACBA734BE270D701`) observed on Poco 2026-12-25: install-in-place digest match, preserved Library/storage counts, Reader/Find/bookmark, DEV-01 guest search message, guest Account copy and metadata-only Privacy copy. UI baseline approved; visual/a11y waived. Remaining functional device/live gates open; REL-01 not granted |

## 0.4.1 epic: "Tactile shelf, quiet page" UI implementation and AUTH-01 fixes

Owner assignment 2026-12-24 directed implementation of the [UI-PROPOSAL-0.4.0.md](../design/UI-PROPOSAL-0.4.0.md) direction. Source changes are host tested; `UI-BASELINE.md` paired references are unchanged until explicit owner sign-off. Device/live/visual checks remain OPEN; multi-page download DL-01 stays blocked and was not weakened.

| ID | Required result | Status |
|---|---|---|
| UX-01 Unified design system | `AppType` editorial roles, spacing/typography hierarchy, shared `SectionHeading`, `FieldLabel`, `AppButton`, `SourceBadge`, status banners and unified `TagChip` family; retire decorative uppercase `SectionKicker`. | Host verified 2026-12-24; visual/200%/landscape device checks open |
| UX-02 Signed-in Account dashboard | Compact 2x2 colourful chicklets (Favorites terracotta, Read Later pine, Activity slate, My Lists plum), Continue reading, Latest activity preview, grouped Website tools, visible Sign out, session-only badge; no generic Control Panel action. | Host verified 2026-12-24; device visual/TalkBack/negative matrix open |
| UX-03 Tags and discovery | One `TagChip` family with Navigation / Selectable / Removable / Static variants and semantics across Browse, Tags, Search, Details, Reader info; neutral tags around prose, accent in discovery. | Host verified 2026-12-24; device open |
| UX-04 Member collections and story rows | Coloured collection header, website/read-only badges, shared filter/sort/search, clear loading/empty/retry states, local progress where legitimate; no website mutations. | Host verified 2026-12-24; live/device open |
| UX-05 Reader, Library and supporting screens | Calm Reader and sheet typography; Details reads/save hierarchy and tag navigation; Library downloads-first with Continue reading emphasis; consistent Search/Offline/Privacy/Device Lists/Settings styling. | Host verified 2026-12-24; device open |
| UX-06 Motion and interaction | Restrained press/selection motion; motion gated by system animator scale via `rememberMotionEnabled()`; static state cues retained. | Host verified 2026-12-24; reduced-motion device check open |
| AUTH-01A Password visibility lifecycle | `CredentialFormState` masks and clears password after submit/cancel/failure; not in saved state; password keyboard stays sensitive while revealed; `toString` redacts password. | Host tested (`MemberCredentialFormPolicyTest`); runtime/device open |
| AUTH-01B Interrupted collection loading | `MemberCollectionLoadState` distinguishes NotRequested/Loading/Loaded/Empty/Interrupted/Failed/Restricted/ChallengeRequired; cancellation shows Interrupted, never false empty; stale errors cleared. | Host tested (`MemberCollectionLoadStateTest`); runtime/device open |
| AUTH-01C Account navigation consistency | Single authoritative `state.memberSection`; removed competing saved section state; retained AppState across rotation. | Source-verified; device rotation open |
| AUTH-01D Collection search restoration | In-session `memberListQueryDraft` and `memberListRequestedPage` restored in active session only; cleared on close/logout/account switch; pure helper tested. | Host tested helper; runtime/device open |
| AUTH-01E Independent member loading | Home Activity and Lists load independently under generation/operation guards; one failure does not block the other. | Source-verified; live/device open |
| AUTH-01F Logout and account isolation | Private state, draft, flags and pending routes cleared on logout/account clear; local Library preserved; remote logout best effort. | Source-verified; live/offline logout matrix open |
| PERF-01 Performance and code quality | Bounded cover-parameter LRU cache; Advanced Search category sheet virtualized as lazy rows (single column at >=150% font); reduced motion gate; unused `AccountTextField`/imports removed; `MemberHubModel`/`MemberCapability` retained as pure tested policy models then removed as unused in 0.4.2. | Host implemented; device performance open |
| QA-0.4.1 Independent review | Independent read-only QA over the 0.4.1 tree; resolve confirmed P2 findings and re-check affected paths. | PASS WITH FIXES, no Blocker/P0 or Major/P1; P2 fixes applied; targeted re-check PASS WITH FIXES with no remaining P0/P1 (static source review only; Gradle/Cargo/device separate) |
| REL-0.4.1 Candidate | Version 0.4.1 / versionCode 11 signed candidate; Rust/Gradle/lint/R8/native checks; docs, cleanup, push. | Host candidate `.cache/release/litapp-0.4.1-arm64-v8a-signed.apk` (4,304,703 bytes, SHA-256 `DD7BE4F29FECD1FAA4AA04DD4CAD400F2C5E772DF03663866BAAD5CEB3F81050`) recorded in [Progress](PROGRESS.md); Poco not connected so device/live gates open; REL-01 not granted |

## 0.3.2 epic: sign in and read as a member

[H-02 v2](NATIVE-INTEGRATION-EVIDENCE.md) · [Order](IMPLEMENTATION-PLAN.md) · [Proof](READINESS.md). B is the required process-only session. A adds optional encrypted restart. No guest-only 0.3.2.

| Story | Priority | Needs | Acceptance criteria | Status |
|---|---|---|---|---|
| NA-01 Review H-02 | P0 | None | Separate fresh issuance from verified profile and token-only restart. | Decision updated, not live proof |
| NA-02 Separate candidate and verified states | P0 | None | Split fresh and restore capabilities. Require current-generation session proof before acceptance, saving or reads. Reject missing/invalid expiry. No stuck checking, stale promotion, fallback-name identity or save in B. | Host verified 2026-12-24; H-02 v2 wiring host tested |
| NA-03 Isolate authentication transport | P0 | None | Per-attempt temporary cookies, bounded pinned requests, clear on every exit. Late logout and overlapping attempts cannot share or erase each other's cookies. No password retention, replay or secret logging. | Host verified 2026-12-24; clearance-only seeding added |
| NA-04 Make sign-out results precise | P1 | None | Distinguish deletion from durable signed-out marker, allow safe cleanup retry across restart. Separate local forget from best-effort remote logout. No stale retry clears a newer credential. | Host verified 2026-12-24 |
| NA-05 Prove production wiring | P0 | NA-02, NA-03, NA-04 | Exercise actual production orchestration and controls, not a parallel model. Cover failure, lifecycle, account switch, absence of vault writes in B, and guest regression. Keep live gate separate. | Host tested at production boundaries; AppState/Compose runtime and device/live gate open |
| NA-06 Native exchange | P0 | NA-01, NA-05 | Implement H-02 v2 through the production client, coordinator and AppState. Only fresh bound success promotes B. No verifier stub, saved password, arbitrary token promotion or B vault save. | Host verified 2026-12-24; device/live proof open |
| SI-01 Sign in | P0 | NA-06 | From cold Account, enter login and masked password, reveal accessibly, submit once, cancel or recover. Never restore the password. Keep guest reading. No generic Control Panel action on any branch. | Host verified 2026-12-24; live device form/login observed, full matrix open |
| SI-02 Member home | P0 | SI-01 | Show signed-in status, Activity, Favorites, Read Later, custom Lists and Sign out. No unverified identity or false saved indicator. Distinguish local and website data. | Host verified 2026-12-24; live device hub observed |
| SI-03 Published stories | P0 | SI-02 | Current and Archive: load, page, refresh, handle empty, partial, denied and retry. Filter to supported story events. Ignore stale replies. | Host verified 2026-12-24; live Current/Archive observed, negative matrix open |
| SI-04 Website collections | P0 | SI-02 | Resolve Favorites, Read Later and custom story lists by stable IDs, not names. Search, page and offer only supported sort. No website mutations. | Host verified 2026-12-24; live Favorite Stories search/sort observed |
| SI-05 Return to source | P0 | SI-03, SI-04 | Open Details or Reader and return to same section, list, query, order and position. Discard private return intent on logout, expiry or switch. | Host verified 2026-12-24; live Reader return observed; Details/scroll matrix open |
| SI-06 Sign out and switch | P0 | SI-02 | Immediately hide member data, invalidate work and clear session, including on offline logout. Report removal vs pending cleanup vs failure. Preserve local Library. Re-login cannot reveal previous account data. | Host verified 2026-12-24; live sign-out/re-login/cold guest observed; offline/switch matrix open |
| SI-07 Recover safely | P0 | SI-06 | Separate bad credentials, offline, timeout, manual challenge, section denial and expired session. Lock rejected credentials, offer explicit retry or re-entry. No retry loop or stuck progress. | Host verified 2026-12-24; full recovery matrix open |
| SI-08 Runtime coverage | P0 | SI-05, SI-07 | Exercise production AppState and rendered Compose controls through success and negative transitions including rotation, concurrent logout, stale responses, Back and process recreation. | Partial: live device success paths and cold restart observed; automated AppState/Compose, rotation, negative and visual matrix open |
| NA-08 Prove B | P0 | SI-08 | Owner completes native login, session-dependent read, sign-out, re-login and cold restart on device. No password retention, Remember option or saved B token. | Device/live verified for B 2026-12-24 on exact signed 0.3.2 artifact |
| NA-07 Remember session | P1 | NA-06 | Only if supported, opt in to encrypted token-only restart. Revalidate same account before private display. Handle revoked, offline, corrupt, legacy and expired records safely. | Conditional, unproven; A not included |
| NA-09 Candidate proof | P0 | NA-08 | Repeat B on exact signed artifact. If A included also require NA-07 and full A matrix. Record build and evidence separately. | B verified on exact signed 0.3.2 artifact 2026-12-24 (installed digest matches); A not included; REL-01 distribution open |
| RD-01 Bookmark anchor | P1 | None | Tap A, scroll to B, bookmark, reopen at B. Keep deliberate active selection and prevent duplicates. | Host fixed 2026-12-24; device reproduction open |
| RD-02 Find retry | P1 | None | Retry unchanged query after failure. Separate empty results, preserve match on return and invalidate stale work. | Host fixed 2026-12-24; device reproduction open |

## 0.4.0 epic: native UI audit and technical recovery

Source-only audit at `f093651`; findings and evidence in [UI-AUDIT-0.4.0.md](../design/UI-AUDIT-0.4.0.md). The proposed visual system [UI-PROPOSAL-0.4.0.md](../design/UI-PROPOSAL-0.4.0.md) is **DRAFT, not binding and not implemented** until owner sign-off; `UI-BASELINE.md` references are unchanged.

| ID | Required result | Status |
|---|---|---|
| UI-01 Rotation retention | Keep in-memory `AppState` across Activity configuration changes only; close on finish/process death; no auth/vault persistence change. | Source-verified + QA review fixes (`loadOnce`, restore cancellation); device rotation check open |
| UI-02 Theme and platform conformance | Map Material 3 color scheme from the LitApp palette; no Material purple defaults in dialogs/controls/sheets. | Unit-tested mapping (`ThemeTest`); runtime/device visual check open |
| UI-03 Navigation and touch semantics | Bottom tabs use `Role.Tab` + selected state and scaling `sp` labels; shared chips/tabs/sticky actions enforce 48dp targets; Browse Search/Filters are sibling 48dp controls. | Source-verified; TalkBack/200% device checks open |
| UI-04 Adaptivity and large text | Wrap/stack high-risk controls (Tags/Authors hubs, Advanced Search fields, Activity tabs/refresh, Find actions, dialogs); density tokens on local routes; IME padding. | Source-verified; 200%/landscape device checks open |
| UI-05 State honesty and recovery | Offline FTS off main thread with loading/error/retry and generation guard; download progress; always-removable offline copy; Device Lists error recovery; New Stories retry; challenge vs empty; Account empty/loaded gating and copy. | Source-verified + pure helper tests; device flows open |
| UI-06 Privacy and backup copy | Metadata-only backup copy, explicit includes/excludes, scrollable preview dialogs, skipped-entry counts before restore. | Unit-tested copy/helpers (`PrivacyBackupCopyTest`); SAF round trip open |
| UI-07 Account accessibility | Account tabs `Role.Tab`, row source/saved semantics, saved badge wording, in-app challenge CTA only, 48dp filter field. | Source-verified; TalkBack/live negative matrix open |
| UI-08 Visual direction | "Tactile shelf, quiet page": Account destination chicklets, unified tag system, kicker removal, expanded-width rail, component consolidation. | Implemented in 0.4.1-0.4.2 (see 0.4.2 epic above); `UI-BASELINE.md` promotion awaits owner sign-off |
| UI-09 Remaining source follow-ups | Cover caching, Advanced Search category virtualization, Cloudflare browser CTA, `MemberHubModel` wiring/removal, reduced-motion gating. | Addressed in 0.4.1-0.4.2: cover LRU cache, category sheet lazy rows, external Browser CTA removed, reduced-motion gate; unused `MemberHubModel`/`MemberCapability` removed in 0.4.2; device checks open |

## Other required work, independent of authentication

| ID | Required result | Status |
|---|---|---|
| DL-01 | Establish authoritative returned positions on an approved eligible multi-page work. Apply [page rules](PUBLIC-FOCUS-SOURCE.md) consistently in queue and full fetch. | Blocked on evidence; resolver fails closed for unapproved aliases |
| DL-02 | Verify single and multi-page download, interruption, retry, offline search, refresh rollback, export eligibility and removal on device. | Single-page checks open; multi needs DL-01 |
| QA-01 | Run visual, accessibility, guest, search, share, Reader, queue and navigation regressions on the exact build. | Partial: guest DEV-01 search result messaging observed on 0.3.2; 0.4.0 candidate host verified only and not installed; visual/accessibility/rotation/Reader/queue/share/navigation matrix open |
| QA-02 | Compare first-paragraph timing to the full-fetch baseline using the paired protocol. | Live baseline required |
| QA-03 | Prove backup, controlled restore and signed upgrade without data loss. | Owner/device required |
| REL-01 | Check final artifact and reconcile NA-09, DL and QA evidence, approvals, unresolved warnings and independent review. | No distribution approval; 0.4.0 signed testing candidate recorded, device/live matrix open |

[Readiness](READINESS.md) owns the full test matrix. Update this queue only when state changes. Keep test results in [Progress](PROGRESS.md).
