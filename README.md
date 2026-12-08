# litapp

An unofficial Android reader for the Literotica catalogue, built with Kotlin, Jetpack Compose and a Rust core.

Dual licensed under MIT (`LICENSE-MIT`) and Apache 2.0 (`LICENSE-APACHE-2.0`), at your option.

## Where things are

| Path | Contents |
|---|---|
| `docs/design/` | The canonical design handoff: `INTENT.md`, `ARCHITECTURE.md`, `UI-GOALS.md`, `ACCOUNT-COVERAGE.md`, `START-HERE.md`, `UI-Reference.pdf`, `exports/` and all 82 indexed renders under `screens/`. This is the binding UI baseline. |
| `docs/delivery/` | The implementation plan, backlog, readiness report, repository layout, progress log and handoff prompt. Start with `IMPLEMENTATION-PLAN.md`. |
| `LITEAPP-OPENCODE.md` | The development playbook: phases, working agreement, UI baseline rules and the private GitHub sync procedure. |
| `.opencode/` | Project-local agent wiring. |

## Working rules

- The project root is `E:\tmp\literotica-app`. The playbook text says `E:\tmp\liteapp`; see `docs/delivery/REPO-LAYOUT.md`.
- Every user-visible change names its screen index ID and its paired light and dark renders from `docs/design/screens/` before implementation, and records the comparison afterwards.
- Host, device and live evidence are separate. Never claim a device or live check from reading code.
- The app never handles site credentials, cookies or challenge clearance. Sign-in and every account mutation stay in the browser.
- No secrets in the repository. Local tool locations and tokens stay out of tracked files.

## Current status

Planning is complete through readiness. Implementation starts with the build baseline; see `docs/delivery/PROGRESS.md` for the log.
