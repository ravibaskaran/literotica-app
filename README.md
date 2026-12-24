# LitApp

LitApp is an unofficial native Android story reader for Literotica. Browse, Search, Reader and the Downloads-first Library remain available to guests. The 0.2.3 beta locks native member views because identity verification is unavailable. Multi-page offline saving requires verified returned positions.

**Next: Account recovery.** [Audit](docs/delivery/ACCOUNT-UX-AUDIT.md) · [Plan](docs/delivery/IMPLEMENTATION-PLAN.md) · [Stories](docs/delivery/BACKLOG.md) · [OpenCode handoff](docs/delivery/ACCOUNT-UX-OPENCODE.md). Phase 6.2 release gates remain open.

See [release readiness](docs/delivery/RELEASE-READINESS.md) for remaining gates. No distribution approval.

- [Product intent](docs/design/intent.reset.md) and [functional requirements](docs/design/REQUIREMENTS-RESET.md)
- [Project guide](docs/design/START-HERE.md) and [canonical UI baseline](docs/design/UI-BASELINE.md)
- [Implementation plan](docs/delivery/IMPLEMENTATION-PLAN.md), [backlog](docs/delivery/BACKLOG.md) and [readiness](docs/delivery/READINESS.md)
- [Current evidence](docs/delivery/PROGRESS.md), [live phone checklist](docs/delivery/LIVE-PHONE-TEST-CHECKLIST.md) and [toolchain](docs/delivery/TOOLCHAIN.md)

Kotlin and Compose own app UI; the Rust core and SQLite own local reading data. See [project rules](AGENTS.md) and [local data recovery](docs/delivery/LOCAL-DATA-RECOVERY.md). Dual licensed under [MIT](LICENSE-MIT) or [Apache 2.0](LICENSE-APACHE-2.0).
