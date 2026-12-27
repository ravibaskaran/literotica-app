# Canonical UI baseline

Use this page to select **the visual reference for any LitApp change**, regardless of development harness. It separates the current app baseline from native design targets. It does not grant permission to implement a blocked feature, modify the website, or read account data.

## Reading Desk · owner-selected post-release target

The owner selected **1B Reading Desk, 2B compact search with filters on demand, 3B in-place reading style and bottom Listen, plus expandable Story info**. For NX work apply the [design contract](UI-NEXT.md) and the selected states in [the prototype](mockups/reading-desk.html). This is an approved design direction, not evidence of Android delivery. It supersedes the older large Browse deck, solid trending-tag selection cues, persistent duration grid and upper playback placement only where specified. Preserve other functional controls and existing route constraints. Do not promote the Wide comparison, exposed time presets, browser shell or sample content.

| NX surface | Selected HTML targets, day / night | Existing native comparison references below |
|---|---|---|
| Browse and lead info | [Day](mockups/reading-desk.html?view=home&info=0) / [Night](mockups/reading-desk.html?view=home&info=0&dark) | STORY-SEARCH 02; NATIVE-GUEST 03 for category feeds |
| Compact Search, result disclosure | [Day](mockups/reading-desk.html?view=search&info=2) / [Night](mockups/reading-desk.html?view=search&info=2&dark) | STORY-SEARCH 05–07 |
| Library | [Day](mockups/reading-desk.html?view=library) / [Night](mockups/reading-desk.html?view=library&dark) | LOCAL-LIBRARY, NATIVE-GUEST 17/21 |
| Native member list | [Day](mockups/reading-desk.html?view=member&info=1) / [Night](mockups/reading-desk.html?view=member&info=1&dark) | BROWSER-ENTRY / NATIVE-GUEST for entry; never use site-owned pages for native acceptance |
| Aa and Reader | [Day](mockups/reading-desk.html?view=read&style) / [Night](mockups/reading-desk.html?view=read&style&dark) | LOCAL-READ 12–16; applicable native Reader reference by stage |
| Paused Listen | [Day](mockups/reading-desk.html?view=listen) / [Night](mockups/reading-desk.html?view=listen&dark) | Reader plus local Listen safety contract |

A web preview is not a fixed PNG, a device pass or an approval for site access. Use the existing paired references for unchanged surfaces and record actual Android comparisons separately. Earlier releases and their evidence remain historical. Where no Android pair exists, record the gap; do not claim a match.

## Which references to use

1. Use the most specific row for the **surface and delivery stage**. Browse and Story Search use STORY-SEARCH. Other guest reference panels use NATIVE-GUEST; Account uses BROWSER-ENTRY, not the gated native control panel or the website's own pages.
2. Use [design tokens](exports/design-tokens.json) and [cover vectors](exports/cover-vectors.json) for colors, roles and native jacket behavior. Render pairs specify layout where the table assigns them. [Screen index](exports/screen-index.json) is an inventory of numbered source assets. The [UI reference PDF](UI-Reference.pdf) bundles those images for review; neither overrides this page.
3. Do not substitute a numbered picture for an unimplemented feature. A **gated target** can guide planning and implementation only when the corresponding delivery gate opens. If a target state has no approved render, use the interaction rules to draft it and get sign-off before promoting it to the visual baseline.

## Current app and site boundary

