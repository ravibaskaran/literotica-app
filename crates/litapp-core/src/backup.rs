//! Versioned local backup envelope.
//!
//! Version 1 carries metadata only; version 2 adds bounded downloaded works
//! (`downloadedWorks`) when this device holds explicit export eligibility for
//! the revision. Account data and anchor excerpts are never representable.

use serde::de::{IgnoredAny, SeqAccess, Visitor};
use serde::{Deserialize, Serialize};
use std::collections::HashSet;
use std::fmt;
use std::io::{self, Write};

pub const BACKUP_FORMAT: &str = "litapp-local-metadata";
pub const BACKUP_VERSION_V1: u32 = 1;
pub const BACKUP_VERSION: u32 = 2;
pub const MAX_BACKUP_BYTES: usize = 16 * 1024 * 1024;

pub(crate) const MAX_HISTORY: usize = 10_000;
pub(crate) const MAX_POSITIONS: usize = 10_000;
pub(crate) const MAX_BOOKMARKS: usize = 10_000;
pub(crate) const MAX_SAVED: usize = 10_000;
pub(crate) const MAX_LISTS: usize = 256;
pub(crate) const MAX_LIST_ITEMS: usize = 10_000;
pub(crate) const MAX_DOWNLOADED_WORKS: usize = 512;
pub(crate) const MAX_WORK_CHAPTERS: usize = 2_000;
pub(crate) const MAX_WORK_BLOCKS: usize = 50_000;
pub(crate) const MAX_WORK_ID_BYTES: usize = 512;
pub(crate) const MAX_NAME_BYTES: usize = 256;
pub(crate) const MAX_NOTE_BYTES: usize = 16 * 1024;
pub(crate) const MAX_BLOCK_TEXT_BYTES: usize = 64 * 1024;
pub(crate) const MAX_TEXT_HASH_BYTES: usize = 16;

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct LocalMetadataBackup {
    pub format: String,
    pub version: u32,
    #[serde(rename = "exportedAtMillis")]
    pub exported_at_millis: i64,
    #[serde(deserialize_with = "deserialize_history")]
    pub history: Vec<HistoryEntry>,
    #[serde(deserialize_with = "deserialize_positions")]
    pub positions: Vec<PositionEntry>,
    #[serde(deserialize_with = "deserialize_bookmarks")]
    pub bookmarks: Vec<BookmarkEntry>,
    #[serde(deserialize_with = "deserialize_saved")]
    pub saved: Vec<SavedEntry>,
    #[serde(deserialize_with = "deserialize_lists")]
    pub lists: Vec<LocalList>,
    #[serde(
        default,
        rename = "downloadedWorks",
        deserialize_with = "deserialize_downloaded_works"
    )]
    pub downloaded_works: Vec<DownloadedWorkBackup>,
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct DownloadedWorkBackup {
    #[serde(rename = "workId")]
    pub work_id: String,
    #[serde(rename = "coverKey")]
    pub cover_key: String,
    pub title: String,
    pub author: String,
    pub category: String,
    #[serde(rename = "contentType")]
    pub content_type: String,
    #[serde(rename = "sourceId")]
    pub source_id: Option<String>,
    #[serde(rename = "wordCount")]
    pub word_count: i64,
    #[serde(rename = "revisionOrdinal")]
    pub revision_ordinal: i64,
    #[serde(rename = "createdAtSeconds")]
    pub created_at_seconds: i64,
    #[serde(deserialize_with = "deserialize_work_chapters")]
    pub chapters: Vec<DownloadedChapterBackup>,
    #[serde(deserialize_with = "deserialize_work_blocks")]
    pub blocks: Vec<DownloadedBlockBackup>,
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct DownloadedChapterBackup {
    pub index: i64,
    pub title: String,
    #[serde(rename = "firstOrdinal")]
    pub first_ordinal: i64,
    #[serde(rename = "blockCount")]
    pub block_count: i64,
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct DownloadedBlockBackup {
    pub ordinal: i64,
    #[serde(rename = "chapterIndex")]
    pub chapter_index: i64,
    pub text: String,
    #[serde(rename = "textHash")]
    pub text_hash: String,
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct HistoryEntry {
    #[serde(rename = "workId")]
    pub work_id: String,
    #[serde(rename = "lastAccessSeconds")]
    pub last_access_seconds: i64,
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct PositionEntry {
    #[serde(rename = "workId")]
    pub work_id: String,
    pub ordinal: i64,
    #[serde(rename = "textHash")]
    pub text_hash: String,
    #[serde(rename = "utf16Offset")]
    pub utf16_offset: i64,
    #[serde(rename = "updatedAtSeconds")]
    pub updated_at_seconds: i64,
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct BookmarkEntry {
    #[serde(rename = "workId")]
    pub work_id: String,
    pub ordinal: i64,
    #[serde(rename = "textHash")]
    pub text_hash: String,
    #[serde(rename = "utf16Offset")]
    pub utf16_offset: i64,
    #[serde(rename = "createdAtSeconds")]
    pub created_at_seconds: i64,
    pub note: Option<String>,
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct SavedEntry {
    #[serde(rename = "workId")]
    pub work_id: String,
    #[serde(rename = "savedAtSeconds")]
    pub saved_at_seconds: i64,
}

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct LocalList {
    pub name: String,
    pub position: i64,
    #[serde(rename = "createdAtSeconds")]
    pub created_at_seconds: i64,
    #[serde(deserialize_with = "deserialize_list_items")]
    pub items: Vec<LocalListItem>,
}

struct BoundedVec<T, const LIMIT: usize>(Vec<T>);

impl<'de, T, const LIMIT: usize> Deserialize<'de> for BoundedVec<T, LIMIT>
where
    T: Deserialize<'de>,
{
    fn deserialize<D>(deserializer: D) -> Result<Self, D::Error>
    where
        D: serde::Deserializer<'de>,
    {
        struct BoundedVisitor<T, const LIMIT: usize>(std::marker::PhantomData<T>);

        impl<'de, T, const LIMIT: usize> Visitor<'de> for BoundedVisitor<T, LIMIT>
        where
            T: Deserialize<'de>,
        {
            type Value = BoundedVec<T, LIMIT>;

            fn expecting(&self, formatter: &mut fmt::Formatter<'_>) -> fmt::Result {
                write!(formatter, "an array with at most {LIMIT} entries")
            }

            fn visit_seq<A>(self, mut seq: A) -> Result<Self::Value, A::Error>
            where
                A: SeqAccess<'de>,
            {
                let mut values = Vec::with_capacity(seq.size_hint().unwrap_or(0).min(LIMIT));
                loop {
                    if values.len() == LIMIT {
                        if seq.next_element::<IgnoredAny>()?.is_some() {
                            return Err(serde::de::Error::custom("array exceeds entry limit"));
                        }
                        break;
                    }
                    match seq.next_element()? {
                        Some(value) => values.push(value),
                        None => break,
                    }
                }
                Ok(BoundedVec(values))
            }
        }

        deserializer.deserialize_seq(BoundedVisitor::<T, LIMIT>(std::marker::PhantomData))
    }
}

macro_rules! bounded_field_deserializer {
    ($name:ident, $item:ty, $limit:expr) => {
        fn $name<'de, D>(deserializer: D) -> Result<Vec<$item>, D::Error>
        where
            D: serde::Deserializer<'de>,
        {
            BoundedVec::<$item, $limit>::deserialize(deserializer).map(|items| items.0)
        }
    };
}

bounded_field_deserializer!(deserialize_history, HistoryEntry, MAX_HISTORY);
bounded_field_deserializer!(deserialize_positions, PositionEntry, MAX_POSITIONS);
bounded_field_deserializer!(deserialize_bookmarks, BookmarkEntry, MAX_BOOKMARKS);
bounded_field_deserializer!(deserialize_saved, SavedEntry, MAX_SAVED);
bounded_field_deserializer!(deserialize_lists, LocalList, MAX_LISTS);
bounded_field_deserializer!(deserialize_list_items, LocalListItem, MAX_LIST_ITEMS);
bounded_field_deserializer!(
    deserialize_downloaded_works,
    DownloadedWorkBackup,
    MAX_DOWNLOADED_WORKS
);
bounded_field_deserializer!(
    deserialize_work_chapters,
    DownloadedChapterBackup,
    MAX_WORK_CHAPTERS
);
bounded_field_deserializer!(
    deserialize_work_blocks,
    DownloadedBlockBackup,
    MAX_WORK_BLOCKS
);

#[derive(Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(deny_unknown_fields)]
pub struct LocalListItem {
    #[serde(rename = "workId")]
    pub work_id: String,
    pub position: i64,
    #[serde(rename = "addedAtSeconds")]
    pub added_at_seconds: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct BackupPreview {
    pub version: u32,
    #[serde(rename = "historyCount")]
    pub history_count: usize,
    #[serde(rename = "positionCount")]
    pub position_count: usize,
    #[serde(rename = "bookmarkCount")]
    pub bookmark_count: usize,
    #[serde(rename = "savedCount")]
    pub saved_count: usize,
    #[serde(rename = "listCount")]
    pub list_count: usize,
    #[serde(rename = "listItemCount")]
    pub list_item_count: usize,
    #[serde(rename = "downloadedWorkCount")]
    pub downloaded_work_count: usize,
    #[serde(rename = "storyTextIncluded")]
    pub story_text_included: bool,
    #[serde(rename = "accountDataIncluded")]
    pub account_data_included: bool,
    #[serde(rename = "anchorExcerptIncluded")]
    pub anchor_excerpt_included: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct BackupExport {
    #[serde(rename = "backupJson")]
    pub backup_json: String,
    pub preview: BackupPreview,
    #[serde(rename = "excludedDownloadedWorks")]
    pub excluded_downloaded_works: usize,
    #[serde(rename = "excludedDownloadedWorksByPermission")]
    pub excluded_downloaded_works_by_permission: usize,
    #[serde(rename = "excludedDownloadedWorksByCount")]
    pub excluded_downloaded_works_by_count: usize,
    #[serde(rename = "excludedDownloadedWorksByValidation")]
    pub excluded_downloaded_works_by_validation: usize,
    #[serde(rename = "excludedDownloadedWorksBySize")]
    pub excluded_downloaded_works_by_size: usize,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct RestorePreview {
    pub preview: BackupPreview,
    #[serde(rename = "availableWorks")]
    pub available_works: usize,
    #[serde(rename = "unavailableWorks")]
    pub unavailable_works: usize,
    #[serde(rename = "skippedHistoryCount")]
    pub skipped_history_count: usize,
    #[serde(rename = "skippedPositionCount")]
    pub skipped_position_count: usize,
    #[serde(rename = "skippedBookmarkCount")]
    pub skipped_bookmark_count: usize,
    #[serde(rename = "skippedSavedCount")]
    pub skipped_saved_count: usize,
    #[serde(rename = "skippedListItemCount")]
    pub skipped_list_item_count: usize,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct RestoreSummary {
    pub version: u32,
    #[serde(rename = "restoredHistoryCount")]
    pub restored_history_count: usize,
    #[serde(rename = "restoredPositionCount")]
    pub restored_position_count: usize,
    #[serde(rename = "restoredBookmarkCount")]
    pub restored_bookmark_count: usize,
    #[serde(rename = "restoredSavedCount")]
    pub restored_saved_count: usize,
    #[serde(rename = "restoredListCount")]
    pub restored_list_count: usize,
    #[serde(rename = "restoredListItemCount")]
    pub restored_list_item_count: usize,
    #[serde(rename = "restoredDownloadedWorkCount")]
    pub restored_downloaded_work_count: usize,
    #[serde(rename = "keptLocalDownloadedWorkCount")]
    pub kept_local_downloaded_work_count: usize,
    #[serde(rename = "unavailableWorks")]
    pub unavailable_works: usize,
    #[serde(rename = "skippedHistoryCount")]
    pub skipped_history_count: usize,
    #[serde(rename = "skippedPositionCount")]
    pub skipped_position_count: usize,
    #[serde(rename = "skippedBookmarkCount")]
    pub skipped_bookmark_count: usize,
    #[serde(rename = "skippedSavedCount")]
    pub skipped_saved_count: usize,
    #[serde(rename = "skippedListItemCount")]
    pub skipped_list_item_count: usize,
    #[serde(rename = "storyTextIncluded")]
    pub story_text_included: bool,
    #[serde(rename = "accountDataIncluded")]
    pub account_data_included: bool,
    #[serde(rename = "anchorExcerptIncluded")]
    pub anchor_excerpt_included: bool,
}

pub(crate) fn preview_for(backup: &LocalMetadataBackup) -> BackupPreview {
    BackupPreview {
        version: backup.version,
        history_count: backup.history.len(),
        position_count: backup.positions.len(),
        bookmark_count: backup.bookmarks.len(),
        saved_count: backup.saved.len(),
        list_count: backup.lists.len(),
        list_item_count: backup.lists.iter().map(|list| list.items.len()).sum(),
        downloaded_work_count: backup.downloaded_works.len(),
        story_text_included: !backup.downloaded_works.is_empty(),
        account_data_included: false,
        anchor_excerpt_included: false,
    }
}

/// Parse and validate an envelope after enforcing its byte limit, before JSON
/// parsing allocates nested records. Returns only a count preview.
pub fn validate_and_preview(bytes: &[u8]) -> Result<(LocalMetadataBackup, BackupPreview), String> {
    if bytes.len() > MAX_BACKUP_BYTES {
        return Err("backup exceeds maximum size".into());
    }
    let backup: LocalMetadataBackup =
        serde_json::from_slice(bytes).map_err(|_| "invalid backup format".to_string())?;
    validate_metadata(&backup)?;
    let preview = preview_for(&backup);
    Ok((backup, preview))
}

/// Serialize the allowlisted schema and enforce the same size ceiling used by
/// validation. This does not write a file or touch the store.
pub fn encode(backup: &LocalMetadataBackup) -> Result<Vec<u8>, String> {
    validate_metadata(backup)?;
    let mut writer = BoundedWriter::default();
    serde_json::to_writer(&mut writer, backup).map_err(|error| {
        if error.io_error_kind() == Some(io::ErrorKind::InvalidData) {
            "backup exceeds maximum size".to_string()
        } else {
            "could not encode backup".to_string()
        }
    })?;
    Ok(writer.bytes)
}

#[derive(Default)]
struct BoundedWriter {
    bytes: Vec<u8>,
}

impl Write for BoundedWriter {
    fn write(&mut self, bytes: &[u8]) -> io::Result<usize> {
        let remaining = MAX_BACKUP_BYTES.saturating_sub(self.bytes.len());
        if bytes.len() > remaining {
            return Err(io::Error::new(
                io::ErrorKind::InvalidData,
                "backup exceeds maximum size",
            ));
        }
        self.bytes.extend_from_slice(bytes);
        Ok(bytes.len())
    }

    fn flush(&mut self) -> io::Result<()> {
        Ok(())
    }
}

pub(crate) fn validate_metadata(backup: &LocalMetadataBackup) -> Result<(), String> {
    if backup.format != BACKUP_FORMAT
        || (backup.version != BACKUP_VERSION_V1 && backup.version != BACKUP_VERSION)
    {
        return Err("unsupported backup format or version".into());
    }
    if backup.version == BACKUP_VERSION_V1 && !backup.downloaded_works.is_empty() {
        return Err("v1 backup cannot carry story text".into());
    }
    nonnegative(backup.exported_at_millis, "export timestamp")?;
    bounded_len(&backup.history, MAX_HISTORY, "history")?;
    bounded_len(&backup.positions, MAX_POSITIONS, "positions")?;
    bounded_len(&backup.bookmarks, MAX_BOOKMARKS, "bookmarks")?;
    bounded_len(&backup.saved, MAX_SAVED, "saved items")?;
    bounded_len(&backup.lists, MAX_LISTS, "lists")?;
    bounded_len(
        &backup.downloaded_works,
        MAX_DOWNLOADED_WORKS,
        "downloaded works",
    )?;

    let mut unique = HashSet::with_capacity(backup.history.len());
    for entry in &backup.history {
        work_id(&entry.work_id)?;
        if !unique.insert(entry.work_id.as_str()) {
            return Err("duplicate history work identity".into());
        }
        nonnegative(entry.last_access_seconds, "history timestamp")?;
    }
    unique.clear();
    for entry in &backup.positions {
        validate_anchor(
            &entry.work_id,
            entry.ordinal,
            &entry.text_hash,
            entry.utf16_offset,
        )?;
        if !unique.insert(entry.work_id.as_str()) {
            return Err("duplicate position work identity".into());
        }
        nonnegative(entry.updated_at_seconds, "position timestamp")?;
    }
    unique.clear();
    for entry in &backup.bookmarks {
        validate_anchor(
            &entry.work_id,
            entry.ordinal,
            &entry.text_hash,
            entry.utf16_offset,
        )?;
        nonnegative(entry.created_at_seconds, "bookmark timestamp")?;
        if let Some(note) = &entry.note {
            bounded_string(note, MAX_NOTE_BYTES, "note")?;
        }
    }
    unique.clear();
    for entry in &backup.saved {
        work_id(&entry.work_id)?;
        if !unique.insert(entry.work_id.as_str()) {
            return Err("duplicate saved work identity".into());
        }
        nonnegative(entry.saved_at_seconds, "saved timestamp")?;
    }
    let mut total_items = 0usize;
    for list in &backup.lists {
        bounded_string(&list.name, MAX_NAME_BYTES, "list name")?;
        nonnegative(list.position, "list position")?;
        nonnegative(list.created_at_seconds, "list timestamp")?;
        bounded_len(&list.items, MAX_LIST_ITEMS, "list items")?;
        total_items = total_items
            .checked_add(list.items.len())
            .ok_or_else(|| "too many list items".to_string())?;
        if total_items > MAX_LIST_ITEMS {
            return Err("too many list items".into());
        }
        unique.clear();
        for item in &list.items {
            work_id(&item.work_id)?;
            if !unique.insert(item.work_id.as_str()) {
                return Err("duplicate work identity in list".into());
            }
            nonnegative(item.position, "list item position")?;
            nonnegative(item.added_at_seconds, "list item timestamp")?;
        }
    }
    unique.clear();
    let mut cover_keys = HashSet::with_capacity(backup.downloaded_works.len());
    for work in &backup.downloaded_works {
        work_id(&work.work_id)?;
        if !unique.insert(work.work_id.as_str()) {
            return Err("duplicate downloaded work identity".into());
        }
        if !cover_keys.insert(work.cover_key.as_str()) {
            return Err("duplicate downloaded cover key".into());
        }
        validate_downloaded_work(work)?;
    }
    Ok(())
}

pub(crate) fn validate_downloaded_work(work: &DownloadedWorkBackup) -> Result<(), String> {
    downloaded_work_id(&work.work_id)?;
    downloaded_work_id(&work.cover_key)?;
    bounded_nonblank(&work.title, MAX_WORK_ID_BYTES, "work title")?;
    bounded_nonblank(&work.author, MAX_WORK_ID_BYTES, "work author")?;
    bounded_nonblank(&work.category, MAX_NAME_BYTES, "work category")?;
    bounded_nonblank(&work.content_type, MAX_NAME_BYTES, "work content type")?;
    if let Some(source_id) = &work.source_id {
        bounded_string(source_id, MAX_WORK_ID_BYTES, "work source id")?;
    }
    nonnegative(work.word_count, "work word count")?;
    if work.revision_ordinal < 1 {
        return Err("invalid revision ordinal".into());
    }
    nonnegative(work.created_at_seconds, "work timestamp")?;
    bounded_len(&work.chapters, MAX_WORK_CHAPTERS, "work chapters")?;
    bounded_len(&work.blocks, MAX_WORK_BLOCKS, "work blocks")?;
    if work.blocks.is_empty() {
        return Err("downloaded work must contain blocks".into());
    }
    if work.chapters.is_empty() {
        return Err("downloaded work must contain chapters".into());
    }
    let mut chapter_ranges: std::collections::HashMap<i64, (i64, i64)> = Default::default();
    for (position, chapter) in work.chapters.iter().enumerate() {
        nonnegative(chapter.index, "chapter index")?;
        if chapter.index != position as i64 {
            return Err("chapter indexes must be contiguous from zero".into());
        }
        bounded_nonblank(&chapter.title, MAX_WORK_ID_BYTES, "chapter title")?;
        nonnegative(chapter.first_ordinal, "chapter first ordinal")?;
        nonnegative(chapter.block_count, "chapter block count")?;
        if chapter.block_count == 0 {
            return Err("downloaded work chapter must contain blocks".into());
        }
        chapter_ranges.insert(chapter.index, (chapter.first_ordinal, chapter.block_count));
    }
    let mut actual_blocks: std::collections::HashMap<i64, (i64, i64)> = Default::default();
    for (position, block) in work.blocks.iter().enumerate() {
        nonnegative(block.ordinal, "block ordinal")?;
        if block.ordinal != position as i64 {
            return Err("block ordinals must be contiguous from zero".into());
        }
        nonnegative(block.chapter_index, "block chapter index")?;
        let (chapter_first, chapter_blocks) = chapter_ranges
            .get(&block.chapter_index)
            .copied()
            .ok_or_else(|| "block references an unknown chapter".to_string())?;
        if block.ordinal < chapter_first || block.ordinal - chapter_first >= chapter_blocks {
            return Err("block ordinal does not belong to its chapter".into());
        }
        bounded_string(&block.text, MAX_BLOCK_TEXT_BYTES, "block text")?;
        if block.text.trim().is_empty() {
            return Err("downloaded work contains blank story text".into());
        }
        validate_hash(&block.text_hash)?;
        if crate::anchor::text_hash(&block.text) != block.text_hash {
            return Err("block text hash does not match its text".into());
        }
        let entry = actual_blocks
            .entry(block.chapter_index)
            .or_insert((block.ordinal, 0));
        entry.1 += 1;
    }
    for chapter in &work.chapters {
        let (first_ordinal, block_count) = actual_blocks
            .get(&chapter.index)
            .copied()
            .unwrap_or((chapter.first_ordinal, 0));
        if chapter.block_count != block_count {
            return Err("chapter block count does not match its blocks".into());
        }
        if block_count > 0 && chapter.first_ordinal != first_ordinal {
            return Err("chapter first ordinal does not match its blocks".into());
        }
    }
    Ok(())
}

pub(crate) fn validate_anchor(
    work: &str,
    ordinal: i64,
    hash: &str,
    offset: i64,
) -> Result<(), String> {
    work_id(work)?;
    if ordinal < 0 || offset < 0 {
        return Err("invalid anchor coordinates".into());
    }
    validate_hash(hash)
}

fn validate_hash(hash: &str) -> Result<(), String> {
    if hash.len() != 16
        || !hash
            .bytes()
            .all(|b| b.is_ascii_hexdigit() && !b.is_ascii_uppercase())
    {
        return Err("invalid anchor hash".into());
    }
    Ok(())
}

fn work_id(value: &str) -> Result<(), String> {
    bounded_string(value, MAX_WORK_ID_BYTES, "work identity")?;
    if value.trim().is_empty() {
        return Err("empty work identity".into());
    }
    Ok(())
}

fn downloaded_work_id(value: &str) -> Result<(), String> {
    work_id(value)?;
    // Downloaded works are live-site copies; bundled `work:` identities stay
    // out of backup restore so restore cannot masquerade as a bundled work.
    let valid = value.strip_prefix("lit:").is_some_and(|slug| {
        let bytes = slug.as_bytes();
        !bytes.is_empty()
            && bytes.len() <= 200
            && bytes[0].is_ascii_alphanumeric()
            && bytes
                .iter()
                .all(|b| b.is_ascii_alphanumeric() || *b == b'_' || *b == b'-')
    }) || value.strip_prefix("url:").is_some_and(|hash| {
        hash.len() == 64
            && hash
                .bytes()
                .all(|byte| byte.is_ascii_digit() || (b'a'..=b'f').contains(&byte))
    });
    if !valid {
        return Err("invalid downloaded work identity".into());
    }
    Ok(())
}

fn bounded_string(value: &str, max: usize, name: &str) -> Result<(), String> {
    if value.len() > max {
        return Err(format!("{name} exceeds maximum size"));
    }
    Ok(())
}

fn bounded_nonblank(value: &str, max: usize, name: &str) -> Result<(), String> {
    bounded_string(value, max, name)?;
    if value.trim().is_empty() {
        return Err(format!("{name} is blank"));
    }
    Ok(())
}

fn bounded_len<T>(values: &[T], max: usize, name: &str) -> Result<(), String> {
    if values.len() > max {
        return Err(format!("too many {name}"));
    }
    Ok(())
}

fn nonnegative(value: i64, name: &str) -> Result<(), String> {
    if value < 0 {
        return Err(format!("invalid {name}"));
    }
    Ok(())
}
