# Candidate evidence

**0.3.0 / versionCode 7, com.litapp, arm64-v8a, source commit 929e98d2d5bc7f2fd89fe9438c845578504335fc plus documentation updates. Guest-only testing candidate, not release-ready.** No newer APK is implied by a documentation change.

## Host

- Recorded build: `cargo fmt --all -- --check` passed; `cargo test --workspace --locked --offline` passed 92 tests; `cargo clippy --workspace --all-targets --locked --offline` passed with 0 warnings.
- Native: rebuilt `aarch64-linux-android` from the recorded source with `--locked --offline`; all 3 LOAD segments align to `0x4000`; JNI export `Java_com_litapp_core_Native_call` verified; packaged library hash matches the rebuilt file.
- Android: offline `:app:testDebugUnitTest :app:lintDebug :app:assembleDebug :app:lintVitalRelease :app:minifyReleaseWithR8 :app:assembleRelease` passed. JUnit: 66 suites, 579 tests (0 failures, 0 errors, 0 skipped). Lint: 0 errors, 21 warnings, 33 hints.
- Remaining lint warnings are explainable: 17 UseKtx mechanical KTX suggestions, OldTargetApi (target 36 deliberate), ChromeOsAbiSupport (x86_64 deliberately excluded, arm64-v8a only), DataExtractionRules (legacy `allowBackup=false` deliberate), ObsoleteSdkInt (v26 mipmap qualifier at minSdk 26). Hints are 33 AutoboxingStateCreation suggestions. Synchronous TokenVault commits are annotated with a reason because durability is required, not switched to asynchronous writes.
- Signed artifact: `.cache/release/litapp-0.3.0-arm64-v8a-signed.apk`, 4,255,550 bytes, 16 KiB zipaligned and apksigner verified (v2/v3, signer matches prior releases). Preserve this file, its mapping files and checksums.
- APK SHA-256: `BD4E9D5B0C91BA2CB0F5620A42B176C70CF1EECE723C343BE9DAE25F5787DF0B`
- Signer SHA-256: `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`
- Packaged liblitapp_ffi.so SHA-256: `D639E5E5CC8AE31C2EB9250B77508CEDD7D215A2807B66BA894445846F34E1C2`
- R8 mapping preserved at `.cache/release/litapp-0.3.0-mapping.txt` and `.cache/release/litapp-0.3.0-mapping.prt`; checksums at `.cache/release/litapp-0.3.0-checksums.txt`.
- Prior candidates preserved untouched: 0.2.4 at `.cache/release/native-auth-0.2.4-litapp-arm64-v8a-signed.apk` and `.cache/release/litapp-arm64-v8a-signed.apk` (4,251,454 bytes, SHA-256 `26E213CB1BED99674292A93DC5FE800DC134A01F3A8A604E4FEFB36F3A6A3484`); 0.2.3 at `.cache/release/phase6.2-account-litapp-arm64-v8a-signed.apk` (`343F9CCEC312C9EB44814642F893D38D78630C2B327426EF86ED0D43486ABECB`); Phase 4 baseline at `.cache/baseline/phase4-litapp-arm64-v8a-signed.apk` (`3A8401A96D3674B6D1CEDA201E20397199C489B5D9A5571EF4A5A82799B717DF`).

## What is reachable

Guest Browse, shared Search, Reader, Library, local backup and browser handoff are implemented. Native authentication hardening for NA-02 through NA-05 is implemented and host tested, now including a process-scoped session-state controller so a section-401 quarantine survives Activity recreation without promoting Verified or fetching private content, one verification decision across fresh sign-in/foreground retry/cold restore with distinct transport capabilities, explicit opt-in before any Persistent save, no vault write in SessionOnly/opt-out, and failed-save warning plus credential presence persisting across rotation. Local backup requires independent per-work/revision export permission before including story text; unknown permission keeps metadata and local reading, imported flags never grant permission, and exclusion counts are split by permission/count/validation/size. Multi-page downloads fail closed in both queue and full-fetch paths when authoritative returned positions are absent or inconsistent; single-page handling is preserved. Dead vault/parser APIs were removed and overlapping account/backup tests consolidated without dropping distinct race, migration or permission scenarios.

**Authentication is reachable as neither A nor B.** Production remains `Unavailable` and fail-closed because no approved independent fresh identity verifier and no password-free restart proof exist. SessionOnly (B) and Persistent (A) paths are implemented only behind fail-closed gates and have no activated production verifier; the 0.3.0 AppState/Compose runtime journey and all device/live checks remain open.

Multi-page downloads are disabled pending authoritative position evidence (DL-01). The shared resolver and debug-only structural observer exist; the real response contract is still unknown.

## Device and live

No 0.3.0 device, live member or eligible multi-page pass recorded. Earlier public endpoint observations, browser walkthrough and metadata-only backup rehearsal are context only. No measured Reader speedup. See [release checks](READINESS.md).

For the next candidate replace this snapshot, retaining unresolved gates. Record build hash, scenario, environment, outcome and sanitized evidence location. Do not append old release logs.
