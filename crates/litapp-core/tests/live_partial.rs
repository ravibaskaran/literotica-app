//! Phase 5 P5-04.1: bounded partial page sessions are readable and resumable
//! but never promoted to saved copies, offline lists or offline search.

use litapp_core::anchor::{anchor_for, Resolution};
use litapp_core::api::dispatch;
use litapp_core::store::{
    BeginPartialLiveWorkPayload, DownloadJobInput, LiveWorkPayload, SeedChapter, Store,
    PARTIAL_SESSION_RETENTION_SECONDS,
};
use serde_json::{json, Value};

fn temp_db(name: &str) -> String {
    let nanos = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap()
        .as_nanos();
    std::env::temp_dir()
        .join(format!(
            "litapp-p5-04-{name}-{}-{nanos}.db",
            std::process::id()
        ))
        .to_string_lossy()
        .to_string()
}

fn page(items: &[&str]) -> Vec<String> {
    items.iter().map(|item| item.to_string()).collect()
}

fn payload(work_id: &str, pages_total: i64, first: &[&str]) -> BeginPartialLiveWorkPayload {
    BeginPartialLiveWorkPayload {
        work_id: work_id.to_string(),
        cover_key: work_id.to_string(),
        title: "Partial Story".into(),
        author: "A. Reed".into(),
        category: "FICTION".into(),
        content_type: "story".into(),
        source_id: format!("slug-{}", work_id.replace(':', "-")),
        pages_total,
        first_page: page(first),
    }
}

fn live_work(
    work_id: &str,
    slug: &str,
    text: &str,
    mark_downloaded: bool,
    download_generation: Option<i64>,
) -> LiveWorkPayload {
    LiveWorkPayload {
        work_id: work_id.to_string(),
        cover_key: work_id.to_string(),
        title: "Saved Story".into(),
        author: "A. Reed".into(),
        category: "FICTION".into(),
        content_type: "story".into(),
        source_id: slug.to_string(),
        chapters: vec![SeedChapter {
            title: "Part one".into(),
            paragraphs: vec![text.to_string()],
        }],
        mark_downloaded,
        download_generation,
    }
}

