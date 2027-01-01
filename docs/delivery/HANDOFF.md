# Working on LitApp

## Next task | 0.6.8 (43) planned maintenance, not started; 0.6.7 (42) installed with release gates OPEN

**0.6.8 is scoped, not executed.** [UX-0.6.8](UX-0.6.8.md) carries four stories: RD68 paged Reader disclosure overflow at 392 x 816 dp and 150% text, AUTH68 saved-login diagnosis with a privacy-safe recovery model, LX68 `SwitchOnly` restoration and one-shot selection reliability, and DOC68 documentation consistency. `versionCode 43` / `versionName "0.6.8"` is applied in the working tree; the freeze is not recorded. Status lives in [Backlog](BACKLOG.md), gates in [Readiness](READINESS.md) and results in [Progress](PROGRESS.md).

**Pending execution.** 0.6.8 host, build, sign/preflight, install and sync evidence will be appended to this file, [Progress](PROGRESS.md) and [Readiness](READINESS.md) by the orchestrator after execution. Nothing 0.6.8 is done, and no 0.6.8 counts or digests exist.

**0.6.7 record, kept as history.** Review the five [UX-0.6.7](UX-0.6.7.md) stories, the [OpenCode task](OPENCODE-0.6.7.md) results, [Progress](PROGRESS.md) and [Readiness](READINESS.md). Source freeze `885d044c2c4a1f4e1f1239d469c306bc5f399ad6`, tree `eb1904d1b45f9a8704a11c47a111abba96d78b82`. Signed local candidate `.cache/release/litapp-0.6.7-arm64-v8a-signed.apk`, 4,800,543 bytes, SHA-256 `43E6E5DA1138C652E0642FAF8E02A53284E3E6D9A4EACCADF15788AE66B9A717`, signer `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`, native `2554CC0B7FCF330CDC4594809AC4564881D5A25CA97C58A749C5A5CF31B4090B`, R8 ID `44fc192c1679585e602c0c1dfb51c3e9ea47867d6b2c606c72085f4ebe4accdf`; installed in place and digest matched, `firstInstallTime` preserved. Poco smoke covered Settings hub/Back, Privacy copy, tag preview, Reader scrolling disclosures and chapter jump, and 392 x 816 dp 150% readability; display and reading mode restored. Open: paged all-expanded layout pushes Previous/Next off-screen; Account showed Sign in (saved-login restore not demonstrated, observed state rather than a proven regression or fix); the device reported the LitXDB local 18+ record as Confirmed after the test selection, which is observed device state and owner confirmation is still needed; exact wire count, TalkBack, password-manager Autofill and full visual review remain OPEN. No REL-01, publication, tag, upload or pruning.

## Historical handoff | 0.6.6 (41), installed and verified, REL-01 open

Use [Progress](PROGRESS.md) for the exact artifact and results, [Backlog](BACKLOG.md) for remaining checks and [Readiness](READINESS.md) for acceptance. Preserve the existing Library and account, never collect credentials. A successful upgrade restore does not exercise the fresh sign-in write path. If the user reports another loss, note only whether Account shows a retry, expiration, storage warning or empty sign-in form. Do not inspect tokens. Sync is source and docs only.

**Installed and verified, not release-accepted:** fresh opt-in survived two immediate restarts, and remaining acceptance stayed open in [Backlog](BACKLOG.md). The REL-01 gate was never recorded for 0.6.6, and 0.6.7 has since replaced it on the phone. No new installation of this digest is needed.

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
