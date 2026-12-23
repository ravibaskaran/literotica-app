# LitApp

LitApp is an unofficial native Android story reader for Literotica aligned with [Product intent](docs/design/intent.reset.md). Browse opens on A–Z Categories with Popular tags and Top/New/Random feeds, Search and Reader stay native with automatic resume, Library opens on Downloads with offline storage and SAF Backup & restore, and Account supports native `auth.literotica.com` sign-in (`AndroidKeyStore` encrypted JWT) for read-only published-story Activity and Website Lists while keeping site writes in the default phone browser.

Phase 5 is host-verified and packaged. Signed-device, performance and live acceptance remain open. See [release readiness](docs/delivery/RELEASE-READINESS.md).

**Next: Phase 6, Member experience and product maturity.** Begin with [P6-00.1](docs/delivery/BACKLOG.md). See the [authenticated walkthrough](docs/design/ACCOUNT-COVERAGE.md) and [OpenCode handoff](docs/delivery/PHASE-6-OPENCODE.md).

- [Product intent](docs/design/intent.reset.md) and [functional requirements](docs/design/REQUIREMENTS-RESET.md)
- [Project guide](docs/design/START-HERE.md) and [canonical UI baseline](docs/design/UI-BASELINE.md)
- [Implementation plan](docs/delivery/IMPLEMENTATION-PLAN.md), [backlog](docs/delivery/BACKLOG.md) and [readiness](docs/delivery/READINESS.md)
- [Current evidence](docs/delivery/PROGRESS.md), [live phone checklist](docs/delivery/LIVE-PHONE-TEST-CHECKLIST.md) and [toolchain](docs/delivery/TOOLCHAIN.md)

Kotlin and Compose own app UI; the Rust core and SQLite own local reading data. See [project rules](AGENTS.md) and [local data recovery](docs/delivery/LOCAL-DATA-RECOVERY.md). Dual licensed under [MIT](LICENSE-MIT) or [Apache 2.0](LICENSE-APACHE-2.0).
