# Implementation readiness

**UI placements and Literotica permission are owner-approved. Live implementation waits on `AGENTS.md` rule confirmation, `api/1` credential policy, member auth mode, RR-09 retention/export rules, and Cloudflare challenge handling.** The current build remains a fixture debug APK with RR-01 through RR-06 core slices committed.

| Area | State and exit evidence |
|---|---|
| Local UI ready to implement | RR-06 Backup & restore UI under Privacy and storage (UI approved; metadata-only until RR-09 is decided). RR-04/RR-05 UI layouts approved (`FOCUS-BROWSE` panel 01, Details Similar). |
| Public content (RR-07 / RR-10) | Flutter `api/3/*` and `api/1/submissions` pattern documented in [Public source](PUBLIC-FOCUS-SOURCE.md). Waiting on `AGENTS.md` rule confirmation for live HTTP, `api/1` `appid`/`apikey` sourcing without committing third-party secrets, and Cloudflare interactive approval policy. |
| Member identity and reads (RR-08 / RR-11) | Flutter `auth.literotica.com` JWT + `api/3` Activity/Lists pattern documented in [Native integration](NATIVE-INTEGRATION-EVIDENCE.md). Waiting on `AGENTS.md` decision regarding native login vs browser-owned credentials and Cloudflare handling. |
| Downloads and backup (RR-09 / RR-12) | Local staging/removal core (RR-02) and metadata backup/restore core (RR-06) exist. Waiting on RR-09 answers (`allow_download` eligibility, removed-story retention, story-text backup export). |
| Device and distribution (RR-01, RR-03, RR-13) | Handset checks, live-phone checks, and release signing remain open. Do not use the phone without owner permission. |

Use the [implementation plan](IMPLEMENTATION-PLAN.md) and [UI baseline](../design/UI-BASELINE.md). Propose and confirm [AGENTS.md](../../AGENTS.md) changes before applying them.
