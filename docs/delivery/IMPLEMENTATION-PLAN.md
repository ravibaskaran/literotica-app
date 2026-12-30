# Implementation and acceptance order

## 0.5.0 | Listening and Reader consistency

**Start here for new development.** Work from the [active backlog](BACKLOG.md), [12 stories](UX-0.5.0.md) and [approved visual registry](../design/UI-BASELINE.md). The [review](../design/SETTINGS-UX-REVIEW.md) is supporting research. The [0.4.23 record](READINESS.md) remains historical evidence, not permission for a new build. Do not run old closeout prompts.

### Delivery sequence

1. **Establish the starting point.** Check the actual branch, HEAD, changed and untracked files. Protect local work, including the approved study, review and delivery notes. Check the native version and existing artifact names. The owner selected **0.5.0**. Android version code **34** is proposed after 33, not reserved. Recheck source, release ledgers and existing artifacts for collisions before proposing it. If unavailable, ask for the next unused higher code. Do not edit Gradle without the required full-file proposal and confirmation. Continue independent source work while waiting.
2. **Foundation, UX-01.** Agree on control signatures, roles, density rules and shared stepper behaviour before consumers change. One writer owns DesignPrimitives.kt and any new shared control file. In parallel, read-only workers map Listen safety, Reader anchor/profile invariants and the app-wide call sites. Inspect both theme references before changing each route. Run a focused compile/check at this boundary.
3. **Feature work, UX-02 through UX-10.** After UX-01, use the four independent lanes below. Each lane owns its tests and works in story order. Preserve a working app at each boundary. Do not expose half-wired actions or discard working capabilities when splitting a screen.
4. **Integrate, UX-11.** Wait for writers to finish. Resolve requested shared changes centrally, then run focused checks. Assign independent read-only review of the integrated diff across lanes. Fix material issues and rerun. Perform the full host verification below once on the integrated tree, repeat after relevant changes. Update the backlog and record only observed evidence under a distinct 0.5.0 heading in [Progress](PROGRESS.md). Keep the existing release record intact.
5. **Candidate, UX-12.** Stop at each unapproved gate below. Host-only completion is useful, but it is not a verified 0.5.0 APK. Current state: signed 0.5.0 / versionCode 34 candidate built and preflighted from freeze `850dfcb`; NOT installed and device OPEN (owner will reconnect the Poco later).

| Parallel lane | In order | Exclusive writing area under android/app/src | Test emphasis |
|---|---|---|---|
| Listen | UX-02, UX-03, UX-04 | ListenUi.kt, ListenBottomPlayer.kt only if needed, new Listen UI helpers | Eligibility, order, stale selections, consent, follow, timer, explicit Play |
| Reader | UX-05, UX-06 | ReaderComfortSheet.kt, ReaderSettingsScreen.kt, local preview helpers | Step boundaries, typography, overrides, profiles, reflow |
| Discovery | UX-08 | CatalogueScreens.kt, SearchScreens.kt, AuthorsHubScreen.kt, ContestsScreen.kt, LiveAccountScreen.kt | Filter drafts, sort, clear, return, roles |
| Shell | UX-07, UX-09, UX-10 | Screens.kt, DeviceListsScreen.kt, HistoryScreen.kt | Appearance, transfer states, empty-state distinctions |

The coordinator owns AppState.kt, cross-cutting contracts, build files, documentation, Git and shared build outputs. Queue shared-file requests with exact function and rationale. Never run concurrent Gradle, Cargo, signing or device jobs in this checkout. No new infrastructure or general refactors. Use existing tests such as ListenEligibilityCopyTest, ListenConsentPersistenceTest, ListenPlaybackControllerTest, ReaderTypographyProfilesTest, ReaderPalettesTest, ThemeTest and DownloadFailurePolicyTest as starting points, not as proof of UI behaviour.

### Verification and approvals

- **Host:** follow [Toolchain](TOOLCHAIN.md) from the repository root. Run the locked offline Rust checks and Android JVM tests via tools/test_host.ps1, then offline lintDebug and assembleDebug, plus tools/test_qa_scripts.ps1. Respect native build prerequisites. Verify link targets, diffs, new files and test/lint reports. Record actual failures and unavailable prerequisites. Recheck the approved version after any build-file edit. No new test dependencies without approval.
- **Production build:** obtain separate approvals for config, commit/freeze and signing. Freeze reviewed source, rebuild the native arm64 library from that freeze before Android assembly, run release lint and assembly, sign to an unused path, then verify package/version, signer, native bytes, mappings, sidecars, checksums and preflight. Never overwrite a signed set. A debug build on old metadata is not a 0.5.0 release candidate.
- **Device and live:** ask before installation, operating the phone, changing settings or accessing live data. Preserve the signed-in session. One authorised operator verifies the installed digest and executes UX-12 on that exact artifact. Use the registry pairs, approved non-private states and safe evidence paths. Keep blocked observations explicit. Restore any approved temporary overrides. Never automate a challenge.
- **Release:** ask the owner to decide against the new digest and unresolved items. No inherited waivers, distribution, upload, push or cleanup authority. Keep previous evidence and unrelated follow-ups intact.

## Existing candidate acceptance procedure

For acceptance of an already approved test candidate, not the start of implementation:

1. **Identify the build.** Compare local source, the [release record](READINESS.md) and installed base APK. A documentation change alone does not need a rebuild.
2. **Close the highest-priority [backlog](BACKLOG.md) items.** One operator controls the phone. Batch non-destructive member checks in the existing session. Record only observed results. A missing voice, eligible story or second page is a specific prerequisite, not a reason to simulate a pass.
3. **Fix only reproducible defects.** Identify the affected [route and theme pair](../design/UI-BASELINE.md), preserve user state, add a focused failing regression where feasible and review the integrated fix independently. Honour [account](../design/ACCOUNT-COVERAGE.md), [source](PUBLIC-FOCUS-SOURCE.md) and [storage](../design/ARCHITECTURE.md) boundaries.
4. **Only if production changes:** obtain version, signing and installation approvals, freeze the source and follow the [toolchain](TOOLCHAIN.md). Rebuild the native library before Android assembly. Verify signed package, native bytes, sidecars and installed digest. Repeat applicable checks against that artifact.
5. **Decide.** Update [evidence](PROGRESS.md) and Readiness separately. Ask for owner approval only when applicable gaps have outcomes. Do not turn a waiver into a test pass.
