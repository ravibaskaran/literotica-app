//! Phase 5 P5-06.1 host coverage for backup compatibility, excluded records,
//! interrupted writes and rollback. Isolated temporary stores only.

use litapp_core::anchor::{anchor_for, Resolution};
use litapp_core::store::{
    BeginPartialLiveWorkPayload, LiveWorkPayload, SeedChapter, SeedPayload, Store,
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

fn saved_work(id: &str, text: &str) -> LiveWorkPayload {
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
        download_generation: None,
    }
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
    source
        .upsert_live_work(&saved_work(saved_id, saved_text))
        .unwrap();
    let saved_manifest = source.open_reader(saved_id).unwrap().unwrap();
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
