# RD67 | Explore the story without leaving the reading page

Written against: `de656b0eb83935469f64041fb36b9a4e27acbdb3` (0.6.6/41). Target 0.6.7/42, planned, not implemented. Kotlin paths below are relative to `android/app/src/main/java/com/litapp/`.

## Evidence chain

`ui/Screens.kt:ReaderScreen` opens the info sheet and Contents separately. Scrolling uses one leading header and paragraph index offsets such as targetIndex + 1. Paged reading computes a separate viewport. Adding three independent lazy-list items could misdirect jumps, restore and Listen highlighting. `ui/ReaderQuickSheet.kt` already owns story metadata; `ui/ContentsScreen.kt` owns chapter navigation. `data/Models.kt:ReaderManifest.chapters` is distinct from series installments.

## Design decision

Inside the reading page, below the title and before the prose, show three compact disclosure headers **Tags**, **Story details**, **Chapters**. Their contents are hidden by default. Let headers wrap as a compact group at normal widths and stack at large type. A tap reveals inline content, not a new screen or full-screen modal. More than one may be open. Do not pin a permanent panel over the text.

## Reuse and changes

1. Host the group in the existing scroll header, not in the paragraph data or a new counted list item. In paged mode render the same controls outside the prose model, keep navigation reachable and remeasure available height around the same logical reading anchor. Constrain long expansions with a bounded preview plus explicit full view. No nested unbounded scrolling. Do not change the measured prose, spoken text, bookmarks or progress denominator to include UI.
2. Tags: inherit TAG67’s cleaned same-story collection and chip actions. Story details: reuse the cleaned synopsis, author, category, duration, stats and available metadata from Info. No duplicate title block, invented fields or auto-fetch. Chapters: derive from the current manifest and existing chapter-progress/navigation policy. Highlight and announce current chapter; preview current and adjacent entries for a long work, then **All chapters** to Contents. Distinguish real chapters, provider page labels and series. For partial works show known entries and the existing explicit load action, never infer a complete count.
3. Keep all three headers discoverable when metadata is missing; show a concise, truthful unavailable or single-section explanation on expansion. Retain toolbar info and Contents as shortcuts mid-story. Remember expansion by stable work within the open reader, preserve through rotation, clear for a different work/new opening. Opening a panel must not reset reading position or trigger a new history, load or playback event. Tapping a chapter is an intentional jump via the existing loader; return the reader to prose.
4. Use the existing disclosure pattern in `ui/ReaderSettingsScreen.kt:ReaderExpandableSection` adapted to Reader colors. Each header is one focusable button with an accessible name, expanded/collapsed state and at least 48 dp hit area. Focus remains on the control when closing. Do not duplicate icon announcements.

## Scope and validation

FOCUS-READ 03 light/dark for live Reader, LOCAL-READ 12–16 indexed pairs for local and Contents, Reading Desk day/night for Aa and Listen continuity. Check scrolling and pagination, long content, offline and partial works, rotation, chapter jump, deep-link resume mid-paragraph, Find, bookmark return, font reflow and ongoing Listen. Anchor means same logical block and offset, not a fabricated scroll-to-top. Add pure mapping and state tests alongside ReaderReflowContinuityTest, NativeReaderReturnTest and ReaderQuickSheetHelpersTest. Never count app chrome in narration.

Run `./gradlew.bat :app:testDebugUnitTest --offline --max-workers=1` from the project root with `tools/build_env.ps1` dot-sourced. Require passing relevant tests, then follow the [release plan](../docs/delivery/UX-0.6.7.md) for exact-build checks. Compare the named [baseline](../docs/design/UI-BASELINE.md) pairs at 392 × 816 dp, light/dark and 150% font. Missing views stay unverified.
