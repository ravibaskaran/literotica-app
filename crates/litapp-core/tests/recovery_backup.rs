//! Phase 5 P5-06.1 host coverage for backup compatibility, excluded records,
//! interrupted writes and rollback. Isolated temporary stores only.

use litapp_core::anchor::{anchor_for, text_hash, Resolution};
use litapp_core::store::{
    BeginPartialLiveWorkPayload, DownloadJobInput, LiveWorkPayload, SeedChapter, SeedPayload,
    Store, SCHEMA_VERSION,
};
use std::fs;
use std::path::PathBuf;
use std::sync::atomic::{AtomicU64, Ordering};
use std::time::{SystemTime, UNIX_EPOCH};

static NEXT_FOLDER: AtomicU64 = AtomicU64::new(0);

fn temp_folder(name: &str) -> PathBuf {
    let nanos = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap()
        .as_nanos();
    let sequence = NEXT_FOLDER.fetch_add(1, Ordering::Relaxed);
    let folder = std::env::temp_dir().join(format!(
        "litapp-p506-{name}-{}-{nanos}-{sequence}",
        std::process::id()
    ));
    fs::create_dir_all(folder.join("staging")).unwrap();
    folder
}

fn seed_payload() -> SeedPayload {
    serde_json::from_value(serde_json::json!({
        "version": "p506-recovery-fixture",
        "works": [{
            "key": "work:alpha",
            "title": "Alpha Story",
            "author": "A. Reed",
            "category": "FICTION",
            "contentType": "story",
            "chapters": [{"title": "Part one", "paragraphs": ["Alpha paragraph for anchors."]}]
        }]
    }))
    .unwrap()
}

fn saved_work(id: &str, text: &str, download_generation: Option<i64>) -> LiveWorkPayload {
    LiveWorkPayload {
        work_id: id.into(),
        cover_key: id.into(),
        title: "Offline Story".into(),
        author: "A. Reed".into(),
        category: "FICTION".into(),
        content_type: "story".into(),
        source_id: "offline-story".into(),
        chapters: vec![SeedChapter {
            title: "Part one".into(),
            paragraphs: vec![text.into()],
        }],
        mark_downloaded: true,
        download_generation,
    }
}

fn start_download_job_for(store: &mut Store, id: &str) -> i64 {
    let job = store
        .enqueue_download(&DownloadJobInput {
            work_id: id.into(),
            slug: "offline-story".into(),
            title: "Offline Story".into(),
            author: "A. Reed".into(),
            category: "FICTION".into(),
            content_type: "story".into(),
            allow_download: true,
        })
        .unwrap();
    store
        .start_download_job(&job.work_id, job.generation)
        .unwrap();
    store
        .set_download_job_progress(id, job.generation, 1, 1)
        .unwrap();
    job.generation
}

fn publish_saved_work(store: &mut Store, id: &str, text: &str) {
    let generation = start_download_job_for(store, id);
    store
        .upsert_live_work(&saved_work(id, text, Some(generation)))
        .unwrap();
}

fn publish_export_eligible_work(store: &mut Store, id: &str, text: &str) {
    publish_saved_work(store, id, text);
    let revision_id = store.open_reader(id).unwrap().unwrap().revision_id;
    store
        .record_explicit_export_permission(id, revision_id)
        .unwrap();
}

fn partial_input(work_id: &str, pages_total: i64, first_page: &str) -> BeginPartialLiveWorkPayload {
    BeginPartialLiveWorkPayload {
        work_id: work_id.into(),
        cover_key: work_id.into(),
        title: "Partial Story".into(),
        author: "A. Reed".into(),
        category: "FICTION".into(),
        content_type: "story".into(),
        source_id: "partial-story".into(),
        pages_total,
        first_page: vec![first_page.into()],
    }
}

