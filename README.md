# LitApp

LitApp is an unofficial native Android story reader for Literotica aligned with [Product intent](docs/design/intent.reset.md). Browse opens on A–Z Categories with Popular tags and Top/New/Random feeds, Search and Reader stay native with automatic resume, Library opens on Downloads with offline storage and SAF Backup & restore, and Account supports native `auth.literotica.com` sign-in (`AndroidKeyStore` encrypted JWT) for read-only published-story Activity and Website Lists while keeping site writes in the default phone browser.

Phases 1 to 4 are host-implemented and a signed Android candidate exists. Signed-device, live and recovery checks remain open. See [release readiness](docs/delivery/RELEASE-READINESS.md) for the current evidence, not a distribution approval.

**Next: Phase 5, Reading experience and reliability.** Start at P5-00.1 in the [backlog](docs/delivery/BACKLOG.md). Follow the [acceptance protocol](docs/delivery/PHASE-5-ACCEPTANCE.md) for offline integrity, discovery, progressive reading and series continuity.

- [Product intent](docs/design/intent.reset.md) and [functional requirements](docs/design/REQUIREMENTS-RESET.md)
- [Project guide](docs/design/START-HERE.md) and [canonical UI baseline](docs/design/UI-BASELINE.md)
- [Implementation plan](docs/delivery/IMPLEMENTATION-PLAN.md), [backlog](docs/delivery/BACKLOG.md) and [readiness](docs/delivery/READINESS.md)
- [Current evidence](docs/delivery/PROGRESS.md), [live phone checklist](docs/delivery/LIVE-PHONE-TEST-CHECKLIST.md) and [toolchain](docs/delivery/TOOLCHAIN.md)

Kotlin and Compose own app UI; the Rust core and SQLite own local reading data. See [project rules](AGENTS.md) and [local data recovery](docs/delivery/LOCAL-DATA-RECOVERY.md). Dual licensed under [MIT](LICENSE-MIT) or [Apache 2.0](LICENSE-APACHE-2.0).
