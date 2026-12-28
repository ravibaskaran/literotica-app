//! Local reader metadata: bounded jump history, highlights/notes and opt-in
//! active reading sessions. Nothing here stores story prose, credentials,
//! private website responses or analytics; ranges hold offsets and user notes.

use rusqlite::{params, Connection, OptionalExtension, TransactionBehavior};
use serde::{Deserialize, Serialize};

use super::{now_seconds, revision_owner, Store};
use crate::anchor::{utf16_len, Anchor};
use crate::backup::{MAX_TEXT_HASH_BYTES, MAX_WORK_ID_BYTES};

pub const MAX_READING_JUMPS_PER_WORK: i64 = 20;
pub const MAX_HIGHLIGHT_NOTE_CHARS: usize = 4000;
pub const MAX_HIGHLIGHT_COLOR_BYTES: usize = 32;
pub const MAX_SESSION_ID_BYTES: usize = 80;

const MAX_ANCHOR_LEAD_CHARS: usize = 48;
const MAX_ANCHOR_ORDINAL: i64 = crate::backup::MAX_WORK_BLOCKS as i64;
const MAX_ANCHOR_OFFSET: i64 = crate::backup::MAX_BLOCK_TEXT_BYTES as i64;
const MAX_SESSION_ACTIVE_MS: i64 = 7 * 24 * 60 * 60 * 1000;
const MAX_SESSION_WORDS_ESTIMATE: i64 = 10_000_000;
const MAX_SESSION_TIMESTAMP: i64 = 253_402_300_799_999;
const MAX_JUMP_LABEL_BYTES: usize = 120;

pub(super) const MIGRATION_10: &str = r#"
CREATE TABLE reading_jump(
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  work_id TEXT NOT NULL REFERENCES work(id),
  revision_id INTEGER NOT NULL,
  anchor_json TEXT NOT NULL,
  kind TEXT NOT NULL,
  label TEXT,
  created_at INTEGER NOT NULL
);
CREATE INDEX reading_jump_by_work ON reading_jump(work_id, created_at DESC, id DESC);

CREATE TABLE highlight(
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  work_id TEXT NOT NULL REFERENCES work(id),
  revision_id INTEGER NOT NULL,
  start_ordinal INTEGER NOT NULL,
  start_offset INTEGER NOT NULL,
  end_ordinal INTEGER NOT NULL,
  end_offset INTEGER NOT NULL,
  color TEXT,
  note TEXT,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE INDEX highlight_by_work ON highlight(work_id, created_at DESC, id DESC);

CREATE TABLE reading_session(
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  work_id TEXT NOT NULL REFERENCES work(id),
  revision_id INTEGER NOT NULL,
  client_session_id TEXT NOT NULL UNIQUE,
  started_at INTEGER NOT NULL,
  ended_at INTEGER NOT NULL,
  active_ms INTEGER NOT NULL,
  words_estimate INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL
);
CREATE INDEX reading_session_by_work ON reading_session(work_id, started_at);
"#;

fn trimmed_limit(
    value: Option<&str>,
    max_bytes: usize,
    field: &str,
) -> Result<Option<String>, String> {
    let Some(raw) = value else { return Ok(None) };
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return Ok(None);
    }
    if trimmed.len() > max_bytes {
        return Err(format!("{field} is too long"));
    }
    Ok(Some(trimmed.to_string()))
}

fn trimmed_note(value: Option<&str>) -> Result<Option<String>, String> {
    let Some(raw) = value else { return Ok(None) };
    let trimmed = raw.trim();
    if trimmed.is_empty() {
        return Ok(None);
    }
    if trimmed.chars().count() > MAX_HIGHLIGHT_NOTE_CHARS {
        return Err("highlight note is too long".into());
    }
    Ok(Some(trimmed.to_string()))
}

fn truncate_utf8(value: &str, max_bytes: usize) -> &str {
    if value.len() <= max_bytes {
        return value;
    }
    let mut end = max_bytes;
    while end > 0 && !value.is_char_boundary(end) {
        end -= 1;
    }
    &value[..end]
}

