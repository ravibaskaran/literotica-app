# UI goals

Give reading space priority. Use the [requirements reset](REQUIREMENTS-RESET.md) for behavior and the [UI baseline](UI-BASELINE.md) to select approved visual references.

| Surface | Goal |
|---|---|
| Browse | Keep one unpinned A–Z Categories list and the shared Search shortcut. Fold Popular tags into an approved placement, not another bottom tab. Category rows open native feeds. |
| Search | One native story-only flow for both entries. Support verified words/tags/categories, filters/paging, and explicit draft Apply/Reset. Results open Reader; Back preserves result state. |
| Reader and story details | Automatically resume at the same passage. Keep Contents within the work; fold Similar stories and reuse directory screens for series/author rather than forcing a Details stop on normal story opens. |
| Library | Downloads first. History, local lists and downloaded-text search stay secondary. Only stored eligible copies look downloaded. |
| Account | Supports native `auth.literotica.com` sign-in for narrow published-story Activity and read-only website Lists (`LiveAccountScreen.kt`), plus explicit official browser entry (`literotica.com/my/`) for site writes and account changes. Never auto-fill/save passwords on disk or perform site writes. |
| Privacy and storage | Folds SAF Backup & restore (`CreateDocument`/`OpenDocument`) into this surface (`PrivacyScreen.kt`), with a clear preview of included counts, exclusions, and explicit confirmation before replacing local data. |

Use a minimum 48 dp primary touch target, large text and screen-reader names. Missing browser and live errors are actionable without a browser toolbar or persistent URL field. Compare approved light/dark references before claiming visual acceptance.
