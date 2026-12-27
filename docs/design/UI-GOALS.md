# UI goals

Give reading space priority. Use the [requirements reset](REQUIREMENTS-RESET.md) for behavior and the [UI baseline](UI-BASELINE.md) to select approved visual references.

For the next Android build follow [Reading Desk](UI-NEXT.md). Preserve all existing functional routes; the selected design changes hierarchy, not access or offline permission.

| Surface | Goal |
|---|---|
| Browse | First eligible New story with independent ⓘ, then compact stories. Preserve Top Stories, Categories, Tags, All hubs, eight languages, Authors, Contests, New Stories paging, Spinner and supported directory links. No private reading history. |
| Search | Compact results and on-demand time filters by default. One native story-only flow for both entries. Compact tonal inputs, paired Tags/Author fields, wrapping `FlowRow` chips (`+ N more` modal bottom sheet), pinned Apply/Reset bar, dismissible active-filter chicklets, and preserved Back state. |
| Story info | A 48 dp ⓘ beside each eligible story expands a plain-text synopsis inline. No fetching, history, speech, download or navigation on disclosure. Title still reads directly. |
| Reader and story details | Aa adjusts type, spacing and page theme over the passage. Keep full settings. Automatically resume at the same passage. Use true `Bookmark`, `MoreVert`, and `AutoMirrored` list icons with left/right tabular progress footer. Story Details pairs `Read`/`Resume` with a tonal `Save` download button, groups Author/Series/List links, and folds Similar stories below. |
| Library | Downloads first with inline progress bars and helpful empty-state CTA. Secondary items (**Reading lists**, **History**, **Search offline text**, **Privacy and storage**) sit in a grouped **Local tools** card with leading icons and right chevrons. Deterministic color spines on device reading lists. |
| App appearance | Segmented **System / Light / Dark** theme selector plus user-settable **Layout density** (**Compact** default, **Spacious** optional) applied across Browse, Search, Lists, Hubs, and Library. Reader typography stays independent in **Reader -> Aa**. |
| Account | Follow [account states](ACCOUNT-COVERAGE.md). Primary native Sign in for guests; compact signed-in dashboard with colourful **Favorites** (terracotta), **Read Later** (pine), **Activity** (slate) and **My Lists** (plum) destination chicklets, Continue reading, Latest activity preview and visible Sign out. Short recovery messages; in-app challenge verification only. Secondary named website tasks only under Website tools, no generic Control Panel action. |
| Privacy and storage | Folds SAF Backup & restore (`CreateDocument`/`OpenDocument`) into this surface (`PrivacyScreen.kt`), with a clear preview of included counts, exclusions, and explicit confirmation before replacing local data. |

**0.4.1-0.4.2 "Tactile shelf, quiet page" implementation (owner-approved 0.4.2 design baseline, 2026-12-25):** `Theme.kt` defines `AppType` roles (screen title 32sp serif, section title 22sp, story title 19sp, body 15sp, supporting 13sp, control 14sp) and the Account destination tones; `DesignPrimitives.kt` holds the unified `TagChip` family (Navigation / Selectable / Removable / Static), `SectionHeading`, `FieldLabel`, `AppButton`, `SourceBadge`, `HubChickletCard` and motion gated by the system animator scale (`rememberMotionEnabled()`). Decorative uppercase `SectionKicker` eyebrows are retired. Tags are neutral around story details and Reader info, colourful in discovery. 0.4.2 adds the expanded-width navigation rail at `>=600dp` with a 640dp content cap and 560dp Reader prose cap via the pure `AdaptiveLayout` helper, plus Details history stack restoration after tag search. `docs/design/UI-BASELINE.md` records the owner approval; rendered comparison, 200% font, TalkBack, rotation and reduced-motion device checks were waived by the owner on 2026-12-25.

Use a minimum `48 dp` primary touch target, large text (`200%` font scale), landscape safety, and screen-reader names. Status and Cloudflare banners carry a terracotta/gold left accent stripe and icon so notices stay distinct from neutral panels. Functional device checks listed in [Readiness](../delivery/READINESS.md) remain OPEN where not recorded.

## Listen · Reading Desk

Use an inset-safe lower player with explicit play, pause, named Stop, truthful status and reachable sentence controls. Keep consent, warnings, speed, voice, timer, manual scroll and Return to narration. Provide full Listening settings; never start automatically. Only authorised local narration is in scope. Keep the current safety boundaries and generic media metadata.
