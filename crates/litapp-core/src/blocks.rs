//! Deterministic block splitting.
//!
//! A pathological paragraph is split at sentence boundaries, and a single
//! sentence longer than the limit is split at character boundaries. The split
//! is computed once per revision and persisted, so ordinals never depend on
//! layout, font scale or width.

pub const MAX_BLOCK_CHARS: usize = 1200;

pub fn split_long_paragraph(text: &str) -> Vec<String> {
    let trimmed = text.trim();
    if trimmed.is_empty() {
        return Vec::new();
    }
    if trimmed.chars().count() <= MAX_BLOCK_CHARS {
        return vec![trimmed.to_string()];
    }

    let mut out: Vec<String> = Vec::new();
    let mut current = String::new();
    for sentence in split_sentences(trimmed) {
        if !current.is_empty()
            && current.chars().count() + sentence.chars().count() + 1 > MAX_BLOCK_CHARS
        {
            out.push(std::mem::take(&mut current));
        }
        if current.is_empty() {
            current = sentence;
        } else {
            current.push(' ');
            current.push_str(&sentence);
        }
    }
    if !current.is_empty() {
        out.push(current);
    }

    out.into_iter()
        .flat_map(|piece| chunk_by_chars(&piece, MAX_BLOCK_CHARS))
        .collect()
}

fn split_sentences(text: &str) -> Vec<String> {
    let mut out = Vec::new();
    let mut current = String::new();
    for ch in text.chars() {
        current.push(ch);
        if matches!(ch, '.' | '!' | '?' | '\u{2026}') {
            out.push(std::mem::take(&mut current));
        }
    }
    if !current.trim().is_empty() {
        out.push(current);
    }
    out.into_iter()
        .map(|s| s.trim().to_string())
        .filter(|s| !s.is_empty())
        .collect()
}

fn chunk_by_chars(text: &str, max_chars: usize) -> Vec<String> {
    if text.chars().count() <= max_chars {
        return vec![text.to_string()];
    }
    text.chars()
        .collect::<Vec<char>>()
        .chunks(max_chars)
        .map(|chunk| chunk.iter().collect::<String>())
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn short_paragraph_is_one_block() {
        assert_eq!(split_long_paragraph(" Hello there. "), vec!["Hello there."]);
    }

    #[test]
    fn empty_paragraph_produces_nothing() {
        assert!(split_long_paragraph("   \n ").is_empty());
    }

    #[test]
    fn long_paragraph_splits_at_sentence_boundaries() {
        let sentence = "The lamp turned once and the harbour answered.";
        let text = vec![sentence; 60].join(" ");
        let blocks = split_long_paragraph(&text);
        assert!(blocks.len() > 1);
        for block in &blocks {
            assert!(block.chars().count() <= MAX_BLOCK_CHARS);
            assert!(block.ends_with('.'));
        }
    }

    #[test]
    fn splitting_is_deterministic_and_preserves_every_character() {
        let text = "Word. ".repeat(900);
        let a = split_long_paragraph(&text);
        let b = split_long_paragraph(&text);
        assert_eq!(a, b);
        let joined: String = a.join(" ");
        assert_eq!(
            joined.split_whitespace().count(),
            text.split_whitespace().count()
        );
    }

    #[test]
    fn a_single_huge_sentence_is_chunked_by_characters() {
        let text = "x".repeat(MAX_BLOCK_CHARS * 2 + 5);
        let blocks = split_long_paragraph(&text);
        assert_eq!(blocks.len(), 3);
        assert!(blocks.iter().all(|b| b.chars().count() <= MAX_BLOCK_CHARS));
    }
}
