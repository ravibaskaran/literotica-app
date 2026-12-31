# LitApp 0.6.0 | LitXDB native search stories

[Research and evidence](../design/LITXDB.md) · [Backlog](BACKLOG.md) · [Implementation plan](IMPLEMENTATION-PLAN.md)

Owner approved 0.6.0 development while 0.5.0 phone testing is deferred. "Provider" means the service answering a search. All acceptance criteria below are release checks, not current passes.

## A. One-time confirmation and automatic handoff

Planning decision: assume third-party search and metadata use are permitted. No operator contact, written permission, API key request or partner onboarding is an acceptance prerequisite. This is an owner assumption, not evidence of a provider agreement. Keep the normal project safeguards for changes and releases.

### LX-01 | Confirm 18+ once in LitApp

As a reader I confirm once in LitApp's terms screen and can choose LitXDB later without a second LitApp age prompt.

**Proposed text alongside an initially unchecked control:**

> I confirm I'm 18 or older.
>
> If you choose LitXDB, LitApp will automatically share your 18+ confirmation with LitXDB. We won't send your exact age or date of birth. Your search words and filters are sent only when you search. Suggestions are optional.

- Add to LitApp's own onboarding and terms update for existing users. Do not modify Literotica's website terms, accept external terms for anyone or infer age from a login, previous app use or a legacy terms flag.
- Save only an affirmative local flag and disclosure version in the current user's private scope. No age number, date of birth, identity proof, analytics, backup, export or network request on acceptance. Never hard-code everyone as 18. Use the current anonymous profile for guests; do not require an account.
- Unchecked, declined, missing, corrupt or unwritable state cannot enable LitXDB. Honour existing adult-content restrictions. Show the terms entry point rather than sending false or guessed data.
- A valid choice survives normal restart and engine switching. Reconfirm only after withdrawal, user change without that user's own record, local reset or a material disclosure change. Provide a local reset for shared devices. Do not erase Library data.

### LX-02 | Share only the confirmation when I select LitXDB

As a confirmed reader I want my explicit selection to handle the age step automatically, without also sending a search.

- On an intentional switch into LitXDB, validate LX-01 and automatically convey only the affirmative 18+ status using the service's supported mechanism. No second LitApp confirmation dialog. Never send a literal age, date of birth, terms record, identifier, credentials, query, filters, history or Library data in that handoff.
- Use a separate client restricted to the allowed LitXDB destinations. The browser observations do not establish an age endpoint, field or cookie. Do not invent one. If the service accepts a confirmation only on a real request, queue it for the first deliberate action; never issue a dummy search. If the gate is local only, do not fabricate a transmission or claim receipt. Align the disclosure with the verified behaviour before shipping.
- A repeated tap, recomposition, rotation, app launch, restored preference, preset load or switch to Literotica causes no transmission. If LitXDB was restored, activate it on the first deliberate LitXDB action. Never resubmit search text without a user action.
- Cancel pending work on switch, withdrawal or user change. Ignore stale responses, clear provider-only state, block further transmissions on withdrawal and offer other eligible options. A network failure offers explicit Retry. A separate provider-required check must not be bypassed. No unsupported age route may be treated as a successful handoff.

## B. Native search foundation

### LX-03 | Keep existing Literotica behaviour

As an existing user I keep my current search, filters and saved presets after upgrade.

- Put live Story Search behind a provider interface with provider ID, capabilities, search and page continuation. Wrap existing Literotica behaviour first. Keep Browse feeds, author pages, member search, local full-text search and Reader unchanged.
- Include provider, query, language, committed filters, sort and generation in request ownership. Ignore stale pages after changes, reset or revocation. Tests demonstrate identical official results with the new provider disabled.

### LX-04 | Switch engines without losing my place

As a reader I can compare engines while staying in the same Search screen.

- Use two checked one-of-many chiclets, Literotica and LitXDB, below Search. Literotica is the installation default. Allow an explicit local default or Remember last used, with one clear precedence rule. A disabled provider cannot be selected.
- First switch copies only typed keywords into the draft, never hidden filters or history. Switching never submits. Each engine retains its committed query, draft, filter sheet, results, paging, scroll and open Story info for the current session. Back from Reader restores the originating engine. Do not show previous results as a new query.
- A failed provider offers Retry or Switch, never automatic fallback or parallel search. Only LX-02 may transmit on explicit LitXDB selection. Switching never submits search terms. Test a delayed response arriving after switching and switching back.

