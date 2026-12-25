# Functional requirements

This is the target, not a list of passing tests. Use [current evidence](../delivery/PROGRESS.md) and [open gates](../delivery/READINESS.md) for release decisions.

## Browse and search

- Support eight languages, A-Z categories with real counts, Top/New/Random feeds, rankings and periods, popular tags, global New Stories, contests, authors, random discovery and supported directories. Keep paging bounded, retain scroll and separate loading, empty, partial, offline, challenged and denied states.
- Browse search opens the same native story search as the Search tab without an implicit category. Category taps open feeds. Submit by keyboard or button. A result opens Reader. Back restores the committed query, filters, sort, loaded pages and position.
- Advanced Search edits a draft. Apply together; Back discards edits. Reset restores defaults without clearing keywords. Support word/tag modes, tag controls, author-only queries, multi-category selection, supported date ranges/direction, sort/direction and special flags. Expose only server-supported combinations. Do not invent title-only results or silently broaden queries.
- Preserve local presets and exclusions, show applied filters, distinguish local filtering from server totals and offer reversible recovery. Accept one explicitly shared canonical story link, not arbitrary browsing URLs. No global member search.

## Reader and continuity

- Open real story text natively. Start progressively where supported; show incomplete coverage. Preserve scroll and page-relative passage across layout changes, rotation and restart. Restore legacy anchors or offer explicit recovery. Keep bookmarks and notes independent of automatic progress.
- Provide reader appearance, quick actions, Contents, Chapters, Find with match jump, Details, read-only comments, similar works, author works and ordered series progression. Distinguish pages within a work from separate series works. Preserve the originating list or Reader on Back.
- Support History, device lists, saved flags, queue, estimates and optional local suggestions without a new tab. Count completion at a verified end or explicit mark-read, not merely on opening. Explicit unread wins until reading resumes. The reading queue is not the transfer queue.

## Offline and recovery

- Explicitly save only eligible complete revisions. Enforce the source download flag, stable work identity, revision, page evidence, nonempty content and authorized retention. A partial read, stalled transfer or cached response is not a download. See [page rules](../delivery/PUBLIC-FOCUS-SOURCE.md).
- Show transfer progress, interruption, cancel, retry and failure. A failed refresh must leave the last complete copy readable. Downloads and full-text search must work without a network or sign-in. Removing a copy removes its text and search entries, not progress, notes, bookmarks, history or list membership.
- Privacy and storage uses the Android document picker. Support metadata-only v1 and bounded v2 with eligible downloaded revisions (16 MiB limit). Cover history, positions, bookmarks, notes, local lists and saved flags. Separate reading, retention and export permission. Disclose excluded copies, queue, presets and derived suggestions. No credentials, browser state, private feeds or machine paths.
- Preview counts and exclusions before export and replacement. Validate version, size, stable IDs, references, offsets and content before writes. Confirm replacement, apply atomically and preserve working data on cancellation, corruption or interruption.

## Membership and boundaries

[Account coverage](ACCOUNT-COVERAGE.md) defines native and browser scope. 0.3.2 requires [fresh native sign-in](../delivery/NATIVE-INTEGRATION-EVIDENCE.md), scoped member reads, sign-out and re-entry without password retention. Verify encrypted token-only restart separately. Keep public discovery, Reader and existing eligible copies usable while signed out. Unsupported site tools, registration, recovery, posting, ratings, following and all website edits stay in the browser.

No private-reading epic, new media routes, scraping, unattended challenge handling, background collection, analytics, redesign or distribution permission is implied. Audio, poetry and creator management are not native launch targets.

## Post-0.4.2 reader scope

The [ranked backlog](../delivery/BACKLOG.md) adds ten product goals, not claims about shipped features: passage continuity, dependable offline reading, typography profiles, smart Library, personalised membership, contextual Find, local discovery, annotations, reading insights and Listen. Preserve 0.4.2 defaults on upgrade. Use explicit opt-in for behavioural personalisation and active-time measurement. Provide disable/reset, keep derived data local, and never include private feeds, credentials or story excerpts in exports. Metadata-only production backup remains in force. Whole-work features must describe actual coverage. A local display page is never evidence of a provider page.

## Listen: spoken Reader, not website audio

- On explicit Play prefer a network-required voice from Google's installed Android speech engine. This is not Google Cloud TTS. No API keys, subscription, direct vendor HTTP calls, bundled models, new audio catalogue, audio downloads or exports. Google online is a preference, not a guarantee of availability or server execution.
- Explain before first use that the selected engine receives narrative text and online synthesis can send it off-device. Offer Google online, local voices only or Cancel. Obtain engine-specific approval for external providers and separate permission for network voices. Changing provider identity or widening permission requires fresh consent. Revocation stops queued speech and prevents further submission. Respect source permission; if third-party processing is not permitted, do not send the content.
- Support ordered user-approved fallback engines per language. Local-only filters on engine-reported network requirements, not a promise about third-party behaviour. No implicit cloud escalation, default-engine substitution or language switching. Never speak credentials, UI, private account data, notes or notifications.
- Keep reading and listening positions coordinated. No autoplay on startup, reconnection or next story. Background speech is explicit playback, not background collection. Keep story text, audio, titles and voice activity out of logs, backups, media metadata and analytics.