| Reference ID | Surface | Select this render |
|---|---|---|
| **NATIVE-GUEST** (03, 12, 17, 21, 29) | Category feed, Reader, Downloads-first Library and Account entry | [Light](mockups/native-guest-light.png) and [dark](mockups/native-guest-dark.png). The Categories and Search panels show the prior design. |
| **STORY-SEARCH** (02, 05–07) | Unpinned Categories, shared native Story Search, advanced controls and results | Owner-approved [light](mockups/story-search-light.png), [dark](mockups/story-search-dark.png), [source](mockups/story-search.html). See [search requirements](REQUIREMENTS-RESET.md). |
| **BROWSER-ENTRY** (29, 36–38) | Account and verified challenge boundary | Use NATIVE-GUEST for the current Account UI and RECOVERY for gated verification states. The external website is never part of the app render. |
| **LOCAL-READ** (12–16, 23–24) | Device Reader, reader settings, contents, bookmarks, Find, local poetry/audio treatments | The named [indexed PNG pairs](exports/screen-index.json) under `screens/`. ID 12 applies to the **device reader**. For the **native live Focus reader**, use FOCUS-READ below. Audio and poetry renders do not prove live format support. |
| **LOCAL-LIBRARY** (17–22, 27–28) | Device Library, local lists, save destination, history, downloads, offline, appearance, privacy and storage | The named [indexed pairs](exports/screen-index.json) under `screens/`. Treat older website actions or download labels as illustrative unless permitted by the current [account](ACCOUNT-COVERAGE.md) and [offline](REQUIREMENTS-RESET.md) policies. |
| **LOCAL-WORK** (08–09, 39) | App-owned device details and attached illustration | The named [indexed pairs](exports/screen-index.json) under `screens/`. Compare native layout; live content and download eligibility still need their own evidence. |
| **SITE-OWNED** (40–41) | Official sign-in and member control panel on the website | Site-owned examples only, not a styling, interaction or device baseline. Do not redraw the login form, alter the website, or compare its HTML against LitApp tokens. |

## Gated native target renders

Use the [native member screen map](ACCOUNT-COVERAGE.md) and review renders [light](mockups/native-member-journeys-light.png) and [dark](mockups/native-member-journeys-dark.png). The MBR references describe proposed behavior and do not replace the existing approved PNG pairs before sign-off. Audio and poetry remain references for deferred surfaces, not scope for this release.

| Reference ID | Native target | Where to look |
|---|---|---|
| **FOCUS-BROWSE** (01–04, 10–11, 25) | Public Browse, categories, tags, series, authors and awards | Focus sheet panel **01** ([light](mockups/focused-live-light.png), [dark](mockups/focused-live-dark.png)). The numbered pairs for destinations without a dedicated target are supporting layout references only. |
| **FOCUS-SEARCH** (05–07) | Search results, filters and empty states | Use STORY-SEARCH for the next search slice. The Focus sheet is supporting context only. |
| **FOCUS-READ** (08–09, 12, 23–24, 39) | Native live story, poetry, audio and illustration treatment | Focus sheet panel **03** ([light](mockups/focused-live-light.png), [dark](mockups/focused-live-dark.png)). It defines the low-chrome reading layout; use the numbered media pairs as supporting references, not live feature evidence. |
| **NATIVE-ACCOUNT** (29–33) | Sign-in entry/return, control panel, website lists, author workspace | Account sheet panels **01–04** ([light](mockups/native-account-light.png), [dark](mockups/native-account-dark.png)). These panels depict a website handoff, not proof of a working app login. Keep any credential form gated by [account scope](ACCOUNT-COVERAGE.md). |
| **NATIVE-TOOLS** (26, 31, 34–35) | Activity, profile/options, draft editing and feedback | Tools sheet panels **05–08** ([light](mockups/native-tools-light.png), [dark](mockups/native-tools-dark.png)). Writes are conditional on supported, approved scopes; the mock does not authorize them. |
| **RECOVERY** (36–38) | Verification, return, expired, restricted and unavailable states | Numbered pairs are supporting references for **app-owned messaging only**. Use the current [architecture](ARCHITECTURE.md) for true state and routing. Never simulate a completed login, bypass a challenge, or style the official credential surface. |

## Evidence and changes

For inspection at other sizes, use the [native guest source](mockups/native-guest.html), [gated Focus source](mockups/focused-live.html) or [gated native account/tools source](mockups/native-site.html) (`?tools` for tools, `dark` for the dark theme). The named PNG pair remains the fixed review reference.

## 0.4.2 approved baseline: "Tactile shelf, quiet page" (owner sign-off 2026-12-25)

