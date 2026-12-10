# Implementation plan

Ship a WebView-free Android reader. Browse starts at Categories, story rows open the native Reader, Search stays in the app, and Library opens on Downloads. This build uses bundled samples. Only Account and verified challenge recovery may explicitly open the phone browser.

| Step | Scope and exit gate |
|---|---|
| E8-S01–S05 | Fixture guest navigation, Downloads-first Library, and explicit Account handoff and return are implemented and handset-tested. Finish accessibility and read-only signed-in browser/session checks. |
| E8-S06/S07 | Native live categories, feeds, Search and Reader require a permitted source. Verify catalogue, full story, filters, sorting and pagination independently. Distinguish denied, challenged, offline and unavailable responses; offer manual Retry. |
| E8-S10/S11 | Shared native Story Search passed fixture and handset checks. The live browser form inventory is recorded. Verify behavior against a permitted source before enabling live Search. Use the [Story Search design](../design/NATIVE-STORY-SEARCH.md) and STORY-SEARCH visual pair. |
| E8-S08/S09 | Defer audio and poetry from release views, including category/search/player entries. Keep existing assets and stored data intact. Restore media only after a later, separate scope decision. |
| E9-S01/S02 | Verify authorization, verified Android return and scoped identity against an actual supported integration. Review exact rule changes before implementation. Keep browser-owned sign-in and no native member state until this gate opens. |
| E9-S03/S04 | Build read-only Activity and Reading Lists. Verify real list index, entries, pagination, account isolation and story-to-Reader navigation before enabling. |
| E9-S05 | Verify and separately approve list writes. Add destination picker and show success only after server confirmation. Verify cancel, duplicate, access denied, conflict and uncertain outcome. |
| E9-S06–S09 | Extend verified reads to adjacent member workflows, then approve writes individually. Creator tools, submissions, comments and profile edits are later slices, not a promise of parity. |
| E7 and E6 | Live member acquisition remains gated. A completed eligible download must reopen without checking its original URL, even after the source disappears. Verify Android upgrade, release signing, distribution and recovery separately. |

Use [architecture](../design/ARCHITECTURE.md), [canonical UI baseline](../design/UI-BASELINE.md), [backlog](BACKLOG.md) and [readiness](READINESS.md). Tests must distinguish host checks from live browser and Android acceptance. No fixtures count as live evidence.

Follow the [native member screen map](../design/NATIVE-READER-ACCOUNT-FLOWS.md) before drawing or coding. Prove live public Search-to-Reader independently; prove member authorization, read-only lists and server mutations in that order.
