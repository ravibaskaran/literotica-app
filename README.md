# LitApp

Native Android story reader for Literotica. Browse, Search, Library and Account use Compose. Rust and SQLite own reading progress and offline data. This is an unofficial client.

**0.4.0 is a signed testing candidate for the native UI and state-preservation pass, not a distribution release.** It adds source-verified rotation retention for in-memory app state, Material 3 palette mapping, tab/selection and 48dp accessibility fixes, large-text wrapping, IO-backed offline search with loading/error/retry, download progress, metadata-only backup copy reconciliation, Account loaded-state gating and an in-app-only challenge CTA. The 0.4.0 APK was host built and verified only and was not installed on the Poco during this pass; the latest device/live evidence remains 0.3.2, where the owner's Poco passed native SessionOnly (B) sign-in (login, Activity member read, Lists, sign-out, re-login, cold-restart guest) on the exact signed artifact. [H-02 v2](docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md) SessionOnly (B) remains in place: no password storage, no Remember option, no generic Control Panel action; encrypted restart (A) is not included. [UI-PROPOSAL-0.4.0.md](docs/design/UI-PROPOSAL-0.4.0.md) is a draft visual direction awaiting owner sign-off and is not implemented or binding. Multi-page downloads remain fail-closed on authoritative returned page positions. The remaining visual, accessibility, 200% font, landscape, TalkBack, rotation, backup/restore, offline, RD-01/RD-02 and timing checks stay OPEN; REL-01 distribution approval is not granted.

| Need | Start here |
|---|---|
| Implement the next slice | [Order](docs/delivery/IMPLEMENTATION-PLAN.md) · [Acceptance criteria](docs/delivery/BACKLOG.md) |
| Check the build | [Evidence](docs/delivery/PROGRESS.md) · [Release checks](docs/delivery/READINESS.md) · [Toolchain](docs/delivery/TOOLCHAIN.md) |
| Understand product behaviour | [Intent](docs/design/intent.reset.md) · [Requirements](docs/design/REQUIREMENTS-RESET.md) · [Account](docs/design/ACCOUNT-COVERAGE.md) |
| Change the app | [Project rules](AGENTS.md) · [Architecture](docs/design/ARCHITECTURE.md) · [UI goals](docs/design/UI-GOALS.md) · [Visual references](docs/design/UI-BASELINE.md) |
| Check integration evidence | [Native authentication](docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md) · [Public reads and downloads](docs/delivery/PUBLIC-FOCUS-SOURCE.md) |
