# LitApp | Make finding a story as quiet as reading one

**Independent design research, 0.4.15 (25).** Not a release gate, backlog, baseline change or authorisation to implement. Keep [UI-BASELINE](UI-BASELINE.md) binding. This is a separate design discussion.

## Executive decision

Keep the warm paper background, dark green, bookish serif titles, four destinations and colourful Browse shortcuts. The biggest opportunity is to make the meaning of a control predictable. Currently colour means popularity on Browse, selection on Search and default status in Appearance. A reader also has to move past several layers of headings and actions to begin searching. Improve finding, choosing and returning to a story before adding more personalisation or motion.

**Where to start:** compare the current Browse → Search → results path against one compact alternative, with the exact same stories. Do not redesign every screen in parallel. Reading comfort and playback are the next research questions, not proven usability failures.

## Evidence and limits

Seven light-mode states inspected directly on a Poco X6 Pro, 1220 × 2712 at density 480 (about 407 × 904 dp including system areas), signed build SHA-256 starting 69DE2CD3. No settings changed. No private account, Library, history or story body captures. No dark, tablet, TalkBack or large-text pass claimed. Reader, Listen, Library and signed-in recommendations use source review, not renders. No user timing study was run.

Local-only public screen evidence, not for Git. The links below are for this checkout; the research stands without the images.

| Task | Inspected states | Observation |
|---|---|---|
| Discover | [Browse](../../.cache/reader-run/ux415/browse.png) | Four strong destinations; a fifth New Stories shortcut looks like a filter. Two tags look selected before any tap. Account appears twice. |
| Search | [Search](../../.cache/reader-run/ux415/search.png), [Saved sheet](../../.cache/reader-run/ux415/filters.png), [Advanced](../../.cache/reader-run/ux415/advanced.png) | Saved and Filters sit close together. Filters appears again as the main empty-state action. Advanced Search already has a good pinned action row. |
| Choose | [Loading](../../.cache/reader-run/ux415/top.png), [Ranked results](../../.cache/reader-run/ux415/results.png) | Top Stories opens as All categories. The last sort tab is clipped at the right. Rank, mini cover, repeated title, raw word count, view count and chevron compete. |
| Customise | [Appearance](../../.cache/reader-run/ux415/settings.png) | The two density previews teach the choice well. DEFAULT risks being mistaken for current selection. Reader typography is explained via a path rather than offered as an action. |

## Ranked opportunities

Rank is a judgement of frequency, reading impact and strength of evidence, not measured conversion. H = directly observed with supporting code or another screen. M = primarily source-based and needs device confirmation.

| Rank | Change | Why it matters | Confidence / effort |
|---|---|---|---|
| 1 | Make Search a single starting point | Every search should begin with the query, not choosing between two paths to filters. | H / medium |
| 2 | Make results easy to compare | A reader should see title, author and time commitment immediately. | H / medium |
| 3 | Give colour and chips one meaning | Never make a trending tag look like a selected filter. | H / small |
| 4 | Restore the exact reading context | Moving between a collection and a passage should never mean finding one's place again. | M / medium |
| 5 | Put type and theme adjustments over the page | Change comfort without losing the passage. | M / medium |
| 6 | Simplify navigation and headings | Reclaim screen space and keep destination names stable. | H / small |
| 7 | Make Library and Collections understandable together | Use the same row patterns without confusing account membership with offline copies. | M / medium |
| 8 | Make Listen small while reading | Playback should not take over the text area. | M / medium |
| 9 | Explain progress without false precision | Tell the reader what remains and how much is known. | M / medium |
| 10 | Adapt layout and transitions to context | Keep the current phone experience, exploit extra width only where useful. | M / larger |

### 1. Search: move the query up

On the Poco, the query sits below the brand, a large title and another row of actions. Try one search field with a labelled filter control and a separate Saved searches action. Replace the second Open filters call-to-action with a useful example or leave it out. Preserve the ability to submit with the keyboard. Keep time choices discoverable but collapse them to the selected duration once results are present. Show active constraints as removable chips, with Clear all. Distinguish time filtering of loaded rows from a site-wide search. Keep the pinned Search stories action in Advanced Search.

