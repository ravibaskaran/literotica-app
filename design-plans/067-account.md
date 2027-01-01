# AUTH67 | Retain a valid saved session and make expiry easy to recover from

Written against: `de656b0eb83935469f64041fb36b9a4e27acbdb3` (0.6.6/41). Target 0.6.7/42, planned, not implemented. Kotlin paths below are relative to `android/app/src/main/java/com/litapp/`.

## Evidence chain

0.6.6 delayed visible success until save completion. A private fresh login passed two immediate restarts. That does not test long-lived validity. `core/TokenVault.kt` retains an encrypted session token (JWT), user ID, username and expiry, not a renewable password. `account/NativeAuthOrchestrator.kt` and `ui/AppState.kt` revalidate via an approved member read. Inspect `account/MemberSessionPolicy.kt`, the activation gate, coordinator and vault owner together: a local expiry is not evidence of server rejection, but a stale credential cannot be used. No supported refresh contract was verified in project evidence or public first-party documentation. Absence of documentation is not proof that renewal is impossible.

## Design decision

Make **Save my login** truthful: “Keep me signed in on this device while my session is valid. If it expires, you can use your password manager.” Do not promise indefinite login. Keep it opt-in. Never export browser cookies, persist a password in LitApp, collect clearance, revive an expired token, invent refresh endpoints or silently replay credentials. A cookie is also subject to server expiry. No relaxation of pinned-origin policy.

## Reuse and changes

1. Trace startup, foreground and private dispatch through the current candidate check and `verifyMemberSession`. Test with fake clocks, synthetic credentials, fake vault and fake member transport. Prove the branch, not a guessed TTL. Keep internal reasons separate from sanitized UI text. No telemetry or recording tokens, identifiers, personal timestamps, payloads or private history.
2. Valid saved session → recheck once; unlock private data only on verified success. Transient network, timeout, rate limit, challenge or temporary key-store issues → lock private views, retain the record and show appropriate retry/manual verification. A single denied section is not a global logout. Distinguish malformed storage, clock changes and unavailable storage. Clear a genuinely invalid/expired credential per existing policy, confirmed identity rejection, explicit removal or sign-out, never Library. Preserve pending-clear, generation and stale-callback fences; never restore a stale identity after logout. Surface failure to save as session-only. Recheck any inconsistency between advisory local policy and actual dispatch without accepting expired tokens.
3. In `ui/LiveAccountScreen.kt` use Compose Autofill semantics for username and current password on the native form. Prefer existing platform support, not a new library. A user-selected password manager may offer credentials for this app. Require a user action to submit, preserve manual entry and cancellation, keep save consent separate and unchecked by default. Never trigger sign-in on fill, screen recreation or retry. Preserve form clearing, no secret serialization/logging and the single-send guard. If Android Credential Manager is a better supported option, document the dependency before adding it and provide equivalent cancel/no-provider behavior. Do not claim Literotica web credentials are automatically available to this app.
4. Only a documented, authorized first-party renewal contract could justify future automatic renewal. Record it as separate proposed scope with endpoint, grant, revocation, rotation, expiry and test evidence; no new network permission or probing in 0.6.7. Ship the selected assisted sign-in fallback without waiting for such a contract.

## Scope and validation

NATIVE-GUEST 29, NATIVE-ACCOUNT 29–33 and RECOVERY 36–38 per the baseline. Test expiry boundary just before/at/after, valid reboot restore, offline then recovery, one section denial, rejection, opt-out, save failure, cancel, no manager, no match, stale completion and data preservation. Keep real credentials with the owner on the phone. Report no confirmed reproduction if none. Do not use actual device clock manipulation or force a real logout to simulate expiry.

Research: [JWT expiry, RFC 7519 §4.1.4](https://www.rfc-editor.org/rfc/rfc7519.html#section-4.1.4), [Compose Autofill](https://developer.android.com/develop/ui/compose/text/autofill), [Android website credential association](https://developer.android.com/identity/credential-manager/prerequisites). Cross-site sharing needs website cooperation; ordinary on-device password-manager suggestions depend on the provider.

Run `./gradlew.bat :app:testDebugUnitTest --offline --max-workers=1` from the project root with `tools/build_env.ps1` dot-sourced. Require passing relevant tests, then follow the [release plan](../docs/delivery/UX-0.6.7.md) for exact-build checks. Compare the named [baseline](../docs/design/UI-BASELINE.md) pairs at 392 × 816 dp, light/dark and 150% font. Missing views stay unverified.
