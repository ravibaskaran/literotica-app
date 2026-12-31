//! Local storage: works, revisions, blocks, chapters, anchors, bookmarks and
//! search. One SQLite database with WAL and FTS5, forward-only migrations.

use std::collections::HashMap;

use rusqlite::{params, Connection, OptionalExtension, TransactionBehavior};
use serde::{Deserialize, Serialize};

use crate::anchor::{anchor_for, lead, text_hash, utf16_len, Anchor, Located, Resolution};
use crate::backup::{
    self, BackupExport, BookmarkEntry, DownloadedBlockBackup, DownloadedChapterBackup,
    DownloadedWorkBackup, HistoryEntry, LocalList, LocalListItem, LocalMetadataBackup,
    PositionEntry, RestorePreview, RestoreSummary, SavedEntry, BACKUP_FORMAT, BACKUP_VERSION,
    BACKUP_VERSION_V1, MAX_BACKUP_BYTES, MAX_BOOKMARKS, MAX_DOWNLOADED_WORKS, MAX_HISTORY,
    MAX_LISTS, MAX_LIST_ITEMS, MAX_NAME_BYTES, MAX_NOTE_BYTES, MAX_POSITIONS, MAX_SAVED,
    MAX_TEXT_HASH_BYTES, MAX_WORK_ID_BYTES,
};
use crate::blocks::split_long_paragraph;

mod annotations;
mod download;
mod reading_queue;
mod search_prefs;
pub use annotations::{
    HighlightInput, HighlightRow, ReadingJumpInput, ReadingJumpRow, ReadingNoteRow,
    ReadingSessionInput, ReadingSessionRow, MAX_READING_JUMPS_PER_WORK,
};
pub use download::{
    DownloadJob, DownloadJobInput, DownloadJobRow, DownloadSpec, DownloadStorageUsage, StagedPart,
    WorkStorageUsage,
};
pub use reading_queue::{ReadingQueueInput, ReadingQueueRow};
pub use search_prefs::{ReadingStateRow, SavedSearchRow};

pub const SCHEMA_VERSION: i64 = 10;

const EXPORT_PERMISSION_PREFIX: &str = "work_export_permission:";
const EXPORT_PERMISSION_EXPLICIT: &str = "explicit:";

type ExistingSeedWork = (i64, String, String, String, String, String, i64, i64);
type BackupWorkRevisions = (HashMap<String, Option<i64>>, usize, usize);
type SkippedEntryCounts = (usize, usize, usize, usize, usize);
type ResolvedAnchor = (i64, String, i64, String);

fn export_permission_key(work_id: &str) -> String {
    format!("{EXPORT_PERMISSION_PREFIX}{work_id}")
}

fn export_permission_explicit(revision_id: i64) -> String {
    format!("{EXPORT_PERMISSION_EXPLICIT}{revision_id}")
}

pub(crate) const MAX_ANCHOR_LEAD_CHARS: usize = 48;
pub(crate) const MAX_ANCHOR_ORDINAL: i64 = crate::backup::MAX_WORK_BLOCKS as i64;
pub(crate) const MAX_ANCHOR_OFFSET: i64 = crate::backup::MAX_BLOCK_TEXT_BYTES as i64;
const MAX_LOCAL_BACKUP_TEXT_BYTES: i64 = (MAX_BACKUP_BYTES / 8) as i64;
const MAX_SEARCH_LIMIT: i64 = 200;
const MAX_READ_BLOCKS_LIMIT: i64 = 256;
const MAX_READ_BYTE_BUDGET: i64 = 1024 * 1024;

/// Shared prelude for the two FTS queries: rejects a negative limit, strips
/// quoting and wraps the term as one FTS5 phrase. `None` means the query holds
/// no searchable text, so the caller returns no hits.
fn search_phrase(query: &str, limit: i64) -> Result<Option<(String, i64)>, String> {
    if limit < 0 {
        return Err("search limit is invalid".into());
    }
    let trimmed = query.trim().replace('"', "");
    if trimmed.is_empty() {
        return Ok(None);
    }
    Ok(Some((
        format!("\"{trimmed}\""),
        limit.min(MAX_SEARCH_LIMIT),
    )))
}

fn validate_work_id(value: &str, field: &str) -> Result<(), String> {
    if value.trim().is_empty() || value.len() > MAX_WORK_ID_BYTES {
        return Err(format!("{field} is invalid"));
    }
    Ok(())
}

fn validate_anchor_for_write(work_id: &str, anchor: &Anchor) -> Result<(), String> {
    if anchor.revision_id <= 0
        || anchor.ordinal > MAX_ANCHOR_ORDINAL
        || anchor.utf16_offset > MAX_ANCHOR_OFFSET
    {
        return Err("anchor coordinates are invalid".into());
    }
    backup::validate_anchor(
        work_id,
        anchor.ordinal,
        &anchor.text_hash,
        anchor.utf16_offset,
    )?;
    if anchor.lead.chars().count() > MAX_ANCHOR_LEAD_CHARS {
        return Err("anchor lead exceeds maximum size".into());
    }
    Ok(())
}

fn validate_bookmark_note(note: Option<&str>) -> Result<Option<String>, String> {
    let Some(cleaned) = note.map(str::trim).filter(|text| !text.is_empty()) else {
        return Ok(None);
    };
    if cleaned.len() > MAX_NOTE_BYTES {
        return Err("bookmark note is too long".into());
    }
    Ok(Some(cleaned.to_string()))
}

fn validate_list_name(name: &str) -> Result<&str, String> {
    let trimmed = name.trim();
    if trimmed.is_empty() {
        return Err("a list needs a name".to_string());
    }
    if trimmed.len() > MAX_NAME_BYTES {
        return Err("list name is too long".into());
    }
    Ok(trimmed)
}

fn row_count(conn: &Connection, table: &str) -> Result<i64, String> {
    conn.query_row(&format!("SELECT COUNT(*) FROM {table}"), [], |row| {
        row.get(0)
    })
    .map_err(|e| format!("count {table}: {e}"))
}

fn ensure_table_has_room(
    conn: &Connection,
    table: &str,
    maximum: usize,
    message: &str,
) -> Result<(), String> {
    if row_count(conn, table)? >= maximum as i64 {
        return Err(message.to_string());
    }
    Ok(())
}

pub(super) fn revision_owner(
    conn: &Connection,
    revision_id: i64,
) -> Result<Option<String>, String> {
    conn.query_row(
        "SELECT work_id FROM revision WHERE id = ?1",
        params![revision_id],
        |row| row.get(0),
    )
    .optional()
    .map_err(|_| "could not read revision ownership".to_string())
}

pub(super) fn ensure_revision_owner(
    conn: &Connection,
    work_id: &str,
    revision_id: i64,
) -> Result<(), String> {
    match revision_owner(conn, revision_id)?.as_deref() {
        Some(owner) if owner == work_id => Ok(()),
        Some(_) => Err("revision does not belong to this work".into()),
        None => Err("revision does not exist".into()),
    }
}

fn validate_anchor_block(conn: &Connection, anchor: &Anchor) -> Result<(), String> {
    if revision_owner(conn, anchor.revision_id)?.is_none() {
        return Err("revision does not exist".into());
    }
    let Some((text, _)) = block_at_conn(conn, anchor.revision_id, anchor.ordinal)? else {
        return Err("anchor block is missing".into());
    };
    if anchor.utf16_offset > utf16_len(&text) {
        return Err("anchor offset exceeds block length".into());
    }
    Ok(())
}

/// Migration 9 removes export permissions inferred from download eligibility by
/// 0.3.0. Download eligibility is not permission to export story text; only a
/// later explicit eligibility record counts.
const MIGRATION_9: &str = r#"
DELETE FROM meta
WHERE key GLOB 'work_export_permission:*'
  AND value NOT GLOB 'explicit:*';
DELETE FROM meta WHERE key = 'export_permission_backfill_v1';
"#;

