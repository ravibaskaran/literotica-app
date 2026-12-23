# Member reading and offline access

Launch V1 requires eligible live offline downloads. Owner approval for RR-09 was granted on 2026-12-14 and implemented in code; live handset verification of an eligible downloadable work remains open under RR-12.

**Phase 6.2:** the reference pattern below does not prove returned page order. Keep 0.2.1 integrity checks until verified equivalent evidence exists. Test single-page and multi-page acquisition separately, including cold offline search and final-page reading. See [decision table](../delivery/PHASE-6.2-CONTRACTS.md).

## Flutter download pattern (from `lib/models/submission.dart`, `lib/screens/story.dart`, `lib/classes/db_functions.dart`)

- `Submission` exposes an `allow_download` integer field (`allowDownload`), alongside `url`, `title`, `author`, `category`, `words_count`, `tags`, and `series`.
- When saving a story offline, Flutter fetches any remaining pages via `GET https://literotica.com/api/3/stories/<storyURL>?params={"contentPage":<page>}` (`1..meta.pages_count`) and stores ordered page text locally.
- LitApp supports both `v1` metadata-only backups and `v2` backups (metadata + bounded eligible `downloaded_revision` works up to 16 MiB, reporting any excluded downloads).

## Required local guarantees (unchanged)

- **Save explicitly.** Stage and validate a complete generation before publication. Don't show partial data as downloaded. Preserve the last valid local copy on refresh failure, cancellation, or unavailable source.
- **Reopen entirely offline.** An eligible completed copy has no app-imposed expiry. Opening it does not require live validation or sign-in. A missing source stops refresh, not local reading. Keep acquired-copy access in accordance with the separately approved policy; account changes cannot authorize new acquisition or expose another account's private responses.
- **Export only what is permitted.** Include real copies only where export policy permits. If retention is allowed but export isn't, report exclusion and restore the permitted local records without fabricating a copy.
- **Remove only on explicit device action.** Don't erase local positions, history, bookmarks, notes or lists when removing a copy or signing out.

## Settled RR-09 decisions (2026-12-14)

1. Offline saving enforces `allow_download != 0` from story metadata (`parseFlexibleBool` in `LiteroticaModels.kt`).
2. Backups support `v1` (metadata-only) and `v2` (metadata + bounded eligible `downloaded_revision` works up to 16 MiB, with explicit exclusion disclosures in `PrivacyScreen.kt`).
3. `removeDownload` cleans inactive revision body rows while preserving progress, history, bookmarks, and local lists.

See RR-09/RR-12 in the [backlog](../delivery/BACKLOG.md) and [backup recovery](../delivery/LOCAL-DATA-RECOVERY.md).
