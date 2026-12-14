//! Local storage: works, revisions, blocks, chapters, anchors, bookmarks and
//! search. One SQLite database with WAL and FTS5, forward-only migrations.

use std::collections::HashMap;

use rusqlite::{params, Connection, OptionalExtension, TransactionBehavior};
use serde::{Deserialize, Serialize};

use crate::anchor::{anchor_for, lead, text_hash, utf16_len, Anchor, Located, Resolution};
use crate::backup::{
    self, BackupExport, BookmarkEntry, HistoryEntry, LocalList, LocalListItem, LocalMetadataBackup,
    PositionEntry, RestorePreview, RestoreSummary, SavedEntry, BACKUP_FORMAT, BACKUP_VERSION,
    MAX_BACKUP_BYTES, MAX_BOOKMARKS, MAX_HISTORY, MAX_LISTS, MAX_LIST_ITEMS, MAX_NAME_BYTES,
    MAX_NOTE_BYTES, MAX_POSITIONS, MAX_SAVED, MAX_TEXT_HASH_BYTES, MAX_WORK_ID_BYTES,
};
use crate::blocks::split_long_paragraph;

mod download;
pub use download::{DownloadJob, DownloadSpec, StagedPart};

pub const SCHEMA_VERSION: i64 = 5;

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
     ORDER BY c.first_ordinal DESC LIMIT 1)";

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

