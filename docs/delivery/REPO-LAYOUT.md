# Repository layout

| Path | Purpose |
|---|---|
| `android/app/` | Kotlin, Compose, manifest, resources, JNI shared library packaging and Android tests |
| `crates/litapp-core/`, `crates/litapp-ffi/` | Rust core, SQLite storage and JNI integration |
| `android/app/src/main/assets/` | Bundled endpoint defaults (`literotica_endpoints.json`), overridable via `filesDir/literotica_endpoints.json` |
| `.cache/` | Ignored local Gradle, Cargo target, temp, capture, and check artefacts kept inside `E:\tmp\literotica-app` |
| `tools/` | Build environment (`build_env.ps1`), native build (`build_native.ps1`), and device helper scripts |
| `docs/design/` | [Reset intent](../design/intent.reset.md), [canonical functional requirements](../design/REQUIREMENTS-RESET.md), architecture, account coverage, and the [canonical UI baseline](../design/UI-BASELINE.md) for selecting reference assets |
| `docs/delivery/` | Plan, backlog, readiness, evidence, toolchain and device checks |
| `.github/`, `.opencode/` | Existing automation and tool configuration; changes require the applicable approval |
| `AGENTS.md`, `LITEAPP-OPENCODE.md` | Project boundaries and workflow instructions |

The working root is `E:\tmp\literotica-app`. The Android app is the Gradle `:app` project. Machine-local settings are not tracked. See [Toolchain](TOOLCHAIN.md) to build.