fn jump_label(value: Option<&str>) -> Option<String> {
    let trimmed = value?.trim();
    if trimmed.is_empty() {
        return None;
    }
    let truncated = truncate_utf8(trimmed, MAX_JUMP_LABEL_BYTES).trim_end();
    if truncated.is_empty() {
        None
    } else {
        Some(truncated.to_string())
    }
}

fn block_utf16_len(conn: &Connection, revision_id: i64, ordinal: i64) -> Result<i64, String> {
    let text: Option<String> = conn
        .query_row(
            "SELECT text FROM block WHERE revision_id = ?1 AND ordinal = ?2",
            params![revision_id, ordinal],
            |row| row.get(0),
        )
        .optional()
        .map_err(|e| format!("read highlight block: {e}"))?;
    text.map(|value| utf16_len(&value))
        .ok_or_else(|| "highlight range is outside stored blocks".to_string())
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ReadingJumpInput {
    pub work_id: String,
    pub anchor: Anchor,
    pub kind: String,
    #[serde(default)]
    pub label: Option<String>,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ReadingJumpRow {
    pub id: i64,
    pub work_id: String,
    pub revision_id: i64,
    pub anchor: Anchor,
    pub kind: String,
    pub label: Option<String>,
    pub created_at: i64,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct HighlightInput {
    pub work_id: String,
    pub revision_id: i64,
    pub start_ordinal: i64,
    pub start_offset: i64,
    pub end_ordinal: i64,
    pub end_offset: i64,
    #[serde(default)]
    pub color: Option<String>,
    #[serde(default)]
    pub note: Option<String>,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct HighlightRow {
    pub id: i64,
    pub work_id: String,
    pub revision_id: i64,
    pub start_ordinal: i64,
    pub start_offset: i64,
    pub end_ordinal: i64,
    pub end_offset: i64,
    pub color: Option<String>,
    pub note: Option<String>,
    pub created_at: i64,
    pub updated_at: i64,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ReadingNoteRow {
    pub source: String,
    pub id: i64,
    pub work_id: String,
    pub work_title: String,
    pub author: String,
    pub category: String,
    pub revision_id: i64,
    pub ordinal: i64,
    pub offset: i64,
    pub note: String,
    pub created_at: i64,
}

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ReadingSessionInput {
    pub work_id: String,
    pub revision_id: i64,
    pub client_session_id: String,
    pub started_at: i64,
    pub ended_at: i64,
    pub active_ms: i64,
    #[serde(default)]
    pub words_estimate: i64,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ReadingSessionRow {
    pub id: i64,
    pub work_id: String,
    pub revision_id: i64,
    pub client_session_id: String,
    pub started_at: i64,
    pub ended_at: i64,
    pub active_ms: i64,
    pub words_estimate: i64,
    pub created_at: i64,
}

fn parse_anchor(raw: &str) -> Result<Anchor, String> {
    serde_json::from_str(raw).map_err(|_| "stored reading jump anchor is invalid".to_string())
}

impl Store {
    pub fn push_reading_jump(
        &mut self,
        input: &ReadingJumpInput,
    ) -> Result<ReadingJumpRow, String> {
        let work_id = input.work_id.trim();
        if work_id.is_empty() || work_id.len() > MAX_WORK_ID_BYTES {
            return Err("work id is required for reading jump".into());
        }
        let kind = input.kind.trim();
        if kind.is_empty() || kind.len() > 32 {
            return Err("reading jump kind is invalid".into());
        }
        if input.anchor.revision_id <= 0
            || input.anchor.ordinal < 0
            || input.anchor.ordinal > MAX_ANCHOR_ORDINAL
            || input.anchor.utf16_offset < 0
            || input.anchor.utf16_offset > MAX_ANCHOR_OFFSET
            || input.anchor.text_hash.is_empty()
            || input.anchor.text_hash.len() > MAX_TEXT_HASH_BYTES
            || input.anchor.lead.chars().count() > MAX_ANCHOR_LEAD_CHARS
        {
            return Err("reading jump anchor is invalid".into());
        }
        match revision_owner(&self.conn, input.anchor.revision_id)?.as_deref() {
            Some(owner) if owner == work_id => {}
            Some(_) => return Err("revision does not belong to this work".into()),
            None => return Err("revision does not exist".into()),
        }
        // Jumps are navigation hints: locate() clamps missing blocks, so only
        // revision ownership and numeric bounds are enforced here.
        let label = jump_label(input.label.as_deref());
        let anchor_json = serde_json::to_string(&input.anchor)
            .map_err(|_| "reading jump anchor is invalid".to_string())?;
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin reading jump: {e}"))?;
        let latest: Option<(i64, i64, String, String, Option<String>)> = tx
            .query_row(
                "SELECT id, revision_id, anchor_json, kind, label
                 FROM reading_jump WHERE work_id = ?1
                 ORDER BY created_at DESC, id DESC LIMIT 1",
                params![work_id],
                |row| {
                    Ok((
                        row.get(0)?,
                        row.get(1)?,
                        row.get(2)?,
                        row.get(3)?,
                        row.get(4)?,
                    ))
                },
            )
            .optional()
            .map_err(|e| format!("read latest reading jump: {e}"))?;
        if let Some((id, revision_id, latest_anchor, latest_kind, latest_label)) = latest {
            if let Ok(existing) = parse_anchor(&latest_anchor) {
                if revision_id == input.anchor.revision_id
                    && latest_kind == kind
                    && existing.ordinal == input.anchor.ordinal
                    && existing.utf16_offset == input.anchor.utf16_offset
                {
                    if let Some(new_label) = &label {
                        if latest_label.as_deref() != Some(new_label.as_str()) {
                            tx.execute(
                                "UPDATE reading_jump SET label = ?1 WHERE id = ?2",
                                params![new_label, id],
                            )
                            .map_err(|e| format!("update reading jump label: {e}"))?;
                        }
                    }
                    let row = jump_row(&tx, id)?;
                    tx.commit()
                        .map_err(|e| format!("commit reading jump: {e}"))?;
                    return Ok(row);
                }
            }
        }
        let now = now_seconds();
        tx.execute(
            "INSERT INTO reading_jump(work_id, revision_id, anchor_json, kind, label, created_at)
             VALUES (?1, ?2, ?3, ?4, ?5, ?6)",
            params![
                work_id,
                input.anchor.revision_id,
                anchor_json,
                kind,
                label,
                now
            ],
        )
        .map_err(|e| format!("insert reading jump: {e}"))?;
        let id = tx.last_insert_rowid();
        tx.execute(
            "DELETE FROM reading_jump
             WHERE work_id = ?1 AND id NOT IN (
               SELECT id FROM reading_jump WHERE work_id = ?1
               ORDER BY created_at DESC, id DESC LIMIT ?2
             )",
            params![work_id, MAX_READING_JUMPS_PER_WORK],
        )
        .map_err(|e| format!("prune reading jumps: {e}"))?;
        let row = jump_row(&tx, id)?;
        tx.commit()
            .map_err(|e| format!("commit reading jump: {e}"))?;
        Ok(row)
    }

    pub fn list_reading_jumps(&self, work_id: &str) -> Result<Vec<ReadingJumpRow>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT id, work_id, revision_id, anchor_json, kind, label, created_at
                 FROM reading_jump WHERE work_id = ?1
                 ORDER BY created_at DESC, id DESC LIMIT ?2",
            )
            .map_err(|e| format!("prepare reading jumps: {e}"))?;
        let rows = stmt
            .query_map(
                params![work_id.trim(), MAX_READING_JUMPS_PER_WORK],
                jump_row_from_row,
            )
            .map_err(|e| format!("query reading jumps: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read reading jumps: {e}"))
    }

    pub fn delete_reading_jump(&mut self, id: i64) -> Result<bool, String> {
        let removed = self
            .conn
            .execute("DELETE FROM reading_jump WHERE id = ?1", params![id])
            .map_err(|e| format!("delete reading jump: {e}"))?;
        Ok(removed > 0)
    }

    pub fn clear_reading_jumps(&mut self, work_id: &str) -> Result<usize, String> {
        let removed = self
            .conn
            .execute(
                "DELETE FROM reading_jump WHERE work_id = ?1",
                params![work_id.trim()],
            )
            .map_err(|e| format!("clear reading jumps: {e}"))?;
        Ok(removed)
    }

    pub fn add_highlight(&mut self, input: &HighlightInput) -> Result<HighlightRow, String> {
        let work_id = input.work_id.trim();
        if work_id.is_empty() || work_id.len() > MAX_WORK_ID_BYTES || input.revision_id <= 0 {
            return Err("highlight work and revision are required".into());
        }
        if input.start_ordinal < 0
            || input.end_ordinal < 0
            || input.start_ordinal > MAX_ANCHOR_ORDINAL
            || input.end_ordinal > MAX_ANCHOR_ORDINAL
            || input.start_offset < 0
            || input.end_offset < 0
            || input.start_offset > MAX_ANCHOR_OFFSET
            || input.end_offset > MAX_ANCHOR_OFFSET
            || input.end_ordinal < input.start_ordinal
            || (input.end_ordinal == input.start_ordinal && input.end_offset < input.start_offset)
        {
            return Err("highlight range is invalid".into());
        }
        let color = trimmed_limit(
            input.color.as_deref(),
            MAX_HIGHLIGHT_COLOR_BYTES,
            "highlight color",
        )?;
        let note = trimmed_note(input.note.as_deref())?;
        let empty_range =
            input.end_ordinal == input.start_ordinal && input.end_offset == input.start_offset;
        if empty_range && note.is_none() {
            return Err("highlight needs a range or a note".into());
        }
        match revision_owner(&self.conn, input.revision_id)?.as_deref() {
            Some(owner) if owner == work_id => {}
            Some(_) => return Err("revision does not belong to this work".into()),
            None => return Err("revision does not exist".into()),
        }
        // A superseded revision keeps its row after cleanup_inactive_work_bodies
        // removes its blocks; allow highlights there rather than failing a live read.
        let stored_blocks: i64 = self
            .conn
            .query_row(
                "SELECT COUNT(*) FROM block WHERE revision_id = ?1",
                params![input.revision_id],
                |row| row.get(0),
            )
            .map_err(|e| format!("count highlight blocks: {e}"))?;
        if stored_blocks > 0 {
            let start_len = block_utf16_len(&self.conn, input.revision_id, input.start_ordinal)?;
            let end_len = block_utf16_len(&self.conn, input.revision_id, input.end_ordinal)?;
            if input.start_offset > start_len || input.end_offset > end_len {
                return Err("highlight range exceeds block length".into());
            }
        }
        let now = now_seconds();
        self.conn
            .execute(
                "INSERT INTO highlight(work_id, revision_id, start_ordinal, start_offset, end_ordinal, end_offset, color, note, created_at, updated_at)
                 VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?9)",
                params![
                    work_id,
                    input.revision_id,
                    input.start_ordinal,
                    input.start_offset,
                    input.end_ordinal,
                    input.end_offset,
                    color,
                    note,
                    now
                ],
            )
            .map_err(|e| format!("insert highlight: {e}"))?;
        let id = self.conn.last_insert_rowid();
        self.highlight_by_id(id)?
            .ok_or_else(|| "highlight was not stored".to_string())
    }

    pub fn highlight_by_id(&self, id: i64) -> Result<Option<HighlightRow>, String> {
        self.conn
            .query_row(
                "SELECT id, work_id, revision_id, start_ordinal, start_offset, end_ordinal, end_offset, color, note, created_at, updated_at
                 FROM highlight WHERE id = ?1",
                params![id],
                highlight_from_row,
            )
            .optional()
            .map_err(|e| format!("read highlight: {e}"))
    }

    pub fn list_highlights(&self, work_id: &str) -> Result<Vec<HighlightRow>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT id, work_id, revision_id, start_ordinal, start_offset, end_ordinal, end_offset, color, note, created_at, updated_at
                 FROM highlight WHERE work_id = ?1 ORDER BY created_at DESC, id DESC",
            )
            .map_err(|e| format!("prepare highlights: {e}"))?;
        let rows = stmt
            .query_map(params![work_id.trim()], highlight_from_row)
            .map_err(|e| format!("query highlights: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read highlights: {e}"))
    }

    /// Applies only fields supplied by the caller. Empty strings clear a field.
    pub fn update_highlight(
        &mut self,
        id: i64,
        color: Option<&str>,
        note: Option<&str>,
    ) -> Result<Option<HighlightRow>, String> {
        let color_update = match color {
            Some(value) => Some(trimmed_limit(
                Some(value),
                MAX_HIGHLIGHT_COLOR_BYTES,
                "highlight color",
            )?),
            None => None,
        };
        let note_update = match note {
            Some(value) => Some(trimmed_note(Some(value))?),
            None => None,
        };
        let Some(existing) = self.highlight_by_id(id)? else {
            return Ok(None);
        };
        if color_update.is_none() && note_update.is_none() {
            return Ok(Some(existing));
        }
        let color = match color_update {
            Some(value) => value,
            None => existing.color,
        };
        let note = match note_update {
            Some(value) => value,
            None => existing.note,
        };
        let now = now_seconds();
        self.conn
            .execute(
                "UPDATE highlight SET color = ?1, note = ?2, updated_at = ?3 WHERE id = ?4",
                params![color, note, now, id],
            )
            .map_err(|e| format!("update highlight: {e}"))?;
        self.highlight_by_id(id)
    }

    pub fn delete_highlight(&mut self, id: i64) -> Result<bool, String> {
        let removed = self
            .conn
            .execute("DELETE FROM highlight WHERE id = ?1", params![id])
            .map_err(|e| format!("delete highlight: {e}"))?;
        Ok(removed > 0)
    }

    pub fn list_reading_notes(&self) -> Result<Vec<ReadingNoteRow>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT * FROM (
                   SELECT 'bookmark' AS source, b.id, b.work_id, w.title, w.author, w.category,
                          b.revision_id, b.ordinal, b.utf16_offset, b.note, b.created_at
                   FROM bookmark b JOIN work w ON w.id = b.work_id
                   WHERE b.note IS NOT NULL AND TRIM(b.note) <> ''
                   UNION ALL
                   SELECT 'highlight' AS source, h.id, h.work_id, w.title, w.author, w.category,
                          h.revision_id, h.start_ordinal, h.start_offset, h.note, h.created_at
                   FROM highlight h JOIN work w ON w.id = h.work_id
                   WHERE h.note IS NOT NULL AND TRIM(h.note) <> ''
                 )
                 ORDER BY created_at DESC, source ASC, id DESC",
            )
            .map_err(|e| format!("prepare reading notes: {e}"))?;
        let rows = stmt
            .query_map([], |row| {
                Ok(ReadingNoteRow {
                    source: row.get(0)?,
                    id: row.get(1)?,
                    work_id: row.get(2)?,
                    work_title: row.get(3)?,
                    author: row.get(4)?,
                    category: row.get(5)?,
                    revision_id: row.get(6)?,
                    ordinal: row.get(7)?,
                    offset: row.get(8)?,
                    note: row.get(9)?,
                    created_at: row.get(10)?,
                })
            })
            .map_err(|e| format!("query reading notes: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read reading notes: {e}"))
    }

    pub fn save_reading_session(
        &mut self,
        input: &ReadingSessionInput,
    ) -> Result<ReadingSessionRow, String> {
        let work_id = input.work_id.trim();
        let client_id = input.client_session_id.trim();
        if work_id.is_empty() || work_id.len() > MAX_WORK_ID_BYTES || input.revision_id <= 0 {
            return Err("reading session work and revision are required".into());
        }
        if client_id.is_empty() || client_id.len() > MAX_SESSION_ID_BYTES {
            return Err("reading session id is invalid".into());
        }
        if input.started_at < 0
            || input.ended_at < input.started_at
            || input.ended_at > MAX_SESSION_TIMESTAMP
        {
            return Err("reading session times are invalid".into());
        }
        if input.active_ms <= 0 || input.active_ms > MAX_SESSION_ACTIVE_MS {
            return Err("reading session active time is invalid".into());
        }
        if input.active_ms > input.ended_at - input.started_at {
            return Err("reading session active time exceeds duration".into());
        }
        if input.words_estimate < 0 || input.words_estimate > MAX_SESSION_WORDS_ESTIMATE {
            return Err("reading session word estimate is invalid".into());
        }
        match revision_owner(&self.conn, input.revision_id)?.as_deref() {
            Some(owner) if owner == work_id => {}
            Some(_) => return Err("revision does not belong to this work".into()),
            None => return Err("revision does not exist".into()),
        }
        let words = input.words_estimate;
        let now = now_seconds();
        let inserted = self
            .conn
            .execute(
                "INSERT OR IGNORE INTO reading_session(
                   work_id, revision_id, client_session_id, started_at, ended_at, active_ms, words_estimate, created_at
                 ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)",
                params![
                    work_id,
                    input.revision_id,
                    client_id,
                    input.started_at,
                    input.ended_at,
                    input.active_ms,
                    words,
                    now
                ],
            )
            .map_err(|e| format!("insert reading session: {e}"))?;
        let _ = inserted;
        self.conn
            .query_row(
                "SELECT id, work_id, revision_id, client_session_id, started_at, ended_at, active_ms, words_estimate, created_at
                 FROM reading_session WHERE client_session_id = ?1",
                params![client_id],
                |row| {
                    Ok(ReadingSessionRow {
                        id: row.get(0)?,
                        work_id: row.get(1)?,
                        revision_id: row.get(2)?,
                        client_session_id: row.get(3)?,
                        started_at: row.get(4)?,
                        ended_at: row.get(5)?,
                        active_ms: row.get(6)?,
                        words_estimate: row.get(7)?,
                        created_at: row.get(8)?,
                    })
                },
            )
            .map_err(|e| format!("read reading session: {e}"))
    }

    pub fn list_reading_sessions(&self) -> Result<Vec<ReadingSessionRow>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT id, work_id, revision_id, client_session_id, started_at, ended_at, active_ms, words_estimate, created_at
                 FROM reading_session ORDER BY started_at ASC, id ASC",
            )
            .map_err(|e| format!("prepare reading sessions: {e}"))?;
        let rows = stmt
            .query_map([], |row| {
                Ok(ReadingSessionRow {
                    id: row.get(0)?,
                    work_id: row.get(1)?,
                    revision_id: row.get(2)?,
                    client_session_id: row.get(3)?,
                    started_at: row.get(4)?,
                    ended_at: row.get(5)?,
                    active_ms: row.get(6)?,
                    words_estimate: row.get(7)?,
                    created_at: row.get(8)?,
                })
            })
            .map_err(|e| format!("query reading sessions: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read reading sessions: {e}"))
    }

    pub fn clear_reading_sessions(&mut self) -> Result<usize, String> {
        let removed = self
            .conn
            .execute("DELETE FROM reading_session", [])
            .map_err(|e| format!("clear reading sessions: {e}"))?;
        Ok(removed)
    }
}

