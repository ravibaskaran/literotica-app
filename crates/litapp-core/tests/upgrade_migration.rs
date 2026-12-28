//! Host coverage for E6-S14's schema migration and pending-checkpoint contract.
//!
//! Version 1 predates download checkpoint tables, so its fixture intentionally
//! contains no pending download rows. A separate version-3 checkpoint is used
//! to verify migration 4 preserves already-staged parts.

use std::fs;
use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};

use litapp_core::anchor::{text_hash, Anchor};
use litapp_core::cover::{cover_key_for, hex};
use litapp_core::store::{DownloadSpec, StagedPart, Store, SCHEMA_VERSION};
use sha2::{Digest, Sha256};

fn temp_folder(name: &str) -> PathBuf {
    let nonce = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .expect("system clock")
        .as_nanos();
    std::env::temp_dir().join(format!("litapp-{name}-{}-{nonce}", std::process::id()))
}

fn create_v1_fixture(path: &Path) {
    let conn = rusqlite::Connection::open(path).expect("open v1 fixture");
    conn.execute_batch(
        r#"
        PRAGMA foreign_keys=ON;
        CREATE TABLE schema_migrations(version INTEGER PRIMARY KEY);
        INSERT INTO schema_migrations VALUES (1);
        CREATE TABLE work(
          id TEXT PRIMARY KEY, cover_key TEXT NOT NULL UNIQUE, title TEXT NOT NULL,
          author TEXT NOT NULL, category TEXT NOT NULL, content_type TEXT NOT NULL,
          source_id TEXT, word_count INTEGER NOT NULL DEFAULT 0
        );
        CREATE TABLE revision(
          id INTEGER PRIMARY KEY AUTOINCREMENT, work_id TEXT NOT NULL REFERENCES work(id),
          ordinal INTEGER NOT NULL, created_at INTEGER NOT NULL, is_current INTEGER NOT NULL DEFAULT 1
        );
        CREATE TABLE chapter(
          revision_id INTEGER NOT NULL REFERENCES revision(id), idx INTEGER NOT NULL,
          title TEXT NOT NULL, first_ordinal INTEGER NOT NULL, block_count INTEGER NOT NULL,
          PRIMARY KEY(revision_id,idx)
        );
        CREATE TABLE block(
          revision_id INTEGER NOT NULL REFERENCES revision(id), ordinal INTEGER NOT NULL,
          chapter_index INTEGER NOT NULL, text TEXT NOT NULL, text_hash TEXT NOT NULL,
          PRIMARY KEY(revision_id,ordinal)
        );
        CREATE INDEX block_by_revision ON block(revision_id,ordinal);
        CREATE TABLE reading_position(
          work_id TEXT PRIMARY KEY REFERENCES work(id), revision_id INTEGER NOT NULL,
          ordinal INTEGER NOT NULL, text_hash TEXT NOT NULL, utf16_offset INTEGER NOT NULL,
          lead TEXT NOT NULL, updated_at INTEGER NOT NULL
        );
        CREATE TABLE bookmark(
          id INTEGER PRIMARY KEY AUTOINCREMENT, work_id TEXT NOT NULL REFERENCES work(id),
          revision_id INTEGER NOT NULL, ordinal INTEGER NOT NULL, text_hash TEXT NOT NULL,
          utf16_offset INTEGER NOT NULL, lead TEXT NOT NULL, note TEXT, created_at INTEGER NOT NULL
        );
        CREATE TABLE saved(work_id TEXT PRIMARY KEY REFERENCES work(id), created_at INTEGER NOT NULL);
        CREATE TABLE history(work_id TEXT PRIMARY KEY REFERENCES work(id), last_access INTEGER NOT NULL);
        CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL);
        CREATE VIRTUAL TABLE block_fts USING fts5(text, work_id UNINDEXED, revision_id UNINDEXED, ordinal UNINDEXED);

        INSERT INTO work VALUES ('work:legacy','work:legacy','Legacy Ferry','M. Reed','FICTION','story',NULL,12);
        INSERT INTO revision VALUES (7,'work:legacy',1,1700000000,1);
        INSERT INTO chapter VALUES (7,0,'The old quay',0,2);
        INSERT INTO block VALUES (7,0,0,'A lamp answered from the far shore.', 'legacy-hash-0');
        INSERT INTO block VALUES (7,1,0,'The ferry kept its patient course.', 'legacy-hash-1');
        INSERT INTO block_fts VALUES ('A lamp answered from the far shore.','work:legacy',7,0);
        INSERT INTO block_fts VALUES ('The ferry kept its patient course.','work:legacy',7,1);
        INSERT INTO reading_position VALUES ('work:legacy',7,1,'legacy-hash-1',9,'The ferry kept its patient course.',1700000001);
        INSERT INTO bookmark VALUES (11,'work:legacy',7,0,'legacy-hash-0',5,'A lamp answered from the far shore.','keep this note',1700000002);
        INSERT INTO saved VALUES ('work:legacy',1700000003);
        INSERT INTO history VALUES ('work:legacy',1700000004);
        INSERT INTO meta VALUES ('seed_version','legacy-fixture-1');
        "#,
    )
    .expect("create realistic v1 fixture");
}

