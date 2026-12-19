# LitApp

LitApp is an unofficial native Android story reader for Literotica aligned with [Product intent](docs/design/intent.reset.md). Browse opens on A–Z Categories with Popular tags and Top/New/Random feeds, Search and Reader stay native with automatic resume, Library opens on Downloads with offline storage and SAF Backup & restore, and Account supports native `auth.literotica.com` sign-in (`AndroidKeyStore` encrypted JWT) for read-only published-story Activity and Website Lists while keeping site writes in the default phone browser.

RR-01 through RR-12 are implemented in code, including interactive pinned-origin Cloudflare verification (`CloudflareVerifyScreen.kt`). Handset verification on Poco X6 Pro (`KRTCNJXCR4JZ55OV`, debug APK `6EB02D2A8DA0C46255B0B10232F5EF1622BE15B490BD0EF59BFC56610D26CF1E`) passed public Browse/Search/Reader, RR-01 resume, Find-in-story jump, local lists, metadata-only SAF backup/restore, `/my/` browser handoff return, `392 x 816 dp` light/dark Reader and Find visuals, `200%` font reflow, true landscape Reader, and TalkBack labels. Still open before Launch V1: eligible live download/offline/removal E2E (needs a searchable downloadable work), owner Member Sign-In and live Cloudflare check, and release keystore signing (`RR-13`).

- [Product intent](docs/design/intent.reset.md) and [functional requirements](docs/design/REQUIREMENTS-RESET.md)
- [Project guide](docs/design/START-HERE.md) and [canonical UI baseline](docs/design/UI-BASELINE.md)
- [Implementation plan](docs/delivery/IMPLEMENTATION-PLAN.md), [backlog](docs/delivery/BACKLOG.md) and [readiness](docs/delivery/READINESS.md)
- [Current evidence](docs/delivery/PROGRESS.md), [live phone checklist](docs/delivery/LIVE-PHONE-TEST-CHECKLIST.md) and [toolchain](docs/delivery/TOOLCHAIN.md)

Kotlin and Compose own app UI; the Rust core and SQLite own local reading data. See [project rules](AGENTS.md) and [local data recovery](docs/delivery/LOCAL-DATA-RECOVERY.md). Dual licensed under [MIT](LICENSE-MIT) or [Apache 2.0](LICENSE-APACHE-2.0).
