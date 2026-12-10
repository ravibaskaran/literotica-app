# Canonical UI baseline

Use this page to select **the visual reference for any LitApp change**, regardless of development harness. It separates the current app baseline from native design targets. It does not grant permission to implement a blocked feature, modify the website, or read account data.

## Which references to use

1. Use the most specific row for the **surface and delivery stage**. Browse and Story Search use STORY-SEARCH. Other guest reference panels use NATIVE-GUEST; Account uses BROWSER-ENTRY, not the gated native control panel or the website's own pages.
2. Use [design tokens](exports/design-tokens.json) and [cover vectors](exports/cover-vectors.json) for colors, roles and native jacket behavior. Render pairs specify layout where the table assigns them. [Screen index](exports/screen-index.json) is an inventory of numbered source assets. The [UI reference PDF](UI-Reference.pdf) bundles those images for review; neither overrides this page.
3. Do not substitute a numbered picture for an unimplemented feature. A **gated target** can guide planning and implementation only when the corresponding delivery gate opens. If a target state has no approved render, use the interaction rules to draft it and get sign-off before promoting it to the visual baseline.

## Current app and site boundary

| Reference ID | Surface | Select this render |
|---|---|---|
| **NATIVE-GUEST** (03, 12, 17, 21, 29) | Category feed, Reader, Downloads-first Library and Account entry | [Light](mockups/native-guest-light.png) and [dark](mockups/native-guest-dark.png). The Categories and Search panels show the prior design. |
| **STORY-SEARCH** (02, 05–07) | Unpinned Categories, shared native Story Search, advanced controls and results | Owner-approved [light](mockups/story-search-light.png), [dark](mockups/story-search-dark.png), [source](mockups/story-search.html). Use this pair for E8-S10 and E8-S11. [Search design](NATIVE-STORY-SEARCH.md) distinguishes the fixture subset from live controls. |
| **BROWSER-ENTRY** (29, 36–38) | Account and verified challenge boundary | Use NATIVE-GUEST for the current Account UI and RECOVERY for gated verification states. The external website is never part of the app render. |
| **LOCAL-READ** (12–16, 23–24) | Device Reader, reader settings, contents, bookmarks, Find, local poetry/audio treatments | The named [indexed PNG pairs](exports/screen-index.json) under `screens/`. ID 12 applies to the **device reader**. For the **native live Focus reader**, use FOCUS-READ below. Audio and poetry renders do not prove live format support. |
| **LOCAL-LIBRARY** (17–22, 27–28) | Device Library, local lists, save destination, history, downloads, offline, appearance, privacy and storage | The named [indexed pairs](exports/screen-index.json) under `screens/`. Treat older website actions or download labels as illustrative unless permitted by the current [account](ACCOUNT-COVERAGE.md) and [offline](MEMBER-READING-V1.md) policies. |
| **LOCAL-WORK** (08–09, 39) | App-owned device details and attached illustration | The named [indexed pairs](exports/screen-index.json) under `screens/`. Compare native layout; live content and download eligibility still need their own evidence. |
| **SITE-OWNED** (40–41) | Official sign-in and member control panel on the website | Site-owned examples only, not a styling, interaction or device baseline. Do not redraw the login form, alter the website, or compare its HTML against LitApp tokens. |

## Gated native target renders

Use the [native member screen map](NATIVE-READER-ACCOUNT-FLOWS.md) and review renders [light](mockups/native-member-journeys-light.png) and [dark](mockups/native-member-journeys-dark.png). The MBR references describe proposed behavior and do not replace the existing approved PNG pairs before sign-off. Audio and poetry remain references for deferred surfaces, not scope for this release.

| Reference ID | Native target | Where to look |
|---|---|---|
| **FOCUS-BROWSE** (01–04, 10–11, 25) | Public Browse, categories, tags, series, authors and awards | Focus sheet panel **01** ([light](mockups/focused-live-light.png), [dark](mockups/focused-live-dark.png)). The numbered pairs for destinations without a dedicated target are supporting layout references only. |
| **FOCUS-SEARCH** (05–07) | Search results, filters and empty states | Use STORY-SEARCH for the next search slice. The Focus sheet is supporting context only. |
| **FOCUS-READ** (08–09, 12, 23–24, 39) | Native live story, poetry, audio and illustration treatment | Focus sheet panel **03** ([light](mockups/focused-live-light.png), [dark](mockups/focused-live-dark.png)). It defines the low-chrome reading layout; use the numbered media pairs as supporting references, not live feature evidence. |
| **NATIVE-ACCOUNT** (29–33) | Sign-in entry/return, control panel, website lists, author workspace | Account sheet panels **01–04** ([light](mockups/native-account-light.png), [dark](mockups/native-account-dark.png)). The native entry launches official sign-in; there is no native credential form. |
| **NATIVE-TOOLS** (26, 31, 34–35) | Activity, profile/options, draft editing and feedback | Tools sheet panels **05–08** ([light](mockups/native-tools-light.png), [dark](mockups/native-tools-dark.png)). Writes are conditional on supported, approved scopes; the mock does not authorize them. |
| **RECOVERY** (36–38) | Verification, return, expired, restricted and unavailable states | Numbered pairs are supporting references for **app-owned messaging only**. Use the current [architecture](ARCHITECTURE.md) for true state and routing. Never simulate a completed login, bypass a challenge, or style the official credential surface. |

## Evidence and changes

For inspection at other sizes, use the [native guest source](mockups/native-guest.html), [gated Focus source](mockups/focused-live.html) or [gated native account/tools source](mockups/native-site.html) (`?tools` for tools, `dark` for the dark theme). The named PNG pair remains the fixed review reference.

- Before coding, record the route ID or registry row and both applicable theme files in the story. Current device references and native target references are not interchangeable.
- For visual acceptance, inspect the app-owned frame at 392 × 816 dp where practical, in both themes, with large text and TalkBack as appropriate. Record the compared pair, build, environment and observed differences. A static mock, a browser screenshot, or inspection of source code is not an Android visual pass.
- Keep site availability, sign-in, account/retention permissions, and visual acceptance separate. [Readiness](../delivery/READINESS.md) and [Backlog](../delivery/BACKLOG.md) determine what can start.
- Update this registry and the paired artifacts in the same work unit when changing a layout. An intentional redesign becomes binding only after owner sign-off. Keep supporting examples labeled and the rest of the project linking here rather than recreating competing lists.
