# LitApp | Which screen gets you back to reading?

**Independent design review · 27 December 2026 · historical comparison, selection complete.** Not an implementation plan, a change to the approved baseline, or release evidence. [Open Study C](mockups/reading-desk.html) · [Compare Study B](mockups/ui-next.html) · [Peer image log](UI-PEER-NOTES.md).

**Decision since this review:** the owner chose 1B, 2B and 3B and added per-story disclosure. [UI-NEXT](UI-NEXT.md) now governs. The linked prototype has been updated. Study screenshots and counts below describe the earlier comparison, not a promise about the Android release.

## Recommendation in one minute

**Choose C’s story-first Browse, C’s compact results and a quiet Reader. Keep the existing Android navigation, Library ownership rules and account shortcuts.** A first-time visitor should see something to read, a returning reader should not have to find their place again, and someone listening should always be able to stop. These are three different tasks. Giving them identical amounts of colour, metadata or screen space is a poor trade.

Do not ship the study wholesale. Its lead image is an original decorative illustration, not a claim that a work has a cover. Use a stable abstract fallback or no artwork, never inferred story imagery. Use the existing New Stories order, not a recommendation algorithm. If the feed is unavailable, keep search, navigation and Downloads reachable. Do not show private reading history on Browse.

**Strongest counterargument:** someone who primarily enters through Authors or Contests loses a direct target. Keep those routes one tap away in the existing hub model if that is the dominant use case. The new layout should earn its place against A, not just look newer.

## What was compared

| | Strength | Weakness | Evidence |
|---|---|---|---|
| A · Released 0.4.15 | Distinctive, four strong destinations; clear ranking and period. | The opening screen asks you to choose a route before a story. Two tags use selection-like fills. Search repeats Filters. | Previous Poco public light captures at approximately 407 × 904 dp; source for private/Reader states. No fresh device session. |
| B · Compact proposal | Quiet rows, better tag hierarchy, visible shortcut to new stories. | Tag selection does not actually constrain the rows. Author and tag fields are disabled. Reader theme affects the app. Listen view starts simulated playback active. | HTML source and local Chrome renders, including dark. Not defects attributed to Android. |
| C · Reading desk | Immediate read target, filterable sample catalogue, independent page appearance, accessible Stop label, resizeable workspace and failure examples. | Bigger lead image trades away navigation. Exposed filters cost three visible rows. Several peripheral destinations are stubs. | Local Chrome renders and scripted interactions; no real auth, API, speech or storage. |

### Annotated comparisons

These links refer to local, ignored captures. The HTML prototypes are self-contained. A uses public catalogue screenshots, while B and C share the first eight fictional titles. A is contextual, **not** a matched experiment. Do not use the images to infer relative speed.

1. [Browse: directories versus a first story](../../.cache/reader-run/folio/compare0.png). A and B spend their first large block on navigation. C uses that space for a new work with an explicit title, author and duration. New, Top Stories, Categories and Tags remain visible.
2. [Actual rankings versus synthetic results](../../.cache/reader-run/folio/compare1.png). Keep A’s rank and period for Top Stories. Ranking is not a generic Search layout. Preserve the whole selected tab, account for longer translations and let the tab strip scroll.
3. [Matched search comparison](../../.cache/reader-run/folio/decision.png). B shows eight complete rows, C exposed shows five and C compact shows eight. C compact shows the sort order, not merely “Sort”. Its time filter is slower to invoke. It also reduces row padding and moves minutes right, so the three-row difference cannot be attributed to one control alone.
4. [Listen and reading style](../../.cache/reader-run/folio/compare2.png). B puts transport above text. C puts it near the lower edge and names Stop. In both placements controls consume space. C does not show more prose by definition. Keep essential controls and collapse secondary controls only.
5. [Wide view](../../.cache/reader-run/folio/wide.png) and [enlarged text](../../.cache/reader-run/folio/stress.png). At wide sizes the selected work stays visible alongside the page. At larger text the player becomes two rows. That is preferable to clipping Stop, but the reading area shrinks.

## Ranked decisions for the existing stories

Disposition is advice, not an edit to [UI-STORIES](../delivery/UI-STORIES.md). Rank is product priority, not an engineering dependency. O = observed Android public capture; B/C = browser observation; S = source review; P = published peer precedent; H = hypothesis needing reader testing.

