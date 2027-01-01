# Functional requirements

## 0.6.7 (42), implemented host candidate; device/visual/TalkBack/live gates OPEN

[Selected stories and acceptance](../delivery/UX-0.6.7.md) govern this increment. An explicit selection **into LitXDB** is also a single submit of the visible valid nonblank search, including the one-tap local 18+ activation. Disclose before sending. Privacy-only confirmation, passive state changes, typing and blank selections never submit. Later queries use Search or IME. No age data travels. This is the narrow exception to the prior separate-submit rule.

Show real same-work tag previews on eligible story info surfaces. Put initially collapsed Tags, Story details and Chapters inside both reader modes. Keep preferences available outside a book through Settings and reuse existing stores. Retain valid saved sessions under the existing verification rules; after expiry offer user-confirmed password-manager filling, not automatic reauthentication. Existing network, content and credential restrictions stand.

These boundaries are implemented in the 0.6.7 candidate and host-checked where testable; device, live, visual and TalkBack evidence is not claimed. Use [current evidence](../delivery/PROGRESS.md) and [open gates](../delivery/READINESS.md) for release decisions. 0.6.7 is not installed on the approved phone unless separately recorded there; no REL-01 or distribution is requested.

## Browse and search

- [Reading Desk](UI-NEXT.md) defines the interaction model. Show a direct New story entry, compact results with filters on demand, and independent expandable Story info for each eligible story selector. Use only already available same-work description and metadata. No summary is preferable to fetching prose, inventing text or conflating a list description with its contents. Expanding never changes history, reading progress, membership, offline or playback state. Preserve direct open and full Details access.

- Support eight languages, A-Z categories with real counts, Top/New/Random feeds, rankings and periods, popular tags, global New Stories, contests, authors, random discovery and supported directories. Keep paging bounded, retain scroll and separate loading, empty, partial, offline, challenged and denied states.
- Browse search opens the same native story search as the Search tab without an implicit category. Category taps open feeds. Submit by keyboard or button. A result opens Reader. Back restores the committed query, filters, sort, loaded pages and position.
- Advanced Search edits a draft. Apply together; Back discards edits. Reset restores defaults without clearing keywords. Support word/tag modes, tag controls, author-only queries, multi-category selection, supported date ranges/direction, sort/direction and special flags. Expose only server-supported combinations. Do not invent title-only results or silently broaden queries.
- Preserve local presets and exclusions, show applied filters, distinguish local filtering from server totals and offer reversible recovery. Accept one explicitly shared canonical story link, not arbitrary browsing URLs. No global member search.

## Reader and continuity

- Back restores valid origin, list position and the preview from which a read began. Clear private expansion on session loss. In-place Aa preserves the passage and app theme. The lower Listen strip keeps Stop accessible without covering prose. Retain all existing permissions and playback safeguards.

- Open real story text natively. Start progressively where supported; show incomplete coverage. Preserve scroll and page-relative passage across layout changes, rotation and restart. Restore legacy anchors or offer explicit recovery. Keep bookmarks and notes independent of automatic progress.
- Provide reader appearance, quick actions, Contents, Chapters, Find with match jump, Details, read-only comments, similar works, author works and ordered series progression. Distinguish pages within a work from separate series works. Preserve the originating list or Reader on Back.
- Support History, device lists, saved flags, queue, estimates and optional local suggestions without a new tab. Count completion at a verified end or explicit mark-read, not merely on opening. Explicit unread wins until reading resumes. The reading queue is not the transfer queue.

## Offline and recovery

- Explicitly save only eligible complete revisions. Enforce the source download flag, stable work identity, revision, page evidence, nonempty content and authorized retention. A partial read, stalled transfer or cached response is not a download. See [page rules](../delivery/PUBLIC-FOCUS-SOURCE.md). Support eligible single-page downloads only. Multi-page offline acquisition is deferred, not passed. Reject unsupported saves without damaging existing copies. Keep online multi-page reading and accurate partial coverage.
- Show transfer progress, interruption, cancel, retry and failure. A failed refresh must leave the last complete copy readable. Downloads and full-text search must work without a network or sign-in. Removing a copy removes its text and search entries, not progress, notes, bookmarks, history or list membership.
- Privacy & storage uses the Android file picker. Keep v1 backups readable as metadata only: Library records, history, positions, bookmarks, notes, local lists and saved flags. V2 retains this metadata and may also include the text of eligible, complete downloaded works. Limit backups to 16 MiB and at most 512 downloaded works. This is not a full Library text export.
- Require explicit, independent local export permission for the exact work and downloaded revision. Reading, saving, downloading, restoring or choosing a destination never grants it. Omit text if permission is missing, denied, inferred, invalid or stale. Keep eligible metadata even when text is excluded. Replacing or removing a download invalidates its grant; restored text cannot be exported again without fresh permission.
- Show included and excluded download counts and distinguish permission, count, validation and size exclusions. Never include export grants, credentials, private feeds, device paths or anchor excerpts. Disclose other exclusions, including app preferences, the queue and search presets.
- Preview counts and exclusions before export and replacement. Validate version, size, stable IDs, references, offsets and content before writes. Confirm replacement, apply atomically and preserve working data on cancellation, corruption or interruption.

## Membership and boundaries

[Account coverage](ACCOUNT-COVERAGE.md) defines native and browser scope. Use [fresh native sign-in](../delivery/NATIVE-INTEGRATION-EVIDENCE.md); optional saved login is opt-in, OS-encrypted token storage revalidated before restore. Keep member reads scoped to the current user. Registration, recovery and all website edits stay in the browser. Preserve local data through session loss.

Keep optional personalisation and active-time measurement local, with explicit opt-in and reset. No private feeds, credentials, story excerpts or derived suggestions in exports. A local display page is never evidence of a provider page. No native website audio, poetry or creator-management expansion is authorised.

## Listen: spoken Reader, not website audio

- Use explicit Play with an installed local Google voice only, with Google as system default. Require the right locale, available voice data and a safe recipient. If unsure, stop and explain. No cloud API, keys, subscriptions, bundled models or audio storage.
- Identify the engine before sending text. Require consent, allow decline and revocation, stop queued speech on withdrawal and fail closed on storage or provider uncertainty. Existing preview settings must never authorize story transmission.
- Deferred by owner: online Google TTS, external engines and cross-provider/network fallback. No positive preview or routing acceptance for deferred modes is required. Any retained preview must use neutral material only, with its own permissions. Never substitute recipients or speak credentials, UI, private account data, notes or notifications.
- Keep reading and listening positions coordinated. No autoplay on startup, reconnection or next story. Background speech is explicit playback, not background collection. Keep story text, audio, titles and voice activity out of logs, media metadata and analytics. Never back up speech audio, utterances or voice activity. Only the Offline and recovery rules above govern downloaded text and its metadata; listening grants no export rights.
