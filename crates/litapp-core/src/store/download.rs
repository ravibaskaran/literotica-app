//! Synthetic download staging and atomic publication. No network or job policy.

use std::fs::{self, File};
use std::io::Read;
use std::path::{Component, Path};

use rusqlite::{params, OptionalExtension, TransactionBehavior};
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};

use super::{now_seconds, split_long_paragraph, text_hash, Store};
use crate::cover::hex;
use crate::transport::{decode_fixture_part, CoreError, RESPONSE_BYTE_LIMIT};

pub(super) const MIGRATION_3: &str = r#"
CREATE TABLE download_generation(
  download_id TEXT PRIMARY KEY,
  generation INTEGER NOT NULL,
  source_revision INTEGER NOT NULL,
  part_count INTEGER NOT NULL
);
CREATE TABLE download_part(
  download_id TEXT NOT NULL REFERENCES download_generation(download_id),
  part_index INTEGER NOT NULL,
  generation INTEGER NOT NULL,
  bytes BLOB NOT NULL,
  PRIMARY KEY(download_id, part_index)
);
"#;

/// Durable lifecycle state is kept on the generation row. Progress is not
/// duplicated here: it is derived from the verified, committed part rows.
pub(super) const MIGRATION_4: &str = r#"
ALTER TABLE download_generation ADD COLUMN state TEXT NOT NULL DEFAULT 'running';
ALTER TABLE download_generation ADD COLUMN last_error TEXT;
UPDATE download_generation SET state='completed'
WHERE EXISTS (
  SELECT 1 FROM revision r
  WHERE r.work_id=download_generation.download_id
    AND r.ordinal=download_generation.source_revision AND r.is_current=1
);
"#;

/// Marks only revisions atomically published by the local-download lifecycle.
/// Bundled revisions remain available when a user removes a saved copy.
pub(super) const MIGRATION_5: &str = r#"
CREATE TABLE downloaded_revision(
  work_id TEXT PRIMARY KEY NOT NULL REFERENCES work(id),
  revision_id INTEGER NOT NULL UNIQUE REFERENCES revision(id) ON DELETE CASCADE
);
INSERT INTO downloaded_revision(work_id,revision_id)
SELECT g.download_id,r.id
FROM download_generation g JOIN revision r
  ON r.work_id=g.download_id AND r.ordinal=g.source_revision AND r.is_current=1
WHERE g.state='completed';
"#;