[UI-PROPOSAL-0.4.0.md](UI-PROPOSAL-0.4.0.md) is **approved by the owner on 2026-12-25 as the 0.4.2 binding design direction** ("Tactile shelf, quiet page": `AppType` roles, unified `TagChip` family, shared primitives, colourful signed-in Account destination chicklets, restrained motion, adaptive navigation rail at `>=600dp`). The earlier paired PNG references on this page remain historical and are not replaced by new tracked renders. The owner explicitly waived rendered 392 x 816 dp light/dark comparison, expanded-width rail/landscape visual review, 200% font, TalkBack, rotation and reduced-motion device checks. Source-only audit findings and technical fixes remain recorded in [UI-AUDIT-0.4.0.md](UI-AUDIT-0.4.0.md).

## Layout density contract (owner-approved, 2026-12-21)

LitApp supports a user-settable **Layout density** option in **App appearance** (`Compact` default, `Spacious` optional) applied across Browse, Search, Lists, Hubs, and Library. Reader typography (font size, line spacing, page margin) stays independent inside **Reader -> Aa**.

| Token | Compact (default) | Spacious |
|---|---|---|
| Screen horizontal gutter | `16dp` | `20dp` |
| Section vertical gap | `12dp` | `20dp` |
| Row vertical padding | `8dp` | `14dp` |
| Card / chip grid gap | `8dp` | `12dp` |
| List jacket size | `36 x 48 dp` | `46 x 62 dp` |
| Minimum touch target | `48 x 48 dp` | `48 x 48 dp` |

## Phase 3 editorial redesign baseline (host-implemented at `d5d121a`; handset check open)

- **Global tokens & hygiene:** Strict `4/8-pt` spacing scaled by **Layout density** (`Compact` default / `Spacious` optional), `60/30/10` palette balance (`Theme.kt` tokens, no new dependencies), tabular digits (`fontFeatureSettings = "tnum"`) on counts/ranks/metrics/progress, `BottomBar` `1dp` top hairline divider matching `palette.bg`, minimum `48 x 48 dp` touch targets, `AutoMirrored` icons in touched files, and `200%` font / landscape safety.
- **Browse & Category Rankings (`FOCUS-BROWSE` / `NATIVE-GUEST`):** Borderless tonal search bar (`Filters` badge inside); 2x2 solid `CoverPalettes` **chicklet** hub deck (`Top Stories` Deep Pine, `Contests` Terracotta, `Top Tags` Slate, `Authors` Olive) with crisp cream text, `3dp` tactile bottom edge, and `1-2dp` press depression; high-contrast `Popular tags` **chicklets** (top 2 trending in solid Pine/Terracotta, light sage/peach in dark mode); alpha-grouped A-Z categories with color spines (`api/3/stories/categories` supplies real localized `submission_count` for Phase 4). Category Rankings separate underline mode tabs (**what**) from segmented period bar (**when**) and serif `tnum` rank numerals.
- **Advanced Search & Search Results (`STORY-SEARCH`):** Unified `44dp` borderless tonal inputs, paired Tags/Author row, wrapping `FlowRow` chips for Sort/Highlights/Categories (`+ N more` **modal bottom sheet**), pinned `Reset` / `Search stories` bottom bar. Search Results move submit to IME + compact trailing icon button, show dismissible active-filter chicklets, density-aware row badges, and minimal monochrome empty-state vector.
- **Hubs (`TagsHub`, `AuthorsHub`, `Contests`, `Author`, `Series`):** Top Tags Hub 2-column tactile chicklet grid (selected items invert to solid Pine + cream text) with pinned `Clear` / `Search N tags` bar; Authors Hub underline tabs + segmented period + deterministic `CoverPalettes` monogram avatars (reused as Author Profile header card); Contests Hub compact featured banner + underline sort tabs + category bottom sheet; Series `01` / `02` part badges.
- **Core screens (`LOCAL-READ` / `LOCAL-LIBRARY` / `LOCAL-WORK` / `NATIVE-ACCOUNT` / `RECOVERY`):**
  - **Story Details:** Paired `Read` / `Resume` primary + tactile `Save` / `Saved` button (real download/lock icons), `tnum` metadata chicklets, grouped Reading list / Author / Series card with leading icons and right chevrons.
  - **Library:** Split into **Downloaded offline** (inline terracotta progress bars + empty-state vector & Browse CTA) and grouped **Local tools** card (leading icons + right chevrons); deterministic `CoverPalettes` color spines on device reading lists.
  - **Reader:** `Bookmark` glyph, `MoreVert` vector, `AutoMirrored` list icon, and left/right `tnum` progress footer.
  - **App Appearance:** Segmented `System` / `Light` / `Dark` bar + live wireframe `Compact` (default) / `Spacious` density cards.
  - **Live Account (only when native sign-in is enabled):** Trailing eye visibility toggle inside the tonal password field.
  - **Status / Cloudflare Banners:** `4dp` terracotta (error) or antique gold (verification needed) left accent bar with leading icon.

