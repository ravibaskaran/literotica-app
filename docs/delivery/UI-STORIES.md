# Reading Desk | stories and acceptance

**Selected, ready for implementation. No story below is a shipped claim.** [Design](../design/UI-NEXT.md) · [Interactive study](../design/mockups/reading-desk.html) · [Backlog](BACKLOG.md#reading-desk-backlog) · [Plan](IMPLEMENTATION-PLAN.md#reading-desk-delivery).

Four epics, ten delivery stories. Keep retired IDs searchable: **NX-03** merged into NX-00, **NX-06** merged into NX-01/11/07, **NX-10** now a cross-cutting quality gate. No standalone adaptive rewrite. NX-11 and NX-12 are new. All Android source anchors below are relative to `android/app/src/main/java/com/litapp/`.

## E1 · Consistent controls

### NX-00 · Shared roles and selection (includes NX-03)

As a reader I can distinguish a destination, a topic and an active filter without guessing from colour.

- Reuse `ui/Theme.kt`, `ui/DesignPrimitives.kt` and `ui/AdaptiveLayout.kt`. Map the selected palette to existing roles. Distinguish navigation tiles, outline tags, checked selection, removable constraints, static badges and destructive actions. First two trending tags must not look preselected.
- Define a shared story display contract: stable work ID plus instance context, title, true author, optional plain description/category, reliable duration, local availability, existing primary and supplemental actions. Keep consent, eligibility and navigation in existing owners. Define compact/spacious, expansion and Back semantics before parallel work.
- Check both palettes, keyboard and TalkBack names/states, 48 dp independent targets, scaled text, locale and motion settings. No wholesale component rewrite.
- **Depends:** none. **Verification:** focused formatting/selection tests and paired renders of representative controls.

## E2 · Discover, compare and inspect

### NX-02 · Compact story selector

As a reader I can compare titles, authors and expected length and still open a work in one tap.

- Start at `ui/LiveAccountScreen.kt` (LiveSubmissionRow and member actions), `ui/CatalogueScreens.kt`, `ui/SearchScreens.kt`, `ui/Screens.kt`, `ui/DeviceListsScreen.kt` and `ui/HistoryScreen.kt`. Inventory other callers. Reuse or adapt existing renderers without collapsing their different action policies.
- Use the shared hierarchy, reserve a distinct trailing info slot, substitute a spine for a redundant tiny title in Compact, retain Spacious covers. Keep accurate rank, period, selection, read state and existing save/list actions. No false author, zero-word filler, misleading estimates or accidental opening of unsupported media.
- **Depends:** NX-00. **Verify:** long and repeated titles, unknown duration, large counts, large type, mixed media, current sort visible, current story opens once. Compare five or more results without making a fixed row count a pass criterion.

### NX-12 · Expandable Story info

As a reader I can inspect a brief synopsis before deciding whether to read, without affecting my Library.

- Implement the complete [disclosure contract](../design/UI-NEXT.md#story-info--nx-12). Inspect `core/LiteroticaModels.kt` (LiveSubmission.description, LiveUserListContents.items), `ui/ReaderQuickSheet.kt` and the details path. Do not use LiveUserList.description or series text as a synopsis. Check projections that discard metadata before assuming availability.
- Add sibling Read and ⓘ targets; show just one panel per list under the selected row. Panel contains available metadata, short summary, optional More/Less, Collapse and the valid primary action. Expose expanded/collapsed semantics, restore focus, keep the tapped row visible. Never nest an info target inside another merged clickable surface.
- Inventory the lead and every story-list surface in the design. Record each as wired, not a story selector with reason, or OPEN with evidence. Wire all applicable rows, not just Search. Keep direct title-to-Reader, existing Details access, offline match anchors and permission checks.
- **Depends:** NX-02, shared return-state contract with NX-04. **Verify:** present, HTML-encoded, empty, whitespace, null-like, markup-only and long descriptions. Two same-title IDs, duplicate appearance in different sections, A→B toggle, repeated taps, scrolling/recycling, page append, filter replacement, rotation, collapse, sign-out, expiry and account switch. Assert no network, history, progress, download, speech, analytics or browser effect on toggles. Prove Reader Back returns to the same panel. No private live payload fixtures.

### NX-11 · Story-first Browse (includes NX-06)

As a visitor I can immediately open the first new story or choose a familiar hub.

- `ui/CatalogueScreens.kt`, `ui/NewStoriesScreen.kt`, `ui/LiveCatalogueRoutes.kt`, `ui/AppState.kt`: use the existing bounded New Stories feed. Never duplicate the lead in the same page, reorder the source, invent recommendations or fetch covers unnecessarily. Use a local decorative fallback. Separate ⓘ from the primary action. Keep an explicit All hubs entry even on failure.
- Preserve languages, Top Stories, A–Z categories, tag discovery, random/Spinner, Authors, Contests, New Stories jump/pagination, directory links and appearance. One wordmark; remove duplicate Account when a primary destination already provides it. No public account/history personalisation.
- **Depends:** NX-00 and NX-02; integrate NX-12 before acceptance. **Verify:** zero/one/many, missing metadata, feed refresh failure, page changes, offline and challenge; browse-to-search adds no implicit category. Restore originating mode/period on Back.

### NX-01 · Query-first Search (includes NX-06)

As a reader I see results rather than an always-open filter form.

- `ui/SearchScreens.kt`, `ui/SavedSearchesSheet.kt`, `ui/AppState.kt`: shared Browse/Search entry, one clear Filters action, visible submit and keyboard submit, Saved and current sort. Duration is on demand. When set, identify loaded-only scope, allow individual removal and clearing; retain all supported advanced fields and presets. No extra empty-state Filters action.
- Draft changes commit together. Back discards edits; Reset retains keywords. Never fetch while merely expanding local controls or invent unsupported combinations. Preserve non-duration results and paging. Selection is not inferred from trending colour.
- **Depends:** NX-00 and NX-02; integrate NX-12. **Verify:** author only, positive/excluded tags, multi-category, duration with no eligible loaded work, unknown time, clear one/all, submit, error retry, next page, filter return and Back. Check real request count versus local filtering.

## E3 · Preserve place and ownership

### NX-04 · Exact return context

As a reader I can open a story from any list and return without reconstructing my search.

- `ui/AppState.kt`, `ui/DetailsHistoryPolicy.kt`, `ui/Screens.kt`: keep the route, list identity, query, sort, loaded pages, section, stable row key, scroll offset, expansion and focus. Distinguish origin from prose anchor. Handle Reader → Details → Back and sheet-first Back without trapping users. Never restore a different or expired account’s panel. Clear stale callbacks.
- **Depends:** NX-02; agree contract before NX-12, integrate NX-01/11/12. **Verify:** second-page row with expanded description, same-title different ID, changed query, missing restored row, rotation, process loss and session invalidation. After a missing origin fall back to a valid parent without private data.

### NX-07 · Downloads and native Collections (includes NX-06)

As a reader I know whether a work is available on my device or belongs to an account list.

- Keep Downloads first, one Continue section, local queue/tools/history and existing colourful account shortcuts; no second dashboard. Apply NX-12 to eligible items in Library, History, lists, Activity and supported collections. Preserve local actions and restricted-session guards.
- Separate per-work offline state from list membership. Native favorites, Read Later and supported custom lists never imply a browser visit. Only named external actions leave the app. Maintain real empty, omitted-only, restricted, failed, offline and guest states.
- **Depends:** NX-04 and NX-12. **Verify:** local-only missing synopsis; custom A/B and native account lists, paging, logout/expiry while expanded, re-login, stale request rejection, local Library intact. No private captures or data-bearing reports.

## E4 · Reading and listening

### NX-05 · In-place reading comfort (3B)

As a reader I change page appearance without leaving the passage.

- `ui/Screens.kt`, `ui/ReaderQuickSheet.kt`, `ui/ReaderSettingsScreen.kt`: Aa opens a single sheet with immediate type size, spacing, independent page theme, Done and full settings. Reuse existing preferences. Keep the current sentence/block and offset through reflow. Closing does not unexpectedly revert a change. App theme and density stay independent.
- **Depends:** NX-04. **Verify:** open midway through a long paragraph, enlarge text, change spacing and page theme, dismiss, rotate, navigate to full settings and back. Confirm no new history entry, accidental bookmark or audio start. Preserve paginated and scrolling modes.

### NX-08 · Lower Listen controls (3B)

As a listener I can pause or stop immediately without losing the active sentence.

- `ui/ListenUi.kt`, `ui/Screens.kt`: compact lower transport above insets/footer. Preserve explicit start, active local status, one-tap Pause/Stop, reachable previous/next sentence, Return to narration, speed, voice, timer and full settings. Show blocking route/consent notices, even when collapsed. Never overlay the last readable line.
- **Depends:** NX-05. **Verify:** missing voice, denied consent, route loss, interrupted session, manual scroll, gap, retry, completion, local-only controls, landscape and scaled labels. An idle screen never speaks. Audible pass requires observation, not UI state.

### NX-09 · Truthful reading progress

As a reader I can tell a whole-work estimate from partial coverage.

- Review `ui/Screens.kt` and existing progress/coverage policies. Use reliable cumulative word information for complete text if available, with bounded computation keyed to content revision. No repeated whole-text work per scroll. For partial or windowed data without trustworthy totals show page/loaded coverage or no estimate. Never use mock scroll percentage, provider page count guesses or alter durable completion/bookmark rules.
- **Depends:** NX-04 and NX-05. **Verify:** uneven paragraphs, zero/unknown counts, partial/gap, loading more pages, final passage, chapter transitions, large works and both modes. Confirm footer and transport remain readable together.

## NX-10 · Cross-cutting acceptance, not a separate build

For every relevant route capture host tests, actual build identity, applicable registry row and light/dark references, observed outcomes or OPEN reasons. Check 392 × 816 dp where practical, large type, landscape, rail, focus, touch targets, TalkBack, reduced motion and resize. Retain the current adaptive rail and prose caps. No two-pane rollout, framework swap or device setting changes without approval. Use current test seams; T-06 remains blocked without approval. Never report simulation, historical waivers, hidden scenarios or private user data as a new device pass.
