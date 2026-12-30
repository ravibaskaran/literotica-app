# LitApp 0.5.0 | Settings and consistency stories

**Goal:** let readers change voice, speed, timer or page style without searching through technical settings. The owner approved the [interactive study](../design/mockups/settings-review.html) and version name **0.5.0** on 2026-12-30. Approval covers design, not release. See [backlog](BACKLOG.md) for status, [plan](IMPLEMENTATION-PLAN.md) for order and [baseline](../design/UI-BASELINE.md) for visual references.

**For every story:** stay in native Compose. Reuse existing state owners, theme tokens, persisted values and supported actions. No extra dependencies, schema changes, new providers or website actions. Record the relevant registry row, light/dark comparison and any gap. Only real Android observations count for visual or device criteria. Source paths below are relative to [the UI package](../../android/app/src/main/java/com/litapp/ui/).

## A. Shared controls

### UX-01 | Make the same control mean the same thing

As a reader I can tell what is selected, what I can change and what will perform an action.

- Reuse TagChip and FlowChip in DesignPrimitives.kt. One choice uses a radio group, independent options use toggles, commands use buttons, applied filters are removable and static labels are not interactive. Never imply popularity is selection. Do not change all call sites by flipping a global default.
- Selected choices have a check and contrasting fill. Unselected choices have an outline. Use 9 dp corners, wrap complete labels, use 8/12 dp compact/spacious gaps, and keep non-overlapping hit areas at least 48 × 48 dp even for 1×. Preserve keyboard focus and accessible labels without duplicate announcements.
- Share the sheet's labelled minus/plus row with disabled endpoints. Preserve exact numeric steps, units and nearest-step handling of older values. Test both limits, intermediate values, long labels and selected state without colour.

## B. Listening

### UX-02 | Adjust playback without scrolling past voices

As a listener I can see my current narration setup and change everyday controls immediately.

- UX-LISTEN: show one effective voice, provider and locality, Change voice and Sample, or the relevant blocker. At 392 × 816 dp and default type, speed and timer shortcuts are visible without scrolling regardless of installed voice count. No engine inventory on the main page.
- Preserve the five speeds, three pitches, Follow narration, Headphones only and all ten timer choices. Show Off, 15 min, 30 min and End of page first. More times exposes the rest. Keep a non-shortcut selection, remaining time and headphone uncertainty visible when relevant.
- Put pitch, voice access/privacy and setup below common controls. Changing settings never starts narration. Keep the NX-08 bottom player, named Stop and playback status intact. Verify an existing non-default setup survives reopen.

### UX-03 | Choose a voice deliberately

As a listener I can compare suitable voices without changing my current voice by accident.

- UX-VOICE: list only eligible installed local Google story voices for the current language. Identify region and distinguish same-locale voices consistently by stable identity, never list index, gender guesses or raw IDs as the headline. Show current separately from draft.
- A neutral Sample does not select, consent or narrate. Only Use voice applies a valid changed selection. Back/Cancel keeps the current choice. Revalidate eligibility and identity on apply, including after refresh or language change. Never relabel a stale result as current. Pause active narration on change and require Play to resume.
- Preserve per-language saved ordering, add, prefer, enable/disable, reorder, remove and reset under management. Keep sample-only entries separate and never eligible for story text. Test zero, one, many, duplicate locale, disabled, missing, stale selection, cancelled preview and persistence failure.

### UX-04 | Recover from blocked listening safely

As a reader I know what is blocking speech and can decline or withdraw permission.

- UX-LISTEN: show the current blocker and one useful next step before controls. Cover discovery, absent/not-default Google engine, missing data, unsupported language, permission denied, consent-save failure with Retry, notification/channel, route and playback faults. Do not show every troubleshooting paragraph when ready.
- Preserve explicit local consent, Not now, withdrawal, local-only preference and separate sample permissions. Check recipient, language, data and default engine before sending text. On revocation stop queued speech; on uncertainty do not speak. No network or external story narration, automatic substitution or autoplay. Cancel previews on exit.
- Exercise production eligibility, consent and playback state transitions with synthetic data. No private content, audio, identifiers or consent state in logs. Keep focus loss, interruptions and timer behaviour observable.

## C. Reader

### UX-05 | Keep Aa and full settings in sync

As a reader I see the same text, values and controls when moving from Aa to full settings.