const MIGRATION_1: &str = r#"
CREATE TABLE work(
  id TEXT PRIMARY KEY,
  cover_key TEXT NOT NULL UNIQUE,
  title TEXT NOT NULL,
  author TEXT NOT NULL,
  category TEXT NOT NULL,
  content_type TEXT NOT NULL,
  source_id TEXT,
  word_count INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE revision(
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  work_id TEXT NOT NULL REFERENCES work(id),
  ordinal INTEGER NOT NULL,
  created_at INTEGER NOT NULL,
  is_current INTEGER NOT NULL DEFAULT 1
);
CREATE TABLE chapter(
  revision_id INTEGER NOT NULL REFERENCES revision(id),
  idx INTEGER NOT NULL,
  title TEXT NOT NULL,
  first_ordinal INTEGER NOT NULL,
  block_count INTEGER NOT NULL,
  PRIMARY KEY(revision_id, idx)
);
CREATE TABLE block(
  revision_id INTEGER NOT NULL REFERENCES revision(id),
  ordinal INTEGER NOT NULL,
  chapter_index INTEGER NOT NULL,
  text TEXT NOT NULL,
  text_hash TEXT NOT NULL,
  PRIMARY KEY(revision_id, ordinal)
);
CREATE INDEX block_by_revision ON block(revision_id, ordinal);
CREATE TABLE reading_position(
  work_id TEXT PRIMARY KEY REFERENCES work(id),
  revision_id INTEGER NOT NULL,
  ordinal INTEGER NOT NULL,
  text_hash TEXT NOT NULL,
  utf16_offset INTEGER NOT NULL,
  lead TEXT NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE TABLE bookmark(
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  work_id TEXT NOT NULL REFERENCES work(id),
  revision_id INTEGER NOT NULL,
  ordinal INTEGER NOT NULL,
  text_hash TEXT NOT NULL,
  utf16_offset INTEGER NOT NULL,
  lead TEXT NOT NULL,
  note TEXT,
  created_at INTEGER NOT NULL
);
CREATE TABLE saved(
  work_id TEXT PRIMARY KEY REFERENCES work(id),
  created_at INTEGER NOT NULL
);
CREATE TABLE history(
  work_id TEXT PRIMARY KEY REFERENCES work(id),
  last_access INTEGER NOT NULL
);
CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL);
CREATE VIRTUAL TABLE block_fts USING fts5(
  text,
  work_id UNINDEXED,
  revision_id UNINDEXED,
  ordinal UNINDEXED
);
"#;

/// Migration 2 adds private local lists. They are device-only: nothing here
/// knows about a site list, so a list with the same name as a site list is an
/// independent object.
const MIGRATION_2: &str = r#"
CREATE TABLE local_list(
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL,
  position INTEGER NOT NULL,
  created_at INTEGER NOT NULL
);
CREATE TABLE local_list_item(
  list_id INTEGER NOT NULL REFERENCES local_list(id) ON DELETE CASCADE,
  work_id TEXT NOT NULL REFERENCES work(id),
  position INTEGER NOT NULL,
  added_at INTEGER NOT NULL,
  PRIMARY KEY(list_id, work_id)
);
"#;

/// The work projection every list shares: identity, counts, last access and the
/// saved reading position expressed as a chapter and a percentage of it.
const WORK_PROJECTION: &str = "w.id, w.cover_key, w.title, w.author, w.category, w.content_type, w.word_count,
    (SELECT COUNT(*) FROM block b WHERE b.revision_id = r.id),
    (SELECT COUNT(*) FROM chapter c WHERE c.revision_id = r.id),
    r.id, h.last_access, p.ordinal,
    (SELECT c.idx FROM chapter c WHERE c.revision_id = r.id AND c.first_ordinal <= p.ordinal
     ORDER BY c.first_ordinal DESC LIMIT 1),
    (SELECT c.title FROM chapter c WHERE c.revision_id = r.id AND c.first_ordinal <= p.ordinal
     ORDER BY c.first_ordinal DESC LIMIT 1),
    (SELECT c.first_ordinal FROM chapter c WHERE c.revision_id = r.id AND c.first_ordinal <= p.ordinal
     ORDER BY c.first_ordinal DESC LIMIT 1),
    (SELECT c.block_count FROM chapter c WHERE c.revision_id = r.id AND c.first_ordinal <= p.ordinal
     ORDER BY c.first_ordinal DESC LIMIT 1),
    r.partial, r.pages_total";

#[derive(Debug, Clone, Serialize)]
pub struct WorkRow {
    pub id: String,
    #[serde(rename = "coverKey")]
    pub cover_key: String,
    pub title: String,
    pub author: String,
    pub category: String,
    #[serde(rename = "contentType")]
    pub content_type: String,
    #[serde(rename = "wordCount")]
    pub word_count: i64,
    #[serde(rename = "blockCount")]
    pub block_count: i64,
    #[serde(rename = "chapterCount")]
    pub chapter_count: i64,
    #[serde(rename = "revisionId")]
    pub revision_id: i64,
    #[serde(rename = "lastAccess")]
    pub last_access: Option<i64>,
    #[serde(rename = "chapterIndex")]
    pub chapter_index: Option<i64>,
    #[serde(rename = "chapterTitle")]
    pub chapter_title: Option<String>,
    #[serde(rename = "progressPercent")]
    pub progress_percent: Option<i64>,
    pub partial: bool,
    #[serde(rename = "pagesTotal")]
    pub pages_total: i64,
    #[serde(rename = "pagesDone")]
    pub pages_done: i64,
}

#[derive(Debug, Clone, Serialize)]
pub struct ChapterRow {
    pub index: i64,
    pub title: String,
    #[serde(rename = "firstOrdinal")]
    pub first_ordinal: i64,
    #[serde(rename = "blockCount")]
    pub block_count: i64,
}

#[derive(Debug, Clone, Serialize)]
pub struct BlockRow {
    pub ordinal: i64,
    #[serde(rename = "chapterIndex")]
    pub chapter_index: i64,
    pub text: String,
}

#[derive(Debug, Clone, Serialize)]
pub struct BookmarkRow {
    pub id: i64,
    #[serde(rename = "workId")]
    pub work_id: String,
    pub anchor: Anchor,
    pub note: Option<String>,
    pub snippet: String,
    #[serde(rename = "chapterIndex")]
    pub chapter_index: i64,
    #[serde(rename = "chapterTitle")]
    pub chapter_title: String,
    #[serde(rename = "createdAt")]
    pub created_at: i64,
}

#[derive(Debug, Clone, Serialize)]
pub struct SearchRow {
    pub ordinal: i64,
    pub snippet: String,
}

/// Reader payload for the current revision. `partial` and `pages_total` come
/// from the revision row; `pages_done` is the number of stored page/chapter
/// bodies for that revision. Seeded and incomplete revisions have `pages_total=0`;
/// published single-page downloads persist `pages_total=1` and `pages_done=1`.
#[derive(Debug, Clone, Serialize)]
pub struct ReaderManifest {
    #[serde(rename = "workId")]
    pub work_id: String,
    #[serde(rename = "revisionId")]
    pub revision_id: i64,
    #[serde(rename = "blockCount")]
    pub block_count: i64,
    pub chapters: Vec<ChapterRow>,
    pub partial: bool,
    #[serde(rename = "pagesTotal")]
    pub pages_total: i64,
    #[serde(rename = "pagesDone")]
    pub pages_done: i64,
}

#[derive(Debug, Clone, Serialize)]
pub struct SeedResult {
    #[serde(rename = "insertedWorks")]
    pub inserted_works: i64,
    #[serde(rename = "insertedBlocks")]
    pub inserted_blocks: i64,
    pub skipped: bool,
}

#[derive(Debug, Clone, Deserialize)]
pub struct SeedChapter {
    pub title: String,
    pub paragraphs: Vec<String>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct SeedWork {
    pub key: String,
    pub title: String,
    pub author: String,
    pub category: String,
    #[serde(rename = "contentType")]
    pub content_type: String,
    pub chapters: Vec<SeedChapter>,
}

#[derive(Debug, Clone, Deserialize)]
pub struct SeedPayload {
    pub version: String,
    pub works: Vec<SeedWork>,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct LiveWorkPayload {
    pub work_id: String,
    pub cover_key: String,
    pub title: String,
    pub author: String,
    pub category: String,
    pub content_type: String,
    pub source_id: String,
    pub chapters: Vec<SeedChapter>,
    pub mark_downloaded: bool,
    #[serde(default)]
    pub download_generation: Option<i64>,
}

/// A bounded partial-reading session is one `revision` row keyed by work,
/// revision version and page (`chapter.idx`); it is never written to
/// `downloaded_revision`, offline listings, offline search or full-text backup
/// export. Inactive partial revisions older than this retention window are
/// pruned opportunistically, never the current or downloaded revision.
pub const PARTIAL_SESSION_RETENTION_SECONDS: i64 = 30 * 24 * 60 * 60;

/// Begins a partial live reading session with page one. Bounded by 1..=200
/// pages and `MAX_LIVE_BLOCKS` total blocks.
#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BeginPartialLiveWorkPayload {
    pub work_id: String,
    pub cover_key: String,
    pub title: String,
    pub author: String,
    pub category: String,
    pub content_type: String,
    pub source_id: String,
    pub pages_total: i64,
    pub first_page: Vec<String>,
}

#[derive(Debug, Clone, Serialize)]
pub struct PartialReaderOpen {
    pub work: WorkRow,
    pub manifest: ReaderManifest,
    pub blocks: Vec<BlockRow>,
}

#[derive(Debug, Clone, Serialize)]
pub struct AppendLivePageResult {
    pub manifest: ReaderManifest,
    pub blocks: Vec<BlockRow>,
    pub complete: bool,
}

const MAX_LIVE_CHAPTERS: usize = 200;
const MAX_LIVE_BLOCKS: usize = 50_000;

fn validate_partial_metadata(payload: &BeginPartialLiveWorkPayload) -> Result<(), String> {
    if payload.work_id.trim().is_empty()
        || payload.title.trim().is_empty()
        || payload.cover_key.trim().is_empty()
    {
        return Err("partial live work is missing required metadata".into());
    }
    if !(1..=MAX_LIVE_CHAPTERS as i64).contains(&payload.pages_total) {
        return Err("partial live work must have between 1 and 200 pages".into());
    }
    Ok(())
}

/// Splits one page's paragraphs into block texts. Rejects an empty page and
/// blank paragraphs; never inserts placeholder prose.
fn split_page_blocks(paragraphs: &[String]) -> Result<Vec<String>, String> {
    if paragraphs.is_empty() {
        return Err("live page has no paragraphs".into());
    }
    let mut blocks = Vec::new();
    for paragraph in paragraphs {
        if paragraph.trim().is_empty() {
            return Err("live page contains an empty paragraph".into());
        }
        for piece in split_long_paragraph(paragraph) {
            blocks.push(piece);
            if blocks.len() > MAX_LIVE_BLOCKS {
                return Err("live work exceeds the block limit".into());
            }
        }
    }
    Ok(blocks)
}

fn blocks_word_count(blocks: &[String]) -> i64 {
    blocks
        .iter()
        .map(|text| text.split_whitespace().count() as i64)
        .sum()
}

fn evict_stale_partial_revisions_on(
    conn: &Connection,
    cutoff_created_at: i64,
) -> Result<i64, String> {
    let mut stmt = conn
        .prepare(
            "SELECT r.id FROM revision r
             WHERE r.partial = 1 AND r.is_current = 0 AND r.created_at < ?1
               AND NOT EXISTS (
                 SELECT 1 FROM downloaded_revision d
                 WHERE d.work_id = r.work_id AND d.revision_id = r.id
               )",
        )
        .map_err(|e| format!("prepare partial eviction: {e}"))?;
    let ids = stmt
        .query_map(params![cutoff_created_at], |row| row.get::<_, i64>(0))
        .map_err(|e| format!("query partial eviction: {e}"))?
        .collect::<Result<Vec<_>, _>>()
        .map_err(|e| format!("read partial eviction: {e}"))?;
    let mut removed = 0i64;
    for revision_id in ids {
        conn.execute(
            "DELETE FROM block_fts WHERE revision_id = ?1",
            params![revision_id],
        )
        .map_err(|e| format!("evict partial fts: {e}"))?;
        conn.execute(
            "DELETE FROM chapter WHERE revision_id = ?1",
            params![revision_id],
        )
        .map_err(|e| format!("evict partial chapters: {e}"))?;
        conn.execute(
            "DELETE FROM block WHERE revision_id = ?1",
            params![revision_id],
        )
        .map_err(|e| format!("evict partial blocks: {e}"))?;
        removed += conn
            .execute("DELETE FROM revision WHERE id = ?1", params![revision_id])
            .map_err(|e| format!("evict partial revision: {e}"))? as i64;
    }
    Ok(removed)
}

fn validate_live_payload(payload: &LiveWorkPayload) -> Result<(), String> {
    if payload.work_id.trim().is_empty()
        || payload.title.trim().is_empty()
        || payload.cover_key.trim().is_empty()
    {
        return Err("live work payload is missing required metadata".into());
    }
    if payload.chapters.is_empty() || payload.chapters.len() > MAX_LIVE_CHAPTERS {
        return Err("live work must have between 1 and 200 chapters".into());
    }
    let mut block_count = 0usize;
    for chapter in &payload.chapters {
        if chapter.paragraphs.is_empty() {
            return Err("live work chapter is empty".into());
        }
        for paragraph in &chapter.paragraphs {
            if paragraph.trim().is_empty() {
                return Err("live work contains an empty paragraph".into());
            }
            block_count += split_long_paragraph(paragraph).len();
            if block_count > MAX_LIVE_BLOCKS {
                return Err("live work exceeds the block limit".into());
            }
        }
    }
    Ok(())
}

#[derive(Debug, Clone, Serialize)]
pub struct StorageStats {
    pub works: i64,
    pub blocks: i64,
    pub bookmarks: i64,
    #[serde(rename = "savedWorks")]
    pub saved_works: i64,
    #[serde(rename = "historyEntries")]
    pub history_entries: i64,
    pub positions: i64,
    #[serde(rename = "dbBytes")]
    pub db_bytes: i64,
}

#[derive(Debug, Clone, Serialize)]
pub struct ListRow {
    pub id: i64,
    pub name: String,
    pub position: i64,
    #[serde(rename = "itemCount")]
    pub item_count: i64,
    #[serde(rename = "createdAt")]
    pub created_at: i64,
}

#[derive(Debug, Clone, Serialize)]
pub struct GlobalHit {
    #[serde(rename = "workId")]
    pub work_id: String,
    #[serde(rename = "workTitle")]
    pub work_title: String,
    pub ordinal: i64,
    pub snippet: String,
}

pub struct Store {
    conn: Connection,
    path: String,
}

fn now_seconds() -> i64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_secs() as i64)
        .unwrap_or(0)
}

fn now_millis() -> i64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis().min(i64::MAX as u128) as i64)
        .unwrap_or(0)
}

fn backup_row_count(
    tx: &rusqlite::Transaction<'_>,
    table: &str,
    maximum: usize,
) -> Result<usize, String> {
    let sql = format!("SELECT COUNT(*) FROM {table}");
    let count: i64 = tx
        .query_row(&sql, [], |row| row.get(0))
        .map_err(|_| "could not read local backup metadata".to_string())?;
    if count < 0 || count as u128 > maximum as u128 {
        return Err("local backup metadata exceeds row limit".into());
    }
    Ok(count as usize)
}

fn backup_column_size(
    tx: &rusqlite::Transaction<'_>,
    table: &str,
    column: &str,
    maximum: usize,
) -> Result<(), String> {
    let sql = format!(
        "SELECT EXISTS(SELECT 1 FROM {table}
         WHERE {column} IS NOT NULL AND length(CAST({column} AS BLOB)) > ?1)"
    );
    let oversized: bool = tx
        .query_row(&sql, [maximum as i64], |row| row.get(0))
        .map_err(|_| "could not read local backup metadata".to_string())?;
    if oversized {
        return Err("local backup metadata field exceeds size limit".into());
    }
    Ok(())
}

fn backup_text_bytes(conn: &Connection) -> Result<i64, String> {
    let bytes: i64 = conn
        .query_row(
            "SELECT
                COALESCE((SELECT SUM(length(CAST(work_id AS BLOB))) FROM history), 0) +
                COALESCE((SELECT SUM(length(CAST(work_id AS BLOB))) FROM reading_position), 0) +
                COALESCE((SELECT SUM(length(CAST(work_id AS BLOB))) FROM bookmark), 0) +
                COALESCE((SELECT SUM(length(CAST(work_id AS BLOB))) FROM saved), 0) +
                COALESCE((SELECT SUM(length(CAST(work_id AS BLOB))) FROM local_list_item), 0) +
                COALESCE((SELECT SUM(length(CAST(name AS BLOB))) FROM local_list), 0) +
                COALESCE((SELECT SUM(length(CAST(note AS BLOB))) FROM bookmark), 0)",
            [],
            |row| row.get(0),
        )
        .map_err(|_| "could not read local backup metadata".to_string())?;
    if bytes < 0 {
        return Err("local backup metadata exceeds size limit".into());
    }
    Ok(bytes)
}

fn ensure_metadata_text_budget(conn: &Connection, before: i64) -> Result<(), String> {
    let after = backup_text_bytes(conn)?;
    if after > MAX_LOCAL_BACKUP_TEXT_BYTES && after > before {
        return Err("local backup metadata exceeds size limit".into());
    }
    Ok(())
}

fn validate_restore_download_collisions(
    conn: &Connection,
    backup: &LocalMetadataBackup,
) -> Result<(), String> {
    for work in &backup.downloaded_works {
        let collision: bool = conn
            .query_row(
                "SELECT EXISTS(
                   SELECT 1 FROM work w
                   WHERE (w.id = ?1
                          AND NOT EXISTS (SELECT 1 FROM downloaded_revision d WHERE d.work_id = w.id))
                      OR (w.cover_key = ?2 AND w.id <> ?1)
                 )",
                params![work.work_id, work.cover_key],
                |row| row.get(0),
            )
            .map_err(|_| "could not inspect local work state".to_string())?;
        if collision {
            return Err("backup downloaded work conflicts with an existing local work".into());
        }
    }
    Ok(())
}

/// Maps the shared work projection: identity, counts, last access and the
/// reading position expressed as a chapter and a percentage of that chapter.
fn work_from_row(row: &rusqlite::Row<'_>) -> rusqlite::Result<WorkRow> {
    let position: Option<i64> = row.get(11)?;
    let chapter_first: Option<i64> = row.get(14)?;
    let chapter_blocks: Option<i64> = row.get(15)?;
    let progress_percent = match (position, chapter_first, chapter_blocks) {
        (Some(ordinal), Some(first), Some(blocks)) if blocks > 0 => {
            Some((((ordinal - first + 1) * 100) / blocks).clamp(0, 100))
        }
        _ => None,
    };
    Ok(WorkRow {
        id: row.get(0)?,
        cover_key: row.get(1)?,
        title: row.get(2)?,
        author: row.get(3)?,
        category: row.get(4)?,
        content_type: row.get(5)?,
        word_count: row.get(6)?,
        block_count: row.get(7)?,
        chapter_count: row.get(8)?,
        revision_id: row.get(9)?,
        last_access: row.get(10)?,
        chapter_index: row.get(12)?,
        chapter_title: row.get(13)?,
        progress_percent,
        partial: row.get::<_, i64>(16)? != 0,
        pages_total: row.get(17)?,
        pages_done: row.get(8)?,
    })
}

impl Store {
    pub fn open(path: &str) -> Result<Store, String> {
        let conn = Connection::open(path).map_err(|e| format!("open database: {e}"))?;
        conn.pragma_update(None, "journal_mode", "WAL")
            .map_err(|e| format!("enable wal: {e}"))?;
        conn.pragma_update(None, "foreign_keys", "ON")
            .map_err(|e| format!("enable foreign keys: {e}"))?;
        let mut store = Store {
            conn,
            path: path.to_string(),
        };
        store.migrate()?;
        Ok(store)
    }