#[test]
fn backup_v2_round_trip_keeps_metadata_and_saved_work_but_excludes_partial_text() {
    let folder = temp_folder("backup-roundtrip");
    let source_path = folder.join("source.db");
    let mut source = Store::open(source_path.to_str().unwrap()).unwrap();
    source.seed(&seed_payload()).unwrap();

    let alpha = source.open_reader("work:alpha").unwrap().unwrap();
    let alpha_text = source
        .read_blocks(alpha.revision_id, 0, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let alpha_anchor = anchor_for(alpha.revision_id, 0, &alpha_text, 3);
    source.save_position("work:alpha", &alpha_anchor).unwrap();
    source
        .add_bookmark("work:alpha", &alpha_anchor, Some("Alpha note"))
        .unwrap();
    source.set_saved("work:alpha", true).unwrap();
    source.touch_history("work:alpha").unwrap();
    let list_id = source.create_list("Favourites").unwrap();
    source.add_to_list(list_id, "work:alpha").unwrap();

    let saved_id = "lit:backup-saved";
    let saved_text = "The saved lighthouse stays offline.";
    publish_export_eligible_work(&mut source, saved_id, saved_text);
    let saved_manifest = source.open_reader(saved_id).unwrap().unwrap();
    assert_eq!(
        (saved_manifest.pages_total, saved_manifest.pages_done),
        (1, 1)
    );
    let saved_anchor = anchor_for(saved_manifest.revision_id, 0, saved_text, 4);
    source.save_position(saved_id, &saved_anchor).unwrap();
    source
        .add_bookmark(saved_id, &saved_anchor, Some("Saved note"))
        .unwrap();
    source.touch_history(saved_id).unwrap();

    let partial_id = "lit:backup-partial";
    source
        .begin_partial_live_work(&partial_input(partial_id, 3, "Secret partial body."))
        .unwrap();

    let export = source.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.version, 2);
    assert_eq!(export.preview.downloaded_work_count, 1);
    assert_eq!(export.excluded_downloaded_works, 0);
    assert!(export.preview.story_text_included);
    assert!(!export.preview.account_data_included);
    assert!(!export.preview.anchor_excerpt_included);
    assert!(export.backup_json.contains(saved_text));
    assert!(!export.backup_json.contains("Secret partial body."));
    assert!(!export.backup_json.contains(partial_id));
    let exported_value: serde_json::Value = serde_json::from_str(&export.backup_json).unwrap();
    assert_eq!(exported_value["version"], 2);
    let downloaded = exported_value["downloadedWorks"].as_array().unwrap();
    assert_eq!(downloaded.len(), 1);
    assert_eq!(downloaded[0]["workId"], saved_id);

    let target_path = folder.join("target.db");
    let mut target = Store::open(target_path.to_str().unwrap()).unwrap();
    target.seed(&seed_payload()).unwrap();
    let preview = target
        .preview_local_metadata_restore(export.backup_json.as_bytes())
        .unwrap();
    assert_eq!(preview.preview.version, 2);
    assert_eq!(preview.available_works, 2);
    assert_eq!(preview.unavailable_works, 0);
    assert_eq!(preview.preview.downloaded_work_count, 1);

    let summary = target
        .restore_local_metadata_backup(export.backup_json.as_bytes())
        .unwrap();
    assert_eq!(summary.version, 2);
    assert_eq!(summary.restored_downloaded_work_count, 1);
    assert_eq!(summary.restored_history_count, 2);
    assert_eq!(summary.restored_position_count, 2);
    assert_eq!(summary.restored_bookmark_count, 2);
    assert_eq!(summary.restored_saved_count, 1);
    assert_eq!(summary.restored_list_count, 1);
    assert_eq!(summary.restored_list_item_count, 1);
    assert!(summary.story_text_included);
    assert!(!summary.account_data_included);
    assert!(!summary.anchor_excerpt_included);
    assert!(target.has_downloaded_copy(saved_id).unwrap());
    assert_eq!(target.search_all("lighthouse", 10).unwrap().len(), 1);
    let restored_saved = target.open_reader(saved_id).unwrap().unwrap();
    assert_eq!(
        (restored_saved.pages_total, restored_saved.pages_done),
        (1, 1)
    );
    assert_eq!(
        target
            .read_blocks(restored_saved.revision_id, 0, 1, i64::MAX)
            .unwrap()[0]
            .text,
        saved_text
    );
    assert_eq!(target.list_works("history").unwrap().len(), 2);
    assert!(target
        .list_works("offline")
        .unwrap()
        .iter()
        .any(|work| work.id == saved_id));
    assert_eq!(
        target.get_position(saved_id).unwrap().unwrap().text_hash,
        saved_anchor.text_hash
    );
    let bookmarks = target.list_bookmarks(saved_id).unwrap();
    assert_eq!(bookmarks.len(), 1);
    assert_eq!(bookmarks[0].note.as_deref(), Some("Saved note"));
    assert_eq!(
        target
            .locate(saved_id, &bookmarks[0].anchor)
            .unwrap()
            .resolution,
        Resolution::Exact
    );
    let lists = target.list_lists().unwrap();
    assert_eq!(lists.len(), 1);
    assert_eq!(lists[0].name, "Favourites");
    assert_eq!(target.list_items(lists[0].id).unwrap()[0].id, "work:alpha");

    // A v1 metadata-only backup is still accepted and never carries story text.
    let snapshot = source.local_metadata_snapshot().unwrap();
    assert_eq!(snapshot.version, 1);
    assert!(snapshot.downloaded_works.is_empty());
    let v1_bytes = serde_json::to_vec(&snapshot).unwrap();
    let v1_target_path = folder.join("v1-target.db");
    let mut v1_target = Store::open(v1_target_path.to_str().unwrap()).unwrap();
    v1_target.seed(&seed_payload()).unwrap();
    let v1_preview = v1_target.preview_local_metadata_restore(&v1_bytes).unwrap();
    assert_eq!(v1_preview.preview.version, 1);
    assert!(!v1_preview.preview.story_text_included);
    assert_eq!(v1_preview.preview.downloaded_work_count, 0);
    assert_eq!(v1_preview.available_works, 1);
    assert_eq!(v1_preview.unavailable_works, 1);
    let v1_summary = v1_target.restore_local_metadata_backup(&v1_bytes).unwrap();
    assert_eq!(v1_summary.version, 1);
    assert_eq!(v1_summary.restored_downloaded_work_count, 0);
    assert!(!v1_summary.story_text_included);
    assert_eq!(v1_summary.restored_history_count, 1);
    assert_eq!(v1_summary.restored_position_count, 1);
    assert_eq!(v1_summary.restored_bookmark_count, 1);
    assert_eq!(v1_summary.restored_saved_count, 1);
    assert_eq!(v1_summary.restored_list_count, 1);
    assert_eq!(v1_summary.restored_list_item_count, 1);
    assert!(!v1_target.has_downloaded_copy(saved_id).unwrap());
    assert!(v1_target.is_saved("work:alpha").unwrap());
    assert_eq!(
        v1_target.list_bookmarks("work:alpha").unwrap()[0]
            .note
            .as_deref(),
        Some("Alpha note")
    );

    // v1 envelopes cannot smuggle downloaded story text.
    let mut v1_with_text = exported_value.clone();
    v1_with_text["version"] = serde_json::json!(1);
    let bad_bytes = serde_json::to_vec(&v1_with_text).unwrap();
    let error = v1_target
        .preview_local_metadata_restore(&bad_bytes)
        .unwrap_err();
    assert!(error.contains("v1 backup cannot carry story text"));
    let bookmarks_before = v1_target.list_bookmarks("work:alpha").unwrap().len();
    assert!(v1_target.restore_local_metadata_backup(&bad_bytes).is_err());
    assert_eq!(
        v1_target.list_bookmarks("work:alpha").unwrap().len(),
        bookmarks_before
    );

    drop(v1_target);
    drop(target);
    drop(source);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn failed_restore_and_append_roll_back_without_changing_prior_data() {
    let folder = temp_folder("rollback");
    let path = folder.join("store.db").to_str().unwrap().to_string();
    let mut store = Store::open(&path).unwrap();
    store.seed(&seed_payload()).unwrap();
    let alpha = store.open_reader("work:alpha").unwrap().unwrap();
    let alpha_text = store
        .read_blocks(alpha.revision_id, 0, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let anchor = anchor_for(alpha.revision_id, 0, &alpha_text, 2);
    store.save_position("work:alpha", &anchor).unwrap();
    store
        .add_bookmark("work:alpha", &anchor, Some("Before"))
        .unwrap();
    store.set_saved("work:alpha", true).unwrap();
    store.touch_history("work:alpha").unwrap();
    let before_list = store.create_list("Before list").unwrap();
    store.add_to_list(before_list, "work:alpha").unwrap();
    let backup = store.export_local_metadata_backup().unwrap().backup_json;

    // Move current state away from the exported backup before injecting a
    // transaction failure after the restore deletes existing metadata rows.
    store.set_saved("work:alpha", false).unwrap();
    store
        .add_bookmark("work:alpha", &anchor, Some("Current"))
        .unwrap();
    store.create_list("Current list").unwrap();

    {
        let conn = rusqlite::Connection::open(&path).unwrap();
        conn.execute_batch(
            "CREATE TRIGGER fail_restore_history BEFORE INSERT ON history
             BEGIN SELECT RAISE(ABORT, 'injected restore failure'); END;",
        )
        .unwrap();
    }
    let error = store
        .restore_local_metadata_backup(backup.as_bytes())
        .unwrap_err();
    assert!(error.contains("could not restore local backup"));
    {
        let conn = rusqlite::Connection::open(&path).unwrap();
        conn.execute_batch("DROP TRIGGER fail_restore_history;")
            .unwrap();
    }

    assert!(!store.is_saved("work:alpha").unwrap());
    let notes: Vec<String> = store
        .list_bookmarks("work:alpha")
        .unwrap()
        .into_iter()
        .filter_map(|bookmark| bookmark.note)
        .collect();
    assert!(notes.contains(&"Before".to_string()));
    assert!(notes.contains(&"Current".to_string()));
    let list_names: Vec<String> = store
        .list_lists()
        .unwrap()
        .into_iter()
        .map(|list| list.name)
        .collect();
    assert!(list_names.contains(&"Before list".to_string()));
    assert!(list_names.contains(&"Current list".to_string()));

    // Malformed input is rejected before any mutation.
    assert!(store
        .restore_local_metadata_backup(b"not a backup")
        .is_err());
    assert!(!store.is_saved("work:alpha").unwrap());
    assert_eq!(store.list_lists().unwrap().len(), 2);
    assert_eq!(store.list_bookmarks("work:alpha").unwrap().len(), 2);

    let partial_id = "lit:rollback-partial";
    let opened = store
        .begin_partial_live_work(&partial_input(partial_id, 2, "Partial first."))
        .unwrap();
    let revision_id = opened.manifest.revision_id;
    let words_before = store.open_work(partial_id).unwrap().unwrap().word_count;
    {
        let conn = rusqlite::Connection::open(&path).unwrap();
        conn.execute_batch(
            "CREATE TRIGGER fail_append_block BEFORE INSERT ON block
             BEGIN SELECT RAISE(ABORT, 'injected append failure'); END;",
        )
        .unwrap();
    }
    let error = store
        .append_live_page(
            partial_id,
            revision_id,
            2,
            &["Partial second rejected.".to_string()],
        )
        .unwrap_err();
    assert!(error.contains("insert live page block"));
    {
        let conn = rusqlite::Connection::open(&path).unwrap();
        conn.execute_batch("DROP TRIGGER fail_append_block;")
            .unwrap();
    }
    let after = store.open_reader(partial_id).unwrap().unwrap();
    assert_eq!(after.pages_done, 1);
    assert_eq!(after.block_count, 1);
    assert!(after.partial);
    assert_eq!(
        store.open_work(partial_id).unwrap().unwrap().word_count,
        words_before
    );
    assert!(store
        .search_local(partial_id, "rejected", 10)
        .unwrap()
        .is_empty());

    let completed = store
        .append_live_page(
            partial_id,
            revision_id,
            2,
            &["Partial second accepted.".to_string()],
        )
        .unwrap();
    assert!(completed.complete);
    assert_eq!(completed.manifest.pages_done, 2);

    drop(store);
    fs::remove_dir_all(folder).unwrap();
}

fn insert_raw_downloaded_work(
    conn: &rusqlite::Connection,
    work_id: &str,
    title: &str,
    blocks: &[(i64, String)],
    permission: Option<&str>,
) {
    conn.execute(
        "INSERT INTO work(id, cover_key, title, author, category, content_type, source_id, word_count)
         VALUES (?1, ?1, ?2, 'A. Reed', 'FICTION', 'story', 'raw-story', ?3)",
        rusqlite::params![work_id, title, blocks.len() as i64],
    )
    .unwrap();
    conn.execute(
        "INSERT INTO revision(work_id, ordinal, created_at, is_current)
         VALUES (?1, 1, 1700000000, 1)",
        [work_id],
    )
    .unwrap();
    let revision_id = conn.last_insert_rowid();
    conn.execute(
        "INSERT INTO chapter(revision_id, idx, title, first_ordinal, block_count)
         VALUES (?1, 0, 'Part one', 0, ?2)",
        rusqlite::params![revision_id, blocks.len() as i64],
    )
    .unwrap();
    for (ordinal, text) in blocks {
        conn.execute(
            "INSERT INTO block(revision_id, ordinal, chapter_index, text, text_hash)
             VALUES (?1, ?2, 0, ?3, ?4)",
            rusqlite::params![revision_id, ordinal, text, text_hash(text)],
        )
        .unwrap();
    }
    conn.execute(
        "INSERT INTO downloaded_revision(work_id, revision_id) VALUES (?1, ?2)",
        rusqlite::params![work_id, revision_id],
    )
    .unwrap();
    if let Some(value) = permission {
        let value = value.replace("{rev}", &revision_id.to_string());
        conn.execute(
            "INSERT OR REPLACE INTO meta(key, value) VALUES (?1, ?2)",
            rusqlite::params![format!("work_export_permission:{work_id}"), value],
        )
        .unwrap();
    }
}

#[test]
fn export_requires_explicit_permission_and_reimport_does_not_grant_it() {
    let folder = temp_folder("permission");
    let source_path = folder.join("source.db");
    let mut source = Store::open(source_path.to_str().unwrap()).unwrap();
    source.seed(&seed_payload()).unwrap();

    let allowed_id = "lit:allowed";
    let allowed_text = "ALLOWED-MARKER prose stays export eligible.";
    publish_export_eligible_work(&mut source, allowed_id, allowed_text);

    let legacy_id = "lit:legacy-unknown";
    let legacy_text = "LEGACY-MARKER prose stays readable only.";
    let legacy_generation = start_download_job_for(&mut source, legacy_id);
    source
        .upsert_live_work(&saved_work(legacy_id, legacy_text, Some(legacy_generation)))
        .unwrap();
    let legacy_manifest = source.open_reader(legacy_id).unwrap().unwrap();
    let legacy_anchor = anchor_for(legacy_manifest.revision_id, 0, legacy_text, 4);
    source.save_position(legacy_id, &legacy_anchor).unwrap();
    source
        .add_bookmark(legacy_id, &legacy_anchor, Some("Legacy note"))
        .unwrap();
    source.set_saved(legacy_id, true).unwrap();
    source.touch_history(legacy_id).unwrap();
    let list_id = source.create_list("Legacy list").unwrap();
    source.add_to_list(list_id, legacy_id).unwrap();

    let denied_id = "lit:denied";
    let denied_text = "DENIED-MARKER prose stays readable only.";
    publish_saved_work(&mut source, denied_id, denied_text);
    let inferred_id = "lit:inferred";
    let inferred_text = "INFERRED-MARKER prose stays readable only.";
    publish_saved_work(&mut source, inferred_id, inferred_text);
    {
        let conn = rusqlite::Connection::open(&source_path).unwrap();
        for (id, value_prefix) in [(denied_id, "denied"), (inferred_id, "allowed")] {
            let revision_id: i64 = conn
                .query_row(
                    "SELECT revision_id FROM downloaded_revision WHERE work_id = ?1",
                    [id],
                    |row| row.get(0),
                )
                .unwrap();
            conn.execute(
                "INSERT OR REPLACE INTO meta(key, value) VALUES (?1, ?2)",
                rusqlite::params![
                    format!("work_export_permission:{id}"),
                    format!("{value_prefix}:{revision_id}")
                ],
            )
            .unwrap();
        }
    }

    for (id, text) in [
        (allowed_id, allowed_text),
        (legacy_id, legacy_text),
        (denied_id, denied_text),
        (inferred_id, inferred_text),
    ] {
        assert!(source.has_downloaded_copy(id).unwrap());
        let manifest = source.open_reader(id).unwrap().unwrap();
        assert_eq!(
            source
                .read_blocks(manifest.revision_id, 0, 1, i64::MAX)
                .unwrap()[0]
                .text,
            text
        );
    }

    assert!(source
        .record_explicit_export_permission("lit:not-downloaded", 1)
        .is_err());
    assert!(source
        .record_explicit_export_permission(allowed_id, 999_999)
        .is_err());

    let export = source.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 1);
    assert_eq!(export.excluded_downloaded_works, 3);
    assert_eq!(export.excluded_downloaded_works_by_permission, 3);
    assert_eq!(export.excluded_downloaded_works_by_count, 0);
    assert_eq!(export.excluded_downloaded_works_by_validation, 0);
    assert_eq!(export.excluded_downloaded_works_by_size, 0);
    assert!(export.backup_json.contains(allowed_text));
    assert!(!export.backup_json.contains(legacy_text));
    assert!(!export.backup_json.contains(denied_text));
    assert!(!export.backup_json.contains(inferred_text));

    let exported_value: serde_json::Value = serde_json::from_str(&export.backup_json).unwrap();
    let downloaded = exported_value["downloadedWorks"].as_array().unwrap();
    assert_eq!(downloaded.len(), 1);
    assert_eq!(downloaded[0]["workId"], allowed_id);
    assert!(exported_value["history"]
        .as_array()
        .unwrap()
        .iter()
        .any(|entry| entry["workId"] == legacy_id));
    assert!(exported_value["positions"]
        .as_array()
        .unwrap()
        .iter()
        .any(|entry| entry["workId"] == legacy_id));
    assert!(exported_value["bookmarks"]
        .as_array()
        .unwrap()
        .iter()
        .any(|entry| entry["workId"] == legacy_id && entry["note"] == "Legacy note"));
    assert!(exported_value["saved"]
        .as_array()
        .unwrap()
        .iter()
        .any(|entry| entry["workId"] == legacy_id));
    assert!(exported_value["lists"][0]["items"]
        .as_array()
        .unwrap()
        .iter()
        .any(|entry| entry["workId"] == legacy_id));

    let target_path = folder.join("target.db");
    let mut target = Store::open(target_path.to_str().unwrap()).unwrap();
    target.seed(&seed_payload()).unwrap();
    let summary = target
        .restore_local_metadata_backup(export.backup_json.as_bytes())
        .unwrap();
    assert_eq!(summary.restored_downloaded_work_count, 1);
    assert!(summary.story_text_included);
    assert!(target.has_downloaded_copy(allowed_id).unwrap());
    let restored = target.open_reader(allowed_id).unwrap().unwrap();
    assert_eq!(
        target
            .read_blocks(restored.revision_id, 0, 1, i64::MAX)
            .unwrap()[0]
            .text,
        allowed_text
    );

    let reexport = target.export_local_metadata_backup().unwrap();
    assert_eq!(reexport.preview.downloaded_work_count, 0);
    assert!(!reexport.preview.story_text_included);
    assert_eq!(reexport.excluded_downloaded_works_by_permission, 1);
    assert!(!reexport.backup_json.contains(allowed_text));

    // Restoring the same backup twice replaces the downloaded revision without
    // duplicating the copy or granting export permission.
    let duplicate = target
        .restore_local_metadata_backup(export.backup_json.as_bytes())
        .unwrap();
    assert_eq!(duplicate.restored_downloaded_work_count, 1);
    let reexport_after_duplicate = target.export_local_metadata_backup().unwrap();
    assert_eq!(reexport_after_duplicate.preview.downloaded_work_count, 0);
    assert!(!reexport_after_duplicate.backup_json.contains(allowed_text));

    let mut with_imported_flag: serde_json::Value =
        serde_json::from_str(&export.backup_json).unwrap();
    with_imported_flag["downloadedWorks"][0]["exportAllowed"] = serde_json::json!(true);
    let flagged_bytes = serde_json::to_vec(&with_imported_flag).unwrap();
    let error = match target.preview_local_metadata_restore(&flagged_bytes) {
        Ok(_) => panic!("imported flag must be rejected"),
        Err(error) => error,
    };
    assert!(error.contains("invalid backup format"));
    assert!(target
        .restore_local_metadata_backup(&flagged_bytes)
        .is_err());
    let after_flag = target.export_local_metadata_backup().unwrap();
    assert!(!after_flag.backup_json.contains(allowed_text));

    drop(target);
    drop(source);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn upgrade_clears_inferred_export_permissions_and_keeps_legacy_data() {
    let folder = temp_folder("upgrade-permission");
    let path = folder.join("library.db");
    let path_str = path.to_str().unwrap().to_string();
    let inferred_id = "lit:upgrade-inferred";
    let inferred_text = "UPGRADE-INFERRED prose stays readable only.";
    let explicit_id = "lit:upgrade-explicit";
    let explicit_text = "UPGRADE-EXPLICIT prose remains exportable.";
    let legacy_id = "lit:upgrade-legacy";
    let legacy_text = "UPGRADE-LEGACY prose remains readable.";
    {
        let mut store = Store::open(&path_str).unwrap();
        publish_saved_work(&mut store, inferred_id, inferred_text);
        publish_export_eligible_work(&mut store, explicit_id, explicit_text);
        let legacy_generation = start_download_job_for(&mut store, legacy_id);
        store
            .upsert_live_work(&saved_work(legacy_id, legacy_text, Some(legacy_generation)))
            .unwrap();
        let manifest = store.open_reader(legacy_id).unwrap().unwrap();
        let anchor = anchor_for(manifest.revision_id, 0, legacy_text, 5);
        store.save_position(legacy_id, &anchor).unwrap();
        store
            .add_bookmark(legacy_id, &anchor, Some("Kept note"))
            .unwrap();
        store.set_saved(legacy_id, true).unwrap();
        store.touch_history(legacy_id).unwrap();
        let list_id = store.create_list("Kept list").unwrap();
        store.add_to_list(list_id, legacy_id).unwrap();
    }

    // Simulate a 0.3.0 database: schema version 8, an inferred permission row
    // from completed download eligibility, and the old backfill marker.
    {
        let conn = rusqlite::Connection::open(&path).unwrap();
        let inferred_revision: i64 = conn
            .query_row(
                "SELECT revision_id FROM downloaded_revision WHERE work_id = ?1",
                [inferred_id],
                |row| row.get(0),
            )
            .unwrap();
        conn.execute(
            "INSERT OR REPLACE INTO meta(key, value) VALUES (?1, ?2)",
            rusqlite::params![
                format!("work_export_permission:{inferred_id}"),
                format!("allowed:{inferred_revision}")
            ],
        )
        .unwrap();
        conn.execute(
            "INSERT INTO meta(key, value) VALUES ('export_permission_backfill_v1', 'done')
             ON CONFLICT(key) DO UPDATE SET value = excluded.value",
            [],
        )
        .unwrap();
        conn.execute_batch(
            "DROP TABLE reading_jump;
             DROP TABLE highlight;
             DROP TABLE reading_session;
             DELETE FROM schema_migrations WHERE version IN (9,10);",
        )
        .unwrap();
    }

    let mut upgraded = Store::open(&path_str).unwrap();
    assert_eq!(upgraded.schema_version().unwrap(), SCHEMA_VERSION);
    for id in [inferred_id, explicit_id, legacy_id] {
        assert!(upgraded.has_downloaded_copy(id).unwrap());
    }
    for (id, text) in [
        (inferred_id, inferred_text),
        (explicit_id, explicit_text),
        (legacy_id, legacy_text),
    ] {
        let manifest = upgraded.open_reader(id).unwrap().unwrap();
        assert_eq!(
            upgraded
                .read_blocks(manifest.revision_id, 0, 1, i64::MAX)
                .unwrap()[0]
                .text,
            text
        );
    }
    assert!(upgraded.is_saved(legacy_id).unwrap());
    assert_eq!(
        upgraded.list_bookmarks(legacy_id).unwrap()[0]
            .note
            .as_deref(),
        Some("Kept note")
    );
    assert_eq!(upgraded.list_lists().unwrap()[0].name, "Kept list");
    {
        let conn = rusqlite::Connection::open(&path).unwrap();
        let inferred_rows: i64 = conn
            .query_row(
                "SELECT COUNT(*) FROM meta WHERE key = ?1",
                [format!("work_export_permission:{inferred_id}")],
                |row| row.get(0),
            )
            .unwrap();
        assert_eq!(inferred_rows, 0);
        let backfill_marker: i64 = conn
            .query_row(
                "SELECT COUNT(*) FROM meta WHERE key = 'export_permission_backfill_v1'",
                [],
                |row| row.get(0),
            )
            .unwrap();
        assert_eq!(backfill_marker, 0);
    }

    let export = upgraded.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 1);
    assert_eq!(export.excluded_downloaded_works_by_permission, 2);
    assert!(export.backup_json.contains(explicit_text));
    assert!(!export.backup_json.contains(inferred_text));
    assert!(!export.backup_json.contains(legacy_text));
    assert!(export.backup_json.contains(legacy_id));

    drop(upgraded);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn new_download_is_not_export_eligible_until_explicit_and_replacement_drops_it() {
    let folder = temp_folder("new-download");
    let path = folder.join("downloads.db");
    let mut store = Store::open(path.to_str().unwrap()).unwrap();

    let id = "lit:new-download";
    let first_text = "FIRST-DOWNLOAD prose stays local.";
    publish_saved_work(&mut store, id, first_text);
    let first_revision = store.open_reader(id).unwrap().unwrap().revision_id;

    assert!(store.has_downloaded_copy(id).unwrap());
    assert!(store
        .list_works("offline")
        .unwrap()
        .iter()
        .any(|work| work.id == id));
    let manifest = store.open_reader(id).unwrap().unwrap();
    assert_eq!(
        store
            .read_blocks(manifest.revision_id, 0, 1, i64::MAX)
            .unwrap()[0]
            .text,
        first_text
    );

    let export = store.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 0);
    assert!(!export.preview.story_text_included);
    assert_eq!(export.excluded_downloaded_works_by_permission, 1);
    assert!(!export.backup_json.contains(first_text));

    store
        .record_explicit_export_permission(id, first_revision)
        .unwrap();
    let export = store.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 1);
    assert_eq!(export.excluded_downloaded_works_by_permission, 0);
    assert!(export.backup_json.contains(first_text));

    // Replacing the saved revision must not inherit the old revision's
    // explicit export permission.
    let replacement_text = "REPLACEMENT-DOWNLOAD prose needs explicit permission.";
    publish_saved_work(&mut store, id, replacement_text);
    let replacement_revision = store.open_reader(id).unwrap().unwrap().revision_id;
    assert_ne!(replacement_revision, first_revision);
    let manifest = store.open_reader(id).unwrap().unwrap();
    assert_eq!(
        store
            .read_blocks(manifest.revision_id, 0, 1, i64::MAX)
            .unwrap()[0]
            .text,
        replacement_text
    );
    let export = store.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 0);
    assert_eq!(export.excluded_downloaded_works_by_permission, 1);
    assert!(!export.backup_json.contains(replacement_text));
    assert!(!export.backup_json.contains(first_text));

    store
        .record_explicit_export_permission(id, replacement_revision)
        .unwrap();
    let export = store.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 1);
    assert_eq!(export.excluded_downloaded_works_by_permission, 0);
    assert!(export.backup_json.contains(replacement_text));

    drop(store);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn failed_refresh_keeps_last_complete_copy_readable() {
    let folder = temp_folder("failed-refresh");
    let path = folder.join("refresh.db");
    let mut store = Store::open(path.to_str().unwrap()).unwrap();

    let id = "lit:refresh";
    let kept_text = "LAST-COMPLETE prose stays readable.";
    publish_saved_work(&mut store, id, kept_text);
    let kept_revision = store.open_reader(id).unwrap().unwrap().revision_id;
    store
        .record_explicit_export_permission(id, kept_revision)
        .unwrap();
    let generation = start_download_job_for(&mut store, id);
    store
        .fail_download_job(id, generation, "network interrupted")
        .unwrap();
    assert!(store
        .upsert_live_work(&saved_work(id, "REJECTED-REFRESH prose.", Some(generation)))
        .is_err());

    let unpermitted_id = "lit:refresh-unpermitted";
    let unpermitted_text = "UNPERMITTED-LAST-COMPLETE prose stays readable.";
    publish_saved_work(&mut store, unpermitted_id, unpermitted_text);
    let unpermitted_generation = start_download_job_for(&mut store, unpermitted_id);
    store
        .fail_download_job(
            unpermitted_id,
            unpermitted_generation,
            "network interrupted",
        )
        .unwrap();
    assert!(store
        .upsert_live_work(&saved_work(
            unpermitted_id,
            "REJECTED-UNPERMITTED-REFRESH prose.",
            Some(unpermitted_generation),
        ))
        .is_err());

    for (work_id, text) in [(id, kept_text), (unpermitted_id, unpermitted_text)] {
        assert!(store.has_downloaded_copy(work_id).unwrap());
        let manifest = store.open_reader(work_id).unwrap().unwrap();
        assert_eq!(
            store
                .read_blocks(manifest.revision_id, 0, 1, i64::MAX)
                .unwrap()[0]
                .text,
            text
        );
    }
    assert_eq!(store.search_all("COMPLETE", 10).unwrap().len(), 2);
    let export = store.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 1);
    assert_eq!(export.excluded_downloaded_works_by_permission, 1);
    assert!(export.backup_json.contains(kept_text));
    assert!(!export.backup_json.contains(unpermitted_text));
    assert!(!export.backup_json.contains("REJECTED-REFRESH"));
    assert!(!export.backup_json.contains("REJECTED-UNPERMITTED-REFRESH"));

    drop(store);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn restore_preserves_existing_download_not_in_backup() {
    let folder = temp_folder("restore-keeps-local-download");
    let source_path = folder.join("source.db");
    let mut source = Store::open(source_path.to_str().unwrap()).unwrap();
    source.seed(&seed_payload()).unwrap();
    let alpha = source.open_reader("work:alpha").unwrap().unwrap();
    let alpha_text = source
        .read_blocks(alpha.revision_id, 0, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let anchor = anchor_for(alpha.revision_id, 0, &alpha_text, 2);
    source.save_position("work:alpha", &anchor).unwrap();
    source
        .add_bookmark("work:alpha", &anchor, Some("Backup note"))
        .unwrap();
    source.set_saved("work:alpha", true).unwrap();
    source.touch_history("work:alpha").unwrap();
    let backup = source.export_local_metadata_backup().unwrap().backup_json;

    let target_path = folder.join("target.db");
    let mut target = Store::open(target_path.to_str().unwrap()).unwrap();
    target.seed(&seed_payload()).unwrap();
    let extra_id = "lit:local-extra";
    let extra_text = "LOCAL-ONLY prose stays on device.";
    publish_saved_work(&mut target, extra_id, extra_text);
    target.touch_history(extra_id).unwrap();

    let summary = target
        .restore_local_metadata_backup(backup.as_bytes())
        .unwrap();
    assert_eq!(summary.restored_downloaded_work_count, 0);
    assert_eq!(summary.kept_local_downloaded_work_count, 1);
    assert!(!summary.story_text_included);
    assert!(target.has_downloaded_copy(extra_id).unwrap());
    let manifest = target.open_reader(extra_id).unwrap().unwrap();
    assert_eq!(
        target
            .read_blocks(manifest.revision_id, 0, 1, i64::MAX)
            .unwrap()[0]
            .text,
        extra_text
    );
    assert!(target
        .list_works("offline")
        .unwrap()
        .iter()
        .any(|work| work.id == extra_id));
    assert_eq!(target.search_all("LOCAL", 10).unwrap().len(), 1);
    // Metadata came from the backup while the local copy stayed readable.
    assert!(!target
        .list_works("history")
        .unwrap()
        .iter()
        .any(|work| work.id == extra_id));
    assert!(target.is_saved("work:alpha").unwrap());
    assert_eq!(
        target.list_bookmarks("work:alpha").unwrap()[0]
            .note
            .as_deref(),
        Some("Backup note")
    );

    drop(target);
    drop(source);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn export_excludes_downloaded_works_beyond_count_limit() {
    let folder = temp_folder("count-limit");
    let path = folder.join("count.db");
    let mut store = Store::open(path.to_str().unwrap()).unwrap();
    {
        let mut conn = rusqlite::Connection::open(&path).unwrap();
        let tx = conn.transaction().unwrap();
        for index in 0..513 {
            let id = format!("lit:count-{index:04}");
            let text = format!("Count story {index}.");
            insert_raw_downloaded_work(
                &tx,
                &id,
                &format!("Count {index}"),
                &[(0, text)],
                Some("explicit:{rev}"),
            );
        }
        tx.commit().unwrap();
    }

    let export = store.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 512);
    assert_eq!(export.excluded_downloaded_works, 1);
    assert_eq!(export.excluded_downloaded_works_by_count, 1);
    assert_eq!(export.excluded_downloaded_works_by_permission, 0);
    assert_eq!(export.excluded_downloaded_works_by_validation, 0);
    assert_eq!(export.excluded_downloaded_works_by_size, 0);
    assert!(export.backup_json.len() <= 16 * 1024 * 1024);
    let value: serde_json::Value = serde_json::from_str(&export.backup_json).unwrap();
    let downloaded = value["downloadedWorks"].as_array().unwrap();
    assert_eq!(downloaded.len(), 512);
    assert!(downloaded
        .iter()
        .any(|work| work["workId"] == "lit:count-0000"));
    assert!(!downloaded
        .iter()
        .any(|work| work["workId"] == "lit:count-0512"));
    assert!(!export.backup_json.contains("Count story 512."));

    drop(store);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn export_reports_validation_and_size_exclusions_without_prose() {
    let folder = temp_folder("validation-size");
    let path = folder.join("sizes.db");
    let mut store = Store::open(path.to_str().unwrap()).unwrap();
    let valid_id = "lit:valid";
    let valid_text = "VALID-MARKER prose is exportable.";
    publish_export_eligible_work(&mut store, valid_id, valid_text);
    {
        let mut conn = rusqlite::Connection::open(&path).unwrap();
        let tx = conn.transaction().unwrap();
        insert_raw_downloaded_work(
            &tx,
            "lit:invalid-empty",
            "Invalid Empty",
            &[],
            Some("explicit:{rev}"),
        );
        let long_text = format!("OVERSIZE-VALIDATION-MARKER {}", "x".repeat(70_000));
        insert_raw_downloaded_work(
            &tx,
            "lit:invalid-long",
            "Invalid Long",
            &[(0, long_text)],
            Some("explicit:{rev}"),
        );
        let large_text = format!("SIZEB-{}", "b".repeat(60_000));
        let blocks: Vec<(i64, String)> = (0..145)
            .map(|ordinal| (ordinal, large_text.clone()))
            .collect();
        insert_raw_downloaded_work(
            &tx,
            "lit:size-large",
            "Size Large",
            &blocks,
            Some("explicit:{rev}"),
        );
        tx.commit().unwrap();
    }

    let export = store.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 1);
    assert_eq!(export.excluded_downloaded_works, 3);
    assert_eq!(export.excluded_downloaded_works_by_validation, 2);
    assert_eq!(export.excluded_downloaded_works_by_size, 1);
    assert_eq!(export.excluded_downloaded_works_by_permission, 0);
    assert_eq!(export.excluded_downloaded_works_by_count, 0);
    assert!(export.backup_json.len() <= 16 * 1024 * 1024);
    assert!(export.backup_json.contains(valid_text));
    assert!(!export.backup_json.contains("OVERSIZE-VALIDATION-MARKER"));
    assert!(!export.backup_json.contains("SIZEB-"));
    let value: serde_json::Value = serde_json::from_str(&export.backup_json).unwrap();
    let downloaded = value["downloadedWorks"].as_array().unwrap();
    assert_eq!(downloaded.len(), 1);
    assert_eq!(downloaded[0]["workId"], valid_id);

    drop(store);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn backup_codec_enforces_sixteen_mib_bound_and_rejects_bad_input() {
    use litapp_core::backup::{
        self, DownloadedBlockBackup, DownloadedChapterBackup, DownloadedWorkBackup,
        LocalMetadataBackup, BACKUP_FORMAT, BACKUP_VERSION, MAX_BACKUP_BYTES,
    };

    assert_eq!(MAX_BACKUP_BYTES, 16 * 1024 * 1024);
    let oversized_input = vec![b' '; MAX_BACKUP_BYTES + 1];
    let oversized_error = match backup::validate_and_preview(&oversized_input) {
        Ok(_) => panic!("oversized backup must be rejected"),
        Err(error) => error,
    };
    assert_eq!(oversized_error, "backup exceeds maximum size");
    assert!(backup::validate_and_preview(b"").is_err());
    assert!(backup::validate_and_preview(b"{not json").is_err());

    let oversized_block_text = "a".repeat(65_536);
    let oversized_block_hash = text_hash(&oversized_block_text);
    let blocks: Vec<DownloadedBlockBackup> = (0..260)
        .map(|ordinal| DownloadedBlockBackup {
            ordinal,
            chapter_index: 0,
            text: oversized_block_text.clone(),
            text_hash: oversized_block_hash.clone(),
        })
        .collect();
    let oversized = LocalMetadataBackup {
        format: BACKUP_FORMAT.into(),
        version: BACKUP_VERSION,
        exported_at_millis: 0,
        history: Vec::new(),
        positions: Vec::new(),
        bookmarks: Vec::new(),
        saved: Vec::new(),
        lists: Vec::new(),
        downloaded_works: vec![DownloadedWorkBackup {
            work_id: "lit:oversized".into(),
            cover_key: "lit:oversized".into(),
            title: "Oversized".into(),
            author: "A. Reed".into(),
            category: "FICTION".into(),
            content_type: "story".into(),
            source_id: Some("oversized".into()),
            word_count: 1,
            revision_ordinal: 1,
            created_at_seconds: 0,
            chapters: vec![DownloadedChapterBackup {
                index: 0,
                title: "Part one".into(),
                first_ordinal: 0,
                block_count: 260,
            }],
            blocks,
        }],
    };
    assert_eq!(
        backup::encode(&oversized).unwrap_err(),
        "backup exceeds maximum size"
    );
}

#[test]
fn malformed_truncated_and_oversized_restore_inputs_leave_store_unchanged() {
    use litapp_core::backup::MAX_BACKUP_BYTES;

    let folder = temp_folder("bad-input");
    let path = folder.join("store.db");
    let mut store = Store::open(path.to_str().unwrap()).unwrap();
    store.seed(&seed_payload()).unwrap();
    let alpha = store.open_reader("work:alpha").unwrap().unwrap();
    let alpha_text = store
        .read_blocks(alpha.revision_id, 0, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let anchor = anchor_for(alpha.revision_id, 0, &alpha_text, 2);
    store.save_position("work:alpha", &anchor).unwrap();
    store
        .add_bookmark("work:alpha", &anchor, Some("Keep"))
        .unwrap();
    let backup = store.export_local_metadata_backup().unwrap().backup_json;
    let truncated = &backup.as_bytes()[..backup.len() / 2];

    let oversized_input = vec![b' '; MAX_BACKUP_BYTES + 1];
    for bad in [
        b"".as_slice(),
        b"not a backup".as_slice(),
        truncated,
        oversized_input.as_slice(),
    ] {
        assert!(store.preview_local_metadata_restore(bad).is_err());
        assert!(store.restore_local_metadata_backup(bad).is_err());
    }
    assert_eq!(store.list_bookmarks("work:alpha").unwrap().len(), 1);
    assert_eq!(
        store.list_bookmarks("work:alpha").unwrap()[0]
            .note
            .as_deref(),
        Some("Keep")
    );
    assert_eq!(store.list_works("history").unwrap().len(), 0);

    drop(store);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn backup_v2_validation_rejects_malformed_downloaded_works() {
    let folder = temp_folder("backup-malformed-v2");
    let source_path = folder.join("source.db");
    let mut source = Store::open(source_path.to_str().unwrap()).unwrap();
    source.seed(&seed_payload()).unwrap();
    publish_export_eligible_work(
        &mut source,
        "lit:malformed-saved",
        "Malformed saved story body.",
    );
    let export = source.export_local_metadata_backup().unwrap();
    assert!(export.backup_json.contains("downloadedWorks"));

    let target_path = folder.join("target.db");
    let mut target = Store::open(target_path.to_str().unwrap()).unwrap();
    target.seed(&seed_payload()).unwrap();
    assert_eq!(target.list_works("history").unwrap().len(), 0);

    for case in [
        "ordinal_gap",
        "wrong_hash",
        "blank_text",
        "missing_chapter_ref",
        "no_chapters",
        "wrong_chapter_count",
        "wrong_first_ordinal",
    ] {
        let mut value: serde_json::Value = serde_json::from_str(&export.backup_json).unwrap();
        match case {
            "ordinal_gap" => {
                value["downloadedWorks"][0]["blocks"][0]["ordinal"] = serde_json::json!(5)
            }
            "wrong_hash" => {
                value["downloadedWorks"][0]["blocks"][0]["textHash"] =
                    serde_json::json!("0000000000000000")
            }
            "blank_text" => {
                value["downloadedWorks"][0]["blocks"][0]["text"] = serde_json::json!("   ");
                value["downloadedWorks"][0]["blocks"][0]["textHash"] =
                    serde_json::json!(text_hash("   "));
            }
            "missing_chapter_ref" => {
                value["downloadedWorks"][0]["blocks"][0]["chapterIndex"] = serde_json::json!(9)
            }
            "no_chapters" => value["downloadedWorks"][0]["chapters"] = serde_json::json!([]),
            "wrong_chapter_count" => {
                value["downloadedWorks"][0]["chapters"][0]["blockCount"] = serde_json::json!(99)
            }
            "wrong_first_ordinal" => {
                value["downloadedWorks"][0]["chapters"][0]["firstOrdinal"] = serde_json::json!(7)
            }
            _ => unreachable!(),
        }
        let bad = serde_json::to_vec(&value).unwrap();
        assert!(
            target.preview_local_metadata_restore(&bad).is_err(),
            "preview accepted {case}"
        );
        assert!(
            target.restore_local_metadata_backup(&bad).is_err(),
            "restore accepted {case}"
        );
        assert_eq!(
            target.list_works("history").unwrap().len(),
            0,
            "store changed for {case}"
        );
    }

    drop(target);
    drop(source);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn multi_chapter_published_download_does_not_claim_single_page_total() {
    let folder = temp_folder("multi-chapter-pages-total");
    let source_path = folder.join("source.db");
    let mut source = Store::open(source_path.to_str().unwrap()).unwrap();
    source.seed(&seed_payload()).unwrap();
    let id = "lit:multi-page-saved";
    let generation = start_download_job_for(&mut source, id);
    source
        .set_download_job_progress(id, generation, 2, 2)
        .unwrap();
    let mut payload = saved_work(id, "Unused single-page body.", Some(generation));
    payload.chapters = vec![
        SeedChapter {
            title: "Page 1".into(),
            paragraphs: vec!["First saved page.".into()],
        },
        SeedChapter {
            title: "Page 2".into(),
            paragraphs: vec!["Second saved page.".into()],
        },
    ];
    source.upsert_live_work(&payload).unwrap();
    let manifest = source.open_reader(id).unwrap().unwrap();
    assert!(!manifest.partial);
    assert_eq!((manifest.pages_total, manifest.pages_done), (0, 2));

    source
        .record_explicit_export_permission(id, manifest.revision_id)
        .unwrap();
    let export = source.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 1);

    let target_path = folder.join("target.db");
    let mut target = Store::open(target_path.to_str().unwrap()).unwrap();
    target.seed(&seed_payload()).unwrap();
    let summary = target
        .restore_local_metadata_backup(export.backup_json.as_bytes())
        .unwrap();
    assert_eq!(summary.restored_downloaded_work_count, 1);
    let restored = target.open_reader(id).unwrap().unwrap();
    assert_eq!((restored.pages_total, restored.pages_done), (0, 2));
    assert_eq!(restored.chapters.len(), 2);

    drop(target);
    drop(source);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn v2_restore_rejects_bundled_collisions_invalid_namespaces_and_blank_metadata() {
    let folder = temp_folder("restore-target-validation");
    let source_path = folder.join("source.db");
    let mut source = Store::open(source_path.to_str().unwrap()).unwrap();
    source.seed(&seed_payload()).unwrap();
    publish_export_eligible_work(&mut source, "lit:restore-safe", "Valid restore prose.");
    let export = source.export_local_metadata_backup().unwrap();
    let base: serde_json::Value = serde_json::from_str(&export.backup_json).unwrap();

    let target_path = folder.join("target.db");
    let mut target = Store::open(target_path.to_str().unwrap()).unwrap();
    target.seed(&seed_payload()).unwrap();
    let local_id = "lit:local-cache";
    target
        .upsert_live_work(&LiveWorkPayload {
            work_id: local_id.into(),
            cover_key: local_id.into(),
            title: "Local Cache".into(),
            author: "A. Reed".into(),
            category: "FICTION".into(),
            content_type: "story".into(),
            source_id: "local-cache".into(),
            chapters: vec![SeedChapter {
                title: "One".into(),
                paragraphs: vec!["LOCAL-CACHE prose.".into()],
            }],
            mark_downloaded: false,
            download_generation: None,
        })
        .unwrap();
    let alpha = target.open_reader("work:alpha").unwrap().unwrap();
    let alpha_text = target
        .read_blocks(alpha.revision_id, 0, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let alpha_anchor = anchor_for(alpha.revision_id, 0, &alpha_text, 2);
    target.save_position("work:alpha", &alpha_anchor).unwrap();
    target
        .add_bookmark("work:alpha", &alpha_anchor, Some("Keep"))
        .unwrap();

    fn mutated(base: &serde_json::Value, change: impl FnOnce(&mut serde_json::Value)) -> Vec<u8> {
        let mut value = base.clone();
        change(&mut value);
        serde_json::to_vec(&value).unwrap()
    }
    let cases: Vec<(&str, Vec<u8>)> = vec![
        (
            "bundled_work_id",
            mutated(&base, |value| {
                value["downloadedWorks"][0]["workId"] = serde_json::json!("work:alpha");
            }),
        ),
        (
            "invalid_namespace",
            mutated(&base, |value| {
                value["downloadedWorks"][0]["workId"] = serde_json::json!("fixture:evil");
            }),
        ),
        (
            "local_nondownloaded_collision",
            mutated(&base, |value| {
                value["downloadedWorks"][0]["workId"] = serde_json::json!(local_id);
                value["downloadedWorks"][0]["coverKey"] = serde_json::json!(local_id);
            }),
        ),
        (
            "blank_title",
            mutated(&base, |value| {
                value["downloadedWorks"][0]["title"] = serde_json::json!("   ")
            }),
        ),
        (
            "blank_author",
            mutated(&base, |value| {
                value["downloadedWorks"][0]["author"] = serde_json::json!(" \t")
            }),
        ),
        (
            "blank_category",
            mutated(&base, |value| {
                value["downloadedWorks"][0]["category"] = serde_json::json!("  ")
            }),
        ),
        (
            "blank_content_type",
            mutated(&base, |value| {
                value["downloadedWorks"][0]["contentType"] = serde_json::json!(" ")
            }),
        ),
        (
            "blank_chapter_title",
            mutated(&base, |value| {
                value["downloadedWorks"][0]["chapters"][0]["title"] = serde_json::json!("  ")
            }),
        ),
    ];
    for (case, bytes) in cases {
        assert!(
            target.preview_local_metadata_restore(&bytes).is_err(),
            "preview accepted {case}"
        );
        assert!(
            target.restore_local_metadata_backup(&bytes).is_err(),
            "restore accepted {case}"
        );
        assert_eq!(
            target.open_work("work:alpha").unwrap().unwrap().title,
            "Alpha Story",
            "seeded title changed for {case}"
        );
        assert_eq!(
            target
                .open_reader("work:alpha")
                .unwrap()
                .unwrap()
                .block_count,
            1,
            "seeded body changed for {case}"
        );
        assert_eq!(
            target.open_work(local_id).unwrap().unwrap().title,
            "Local Cache",
            "local cache changed for {case}"
        );
        assert_eq!(
            target.list_bookmarks("work:alpha").unwrap().len(),
            1,
            "metadata changed for {case}"
        );
        assert!(target.list_works("history").unwrap().is_empty());
    }

    // A cover key already owned by a different local work is a conflict even
    // when the imported identity is new: leaving it to the insert would fail
    // after preview had promised the work was available.
    let cover_collision = mutated(&base, |value| {
        value["downloadedWorks"][0]["workId"] = serde_json::json!("lit:cover-import");
        value["downloadedWorks"][0]["coverKey"] = serde_json::json!(local_id);
    });
    let preview_error = target
        .preview_local_metadata_restore(&cover_collision)
        .unwrap_err();
    let restore_error = target
        .restore_local_metadata_backup(&cover_collision)
        .unwrap_err();
    for error in [preview_error, restore_error] {
        assert!(
            error.contains("conflicts with an existing local work"),
            "unexpected cover key collision error: {error}"
        );
    }
    assert!(!target.has_downloaded_copy("lit:cover-import").unwrap());
    assert_eq!(
        target.open_work(local_id).unwrap().unwrap().title,
        "Local Cache"
    );

    let summary = target
        .restore_local_metadata_backup(export.backup_json.as_bytes())
        .unwrap();
    assert_eq!(summary.restored_downloaded_work_count, 1);
    assert_eq!(
        target.open_work("work:alpha").unwrap().unwrap().title,
        "Alpha Story"
    );
    assert_eq!(
        target.open_work(local_id).unwrap().unwrap().title,
        "Local Cache"
    );
    assert!(target.has_downloaded_copy("lit:restore-safe").unwrap());

    drop(target);
    drop(source);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn backup_v2_validation_rejects_empty_chapter_and_overlapping_block_ranges() {
    use litapp_core::backup::{BACKUP_FORMAT, BACKUP_VERSION};

    let folder = temp_folder("backup-linkage");
    let target_path = folder.join("target.db");
    let mut target = Store::open(target_path.to_str().unwrap()).unwrap();
    target.seed(&seed_payload()).unwrap();

    let block = |ordinal: i64, chapter_index: i64, text: &str| {
        serde_json::json!({
            "ordinal": ordinal,
            "chapterIndex": chapter_index,
            "text": text,
            "textHash": text_hash(text),
        })
    };
    let work = |work_id: &str, chapters: serde_json::Value, blocks: serde_json::Value| {
        serde_json::json!({
            "workId": work_id,
            "coverKey": work_id,
            "title": "Malformed",
            "author": "A. Reed",
            "category": "FICTION",
            "contentType": "story",
            "sourceId": "malformed",
            "wordCount": 3,
            "revisionOrdinal": 1,
            "createdAtSeconds": 0,
            "chapters": chapters,
            "blocks": blocks,
        })
    };
    let backup = |downloaded_work: serde_json::Value| {
        serde_json::json!({
            "format": BACKUP_FORMAT,
            "version": BACKUP_VERSION,
            "exportedAtMillis": 0,
            "history": [],
            "positions": [],
            "bookmarks": [],
            "saved": [],
            "lists": [],
            "downloadedWorks": [downloaded_work],
        })
    };
    let empty_chapter = backup(work(
        "lit:empty-chapter",
        serde_json::json!([
            {"index": 0, "title": "Page 1", "firstOrdinal": 0, "blockCount": 1},
            {"index": 1, "title": "Page 2", "firstOrdinal": 1, "blockCount": 0}
        ]),
        serde_json::json!([block(0, 0, "Only block.")]),
    ));
    let overlapping_ranges = backup(work(
        "lit:overlapping-ranges",
        serde_json::json!([
            {"index": 0, "title": "Page 1", "firstOrdinal": 0, "blockCount": 2},
            {"index": 1, "title": "Page 2", "firstOrdinal": 1, "blockCount": 1}
        ]),
        serde_json::json!([
            block(0, 0, "First block."),
            block(1, 1, "Second block."),
            block(2, 0, "Third block.")
        ]),
    ));

    for (case, value) in [
        ("empty_chapter", empty_chapter),
        ("overlapping_ranges", overlapping_ranges),
    ] {
        let bytes = serde_json::to_vec(&value).unwrap();
        assert!(
            target.preview_local_metadata_restore(&bytes).is_err(),
            "preview accepted {case}"
        );
        assert!(
            target.restore_local_metadata_backup(&bytes).is_err(),
            "restore accepted {case}"
        );
        assert!(target.open_work("lit:empty-chapter").unwrap().is_none());
        assert!(target
            .open_work("lit:overlapping-ranges")
            .unwrap()
            .is_none());
        assert_eq!(target.list_works("history").unwrap().len(), 0);
    }

    drop(target);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn export_permission_matrix_requires_exact_current_revision_and_never_serializes_grants() {
    let folder = temp_folder("export-matrix");
    let path = folder.join("matrix.db");
    let mut store = Store::open(path.to_str().unwrap()).unwrap();

    let exact_id = "lit:matrix-exact";
    let exact_marker = "MATRIX-EXACT prose is the only exportable copy.";
    let mut excluded: Vec<(String, String)> = Vec::new();
    {
        let conn = rusqlite::Connection::open(&path).unwrap();
        insert_raw_downloaded_work(
            &conn,
            exact_id,
            "Exact",
            &[(0, exact_marker.to_string())],
            Some("explicit:{rev}"),
        );
        let exact_revision: i64 = conn
            .query_row(
                "SELECT revision_id FROM downloaded_revision WHERE work_id = ?1",
                [exact_id],
                |row| row.get(0),
            )
            .unwrap();

        let cases: Vec<(&str, Option<String>)> = vec![
            ("lit:matrix-missing", None),
            ("lit:matrix-denied", Some("denied:{rev}".to_string())),
            ("lit:matrix-legacy", Some("allowed:{rev}".to_string())),
            ("lit:matrix-inferred", Some("inferred:{rev}".to_string())),
            ("lit:matrix-empty", Some(String::new())),
            ("lit:matrix-bare", Some("explicit".to_string())),
            ("lit:matrix-colon", Some("explicit:".to_string())),
            ("lit:matrix-alpha", Some("explicit:abc".to_string())),
            ("lit:matrix-space", Some(" explicit:{rev}".to_string())),
            ("lit:matrix-suffix", Some("explicit:{rev}x".to_string())),
            ("lit:matrix-zero", Some("explicit:0".to_string())),
            ("lit:matrix-negative", Some("explicit:-1".to_string())),
            ("lit:matrix-stale", Some("explicit:999999".to_string())),
            (
                "lit:matrix-foreign",
                Some(format!("explicit:{exact_revision}")),
            ),
        ];
        for (index, (work_id, permission)) in cases.into_iter().enumerate() {
            let marker = format!("MATRIX-{index} prose stays readable only.");
            insert_raw_downloaded_work(
                &conn,
                work_id,
                "Excluded",
                &[(0, marker.clone())],
                permission.as_deref(),
            );
            excluded.push((work_id.to_string(), marker));
        }
    }
    store.touch_history("lit:matrix-missing").unwrap();
    store.set_saved("lit:matrix-denied", true).unwrap();

    let export = store.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 1);
    assert_eq!(export.excluded_downloaded_works, excluded.len());
    assert_eq!(
        export.excluded_downloaded_works_by_permission,
        excluded.len()
    );
    assert_eq!(export.excluded_downloaded_works_by_count, 0);
    assert_eq!(export.excluded_downloaded_works_by_validation, 0);
    assert_eq!(export.excluded_downloaded_works_by_size, 0);

    let value: serde_json::Value = serde_json::from_str(&export.backup_json).unwrap();
    let downloaded = value["downloadedWorks"].as_array().unwrap();
    assert_eq!(downloaded.len(), 1);
    assert_eq!(downloaded[0]["workId"], exact_id);
    assert!(export.backup_json.contains(exact_marker));
    for (work_id, marker) in &excluded {
        assert!(
            !export.backup_json.contains(marker),
            "{work_id} story text leaked into the backup"
        );
    }
    assert!(!export.backup_json.contains("work_export_permission"));
    assert!(!export.backup_json.contains("explicit:"));
    assert!(!export.backup_json.contains("allowed:"));
    assert!(!export.backup_json.contains("denied:"));
    assert!(!export.backup_json.contains("inferred:"));
    assert!(value["history"]
        .as_array()
        .unwrap()
        .iter()
        .any(|entry| entry["workId"] == "lit:matrix-missing"));
    assert!(value["saved"]
        .as_array()
        .unwrap()
        .iter()
        .any(|entry| entry["workId"] == "lit:matrix-denied"));

    // Removing the copy clears the grant, drops the text and keeps metadata.
    store.touch_history(exact_id).unwrap();
    store.remove_download(exact_id).unwrap();
    let grants: i64 = rusqlite::Connection::open(&path)
        .unwrap()
        .query_row(
            "SELECT COUNT(*) FROM meta WHERE key = 'work_export_permission:' || ?1",
            [exact_id],
            |row| row.get(0),
        )
        .unwrap();
    assert_eq!(grants, 0);
    assert!(store
        .record_explicit_export_permission(exact_id, 1)
        .is_err());

    let after = store.export_local_metadata_backup().unwrap();
    assert_eq!(after.preview.downloaded_work_count, 0);
    assert!(!after.backup_json.contains(exact_marker));
    assert_eq!(
        after.excluded_downloaded_works_by_permission,
        excluded.len()
    );
    let after_value: serde_json::Value = serde_json::from_str(&after.backup_json).unwrap();
    assert!(after_value["history"]
        .as_array()
        .unwrap()
        .iter()
        .any(|entry| entry["workId"] == exact_id));

    drop(store);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn restore_replaces_authorised_copy_and_never_reuses_the_old_grant() {
    let folder = temp_folder("restore-replaces-authorised");
    let id = "lit:restore-replace";

    let target_path = folder.join("target.db");
    let mut target = Store::open(target_path.to_str().unwrap()).unwrap();
    target.seed(&seed_payload()).unwrap();
    publish_saved_work(&mut target, id, "The OLDTARGETMARKER passage stays local.");
    let old_revision = target.open_reader(id).unwrap().unwrap().revision_id;
    target
        .record_explicit_export_permission(id, old_revision)
        .unwrap();
    let before = target.export_local_metadata_backup().unwrap();
    assert_eq!(before.preview.downloaded_work_count, 1);
    assert!(before.backup_json.contains("OLDTARGETMARKER"));

    let source_path = folder.join("source.db");
    let mut source = Store::open(source_path.to_str().unwrap()).unwrap();
    source.seed(&seed_payload()).unwrap();
    publish_export_eligible_work(&mut source, id, "The RESTOREDMARKER passage replaces it.");
    let backup = source.export_local_metadata_backup().unwrap();
    assert!(backup.backup_json.contains("RESTOREDMARKER"));

    let summary = target
        .restore_local_metadata_backup(backup.backup_json.as_bytes())
        .unwrap();
    assert_eq!(summary.restored_downloaded_work_count, 1);
    assert_eq!(summary.kept_local_downloaded_work_count, 0);

    let restored = target.open_reader(id).unwrap().unwrap();
    assert_ne!(restored.revision_id, old_revision);
    let text = target
        .read_blocks(restored.revision_id, 0, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    assert!(text.contains("RESTOREDMARKER"));

    // The imported text is readable but not exportable: the old grant named a
    // revision that is no longer this device's saved copy.
    let after = target.export_local_metadata_backup().unwrap();
    assert_eq!(after.preview.downloaded_work_count, 0);
    assert_eq!(after.excluded_downloaded_works_by_permission, 1);
    assert!(!after.backup_json.contains("RESTOREDMARKER"));
    assert!(!after.backup_json.contains("OLDTARGETMARKER"));
    assert!(target
        .record_explicit_export_permission(id, old_revision)
        .is_err());

    // The replacement retired the old revision's bodies and index entries.
    assert!(target
        .read_blocks(old_revision, 0, 1, i64::MAX)
        .unwrap()
        .is_empty());
    {
        let conn = rusqlite::Connection::open(&target_path).unwrap();
        let grants: i64 = conn
            .query_row(
                "SELECT COUNT(*) FROM meta WHERE key = 'work_export_permission:' || ?1",
                [id],
                |row| row.get(0),
            )
            .unwrap();
        assert_eq!(grants, 0);
        let stale_blocks: i64 = conn
            .query_row(
                "SELECT COUNT(*) FROM block WHERE revision_id = ?1",
                [old_revision],
                |row| row.get(0),
            )
            .unwrap();
        let stale_fts: i64 = conn
            .query_row(
                "SELECT COUNT(*) FROM block_fts WHERE revision_id = ?1",
                [old_revision],
                |row| row.get(0),
            )
            .unwrap();
        assert_eq!((stale_blocks, stale_fts), (0, 0));
        let old_text: i64 = conn
            .query_row(
                "SELECT COUNT(*) FROM block WHERE text LIKE '%OLDTARGETMARKER%'",
                [],
                |row| row.get(0),
            )
            .unwrap();
        let old_hits: i64 = conn
            .query_row(
                "SELECT COUNT(*) FROM block_fts WHERE block_fts MATCH 'OLDTARGETMARKER'",
                [],
                |row| row.get(0),
            )
            .unwrap();
        assert_eq!((old_text, old_hits), (0, 0));
    }

    // Only an explicit grant on the restored current revision re-enables export.
    target
        .record_explicit_export_permission(id, restored.revision_id)
        .unwrap();
    let granted = target.export_local_metadata_backup().unwrap();
    assert_eq!(granted.preview.downloaded_work_count, 1);
    assert!(granted.backup_json.contains("RESTOREDMARKER"));
    assert!(!granted.backup_json.contains("OLDTARGETMARKER"));

    drop(target);
    drop(source);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn restore_rejects_more_than_512_downloaded_works_without_mutating() {
    use litapp_core::backup::{BACKUP_FORMAT, BACKUP_VERSION};

    let folder = temp_folder("restore-over-count");
    let path = folder.join("target.db");
    let mut store = Store::open(path.to_str().unwrap()).unwrap();
    store.seed(&seed_payload()).unwrap();

    let work = |index: usize| {
        let work_id = format!("lit:bulk-{index:03}");
        let text = format!("BULK{index} prose stays synthetic.");
        let hash = text_hash(&text);
        serde_json::json!({
            "workId": work_id.clone(),
            "coverKey": work_id,
            "title": "Bulk",
            "author": "A. Reed",
            "category": "FICTION",
            "contentType": "story",
            "sourceId": "bulk",
            "wordCount": 5,
            "revisionOrdinal": 1,
            "createdAtSeconds": 0,
            "chapters": [{"index": 0, "title": "Page 1", "firstOrdinal": 0, "blockCount": 1}],
            "blocks": [{
                "ordinal": 0,
                "chapterIndex": 0,
                "text": text,
                "textHash": hash,
            }],
        })
    };
    let works: Vec<serde_json::Value> = (0..513).map(work).collect();
    let backup = serde_json::json!({
        "format": BACKUP_FORMAT,
        "version": BACKUP_VERSION,
        "exportedAtMillis": 0,
        "history": [],
        "positions": [],
        "bookmarks": [],
        "saved": [],
        "lists": [],
        "downloadedWorks": works,
    });
    let bytes = serde_json::to_vec(&backup).unwrap();

    assert!(store.preview_local_metadata_restore(&bytes).is_err());
    assert!(store.restore_local_metadata_backup(&bytes).is_err());
    assert!(!store.has_downloaded_copy("lit:bulk-000").unwrap());
    assert_eq!(
        store.open_work("work:alpha").unwrap().unwrap().title,
        "Alpha Story"
    );
    assert!(store.list_works("history").unwrap().is_empty());
    let export = store.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 0);

    drop(store);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn export_refuses_local_metadata_over_the_text_budget() {
    let folder = temp_folder("metadata-text-budget");
    let path = folder.join("budget.db");
    let mut store = Store::open(path.to_str().unwrap()).unwrap();
    store.seed(&seed_payload()).unwrap();
    let manifest = store.open_reader("work:alpha").unwrap().unwrap();
    let note = "n".repeat(16 * 1024);
    {
        let conn = rusqlite::Connection::open(&path).unwrap();
        let tx = conn.unchecked_transaction().unwrap();
        for _ in 0..128 {
            tx.execute(
                "INSERT INTO bookmark(work_id, revision_id, ordinal, text_hash, utf16_offset, lead, note, created_at)
                 VALUES ('work:alpha', ?1, 0, '0000000000000000', 0, '', ?2, 0)",
                rusqlite::params![manifest.revision_id, note],
            )
            .unwrap();
        }
        tx.commit().unwrap();
    }

    let error = store.export_local_metadata_backup().unwrap_err();
    assert!(
        error.contains("exceeds size limit"),
        "unexpected export error: {error}"
    );
    assert_eq!(store.list_bookmarks("work:alpha").unwrap().len(), 128);
    assert_eq!(
        store.open_work("work:alpha").unwrap().unwrap().title,
        "Alpha Story"
    );
    assert!(store.export_local_metadata_backup().is_err());

    // Dropping one note brings the aggregate back under the budget, so the
    // refusal is a real bound and not a corrupted store.
    {
        let conn = rusqlite::Connection::open(&path).unwrap();
        conn.execute(
            "DELETE FROM bookmark WHERE id = (SELECT MIN(id) FROM bookmark)",
            [],
        )
        .unwrap();
    }
    let export = store.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.bookmark_count, 127);
    assert!(!export.backup_json.is_empty());

    drop(store);
    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn export_refuses_metadata_row_and_column_limits() {
    let row_folder = temp_folder("metadata-row-limit");
    let row_path = row_folder.join("rows.db");
    let mut rows = Store::open(row_path.to_str().unwrap()).unwrap();
    rows.seed(&seed_payload()).unwrap();
    let manifest = rows.open_reader("work:alpha").unwrap().unwrap();
    {
        let conn = rusqlite::Connection::open(&row_path).unwrap();
        let tx = conn.unchecked_transaction().unwrap();
        for _ in 0..10_001 {
            tx.execute(
                "INSERT INTO bookmark(work_id, revision_id, ordinal, text_hash, utf16_offset, lead, note, created_at)
                 VALUES ('work:alpha', ?1, 0, '0000000000000000', 0, '', NULL, 0)",
                [manifest.revision_id],
            )
            .unwrap();
        }
        tx.commit().unwrap();
    }
    let error = rows.export_local_metadata_backup().unwrap_err();
    assert!(
        error.contains("row limit"),
        "unexpected export error: {error}"
    );
    assert_eq!(rows.storage_stats().unwrap().bookmarks, 10_001);

    let column_folder = temp_folder("metadata-column-limit");
    let column_path = column_folder.join("columns.db");
    let mut columns = Store::open(column_path.to_str().unwrap()).unwrap();
    {
        let conn = rusqlite::Connection::open(&column_path).unwrap();
        conn.execute(
            "INSERT INTO local_list(name, position, created_at) VALUES (?1, 0, 0)",
            ["n".repeat(257)],
        )
        .unwrap();
    }
    let error = columns.export_local_metadata_backup().unwrap_err();
    assert!(
        error.contains("field exceeds size limit"),
        "unexpected export error: {error}"
    );
    assert_eq!(columns.list_lists().unwrap().len(), 1);
    assert_eq!(columns.list_lists().unwrap()[0].name.len(), 257);

    drop(rows);
    drop(columns);
    fs::remove_dir_all(row_folder).unwrap();
    fs::remove_dir_all(column_folder).unwrap();
}

#[test]
fn local_writes_refuse_metadata_beyond_the_text_budget() {
    let folder = temp_folder("metadata-write-budget");
    let path = folder.join("writes.db");
    let mut store = Store::open(path.to_str().unwrap()).unwrap();
    store.seed(&seed_payload()).unwrap();
    let manifest = store.open_reader("work:alpha").unwrap().unwrap();
    let text = store
        .read_blocks(manifest.revision_id, 0, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let anchor = anchor_for(manifest.revision_id, 0, &text, 0);
    let note = "n".repeat(16 * 1024);
    for _ in 0..127 {
        store
            .add_bookmark("work:alpha", &anchor, Some(&note))
            .unwrap();
    }
    let error = store
        .add_bookmark("work:alpha", &anchor, Some(&note))
        .unwrap_err();
    assert!(
        error.contains("exceeds size limit"),
        "unexpected write error: {error}"
    );
    assert_eq!(store.list_bookmarks("work:alpha").unwrap().len(), 127);

    drop(store);
    fs::remove_dir_all(folder).unwrap();
}

/// Cross-language error-copy coupling with the Kotlin Privacy screen. `PrivacyScreen.kt`
/// matches these exact substrings and shows its own copy instead of the raw core text, so
/// rewording either core message must fail here before it silently changes the screen.
#[test]
fn core_backup_errors_keep_the_substrings_the_privacy_screen_matches() {
    let folder = temp_folder("error-copy-coupling");

    // 1. A bundled downloaded work whose cover key already belongs to another local work.
    let source_path = folder.join("source.db");
    let mut source = Store::open(source_path.to_str().unwrap()).unwrap();
    source.seed(&seed_payload()).unwrap();
    publish_export_eligible_work(&mut source, "lit:coupling-import", "Coupling prose.");
    let export = source.export_local_metadata_backup().unwrap();
    assert!(
        export.backup_json.contains("\"exportedAtMillis\":"),
        "Kotlin backupPayloadIdentity masks this exact field name"
    );

    let target_path = folder.join("target.db");
    let mut target = Store::open(target_path.to_str().unwrap()).unwrap();
    target.seed(&seed_payload()).unwrap();
    let local_id = "lit:coupling-local";
    target
        .upsert_live_work(&LiveWorkPayload {
            work_id: local_id.into(),
            cover_key: local_id.into(),
            title: "Coupling Local".into(),
            author: "A. Reed".into(),
            category: "FICTION".into(),
            content_type: "story".into(),
            source_id: "coupling-local".into(),
            chapters: vec![SeedChapter {
                title: "One".into(),
                paragraphs: vec!["Coupling local prose.".into()],
            }],
            mark_downloaded: false,
            download_generation: None,
        })
        .unwrap();
    let mut value: serde_json::Value = serde_json::from_str(&export.backup_json).unwrap();
    value["downloadedWorks"][0]["coverKey"] = serde_json::json!(local_id);
    let conflict_bytes = serde_json::to_vec(&value).unwrap();
    let conflict = match target.preview_local_metadata_restore(&conflict_bytes) {
        Ok(_) => panic!("a cover key collision must be refused"),
        Err(error) => error,
    };
    assert!(
        conflict.contains("conflicts with an existing local work"),
        "Kotlin BACKUP_CONFLICT_MESSAGE no longer matches the core error: {conflict}"
    );

    // 2. Local metadata over the export budget.
    let budget_path = folder.join("budget.db");
    let mut budget = Store::open(budget_path.to_str().unwrap()).unwrap();
    budget.seed(&seed_payload()).unwrap();
    let manifest = budget.open_reader("work:alpha").unwrap().unwrap();
    let note = "n".repeat(16 * 1024);
    {
        let conn = rusqlite::Connection::open(&budget_path).unwrap();
        let tx = conn.unchecked_transaction().unwrap();
        for _ in 0..128 {
            tx.execute(
                "INSERT INTO bookmark(work_id, revision_id, ordinal, text_hash, utf16_offset, lead, note, created_at)
                 VALUES ('work:alpha', ?1, 0, '0000000000000000', 0, '', ?2, 0)",
                rusqlite::params![manifest.revision_id, note],
            )
            .unwrap();
        }
        tx.commit().unwrap();
    }
    let size_error = budget.export_local_metadata_backup().unwrap_err();
    assert!(
        size_error.contains("local backup metadata exceeds size limit"),
        "Kotlin BACKUP_EXPORT_TOO_LARGE_MESSAGE no longer matches the core error: {size_error}"
    );

    drop(budget);
    drop(target);
    drop(source);
    fs::remove_dir_all(folder).unwrap();
}