fn stage_one_part(store: &mut Store, db_path: &Path, generation: i64) {
    let url = "https://fixture.invalid/pending-work";
    let id = cover_key_for(url);
    store
        .begin_download(&DownloadSpec {
            download_id: id.clone(),
            generation,
            source_revision: 2,
            part_count: 2,
        })
        .expect("begin checkpoint");

    let part_name = format!("checkpoint-{generation}-0.json");
    let bytes = serde_json::json!({
        "title": "A work in progress",
        "paragraphs": ["This verified part must survive the upgrade."],
        "workUrl": url
    })
    .to_string()
    .into_bytes();
    fs::write(
        db_path.parent().unwrap().join("staging").join(&part_name),
        &bytes,
    )
    .expect("write staged part");
    store
        .stage_part(&StagedPart {
            path: part_name,
            length: bytes.len(),
            sha256: hex(&Sha256::digest(&bytes)),
            generation,
            download_id: id,
            part_index: 0,
        })
        .expect("stage verified part");
}

#[test]
fn v1_upgrade_preserves_every_core_record_and_adds_new_empty_tables() {
    let folder = temp_folder("upgrade-v1");
    fs::create_dir_all(folder.join("staging")).expect("make release staging directory");
    let path = folder.join("library.db");
    create_v1_fixture(&path);

    let store = Store::open(path.to_str().unwrap()).expect("upgrade v1 to release schema");
    assert_eq!(store.schema_version().unwrap(), SCHEMA_VERSION);
    let stats = store.storage_stats().unwrap();
    assert_eq!((stats.works, stats.blocks, stats.bookmarks), (1, 2, 1));
    assert_eq!(
        (stats.saved_works, stats.history_entries, stats.positions),
        (1, 1, 1)
    );

    let work = store
        .open_work("work:legacy")
        .unwrap()
        .expect("legacy work");
    assert_eq!(work.title, "Legacy Ferry");
    assert!(store.is_saved("work:legacy").unwrap());
    assert_eq!(
        store.list_works("history").unwrap()[0].last_access,
        Some(1700000004)
    );
    assert_eq!(
        store.list_bookmarks("work:legacy").unwrap()[0]
            .note
            .as_deref(),
        Some("keep this note")
    );
    let legacy_manifest = store.open_reader("work:legacy").unwrap().unwrap();
    assert!(!legacy_manifest.partial);
    assert_eq!(legacy_manifest.pages_total, 0);
    assert_eq!(legacy_manifest.pages_done, 1);
    assert_eq!(store.list_works("offline").unwrap().len(), 1);
    let position = store
        .get_position("work:legacy")
        .unwrap()
        .expect("reading position");
    assert_eq!(position.revision_id, 7);
    assert_eq!(position.ordinal, 1);
    assert_eq!(position.utf16_offset, 9);
    assert_eq!(position.text_hash, "legacy-hash-1");
    assert_eq!(store.list_lists().unwrap().len(), 0);
    drop(store);

    let conn = rusqlite::Connection::open(&path).expect("inspect migrated database");
    let seed_version: String = conn
        .query_row("SELECT value FROM meta WHERE key='seed_version'", [], |r| {
            r.get(0)
        })
        .unwrap();
    assert_eq!(seed_version, "legacy-fixture-1");
    let fts_hits: i64 = conn
        .query_row(
            "SELECT COUNT(*) FROM block_fts WHERE block_fts MATCH 'patient'",
            [],
            |r| r.get(0),
        )
        .unwrap();
    assert_eq!(fts_hits, 1, "full-text index remains usable after upgrade");
    let (partial, pages_total): (i64, i64) = conn
        .query_row(
            "SELECT partial, pages_total FROM revision WHERE id = 7",
            [],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )
        .unwrap();
    assert_eq!(
        (partial, pages_total),
        (0, 0),
        "existing revisions default to a complete unknown page count"
    );
    let job_rows: i64 = conn
        .query_row("SELECT COUNT(*) FROM download_job", [], |r| r.get(0))
        .unwrap();
    assert_eq!(job_rows, 0, "download job table exists and starts empty");
    for table in [
        "saved_search",
        "search_pref",
        "work_reading_status",
        "reading_queue",
    ] {
        let count: i64 = conn
            .query_row(&format!("SELECT COUNT(*) FROM {table}"), [], |r| r.get(0))
            .unwrap_or_else(|_| panic!("{table} exists and starts empty"));
        assert_eq!(count, 0, "{table} exists and starts empty");
    }
    assert!(
        folder.join("staging").is_dir(),
        "staging directory remains present"
    );
    drop(conn);

    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn v3_pending_download_and_staged_part_survive_release_migration() {
    let folder = temp_folder("upgrade-v3-checkpoint");
    fs::create_dir_all(folder.join("staging")).expect("make staging directory");
    let path = folder.join("library.db");

    // Use the current API to create valid download-generation and staged-part
    // rows, then represent the prior release's v3 schema by removing only the
    // two migration-4 columns and marker. No v1 row is made to contain fields
    // or tables that did not exist in v1.
    let mut store = Store::open(path.to_str().unwrap()).expect("create current store");
    let text = "A checkpointed reading position survives too.";
    let seed: litapp_core::store::SeedPayload = serde_json::from_value(serde_json::json!({
        "version":"upgrade-v3-fixture",
        "works":[{"key":"work:checkpoint","title":"Checkpoint","author":"A. Reed","category":"FICTION","contentType":"story","chapters":[{"title":"Part one","paragraphs":[text]}]}]
    })).unwrap();
    store.seed(&seed).unwrap();
    let manifest = store.open_reader("work:checkpoint").unwrap().unwrap();
    let anchor = Anchor {
        revision_id: manifest.revision_id,
        ordinal: 0,
        text_hash: text_hash(text),
        utf16_offset: 13,
        lead: text.chars().take(48).collect(),
    };
    store.save_position("work:checkpoint", &anchor).unwrap();
    store.set_saved("work:checkpoint", true).unwrap();
    store.touch_history("work:checkpoint").unwrap();
    let list = store.create_list("Checkpoint list").unwrap();
    store.add_to_list(list, "work:checkpoint").unwrap();
    stage_one_part(&mut store, &path, 8);
    drop(store);

    let conn = rusqlite::Connection::open(&path).expect("open v4 fixture for v3 shape");
    conn.execute_batch(
        "ALTER TABLE download_generation DROP COLUMN last_error;
         ALTER TABLE download_generation DROP COLUMN state;
         DROP TABLE downloaded_revision;
         DROP TABLE download_job;
         DROP TABLE saved_search;
         DROP TABLE search_pref;
         DROP TABLE work_reading_status;
         DROP TABLE reading_queue;
         DROP TABLE reading_jump;
         DROP TABLE highlight;
         DROP TABLE reading_session;
         ALTER TABLE revision DROP COLUMN partial;
         ALTER TABLE revision DROP COLUMN pages_total;
         DELETE FROM schema_migrations WHERE version IN (4,5,6,7,8,9,10);",
    )
    .expect("restore v3 schema shape");
    drop(conn);

    let upgraded = Store::open(path.to_str().unwrap()).expect("upgrade v3 checkpoint schema");
    assert_eq!(upgraded.schema_version().unwrap(), SCHEMA_VERSION);
    let id = cover_key_for("https://fixture.invalid/pending-work");
    let job = upgraded
        .download_job(&id)
        .unwrap()
        .expect("pending download");
    assert_eq!(
        (job.generation, job.source_revision, job.part_count),
        (8, 2, 2)
    );
    assert_eq!(job.state, "running");
    assert_eq!(job.completed_parts, 1);
    assert_eq!(job.completed_part_indices, vec![0]);
    assert_eq!(job.last_error, None);

    assert_eq!(
        upgraded.list_works("offline").unwrap()[0].title,
        "Checkpoint"
    );
    assert!(upgraded.is_saved("work:checkpoint").unwrap());
    assert_eq!(upgraded.list_works("history").unwrap().len(), 1);
    assert_eq!(upgraded.list_lists().unwrap()[0].name, "Checkpoint list");
    let position = upgraded.get_position("work:checkpoint").unwrap().unwrap();
    assert_eq!(position, anchor);
    drop(upgraded);

    let conn = rusqlite::Connection::open(&path).expect("inspect upgraded checkpoint");
    let part: Vec<u8> = conn
        .query_row(
            "SELECT bytes FROM download_part WHERE download_id=?1 AND part_index=0 AND generation=8",
            [id],
            |r| r.get(0),
        )
        .expect("staged part bytes");
    assert!(String::from_utf8(part)
        .unwrap()
        .contains("This verified part must survive the upgrade."));
    assert!(folder.join("staging/checkpoint-8-0.json").is_file());
    drop(conn);

    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn v6_storage_upgrades_with_partial_complete_and_saved_copies_distinguished() {
    use litapp_core::store::{
        BeginPartialLiveWorkPayload, DownloadJobInput, LiveWorkPayload, SeedChapter,
    };

    let folder = temp_folder("upgrade-v6-p5-04");
    fs::create_dir_all(folder.join("staging")).expect("make staging directory");
    let path = folder.join("library.db");
    let db = path.to_str().unwrap().to_string();

    let (partial_revision, partial_anchor) = {
        let mut store = Store::open(&db).expect("create current store");
        let partial_id = "lit:partial-session";
        let opened = store
            .begin_partial_live_work(&BeginPartialLiveWorkPayload {
                work_id: partial_id.into(),
                cover_key: partial_id.into(),
                title: "Partial Session".into(),
                author: "A. Reed".into(),
                category: "FICTION".into(),
                content_type: "story".into(),
                source_id: "partial-session".into(),
                pages_total: 3,
                first_page: vec!["Partial first paragraph.".into()],
            })
            .unwrap();
        let partial_text = "Partial first paragraph.";
        let partial_anchor = Anchor {
            revision_id: opened.manifest.revision_id,
            ordinal: 0,
            text_hash: text_hash(partial_text),
            utf16_offset: 4,
            lead: partial_text.chars().take(48).collect(),
        };
        store.save_position(partial_id, &partial_anchor).unwrap();

        let cache_id = "lit:complete-cache";
        let cache_opened = store
            .begin_partial_live_work(&BeginPartialLiveWorkPayload {
                work_id: cache_id.into(),
                cover_key: cache_id.into(),
                title: "Complete Cache".into(),
                author: "A. Reed".into(),
                category: "FICTION".into(),
                content_type: "story".into(),
                source_id: "complete-cache".into(),
                pages_total: 2,
                first_page: vec!["Cache first page.".into()],
            })
            .unwrap();
        store
            .append_live_page(
                cache_id,
                cache_opened.manifest.revision_id,
                2,
                &["Cache second page.".to_string()],
            )
            .unwrap();

        let saved_id = "lit:saved-copy";
        let job = store
            .enqueue_download(&DownloadJobInput {
                work_id: saved_id.into(),
                slug: "saved-copy".into(),
                title: "Saved Copy".into(),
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
            .set_download_job_progress(saved_id, job.generation, 1, 1)
            .unwrap();
        store
            .upsert_live_work(&LiveWorkPayload {
                work_id: saved_id.into(),
                cover_key: saved_id.into(),
                title: "Saved Copy".into(),
                author: "A. Reed".into(),
                category: "FICTION".into(),
                content_type: "story".into(),
                source_id: "saved-copy".into(),
                chapters: vec![SeedChapter {
                    title: "Part one".into(),
                    paragraphs: vec!["Saved copy paragraph.".into()],
                }],
                mark_downloaded: true,
                download_generation: Some(job.generation),
            })
            .unwrap();
        (opened.manifest.revision_id, partial_anchor)
    };

    // Downgrade the schema shape to v6 (pre-migration-7, Phase 5 P5-01).
    let conn = rusqlite::Connection::open(&path).expect("open v6 shape");
    conn.execute_batch(
        "DROP TABLE saved_search;
         DROP TABLE search_pref;
         DROP TABLE work_reading_status;
         DROP TABLE reading_queue;
         DROP TABLE reading_jump;
         DROP TABLE highlight;
         DROP TABLE reading_session;
         DELETE FROM schema_migrations WHERE version IN (7,8,9,10);",
    )
    .expect("restore v6 schema shape");
    drop(conn);

    let mut upgraded = Store::open(&db).expect("upgrade v6 to current schema");
    assert_eq!(upgraded.schema_version().unwrap(), SCHEMA_VERSION);

    let partial = upgraded
        .open_reader("lit:partial-session")
        .unwrap()
        .unwrap();
    assert_eq!(partial.revision_id, partial_revision);
    assert!(partial.partial);
    assert_eq!(partial.pages_total, 3);
    assert_eq!(partial.pages_done, 1);
    let cache = upgraded.open_reader("lit:complete-cache").unwrap().unwrap();
    assert!(!cache.partial);
    assert_eq!(cache.pages_total, 2);
    assert_eq!(cache.pages_done, 2);
    let saved = upgraded.open_reader("lit:saved-copy").unwrap().unwrap();
    assert!(!saved.partial);
    assert_eq!(saved.pages_total, 1);
    assert_eq!(saved.pages_done, 1);

    let offline_ids: Vec<String> = upgraded
        .list_works("offline")
        .unwrap()
        .into_iter()
        .map(|work| work.id)
        .collect();
    assert_eq!(offline_ids, vec!["lit:saved-copy".to_string()]);
    assert!(!upgraded.has_downloaded_copy("lit:partial-session").unwrap());
    assert!(!upgraded.has_downloaded_copy("lit:complete-cache").unwrap());
    assert!(upgraded.has_downloaded_copy("lit:saved-copy").unwrap());
    assert!(upgraded
        .search_all("Partial", 10)
        .unwrap()
        .iter()
        .all(|hit| hit.work_id != "lit:partial-session"));
    assert!(upgraded
        .search_all("Cache", 10)
        .unwrap()
        .iter()
        .all(|hit| hit.work_id != "lit:complete-cache"));
    assert_eq!(upgraded.search_all("Saved", 10).unwrap().len(), 1);

    let storage = upgraded.download_storage().unwrap();
    assert_eq!(
        storage
            .works
            .iter()
            .map(|work| work.work_id.as_str())
            .collect::<Vec<_>>(),
        vec!["lit:saved-copy"]
    );
    assert_eq!(storage.saved_bytes, "Saved copy paragraph.".len() as i64);
    assert!(storage.cache_bytes > 0);

    let backup = upgraded.export_local_metadata_backup().unwrap();
    // The pre-permission legacy row stays locally readable, but unknown export eligibility
    // excludes its prose until a completed download job establishes permission.
    assert!(!backup.backup_json.contains("Saved copy paragraph."));
    assert_eq!(backup.excluded_downloaded_works_by_permission, 1);
    assert!(!backup.backup_json.contains("Partial first paragraph."));
    assert!(!backup.backup_json.contains("Cache first page."));

    assert_eq!(
        upgraded.get_position("lit:partial-session").unwrap(),
        Some(partial_anchor.clone())
    );
    assert_eq!(
        upgraded
            .locate("lit:partial-session", &partial_anchor)
            .unwrap()
            .resolution,
        litapp_core::anchor::Resolution::Exact
    );

    // The partial session can still be continued after the upgrade.
    let appended = upgraded
        .append_live_page(
            "lit:partial-session",
            partial_revision,
            2,
            &["Partial second page.".to_string()],
        )
        .unwrap();
    assert_eq!(appended.manifest.pages_done, 2);
    assert!(!appended.complete);
    drop(upgraded);

    fs::remove_dir_all(folder).unwrap();
}

#[test]
fn v8_inferred_export_permission_is_cleared_while_explicit_permission_survives() {
    use litapp_core::store::{DownloadJobInput, LiveWorkPayload, SeedChapter};

    let folder = temp_folder("upgrade-v8-permission");
    fs::create_dir_all(folder.join("staging")).expect("make staging directory");
    let path = folder.join("library.db");
    let db = path.to_str().unwrap().to_string();
    let inferred_id = "lit:inferred-v8";
    let inferred_text = "INFERRED-V8 prose stays readable only.";
    let explicit_id = "lit:explicit-v8";
    let explicit_text = "EXPLICIT-V8 prose remains exportable.";

    {
        let mut store = Store::open(&db).expect("create current store");
        for (id, text, explicit) in [
            (inferred_id, inferred_text, false),
            (explicit_id, explicit_text, true),
        ] {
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
            store
                .upsert_live_work(&LiveWorkPayload {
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
                    download_generation: Some(job.generation),
                })
                .unwrap();
            if explicit {
                let revision_id = store.open_reader(id).unwrap().unwrap().revision_id;
                store
                    .record_explicit_export_permission(id, revision_id)
                    .unwrap();
            }
        }
    }

    // Simulate a 0.3.0 (schema 8) database with an inferred permission row
    // and the old backfill marker.
    {
        let conn = rusqlite::Connection::open(&path).expect("open v8 shape");
        let revision_id: i64 = conn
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
                format!("allowed:{revision_id}")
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

    let mut upgraded = Store::open(&db).expect("upgrade v8 permission data");
    assert_eq!(upgraded.schema_version().unwrap(), SCHEMA_VERSION);
    let export = upgraded.export_local_metadata_backup().unwrap();
    assert_eq!(export.preview.downloaded_work_count, 1);
    assert_eq!(export.excluded_downloaded_works_by_permission, 1);
    assert!(!export.backup_json.contains(inferred_text));
    assert!(export.backup_json.contains(explicit_text));
    let conn = rusqlite::Connection::open(&path).expect("inspect cleaned meta");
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
    drop(conn);
    drop(upgraded);

    fs::remove_dir_all(folder).unwrap();
}
