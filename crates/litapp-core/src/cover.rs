//! Deterministic cover identity.
//!
//! The recipe is versioned: `SHA-256("litapp-cover-v1\n" + key)`, then
//! palette = byte 0 mod 6, motif = byte 1 mod 3, phase = byte 2.

use serde::Serialize;
use sha2::{Digest, Sha256};

pub const COVER_VERSION: &str = "litapp-cover-v1";

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize)]
pub struct CoverParams {
    pub palette: u8,
    pub motif: u8,
    pub phase: u8,
}

/// Assigns a stable cover key from a source identity.
///
/// Seeded works keep their `work:N` keys. Site identifiers become `lit:<id>`.
/// A canonical URL becomes `url:<sha256>` until a source id is known, and the
/// key is never rewritten once assigned: the source id lives in its own column.
pub fn cover_key_for(source_identity: &str) -> String {
    if source_identity.starts_with("work:")
        || source_identity.starts_with("lit:")
        || source_identity.starts_with("url:")
    {
        return source_identity.to_string();
    }
    if source_identity.starts_with("http://") || source_identity.starts_with("https://") {
        let mut hasher = Sha256::new();
        hasher.update(source_identity.as_bytes());
        return format!("url:{}", hex(&hasher.finalize()));
    }
    format!("lit:{source_identity}")
}

pub fn cover_params(cover_key: &str) -> CoverParams {
    let mut hasher = Sha256::new();
    hasher.update(format!("{COVER_VERSION}\n{cover_key}").as_bytes());
    let digest = hasher.finalize();
    CoverParams {
        palette: digest[0] % 6,
        motif: digest[1] % 3,
        phase: digest[2],
    }
}

pub fn hex(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{b:02x}")).collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn seed_keys_are_preserved() {
        assert_eq!(cover_key_for("work:21"), "work:21");
        assert_eq!(cover_key_for("lit:12345"), "lit:12345");
    }

    #[test]
    fn url_identities_are_hashed_and_stable() {
        let a = cover_key_for("https://www.literotica.com/s/example");
        let b = cover_key_for("https://www.literotica.com/s/example");
        assert_eq!(a, b);
        assert!(a.starts_with("url:"));
        assert_eq!(a.len(), 4 + 64);
    }

    #[test]
    fn params_are_in_range() {
        for key in [
            "work:21", "work:6", "work:60", "work:3", "work:73", "work:55",
        ] {
            let p = cover_params(key);
            assert!(p.palette < 6);
            assert!(p.motif < 3);
        }
    }
}
