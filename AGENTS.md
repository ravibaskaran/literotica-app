# Project instructions for coding and review agents

These instructions apply to every session working in `E:\tmp\literotica-app`. They add to the global rules; they do not replace them.

## Read first

1. `docs/delivery/IMPLEMENTATION-PLAN.md` for the architecture, decisions, milestones and evidence gates.
2. `docs/delivery/BACKLOG.md` for the stories, their acceptance criteria and the current status.
3. `docs/delivery/PROGRESS.md` for what has actually been built and verified.
4. `docs/design/UI-GOALS.md`, `docs/design/ARCHITECTURE.md` and `docs/design/ACCOUNT-COVERAGE.md` for the product rules.
5. `docs/design/exports/screen-index.json` and `docs/design/exports/design-tokens.json` for routes and tokens.

## UI baseline

- The binding baseline is `docs/design/UI-Reference.pdf`, the indexed renders under `docs/design/screens/`, `docs/design/UI-GOALS.md`, and the token and cover-vector files.
- Every user-visible story names its screen index ID and its paired light and dark PNGs before implementation, and records the comparison result and evidence paths afterwards.
- Check at 392 x 816 dp where practical. On a device that means `adb shell wm size 784x1632` and `adb shell wm density 320`.
- A text description cannot pass a visual check. If no one can inspect the images or the screen, leave the visual check open and say so.
- An intentional redesign needs the owner's sign-off before it becomes the baseline.

## Evidence

- Keep host, device and live evidence separate. Host checks run on the machine and in CI; device checks need the phone; live checks need the real site.
- Never describe an uninspected file, render or test result as reviewed or passed.
- Keep account information, cookies, clearance, private reading history and submission content out of fixtures and logs.

## Boundaries

- The app never captures post-login state: no cookies, no DOM reads, no member name, no signed-in flag. Sign-in, account management and every mutation stay in the browser that holds the site session.
- No WebView for `literotica.com`, no local credential form, no rendered private list or count.
- Local device saves never write to the site, and a site sign-out never deletes local data.

## Build and tools

- The JDK, Gradle, Android SDK, NDK and platform-tools locations for this machine are recorded in `docs/delivery/TOOLCHAIN.md`. Use those paths; they are not on the default PATH.
- The home path contains a space, so quote every path.
- No secrets, tokens or machine-local settings in tracked files.
