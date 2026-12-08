# litapp readiness report

**Superseded on 8 December 2026.** The owner authorised an autonomous build to the first device test after this report was written. Catch-up ran, the host baseline was installed and verified, and the first arm64 debug APK exists. See `docs/delivery/PROGRESS.md` for what was built and `docs/delivery/DEVICE-TEST-CHECKLIST.md` for what still needs the phone. This report is kept as the record of the readiness state before that build.

Date: 8 December 2026. Author: MiniMax M4 (orchestrator). Independent review: `liteapp-deepseek`, session `ses_daa900760ffcpfNrHCIQApjo6u`, ollama-cloud/deepseek-v4.1-flash variant max, outcome succeeded.
Scope: the Readiness phase of `LITEAPP-OPENCODE.md`. Verification only. No code, no scaffolding, no package installation, no repository change.

## 1. Decision

| Item | Verdict | Reason |
|---|---|---|
| Overall | **Blocked** | The private GitHub sync check cannot pass: there is no git repository and no remote. That is expected before Catch-up. |
| E0-S01, canonical design folder and baseline manifest | **Ready** | No dependencies, all four criteria runnable today, baseline verified intact. |
| E0-S05, JDK and Gradle wrapper pins | **Ready after the corrections in this report** | The story was Blocked as drafted because it deferred the versions it claimed to pin; the pins are now written to `docs/delivery/TOOLCHAIN.md` and every criterion asserts against that file. |
| Build phase | **Not authorised** | No Build prompt has been given, and E0-S01 runs under Catch-up, not Build. |

## 2. Next ready story and how to test it

**Story ID: E0-S01, canonical design folder and baseline manifest.** It runs under the Catch-up prompt, not the Build prompt.

**What it does.** Moves the handoff into `docs/design/`, keeps the playbook, `opencode.json` and `.opencode/` at the root, and verifies that the baseline survived the move.

**How to test it, on the host, no device needed.**
1. Before the move, record a manifest of path, size and full SHA-256 for every file that will move.
2. After the move, run a script that checks: every file in `docs/design/exports/screen-index.json` exists under `docs/design/screens/`; the aggregate PNG manifest hash equals `3af1916941aa043bc1625f8b1710ee1addf27f61a39e163e31f0003ed67c1ce8`; the nine file hashes in plan section 2.5 match on their first 16 hex characters; and the pre-move manifest matches every moved file in full.
3. Look at the root and confirm no moved file is left behind and that the playbook, `opencode.json` and `.opencode/` are still there.

**Expected result.** All four checks pass, and the render paths quoted throughout the backlog are now relative to `docs/design/`.

**The prompt to run it.** The playbook's Catch-up prompt opens with "Implementation has already started", which is false here, so use the adapted wording recorded in BACKLOG.md, section "Order of prompts after this backlog".

## 3. UI baseline check