    /// Records explicit, independent export eligibility for one downloaded
    /// revision. Download eligibility and imported backups never call this.
    pub fn record_explicit_export_permission(
        &self,
        work_id: &str,
        revision_id: i64,
    ) -> Result<(), String> {
        let downloaded: bool = self
            .conn
            .query_row(
                "SELECT EXISTS(
                   SELECT 1 FROM downloaded_revision
                   WHERE work_id = ?1 AND revision_id = ?2
                 )",
                params![work_id, revision_id],
                |row| row.get(0),
            )
            .map_err(|_| "could not record export permission".to_string())?;
        if !downloaded {
            return Err("export permission requires a matching downloaded revision".into());
        }
        self.conn
            .execute(
                "INSERT INTO meta(key, value) VALUES (?1, ?2)
                 ON CONFLICT(key) DO UPDATE SET value = excluded.value",
                params![
                    export_permission_key(work_id),
                    export_permission_explicit(revision_id)
                ],
            )
            .map_err(|_| "could not record export permission".to_string())?;
        Ok(())
    }

    /// Captures only bounded, device-local metadata from one SQLite read
    /// snapshot. It never selects story text, anchor leads, source paths, or
    /// member-owned data. The returned value still needs encoding by the
    /// metadata codec before it can be exported.
    pub fn local_metadata_snapshot(&mut self) -> Result<LocalMetadataBackup, String> {
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Deferred)
            .map_err(|_| "could not read local backup metadata".to_string())?;

        let history_count = backup_row_count(&tx, "history", MAX_HISTORY)?;
        let position_count = backup_row_count(&tx, "reading_position", MAX_POSITIONS)?;
        let bookmark_count = backup_row_count(&tx, "bookmark", MAX_BOOKMARKS)?;
        let saved_count = backup_row_count(&tx, "saved", MAX_SAVED)?;
        let list_count = backup_row_count(&tx, "local_list", MAX_LISTS)?;
        backup_row_count(&tx, "local_list_item", MAX_LIST_ITEMS)?;

        for (table, column, max_bytes) in [
            ("history", "work_id", MAX_WORK_ID_BYTES),
            ("reading_position", "work_id", MAX_WORK_ID_BYTES),
            ("reading_position", "text_hash", MAX_TEXT_HASH_BYTES),
            ("bookmark", "work_id", MAX_WORK_ID_BYTES),
            ("bookmark", "text_hash", MAX_TEXT_HASH_BYTES),
            ("saved", "work_id", MAX_WORK_ID_BYTES),
            ("local_list_item", "work_id", MAX_WORK_ID_BYTES),
            ("local_list", "name", MAX_NAME_BYTES),
            ("bookmark", "note", MAX_NOTE_BYTES),
        ] {
            backup_column_size(&tx, table, column, max_bytes)?;
        }
        let text_bytes = backup_text_bytes(&tx)?;
        // Reserve a conservative expansion budget for JSON escaping and record
        // structure before retrieving any strings into Rust allocations.
        if text_bytes > (MAX_BACKUP_BYTES / 8) as i64 {
            return Err("local backup metadata exceeds size limit".into());
        }

        let mut history = Vec::with_capacity(history_count);
        {
            let mut stmt = tx
                .prepare(
                    "SELECT work_id, last_access FROM history
                     ORDER BY last_access DESC, work_id ASC",
                )
                .map_err(|_| "could not read local backup metadata".to_string())?;
            let rows = stmt
                .query_map([], |row| {
                    Ok(HistoryEntry {
                        work_id: row.get(0)?,
                        last_access_seconds: row.get(1)?,
                    })
                })
                .map_err(|_| "could not read local backup metadata".to_string())?;
            for row in rows {
                history.push(row.map_err(|_| "could not read local backup metadata".to_string())?);
            }
        }

        let mut positions = Vec::with_capacity(position_count);
        {
            let mut stmt = tx
                .prepare(
                    "SELECT work_id, ordinal, text_hash, utf16_offset, updated_at
                     FROM reading_position ORDER BY work_id ASC",
                )
                .map_err(|_| "could not read local backup metadata".to_string())?;
            let rows = stmt
                .query_map([], |row| {
                    Ok(PositionEntry {
                        work_id: row.get(0)?,
                        ordinal: row.get(1)?,
                        text_hash: row.get(2)?,
                        utf16_offset: row.get(3)?,
                        updated_at_seconds: row.get(4)?,
                    })
                })
                .map_err(|_| "could not read local backup metadata".to_string())?;
            for row in rows {
                positions
                    .push(row.map_err(|_| "could not read local backup metadata".to_string())?);
            }
        }

        let mut bookmarks = Vec::with_capacity(bookmark_count);
        {
            let mut stmt = tx
                .prepare(
                    "SELECT work_id, ordinal, text_hash, utf16_offset, created_at, note
                     FROM bookmark
                     ORDER BY work_id ASC, created_at ASC, ordinal ASC,
                              text_hash ASC, utf16_offset ASC, note ASC, id ASC",
                )
                .map_err(|_| "could not read local backup metadata".to_string())?;
            let rows = stmt
                .query_map([], |row| {
                    Ok(BookmarkEntry {
                        work_id: row.get(0)?,
                        ordinal: row.get(1)?,
                        text_hash: row.get(2)?,
                        utf16_offset: row.get(3)?,
                        created_at_seconds: row.get(4)?,
                        note: row.get(5)?,
                    })
                })
                .map_err(|_| "could not read local backup metadata".to_string())?;
            for row in rows {
                bookmarks
                    .push(row.map_err(|_| "could not read local backup metadata".to_string())?);
            }
        }

        let mut saved = Vec::with_capacity(saved_count);
        {
            let mut stmt = tx
                .prepare("SELECT work_id, created_at FROM saved ORDER BY work_id ASC")
                .map_err(|_| "could not read local backup metadata".to_string())?;
            let rows = stmt
                .query_map([], |row| {
                    Ok(SavedEntry {
                        work_id: row.get(0)?,
                        saved_at_seconds: row.get(1)?,
                    })
                })
                .map_err(|_| "could not read local backup metadata".to_string())?;
            for row in rows {
                saved.push(row.map_err(|_| "could not read local backup metadata".to_string())?);
            }
        }

        let mut lists = Vec::with_capacity(list_count);
        {
            let mut stmt = tx
                .prepare(
                    "SELECT id, name, position, created_at FROM local_list
                     ORDER BY position ASC, name COLLATE BINARY ASC, created_at ASC, id ASC",
                )
                .map_err(|_| "could not read local backup metadata".to_string())?;
            let rows = stmt
                .query_map([], |row| {
                    Ok((
                        row.get::<_, i64>(0)?,
                        LocalList {
                            name: row.get(1)?,
                            position: row.get(2)?,
                            created_at_seconds: row.get(3)?,
                            items: Vec::new(),
                        },
                    ))
                })
                .map_err(|_| "could not read local backup metadata".to_string())?;
            for row in rows {
                let (list_id, mut list) =
                    row.map_err(|_| "could not read local backup metadata".to_string())?;
                let mut item_stmt = tx
                    .prepare(
                        "SELECT work_id, position, added_at FROM local_list_item
                         WHERE list_id = ?1 ORDER BY position ASC, work_id ASC",
                    )
                    .map_err(|_| "could not read local backup metadata".to_string())?;
                let items = item_stmt
                    .query_map([list_id], |item| {
                        Ok(LocalListItem {
                            work_id: item.get(0)?,
                            position: item.get(1)?,
                            added_at_seconds: item.get(2)?,
                        })
                    })
                    .map_err(|_| "could not read local backup metadata".to_string())?;
                for item in items {
                    list.items.push(
                        item.map_err(|_| "could not read local backup metadata".to_string())?,
                    );
                }
                lists.push(list);
            }
        }

        let snapshot = LocalMetadataBackup {
            format: BACKUP_FORMAT.to_string(),
            version: BACKUP_VERSION_V1,
            exported_at_millis: now_millis(),
            history,
            positions,
            bookmarks,
            saved,
            lists,
            downloaded_works: Vec::new(),
        };
        backup::validate_metadata(&snapshot)
            .map_err(|_| "local backup metadata is invalid".to_string())?;
        tx.commit()
            .map_err(|_| "could not read local backup metadata".to_string())?;
        Ok(snapshot)
    }

    /// Exports bounded local reading metadata plus downloaded works that this
    /// device explicitly records as export eligible for the downloaded
    /// revision. Download eligibility alone, missing or denied permission, and
    /// imported copies leave text out. Copies stay locally readable. Works
    /// excluded by permission, count limit, validation or size are counted
    /// separately.
    pub fn export_local_metadata_backup(&mut self) -> Result<BackupExport, String> {
        let mut snapshot = self.local_metadata_snapshot()?;
        snapshot.version = BACKUP_VERSION;
        let metadata_bytes = backup::encode(&snapshot)?;
        let mut remaining_budget = MAX_BACKUP_BYTES.saturating_sub(metadata_bytes.len() + 4096);

        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Deferred)
            .map_err(|_| "could not read local backup metadata".to_string())?;

        let excluded_by_permission: i64 = tx
            .query_row(
                "SELECT COUNT(*) FROM downloaded_revision d
                 JOIN revision r ON r.id = d.revision_id
                 LEFT JOIN meta m ON m.key = 'work_export_permission:' || d.work_id
                 WHERE m.value IS NULL OR m.value != ('explicit:' || r.id)",
                [],
                |row| row.get(0),
            )
            .map_err(|_| "could not read local backup metadata".to_string())?;
        let excluded_downloaded_works_by_permission = excluded_by_permission.max(0) as usize;

        let mut downloaded_rows = Vec::new();
        {
            let mut stmt = tx
                .prepare(
                    "SELECT w.id, w.cover_key, w.title, w.author, w.category, w.content_type,
                            w.source_id, w.word_count, r.id, r.ordinal, r.created_at
                     FROM downloaded_revision d
                     JOIN work w ON w.id = d.work_id
                     JOIN revision r ON r.id = d.revision_id
                     JOIN meta m ON m.key = 'work_export_permission:' || d.work_id
                      AND m.value = ('explicit:' || r.id)
                     ORDER BY w.id ASC",
                )
                .map_err(|_| "could not read local backup metadata".to_string())?;
            let rows = stmt
                .query_map([], |row| {
                    Ok((
                        row.get::<_, String>(0)?,
                        row.get::<_, String>(1)?,
                        row.get::<_, String>(2)?,
                        row.get::<_, String>(3)?,
                        row.get::<_, String>(4)?,
                        row.get::<_, String>(5)?,
                        row.get::<_, Option<String>>(6)?,
                        row.get::<_, i64>(7)?,
                        row.get::<_, i64>(8)?,
                        row.get::<_, i64>(9)?,
                        row.get::<_, i64>(10)?,
                    ))
                })
                .map_err(|_| "could not read local backup metadata".to_string())?;
            for row in rows {
                downloaded_rows
                    .push(row.map_err(|_| "could not read local backup metadata".to_string())?);
            }
        }

        let mut excluded_downloaded_works_by_count = 0usize;
        let mut excluded_downloaded_works_by_validation = 0usize;
        let mut excluded_downloaded_works_by_size = 0usize;
        for (
            work_id,
            cover_key,
            title,
            author,
            category,
            content_type,
            source_id,
            word_count,
            revision_id,
            revision_ordinal,
            created_at_seconds,
        ) in downloaded_rows
        {
            if snapshot.downloaded_works.len() >= MAX_DOWNLOADED_WORKS {
                excluded_downloaded_works_by_count += 1;
                continue;
            }
            let mut chapters = Vec::new();
            {
                let mut stmt = tx
                    .prepare(
                        "SELECT idx, title, first_ordinal, block_count
                         FROM chapter WHERE revision_id = ?1 ORDER BY idx ASC",
                    )
                    .map_err(|_| "could not read local backup metadata".to_string())?;
                let rows = stmt
                    .query_map([revision_id], |row| {
                        Ok(DownloadedChapterBackup {
                            index: row.get(0)?,
                            title: row.get(1)?,
                            first_ordinal: row.get(2)?,
                            block_count: row.get(3)?,
                        })
                    })
                    .map_err(|_| "could not read local backup metadata".to_string())?;
                for row in rows {
                    chapters
                        .push(row.map_err(|_| "could not read local backup metadata".to_string())?);
                }
            }
            let mut blocks = Vec::new();
            let mut body_bytes = 0usize;
            {
                let mut stmt = tx
                    .prepare(
                        "SELECT ordinal, chapter_index, text, text_hash
                         FROM block WHERE revision_id = ?1 ORDER BY ordinal ASC",
                    )
                    .map_err(|_| "could not read local backup metadata".to_string())?;
                let rows = stmt
                    .query_map([revision_id], |row| {
                        Ok(DownloadedBlockBackup {
                            ordinal: row.get(0)?,
                            chapter_index: row.get(1)?,
                            text: row.get(2)?,
                            text_hash: row.get(3)?,
                        })
                    })
                    .map_err(|_| "could not read local backup metadata".to_string())?;
                for row in rows {
                    let block =
                        row.map_err(|_| "could not read local backup metadata".to_string())?;
                    body_bytes += block.text.len() + 128;
                    blocks.push(block);
                }
            }
            let candidate = DownloadedWorkBackup {
                work_id,
                cover_key,
                title,
                author,
                category,
                content_type,
                source_id,
                word_count,
                revision_ordinal,
                created_at_seconds,
                chapters,
                blocks,
            };
            if backup::validate_downloaded_work(&candidate).is_err() {
                excluded_downloaded_works_by_validation += 1;
                continue;
            }
            if body_bytes.saturating_mul(2) > remaining_budget {
                excluded_downloaded_works_by_size += 1;
                continue;
            }
            snapshot.downloaded_works.push(candidate);
            match backup::encode(&snapshot) {
                Ok(_) => remaining_budget = remaining_budget.saturating_sub(body_bytes),
                Err(error) => {
                    snapshot.downloaded_works.pop();
                    if error == "backup exceeds maximum size" {
                        excluded_downloaded_works_by_size += 1;
                    } else {
                        excluded_downloaded_works_by_validation += 1;
                    }
                }
            }
        }
        tx.commit()
            .map_err(|_| "could not read local backup metadata".to_string())?;

        let preview = backup::preview_for(&snapshot);
        let bytes = backup::encode(&snapshot)?;
        let backup_json =
            String::from_utf8(bytes).map_err(|_| "could not encode backup".to_string())?;
        let excluded_downloaded_works = excluded_downloaded_works_by_permission
            + excluded_downloaded_works_by_count
            + excluded_downloaded_works_by_validation
            + excluded_downloaded_works_by_size;
        Ok(BackupExport {
            backup_json,
            preview,
            excluded_downloaded_works,
            excluded_downloaded_works_by_permission,
            excluded_downloaded_works_by_count,
            excluded_downloaded_works_by_validation,
            excluded_downloaded_works_by_size,
        })
    }

    /// Validates a backup envelope and inspects available works in one read
    /// transaction without mutating local storage.
    pub fn preview_local_metadata_restore(
        &mut self,
        bytes: &[u8],
    ) -> Result<RestorePreview, String> {
        let (backup, preview) = backup::validate_and_preview(bytes)?;
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Deferred)
            .map_err(|_| "could not preview backup".to_string())?;
        validate_restore_download_collisions(&tx, &backup)?;
        let (revisions, available_works, unavailable_works) =
            resolve_backup_work_revisions(&tx, &backup, true)?;
        let (
            skipped_history_count,
            skipped_position_count,
            skipped_bookmark_count,
            skipped_saved_count,
            skipped_list_item_count,
        ) = count_skipped_entries(&backup, &revisions);
        tx.commit()
            .map_err(|_| "could not preview backup".to_string())?;
        Ok(RestorePreview {
            preview,
            available_works,
            unavailable_works,
            skipped_history_count,
            skipped_position_count,
            skipped_bookmark_count,
            skipped_saved_count,
            skipped_list_item_count,
        })
    }

    /// Validates and atomically replaces local reading metadata (plus any
    /// included downloaded works in v2 backups). Downloaded copies already on
    /// this device that are not in the backup are preserved, never deleted.
    /// Entries for works unavailable locally and absent from the backup are
    /// skipped without dangling rows, and any failure rolls back without
    /// altering current storage.
    pub fn restore_local_metadata_backup(
        &mut self,
        bytes: &[u8],
    ) -> Result<RestoreSummary, String> {
        let (backup, _) = backup::validate_and_preview(bytes)?;
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|_| "could not restore local backup".to_string())?;
        validate_restore_download_collisions(&tx, &backup)?;

        let backup_downloaded_ids: std::collections::HashSet<&str> = backup
            .downloaded_works
            .iter()
            .map(|work| work.work_id.as_str())
            .collect();
        let mut restored_downloaded_work_count = 0usize;
        for work in &backup.downloaded_works {
            // Imported text never grants export permission; only local evidence can.
            tx.execute(
                "DELETE FROM meta WHERE key = ?1",
                params![export_permission_key(&work.work_id)],
            )
            .map_err(|_| "could not restore local backup".to_string())?;
            tx.execute(
                "INSERT INTO work(id, cover_key, title, author, category, content_type, source_id, word_count)
                 VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)
                 ON CONFLICT(id) DO UPDATE SET
                   title = excluded.title,
                   author = excluded.author,
                   category = excluded.category,
                   content_type = excluded.content_type,
                   source_id = excluded.source_id,
                   word_count = excluded.word_count",
                params![
                    work.work_id,
                    work.cover_key,
                    work.title,
                    work.author,
                    work.category,
                    work.content_type,
                    work.source_id,
                    work.word_count
                ],
            )
            .map_err(|_| "could not restore local backup".to_string())?;
            tx.execute(
                "UPDATE revision SET is_current = 0 WHERE work_id = ?1",
                params![work.work_id],
            )
            .map_err(|_| "could not restore local backup".to_string())?;
            let restored_pages_total = if work.chapters.len() == 1 { 1i64 } else { 0i64 };
            tx.execute(
                "INSERT INTO revision(work_id, ordinal, created_at, is_current, partial, pages_total)
                 VALUES (?1, ?2, ?3, 1, 0, ?4)",
                params![
                    work.work_id,
                    work.revision_ordinal,
                    work.created_at_seconds,
                    restored_pages_total
                ],
            )
            .map_err(|_| "could not restore local backup".to_string())?;
            let revision_id = tx.last_insert_rowid();
            for chapter in &work.chapters {
                tx.execute(
                    "INSERT INTO chapter(revision_id, idx, title, first_ordinal, block_count)
                     VALUES (?1, ?2, ?3, ?4, ?5)",
                    params![
                        revision_id,
                        chapter.index,
                        chapter.title,
                        chapter.first_ordinal,
                        chapter.block_count
                    ],
                )
                .map_err(|_| "could not restore local backup".to_string())?;
            }
            for block in &work.blocks {
                tx.execute(
                    "INSERT INTO block(revision_id, ordinal, chapter_index, text, text_hash)
                     VALUES (?1, ?2, ?3, ?4, ?5)",
                    params![
                        revision_id,
                        block.ordinal,
                        block.chapter_index,
                        block.text,
                        block.text_hash
                    ],
                )
                .map_err(|_| "could not restore local backup".to_string())?;
                tx.execute(
                    "INSERT INTO block_fts(text, work_id, revision_id, ordinal)
                     VALUES (?1, ?2, ?3, ?4)",
                    params![block.text, work.work_id, revision_id, block.ordinal],
                )
                .map_err(|_| "could not restore local backup".to_string())?;
            }
            tx.execute(
                "INSERT INTO downloaded_revision(work_id, revision_id)
                 VALUES (?1, ?2)
                 ON CONFLICT(work_id) DO UPDATE SET revision_id = excluded.revision_id",
                params![work.work_id, revision_id],
            )
            .map_err(|_| "could not restore local backup".to_string())?;
            cleanup_inactive_work_bodies(&tx, &work.work_id)
                .map_err(|_| "could not restore local backup".to_string())?;
            restored_downloaded_work_count += 1;
        }

        let mut kept_local_downloaded_work_count = 0usize;
        {
            let mut stmt = tx
                .prepare("SELECT work_id FROM downloaded_revision")
                .map_err(|_| "could not restore local backup".to_string())?;
            let rows = stmt
                .query_map([], |row| row.get::<_, String>(0))
                .map_err(|_| "could not restore local backup".to_string())?;
            for row in rows {
                let work_id = row.map_err(|_| "could not restore local backup".to_string())?;
                if !backup_downloaded_ids.contains(work_id.as_str()) {
                    kept_local_downloaded_work_count += 1;
                }
            }
        }

        let (revisions, _, unavailable_works) = resolve_backup_work_revisions(&tx, &backup, false)
            .map_err(|_| "could not restore local backup".to_string())?;
        let (
            skipped_history_count,
            skipped_position_count,
            skipped_bookmark_count,
            skipped_saved_count,
            skipped_list_item_count,
        ) = count_skipped_entries(&backup, &revisions);

        let mut resolved_positions = Vec::with_capacity(backup.positions.len());
        for entry in &backup.positions {
            if let Some(revision_id) = revisions.get(&entry.work_id).copied().flatten() {
                let (ordinal, resolved_hash, offset, resolved_lead) = resolve_anchor_in_conn(
                    &tx,
                    revision_id,
                    entry.ordinal,
                    &entry.text_hash,
                    entry.utf16_offset,
                )
                .map_err(|_| "could not restore local backup".to_string())?;
                resolved_positions.push((
                    entry.work_id.as_str(),
                    revision_id,
                    ordinal,
                    resolved_hash,
                    offset,
                    resolved_lead,
                    entry.updated_at_seconds,
                ));
            }
        }

        let mut resolved_bookmarks = Vec::with_capacity(backup.bookmarks.len());
        for entry in &backup.bookmarks {
            if let Some(revision_id) = revisions.get(&entry.work_id).copied().flatten() {
                let (ordinal, resolved_hash, offset, resolved_lead) = resolve_anchor_in_conn(
                    &tx,
                    revision_id,
                    entry.ordinal,
                    &entry.text_hash,
                    entry.utf16_offset,
                )
                .map_err(|_| "could not restore local backup".to_string())?;
                resolved_bookmarks.push((
                    entry.work_id.as_str(),
                    revision_id,
                    ordinal,
                    resolved_hash,
                    offset,
                    resolved_lead,
                    entry.note.as_deref(),
                    entry.created_at_seconds,
                ));
            }
        }

        for sql in [
            "DELETE FROM local_list_item",
            "DELETE FROM local_list",
            "DELETE FROM bookmark",
            "DELETE FROM reading_position",
            "DELETE FROM saved",
            "DELETE FROM history",
        ] {
            tx.execute(sql, [])
                .map_err(|_| "could not restore local backup".to_string())?;
        }

        let mut restored_history_count = 0usize;
        for entry in &backup.history {
            if revisions.get(&entry.work_id).copied().flatten().is_some() {
                tx.execute(
                    "INSERT INTO history(work_id, last_access) VALUES (?1, ?2)",
                    params![entry.work_id, entry.last_access_seconds],
                )
                .map_err(|_| "could not restore local backup".to_string())?;
                restored_history_count += 1;
            }
        }

        let restored_position_count = resolved_positions.len();
        for (work_id, revision_id, ordinal, text_hash, utf16_offset, resolved_lead, updated_at) in
            resolved_positions
        {
            tx.execute(
                "INSERT INTO reading_position(work_id, revision_id, ordinal, text_hash, utf16_offset, lead, updated_at)
                 VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)",
                params![
                    work_id,
                    revision_id,
                    ordinal,
                    text_hash,
                    utf16_offset,
                    resolved_lead,
                    updated_at
                ],
            )
            .map_err(|_| "could not restore local backup".to_string())?;
        }

        let restored_bookmark_count = resolved_bookmarks.len();
        for (
            work_id,
            revision_id,
            ordinal,
            text_hash,
            utf16_offset,
            resolved_lead,
            note,
            created_at,
        ) in resolved_bookmarks
        {
            tx.execute(
                "INSERT INTO bookmark(work_id, revision_id, ordinal, text_hash, utf16_offset, lead, note, created_at)
                 VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)",
                params![
                    work_id,
                    revision_id,
                    ordinal,
                    text_hash,
                    utf16_offset,
                    resolved_lead,
                    note,
                    created_at
                ],
            )
            .map_err(|_| "could not restore local backup".to_string())?;
        }

        let mut restored_saved_count = 0usize;
        for entry in &backup.saved {
            if revisions.get(&entry.work_id).copied().flatten().is_some() {
                tx.execute(
                    "INSERT INTO saved(work_id, created_at) VALUES (?1, ?2)",
                    params![entry.work_id, entry.saved_at_seconds],
                )
                .map_err(|_| "could not restore local backup".to_string())?;
                restored_saved_count += 1;
            }
        }

        let restored_list_count = backup.lists.len();
        let mut restored_list_item_count = 0usize;
        for list in &backup.lists {
            tx.execute(
                "INSERT INTO local_list(name, position, created_at) VALUES (?1, ?2, ?3)",
                params![list.name, list.position, list.created_at_seconds],
            )
            .map_err(|_| "could not restore local backup".to_string())?;
            let list_id = tx.last_insert_rowid();
            for item in &list.items {
                if revisions.get(&item.work_id).copied().flatten().is_some() {
                    tx.execute(
                        "INSERT INTO local_list_item(list_id, work_id, position, added_at)
                         VALUES (?1, ?2, ?3, ?4)",
                        params![list_id, item.work_id, item.position, item.added_at_seconds],
                    )
                    .map_err(|_| "could not restore local backup".to_string())?;
                    restored_list_item_count += 1;
                }
            }
        }

        tx.commit()
            .map_err(|_| "could not restore local backup".to_string())?;

        Ok(RestoreSummary {
            version: backup.version,
            restored_history_count,
            restored_position_count,
            restored_bookmark_count,
            restored_saved_count,
            restored_list_count,
            restored_list_item_count,
            restored_downloaded_work_count,
            kept_local_downloaded_work_count,
            unavailable_works,
            skipped_history_count,
            skipped_position_count,
            skipped_bookmark_count,
            skipped_saved_count,
            skipped_list_item_count,
            story_text_included: restored_downloaded_work_count > 0,
            account_data_included: false,
            anchor_excerpt_included: false,
        })
    }

    fn migrate(&mut self) -> Result<(), String> {
        self.conn
            .execute_batch(
                "CREATE TABLE IF NOT EXISTS schema_migrations(version INTEGER PRIMARY KEY);",
            )
            .map_err(|e| format!("create migrations table: {e}"))?;
        if self.schema_version()? >= SCHEMA_VERSION {
            return Ok(());
        }
        // Another JNI call can open the same database during an upgrade.
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin migration: {e}"))?;
        let current: i64 = tx
            .query_row(
                "SELECT COALESCE(MAX(version), 0) FROM schema_migrations",
                [],
                |r| r.get(0),
            )
            .map_err(|e| format!("read schema version: {e}"))?;
        for (version, migration) in [
            (1, MIGRATION_1),
            (2, MIGRATION_2),
            (3, download::MIGRATION_3),
            (4, download::MIGRATION_4),
            (5, download::MIGRATION_5),
            (6, download::MIGRATION_6),
            (7, search_prefs::MIGRATION_7),
            (8, reading_queue::MIGRATION_8),
            (9, MIGRATION_9),
            (10, annotations::MIGRATION_10),
        ] {
            if current < version {
                tx.execute_batch(migration)
                    .map_err(|e| format!("apply migration {version}: {e}"))?;
                tx.execute(
                    "INSERT INTO schema_migrations(version) VALUES (?1)",
                    [version],
                )
                .map_err(|e| format!("record migration {version}: {e}"))?;
            }
        }
        tx.commit().map_err(|e| format!("commit migration: {e}"))
    }

    pub fn schema_version(&self) -> Result<i64, String> {
        self.conn
            .query_row(
                "SELECT COALESCE(MAX(version), 0) FROM schema_migrations",
                [],
                |r| r.get(0),
            )
            .map_err(|e| format!("read schema version: {e}"))
    }

    fn meta_get(&self, key: &str) -> Result<Option<String>, String> {
        self.conn
            .query_row("SELECT value FROM meta WHERE key = ?1", params![key], |r| {
                r.get(0)
            })
            .optional()
            .map_err(|e| format!("read meta {key}: {e}"))
    }

    pub fn current_revision(&self, work_id: &str) -> Result<Option<i64>, String> {
        self.conn
            .query_row(
                "SELECT id FROM revision WHERE work_id = ?1 AND is_current = 1
                 ORDER BY ordinal DESC LIMIT 1",
                params![work_id],
                |r| r.get(0),
            )
            .optional()
            .map_err(|e| format!("read current revision: {e}"))
    }

    /// Loads bundled seed data. Idempotent per seed version: a second call with
    /// the same version is skipped, so a restart never duplicates a work.
    pub fn seed(&mut self, payload: &SeedPayload) -> Result<SeedResult, String> {
        if self.meta_get("seed_version")?.as_deref() == Some(payload.version.as_str()) {
            return Ok(SeedResult {
                inserted_works: 0,
                inserted_blocks: 0,
                skipped: true,
            });
        }
        let tx = self
            .conn
            .unchecked_transaction()
            .map_err(|e| format!("begin seed: {e}"))?;
        let mut inserted_works = 0i64;
        let mut inserted_blocks = 0i64;

        for work in &payload.works {
            let existing: Option<ExistingSeedWork> = tx
                .query_row(
                    "SELECT r.id, w.title, w.author, w.category, w.content_type, w.cover_key,
                            (SELECT COUNT(*) FROM block b WHERE b.revision_id = r.id),
                            (SELECT COUNT(*) FROM chapter c WHERE c.revision_id = r.id)
                     FROM revision r JOIN work w ON w.id = r.work_id
                     WHERE r.work_id = ?1 AND r.is_current = 1 LIMIT 1",
                    params![work.key],
                    |r| {
                        Ok((
                            r.get(0)?,
                            r.get(1)?,
                            r.get(2)?,
                            r.get(3)?,
                            r.get(4)?,
                            r.get(5)?,
                            r.get(6)?,
                            r.get(7)?,
                        ))
                    },
                )
                .optional()
                .map_err(|e| format!("check existing work: {e}"))?;

            let mut blocks: Vec<(i64, String)> = Vec::new();
            let mut chapters: Vec<(i64, String, i64, i64)> = Vec::new();
            let mut ordinal = 0i64;
            for (chapter_index, chapter) in work.chapters.iter().enumerate() {
                let first_ordinal = ordinal;
                let mut chapter_blocks = 0i64;
                for paragraph in &chapter.paragraphs {
                    for piece in split_long_paragraph(paragraph) {
                        blocks.push((chapter_index as i64, piece));
                        ordinal += 1;
                        chapter_blocks += 1;
                    }
                }
                chapters.push((
                    chapter_index as i64,
                    chapter.title.clone(),
                    first_ordinal,
                    chapter_blocks,
                ));
            }

            let words: i64 = blocks
                .iter()
                .map(|(_, text)| text.split_whitespace().count() as i64)
                .sum();

            let revision_id = match existing {
                Some((
                    revision_id,
                    title,
                    author,
                    category,
                    content_type,
                    cover_key,
                    block_count,
                    chapter_count,
                )) => {
                    // Only hydrate these two bundled examples when their original metadata-only seed is untouched.
                    let refreshable_fixture = matches!(work.key.as_str(), "work:60" | "work:55");
                    if !refreshable_fixture
                        || block_count != 0
                        || chapter_count != 0
                        || blocks.is_empty()
                        || title != work.title
                        || author != work.author
                        || category != work.category
                        || content_type != work.content_type
                        || cover_key != work.key
                    {
                        continue;
                    }
                    tx.execute(
                        "UPDATE work SET word_count = ?1 WHERE id = ?2",
                        params![words, work.key],
                    )
                    .map_err(|e| format!("hydrate fixture word count {}: {e}", work.key))?;
                    revision_id
                }
                None => {
                    tx.execute(
                        "INSERT INTO work(id, cover_key, title, author, category, content_type, word_count)
                         VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)",
                        params![
                            work.key,
                            work.key,
                            work.title,
                            work.author,
                            work.category,
                            work.content_type,
                            words
                        ],
                    )
                    .map_err(|e| format!("insert work {}: {e}", work.key))?;
                    tx.execute(
                        "INSERT INTO revision(work_id, ordinal, created_at, is_current)
                         VALUES (?1, 1, ?2, 1)",
                        params![work.key, now_seconds()],
                    )
                    .map_err(|e| format!("insert revision: {e}"))?;
                    inserted_works += 1;
                    tx.last_insert_rowid()
                }
            };

            for (index, title, first_ordinal, block_count) in &chapters {
                tx.execute(
                    "INSERT INTO chapter(revision_id, idx, title, first_ordinal, block_count)
                     VALUES (?1, ?2, ?3, ?4, ?5)",
                    params![revision_id, index, title, first_ordinal, block_count],
                )
                .map_err(|e| format!("insert chapter: {e}"))?;
            }

            for (block_ordinal, (chapter_index, text)) in blocks.iter().enumerate() {
                let block_ordinal = block_ordinal as i64;
                tx.execute(
                    "INSERT INTO block(revision_id, ordinal, chapter_index, text, text_hash)
                     VALUES (?1, ?2, ?3, ?4, ?5)",
                    params![
                        revision_id,
                        block_ordinal,
                        chapter_index,
                        text,
                        text_hash(text)
                    ],
                )
                .map_err(|e| format!("insert block: {e}"))?;
                tx.execute(
                    "INSERT INTO block_fts(text, work_id, revision_id, ordinal)
                     VALUES (?1, ?2, ?3, ?4)",
                    params![text, work.key, revision_id, block_ordinal],
                )
                .map_err(|e| format!("index block: {e}"))?;
                inserted_blocks += 1;
            }
        }

        tx.execute(
            "INSERT INTO meta(key, value) VALUES ('seed_version', ?1)
             ON CONFLICT(key) DO UPDATE SET value = excluded.value",
            params![payload.version],
        )
        .map_err(|e| format!("record seed version: {e}"))?;
        tx.commit().map_err(|e| format!("commit seed: {e}"))?;

        Ok(SeedResult {
            inserted_works,
            inserted_blocks,
            skipped: false,
        })
    }

    /// Inserts or updates a live story revision in SQLite so Reader, resume,
    /// bookmarks, Contents, and Find work natively. Only `mark_downloaded`
    /// registers the revision in `downloaded_revision` for offline Library listing.
    pub fn upsert_live_work(&mut self, payload: &LiveWorkPayload) -> Result<WorkRow, String> {
        validate_live_payload(payload)?;
        let mut blocks: Vec<(i64, String)> = Vec::new();
        let mut chapters: Vec<(i64, String, i64, i64)> = Vec::new();
        let mut ordinal = 0i64;
        for (chapter_index, chapter) in payload.chapters.iter().enumerate() {
            let first_ordinal = ordinal;
            let mut chapter_blocks = 0i64;
            for paragraph in &chapter.paragraphs {
                for piece in split_long_paragraph(paragraph) {
                    blocks.push((chapter_index as i64, piece));
                    ordinal += 1;
                    chapter_blocks += 1;
                }
            }
            chapters.push((
                chapter_index as i64,
                chapter.title.clone(),
                first_ordinal,
                chapter_blocks,
            ));
        }
        let words: i64 = blocks
            .iter()
            .map(|(_, text)| text.split_whitespace().count() as i64)
            .sum();

        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin live work save: {e}"))?;

        let existing_downloaded: Option<i64> = tx
            .query_row(
                "SELECT revision_id FROM downloaded_revision WHERE work_id = ?1",
                params![payload.work_id],
                |r| r.get(0),
            )
            .optional()
            .map_err(|e| format!("check downloaded revision: {e}"))?;

        // Ordinary reading must never overwrite a saved copy or its search
        // index. Return the current work unchanged.
        if !payload.mark_downloaded && existing_downloaded.is_some() {
            drop(tx);
            return self
                .open_work(&payload.work_id)?
                .ok_or_else(|| "live work disappeared after save".to_string());
        }

        if payload.mark_downloaded {
            let generation = payload
                .download_generation
                .ok_or_else(|| "download job is no longer active".to_string())?;
            let active: Option<(i64, String, i64, i64)> = tx
                .query_row(
                    "SELECT generation, state, allow_download, pages_total
                     FROM download_job WHERE work_id = ?1",
                    params![payload.work_id],
                    |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?, r.get(3)?)),
                )
                .optional()
                .map_err(|e| format!("check download job: {e}"))?;
            match active {
                Some((job_generation, state, allow_download, pages_total))
                    if job_generation == generation
                        && state == "running"
                        && allow_download != 0 =>
                {
                    if pages_total != chapters.len() as i64 {
                        return Err("download job page count does not match chapters".to_string());
                    }
                }
                _ => return Err("download job is no longer active".to_string()),
            }
        }

        tx.execute(
            "INSERT INTO work(id, cover_key, title, author, category, content_type, source_id, word_count)
             VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)
             ON CONFLICT(id) DO UPDATE SET
               title = excluded.title,
               author = excluded.author,
               category = excluded.category,
               content_type = excluded.content_type,
               source_id = excluded.source_id,
               word_count = excluded.word_count",
            params![
                payload.work_id,
                payload.cover_key,
                payload.title,
                payload.author,
                payload.category,
                payload.content_type,
                payload.source_id,
                words
            ],
        )
        .map_err(|e| format!("upsert live work: {e}"))?;

        let next_ordinal: i64 = tx
            .query_row(
                "SELECT COALESCE(MAX(ordinal), 0) + 1 FROM revision WHERE work_id = ?1",
                params![payload.work_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("read live work ordinal: {e}"))?;

        tx.execute(
            "UPDATE revision SET is_current = 0 WHERE work_id = ?1",
            params![payload.work_id],
        )
        .map_err(|e| format!("clear current live revision: {e}"))?;

        let published_pages_total = if payload.mark_downloaded && chapters.len() == 1 {
            1i64
        } else {
            0i64
        };
        tx.execute(
            "INSERT INTO revision(work_id, ordinal, created_at, is_current, partial, pages_total)
             VALUES (?1, ?2, ?3, 1, 0, ?4)",
            params![
                payload.work_id,
                next_ordinal,
                now_seconds(),
                published_pages_total
            ],
        )
        .map_err(|e| format!("insert live revision: {e}"))?;
        let revision_id = tx.last_insert_rowid();

        for (index, title, first_ordinal, block_count) in &chapters {
            tx.execute(
                "INSERT INTO chapter(revision_id, idx, title, first_ordinal, block_count)
                 VALUES (?1, ?2, ?3, ?4, ?5)",
                params![revision_id, index, title, first_ordinal, block_count],
            )
            .map_err(|e| format!("insert live chapter: {e}"))?;
        }
        for (block_ordinal, (chapter_index, text)) in blocks.iter().enumerate() {
            let block_ordinal = block_ordinal as i64;
            tx.execute(
                "INSERT INTO block(revision_id, ordinal, chapter_index, text, text_hash)
                 VALUES (?1, ?2, ?3, ?4, ?5)",
                params![
                    revision_id,
                    block_ordinal,
                    chapter_index,
                    text,
                    text_hash(text)
                ],
            )
            .map_err(|e| format!("insert live block: {e}"))?;
            tx.execute(
                "INSERT INTO block_fts(text, work_id, revision_id, ordinal)
                 VALUES (?1, ?2, ?3, ?4)",
                params![text, payload.work_id, revision_id, block_ordinal],
            )
            .map_err(|e| format!("index live block: {e}"))?;
        }

        if payload.mark_downloaded {
            // A replaced revision requires fresh explicit export permission.
            tx.execute(
                "DELETE FROM meta WHERE key = ?1",
                params![export_permission_key(&payload.work_id)],
            )
            .map_err(|e| format!("clear old export permission: {e}"))?;
            tx.execute(
                "INSERT INTO downloaded_revision(work_id, revision_id)
                 VALUES (?1, ?2)
                 ON CONFLICT(work_id) DO UPDATE SET revision_id = excluded.revision_id",
                params![payload.work_id, revision_id],
            )
            .map_err(|e| format!("mark live downloaded revision: {e}"))?;
            if let Some(generation) = payload.download_generation {
                let chapter_count = chapters.len() as i64;
                let updated = tx
                    .execute(
                        "UPDATE download_job
                         SET state = 'completed',
                             pages_done = CASE WHEN pages_total > 0 THEN pages_total ELSE ?3 END,
                             pages_total = CASE WHEN pages_total > 0 THEN pages_total ELSE ?3 END,
                             last_error = NULL,
                             updated_at = ?4
                         WHERE work_id = ?1 AND generation = ?2 AND state = 'running'",
                        params![payload.work_id, generation, chapter_count, now_seconds()],
                    )
                    .map_err(|e| format!("complete download job: {e}"))?;
                if updated != 1 {
                    return Err("download job is no longer active".to_string());
                }
            }
        }
        cleanup_inactive_work_bodies(&tx, &payload.work_id)?;
        tx.commit().map_err(|e| format!("commit live work: {e}"))?;
        self.open_work(&payload.work_id)?
            .ok_or_else(|| "live work disappeared after save".to_string())
    }

    pub fn list_works(&self, collection: &str) -> Result<Vec<WorkRow>, String> {
        match collection {
            "history" => {
                self.works_where("WHERE h.last_access IS NOT NULL", "h.last_access DESC", &[])
            }
            "saved" => {
                self.works_where("JOIN saved s ON s.work_id = w.id", "s.created_at DESC", &[])
            }
            // Ready offline: bundled works (source_id IS NULL) or explicitly
            // published downloads with stored text.
            "offline" => self.works_where(
                "WHERE (SELECT COUNT(*) FROM block b WHERE b.revision_id = r.id) > 0
                 AND (w.source_id IS NULL OR EXISTS(SELECT 1 FROM downloaded_revision d WHERE d.work_id = w.id AND d.revision_id = r.id))",
                "w.title COLLATE NOCASE ASC",
                &[],
            ),
            _ => self.works_where("", "w.title COLLATE NOCASE ASC", &[]),
        }
    }

    /// Runs the shared work projection with a caller-supplied join, filter and order.
    fn works_where(
        &self,
        from: &str,
        order: &str,
        params: &[&dyn rusqlite::ToSql],
    ) -> Result<Vec<WorkRow>, String> {
        let sql = format!(
            "SELECT {WORK_PROJECTION}
             FROM work w
             JOIN revision r ON r.work_id = w.id AND r.is_current = 1
             LEFT JOIN history h ON h.work_id = w.id
             LEFT JOIN reading_position p ON p.work_id = w.id
             {from}
             ORDER BY {order}"
        );
        let mut stmt = self
            .conn
            .prepare(&sql)
            .map_err(|e| format!("prepare works: {e}"))?;
        let rows = stmt
            .query_map(params, work_from_row)
            .map_err(|e| format!("query works: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read works: {e}"))
    }

    pub fn open_work(&self, work_id: &str) -> Result<Option<WorkRow>, String> {
        if self.current_revision(work_id)?.is_none() {
            return Ok(None);
        }
        let rows =
            self.works_where("WHERE w.id = ?1", "w.title COLLATE NOCASE ASC", &[&work_id])?;
        Ok(rows.into_iter().next())
    }

    pub fn chapters(&self, revision_id: i64) -> Result<Vec<ChapterRow>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT idx, title, first_ordinal, block_count FROM chapter
                 WHERE revision_id = ?1 ORDER BY idx",
            )
            .map_err(|e| format!("prepare chapters: {e}"))?;
        let rows = stmt
            .query_map(params![revision_id], |row| {
                Ok(ChapterRow {
                    index: row.get(0)?,
                    title: row.get(1)?,
                    first_ordinal: row.get(2)?,
                    block_count: row.get(3)?,
                })
            })
            .map_err(|e| format!("query chapters: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read chapters: {e}"))
    }

    pub fn open_reader(&self, work_id: &str) -> Result<Option<ReaderManifest>, String> {
        let revision_id = match self.current_revision(work_id)? {
            Some(id) => id,
            None => return Ok(None),
        };
        let block_count: i64 = self
            .conn
            .query_row(
                "SELECT COUNT(*) FROM block WHERE revision_id = ?1",
                params![revision_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("count blocks: {e}"))?;
        let (partial, pages_total): (i64, i64) = self
            .conn
            .query_row(
                "SELECT partial, pages_total FROM revision WHERE id = ?1",
                params![revision_id],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .map_err(|e| format!("read revision page state: {e}"))?;
        let chapters = self.chapters(revision_id)?;
        let pages_done = chapters.len() as i64;
        Ok(Some(ReaderManifest {
            work_id: work_id.to_string(),
            revision_id,
            block_count,
            chapters,
            partial: partial != 0,
            pages_total,
            pages_done,
        }))
    }

    fn blocks_for_revision(&self, revision_id: i64) -> Result<Vec<BlockRow>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT ordinal, chapter_index, text FROM block
                 WHERE revision_id = ?1 ORDER BY ordinal",
            )
            .map_err(|e| format!("prepare revision blocks: {e}"))?;
        let rows = stmt
            .query_map(params![revision_id], |row| {
                Ok(BlockRow {
                    ordinal: row.get(0)?,
                    chapter_index: row.get(1)?,
                    text: row.get(2)?,
                })
            })
            .map_err(|e| format!("query revision blocks: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read revision blocks: {e}"))
    }

    /// Removes stale, inactive partial live revisions older than
    /// `cutoff_created_at`. The current revision and any revision registered
    /// in `downloaded_revision` are never removed, so saved copies and anchors
    /// that resolve against the current revision stay intact.
    pub fn evict_stale_partial_revisions(&mut self, cutoff_created_at: i64) -> Result<i64, String> {
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin partial eviction: {e}"))?;
        let removed = evict_stale_partial_revisions_on(&tx, cutoff_created_at)?;
        tx.commit()
            .map_err(|e| format!("commit partial eviction: {e}"))?;
        Ok(removed)
    }

    /// Creates a new current partial revision from page one. A downloaded copy
    /// is never overwritten: the existing work, manifest and blocks are
    /// returned unchanged instead.
    pub fn begin_partial_live_work(
        &mut self,
        payload: &BeginPartialLiveWorkPayload,
    ) -> Result<PartialReaderOpen, String> {
        validate_partial_metadata(payload)?;
        let first_blocks = split_page_blocks(&payload.first_page)?;
        let first_words = blocks_word_count(&first_blocks);
        let partial = if payload.pages_total == 1 { 0 } else { 1 };

        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin partial live work: {e}"))?;

        let existing_downloaded: Option<i64> = tx
            .query_row(
                "SELECT revision_id FROM downloaded_revision WHERE work_id = ?1",
                params![payload.work_id],
                |r| r.get(0),
            )
            .optional()
            .map_err(|e| format!("check downloaded revision: {e}"))?;
        if existing_downloaded.is_some() {
            drop(tx);
            let work = self
                .open_work(&payload.work_id)?
                .ok_or_else(|| "downloaded work disappeared after check".to_string())?;
            let manifest = self
                .open_reader(&payload.work_id)?
                .ok_or_else(|| "downloaded work has no reader manifest".to_string())?;
            let blocks = self.blocks_for_revision(manifest.revision_id)?;
            return Ok(PartialReaderOpen {
                work,
                manifest,
                blocks,
            });
        }

        tx.execute(
            "INSERT INTO work(id, cover_key, title, author, category, content_type, source_id, word_count)
             VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)
             ON CONFLICT(id) DO UPDATE SET
               title = excluded.title,
               author = excluded.author,
               category = excluded.category,
               content_type = excluded.content_type,
               source_id = excluded.source_id,
               word_count = excluded.word_count",
            params![
                payload.work_id,
                payload.cover_key,
                payload.title,
                payload.author,
                payload.category,
                payload.content_type,
                payload.source_id,
                first_words
            ],
        )
        .map_err(|e| format!("upsert partial live work: {e}"))?;

        let next_ordinal: i64 = tx
            .query_row(
                "SELECT COALESCE(MAX(ordinal), 0) + 1 FROM revision WHERE work_id = ?1",
                params![payload.work_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("read partial revision ordinal: {e}"))?;
        tx.execute(
            "UPDATE revision SET is_current = 0 WHERE work_id = ?1",
            params![payload.work_id],
        )
        .map_err(|e| format!("clear current revision: {e}"))?;
        tx.execute(
            "INSERT INTO revision(work_id, ordinal, created_at, is_current, partial, pages_total)
             VALUES (?1, ?2, ?3, 1, ?4, ?5)",
            params![
                payload.work_id,
                next_ordinal,
                now_seconds(),
                partial,
                payload.pages_total
            ],
        )
        .map_err(|e| format!("insert partial revision: {e}"))?;
        let revision_id = tx.last_insert_rowid();

        let chapter_title = if payload.pages_total == 1 {
            payload.title.clone()
        } else {
            "Page 1".to_string()
        };
        tx.execute(
            "INSERT INTO chapter(revision_id, idx, title, first_ordinal, block_count)
             VALUES (?1, 0, ?2, 0, ?3)",
            params![revision_id, chapter_title, first_blocks.len() as i64],
        )
        .map_err(|e| format!("insert partial chapter: {e}"))?;
        for (ordinal, text) in first_blocks.iter().enumerate() {
            let ordinal = ordinal as i64;
            tx.execute(
                "INSERT INTO block(revision_id, ordinal, chapter_index, text, text_hash)
                 VALUES (?1, ?2, 0, ?3, ?4)",
                params![revision_id, ordinal, text, text_hash(text)],
            )
            .map_err(|e| format!("insert partial block: {e}"))?;
            tx.execute(
                "INSERT INTO block_fts(text, work_id, revision_id, ordinal)
                 VALUES (?1, ?2, ?3, ?4)",
                params![text, payload.work_id, revision_id, ordinal],
            )
            .map_err(|e| format!("index partial block: {e}"))?;
        }
        cleanup_inactive_work_bodies(&tx, &payload.work_id)?;
        evict_stale_partial_revisions_on(
            &tx,
            now_seconds().saturating_sub(PARTIAL_SESSION_RETENTION_SECONDS),
        )?;
        tx.commit()
            .map_err(|e| format!("commit partial live work: {e}"))?;

        let work = self
            .open_work(&payload.work_id)?
            .ok_or_else(|| "partial live work disappeared after save".to_string())?;
        let manifest = self
            .open_reader(&payload.work_id)?
            .ok_or_else(|| "partial live work has no reader manifest".to_string())?;
        let blocks = first_blocks
            .into_iter()
            .enumerate()
            .map(|(ordinal, text)| BlockRow {
                ordinal: ordinal as i64,
                chapter_index: 0,
                text,
            })
            .collect();
        Ok(PartialReaderOpen {
            work,
            manifest,
            blocks,
        })
    }

    /// Appends the next page to the current partial live revision in one
    /// immediate transaction. Out-of-order, stale, complete or downloaded
    /// revisions are rejected without changing stored content.
    pub fn append_live_page(
        &mut self,
        work_id: &str,
        revision_id: i64,
        page_number: i64,
        paragraphs: &[String],
    ) -> Result<AppendLivePageResult, String> {
        if work_id.trim().is_empty() || page_number < 1 {
            return Err("live page request is invalid".into());
        }
        let page_blocks = split_page_blocks(paragraphs)?;
        let added_words = blocks_word_count(&page_blocks);

        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin append live page: {e}"))?;

        let current_revision: Option<i64> = tx
            .query_row(
                "SELECT id FROM revision WHERE work_id = ?1 AND is_current = 1
                 ORDER BY ordinal DESC LIMIT 1",
                params![work_id],
                |r| r.get(0),
            )
            .optional()
            .map_err(|e| format!("read current revision: {e}"))?;
        if current_revision != Some(revision_id) {
            return Err("story revision is no longer current".into());
        }
        let (partial, pages_total): (i64, i64) = tx
            .query_row(
                "SELECT partial, pages_total FROM revision WHERE id = ?1 AND work_id = ?2",
                params![revision_id, work_id],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .optional()
            .map_err(|e| format!("read revision page state: {e}"))?
            .ok_or_else(|| "story revision is missing".to_string())?;
        if partial == 0 {
            return Err("story revision is already complete".into());
        }
        if !(1..=MAX_LIVE_CHAPTERS as i64).contains(&pages_total) {
            return Err("story revision has an invalid page count".into());
        }
        let downloaded: bool = tx
            .query_row(
                "SELECT EXISTS(
                   SELECT 1 FROM downloaded_revision
                   WHERE work_id = ?1 OR revision_id = ?2
                 )",
                params![work_id, revision_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("check downloaded revision: {e}"))?;
        if downloaded {
            return Err("saved copy cannot be appended".into());
        }
        let chapters_done: i64 = tx
            .query_row(
                "SELECT COUNT(*) FROM chapter WHERE revision_id = ?1",
                params![revision_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("count partial chapters: {e}"))?;
        if page_number != chapters_done + 1 {
            return Err("story page is out of order".into());
        }
        if page_number > pages_total {
            return Err("story page is beyond the page count".into());
        }
        let current_blocks: i64 = tx
            .query_row(
                "SELECT COUNT(*) FROM block WHERE revision_id = ?1",
                params![revision_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("count partial blocks: {e}"))?;
        if current_blocks < 0 || current_blocks as usize + page_blocks.len() > MAX_LIVE_BLOCKS {
            return Err("live work exceeds the block limit".into());
        }

        let chapter_index = page_number - 1;
        tx.execute(
            "INSERT INTO chapter(revision_id, idx, title, first_ordinal, block_count)
             VALUES (?1, ?2, ?3, ?4, ?5)",
            params![
                revision_id,
                chapter_index,
                format!("Page {page_number}"),
                current_blocks,
                page_blocks.len() as i64
            ],
        )
        .map_err(|e| format!("insert live page chapter: {e}"))?;

        let mut inserted = Vec::with_capacity(page_blocks.len());
        for (offset, text) in page_blocks.into_iter().enumerate() {
            let ordinal = current_blocks + offset as i64;
            tx.execute(
                "INSERT INTO block(revision_id, ordinal, chapter_index, text, text_hash)
                 VALUES (?1, ?2, ?3, ?4, ?5)",
                params![revision_id, ordinal, chapter_index, text, text_hash(&text)],
            )
            .map_err(|e| format!("insert live page block: {e}"))?;
            tx.execute(
                "INSERT INTO block_fts(text, work_id, revision_id, ordinal)
                 VALUES (?1, ?2, ?3, ?4)",
                params![text, work_id, revision_id, ordinal],
            )
            .map_err(|e| format!("index live page block: {e}"))?;
            inserted.push(BlockRow {
                ordinal,
                chapter_index,
                text,
            });
        }
        tx.execute(
            "UPDATE work SET word_count = word_count + ?2 WHERE id = ?1",
            params![work_id, added_words],
        )
        .map_err(|e| format!("update live word count: {e}"))?;
        let complete = page_number >= pages_total;
        if complete {
            tx.execute(
                "UPDATE revision SET partial = 0 WHERE id = ?1",
                params![revision_id],
            )
            .map_err(|e| format!("complete live revision: {e}"))?;
        }
        tx.commit().map_err(|e| format!("commit live page: {e}"))?;

        let manifest = self
            .open_reader(work_id)?
            .ok_or_else(|| "live work has no reader manifest".to_string())?;
        Ok(AppendLivePageResult {
            manifest,
            blocks: inserted,
            complete,
        })
    }

    /// Reads a window of blocks. The byte budget applies to whole blocks: a
    /// block larger than the budget is returned whole exactly once, and no
    /// block is ever truncated, so offsets stay stable between calls.
    pub fn read_blocks(
        &self,
        revision_id: i64,
        from: i64,
        limit: i64,
        byte_budget: i64,
    ) -> Result<Vec<BlockRow>, String> {
        if revision_id <= 0 || from < 0 || limit < 0 || byte_budget < 0 {
            return Err("read_blocks request is invalid".into());
        }
        let limit = limit.min(MAX_READ_BLOCKS_LIMIT);
        let byte_budget = byte_budget.min(MAX_READ_BYTE_BUDGET);
        let mut stmt = self
            .conn
            .prepare(
                "SELECT ordinal, chapter_index, text FROM block
                 WHERE revision_id = ?1 AND ordinal >= ?2 ORDER BY ordinal LIMIT ?3",
            )
            .map_err(|e| format!("prepare read_blocks: {e}"))?;
        let rows = stmt
            .query_map(params![revision_id, from, limit], |row| {
                Ok(BlockRow {
                    ordinal: row.get(0)?,
                    chapter_index: row.get(1)?,
                    text: row.get(2)?,
                })
            })
            .map_err(|e| format!("query read_blocks: {e}"))?;

        let mut out = Vec::new();
        let mut used = 0i64;
        for row in rows {
            let row = row.map_err(|e| format!("read block: {e}"))?;
            let len = row.text.len() as i64;
            if !out.is_empty() && used + len > byte_budget {
                break;
            }
            used += len;
            out.push(row);
        }
        Ok(out)
    }

    fn block_at(&self, revision_id: i64, ordinal: i64) -> Result<Option<(String, String)>, String> {
        block_at_conn(&self.conn, revision_id, ordinal)
    }

    /// Resolves an anchor against the current revision of a work.
    pub fn locate(&self, work_id: &str, anchor: &Anchor) -> Result<Located, String> {
        let revision_id = match self.current_revision(work_id)? {
            Some(id) => id,
            None => {
                return Ok(Located {
                    ordinal: 0,
                    offset: 0,
                    resolution: Resolution::NotFound,
                    block_length: 0,
                })
            }
        };
        locate_on_conn(&self.conn, revision_id, anchor)
    }

    pub fn save_position(&self, work_id: &str, anchor: &Anchor) -> Result<(), String> {
        validate_anchor_for_write(work_id, anchor)?;
        let tx = self
            .conn
            .unchecked_transaction()
            .map_err(|e| format!("begin save position: {e}"))?;
        ensure_revision_owner(&tx, work_id, anchor.revision_id)?;
        validate_anchor_block(&tx, anchor)?;
        let exists: bool = tx
            .query_row(
                "SELECT EXISTS(SELECT 1 FROM reading_position WHERE work_id = ?1)",
                params![work_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("check reading position: {e}"))?;
        if !exists {
            ensure_table_has_room(
                &tx,
                "reading_position",
                MAX_POSITIONS,
                "too many reading positions",
            )?;
        }
        let before = backup_text_bytes(&tx)?;
        tx.execute(
            "INSERT INTO reading_position(work_id, revision_id, ordinal, text_hash, utf16_offset, lead, updated_at)
             VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)
             ON CONFLICT(work_id) DO UPDATE SET
               revision_id = excluded.revision_id,
               ordinal = excluded.ordinal,
               text_hash = excluded.text_hash,
               utf16_offset = excluded.utf16_offset,
               lead = excluded.lead,
               updated_at = excluded.updated_at",
            params![
                work_id,
                anchor.revision_id,
                anchor.ordinal,
                anchor.text_hash,
                anchor.utf16_offset,
                anchor.lead,
                now_seconds()
            ],
        )
        .map_err(|e| format!("save position: {e}"))?;
        ensure_metadata_text_budget(&tx, before)?;
        tx.commit()
            .map_err(|e| format!("commit save position: {e}"))
    }

    pub fn get_position(&self, work_id: &str) -> Result<Option<Anchor>, String> {
        self.conn
            .query_row(
                "SELECT revision_id, ordinal, text_hash, utf16_offset, lead
                 FROM reading_position WHERE work_id = ?1",
                params![work_id],
                |r| {
                    Ok(Anchor {
                        revision_id: r.get(0)?,
                        ordinal: r.get(1)?,
                        text_hash: r.get(2)?,
                        utf16_offset: r.get(3)?,
                        lead: r.get(4)?,
                    })
                },
            )
            .optional()
            .map_err(|e| format!("read position: {e}"))
    }

    pub fn add_bookmark(
        &self,
        work_id: &str,
        anchor: &Anchor,
        note: Option<&str>,
    ) -> Result<i64, String> {
        validate_anchor_for_write(work_id, anchor)?;
        let note = validate_bookmark_note(note)?;
        let tx = self
            .conn
            .unchecked_transaction()
            .map_err(|e| format!("begin add bookmark: {e}"))?;
        ensure_revision_owner(&tx, work_id, anchor.revision_id)?;
        validate_anchor_block(&tx, anchor)?;
        ensure_table_has_room(&tx, "bookmark", MAX_BOOKMARKS, "too many bookmarks")?;
        let before = backup_text_bytes(&tx)?;
        tx.execute(
            "INSERT INTO bookmark(work_id, revision_id, ordinal, text_hash, utf16_offset, lead, note, created_at)
             VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)",
            params![
                work_id,
                anchor.revision_id,
                anchor.ordinal,
                anchor.text_hash,
                anchor.utf16_offset,
                anchor.lead,
                note,
                now_seconds()
            ],
        )
        .map_err(|e| format!("add bookmark: {e}"))?;
        let id = tx.last_insert_rowid();
        ensure_metadata_text_budget(&tx, before)?;
        tx.commit()
            .map_err(|e| format!("commit add bookmark: {e}"))?;
        Ok(id)
    }

    pub fn list_bookmarks(&self, work_id: &str) -> Result<Vec<BookmarkRow>, String> {
        struct StoredBookmark {
            id: i64,
            revision_id: i64,
            ordinal: i64,
            text_hash: String,
            utf16_offset: i64,
            lead: String,
            note: Option<String>,
            created_at: i64,
            text: Option<String>,
            chapter_index: Option<i64>,
            chapter_title: Option<String>,
        }
        let stored = {
            let mut stmt = self
                .conn
                .prepare(
                    "SELECT k.id, k.revision_id, k.ordinal, k.text_hash, k.utf16_offset,
                            k.lead, k.note, k.created_at, b.text, b.chapter_index, c.title
                     FROM bookmark k
                     LEFT JOIN block b ON b.revision_id = k.revision_id AND b.ordinal = k.ordinal
                     LEFT JOIN chapter c ON c.revision_id = k.revision_id AND c.idx = b.chapter_index
                     WHERE k.work_id = ?1
                     ORDER BY k.ordinal, k.id",
                )
                .map_err(|e| format!("prepare bookmarks: {e}"))?;
            let rows = stmt
                .query_map(params![work_id], |row| {
                    Ok(StoredBookmark {
                        id: row.get(0)?,
                        revision_id: row.get(1)?,
                        ordinal: row.get(2)?,
                        text_hash: row.get(3)?,
                        utf16_offset: row.get(4)?,
                        lead: row.get(5)?,
                        note: row.get(6)?,
                        created_at: row.get(7)?,
                        text: row.get(8)?,
                        chapter_index: row.get(9)?,
                        chapter_title: row.get(10)?,
                    })
                })
                .map_err(|e| format!("query bookmarks: {e}"))?;
            rows.collect::<Result<Vec<_>, _>>()
                .map_err(|e| format!("read bookmarks: {e}"))?
        };
        let current_revision = self.current_revision(work_id)?;
        let mut bookmarks = Vec::with_capacity(stored.len());
        for row in stored {
            let anchor = Anchor {
                revision_id: row.revision_id,
                ordinal: row.ordinal,
                text_hash: row.text_hash,
                utf16_offset: row.utf16_offset,
                lead: row.lead,
            };
            let (text, chapter_index, chapter_title) = match row.text {
                Some(text) => (
                    Some(text),
                    row.chapter_index.unwrap_or(0),
                    row.chapter_title.unwrap_or_default(),
                ),
                None => match current_revision {
                    Some(revision_id) => {
                        let located = locate_on_conn(&self.conn, revision_id, &anchor)?;
                        if located.resolution == Resolution::NotFound {
                            (None, 0, String::new())
                        } else {
                            let text: Option<String> = self
                                .conn
                                .query_row(
                                    "SELECT text FROM block WHERE revision_id = ?1 AND ordinal = ?2",
                                    params![revision_id, located.ordinal],
                                    |r| r.get(0),
                                )
                                .optional()
                                .map_err(|e| format!("read fallback bookmark text: {e}"))?;
                            let chapter: Option<(i64, String)> = self
                                .conn
                                .query_row(
                                    "SELECT idx, title FROM chapter
                                     WHERE revision_id = ?1 AND first_ordinal <= ?2
                                     ORDER BY first_ordinal DESC LIMIT 1",
                                    params![revision_id, located.ordinal],
                                    |r| Ok((r.get(0)?, r.get(1)?)),
                                )
                                .optional()
                                .map_err(|e| format!("read fallback bookmark chapter: {e}"))?;
                            let (index, title) = chapter.unwrap_or((0, String::new()));
                            (text, index, title)
                        }
                    }
                    None => (None, 0, String::new()),
                },
            };
            let snippet = text
                .map(|t| t.chars().take(120).collect::<String>())
                .unwrap_or_default();
            bookmarks.push(BookmarkRow {
                id: row.id,
                work_id: work_id.to_string(),
                anchor,
                note: row.note,
                snippet,
                chapter_index,
                chapter_title,
                created_at: row.created_at,
            });
        }
        Ok(bookmarks)
    }

    pub fn delete_bookmark(&self, id: i64) -> Result<(), String> {
        self.conn
            .execute("DELETE FROM bookmark WHERE id = ?1", params![id])
            .map_err(|e| format!("delete bookmark: {e}"))?;
        Ok(())
    }

    /// Replaces a bookmark's note. An empty note clears it.
    pub fn update_bookmark(&self, id: i64, note: Option<&str>) -> Result<(), String> {
        let cleaned = validate_bookmark_note(note)?;
        let tx = self
            .conn
            .unchecked_transaction()
            .map_err(|e| format!("begin update bookmark: {e}"))?;
        let before = backup_text_bytes(&tx)?;
        tx.execute(
            "UPDATE bookmark SET note = ?2 WHERE id = ?1",
            params![id, cleaned],
        )
        .map_err(|e| format!("update bookmark: {e}"))?;
        ensure_metadata_text_budget(&tx, before)?;
        tx.commit()
            .map_err(|e| format!("commit update bookmark: {e}"))
    }

    /// Empties the reading history and returns how many entries were removed.
    /// Saved works, bookmarks and reading positions are untouched.
    pub fn clear_history(&self) -> Result<i64, String> {
        let removed = self
            .conn
            .execute("DELETE FROM history", [])
            .map_err(|e| format!("clear history: {e}"))?;
        Ok(removed as i64)
    }

    /// Counts what is stored locally, for the privacy and storage screen.
    pub fn storage_stats(&self) -> Result<StorageStats, String> {
        let count = |sql: &str| -> Result<i64, String> {
            self.conn
                .query_row(sql, [], |row| row.get(0))
                .map_err(|e| format!("count for storage stats: {e}"))
        };
        let db_bytes = std::fs::metadata(&self.path)
            .map(|m| m.len() as i64)
            .unwrap_or(0);
        let wal_bytes = std::fs::metadata(format!("{}-wal", self.path))
            .map(|m| m.len() as i64)
            .unwrap_or(0);
        Ok(StorageStats {
            works: count("SELECT COUNT(*) FROM work")?,
            blocks: count("SELECT COUNT(*) FROM block")?,
            bookmarks: count("SELECT COUNT(*) FROM bookmark")?,
            saved_works: count("SELECT COUNT(*) FROM saved")?,
            history_entries: count("SELECT COUNT(*) FROM history")?,
            positions: count("SELECT COUNT(*) FROM reading_position")?,
            db_bytes: db_bytes + wal_bytes,
        })
    }

    pub fn set_saved(&self, work_id: &str, saved: bool) -> Result<(), String> {
        validate_work_id(work_id, "work id")?;
        if saved {
            let tx = self
                .conn
                .unchecked_transaction()
                .map_err(|e| format!("begin save work: {e}"))?;
            let exists: bool = tx
                .query_row(
                    "SELECT EXISTS(SELECT 1 FROM saved WHERE work_id = ?1)",
                    params![work_id],
                    |r| r.get(0),
                )
                .map_err(|e| format!("check saved work: {e}"))?;
            if !exists {
                ensure_table_has_room(&tx, "saved", MAX_SAVED, "too many saved works")?;
            }
            let before = backup_text_bytes(&tx)?;
            tx.execute(
                "INSERT INTO saved(work_id, created_at) VALUES (?1, ?2)
                 ON CONFLICT(work_id) DO NOTHING",
                params![work_id, now_seconds()],
            )
            .map_err(|e| format!("save work: {e}"))?;
            ensure_metadata_text_budget(&tx, before)?;
            tx.commit().map_err(|e| format!("commit save work: {e}"))?;
        } else {
            self.conn
                .execute("DELETE FROM saved WHERE work_id = ?1", params![work_id])
                .map_err(|e| format!("unsave work: {e}"))?;
        }
        Ok(())
    }

    pub fn is_saved(&self, work_id: &str) -> Result<bool, String> {
        self.conn
            .query_row(
                "SELECT 1 FROM saved WHERE work_id = ?1",
                params![work_id],
                |_| Ok(true),
            )
            .optional()
            .map(|v| v.is_some())
            .map_err(|e| format!("read saved: {e}"))
    }

    pub fn touch_history(&self, work_id: &str) -> Result<(), String> {
        validate_work_id(work_id, "work id")?;
        let tx = self
            .conn
            .unchecked_transaction()
            .map_err(|e| format!("begin touch history: {e}"))?;
        let exists: bool = tx
            .query_row(
                "SELECT EXISTS(SELECT 1 FROM history WHERE work_id = ?1)",
                params![work_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("check history: {e}"))?;
        if !exists {
            ensure_table_has_room(&tx, "history", MAX_HISTORY, "too many history entries")?;
        }
        let before = backup_text_bytes(&tx)?;
        tx.execute(
            "INSERT INTO history(work_id, last_access) VALUES (?1, ?2)
             ON CONFLICT(work_id) DO UPDATE SET last_access = excluded.last_access",
            params![work_id, now_seconds()],
        )
        .map_err(|e| format!("touch history: {e}"))?;
        ensure_metadata_text_budget(&tx, before)?;
        tx.commit()
            .map_err(|e| format!("commit touch history: {e}"))
    }

    pub fn search_local(
        &self,
        work_id: &str,
        query: &str,
        limit: i64,
    ) -> Result<Vec<SearchRow>, String> {
        let Some((phrase, limit)) = search_phrase(query, limit)? else {
            return Ok(Vec::new());
        };
        let mut stmt = self
            .conn
            .prepare(
                "SELECT ordinal, snippet(block_fts, 0, '', '', '...', 14)
                 FROM block_fts WHERE block_fts MATCH ?1 AND work_id = ?2 LIMIT ?3",
            )
            .map_err(|e| format!("prepare search: {e}"))?;
        let rows = stmt
            .query_map(params![phrase, work_id, limit], |row| {
                Ok(SearchRow {
                    ordinal: row.get(0)?,
                    snippet: row.get(1)?,
                })
            })
            .map_err(|e| format!("query search: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read search: {e}"))
    }

    // ---- private local lists ----

    pub fn list_lists(&self) -> Result<Vec<ListRow>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT l.id, l.name, l.position, l.created_at,
                        (SELECT COUNT(*) FROM local_list_item i WHERE i.list_id = l.id)
                 FROM local_list l ORDER BY l.position ASC, l.id ASC",
            )
            .map_err(|e| format!("prepare list_lists: {e}"))?;
        let rows = stmt
            .query_map([], |row| {
                Ok(ListRow {
                    id: row.get(0)?,
                    name: row.get(1)?,
                    position: row.get(2)?,
                    created_at: row.get(3)?,
                    item_count: row.get(4)?,
                })
            })
            .map_err(|e| format!("query list_lists: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read list_lists: {e}"))
    }

    pub fn create_list(&self, name: &str) -> Result<i64, String> {
        let name = validate_list_name(name)?;
        let tx = self
            .conn
            .unchecked_transaction()
            .map_err(|e| format!("begin create list: {e}"))?;
        ensure_table_has_room(&tx, "local_list", MAX_LISTS, "too many lists")?;
        let next: i64 = tx
            .query_row(
                "SELECT COALESCE(MAX(position), -1) + 1 FROM local_list",
                [],
                |r| r.get(0),
            )
            .map_err(|e| format!("read list position: {e}"))?;
        let before = backup_text_bytes(&tx)?;
        tx.execute(
            "INSERT INTO local_list(name, position, created_at) VALUES (?1, ?2, ?3)",
            params![name, next, now_seconds()],
        )
        .map_err(|e| format!("create list: {e}"))?;
        let id = tx.last_insert_rowid();
        ensure_metadata_text_budget(&tx, before)?;
        tx.commit()
            .map_err(|e| format!("commit create list: {e}"))?;
        Ok(id)
    }

    pub fn rename_list(&self, id: i64, name: &str) -> Result<(), String> {
        let name = validate_list_name(name)?;
        let tx = self
            .conn
            .unchecked_transaction()
            .map_err(|e| format!("begin rename list: {e}"))?;
        let before = backup_text_bytes(&tx)?;
        tx.execute(
            "UPDATE local_list SET name = ?2 WHERE id = ?1",
            params![id, name],
        )
        .map_err(|e| format!("rename list: {e}"))?;
        ensure_metadata_text_budget(&tx, before)?;
        tx.commit().map_err(|e| format!("commit rename list: {e}"))
    }

    pub fn delete_list(&self, id: i64) -> Result<(), String> {
        self.conn
            .execute("DELETE FROM local_list WHERE id = ?1", params![id])
            .map_err(|e| format!("delete list: {e}"))?;
        Ok(())
    }

    /// Moves a list to a new index and renumbers the rest, so the order stays dense.
    pub fn move_list(&self, id: i64, position: i64) -> Result<(), String> {
        let tx = self
            .conn
            .unchecked_transaction()
            .map_err(|e| format!("begin move list: {e}"))?;
        let mut ids: Vec<i64> = Vec::new();
        {
            let mut stmt = tx
                .prepare("SELECT id FROM local_list ORDER BY position ASC, id ASC")
                .map_err(|e| format!("prepare list order: {e}"))?;
            let rows = stmt
                .query_map([], |row| row.get(0))
                .map_err(|e| format!("query list order: {e}"))?;
            for row in rows {
                ids.push(row.map_err(|e| format!("read list order: {e}"))?);
            }
        }
        ids.retain(|other| *other != id);
        let target = (position.max(0) as usize).min(ids.len());
        ids.insert(target, id);
        for (index, list_id) in ids.iter().enumerate() {
            tx.execute(
                "UPDATE local_list SET position = ?2 WHERE id = ?1",
                params![list_id, index as i64],
            )
            .map_err(|e| format!("renumber lists: {e}"))?;
        }
        tx.commit().map_err(|e| format!("commit move list: {e}"))?;
        Ok(())
    }

    /// Adds a work to a list. Returns false when the pair already exists, so a
    /// duplicate is rejected instead of being silently accepted.
    pub fn add_to_list(&self, list_id: i64, work_id: &str) -> Result<bool, String> {
        validate_work_id(work_id, "work id")?;
        let tx = self
            .conn
            .unchecked_transaction()
            .map_err(|e| format!("begin add to list: {e}"))?;
        let exists: bool = tx
            .query_row(
                "SELECT EXISTS(
                   SELECT 1 FROM local_list_item WHERE list_id = ?1 AND work_id = ?2
                 )",
                params![list_id, work_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("check list item: {e}"))?;
        if exists {
            tx.commit()
                .map_err(|e| format!("commit add to list: {e}"))?;
            return Ok(false);
        }
        ensure_table_has_room(
            &tx,
            "local_list_item",
            MAX_LIST_ITEMS,
            "too many list items",
        )?;
        let next: i64 = tx
            .query_row(
                "SELECT COALESCE(MAX(position), -1) + 1 FROM local_list_item WHERE list_id = ?1",
                params![list_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("read item position: {e}"))?;
        let before = backup_text_bytes(&tx)?;
        let inserted = tx
            .execute(
                "INSERT INTO local_list_item(list_id, work_id, position, added_at)
                 VALUES (?1, ?2, ?3, ?4) ON CONFLICT(list_id, work_id) DO NOTHING",
                params![list_id, work_id, next, now_seconds()],
            )
            .map_err(|e| format!("add to list: {e}"))?;
        ensure_metadata_text_budget(&tx, before)?;
        tx.commit()
            .map_err(|e| format!("commit add to list: {e}"))?;
        Ok(inserted > 0)
    }

    pub fn remove_from_list(&self, list_id: i64, work_id: &str) -> Result<(), String> {
        self.conn
            .execute(
                "DELETE FROM local_list_item WHERE list_id = ?1 AND work_id = ?2",
                params![list_id, work_id],
            )
            .map_err(|e| format!("remove from list: {e}"))?;
        Ok(())
    }

    /// Works in one list, in the order they were added.
    pub fn list_items(&self, list_id: i64) -> Result<Vec<WorkRow>, String> {
        self.works_where(
            "JOIN local_list_item i ON i.work_id = w.id WHERE i.list_id = ?1",
            "i.position ASC",
            &[&list_id],
        )
    }

    /// Full-text search across every stored work, for the offline screen.
    pub fn search_all(&self, query: &str, limit: i64) -> Result<Vec<GlobalHit>, String> {
        let Some((phrase, limit)) = search_phrase(query, limit)? else {
            return Ok(Vec::new());
        };
        let mut stmt = self
            .conn
            .prepare(
                "SELECT f.work_id, w.title, f.ordinal, snippet(block_fts, 0, '', '', '...', 14)
                 FROM block_fts f JOIN work w ON w.id = f.work_id
                 WHERE block_fts MATCH ?1
                   AND (w.source_id IS NULL OR EXISTS(SELECT 1 FROM downloaded_revision d WHERE d.work_id = w.id AND d.revision_id = f.revision_id))
                 ORDER BY w.title COLLATE NOCASE ASC, f.ordinal ASC LIMIT ?2",
            )
            .map_err(|e| format!("prepare search all: {e}"))?;
        let rows = stmt
            .query_map(params![phrase, limit], |row| {
                Ok(GlobalHit {
                    work_id: row.get(0)?,
                    work_title: row.get(1)?,
                    ordinal: row.get(2)?,
                    snippet: row.get(3)?,
                })
            })
            .map_err(|e| format!("query search all: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read search all: {e}"))
    }

    /// Builds an anchor for a block, for callers that already hold its text.
    pub fn anchor_for_block(
        &self,
        revision_id: i64,
        ordinal: i64,
        utf16_offset: i64,
    ) -> Result<Option<Anchor>, String> {
        match self.block_at(revision_id, ordinal)? {
            Some((text, _)) if (0..=utf16_len(&text)).contains(&utf16_offset) => {
                Ok(Some(anchor_for(revision_id, ordinal, &text, utf16_offset)))
            }
            Some(_) => Ok(None),
            None => Ok(None),
        }
    }
}

fn block_at_conn(
    conn: &Connection,
    revision_id: i64,
    ordinal: i64,
) -> Result<Option<(String, String)>, String> {
    conn.query_row(
        "SELECT text, text_hash FROM block WHERE revision_id = ?1 AND ordinal = ?2",
        params![revision_id, ordinal],
        |r| Ok((r.get(0)?, r.get(1)?)),
    )
    .optional()
    .map_err(|e| format!("read block at {ordinal}: {e}"))
}

fn locate_on_conn(conn: &Connection, revision_id: i64, anchor: &Anchor) -> Result<Located, String> {
    if let Some((text, hash)) = block_at_conn(conn, revision_id, anchor.ordinal)? {
        let length = utf16_len(&text);
        if hash == anchor.text_hash {
            let offset = anchor.utf16_offset.clamp(0, length);
            let resolution = if offset == anchor.utf16_offset {
                Resolution::Exact
            } else {
                Resolution::Clamped
            };
            return Ok(Located {
                ordinal: anchor.ordinal,
                offset,
                resolution,
                block_length: length,
            });
        }
    }

    let by_hash: Option<(i64, String)> = conn
        .query_row(
            "SELECT ordinal, text FROM block WHERE revision_id = ?1 AND text_hash = ?2
             ORDER BY ABS(ordinal - ?3) LIMIT 1",
            params![revision_id, anchor.text_hash, anchor.ordinal],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )
        .optional()
        .map_err(|e| format!("locate by hash: {e}"))?;
    if let Some((ordinal, text)) = by_hash {
        let length = utf16_len(&text);
        return Ok(Located {
            ordinal,
            offset: anchor.utf16_offset.clamp(0, length),
            resolution: Resolution::Moved,
            block_length: length,
        });
    }

    if !anchor.lead.is_empty() {
        let by_lead: Option<(i64, String)> = conn
            .query_row(
                "SELECT ordinal, text FROM block
                 WHERE revision_id = ?1 AND substr(text, 1, length(?2)) = ?2
                 ORDER BY ABS(ordinal - ?3) LIMIT 1",
                params![revision_id, anchor.lead, anchor.ordinal],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .optional()
            .map_err(|e| format!("locate by lead: {e}"))?;
        if let Some((ordinal, text)) = by_lead {
            let length = utf16_len(&text);
            return Ok(Located {
                ordinal,
                offset: anchor.utf16_offset.clamp(0, length),
                resolution: Resolution::Moved,
                block_length: length,
            });
        }
    }

    let nearest: Option<(i64, String)> = conn
        .query_row(
            "SELECT ordinal, text FROM block WHERE revision_id = ?1
             ORDER BY ABS(ordinal - ?2) LIMIT 1",
            params![revision_id, anchor.ordinal],
            |r| Ok((r.get(0)?, r.get(1)?)),
        )
        .optional()
        .map_err(|e| format!("locate nearest: {e}"))?;
    match nearest {
        Some((ordinal, text)) => {
            let length = utf16_len(&text);
            Ok(Located {
                ordinal,
                offset: anchor.utf16_offset.clamp(0, length),
                resolution: Resolution::Clamped,
                block_length: length,
            })
        }
        None => Ok(Located {
            ordinal: 0,
            offset: 0,
            resolution: Resolution::NotFound,
            block_length: 0,
        }),
    }
}

fn cleanup_inactive_work_bodies(conn: &Connection, work_id: &str) -> Result<(), String> {
    conn.execute(
        "DELETE FROM block_fts
         WHERE revision_id IN (SELECT id FROM revision WHERE work_id = ?1 AND is_current = 0)",
        params![work_id],
    )
    .map_err(|e| format!("cleanup inactive fts: {e}"))?;
    conn.execute(
        "DELETE FROM chapter
         WHERE revision_id IN (SELECT id FROM revision WHERE work_id = ?1 AND is_current = 0)",
        params![work_id],
    )
    .map_err(|e| format!("cleanup inactive chapters: {e}"))?;
    conn.execute(
        "DELETE FROM block
         WHERE revision_id IN (SELECT id FROM revision WHERE work_id = ?1 AND is_current = 0)",
        params![work_id],
    )
    .map_err(|e| format!("cleanup inactive blocks: {e}"))?;
    Ok(())
}

fn resolve_backup_work_revisions(
    conn: &Connection,
    backup: &LocalMetadataBackup,
    include_backup_downloads: bool,
) -> Result<BackupWorkRevisions, String> {
    let mut revisions: HashMap<String, Option<i64>> = HashMap::new();
    let mut available_works = 0usize;
    let mut unavailable_works = 0usize;
    let backup_downloaded_ids: std::collections::HashSet<&str> = if include_backup_downloads {
        backup
            .downloaded_works
            .iter()
            .map(|work| work.work_id.as_str())
            .collect()
    } else {
        std::collections::HashSet::new()
    };
    let work_ids = backup
        .history
        .iter()
        .map(|entry| entry.work_id.as_str())
        .chain(backup.positions.iter().map(|entry| entry.work_id.as_str()))
        .chain(backup.bookmarks.iter().map(|entry| entry.work_id.as_str()))
        .chain(backup.saved.iter().map(|entry| entry.work_id.as_str()))
        .chain(
            backup
                .lists
                .iter()
                .flat_map(|list| list.items.iter().map(|item| item.work_id.as_str())),
        );
    for work_id in work_ids {
        if revisions.contains_key(work_id) {
            continue;
        }
        let rev: Option<i64> = conn
            .query_row(
                "SELECT r.id FROM work w
                 JOIN revision r ON r.work_id = w.id AND r.is_current = 1
                 WHERE w.id = ?1
                 ORDER BY r.ordinal DESC LIMIT 1",
                params![work_id],
                |row| row.get(0),
            )
            .optional()
            .map_err(|_| "could not read local work state".to_string())?;
        if rev.is_some() || backup_downloaded_ids.contains(work_id) {
            available_works += 1;
            revisions.insert(work_id.to_string(), rev.or(Some(0)));
        } else {
            unavailable_works += 1;
            revisions.insert(work_id.to_string(), None);
        }
    }
    Ok((revisions, available_works, unavailable_works))
}

fn count_skipped_entries(
    backup: &LocalMetadataBackup,
    revisions: &HashMap<String, Option<i64>>,
) -> SkippedEntryCounts {
    let missing = |work_id: &str| revisions.get(work_id).copied().flatten().is_none();
    let skipped_history = backup
        .history
        .iter()
        .filter(|e| missing(&e.work_id))
        .count();
    let skipped_positions = backup
        .positions
        .iter()
        .filter(|e| missing(&e.work_id))
        .count();
    let skipped_bookmarks = backup
        .bookmarks
        .iter()
        .filter(|e| missing(&e.work_id))
        .count();
    let skipped_saved = backup.saved.iter().filter(|e| missing(&e.work_id)).count();
    let skipped_list_items = backup
        .lists
        .iter()
        .flat_map(|list| list.items.iter())
        .filter(|item| missing(&item.work_id))
        .count();
    (
        skipped_history,
        skipped_positions,
        skipped_bookmarks,
        skipped_saved,
        skipped_list_items,
    )
}

fn resolve_anchor_in_conn(
    conn: &Connection,
    revision_id: i64,
    ordinal: i64,
    text_hash: &str,
    utf16_offset: i64,
) -> Result<ResolvedAnchor, String> {
    let probe = Anchor {
        revision_id,
        ordinal,
        text_hash: text_hash.to_string(),
        utf16_offset,
        lead: String::new(),
    };
    let located = locate_on_conn(conn, revision_id, &probe)?;
    if located.resolution == Resolution::NotFound {
        return Ok((ordinal, text_hash.to_string(), utf16_offset, String::new()));
    }
    match block_at_conn(conn, revision_id, located.ordinal)? {
        Some((text, resolved_hash)) => {
            Ok((located.ordinal, resolved_hash, located.offset, lead(&text)))
        }
        None => Ok((ordinal, text_hash.to_string(), utf16_offset, String::new())),
    }
}
