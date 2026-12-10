//! Fixture-shape coverage for future catalogue adapters, not production parser validation.

use litapp_core::cover::cover_key_for;
use serde_json::Value;

const BUNDLE: &str = include_str!("../../../fixtures/catalogue/synthetic-catalogue.json");
const ORIGIN: &str = "https://fixture.invalid/";

fn fixture_is_well_formed(kind: &str, fixture: &Value) -> bool {
    let has_label = fixture["label"]
        .as_str()
        .is_some_and(|label| label.starts_with("SYNTHETIC "));
    let has_kind = fixture["kind"].as_str() == Some(kind);
    if !has_label || !has_kind {
        return false;
    }

    let valid_work = |work: &Value| {
        work["title"]
            .as_str()
            .is_some_and(|title| !title.is_empty())
            && fixture_url(&work["canonicalUrl"])
    };
    match kind {
        "series" => {
            fixture["title"]
                .as_str()
                .is_some_and(|title| !title.is_empty())
                && fixture_url(&fixture["canonicalUrl"])
                && fixture["author"]["name"]
                    .as_str()
                    .is_some_and(|name| !name.is_empty())
                && fixture_url(&fixture["author"]["canonicalUrl"])
                && fixture["works"]
                    .as_array()
                    .is_some_and(|works| !works.is_empty() && works.iter().all(valid_work))
        }
        "author" => {
            fixture["name"]
                .as_str()
                .is_some_and(|name| !name.is_empty())
                && fixture_url(&fixture["canonicalUrl"])
                && fixture["works"]
                    .as_array()
                    .is_some_and(|works| !works.is_empty() && works.iter().all(valid_work))
        }
        "awards" => {
            valid_work(&fixture["work"])
                && fixture["items"].as_array().is_some_and(|items| {
                    !items.is_empty()
                        && items.iter().all(|item| {
                            item["name"].as_str().is_some_and(|name| !name.is_empty())
                                && item["year"]
                                    .as_u64()
                                    .is_some_and(|year| (1900..=2100).contains(&year))
                                && item["category"]
                                    .as_str()
                                    .is_some_and(|category| !category.is_empty())
                        })
                })
        }
        "feedback" => {
            valid_work(&fixture["work"])
                && fixture["items"].as_array().is_some_and(|items| {
                    !items.is_empty()
                        && items.iter().all(|item| {
                            item["rating"]
                                .as_u64()
                                .is_some_and(|rating| (1..=5).contains(&rating))
                                && item["text"].as_str().is_some_and(|text| !text.is_empty())
                                && item["date"].as_str().is_some_and(|date| {
                                    date.len() == 10
                                        && date.as_bytes()[4] == b'-'
                                        && date.as_bytes()[7] == b'-'
                                        && date
                                            .chars()
                                            .enumerate()
                                            .all(|(i, ch)| i == 4 || i == 7 || ch.is_ascii_digit())
                                })
                        })
                })
        }
        _ => false,
    }
}

fn fixture_url(value: &Value) -> bool {
    value
        .as_str()
        .is_some_and(|url| url.starts_with(ORIGIN) && !url[ORIGIN.len()..].is_empty())
}

#[test]
fn bundle_is_visibly_synthetic_and_valid_cases_use_fixture_origin() {
    let bundle: Value = serde_json::from_str(BUNDLE).expect("fixture bundle is JSON");
    assert!(bundle["label"].as_str().unwrap().starts_with("SYNTHETIC "));

    for kind in ["series", "author", "awards", "feedback"] {
        let fixture = &bundle[kind]["valid"];
        assert!(
            fixture_is_well_formed(kind, fixture),
            "valid {kind} fixture"
        );
        let work = match kind {
            "series" | "author" => &fixture["works"][0],
            _ => &fixture["work"],
        };
        let url = work["canonicalUrl"].as_str().unwrap();
        assert!(url.starts_with(ORIGIN));
        assert!(cover_key_for(url).starts_with("url:"));
    }
}

#[test]
fn each_malformed_negative_fails_its_fixture_shape_check() {
    let bundle: Value = serde_json::from_str(BUNDLE).expect("fixture bundle is JSON");
    for kind in ["series", "author", "awards", "feedback"] {
        assert!(
            !fixture_is_well_formed(kind, &bundle[kind]["malformed"]),
            "malformed {kind} fixture must fail fixture schema checks"
        );
    }
}

#[test]
fn series_work_key_is_stable_for_the_canonical_fixture_url() {
    let bundle: Value = serde_json::from_str(BUNDLE).expect("fixture bundle is JSON");
    let url = bundle["series"]["valid"]["works"][0]["canonicalUrl"]
        .as_str()
        .unwrap();
    assert_eq!(url, "https://fixture.invalid/work/part-one");
    let key = cover_key_for(url);
    for reference in [
        &bundle["author"]["valid"]["works"][0],
        &bundle["awards"]["valid"]["work"],
        &bundle["feedback"]["valid"]["work"],
    ] {
        assert_eq!(reference["canonicalUrl"], url);
        assert_eq!(
            cover_key_for(reference["canonicalUrl"].as_str().unwrap()),
            key
        );
    }
    assert_eq!(key.len(), 68);
}
