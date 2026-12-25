# LitApp

**0.4.6 hardens [Listen](docs/delivery/BACKLOG.md)**, a native Android TextToSpeech Reader mode. Narrative speech is constrained to the system default speech engine (Android does not expose the bound engine); non-default engines are neutral-preview-only. Default source policy allows local Google narration and limits online/external narrative until source permission evidence exists. No bundled speech models, paid cloud TTS API or audio storage.

Native Android story reader for Literotica. Browse, Search, Library and Account use Compose. Rust and SQLite own reading progress and offline data. This is an unofficial client.

**0.4.6 / 16 is a signed testing candidate, not approved for distribution.** It implements the 0.4.5 audit remediation: continuous engine reuse across sentences and blocks, automatic online-to-approved-local failover on network loss, bounded retry/provider/elapsed failover with Retry reset, explicit consent persistence failure handling without auto-start, source-policy default protection for narrative text, system-default provider constraint with non-default neutral-preview-only, service ready/failure handshake and notification-disabled fail-closed, route watchdog, preview cancellation and 25 production-controller tests. Exact 0.4.6 has not been installed or device-tested (Poco disconnected at install attempt); 0.4.5 partial device evidence remains the latest device evidence. Multi-page downloads remain gated and backup is metadata-only. See [current evidence](docs/delivery/PROGRESS.md), [pending tickets](docs/delivery/TICKETS-0.4.4.md), [ranked backlog](docs/delivery/BACKLOG.md) and [implementation order](docs/delivery/IMPLEMENTATION-PLAN.md).

| Need | Start here |
|---|---|
| Implement the next slice | [Order](docs/delivery/IMPLEMENTATION-PLAN.md) · [Acceptance criteria](docs/delivery/BACKLOG.md) |
| Check the build | [Evidence](docs/delivery/PROGRESS.md) · [Release checks](docs/delivery/READINESS.md) · [Toolchain](docs/delivery/TOOLCHAIN.md) |
| Understand product behaviour | [Intent](docs/design/intent.reset.md) · [Requirements](docs/design/REQUIREMENTS-RESET.md) · [Account](docs/design/ACCOUNT-COVERAGE.md) |
| Change the app | [Project rules](AGENTS.md) · [Architecture](docs/design/ARCHITECTURE.md) · [UI goals](docs/design/UI-GOALS.md) · [Visual references](docs/design/UI-BASELINE.md) |
| Check integration evidence | [Native authentication](docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md) · [Public reads and downloads](docs/delivery/PUBLIC-FOCUS-SOURCE.md) |
