# Local data backup, upgrade and recovery

**Install over a compatible package. Do not uninstall or clear storage without a verified export and explicit owner approval.** SAF Backup & restore (`v1` metadata-only and `v2` metadata + eligible downloads with exclusion notices) is implemented in `PrivacyScreen.kt`; metadata-only SAF export, preview, and restore passed on `KRTCNJXCR4JZ55OV`, while downloaded-copy export and signed-upgrade verification under RR-06 and RR-13 remain open before Launch V1.

## Backup and restore

- Privacy and storage uses an explicit Android document selection for manual export and import. The approved versioned format includes local history, positions, bookmarks/notes and local lists/saved flags. Include bundled samples and live download bytes only as allowed by the acquisition/retention/export terms.
- Preview counts and exclusions before export or replacement. Do not include credentials, browser state, member activity/lists, private responses or machine-local paths. A backup can contain reading data; don't share it as a fixture or attach it to a report.
- Validate schema version, sizes, identities, offsets, references and content before any write. Confirm replacement and apply as one transaction; on cancellation, corruption or interruption leave the current database intact. Report unavailable works and excluded bytes rather than inventing copies.

## Upgrade and failure

1. Verify package, channel and signer; capture only nonprivate metadata. Check Library, progress, notes, lists and preferences before installation.
2. Upgrade in place without clearing data. Verify stored stories, reopen offline and test pending transfer recovery where applicable. Verify export/import on the intended signed build before a signing-channel switch.
3. Stop on failed launch, signer mismatch or apparent data loss. Keep the existing data in place, report sanitized evidence and ask before changing recovery state. Don't repeatedly retry migrations or downgrade.

For a synthetic host rehearsal, run the core `upgrade_migration` test using [Toolchain](TOOLCHAIN.md). A host migration pass does not prove Android recovery.
