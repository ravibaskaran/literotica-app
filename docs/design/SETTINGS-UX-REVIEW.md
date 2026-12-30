# LitApp settings and controls review

**Approved design, 30 December 2026.** [Open the interactive study](mockups/settings-review.html) in a browser. See the [0.5.0 baseline rows](UI-BASELINE.md) for the approved states and [delivery stories](../delivery/UX-0.5.0.md) for scope. This is not Android implementation or release evidence.

**Recommendation:** make the first screen answer “What voice will I hear, and how do I change it?” Make full Reader settings start with the same controls as the Aa sheet, in the same order. Use one compact, rounded rectangular choice control (a chiclet) across the app. Reserve the check mark for a selection, not a command.

## Try these three tasks

1. **Change voice.** Choose a voice, try Sample, then Cancel. The previous voice should remain. Repeat with Use voice. Change the scenario from Voice ready to Missing voice or Needs permission. The next step should replace the voice summary, not appear below a catalogue.
2. **Adjust reading.** Open Aa sheet. Change size or theme, then Full settings. Check the same values, change typeface and return to the sheet. Choose Done to see the passage. Changing the page does not recolour the rest of the app.
3. **Find a less common setting.** Try End of chapter under More times, or High contrast under Page colours. A non-default selection must remain discoverable. Try Dark mode and a narrow window.

The study uses invented examples and approximate browser typography. It simulates choices in memory, not speech, consent storage, timers, Android settings, paging, voice management or playback. The scenario selector, Aa sheet shortcut and theme switch are review tools, not proposed app navigation.

## 1. Listening

