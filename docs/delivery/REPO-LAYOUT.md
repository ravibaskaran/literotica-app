# Repository layout

Recorded 8 December 2026, after story E0-S01. The canonical design handoff now lives under `docs/design/`.

## Playbook map against the checkout

| Path | Contents | Status |
|---|---|---|
| Repository root | Gradle entry point and wrapper, README, AGENTS.md, .gitignore, the playbook, root project configuration | Partly present: README.md, AGENTS.md, .gitignore, the playbook and `opencode.json` exist; the Gradle entry point and wrapper arrive with E0-S05 and E0-S07 |
| `android/app/` | Kotlin and Compose app, resources, unit and instrumented tests | Planned (E0-S07 onward) |
| `android/core-bridge/` | FFI bindings integration and DTO mapping | Planned (E0-S09) |
| `android/baselineprofile/` | Baseline Profile module | Planned (E6-S07) |
| `Cargo.toml`, `Cargo.lock`, `crates/litapp-core/`, `crates/litapp-ffi/` | Rust workspace, core and FFI crates | Planned (E0-S06) |
| `docs/design/` | Canonical extracted handoff: the five specs, `UI-Reference.pdf`, `Preview.png`, `exports/` and all indexed `screens/` | **Present** (E0-S01) |
| `docs/delivery/` | Implementation plan, backlog, readiness report, repo layout, progress | **Present** |
| `fixtures/`, `tools/` | Shared sanitized fixtures and checked-in development scripts | Planned |
| `.opencode/`, `.github/` | Project agents and repository automation | `.opencode/` present; `.github/` planned (E0-S12) |

## Divergences from the playbook map

1. **Project path.** The playbook's opening line and its Catch-up prompt say `E:\tmp\liteapp`. The real project root is `E:\tmp\literotica-app`. The playbook file is left untouched; this record and the root README carry the correction.
2. **Handoff location.** The handoff sat at the repository root with `exports/` and `screens/` beside it. Story E0-S01 moved all of it to `docs/design/`, so every render path in the planning documents is now relative to `docs/design/`.
3. **Bridge technology.** The plan left the choice between UniFFI and a hand-written JNI surface to spike S2 (decision D-3). The first build uses a single hand-written JNI entry point, because the surface is small and this avoids the bindgen, JNA and R8 unknowns. See `docs/delivery/PROGRESS.md` for the entry.

## Files that stay at the root

`LITEAPP-OPENCODE.md` (the playbook), `opencode.json`, `.opencode/`, `README.md`, `AGENTS.md`, `.gitignore`, and later the Gradle entry point and wrapper.
