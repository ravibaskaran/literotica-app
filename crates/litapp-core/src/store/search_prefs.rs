//! Phase 5 P5-02: saved search presets, device search preferences and
//! per-work reading status. Device-only; never written to the site.

use rusqlite::{params, OptionalExtension, TransactionBehavior};
use serde::Serialize;

use super::{now_seconds, Store};

pub(super) const MIGRATION_7: &str = r#"
CREATE TABLE saved_search(
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  name TEXT NOT NULL UNIQUE COLLATE NOCASE,
  payload TEXT NOT NULL,
  created_at INTEGER NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE TABLE search_pref(
  key TEXT PRIMARY KEY,
  value TEXT NOT NULL
);
CREATE TABLE work_reading_status(
  work_id TEXT PRIMARY KEY,
  status TEXT NOT NULL,
  source TEXT NOT NULL,
  updated_at INTEGER NOT NULL
);
"#;

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct SavedSearchRow {
    pub id: i64,
    pub name: String,
    pub payload: String,
    pub created_at: i64,
    pub updated_at: i64,
}

#[derive(Debug, Clone, Serialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct ReadingStateRow {
    pub work_id: String,
    pub status: Option<String>,
    pub source: Option<String>,
    pub mark_updated_at: Option<i64>,
    pub position_updated_at: Option<i64>,
    pub position_ordinal: Option<i64>,
    pub position_block_count: Option<i64>,
}

const MAX_SEARCH_NAME_CHARS: usize = 80;
const MAX_SAVED_SEARCH_BYTES: usize = 16 * 1024;
const MAX_SEARCH_PREF_KEY_BYTES: usize = 128;
const MAX_SEARCH_PREF_VALUE_BYTES: usize = 16 * 1024;

fn validate_search_name(name: &str) -> Result<&str, String> {
    let trimmed = name.trim();
    if trimmed.is_empty() || trimmed.chars().count() > MAX_SEARCH_NAME_CHARS {
        return Err("search name must be between 1 and 80 characters".into());
    }
    Ok(trimmed)
}

fn validate_search_payload(payload: &str) -> Result<(), String> {
    if payload.trim().is_empty() {
        return Err("search payload is empty".into());
    }
    if payload.len() > MAX_SAVED_SEARCH_BYTES {
        return Err("search payload exceeds maximum size".into());
    }
    match serde_json::from_str::<serde_json::Value>(payload) {
        Ok(serde_json::Value::Object(_)) => Ok(()),
        _ => Err("search payload must be a JSON object".into()),
    }
}

fn validate_search_pref_key(key: &str) -> Result<(), String> {
    if key.trim().is_empty() {
        return Err("search preference key is empty".into());
    }
    if key.len() > MAX_SEARCH_PREF_KEY_BYTES {
        return Err("search preference key is too long".into());
    }
    Ok(())
}

fn saved_search_by_id(conn: &rusqlite::Connection, id: i64) -> Result<SavedSearchRow, String> {
    conn.query_row(
        "SELECT id, name, payload, created_at, updated_at FROM saved_search WHERE id = ?1",
        params![id],
        |row| {
            Ok(SavedSearchRow {
                id: row.get(0)?,
                name: row.get(1)?,
                payload: row.get(2)?,
                created_at: row.get(3)?,
                updated_at: row.get(4)?,
            })
        },
    )
    .map_err(|e| format!("read saved search: {e}"))
}

fn reading_state_query(
    conn: &rusqlite::Connection,
    work_id: Option<&str>,
) -> Result<Vec<ReadingStateRow>, String> {
    let mut stmt = conn
        .prepare(
            "SELECT ids.work_id, m.status, m.source, m.updated_at, p.updated_at, p.ordinal,
                    CASE WHEN p.work_id IS NULL THEN NULL
                         ELSE (SELECT COUNT(*) FROM block b WHERE b.revision_id = p.revision_id)
                    END
             FROM (
               SELECT work_id FROM work_reading_status
               UNION
               SELECT work_id FROM reading_position
             ) ids
             LEFT JOIN work_reading_status m ON m.work_id = ids.work_id
             LEFT JOIN reading_position p ON p.work_id = ids.work_id
             WHERE (?1 IS NULL OR ids.work_id = ?1)
             ORDER BY ids.work_id ASC",
        )
        .map_err(|e| format!("prepare reading states: {e}"))?;
    let rows = stmt
        .query_map(params![work_id], |row| {
            Ok(ReadingStateRow {
                work_id: row.get(0)?,
                status: row.get(1)?,
                source: row.get(2)?,
                mark_updated_at: row.get(3)?,
                position_updated_at: row.get(4)?,
                position_ordinal: row.get(5)?,
                position_block_count: row.get(6)?,
            })
        })
        .map_err(|e| format!("query reading states: {e}"))?;
    rows.collect::<Result<Vec<_>, _>>()
        .map_err(|e| format!("read reading states: {e}"))
}

