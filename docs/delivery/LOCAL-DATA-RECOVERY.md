# Local data upgrade and recovery

**Install over the existing compatible package. Do not uninstall or clear storage unless a verified export exists and the owner approves.** Changing signing authority can make an ordinary upgrade impossible and may strand the only copy of local data.

## Normal upgrade

1. Verify package, source channel and signer. Confirm the visible Library, local lists, reading position, bookmarks/notes, history and preferences.
2. Install the new compatible package without clearing app data. Open the app, verify local data, and test offline reading where eligible. Check pending transfers remain resumable without editing app-private files.
3. Record observed results. A host migration test does not establish Android recovery.

## Failure

Stop after a failed launch, incompatible signer or apparent data loss. Keep the package and app data in place. Report the build, device, time and visible failure without private content. Don't downgrade, clear data, switch channel, bypass migration or repeatedly retry. Ask before changing recovery state.

For a synthetic host rehearsal use `cargo test -p litapp-core --test upgrade_migration`. A verified export/import and Android restore are still required for signing-channel migration (E6-S17). Website sign-out or disconnect must not erase the local Library.
