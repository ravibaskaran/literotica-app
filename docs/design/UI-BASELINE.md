# Canonical UI baseline

Use this page to select **the visual reference for any LitApp change**, regardless of development harness. It separates the current app baseline from native design targets. It does not grant permission to implement a blocked feature, modify the website, or read account data.

## 0.5.0 · approved settings surfaces

Owner approval on 2026-12-30 selects the [settings study](mockups/settings-review.html) for the rows below. Open a fresh copy for light. For dark, use **Dark mode** in the study header, not the Reader's Night page theme. On narrow windows select Listen or Reader first. Use [the stories](../delivery/UX-0.5.0.md) for behaviour and [the review](SETTINGS-UX-REVIEW.md) for rationale. This supersedes conflicting settings visuals only, not the Reader, bottom player or other route references.

| ID | Light state | Dark state |
|---|---|---|
| UX-LISTEN | [Listen](mockups/settings-review.html), Voice ready; also Missing voice, Needs permission, Notifications off | [Listen](mockups/settings-review.html), Dark mode, same four scenarios |
| UX-VOICE | [Listen](mockups/settings-review.html), Change voice, select a different candidate | [Listen](mockups/settings-review.html), Dark mode, Change voice, same candidate state |
| UX-AA | [Reader](mockups/settings-review.html), Aa sheet over a passage | [Reader](mockups/settings-review.html), Dark mode, Aa sheet |
| UX-FULL | [Reader](mockups/settings-review.html), Reading settings, including expanded sections | [Reader](mockups/settings-review.html), Dark mode, same sections |

For Aa this refines NX-05 controls; keep the Reading Desk reading context. For full settings it replaces the LOCAL-READ 13 pills. Elsewhere reuse the matching controls within existing route layouts. Study header, scenario selector, side-by-side frames, test values, sample data, placeholder management text and demo navigation are not app features. Never omit working options because the study only illustrates them. Approval is not Android evidence or a release decision.

## Reading Desk · approved surfaces

The owner selected **1B Reading Desk, 2B compact search with filters on demand, 3B in-place reading style and bottom Listen, plus expandable Story info**. For NX work apply the [design contract](UI-NEXT.md) and the selected states in [the prototype](mockups/reading-desk.html). This is an approved design direction, not evidence of Android delivery. It supersedes the older large Browse deck, solid trending-tag selection cues, persistent duration grid and upper playback placement only where specified. Preserve other functional controls and existing route constraints. Do not promote the Wide comparison, exposed time presets, browser shell or sample content.

| NX surface | Selected HTML targets, day / night | Existing native comparison references below |
|---|---|---|
| Browse and lead info | [Day](mockups/reading-desk.html?view=home&info=0) / [Night](mockups/reading-desk.html?view=home&info=0&dark) | STORY-SEARCH 02; NATIVE-GUEST 03 for category feeds |
| Compact Search, result disclosure | [Day](mockups/reading-desk.html?view=search&info=2) / [Night](mockups/reading-desk.html?view=search&info=2&dark) | STORY-SEARCH 05–07 |
| Library | [Day](mockups/reading-desk.html?view=library) / [Night](mockups/reading-desk.html?view=library&dark) | LOCAL-LIBRARY, NATIVE-GUEST 17/21 |
| Native member list | [Day](mockups/reading-desk.html?view=member&info=1) / [Night](mockups/reading-desk.html?view=member&info=1&dark) | BROWSER-ENTRY / NATIVE-GUEST for entry; never use site-owned pages for native acceptance |
| Aa and Reader | [Day](mockups/reading-desk.html?view=read&style) / [Night](mockups/reading-desk.html?view=read&style&dark) | LOCAL-READ 12–16; applicable native Reader reference by stage |
| Paused Listen | [Day](mockups/reading-desk.html?view=listen) / [Night](mockups/reading-desk.html?view=listen&dark) | Reader plus local Listen safety contract |

A web preview is not a fixed PNG, a device pass or an approval for site access. Use the existing paired references for unchanged surfaces and record actual Android comparisons separately. Where no Android pair exists, record the gap; do not claim a match.