- UX-AA and UX-FULL start with the same preview, Text size, Line spacing and Page theme. Use the real prose styling rules, including family, weight, alignment, spacing, margins and effective colours. Do not force italic. Use neutral text and two paragraphs when previewing paragraph spacing.
- Match app, Paper and Night use identical wording. Show Sepia in full settings and when active in Aa. Explain any overriding colour pair. Changes apply immediately; dismiss/Done keeps them. Do not change app theme, layout density or playback.
- Test sheet → full → Reader, Back, rotation and reopen at the same passage, including a mid-paragraph offset. Preserve existing anchor ownership and recovery. Check preview fidelity against real prose, not only against the HTML.

### UX-06 | Find advanced reading controls without sideways scrolling

As a reader I can tune typography and switch profiles without losing options or context.

- UX-FULL: replace all seven scrolling pill groups in ReaderSettingsScreen.kt with wrapping choices. Label Typeface, Weight and Alignment. Group spacing and margins, page colours, reading mode and reading profile below them. Show meaningful summaries while collapsed.
- Preserve all existing values, including word/character spacing, side margins, paragraph spacing, custom contrast-safe pairs and Scroll/Pages. Use theme clears the override. Keep Day and Night profiles independent. Reset this profile is a button, not a radio item, and affects only that profile.
- Verify switching profiles, resetting one, recreating the screen, large text and reaching Listening settings and returning. No dropped values, profile leakage, clipped actions or horizontal choice scrolling.

## D. App-wide consistency

### UX-07 | Choose app appearance predictably

As a reader I can distinguish the app theme from page settings.

- LOCAL-LIBRARY 27: use single-choice checked chiclets for System, Light and Dark. Keep the Compact/Spacious illustrations and add a matching selected cue. One accessible target per option. Verify persistence and no Reader preference changes.

### UX-08 | Recognise filters across discovery and member lists

As a reader I recognise Filters and know whether I am opening a picker, choosing one value or removing a constraint.

- Reading Desk Browse/Search/member and STORY-SEARCH: match the Filters label, icon and touch target. Align wrapping and gaps in advanced choices and member sort. Preserve Saved, Time limit +, applied filter removal, duration presets inside Filters, draft Apply, Reset retaining keywords, Back discard and list position.
- AuthorsHubScreen.kt and ContestsScreen.kt: the category opener is a button; mutually exclusive author/category filters are radio choices. Keep long lists as rows. Preserve neutral tags, navigation, per-story information and existing language and paging behaviour. Record gaps for secondary routes without approved pairs.

### UX-09 | Distinguish download commands from toggles

As a reader, including when using TalkBack, I can tell a download action from an on/off preference.

- LOCAL-LIBRARY: in Screens.kt make Pause, Resume, Cancel, Retry and Verify explicit buttons, not unchecked boxes. Preserve Wi-Fi only as an independent toggle. Check every transfer state, labels and action dispatch with synthetic states. No transfer policy changes, real downloads or challenge automation.

### UX-10 | Give empty screens a useful next step

As a reader I can distinguish no history, an empty list, a filter with no matches and unavailable data.

- Reading Desk Library/member, LOCAL-LIBRARY and NATIVE-GUEST: give empty device lists and history consistent headings, a short explanation and a safe next step where useful. Do not call filtered or failed results empty. Keep local and website lists distinct.
- Trace the startup failure branch in Screens.kt and AppState.load. Only change recovery routing if a focused regression proves a wrong state. Otherwise record findings. Check Account, Reader tools, details, recovery and navigation for regressions; do not replace destinations, tabs, confirmations or browser boundaries with choice chips.

## E. Verification and delivery

### UX-11 | Prove the integrated source

As a maintainer I can reproduce the checks and see what still needs a phone.

- Independently review integrated changes against UX-01 through UX-10. Run focused regressions, then the host checks in the plan. Fix material regressions and rerun affected checks. Record source identity, commands, observed counts, lint delta and unresolved issues. Do not add dependencies or substitute source-string checks for behaviour.
- Prepare a route-by-route checklist: all four UX rows, appearance, discovery, member sorting, downloads and empty states. Include selected/disabled, long labels, missing permissions, same-locale voices, large type, Back and screen-reader behaviour. Keep unobserved device items open.

### UX-12 | Validate the exact 0.5.0 candidate

As the owner I can decide whether the candidate is ready using evidence for that build only.

- Follow the approval gates in the plan. Verify unused version, source freeze, native and APK identity, signing evidence and installed digest. Record the actual version name/code and artifact-specific findings separately from 0.4.23.
- With permission, compare real Android light/dark at 392 × 816 dp, narrow, landscape, larger text, both densities and TalkBack. Verify explicit local playback, sample isolation, stop/revocation, timer/route behaviour and Reader continuity. No private captures. Report host, device and live results separately. Missing prerequisites stay open or blocked. Owner decides release.
