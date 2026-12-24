# LitApp development playbook

Work from `E:\tmp\literotica-app`. Follow [project rules](AGENTS.md). This playbook describes the workflow; it does not authorize installing tooling, changing configuration, using the phone, committing, pushing, or acting on a live account without approval.

## Start

1. Read the [reset product intent](docs/design/intent.reset.md) and [canonical functional requirements](docs/design/REQUIREMENTS-RESET.md). Keep [architecture](docs/design/ARCHITECTURE.md), [UI goals](docs/design/UI-GOALS.md), the [canonical UI baseline](docs/design/UI-BASELINE.md), and [account coverage](docs/design/ACCOUNT-COVERAGE.md) authoritative for their own boundaries. The reset does not authorize live access, a visual redesign, or distribution.
2. Read [implementation plan](docs/delivery/IMPLEMENTATION-PLAN.md), [backlog](docs/delivery/BACKLOG.md), [readiness](docs/delivery/READINESS.md), [native authentication evidence](docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md) and [verified progress](docs/delivery/PROGRESS.md).
3. Check the working tree and installed toolchain. Pick the first authorized and unblocked story. Preserve existing local changes.

## Deliver one slice

1. Confirm the story, dependencies and evidence. For UI work, select the reference pair only from the canonical UI baseline and check the target size. A gated target or site-owned example does not pass device verification.
2. Implement the smallest change. Keep the app free of embedded WebView for normal browsing, search, reading and account management. Public reads use the documented JSON adapter in [Public source](docs/delivery/PUBLIC-FOCUS-SOURCE.md); no HTML scraping or invented endpoints. Native account transport exists only behind the fail-closed gate in [Native evidence](docs/delivery/NATIVE-INTEGRATION-EVIDENCE.md); production stays Unavailable until approved independent identity proof, read scope and (for A) restart proof exist. Browser handoff proves nothing about app access and transfers no session. No site writes, password storage, credential replay or browser cookie import.
3. Multi-page offline downloads require authoritative returned page positions or an approved revision-bound equivalent. Without that evidence, keep DL-01 blocked and ordinary reading/single-page handling working.
4. Run the relevant checks from [Toolchain](docs/delivery/TOOLCHAIN.md). Record host, device and live evidence separately. Use fixtures only for isolated host checks, never as live acceptance.
5. Update the story's status and current evidence. State exactly what remains untested. Ask before editing instruction or configuration files, using the phone, or changing a shared system.

## Stop conditions

- No supported public source, authorization contract, required account capability, or verified device baseline: mark the dependent work blocked. Continue only independent authorized work.
- Do not bypass denial or challenges, inspect or copy embedded private data, or save credentials, cookies, tokens or account activity in logs.
- When the owner requests a handoff, point to [current readiness](docs/delivery/READINESS.md) and [the implementation handoff](docs/delivery/HANDOFF.md), not a previous rollout.
