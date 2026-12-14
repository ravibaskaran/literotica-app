# Android architecture

Compose owns UI and navigation; Rust owns domain logic and local persistence; SQLite owns durable reading data. [Requirements Reset](REQUIREMENTS-RESET.md) defines Launch V1; [Readiness](../delivery/READINESS.md) distinguishes build behavior from unapproved integration targets.

| Component | Responsibility | Boundary |
|---|---|---|
| Native Browse, Search and Reader | Shared story Search, category feeds, public discovery, Reader, local resume and native Back state | Today's build is fixture-only. Live public paths require verified source permission and explicit network/rule review. |
| Phone browser | Official Account UI, credentials, recovery and future confirmed verification | Explicit tap only to pinned destinations. Back is not authentication. Do not reuse browser sessions, copy post-login content, inject scripts or embed a browser. An existing browser profile remains browser-owned. |
| Future member adapter | Independently verified native identity plus the approved read scopes for narrow Activity and Lists | Scope reads by account, ignore stale responses on expiry or switch, and keep raw private payloads out of device data, diagnostics and backup. No current native member session and no launch site writes. |
| Rust, JNI and SQLite | Stable work identities, text anchors, history/local lists, verified download revisions, validation and restore transaction | Kotlin sends typed JSON through JNI. Store only allowed device data. App-private local storage does not confer network, retention or export authority. |
| Backup and offline | Compose document-picker flow; validated Rust format and atomic SQLite restore | Ready for local fixture development. Export only permitted copies; preserve the last valid generation on refresh failure. Backup and browser sign-out are unrelated. |
| Media | Existing audio/poetry data and fixtures retained | No production media routes or live retention commitment in Launch V1. |

A supported native authorization return is a future verified contract, not an inferred browser redirect. Do not intercept website links or treat browser UI behavior as proof of support. Authenticated acquisition, retention and export are separately approved even when reading is allowed. [Recovery](LIVE-FIRST-OFFLINE-FLOW.md) defines failure behavior; [Member reading](MEMBER-READING-V1.md) defines offline copy rules.