impl Store {
    pub fn save_search(&mut self, name: &str, payload: &str) -> Result<SavedSearchRow, String> {
        let name = validate_search_name(name)?;
        validate_search_payload(payload)?;
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin search save: {e}"))?;
        let now = now_seconds();
        let existing: Option<i64> = tx
            .query_row(
                "SELECT id FROM saved_search WHERE name = ?1 COLLATE NOCASE",
                params![name],
                |row| row.get(0),
            )
            .optional()
            .map_err(|e| format!("check saved search: {e}"))?;
        let id = match existing {
            Some(id) => {
                tx.execute(
                    "UPDATE saved_search SET payload = ?1, updated_at = ?2 WHERE id = ?3",
                    params![payload, now, id],
                )
                .map_err(|e| format!("update saved search: {e}"))?;
                id
            }
            None => {
                tx.execute(
                    "INSERT INTO saved_search(name, payload, created_at, updated_at)
                     VALUES (?1, ?2, ?3, ?3)",
                    params![name, payload, now],
                )
                .map_err(|e| format!("insert saved search: {e}"))?;
                tx.last_insert_rowid()
            }
        };
        let row = saved_search_by_id(&tx, id)?;
        tx.commit()
            .map_err(|e| format!("commit saved search: {e}"))?;
        Ok(row)
    }

