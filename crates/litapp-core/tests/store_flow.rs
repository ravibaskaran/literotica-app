use litapp_core::anchor::{anchor_for, Anchor, Resolution};
use litapp_core::store::{SeedPayload, Store};

fn temp_db(name: &str) -> String {
    let nanos = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap()
        .as_nanos();
    std::env::temp_dir()
        .join(format!("litapp-{name}-{}-{nanos}.db", std::process::id()))
        .to_string_lossy()
        .to_string()
}

fn payload() -> SeedPayload {
    let long = "The lamp turned once and the harbour answered. ".repeat(80);
    serde_json::from_value(serde_json::json!({
        "version": "test-1",
        "works": [
            {
                "key": "work:21",
                "title": "The Last Light",
                "author": "Elias Reed",
                "category": "NON-EROTIC",
                "contentType": "story",
                "chapters": [
                    {
                        "title": "The ferry road",
                        "paragraphs": [
                            "By the time the ferry reached the island, every window along the quay had gone dark.",
                            "Only the lighthouse kept its little square of gold.",
                            "She counted the seconds under her breath. Seven. Eight. Then the water brightened again. \u{1F600} \u{05E9}\u{05DC}\u{05D5}\u{05DD}"
                        ]
                    },
                    {
                        "title": "The keeper's window",
                        "paragraphs": [long, "A lamp hanging by the door."]
                    }
                ]
            },
            {
                "key": "work:6",
                "title": "The Inland Line",
                "author": "Elias Reed",
                "category": "ADVENTURE",
                "contentType": "story",
                "chapters": [{ "title": "First Soundings", "paragraphs": ["The train left before dawn."] }]
            }
        ]
    }))
    .expect("seed payload")
}

fn seeded(name: &str) -> (Store, String) {
    let path = temp_db(name);
    let mut store = Store::open(&path).expect("open store");
    let result = store.seed(&payload()).expect("seed");
    assert!(!result.skipped);
    (store, path)
}

#[test]
fn seeding_is_idempotent_and_migrations_reapply_cleanly() {
    let (mut store, path) = seeded("idempotent");
    let again = store.seed(&payload()).expect("second seed");
    assert!(again.skipped, "the same seed version is skipped");
    assert_eq!(store.list_works("all").unwrap().len(), 2);

    drop(store);
    let reopened = Store::open(&path).expect("reopen");
    assert_eq!(
        reopened.schema_version().unwrap(),
        litapp_core::store::SCHEMA_VERSION
    );
    assert_eq!(reopened.list_works("all").unwrap().len(), 2);
    assert!(reopened.list_lists().unwrap().is_empty());
}

#[test]
fn long_paragraphs_are_split_into_stable_blocks() {
    let (store, _) = seeded("split");
    let manifest = store.open_reader("work:21").unwrap().expect("manifest");
    // Three short paragraphs plus one long one that must split into several.
    assert!(
        manifest.block_count > 5,
        "expected the long paragraph to split, got {} blocks",
        manifest.block_count
    );
    assert_eq!(manifest.chapters.len(), 2);
    assert_eq!(manifest.chapters[0].first_ordinal, 0);
    assert_eq!(
        manifest.chapters[1].first_ordinal,
        manifest.chapters[0].block_count
    );
    for block in store
        .read_blocks(manifest.revision_id, 0, 1000, i64::MAX)
        .unwrap()
    {
        assert!(!block.text.is_empty());
    }
}

#[test]
fn the_byte_budget_never_truncates_a_block() {
    let (store, _) = seeded("budget");
    let manifest = store.open_reader("work:21").unwrap().unwrap();
    let first = store.read_blocks(manifest.revision_id, 0, 32, 1).unwrap();
    assert_eq!(first.len(), 1, "one whole block even under a tiny budget");
    assert!(!first[0].text.is_empty());

    let second = store
        .read_blocks(manifest.revision_id, first[0].ordinal + 1, 32, 1)
        .unwrap();
    assert_eq!(
        second[0].ordinal,
        first[0].ordinal + 1,
        "the window advances"
    );
}

