# Repository layout

| Path | Purpose |
|---|---|
| `android/app/` | Kotlin, Compose, manifest, resources, JNI shared library packaging and Android tests |
| `crates/litapp-core/`, `crates/litapp-ffi/` | Rust core, SQLite storage and JNI integration |
| `fixtures/`, `android/app/src/main/assets/` | Synthetic data and bundled reader assets; do not count them as live evidence |
| `tools/` | Native build and device helper scripts |
| `docs/design/` | [Reset intent](../design/intent.reset.md), [canonical functional requirements](../design/REQUIREMENTS-RESET.md), architecture, account coverage, and the [canonical UI baseline](../design/UI-BASELINE.md) for selecting reference assets |
| `docs/delivery/` | Plan, backlog, readiness, evidence, toolchain and device checks |
| `.github/`, `.opencode/` | Existing automation and tool configuration; changes require the applicable approval |
| `AGENTS.md`, `LITEAPP-OPENCODE.md` | Project boundaries and workflow instructions |

The working root is `E:\tmp\literotica-app`. The Android app is the Gradle `:app` project. Machine-local settings are not tracked. See [Toolchain](TOOLCHAIN.md) to build.
