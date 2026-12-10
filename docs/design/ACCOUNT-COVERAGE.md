# Account coverage

**Account → Open control panel** opens Literotica in the default browser. The website can prompt for sign-in, recovery or verification. The app does not know if the browser is signed in, and the user may need to sign in once in their chosen phone browser.

| Website features | LitApp behavior |
|---|---|
| Sign-in, registration, recovery, verification and logout | Browser-only, entered directly with the official site. |
| Control panel, Activity, My Stories, Lists, Favorites, Following, Profile, Options and Notifications | Reach them through the live browser control panel. LitApp does not mirror member data. |
| Works, drafts, series, profile edits, public feedback and publishing | Site-owned. No account mutations are performed from LitApp. |
| Local Reader and Library | No account is needed. Local lists, reading state and saved items remain separate from website lists. |

Actual account capabilities depend on the site and user. Verify read-only navigation on Android without recording private data. [Architecture](ARCHITECTURE.md) defines the boundary. [Canonical UI baseline](UI-BASELINE.md) identifies the current Browser entry and gates native account designs.

The [native member screen map](NATIVE-READER-ACCOUNT-FLOWS.md) covers the proposed Activity landing, list-to-Reader path and Favorite destination picker. It does not authorize access or change the current APK.