#[test]
fn an_anchor_resolves_exactly_after_the_same_revision_is_reopened() {
    let (store, _) = seeded("exact");
    let manifest = store.open_reader("work:21").unwrap().unwrap();
    let text = store
        .read_blocks(manifest.revision_id, 2, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let anchor = anchor_for(manifest.revision_id, 2, &text, 5);
    let located = store.locate("work:21", &anchor).unwrap();
    assert_eq!(located.resolution, Resolution::Exact);
    assert_eq!(located.ordinal, 2);
    assert_eq!(located.offset, 5);

    assert!(store
        .anchor_for_block(manifest.revision_id, 2, -1)
        .unwrap()
        .is_none());
    assert!(store
        .anchor_for_block(
            manifest.revision_id,
            2,
            text.encode_utf16().count() as i64 + 1
        )
        .unwrap()
        .is_none());
    assert!(store.anchor_for_block(i64::MAX, 2, 0).unwrap().is_none());
}

#[test]
fn an_anchor_in_an_emoji_and_rtl_paragraph_uses_utf16_offsets() {
    let (store, _) = seeded("emoji");
    let manifest = store.open_reader("work:21").unwrap().unwrap();
    let block = store
        .read_blocks(manifest.revision_id, 2, 1, i64::MAX)
        .unwrap()[0]
        .clone();
    assert!(block.text.contains('\u{1F600}'));
    let offset = block.text.encode_utf16().count() as i64;
    let anchor = anchor_for(manifest.revision_id, 2, &block.text, offset);
    let located = store.locate("work:21", &anchor).unwrap();
    assert_eq!(located.resolution, Resolution::Exact);
    assert_eq!(located.offset, offset);
}

#[test]
fn a_moved_paragraph_is_reported_as_moved_and_a_lost_one_as_clamped() {
    let (store, _) = seeded("moved");
    let manifest = store.open_reader("work:21").unwrap().unwrap();
    let text = store
        .read_blocks(manifest.revision_id, 1, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let mut anchor = anchor_for(manifest.revision_id, 1, &text, 0);
    anchor.ordinal = 0;
    let located = store.locate("work:21", &anchor).unwrap();
    assert_eq!(located.resolution, Resolution::Moved);
    assert_eq!(located.ordinal, 1);

    let lost = Anchor {
        revision_id: manifest.revision_id,
        ordinal: 9999,
        text_hash: "0000000000000000".to_string(),
        utf16_offset: 10_000,
        lead: String::new(),
    };
    let clamped = store.locate("work:21", &lost).unwrap();
    assert_eq!(clamped.resolution, Resolution::Clamped);
    assert!(clamped.offset <= clamped.block_length);

    let missing = store.locate("work:missing", &lost).unwrap();
    assert_eq!(missing.resolution, Resolution::NotFound);
}

#[test]
fn bookmarks_positions_saved_works_and_history_round_trip() {
    let (store, _) = seeded("roundtrip");
    let manifest = store.open_reader("work:21").unwrap().unwrap();
    let text = store
        .read_blocks(manifest.revision_id, 0, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let anchor = anchor_for(manifest.revision_id, 0, &text, 3);

    store.save_position("work:21", &anchor).unwrap();
    assert_eq!(store.get_position("work:21").unwrap(), Some(anchor.clone()));

    let bookmark_anchor = anchor_for(manifest.revision_id, 0, &text, 10);
    let id = store
        .add_bookmark("work:21", &bookmark_anchor, Some("Keeper's lamp"))
        .unwrap();
    assert_eq!(store.get_position("work:21").unwrap(), Some(anchor.clone()));
    let bookmarks = store.list_bookmarks("work:21").unwrap();
    assert_eq!(bookmarks.len(), 1);
    assert_eq!(bookmarks[0].note.as_deref(), Some("Keeper's lamp"));
    assert_eq!(bookmarks[0].chapter_index, 0);
    assert!(bookmarks[0].snippet.starts_with("By the time"));

    store
        .update_bookmark(id, Some("  The keeper's lamp  "))
        .unwrap();
    assert_eq!(
        store.list_bookmarks("work:21").unwrap()[0].note.as_deref(),
        Some("The keeper's lamp")
    );
    store.update_bookmark(id, Some("   ")).unwrap();
    assert_eq!(store.list_bookmarks("work:21").unwrap()[0].note, None);
    store.update_bookmark(id, None).unwrap();
    assert_eq!(store.list_bookmarks("work:21").unwrap()[0].note, None);

    store.delete_bookmark(id).unwrap();
    assert!(store.list_bookmarks("work:21").unwrap().is_empty());

    store.set_saved("work:21", true).unwrap();
    assert!(store.is_saved("work:21").unwrap());
    assert_eq!(store.list_works("saved").unwrap().len(), 1);
    store.set_saved("work:21", false).unwrap();
    assert!(store.list_works("saved").unwrap().is_empty());

    store.touch_history("work:21").unwrap();
    assert_eq!(store.list_works("history").unwrap().len(), 1);
    let history_row = &store.list_works("history").unwrap()[0];
    assert!(history_row.last_access.is_some());
    assert_eq!(history_row.chapter_index, Some(0));
    assert_eq!(history_row.chapter_title.as_deref(), Some("The ferry road"));

    store.save_position("work:21", &anchor).unwrap();
    let with_position = &store.list_works("history").unwrap()[0];
    assert_eq!(with_position.chapter_index, Some(0));
    assert_eq!(
        with_position.chapter_title.as_deref(),
        Some("The ferry road")
    );
    // Chapter 0 holds three blocks, so the first block is a third of the chapter.
    assert_eq!(with_position.progress_percent, Some(33));
}

#[test]
fn history_rows_report_the_chapter_and_percentage_of_the_saved_position() {
    let (store, _) = seeded("history-progress");
    let manifest = store.open_reader("work:21").unwrap().unwrap();
    let second_chapter = manifest.chapters[1].first_ordinal;
    let text = store
        .read_blocks(manifest.revision_id, second_chapter, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let anchor = anchor_for(manifest.revision_id, second_chapter, &text, 0);
    store.save_position("work:21", &anchor).unwrap();
    store.touch_history("work:21").unwrap();

    let row = &store.list_works("history").unwrap()[0];
    assert_eq!(row.chapter_index, Some(1));
    assert_eq!(row.chapter_title.as_deref(), Some("The keeper's window"));
    let expected = ((second_chapter - manifest.chapters[1].first_ordinal + 1) * 100)
        / manifest.chapters[1].block_count;
    assert_eq!(row.progress_percent, Some(expected));

    let opened = store.open_work("work:21").unwrap().unwrap();
    assert_eq!(opened.chapter_index, Some(1));
    assert_eq!(opened.progress_percent, Some(expected));
}

#[test]
fn clearing_history_leaves_saved_works_bookmarks_and_positions_alone() {
    let (store, _) = seeded("clear");
    let manifest = store.open_reader("work:21").unwrap().unwrap();
    let text = store
        .read_blocks(manifest.revision_id, 0, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let anchor = anchor_for(manifest.revision_id, 0, &text, 2);

    store.save_position("work:21", &anchor).unwrap();
    store
        .add_bookmark("work:21", &anchor, Some("note"))
        .unwrap();
    store.set_saved("work:21", true).unwrap();
    store.touch_history("work:21").unwrap();
    store.touch_history("work:6").unwrap();

    let removed = store.clear_history().unwrap();
    assert_eq!(removed, 2);
    assert!(store.list_works("history").unwrap().is_empty());
    assert_eq!(store.list_works("saved").unwrap().len(), 1);
    assert_eq!(store.list_bookmarks("work:21").unwrap().len(), 1);
    assert_eq!(store.get_position("work:21").unwrap(), Some(anchor));
}

#[test]
fn local_lists_are_private_ordered_and_reject_duplicates() {
    let (store, _) = seeded("lists");
    let first = store.create_list("For a rainy day").unwrap();
    let second = store.create_list("Weekend reads").unwrap();

    // A site list of the same name is a different thing entirely: nothing here
    // reads or writes one, so the local list is independent.
    let lists = store.list_lists().unwrap();
    assert_eq!(lists.len(), 2);
    assert_eq!(lists[0].name, "For a rainy day");
    assert_eq!(lists[0].item_count, 0);

    assert!(store.add_to_list(first, "work:21").unwrap());
    assert!(
        !store.add_to_list(first, "work:21").unwrap(),
        "duplicate pair rejected"
    );
    assert!(store.add_to_list(first, "work:6").unwrap());
    assert_eq!(store.list_items(first).unwrap().len(), 2);
    assert_eq!(store.list_items(first).unwrap()[0].id, "work:21");

    store.rename_list(second, "  Long walks  ").unwrap();
    assert_eq!(store.list_lists().unwrap()[1].name, "Long walks");
    assert!(
        store.rename_list(second, "   ").is_err(),
        "a list needs a name"
    );
    assert!(store.create_list(" ").is_err());

    // Reordering renumbers the rest, so positions stay dense.
    store.move_list(second, 0).unwrap();
    let reordered = store.list_lists().unwrap();
    assert_eq!(reordered[0].id, second);
    assert_eq!(reordered[1].id, first);
    assert_eq!(reordered[1].position, 1);

    store.remove_from_list(first, "work:21").unwrap();
    assert_eq!(store.list_items(first).unwrap().len(), 1);

    // Deleting a list takes its items with it and leaves the works alone.
    store.delete_list(first).unwrap();
    assert_eq!(store.list_lists().unwrap().len(), 1);
    assert_eq!(store.list_works("all").unwrap().len(), 2);
    assert!(store.list_items(first).unwrap().is_empty());
}

#[test]
fn offline_collection_and_cross_work_search_stay_local() {
    let (store, _) = seeded("offline");
    let all = store.list_works("all").unwrap();
    let ready = store.list_works("offline").unwrap();
    let with_text = all.iter().filter(|work| work.block_count > 0).count();
    assert_eq!(
        ready.len(),
        with_text,
        "offline means stored text, nothing else"
    );
    assert!(ready.iter().all(|work| work.block_count > 0));
    assert!(ready.iter().any(|work| work.id == "work:21"));

    let hits = store.search_all("lighthouse", 50).unwrap();
    assert!(!hits.is_empty());
    assert!(hits.iter().all(|hit| hit.work_id == "work:21"));
    assert!(hits[0].work_title.contains("Last Light"));
    assert!(store.search_all("   ", 50).unwrap().is_empty());
}

#[test]
fn storage_stats_count_what_is_stored_and_report_a_real_file_size() {
    let (store, path) = seeded("stats");
    let manifest = store.open_reader("work:21").unwrap().unwrap();
    let text = store
        .read_blocks(manifest.revision_id, 0, 1, i64::MAX)
        .unwrap()[0]
        .text
        .clone();
    let anchor = anchor_for(manifest.revision_id, 0, &text, 1);
    store.add_bookmark("work:21", &anchor, None).unwrap();
    store.save_position("work:21", &anchor).unwrap();
    store.set_saved("work:21", true).unwrap();
    store.touch_history("work:21").unwrap();

    let stats = store.storage_stats().unwrap();
    assert_eq!(stats.works, 2);
    assert!(stats.blocks >= 5);
    assert_eq!(stats.bookmarks, 1);
    assert_eq!(stats.saved_works, 1);
    assert_eq!(stats.history_entries, 1);
    assert_eq!(stats.positions, 1);
    assert!(stats.db_bytes > 0);
    assert!(std::path::Path::new(&path).exists());
}

#[test]
fn local_search_finds_a_word_and_ignores_an_empty_query() {
    let (store, _) = seeded("search");
    let hits = store.search_local("work:21", "lighthouse", 10).unwrap();
    assert!(!hits.is_empty());
    assert!(hits[0].snippet.contains("lighthouse"));
    assert!(store.search_local("work:21", "   ", 10).unwrap().is_empty());
    assert!(store
        .search_local("work:21", "zzzznotpresent", 10)
        .unwrap()
        .is_empty());
}
