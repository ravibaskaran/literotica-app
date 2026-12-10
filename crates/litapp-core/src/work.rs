//! Fixture-only adapter for a single multipart work response.
//!
//! This deliberately accepts only the reserved `fixture.invalid` origin. It
//! is not a live-site parser; live compatibility requires separate evidence.

use serde::Serialize;

use crate::anchor::text_hash;
use crate::blocks::split_long_paragraph;
use crate::cover::cover_key_for;
use crate::transport::{CoreError, ResponseRecord};

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct WorkFixture {
    pub identity: String,
    pub cover_key: String,
    pub canonical_url: String,
    pub title: String,
    pub blocks: Vec<WorkBlock>,
    pub next: Option<String>,
}

#[derive(Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct WorkBlock {
    pub ordinal: usize,
    pub paragraph_index: usize,
    pub text: String,
    pub text_hash: String,
}

/// Parse a synthetic response and derive work identity only from its final URL.
pub fn parse_work_fixture(record: &ResponseRecord) -> Result<WorkFixture, CoreError> {
    if !is_safe_fixture_url(&record.final_url) {
        return Err(CoreError::UnsupportedMarkup);
    }

    let part = record.fixture_part()?;
    let next = match part.next {
        Some(next) if is_safe_relative_next(&next) => Some(next),
        Some(_) => return Err(CoreError::UnsupportedMarkup),
        None => None,
    };
    let canonical_url = record.final_url.clone();
    let identity = cover_key_for(&canonical_url);
    let cover_key = cover_key_for(&identity);
    let mut blocks = Vec::new();

    for (paragraph_index, paragraph) in part.paragraphs.iter().enumerate() {
        let paragraph_hash = text_hash(paragraph);
        for text in split_long_paragraph(paragraph) {
            blocks.push(WorkBlock {
                ordinal: blocks.len(),
                paragraph_index,
                text,
                text_hash: paragraph_hash.clone(),
            });
        }
    }

    if blocks.is_empty() {
        return Err(CoreError::UnsupportedMarkup);
    }

    Ok(WorkFixture {
        identity,
        cover_key,
        canonical_url,
        title: part.title,
        blocks,
        next,
    })
}

/// Accept only a narrow, unambiguous HTTPS URL on the reserved fixture host.
/// This is an input boundary, not a general-purpose URL parser.
fn is_safe_fixture_url(url: &str) -> bool {
    let Some(rest) = url.strip_prefix("https://fixture.invalid/") else {
        return false;
    };
    !rest.is_empty()
        && !url
            .bytes()
            .any(|byte| byte.is_ascii_control() || byte.is_ascii_whitespace())
        && !url.contains(['\\', '#', '?', '@', '%'])
        && !rest
            .split(['/', '?'])
            .any(|segment| segment == "." || segment == "..")
}

fn is_safe_relative_next(next: &str) -> bool {
    !next.is_empty()
        && !next
            .bytes()
            .any(|byte| byte.is_ascii_control() || byte.is_ascii_whitespace())
        && !next.starts_with('/')
        && !next.starts_with('\\')
        && !next.contains(['\\', '#', '?', '@', ':', '%'])
        && !next.contains("://")
        && !next
            .split(['/', '?'])
            .any(|segment| segment == "." || segment == "..")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn rejects_non_https_wrong_host_and_unsafe_final_urls() {
        for url in [
            "http://fixture.invalid/work/1",
            "https://example.invalid/work/1",
            "https://fixture.invalid.evil/work/1",
            "https://user@fixture.invalid/work/1",
            "https://fixture.invalid/work/../private",
            "https://fixture.invalid/work/%2e%2e/private",
            "https://fixture.invalid\\evil/work",
        ] {
            assert!(!is_safe_fixture_url(url), "unexpectedly accepted {url}");
        }
    }

    #[test]
    fn rejects_unsafe_relative_next_links() {
        for next in [
            "../part-two",
            "/part-two",
            "https://fixture.invalid/part-two",
            "part#two",
            "part?query=two",
            "javascript:alert(1)",
            "%2e%2e/part-two",
        ] {
            assert!(!is_safe_relative_next(next), "unexpectedly accepted {next}");
        }
        assert!(is_safe_relative_next("part-two"));
    }

    #[test]
    fn explicit_ports_and_query_urls_are_rejected() {
        assert!(!is_safe_fixture_url("https://fixture.invalid:443/work/1"));
        assert!(!is_safe_fixture_url("https://fixture.invalid:8443/work/1"));
        assert!(!is_safe_fixture_url(
            "https://fixture.invalid/work/1?part=2"
        ));
    }
}