#[derive(Debug, Clone, Serialize)]
pub struct ReaderManifest {
    #[serde(rename = "workId")]
    pub work_id: String,
    #[serde(rename = "revisionId")]
    pub revision_id: i64,
    #[serde(rename = "blockCount")]
    pub block_count: i64,
    pub chapters: Vec<ChapterRow>,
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

fn backup_text_bytes(tx: &rusqlite::Transaction<'_>) -> Result<i64, String> {
    let bytes: i64 = tx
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
            version: BACKUP_VERSION,
            exported_at_millis: now_millis(),
            history,
            positions,
            bookmarks,
            saved,
            lists,
        };
        backup::validate_metadata(&snapshot)
            .map_err(|_| "local backup metadata is invalid".to_string())?;
        tx.commit()
            .map_err(|_| "could not read local backup metadata".to_string())?;
        Ok(snapshot)
    }

    /// Exports bounded, metadata-only local reading state as UTF-8 JSON and
    /// reports the count of any separately downloaded works whose story text is
    /// excluded.
    pub fn export_local_metadata_backup(&mut self) -> Result<BackupExport, String> {
        let snapshot = self.local_metadata_snapshot()?;
        let preview = backup::preview_for(&snapshot);
        let excluded_count: i64 = self
            .conn
            .query_row("SELECT COUNT(*) FROM downloaded_revision", [], |row| {
                row.get(0)
            })
            .map_err(|_| "could not read local backup metadata".to_string())?;
        let excluded_downloaded_works = usize::try_from(excluded_count)
            .map_err(|_| "could not read local backup metadata".to_string())?;
        let bytes = backup::encode(&snapshot)?;
        let backup_json =
            String::from_utf8(bytes).map_err(|_| "could not encode backup".to_string())?;
        Ok(BackupExport {
            backup_json,
            preview,
            excluded_downloaded_works,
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
        let (revisions, available_works, unavailable_works) =
            resolve_backup_work_revisions(&tx, &backup)?;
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

    /// Validates and atomically replaces local reading metadata (history,
    /// positions, bookmarks, saved flags, and local lists). Entries for works
    /// not present in the local store are skipped without dangling rows, and
    /// any failure rolls back without altering current storage.
    pub fn restore_local_metadata_backup(
        &mut self,
        bytes: &[u8],
    ) -> Result<RestoreSummary, String> {
        let (backup, _) = backup::validate_and_preview(bytes)?;
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|_| "could not restore local backup".to_string())?;

        let (revisions, _, unavailable_works) = resolve_backup_work_revisions(&tx, &backup)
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
            unavailable_works,
            skipped_history_count,
            skipped_position_count,
            skipped_bookmark_count,
            skipped_saved_count,
            skipped_list_item_count,
            story_text_included: false,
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

    fn meta_set(&self, key: &str, value: &str) -> Result<(), String> {
        self.conn
            .execute(
                "INSERT INTO meta(key, value) VALUES (?1, ?2)
                 ON CONFLICT(key) DO UPDATE SET value = excluded.value",
                params![key, value],
            )
            .map_err(|e| format!("write meta {key}: {e}"))?;
        Ok(())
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
            let existing: Option<(i64, String, String, String, String, String, i64, i64)> = tx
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

    pub fn list_works(&self, collection: &str) -> Result<Vec<WorkRow>, String> {
        match collection {
            "history" => {
                self.works_where("WHERE h.last_access IS NOT NULL", "h.last_access DESC", &[])
            }
            "saved" => {
                self.works_where("JOIN saved s ON s.work_id = w.id", "s.created_at DESC", &[])
            }
            // Ready offline: the work has a current revision with stored text.
            "offline" => self.works_where(
                "WHERE (SELECT COUNT(*) FROM block b WHERE b.revision_id = r.id) > 0",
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
        Ok(Some(ReaderManifest {
            work_id: work_id.to_string(),
            revision_id,
            block_count,
            chapters: self.chapters(revision_id)?,
        }))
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
        self.conn
            .execute(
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
        Ok(())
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
        self.conn
            .execute(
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
        Ok(self.conn.last_insert_rowid())
    }

    pub fn list_bookmarks(&self, work_id: &str) -> Result<Vec<BookmarkRow>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT k.id, k.work_id, k.revision_id, k.ordinal, k.text_hash, k.utf16_offset,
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
                let text: Option<String> = row.get(9)?;
                let snippet = text
                    .map(|t| t.chars().take(120).collect::<String>())
                    .unwrap_or_default();
                Ok(BookmarkRow {
                    id: row.get(0)?,
                    work_id: row.get(1)?,
                    anchor: Anchor {
                        revision_id: row.get(2)?,
                        ordinal: row.get(3)?,
                        text_hash: row.get(4)?,
                        utf16_offset: row.get(5)?,
                        lead: row.get(6)?,
                    },
                    note: row.get(7)?,
                    snippet,
                    chapter_index: row.get::<_, Option<i64>>(10)?.unwrap_or(0),
                    chapter_title: row.get::<_, Option<String>>(11)?.unwrap_or_default(),
                    created_at: row.get(8)?,
                })
            })
            .map_err(|e| format!("query bookmarks: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read bookmarks: {e}"))
    }

    pub fn delete_bookmark(&self, id: i64) -> Result<(), String> {
        self.conn
            .execute("DELETE FROM bookmark WHERE id = ?1", params![id])
            .map_err(|e| format!("delete bookmark: {e}"))?;
        Ok(())
    }

    /// Replaces a bookmark's note. An empty note clears it.
    pub fn update_bookmark(&self, id: i64, note: Option<&str>) -> Result<(), String> {
        let cleaned = note.map(str::trim).filter(|text| !text.is_empty());
        self.conn
            .execute(
                "UPDATE bookmark SET note = ?2 WHERE id = ?1",
                params![id, cleaned],
            )
            .map_err(|e| format!("update bookmark: {e}"))?;
        Ok(())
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
        if saved {
            self.conn
                .execute(
                    "INSERT INTO saved(work_id, created_at) VALUES (?1, ?2)
                     ON CONFLICT(work_id) DO NOTHING",
                    params![work_id, now_seconds()],
                )
                .map_err(|e| format!("save work: {e}"))?;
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
        self.conn
            .execute(
                "INSERT INTO history(work_id, last_access) VALUES (?1, ?2)
                 ON CONFLICT(work_id) DO UPDATE SET last_access = excluded.last_access",
                params![work_id, now_seconds()],
            )
            .map_err(|e| format!("touch history: {e}"))?;
        Ok(())
    }

    pub fn search_local(
        &self,
        work_id: &str,
        query: &str,
        limit: i64,
    ) -> Result<Vec<SearchRow>, String> {
        let trimmed = query.trim().replace('"', "");
        if trimmed.is_empty() {
            return Ok(Vec::new());
        }
        let mut stmt = self
            .conn
            .prepare(
                "SELECT ordinal, snippet(block_fts, 0, '', '', '...', 14)
                 FROM block_fts WHERE block_fts MATCH ?1 AND work_id = ?2 LIMIT ?3",
            )
            .map_err(|e| format!("prepare search: {e}"))?;
        let rows = stmt
            .query_map(params![format!("\"{trimmed}\""), work_id, limit], |row| {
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
        let name = name.trim();
        if name.is_empty() {
            return Err("a list needs a name".to_string());
        }
        let next: i64 = self
            .conn
            .query_row(
                "SELECT COALESCE(MAX(position), -1) + 1 FROM local_list",
                [],
                |r| r.get(0),
            )
            .map_err(|e| format!("read list position: {e}"))?;
        self.conn
            .execute(
                "INSERT INTO local_list(name, position, created_at) VALUES (?1, ?2, ?3)",
                params![name, next, now_seconds()],
            )
            .map_err(|e| format!("create list: {e}"))?;
        Ok(self.conn.last_insert_rowid())
    }

    pub fn rename_list(&self, id: i64, name: &str) -> Result<(), String> {
        let name = name.trim();
        if name.is_empty() {
            return Err("a list needs a name".to_string());
        }
        self.conn
            .execute(
                "UPDATE local_list SET name = ?2 WHERE id = ?1",
                params![id, name],
            )
            .map_err(|e| format!("rename list: {e}"))?;
        Ok(())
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
        let next: i64 = self
            .conn
            .query_row(
                "SELECT COALESCE(MAX(position), -1) + 1 FROM local_list_item WHERE list_id = ?1",
                params![list_id],
                |r| r.get(0),
            )
            .map_err(|e| format!("read item position: {e}"))?;
        let inserted = self
            .conn
            .execute(
                "INSERT INTO local_list_item(list_id, work_id, position, added_at)
                 VALUES (?1, ?2, ?3, ?4) ON CONFLICT(list_id, work_id) DO NOTHING",
                params![list_id, work_id, next, now_seconds()],
            )
            .map_err(|e| format!("add to list: {e}"))?;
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
        let trimmed = query.trim().replace('"', "");
        if trimmed.is_empty() {
            return Ok(Vec::new());
        }
        let mut stmt = self
            .conn
            .prepare(
                "SELECT f.work_id, w.title, f.ordinal, snippet(block_fts, 0, '', '', '...', 14)
                 FROM block_fts f JOIN work w ON w.id = f.work_id
                 WHERE block_fts MATCH ?1
                 ORDER BY w.title COLLATE NOCASE ASC, f.ordinal ASC LIMIT ?2",
            )
            .map_err(|e| format!("prepare search all: {e}"))?;
        let rows = stmt
            .query_map(params![format!("\"{trimmed}\""), limit], |row| {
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
                "SELECT ordinal, text FROM block WHERE revision_id = ?1 AND text LIKE ?2
                 ORDER BY ABS(ordinal - ?3) LIMIT 1",
                params![revision_id, format!("{}%", anchor.lead), anchor.ordinal],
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

fn resolve_backup_work_revisions(
    conn: &Connection,
    backup: &LocalMetadataBackup,
) -> Result<(HashMap<String, Option<i64>>, usize, usize), String> {
    let mut revisions: HashMap<String, Option<i64>> = HashMap::new();
    let mut available_works = 0usize;
    let mut unavailable_works = 0usize;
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
        if rev.is_some() {
            available_works += 1;
        } else {
            unavailable_works += 1;
        }
        revisions.insert(work_id.to_string(), rev);
    }
    Ok((revisions, available_works, unavailable_works))
}

fn count_skipped_entries(
    backup: &LocalMetadataBackup,
    revisions: &HashMap<String, Option<i64>>,
) -> (usize, usize, usize, usize, usize) {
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
) -> Result<(i64, String, i64, String), String> {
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
