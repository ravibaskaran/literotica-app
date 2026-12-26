# LitApp

**0.4.7 extends [Listen](docs/delivery/BACKLOG.md) hardening and native-first Account/reader/QA cleanup**, a native Android TextToSpeech Reader mode. Narrative speech is limited to local system-default Google voices; online/external voices are neutral-preview-only while source permission is unrecorded. No bundled speech models, paid cloud TTS API or audio storage.

Native Android story reader for Literotica. Browse, Search, Library and Account use Compose. Rust and SQLite own reading progress and offline data. This is an unofficial client.

**0.4.7 / 17 is a signed testing candidate, not approved for distribution.** It fixes the 0.4.5 Listen audit findings, adds native-first Account navigation/scroll/index/session isolation (MX-01..04), LEAN-01/02 cleanup and FAST-02 test consolidation, and measures FAST-01 loop feedback (169 of 930 cases, 81.8% fewer; wall time unchanged due Gradle startup overhead). 0.4.7 was installed in place on the Poco with matching digest and preserved Library; partial neutral/guest device checks passed (Reader opens, local-only Listen settings/neutral local preview tapped, guest Account shell), while signed-in MX/Activity/Lists and full Listen/device acceptance remain OPEN. Multi-page downloads remain gated and backup is metadata-only. See [current evidence](docs/delivery/PROGRESS.md), [pending tickets](docs/delivery/TICKETS-0.4.4.md), [ranked backlog](docs/delivery/BACKLOG.md) and [implementation order](docs/delivery/IMPLEMENTATION-PLAN.md).

| Need | Start here |
|---|---|
| Implement the next slice | [Order](docs/delivery/IMPLEMENTATION-PLAN.md) · [Acceptance criteria](docs/delivery/BACKLOG.md) |
| Check the build | [Evidence](docs/delivery/PROGRESS.md) · [Release checks](docs/delivery/READINESS.md) · [Toolchain](docs/delivery/TOOLCHAIN.md) |
| Understand product behaviour | [Intent](docs/design/intent.reset.md) · [Requirements](docs/design/REQUIREMENTS-RESET.md) · [Account](docs/design/ACCOUNT-COVERAGE.md) |
| Change the app | [Project rules](AGENTS.md) · [Architecture](docs/design/ARCHITECTURE.md) · [UI goals](docs/design/UI-GOALS.md) · [Visual references](docs/design/UI-BASELINE.md) |
| Check integration evidence | [Native authentication](docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md) · [Public reads and downloads](docs/delivery/PUBLIC-FOCUS-SOURCE.md) |
