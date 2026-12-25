# LitApp

**0.4.5 adds [Listen](docs/delivery/BACKLOG.md)**, a native Android TextToSpeech Reader mode using Google's Android network voice first when approved, local voices and user-approved external engines in fallback order. No bundled speech models, paid cloud TTS API or audio storage.

Native Android story reader for Literotica. Browse, Search, Library and Account use Compose. Rust and SQLite own reading progress and offline data. This is an unofficial client.

**0.4.5 / 15 is a signed testing candidate, not approved for distribution.** It implements Listen LS-01..LS-11 on top of 0.4.4 (cleanup, P0 account intent fixes and nine reader epics) and the approved [visual baseline](docs/design/UI-BASELINE.md). Listen local-only playback, consent/local-only controls, Pause/Resume/Stop and generic foreground media notification were exercised on the Poco alongside SessionOnly sign-in, Activity/Lists, sign-out and cold-restart guest. External engines, online preview, lock-screen/headset, audio routes, timers, failure injection and full accessibility/visual acceptance remain open. Multi-page downloads remain gated and backup is metadata-only. See [current evidence](docs/delivery/PROGRESS.md), [pending tickets](docs/delivery/TICKETS-0.4.4.md), [ranked backlog](docs/delivery/BACKLOG.md) and [implementation order](docs/delivery/IMPLEMENTATION-PLAN.md).

| Need | Start here |
|---|---|
| Implement the next slice | [Order](docs/delivery/IMPLEMENTATION-PLAN.md) · [Acceptance criteria](docs/delivery/BACKLOG.md) |
| Check the build | [Evidence](docs/delivery/PROGRESS.md) · [Release checks](docs/delivery/READINESS.md) · [Toolchain](docs/delivery/TOOLCHAIN.md) |
| Understand product behaviour | [Intent](docs/design/intent.reset.md) · [Requirements](docs/design/REQUIREMENTS-RESET.md) · [Account](docs/design/ACCOUNT-COVERAGE.md) |
| Change the app | [Project rules](AGENTS.md) · [Architecture](docs/design/ARCHITECTURE.md) · [UI goals](docs/design/UI-GOALS.md) · [Visual references](docs/design/UI-BASELINE.md) |
| Check integration evidence | [Native authentication](docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md) · [Public reads and downloads](docs/delivery/PUBLIC-FOCUS-SOURCE.md) |
