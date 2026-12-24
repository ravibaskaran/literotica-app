# Candidate evidence

**0.2.4 / versionCode 6, com.litapp, arm64-v8a, source commit 5b7879e (based on e41fbd9) plus this evidence update. Not release-ready.** No newer APK is implied by a documentation change.

## Host

- Recorded build: Rust formatting passed, 84 workspace tests passed. Offline Android unit tests, debug lint/assembly, release lint/R8 and release assembly passed. JUnit: 63 suites, 561 tests (0 failures, 0 errors, 0 skipped). Lint: 0 errors, 28 warnings, 33 hints. These are not runtime login tests.
- Signed artifact: `.cache/release/native-auth-0.2.4-litapp-arm64-v8a-signed.apk` (copy `.cache/release/litapp-arm64-v8a-signed.apk`), 4,251,454 bytes, 16 KiB alignment and apksigner verified. Preserve this copy.
- APK SHA-256: `26E213CB1BED99674292A93DC5FE800DC134A01F3A8A604E4FEFB36F3A6A3484`
- Signer SHA-256: `97890d7f49677185018ed97716fa983a5df2a7aa8ed2505c37d4d1f14a94eaa0`
- Packaged liblitapp_ffi.so SHA-256: `C02E90A4FE1D4E4902635320B86432CEDF29E64CAF713CE37C25715456517C66`
- Prior 0.2.3 candidate preserved at `.cache/release/phase6.2-account-litapp-arm64-v8a-signed.apk` (4,251,454 bytes, SHA-256 `343F9CCEC312C9EB44814642F893D38D78630C2B327426EF86ED0D43486ABECB`), untouched.

## What is reachable

Guest Browse, shared Search, Reader, Library, local backup and browser handoff are implemented. Native authentication hardening for NA-02 through NA-05 is implemented and host tested: fresh versus restore capability split, candidate verification before promotion/saving, strict candidate expiry and JWT parsing, per-attempt cookie isolation, durable versus physical sign-out cleanup, session-only memory holder and production-boundary orchestration/transport/vault/account-state tests.

**Authentication is reachable as neither A nor B.** Production remains `Unavailable` and fail-closed because no approved independent fresh identity verifier and no password-free restart proof exist. SessionOnly (B) and Persistent (A) paths are implemented only behind fail-closed gates and have no activated production verifier; NA-05's full AppState/Compose runtime journey and all device/live checks remain open.

Both download paths reject missing multi-page position evidence. The shared resolver and debug-only structural observer exist; the real response contract is still unknown.

## Device and live

No signed 0.2.4 device, live member or eligible multi-page pass recorded. Earlier public endpoint observations, browser walkthrough and metadata-only backup rehearsal are context only. No measured Reader speedup. See [release checks](READINESS.md).

For the next candidate replace this snapshot, retaining unresolved gates. Record build hash, scenario, environment, outcome and sanitized evidence location. Do not append old release logs.