### LX-05 | Retrieve bounded search pages

As a reader I can page through valid LitXDB matches, even when results contain bad entries.

- Use the isolated client after LX-02 eligibility checks. Bound input length, collection sizes, response bytes, timeouts, page size and concurrent requests. Validate JSON and each result. Never send local identifiers, read status, saved data or keystrokes as part of a search.
- Test first/next/previous, changed filters resetting page, failure preserving last good page, explicit Retry, cancellation, throttling, schema change, honest no-results and partial rejection. Stop on access challenges. Do not import Literotica verification or session handling.
- Show provider total separately from visible rows. Preserve access to later pages when a page contains only unsupported items. No automatic page sweeps.

## C. Discovery features

### LX-06 | Filter by length, rating and sort

As a reader I can narrow results using precise criteria that the selected engine supports.

- Native Filters offers verified rating thresholds, min/max words, optional combined chapter length and supported sort modes. Support Rating, Newest and Views once confirmed. Only expose other modes after verification. Validate ranges and distinguish unset from zero.
- Keep Apply, Back to discard, Reset retaining keywords and removable applied chips. Changing filters cancels prior paging. Keep loaded-only limits clearly labelled.
- Do not present estimated pages as verified website page counts. Unsupported language or filter combinations are explained, never silently broadened.

### LX-07 | Combine tag groups and exclusions

As a reader I can express a precise topic search without learning query syntax.

- Provide Add group, Remove group, Any/All within groups, excluded tags and category selections. Add author include/exclude and category exclusions only where their exact behaviour is confirmed. Verify how groups combine before enabling more than one.
- Reject contradictions, empty groups and unsupported combinations with a field-level explanation. Preserve applied filters when changing engines. Test two distinct groups, tag exclusion, duplicate entries, clear/reset and an empty intersection.

### LX-08 | Find valid tags, authors and categories

As a reader I can pick valid terms without unnecessary disclosure while typing.

- Start with manual entry where supported. Label Find suggestions as sending the entered prefix to LitXDB. Require this explicit action, not a separate consent dialog. No background lookups on screen entry, on provider switch or while typing a normal keyword.
- Use only approved lookup services. Bound result counts, guard stale suggestions, treat provider counts as hints and keep selected values intact during outages. Do not sync LitXDB visited/saved state.

### LX-09 | Save searches for the correct engine

As a returning reader I can reopen a complex search on the service it belongs to.

- Version and validate preset payloads. Existing valid presets remain Literotica. Keep provider-specific options and language; preserve current size and collection limits. Unknown provider/version or invalid fields must not silently drop constraints.
- Show the engine in saved searches. Opening a LitXDB preset restores a draft without a network call. If disabled, explain why and allow local management. Keep Hide read and local exclusions on-device, separate from explicitly chosen remote criteria.

## D. Reading and release

### LX-10 | Open only verified official works

As a reader I want the same work, bookmarks, progress and local saves regardless of discovery engine.

- Reuse native story rows, using only reliable metadata. Story info must not fetch prose or change history. Validate a canonical official HTTPS /s/ link and exact matching slug. Reject hosted-only, removed, ambiguous, malformed or mismatched results. Never invent a link from a title or trust an archive slug alone.
- On explicit selection, use the official resolver and existing stable work identity. Verify official details and eligibility before saving, downloading or playing. Unavailable works allow Back to the exact results. No bulk fetching of official pages.
- Test mixed 23 valid plus 2 hosted synthetic rows, duplicates, misleading domains, missing fields, a removed work, zero acceptable rows and the same work returned by both providers.

### LX-11 | Verify privacy, reliability and accessibility

As a maintainer I can demonstrate that the new engine does not change the original search or leak private state.

