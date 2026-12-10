# Native Reader and member journeys

**Review target, not current app behavior.** Keep ordinary story discovery, reading and list management native. The current APK proves fixture Search and Reader only. Account opens the official browser. The public source, account identity, list reads, and list writes are separate gates.

## Screen map

| Screen | In the current APK | Proposed native screen and behavior |
|---|---|---|
| Categories, category feed | Native sample catalogue | Text and illustrated stories first. Native pagination; Back preserves selection and scroll. No browser fallback for ordinary failures. |
| Search and results | Native bundled samples, filters and sorting | [Native Story Search](NATIVE-STORY-SEARCH.md) owns both entry points, advanced field parity, story results and return state. Do not offer media scopes in this release. |
| Story Reader, contents and series | Native local Reader | Open the same Reader from results, activity and member lists by stable story identity. Preserve the origin. If a story is missing or restricted, show why and keep the source list usable. |
| Signed-out Account (29–30) | Official control panel launches in browser | Native entry: **Sign in to Literotica** with a clear official sign-in action. Do not collect site credentials or embed the web form. If a supported authorization-and-return flow is verified, land in native Activity after the app verifies identity. Back alone is not proof of sign-in. |
| My Home / All activity (31) | No live member feed | Native **Activity** is the default signed-in landing. Treat [the website's All Activity route](https://www.literotica.com/my/#/activity/all) as a reference, not an API or callback. Offer Works Activity and My Activity only if verified. Story rows open native Reader; unsupported event types have no deceptive tap action. |
| Reading Lists / Favorites / Read Later (32) | Local lists only; no server data | **Account → Reading lists** lists website Favorites, Read Later and custom lists as supported. Detail shows name, visibility when verified, and paginated story rows. Open stories directly in Reader; Back restores list/position. Keep the Library tab for device downloads and lists. |
| Favorite / add to list (19, 32) | Local saves work; no website write | A signed-in user's first Favorite tap opens a sheet with **Favorites · Public**, **Read Later**, and write-enabled custom lists if supported. Cancel writes nothing. Selection, then explicit **Save to list** submits only the chosen membership. A custom-list add changes the Favorite icon only if server semantics also add Favorites. Distinguish **Save on this device**. Literotica documents [public Favorites](https://www.literotica.com/faq/control-panel/my-favorites) and a [separate list picker](https://www.literotica.com/faq/control-panel/my-reading-lists). |
| Existing membership, edits and removal | No website write | Show selected membership from the server; never add duplicates. Separate move, remove, rename, create, reorder and visibility changes into later operation-by-operation work. Confirm destructive or public visibility changes. |
| Following / followers / notifications | No live account data | Read-only native lists when supported, with a native author or story target if that destination exists. Follow/unfollow and mark read are separate write capabilities. |
| Profile / site options / sign-out (35–38) | Browser-managed account; local settings native | Native read view only when authorized. Keep passwords, recovery, verification and security in the official flow. On expiry, hide old member data and offer reauthorization; app disconnect leaves Downloads intact. |
| Creator workspace, Works, Series, Editors, contests, feedback (26, 33–35) | No live private data or writes | Later slices: read-only overview first, then individually verified draft, submit, moderate, rating or reporting actions. Forum, chat, store and support are not native parity goals for this release. |
| Audio and poetry (23–24) | Bundled local surfaces exist | Defer production navigation and renders; suppress dedicated entries, scopes and actions. Preserve files, saved data and old route IDs. Do not register audiobook or poetry tiles as native acceptance targets for this release. Video is unchanged and not promised. |

## UI wireframes

These are layout and interaction specs, not approved screenshots. Review the [light](mockups/native-member-journeys-light.png) and [dark](mockups/native-member-journeys-dark.png) concepts and use the [canonical UI baseline](UI-BASELINE.md). Do not mimic official credentials or use private account data in renders.

| Reference | Screen frame, top to bottom | Important variants |
|---|---|---|
| MBR-01 | **Account** → **Sign in to Literotica** → **Continue to Literotica** → bottom navigation | Cancelled, session expired, no browser. Do not show a browser-return “Signed in” banner. |
| MBR-02 | **Activity** → compact section selector → **All activity** → chronological rows → **Reading lists** shortcut | Loading, no activity, refresh failed, expired; preserve scroll. |
| MBR-03 | **Reading lists** → Favorites / Read Later / custom lists → selected list title → story rows | No lists, empty list, unavailable story, retry, read-only scope. |
| MBR-04 | **Reader** → Favorite action → **Save to a list** sheet → Website list choices → **Cancel** or **Save to list** | Saving, saved only after confirmation, ambiguous result, permission denied, deleted/read-only list, signed out. |
| MBR-05 | **Search** → query → Filters / Sort → result rows → **Reader** | Zero results distinguished from denied or offline; Back restores search. |

## Data and sync rules

- First verify a documented or otherwise supported native authorization and return, then independently verify read access to Activity, list index and list entries, story text eligibility, and any write permission. An official web screen or browser cookie does not satisfy any gate. Do not copy browser credentials, data or challenge clearance.
- Render normalized data in Compose, not site HTML. Use separate public, member and device stores. Request the minimum read scope first; list writes receive a separate scope and review. Keep private member data online-only by default. Cancel or ignore stale work on expiry, sign-out or account change; never mix accounts or expose private entries in captures and logs.
- Apply list changes only after the server confirms them. Prevent double-submit. After timeouts or uncertain responses, refresh membership before offering a retry. On reconnect refresh reads within source limits; do not replay private mutations automatically. Device saves are never website writes.
- Use the phone only for visual acceptance after the implementation is approved. Diff light/dark at 392 × 816 dp, large text and TalkBack. A wireframe, browser read, or fixture run never proves a server integration.
