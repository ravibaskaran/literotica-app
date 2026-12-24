# LitApp

Native Android story reader for Literotica. Browse, Search, Library and Account use Compose. Rust and SQLite own reading progress and offline data. This is an unofficial client.

**0.3.2 is a signed staging candidate for native member sign-in testing, not a distribution release.** It was installed in place on the owner's Poco handset and passed the native membership acceptance (login, Activity member read, Lists, sign-out, re-login, cold-restart guest) on the exact signed artifact. It implements [H-02 v2](docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md) SessionOnly (B) sign-in through `login`/`check`, a session-dependent Current Activity read and session-only member home, Activity and website Lists, with no password storage, no Remember option and no generic Control Panel action. Encrypted restart (A) is not included. Search now explains filtered unsupported media, local exclusions and hidden read results; Find in story preserves state, retries failed unchanged queries and bookmarking uses the current reading anchor with duplicate-safe feedback. Local backup is metadata-only in this build because no approved independent export-permission mechanism exists; downloads stay local and restore keeps existing local downloads. Multi-page downloads require trustworthy returned page positions and stay fail-closed, and unapproved position aliases no longer certify them. The remaining visual, accessibility, 200% font, landscape, backup/restore, offline and timing checks stay OPEN; REL-01 distribution approval is not granted.

| Need | Start here |
|---|---|
| Implement the next slice | [Order](docs/delivery/IMPLEMENTATION-PLAN.md) · [Acceptance criteria](docs/delivery/BACKLOG.md) |
| Check the build | [Evidence](docs/delivery/PROGRESS.md) · [Release checks](docs/delivery/READINESS.md) · [Toolchain](docs/delivery/TOOLCHAIN.md) |
| Understand product behaviour | [Intent](docs/design/intent.reset.md) · [Requirements](docs/design/REQUIREMENTS-RESET.md) · [Account](docs/design/ACCOUNT-COVERAGE.md) |
| Change the app | [Project rules](AGENTS.md) · [Architecture](docs/design/ARCHITECTURE.md) · [UI goals](docs/design/UI-GOALS.md) · [Visual references](docs/design/UI-BASELINE.md) |
| Check integration evidence | [Native authentication](docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md) · [Public reads and downloads](docs/delivery/PUBLIC-FOCUS-SOURCE.md) |