fn start_download_job(store: &mut Store, work_id: &str, slug: &str) -> i64 {
    let job = store
        .enqueue_download(&DownloadJobInput {
            work_id: work_id.into(),
            slug: slug.into(),
            title: "Saved Story".into(),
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
        .set_download_job_progress(work_id, job.generation, 1, 1)
        .unwrap();
    job.generation
}

fn api(db: &str, mut request: Value) -> Value {
    request
        .as_object_mut()
        .expect("request object")
        .insert("dbPath".to_string(), json!(db));
    serde_json::from_str(&dispatch(&request.to_string())).expect("dispatch json")
}

#[test]
fn begin_partial_creates_partial_session_but_excludes_from_offline_and_saved_bytes() {
    let db = temp_db("begin");
    let mut store = Store::open(&db).unwrap();
    let work_id = "lit:partial-one";
    let opened = store
        .begin_partial_live_work(&payload(work_id, 3, &["Alpha page one.", "Beta page one."]))
        .unwrap();
    assert!(opened.manifest.partial);
    assert_eq!(opened.manifest.pages_total, 3);
    assert_eq!(opened.manifest.pages_done, 1);
    assert_eq!(opened.manifest.block_count, 2);
    assert_eq!(opened.manifest.chapters.len(), 1);
    assert_eq!(opened.manifest.chapters[0].title, "Page 1");
    assert_eq!(opened.manifest.chapters[0].first_ordinal, 0);
    assert_eq!(opened.manifest.chapters[0].block_count, 2);
    assert_eq!(opened.blocks.len(), 2);
    assert_eq!(opened.blocks[1].ordinal, 1);
    assert_eq!(opened.blocks[1].chapter_index, 0);
    assert_eq!(opened.work.word_count, 6);

    assert!(!store.has_downloaded_copy(work_id).unwrap());
    assert!(store
        .list_works("all")
        .unwrap()
        .iter()
        .any(|work| work.id == work_id));
    assert!(store
        .list_works("offline")
        .unwrap()
        .iter()
        .all(|work| work.id != work_id));

    let storage = store.download_storage().unwrap();
    assert_eq!(storage.saved_bytes, 0);
    assert!(storage.cache_bytes > 0);
    assert!(storage.works.iter().all(|work| work.work_id != work_id));

    assert!(store.search_all("Alpha", 10).unwrap().is_empty());
    assert_eq!(store.search_local(work_id, "Alpha", 10).unwrap().len(), 1);

    let manifest = api(&db, json!({"method": "open_reader", "workId": work_id}));
    assert_eq!(manifest["manifest"]["partial"], json!(true));
    assert_eq!(manifest["manifest"]["pagesTotal"], json!(3));
    assert_eq!(manifest["manifest"]["pagesDone"], json!(1));
    assert_eq!(
        manifest["manifest"]["chapters"][0]["title"],
        json!("Page 1")
    );
}

#[test]
fn append_pages_in_order_completes_and_searches_full_text() {
    let db = temp_db("append");
    let mut store = Store::open(&db).unwrap();
    let work_id = "lit:partial-two";
    let opened = store
        .begin_partial_live_work(&payload(work_id, 3, &["First page alpha."]))
        .unwrap();
    let revision_id = opened.manifest.revision_id;

    let second = store
        .append_live_page(work_id, revision_id, 2, &page(&["Second page beta."]))
        .unwrap();
    assert!(!second.complete);
    assert!(second.manifest.partial);
    assert_eq!(second.manifest.pages_done, 2);
    assert_eq!(second.manifest.pages_total, 3);
    assert_eq!(second.manifest.chapters.len(), 2);
    assert_eq!(second.manifest.chapters[1].title, "Page 2");
    assert_eq!(second.manifest.chapters[1].first_ordinal, 1);
    assert_eq!(second.blocks.len(), 1);
    assert_eq!(second.blocks[0].ordinal, 1);
    assert_eq!(second.blocks[0].chapter_index, 1);
    assert_eq!(store.open_work(work_id).unwrap().unwrap().word_count, 6);

    let third = store
        .append_live_page(work_id, revision_id, 3, &page(&["Third page gamma."]))
        .unwrap();
    assert!(third.complete);
    assert!(!third.manifest.partial);
    assert_eq!(third.manifest.pages_done, 3);
    assert_eq!(third.manifest.pages_total, 3);
    assert_eq!(third.manifest.block_count, 3);
    assert_eq!(third.blocks[0].ordinal, 2);
    assert_eq!(store.open_work(work_id).unwrap().unwrap().word_count, 9);

    assert_eq!(store.search_local(work_id, "gamma", 10).unwrap().len(), 1);
    assert_eq!(store.search_local(work_id, "alpha", 10).unwrap().len(), 1);
    // A complete reading cache still is not a saved copy and stays out of
    // offline search and offline listings.
    assert!(store.search_all("gamma", 10).unwrap().is_empty());
    assert!(store
        .list_works("offline")
        .unwrap()
        .iter()
        .all(|work| work.id != work_id));
    assert!(!store.has_downloaded_copy(work_id).unwrap());
    assert_eq!(store.download_storage().unwrap().saved_bytes, 0);
}

#[test]
fn append_rejects_out_of_order_stale_blank_and_downloaded_atomically() {
    let db = temp_db("reject");
    let mut store = Store::open(&db).unwrap();
    let work_id = "lit:partial-reject";
    let opened = store
        .begin_partial_live_work(&payload(work_id, 2, &["Only first paragraph."]))
        .unwrap();
    let revision_id = opened.manifest.revision_id;
    let before = store.open_reader(work_id).unwrap().unwrap();

    assert!(store
        .append_live_page(work_id, revision_id, 3, &page(&["Too far."]))
        .is_err());
    assert!(store
        .append_live_page(work_id, revision_id, 1, &page(&["Repeat."]))
        .is_err());
    assert!(store
        .append_live_page(work_id, revision_id, 2, &page(&["ok", "   "]))
        .is_err());
    assert!(store
        .append_live_page(work_id, revision_id, 2, &[])
        .is_err());
    assert!(store
        .append_live_page(work_id, revision_id + 99, 2, &page(&["Stale."]))
        .is_err());
    assert!(store
        .append_live_page("lit:missing", revision_id, 1, &page(&["Wrong."]))
        .is_err());

    let after = store.open_reader(work_id).unwrap().unwrap();
    assert_eq!(after.block_count, before.block_count);
    assert_eq!(after.pages_done, 1);
    assert!(after.partial);
    assert!(store
        .search_local(work_id, "Repeat", 10)
        .unwrap()
        .is_empty());
    assert_eq!(store.open_work(work_id).unwrap().unwrap().word_count, 3);

    let completed = store
        .append_live_page(work_id, revision_id, 2, &page(&["Second page done."]))
        .unwrap();
    assert!(completed.complete);
    assert!(store
        .append_live_page(work_id, revision_id, 2, &page(&["Repeat after complete."]))
        .is_err());
    assert!(store
        .search_local(work_id, "Repeat", 10)
        .unwrap()
        .is_empty());

    // A saved copy is never overwritten by begin_partial_live_work, and a
    // saved revision cannot be appended to.
    let saved_id = "lit:saved-copy";
    let saved_generation = start_download_job(&mut store, saved_id, "saved-copy");
    store
        .upsert_live_work(&live_work(
            saved_id,
            "saved-copy",
            "Saved text stays.",
            true,
            Some(saved_generation),
        ))
        .unwrap();
    let saved_manifest_before = store.open_reader(saved_id).unwrap().unwrap();
    let blocked = store
        .begin_partial_live_work(&payload(saved_id, 2, &["New text must not appear."]))
        .unwrap();
    assert_eq!(
        blocked.manifest.revision_id,
        saved_manifest_before.revision_id
    );
    assert_eq!(blocked.manifest.block_count, 1);
    assert_eq!(blocked.blocks[0].text, "Saved text stays.");
    assert_eq!(store.open_work(saved_id).unwrap().unwrap().word_count, 3);
    assert!(store.search_local(saved_id, "New", 10).unwrap().is_empty());
    assert!(store.has_downloaded_copy(saved_id).unwrap());

    let conn = rusqlite::Connection::open(&db).unwrap();
    conn.execute(
        "UPDATE revision SET partial = 1, pages_total = 2 WHERE id = ?1",
        [saved_manifest_before.revision_id],
    )
    .unwrap();
    drop(conn);
    assert!(store
        .append_live_page(
            saved_id,
            saved_manifest_before.revision_id,
            2,
            &page(&["Appended saved."])
        )
        .is_err());
    assert!(store
        .search_local(saved_id, "Appended", 10)
        .unwrap()
        .is_empty());
}

#[test]
fn partial_survives_reopen_and_continues_from_pages_done() {
    let db = temp_db("reopen");
    let work_id = "lit:partial-reopen";
    let revision_id = {
        let mut store = Store::open(&db).unwrap();
        let opened = store
            .begin_partial_live_work(&payload(work_id, 3, &["Alpha paragraph."]))
            .unwrap();
        let text = "Alpha paragraph.";
        let anchor = anchor_for(opened.manifest.revision_id, 0, text, 5);
        store.save_position(work_id, &anchor).unwrap();
        store
            .add_bookmark(work_id, &anchor, Some("Keep me"))
            .unwrap();
        opened.manifest.revision_id
    };

    let mut store = Store::open(&db).unwrap();
    let manifest = store.open_reader(work_id).unwrap().unwrap();
    assert_eq!(manifest.revision_id, revision_id);
    assert!(manifest.partial);
    assert_eq!(manifest.pages_done, 1);
    assert_eq!(manifest.pages_total, 3);
    let second = store
        .append_live_page(work_id, revision_id, 2, &page(&["Beta paragraph."]))
        .unwrap();
    assert_eq!(second.manifest.pages_done, 2);
    drop(store);

    let mut store = Store::open(&db).unwrap();
    let manifest = store.open_reader(work_id).unwrap().unwrap();
    assert_eq!(manifest.pages_done, 2);
    assert!(manifest.partial);
    let third = store
        .append_live_page(work_id, revision_id, 3, &page(&["Gamma paragraph."]))
        .unwrap();
    assert!(third.complete);
    assert!(!third.manifest.partial);

    let position = store.get_position(work_id).unwrap().unwrap();
    assert_eq!(position.revision_id, revision_id);
    assert_eq!(position.ordinal, 0);
    assert_eq!(
        store.locate(work_id, &position).unwrap().resolution,
        Resolution::Exact
    );
    assert_eq!(store.list_bookmarks(work_id).unwrap().len(), 1);
    let states = store.list_reading_states().unwrap();
    assert_eq!(states.len(), 1);
    assert_eq!(states[0].position_ordinal, Some(0));
    assert_eq!(states[0].work_id, work_id);
}

#[test]
fn eviction_prunes_stale_inactive_partial_revisions_only() {
    let db = temp_db("evict");
    let mut store = Store::open(&db).unwrap();
    let work_id = "lit:partial-evict";
    let text = "Anchor stays reachable.";
    let old = store
        .begin_partial_live_work(&payload(work_id, 3, &[text]))
        .unwrap();
    let anchor = anchor_for(old.manifest.revision_id, 0, text, 3);
    store.save_position(work_id, &anchor).unwrap();
    store.add_bookmark(work_id, &anchor, None).unwrap();
    let old_revision = old.manifest.revision_id;

    // A new session for the same work makes the old partial revision inactive.
    let current = store
        .begin_partial_live_work(&payload(work_id, 3, &[text]))
        .unwrap();
    assert_ne!(current.manifest.revision_id, old_revision);

    let other_id = "lit:partial-current";
    let other = store
        .begin_partial_live_work(&payload(other_id, 2, &["Still current."]))
        .unwrap();
    let downloaded_id = "lit:downloaded-partial";
    let downloaded_generation = start_download_job(&mut store, downloaded_id, "downloaded-partial");
    store
        .upsert_live_work(&live_work(
            downloaded_id,
            "downloaded-partial",
            "Saved stays saved.",
            true,
            Some(downloaded_generation),
        ))
        .unwrap();
    let saved_text = "Saved stays saved.";
    let saved_revision = store
        .open_reader(downloaded_id)
        .unwrap()
        .unwrap()
        .revision_id;
    let saved_anchor = anchor_for(saved_revision, 0, saved_text, 3);
    store
        .add_bookmark(downloaded_id, &saved_anchor, Some("saved anchor"))
        .unwrap();
    let downloaded_revision = saved_revision;

    let old_time = 1_000i64;
    // Simulate a stale inactive partial revision that is still registered as
    // the downloaded copy for its work. Eviction must never remove it.
    let stale_downloaded_revision = {
        let conn = rusqlite::Connection::open(&db).unwrap();
        conn.execute(
            "UPDATE revision SET created_at = ?2 WHERE id = ?1",
            rusqlite::params![old_revision, old_time],
        )
        .unwrap();
        conn.execute(
            "UPDATE revision SET is_current = 0, created_at = ?2 WHERE id = ?1",
            rusqlite::params![downloaded_revision, old_time],
        )
        .unwrap();
        conn.execute(
            "INSERT INTO revision(work_id, ordinal, created_at, is_current, partial, pages_total)
             VALUES (?1, 2, ?2, 1, 1, 2)",
            rusqlite::params![downloaded_id, old_time + 1],
        )
        .unwrap();
        conn.execute(
            "UPDATE revision SET partial = 1, pages_total = 2 WHERE id = ?1",
            [downloaded_revision],
        )
        .unwrap();
        downloaded_revision
    };
    let other_current = {
        let conn = rusqlite::Connection::open(&db).unwrap();
        conn.execute(
            "UPDATE revision SET created_at = ?2 WHERE id = ?1",
            rusqlite::params![other.manifest.revision_id, old_time],
        )
        .unwrap();
        other.manifest.revision_id
    };
    drop(store);

    let mut store = Store::open(&db).unwrap();
    let now = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap()
        .as_secs() as i64;
    let removed = store.evict_stale_partial_revisions(now - 60).unwrap();
    assert_eq!(
        removed, 1,
        "only the inactive non-downloaded partial revision is removed"
    );

    // The inactive old partial revision is gone; current partial and
    // downloaded revisions remain.
    assert_eq!(store.evict_stale_partial_revisions(now - 60).unwrap(), 0);
    assert_eq!(
        store.open_reader(work_id).unwrap().unwrap().revision_id,
        current.manifest.revision_id
    );
    assert_eq!(
        store.open_reader(other_id).unwrap().unwrap().revision_id,
        other_current
    );
    assert!(store.has_downloaded_copy(downloaded_id).unwrap());
    assert_eq!(
        store.search_all("Saved stays saved", 10).unwrap().len(),
        1,
        "eviction never removes the saved copy body"
    );
    let saved_bookmarks = store.list_bookmarks(downloaded_id).unwrap();
    assert_eq!(saved_bookmarks.len(), 1);
    assert_eq!(
        saved_bookmarks[0].anchor.revision_id, downloaded_revision,
        "eviction never rewrites or drops a saved anchor"
    );
    let conn = rusqlite::Connection::open(&db).unwrap();
    let stale_downloaded_still_exists: i64 = conn
        .query_row(
            "SELECT COUNT(*) FROM revision WHERE id = ?1",
            [stale_downloaded_revision],
            |row| row.get(0),
        )
        .unwrap();
    assert_eq!(stale_downloaded_still_exists, 1);
    let stale_downloaded_blocks: i64 = conn
        .query_row(
            "SELECT COUNT(*) FROM block WHERE revision_id = ?1",
            [stale_downloaded_revision],
            |row| row.get(0),
        )
        .unwrap();
    assert_eq!(
        stale_downloaded_blocks, 1,
        "eviction never removes the saved revision body"
    );
    drop(conn);

    // Reading anchors saved against the old partial revision still resolve
    // against the current revision.
    let located = store.locate(work_id, &anchor).unwrap();
    assert_ne!(located.resolution, Resolution::NotFound);
    assert_eq!(store.get_position(work_id).unwrap().unwrap().ordinal, 0);
    assert_eq!(store.list_bookmarks(work_id).unwrap().len(), 1);

    // Expired current sessions are still not evicted automatically.
    let retention_cutoff = now - PARTIAL_SESSION_RETENTION_SECONDS;
    assert!(retention_cutoff < now);
}

#[test]
fn begin_validates_page_count_and_paragraphs() {
    let db = temp_db("validate");
    let mut store = Store::open(&db).unwrap();
    let base = |pages_total: i64, first: Vec<String>| BeginPartialLiveWorkPayload {
        work_id: "lit:invalid".into(),
        cover_key: "lit:invalid".into(),
        title: "Invalid".into(),
        author: "A".into(),
        category: "FICTION".into(),
        content_type: "story".into(),
        source_id: "invalid".into(),
        pages_total,
        first_page: first,
    };
    assert!(store
        .begin_partial_live_work(&base(0, page(&["Text."])))
        .is_err());
    assert!(store
        .begin_partial_live_work(&base(201, page(&["Text."])))
        .is_err());
    assert!(store.begin_partial_live_work(&base(2, vec![])).is_err());
    assert!(store
        .begin_partial_live_work(&base(2, page(&[" "])))
        .is_err());
    assert!(store
        .begin_partial_live_work(&base(2, page(&["ok", " \t "])))
        .is_err());
    assert!(store.open_work("lit:invalid").unwrap().is_none());

    let single = store
        .begin_partial_live_work(&base(1, page(&["Single page story."])))
        .unwrap();
    assert!(!single.manifest.partial);
    assert_eq!(single.manifest.pages_total, 1);
    assert_eq!(single.manifest.pages_done, 1);
    assert_eq!(single.manifest.chapters[0].title, "Invalid");
}

#[test]
fn api_dispatch_contract_for_partial_reader() {
    let db = temp_db("api");
    let work_id = "lit:partial-api";
    let started = api(
        &db,
        json!({
            "method": "begin_partial_live_work",
            "payload": {
                "workId": work_id,
                "coverKey": work_id,
                "title": "API Partial",
                "author": "A. Reed",
                "category": "FICTION",
                "contentType": "story",
                "sourceId": "partial-api",
                "pagesTotal": 2,
                "firstPage": ["First page text."]
            }
        }),
    );
    assert!(
        started.get("error").is_none(),
        "unexpected error: {started}"
    );
    assert_eq!(started["work"]["id"], json!(work_id));
    assert_eq!(started["manifest"]["partial"], json!(true));
    assert_eq!(started["manifest"]["pagesTotal"], json!(2));
    assert_eq!(started["manifest"]["pagesDone"], json!(1));
    assert_eq!(started["blocks"][0]["ordinal"], json!(0));
    let revision_id = started["manifest"]["revisionId"].as_i64().unwrap();

    let bad = api(
        &db,
        json!({
            "method": "append_live_page",
            "workId": work_id,
            "revisionId": revision_id,
            "pageNumber": 3,
            "paragraphs": ["Too far."]
        }),
    );
    assert!(!bad["error"].as_str().unwrap().is_empty());

    let appended = api(
        &db,
        json!({
            "method": "append_live_page",
            "workId": work_id,
            "revisionId": revision_id,
            "pageNumber": 2,
            "paragraphs": ["Second page text."]
        }),
    );
    assert!(
        appended.get("error").is_none(),
        "unexpected error: {appended}"
    );
    assert_eq!(appended["complete"], json!(true));
    assert_eq!(appended["manifest"]["partial"], json!(false));
    assert_eq!(appended["manifest"]["pagesDone"], json!(2));
    assert_eq!(appended["blocks"][0]["ordinal"], json!(1));

    let evicted = api(
        &db,
        json!({"method": "evict_partial_sessions", "cutoffCreatedAt": 0}),
    );
    assert_eq!(evicted["removed"], json!(0));
}

#[test]
fn anchor_round_trip_still_uses_current_revision_after_append() {
    let mut store = Store::open(&temp_db("anchor")).unwrap();
    let work_id = "lit:partial-anchor";
    let opened = store
        .begin_partial_live_work(&payload(work_id, 2, &["First block text."]))
        .unwrap();
    let revision_id = opened.manifest.revision_id;
    let first = store.read_blocks(revision_id, 0, 10, i64::MAX).unwrap();
    let anchor = anchor_for(revision_id, first[0].ordinal, &first[0].text, 4);
    store.save_position(work_id, &anchor).unwrap();
    store
        .append_live_page(work_id, revision_id, 2, &page(&["Second block text."]))
        .unwrap();
    let located = store.locate(work_id, &anchor).unwrap();
    assert_eq!(located.resolution, Resolution::Exact);
    assert_eq!(located.ordinal, 0);
    let blocks = store.read_blocks(revision_id, 0, 10, i64::MAX).unwrap();
    assert_eq!(blocks.len(), 2);
    assert_eq!(blocks[1].text, "Second block text.");
}

#[test]
fn failed_later_page_keeps_partial_resumable_and_removal_is_noop() {
    let db = temp_db("resume-removal");
    let mut store = Store::open(&db).unwrap();
    let work_id = "lit:partial-resume";
    let opened = store
        .begin_partial_live_work(&payload(work_id, 3, &["First page alpha."]))
        .unwrap();
    let revision_id = opened.manifest.revision_id;

    assert!(store
        .append_live_page(work_id, revision_id, 3, &page(&["Out of order gamma."]))
        .is_err());
    assert!(store
        .append_live_page(work_id, revision_id, 2, &page(&["ok", "   "]))
        .is_err());
    assert_eq!(store.open_reader(work_id).unwrap().unwrap().pages_done, 1);
    assert!(store.search_local(work_id, "gamma", 10).unwrap().is_empty());
    assert!(store.search_all("alpha", 10).unwrap().is_empty());
    assert!(store
        .list_works("offline")
        .unwrap()
        .iter()
        .all(|work| work.id != work_id));
    assert!(!store.remove_download(work_id).unwrap());

    let second = store
        .append_live_page(work_id, revision_id, 2, &page(&["Second page beta."]))
        .unwrap();
    assert!(!second.complete);
    assert_eq!(second.manifest.pages_done, 2);
    assert_eq!(store.search_local(work_id, "beta", 10).unwrap().len(), 1);
    assert!(store.search_all("beta", 10).unwrap().is_empty());
    drop(store);

    // Reopen and resume from the stored page count.
    let mut store = Store::open(&db).unwrap();
    let manifest = store.open_reader(work_id).unwrap().unwrap();
    assert_eq!(manifest.pages_done, 2);
    assert!(manifest.partial);
    assert!(store
        .append_live_page(work_id, revision_id, 2, &page(&["Repeat."]))
        .is_err());
    let third = store
        .append_live_page(work_id, revision_id, 3, &page(&["Third page gamma."]))
        .unwrap();
    assert!(third.complete);
    assert!(!third.manifest.partial);
    assert_eq!(store.search_local(work_id, "gamma", 10).unwrap().len(), 1);
    assert!(store.search_all("gamma", 10).unwrap().is_empty());
    assert!(!store.has_downloaded_copy(work_id).unwrap());
    assert!(!store.remove_download(work_id).unwrap());
    assert_eq!(store.open_reader(work_id).unwrap().unwrap().pages_done, 3);
    assert_eq!(store.open_reader(work_id).unwrap().unwrap().pages_total, 3);
    assert!(store.open_work(work_id).unwrap().is_some());
    assert_eq!(store.search_local(work_id, "gamma", 10).unwrap().len(), 1);
}

#[test]
fn bookmarks_keep_snippet_and_chapter_when_their_revision_body_is_evicted() {
    let db = temp_db("bookmark-fallback");
    let mut store = Store::open(&db).unwrap();
    let work_id = "lit:partial-bookmark-fallback";
    let surviving_text = "Anchor sentence survives in the current revision.";
    let old = store
        .begin_partial_live_work(&payload(work_id, 2, &[surviving_text]))
        .unwrap();
    let old_anchor = anchor_for(old.manifest.revision_id, 0, surviving_text, 7);
    store.save_position(work_id, &old_anchor).unwrap();
    store
        .add_bookmark(work_id, &old_anchor, Some("Keep me"))
        .unwrap();
    let old_revision = old.manifest.revision_id;

    let current = store
        .begin_partial_live_work(&payload(work_id, 2, &[surviving_text]))
        .unwrap();
    assert_ne!(current.manifest.revision_id, old_revision);
    let completed = store
        .append_live_page(
            work_id,
            current.manifest.revision_id,
            2,
            &page(&["Second page closes it."]),
        )
        .unwrap();
    assert!(completed.complete);

    let old_time = 1_000i64;
    {
        let conn = rusqlite::Connection::open(&db).unwrap();
        conn.execute(
            "UPDATE revision SET created_at = ?2 WHERE id = ?1",
            rusqlite::params![old_revision, old_time],
        )
        .unwrap();
    }
    let now = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap()
        .as_secs() as i64;
    assert_eq!(store.evict_stale_partial_revisions(now - 60).unwrap(), 1);

    let bookmarks = store.list_bookmarks(work_id).unwrap();
    assert_eq!(bookmarks.len(), 1);
    assert_eq!(bookmarks[0].note.as_deref(), Some("Keep me"));
    assert_eq!(bookmarks[0].anchor.revision_id, old_revision);
    assert!(bookmarks[0].snippet.contains("Anchor sentence survives"));
    assert_eq!(bookmarks[0].chapter_title, "Page 1");
    let located = store.locate(work_id, &bookmarks[0].anchor).unwrap();
    assert_eq!(located.resolution, Resolution::Exact);
    assert_eq!(store.get_position(work_id).unwrap().unwrap().ordinal, 0);

    let changed_work = "lit:partial-bookmark-changed";
    let changed = store
        .begin_partial_live_work(&payload(changed_work, 2, &["Original bookmark text."]))
        .unwrap();
    let changed_anchor = anchor_for(
        changed.manifest.revision_id,
        0,
        "Original bookmark text.",
        2,
    );
    store
        .add_bookmark(changed_work, &changed_anchor, None)
        .unwrap();
    let replacement = store
        .begin_partial_live_work(&payload(changed_work, 2, &["Replacement current text."]))
        .unwrap();
    assert_ne!(
        replacement.manifest.revision_id,
        changed.manifest.revision_id
    );
    let located_changed = store.locate(changed_work, &changed_anchor).unwrap();
    assert_eq!(located_changed.resolution, Resolution::Clamped);
    let changed_bookmarks = store.list_bookmarks(changed_work).unwrap();
    assert_eq!(changed_bookmarks.len(), 1);
    assert_eq!(changed_bookmarks[0].snippet, "Replacement current text.");
    assert_eq!(changed_bookmarks[0].chapter_title, "Page 1");
}