## Phase 4 feature-completeness baseline (host-implemented at `2fb5a42` / code `34d037d`; handset check open)

Approved target visuals (`p4-sheet1-discovery-hubs.png`, `p4-sheet2-pulse-category-authors.png`, `p4-sheet3-reader-comments-profile.png`, `p4-sheet4-contests-help-languages.png`, `392 x 816 dp`, grounded in `dxe-ui-research` + `impeccable`) guide handset visual verification, which remains open. Backend contracts are strictly constrained by [Public source](../delivery/PUBLIC-FOCUS-SOURCE.md); features without public JSON APIs use honest pinned-browser cards (zero HTML scraping).

- **8-Language Picker Sheet (Global):** Native-script-first modal sheet (`EN` English, `ES` Español, `DE` Deutsch, `FR` Français, `NL` Nederlands, `IT` Italiano, `RO` Română, `PT` Português) switching catalogue content language (`1..8`), persisted synchronously.
- **Discovery Hubs:** Global **New Stories Hub** (`api/3/stories/new` with numeric **Page # jump**), **Favorites Hub** (period bar + `Most Favorited` slice + quick link to Authors), **Category Sub-Nav** (`Story Spinner` random story button + localized `submission_count`), and **Expanded Authors Hub** (adds `Random` authors tab + `More Random Authors`).
- **Reader Quick Sheet & Read-Only Comments:** Single draggable bottom sheet inside Reader (`Info` stats/synopsis, `Tags` clickable `#tag` chicklets, `Series` `Part N of M` + `Next Part` / `Series Info`, `Share` copy URL + Android share sheet, inline `Author` card, `Page #` jump); dedicated read-only **Story Comments** route (`Oldest` / `Newest` client-sorted slice, `Show more` paging, safe anonymous author handling, pinned-browser handoff for posting/reporting).
- **Series Detail & Expanded Author Profile:** Series metadata header (`Started` / `Updated`, `state`, Views/Favs/Comments/Lists, `description`); Author Profile stats bar (`Stories`, `Followers`, `Comments`, `Favorites`), `About` bio + `Find Me Online` / `Contact` / `Favorites` external/browser handoffs.
- **Help, Contests Archives & Browser-Backed Hubs:** Clean native screen grouping **Series Directory** (`/series`), **Story Comments Hub** (`/comments/stories`), **Themed Contests / Monthly Archives (2001–present)** (`/contests/`), **Official Monthly Awards Series**, **FAQ (8 categories)**, **Writer's Resources**, **TOS / Privacy / DMCA / 2257 / Report a Problem**, and **Print Books** (`/book/`) as honest pinned-browser links.

- Before coding, record the route ID or registry row and both applicable theme files in the story. Current device references and native target references are not interchangeable.
- For visual acceptance, inspect the app-owned frame at 392 × 816 dp where practical, in both themes, with large text and TalkBack as appropriate. Record the compared pair, build, environment and observed differences. A static mock, a browser screenshot, or inspection of source code is not an Android visual pass.
- Keep site availability, sign-in, account/retention permissions, and visual acceptance separate. [Readiness](../delivery/READINESS.md) and [Backlog](../delivery/BACKLOG.md) determine what can start.
- Update this registry and the paired artifacts in the same work unit when changing a layout. An intentional redesign becomes binding only after owner sign-off. Keep supporting examples labeled and the rest of the project linking here rather than recreating competing lists.
