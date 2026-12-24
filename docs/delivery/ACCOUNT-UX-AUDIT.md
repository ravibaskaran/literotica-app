# Account audit: why sign-in and sign-out appear missing

Scope: main at 8724b4c, 0.2.2 source and owner screenshot. The image matches the unavailable guest branch. It does not establish the installed version, whether a stored credential exists, or what happened after a tap. No phone or authenticated site access in this audit.

**Diagnosis:** This is not a missing menu item. LitApp cannot currently reach a verified member session. Website login is separate. The visible removal action is not evidence of an active session. Working app login, persistent login and usable logout need separate proof. [Stories](BACKLOG.md) · [Plan](IMPLEMENTATION-PLAN.md) · [OpenCode](ACCOUNT-UX-OPENCODE.md).

## Source findings

Paths under android/app/src/main/java/com/litapp. The first two findings explain the screenshot. Subsequent findings include dormant paths that must be addressed before opening member access, not observed live incidents.

| Story | Evidence | Consequence |
|---|---|---|
| AC-01/05 | account/MemberIdentityPolicy.kt:33-34 always reports Unavailable. account/MemberLoginGuard.kt:25-68 installs no verifier. ui/LiveAccountScreen.kt:124-223 exits before the form. ui/AppState.kt:3151-3155, core/LiteroticaApiClient.kt:889-895 and core/TokenVault.kt:68 enforce additional gates. AppState:3036-3066 returns IdentityUnconfirmed in both branches; account/MemberSessionCoordinator.kt:146-147 locks it. | The guard intentionally prevents futile credential entry. Flipping a flag still cannot produce verified identity. No browser or settings workaround. |
| AC-02/03 | MemberLoginGuard:63 always offers removal. LiveAccountScreen:202-218 renders it independently of vault contents. AppState:3228-3245 has no explicit completion feedback. | An empty device can present the same action before and after removal. Technical policy text crowds out actionable information. |
| AC-03/04 | LiveAccountScreen:422-430 uses the same signOutMember command for locked-session removal as active logout at :567. AppState:3228-3245 attempts server logout if it holds a token and ignores the outcome. LiteroticaApiClient:932-944 treats 404 as success. | The screenshot's null session does not send a token. The locked branch can nevertheless attempt server logout despite local-only copy. Server revocation should not be claimed from an ambiguous result. |
| AC-05/06 | AppState:3177-3207 assigns and can save a candidate before confirmation when enabled. :2987-3020 loads a candidate and re-enters the same verifier. Guard's canRestoreToVerified is not an enforced restore path. | A capability flag is not verification. Neither saved token presence nor decoding an ID proves a current member. |
| AC-07 | AppState:3069-3076 clears on a member rejection without coordinated independent confirmation; :3080-3093 checks expiry on foreground, :3147-3149 does not check it at each request. | An individual denied read could end the session. Long foreground use needs an expiry boundary. |
| AC-08 | LiveAccountScreen:267,287-294,309-311 clears the password and routes challenge completion to retryMemberSession. AppState:3096-3102 attempts restore without a current session. :4404-4426 uses a shared completion callback. | Fresh sign-in can send the user to the wrong recovery path. Keep password clearing; distinguish sign-in, restore and section retries. Test late callbacks. |
| AC-09 | LiveAccountScreen:476-481 consumes a pending section without its list ID. :494 gates detail on Collections while :793 also exposes lists. :601-633 derives shortcuts from nullable rows. | Risk of losing the intended list or presenting a missing shortcut as website-only during loading or error. Test both entry paths and delayed responses. |
| AC-10 | LiveAccountScreen:112-121 calls a return hook at launch; AppState:3138-3140 is empty. Selected list early return at :494-497 bypasses the parent's error. Child :1032 and :1246 gets the opener but no failure message. | A failed browser launch can be silent in list detail. Back cannot imply login, refresh or a completed website change. |

## Behaviour to deliver

| State | Primary action and expected result |
|---|---|
| Checking a saved session | Show progress without flashing login, personal content or a destructive action. Resolve to a stable state, with retry on transient failure. |
| Unavailable, no credential | “Sign-in isn’t available in this version.” Keep reading and Library usable. One secondary “Open website account” with a short browser distinction. No remove button or developer diagnostics. |
| Locked, saved credential | Explain that the saved login could not be verified. Offer retry only if meaningful and “Remove saved login from this device”. Do not imply the user is signed in. Distinguish inaccessible storage from empty. |
| Available, signed out | Native Sign in is primary, with password visibility control, field-level validation, progress, cancellation, and safe errors. Show persistence choice only when supported. Website registration and recovery stay secondary. |
| Verified | Confirmed identity, prominent Favorites, Read Later, Lists and Activity, visible Sign out and secondary website tools. Preserve section/scroll on Reader and browser Back. No website writes in Compose. |
| Expired, offline, restricted or challenged | Distinct copy and next step. Lock private views when identity is uncertain. Avoid discarding a recoverable login on transient failures. No automatic verification loop. |
| Signed out or removed | Announce the result once, remove stale actions, clear private navigation and return to a usable guest state. Never imply browser sign-out. Preserve local history, lists, bookmarks and downloads. |

## Proof required

- **Host baseline:** offline debug unit suite passed, 448 tests in 52 suites, including 187 in the account package. No direct construction of AppState, LiveAccountScreen or LiteroticaApiClient found in local JVM tests. A green guard test is not a successful sign-in. Add tests at the production wiring boundary, including calls suppressed, not just pure policy helpers.
- **Device, open:** record build ID, route and light/dark baseline pairs per UI-BASELINE, 392 x 816 dp where approved. Check large text, keyboard, TalkBack action/result labels, Back, rotation, force-stop, removal twice, browser failure, and a delayed response after logout. Use only non-private captures. Record private cases as redacted outcomes without screenshots or dumps.
- **Live, open:** owner enters credentials manually only on an approved flow. Verify fresh sign-in, private read, restart without password, sign-out, restart again, then re-login. Confirm no prior member data after switching accounts if available. Verify challenge/rejection only when encountered, do not induce them. Compare the local Library before/after without recording contents. Mark unavailable cases blocked, not passed.
- Follow [contract decisions](PHASE-6.2-CONTRACTS.md) and [release acceptance](PHASE-6.2-ACCEPTANCE.md). Native membership remains NO-GO until the real journeys pass.