## Which references to use

1. Use the Reading Desk pair above for each listed surface. For unchanged controls use the applicable registry row below. Gated mockups and website examples do not override the selected design.
2. Use [design tokens](exports/design-tokens.json) and [cover vectors](exports/cover-vectors.json) for colors, roles and native jacket behavior. Render pairs specify layout where the table assigns them. [Screen index](exports/screen-index.json) is an inventory of numbered source assets. The [UI reference PDF](UI-Reference.pdf) bundles those images for review; neither overrides this page.
3. Do not substitute a numbered picture for an unimplemented feature. A **gated target** can guide planning and implementation only when the corresponding delivery gate opens. If a target state has no approved render, use the interaction rules to draft it and get sign-off before promoting it to the visual baseline.

## Current app and site boundary

| Reference ID | Surface | Select this render |
|---|---|---|
| **NATIVE-GUEST** (03, 12, 17, 21, 29) | Category feed, Reader, Library and Account entry | [Light](mockups/native-guest-light.png) and [dark](mockups/native-guest-dark.png). Use the specific Search and Categories references instead of the other panels. |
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
| **FOCUS-SEARCH** (05–07) | Search results, filters and empty states | Use Reading Desk for results and STORY-SEARCH for advanced controls. The Focus sheet is supporting context only. |
| **FOCUS-READ** (08–09, 12, 23–24, 39) | Native live story, poetry, audio and illustration treatment | Focus sheet panel **03** ([light](mockups/focused-live-light.png), [dark](mockups/focused-live-dark.png)). It defines the low-chrome reading layout; use the numbered media pairs as supporting references, not live feature evidence. |
| **NATIVE-ACCOUNT** (29–33) | Sign-in entry/return, control panel, website lists, author workspace | Account sheet panels **01–04** ([light](mockups/native-account-light.png), [dark](mockups/native-account-dark.png)). These panels depict a website handoff, not proof of a working app login. For native sign-in follow [account scope](ACCOUNT-COVERAGE.md). |
| **NATIVE-TOOLS** (26, 31, 34–35) | Activity, profile/options, draft editing and feedback | Tools sheet panels **05–08** ([light](mockups/native-tools-light.png), [dark](mockups/native-tools-dark.png)). Writes are conditional on supported, approved scopes; the mock does not authorize them. |
| **RECOVERY** (36–38) | Verification, return, expired, restricted and unavailable states | Numbered pairs are supporting references for **app-owned messaging only**. Use the current [architecture](ARCHITECTURE.md) for true state and routing. Never simulate a completed login, bypass a challenge, or style the official credential surface. |

## Evidence and changes

For inspection at other sizes, use the [native guest source](mockups/native-guest.html), [gated Focus source](mockups/focused-live.html) or [gated native account/tools source](mockups/native-site.html) (`?tools` for tools, `dark` for the dark theme). The named PNG pair remains the fixed review reference.

## Shared visual rules

Use the existing AppType roles, unified tag chips, colourful Account destinations, restrained motion and tactile shelf styling. Compact story rows use a spine or rank instead of a tiny title jacket. The jacket dimensions below apply only where jackets are shown.

LitApp supports a user-settable **Layout density** option in **App appearance** (`Compact` default, `Spacious` optional) applied across Browse, Search, Lists, Hubs, and Library. Reader typography (font size, line spacing, page margin) stays independent inside **Reader -> Aa**.

| Token | Compact (default) | Spacious |
|---|---|---|
| Screen horizontal gutter | `16dp` | `20dp` |
| Section vertical gap | `12dp` | `20dp` |
| Row vertical padding | `8dp` | `14dp` |
| Card / chip grid gap | `8dp` | `12dp` |
| List jacket size | `36 x 48 dp` | `46 x 62 dp` |
| Minimum touch target | `48 x 48 dp` | `48 x 48 dp` |

Name the registry row and both references before a visual change. Compare app-owned surfaces at 392 × 816 dp where practical, using actual Android renders. Record build, environment and gaps in [progress](../delivery/PROGRESS.md). A waiver is not a visual pass. A new design requires owner sign-off before promotion.
