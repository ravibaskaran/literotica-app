# LitApp 0.6.8 (43) | Focused reliability and UX maintenance

Planning baseline: 0.6.7 (42), main `a105ebe`. The five 0.6.7 outcomes and their closed/open gates are in [UX-0.6.7](UX-0.6.7.md); the design plans reused here are linked per story below. 0.6.8 is frozen as `versionCode 43` / `versionName "0.6.8"` at source freeze `3804f451fbced5e0063f13ce23faff7e04ab62ef` (tree `01d547f7c1687bdfe843a833c317be44bef1132c`), host-verified, signed and installed on Poco with quick smoke; it is not release-accepted. Post-0.6.8 host-only hardening (proposed 0.6.9) is not contained in the installed 0.6.8 APK. This remains a feature brief: [Progress](PROGRESS.md) owns actual host results, [Readiness](READINESS.md) owns gates and [Backlog](BACKLOG.md) tracks status. Device, visual, TalkBack, Autofill and live wire-count gates remain OPEN; no REL-01.

## Where 0.6.8 starts

Four narrow maintenance stories follow the 0.6.7 Poco smoke record. They are one layout fix, one diagnosis, one reliability fix and one record correction, not a navigation rewrite, launcher change or new visual baseline. The host candidate and signed artifact exist and are installed on the approved Poco with quick smoke; any further targeted device checks require explicit owner approval of exact digest `FAADF5FC6ABD468892D56763FD54306DEFF8E6BEC802243E9D4DC0C4DF412772`, and the post-freeze host fixes need a new candidate before device testing.

| State | Meaning | Applies to |
|---|---|---|
| Installed | Present on the approved phone with a verified identity | 0.6.8 (43) now; 0.6.7 (42) and 0.6.6 (41) before it |
| Verified | Host, build and device checks ran on that exact artifact | 0.6.8, 0.6.7 and 0.6.6, each on its own artifact |
| Release-accepted | Independent acceptance, dispositions and REL-01 recorded in [Readiness](READINESS.md) | No 0.6.x version |
| Publicly released | Published artifact, tag or upload | None |

0.6.6 was installed and verified, but its REL-01 gate stayed open, so it is not a release-accepted version and its acceptance is not inherited. 0.6.7 is the installed candidate with release gates OPEN. Earlier results stay attached to their own artifacts.

## Decisions and stories

| ID | As a reader, I want to… | Done when |
|---|---|---|
| [RD68](../../design-plans/067-reader.md) | Keep page navigation while disclosures are open | In paged mode at 392 x 816 dp and 150% text, expanding all three disclosures keeps the prose, the page indicator and Previous/Next reachable. No nested unbounded scroll, no change to anchor, spoken text, bookmarks or progress. |
| [AUTH68](../../design-plans/067-account.md) | Understand a missing saved session without guessing | A recorded diagnosis separates server rejection, local expiry, vault read/write failure, transient revalidation failure and UI stage. Recovery copy matches the classified stage. No password, cookie, token or DOM capture. |
| [LX68](../../design-plans/067-search.md) | Switch engines without losing my draft or sending twice | An explicit switch with a valid nonblank draft sends exactly once. An empty or invalid draft switches with `SwitchOnly` and keeps the visible text. New text still waits for Search. Request counts are proven on the host builder. |
| DOC68 | Trust that the delivery record is accurate | Log names, artifact status and historical scoping match the files on disk, and installed, verified, accepted and released are stated separately. |

## RD68 | Paged disclosure overflow

**Evidence.** `.cache/reader-run/067-device-smoke.md` records the observation in paged mode at 392 x 816 dp, 150% text, dark: collapsed disclosures keep the prose, `Previous page`, `Display page 1 of ...` and `Next page` visible, but with all three expanded the bodies consume the viewport and the prose plus Previous/Next are pushed below the screen with no visible scroll on the page area. Collapsing restores navigation. This is one device observation, not a measured layout audit.

**Proposed change.** Constrain expansion inside paged mode so page navigation stays reachable: a bounded body with its own scroll, or a single-open accordion, whichever reuses the existing `ReaderExpandableSection` pattern with the least new state. Scrolling mode keeps today's independent disclosures. Do not count chrome in narration, do not change the measured prose or the progress denominator, and do not pin a panel over the text.

**Acceptance gates.**

| Gate | Evidence |
|---|---|
| Host | Pure layout/state tests for expanded count, bounded height and reachable navigation; existing Reader suites still pass. |
| Visual | 392 x 816 dp at 150% text, light and dark, collapsed and all-expanded in both Reader modes. Compare the named [baseline](../design/UI-BASELINE.md) pairs. |
| Behaviour | Chapter jump, Find, bookmark return, rotation, deep-link resume, offline and partial works, ongoing Listen. Same logical block and offset, not scroll-to-top. |
| Accessibility | One focusable header per section with expanded state and at least 48 dp target; focus stays on the control when closing. Missing views stay unverified. |

## AUTH68 | Saved-login reliability diagnosis

