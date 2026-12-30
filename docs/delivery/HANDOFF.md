# Working on LitApp

Start with [release readiness](READINESS.md), [observed evidence](PROGRESS.md) and [open work](BACKLOG.md). The [plan](IMPLEMENTATION-PLAN.md) gives the order and [toolchain](TOOLCHAIN.md) gives commands. Product scope starts at [intent](../design/intent.reset.md). 0.6.0 implements the [LitXDB research](../design/LITXDB.md) and [LX-01 through LX-12 acceptance stories](UX-0.6.0.md) while 0.5.0 phone acceptance is deferred; no physical device work is active.

The installed candidate is for acceptance, not replacement. Verify its digest before testing. Treat the Poco as signed in. Do not force-stop, reinstall, log out, switch accounts, clear data or change settings without explicit permission. Do not request credentials or collect private screen data. Since 0.5.0, sign-in persists after process death only when the user opts in with **Save my login on this device**; the saved session token is revalidated through the bounded member read before private content unlocks, and sign-out or removal keeps local Library data.

Keep documentation-only work separate from a build. Never carry acceptance across APKs, infer a UI pass from a process check, or publish, push or prune without approval.