**Compare:** [Libby's filter bar and pinning](https://www.libbylife.com/blog/2023-01-12-new-updated-filtering-system-in-the-libby-app) places filters and current sorts next to the catalogue. Adopt the visible state, not all of Libby's filter options. In [SearchScreens.kt](../../android/app/src/main/java/com/litapp/ui/SearchScreens.kt#L247), time selection and empty-state actions are separate concerns. **Test:** find a short story by author, remove one constraint, then return from a result without re-entering anything.

### 2. Results: emphasise the decision

Use the same title/author/duration hierarchy in Search, feeds and Collections. Keep a two-line serif title, quieter author, and one compact line such as “12 min · 2,600 words” when reliable. Avoid repeating title text on tiny generated covers in Compact mode; compare a simple colour spine with the current miniature. Keep richer jackets in Spacious. Align ranks; format large numbers by locale. Show views only when explaining the ranking. Keep the time window, make scrolling tabs discoverable, and always reveal the selected sort fully. Preserve the existing title wrapping for long names.

**Test:** can readers identify the shortest of five results and the current sort without opening a work? Compare compact and spacious layouts with long names, unknown length and narrow widths.

### 3. Consistent chips and colour

[CatalogueScreens.kt](../../android/app/src/main/java/com/litapp/ui/CatalogueScreens.kt#L281) fills the first two tags by position. On Search, filled chips with a check indicate selection. Reserve solid green plus a check for selected filters; give all unselected tags the same outline. If popularity adds value use explicit rank or a named Trending group. Keep accent colours on navigational tiles, including native account destinations. Make New Stories a clear link or full-width shortcut, not an isolated filter. Keep destructive actions visually distinct. Use a checked or outlined selected density in Appearance, with the default label secondary.

**Compare:** [Android chip roles](https://developer.android.com/develop/ui/compose/components/chip) and [Now in Android screenshots](https://github.com/android/nowinandroid/blob/main/docs/images/screenshots.png) distinguish choices using plus/check and selected surfaces. **Test:** before touching the phone, ask which filters are active. The answer on fresh Browse must be none.

### 4. Return to the right place

Test, rather than assume, the existing collection return logic. Preserve originating list, query, sort, page, scroll anchor and selected story on Back. Keep a private account collection out of guest history and off the guest home screen. For local reading, a compact Continue affordance within Library should return to the passage in one tap while keeping Downloads first. Do not add a duplicate shelf. Inspect [AppState.kt](../../android/app/src/main/java/com/litapp/ui/AppState.kt#L4949).

**Test:** open the third visible result on a later filtered page, read, go Back and identify the same row immediately. Separately test session expiry without resurfacing private context.

### 5. Quick reading comfort

Compare the current Aa navigation with a small in-reader sheet showing a live type sample, size stepper, theme and spacing, plus All reading settings. Reuse existing preferences and reflow anchors. Allow quick dismissal without losing the visible paragraph. In Appearance, replace the text directions with a link to the same preferences, without opening a private story. Preserve distinct app and reader theme scopes.

**Compare:** [Kobo reading settings](https://help.kobo.com/hc/en-us/articles/360017865293-Adjust-page-margins-line-spacing-and-more-on-the-Kobo-Books-app-iOS-Android) shows the page behind a compact sheet. Its illustrated handset uses iOS chrome; use Android sheet and Back behaviour instead. [Reader toolbar](../../android/app/src/main/java/com/litapp/ui/Screens.kt#L2660). **Test:** enlarge type, then close the sheet and read the same sentence.

### 6. One title and one route per purpose

Keep the wordmark on Browse. Compare a single destination title and task actions on other top-level screens with today's stacked headings. Remove the duplicate Account button where the bottom destination is visible unless it does something different. Make Top Stories remain the heading and All categories the scope. Keep the same back-arrow, action order and heading spacing throughout. Keep the four familiar destinations. See [Screens.kt](../../android/app/src/main/java/com/litapp/ui/Screens.kt#L447).

### 7. Library and Collections: same visual language, different ownership

Try consistent reading rows and a small set of colourful shortcuts for Favorite Stories, Read Later and personal lists. Put local download state on a work, not on a collection. Use an external-link icon and an explicit verb only for actual browser actions. Never mark native account rows “Website” just because data came from the site. Avoid showing account list names when signed out. Separate loading, empty, hidden, offline and expired states with one useful action each.

**Compare:** [Google Play Books on Android](https://support.google.com/googleplay/answer/9402600?co=GENIE.Platform%3DAndroid&hl=en) distinguishes shelves and library organisation. [Libby tags](https://help.libbyapp.com/en-us/6154.htm) support sorting within a collection. Keep LitApp's account lists read-only. [Library source](../../android/app/src/main/java/com/litapp/ui/Screens.kt#L1169).

### 8. Listen without losing the page

[ListenCompactBar](../../android/app/src/main/java/com/litapp/ui/ListenUi.kt#L430) can combine status, route, sentence controls, paragraph controls and settings. Compare a single main row with play/pause, skip, Stop and an expandable panel for voice, speed and timer. Do not hide active safety or privacy warnings. Offer a clear fix when a local voice is missing. Keep consent separate from playback.

**Compare:** [Libby sleep timer](https://help.libbyapp.com/en-us/6049.htm) makes common choices quick and leaves fine tuning optional. **Test:** pause or stop in one tap while the active sentence remains visible.

### 9. Trustworthy progress

[Reader calculations](../../android/app/src/main/java/com/litapp/ui/Screens.kt#L2362) estimate percentage by text block, but time by words for fully loaded prose. A one-line paragraph and a long paragraph can count equally. Compare a single word-weighted model for complete works with page and loaded-range indicators for partial works. Avoid claiming a full-work ETA when data is incomplete. Let readers choose time, percent or a quiet footer. Preserve existing partial-load safeguards. Test long dialogue, uneven paragraphs and the final page.

### 10. Responsive layout and restrained motion

[AdaptiveLayout.kt](../../android/app/src/main/java/com/litapp/ui/AdaptiveLayout.kt) already selects bottom navigation or rail. Keep it. On genuinely wide windows test Library → Details or Collections → list side by side. Never stretch prose just to fill space. Preserve focus and scroll when resizing. Use motion only to explain transitions, e.g. a player expanding from its row. Respect reduced motion, avoid moving text while reading, and avoid a perpetual shimmer. In loading states keep controls and prior results stable where appropriate.

**Compare:** [Google's adaptive Compose skill](https://github.com/android/skills/blob/main/jetpack-compose/adaptive/SKILL.md), [canonical layouts](https://developer.android.com/develop/adaptive-apps/guides/canonical-layouts) and [Now in Android](https://github.com/android/nowinandroid) show how selection can persist across panes. The skill was consulted as research, not installed. No framework migration is proposed.

## Quality bar and next research

- Use the existing light/dark STORY-SEARCH, NATIVE-GUEST and Account registry pairs in [UI-BASELINE](UI-BASELINE.md). No new design is approved by this document.
- Keep serif for editorial content, sans for controls, tabular numerals for progress, and one consistent secondary-text style. Check actual colour pairs, not just screenshots. Target 48 dp touch areas even for smaller visible chips, text scaling without clipped actions and a non-colour indication of selection. See [Android accessibility](https://developer.android.com/design/ui/mobile/guides/foundations/accessibility). No accessibility failure is inferred solely from a screenshot.
- Compare three tasks with the same content: find by duration, select from a ranked page, return to a filtered list. Measure wrong taps, time to the first useful result, restored context and confidence about active filters. Add one reading comfort and one player task. Do not collect private titles or queries.
- Visual references inspected: published Libby filter image, Kobo appearance sheet and Google Now in Android compact and expanded screenshots. These are published exemplars, not peer apps installed on the phone. Google Play Books and Libby timer comparisons use product documentation. No claim that another app performs better was measured.
- Further research should decide whether a condensed search header or keeping the wordmark feels more like LitApp, and whether readers prefer duration or author first. No stories or implementation changes yet.
