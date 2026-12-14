# Implementation readiness

**Launch V1 is not release-ready.** The USB-connected Android 16 handset (`KRTCNJXCR4JZ55OV`) verified post-fix Find-in-story jump, official `/my/` Chrome handoff and immediate Back return, `392 x 816 dp` light/dark Reader/Find/200%/landscape captures, and TalkBack labels on debug APK `6EB02D2A8DA0C46255B0B10232F5EF1622BE15B490BD0EF59BFC56610D26CF1E` (`c044c85`), alongside earlier local list persistence and metadata-only SAF backup/restore. See [Progress](PROGRESS.md) for observed evidence and hashes.

| Area | Verified | Still open |
|---|---|---|
| Host and unsigned packaging | Rust formatting and 52 workspace tests; 26 Android unit tests; debug lint/build and unsigned release vital lint/build (`1CB65214ABEC2C7A989A6A6C11FFE1A6451438091599F2437F0F9877E78FF0FB`). arm64 JNI present. | Signed packaging, update and recovery (`RR-13`). |
| Local behavior (RR-01, RR-06) | Automatic resume, local list force-stop persistence, metadata-only SAF export/restore, and post-fix Reader `Find in story` jump to selected later hit (`Paragraph 27`, `0%` -> `7%`, `5/5` visible tokens matched). | Real downloaded-copy SAF backup/restore and signed-channel recovery. |
| Live public and offline acquisition (RR-02/03/04/05/07/09/10/12) | Public Browse, Category feed, and Reader live checks; bounded `Afternoon Frolic` + `Author: curious1723` query confirmed live `No matching stories` empty state on `api/3/search/stories`. | Owner-nominated substitute downloadable work to verify eligible save, force-stop offline Library/FTS reopen, and removal preserving history/bookmark/list metadata. |
| Browser and member scope (RR-08/11) | Explicit Account button opened `https://www.literotica.com/my/` in Chrome and Back returned immediately to signed-out native `Account`. | Owner completes live Member Sign-In and **Verify in app** if a Cloudflare challenge triggers, plus read-only Activity/Lists checks with authorized scope. |
| Visuals and accessibility (RR-13) | Post-fix `392 x 816 dp` light/dark Reader, Find, menu, `200%` font reflow, true `1632x784` landscape Reader, and TalkBack semantic `content-desc` verification; phone display/rotation/a11y/network settings restored. | Signed release visual/install sanity pass after keystore signing. |

**Owner-only before release:** provide a substitute downloadable work visible to live search/discovery for `RR-02`/`RR-12` E2E; complete manual member sign-in and Cloudflare verification without sharing credentials; create and securely configure `litapp-release.jks` and gitignored `android/keystore.properties`; approve signing and distribution separately. Never commit credentials, keystores, or private evidence.

Use [Device acceptance](DEVICE-TEST-CHECKLIST.md), [Live phone checks](LIVE-PHONE-TEST-CHECKLIST.md) and [Release readiness](RELEASE-READINESS.md) before claiming Launch V1 ready.
