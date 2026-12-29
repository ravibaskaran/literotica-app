# Implementation and acceptance order

1. **Identify the build.** Compare local source, the [release record](READINESS.md) and installed base APK. A documentation change alone does not need a rebuild.
2. **Close the highest-priority [backlog](BACKLOG.md) items.** One operator controls the phone. Batch non-destructive member checks in the existing session. Record only observed results. A missing voice, eligible story or second page is a specific prerequisite, not a reason to simulate a pass.
3. **Fix only reproducible defects.** Identify the affected [route and theme pair](../design/UI-BASELINE.md), preserve user state, add a focused failing regression where feasible and review the integrated fix independently. Honour [account](../design/ACCOUNT-COVERAGE.md), [source](PUBLIC-FOCUS-SOURCE.md) and [storage](../design/ARCHITECTURE.md) boundaries.
4. **Only if production changes:** obtain version, signing and installation approvals, freeze the source and follow the [toolchain](TOOLCHAIN.md). Rebuild the native library before Android assembly. Verify signed package, native bytes, sidecars and installed digest. Repeat applicable checks against that artifact.
5. **Decide.** Update [evidence](PROGRESS.md) and Readiness separately. Ask for owner approval only when applicable gaps have outcomes. Do not turn a waiver into a test pass.
