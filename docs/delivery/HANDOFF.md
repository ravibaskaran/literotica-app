# Implementation handoff

Start with the [reset intent](../design/intent.reset.md) and [canonical functional requirements](../design/REQUIREMENTS-RESET.md), then choose the next eligible slice from the [plan](IMPLEMENTATION-PLAN.md), [backlog](BACKLOG.md) and [readiness](READINESS.md). Use the [canonical UI baseline](../design/UI-BASELINE.md) to select visual references, and [Progress](PROGRESS.md) to distinguish planned work from verified behavior.

LitApp has native fixture Categories, Search and Reader, and Library opens on Downloads. Only Account exposes a browser action in this build. No WebView, session copying, direct site fetch or native credential form. Use the [phone checklist](LIVE-PHONE-TEST-CHECKLIST.md) when Ravi provides a device. Native live public and member features remain gated by [integration evidence](NATIVE-INTEGRATION-EVIDENCE.md).

**Next coding story: RR-01, automatic prose resume.** The launch target requires real approved live paths and working backup/restore. Keep the fixture build usable while the separate public, member and retention/export gates are open.