**Cause:** the screenshot is the middle of a configuration screen, not just an unusually long message. In [ListenUi.kt](../../android/app/src/main/java/com/litapp/ui/ListenUi.kt#L561), setup, permissions, each engine, saved ordering and every other matching voice precede Playback controls (line 943). The number of rows before Speed depends on the phone. Status and instructions repeat even for voices that cannot read a story. A playback message can appear below the timer.

| Situation | What appears first | What stays available |
|---|---|---|
| Voice ready | English (Australia), Google, On this device. Change voice and Sample. | Speed, sleep timer, follow narration and headphones only. Then pitch, voice access and setup. Voice readiness does not mean audio is playing. |
| First use | Name the engine, what it receives and when. Allow local Google or Not now. | Reading without speech. No implicit permission, no autoplay. Keep permission withdrawal easy to find. |
| Blocked | One specific cause and next action, such as installing language data, setting the default engine or allowing notifications. | Refresh where useful. Show consent-save failure and Retry beside permission. Keep route loss, unknown headphone state, playback failures and active timer remaining visible when relevant. |
| Choosing a voice | Eligible downloaded voices for this story language, current voice marked, separate Sample action. Select a candidate, then Use voice. Back or Cancel discards the candidate. | Put saved order, enable/disable, remove and reset in Manage saved voices. Keep sample-only voices separate, collapsed and never selectable for narration. |

Use language and region first, not the Android package or raw voice ID. If several voices share a locale, add a stable distinguishing suffix and let people audition each. Keep the technical identifier in details; never infer gender or quality. Preserve the actual voice identity, saved ordering and disabled entries. Confirm the effective eligible route before showing a new current voice. Changing an active voice pauses narration; resume explicitly in Reader. Avoid silently promoting a different voice.

**Trade-off:** collapsing the existing inventory in place is a smaller change, but expanding it still pushes playback controls away. A dedicated picker adds one tap only for people changing voices and keeps the main page stable. **Choose the picker.** Four timer shortcuts are a proposal, not usage data. Keep all ten choices, including the active one, accessible.

Do not move the existing bottom player. Keep Play/Pause, Stop and More accessible. Retain the [local narration contract](REQUIREMENTS-RESET.md#listen-spoken-reader-not-website-audio): installed local Google, system default, permission, matching language, safe route and explicit Play. Neutral samples need their own applicable checks. No new network narration, automatic substitution or background behaviour.

## 2. Reader and shared controls

The [Aa sheet](../../android/app/src/main/java/com/litapp/ui/ReaderComfortSheet.kt#L158) wraps choices. [Full settings](../../android/app/src/main/java/com/litapp/ui/ReaderSettingsScreen.kt#L97) has seven horizontally scrolling groups using a separate pill design, including Reset profile presented as a radio choice. The third screenshot shows a cut-off colour option. Both steppers already have sizable targets, but only the sheet draws the button backgrounds.

- **Same first block:** preview, Text size, Line spacing, Page theme. Use the same visible minus/plus controls, value formatting, disabled limits and changes on tap. Done closes, it does not commit a separate draft. Preserve the passage. Keep Sepia in full settings and show it in Aa when active.
- **Full settings adds detail:** Typeface, Weight (currently unlabelled) and Alignment. Then expandable spacing and margins, colours, mode and reading profile. Keep Day/Night profiles separate from the app theme. Reset profile is an action. Show when a colour override masks a theme and offer Use theme.
- **Use one accurate preview.** The sheet forces italic without applying the chosen family. The full preview applies family but still forces italic and omits alignment and word spacing. Share the real prose styling across both. Use two paragraphs when demonstrating paragraph spacing. Never use private reading content.
- **Reuse, do not fork:** adapt [TagChip and FlowChip](../../android/app/src/main/java/com/litapp/ui/DesignPrimitives.kt#L332) and the sheet's stepper. Keep 9 dp corners, checked fill, outlined rest state and density-aware gaps (8 compact, 12 spacious). Wrap complete labels. The current minimum is height only and labels cap at two lines. Guarantee at least 48 × 48 dp (density-independent pixels) per interactive target, with no overlap. Test short values like 1× as well as long translations.

## 3. Cross-screen findings

Source locations below are relative to [the Compose UI directory](../../android/app/src/main/java/com/litapp/ui/). They are inspection findings, not claims about a running phone.

| Priority and area | Evidence | Proposed treatment |
|---|---|---|
| First: Downloads | Screens.kt:2141–2207 uses FlowChip for Pause, Cancel, Resume, Verify and Retry. Its default role is checkbox (DesignPrimitives.kt:715–738). | Use compact buttons with action labels. Keep Wi-Fi only as a real toggle. Test the spoken role with TalkBack, Android's screen reader. |
| First: Authors and Contests | AuthorsHubScreen.kt:152 and ContestsScreen.kt:194,312–333 use the same checkbox default for selecting one value or opening a sheet. | Use radio semantics for mutually exclusive options and a button for opening the picker. Keep a long category list as rows. |
| Next: App appearance | Screens.kt:3871–3960 uses a tab-style bar for System/Light/Dark and illustrated density choices. | Use checked chiclets for app theme. Keep density illustrations because they explain the difference; give the selected preview the same check. Keep app density separate from Reader type. |
| Next: Browse, Search and related feeds | CatalogueScreens.kt:83–128 and SearchScreens.kt:198–220 style Filters differently. Advanced groups at 822–937 already use shared chips but several use 6/0 dp gaps. | Match the Filters icon, label and target. Keep neutral trending tags, removable applied filters, Time limit + and sort. Duration presets stay inside Filters. Keep draft Apply, Reset and Back semantics. |
| Next: Library, lists and history | DeviceListsScreen.kt:273–284 and HistoryScreen.kt:396–414 give different empty-state guidance. Screens.kt:392–397 shows a generic story failure before local routes. AppState.kt:2520–2618 loads multiple local data sets. | Use a short reason and relevant next step, such as Browse stories. Distinguish empty, filtered, unavailable and startup failure. Investigate the failure source before changing routing. Do not assume this is a network error. |
| Keep: Account, member lists, Library and navigation | LiveAccountScreen.kt:987,2053 and Screens.kt:481–607 separate tabs, member sort choices and app navigation. | Match gaps and checked states on sorts. Keep destinations, local vs website boundaries, external markers, sign-in and destructive confirmations distinct. Do not turn tabs or sign-out into checkboxes. |
| Keep: Reader tools, story details and recovery | ReaderQuickSheet.kt:150,430, ContentsScreen.kt:119, ReaderExtrasUi.kt:187 and StoryCommentsScreen.kt:95 show different navigation, selection and reading tasks. | Preserve tabs for panels, rows for chapters and jumps, and neutral tags for opening Search. Keep Find, bookmark, details and recovery commands as actions. Do not style website-owned surfaces. |

## Evidence, research and decision

Reviewed the three supplied screenshots, the Compose sources at local HEAD 691e6b5 and these paired references selected by [UI-BASELINE](UI-BASELINE.md):

- NX Aa and Reader [day](mockups/reading-desk.html?view=read&style) / [night](mockups/reading-desk.html?view=read&style&dark): retain the in-place checked choices. The supplied Android sheet uses numeric plus/minus controls rather than the older mock's spacing presets.
- LOCAL-READ 13 [light](screens/13-reader-settings-light.png) / [dark](screens/13-reader-settings-dark.png): older palette pills and drill-down rows explain the different visual language. UX-FULL now supersedes that treatment.
- NX paused Listen [day](mockups/reading-desk.html?view=listen) / [night](mockups/reading-desk.html?view=listen&dark): these show the player, **not** a dedicated settings or picker pair. The latter are new proposals.

Applied the published [UI UX Pro Max review priorities](https://github.com/nextlevelbuilder/ui-ux-pro-max-skill/blob/main/.claude/skills/ui-ux-pro-max/SKILL.md) manually, especially touch, accessibility, consistency, feedback and revealing complexity on demand. No skill was installed. Android's [touch guidance](https://developer.android.com/develop/ui/compose/accessibility/api-defaults), [chip examples](https://developer.android.com/develop/ui/compose/components/chip) and [flow layouts](https://developer.android.com/develop/ui/compose/layouts/flow) support large targets, explicit selection and wrapping. [Android speech settings](https://support.google.com/accessibility/android/answer/6006983?hl=en) distinguish language, rate, pitch, demonstration and voice installation. These references inform the proposal, not proof of user preference.

**Host checks:** inspected light and dark HTML renders. Tested voice apply/cancel, timer expansion, blocker scenarios, matching Reader values, profile switching and sample passage. Checked the main panels at 392 × 816 and 320 × 700 browser pixels, at 100% and 150% root text size, with disclosures open. No horizontal overflow found in those checks. Local captures: `.cache/settings-study-light.png`, `.cache/settings-study-night.png`. These are browser examples only.

**Decision:** separate voice picker and shared Aa-first controls approved for 0.5.0. Verify actual Android renders in both themes, compact/spacious, narrow, landscape, enlarged fonts and TalkBack. Check 0/1/many voices, repeated locales, denied/withdrawn permission, stale discovery, timer and route loss, passage preservation and profile return. Device and live checks remain open.
