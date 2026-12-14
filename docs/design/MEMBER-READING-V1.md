# Member reading and offline access

Launch V1 requires eligible live offline downloads, and the owner has granted permission to integrate Literotica. Before live acquisition (RR-02 / RR-12) and full-text backup export (RR-06 / RR-09) can be wired, the exact eligibility, retention, and export policy must still be confirmed.

## Flutter download pattern (from `lib/models/submission.dart`, `lib/screens/story.dart`, `lib/classes/db_functions.dart`)

- `Submission` exposes an `allow_download` integer field (`allowDownload`), alongside `url`, `title`, `author`, `category`, `words_count`, `tags`, and `series`.
- When saving a story offline, Flutter fetches any remaining pages via `GET https://literotica.com/api/3/stories/<storyURL>?params={"contentPage":<page>}` (`1..meta.pages_count`) and stores ordered page text locally.
- Flutter exports downloaded story text inside its JSON backup (`lib/screens/backup.dart`), whereas LitApp's current `litapp-core::backup` v1 schema is metadata-only (`storyTextIncluded: false`).

## Required local guarantees (unchanged)

- **Save explicitly.** Stage and validate a complete generation before publication. Don't show partial data as downloaded. Preserve the last valid local copy on refresh failure, cancellation, or unavailable source.
- **Reopen entirely offline.** An eligible completed copy has no app-imposed expiry. Opening it does not require live validation or sign-in. A missing source stops refresh, not local reading. Keep acquired-copy access in accordance with the separately approved policy; account changes cannot authorize new acquisition or expose another account's private responses.
- **Export only what is permitted.** Include bundled sample copies and real copies only where export policy permits. If retention is allowed but export isn't, report exclusion and restore the permitted local records without fabricating a copy.
- **Remove only on explicit device action.** Don't erase local positions, history, bookmarks, notes or lists when removing a copy or signing out.

## Open policy questions for RR-09

1. Should offline saving require `allow_download != 0` from the story metadata, or allow all readable public/member stories?
2. Should downloaded story text remain excluded from `litapp-local-metadata` backups (metadata-only v1), or be exported in a v2 backup envelope?
3. Should historical non-current `block` rows left behind after refresh/removal be pruned automatically?

See RR-09/RR-12 in the [backlog](../delivery/BACKLOG.md) and [backup recovery](../delivery/LOCAL-DATA-RECOVERY.md).
