# UI goals

Give reading space priority. Use the [requirements reset](REQUIREMENTS-RESET.md) for behavior and the [UI baseline](UI-BASELINE.md) to select approved visual references.

| Surface | Goal |
|---|---|
| Browse | Tonal search bar, solid `CoverPalettes` 2x2 chicklet hub deck (**Top Stories**, **Contests**, **Top Tags**, **Authors**), high-contrast **Popular tags** chicklets, and alpha-grouped A-Z Categories with color spines and real `submission_count` (keeping the 4-tab bottom bar unchanged). Phase 4 adds **8-language selector**, **New Stories Hub** (with page jump), **Story Spinner**, and clean browser links for non-API directories (**Series Directory**, **Comments Hub**, **Help & Editorial**). |
| Search | One native story-only flow for both entries. Compact tonal inputs, paired Tags/Author fields, wrapping `FlowRow` chips (`+ N more` modal bottom sheet), pinned Apply/Reset bar, dismissible active-filter chicklets, and preserved Back state. |
| Reader and story details | Automatically resume at the same passage. Use true `Bookmark`, `MoreVert`, and `AutoMirrored` list icons with left/right tabular progress footer. Story Details pairs `Read`/`Resume` with a tonal `Save` download button, groups Author/Series/List links, and folds Similar stories below. |
| Library | Downloads first with inline progress bars and helpful empty-state CTA. Secondary items (**Reading lists**, **History**, **Search offline text**, **Privacy and storage**) sit in a grouped **Local tools** card with leading icons and right chevrons. Deterministic color spines on device reading lists. |
| App appearance | Segmented **System / Light / Dark** theme selector plus user-settable **Layout density** (**Compact** default, **Spacious** optional) applied across Browse, Search, Lists, Hubs, and Library. Reader typography stays independent in **Reader -> Aa**. |
| Account | Supports native `auth.literotica.com` sign-in (trailing password toggle inside tonal field) for narrow published-story Activity and read-only website Lists (`LiveAccountScreen.kt`), plus explicit official browser entry (`literotica.com/my/`) for site writes and account changes. Never save passwords on disk or perform site writes. |
| Privacy and storage | Folds SAF Backup & restore (`CreateDocument`/`OpenDocument`) into this surface (`PrivacyScreen.kt`), with a clear preview of included counts, exclusions, and explicit confirmation before replacing local data. |

Use a minimum `48 dp` primary touch target, large text (`200%` font scale), landscape safety, and screen-reader names. Status and Cloudflare banners carry a terracotta/gold left accent stripe and icon so notices stay distinct from neutral panels. Compare approved light/dark references before claiming visual acceptance.
