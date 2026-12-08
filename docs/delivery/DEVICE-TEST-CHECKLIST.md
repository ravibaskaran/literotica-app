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
- Local storage in SQLite through the Rust core: reading position, bookmarks, saved works and history.
- System, Light and Dark appearance, applied before the first frame.
- No network permission, no account, no browser handoff, no search, no audio, no illustrations.
- `targetSdk` is 36 and `compileSdk` is 37.2, because the Compose libraries require compiling against API 37.1 or later.

## Checks

Mark each item with the observed result and the evidence path. A capture is `adb exec-out screencap -p > <file>.png`.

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
