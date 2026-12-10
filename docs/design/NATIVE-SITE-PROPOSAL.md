# Native LitApp, without an embedded website

**Gated target design.** Render supported site functionality with Android screens only where a verified independent source exists. Unsupported guest routes stay native with Retry; Account and confirmed verification can open the phone browser. This target does not authorize direct networking or a native session.

## Product direction

Build native Browse, Search, Reader, Library, and Account screens against a **supported Literotica integration**. Start sign-in from a native Account screen, use the real Literotica sign-in through the system browser (no WebView), and return to LitApp through a verified link. If Literotica offers a supported native sign-in flow instead, assess it separately before using it. LitApp never reproduces the website's password or verification form. The [IETF native app authorization guidance](https://datatracker.ietf.org/doc/html/rfc8252) recommends the external-browser approach for OAuth.

**What this can mean:** All supported day-to-day workflows render natively once the user returns from sign-in. **What it cannot promise today:** Sign-in that never presents a trusted external surface, complete feature parity, or offline account functionality. We have not verified a supported public data feed, native sign-in integration, or account API. [Earlier anonymous browse and search checks returned HTTP 403](../delivery/PUBLIC-FOCUS-SOURCE.md); that finding is limited to the tested access path, not the website in a browser.

## Target renders

Select NATIVE-ACCOUNT, NATIVE-TOOLS and the public Focus rows in the [canonical UI baseline](UI-BASELINE.md#gated-native-target-renders). All account data and titles are fictional. These are implementation targets, not Android captures or a verified feature claim.

## Workflows and coverage

| Today relies on the site | Proposed native replacement | Must remain verified or external |
|---|---|---|
| Home, categories, tags, series, authors, awards, public profiles | Browse hubs with the meaningful links, media and attribution. | Per-surface public metadata, availability, and pagination contract. |
| Search and reading | Native filters, results, pagination and Focus reader. Text, poetry, audio, illustrations and ordered story parts render from source data. | Content and media access rules, source ordering and fallbacks; no access to member material from an anonymous source. |
| Sign-in, sign-up, verification and recovery | Native sign-in entry, return, cancellation and expired-session states. | Actual credentials, challenges, account creation, recovery and security changes go to the verified site or supported identity flow. A successful site visit alone proves nothing to the app. |
| Control panel, activity, following, notifications | Account dashboard with authorized sections; reader and author capabilities vary with the account. | Verified account identity, per-account scopes, and visibility decisions from the service. |
| Favorites, Read Later and website lists | Native list screens, search, sort, item management and explicit privacy labels. | Site and device Library stay separate. Website visibility, permitted operations and write results come from the service. |
| Profile, options and preferences | Native supported profile fields, notifications and website preferences. | Confirm public edits before saving. Security changes such as credentials and email verification remain in the official flow. Local reader appearance stays independent. |
| Works, My Series, Editors, contests | Native workspace, drafts, eligibility, series order, editing/preview and submission review. | Require separate write contracts, supported upload types, confirmed outcomes and permission checks per role; unsupported operations open the real site. |
| Comments, ratings, reports, forum, chat, support and store | Native feedback and report actions where supported. Native Help routes show what is available. | Forum, live chat, support, and commerce are separate integrations; open the browser by default. Do not count outbound links as native parity. |
| Offline member reading | Existing local Library can hold verified eligible downloads under a separately approved retention and refresh design. | Native rendering is not a download grant. Verify eligibility, privacy, and refresh before enabling it. |

## Architecture

- **Native UI and navigation:** Retain Android-native Reader, Library and navigation. Any verified future live native capabilities have their own gates; unsupported actions open the default phone browser explicitly. Distinguish offline, reconnect and unavailable states.
- **Authorization:** If a provider explicitly supports it, use an authorization code flow with PKCE (a one-time proof tying the returned code to this app session) and a verified Android return link. Store only scoped authorization tokens in protected app storage. Request read access first, add narrower write scopes later, and never read browser cookies, passwords, verification codes or the site's DOM. Opening a browser does not sign the app in; only a successful and validated exchange does.
- **Server authority and privacy:** Public and signed-in data travel over separate authorized paths. Partition any allowed native member data by account, avoid logging private content, and default private lists and drafts to online-only. Revoke or clear the member session on disconnect and hide that account's data; do not delete the device Library. Only show a website change as saved after the service confirms it. Explicitly confirm visibility, publishing and deletion.
- **Don't build a page-copying proxy.** Copying authenticated HTML, storing browser sessions or creating a native lookalike login would not supply a reliable account contract. A server under our control would not create permission or capability the site does not offer.

## Go/no-go for implementation

1. Identify a documented or otherwise explicitly supported public and authenticated integration, with covered operations and a compatible identity flow. Verify capabilities from signed-out and authorized read-only sessions. If absent, keep the existing app path.
2. If the integration is verified, review exact changes to the existing no-native-account-state and no-native-mutations project rules. Approve native read-only identity, then consider individual writes separately. Do not claim today's WebView approval covers this.
3. If gates open, deliver supported public browsing first, then sign-in and read-only panel, then separately approved write capabilities. Keep unsupported routes browser-owned. Verify cancellation, expiry, isolation, privacy and failed writes before release.
