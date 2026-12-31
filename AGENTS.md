# Project instructions for coding and review agents

These instructions apply to every session working in `E:\tmp\literotica-app` or its linked Launch V1 worktree (`C:\Users\Ravi Baskaran\.codex\worktrees\litapp-launch-v1\literotica-app`). They add to the global rules; they do not replace them.

## Read first

1. `docs/design/intent.reset.md` for the product intent and `docs/design/REQUIREMENTS-RESET.md` for the canonical functional contract and first-release scope.
2. `docs/design/ARCHITECTURE.md`, `docs/design/UI-GOALS.md` and `docs/design/ACCOUNT-COVERAGE.md` for architecture, UI and access boundaries.
3. `docs/design/UI-BASELINE.md` for the binding visual reference, target renders, and check rules for every route.
4. `docs/delivery/IMPLEMENTATION-PLAN.md`, `docs/delivery/BACKLOG.md` and `docs/delivery/READINESS.md` to select the next eligible story.
5. `docs/delivery/PROGRESS.md` for what has actually been built and verified.

Functional requirements, visual references and implementation evidence have different owners. The reset does not authorize website writes, change the visual baseline without sign-off, or declare release readiness.

## UI baseline

- Use `docs/design/UI-BASELINE.md` as the sole visual reference selector across all development harnesses. It identifies the applicable light/dark source by route and separates current baseline, gated target, and site-owned examples.
- Before implementing a user-visible story, name its route ID or registry row and its paired light/dark reference. Record visual comparison and evidence paths afterwards. Do not use the PDF or raw screen index to override the registry.
- Check at 392 x 816 dp where practical. On a device that means `adb shell wm size 784x1632` and `adb shell wm density 320` when the owner permits a temporary override.
- A mock, a text description, or site-owned page is not evidence of an app visual pass. If the relevant screen cannot be inspected, leave the check open.
- A redesign needs the owner's sign-off before promoting its references to the binding baseline.

## Evidence

- Keep host, device and live evidence separate. Host checks run on the machine and in CI; device checks need the phone; live checks need the real site.
- Never describe an uninspected file, render or test result as reviewed or passed.
- Keep account information, passwords, JWTs, cookies, clearance, private reading history and submission content out of fixtures and logs.

## Boundaries

- Browse, Search, Reader, Library, and supported read-only Account views are native Compose UI. Do not use an embedded WebView for normal story reading, browsing, search, or account management.
- Direct HTTPS requests are permitted only to pinned official Literotica origins (`https://literotica.com`, `https://www.literotica.com`, and `https://auth.literotica.com`) using bounded requests, following the documented endpoint pattern without HTML scraping.
- Exception for the isolated LitXDB search provider: direct HTTPS requests are permitted only to `https://litxdb.com` through the bounded LitXDB client (exact approved endpoints only: `POST /api/search`, `GET /api/categories`, `GET /api/tags`, `GET /api/authors`), with no redirects, no cookies, no credentials or clearance sharing, no login, no HTML/WebView search, no challenge bypass or proxy, no logging of age status or queries, and no request from any provider whose availability, terms, age-handoff or network-policy gate is not explicitly approved. All other direct HTTPS requests remain restricted to the pinned official Literotica origins above.
- Public client endpoint configuration and query parameters (`appid`, `apikey`, base URLs) may carry defaults in code/assets, provided they can also be overridden from a local file (`filesDir/literotica_endpoints.json`) if they change later. Never log them.
- Never solve, wait out, script, click through, or automatically bypass a CAPTCHA or Cloudflare anti-bot challenge (`403` or `Cf-Mitigated: challenge`). When a challenge blocks a request, LitApp may open an explicit, visible, user-interactive Android `WebView` restricted strictly to pinned official Literotica HTTPS origins so the user can manually complete the check, and pass only the resulting in-memory clearance (`cf_clearance` cookie and matching `User-Agent`) to retry pinned requests. Never write Cloudflare cookies or clearance state to logs, backups, fixtures, or plaintext disk files, and never extract third-party browser cookies or site DOM content.
- Keep site writes out of Launch V1. Website edits, comments, ratings, following, and list mutations stay in the default browser on pinned HTTPS destinations.
- Native `auth.literotica.com` sign-in is permitted to obtain a session JWT, provided passwords are never saved to disk, JWTs are stored only in memory or OS-encrypted (`AndroidKeyStore`) storage, browser cookies/DOM are never scraped, and sign-out or expiry never deletes local Library data.
- Local saves never write to the site. Website sign-out never deletes local data.

## Build and tools

- The JDK, Gradle, Android SDK, NDK and platform-tools locations for this machine are recorded in `docs/delivery/TOOLCHAIN.md`. Use those paths; they are not on the default PATH.
- The home path contains a space, so quote every path.
- No user secrets, account passwords, personal tokens, or machine-local settings in tracked files.

