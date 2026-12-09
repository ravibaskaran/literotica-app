//! Synthetic download staging and atomic publication. No network or job policy.

use std::fs::{self, File};
use std::io::Read;
use std::path::{Component, Path};

use rusqlite::{params, OptionalExtension, TransactionBehavior};
use serde::Deserialize;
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
        let previous: Option<i64> = storage(
            tx.query_row(
                "SELECT generation FROM download_generation WHERE download_id=?1",
                [&spec.download_id],
                |row| row.get(0),
            )
            .optional(),
        )?;
        if let Some(previous) = previous {
            if spec.generation < previous {
                return Err(CoreError::StaleGeneration);
            }
            if spec.generation == previous {
                return if active(&tx, &spec.download_id, spec.generation)?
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
            "INSERT INTO download_generation VALUES (?1, ?2, ?3, ?4)
             ON CONFLICT(download_id) DO UPDATE SET generation=excluded.generation,
             source_revision=excluded.source_revision, part_count=excluded.part_count",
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
        active(&self.conn, id, generation).map(|_| ())
    }

    pub fn stage_part(&mut self, part: &StagedPart) -> Result<()> {
        self.check_download_generation(&part.download_id, part.generation)?;
        let bytes = read_part(Path::new(&self.path), part)?;
        decode_fixture_part(&bytes)?.require_work(&part.download_id)?;
        let tx = storage(
            self.conn
                .transaction_with_behavior(TransactionBehavior::Immediate),
        )?;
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
        let (source_revision, count) = active(&tx, id, generation)?;
        let current: Option<i64> = storage(
            tx.query_row(
                "SELECT ordinal FROM revision WHERE work_id=?1 AND is_current=1",
                [id],
                |row| row.get(0),
            )
            .optional(),
        )?;
        if current.is_some_and(|current| source_revision <= current) {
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
                storage(tx.execute("UPDATE revision SET is_current=0 WHERE work_id=?1", [id]))?;
                storage(tx.execute("DELETE FROM block_fts WHERE work_id=?1", [id]))?;
                storage(tx.execute(
                    "INSERT INTO revision(work_id,ordinal,created_at,is_current) VALUES (?1,?2,?3,1)",
                    params![id, source_revision, now_seconds()],
                ))?;
                revision_id = tx.last_insert_rowid();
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
        before_commit();
        storage(tx.commit())?;
        Ok(revision_id)
    }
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
    use std::time::{Duration, Instant, SystemTime, UNIX_EPOCH};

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

    fn db() -> (std::path::PathBuf, Store) {
        let nonce = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .unwrap()
            .as_nanos();
        let folder = std::env::temp_dir().join(format!("litapp-{}-{nonce}", std::process::id()));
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
}
