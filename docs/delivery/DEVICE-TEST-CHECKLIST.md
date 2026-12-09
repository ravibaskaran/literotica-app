# First device-test checklist

Written 8 December 2026 for the first arm64 debug APK. Nothing in this list has been run yet: the phone was deliberately not used in this phase. Every item below is a check for the owner to run, with the command and the expected result.

## Before you start

1. Enable developer options and USB debugging on the Poco X6 Pro, and accept the RSA prompt when the phone asks.
2. Connect the phone by USB.
3. Confirm the bridge:

```powershell
$env:ANDROID_HOME = "C:\Users\Ravi Baskaran\AppData\Local\Android\Sdk"
& "$env:ANDROID_HOME\platform-tools\adb.exe" devices
```

Expected: one line ending in `device`. If it says `unauthorized`, accept the prompt on the phone.

4. Install the APK. The APK in `android\app\build\outputs\apk\debug\` was built in this phase; if you rebuild, run the native step first:

```powershell
cd E:\tmp\literotica-app
powershell -NoProfile -ExecutionPolicy Bypass -File tools\build_native.ps1
.\gradlew.bat assembleDebug
& "$env:ANDROID_HOME\platform-tools\adb.exe" install -r "android\app\build\outputs\apk\debug\app-debug.apk"
```

Expected: `Success`.

5. Optional, for captures that match the baseline: set the display to the baseline size.

```powershell
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
& $adb shell wm size 784x1632
& $adb shell wm density 320
```

To restore afterwards: `adb shell wm size reset` and `adb shell wm density reset`.

## What this build contains

- Six seeded works with their handoff cover keys. Only The Last Light has bundled text: four chapters, 57 paragraphs, about 29,000 characters of original demo prose.
- Local storage in SQLite through the Rust core: reading position, bookmarks with notes, saved works and history, with chapter and percentage derived from the stored position.
- Explore with a continue-reading card, Story details, the reader with chapter kicker, progress line and reading-appearance controls, Contents with Chapters and Bookmarks, Find in story with next-match, Library shelves, Reading history with day groups and a local search, Privacy and storage, the "Save this work" screen, app appearance and reader appearance.
- System, Light and Dark appearance applied before the first frame, plus "Use app theme", Paper, Sepia and Night reader palettes. The three named palettes are derived, not from the baseline, and need owner sign-off.
- No network permission, no account, no browser handoff, no catalogue search, no audio, no illustrations.

## Known deviations from the baseline renders

- The overflow menu at the right of every sub-screen is omitted, because this build has no overflow actions and a dead control is worse than a missing one.
- Icons come from the Compose core icon set, so a few glyphs differ from the baseline: a settings cog stands in for the sun, a home icon for the compass, a star for the open book and a down chevron for the download arrow.
- Story details has no synopsis, rating, series row, download row, reader feedback row or share row, because none of that data exists for the seeded works and the site-facing rows need a real site identity.
- Reader appearance shows minus and plus steppers instead of disclosure rows, and its preview block uses the reader palette's own surface.
- Downloads says there is no download queue and Offline library says the build reads from the device only, because the app has no network permission and cannot observe connectivity.
- Pause history, the clear-everything control and site lists are not in this build.
- `targetSdk` is 36 and `compileSdk` is 37.2, because the Compose libraries require compiling against API 37.1 or later.

## Checks

Mark each item with the observed result and the evidence path. A capture is `adb exec-out screencap -p > <file>.png`.

### Results of the 9 December 2026 run

The run used `tools/device_capture.ps1` and `tools/device_checks.ps1` on a Poco X6 Pro (Android 16, arm64-v8a). Captures are in `C:\Users\Ravi Baskaran\AppData\Local\Temp\opencode\captures` and `...\checks`.

| Result | Evidence |
|---|---|
| Compared with the baseline by eye, light and dark | Explore, Story details, Reader, Library, Reading lists |
| Compared with the baseline by eye, light only | Contents, Bookmarks, Find in story, Reading appearance, Offline library, Privacy and storage |
| Captured but not compared yet | History, Downloads, App appearance, Save this work, the illustrated details route, and the dark captures of the six light-only routes |
| Restore passed | The marked paragraph and character return after `am force-stop` and relaunch, and again at a 200 percent font scale |
| Large text passed | Six routes captured at 200 percent with no clipping and no lost action; the bottom bar labels stay on one line |
| Accessibility dump passed | No clickable node under 48 dp on Explore, Reader or Contents; one merged description per chapter row; named controls on the reader bar |
| Could not run | Rotation (the display stayed at ROTATION_0); airplane mode (wireless adb would drop, and the app requests no INTERNET permission anyway); TalkBack (only the accessibility tree was dumped); the release build's screen (the display was locked) |
| Defects found and fixed | The reader mark reflowed the paragraph; Contents marked later chapters finished; bar labels broke mid-word at 200 percent; the reading appearance control had no accessible name; the jacket drew a keyline the baseline does not have |

| # | Check | How | Expected |
|---|---|---|---|
| 1 | The app launches offline | Launch from the launcher | Explore shows six works, each with a typeset jacket, no crash |
| 2 | The seeded text reads | Open The Last Light, then Read | Four chapters and the full text scroll; the progress line is absent in this build |
| 3 | A position can be chosen | Tap inside a paragraph | A marker appears at the tapped character and the paragraph is highlighted |
| 4 | A bookmark saves the position | Tap Bookmark | The message reads "Saved paragraph N, offset M" |
| 5 | The position survives process death | `adb shell am force-stop com.litapp`, then relaunch, then Continue reading, then Resume | The same paragraph and the same character are marked, and the message reads "Resumed at your saved position" |
| 6 | The position survives rotation | Rotate the phone, then Resume | The same paragraph and character are marked |
| 7 | The library works offline | `adb shell cmd connectivity airplane-mode enable`, relaunch, open Library | Saved works, Downloads and Reading history show; the work still opens |
| 8 | The jacket is stable | Compare the jacket for The Last Light in Explore, details and Library | Same paper colour and same motif everywhere |
| 9 | Both themes apply | Appearance, then Dark, then Light, then System | Every screen changes; no screen keeps the old palette |
| 10 | No flash on cold start | Force-stop, then relaunch with Dark selected | The first frame is already dark |
| 11 | Saving is local only | Details, Save on device, then Library | Saved works shows one entry; no network permission exists, so no site write is possible |
| 12 | A Unicode paragraph restores | Bookmark a character inside the paragraph that contains an emoji or a non-ASCII name, force-stop, resume | The marker is at the same character, not one character off |
| 13 | The app requests no runtime permission | `aapt2 dump permissions app-debug.apk` | Only the AndroidX-generated `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` appears; there is no INTERNET, no storage and no location permission |
| 14 | Contents lists chapters with progress | Open The Last Light, then Contents | Four chapters with numbers, titles and Finished, Current chapter with a percentage, or Unread; the current chapter matches the restored position |
| 15 | A chapter opens at its first paragraph | Tap chapter 03 | The reader opens at chapter 3's first paragraph and marks it |
| 16 | A bookmark appears in Contents | Bookmark a paragraph, then Contents, then Bookmarks | The card shows the passage, the note and the chapter; tapping it returns to the same paragraph and character |
| 17 | A bookmark note can be edited and cleared | Edit the note, save, then clear it | The note updates, and clearing leaves no empty note line |
| 18 | A bookmark delete asks first | Delete a bookmark | A confirmation names what is removed; cancelling keeps the bookmark |
| 19 | Find in story searches the saved text | Find, type "lighthouse" | Results show the passage with the word emphasised; tapping one opens that paragraph |
| 20 | Find shows an empty state | Find, type "zzzznotpresent" | An explicit no-results state, not a blank screen |
| 21 | Reader appearance changes reflow and keep the position | Reader, the appearance icon, change the palette and the text size | The paragraph colours and size change, and the reader stays on the marked paragraph |
| 22 | History lists what was opened and clears safely | Library, Reading history, then History settings | The confirmation says history only is removed; after confirming the list is empty and saved works and bookmarks remain |
| 23 | History groups by day and searches | Reading history, then type in "Search history" | Rows are grouped under Today, Yesterday or Earlier, and the list filters as you type |
| 24 | Privacy and storage reports real numbers | Library, Privacy and storage | Counts and a size appear, and the copy says no credentials or cookies are stored |
| 25 | The save screen names the destination | Story details, Save this work | The device row says it is private and available offline; the public side shows the notice and an explanation, not an enabled action |
| 26 | A chapter opens at its first paragraph from the reader | Reader, the contents icon, then chapter 03 | The reader opens at chapter 3's first paragraph, and the progress line reads "Chapter 3 of 4" |
| 27 | The reader shows its chapter and progress | Open The Last Light and read | A kicker names the work and chapter, the chapter title is above the text, and the footer shows "Chapter N of 4 · P% · M min left" |
| 28 | A local list can be created, filled and reordered | Library, Reading lists, Create local list, then add a work | The list appears with "1 work"; moving it up or down reorders the rows; the work itself is untouched |
| 29 | A duplicate add is refused | Reading lists, add the same work twice | "Already in this list" appears and the count does not change |
| 30 | Deleting a list keeps the works | Reading lists, delete a list after the confirmation | The list is gone, the confirmation said what was kept, and the works are still in Explore |
| 31 | Downloads shows only stored text | Library, Downloads | The callout says there is no download queue, nothing is "in progress", and every row opens the reader |
| 32 | Offline search stays on the device | Library, Offline library, search "lamp" | Hits show the work title and a snippet; tapping one opens that paragraph; the chips filter the list |
| 33 | The illustrated fallback keeps its frame | Explore, A Map of Quiet Places | The callout says the artwork is unavailable, the jacket fills the frame, and Image preferences toggles between "Images on" and "Images off" |

## What is deliberately not covered yet

- The real site, any account screen, the browser handoff and the challenge states: all M2 work, and all of it needs a live decision.
- Search, categories, tags, series, author, awards and feedback: M4 work.
- Reader typography controls and the Paper, Sepia and Night palettes: E1-S12.
- Audio, illustrated attachments and poetry: M6 work.
- Performance measurement and the Baseline Profile: M6 work.
- The minified release build: built but not installed or measured in this phase.
- 16 KiB page behaviour: no 16 KiB device exists; only host-side ELF alignment was checked.

## If something fails

Record the exact step, the observed result, a capture and the logcat tail:

```powershell
& $adb logcat -d -t 400 > "C:\Users\Ravi Baskaran\AppData\Local\Temp\opencode\litapp-logcat.txt"
```

Then add it to `docs/delivery/PROGRESS.md` under the failing story ID. Do not change the baseline renders to match the app; the app is what changes.
