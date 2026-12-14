# Account coverage

**Today:** `LiveAccountScreen.kt` supports native `auth.literotica.com` sign-in (`TokenVault` AES-GCM encrypted JWT in `AndroidKeyStore`, with passwords kept strictly in-memory for the sign-in request), read-only published-story Activity (`Current` / `Archive`), and searchable/paginated read-only Website Lists, alongside an explicit pinned browser link (`https://www.literotica.com/my/`) for site writes, registration, recovery, and account changes.

| Capability | Launch V1 contract & current implementation |
|---|---|
| Credentials, sign-in prompt, verification, recovery, site logout | Native sign-in (`auth.literotica.com`) obtains a JWT without saving passwords to disk; registration, password recovery, and control-panel mutations stay on `literotica.com` in the browser. |
| Activity | Authorized reads only: current and archived published-story events, with pagination and refresh. Not the website's full activity surface. |
| Website Lists | Authorized read-only index and searchable, paginated entries. A read scope never enables membership or list writes. |
| Creator, Following, profile, notifications and mutations | Website-only, including publishing, feedback and list edits. No first-release native coverage. |
| Local Library | Device lists, bookmarks, positions and retained eligible copies are separate from site data. Sign-out or expiry never erases them. Backups do not contain account feed/list responses. |

RR-08 and RR-11 in the [backlog](../delivery/BACKLOG.md) define evidence and acceptance. If authorization is cancelled, expired, switched or unavailable, suppress native private content and keep the browser and local Library usable. The [member flows](NATIVE-READER-ACCOUNT-FLOWS.md) are gated, not a feature claim.
