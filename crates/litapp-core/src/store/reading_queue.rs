//! Phase 5 P5-05.3: persistent local reading queue. Device-only; queue order
//! is independent of download jobs, device lists and backup payloads.

use rusqlite::{params, OptionalExtension, TransactionBehavior};
use serde::{Deserialize, Serialize};

use super::{now_seconds, Store};

pub(super) const MIGRATION_8: &str = r#"
CREATE TABLE reading_queue(
  work_id TEXT PRIMARY KEY,
  slug TEXT NOT NULL,
  title TEXT NOT NULL,
  author TEXT NOT NULL,
  category TEXT NOT NULL,
  content_type TEXT NOT NULL,
  position INTEGER NOT NULL,
  added_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE INDEX reading_queue_by_position ON reading_queue(position);
"#;

#[derive(Debug, Clone, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ReadingQueueInput {
    pub work_id: String,
    pub slug: String,
    pub title: String,
    pub author: String,
    pub category: String,
    pub content_type: String,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ReadingQueueRow {
    pub work_id: String,
    pub slug: String,
    pub title: String,
    pub author: String,
    pub category: String,
    pub content_type: String,
    pub position: i64,
    pub added_at: i64,
    pub updated_at: i64,
}

fn required_field(value: &str, field: &str) -> Result<String, String> {
    let trimmed = value.trim();
    if trimmed.is_empty() {
        return Err(format!("{field} is required for reading queue"));
    }
    Ok(trimmed.to_string())
}

fn queue_row_by_work_id(
    conn: &rusqlite::Connection,
    work_id: &str,
) -> Result<Option<ReadingQueueRow>, String> {
    conn.query_row(
        "SELECT work_id, slug, title, author, category, content_type, position, added_at, updated_at
         FROM reading_queue WHERE work_id = ?1",
        params![work_id],
        |row| {
            Ok(ReadingQueueRow {
                work_id: row.get(0)?,
                slug: row.get(1)?,
                title: row.get(2)?,
                author: row.get(3)?,
                category: row.get(4)?,
                content_type: row.get(5)?,
                position: row.get(6)?,
                added_at: row.get(7)?,
                updated_at: row.get(8)?,
            })
        },
    )
    .optional()
    .map_err(|e| format!("read reading queue row: {e}"))
}

impl Store {
    pub fn enqueue_reading_queue(
        &mut self,
        input: &ReadingQueueInput,
    ) -> Result<ReadingQueueRow, String> {
        let work_id = required_field(&input.work_id, "work id")?;
        let slug = required_field(&input.slug, "slug")?;
        let title = required_field(&input.title, "title")?;
        let content_type = required_field(&input.content_type, "content type")?;
        let author = input.author.trim().to_string();
        let category = input.category.trim().to_string();
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin reading queue enqueue: {e}"))?;
        if let Some(existing) = queue_row_by_work_id(&tx, &work_id)? {
            tx.commit()
                .map_err(|e| format!("commit reading queue enqueue: {e}"))?;
            return Ok(existing);
        }
        let next_position: i64 = tx
            .query_row(
                "SELECT COALESCE(MAX(position), 0) + 1 FROM reading_queue",
                [],
                |row| row.get(0),
            )
            .map_err(|e| format!("next reading queue position: {e}"))?;
        let now = now_seconds();
        tx.execute(
            "INSERT INTO reading_queue(
               work_id, slug, title, author, category, content_type, position, added_at, updated_at
             ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?8)",
            params![
                work_id,
                slug,
                title,
                author,
                category,
                content_type,
                next_position,
                now
            ],
        )
        .map_err(|e| format!("insert reading queue row: {e}"))?;
        let row = queue_row_by_work_id(&tx, &work_id)?
            .ok_or_else(|| "reading queue row was not stored".to_string())?;
        tx.commit()
            .map_err(|e| format!("commit reading queue enqueue: {e}"))?;
        Ok(row)
    }

    pub fn list_reading_queue(&self) -> Result<Vec<ReadingQueueRow>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT work_id, slug, title, author, category, content_type, position, added_at, updated_at
                 FROM reading_queue
                 ORDER BY position ASC, added_at ASC, work_id ASC",
            )
            .map_err(|e| format!("prepare reading queue: {e}"))?;
        let rows = stmt
            .query_map([], |row| {
                Ok(ReadingQueueRow {
                    work_id: row.get(0)?,
                    slug: row.get(1)?,
                    title: row.get(2)?,
                    author: row.get(3)?,
                    category: row.get(4)?,
                    content_type: row.get(5)?,
                    position: row.get(6)?,
                    added_at: row.get(7)?,
                    updated_at: row.get(8)?,
                })
            })
            .map_err(|e| format!("query reading queue: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read reading queue: {e}"))
    }

    pub fn remove_reading_queue(&mut self, work_id: &str) -> Result<bool, String> {
        let removed = self
            .conn
            .execute(
                "DELETE FROM reading_queue WHERE work_id = ?1",
                params![work_id.trim()],
            )
            .map_err(|e| format!("remove from reading queue: {e}"))?;
        Ok(removed > 0)
    }

    pub fn move_reading_queue(&mut self, work_id: &str, direction: i64) -> Result<bool, String> {
        if direction != -1 && direction != 1 {
            return Err("reading queue direction must be -1 or 1".into());
        }
        let work_id = work_id.trim();
        if work_id.is_empty() {
            return Err("work id is required for reading queue".into());
        }
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin reading queue move: {e}"))?;
        let rows: Vec<(String, i64)> = {
            let mut stmt = tx
                .prepare(
                    "SELECT work_id, position FROM reading_queue
                     ORDER BY position ASC, added_at ASC, work_id ASC",
                )
                .map_err(|e| format!("prepare reading queue move: {e}"))?;
            let mapped = stmt
                .query_map([], |row| Ok((row.get(0)?, row.get(1)?)))
                .map_err(|e| format!("query reading queue move: {e}"))?;
            mapped
                .collect::<Result<Vec<_>, _>>()
                .map_err(|e| format!("read reading queue move: {e}"))?
        };
        let Some(index) = rows.iter().position(|(id, _)| id == work_id) else {
            tx.commit()
                .map_err(|e| format!("commit reading queue move: {e}"))?;
            return Ok(false);
        };
        let target = index as i64 + direction;
        if target < 0 || target >= rows.len() as i64 {
            tx.commit()
                .map_err(|e| format!("commit reading queue move: {e}"))?;
            return Ok(false);
        }
        let target = target as usize;
        let (first_id, first_pos) = rows[index].clone();
        let (second_id, second_pos) = rows[target].clone();
        let now = now_seconds();
        if first_pos == second_pos {
            // Defensive normalization if an older/imported row shared a position.
            for (idx, (id, _)) in rows.iter().enumerate() {
                tx.execute(
                    "UPDATE reading_queue SET position = ?1, updated_at = ?2 WHERE work_id = ?3",
                    params![(idx + 1) as i64, now, id],
                )
                .map_err(|e| format!("normalize reading queue position: {e}"))?;
            }
            let new_first_pos = rows
                .iter()
                .position(|(id, _)| id == &first_id)
                .map(|idx| (idx + 1) as i64);
            let new_second_pos = rows
                .iter()
                .position(|(id, _)| id == &second_id)
                .map(|idx| (idx + 1) as i64);
            if let (Some(a), Some(b)) = (new_first_pos, new_second_pos) {
                tx.execute(
                    "UPDATE reading_queue SET position = ?1, updated_at = ?2 WHERE work_id = ?3",
                    params![b, now, first_id],
                )
                .map_err(|e| format!("swap reading queue position: {e}"))?;
                tx.execute(
                    "UPDATE reading_queue SET position = ?1, updated_at = ?2 WHERE work_id = ?3",
                    params![a, now, second_id],
                )
                .map_err(|e| format!("swap reading queue position: {e}"))?;
            }
        } else {
            tx.execute(
                "UPDATE reading_queue SET position = ?1, updated_at = ?2 WHERE work_id = ?3",
                params![second_pos, now, first_id],
            )
            .map_err(|e| format!("move reading queue row: {e}"))?;
            tx.execute(
                "UPDATE reading_queue SET position = ?1, updated_at = ?2 WHERE work_id = ?3",
                params![first_pos, now, second_id],
            )
            .map_err(|e| format!("move reading queue row: {e}"))?;
        }
        tx.commit()
            .map_err(|e| format!("commit reading queue move: {e}"))?;
        Ok(true)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::store::{DownloadJobInput, LiveWorkPayload, SeedChapter, SeedPayload};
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

    fn input(work_id: &str, title: &str) -> ReadingQueueInput {
        ReadingQueueInput {
            work_id: work_id.into(),
            slug: work_id.trim_start_matches("lit:").into(),
            title: title.into(),
            author: "A. Reed".into(),
            category: "FICTION".into(),
            content_type: "story".into(),
        }
    }

    fn queue_ids(store: &Store) -> Vec<String> {
        store
            .list_reading_queue()
            .unwrap()
            .into_iter()
            .map(|row| row.work_id)
            .collect()
    }

    #[test]
    fn enqueue_dedupes_by_work_id_and_orders_by_position() {
        let mut store = Store::open(&temp_path("queue-order")).unwrap();
        let a = store
            .enqueue_reading_queue(&input("lit:qa", "Queue A"))
            .unwrap();
        let b = store
            .enqueue_reading_queue(&input("lit:qb", "Queue B"))
            .unwrap();
        let c = store
            .enqueue_reading_queue(&input("lit:qc", "Queue C"))
            .unwrap();
        assert_eq!((a.position, b.position, c.position), (1, 2, 3));
        let duplicate = store
            .enqueue_reading_queue(&input("lit:qa", "Changed title"))
            .unwrap();
        assert_eq!(duplicate, a);
        assert_eq!(queue_ids(&store), vec!["lit:qa", "lit:qb", "lit:qc"]);
        assert_eq!(store.list_reading_queue().unwrap()[0].title, "Queue A");
    }

    #[test]
    fn move_swaps_adjacent_and_restart_keeps_order() {
        let path = temp_path("queue-move");
        let mut store = Store::open(&path).unwrap();
        for (id, title) in [
            ("lit:qa", "Queue A"),
            ("lit:qb", "Queue B"),
            ("lit:qc", "Queue C"),
        ] {
            store.enqueue_reading_queue(&input(id, title)).unwrap();
        }
        assert!(store.move_reading_queue("lit:qa", 1).unwrap());
        assert_eq!(queue_ids(&store), vec!["lit:qb", "lit:qa", "lit:qc"]);
        assert!(store.move_reading_queue("lit:qa", -1).unwrap());
        assert_eq!(queue_ids(&store), vec!["lit:qa", "lit:qb", "lit:qc"]);
        assert!(!store.move_reading_queue("lit:qa", -1).unwrap());
        assert!(!store.move_reading_queue("lit:qc", 1).unwrap());
        assert!(!store.move_reading_queue("lit:missing", 1).unwrap());
        assert!(store.move_reading_queue("lit:qa", 0).is_err());
        assert!(store.move_reading_queue("lit:qa", 2).is_err());
        drop(store);
        let reopened = Store::open(&path).unwrap();
        assert_eq!(queue_ids(&reopened), vec!["lit:qa", "lit:qb", "lit:qc"]);
    }

    #[test]
    fn remove_retains_order_and_missing_is_noop() {
        let mut store = Store::open(&temp_path("queue-remove")).unwrap();
        for (id, title) in [
            ("lit:qa", "Queue A"),
            ("lit:qb", "Queue B"),
            ("lit:qc", "Queue C"),
        ] {
            store.enqueue_reading_queue(&input(id, title)).unwrap();
        }
        assert!(store.remove_reading_queue("lit:qb").unwrap());
        assert!(!store.remove_reading_queue("lit:qb").unwrap());
        assert!(!store.remove_reading_queue("lit:missing").unwrap());
        assert_eq!(queue_ids(&store), vec!["lit:qa", "lit:qc"]);
        let readded = store
            .enqueue_reading_queue(&input("lit:qb", "Queue B again"))
            .unwrap();
        assert_eq!(readded.position, 4);
        assert_eq!(queue_ids(&store), vec!["lit:qa", "lit:qc", "lit:qb"]);
    }

    #[test]
    fn validation_rejects_blank_required_fields() {
        let mut store = Store::open(&temp_path("queue-validation")).unwrap();
        for bad in [
            input("", "title"),
            input("lit:x", "   "),
            ReadingQueueInput {
                slug: " ".into(),
                ..input("lit:x", "title")
            },
            ReadingQueueInput {
                content_type: "".into(),
                ..input("lit:x", "title")
            },
        ] {
            assert!(store.enqueue_reading_queue(&bad).is_err());
        }
        assert!(store.list_reading_queue().unwrap().is_empty());
    }

    #[test]
    fn queue_is_independent_of_downloads_and_local_lists() {
        let path = temp_path("queue-independent");
        let mut store = Store::open(&path).unwrap();
        let job = store
            .enqueue_download(&DownloadJobInput {
                work_id: "lit:qa".into(),
                slug: "qa".into(),
                title: "Queue A".into(),
                author: "A. Reed".into(),
                category: "FICTION".into(),
                content_type: "story".into(),
                allow_download: true,
            })
            .unwrap();
        store
            .start_download_job(&job.work_id, job.generation)
            .unwrap();
        store
            .set_download_job_progress("lit:qa", job.generation, 1, 1)
            .unwrap();
        store
            .upsert_live_work(&LiveWorkPayload {
                work_id: "lit:qa".into(),
                cover_key: "lit:qa".into(),
                title: "Queue A".into(),
                author: "A. Reed".into(),
                category: "FICTION".into(),
                content_type: "story".into(),
                source_id: "qa".into(),
                chapters: vec![SeedChapter {
                    title: "Part one".into(),
                    paragraphs: vec!["A saved copy paragraph.".into()],
                }],
                mark_downloaded: true,
                download_generation: Some(job.generation),
            })
            .unwrap();
        store
            .enqueue_reading_queue(&input("lit:qa", "Queue A"))
            .unwrap();
        store
            .enqueue_reading_queue(&input("lit:qb", "Queue B"))
            .unwrap();
        let seed: SeedPayload = serde_json::from_value(serde_json::json!({
            "version": "queue-independent",
            "works": [{
                "key": "work:local",
                "title": "Local",
                "author": "A. Reed",
                "category": "FICTION",
                "contentType": "story",
                "chapters": [{"title": "Part one", "paragraphs": ["Local text."]}]
            }]
        }))
        .unwrap();
        store.seed(&seed).unwrap();
        let list = store.create_list("Keep list").unwrap();
        store.add_to_list(list, "work:local").unwrap();

        assert!(store.has_downloaded_copy("lit:qa").unwrap());
        assert!(store.remove_download("lit:qa").unwrap());
        assert!(!store.has_downloaded_copy("lit:qa").unwrap());
        assert_eq!(queue_ids(&store), vec!["lit:qa", "lit:qb"]);
        assert_eq!(store.list_lists().unwrap().len(), 1);
        assert_eq!(store.list_items(list).unwrap().len(), 1);
        assert_eq!(store.list_items(list).unwrap()[0].id, "work:local");
        drop(store);
        let reopened = Store::open(&path).unwrap();
        assert_eq!(queue_ids(&reopened), vec!["lit:qa", "lit:qb"]);
    }

    #[test]
    fn pre_v8_data_survives_upgrade_to_current_schema() {
        let path = temp_path("queue-upgrade");
        {
            let mut store = Store::open(&path).unwrap();
            assert_eq!(crate::store::SCHEMA_VERSION, 10);
            store.save_search("Keep search", "{\"version\":1}").unwrap();
            store.set_search_pref("default_search_preset", "7").unwrap();
            store
                .set_reading_status_at("lit:qa", "completed", "explicit", 42)
                .unwrap();
            store
                .enqueue_reading_queue(&input("lit:qa", "Queue A"))
                .unwrap();
        }
        let conn = rusqlite::Connection::open(&path).unwrap();
        conn.execute_batch(
            "DROP TABLE reading_queue;
             DROP TABLE reading_jump;
             DROP TABLE highlight;
             DROP TABLE reading_session;
             DELETE FROM schema_migrations WHERE version IN (8,9,10);",
        )
        .unwrap();
        drop(conn);
        let mut upgraded = Store::open(&path).unwrap();
        assert_eq!(
            upgraded.schema_version().unwrap(),
            crate::store::SCHEMA_VERSION
        );
        assert_eq!(upgraded.list_saved_searches().unwrap().len(), 1);
        assert_eq!(
            upgraded.get_search_pref("default_search_preset").unwrap(),
            Some("7".to_string())
        );
        assert_eq!(
            upgraded
                .get_reading_state("lit:qa")
                .unwrap()
                .unwrap()
                .status
                .as_deref(),
            Some("completed")
        );
        assert!(upgraded.list_reading_queue().unwrap().is_empty());
        upgraded
            .enqueue_reading_queue(&input("lit:qa", "Queue A"))
            .unwrap();
        let conn = rusqlite::Connection::open(&path).unwrap();
        let table_count: i64 = conn
            .query_row(
                "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='reading_queue'",
                [],
                |row| row.get(0),
            )
            .unwrap();
        assert_eq!(table_count, 1);
    }

    #[test]
    fn backup_restore_keeps_reading_queue_valid() {
        let mut store = Store::open(&temp_path("queue-restore")).unwrap();
        let seed: SeedPayload = serde_json::from_value(serde_json::json!({
            "version": "queue-restore",
            "works": [{
                "key": "work:restore",
                "title": "Restore",
                "author": "A. Reed",
                "category": "FICTION",
                "contentType": "story",
                "chapters": [{"title": "Part one", "paragraphs": ["Restore text."]}]
            }]
        }))
        .unwrap();
        store.seed(&seed).unwrap();
        store.touch_history("work:restore").unwrap();
        store
            .enqueue_reading_queue(&input("lit:qa", "Queue A"))
            .unwrap();
        store
            .enqueue_reading_queue(&input("lit:qb", "Queue B"))
            .unwrap();
        let export = store.export_local_metadata_backup().unwrap();
        assert!(!export.backup_json.contains("reading_queue"));
        let summary = store
            .restore_local_metadata_backup(export.backup_json.as_bytes())
            .unwrap();
        assert_eq!(summary.restored_history_count, 1);
        assert_eq!(queue_ids(&store), vec!["lit:qa", "lit:qb"]);
    }
}
