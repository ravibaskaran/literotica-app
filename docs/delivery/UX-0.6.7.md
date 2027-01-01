# LitApp 0.6.7 (42) | Find, inspect and resume a story

Planning baseline: 0.6.6 (41), main `de656b0`. The five stories are implemented in the 0.6.7 host candidate; this remains a feature brief, not build or device evidence. The owner selected a small follow-up, not a navigation rewrite or a new visual baseline. [Backlog](BACKLOG.md) tracks status. [OpenCode task](OPENCODE-0.6.7.md) owns execution and handoff.

## Decisions and stories

| ID | As a reader, I want to… | Done when |
|---|---|---|
| [LX67](../../design-plans/067-search.md) | Switch to LitXDB without retyping a search | A one-time local 18+ action activates the provider and submits the current nonblank query once. Subsequent explicit switches **into LitXDB** do the same. New text waits for Search. |
| [TAG67](../../design-plans/067-tags.md) | Judge relevance before opening a story | Eligible story info panels and Reader Info preview up to three real same-work tags, with +N for more, without extra fetches. |
| [RD67](../../design-plans/067-reader.md) | Inspect details without leaving my place | Tags, Story details and Chapters expand independently inside both Reader modes; all start collapsed. Anchor, Find, narration and progress remain correct. |
| [AUTH67](../../design-plans/067-account.md) | Stay signed in as long as the server permits | Valid saved sessions survive restarts after verification. Temporary failures keep a Retry path. True expiry offers user-confirmed password-manager sign-in with a manual fallback. |
| [SET67](../../design-plans/067-settings.md) | Configure defaults before I open a story | A single gear reaches catalogue language, Reading defaults, Listening defaults, Appearance and existing privacy/download controls. Shortcuts and stored choices stay in sync. |

The three-tag limit, order fallback and hub layout are proposed implementation defaults, not claims of existing service ranking or an approved visual redesign. No changes to the launcher, site-write boundary, encrypted backup rules or content rights.

## Design language

- **Audited surface:** native discovery → story selection → reading and return, including account recovery and defaults. Reviewed source paths for Browse, search, library, history, downloads, local lists, member collections, reader, voice, language and appearance. Not a new device or pixel audit.
- **Design sources:** [UI baseline](../design/UI-BASELINE.md), [UI goals](../design/UI-GOALS.md), [account boundaries](../design/ACCOUNT-COVERAGE.md) and the applicable paired references in each plan. Preserve the warm reading palette, type hierarchy, compact rows and selected chicklets. Use the actual registry for route conflicts. Do not promote a new reference without owner review.
- **Owners:** AppState owns requests, passage anchors, profile writers and navigation; Compose renders state. Reuse StoryInfoPanel, ReaderQuickSheet, TagChip, AppType, LocalDensityTokens, current stepper and settings components. Avoid duplicating state across routes.
- **Exceptions:** catalogue language is not display language or speech locale. Reader colors/metrics remain independent. Recovery references apply only to app-owned copy. Offline rows need not have server metadata.

## Findings beyond the five requests

| # | Problem | Evidence | Proposed change | Scope | Confidence |
|---|---|---|---|---|---|
| 1 | Changing language can unexpectedly interrupt narration. | Screens.kt closes the sheet and calls AppState.chooseLanguage directly. That handler calls stopListeningForContentChange and resets result state. LanguageSheet describes catalogue coverage but not the interruption. | If active or paused narration would be stopped, explain the consequence first and offer Cancel / Change language. Preserve the existing safety stop on acceptance. | SET67, including the current shortcut | High, code path |
| 2 | Reader settings Back assumes a reader exists. | AppState routes ReaderSettings directly to Reader, unlike the origin-aware ListeningSettings. A new hub entry would return to the wrong route. | Pass origin through both Back paths. | SET67, required integration fix | High, conditional on new route |
| 3 | Selection reduces room for long language names. | LanguageSheet gives native and English names one line each beside a nonwrapping Selected row. | Reflow the marker on constrained widths, preserving one selected semantic node. | SET67, reproduce with long labels before modifying | Medium, layout risk rather than measured clipping |

**Improve first:** avoid losing active narration on an accidental language change. Cancel must leave language, results, voice and current location untouched. Selecting the same language is a no-op. Only the affected path needs a warning.

## Implementation order and gates

1. Establish the current source and verify the previous APK and test counts as history, not current passes. Write red tests for one-shot selection, disclosure state, expiry disposition and origin-aware Back. Separate acceptance of the local notice from provider activation and request execution.
2. Parallel work: LX67, TAG67, AUTH67 and SET67 policies/components can proceed independently. RD67 consumes TAG67’s shared data mapping. One integrator owns AppState.kt, Screens.kt, common primitives and the final route wiring. Do not fork duplicate state machines or have concurrent writers in those files.
3. Integrate tags before inline reader content. Test status announcements, 48 dp touch targets, focus order, keyboard submission, dark and light, narrow widths and 150% font. Verify no hidden metadata or controls enter spoken story text. Use synthetic fixtures, not account records. Follow each plan's negative cases.
4. Run host, packaging and signer checks in [Toolchain](TOOLCHAIN.md) and [OpenCode task](OPENCODE-0.6.7.md). Prefer verified in-place installation on the connected approved phone only. Keep source tests, installed-device, live-site and visual evidence separate. Never label deferred checks as passed.

### Focused device pass, aim for five minutes

| Time | Check | Evidence |
|---|---|---|
| 0–1 min | Check original identity, upgrade in place, verify installed digest/code/name and firstInstallTime. | Same signer and retained install. No destructive reset. |
| 1–2 min | With approved neutral query, explicitly select LitXDB. Owner alone affirms if prompted. Return to official provider. | Current query used, correct engine/results or classified failure. Prove exact request counts on host, not from a spinner. |
| 2–3 min | Open info from a tagged row and Reader, expand all three sections, collapse and jump to a chapter. | Same tags where available, correct destination, no lost place. |
| 3–4 min | Open Settings, check current values and Back from Reader/Listen. Try a long language row, large type and dark if permitted. | Summaries match owners. Restore approved temporary changes, leave untested cases open. |
| 4–5 min | Check signed-in state, owner-assisted autofill if already at sign-in and available; cold restore if approved. | No forced logout or expiry. Record actual state only. |

Prior testing is not an implementation dependency. A missing phone, no suitable story, an existing age confirmation or an unavailable password manager means that specific check is open, not permission to change user data. Retain release gates in [Readiness](READINESS.md); syncing source is not distribution.

## Research applied

- [ibelick improve-ui](https://www.ui-skills.com/skills/ibelick/improve-ui) and [plan template](https://github.com/ibelick/skills/blob/main/skills/improve-ui/references/plan-template.md): evidence-led review, no invented visual defects, one design plan per requested outcome.
- [Android UI engineering](https://github.com/GuillemRoca/agent-skills-android/blob/main/skills/android-ui-engineering/SKILL.md): hoisted state, stable identities and adaptive composition, without introducing a second navigation stack.
- [Android accessibility](https://github.com/GuillemRoca/agent-skills-android/blob/main/skills/android-accessibility/SKILL.md): focus, labels, state semantics, touch sizes and text scaling. These are review references, not installed dependencies.
- [Session and sign-in research](../../design-plans/067-account.md): Android and IETF source links, supported limits, and evidence needed before considering renewal.