    pub fn list_saved_searches(&self) -> Result<Vec<SavedSearchRow>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT id, name, payload, created_at, updated_at FROM saved_search
                 ORDER BY updated_at DESC, name COLLATE NOCASE ASC, id DESC",
            )
            .map_err(|e| format!("prepare saved searches: {e}"))?;
        let rows = stmt
            .query_map([], |row| {
                Ok(SavedSearchRow {
                    id: row.get(0)?,
                    name: row.get(1)?,
                    payload: row.get(2)?,
                    created_at: row.get(3)?,
                    updated_at: row.get(4)?,
                })
            })
            .map_err(|e| format!("query saved searches: {e}"))?;
        rows.collect::<Result<Vec<_>, _>>()
            .map_err(|e| format!("read saved searches: {e}"))
    }

    pub fn rename_saved_search(
        &mut self,
        id: i64,
        new_name: &str,
    ) -> Result<SavedSearchRow, String> {
        let new_name = validate_search_name(new_name)?;
        let tx = self
            .conn
            .transaction_with_behavior(TransactionBehavior::Immediate)
            .map_err(|e| format!("begin saved search rename: {e}"))?;
        let exists: Option<i64> = tx
            .query_row(
                "SELECT id FROM saved_search WHERE id = ?1",
                params![id],
                |row| row.get(0),
            )
            .optional()
            .map_err(|e| format!("check saved search: {e}"))?;
        if exists.is_none() {
            return Err("saved search not found".into());
        }
        let duplicate: Option<i64> = tx
            .query_row(
                "SELECT id FROM saved_search WHERE name = ?1 COLLATE NOCASE AND id <> ?2",
                params![new_name, id],
                |row| row.get(0),
            )
            .optional()
            .map_err(|e| format!("check duplicate saved search: {e}"))?;
        if duplicate.is_some() {
            return Err("a saved search with that name already exists".into());
        }
        tx.execute(
            "UPDATE saved_search SET name = ?1, updated_at = ?2 WHERE id = ?3",
            params![new_name, now_seconds(), id],
        )
        .map_err(|e| format!("rename saved search: {e}"))?;
        let row = saved_search_by_id(&tx, id)?;
        tx.commit()
            .map_err(|e| format!("commit saved search rename: {e}"))?;
        Ok(row)
    }

    pub fn delete_saved_search(&mut self, id: i64) -> Result<bool, String> {
        let deleted = self
            .conn
            .execute("DELETE FROM saved_search WHERE id = ?1", params![id])
            .map_err(|e| format!("delete saved search: {e}"))?;
        Ok(deleted > 0)
    }

    pub fn get_search_pref(&self, key: &str) -> Result<Option<String>, String> {
        validate_search_pref_key(key)?;
        self.conn
            .query_row(
                "SELECT value FROM search_pref WHERE key = ?1",
                params![key],
                |row| row.get(0),
            )
            .optional()
            .map_err(|e| format!("read search pref: {e}"))
    }

    pub fn set_search_pref(&mut self, key: &str, value: &str) -> Result<(), String> {
        validate_search_pref_key(key)?;
        let trimmed = value.trim();
        if trimmed.is_empty() {
            return self.clear_search_pref(key);
        }
        if trimmed.len() > MAX_SEARCH_PREF_VALUE_BYTES {
            return Err("search preference value is too long".into());
        }
        self.conn
            .execute(
                "INSERT INTO search_pref(key, value) VALUES (?1, ?2)
                 ON CONFLICT(key) DO UPDATE SET value = excluded.value",
                params![key, trimmed],
            )
            .map_err(|e| format!("write search pref: {e}"))?;
        Ok(())
    }

    pub fn clear_search_pref(&mut self, key: &str) -> Result<(), String> {
        validate_search_pref_key(key)?;
        self.conn
            .execute("DELETE FROM search_pref WHERE key = ?1", params![key])
            .map_err(|e| format!("clear search pref: {e}"))?;
        Ok(())
    }

    pub fn set_reading_status(
        &mut self,
        work_id: &str,
        status: &str,
        source: &str,
    ) -> Result<(), String> {
        self.set_reading_status_at(work_id, status, source, now_seconds())
    }

    pub fn set_reading_status_at(
        &mut self,
        work_id: &str,
        status: &str,
        source: &str,
        updated_at: i64,
    ) -> Result<(), String> {
        if work_id.trim().is_empty() {
            return Err("work id is required for reading status".into());
        }
        if !matches!(status, "completed" | "unread") {
            return Err("reading status must be completed or unread".into());
        }
        if !matches!(source, "explicit" | "auto_end") {
            return Err("reading status source must be explicit or auto_end".into());
        }
        self.conn
            .execute(
                "INSERT INTO work_reading_status(work_id, status, source, updated_at)
                 VALUES (?1, ?2, ?3, ?4)
                 ON CONFLICT(work_id) DO UPDATE SET
                   status = excluded.status,
                   source = excluded.source,
                   updated_at = excluded.updated_at",
                params![work_id, status, source, updated_at],
            )
            .map_err(|e| format!("write reading status: {e}"))?;
        Ok(())
    }

    pub fn list_reading_states(&self) -> Result<Vec<ReadingStateRow>, String> {
        reading_state_query(&self.conn, None)
    }

    pub fn get_reading_state(&self, work_id: &str) -> Result<Option<ReadingStateRow>, String> {
        Ok(reading_state_query(&self.conn, Some(work_id))?
            .into_iter()
            .next())
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::anchor::{text_hash, Anchor};
    use crate::store::SeedPayload;
    use std::time::{SystemTime, UNIX_EPOCH};

    fn temp_store() -> Store {
        let nonce = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .unwrap()
            .as_nanos();
        let path = std::env::temp_dir().join(format!(
            "litapp-search-prefs-{}-{nonce}.db",
            std::process::id()
        ));
        Store::open(path.to_str().unwrap()).unwrap()
    }

    fn seed_work(store: &mut Store, key: &str, text: &str) {
        let payload: SeedPayload = serde_json::from_value(serde_json::json!({
            "version": format!("fixture-{key}"),
            "works": [{
                "key": key,
                "title": "Fixture",
                "author": "A. Reed",
                "category": "FICTION",
                "contentType": "story",
                "chapters": [{"title": "Part one", "paragraphs": [text]}]
            }]
        }))
        .unwrap();
        store.seed(&payload).unwrap();
    }

    #[test]
    fn migration_7_creates_tables_and_preserves_existing_data() {
        let mut store = temp_store();
        seed_work(
            &mut store,
            "work:m7",
            "A legacy row survives migration seven.",
        );
        assert_eq!(
            store.schema_version().unwrap(),
            super::super::SCHEMA_VERSION
        );
        assert_eq!(super::super::SCHEMA_VERSION, 10);
        assert!(store.list_saved_searches().unwrap().is_empty());
        assert_eq!(
            store.get_search_pref("default_search_preset").unwrap(),
            None
        );
        assert!(store.list_reading_states().unwrap().is_empty());
        assert_eq!(store.list_works("all").unwrap().len(), 1);
    }

    #[test]
    fn saved_search_crud_duplicate_and_upsert_preserve_identity() {
        let mut store = temp_store();
        let first = store
            .save_search("  Quiet night  ", "{\"version\":1}")
            .unwrap();
        assert_eq!(first.name, "Quiet night");
        assert_eq!(first.payload, "{\"version\":1}");
        let again = store
            .save_search("quiet NIGHT", "{\"version\":1,\"query\":\"x\"}")
            .unwrap();
        assert_eq!(again.id, first.id);
        assert_eq!(again.name, first.name);
        assert_eq!(again.created_at, first.created_at);
        assert_eq!(again.payload, "{\"version\":1,\"query\":\"x\"}");
        assert_eq!(store.list_saved_searches().unwrap().len(), 1);

        let second = store
            .save_search("Daylight", "{\"version\":1,\"query\":\"day\"}")
            .unwrap();
        assert!(second.id > first.id);
        let renamed = store.rename_saved_search(second.id, "  Morning  ").unwrap();
        assert_eq!(renamed.name, "Morning");
        assert!(store.rename_saved_search(second.id, "quiet night").is_err());
        assert!(store.rename_saved_search(999_999, "Anything").is_err());
        assert!(store.rename_saved_search(second.id, "   ").is_err());
        assert!(store.save_search("   ", "{}").is_err());
        assert!(store.save_search(&"x".repeat(81), "{}").is_err());
        assert!(store.delete_saved_search(second.id).unwrap());
        assert!(!store.delete_saved_search(second.id).unwrap());
        assert_eq!(store.list_saved_searches().unwrap().len(), 1);
    }

    #[test]
    fn search_pref_round_trip_and_blank_clears() {
        let mut store = temp_store();
        assert_eq!(
            store.get_search_pref("default_search_preset").unwrap(),
            None
        );
        store
            .set_search_pref("default_search_preset", " 42 ")
            .unwrap();
        assert_eq!(
            store.get_search_pref("default_search_preset").unwrap(),
            Some("42".to_string())
        );
        store
            .set_search_pref("default_search_preset", "   ")
            .unwrap();
        assert_eq!(
            store.get_search_pref("default_search_preset").unwrap(),
            None
        );
        store.set_search_pref("k", "v").unwrap();
        store.clear_search_pref("k").unwrap();
        assert_eq!(store.get_search_pref("k").unwrap(), None);
        assert!(store.set_search_pref("   ", "v").is_err());
    }

    #[test]
    fn reading_states_combine_marks_and_positions() {
        let mut store = temp_store();
        seed_work(&mut store, "work:a", "First paragraph for status.");
        seed_work(&mut store, "work:b", "Second paragraph for status.");
        let manifest = store.open_reader("work:a").unwrap().unwrap();
        let text = "First paragraph for status.";
        store
            .save_position(
                "work:a",
                &Anchor {
                    revision_id: manifest.revision_id,
                    ordinal: 0,
                    text_hash: text_hash(text),
                    utf16_offset: 5,
                    lead: text.chars().take(48).collect(),
                },
            )
            .unwrap();

        let states = store.list_reading_states().unwrap();
        assert_eq!(states.len(), 1);
        assert_eq!(states[0].work_id, "work:a");
        assert_eq!(states[0].status, None);
        assert!(states[0].position_updated_at.is_some());
        assert_eq!(states[0].position_ordinal, Some(0));
        assert_eq!(states[0].position_block_count, Some(1));

        store
            .set_reading_status_at("work:b", "completed", "auto_end", 500)
            .unwrap();
        let b = store.get_reading_state("work:b").unwrap().unwrap();
        assert_eq!(b.status.as_deref(), Some("completed"));
        assert_eq!(b.source.as_deref(), Some("auto_end"));
        assert_eq!(b.mark_updated_at, Some(500));
        assert_eq!(b.position_updated_at, None);
        assert_eq!(b.position_ordinal, None);
        assert_eq!(b.position_block_count, None);

        store
            .set_reading_status_at("work:a", "unread", "explicit", 900)
            .unwrap();
        let a = store.get_reading_state("work:a").unwrap().unwrap();
        assert_eq!(a.status.as_deref(), Some("unread"));
        assert_eq!(a.mark_updated_at, Some(900));
        assert!(a.position_updated_at.is_some());
        assert_eq!(store.list_reading_states().unwrap().len(), 2);
        assert!(store.get_reading_state("work:missing").unwrap().is_none());
    }

    #[test]
    fn reading_marks_preserve_position_bookmarks_lists_and_history_across_restart() {
        let nonce = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .unwrap()
            .as_nanos();
        let path = std::env::temp_dir().join(format!(
            "litapp-reading-marks-{}-{nonce}.db",
            std::process::id()
        ));
        let db = path.to_str().unwrap().to_string();
        let text = "A marked story keeps its place and notes.";
        let anchor = {
            let mut store = Store::open(&db).unwrap();
            seed_work(&mut store, "work:marks", text);
            let manifest = store.open_reader("work:marks").unwrap().unwrap();
            let anchor = Anchor {
                revision_id: manifest.revision_id,
                ordinal: 0,
                text_hash: text_hash(text),
                utf16_offset: 7,
                lead: text.chars().take(48).collect(),
            };
            store.save_position("work:marks", &anchor).unwrap();
            store
                .add_bookmark("work:marks", &anchor, Some("keep this note"))
                .unwrap();
            store.touch_history("work:marks").unwrap();
            let list = store.create_list("Keep list").unwrap();
            store.add_to_list(list, "work:marks").unwrap();
            anchor
        };

        let mut store = Store::open(&db).unwrap();
        store
            .set_reading_status_at("work:marks", "completed", "auto_end", 500)
            .unwrap();
        let completed = store.get_reading_state("work:marks").unwrap().unwrap();
        assert_eq!(completed.status.as_deref(), Some("completed"));
        assert_eq!(completed.source.as_deref(), Some("auto_end"));
        assert_eq!(completed.position_ordinal, Some(0));

        let position_updated = completed.position_updated_at.unwrap_or(1);
        store
            .set_reading_status_at("work:marks", "unread", "explicit", position_updated + 1)
            .unwrap();
        drop(store);

        let reopened = Store::open(&db).unwrap();
        assert_eq!(
            reopened.get_position("work:marks").unwrap(),
            Some(anchor.clone())
        );
        let bookmarks = reopened.list_bookmarks("work:marks").unwrap();
        assert_eq!(bookmarks.len(), 1);
        assert_eq!(bookmarks[0].note.as_deref(), Some("keep this note"));
        assert_eq!(reopened.list_works("history").unwrap().len(), 1);
        let list = &reopened.list_lists().unwrap()[0];
        assert_eq!(list.name, "Keep list");
        assert_eq!(
            reopened.list_items(list.id).unwrap()[0].id,
            "work:marks".to_string()
        );
        let state = reopened.get_reading_state("work:marks").unwrap().unwrap();
        assert_eq!(state.status.as_deref(), Some("unread"));
        assert_eq!(state.source.as_deref(), Some("explicit"));
        assert_eq!(state.position_ordinal, Some(0));
        assert_eq!(reopened.list_reading_states().unwrap().len(), 1);
        assert!(reopened.get_reading_state("work:absent").unwrap().is_none());
    }

    #[test]
    fn saved_search_and_preference_bounds_are_enforced() {
        let mut store = temp_store();
        assert!(store.save_search("Malformed", "not json").is_err());
        assert!(store.save_search("Array", "[]").is_err());
        let huge_payload = format!("{{\"version\":1,\"pad\":\"{}\"}}", "x".repeat(16 * 1024));
        assert!(store.save_search("Huge", &huge_payload).is_err());
        assert!(store.list_saved_searches().unwrap().is_empty());

        assert!(store.set_search_pref(&"k".repeat(129), "v").is_err());
        assert!(store
            .set_search_pref("k", &"v".repeat(16 * 1024 + 1))
            .is_err());
        assert!(store.get_search_pref("k").unwrap().is_none());
        assert!(store.get_search_pref(&"k".repeat(129)).is_err());
        store.set_search_pref(&"k".repeat(128), "v").unwrap();
        assert_eq!(
            store.get_search_pref(&"k".repeat(128)).unwrap(),
            Some("v".to_string())
        );
    }

    #[test]
    fn reading_status_validation_rejects_unknown_values() {
        let mut store = temp_store();
        assert!(store
            .set_reading_status_at("", "completed", "explicit", 1)
            .is_err());
        assert!(store
            .set_reading_status_at("work:x", "finished", "explicit", 1)
            .is_err());
        assert!(store
            .set_reading_status_at("work:x", "completed", "guess", 1)
            .is_err());
        store
            .set_reading_status_at("work:x", "unread", "explicit", 1)
            .unwrap();
        assert_eq!(
            store
                .get_reading_state("work:x")
                .unwrap()
                .unwrap()
                .status
                .as_deref(),
            Some("unread")
        );
    }
}
