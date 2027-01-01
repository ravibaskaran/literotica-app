# Working on LitApp

## Next task | Selected scope, 0.6.7 (42), host candidate implemented

Review the five [UX-0.6.7](UX-0.6.7.md) stories and the [OpenCode task](OPENCODE-0.6.7.md) results in [Progress](PROGRESS.md) and [Readiness](READINESS.md). 0.6.7 source and host candidate are not yet an approved release; record release checks and approved device/live/visual/TalkBack gates separately. 0.6.6 remains the last installed verified version. The new expiry report is not resolved by the earlier two cold restarts. No distribution requested.

## Current handoff | 0.6.6 (41)

Use [Progress](PROGRESS.md) for the exact artifact and results, [Backlog](BACKLOG.md) for remaining checks and [Readiness](READINESS.md) for acceptance. Preserve the existing Library and account, never collect credentials. A successful upgrade restore does not exercise the fresh sign-in write path. If the user reports another loss, note only whether Account shows a retry, expiration, storage warning or empty sign-in form. Do not inspect tokens. Sync is source and docs only.

**Installed on Poco:** Fresh opt-in survived two immediate restarts. Next: check natural retention later without signing out and complete remaining acceptance in [Backlog](BACKLOG.md). No new installation needed for this digest.

## Historical handoff | 0.6.5 (40), installed candidate

Work on existing main. App source freeze: `b2dda9e6128937dc1fccd5501ce33e78460e795d`. The signed arm64 APK and its five companion files are local only. SHA-256: `3CF5788FB516826A53F0184BDF3BFC698F196C4016A83B053367E35E0CB5C07C`. Check [progress](PROGRESS.md) for the build and device evidence, [readiness](READINESS.md) for gates, and [backlog](BACKLOG.md) for remaining work. Source sync is not binary publication or REL-01.

**Verified:** the previous sign-in retry already succeeded on 0.6.4. On 0.6.5, an in-place upgrade and a separate cold restart both retained signed-in access. Read Later loaded member rows. Do not describe the original intermittent failure as reproduced or its cause as proven. The client now permits pre-send connection recovery and blocks repeat sends for a tagged authentication request. The account UI uses safe stage-specific copy. Public browsing and the isolated LitXDB client remain separate.

**Next acceptance steps:**

1. Ask before accessing the phone. Preserve the working session. With separate owner consent and private credential entry, test fresh sign-in on this digest and observe recovery copy if a failure recurs. Never collect credentials, account identifiers, private screen contents, or network payloads.
2. Verify any outstanding critical journeys on this exact candidate. Compare Account entry (NATIVE-GUEST 29) and recovery (RECOVERY 36–38) against [UI baseline](../design/UI-BASELINE.md); document visual and accessibility results separately. Do not restore a backup over the owner's Library.
3. Obtain independent acceptance review and explicit dispositions for any untested applicable gates before requesting REL-01. Do not rebuild, publish, upload an APK, tag or prune without approval.

## Historical context

The signed 0.6.4 candidate was installed and superseded by 0.6.5. Its focused Poco check confirmed working live LitXDB results, one initial filters action, minimum rating, Reader return and switching in both directions. It did not prove network route or packet count. Retain local-only notice v2. Keep the approved v2 backup rule: no downloaded text without explicit export permission for the exact revision. No production grant source was established.

Older candidates and their evidence remain separate. Follow the [implementation plan](IMPLEMENTATION-PLAN.md), [requirements](../design/REQUIREMENTS-RESET.md) and [toolchain](TOOLCHAIN.md) for further work.
