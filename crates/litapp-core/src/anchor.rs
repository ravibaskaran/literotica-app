//! Stable reading positions.
//!
//! An anchor is `(revision, ordinal, hash of normalised paragraph text,
//! UTF-16 offset, first 48 characters)`. Offsets are UTF-16 code units because
//! that is what Compose text layout uses. Resolution is explicit so the reader
//! can say "resumed near your bookmark" instead of pretending precision.

use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};

use crate::cover::hex;

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Anchor {
    #[serde(rename = "revisionId")]
    pub revision_id: i64,
    pub ordinal: i64,
    #[serde(rename = "textHash")]
    pub text_hash: String,
    #[serde(rename = "utf16Offset")]
    pub utf16_offset: i64,
    pub lead: String,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum Resolution {
    Exact,
    Moved,
    Clamped,
    NotFound,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct Located {
    pub ordinal: i64,
    pub offset: i64,
    pub resolution: Resolution,
    #[serde(rename = "blockLength")]
    pub block_length: i64,
}

/// Trims and collapses internal whitespace runs to one space.
pub fn normalize(text: &str) -> String {
    let mut out = String::with_capacity(text.len());
    let mut pending_space = false;
    for ch in text.chars() {
        if ch.is_whitespace() {
            pending_space = !out.is_empty();
            continue;
        }
        if pending_space {
            out.push(' ');
            pending_space = false;
        }
        out.push(ch);
    }
    out
}

pub fn text_hash(text: &str) -> String {
    let mut hasher = Sha256::new();
    hasher.update(normalize(text).as_bytes());
    hex(&hasher.finalize())[..16].to_string()
}

pub fn lead(text: &str) -> String {
    text.chars().take(48).collect()
}

pub fn utf16_len(text: &str) -> i64 {
    text.encode_utf16().count() as i64
}

pub fn anchor_for(revision_id: i64, ordinal: i64, text: &str, utf16_offset: i64) -> Anchor {
    Anchor {
        revision_id,
        ordinal,
        text_hash: text_hash(text),
        utf16_offset,
        lead: lead(text),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn normalize_collapses_whitespace_and_trims() {
        assert_eq!(normalize("  a \n\t b  "), "a b");
        assert_eq!(normalize(""), "");
    }

    #[test]
    fn hash_ignores_layout_whitespace() {
        assert_eq!(text_hash("one two"), text_hash("  one \n two  "));
        assert_ne!(text_hash("one two"), text_hash("one three"));
    }

    #[test]
    fn offsets_are_utf16_code_units() {
        // A grinning face is one scalar value but two UTF-16 code units.
        assert_eq!(utf16_len("a\u{1F600}b"), 4);
    }

    #[test]
    fn lead_takes_48_characters_not_bytes() {
        let text = "\u{00e9}".repeat(60);
        assert_eq!(lead(&text).chars().count(), 48);
    }
}
