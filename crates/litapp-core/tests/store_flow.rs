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
    assert_eq!(reopened.schema_version().unwrap(), 1);
    assert_eq!(reopened.list_works("all").unwrap().len(), 2);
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
    let first = store
        .read_blocks(manifest.revision_id, 0, 32, 1)
        .unwrap();
    assert_eq!(first.len(), 1, "one whole block even under a tiny budget");
    assert!(!first[0].text.is_empty());

    let second = store
        .read_blocks(manifest.revision_id, first[0].ordinal + 1, 32, 1)
        .unwrap();
    assert_eq!(second[0].ordinal, first[0].ordinal + 1, "the window advances");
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

    let id = store
        .add_bookmark("work:21", &anchor, Some("Keeper's lamp"))
        .unwrap();
    let bookmarks = store.list_bookmarks("work:21").unwrap();
    assert_eq!(bookmarks.len(), 1);
    assert_eq!(bookmarks[0].note.as_deref(), Some("Keeper's lamp"));
    assert_eq!(bookmarks[0].chapter_index, 0);
    assert!(bookmarks[0].snippet.starts_with("By the time"));

    store.delete_bookmark(id).unwrap();
    assert!(store.list_bookmarks("work:21").unwrap().is_empty());

    store.set_saved("work:21", true).unwrap();
    assert!(store.is_saved("work:21").unwrap());
    assert_eq!(store.list_works("saved").unwrap().len(), 1);
    store.set_saved("work:21", false).unwrap();
    assert!(store.list_works("saved").unwrap().is_empty());

    store.touch_history("work:21").unwrap();
    assert_eq!(store.list_works("history").unwrap().len(), 1);
}

#[test]
fn local_search_finds_a_word_and_ignores_an_empty_query() {
    let (store, _) = seeded("search");
    let hits = store.search_local("work:21", "lighthouse", 10).unwrap();
    assert!(!hits.is_empty());
    assert!(hits[0].snippet.contains("lighthouse"));
    assert!(store.search_local("work:21", "   ", 10).unwrap().is_empty());
    assert!(store.search_local("work:21", "zzzznotpresent", 10).unwrap().is_empty());
}
