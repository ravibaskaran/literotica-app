# Account and collection boundaries

The native session is **read-only**. Sign-in lasts for the app session by default; an explicit **Keep me signed in on this device while my session is valid** opt-in stores only the session token in the OS-encrypted vault and revalidates it through the approved member read after restart. Expired sessions remain expired and offer user-confirmed password-manager filling instead of automatic reauthentication. A guest can browse, search, read, use local lists and open eligible downloads. A browser login does not establish an app session.

| Surface | Native behaviour | Boundary |
|---|---|---|
| Account Home | Sign in, inspect available destinations and resume local reading. Sign out locally. | No saved password. Saved login is opt-in, encrypted and revalidated; signing out or removing it keeps local Library data. No unsupported identity claims. |
| Activity | Current and Archive published stories, inline info, Reader and Back. | No inbox, drafts, private messages or publishing actions. |
| Collections | Favorite Stories, Read Later and supported custom story lists. Loaded lists expose search, sort and paging where available. | Read-only. Never label a native collection as requiring a website visit. |
| Other collections | Non-story categories and management actions have explicit website destinations. | No automatic browser launch on errors, unsupported entries or interrupted requests. |
| Device lists | Local creation, rename, membership, saved works and queue. | Separate from the member's website lists. No sync in either direction. |

## Resolving a custom list

Use the authenticated member's index, not an arbitrary account ID or a guess from the name. An unclear collection type can be resolved on tap through the existing bounded items request. Validate the returned list identity and data envelope. Only explicit stories with usable identity, slug and title open as stories. Do not silently reinterpret missing or mixed types. Report hidden entries without exposing private details.

Bind request, search, page and result to the current session and collection. Discard late results after a switch. Keep empty, restricted, expired, challenge and connectivity states distinct. On session loss, clear member-only data, pending navigation and open disclosures; do not clear local history, lists, reading positions or downloads.

Registration, password recovery, profile management, follows, ratings, comments, editing and website list mutations belong on explicit official browser pages. See [session protocol](../delivery/NATIVE-INTEGRATION-EVIDENCE.md) and [actual live coverage](../delivery/PROGRESS.md).
