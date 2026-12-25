# LitApp backlog: release assurance and nine reader epics

[Execution order](IMPLEMENTATION-PLAN.md) · [Release evidence](PROGRESS.md) · [Acceptance matrix](READINESS.md) · [Product contract](../design/REQUIREMENTS-RESET.md)

Read top to bottom, highest priority first. P0 protects existing users and release integrity. P1 improves core reading. P2 adds discovery and reflection. Epic numbers rank product value, not dependencies. A later independent story may run while an earlier one waits. All stories are open unless marked otherwise. Blocked and conditional are not passes. Text-to-speech is excluded.

0.4.2 is the installed candidate; 0.4.4 is the current host-built testing candidate, not the target version of all future work. Completed UI, authentication and cleanup history is in Progress. Existing IDs below carry forward outstanding acceptance only. Reproduce audit risks before fixing; do not rewrite a working path.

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
| REL-01 | Distribution decision is evidence-based | Independent review, no unresolved release defects, complete applicable P0 evidence including DL-01 and multi-page DL-02, signed artifact checks and explicit owner authorization. No silent scope reduction or approval by test count. |

## P0 safety gate · Part of epic 2

| ID | User outcome | Acceptance |
|---|---|---|
| DL-01 | Never publish the wrong pages | **Blocked on authoritative returned positions.** Apply [page rules](PUBLIC-FOCUS-SOURCE.md) to both queue and full fetch. Reject missing, duplicate, reordered, mixed-revision or wrong-work pages. No guessed aliases, requested-position substitution or approval from successful online reading. Keep eligible single-page support independent. |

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
| OF-02 | Trust long downloads | **Requires DL-01.** Validate every page before atomic replacement; simulate interruption, revision change, low storage and failed refresh. Old complete copy remains usable. Repeat DL-02 on a real eligible multi-page work offline. |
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
