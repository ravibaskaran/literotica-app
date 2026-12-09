//! Shared synthetic access-state payloads, parsed by the real Rust host parser.

use litapp_core::{api::dispatch, cover::cover_key_for};
use serde_json::{json, Value};

const NORMAL: &[u8] = include_bytes!("../../../fixtures/access-state/synthetic-normal.json");
const UNPARSEABLE: &[u8] =
    include_bytes!("../../../fixtures/access-state/synthetic-unparseable.html");
const CASES: &str = include_str!("../../../fixtures/access-state/cases.tsv");

fn case(id: &str) -> Vec<&str> {
    CASES
        .lines()
        .filter(|line| !line.is_empty() && !line.starts_with('#'))
        .map(|line| line.split('\t').collect::<Vec<_>>())
        .find(|fields| fields.first() == Some(&id))
        .expect("fixture case exists")
}

fn parse_response(case: &[&str], bytes: &[u8]) -> Value {
    let request = json!({
        "method": "parse_fixture_response",
        "response": {
            "bytes": bytes,
            "finalUrl": case[1],
            "status": case[2].parse::<u16>().unwrap(),
            "contentType": case[3],
            "charset": "UTF-8",
            "generation": 1
        }
    });
    serde_json::from_str(&dispatch(&request.to_string())).expect("parser reply is json")
}

#[test]
fn shared_normal_fixture_parses_and_uses_its_invalid_anchor_identity() {
    let case = case("normal");
    assert!(case[1].ends_with(".invalid/part-one"));
    assert_eq!(case[9], "Parsed");
    let reply = parse_response(&case, NORMAL);
    assert_eq!(reply["part"]["title"], "Synthetic Fixture Story");
    assert_eq!(
        reply["part"]["paragraphs"][0],
        "A made-up paragraph for the access-state parser test."
    );
    assert_eq!(reply["identity"], cover_key_for(case[1]));
}

#[test]
fn shared_unparseable_fixture_maps_to_unsupported_markup() {
    let case = case("unparseable-200");
    assert!(case[1].ends_with(".invalid/story"));
    assert_eq!(case[9], "UnsupportedMarkup");
    let reply = parse_response(&case, UNPARSEABLE);
    assert_eq!(reply["coreError"], "UnsupportedMarkup");
}