| Rank | Story | Call | What to keep, change or reject | Evidence / confidence |
|---:|---|---|---|---|
| 1 | NX-04 · Return context | **Keep** | Make Back restore the exact originating list, loaded page, query, order, filter chips, focus and offset. Returning to a passage and returning to a list require different anchors. Drop the idea of a second Continue shelf. | S, C · high need, real lifecycle unproven |
| 2 | NX-01 · Search | **Change** | Lead with a query and one Filters action. Show duration on demand by default; active constraints remain visible and removable. Keep saved search, excluded tags and real draft/apply/discard. Never imply that time selects every story on the server. | O, B/C, P · high |
| 3 | NX-02 · Results | **Change** | Compact first. Title and author compete with only one decision cue, duration when known. Omit unknown values. Retain rank, sort and period where relevant. Keep larger jackets as an option, not repeated unreadable cover text. | O, B/C · high on layout, preference untested |
| 4 | NX-05 · Comfort | **Keep** | Adjust size, spacing and page tone over the text, with full preferences still available. Page options do not change app theme. Preserve a text anchor through reflow, not a percentage. | S, B/C, P · medium |
| 5 | NX-07 · Library and Collections | **Change** | Keep Downloads first, reuse existing signed-in shortcuts, use the same story rows. Say “On this device” for local content. Mark only true browser actions. Drop a second dashboard or per-row website badges. | S, P, C · high on ownership |
| 6 | NX-08 · Listen | **Change** | Explicit Play, Pause and named Stop; show route, safety and recovery. Put secondary settings behind expansion. Retain sentence navigation and Return to narration in the real app. Do not imply autoplay, grant consent or add engines. | S, B/C · medium |
| 7 | NX-03 · Chips | **Combine with NX-00** | Navigation can be colourful. Trending is a rank, not a selected state. One selected style with text/check, one unselected outline. Do not turn every tag into a multicolour tile. | O, B/C · high |
| 8 | NX-06 · Headers | **Combine with NX-01/07** | Remove duplicate Account where bottom navigation already provides it. Keep Browse wordmark, distinct route names, necessary language and settings controls. No standalone navigation rewrite. | O, S · high |
| 9 | NX-09 · Progress | **Change** | Retain coverage-aware partial states. For complete text compare word-weighted and current estimates. Drop precise percentages calculated only from paragraph count for uneven material. C’s scroll percentage is a demonstrator, not the proposed calculation. | S, C · medium |
| 10 | NX-00 · Shared language | **Keep, narrow** | Apply a small semantic contract to existing components, not a replacement theme framework. Colour, type, target size, selected/disabled/loading states and reduced motion must work in both modes. | S, P · high |
| 11 | NX-10 · Adaptive/motion | **Drop as one bundled project** | Keep accessibility and resize behaviour in every surface. Test an optional two-pane reader separately. Defer a navigation framework switch, blanket spring animations and full wide-screen redesign. | P, C, H · medium to low on demand |

## Why the treatment differs by task

