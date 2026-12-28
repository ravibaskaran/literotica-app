# LitApp backlog

## Reading Desk backlog

**Active design: 1B / 2B / 3B plus per-story info.** Current candidate **0.4.22 / versionCode 32** (source freeze `a92e892b8049219ac418c4061e579c51fee61262`, tree `09ce6db8f7b10e0e1cd907ceb9883afc91abf503`; signed APK `.cache/release/litapp-0.4.22-arm64-v8a-signed.apk` 4,652,975 bytes SHA-256 `FBB8EF52AB23DD9CE25DC0593F0805C95FF4346861D1788CC3019437865FC25C`; packaged lib `4429F43F1966928978E580A038103AC9E7D2BA7CAB51D316CAF473A42D512627`; preflight PASS; **host + preflight verified, NOT installed** because the Poco was absent from ADB; latest installed remains 0.4.20 / versionCode 30 with historical partial smoke PASS). 0.4.22 carries the complete AUD-01..AUD-23 audit remediation plus closeout: Reader open ownership/cancellation, saved-search encode/decode symmetry and write-before-persist, Cloudflare WebView ordered async clear (owner-waived transient app-private cookie storage; no flush/log/DOM extraction), security boundary/cookie-jar/backup exclusion/vault fence fixes, Rust/FFI integrity/missing-revision/exact download page-total fixes, Listen fixes, UI fixes and release/QA tooling hardening (28-check selftest, CI push/PR + `-D warnings`). Host on frozen tree: Rust fmt 0 / 119 tests / Clippy 0; JVM **115 suites / 1140 tests**, 0 failures/errors/skips; lint 0 errors / 56 findings; full offline chain BUILD SUCCESSFUL 11m 25s (`.cache/closeout-0.4.22-host.log`); unsigned release 4,633,964 bytes. Independent QA on integrated diff PASS WITH FIXES (no Blocker/Major code defect; docs Major fixed; Minors fixed; AppState ownership tests are pure-JVM mirrors, T-06 Compose runtime blocked). Recorded limitations: legacy over-limit saved-search presets decode unreadable; `work:` downloaded-work restore rejected fail-closed; jump anchors are navigation hints with ownership/numeric bounds; Cloudflare WebView cookie persistence owner-waived. 0.4.21 and earlier evidence is historical exact-artifact only and not transferable. Status: NX-00, NX-01, NX-02, NX-05, NX-07, NX-08, NX-09, NX-11 and NX-12 host done; NX-04 partial (host); NX-10 device/visual/TalkBack/large-type checks OPEN; remaining device/live checks OPEN (Poco absent). Eight six-file release sets retained (0.4.15 owner-approved REL-01 artifact through 0.4.22); retention NOT applied; REL-01 OPEN for 0.4.19, 0.4.20, 0.4.21 and 0.4.22 (0.4.15 grant untouched). Per-story evidence and selector coverage are in [UI-NEXT-IMPLEMENTATION.md](UI-NEXT-IMPLEMENTATION.md). [Design](../design/UI-NEXT.md) — [Acceptance and code anchors](UI-STORIES.md) — [Plan](IMPLEMENTATION-PLAN.md#reading-desk-delivery). The table below replaces the proposed NX queue. Order within a priority follows dependencies.

| Priority | Epic | ID | Outcome | Prerequisite |
|---|---|---|---|---|
| P0 | E1 Foundations | NX-00 | Consistent components, chip meaning, accessibility and state contracts | None |
| P0 | E2 Discovery | NX-02 | Shared compact story rows with independent actions | NX-00 |
| P0 | E2 Discovery | NX-12 | Inline Story info on every eligible story, no read side effects | NX-02; agree NX-04 state shape |
| P0 | E2 Discovery | NX-11 | New story lead, direct Reader and discoverable hubs | NX-02, NX-12 for acceptance |
| P0 | E2 Discovery | NX-01 | Compact search, on-demand filters and applied constraints | NX-02, NX-12 for acceptance |
| P0 | E3 Continuity | NX-04 | Reader return to query, page, anchor, expanded story and focus | Integrate NX-01/11/12 |
| P0 | E3 Continuity | NX-07 | Downloads and native account stories without ownership leakage | NX-04/12 |
| P1 | E4 Reader | NX-05 | Independent Aa comfort sheet preserving passage | NX-04 |
| P1 | E4 Reader | NX-08 | Safe bottom Listen controls | NX-05 |
| P1 | E4 Reader | NX-09 | Reliable estimates and honest partial coverage | NX-04/05 |

P1 is in scope, not optional. NX-03 merged into NX-00. NX-06 merged into NX-01/11/07. NX-10 is a quality gate across stories; wide two-pane and permanently expanded duration presets are not selected. Keep earlier UX identifiers distinct.

## Released and earlier work

The 0.4.15 grant is artifact-specific. Older checkpoint and scheduling language below applies to its original release, not this queue.

[Execution order](IMPLEMENTATION-PLAN.md) · [Release evidence](PROGRESS.md) · [Acceptance matrix](READINESS.md) · [Product contract](../design/REQUIREMENTS-RESET.md)

Read top to bottom, highest priority first. P0 protects existing users and release integrity. P1 improves core reading. P2 adds discovery and reflection. A later independent story may run while an earlier one waits. All stories are open unless marked otherwise. Blocked and conditional are not passes. Listen is the next P1 feature after P0 triage. Product epic numbers are stable identifiers; use the execution waves for scheduling.

Historical 0.4.15 / 25 (retained only as the owner-approved REL-01 artifact; not the current candidate; see READINESS for 0.4.22), QA-follow-up Collections candidate from source freeze `e4db6a103dfe5483de97d366910d306e2b34017a` (strict user-list index/detail decoding with singular/plural media synonyms normalized conservatively while different families still conflict; unreachable work-boundary recovery corrected; dead returned-entry state removed; QA automation scripts hardened with stale XML cleanup, foreground confirmation, allowlisted per-mode ledgers and failed-ledger exit handling). Host gates PASS (Rust 106 / Clippy 0, JVM **100 suites / 964 tests**, lint 0 errors / 25 warnings / 30 hints, preflight PASS byte-exact native `707CF159...8F467`), signed candidate `.cache/release/litapp-0.4.15-arm64-v8a-signed.apk` SHA-256 `69DE2CD354B5F8B59E55D1D5BC275C7A6B53D6068C4D381F4F917B2027B97902`, installed in place on Poco with matching digest/version/firstInstallTime and data preserved. Device evidence: guest Account short form, owner SessionOnly sign-in, Favorite Stories/Read Later native, owner-reported Activity Current/Archive plus custom reading lists A/B native without browser and custom-list story Reader open/Back return, coordinator-verified sign-out isolation, cold launch guest and Library local data preserved. Second smoke pass 2026-12-27 on awake unlocked phone: guest-device preflight PASS 07:51Z, resume-signed-in preflight PASS 08:02Z, owner-reported signed-in walkthrough pass again, sign-out/cold-guest/Back/Library verified. Owner granted REL-01 for exact 0.4.15 / 25. Remaining OPEN (not observed, owner accepted): Details Check availability/separate Download, RD-01/RD-02/QA-01, Listen local audible/controls, DL-02 single-page offline, list search/sort/paging, signed-in process-death/relogin. Latest-only retention applied: only 0.4.15 six-file set remains. Device/live remaining checks OPEN; independent QA round 1 PASS WITH FIXES (all Low; source/tools/docs fixes applied, targeted recheck PASS WITH FIXES (all prior Low findings fixed; one non-blocking Low residual: order-dependent `audios` plural classification only, recorded as follow-up)); owner granted REL-01 for exact 0.4.15 / 25 on 2026-12-27.

Historical 0.4.14 / 24 (never installed; artifact removed by 0.4.15 latest-only retention; historical only): strict Collections decoding and QA-automation candidate from `36ea6b1` (strict positive integral IDs with absent/malformed/conflicting identity distinction; conservative conflicting type handling; duplicate workId rejection; null-like slugs/titles absent; explicit `stories_count` known/absent/zero semantics and query-scoped count preservation; honest empty/unsupported/malformed list states; check-vs-download recovery intent preservation; credential-free `tools/test_host.ps1` and safe `.cache/qa/status.json` `tools/qa_runner.ps1`), host gates PASS (JVM 100/963, lint 0/25), superseded by 0.4.15 Low-finding fixes before installation. Historical 0.4.13 / 23 data retained below.

Historical 0.4.13 / 23 (never installed; artifact removed by 0.4.15 latest-only retention; historical only): native Collections release candidate from `4980f7e` (custom story lists open natively via existing list-detail resolution; Favorite Stories/Read Later native labels cleaned; genuine external media under On Literotica; Details Check availability recovery and multi-page messaging fixed; Listen copy and signing/prune provenance safeguards strengthened), host gates PASS (Rust 106, JVM 99/954, lint 0/25, preflight PASS), installed 0.4.12 remained the last device artifact at that time. Native Collections device verification with Favorite Stories, Read Later and two owner-selected custom reading lists remained OPEN pending phone connection.

Historical 0.4.12 / 22 (at that time the latest installed artifact; artifact removed by 0.4.15 latest-only retention): availability/release-safeguard candidate from `994046d` (reachable Check availability for unknown download permission with no auto-download, Listen sample/default-engine copy cleanup, signing/prune mapping-ID and sidecar-hash safeguards), host gates and preflight PASS, installed in place on Poco with matching digest and owner-approved changed-screen smoke PASS. Latest-only retention at that time left only the 0.4.12 six-file set. 0.4.11 and earlier superseded; 0.4.8 NO-GO. Owner scope: single-page offline and local Google narration only; deferred capabilities are neither failures nor passes; safety checks remain mandatory. [Current matrix](READINESS.md) supersedes historical checkpoints.

## Follow-up: native member experience and lean QA

Open, not acceptance evidence. See [Account boundaries](../design/ACCOUNT-COVERAGE.md) and [execution order](IMPLEMENTATION-PLAN.md). Extend AC-01..03 and T-10 rather than cloning them. P0 release and Listen safety work takes precedence.

| Story | User outcome and acceptance |
|---|---|
| P0 MX-01 Session isolation | As a member I can leave safely. Exercise sign-in, failed verification, expiry, restricted section, delayed results, logout from list detail, another login and process death. No stale rows, query, pending route or Back access across sessions. Section denial is not logout. Preserve device data. Fix reproduced defects only. |
| P1 MX-02 Return to my place | From deep in My Lists, open a list, search, sort, page, read or inspect Details/Series and return. Keep the exact caller, applied query, draft, page, sort and scroll while in context. Closing detail restores parent index/offset. Current and Archive keep independent anchors when content still exists. Reset safely for changed data or session. No private disk state. |
| P1 MX-03 Native-first Account | Keep Home, published Activity and Collections primary. Make Favorites, Read Later and My Lists one-tap native destinations. Label the Home preview as published stories, distinguish local Continue and device actions. Group website-only Following and Tools under one secondary Website tools entry, remove duplicate Authors Activity links. Show actual destination and separate website login requirement in visible and spoken labels. Test unavailable browser and Back. Preserve approved chip styling and sign out. |
| P1 MX-04 Find and act | Filter the loaded list index locally by title/type with clear/reset and distinct empty, no-match, interrupted, restricted and retry states. No request per keystroke. Deduplicate shortcut lists by stable ID, keep unsupported media explicit. Verify supported story search, page-only sort labels, Reader, author, series, queue and device lists from Activity and list results. Never imply website changes or global sorting. |
| P2 MX-05 More native reads (conditional) | Evaluate Following, Authors Activity, broader activity filters and profile reads separately against approved first-party evidence for scope, identity, paging and errors. Implement only proven reads, including denial and empty cases. Otherwise mark each blocked with missing fact and keep named website actions. Never infer follows from publications. |
| P1 LEAN-01 One account representation | Replace duplicated LiveUserList conversion in AppState and LiveAccountScreen with one tested mapping. Preserve unknown privacy and media. Use one destination grouping and handoff label policy, not separate hard-coded ID lists. Verify parity for every supported destination. |
| P2 LEAN-02 Remove proven dead paths | Inventory production, tests, tools and docs. Start with AppState.setListenNetworkApproval and clearListenPreviewMessage, then test-only decideIdentityRecheck, findSearchShiftsReadingAnchor and buildReadingResumeModel. Check indirect use, contracts and missing wiring. Connect required behavior or move protection to production-path tests first. Seek deletion approval for files. Report net lines, files and dependencies. |
| P1 FAST-01 Measure the loop | Compare unchanged forced test runs and representative small source changes separately. Record median of at least three comparable warm runs each, compile, startup and execution costs, exercised counts and misses. Use existing Gradle filters for affected suites plus cross-cutting guards. Target 80% fewer cases per narrow iteration (at most 174 of baseline 872), not an 80% cut to release coverage. Expand to full on uncertain impact. Report real wall time, even if unchanged. |
| P1 FAST-02 Consolidate QA | Map duplicate fixtures and assertions to risks. Merge only equivalent inputs, boundaries and outcomes; use named cases with independent diagnostics. Prove replacement tests catch the original fault. Preserve independent security, negative, concurrency, migration, integrity, consent and recovery checks. No hidden loops to game counts, skips or CI weakening. Full release gate remains mandatory. |

**0.4.8 release-gate checkpoint (2026-12-26).** Confirmed defects fixed on host with focused regressions: AC-03 shortcut/section cancellation, Archive false New badges, unknown/blank media classification, slug validation, Date-published sort removal, list-detail handoff label, Listen follow-up timeout and uncertain-stop surface, preview route watchdog/stale token, bookmark selection-generation race, Find coverage invalidation, non-string pageText, backup v2 validation, single-page pages_total=1. Host: Rust 104 passed / Clippy 0; JUnit 97 suites / 937 tests; lint 0/25/28; signed 0.4.8 / 18 candidate `20EA9054...7384F`; 0.4.8 not installed (Poco disconnected); backup/restore and Reader timing declined for this check (WAIVED); 0.4.8 device/live gates OPEN; DL-01/multi-page/online/external deferred; T-06 blocked; REL-01 NO-GO.

**0.4.7 host checkpoint (2026-12-26).** MX-01..04 implemented and independently reviewed (host; device OPEN); MX-05 blocked on missing first-party evidence for Following, Authors Activity Latest Works/News Updates, broader activity filters and self-profile reads, with named website actions kept. LEAN-01 done (single `toRawMemberList`, one destination/label policy); LEAN-02 removed safe dead paths and test-only recheck helper, leaving `findSearchShiftsReadingAnchor` and `ReadingResumePolicy`/`buildReadingResumeModel` pending deletion approval/wiring. FAST-02 merged 18 equivalent cases preserving assertions; FAST-01 measured full 930-test median 43.18s vs narrow 169-test median 43.25s (81.8% fewer cases; wall unchanged due Gradle overhead). Listen 0.4.5/0.4.6 audit findings fixed and re-reviewed. Rust 103 passed / Clippy 0; JUnit 96 suites / 930 tests; lint 0/25/27; signed 0.4.7 / 17 candidate built; 0.4.7 installed in place on Poco KRTCNJXCR4JZ55OV 2026-12-26 (digest matched, Library preserved, Reader opened, local-only Listen settings neutral preview tapped, guest Account shell); signed-in MX/Activity/Lists and full device/live gates remain OPEN; DL-01 deferred; REL-01 NO-GO.
## Active checkpoint

[0.4.4 tickets](TICKETS-0.4.4.md) supersede older status notes: T-01 to T-04 complete on host; T-05/DL-01 deferred; T-06/SI-08 added test tooling awaits approval; T-07 to T-10 device/live open. Do not redo shipped work. REL-01 remains NO-GO.

## 0.4.3 host status (2026-12-25)

Host implemented and JVM/Cargo tested, device and live acceptance still OPEN: AC-01, AC-02, AC-03, RC-01, RC-02, RC-03, FN-01, FN-02, TY-01, TY-02, LB-01, LB-02, DS-01, DS-02, JR-01, JR-02, IN-01, IN-02. P0 safety gate DL-01 remains Blocked (no authoritative returned page positions); DL-02, QA-01, QA-02, QA-03, QA-04, RD-01, RD-02, SI-08, NA-09 and REL-01 remain open or blocked. No story is claimed device-verified from host totals alone.

## P0 · Audit epic A: correct and isolate signed-in state

| ID | User outcome | Acceptance |
|---|---|---|
| AC-01 | Expiry cannot revive a private list | In AppState.openMemberList bind the operation to the original session generation before any suspension. Expiry, logout or replacement must not restore old selection, query, draft, flags or results, nor cancel a newer account's request. Test late success, failure and same-session restriction separately. |
| AC-02 | Latest activity is current | After Current → Archive → Home show only Current events or its own loading, empty or retry state. Keep Archive position on return. Reverse response order and check delayed Archive cannot overwrite Current. |
| AC-03 | Favorites and Read Later open on the first tap | Tap before, during and after index loading. Resolve the latest intent once by stable list ID in the same session. Retry preserves intent; Back, superseding tap, logout and switch cancel it. Missing or restricted lists get an explicit state, never an unexplained generic landing. |
| SI-08 | Runtime regressions are detectable | Exercise AC-01 through AC-03 via actual AppState and rendered controls, including rapid taps, interrupted load, query/page return and stale responses. Pure helpers alone are insufficient. Record automation gaps separately. |
| NA-09 | Signed-in journeys work on this candidate | After SI-08, owner signs in on device. Check session-bound Activity, Archive, Favorites, Read Later, custom lists, query/sort/page, Reader return, expiry/restriction, offline logout, re-login, switching where available and cold-start guest. Back cannot reveal private data. Preserve local Library. NA-08 on 0.3.2 is historical only. |

## P0 · Audit epic B: safe release and recovery

| ID | User outcome | Acceptance |
|---|---|---|
| QA-03 | Backup and upgrade preserve data | On approved recoverable state verify in-place upgrade and Android picker export/restore. Reconcile included, skipped and excluded counts. Cancel, reject malformed input without mutation, confirm replacement, compare metadata and reopen retained offline works. No story text export. |
| DL-02 | Offline basics are dependable | On eligible single-page content save, cold-open without network, find text, open result, remove and verify index removal but retained bookmarks, notes, history, positions and memberships. Verify denial, interruption, retry and previous-copy protection. Multi-page repeat waits for DL-01. |
| RD-01 | Bookmark follows the intended passage | On device tap A, scroll to B, save twice, reopen B once. Test deliberate selection separately. A paragraph-one save alone does not pass. |
| RD-02 | Failed Find is recoverable | Fail once, retry unchanged text, jump previous/next, return and verify query, selection and scroll. No stale completion after change of work or revision. |
| QA-01 | Public navigation remains reliable | Verify named website action and Back, browser unavailable, shared links, guest discovery, exclusions, queue, resume and Details → tag search → Back. Preserve the recorded visual waivers. |
| QA-02 | First paragraph arrives promptly | Run the paired timing protocol in Readiness, report failures and sample size; no performance claim without comparable measurements. |
| QA-04 | Coverage and evidence are credible | Map removed or merged tests between 0.4.0 and 0.4.2 to retained behavior. Restore missing meaningful coverage. Reconcile warnings and audit evidence; distinguish previous versions, waivers and unrun tests. |
| REL-01 | Distribution decision is evidence-based | Require independent review, no unresolved release defects, all applicable P0 evidence, single-page DL-02, local Google LS-12, exact signed artifact checks and explicit owner authorization. DL-01, multi-page DL-02, OF-02 and online/external voice acceptance are deferred. Negative safety tests still gate release. |

## Deferred · Multi-page acquisition (rejection remains mandatory)

| ID | User outcome | Acceptance |
|---|---|---|
| DL-01 | Never publish the wrong pages | **Deferred pending authoritative returned positions and renewed approval.** Apply [page rules](PUBLIC-FOCUS-SOURCE.md) to both queue and full fetch. Reject missing, duplicate, reordered, mixed-revision or wrong-work pages. No guessed aliases, requested-position substitution or approval from successful online reading. Keep eligible single-page support independent. |

## P1 · 1. Intelligent reading continuity

| ID | User outcome | Acceptance |
|---|---|---|
| RC-01 | One-tap resume | Use one local resume model on Library and Account. Open the last intentional passage after reflow or restart. Display progress and remaining time only when supportable. Recover changed revisions explicitly; exclude deleted or unavailable items with a clear fallback. |
| RC-02 | Return to where I was | Add a bounded per-work jump history for Contents, Find and bookmark jumps. Return restores the original anchor, not a new bookmark. Repeated jumps unwind correctly; ordinary scroll does not flood history. Clear invalid anchors and keep screen Back distinct. |
| RC-03 | Continue a series | At verified end offer the next known instalment in order. Distinguish pages from works, handle gaps and last work, respect manual unread and never auto-advance, auto-save or mark the next work read. |

## P1 · 2. Dependable offline reading

| ID | User outcome | Acceptance |
|---|---|---|
| OF-01 | Understand and control transfers | Build on DL-02: show verified progress or indeterminate status, pause/resume where safely supported, cancel, retry and recover after process death. Recheck eligibility and revision; distinguish restart from resume. Do not persist unapproved partial text. |
| OF-02 | Trust long downloads | **Deferred with DL-01.** Validate every page before atomic replacement; simulate interruption, revision change, low storage and failed refresh. Old complete copy remains usable. Repeat DL-02 on a real eligible multi-page work offline. |
| OF-03 | Manage storage predictably | Show per-work and total size, completeness and refresh status. Explicit removal cleans text and full-text index together without removing user metadata. Reconcile orphaned index rows after failure. |

## P1 · 3. Personalised typography

| ID | User outcome | Acceptance |
|---|---|---|
| TY-01 | Choose a comfortable reading profile | Add font family and weight, paragraph, word and character spacing, alignment and custom contrast-safe colours alongside current size, margins and line spacing. Preview, reset and save day/night profiles. Migrate existing preferences without changing defaults or losing RC-01 position. |
| TY-02 | Read by scrolling or turning pages | After RC-01 and TY-01, offer optional paginated layout. Preserve the same text anchor across modes, profile changes and restart. Separate display pages from provider pages. No skipped or repeated paragraphs; long paragraphs and incomplete source coverage remain navigable. |

## P1 · 4. Smart Library and reading queue

| ID | User outcome | Acceptance |
|---|---|---|
| LB-01 | Find the next read quickly | Keep downloads-first access and surface Resume, Up next, In progress, saved-not-started and Completed with honest empty states. Reorder and remove queue items persistently without changing downloads or website lists. |
| LB-02 | Explore automatic local shelves | Derive short/long reads, unfinished series, recently completed and frequent authors from local metadata. Deduplicate by work ID, handle unknown lengths, update after edits/removal and never infer completion from opening. |

## P1 · 5. Personalised membership and secure continuity

| ID | User outcome | Acceptance |
|---|---|---|
| AC-04 | A simpler personal home | After AC-02, AC-03 and RC-01 use one destination hierarchy, retain the four colourful shortcuts and visible Sign out. Use concise source labels, Resume, current preview and session-only recent collections. Avoid duplicate navigation, invented counts and claims of followed-author data. Keep named website tools secondary. |
| NA-07 | Stay signed in safely | **Conditional on supported same-account token-only revalidation.** Apply [H-02](NATIVE-INTEGRATION-EVIDENCE.md). Only then offer encrypted opt-in, revalidate before display, test offline lock, expiry, revocation, opt-out, logout and account change. Otherwise retain B with no Remember. Never store or replay passwords. |

## P1 · 6. Navigation and Find

| ID | User outcome | Acceptance |
|---|---|---|
| FN-01 | Know exactly what Find searched | Distinguish loaded pages, complete eligible offline work and whole-story search. Provide snippets, match position, previous/next and RC-02 return. Whole-story mode requires proven complete coverage and permitted reads; otherwise explain the limit. Never shift the reading anchor just by searching. |
| FN-02 | Navigate by context | Provide an accessible timeline with chapter boundaries, bookmarks and progress. Preview then jump, return via RC-02. Unknown totals stay unknown. Verify long works and partial coverage without treating missing pages as read. |

## P1 · Audit epic C: consistent interaction

| ID | User outcome | Acceptance |
|---|---|---|
| UX-07 | Tags behave consistently | Inventory TagChip, TagChicklet and FlowChip callers. Share typography, spacing and state semantics while retaining discovery emphasis and quiet Reader variants. Test navigation, selection, removal and static metadata across Browse, Tags, Search, Details and Reader. Remove only proven duplication. |
| UX-08 | Less explanation, clearer ownership | Consolidate repeated guidance into one contextual message. Use source badges for Website, Local and Read-only. Keep eligibility, destructive confirmations, session limits and recovery actionable. No redesign of the approved baseline by implication. |

## P1 · 10. Listen: local Google narration

**Current scope:** LS-01 to LS-12 apply to local Google playback and safety. Positive online, external and cross-engine scenarios are deferred. Retain defensive regression tests.

**Historical 0.4.6 / 16 candidate (host only; LS-12 device/live OPEN).** 0.4.6 applies the 0.4.5 audit remediation: continuous engine reuse, automatic online-to-approved-local failover on network loss, bounded failover with Retry reset, separate consent save and playback, synchronous consent/preference persistence failure handling, source-policy default (local Google narration allowed; online/external neutral-preview-only until source permission evidence), system-default provider constraint (non-default engines neutral-preview-only because Android public APIs do not expose the bound engine), service handshake/timeout/notification-disabled fail-closed/onDestroy privacy fix, route watchdog, preview replacement and 25 production-controller tests. Host: 91 suites / 872 tests (138 Listen), lint 0/23/29, Rust unchanged 103. Independent re-review PASS. 0.4.6 install/device/live evidence is OPEN (Poco disconnected at install attempt); latest partial device evidence remains 0.4.5. No Listen behavior is attributed to 0.4.4. Build a spoken mode of Reader, not a new catalogue, subscription or audio export feature. LS-01 to LS-04 are mandatory safety and routing gates before sending story text. [Contract](../design/REQUIREMENTS-RESET.md) · [Architecture](../design/ARCHITECTURE.md) · [Proof matrix](READINESS.md).

| ID | Outcome | Acceptance |
|---|---|---|
| LS-01 | Know who receives text | Name the engine, explain local narration, require approval, support decline and revoke. No story text before consent or via previews. |
| LS-02 | Discover local voices | Select installed Google local voices matching language and system default. Explain missing data or unsafe recipient. Never silently download or substitute. |
| LS-03 | Choose multiple fallbacks | **Deferred beyond first release.** Configurable ordered list of engine + voice + locale + mode per language. Default Google online, then Google local if approved and installed, then any explicitly enabled compatible external choices in user order. Add, reorder, disable, remove, preview, set preferred and reset. Support multiple voices per engine. Revalidate choices after app restart or engine changes. |
| LS-04 | Recover without losing a sentence | For approved local Google voices only, try eligible choices sequentially with timeouts, one attempt per candidate per failure episode, no parallel disclosure. Never cross consent, language or local-only boundaries. Stop old queue, reject stale callbacks and restart at last confirmed sentence. Show selected fallback and reason. Exhaustion pauses with Retry/Choose voice; recovery does not switch mid-sentence or oscillate. |
| LS-05 | Start and control narration | Reader toolbar Listen starts at current passage; paragraph action starts there. Provide Play/Pause/Resume/Stop, previous/next sentence and paragraph, adjustable rate and pitch where supported. Persist preferences, not spoken text. Use locale-aware bounded segmentation, including oversized sentences, abbreviations and Unicode. |
| LS-06 | Move between reading and listening | Use RC-01 work, revision, paragraph and UTF-16 offset. Resume from confirmed speech, not queued progress. Reconcile scroll, Find, jump history, layout and pagination changes; never skip unheard text. Highlight supported ranges with sentence/paragraph fallback and optional follow. Manual scrolling suspends follow until explicitly resumed. |
| LS-07 | Listen across available pages | Use existing Reader loading limits and verified coverage only. Pause on gaps, revision change, challenge or loss of access. Retry from correct anchor; no duplicate narration. Complete eligible offline copies work with a ready local voice. Never manufacture page evidence, save audio or turn partial content into a download. |
| LS-08 | Listen with screen locked | User-started media playback service, media session, discreet notification, lock-screen and headset controls. Handle focus denial/loss, calls, task removal and cleanup. Stop on explicit stop or applicable content invalidation; no autoplay after process death, force-stop or reboot. No duplicate players. |
| LS-09 | Control audible privacy | Headphones-only option checks active output before starting and on route changes. Pause on wired/Bluetooth loss or uncertain protected route, including during failover; never automatically resume on speaker or reconnect. Generic metadata only. Verify with neutral speech; disclose device routing limitations. |
| LS-10 | Fall asleep safely | Offer off, 5/10/15/30/45/60 minutes, end of paragraph/page and known chapter. Show remaining timer, allow cancel/change. Stop queue and service, release focus and preserve anchor. No next-work autoplay. No restart of timer after engine switch. |
| LS-11 | Lightweight, integrated controls | Reader, compact controls and Listening settings use approved typography, accessible labels and existing themes. Expose actual selected voice, mode, speed, pitch, follow, timer and fallback status. No new main tab, model, microphone, billing or heavy player dependency. Report measured release APK delta, startup latency, idle resource release and gaps; target under 300 KB extra compressed versus equivalent build without Listen. |
| LS-12 | Prove it works | Independent production review and [local Listen acceptance](READINESS.md) on the exact signed candidate. Require audible playback, recovery, confidentiality and exclusion of deferred routes. A preview tap or simulated playback alone is not proof. |

## P2 · 7. On-device discovery

| ID | User outcome | Acceptance |
|---|---|---|
| DS-01 | Relevant, explainable suggestions | Use opt-in local signals from authors, tags, series and completions. Explain why, respect exclusions and hidden read works, deduplicate and diversify, offer reset/disable and a cold-start fallback. No private list ingestion or remote profiling. |
| DS-02 | Find a story for available time | Offer 10, 20, 30 and 60 minutes and long reads using existing estimates, later enhanced by IN-02. Mark unknown durations and loaded-result limits honestly. Preserve applied filters and Back. |

## P2 · 8. Highlights and reading journal

| ID | User outcome | Acceptance |
|---|---|---|
| JR-01 | Annotate a passage | Anchor local highlights and user notes to work, revision and range. Edit, delete and return across reflow; mark unresolved after source changes. Store offsets, not copied prose. Preserve existing bookmarks and notes. |
| JR-02 | Revisit and export my own notes | After JR-01 aggregate and search user notes and bookmark metadata by work and series. Preview and export only permitted locations and user-authored notes, never source excerpts, credentials or private feeds. Test cancellation, deletion, migration and backup exclusions. |

## P2 · 9. Private reading insights

| ID | User outcome | Acceptance |
|---|---|---|
| IN-01 | Understand reading habits | Opt-in local active reading time, estimated words, completed works, authors/categories, weekly/monthly summaries and queue estimates. Exclude idle/background time and duplicated opens. Test clock changes, explicit unread, reset, disable and data deletion. No telemetry or streak pressure. |
| IN-02 | Get personal time estimates | Calibrate only after sufficient valid IN-01 samples. Ignore outliers, use existing fallback for sparse/disabled data and never extrapolate from incomplete totals. Apply consistently to RC-01, LB-02 and DS-02. |