**Evidence, kept as observed state.** The 0.6.6 record describes an owner fresh sign-in that survived two force-stop/relaunch cycles. On 0.6.7 the Account screen showed the sign-in form after an in-place upgrade and relaunch, with no sign-out and no credential entry. That is observed state on that candidate. It is neither a proven regression nor a proven fix, and the cause is unknown.

**Diagnosis model.** Separate at least these outcomes before changing code: server-side rejection of a saved token, local expiry, vault read/write failure, transient revalidation failure treated as terminal, and a UI stage that publishes the wrong state. A local expiry alone is not evidence of server rejection. Do not add a refresh contract that project evidence does not support.

**Privacy-safe recovery model.** Keep the existing boundaries: no password storage or replay, no browser cookie or DOM access, no token logging, export or fixture, no credential collection by an agent, and sign-out or expiry never deletes local Library data. Recovery copy stays stage-specific and truthfully says what the reader can do next. The registry's RECOVERY family (36 to 38) and the NATIVE-GUEST account entry (29) in the [UI baseline](../design/UI-BASELINE.md) apply; a copy change needs owner review.

**Acceptance gates.** A written diagnosis with classified evidence and what remains unknown; host tests for the chosen disposition; device observation of the actual Account state without sign-out or credential entry; no claim of a fix unless the failure path is reproduced or the defect is proven in code.

## LX68 | SwitchOnly restoration and one-shot selection

**Evidence.** 0.6.7 host tests for `LitxdbSelectSearchPolicy` use synthetic surfaces, not a live transport or UI harness. On device, an explicit selection with the draft `lighthouse` sent once and returning to Literotica restored the draft, sort and pre-submit state, but no exact wire request count was captured. `SwitchOnly` is the branch used for an empty query and for a draft that cannot be sent; it must keep the visible text and focus the input rather than hand back an older retained query.

**Proposed change.** Keep one `SearchOnce` per explicit switch and no send for new text until Search. Make `SwitchOnly` restoration deterministic so the visible draft survives the switch in every case, including when a failed write or validation state is present. Do not change the local 18+ gate, its notice version or what the service accepts.

**Acceptance gates.** Host: policy tests for one-shot selection, duplicate-switch suppression, empty and invalid drafts, and retained-snapshot restoration, plus request-count assertions on the shared builder. Device: explicit switch with a nonblank draft and return, counted only if an approved counting method exists. Otherwise the wire count stays OPEN and is recorded as such.

**LitXDB age record.** During the 0.6.7 smoke, the test selection led the app to show `Confirmed on this device`. That is observed device state produced by a test action, not proof that the owner confirmed, and it is not evidence of what the owner intended. Owner confirmation of the local 18+ record remains needed; 0.6.8 must not treat the observation as consent, and must not auto-confirm or reset it.

## DOC68 | Documentation consistency

- Use the real log file names: `.cache/reader-run/067-final-host.log`, `067-final-qa.log`, `067-final-debug2.log`, `067-final-release.log`, `067-sign.log`, `067-verify.log`, `067-preflight.log`. Do not write brace groups that imply `067-final-sign.log`, `067-final-verify.log` or `067-final-preflight.log`.
- Never describe 0.6.6 as fully accepted. It was installed and verified, and its REL-01 gate stayed open.
- Keep each version's test results attached to its own artifact. Earlier logs are history, not current passes.
- Do not claim any 0.6.8 check ran before it did.

## Out of scope

No new visual baseline, launcher artwork, site writes, comments, ratings, following, list mutation, published artifact, tag, upload or release-set pruning. No credential collection, no token inspection, no CAPTCHA or challenge bypass, no proxy. Keep the existing Library and account; ask before touching the phone.

## Focused device pass after a 0.6.8 candidate exists

| Check | Evidence |
|---|---|
| Identity, in-place upgrade over 0.6.7, installed digest and preserved first install time | Same signer, no destructive reset |
| Paged mode, all three disclosures expanded at 392 x 816 dp 150%, light and dark | Navigation reachable, prose intact, override restored |
| Account state read without sign-out or credential entry | Actual state only, no fix claim |
| Explicit LitXDB switch and return | One-shot behaviour on screen, wire count only if approved |
| Settings, Privacy copy, TalkBack and Autofill | Record what ran; leave untested items open |

A missing phone, no eligible story, an existing age confirmation or an unavailable password manager keeps that specific check open. It is not permission to change user data or to call a gate passed. A quick 0.6.8 device smoke was run on `KRTCNJXCR4JZ55OV` after in-place install: identity matched, Library and Browse remained, Settings/Privacy/Account were read, Account displayed `Signed in` without credential entry, and paged Reader with all three disclosures expanded kept prose, page indicator and Previous/Next visible at the current physical display. Reader mode was restored to Scroll. Visual 392 x 816 dp / 150% / light-dark, TalkBack, Autofill and live wire count were not run and remain OPEN; see `.cache/reader-run/068-device-smoke.md`.
