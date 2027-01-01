# TAG67 | See story tags from any eligible info button

Written against: `de656b0eb83935469f64041fb36b9a4e27acbdb3` (0.6.6/41). Target 0.6.7/42, planned, not implemented. Kotlin paths below are relative to `android/app/src/main/java/com/litapp/`.

## Evidence chain

`ui/ReadingDesk.kt:StoryInfoPanel` takes category, duration and synopsis but not tags. Consumers include Screens, NewStoriesScreen, LiveAccountScreen, HistoryScreen, OfflineScreen and DeviceListsScreen. Reader’s separate `ui/ReaderQuickSheet.kt` places submission tags in QuickTagsTab, not the initial Info tab. `core/LiteroticaModels.kt:LiveSubmission` has tags, but not every row carries them. No evidence of universal per-story popularity scores.

## Design decision and reuse

Show **up to three** existing same-story tags under metadata before the synopsis. Label “Tags”, not “most popular”. Respect authoritative per-story order when present, otherwise retain source order. Remove empty/markup-only values, trim and deduplicate case-insensitively while preserving first display spelling; calculate +N after cleanup. Never use global trending tags or a different chapter’s tags.

## Changes

1. One pure preview policy shared by both info surfaces. Feed it from verified same-work row, mapped submission or local metadata; audit where existing parser fields are lost in the row model. Do not add a schema migration for absent tags or fetch on expansion. Omit the preview and gap if unavailable.
2. Reuse `ui/DesignPrimitives.kt` TagChip/TagChicklet and wrapping layout, palette and typography. Reader Info’s “+N more” opens the existing Tags tab; an inline story row expands remaining known tags in place, with Show fewer. Use existing tag navigation only where supported; informational chips are not fake buttons. Never silently transmit a tag to another provider. Back returns to the same story, expanded row, filters and scroll anchor.
3. Verify shared behavior on Browse, Search (both providers), Library/history, downloads and member story rows. Do not apply to list, author or series descriptions. Preserve primary Open, More/Less and Details. No progress updates, network calls or new history from opening info.

## Scope and validation

Cases: absent, one, three, four, duplicate, Unicode, long, partial/offline, wrong-work data, two simultaneously expanded rows, recycled items, stale provider results and large type. Ensure tag controls are reachable without stealing the story-row tap. Reference Reading Desk home, search, library and member day/night; FOCUS-READ panel 03 for the live sheet.

Run `./gradlew.bat :app:testDebugUnitTest --offline --max-workers=1` from the project root with `tools/build_env.ps1` dot-sourced. Require passing relevant tests, then follow the [release plan](../docs/delivery/UX-0.6.7.md) for exact-build checks. Compare the named [baseline](../docs/design/UI-BASELINE.md) pairs at 392 × 816 dp, light/dark and 150% font. Missing views stay unverified.
