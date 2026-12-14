# Account coverage

**Today:** Account explicitly opens the official control panel in the default browser. Its profile may reuse its own session; LitApp does not see or copy it, and Android Back proves nothing about sign-in.

| Capability | Launch V1 target |
|---|---|
| Credentials, sign-in prompt, verification, recovery, site logout | Website/browser owns the process. Verify an independently supported native identity/return contract before enabling any native member data. No native credential form. |
| Activity | Authorized reads only: current and archived published-story events, with pagination and refresh. Not the website's full activity surface. |
| Website Lists | Authorized read-only index and searchable, paginated entries. A read scope never enables membership or list writes. |
| Creator, Following, profile, notifications and mutations | Website-only, including publishing, feedback and list edits. No first-release native coverage. |
| Local Library | Device lists, bookmarks, positions and retained eligible copies are separate from site data. Sign-out or expiry never erases them. Backups do not contain account feed/list responses. |

RR-08 and RR-11 in the [backlog](../delivery/BACKLOG.md) define evidence and acceptance. If authorization is cancelled, expired, switched or unavailable, suppress native private content and keep the browser and local Library usable. The [member flows](NATIVE-READER-ACCOUNT-FLOWS.md) are gated, not a feature claim.