/// Phase 5 P5-01: durable download intent and partial-copy markers. Existing
/// revisions default to complete/unknown page counts so pre-Phase 5 copies
/// stay readable.
pub(super) const MIGRATION_6: &str = r#"
ALTER TABLE revision ADD COLUMN partial INTEGER NOT NULL DEFAULT 0;
ALTER TABLE revision ADD COLUMN pages_total INTEGER NOT NULL DEFAULT 0;
CREATE TABLE download_job(
  work_id TEXT PRIMARY KEY,
  slug TEXT NOT NULL,
  title TEXT NOT NULL,
  author TEXT NOT NULL,
  category TEXT NOT NULL,
  content_type TEXT NOT NULL,
  allow_download INTEGER NOT NULL,
  state TEXT NOT NULL,
  pages_done INTEGER NOT NULL DEFAULT 0,
  pages_total INTEGER NOT NULL DEFAULT 0,
  last_error TEXT,
  generation INTEGER NOT NULL,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
"#;

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DownloadSpec {
    pub download_id: String,
    pub generation: i64,
    pub source_revision: i64,
    pub part_count: i64,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct StagedPart {
    pub path: String,
    pub length: usize,
    pub sha256: String,
    pub generation: i64,
    pub download_id: String,
    pub part_index: i64,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DownloadJob {
    pub download_id: String,
    pub generation: i64,
    pub source_revision: i64,
    pub part_count: i64,
    pub state: String,
    pub completed_parts: i64,
    pub completed_part_indices: Vec<i64>,
    pub last_error: Option<String>,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DownloadJobRow {
    pub work_id: String,
    pub slug: String,
    pub title: String,
    pub author: String,
    pub category: String,
    pub content_type: String,
    pub allow_download: bool,
    pub state: String,
    pub pages_done: i64,
    pub pages_total: i64,
    pub last_error: Option<String>,
    pub generation: i64,
    pub created_at: i64,
    pub updated_at: i64,
}

#[derive(Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DownloadJobInput {
    pub work_id: String,
    pub slug: String,
    pub title: String,
    pub author: String,
    pub category: String,
    pub content_type: String,
    pub allow_download: bool,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct WorkStorageUsage {
    pub work_id: String,
    pub bytes: i64,
}

#[derive(Debug, Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DownloadStorageUsage {
    pub saved_bytes: i64,
    pub cache_bytes: i64,
    pub works: Vec<WorkStorageUsage>,
}

const JOB_COLUMNS: &str = "work_id, slug, title, author, category, content_type, allow_download, state, pages_done, pages_total, last_error, generation, created_at, updated_at";

fn job_row_from_row(row: &rusqlite::Row<'_>) -> rusqlite::Result<DownloadJobRow> {
    Ok(DownloadJobRow {
        work_id: row.get(0)?,
        slug: row.get(1)?,
        title: row.get(2)?,
        author: row.get(3)?,
        category: row.get(4)?,
        content_type: row.get(5)?,
        allow_download: row.get::<_, i64>(6)? != 0,
        state: row.get(7)?,
        pages_done: row.get(8)?,
        pages_total: row.get(9)?,
        last_error: row.get(10)?,
        generation: row.get(11)?,
        created_at: row.get(12)?,
        updated_at: row.get(13)?,
    })
}

fn truncate_job_message(message: &str) -> String {
    let trimmed = message.trim();
    if trimmed.is_empty() {
        return "Download failed".to_string();
    }
    trimmed.chars().take(300).collect()
}

fn next_job_generation(conn: &rusqlite::Connection) -> std::result::Result<i64, String> {
    conn.query_row(
        "SELECT COALESCE(MAX(generation), 0) + 1 FROM download_job",
        [],
        |row| row.get(0),
    )
    .map_err(|e| format!("read download job generation: {e}"))
}

fn job_row_on_conn(
    conn: &rusqlite::Connection,
    work_id: &str,
) -> std::result::Result<Option<DownloadJobRow>, String> {
    let sql = format!("SELECT {JOB_COLUMNS} FROM download_job WHERE work_id = ?1");
    conn.query_row(&sql, [work_id], job_row_from_row)
        .optional()
        .map_err(|e| format!("read download job: {e}"))
}

type Result<T> = std::result::Result<T, CoreError>;

fn storage<T>(result: rusqlite::Result<T>) -> Result<T> {
    result.map_err(|_| CoreError::StorageFailure)
}

fn active(conn: &rusqlite::Connection, id: &str, generation: i64) -> Result<(i64, i64)> {
    storage(conn.query_row(
        "SELECT source_revision, part_count FROM download_generation WHERE download_id=?1 AND generation=?2",
        params![id, generation], |row| Ok((row.get(0)?, row.get(1)?)),
    ).optional())?.ok_or(CoreError::StaleGeneration)
}

fn ensure_running(conn: &rusqlite::Connection, id: &str, generation: i64) -> Result<()> {
    let state: Option<String> = storage(
        conn.query_row(
            "SELECT state FROM download_generation WHERE download_id=?1 AND generation=?2",
            params![id, generation],
            |row| row.get(0),
        )
        .optional(),
    )?;
    match state.as_deref() {
        Some("running") => Ok(()),
        _ => Err(CoreError::StaleGeneration),
    }
}

impl Store {
    pub fn begin_download(&mut self, spec: &DownloadSpec) -> Result<()> {
        if !spec.download_id.strip_prefix("url:").is_some_and(|hex| {
            hex.len() == 64
                && hex
                    .bytes()
                    .all(|b| b.is_ascii_digit() || (b'a'..=b'f').contains(&b))
        }) || spec.generation < 0
            || spec.source_revision < 1
            || !(1..=128).contains(&spec.part_count)
        {
            return Err(CoreError::UnsupportedMarkup);
        }
        let tx = storage(
            self.conn
                .transaction_with_behavior(TransactionBehavior::Immediate),
        )?;
        let previous: Option<(i64, String)> = storage(
            tx.query_row(
                "SELECT generation, state FROM download_generation WHERE download_id=?1",
                [&spec.download_id],
                |row| Ok((row.get(0)?, row.get(1)?)),
            )
            .optional(),
        )?;
        if let Some((previous, state)) = previous {
            if spec.generation < previous {
                return Err(CoreError::StaleGeneration);
            }
            if spec.generation == previous {
                return if state == "running"
                    && active(&tx, &spec.download_id, spec.generation)?
                        == (spec.source_revision, spec.part_count)
                {
                    Ok(())
                } else {
                    Err(CoreError::StaleGeneration)
                };
            }
            storage(tx.execute(
                "DELETE FROM download_part WHERE download_id=?1",
                [&spec.download_id],
            ))?;
        }
        storage(tx.execute(
            "INSERT INTO download_generation(download_id,generation,source_revision,part_count,state,last_error)
             VALUES (?1, ?2, ?3, ?4, 'running', NULL)
             ON CONFLICT(download_id) DO UPDATE SET generation=excluded.generation,
             source_revision=excluded.source_revision, part_count=excluded.part_count,
             state='running', last_error=NULL",
            params![
                spec.download_id,
                spec.generation,
                spec.source_revision,
                spec.part_count
            ],
        ))?;
        storage(tx.commit())
    }

    pub fn check_download_generation(&self, id: &str, generation: i64) -> Result<()> {
        active(&self.conn, id, generation)?;
        ensure_running(&self.conn, id, generation)
    }

    pub fn stage_part(&mut self, part: &StagedPart) -> Result<()> {
        self.check_download_generation(&part.download_id, part.generation)?;
        let bytes = read_part(Path::new(&self.path), part)?;
        decode_fixture_part(&bytes)?.require_work(&part.download_id)?;
        let tx = storage(
            self.conn
                .transaction_with_behavior(TransactionBehavior::Immediate),
        )?;
        ensure_running(&tx, &part.download_id, part.generation)?;
        let (_, count) = active(&tx, &part.download_id, part.generation)?;
        if !(0..count).contains(&part.part_index) {
            return Err(CoreError::UnsupportedMarkup);
        }
        let changed = storage(tx.execute(
            "INSERT INTO download_part VALUES (?1, ?2, ?3, ?4)
             ON CONFLICT(download_id, part_index) DO UPDATE SET bytes=excluded.bytes
             WHERE generation=excluded.generation AND bytes=excluded.bytes",
            params![part.download_id, part.part_index, part.generation, bytes],
        ))?;
        if changed == 0 {
            return Err(CoreError::StaleGeneration);
        }
        storage(tx.commit())
    }

    pub fn publish_download(&mut self, id: &str, generation: i64) -> Result<i64> {
        self.publish_before_commit(id, generation, || {})
    }

    fn publish_before_commit(
        &mut self,
        id: &str,
        generation: i64,
        before_commit: impl FnOnce(),
    ) -> Result<i64> {
        let tx = storage(
            self.conn
                .transaction_with_behavior(TransactionBehavior::Immediate),
        )?;
        let completed: Option<i64> = storage(
            tx.query_row(
                "SELECT r.id FROM download_generation g
             JOIN downloaded_revision d ON d.work_id=g.download_id
             JOIN revision r ON r.id=d.revision_id
             WHERE g.download_id=?1 AND g.generation=?2 AND g.state='completed'
               AND g.source_revision=r.ordinal",
                params![id, generation],
                |row| row.get(0),
            )
            .optional(),
        )?;
        if let Some(revision_id) = completed {
            storage(tx.commit())?;
            return Ok(revision_id);
        }
        ensure_running(&tx, id, generation)?;
        let (source_revision, count) = active(&tx, id, generation)?;
        let current: Option<(i64, i64)> = storage(
            tx.query_row(
                "SELECT r.ordinal,
                        (SELECT count(*) FROM block b WHERE b.revision_id=r.id)
                 FROM revision r WHERE r.work_id=?1 AND r.is_current=1",
                [id],
                |row| Ok((row.get(0)?, row.get(1)?)),
            )
            .optional(),
        )?;
        if current.is_some_and(|(ordinal, blocks)| {
            source_revision < ordinal || (source_revision == ordinal && blocks > 0)
        }) {
            return Err(CoreError::StaleGeneration);
        }
        let staged: i64 = storage(tx.query_row(
            "SELECT count(*) FROM download_part WHERE download_id=?1",
            [id],
            |row| row.get(0),
        ))?;
        if staged != count {
            return Err(CoreError::StaleGeneration);
        }

        let mut revision_id = 0;
        let mut ordinal = 0;
        let mut words = 0;
        for index in 0..count {
            let bytes: Vec<u8> = storage(tx.query_row(
                "SELECT bytes FROM download_part WHERE download_id=?1 AND part_index=?2 AND generation=?3",
                params![id, index, generation], |row| row.get(0),
            ).optional())?.ok_or(CoreError::StaleGeneration)?;
            let part = decode_fixture_part(&bytes)?.require_work(id)?;
            if index == 0 {
                storage(tx.execute(
                    "INSERT INTO work(id,cover_key,title,author,category,content_type,word_count)
                     VALUES (?1,?1,?2,'','Fixture','story',0)
                     ON CONFLICT(id) DO UPDATE SET title=excluded.title",
                    params![id, part.title],
                ))?;
                storage(tx.execute("DELETE FROM block_fts WHERE work_id=?1", [id]))?;
                let empty_shell: Option<i64> = storage(
                    tx.query_row(
                        "SELECT r.id FROM revision r
                         WHERE r.work_id=?1 AND r.ordinal=?2 AND r.is_current=1
                           AND NOT EXISTS (SELECT 1 FROM block b WHERE b.revision_id=r.id)",
                        params![id, source_revision],
                        |row| row.get(0),
                    )
                    .optional(),
                )?;
                if let Some(shell) = empty_shell {
                    revision_id = shell;
                } else {
                    storage(tx.execute("UPDATE revision SET is_current=0 WHERE work_id=?1", [id]))?;
                    storage(tx.execute(
                        "INSERT INTO revision(work_id,ordinal,created_at,is_current) VALUES (?1,?2,?3,1)",
                        params![id, source_revision, now_seconds()],
                    ))?;
                    revision_id = tx.last_insert_rowid();
                }
            }
            let first = ordinal;
            for paragraph in part.paragraphs {
                for block in split_long_paragraph(&paragraph) {
                    words += block.split_whitespace().count() as i64;
                    storage(tx.execute(
                        "INSERT INTO block VALUES (?1,?2,?3,?4,?5)",
                        params![revision_id, ordinal, index, block, text_hash(&block)],
                    ))?;
                    storage(tx.execute("INSERT INTO block_fts(text,work_id,revision_id,ordinal) VALUES (?1,?2,?3,?4)",
                        params![block, id, revision_id, ordinal]))?;
                    ordinal += 1;
                }
            }
            storage(tx.execute(
                "INSERT INTO chapter VALUES (?1,?2,?3,?4,?5)",
                params![revision_id, index, part.title, first, ordinal - first],
            ))?;
        }
        storage(tx.execute(
            "UPDATE work SET word_count=?2 WHERE id=?1",
            params![id, words],
        ))?;
        storage(tx.execute("DELETE FROM download_part WHERE download_id=?1", [id]))?;
        storage(tx.execute(
            "UPDATE download_generation SET state='completed', last_error=NULL WHERE download_id=?1 AND generation=?2",
            params![id, generation],
        ))?;
        storage(tx.execute(
            "INSERT INTO downloaded_revision(work_id,revision_id) VALUES (?1,?2)
             ON CONFLICT(work_id) DO UPDATE SET revision_id=excluded.revision_id",
            params![id, revision_id],
        ))?;
        // A replacement revision never inherits the retired revision's grant.
        // Only a row that already names this exact revision survives.
        storage(tx.execute(
            "DELETE FROM meta WHERE key = 'work_export_permission:' || ?1 AND value <> ?2",
            params![id, super::export_permission_explicit(revision_id)],
        ))?;
        before_commit();
        storage(tx.commit())?;
        Ok(revision_id)
    }

    pub fn download_job(&self, id: &str) -> Result<Option<DownloadJob>> {
        // One statement gives a consistent snapshot even if another JNI call
        // replaces this generation while job progress is being read.
        let mut stmt = storage(self.conn.prepare(
            "SELECT g.generation,g.source_revision,g.part_count,g.state,g.last_error,p.part_index
             FROM download_generation g LEFT JOIN download_part p
               ON p.download_id=g.download_id AND p.generation=g.generation
             WHERE g.download_id=?1 ORDER BY p.part_index",
        ))?;
        let rows = storage(stmt.query_map([id], |row| {
            Ok((
                row.get::<_, i64>(0)?,
                row.get::<_, i64>(1)?,
                row.get::<_, i64>(2)?,
                row.get::<_, String>(3)?,
                row.get::<_, Option<String>>(4)?,
                row.get::<_, Option<i64>>(5)?,
            ))
        }))?;
        let mut generation = None;
        let mut source_revision = 0;
        let mut part_count = 0;
        let mut state = String::new();
        let mut last_error = None;
        let mut indices = Vec::new();
        for row in rows {
            let (g, source, count, job_state, error, part) =
                row.map_err(|_| CoreError::StorageFailure)?;
            generation = Some(g);
            source_revision = source;
            part_count = count;
            state = job_state;
            last_error = error;
            if let Some(part) = part {
                indices.push(part);
            }
        }
        let Some(generation) = generation else {
            return Ok(None);
        };
        Ok(Some(DownloadJob {
            download_id: id.to_string(),
            generation,
            source_revision,
            part_count,
            state: state.clone(),
            completed_parts: if state == "completed" {
                part_count
            } else {
                indices.len() as i64
            },
            completed_part_indices: if state == "completed" {
                (0..part_count).collect()
            } else {
                indices
            },
            last_error,
        }))
    }

    pub fn has_downloaded_copy(&self, id: &str) -> Result<bool> {
        storage(self.conn.query_row(
            "SELECT EXISTS(SELECT 1 FROM downloaded_revision WHERE work_id=?1)",
            [id],
            |row| row.get(0),
        ))
    }

    /// Removes a published local copy or cancels an in-flight replacement.
    /// Reading position, history, bookmarks, saved flags, and local-list
    /// membership remain untouched. A work backed only by bundled content is
    /// never removed.
    pub fn remove_download(&mut self, id: &str) -> Result<bool> {
        let tx = storage(
            self.conn
                .transaction_with_behavior(TransactionBehavior::Immediate),
        )?;
        let revision_id: Option<i64> = storage(
            tx.query_row(
                "SELECT revision_id FROM downloaded_revision WHERE work_id=?1",
                [id],
                |row| row.get(0),
            )
            .optional(),
        )?;
        let job: Option<(i64, String)> = storage(
            tx.query_row(
                "SELECT generation,state FROM download_generation WHERE download_id=?1",
                [id],
                |row| Ok((row.get(0)?, row.get(1)?)),
            )
            .optional(),
        )?;
        let removed_parts =
            storage(tx.execute("DELETE FROM download_part WHERE download_id=?1", [id]))?;
        let cancelled = if let Some((generation, state)) = job {
            if matches!(state.as_str(), "running" | "paused" | "failed") {
                storage(tx.execute(
                    "UPDATE download_generation SET state='cancelled',last_error=NULL WHERE download_id=?1 AND generation=?2",
                    params![id, generation],
                ))?;
                true
            } else {
                false
            }
        } else {
            false
        };
        storage(tx.execute(
            "UPDATE download_job SET state='removed', updated_at=?2 WHERE work_id=?1",
            params![id, now_seconds()],
        ))?;
        storage(tx.execute(
            "DELETE FROM meta WHERE key = 'work_export_permission:' || ?1",
            [id],
        ))?;
        if let Some(revision_id) = revision_id {
            storage(tx.execute("DELETE FROM block_fts WHERE revision_id=?1", [revision_id]))?;
            storage(tx.execute("DELETE FROM chapter WHERE revision_id=?1", [revision_id]))?;
            storage(tx.execute("DELETE FROM block WHERE revision_id=?1", [revision_id]))?;
            super::cleanup_inactive_work_bodies(&tx, id).map_err(|_| CoreError::StorageFailure)?;
            storage(tx.execute("DELETE FROM downloaded_revision WHERE work_id=?1", [id]))?;
            // Keep the empty current-revision shell so history, saved work,
            // local lists, and anchors can still resolve to work metadata.
            storage(tx.execute("UPDATE work SET word_count=0 WHERE id=?1", [id]))?;
        }
        storage(tx.commit())?;
        Ok(revision_id.is_some() || cancelled || removed_parts > 0)
    }

    pub fn pause_download(&mut self, id: &str, generation: i64) -> Result<()> {
        self.transition(id, generation, "running", "paused", None)
    }

    pub fn resume_download(&mut self, id: &str, generation: i64) -> Result<()> {
        let tx = storage(
            self.conn
                .transaction_with_behavior(TransactionBehavior::Immediate),
        )?;
        let state = job_state(&tx, id, generation)?;
        if !matches!(state.as_str(), "paused" | "failed") {
            return Err(CoreError::StaleGeneration);
        }
        storage(tx.execute(
            "UPDATE download_generation SET state='running',last_error=NULL WHERE download_id=?1 AND generation=?2",
            params![id,generation],
        ))?;
        storage(tx.commit())
    }

    pub fn fail_download(&mut self, id: &str, generation: i64, error: CoreError) -> Result<()> {
        let error = serde_json::to_value(error)
            .ok()
            .and_then(|v| v.as_str().map(str::to_owned))
            .ok_or(CoreError::UnsupportedMarkup)?;
        self.transition(id, generation, "running", "failed", Some(&error))
    }

    pub fn cancel_download(&mut self, id: &str, generation: i64) -> Result<()> {
        let tx = storage(
            self.conn
                .transaction_with_behavior(TransactionBehavior::Immediate),
        )?;
        let state = job_state(&tx, id, generation)?;
        if !matches!(state.as_str(), "running" | "paused" | "failed") {
            return Err(CoreError::StaleGeneration);
        }
        storage(tx.execute(
            "DELETE FROM download_part WHERE download_id=?1 AND generation=?2",
            params![id, generation],
        ))?;
        storage(tx.execute("UPDATE download_generation SET state='cancelled', last_error=NULL WHERE download_id=?1 AND generation=?2", params![id,generation]))?;
        storage(tx.commit())
    }

    pub fn enqueue_download(
        &mut self,
        input: &DownloadJobInput,
    ) -> std::result::Result<DownloadJobRow, String> {
        if input.work_id.trim().is_empty() || input.slug.trim().is_empty() {
            return Err("download job needs a work and story slug".to_string());
        }
        if !input.allow_download {
            return Err("author disabled offline download for this story".to_string());
        }
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin enqueue download: {e}"))?;
        let now = now_seconds();
        let generation = next_job_generation(&tx)?;
        tx.execute(
            "INSERT INTO download_job(work_id, slug, title, author, category, content_type,
                allow_download, state, pages_done, pages_total, last_error, generation, created_at, updated_at)
             VALUES (?1, ?2, ?3, ?4, ?5, ?6, 1, 'queued', 0, 0, NULL, ?7, ?8, ?8)
             ON CONFLICT(work_id) DO UPDATE SET
                slug = excluded.slug,
                title = excluded.title,
                author = excluded.author,
                category = excluded.category,
                content_type = excluded.content_type,
                allow_download = 1,
                state = 'queued',
                pages_done = 0,
                pages_total = 0,
                last_error = NULL,
                generation = excluded.generation,
                updated_at = excluded.updated_at",
            params![
                input.work_id,
                input.slug,
                input.title,
                input.author,
                input.category,
                input.content_type,
                generation,
                now
            ],
        )
        .map_err(|e| format!("enqueue download: {e}"))?;
        tx.commit()
            .map_err(|e| format!("commit enqueue download: {e}"))?;
        self.get_download_job(&input.work_id)?
            .ok_or_else(|| "download job disappeared after enqueue".to_string())
    }

    pub fn list_download_jobs(&self) -> std::result::Result<Vec<DownloadJobRow>, String> {
        let sql =
            format!("SELECT {JOB_COLUMNS} FROM download_job ORDER BY updated_at DESC, work_id ASC");
        let mut stmt = self
            .conn
            .prepare(&sql)
            .map_err(|e| format!("prepare download jobs: {e}"))?;
        let rows = stmt
            .query_map([], job_row_from_row)
            .map_err(|e| format!("query download jobs: {e}"))?;
        rows.collect::<rusqlite::Result<Vec<_>>>()
            .map_err(|e| format!("read download jobs: {e}"))
    }

    pub fn get_download_job(
        &self,
        work_id: &str,
    ) -> std::result::Result<Option<DownloadJobRow>, String> {
        job_row_on_conn(&self.conn, work_id)
    }

    pub fn start_download_job(
        &mut self,
        work_id: &str,
        generation: i64,
    ) -> std::result::Result<(), String> {
        let changed = self
            .conn
            .execute(
                "UPDATE download_job SET state='running', updated_at=?3
                 WHERE work_id=?1 AND generation=?2 AND state='queued' AND allow_download != 0",
                params![work_id, generation, now_seconds()],
            )
            .map_err(|e| format!("start download job: {e}"))?;
        if changed == 1 {
            Ok(())
        } else {
            Err("download job is no longer active".to_string())
        }
    }

    pub fn set_download_job_progress(
        &mut self,
        work_id: &str,
        generation: i64,
        pages_done: i64,
        pages_total: i64,
    ) -> std::result::Result<(), String> {
        if pages_done < 0 || pages_total < 0 || pages_done > pages_total || pages_total > 200 {
            return Err("invalid download progress".to_string());
        }
        let changed = self
            .conn
            .execute(
                "UPDATE download_job SET pages_done=?3, pages_total=?4, updated_at=?5
                 WHERE work_id=?1 AND generation=?2 AND state='running'",
                params![work_id, generation, pages_done, pages_total, now_seconds()],
            )
            .map_err(|e| format!("update download progress: {e}"))?;
        if changed == 1 {
            Ok(())
        } else {
            Err("download job is no longer active".to_string())
        }
    }

    pub fn pause_download_job(
        &mut self,
        work_id: &str,
        generation: i64,
    ) -> std::result::Result<(), String> {
        let changed = self
            .conn
            .execute(
                "UPDATE download_job SET state='paused', last_error=NULL, updated_at=?3
                 WHERE work_id=?1 AND generation=?2 AND state IN ('running','queued','waiting')",
                params![work_id, generation, now_seconds()],
            )
            .map_err(|e| format!("pause download job: {e}"))?;
        if changed == 1 {
            Ok(())
        } else {
            Err("download job is no longer active".to_string())
        }
    }

    pub fn wait_download_job(
        &mut self,
        work_id: &str,
        generation: i64,
        reason: &str,
    ) -> std::result::Result<(), String> {
        let message = truncate_job_message(reason);
        let changed = self
            .conn
            .execute(
                "UPDATE download_job SET state='waiting', last_error=?3, updated_at=?4
                 WHERE work_id=?1 AND generation=?2 AND state IN ('running','queued')",
                params![work_id, generation, message, now_seconds()],
            )
            .map_err(|e| format!("wait download job: {e}"))?;
        if changed == 1 {
            Ok(())
        } else {
            Err("download job is no longer active".to_string())
        }
    }

    pub fn fail_download_job(
        &mut self,
        work_id: &str,
        generation: i64,
        message: &str,
    ) -> std::result::Result<(), String> {
        let message = truncate_job_message(message);
        let changed = self
            .conn
            .execute(
                "UPDATE download_job SET state='failed', last_error=?3, updated_at=?4
                 WHERE work_id=?1 AND generation=?2 AND state IN ('running','queued','waiting')",
                params![work_id, generation, message, now_seconds()],
            )
            .map_err(|e| format!("fail download job: {e}"))?;
        if changed == 1 {
            Ok(())
        } else {
            Err("download job is no longer active".to_string())
        }
    }

    pub fn resume_download_job(
        &mut self,
        work_id: &str,
    ) -> std::result::Result<DownloadJobRow, String> {
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin resume download: {e}"))?;
        let row: Option<(String, i64)> = tx
            .query_row(
                "SELECT state, allow_download FROM download_job WHERE work_id=?1",
                [work_id],
                |row| Ok((row.get(0)?, row.get(1)?)),
            )
            .optional()
            .map_err(|e| format!("read download job: {e}"))?;
        let (state, allow_download) =
            row.ok_or_else(|| "download job cannot be resumed".to_string())?;
        if allow_download == 0 {
            return Err("author disabled offline download for this story".to_string());
        }
        if !matches!(state.as_str(), "paused" | "waiting" | "failed" | "queued") {
            return Err("download job cannot be resumed".to_string());
        }
        let generation = next_job_generation(&tx)?;
        tx.execute(
            "UPDATE download_job SET state='queued', pages_done=0, pages_total=0,
                last_error=NULL, generation=?2, updated_at=?3 WHERE work_id=?1",
            params![work_id, generation, now_seconds()],
        )
        .map_err(|e| format!("resume download job: {e}"))?;
        let row = job_row_on_conn(&tx, work_id)?
            .ok_or_else(|| "download job disappeared after resume".to_string())?;
        tx.commit()
            .map_err(|e| format!("commit resume download: {e}"))?;
        Ok(row)
    }

    pub fn cancel_download_job(&mut self, work_id: &str) -> std::result::Result<(), String> {
        self.conn
            .execute(
                "UPDATE download_job SET state='cancelled', pages_done=0, pages_total=0,
                    last_error=NULL, updated_at=?2
                 WHERE work_id=?1 AND state NOT IN ('completed','removed')",
                params![work_id, now_seconds()],
            )
            .map_err(|e| format!("cancel download job: {e}"))?;
        Ok(())
    }

    pub fn recover_interrupted_download_jobs(
        &mut self,
    ) -> std::result::Result<Vec<DownloadJobRow>, String> {
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin recover downloads: {e}"))?;
        let mut ids = Vec::new();
        {
            let mut stmt = tx
                .prepare("SELECT work_id FROM download_job WHERE state='running'")
                .map_err(|e| format!("prepare running downloads: {e}"))?;
            let rows = stmt
                .query_map([], |row| row.get::<_, String>(0))
                .map_err(|e| format!("query running downloads: {e}"))?;
            for row in rows {
                ids.push(row.map_err(|e| format!("read running downloads: {e}"))?);
            }
        }
        tx.execute(
            "UPDATE download_job SET state='paused', pages_done=0, pages_total=0,
                last_error='Interrupted. Resume to restart.', updated_at=?1
             WHERE state='running'",
            [now_seconds()],
        )
        .map_err(|e| format!("recover interrupted downloads: {e}"))?;
        let mut recovered = Vec::with_capacity(ids.len());
        for id in ids {
            if let Some(row) = job_row_on_conn(&tx, &id)? {
                recovered.push(row);
            }
        }
        tx.commit()
            .map_err(|e| format!("commit recover downloads: {e}"))?;
        Ok(recovered)
    }

    /// Byte totals for explicit saved copies versus temporary current live
    /// revisions. Only block text bytes are counted, matching what backup and
    /// offline search can observe.
    pub fn download_storage(&self) -> std::result::Result<DownloadStorageUsage, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT d.work_id, COALESCE(SUM(length(CAST(b.text AS BLOB))), 0)
                 FROM downloaded_revision d
                 LEFT JOIN block b ON b.revision_id = d.revision_id
                 GROUP BY d.work_id
                 ORDER BY d.work_id ASC",
            )
            .map_err(|e| format!("prepare download storage: {e}"))?;
        let rows = stmt
            .query_map([], |row| {
                Ok(WorkStorageUsage {
                    work_id: row.get(0)?,
                    bytes: row.get(1)?,
                })
            })
            .map_err(|e| format!("query download storage: {e}"))?;
        let works = rows
            .collect::<rusqlite::Result<Vec<_>>>()
            .map_err(|e| format!("read download storage: {e}"))?;
        let saved_bytes = works.iter().map(|work| work.bytes).sum();
        let cache_bytes: i64 = self
            .conn
            .query_row(
                "SELECT COALESCE(SUM(length(CAST(b.text AS BLOB))), 0)
                 FROM work w
                 JOIN revision r ON r.work_id = w.id AND r.is_current = 1
                 JOIN block b ON b.revision_id = r.id
                 WHERE w.source_id IS NOT NULL
                   AND NOT EXISTS (
                     SELECT 1 FROM downloaded_revision d
                     WHERE d.work_id = w.id AND d.revision_id = r.id
                   )",
                [],
                |row| row.get(0),
            )
            .map_err(|e| format!("read cache storage: {e}"))?;
        Ok(DownloadStorageUsage {
            saved_bytes,
            cache_bytes,
            works,
        })
    }

    fn transition(
        &mut self,
        id: &str,
        generation: i64,
        from: &str,
        to: &str,
        error: Option<&str>,
    ) -> Result<()> {
        let tx = storage(
            self.conn
                .transaction_with_behavior(TransactionBehavior::Immediate),
        )?;
        let state = job_state(&tx, id, generation)?;
        if state != from {
            return Err(CoreError::StaleGeneration);
        }
        storage(tx.execute(
            "UPDATE download_generation SET state=?3,last_error=?4 WHERE download_id=?1 AND generation=?2",
            params![id,generation,to,error],
        ))?;
        storage(tx.commit())
    }
}

