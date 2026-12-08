use litapp_core::cover::cover_params;
use serde::Deserialize;

#[derive(Debug, Deserialize)]
struct Vector {
    key: String,
    #[allow(dead_code)]
    title: String,
    palette: u8,
    pattern: u8,
    phase: u8,
}

fn vectors() -> Vec<Vector> {
    let path = concat!(
        env!("CARGO_MANIFEST_DIR"),
        "/../../docs/design/exports/cover-vectors.json"
    );
    let text = std::fs::read_to_string(path).expect("read handoff cover vectors");
    serde_json::from_str(&text).expect("parse handoff cover vectors")
}

#[test]
fn all_six_handoff_vectors_match_the_recipe() {
    let vectors = vectors();
    assert_eq!(vectors.len(), 6, "the handoff supplies six vectors");
    for vector in vectors {
        let params = cover_params(&vector.key);
        assert_eq!(params.palette, vector.palette, "palette for {}", vector.key);
        assert_eq!(params.motif, vector.pattern, "motif for {}", vector.key);
        assert_eq!(params.phase, vector.phase, "phase for {}", vector.key);
    }
}

#[test]
fn a_renamed_work_keeps_its_key_and_therefore_its_jacket() {
    let params = cover_params("work:21");
    let again = cover_params("work:21");
    assert_eq!(params, again);
    assert_ne!(cover_params("work:21"), cover_params("work:6"));
}
