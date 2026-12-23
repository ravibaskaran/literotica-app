# LitApp product intent reset

LitApp is a native Android story reader. **Find a real story, read it without leaving the app, and return to the passage where you stopped.** Keep eligible saved stories usable offline and give readers control of their local data.

The Flutter reader supplies verified functional behavior. LitApp keeps its own Compose screens, light and dark themes, four bottom destinations, and Rust/SQLite architecture. [Requirements Reset](REQUIREMENTS-RESET.md) owns functional scope; the [UI baseline](UI-BASELINE.md) alone selects visual references.

## Launch V1

1. **Find real stories.** Browse starts at the A–Z Categories list. Category feeds offer verified Top, New and Random views; Popular tags opens the shared Search. Both Search entries use the same native story search for words, tags and categories. A readable result opens Reader, and Back restores the list, query and position.
2. **Read and resume.** Save the passage automatically across restarts and layout changes. Bookmarks and notes are separate actions. Contents moves within one work; Story details can show Similar stories, ordered series works and more works by the author.
3. **Keep eligible live stories offline.** An explicit download saves a complete, verified copy. Library opens on **Downloads** and keeps History, device lists and downloaded-text search available. A valid offline copy opens without connectivity or a site session.
4. **Use Account without copying the browser session.** Native sign-in and owner-interactive verification follow [Account coverage](ACCOUNT-COVERAGE.md). Back alone does not sign LitApp in. After supported authorization and an independent identity check, Account shows current and archived published-story Activity and read-only website Lists. Website edits stay in the browser; account changes never erase device data.
5. **Back up and restore.** Privacy and storage offers manual export and validated, confirmed restore of history, positions, bookmarks/notes and local lists/saved flags. Include bundled sample downloads and only live copies with approved export permission. Explain exclusions before export; failed restore preserves working data.

## Phase 5 follow-on intent

Find a story again, start reading sooner, keep an eligible complete copy and continue the next part without losing context. See [scope](REQUIREMENTS-RESET.md) and [stories](../delivery/BACKLOG.md). These are planned improvements, not claims about the signed candidate.

## Release boundary

**Real live data and working backup/restore are launch requirements.** The live-wired candidate still requires release verification. Samples prove development behavior, not live access. If an approved source, identity/read scope, retention contract or required verification cannot be established, do not ship a fixture-only substitute as Launch V1. The owner must explicitly change scope if a gate cannot be met.

Bottom navigation stays **Browse, Search, Library, Account**. No separate global member search, site writes, embedded website for ordinary reading, copied private pages, verification bypass, or migration to Flutter. Transport, authorization, signing and distribution each need their own verification and approvals.
