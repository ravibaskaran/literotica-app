# SET67 | One place for catalogue, reading and listening defaults

Written against: `de656b0eb83935469f64041fb36b9a4e27acbdb3` (0.6.6/41). Target 0.6.7/42, planned, not implemented. Kotlin paths below are relative to `android/app/src/main/java/com/litapp/`.

## Evidence chain

`ui/Screens.kt` routes the gear to Appearance and explains “Reader typography: Reader → Aa.” `ui/LanguageSheet.kt` selects catalogue language. `ui/AppState.kt` sends ReaderSettings Back to Reader, while listening already has an origin. Opening the existing reader settings from a new standalone destination without fixing Back would send a user to a nonexistent reading context. The language row also constrains both names to one line beside a trailing Selected marker. Truncation at a particular size still needs visual verification.

## Design decision

Route the shared gear to **Settings**, available from primary screens including guest mode, without adding a bottom tab. Use current-value summaries, not a second editor. Keep the Browse language shortcut, Reader Aa, Listen and privacy links. No forced change to today’s saved preferences.

| Row | Example summary, never hardcode | Owner / behavior |
|---|---|---|
| Catalogue language | English | Existing LanguageSheet; explicitly covers categories, tags, search and feeds. Not app translations, reading font or device speech language. |
| Reading defaults | Day · Serif · 24 sp | ReaderSettingsScreen and preview; show active day/night profile, existing typography, spacing, margins, theme and reading mode. |
| Listening defaults | Local voice · 1× or Choose a voice | ListenSettingsScreen, voice choice by language, rate, pitch, follow and existing safety controls; distinguish unavailable voices. |
| Appearance | System · Compact | Existing appearance screen; replace the Reader-only hint with a working link or omit it. |
| Downloads and Privacy | Existing destination labels | Link only to existing owned destinations, including saved-login controls and LitXDB withdrawal where available. No duplicate switches. |

## Reuse and changes

- Add a Settings route using SubScreenBar, AppType, LocalDensityTokens and standard list rows/chicklets. Track Settings origin and child origin explicitly. System Back and toolbar Back agree: child → Settings → original tab, with position and draft intact. Reader → Aa → full settings still returns to the same passage. Check navigation rail and uninitialized reader/listener states.
- Reuse ThemeStore, ReaderSettingsStore and ListenPreferencesStore and the current AppState setters. No mirrored preference keys or persistence migration. Use store-backed summaries that refresh on return. Opening settings never starts playback/discovery beyond existing explicit flows, asks for notification permission, changes consent, submits a search or sends story text. Defaults must be editable without an active book or player.
- Preserve per-language voice choices and day/night reader profiles. Language changes invalidate only incompatible catalogue/search data through the current handler. Show a named reason when the current language precludes LitXDB. Do not silently send the old query. Avoid confusing per-session sleep timers with permanent defaults.
- For long native or English language names allow wrapping and relocate the selection indicator when needed. Expose one selected state, not two focus stops. Preserve Compact/Spacious density; keep Reader font size independent.

## Scope and validation

Follow LOCAL-LIBRARY 17–22, 27–28 and the settings-review study UX-FULL, UX-AA, UX-LISTEN, UX-VOICE in both themes. The hub is a new composition, not an approved new baseline. Test guest and signed-in access, first run with no story, no voice, permission denied, long languages, narrow widths and 150% text. Change defaults, navigate Back, reopen, rotate and restart; compare hub, in-context editors and new stories. Assert no side effects from opening the directory.

Run `./gradlew.bat :app:testDebugUnitTest --offline --max-workers=1` from the project root with `tools/build_env.ps1` dot-sourced. Require passing relevant tests, then follow the [release plan](../docs/delivery/UX-0.6.7.md) for exact-build checks. Compare the named [baseline](../docs/design/UI-BASELINE.md) pairs at 392 × 816 dp, light/dark and 150% font. Missing views stay unverified.
