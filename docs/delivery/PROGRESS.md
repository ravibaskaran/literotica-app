# Progress log

One entry per story, newest last. Each entry records the story ID, the changed paths, the commands actually run, the observed results, the manual or device checks still outstanding, the review outcome and a short demo.

Format:

```
## <story-id> · <title> · <date>
Changed: <paths>
Ran: <commands>
Observed: <results>
Outstanding: <manual or device checks>
Review: <who reviewed, outcome>
Demo: <how to see it>
```

---

## E0-S01 · Canonical design folder and baseline manifest · 8 Dec 2026
Changed: `docs/design/` (created and filled with the five specs, `UI-Reference.pdf`, `Preview.png`, `exports/`, `screens/`), `docs/delivery/pre-move-manifest.txt`
Ran: a PowerShell script that wrote a 92-entry pre-move manifest of path, size and full SHA-256, moved the handoff, then verified every moved file against the manifest and recomputed the aggregate PNG hash.
Observed: 0 manifest verification failures; 0 root leftovers; `LITEAPP-OPENCODE.md`, `opencode.json`, `.opencode/` and `docs/delivery/` still at the root; 82 PNGs present; aggregate manifest hash `3af1916941aa043bc1625f8b1710ee1addf27f61a39e163e31f0003ed67c1ce8`, matching the plan; 0 indexed PNGs missing.
Outstanding: none.
Review: MiniMax, criteria 1 to 4 pass.
Demo: `docs/design/screens/` holds the 82 renders; the root holds only the playbook, agent wiring, README, AGENTS.md, .gitignore and `docs/`.

## E0-S02 · Repository layout record, instruction pointers and PROGRESS.md · 8 Dec 2026
Changed: `docs/delivery/REPO-LAYOUT.md`, `README.md`, `AGENTS.md`, `docs/delivery/PROGRESS.md`
Ran: file writes only.
Observed: every playbook map row is recorded with a status; the README and AGENTS.md point at `docs/design/` and `docs/delivery/`; this log exists. The playbook file itself was left untouched, and the path discrepancy is recorded in REPO-LAYOUT.md instead.
Outstanding: none.
Review: MiniMax.
Demo: open `docs/delivery/REPO-LAYOUT.md`.
