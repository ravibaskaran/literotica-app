# LitApp

LitApp is an unofficial, WebView-free Android reader. Browse opens on Categories, Search and Reader stay native, and Library opens on Downloads. Guest content is bundled sample data until a live source is verified. Account opens in the phone browser; returning never shares the site's session with LitApp.

- [Project guide](docs/design/START-HERE.md) and [canonical UI baseline](docs/design/UI-BASELINE.md)
- [Implementation plan](docs/delivery/IMPLEMENTATION-PLAN.md), [backlog](docs/delivery/BACKLOG.md) and [readiness](docs/delivery/READINESS.md)
- [Current evidence](docs/delivery/PROGRESS.md), [live phone checklist](docs/delivery/LIVE-PHONE-TEST-CHECKLIST.md) and [toolchain](docs/delivery/TOOLCHAIN.md)

Kotlin and Compose own app UI; the Rust core and SQLite own local reading data. See [project rules](AGENTS.md) and [local data recovery](docs/delivery/LOCAL-DATA-RECOVERY.md). Dual licensed under [MIT](LICENSE-MIT) or [Apache 2.0](LICENSE-APACHE-2.0).
