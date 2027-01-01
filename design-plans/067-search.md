# LX67 | Search LitXDB with one explicit action

Written against: `de656b0eb83935469f64041fb36b9a4e27acbdb3` (0.6.6/41). Target 0.6.7/42, planned, not implemented. Kotlin paths below are relative to `android/app/src/main/java/com/litapp/`.

## Evidence chain

Search, FOCUS-SEARCH 05–07. The current checkbox and separate confirmation in `ui/LitxdbUi.kt:LitxdbTermsDialog` lead to `ui/AppState.kt:confirmLitxdbTerms`, which saves and dismisses. Provider selection and submission are separate. This was deliberate in LX-01/02, not a network bug. A switch can restore an older per-engine snapshot. The owner now wants the **visible** query sent once without typing it again. No change to what the service accepts or to the local-only age gate.

## Design decision

A single affirmative button replaces checkbox plus confirm. Cancel, Back and outside dismiss remain safe. When a nonblank draft is visible, the LitXDB selector must disclose its effect before the tap (e.g. adjacent “Switching to LitXDB sends this search”). No extra tap when already confirmed.

| Entry | User sees / does | Outcome |
|---|---|---|
| Search, first selection, query present | “Use LitXDB?” / “Your 18+ confirmation stays on this device. LitXDB will receive your current search and applicable filters.” / **I’m 18+ · Search LitXDB** or Cancel | Save local choice; only on success activate and submit once. |
| Search, first selection, blank | “Your confirmation stays on this device. Only searches you submit go to LitXDB.” / **I’m 18+ · Use LitXDB** | Activate only; focus field. No old draft or filter-only search. |
| Privacy or settings confirmation | **I’m 18 or older** or Cancel, same local disclosure | Record only. No switch or query. |
| Subsequent explicit switch into LitXDB | Show destination and what will be sent | One valid nonblank search, otherwise switch without sending. Already active is a no-op. |
| Return to Literotica | Select Literotica | Restore its own results, filters, position. Never broadcast to both. |

## Reuse and changes

1. Keep the dialog, standard AppButton, `litxdb/LitXdbAgeHandoff.kt`, provider sessions, validated options and bounded search owner. Update the notice text/version and migrate by re-consent on the **next explicit use** when scope changes. No prompt or request on launch. Preserve withdrawal and scope isolation. No age, DOB, receipt, login or cookie on the wire.
2. In AppState model one ephemeral user intent: origin, destination, current typed text, scope and draft generation, captured **before** switchSearchEngineState applies its snapshot. Revalidate at confirmation, drop stale intents on edit, dismissal, navigation, account/language change, withdrawal or process recreation. Do not persist pending intent. Do not replay from composition, preferences, a preset, restoration or a retry of an unrelated dialog.
3. Use only the visible keywords and compatible, visibly disclosed LitXDB filters. Never copy private or hidden provider state. If retained filters would be invisible, start with visible keywords and default options. Validate limits and provider availability before dispatch. Preserve source results on cancellation. If save/activation fails, give an actionable retry, no silent fallback or request. Consume once, guard fast taps and fence late responses by provider/generation.
4. Use the same submit path as Search/IME, not a second network client. Replace “Only your typed keywords were copied” when a search ran. New typing is local; Search or keyboard submits. No speculative suggestions, dummy probes or extra category calls. Keep explicit lookups, filter Apply, pagination and retry gestures separate.

## Scope and validation

Use synthetic counting transports and fake stores. Assert exact endpoint and payload, not just UI flags: one POST for a real switch or confirmation with a valid draft, one on the next explicit submit, zero for every passive or blocked case above. Include pre-existing destination query, whitespace, double tap, rotation, invalid policy, unsupported language, consent write failure, failure then retry, rapid A/B/A and withdrawal during flight. Verify existing official-only searches and presets unchanged. Compare Reading Desk compact Search Day/Night and STORY-SEARCH light/dark advanced controls. Update the old no-send-on-switch tests **only** for this deliberate exception.

Run `./gradlew.bat :app:testDebugUnitTest --offline --max-workers=1` from the project root with `tools/build_env.ps1` dot-sourced. Require passing relevant tests, then follow the [release plan](../docs/delivery/UX-0.6.7.md) for exact-build checks. Compare the named [baseline](../docs/design/UI-BASELINE.md) pairs at 392 × 816 dp, light/dark and 150% font. Missing views stay unverified.
