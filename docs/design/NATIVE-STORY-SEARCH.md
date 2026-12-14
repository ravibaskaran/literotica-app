# Browse and native Literotica story search

**Approved layout baseline.** Browse shows one A–Z category list and a **Search stories** entry above it. That entry and the bottom **Search** tab use the same native Story Search screen. Searches return stories, not category names. No pins, no separate category search and no guest website view. [Requirements Reset](REQUIREMENTS-RESET.md) sets Launch V1 behavior: native, verified live word/tag search and category constraints. New tag and Popular Tags states require paired visual approval before implementation.

## Screen flow

| Reference | Screen | Behavior |
|---|---|---|
| STORY-SEARCH, 02 | Browse | **Search stories** opens Search focused, with no implicit category filter. Choosing a category row still opens its feed, not Search. Back from Browse-launched Search returns to the same category-list position. |
| STORY-SEARCH, 05 | Native Search and results | Start at Story Search, with a query field, **Search** and **Advanced search**. Submit via the button or keyboard Search. The screen shows native loading, results with applied filters, supported paging, no results or retry. Tap a result to open Reader. Back preserves the committed query, filters, sort, loaded pages and scroll. |
| STORY-SEARCH, 06 | Advanced Search | Scrollable native form. Edit draft controls, then **Search stories** applies the query and filters together. **Reset filters** restores site defaults without clearing the keyword; Back discards unsubmitted changes. Use accessible labels and multi-select for Categories. |
| STORY-SEARCH, 07 | Empty and blocked states | “No matching stories” is only for a valid empty response. Offline, denied, challenged and unavailable are different states. Offer Retry in place. Only confirmed verification may expose an explicit browser action, with no copied session or automatic retry on return. |

## Supplemental website field evidence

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

The codebase preserves the offline fixture search implementation for deterministic host tests, while `SearchScreens.kt`, `CatalogueScreens.kt`, `AppState.kt`, and `LiteroticaApiClient.kt` wire live `api/3/search/stories` (words, `where=tags`, multi-category IDs, author, `Relevance`/`Date`/`Votes`/`Comments` sorts, and `Popular`/`Winner`/`Editor's Choice` flags) and live Popular tags (`api/3/tagsportal/top` seeding Search with `vote desc`). Field semantics, multi-page live behavior, and Cloudflare handling still require live handset verification under RR-10.

## Implementation status

1. RR-03/RR-04/RR-07: Word/tag search modes, category/sort/flag controls, Popular tags, and configurable `EndpointConfig` (`assets/literotica_endpoints.json` + `filesDir/literotica_endpoints.json` override) are implemented and compile-verified.
2. RR-10: Open on phone. Prove real results, category/tag filters, sorting/paging, Cloudflare recovery states, and direct Reader/Back preservation on a connected Android device (`LIVE-PHONE-TEST-CHECKLIST.md`).

See the [canonical UI registry](UI-BASELINE.md) and [Backlog](../delivery/BACKLOG.md).
