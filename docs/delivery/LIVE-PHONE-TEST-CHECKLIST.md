# Android live integration acceptance

**Do not run against the fixture build or an unauthorized source.** Confirm the intended signed build, owner/device availability, verified source contracts, scoped test identities and required approvals. Run [device-only checks](DEVICE-TEST-CHECKLIST.md) separately. Use no private content, identifiers, cookies or tokens in evidence.

For Phase 6.2 use [the acceptance matrix](PHASE-6.2-ACCEPTANCE.md). Only test login with an approved verifier, and page evidence on an approved eligible work. Record structural outcomes, not personal account information or content.

For Phase 5 pair this checklist with the [acceptance matrix](PHASE-5-ACCEPTANCE.md). Confirm an approved, discoverable download-eligible work before testing acquisition. Treat permission denial, a challenge, a filtered page and a genuine no-match response separately. No substitute content counts as a live pass.

1. **Public journeys (RR-10):** From Browse and bottom Search, test real categories, Top/New/Random, Popular tags, word/tag/category combinations and approved sort/filter semantics across pages. Opening a result reads complete attributed text natively; Back restores context. Similar, series and author lists resolve to usable story identities.
2. **Public failures (RR-10):** Distinguish valid zero results, offline, denial, rate limits and malformed/unavailable data. A confirmed supported challenge alone may offer explicit browser verification; Back carries no session and retry is manual. Do not induce a denial or challenge without approval; document unavailable evidence.
3. **Member scope (RR-11):** Use supported authorization and verify identity independently of Android Back. Verify cancelled and expired authorization, account switch, published stories only in current/archive Activity, refresh/cursor boundaries and read-only list search/pagination. Reader/Back preserves source state. Nothing writes to the site; device data remains intact.
4. **Eligible download (RR-12):** Explicitly save only approved work. Verify full ordered content, force-stop, offline reopen and failed refresh preserving the previous version. Use controlled data for missing-source or changed-entitlement tests; do not modify real website content for evidence.
5. **Backup policy (RR-06/RR-12/RR-13):** Verify allowed download export using approved evidence and visible exclusions for unapproved bytes. Verify restore on the intended signed build. Never export private member response payloads or put real backup files in logs, fixtures or shared artifacts.

Record live, host and device results separately in [Progress](PROGRESS.md). No fixture or website-only success closes a native live launch requirement.
