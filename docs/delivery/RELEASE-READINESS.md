# Release readiness

**Not yet a distribution release.** Use [Progress](PROGRESS.md) for the current fixture debug APK, checksum and verification. Android and eligible live integration are separate gates.

- The debug candidate passed fixture native navigation, dark Search/Advanced, offline reopen and explicit account browser handoff/return. TalkBack, large text, and signed-in read-only browser/session checks remain open.
- Verify upgrade and recovery on the intended signed release, including preservation of local data. Before a signing-channel switch verify export, import and restore.
- Verify a permitted live source before enabling guest fetch or media playback. Account data and member retention have their own gates.
- Verify a clean build, native packaging and alignment, signing and licensing before distribution. Separate owner decisions apply to publication and signing.
