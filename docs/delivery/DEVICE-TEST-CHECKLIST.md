# Android device acceptance

This checklist covers the app and device. Use [live checks](LIVE-PHONE-TEST-CHECKLIST.md) separately for source and member behavior. Get owner approval and a phone before starting. Do not uninstall, clear data, change settings, or capture private content without approval.

For P5-00 and P5-06 also run the [Phase 5 matrix and timing protocol](PHASE-5-ACCEPTANCE.md). Capture the pre-change baseline first. Recheck transfer interruption and recovery, filtered search, incoming share navigation, cross-page anchors and queue order on the final candidate.

| Area | Acceptance on the intended signed candidate |
|---|---|
| Install and upgrade (RR-13) | Install in place over a compatible signer. Verify package/version and preserved Library, history, lists, bookmarks/notes and preferences. |
| Navigation and visuals (RR-03–05, RR-13) | Browse, both Search entries, advanced filters and results, Reader, details/discovery, Library, Account and backup. Compare approved light/dark pairs at 392 × 816 dp where practical, large text (including 200%) and TalkBack. Preserve Reader/Back state. |
| Resume (RR-01) | Scroll without bookmarking, background/restart and restore the same passage. Change font, rotate, open explicit Contents/Bookmark targets, and cover a long work. |
| Downloads (RR-02, RR-12) | Verify complete copy, retained last-good copy, force-stop/reopen offline and explicit removal. Distinguish fixture results from live acquisition and restore any network setting the owner allowed changing. |
| Backup (RR-06, RR-13) | Export, preview and restore a synthetic dataset; notes, anchor offsets and local relations round-trip. Cancel, bad version, interruption or corruption leave current storage intact. Verify signed upgrade/recovery and document exclusions. |
| Browser boundary (RR-11, RR-13) | Only explicit approved routes open the browser. Missing browser, cancel and Android Back remain honest; Back alone does not verify identity. |

Record build identity, reference pairs, observed results and remaining checks in [Progress](PROGRESS.md). If an update fails, follow [local data recovery](LOCAL-DATA-RECOVERY.md). Debug acceptance cannot validate signing or release recovery.
