# Start litapp in Codex

This handoff defines a new, unofficial Android reader. It contains product and engineering specifications, static visual references, and test vectors. There is no Android project, signed APK, or live member integration in the package.

## Use the handoff

1. Extract the ZIP into your project folder. Open that folder in Codex. On Windows, open the extracted folder rather than the compressed folder.
2. Read INTENT.md, ARCHITECTURE.md and UI-GOALS.md, then ACCOUNT-COVERAGE.md. UI-Reference.pdf pairs every layout with its light or dark counterpart. The screens directory contains individual 2× PNGs. IDs and filenames are in exports/screen-index.json.
3. Paste the following first task into Codex.

> Read the four specifications and inspect the Explore, Story details, Reader, App appearance, Library and Verification required renders. Implement milestone 1 in this workspace. If an Android project exists, preserve its package, Gradle conventions and user changes. Otherwise create an Android Compose app and Rust workspace with a narrow UniFFI bridge. Seed the original fictional works from this handoff. Make the offline journey work through normal UI: Explore → Story → Reader → Bookmark → Library → Restore. Implement System, Light and Dark for all native routes, deterministic local covers, and the illustrated-media fallback. Include a native Account directory that opens Literotica’s official control panel in a Custom Tab or default browser. Use the actual website for login and verification. Test the supplied cover vectors, theme persistence, return anchors and local/public save distinction. Report which checks ran and any device checks still outstanding.

## Delivery sequence

| Stage | Scope | Evidence of completion |
|---|---|---|
| 1 · Offline reader | One seeded work, stable identity, covers, theme, reader and local saves | Reopen in airplane mode after process death at the same paragraph. Validate a real ARM release before reporting performance. |
| 2 · Public catalogue | Feature-specific public adapters, metadata, filters and continuation | Fixture-backed supported features. Unknown markup, empty results, denied access and a confirmed challenge map to different UI states. |
| 3 · Member navigation | Full directory, real browser-origin login, registration/recovery, account management and manual verification | Test with a consenting member on a device. Record view-only route validation. Perform account writes only at the member’s explicit request. |
| 4 · Formats and resilience | Audio, illustrated works, series, durable downloads and adaptive layouts | Test denied/missing image, long chapter, network loss, interrupted download, 200% text and a tablet. |

Prototype titles, authors, counts, prose and the map fixture are fictional. The attached desktop login and member-menu screenshots informed the design. No account identifiers or screenshot pixels are in this package.