| Check | Result |
|---|---|
| `UI-Reference.pdf` present | Yes, 683,414 bytes |
| `exports/screen-index.json`, `design-tokens.json`, `cover-vectors.json` present | Yes |
| Indexed PNGs present | 82 of 82, none missing |
| PNG dimensions | All 784 x 1632, matching 392 x 816 dp at 2x |
| Nine file hashes against plan section 2.5 | All match |
| Aggregate PNG manifest hash | `3af1916941aa043bc1625f8b1710ee1addf27f61a39e163e31f0003ed67c1ce8`, matches the plan |
| Render paths cited in the backlog | 78 distinct PNGs cited, all present; the 4 uncited files are routes 40 and 41, the browser-owned examples, which correctly have no story |
| Every UI story cites paired light and dark renders | Yes, with two documented exceptions: E1-S29 (app shell, compared through the routes it hosts) and E6-S12 (route 9's positive state, which uses route 39 as the binding reference) |

## 4. Folder structure check

The documented layout in plan section 3.2 does not match the checkout yet, and that is expected before Catch-up.

| Path | State |
|---|---|
| `docs/delivery/` | Present, holds the plan, backlog, readiness report and handoff |
| `docs/design/` | Absent; created by E0-S01 |
| `README.md`, `AGENTS.md`, `.gitignore` | Absent; created by E0-S02 and E0-S03 |
| `docs/delivery/REPO-LAYOUT.md`, `PROGRESS.md` | Absent; created by E0-S02 |
| `android/app`, `android/core-bridge`, `android/baselineprofile` | Absent; planned |
| `Cargo.toml`, `crates/litapp-core`, `crates/litapp-ffi` | Absent; planned |
| `fixtures/`, `tools/`, `.github/` | Absent; planned |
| `.opencode/agents/liteapp-deepseek.md`, `opencode.json` | Present, from Setup |

**Divergence to record.** The handoff currently sits at the repository root rather than in `docs/design/`, and the playbook's opening line and Catch-up prompt say `E:\tmp\liteapp` while the real root is `E:\tmp\literotica-app`. E0-S02 records both, and patches the two path strings with owner approval.

## 5. Private GitHub sync check

**Blocked, and expected.** Verified on 8 December 2026:
- `git rev-parse --is-inside-work-tree` reports "not a git repository".
- `gh repo view ravibaskaran/literotica-app` reports the repository does not exist.
- Therefore there is no remote, no upstream, no committed design asset and no local-to-remote commit equality to compare.

Nothing was created. The gate is E0-S04, which creates the private repository, pushes the reviewed file set and verifies privacy, upstream, both commit SHAs and the required files in the remote tree.

## 6. Post-login control panel flow: verification

The owner asked whether post-login information is captured correctly so a member can browse the control panel. The answer is that the app deliberately captures nothing, and that this is what makes the flow correct.

**What I verified against the site's own pages on 8 December 2026** (through a hosted fetch, since this machine is challenged on every request):
- The member control panel is `https://www.literotica.com/my/`, which the site's FAQ calls "the personalized home page of every registered member".
- Signed out, `/my/` renders the site's own "Login to Literotica" form, with username, password, password help, activation-code resend and sign-up. The app is not involved.
- The site's own links to member pages pass a `returnTo` parameter on the login URL, for example `returnTo=https%3A%2F%2Fwww.literotica.com%2Fmy%2F`.
- Member pages are client-side hash routes under the panel: `#/lists`, `#/lists/favorite-stories`, `#/lists/read-later`, `#/following`, `#/works/new/story`.
- My Favorites is always public and cannot be deleted, which matches the copy the app shows before the tap.
- The site's chrome carries third-party links such as a webcams host; those are never destinations and never attachments.

**The flow, as designed.**
1. The member taps Open member control panel. The app opens `https://www.literotica.com/my/` in the browser that holds the site session, preferably a Custom Tab.
2. If the browser has no session, the site shows its own sign-in. The member signs in there. The site's own `returnTo` mechanism continues to the panel in the same tab.
3. The app reads nothing: no cookie, no DOM, no member name, no signed-in flag. It shows the same copy before and after.
4. When the member returns, the app restores its own route and anchor and infers nothing.

**What can break it, and what the plan now requires.**
- **A different default browser.** The session sits in one browser and the Custom Tab opens in another, so the member lands signed out. E2-S04 now requires an explicit chooser or an "open in another browser" fallback, and a device criterion recording which browser opened and whether the page was signed in.
- **A deep link that loses its view after sign-in.** Only the site's documented hash routes are candidates, and E5-S08, E5-S12 and E5-S13 must record both the signed-in landed path and the signed-out landed path; anything that does not survive a sign-in round trip falls back to the panel root plus breadcrumb.
- **An expired session or a second account.** These behave like signed out; E5-S09 now records the URL reached and the visible page heading for each state.
- **A stale or invented state.** E2-S06 and E2-S11 now require a byte-identical Account state snapshot across every browser outcome, and no `signedIn`, `memberId` or `lastVerified` key in SQLite or DataStore.
- **Capturing something by accident.** E2-S01 now has a banned-API check (no `WebView`, `CookieManager`, cookie or session key, or Custom Tabs validation callback), E2-S03 requires `sessionDependency` and `signedOutTarget` on every destination, and E2-S08 runs a repository-wide denylist scan for `cf_clearance`, `__cf_bm`, `Set-Cookie`, `Cookie:`, `Authorization:`, the test account username and any `/my/` URL carrying a query string.

**What is still unverified.** The site's actual post-login redirect behaviour for a hash deep link, and the whole flow on a real device with a real member session. Those are E5-S08 and E5-S09, both blocked until an owner-approved live session exists.

## 7. Findings from the independent review

The child agent produced 28 findings. All are resolved in the planning documents or recorded as accepted limitations.

| # | Area | Finding | Resolution |
|---|---|---|---|
| 1 | Journeys | Journey 1's history step has no identity criterion | E1-S27 now asserts jacket identity across Explore, details, History and Library |
| 2 | Journeys | "Journey 1 completes in M4" is fixture-complete only | Plan section 1 now states the browser-first consequence and the dropped stories, and requires owner sign-off for the reduced journey |
| 3 | Journeys | Journey 3a's "read saved text immediately" has no M1 criterion | E1-S24 now requires the first paragraph within 300 ms with the image source blocked |
| 4 | Journeys | Journey 4's central action is never exercised | E5-S10 restated: reach and read My Favorites, with the add and remove recorded as unverified, and the live dependency named |
| 5 | Journeys | Journey 5's "stay on the page" has no criterion | E5-S11 now records the page the tester continued on |
| 6 | Journeys | The attachment predicate omits two architecture rules | E6-S03 now requires Illustrated verification, first valid attachment in source order, and an ordinary work with an eligible-looking image staying on the jacket |
| 7 | First stories | E0-S01 has no undo before git, and the hash criterion is ambiguous | Pre-move manifest added, "first 16 hex" stated, root files named |
| 8 | First stories | E0-S05 defers the versions it claims to pin | TOOLCHAIN.md is now the pin file, exact versions are asserted against it, dependencies corrected, `.\gradlew.bat` used, and E0-S15 names the NDK from the same file |
| 9 | First stories | E0-S13 is blocked on its own scope, and no story covers the adb preflight | Status corrected, preflight and `adb devices` criterion added, blocked only on the owner enabling USB debugging |
| 10 | First stories | E1 order violates two dependencies | Order corrected to E1-S05, then E1-S29, then the rest |
| 11 | Cross-cutting | Fixture prose asks the owner for things a reader cannot produce | D-11 and E1-S01 switched to agent-authored, non-erotic prose with owner review |
| 12 | Cross-cutting | No v1 database to migrate from | E1-S06 commits a v1 fixture with pending downloads and staged parts; E6-S14 migrates it |
| 13 | Cross-cutting | Accessibility is swept once, in M1 | 48 dp targets added to E1-S28, and the same criteria now sit on the shared directory component in E5-S01 and on E2-S01 |
| 14 | Cross-cutting | The divider-role jacket outline fails on the papers closest to the surface | D-8 now derives the outline per palette with an automated 3:1 and 1.5:1 test; I verified the numbers: light divider 1.17 to 7.61:1, dark divider 1.14 to 4.36:1 |
| 15 | Cross-cutting | No story proves native colour contrast | E1-S05 now computes WCAG ratios for the nine roles in both palettes |
| 16 | Cross-cutting | The Paper, Sepia and Night reader palettes have no values anywhere | E1-S12 now derives them, adds a token extension with owner sign-off, and captures actual Sepia and Night pages |
| 17 | Cross-cutting | Performance criteria are not measurable | E6-S08 names the tools and defines time to first readable paragraph; the claim is scoped to the Poco X6 Pro |
| 18 | Cross-cutting | The approved capture method yields a rendered DOM, not the native contract | D-13 now requires a raw response with status, `Content-Type` and `Cf-Mitigated`, and makes a DOM-only capture a trigger for the browser-first fallback |
| 19 | Baseline | Four stories cite routes without paired PNGs, and route 9's positive state has no render | Documented exceptions recorded; route 39 is the binding reference for the positive state |
| 20 | Layout | Every layout row is aspirational, and the playbook's path is wrong | E0-S02 marks every row and patches the two path strings with owner approval |
| 21 | Sync | No repository and no remote | Reported as Blocked in section 5; nothing created |
| 22 | Post-login | No criterion proves where the browser lands after sign-in | Signed-in and signed-out landed paths are now required in E5-S08, E5-S12 and E5-S13 |
| 23 | Post-login | The default-browser mismatch is accepted but unimplemented | E2-S04 now requires a chooser or another-browser fallback and a device criterion |
| 24 | Post-login | The never-capture rule is untestable for QA records and logs | Denylist scan added to E2-S08 and E2-S11; landed paths recorded without query or fragment |
| 25 | Distribution | Distribution was stale in the plan | Plan D-15 and E6-S11 now record all three channels; I also verified the Play policy text myself |
| 26 | Distribution | Three channels mean three signing authorities, and switching destroys local data | E6-S17 adds local data export, import and a cross-channel switch test; E6-S16 records the signing authorities |
| 27 | Distribution | F-Droid's build and licence requirements are uncovered | E6-S15 adds the licence, a dependency audit, `cargo vendor` with an offline build, and the build recipe; E0-S12 gates proprietary SDKs |
| 28 | Distribution | No age gate, store metadata, applicationId or signed-release path; the tablet gate remains | E6-S16 covers age gate, privacy policy, data safety and store metadata; E0-S07 pins the applicationId and namespace; the tablet story is deferred with no target |

**Accepted limitations, not fixed:**
- No 16 KiB device exists, so the 16 KiB claim rests on host-side ELF alignment. The owner accepted this.
- Member write paths stay unverified, because no write authorisation exists.
- The read-only account may be reader-only, so author-workspace destinations may be confirmable only as launch directories.
- Play Store submission is at risk under the sexual content policy. I verified the policy text: apps must not contain or promote sexual content, and the catalog exemption requires sexual titles to be a minor fraction of the catalogue. Literotica's catalogue is predominantly adult fiction.

## 8. Deferred risks

| Risk | Why deferred | Owner action |
|---|---|---|
| Fixture prose | The owner said they did not understand the request | Confirm that the agent authors short non-erotic prose for review |
| Live capture path | Every request from this machine is challenged | Choose one of the five paths in plan section 13.3 |
| Play Store listing | Policy risk | Decide whether to attempt it |
| Licence | F-Droid requires one | Choose GPLv3, Apache 2.0 or another |
| USB debugging | Device stories need it | Enable it on the Poco X6 Pro |
| Lower-tier performance | The Poco X6 Pro is mid-range | Claims are scoped to that device |

## 9. Working tree after this report

Only planning Markdown changed in this phase: `docs/delivery/IMPLEMENTATION-PLAN.md`, `docs/delivery/BACKLOG.md`, `docs/delivery/READINESS.md` and `docs/delivery/HANDOFF.md`. The handoff, exports and renders are untouched, and the baseline hashes still match plan section 2.5. No git repository exists yet, so there is nothing to sync.