- With a recording fake using synthetic inputs, verify zero calls on terms acceptance, decline, restore and withdrawal; one age-only operation on explicit LitXDB selection when supported; zero duplicate calls or implicit searches. Verify the deferred and unsupported cases in LX-02, user isolation, upgrades, retry, stale responses and unchanged Library data. Never log real age status or queries.
- Independently check no credential crossover, unsafe destinations or hidden fallback. Test cancellation, blocked responses, retry limits and a changed schema using synthetic fixtures.
- Verify actual Android day/night layouts, selected roles, 48 dp minimum targets, narrow and enlarged text, TalkBack, offline and Back. Separate host, device and authorised live evidence. Recheck Literotica-only behaviour with the feature off.

### LX-12 | Launch or disable safely

As the owner I can withhold or disable LitXDB without losing the local Library or altering Literotica search.

- Keep Literotica the default. Enable LitXDB only for eligible users after normal release checks. Demonstrate how to withdraw availability, cancel in-flight work, retain saved searches as inactive and return to Literotica without resubmitting.
- Record approval, supported contract, limitations, verified build and rollback evidence. No automatic carry-over of previous release permission. If the service changes, disable the integration rather than scraping it or attempting to bypass a challenge.

## Product invariants

- One unchecked "I'm 18 or older" confirmation with the LX-01 disclosure in LitApp's own terms, including upgrades. Never assume age or accept external terms. Store only the local affirmative flag and notice version per user. No traffic on acceptance, startup, restoration, preset load, decline or revocation. No literal age, DOB or identity transfer.
- Explicit LitXDB selection automatically supplies only the affirmative status through a verified mechanism, without a repeat LitApp prompt or implicit search. The observed search trace did not establish an age endpoint. Never invent a field, cookie or receipt. If supported only with a first deliberate request, defer until then and reflect this in copy. If no supported handoff exists, report LX-02 accurately and keep the affected path disabled. Do not bypass an independent provider check.
- Default to Literotica. Use checked engine chiclets, preserve independent drafts, filters, results, pages, expansion and Back position. Reject late results on switch or withdrawal. Search only on explicit submit. No automatic fallback, silent filter loss, history upload or implicit prefix disclosure. Keep suggestions intentional.
- Validate page bounds, sorting, tag group semantics, exclusions, rating, word ranges, series and unavailable states. Do not infer real pages from word estimates. Verify strict official /s/ URL plus matching slug. Never open hosted-only, gone or mismatched results as official works. Keep Reader, Library identity, downloads and Listen authoritative and unchanged. No bulk resolution.
- Saved-login isolation is release-critical: preserve 0.5.0 opt-in semantics, session-only default, encrypted vault, cold revalidation, transient Retry, durable removal on rejection/expiry and local Library survival. No LitXDB code may read or reuse vault fields, user ID, username, member proof, credentials, cookies, clearance, official API keys or private data. Do not use a saved login as proof of age or age confirmation as proof of login. Keep default and last-engine restoration, ColdRestore and account transitions silent toward LitXDB. Invalidate stale requests and provider state on user change, withdrawal or cancellation. Test opt-out, signed-out, restoring, verified, failed restore and account change with synthetic inputs. Verify no saved search runs automatically and no saved-login state leaks into the third-party transport.
- The owner approves the narrowly scoped LitXDB search network policy in principle; the `AGENTS.md` exception remains formally unconfirmed until the full proposal is confirmed. Preserve all official-only restrictions elsewhere. Use a dedicated bounded client for https://litxdb.com only: POST /api/search, GET /api/categories, /api/tags and /api/authors plus a verified necessary 18+ operation only if supported. No redirects to arbitrary hosts, scraping, WebView search, telemetry replay, shared cookies, proxying or challenge bypass. The current AGENTS.md remains unchanged until the narrow policy exception is confirmed; keep live provider transport inactive until then. No new dependencies.

---

**0.6.0 implementation status (signed candidate fe2d4da, NOT installed):** LX-01..LX-12 code and host evidence are recorded in Progress and Readiness. The owner-approved `0.6.0 / versionCode 35` bump and narrow `AGENTS.md` exception are applied. Production LitXDB remains disabled and live checks are BLOCKED (public evidence suggests a local-only 18+ gate; `LocalOnly` + notice-version 2 copy awaits owner/operator confirmation). Device/live acceptance plan: `.cache/reader-run/acceptance-0.6.0.md`. This document's criteria remain release checks, not passes.

