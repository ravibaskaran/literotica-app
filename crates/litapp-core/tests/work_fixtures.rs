//! Host coverage for the fixture-only E3-S01 work adapter.

use litapp_core::{
    anchor::text_hash, api::dispatch, blocks::MAX_BLOCK_CHARS, cover::cover_key_for,
    transport::FIXTURE_CONTENT_TYPE,
};
use serde_json::{json, Value};
use std::path::PathBuf;

const WORK: &[u8] = include_bytes!("../../../fixtures/work/synthetic-work.json");
const UNKNOWN: &[u8] = include_bytes!("../../../fixtures/work/synthetic-work-unknown.html");

fn parse(body: &[u8], final_url: &str, extra: Value) -> Value {
    let mut request = json!({
        "method": "parse_work_fixture",
        "response": {
            "bytes": body,
            "finalUrl": final_url,
            "status": 200,
            "contentType": FIXTURE_CONTENT_TYPE,
            "charset": "UTF-8",
            "generation": 17
        }
    });
    request
        .as_object_mut()
        .unwrap()
        .extend(extra.as_object().unwrap().clone());
    serde_json::from_str(&dispatch(&request.to_string())).expect("dispatcher returns JSON")
}

#[test]
fn known_fixture_produces_stable_blocks_with_paragraph_identity() {
    let final_url = "https://fixture.invalid/work/part-one";
    let first = parse(WORK, final_url, json!({}));
    let second = parse(WORK, final_url, json!({}));

    assert_eq!(first, second);
    assert_eq!(first["generation"], 17);
    assert_eq!(first["work"]["canonicalUrl"], final_url);
    assert_eq!(first["work"]["identity"], cover_key_for(final_url));
    assert_eq!(first["work"]["coverKey"], cover_key_for(final_url));
    assert_eq!(first["work"]["title"], "Synthetic Work Fixture");
    assert_eq!(first["work"]["next"], "part-two");
    assert_eq!(first["work"]["blocks"].as_array().unwrap().len(), 2);
    assert_eq!(first["work"]["blocks"][0]["ordinal"], 0);
    assert_eq!(first["work"]["blocks"][0]["paragraphIndex"], 0);
    assert_eq!(first["work"]["blocks"][1]["ordinal"], 1);
    assert_eq!(first["work"]["blocks"][1]["paragraphIndex"], 1);
}

#[test]
fn identity_uses_exact_validated_final_url_not_requested_url_or_embedded_metadata() {
    let final_url = "https://fixture.invalid/redirected/canonical-work";
    let reply = parse(
        br#"{"title":"Fixture","paragraphs":["Text."],"workUrl":"https://fixture.invalid/embedded/other-work"}"#,
        final_url,
        json!({ "requestedUrl": "https://fixture.invalid/pre-redirect/old-work" }),
    );

    assert_eq!(reply["work"]["identity"], cover_key_for(final_url));
    assert_eq!(reply["work"]["coverKey"], cover_key_for(final_url));
    assert_eq!(reply["work"]["canonicalUrl"], final_url);
}

#[test]
fn splitting_keeps_paragraph_hash_shared_and_uses_normalized_anchor_hash() {
    let paragraph = format!("  {}  ", "A sentence with a stable hash. ".repeat(100));
    let fixture = json!({ "title":"Long fixture", "paragraphs":[paragraph] });
    let reply = parse(
        fixture.to_string().as_bytes(),
        "https://fixture.invalid/work/long-paragraph",
        json!({}),
    );
    let blocks = reply["work"]["blocks"].as_array().unwrap();

    assert!(blocks.len() > 1);
    assert!(blocks.iter().all(|block| block["paragraphIndex"] == 0));
    assert!(blocks
        .iter()
        .all(|block| block["textHash"] == text_hash(&paragraph)));
    assert!(blocks
        .iter()
        .all(|block| { block["text"].as_str().unwrap().chars().count() <= MAX_BLOCK_CHARS }));
    for (ordinal, block) in blocks.iter().enumerate() {
        assert_eq!(block["ordinal"], ordinal);
    }
}

#[test]
fn malformed_markup_and_unsafe_final_urls_are_typed_rejections() {
    let malformed = parse(UNKNOWN, "https://fixture.invalid/work/unknown", json!({}));
    assert_eq!(malformed["coreError"], "UnsupportedMarkup");

    let unsafe_next = parse(
        br#"{"title":"Fixture","paragraphs":["Text."],"next":"../other-work"}"#,
        "https://fixture.invalid/work/unknown-next",
        json!({}),
    );
    assert_eq!(unsafe_next["coreError"], "UnsupportedMarkup");

    for final_url in [
        "http://fixture.invalid/work/1",
        "https://example.invalid/work/1",
        "https://fixture.invalid:443/work/1",
        "https://fixture.invalid/work/1?part=2",
        "https://fixture.invalid/work/../private",
        "https://fixture.invalid.evil/work/1",
    ] {
        let rejected = parse(WORK, final_url, json!({}));
        assert_eq!(rejected["coreError"], "UnsupportedMarkup", "{final_url}");
    }
}

#[test]
fn parsing_does_not_open_or_write_a_database() {
    let mut path = PathBuf::from(std::env::temp_dir());
    let nonce = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap()
        .as_nanos();
    path.push(format!(
        "litapp-work-fixture-no-write-{}-{nonce}.db",
        std::process::id()
    ));
    assert!(!path.exists());
    let reply = parse(
        WORK,
        "https://fixture.invalid/work/no-write",
        json!({ "dbPath": path.to_string_lossy() }),
    );

    assert!(reply.get("work").is_some());
    assert!(!path.exists());
}
