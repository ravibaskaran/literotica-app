# Browse and native Literotica story search

**Approved design.** Browse shows one A–Z category list and a **Search stories** entry above it. That entry and the bottom **Search** tab use the same native Story Search screen. Searches return stories, not category names. No pins, no separate category search and no guest website view.

## Screen flow

| Reference | Screen | Behavior |
|---|---|---|
| STORY-SEARCH, 02 | Browse | **Search stories** opens Search focused, with no implicit category filter. Choosing a category row still opens its feed, not Search. Back from Browse-launched Search returns to the same category-list position. |
| STORY-SEARCH, 05 | Native Search and results | Start at Story Search, with a query field, **Search** and **Advanced search**. Submit via the button or keyboard Search. The screen shows native loading, results with applied filters, supported paging, no results or retry. Tap a result to open Reader. Back preserves the committed query, filters, sort, loaded pages and scroll. |
| STORY-SEARCH, 06 | Advanced Search | Scrollable native form. Edit draft controls, then **Search stories** applies the query and filters together. **Reset filters** restores site defaults without clearing the keyword; Back discards unsubmitted changes. Use accessible labels and multi-select for Categories. |
| STORY-SEARCH, 07 | Empty and blocked states | “No matching stories” is only for a valid empty response. Offline, denied, challenged and unavailable are different states. Offer Retry in place. Only confirmed verification may expose an explicit browser action, with no copied session or automatic retry on return. |

## Field inventory and parity

**Observed in the signed-out [live Stories form](https://search.literotica.com/) on 10 December 2026.** The [Advanced Search FAQ](https://www.literotica.com/faq/search/advanced-search) corroborates the main controls. The [Finding Stories FAQ](https://www.literotica.com/faq/stories/literotica-search) documents quoted phrases and Boolean operators.

| Control | Visible choices and defaults |
|---|---|
| Search query | One free-text keyword or phrase field, blank by default. |
| Search only | Story titles and text (default), titles only, or story tags only. No separate title field. |
| Publication date | Any date (default), one week, one month, three months, six months, or one year. Separate direction: newer (default) or older. |
| Categories | Search all categories selected by default; 33 individual category choices. The website includes an Audio category; the current app release defers Audio and Poetry. |
| Author | Free-text author name, blank by default. |
| Sort | Relevance (default), date, vote score, or comment count. Separate direction: descending (default) or ascending. |
| Special criteria | Editor’s Choice, contest winners, and most popular. No visibly selected special criterion in the default form. |

The guest browser returned story results for a sample query and again with Non-Erotic and date sort selected. The browser check inspected controls and choices, not the behavior of every option or combination. Date cutoffs, category combination semantics, author matching, sort order across pages, and special-criteria interactions still need parity tests against a permitted source. Browser access does not validate an app data source.

The fixture implementation includes keyword matching on bundled story metadata, multi-category and author filters, and title or word-count ordering. Only fixtures with local text appear as results. Fixture Reset uses fixture defaults. The public form's additional fields and exact semantics are not simulated.

## Implementation handoff

1. Build or refine one fixture-backed Story Search flow, remove category filtering and pins, and prove both entry points, advanced draft/apply/reset, pagination, Reader and Back. Clearly label sample data.
2. Verify a separately permitted source; map the observed site form to the source response field by field. Preserve query semantics, ordering, paging and story identity. Discard stale responses and keep error copy actionable.
3. Verify live results and native Reader on-device with a known query, every filter/sort option, valid zero results, and denial or verification recovery. No fixture or screenshot passes the live gate.

See the [canonical UI registry](UI-BASELINE.md) and [Backlog](../delivery/BACKLOG.md). No native fetch or source approval is implied by this design.
