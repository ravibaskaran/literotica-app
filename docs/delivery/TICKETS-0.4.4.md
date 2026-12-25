# Pending tickets after 0.4.4

Baseline: 0.4.4 host candidate (local source snapshot `4cea55fbfe1d91f24a745975afb43bd05a07894f`, docs `7e90ddd`, GitHub `main` synced as `1db5560e6bb20a241f9b2aafae6cd06d6cfb1b1d`). Tickets are ordered by dependency and value. Host work can proceed without the handset; blocked tickets stay explicit.

| Ticket | Priority | Status | Outcome / acceptance |
|---|---|---|---|
| T-01 Library shelf dedupe | P1 host | Done this pass | Continue reading and Reading queue remain the canonical Resume/Up next controls; the extra Reading shelves section shows only In progress, Saved not started and Completed from local metadata. No duplicated Resume/Up next shelves. |
| T-02 Dead production helper cleanup | P1 host ponytail | Done this pass | Remove unreferenced production helpers found by the full-tree scan: obsolete full-story fetch, dead AppState/Repo helpers, unused private composables and speculative profile setter. Compile and JVM tests confirm no caller loss. |
| T-03 Remove test-only AnnotationsPolicy module | P2 host ponytail | Done this pass | Owner approved deletion. Removed `core/AnnotationsPolicy.kt` and `AnnotationsPolicyTest.kt`; they had no production caller and JR-01/JR-02 remain wired through `Repo`/`AppState`/`ReaderExtrasUi`. |
| T-04 QA-04 coverage/evidence reconciliation | P2 host docs | Done this pass | Record 0.4.3 host totals and clarify that 0.4.3 host tests do not replace device/live acceptance or the 0.4.2 handset evidence. |
| T-05 DL-01 authoritative page positions | P0 blocked provider | Blocked | Keep multi-page downloads fail-closed until Literotica supplies authoritative returned-position evidence. Single-page flow remains eligible. |
| T-06 SI-08 runtime regression tests | P1 blocked dependency | Blocked: owner approval | Exercise AC-01..AC-03 through real AppState and rendered controls. Current repo has no Compose UI test/Robolectric dependency; adding one requires the zero-dependency exception. |
| T-07 0.4.4 device/live acceptance | P0 device | Blocked: Poco `KRTCNJXCR4JZ55OV` disconnected | Install the exact 0.4.4 signed APK with approval and run signed-in Activity/Lists, backup/restore picker, single-page offline, RD-01/RD-02, website Back, account negative paths and Reader timing. |
| T-08 OF-01 / OF-03 transfer and storage acceptance | P1 device | Blocked on T-07 | Verify visible download progress/pause/resume/cancel/retry, per-work bytes, completeness and refresh status on the device; host progress and storage rendering already exist. |
| T-09 QA-01 / UX accessibility acceptance | P2 device | Blocked on T-07 | Website action Back/browser-unavailable, shared-link entry, Back-stack privacy and large-text/TalkBack checks; rendered waivers stay recorded, not claimed. |
| T-10 AC-04 / NA-09 signed-in home acceptance | P1 device | Blocked on T-07 + owner credentials | Owner signs in on the phone and verifies native Activity, Lists, Favorites, Read Later, session-only copy, Sign out and cold-restart guest on the exact candidate. |

## Implementation plan

1. Apply T-01 (delete duplicate shelf presentation; one extra-shelves list).
2. Apply T-02 (delete unreferenced helpers; keep public contracts used by tests).
3. Run focused JVM tests, then the full offline Gradle chain if time permits; run Rust checks only if Rust files changed (none planned).
4. T-03 was owner-approved and removed; T-04 evidence is recorded in `PROGRESS.md` and `HANDOFF.md`; T-05/T-06 stay blocked on provider/dependency actions; T-07..T-10 stay device-open.
5. Do not change authentication, download integrity, backup permissions, signing, versions or prior signed APKs for this cleanup.