// Separate helper so jump_row can be called with a transaction or connection.
fn jump_row(conn: &rusqlite::Connection, id: i64) -> Result<ReadingJumpRow, String> {
    conn.query_row(
        "SELECT id, work_id, revision_id, anchor_json, kind, label, created_at
         FROM reading_jump WHERE id = ?1",
        params![id],
        jump_row_from_row,
    )
    .optional()
    .map_err(|e| format!("read reading jump: {e}"))?
    .ok_or_else(|| "reading jump was not stored".to_string())
}

fn jump_row_from_row(row: &rusqlite::Row<'_>) -> rusqlite::Result<ReadingJumpRow> {
    let raw: String = row.get(3)?;
    let anchor = parse_anchor(&raw).map_err(|e| {
        rusqlite::Error::FromSqlConversionFailure(
            3,
            rusqlite::types::Type::Text,
            Box::new(std::io::Error::new(std::io::ErrorKind::InvalidData, e)),
        )
    })?;
    Ok(ReadingJumpRow {
        id: row.get(0)?,
        work_id: row.get(1)?,
        revision_id: row.get(2)?,
        anchor,
        kind: row.get(4)?,
        label: row.get(5)?,
        created_at: row.get(6)?,
    })
}

fn highlight_from_row(row: &rusqlite::Row<'_>) -> rusqlite::Result<HighlightRow> {
    Ok(HighlightRow {
        id: row.get(0)?,
        work_id: row.get(1)?,
        revision_id: row.get(2)?,
        start_ordinal: row.get(3)?,
        start_offset: row.get(4)?,
        end_ordinal: row.get(5)?,
        end_offset: row.get(6)?,
        color: row.get(7)?,
        note: row.get(8)?,
        created_at: row.get(9)?,
        updated_at: row.get(10)?,
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::store::SeedPayload;
    use crate::store::Store;
    use std::time::{SystemTime, UNIX_EPOCH};

    fn temp_path(prefix: &str) -> String {
        let nonce = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .unwrap()
            .as_nanos();
        std::env::temp_dir()
            .join(format!("litapp-{prefix}-{}-{nonce}.db", std::process::id()))
            .to_str()
            .unwrap()
            .to_string()
    }

    fn seeded_store(prefix: &str) -> (Store, i64) {
        let mut store = Store::open(&temp_path(prefix)).unwrap();
        let seed: SeedPayload = serde_json::from_value(serde_json::json!({
            "version": "annotation-fixture",
            "works": [{
                "key": "work:notes",
                "title": "Quiet Notes",
                "author": "A. Reed",
                "category": "FICTION",
                "contentType": "story",
                "chapters": [{"title": "One", "paragraphs": ["The lamp kept its patient watch."]}]
            }]
        }))
        .unwrap();
        store.seed(&seed).unwrap();
        let revision_id = store
            .open_reader("work:notes")
            .unwrap()
            .unwrap()
            .revision_id;
        (store, revision_id)
    }

    fn anchor(revision_id: i64, ordinal: i64, offset: i64) -> Anchor {
        Anchor {
            revision_id,
            ordinal,
            text_hash: "hash".into(),
            utf16_offset: offset,
            lead: "lead".into(),
        }
    }

    #[test]
    fn jump_history_dedupes_bounds_and_clears() {
        let (mut store, revision_id) = seeded_store("jump");
        let first = store
            .push_reading_jump(&ReadingJumpInput {
                work_id: "work:notes".into(),
                anchor: anchor(revision_id, 0, 4),
                kind: "contents".into(),
                label: Some("Chapter one".into()),
            })
            .unwrap();
        let duplicate = store
            .push_reading_jump(&ReadingJumpInput {
                work_id: "work:notes".into(),
                anchor: anchor(revision_id, 0, 4),
                kind: "contents".into(),
                label: Some("Chapter one again".into()),
            })
            .unwrap();
        assert_eq!(first.id, duplicate.id);
        assert_eq!(duplicate.label.as_deref(), Some("Chapter one again"));
        for index in 1..25 {
            store
                .push_reading_jump(&ReadingJumpInput {
                    work_id: "work:notes".into(),
                    anchor: anchor(revision_id, index, 0),
                    kind: "find".into(),
                    label: None,
                })
                .unwrap();
        }
        let jumps = store.list_reading_jumps("work:notes").unwrap();
        assert_eq!(jumps.len(), MAX_READING_JUMPS_PER_WORK as usize);
        assert!(jumps.iter().all(|jump| jump.revision_id == revision_id));
        assert!(store.delete_reading_jump(jumps[0].id).unwrap());
        assert_eq!(store.clear_reading_jumps("work:notes").unwrap(), 19);
        assert!(store.list_reading_jumps("work:notes").unwrap().is_empty());
    }

    #[test]
    fn highlights_validate_and_notes_exclude_source_prose() {
        let (mut store, revision_id) = seeded_store("highlight");
        assert!(store
            .add_highlight(&HighlightInput {
                work_id: "work:notes".into(),
                revision_id,
                start_ordinal: 0,
                start_offset: 5,
                end_ordinal: 0,
                end_offset: 5,
                color: None,
                note: None,
            })
            .is_err());
        assert!(store
            .add_highlight(&HighlightInput {
                work_id: "work:notes".into(),
                revision_id,
                start_ordinal: 1,
                start_offset: 0,
                end_ordinal: 0,
                end_offset: 2,
                color: None,
                note: Some("bad range".into()),
            })
            .is_err());
        let row = store
            .add_highlight(&HighlightInput {
                work_id: "work:notes".into(),
                revision_id,
                start_ordinal: 0,
                start_offset: 0,
                end_ordinal: 0,
                end_offset: 12,
                color: Some("amber".into()),
                note: Some("Remember this image".into()),
            })
            .unwrap();
        assert!(row.color.is_some());
        let updated = store
            .update_highlight(row.id, Some("sage"), Some("A quieter note"))
            .unwrap()
            .unwrap();
        assert_eq!(updated.note.as_deref(), Some("A quieter note"));
        let notes = store.list_reading_notes().unwrap();
        assert_eq!(notes.len(), 1);
        assert_eq!(notes[0].source, "highlight");
        assert!(notes[0].note.contains("A quieter note"));
        let backup = store.export_local_metadata_backup().unwrap().backup_json;
        assert!(!backup.contains("A quieter note"));
        assert!(!backup.contains("lamp kept its patient"));
        assert!(store.delete_highlight(row.id).unwrap());
    }

    #[test]
    fn highlights_on_pruned_revision_skip_block_bounds() {
        let (mut store, revision_id) = seeded_store("highlight-pruned");
        store
            .conn
            .execute(
                "DELETE FROM block WHERE revision_id = ?1",
                params![revision_id],
            )
            .unwrap();
        let row = store
            .add_highlight(&HighlightInput {
                work_id: "work:notes".into(),
                revision_id,
                start_ordinal: 0,
                start_offset: 0,
                end_ordinal: 0,
                end_offset: 12,
                color: Some("amber".into()),
                note: Some("Saved after download refresh".into()),
            })
            .unwrap();
        assert_eq!(row.revision_id, revision_id);
        assert!(store.delete_highlight(row.id).unwrap());
    }

    #[test]
    fn reading_sessions_dedupe_and_clear() {
        let (mut store, revision_id) = seeded_store("sessions");
        let input = ReadingSessionInput {
            work_id: "work:notes".into(),
            revision_id,
            client_session_id: "session-1".into(),
            started_at: 100_000,
            ended_at: 130_000,
            active_ms: 20_000,
            words_estimate: 120,
        };
        let first = store.save_reading_session(&input).unwrap();
        let second = store.save_reading_session(&input).unwrap();
        assert_eq!(first.id, second.id);
        let mut invalid = input.clone();
        invalid.client_session_id = "session-2".into();
        invalid.active_ms = 0;
        assert!(store.save_reading_session(&invalid).is_err());
        assert_eq!(store.list_reading_sessions().unwrap().len(), 1);
        assert_eq!(store.clear_reading_sessions().unwrap(), 1);
        assert!(store.list_reading_sessions().unwrap().is_empty());
    }
}
