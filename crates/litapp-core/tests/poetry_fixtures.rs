use litapp_core::anchor::Resolution;
use litapp_core::store::{SeedPayload, Store};
use serde_json::json;

fn temp_db() -> String {
    let nanos = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap()
        .as_nanos();
    std::env::temp_dir()
        .join(format!("litapp-poetry-{}-{nanos}.db", std::process::id()))
        .to_string_lossy()
        .to_string()
}

fn seed(version: &str, poem: Vec<&str>, illustrated: Vec<&str>, prose: &str) -> SeedPayload {
    serde_json::from_value(json!({
        "version": version,
        "works": [
            {
                "key": "work:21", "title": "The Last Light", "author": "Mara Vale",
                "category": "NON-EROTIC", "contentType": "story",
                "chapters": [{ "title": "The ferry road", "paragraphs": [prose] }]
            },
            {
                "key": "work:60", "title": "Birds of Passage", "author": "Ada North",
                "category": "NON-EROTIC", "contentType": "poetry",
                "chapters": if poem.is_empty() { vec![] } else { vec![json!({ "title": "Birds of Passage", "paragraphs": poem })] }
            },
            {
                "key": "work:55", "title": "A Map of Quiet Places", "author": "Nora Field",
                "category": "ILLUSTRATED", "contentType": "story",
                "chapters": if illustrated.is_empty() { vec![] } else { vec![json!({ "title": "The Map Room", "paragraphs": illustrated })] }
            },
            {
                "key": "work:73", "title": "Night Crossing", "author": "Ivo Hart",
                "category": "NON-EROTIC", "contentType": "audio", "chapters": []
            }
        ]
    }))
    .expect("seed payload")
}

#[test]
fn seed_refresh_hydrates_only_unchanged_empty_poetry_and_illustrated_fixtures() {
    let path = temp_db();
    let mut store = Store::open(&path).expect("open store");
    store
        .seed(&seed("seed-1", vec![], vec![], "Original bundled prose."))
        .unwrap();

    let manifest = store.open_reader("work:21").unwrap().unwrap();
    let anchor = store
        .anchor_for_block(manifest.revision_id, 0, 4)
        .unwrap()
        .unwrap();
    store.save_position("work:21", &anchor).unwrap();
    store
        .add_bookmark("work:21", &anchor, Some("keep this bookmark"))
        .unwrap();
    let list = store.create_list("Saved locally").unwrap();
    store.add_to_list(list, "work:21").unwrap();
    store.set_saved("work:21", true).unwrap();

    let refreshed = store.seed(&seed(
        "seed-2",
        vec!["At the gate, one feather\ncaught in the hinge.", "Across the empty yard\nthe last of summer lifts,\na small dark comma\nin the open sky."],
        vec!["Mira found the folded map.", "She followed its quiet path home."],
        "Replacement prose must not be installed.",
    )).unwrap();
    assert_eq!(refreshed.inserted_works, 0);
    assert_eq!(refreshed.inserted_blocks, 4);

    let poem = store.open_reader("work:60").unwrap().unwrap();
    let stanzas = store
        .read_blocks(poem.revision_id, 0, 10, i64::MAX)
        .unwrap();
    assert_eq!(
        stanzas
            .iter()
            .map(|block| block.text.as_str())
            .collect::<Vec<_>>(),
        vec![
            "At the gate, one feather\ncaught in the hinge.",
            "Across the empty yard\nthe last of summer lifts,\na small dark comma\nin the open sky.",
        ]
    );
    let line_anchor = store
        .anchor_for_block(poem.revision_id, 1, 22)
        .unwrap()
        .unwrap();
    store.save_position("work:60", &line_anchor).unwrap();
    let located = store.locate("work:60", &line_anchor).unwrap();
    assert_eq!(located.ordinal, 1);
    assert_eq!(located.offset, 22);
    assert_eq!(located.resolution, Resolution::Exact);

    let illustrated = store.open_reader("work:55").unwrap().unwrap();
    assert_eq!(
        store
            .read_blocks(illustrated.revision_id, 0, 10, i64::MAX)
            .unwrap()
            .len(),
        2
    );
    assert_eq!(
        store
            .read_blocks(manifest.revision_id, 0, 10, i64::MAX)
            .unwrap()[0]
            .text,
        "Original bundled prose."
    );
    assert_eq!(store.get_position("work:21").unwrap(), Some(anchor));
    assert_eq!(store.list_bookmarks("work:21").unwrap().len(), 1);
    assert_eq!(
        store
            .list_items(list)
            .unwrap()
            .iter()
            .map(|work| work.id.as_str())
            .collect::<Vec<_>>(),
        vec!["work:21"]
    );
    assert!(store.is_saved("work:21").unwrap());
    assert_eq!(
        store.open_reader("work:73").unwrap().unwrap().block_count,
        0
    );
    drop(store);
    let _ = std::fs::remove_file(path);
}
