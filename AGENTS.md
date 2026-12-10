# Project instructions for coding and review agents

These instructions apply to every session working in `E:\tmp\literotica-app`. They add to the global rules; they do not replace them.

## Read first

1. `docs/delivery/IMPLEMENTATION-PLAN.md` for the architecture, decisions, milestones and evidence gates.
2. `docs/delivery/BACKLOG.md` for the stories, their acceptance criteria and the current status.
3. `docs/delivery/PROGRESS.md` for what has actually been built and verified.
4. `docs/design/UI-GOALS.md`, `docs/design/ARCHITECTURE.md` and `docs/design/ACCOUNT-COVERAGE.md` for the product rules.
5. `docs/design/UI-BASELINE.md` for the binding visual reference, target renders, and check rules for every route.

## UI baseline

- Use `docs/design/UI-BASELINE.md` as the sole visual reference selector across all development harnesses. It identifies the applicable light/dark source by route and separates current baseline, gated target, and site-owned examples.
- Before implementing a user-visible story, name its route ID or registry row and its paired light/dark reference. Record visual comparison and evidence paths afterwards. Do not use the PDF or raw screen index to override the registry.
- Check at 392 x 816 dp where practical. On a device that means `adb shell wm size 784x1632` and `adb shell wm density 320` when the owner permits a temporary override.
- A mock, a text description, or site-owned page is not evidence of an app visual pass. If the relevant screen cannot be inspected, leave the check open.
- A redesign needs the owner's sign-off before promoting its references to the binding baseline. The visual registry does not grant implementation or account access.

## Evidence

- Keep host, device and live evidence separate. Host checks run on the machine and in CI; device checks need the phone; live checks need the real site.
- Never describe an uninspected file, render or test result as reviewed or passed.
- Keep account information, cookies, clearance, private reading history and submission content out of fixtures and logs.

## Boundaries

- LitApp has no embedded WebView. Browse, Search, Reader and Library are native. Guest screens use fixtures until a permitted live source is verified and separately approved. Only explicit account or verified challenge actions may open the default browser.
- Require pinned, verified HTTPS destinations for outgoing site actions. The browser owns all credentials, cookies, private pages, redirects, verification and session state. A browser return is not proof of sign-in.
- Do not capture or transfer credentials, cookies, challenge clearance, DOM content or other post-login state. Do not inject scripts, mirror private data, bypass site checks, or log private content or URLs. Do not use a native login form, native JavaScript bridge or direct app Internet access for this browser-handoff build.
- Local saves never write to the site. Website sign-out never deletes local data. Native live public access, account integration or member downloads require a separately verified source and separately approved rules.

## Build and tools

- The JDK, Gradle, Android SDK, NDK and platform-tools locations for this machine are recorded in `docs/delivery/TOOLCHAIN.md`. Use those paths; they are not on the default PATH.
- The home path contains a space, so quote every path.
- No secrets, tokens or machine-local settings in tracked files.
