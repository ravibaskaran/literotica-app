//! Host coverage for generated long chapters and windowed reader access.

use litapp_core::{
    anchor::Resolution,
    store::{SeedPayload, Store},
};
use serde_json::json;

const PAGE_COUNT: usize = 500;
const PARAGRAPHS_PER_PAGE: usize = 3;
const WINDOW: i64 = 19;

fn temp_db(label: &str) -> String {
    let nanos = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap()
        .as_nanos();
    std::env::temp_dir()
        .join(format!("litapp-{label}-{}-{nanos}.db", std::process::id()))
        .to_string_lossy()
        .to_string()
}

fn fixture() -> SeedPayload {
    let mut paragraphs = Vec::with_capacity(PAGE_COUNT * PARAGRAPHS_PER_PAGE + 1);
    for page in 0..PAGE_COUNT {
        for paragraph in 0..PARAGRAPHS_PER_PAGE {
            paragraphs.push(format!(
                "Page {page:03}, paragraph {paragraph}: the lantern marks this stable passage."
            ));
        }
    }

    // One paragraph far beyond the normal block size exercises deterministic
    // splitting in the same chapter as the generated long-read corpus.
    paragraphs.push(format!(
        "Long passage. {}",
        "unbroken-boundary ".repeat(180)
    ));

    serde_json::from_value(json!({
        "version": "long-chapter-v1",
        "works": [{
            "key": "fixture:long-chapter",
            "title": "Generated Long Chapter",
            "author": "Synthetic Fixture",
            "category": "NON-EROTIC",
            "contentType": "story",
            "chapters": [{ "title": "Five Hundred Pages", "paragraphs": paragraphs }]
        }]
    }))
    .expect("long chapter seed")
}

fn read_all(store: &Store, revision_id: i64) -> Vec<(i64, String)> {
    let mut result = Vec::new();
    let mut from = 0;
    loop {
        let window = store
            .read_blocks(revision_id, from, WINDOW, 16 * 1024)
            .expect("read window");
        if window.is_empty() {
            break;
        }
        for block in &window {
            assert_eq!(block.ordinal, from);
            result.push((block.ordinal, block.text.clone()));
            from += 1;
        }
    }
    result
}

#[test]
fn generated_500_page_chapter_keeps_stable_keys_across_windowed_fast_scroll_and_restores_anchor() {
    let payload = fixture();
    let first_path = temp_db("long-chapter-a");
    let second_path = temp_db("long-chapter-b");
    let mut first = Store::open(&first_path).expect("open first store");
    let mut second = Store::open(&second_path).expect("open second store");
    first.seed(&payload).expect("seed first store");
    second.seed(&payload).expect("seed second store");

    let first_manifest = first.open_reader("fixture:long-chapter").unwrap().unwrap();
    let second_manifest = second.open_reader("fixture:long-chapter").unwrap().unwrap();
    assert_eq!(
        first_manifest.block_count,
        (PAGE_COUNT * PARAGRAPHS_PER_PAGE + 4) as i64
    );
    assert_eq!(second_manifest.block_count, first_manifest.block_count);

    let first_blocks = read_all(&first, first_manifest.revision_id);
    let second_blocks = read_all(&second, second_manifest.revision_id);
    assert_eq!(
        first_blocks, second_blocks,
        "generated ordinals and text must be deterministic"
    );
    assert_eq!(first_blocks.len() as i64, first_manifest.block_count);
    assert!(first_blocks[PAGE_COUNT * PARAGRAPHS_PER_PAGE..]
        .iter()
        .all(|(_, text)| text.chars().count() <= litapp_core::blocks::MAX_BLOCK_CHARS));

    // Revisit windows in a non-monotonic pattern to model fast fling/jumps.
    let starts = [0, 731, first_manifest.block_count - WINDOW, 144, 1201, 17];
    for start in starts {
        let rows = first
            .read_blocks(first_manifest.revision_id, start, WINDOW, 16 * 1024)
            .expect("read fast-scroll window");
        for block in rows {
            assert_eq!(
                first_blocks[block.ordinal as usize],
                (block.ordinal, block.text),
                "windowed read changed the stable key at ordinal {}",
                block.ordinal
            );
        }
    }

    let target_ordinal = first_manifest.block_count / 2;
    let anchor = first
        .anchor_for_block(first_manifest.revision_id, target_ordinal, 12)
        .unwrap()
        .expect("middle anchor");

    // Jump to the final window, back to the first, then restore the middle
    // passage by its stable anchor rather than current viewport state.
    assert_eq!(
        first
            .read_blocks(
                first_manifest.revision_id,
                first_manifest.block_count - WINDOW,
                WINDOW,
                16 * 1024
            )
            .unwrap()
            .last()
            .unwrap()
            .ordinal,
        first_manifest.block_count - 1
    );
    assert_eq!(
        first
            .read_blocks(first_manifest.revision_id, 0, WINDOW, 16 * 1024)
            .unwrap()[0]
            .ordinal,
        0
    );
    let located = first.locate("fixture:long-chapter", &anchor).unwrap();
    assert_eq!(located.ordinal, target_ordinal);
    assert_eq!(located.offset, 12);
    assert_eq!(located.resolution, Resolution::Exact);

    drop(first);
    drop(second);
    let _ = std::fs::remove_file(first_path);
    let _ = std::fs::remove_file(second_path);
}