fn job_state(conn: &rusqlite::Connection, id: &str, generation: i64) -> Result<String> {
    storage(
        conn.query_row(
            "SELECT state FROM download_generation WHERE download_id=?1 AND generation=?2",
            params![id, generation],
            |row| row.get(0),
        )
        .optional(),
    )?
    .ok_or(CoreError::StaleGeneration)
}

fn read_part(db: &Path, part: &StagedPart) -> Result<Vec<u8>> {
    if !(1..=RESPONSE_BYTE_LIMIT).contains(&part.length)
        || !matches!(
            Path::new(&part.path)
                .components()
                .collect::<Vec<_>>()
                .as_slice(),
            [Component::Normal(_)]
        )
        || !part
            .path
            .bytes()
            .all(|b| b.is_ascii_alphanumeric() || b"-_.".contains(&b))
    {
        return Err(CoreError::UnsupportedMarkup);
    }
    let error = |_| CoreError::StorageFailure;
    let db = db.canonicalize().map_err(error)?;
    let root = db
        .parent()
        .ok_or(CoreError::StorageFailure)?
        .join("staging");
    if root.canonicalize().map_err(error)? != root {
        return Err(CoreError::StorageFailure);
    }
    let path = root.join(&part.path);
    let metadata = fs::symlink_metadata(&path).map_err(error)?;
    if !metadata.is_file()
        || metadata.len() != part.length as u64
        || path.canonicalize().map_err(error)? != path
    {
        return Err(CoreError::StorageFailure);
    }
    let mut bytes = Vec::with_capacity(part.length);
    File::open(path)
        .map_err(error)?
        .take(part.length as u64 + 1)
        .read_to_end(&mut bytes)
        .map_err(error)?;
    if bytes.len() != part.length || hex(&Sha256::digest(&bytes)) != part.sha256 {
        return Err(CoreError::StorageFailure);
    }
    Ok(bytes)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::cover::cover_key_for;
    use std::process::{Command, Stdio};
    use std::sync::atomic::{AtomicU64, Ordering};
    use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

    static NEXT_DB_SEQUENCE: AtomicU64 = AtomicU64::new(0);

    fn work() -> String {
        cover_key_for("https://fixture.invalid/story")
    }

    #[test]
    fn concurrent_v2_upgrade_preserves_existing_data() {
        let (path, store) = db();
        store
            .conn
            .execute_batch(
                "DROP TABLE download_part; DROP TABLE download_generation;
             DELETE FROM schema_migrations WHERE version=3;
             INSERT INTO local_list(name, position, created_at) VALUES ('Kept', 0, 0);",
            )
            .unwrap();
        drop(store);
        let barrier = std::sync::Barrier::new(2);
        std::thread::scope(|scope| {
            let open = || {
                barrier.wait();
                let store = Store::open(path.to_str().unwrap()).unwrap();
                assert_eq!(
                    store.schema_version().unwrap(),
                    super::super::SCHEMA_VERSION
                );
                assert_eq!(store.list_lists().unwrap()[0].name, "Kept");
            };
            let second = scope.spawn(open);
            open();
            second.join().unwrap();
        });
    }

    #[test]
    fn schema_v3_upgrade_preserves_staged_parts() {
        let (path, mut store) = db();
        begin(&mut store, 1, 1, 2);
        store
            .stage_part(&part(&path, 1, 0, "checkpoint survives upgrade"))
            .unwrap();
        store
            .conn
            .execute_batch(
                "ALTER TABLE download_generation DROP COLUMN last_error;
             ALTER TABLE download_generation DROP COLUMN state;
             DROP TABLE downloaded_revision;
             DROP TABLE download_job;
             DROP TABLE saved_search;
             DROP TABLE search_pref;
             DROP TABLE work_reading_status;
             DROP TABLE reading_queue;
             DROP TABLE reading_jump;
             DROP TABLE highlight;
             DROP TABLE reading_session;
             ALTER TABLE revision DROP COLUMN partial;
             ALTER TABLE revision DROP COLUMN pages_total;
             DELETE FROM schema_migrations WHERE version IN (4,5,6,7,8,9,10);",
            )
            .unwrap();
        drop(store);

        let store = Store::open(path.to_str().unwrap()).unwrap();
        assert_eq!(
            store.schema_version().unwrap(),
            super::super::SCHEMA_VERSION
        );
        let job = store.download_job(&work()).unwrap().unwrap();
        assert_eq!(job.state, "running");
        assert_eq!(job.completed_part_indices, vec![0]);

        let (completed_path, mut completed) = db();
        begin(&mut completed, 4, 1, 1);
        completed
            .stage_part(&part(&completed_path, 4, 0, "already published"))
            .unwrap();
        completed.publish_download(&work(), 4).unwrap();
        completed
            .conn
            .execute_batch(
                "ALTER TABLE download_generation DROP COLUMN last_error;
                 ALTER TABLE download_generation DROP COLUMN state;
                 DROP TABLE downloaded_revision;
                 DROP TABLE download_job;
                 DROP TABLE saved_search;
                 DROP TABLE search_pref;
                 DROP TABLE work_reading_status;
                 DROP TABLE reading_queue;
                 DROP TABLE reading_jump;
                 DROP TABLE highlight;
                 DROP TABLE reading_session;
                 ALTER TABLE revision DROP COLUMN partial;
                 ALTER TABLE revision DROP COLUMN pages_total;
                 DELETE FROM schema_migrations WHERE version IN (4,5,6,7,8,9,10);",
            )
            .unwrap();
        drop(completed);
        let completed = Store::open(completed_path.to_str().unwrap()).unwrap();
        assert_eq!(
            completed.download_job(&work()).unwrap().unwrap().state,
            "completed"
        );
    }

    fn db() -> (std::path::PathBuf, Store) {
        let nonce = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .unwrap()
            .as_nanos();
        let sequence = NEXT_DB_SEQUENCE.fetch_add(1, Ordering::Relaxed);
        let folder =
            std::env::temp_dir().join(format!("litapp-{}-{nonce}-{sequence}", std::process::id()));
        fs::create_dir_all(folder.join("staging")).unwrap();
        let path = folder.join("fixture.db");
        let store = Store::open(path.to_str().unwrap()).unwrap();
        (path, store)
    }

    fn begin(store: &mut Store, generation: i64, source_revision: i64, part_count: i64) {
        store
            .begin_download(&DownloadSpec {
                download_id: work(),
                generation,
                source_revision,
                part_count,
            })
            .unwrap();
    }

    fn part(path: &Path, generation: i64, index: i64, word: &str) -> StagedPart {
        part_for(
            path,
            generation,
            index,
            word,
            "https://fixture.invalid/story",
        )
    }

    fn part_for(path: &Path, generation: i64, index: i64, word: &str, url: &str) -> StagedPart {
        let name = format!("fixture-{generation}-{index}.json");
        let text =
            serde_json::json!({"title":"Fixture", "paragraphs":[word], "workUrl":url}).to_string();
        fs::write(path.parent().unwrap().join("staging").join(&name), &text).unwrap();
        StagedPart {
            path: name,
            length: text.len(),
            sha256: hex(&Sha256::digest(text.as_bytes())),
            generation,
            download_id: work(),
            part_index: index,
        }
    }

    fn part_with_paragraphs(path: &Path, generation: i64, paragraphs: &[&str]) -> StagedPart {
        let name = format!("fixture-{generation}-0.json");
        let text = serde_json::json!({
            "title":"Fixture",
            "paragraphs":paragraphs,
            "workUrl":"https://fixture.invalid/story"
        })
        .to_string();
        fs::write(path.parent().unwrap().join("staging").join(&name), &text).unwrap();
        StagedPart {
            path: name,
            length: text.len(),
            sha256: hex(&Sha256::digest(text.as_bytes())),
            generation,
            download_id: work(),
            part_index: 0,
        }
    }

    #[test]
    fn failed_refresh_and_restart_keep_old_revision_then_resolve_bookmarks_on_publish() {
        use crate::anchor::Resolution;

        let (path, mut store) = db();
        let original = [
            "This text stays exactly at ordinal zero.",
            "This bookmarked passage will move unchanged.",
            "This original passage is replaced with unrelated words.",
        ];
        begin(&mut store, 1, 1, 1);
        store
            .stage_part(&part_with_paragraphs(&path, 1, &original))
            .unwrap();
        let old_revision = store.publish_download(&work(), 1).unwrap();

        let anchors = (0..3)
            .map(|ordinal| {
                store
                    .anchor_for_block(old_revision, ordinal, 4)
                    .unwrap()
                    .unwrap()
            })
            .collect::<Vec<_>>();
        for anchor in &anchors {
            store.add_bookmark(&work(), anchor, None).unwrap();
        }

        begin(&mut store, 2, 2, 1);
        store
            .stage_part(&part_with_paragraphs(
                &path,
                2,
                &[
                    original[0],
                    "An inserted paragraph shifts the next passage.",
                    original[1],
                    "A wholly different replacement paragraph.",
                ],
            ))
            .unwrap();
        store
            .fail_download(&work(), 2, CoreError::StorageFailure)
            .unwrap();
        assert_eq!(store.current_revision(&work()).unwrap(), Some(old_revision));
        assert_eq!(store.search_all("original passage", 10).unwrap().len(), 1);
        drop(store);

        let mut store = Store::open(path.to_str().unwrap()).unwrap();
        let job = store.download_job(&work()).unwrap().unwrap();
        assert_eq!(job.state, "failed");
        assert_eq!(job.completed_part_indices, vec![0]);
        assert_eq!(store.current_revision(&work()).unwrap(), Some(old_revision));
        assert_eq!(store.search_all("original passage", 10).unwrap().len(), 1);

        store.resume_download(&work(), 2).unwrap();
        let new_revision = store.publish_download(&work(), 2).unwrap();
        assert_ne!(new_revision, old_revision);
        assert_eq!(store.search_all("original passage", 10).unwrap().len(), 0);
        assert_eq!(store.search_all("inserted paragraph", 10).unwrap().len(), 1);

        let bookmarks = store.list_bookmarks(&work()).unwrap();
        let resolutions = bookmarks
            .iter()
            .map(|bookmark| store.locate(&work(), &bookmark.anchor).unwrap().resolution)
            .collect::<Vec<_>>();
        assert_eq!(
            resolutions,
            vec![Resolution::Exact, Resolution::Moved, Resolution::Clamped]
        );

        let reply: serde_json::Value = serde_json::from_str(&crate::api::dispatch(
            &serde_json::json!({
                "method":"resolve_bookmarks",
                "dbPath":path.to_string_lossy(),
                "workId":work()
            })
            .to_string(),
        ))
        .unwrap();
        assert_eq!(reply["bookmarks"][0]["located"]["resolution"], "exact");
        assert_eq!(reply["bookmarks"][1]["located"]["resolution"], "moved");
        assert_eq!(reply["bookmarks"][2]["located"]["resolution"], "clamped");
        assert_eq!(
            reply["bookmarks"][1]["bookmark"]["anchor"]["revisionId"],
            old_revision
        );
        assert_eq!(reply["bookmarks"][1]["located"]["ordinal"], 2);
        assert_eq!(reply["bookmarks"][1]["located"]["blockLength"], 44);
    }

    #[test]
    fn generation_and_source_order_guard_publication() {
        let (db, mut store) = db();
        begin(&mut store, 1, 2, 1);
        store.stage_part(&part(&db, 1, 0, "original")).unwrap();
        let original = store.publish_download(&work(), 1).unwrap();
        begin(&mut store, 2, 3, 2);
        store.stage_part(&part(&db, 2, 0, "stale")).unwrap();
        begin(&mut store, 3, 4, 2);
        assert_eq!(
            store.check_download_generation(&work(), 2),
            Err(CoreError::StaleGeneration)
        );
        assert_eq!(
            store.stage_part(&part(&db, 2, 1, "stale")),
            Err(CoreError::StaleGeneration)
        );
        store.stage_part(&part(&db, 3, 1, "second")).unwrap();
        assert_eq!(
            store.publish_download(&work(), 3),
            Err(CoreError::StaleGeneration)
        );
        assert_eq!(store.current_revision(&work()).unwrap(), Some(original));
        store.stage_part(&part(&db, 3, 0, "updated")).unwrap();
        let updated = store.publish_download(&work(), 3).unwrap();
        begin(&mut store, 4, 3, 1);
        store.stage_part(&part(&db, 4, 0, "older")).unwrap();
        assert_eq!(
            store.publish_download(&work(), 4),
            Err(CoreError::StaleGeneration)
        );
        assert_eq!(store.current_revision(&work()).unwrap(), Some(updated));
        assert_eq!(store.search_local(&work(), "updated", 10).unwrap().len(), 1);
        assert!(store.search_all("original", 10).unwrap().is_empty());
    }

    #[test]
    fn rejects_outside_path_and_invalid_file_metadata() {
        let (db, mut store) = db();
        begin(&mut store, 1, 1, 1);
        assert_eq!(
            store.stage_part(&part_for(
                &db,
                1,
                0,
                "other",
                "https://fixture.invalid/other"
            )),
            Err(CoreError::UnsupportedMarkup)
        );
        let mut entry = part(&db, 1, 0, "original");
        let original_path = std::mem::replace(&mut entry.path, "../fixture.db".into());
        assert_eq!(store.stage_part(&entry), Err(CoreError::UnsupportedMarkup));
        entry.path = original_path;
        entry.length += 1;
        assert_eq!(store.stage_part(&entry), Err(CoreError::StorageFailure));
        entry.length -= 1;
        entry.sha256 = "0".repeat(64);
        assert_eq!(store.stage_part(&entry), Err(CoreError::StorageFailure));
        assert_eq!(
            store.publish_download(&work(), 1),
            Err(CoreError::StaleGeneration)
        );
    }

    #[test]
    fn kill_probe_child() {
        let Ok(path) = std::env::var("LITAPP_TEST_PUBLISH_DB") else {
            return;
        };
        let mut store = Store::open(&path).unwrap();
        store
            .publish_before_commit(&work(), 2, || {
                fs::write(Path::new(&path).with_extension("ready"), "uncommitted").unwrap();
                loop {
                    std::thread::park();
                }
            })
            .unwrap();
    }

    #[test]
    fn process_kill_rolls_back_text_and_search_together() {
        let (db, mut store) = db();
        begin(&mut store, 1, 1, 1);
        store.stage_part(&part(&db, 1, 0, "original")).unwrap();
        let original = store.publish_download(&work(), 1).unwrap();
        begin(&mut store, 2, 2, 1);
        store.stage_part(&part(&db, 2, 0, "updated")).unwrap();
        drop(store);

        let mut child = Command::new(std::env::current_exe().unwrap())
            .args(["--exact", "store::download::tests::kill_probe_child"])
            .env("LITAPP_TEST_PUBLISH_DB", &db)
            .stdout(Stdio::null())
            .spawn()
            .unwrap();
        let deadline = Instant::now() + Duration::from_secs(8);
        let marker = db.with_extension("ready");
        while !marker.exists() && Instant::now() < deadline {
            if child.try_wait().unwrap().is_some() {
                break;
            }
            std::thread::sleep(Duration::from_millis(20));
        }
        let entered = marker.exists();
        let _ = child.kill();
        child.wait().unwrap();
        assert!(
            entered,
            "child did not reach the transaction's pre-commit checkpoint"
        );

        let mut store = Store::open(db.to_str().unwrap()).unwrap();
        assert_eq!(store.current_revision(&work()).unwrap(), Some(original));
        assert_eq!(store.search_all("original", 10).unwrap().len(), 1);
        assert!(store.search_all("updated", 10).unwrap().is_empty());
        let updated = store.publish_download(&work(), 2).unwrap();
        assert_eq!(store.current_revision(&work()).unwrap(), Some(updated));
        assert_eq!(store.search_all("updated", 10).unwrap().len(), 1);
    }

    #[test]
    fn injected_transaction_failure_during_publish_keeps_previous_copy() {
        let (path, mut store) = db();
        begin(&mut store, 1, 1, 1);
        store.stage_part(&part(&path, 1, 0, "original")).unwrap();
        let original = store.publish_download(&work(), 1).unwrap();

        begin(&mut store, 2, 2, 1);
        store.stage_part(&part(&path, 2, 0, "replacement")).unwrap();
        {
            let conn = rusqlite::Connection::open(&path).unwrap();
            conn.execute_batch(
                "CREATE TRIGGER fail_publish BEFORE INSERT ON downloaded_revision
                 BEGIN SELECT RAISE(ABORT, 'injected publish failure'); END;",
            )
            .unwrap();
        }
        assert!(store.publish_download(&work(), 2).is_err());
        {
            let conn = rusqlite::Connection::open(&path).unwrap();
            conn.execute_batch("DROP TRIGGER fail_publish;").unwrap();
        }

        assert_eq!(store.current_revision(&work()).unwrap(), Some(original));
        assert_eq!(store.search_all("original", 10).unwrap().len(), 1);
        assert!(store.search_all("replacement", 10).unwrap().is_empty());
        assert!(store.has_downloaded_copy(&work()).unwrap());
        assert_eq!(store.list_works("offline").unwrap().len(), 1);

        // The staged part stays resumable after the failed transaction.
        store.publish_download(&work(), 2).unwrap();
        assert_eq!(store.search_all("replacement", 10).unwrap().len(), 1);
        assert!(store.search_all("original", 10).unwrap().is_empty());
    }

    #[test]
    fn staged_checkpoint_survives_reopen_and_resume_skips_verified_part() {
        let (db, mut store) = db();
        begin(&mut store, 1, 1, 2);
        store.stage_part(&part(&db, 1, 1, "second")).unwrap();
        let job = store.download_job(&work()).unwrap().unwrap();
        assert_eq!(job.completed_parts, 1);
        assert_eq!(job.completed_part_indices, vec![1]);
        assert_eq!(job.state, "running");
        drop(store);

        // Simulate process death during the other part, before it reaches the
        // validated staging transaction. Only part 1 is a checkpoint.
        let mut store = Store::open(db.to_str().unwrap()).unwrap();
        assert_eq!(
            store
                .download_job(&work())
                .unwrap()
                .unwrap()
                .completed_parts,
            1
        );
        assert_eq!(
            store
                .download_job(&work())
                .unwrap()
                .unwrap()
                .completed_part_indices,
            vec![1]
        );
        store.stage_part(&part(&db, 1, 0, "first")).unwrap();
        assert_eq!(
            store
                .download_job(&work())
                .unwrap()
                .unwrap()
                .completed_parts,
            2
        );
        store.publish_download(&work(), 1).unwrap();
        let job = store.download_job(&work()).unwrap().unwrap();
        assert_eq!(job.state, "completed");
        assert_eq!(job.completed_parts, 2);
    }

    #[test]
    fn process_kill_during_part_acquisition_resumes_from_missing_index() {
        let (db, mut store) = db();
        begin(&mut store, 1, 1, 2);
        store
            .stage_part(&part(&db, 1, 1, "already verified"))
            .unwrap();
        drop(store);

        let mut child = Command::new(std::env::current_exe().unwrap())
            .args(["--exact", "store::download::partial_part_probe_child"])
            .env("LITAPP_TEST_PARTIAL_DB", &db)
            .stdout(Stdio::null())
            .spawn()
            .unwrap();
        let deadline = Instant::now() + Duration::from_secs(8);
        let marker = db.with_extension("part-ready");
        while !marker.exists() && Instant::now() < deadline {
            if child.try_wait().unwrap().is_some() {
                break;
            }
            std::thread::sleep(Duration::from_millis(20));
        }
        let interrupted_during_part = marker.exists();
        let _ = child.kill();
        child.wait().unwrap();
        assert!(
            interrupted_during_part,
            "child did not reach partial part write"
        );

        let mut store = Store::open(db.to_str().unwrap()).unwrap();
        let job = store.download_job(&work()).unwrap().unwrap();
        assert_eq!(job.completed_parts, 1);
        assert_eq!(job.completed_part_indices, vec![1]);
        assert_eq!(job.state, "running");
        let missing = (0..job.part_count)
            .filter(|index| !job.completed_part_indices.contains(index))
            .collect::<Vec<_>>();
        assert_eq!(missing, vec![0]);
        store
            .stage_part(&part(&db, 1, missing[0], "complete part"))
            .unwrap();
        assert_eq!(
            store
                .download_job(&work())
                .unwrap()
                .unwrap()
                .completed_part_indices,
            vec![0, 1]
        );
        store.publish_download(&work(), 1).unwrap();
        assert_eq!(
            store.download_job(&work()).unwrap().unwrap().state,
            "completed"
        );
    }

    #[test]
    fn pause_resume_error_and_cancel_are_durable_and_tombstoned() {
        let (db, mut store) = db();
        begin(&mut store, 0, 1, 1);
        store
            .stage_part(&part(&db, 0, 0, "prior complete copy"))
            .unwrap();
        let prior = store.publish_download(&work(), 0).unwrap();

        begin(&mut store, 1, 2, 2);
        store
            .stage_part(&part(&db, 1, 0, "kept until cancel"))
            .unwrap();
        store.pause_download(&work(), 1).unwrap();
        assert_eq!(
            store.stage_part(&part(&db, 1, 1, "blocked")),
            Err(CoreError::StaleGeneration)
        );
        drop(store);

        let mut store = Store::open(db.to_str().unwrap()).unwrap();
        let job = store.download_job(&work()).unwrap().unwrap();
        assert_eq!(job.state, "paused");
        assert_eq!(job.completed_parts, 1);
        store.resume_download(&work(), 1).unwrap();
        store
            .fail_download(&work(), 1, CoreError::StorageFailure)
            .unwrap();
        let job = store.download_job(&work()).unwrap().unwrap();
        assert_eq!(job.state, "failed");
        assert_eq!(job.last_error.as_deref(), Some("StorageFailure"));
        store.resume_download(&work(), 1).unwrap();
        assert_eq!(
            store.download_job(&work()).unwrap().unwrap().last_error,
            None
        );
        store.cancel_download(&work(), 1).unwrap();
        let job = store.download_job(&work()).unwrap().unwrap();
        assert_eq!(job.state, "cancelled");
        assert_eq!(job.completed_parts, 0);
        assert_eq!(store.current_revision(&work()).unwrap(), Some(prior));
        assert_eq!(
            store.search_all("prior complete copy", 10).unwrap().len(),
            1
        );
        assert_eq!(
            store.stage_part(&part(&db, 1, 1, "late")),
            Err(CoreError::StaleGeneration)
        );
        assert_eq!(
            store.publish_download(&work(), 1),
            Err(CoreError::StaleGeneration)
        );
        assert_eq!(
            store.begin_download(&DownloadSpec {
                download_id: work(),
                generation: 1,
                source_revision: 1,
                part_count: 2
            }),
            Err(CoreError::StaleGeneration)
        );

        // A newer generation remains valid while stale attempts cannot revive
        // the cancelled generation or change its tombstone.
        begin(&mut store, 2, 3, 1);
        assert_eq!(
            store.stage_part(&part(&db, 1, 1, "stale")),
            Err(CoreError::StaleGeneration)
        );
        store
            .stage_part(&part(&db, 2, 0, "new generation"))
            .unwrap();
        store.publish_download(&work(), 2).unwrap();
        assert_eq!(
            store.download_job(&work()).unwrap().unwrap().state,
            "completed"
        );
    }

    #[test]
    fn explicit_removal_preserves_reading_data_and_never_removes_bundled_copy() {
        let (db, mut store) = db();
        // A bundled/current revision has no downloaded marker and must not be
        // mistaken for a removable offline copy.
        store
            .conn
            .execute(
                "INSERT INTO work(id,cover_key,title,author,category,content_type,word_count)
             VALUES ('work:bundled','work:bundled','Bundled','Author','Story','story',1)",
                [],
            )
            .unwrap();
        store.conn.execute(
            "INSERT INTO revision(work_id,ordinal,created_at,is_current) VALUES ('work:bundled',1,0,1)", [],
        ).unwrap();
        let bundled_revision = store.conn.last_insert_rowid();
        store.conn.execute(
            "INSERT INTO block(revision_id,ordinal,chapter_index,text,text_hash) VALUES (?1,0,0,'Bundled text','hash')",
            [bundled_revision],
        ).unwrap();
        assert!(!store.has_downloaded_copy("work:bundled").unwrap());
        assert!(!store.remove_download("work:bundled").unwrap());
        assert_eq!(
            store.current_revision("work:bundled").unwrap(),
            Some(bundled_revision)
        );

        begin(&mut store, 1, 1, 1);
        store.stage_part(&part(&db, 1, 0, "saved passage")).unwrap();
        let revision = store.publish_download(&work(), 1).unwrap();
        assert_eq!(store.publish_download(&work(), 1).unwrap(), revision);
        assert!(store.has_downloaded_copy(&work()).unwrap());
        let anchor = store.anchor_for_block(revision, 0, 3).unwrap().unwrap();
        store.save_position(&work(), &anchor).unwrap();
        store
            .add_bookmark(&work(), &anchor, Some("keep this note"))
            .unwrap();
        store.set_saved(&work(), true).unwrap();
        store.touch_history(&work()).unwrap();
        let list = store.create_list("Local").unwrap();
        store.add_to_list(list, &work()).unwrap();

        assert!(store.remove_download(&work()).unwrap());
        assert!(!store.has_downloaded_copy(&work()).unwrap());
        assert!(!store.remove_download(&work()).unwrap());
        assert_eq!(store.current_revision(&work()).unwrap(), Some(revision));
        let retained_blocks: i64 = store
            .conn
            .query_row(
                "SELECT count(*) FROM block WHERE revision_id=?1",
                [revision],
                |row| row.get(0),
            )
            .unwrap();
        let retained_parts: i64 = store
            .conn
            .query_row(
                "SELECT count(*) FROM download_part WHERE download_id=?1",
                [work()],
                |row| row.get(0),
            )
            .unwrap();
        assert_eq!(retained_blocks, 0);
        assert_eq!(retained_parts, 0);
        assert!(store
            .list_works("offline")
            .unwrap()
            .iter()
            .all(|row| row.id != work()));
        assert!(store.get_position(&work()).unwrap().is_some());
        assert_eq!(store.list_bookmarks(&work()).unwrap().len(), 1);
        assert!(store.is_saved(&work()).unwrap());
        let history_count: i64 = store
            .conn
            .query_row(
                "SELECT count(*) FROM history WHERE work_id=?1",
                [work()],
                |row| row.get(0),
            )
            .unwrap();
        assert_eq!(history_count, 1);
        assert!(store
            .list_items(list)
            .unwrap()
            .iter()
            .any(|row| row.id == work()));
        assert!(store.search_all("saved passage", 10).unwrap().is_empty());
        assert_eq!(
            store.current_revision("work:bundled").unwrap(),
            Some(bundled_revision)
        );

        // Removing the copy leaves an empty revision shell, which must be
        // reusable for the same unchanged source revision rather than being
        // rejected as stale or creating a duplicate revision ordinal.
        begin(&mut store, 2, 1, 1);
        store.stage_part(&part(&db, 2, 0, "saved passage")).unwrap();
        assert_eq!(store.publish_download(&work(), 2).unwrap(), revision);
        assert!(store.has_downloaded_copy(&work()).unwrap());
        assert_eq!(store.search_all("saved passage", 10).unwrap().len(), 1);

        // Refreshing the same work creates a replacement while keeping the
        // previous complete copy available.
        begin(&mut store, 3, 2, 2);
        store
            .stage_part(&part(&db, 3, 0, "refreshed passage"))
            .unwrap();
        store
            .stage_part(&part(&db, 3, 1, "refreshed second part"))
            .unwrap();
        let refreshed_revision = store.publish_download(&work(), 3).unwrap();
        assert_ne!(refreshed_revision, revision);
        assert_eq!(store.search_all("refreshed passage", 10).unwrap().len(), 1);
        let stale_body_count: i64 = store
            .conn
            .query_row(
                "SELECT count(*) FROM block WHERE revision_id=?1",
                [revision],
                |row| row.get(0),
            )
            .unwrap();
        // Older revision text remains in SQLite for now, but is no longer the
        // current/offline revision and is not searchable through block_fts.
        assert_eq!(stale_body_count, 1);

        // Explicit removal must also cancel an active replacement and discard
        // its staged bytes, as well as remove the current published text.
        begin(&mut store, 4, 3, 2);
        store
            .stage_part(&part(&db, 4, 0, "part staged for replacement"))
            .unwrap();
        assert!(store.remove_download(&work()).unwrap());
        let cancelled = store.download_job(&work()).unwrap().unwrap();
        assert_eq!(cancelled.generation, 4);
        assert_eq!(cancelled.state, "cancelled");
        assert_eq!(cancelled.completed_parts, 0);
        assert_eq!(
            store.publish_download(&work(), 4),
            Err(CoreError::StaleGeneration)
        );
        let staged_parts: i64 = store
            .conn
            .query_row(
                "SELECT count(*) FROM download_part WHERE download_id=?1",
                [work()],
                |row| row.get(0),
            )
            .unwrap();
        assert_eq!(staged_parts, 0);
        assert!(!store.has_downloaded_copy(&work()).unwrap());
        assert_eq!(
            store.current_revision(&work()).unwrap(),
            Some(refreshed_revision)
        );
        assert!(store.open_reader(&work()).unwrap().unwrap().block_count == 0);
        assert!(store
            .list_works("offline")
            .unwrap()
            .iter()
            .all(|row| row.id != work()));
        assert!(store.search_all("saved passage", 10).unwrap().is_empty());
    }

    fn live_payload(
        work_id: &str,
        chapters: Vec<(&str, Vec<&str>)>,
        mark_downloaded: bool,
        download_generation: Option<i64>,
    ) -> crate::store::LiveWorkPayload {
        crate::store::LiveWorkPayload {
            work_id: work_id.to_string(),
            cover_key: work_id.to_string(),
            title: "Live Story".into(),
            author: "Author".into(),
            category: "STORY".into(),
            content_type: "story".into(),
            source_id: "live-story".into(),
            chapters: chapters
                .into_iter()
                .map(|(title, paragraphs)| crate::store::SeedChapter {
                    title: title.to_string(),
                    paragraphs: paragraphs.into_iter().map(str::to_string).collect(),
                })
                .collect(),
            mark_downloaded,
            download_generation,
        }
    }

    fn insert_job_row(
        store: &mut Store,
        work_id: &str,
        generation: i64,
        state: &str,
        allow_download: i64,
    ) {
        store
            .conn
            .execute(
                "INSERT INTO download_job(work_id, slug, title, author, category, content_type,
                    allow_download, state, pages_done, pages_total, last_error, generation,
                    created_at, updated_at)
                 VALUES (?1, 'live-story', 'Live Story', 'Author', 'STORY', 'story',
                    ?2, ?3, 0, 1, NULL, ?4, 0, 0)
                 ON CONFLICT(work_id) DO UPDATE SET
                    generation = excluded.generation,
                    state = excluded.state,
                    allow_download = excluded.allow_download,
                    pages_done = 0,
                    pages_total = 1,
                    last_error = NULL",
                params![work_id, allow_download, state, generation],
            )
            .unwrap();
    }

    #[test]
    fn live_payload_validation_rejects_incomplete_copies_without_changing_storage() {
        let (_db, mut store) = db();
        let id = "lit:validated";
        store
            .upsert_live_work(&live_payload(
                id,
                vec![("Page 1", vec!["Original lighthouse passage."])],
                false,
                None,
            ))
            .unwrap();
        let original_revision = store.current_revision(id).unwrap().unwrap();

        assert!(store
            .upsert_live_work(&live_payload(id, vec![], false, None))
            .is_err());
        assert!(store
            .upsert_live_work(&live_payload(id, vec![("Page 1", vec![])], false, None))
            .is_err());
        assert!(store
            .upsert_live_work(&live_payload(
                id,
                vec![("Page 1", vec!["replacement text", "   "])],
                false,
                None
            ))
            .is_err());
        assert!(store
            .upsert_live_work(&live_payload(
                id,
                vec![("Page 1", vec!["ok"]), ("Page 2", vec!["   "])],
                false,
                None
            ))
            .is_err());
        let mut too_many_chapters = Vec::new();
        for index in 0..201 {
            too_many_chapters.push((format!("Page {}", index + 1), vec!["replacement chapter"]));
        }
        let over_limit: Vec<(&str, Vec<&str>)> = too_many_chapters
            .iter()
            .map(|(title, paragraphs)| (title.as_str(), paragraphs.clone()))
            .collect();
        assert!(store
            .upsert_live_work(&live_payload(id, over_limit, false, None))
            .is_err());
        let many_paragraphs = vec!["replacement paragraph"; 50_001];
        assert!(store
            .upsert_live_work(&live_payload(
                id,
                vec![("Page 1", many_paragraphs)],
                false,
                None
            ))
            .is_err());

        let mut blank_metadata =
            live_payload(id, vec![("Page 1", vec!["replacement"])], false, None);
        blank_metadata.title = "   ".into();
        assert!(store.upsert_live_work(&blank_metadata).is_err());

        assert_eq!(store.current_revision(id).unwrap(), Some(original_revision));
        assert_eq!(
            store
                .search_local(id, "Original lighthouse", 10)
                .unwrap()
                .len(),
            1
        );
        assert!(store
            .search_local(id, "replacement", 10)
            .unwrap()
            .is_empty());
        assert_eq!(store.open_work(id).unwrap().unwrap().title, "Live Story");
    }

    #[test]
    fn generation_guarded_publication_requires_running_job_and_preserves_old_copy() {
        let (_db, mut store) = db();
        let id = "lit:guarded";
        insert_job_row(&mut store, id, 1, "running", 1);
        store
            .upsert_live_work(&live_payload(
                id,
                vec![("Page 1", vec!["Original saved passage."])],
                true,
                Some(1),
            ))
            .unwrap();
        let original_revision = store.current_revision(id).unwrap().unwrap();

        insert_job_row(&mut store, id, 5, "paused", 1);
        assert_eq!(
            store
                .upsert_live_work(&live_payload(
                    id,
                    vec![("Page 1", vec!["Replacement passage."])],
                    true,
                    Some(5),
                ))
                .unwrap_err(),
            "download job is no longer active"
        );
        assert_eq!(store.current_revision(id).unwrap(), Some(original_revision));
        assert_eq!(store.search_all("Original saved", 10).unwrap().len(), 1);
        assert!(store.search_all("Replacement", 10).unwrap().is_empty());

        insert_job_row(&mut store, id, 5, "running", 1);
        assert_eq!(
            store
                .upsert_live_work(&live_payload(
                    id,
                    vec![("Page 1", vec!["Replacement passage."])],
                    true,
                    Some(4),
                ))
                .unwrap_err(),
            "download job is no longer active"
        );
        assert_eq!(store.current_revision(id).unwrap(), Some(original_revision));

        insert_job_row(&mut store, id, 5, "cancelled", 1);
        assert_eq!(
            store
                .upsert_live_work(&live_payload(
                    id,
                    vec![("Page 1", vec!["Replacement passage."])],
                    true,
                    Some(5),
                ))
                .unwrap_err(),
            "download job is no longer active"
        );
        assert_eq!(store.current_revision(id).unwrap(), Some(original_revision));
        assert_eq!(store.search_all("Original saved", 10).unwrap().len(), 1);

        insert_job_row(&mut store, id, 5, "running", 0);
        assert_eq!(
            store
                .upsert_live_work(&live_payload(
                    id,
                    vec![("Page 1", vec!["Replacement passage."])],
                    true,
                    Some(5),
                ))
                .unwrap_err(),
            "download job is no longer active"
        );
        assert_eq!(store.current_revision(id).unwrap(), Some(original_revision));

        insert_job_row(&mut store, id, 5, "running", 1);
        store.set_download_job_progress(id, 5, 2, 2).unwrap();
        store
            .upsert_live_work(&live_payload(
                id,
                vec![
                    ("Page 1", vec!["Fresh lighthouse opening."]),
                    ("Page 2", vec!["Fresh lighthouse close."]),
                ],
                true,
                Some(5),
            ))
            .unwrap();
        let new_revision = store.current_revision(id).unwrap().unwrap();
        assert_ne!(new_revision, original_revision);
        assert!(store.has_downloaded_copy(id).unwrap());
        assert_eq!(store.search_all("Original saved", 10).unwrap().len(), 0);
        assert_eq!(store.search_all("Fresh lighthouse", 10).unwrap().len(), 2);
        let job: (String, i64, i64, Option<String>) = store
            .conn
            .query_row(
                "SELECT state, pages_done, pages_total, last_error FROM download_job WHERE work_id=?1",
                [id],
                |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?, r.get(3)?)),
            )
            .unwrap();
        assert_eq!(
            job,
            ("completed".to_string(), 2, 2, None),
            "publishing atomically marks the active job completed"
        );
    }

    #[test]
    fn ordinary_reading_does_not_replace_downloaded_copy() {
        let (_db, mut store) = db();
        let id = "lit:ordinary";
        insert_job_row(&mut store, id, 1, "running", 1);
        store
            .upsert_live_work(&live_payload(
                id,
                vec![("Page 1", vec!["Saved passage stays."])],
                true,
                Some(1),
            ))
            .unwrap();
        let saved_revision = store.current_revision(id).unwrap().unwrap();

        let unchanged = store
            .upsert_live_work(&live_payload(
                id,
                vec![("Page 1", vec!["Ordinary refresh text."])],
                false,
                None,
            ))
            .unwrap();
        assert_eq!(unchanged.revision_id, saved_revision);
        assert_eq!(store.current_revision(id).unwrap(), Some(saved_revision));
        assert!(store.has_downloaded_copy(id).unwrap());
        assert_eq!(store.search_all("Saved passage", 10).unwrap().len(), 1);
        assert!(store.search_all("Ordinary refresh", 10).unwrap().is_empty());

        // A work without a downloaded copy can still be cached by ordinary reading.
        let fresh_id = "lit:cache-only";
        store
            .upsert_live_work(&live_payload(
                fresh_id,
                vec![("Page 1", vec!["Temporary reading cache."])],
                false,
                None,
            ))
            .unwrap();
        assert!(!store.has_downloaded_copy(fresh_id).unwrap());
        assert_eq!(
            store
                .search_local(fresh_id, "Temporary reading cache", 10)
                .unwrap()
                .len(),
            1
        );
        assert!(store
            .search_all("Temporary reading cache", 10)
            .unwrap()
            .is_empty());
    }

    fn job_input(work_id: &str, slug: &str, allow_download: bool) -> DownloadJobInput {
        DownloadJobInput {
            work_id: work_id.to_string(),
            slug: slug.to_string(),
            title: "Live Story".into(),
            author: "Author".into(),
            category: "STORY".into(),
            content_type: "story".into(),
            allow_download,
        }
    }

    #[test]
    fn download_jobs_control_lifecycle_and_monotonic_generations() {
        let (_db, mut store) = db();
        let first = store
            .enqueue_download(&job_input("lit:job-one", "job-one", true))
            .unwrap();
        assert_eq!(first.state, "queued");
        assert_eq!(first.generation, 1);
        assert!(first.allow_download);
        assert_eq!((first.pages_done, first.pages_total), (0, 0));

        assert!(store
            .enqueue_download(&job_input("lit:disabled", "disabled", false))
            .is_err());
        assert!(store
            .enqueue_download(&job_input("  ", "slug", true))
            .is_err());
        assert!(store
            .enqueue_download(&job_input("lit:blank-slug", "  ", true))
            .is_err());

        let second = store
            .enqueue_download(&job_input("lit:job-two", "job-two", true))
            .unwrap();
        assert_eq!(second.generation, 2);
        let deduped = store
            .enqueue_download(&job_input("lit:job-one", "job-one", true))
            .unwrap();
        assert_eq!(deduped.generation, 3, "generation is globally monotonic");
        assert_eq!(store.list_download_jobs().unwrap().len(), 2);
        assert_eq!(
            store.list_download_jobs().unwrap()[0].work_id,
            "lit:job-one",
            "most recently updated job is first"
        );

        assert!(store.start_download_job("lit:job-one", 2).is_err());
        store.start_download_job("lit:job-one", 3).unwrap();
        assert_eq!(
            store
                .get_download_job("lit:job-one")
                .unwrap()
                .unwrap()
                .state,
            "running"
        );
        assert!(store
            .set_download_job_progress("lit:job-one", 3, 3, 2)
            .is_err());
        assert!(store
            .set_download_job_progress("lit:job-one", 3, 0, 201)
            .is_err());
        assert!(store
            .set_download_job_progress("lit:job-one", 3, -1, 2)
            .is_err());
        assert!(store
            .set_download_job_progress("lit:job-one", 2, 1, 2)
            .is_err());
        store
            .set_download_job_progress("lit:job-one", 3, 2, 7)
            .unwrap();
        let progress = store.get_download_job("lit:job-one").unwrap().unwrap();
        assert_eq!((progress.pages_done, progress.pages_total), (2, 7));

        store.pause_download_job("lit:job-one", 3).unwrap();
        assert_eq!(
            store
                .get_download_job("lit:job-one")
                .unwrap()
                .unwrap()
                .state,
            "paused"
        );
        assert!(store.pause_download_job("lit:job-one", 3).is_err());
        assert!(store
            .set_download_job_progress("lit:job-one", 3, 2, 7)
            .is_err());

        let resumed = store.resume_download_job("lit:job-one").unwrap();
        assert_eq!(resumed.generation, 4);
        assert_eq!(resumed.state, "queued");
        assert_eq!((resumed.pages_done, resumed.pages_total), (0, 0));
        assert_eq!(resumed.last_error, None);
        store.start_download_job("lit:job-one", 4).unwrap();
        store
            .wait_download_job("lit:job-one", 4, "Waiting for Wi-Fi")
            .unwrap();
        let waiting = store.get_download_job("lit:job-one").unwrap().unwrap();
        assert_eq!(waiting.state, "waiting");
        assert_eq!(waiting.last_error.as_deref(), Some("Waiting for Wi-Fi"));
        assert!(store.wait_download_job("lit:job-one", 4, "again").is_err());

        let failed_resume = store.resume_download_job("lit:job-one").unwrap();
        assert_eq!(failed_resume.generation, 5);
        store.start_download_job("lit:job-one", 5).unwrap();
        let long_message = "x".repeat(400);
        store
            .fail_download_job("lit:job-one", 5, &long_message)
            .unwrap();
        let failed = store.get_download_job("lit:job-one").unwrap().unwrap();
        assert_eq!(failed.state, "failed");
        assert_eq!(failed.last_error.as_ref().unwrap().chars().count(), 300);

        let retry_resume = store.resume_download_job("lit:job-one").unwrap();
        assert_eq!(retry_resume.generation, 6);
        assert_eq!(retry_resume.last_error, None);
        store.start_download_job("lit:job-one", 6).unwrap();
        store
            .set_download_job_progress("lit:job-one", 6, 2, 7)
            .unwrap();
        store.cancel_download_job("lit:job-one").unwrap();
        let cancelled = store.get_download_job("lit:job-one").unwrap().unwrap();
        assert_eq!(cancelled.state, "cancelled");
        assert_eq!((cancelled.pages_done, cancelled.pages_total), (0, 0));
        assert_eq!(cancelled.last_error, None);
        assert!(store.resume_download_job("lit:job-one").is_err());
        assert!(store.start_download_job("lit:job-one", 6).is_err());

        // The other job was never started; start it, then simulate process
        // death recovery.
        store.start_download_job("lit:job-two", 2).unwrap();
        store
            .set_download_job_progress("lit:job-two", 2, 1, 3)
            .unwrap();
        let recovered = store.recover_interrupted_download_jobs().unwrap();
        assert_eq!(recovered.len(), 1);
        assert_eq!(recovered[0].work_id, "lit:job-two");
        assert_eq!(recovered[0].state, "paused");
        assert_eq!((recovered[0].pages_done, recovered[0].pages_total), (0, 0));
        assert_eq!(
            recovered[0].last_error.as_deref(),
            Some("Interrupted. Resume to restart.")
        );
        assert!(store
            .recover_interrupted_download_jobs()
            .unwrap()
            .is_empty());

        // Completing a job prevents cancellation, and removal keeps the row
        // tombstone for monotonic generations.
        let resumed_two = store.resume_download_job("lit:job-two").unwrap();
        assert_eq!(resumed_two.generation, 7);
        store.start_download_job("lit:job-two", 7).unwrap();
        store
            .set_download_job_progress("lit:job-two", 7, 1, 1)
            .unwrap();
        store
            .upsert_live_work(&live_payload(
                "lit:job-two",
                vec![("Page 1", vec!["Completed job text."])],
                true,
                Some(7),
            ))
            .unwrap();
        store.cancel_download_job("lit:job-two").unwrap();
        assert_eq!(
            store
                .get_download_job("lit:job-two")
                .unwrap()
                .unwrap()
                .state,
            "completed"
        );
        store.remove_download("lit:job-two").unwrap();
        let removed = store.get_download_job("lit:job-two").unwrap().unwrap();
        assert_eq!(removed.state, "removed");
        assert_eq!(removed.generation, 7);
        let next = store
            .enqueue_download(&job_input("lit:job-two", "job-two", true))
            .unwrap();
        assert_eq!(
            next.generation, 8,
            "removed rows are retained so generations stay monotonic"
        );
    }

    #[test]
    fn eligibility_denied_job_cannot_start_or_resume_and_cancel_keeps_tombstones() {
        let (db, mut store) = db();
        let id = "lit:denied-job";
        insert_job_row(&mut store, id, 9, "queued", 0);
        assert!(store.start_download_job(id, 9).is_err());
        assert_eq!(store.get_download_job(id).unwrap().unwrap().state, "queued");

        insert_job_row(&mut store, id, 9, "failed", 0);
        assert!(store.resume_download_job(id).is_err());
        let row = store.get_download_job(id).unwrap().unwrap();
        assert_eq!(row.generation, 9);
        assert_eq!(row.state, "failed");

        insert_job_row(&mut store, id, 10, "removed", 1);
        store.cancel_download_job(id).unwrap();
        assert_eq!(
            store.get_download_job(id).unwrap().unwrap().state,
            "removed"
        );

        insert_job_row(&mut store, id, 11, "waiting", 1);
        {
            let conn = rusqlite::Connection::open(&db).unwrap();
            conn.execute(
                "UPDATE download_job SET pages_done=2, pages_total=3, last_error='Waiting for Wi-Fi'
                 WHERE work_id=?1",
                [id],
            )
            .unwrap();
        }
        store.pause_download_job(id, 11).unwrap();
        let paused = store.get_download_job(id).unwrap().unwrap();
        assert_eq!(paused.state, "paused");
        assert_eq!(paused.last_error, None);

        insert_job_row(&mut store, id, 12, "running", 1);
        store.cancel_download_job(id).unwrap();
        let cancelled = store.get_download_job(id).unwrap().unwrap();
        assert_eq!(cancelled.state, "cancelled");
        assert_eq!((cancelled.pages_done, cancelled.pages_total), (0, 0));
    }

    #[test]
    fn permission_denied_and_invalid_refresh_keep_last_good_offline_copy() {
        let (_db, mut store) = db();
        let id = "lit:refresh-guard";
        insert_job_row(&mut store, id, 2, "running", 1);
        store
            .upsert_live_work(&live_payload(
                id,
                vec![("Page 1", vec!["Original offline passage."])],
                true,
                Some(2),
            ))
            .unwrap();
        let original_revision = store.current_revision(id).unwrap().unwrap();
        insert_job_row(&mut store, id, 3, "completed", 1);

        // Permission loss stops a new enqueue without touching the saved copy.
        assert!(store
            .enqueue_download(&job_input(id, "refresh-guard", false))
            .is_err());
        assert_eq!(
            store.get_download_job(id).unwrap().unwrap().state,
            "completed"
        );
        assert!(store.has_downloaded_copy(id).unwrap());
        assert_eq!(store.search_all("Original offline", 10).unwrap().len(), 1);
        assert!(store
            .list_works("offline")
            .unwrap()
            .iter()
            .any(|work| work.id == id));

        // A replacement with an invalid page fails validation atomically.
        insert_job_row(&mut store, id, 4, "running", 1);
        assert!(store
            .upsert_live_work(&live_payload(
                id,
                vec![
                    ("Page 1", vec!["Replacement passage."]),
                    ("Page 2", vec!["   "]),
                ],
                true,
                Some(4),
            ))
            .is_err());
        assert_eq!(store.current_revision(id).unwrap(), Some(original_revision));
        assert!(store.has_downloaded_copy(id).unwrap());
        assert_eq!(store.search_all("Original offline", 10).unwrap().len(), 1);
        assert!(store.search_all("Replacement", 10).unwrap().is_empty());
        assert_eq!(
            store.get_download_job(id).unwrap().unwrap().state,
            "running"
        );

        // A stale generation cannot publish or replace the good copy.
        insert_job_row(&mut store, id, 5, "running", 1);
        assert_eq!(
            store
                .upsert_live_work(&live_payload(
                    id,
                    vec![("Page 1", vec!["Stale passage."])],
                    true,
                    Some(4),
                ))
                .unwrap_err(),
            "download job is no longer active"
        );
        assert_eq!(store.current_revision(id).unwrap(), Some(original_revision));
        assert_eq!(store.search_all("Original offline", 10).unwrap().len(), 1);

        // A valid refresh replaces text and offline search exactly once.
        store
            .upsert_live_work(&live_payload(
                id,
                vec![("Page 1", vec!["Fresh offline passage."])],
                true,
                Some(5),
            ))
            .unwrap();
        assert!(store.has_downloaded_copy(id).unwrap());
        assert!(store.search_all("Original offline", 10).unwrap().is_empty());
        assert_eq!(store.search_all("Fresh offline", 10).unwrap().len(), 1);

        // Removal removes search and offline listing but keeps work metadata.
        assert!(store.remove_download(id).unwrap());
        assert!(!store.has_downloaded_copy(id).unwrap());
        assert!(store.search_all("Fresh offline", 10).unwrap().is_empty());
        assert!(store
            .list_works("offline")
            .unwrap()
            .iter()
            .all(|work| work.id != id));
        assert!(store.open_work(id).unwrap().is_some());
        assert_eq!(
            store.get_download_job(id).unwrap().unwrap().state,
            "removed"
        );
    }

    #[test]
    fn mark_downloaded_requires_active_allowed_job_and_matching_page_total() {
        let (_db, mut store) = db();
        let id = "lit:requires-job";
        let mut payload = live_payload(
            id,
            vec![("Page 1", vec!["Saved without a job."])],
            true,
            None,
        );
        assert_eq!(
            store.upsert_live_work(&payload).unwrap_err(),
            "download job is no longer active"
        );
        assert!(store.open_work(id).unwrap().is_none());

        insert_job_row(&mut store, id, 4, "running", 0);
        assert_eq!(
            store.upsert_live_work(&payload).unwrap_err(),
            "download job is no longer active"
        );
        assert!(store.open_work(id).unwrap().is_none());

        insert_job_row(&mut store, id, 4, "running", 1);
        store.set_download_job_progress(id, 4, 0, 0).unwrap();
        payload.download_generation = Some(4);
        assert_eq!(
            store.upsert_live_work(&payload).unwrap_err(),
            "download job page count does not match chapters"
        );
        assert!(store.open_work(id).unwrap().is_none());
        store.set_download_job_progress(id, 4, 1, 3).unwrap();
        payload.chapters = vec![
            crate::store::SeedChapter {
                title: "Page 1".into(),
                paragraphs: vec!["First chapter.".into()],
            },
            crate::store::SeedChapter {
                title: "Page 2".into(),
                paragraphs: vec!["Second chapter.".into()],
            },
        ];
        assert!(store.upsert_live_work(&payload).is_err());
        assert!(store.open_work(id).unwrap().is_none());
        assert_eq!(
            store.get_download_job(id).unwrap().unwrap().state,
            "running"
        );

        store.set_download_job_progress(id, 4, 2, 2).unwrap();
        store.upsert_live_work(&payload).unwrap();
        assert!(store.has_downloaded_copy(id).unwrap());
        let job = store.get_download_job(id).unwrap().unwrap();
        assert_eq!(job.state, "completed");
        assert_eq!((job.pages_done, job.pages_total), (2, 2));
    }

    #[test]
    fn download_storage_separates_saved_and_temporary_cache_bytes() {
        let (_db, mut store) = db();
        let saved_text = "Saved copy text.";
        let cache_text = "Temporary reading cache text.";
        insert_job_row(&mut store, "lit:saved-storage", 1, "running", 1);
        store
            .upsert_live_work(&live_payload(
                "lit:saved-storage",
                vec![("Page 1", vec![saved_text])],
                true,
                Some(1),
            ))
            .unwrap();
        store
            .upsert_live_work(&live_payload(
                "lit:cache-storage",
                vec![("Page 1", vec![cache_text])],
                false,
                None,
            ))
            .unwrap();
        let usage = store.download_storage().unwrap();
        assert_eq!(usage.works.len(), 1);
        assert_eq!(usage.works[0].work_id, "lit:saved-storage");
        assert_eq!(usage.works[0].bytes, saved_text.len() as i64);
        assert_eq!(usage.saved_bytes, saved_text.len() as i64);
        assert_eq!(usage.cache_bytes, cache_text.len() as i64);

        store.remove_download("lit:saved-storage").unwrap();
        let after = store.download_storage().unwrap();
        assert_eq!(after.saved_bytes, 0);
        assert!(after.works.is_empty());
        assert_eq!(after.cache_bytes, cache_text.len() as i64);
    }

    #[test]
    fn replacement_publish_clears_the_previous_export_grant() {
        let (path, mut store) = db();
        begin(&mut store, 1, 1, 1);
        store
            .stage_part(&part(&path, 1, 0, "first exportable copy"))
            .unwrap();
        let first = store.publish_download(&work(), 1).unwrap();
        // Synthetic publish leaves blank author metadata, which backup
        // validation rejects; give the fixture what a live save provides.
        store
            .conn
            .execute(
                "UPDATE work SET author='A. Reed', category='FICTION' WHERE id=?1",
                [work()],
            )
            .unwrap();
        store
            .record_explicit_export_permission(&work(), first)
            .unwrap();
        let export = store.export_local_metadata_backup().unwrap();
        assert_eq!(export.preview.downloaded_work_count, 1);
        assert_eq!(export.excluded_downloaded_works_by_validation, 0);
        assert!(export.backup_json.contains("first exportable copy"));

        begin(&mut store, 2, 2, 1);
        store
            .stage_part(&part(&path, 2, 0, "replacement copy text"))
            .unwrap();
        let replacement = store.publish_download(&work(), 2).unwrap();
        assert_ne!(replacement, first);

        // The replacement does not inherit the retired revision's grant: the row
        // is removed rather than left naming a revision that is gone.
        let grants: i64 = store
            .conn
            .query_row(
                "SELECT COUNT(*) FROM meta WHERE key = 'work_export_permission:' || ?1",
                [work()],
                |row| row.get(0),
            )
            .unwrap();
        assert_eq!(grants, 0);
        assert!(store
            .record_explicit_export_permission(&work(), first)
            .is_err());

        let export = store.export_local_metadata_backup().unwrap();
        assert_eq!(export.preview.downloaded_work_count, 0);
        assert_eq!(export.excluded_downloaded_works_by_permission, 1);
        assert_eq!(export.excluded_downloaded_works_by_validation, 0);
        assert!(!export.backup_json.contains("replacement copy text"));

        store
            .record_explicit_export_permission(&work(), replacement)
            .unwrap();
        let export = store.export_local_metadata_backup().unwrap();
        assert_eq!(export.preview.downloaded_work_count, 1);
        assert!(export.backup_json.contains("replacement copy text"));
    }
}

#[test]
fn partial_part_probe_child() {
    let Ok(path) = std::env::var("LITAPP_TEST_PARTIAL_DB") else {
        return;
    };
    let part_path = Path::new(&path)
        .parent()
        .unwrap()
        .join("staging/fixture-1-0.json");
    fs::write(
        &part_path,
        br#"{"title":"Fixture","paragraphs":["partial"],"#,
    )
    .unwrap();
    fs::write(
        Path::new(&path).with_extension("part-ready"),
        "writing-part",
    )
    .unwrap();
    loop {
        std::thread::park();
    }
}
