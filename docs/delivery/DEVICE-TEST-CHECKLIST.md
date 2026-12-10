# Android device acceptance

Use [Live phone test checklist](LIVE-PHONE-TEST-CHECKLIST.md) for the current run. Confirm device availability and a deadline with the owner. Do not clear application data, capture private pages or test site mutations without explicit approval.

## Device-only checks

| Area | Acceptance |
|---|---|
| Installation | Debug APK installs over the compatible prior package; app launches without losing the Library. Check actual version/signature if uncertain. |
| App frame | Verify native Browse, both Search entry points, Advanced, results and Reader navigation, theme, TalkBack and 200% text. Use STORY-SEARCH and LOCAL-READ in the [canonical reference](../design/UI-BASELINE.md) at 392 × 816 dp when practical. Account alone uses BROWSER-ENTRY. |
| Local Library | Reading position, bookmarks, lists, notes and preferences survive relaunch or upgrade. Offline checks use eligible real content if available; do not substitute fixtures during the live run. |
| Recoverability | Unavailable network, reload, interruption and fallback are distinct. Don't reset data or change settings without owner approval. |
| Release | Repeat required checks on the intended signed artifact. A debug pass does not validate release builds or recovery. |

Record device and live results separately in [Progress](PROGRESS.md). Check [local data recovery](LOCAL-DATA-RECOVERY.md) first if an update fails.
