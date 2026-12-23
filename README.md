# LitApp

LitApp is an unofficial native Android story reader for Literotica aligned with [Product intent](docs/design/intent.reset.md). Browse opens on A–Z Categories with Popular tags and Top/New/Random feeds, Search and Reader stay native with automatic resume, Library opens on Downloads with offline storage and SAF Backup & restore, and Account supports native `auth.literotica.com` sign-in (`AndroidKeyStore` encrypted JWT) for read-only published-story Activity and Website Lists while keeping site writes in the default phone browser.

Phase 6.1 version 0.2.1 is a signed beta candidate. Host hardening is complete; H-02 identity verification remains blocked and real-device acceptance is pending. See [release readiness](docs/delivery/RELEASE-READINESS.md).

**Current: Phase 6.1 hardening and handset acceptance.** [Plan](docs/delivery/IMPLEMENTATION-PLAN.md) · [H-01 to H-09](docs/delivery/BACKLOG.md) · [Acceptance](docs/delivery/PHASE-6.1-ACCEPTANCE.md) · [OpenCode handoff](docs/delivery/PHASE-6.1-OPENCODE.md).

- [Product intent](docs/design/intent.reset.md) and [functional requirements](docs/design/REQUIREMENTS-RESET.md)
- [Project guide](docs/design/START-HERE.md) and [canonical UI baseline](docs/design/UI-BASELINE.md)
- [Implementation plan](docs/delivery/IMPLEMENTATION-PLAN.md), [backlog](docs/delivery/BACKLOG.md) and [readiness](docs/delivery/READINESS.md)
- [Current evidence](docs/delivery/PROGRESS.md), [live phone checklist](docs/delivery/LIVE-PHONE-TEST-CHECKLIST.md) and [toolchain](docs/delivery/TOOLCHAIN.md)

Kotlin and Compose own app UI; the Rust core and SQLite own local reading data. See [project rules](AGENTS.md) and [local data recovery](docs/delivery/LOCAL-DATA-RECOVERY.md). Dual licensed under [MIT](LICENSE-MIT) or [Apache 2.0](LICENSE-APACHE-2.0).
