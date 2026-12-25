# LitApp

Native Android story reader for Literotica. Browse, Search, Library and Account use Compose. Rust and SQLite own reading progress and offline data. This is an unofficial client.

**0.4.4 / 14 is a host-built signed testing candidate, not installed or approved for distribution.** It adds the 0.4.4 cleanup pass (deduplicated Library shelves, dead-helper removal and ticket evidence) on top of the 0.4.3 P0 account intent fixes and nine reader epics (RC, FN, TY, LB, DS, JR, IN) and the approved [visual baseline](docs/design/UI-BASELINE.md). SessionOnly login was last exercised live on 0.3.2; 0.4.4 device/live acceptance is open. Multi-page downloads remain gated and backup is metadata-only. See [current evidence](docs/delivery/PROGRESS.md), [pending tickets](docs/delivery/TICKETS-0.4.4.md), [ranked audit fixes and nine reader epics](docs/delivery/BACKLOG.md) and [implementation order](docs/delivery/IMPLEMENTATION-PLAN.md).

| Need | Start here |
|---|---|
| Implement the next slice | [Order](docs/delivery/IMPLEMENTATION-PLAN.md) · [Acceptance criteria](docs/delivery/BACKLOG.md) |
| Check the build | [Evidence](docs/delivery/PROGRESS.md) · [Release checks](docs/delivery/READINESS.md) · [Toolchain](docs/delivery/TOOLCHAIN.md) |
| Understand product behaviour | [Intent](docs/design/intent.reset.md) · [Requirements](docs/design/REQUIREMENTS-RESET.md) · [Account](docs/design/ACCOUNT-COVERAGE.md) |
| Change the app | [Project rules](AGENTS.md) · [Architecture](docs/design/ARCHITECTURE.md) · [UI goals](docs/design/UI-GOALS.md) · [Visual references](docs/design/UI-BASELINE.md) |
| Check integration evidence | [Native authentication](docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md) · [Public reads and downloads](docs/delivery/PUBLIC-FOCUS-SOURCE.md) |