**Discovery.** [Google’s Material 3 Expressive research](https://design.google/library/expressive-material-design-google-research) supports making important targets distinct through hierarchy. It does not show LitApp readers choose faster. C spends its contrast on the first story, not every chip. [Libby’s filter walkthrough](https://www.libbylife.com/blog/2023-01-12-new-updated-filtering-system-in-the-libby-app) puts sort and filtering close to content. C compact keeps the current order visible. Never introduce local live filtering as a replacement for the existing submitted server search. Do not drop the real Advanced Search form or jump-to-page controls absent from the study.

**The page.** [Play Books](https://support.google.com/googleplay/answer/9755756?co=GENIE.Platform%3DAndroid&hl=en) and [Kobo](https://help.kobo.com/hc/en-us/articles/360017865293-Adjust-page-margins-line-spacing-and-more-on-the-Kobo-Books-app-iOS-Android) put reading adjustments near the page. Kobo’s help is cross-platform. Use the Android sheet and Back model. Aim for a restrained serif with easily distinguished punctuation, left-aligned ragged right, a user-adjustable line height and a capped measure on wide screens. C starts around 20 CSS px, 1.6 line height, 55ch maximum. These are web sketch values, not Android sizes. Make the drop capital optional or remove it for large type, dialogue and resumed passages. Judge with accented names, short dialogue and several long paragraphs, not just headings.

**Listening.** [Kindle Assistive Reader](https://digprjsurvey.amazon.com/csad/help/node/TqLHvK6eo6O7DJVQoZ) provides a relevant reading-plus-speech precedent. [Libby’s sleep timer](https://help.libbyapp.com/en-us/6049.htm) demonstrates presets and occasional custom adjustment. Neither establishes that LitApp should change text transmission policy. The current Android bar already includes Stop and Return to narration. C demonstrates an interaction hierarchy only. It omits real focus loss, headphone removal, route errors, consent persistence, sentence tracking and service controls. A compact layout cannot conceal those states.

**Account ownership.** [Libby](https://help.libbyapp.com/en-us/6004.htm) distinguishes card and device data; [Kobo Android sync](https://help.kobo.com/hc/en-us/articles/360017864873-Sync-your-Kobo-Books-app-on-Android) relies on a different account model. Preserve LitApp’s session boundary. Checking, expiry and sign-out must remove private rows and private Back state even when a request completes late. Never delete local downloads, reading positions or lists. No private list names on public Browse. A failed request deserves Retry, a restricted action an honest explanation, and an empty list its own state. A hidden-only list is not empty. A network failure must not auto-open the site.

**Motion and scale.** Use the [Material motion scheme](https://developer.android.com/reference/kotlin/androidx/compose/material3/MotionScheme) selectively: short, functional entrance for an overlay, no bounce on prose or scrolling, no animation when reduced motion is requested. Do not turn a duration such as 180 ms into a universal law. C uses a short sheet entrance only when motion is permitted. Respect [Android accessibility semantics and targets](https://developer.android.com/develop/ui/compose/accessibility/api-defaults), [nonlinear font scaling](https://developer.android.com/about/versions/14/features) and [scalable content](https://developer.android.com/develop/ui/compose/accessibility/scalable-content). Use Android window size and available height, not a device label, per [window classes](https://developer.android.com/develop/adaptive-apps/guides/use-window-size-classes). The current rail threshold is not a requirement for opening a second pane. C’s Wide switch is a test harness, not a proposed Android setting.

## Repeatable tasks and findings

Use the prototype’s side panel (below the phone on narrow screens). Nothing is sent, saved to disk or spoken. The same eight initial fictional stories appear in B and C. C adds an unknown-duration long title and another short work. Numbers below count **actions in a defined path**, not elapsed time, preference or population-level effectiveness. Typing is excluded.

| Starting point and task | Finding |
|---|---|
| Browse → newest story | A and B require a New Stories entry followed by a row, at least two selections. C opens the lead in one. B exposes Authors directly; C puts its entrance under More. That secondary destination is a stub in C. |
| Already on Search → apply a 10 minute limit → first matching story | B: select time, Search stories, row = 3. C visible: time, row = 2. C compact: Time limit, duration, Apply, row = 4. The label describes loaded stories only. A has a separate live request, so no fabricated equivalent count. |
| Compare first eight stories | At 392 × 816 CSS content viewport, B 8 complete rows, C exposed 5, C compact 8. Counts from bounding rectangles ending inside the scroll viewport. These are not three Android measurements. |
| Search → type Mira → choose Travel → limit 20 → remove chip | Mira alone matched two sample entries, including a long title with no duration. A separate Travel + 20 minute run matched two. Author filter draft dismissed without committing. B’s topic label does not affect its result set. |
| Scroll a list → open row 7 → Back | C restored scrollTop 190 CSS px and returned focus to the same row. Reading at 305 px then leaving and reopening restored 305 px at unchanged type and viewport. Style changes use a paragraph and fractional offset approximation, **not** exact same-sentence proof. |
| Open Aa → Night → Done | C can set page Night while the app stays light. B changes the app too. Inspect the same paragraph after font/spacing changes; keyboard, TalkBack and Android reflow remain unverified. |
| Account → Weekend reads → story → session expired | In C the private example list disappeared. Check Library separately. No live login, session transport or data-persistence claim. |
| Listen → Play → Stop; then missing voice, partial and offline examples | C opens paused, Stop removes transport, missing voice leaves playback off, partial removes whole-work progress. Empty downloads, failed catalogue and unreadable list recovery were exercised. No actual playback was produced. |

### Measurement boundaries

- Desktop Chrome rendered both studies. In C a 360 CSS px window with doubled base text showed no measured horizontal overflow in the sampled root, header, feed, prose, player and navigation containers across six scenes. This is not proof of every child, TalkBack, Android 200% or keyboard usability. The web example uses conventional HTML controls and synthetic data, not Compose.
- Calculated C foreground/background contrast using relative luminance: primary text 13.4:1 light and 14.5:1 dark; secondary 6.0:1 and 9.9:1; action text on paper 7.9:1 and 11.2:1. White on pine 8.4:1. These are selected opaque colour pairs, not a complete accessibility audit. Verify borders, focus, disabled states, illustrations and dynamic text independently against [WCAG contrast guidance](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html).
- Source anchors: [Browse tag ranking](../../android/app/src/main/java/com/litapp/ui/CatalogueScreens.kt#L281), [duration](../../android/app/src/main/java/com/litapp/ui/SearchScreens.kt#L247), [Library](../../android/app/src/main/java/com/litapp/ui/Screens.kt#L1169), [progress](../../android/app/src/main/java/com/litapp/ui/Screens.kt#L2362), [Listen](../../android/app/src/main/java/com/litapp/ui/ListenUi.kt#L430), [account navigation](../../android/app/src/main/java/com/litapp/ui/AppState.kt#L4949). The installed Impeccable Android reference informed the native critique. No skills were installed.
- Use [the registry](UI-BASELINE.md), not this study, for future acceptance: STORY-SEARCH light/dark for Browse and Search, NATIVE-GUEST for current guest frames, BROWSER-ENTRY for Account entry, LOCAL-LIBRARY and LOCAL-READ indexed pairs for local surfaces. FOCUS-READ and NATIVE-ACCOUNT are gated where the registry says so. C’s story lead, wide reader and player are **not** approved pairs. Existing 0.4.15 owner grant and historical open checks are untouched.

## Three choices for the owner

1. **Browse:** story-first with a labelled route to all hubs (recommended), or keep four large destinations if directory access matters most.
2. **Results:** compact with time on demand (recommended), or always-visible duration presets if most sessions begin with a time budget.
3. **Reading:** page-only comfort sheet and lower player (recommended), or retain upper transport for readers who frequently skip by sentence.

No implementation scope, backlog change or OpenCode instruction is implied by this review.
