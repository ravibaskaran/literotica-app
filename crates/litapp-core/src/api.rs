//! JSON request dispatcher.
//!
//! One entry point keeps the FFI surface tiny: the Kotlin side sends a JSON
//! request and receives a JSON reply. Every method that touches storage
//! carries the database path, so the caller stays in control of where data
//! lives and nothing else crosses the boundary.
//!
//! shortcut: stringly-typed dispatch, fine for a dozen methods; if the surface
//! grows past about twenty, replace it with typed bindings.

use serde_json::{json, Value};

use crate::anchor::Anchor;
use crate::backup::MAX_BACKUP_BYTES;
use crate::cover::{cover_key_for, cover_params};
use crate::store::{
    BeginPartialLiveWorkPayload, DownloadJobInput, DownloadSpec, HighlightInput, LiveWorkPayload,
    ReadingJumpInput, ReadingQueueInput, ReadingSessionInput, SeedPayload, StagedPart, Store,
};
use crate::transport::{CoreError, ResponseRecord, RESPONSE_BYTE_LIMIT};

pub fn dispatch(request: &str) -> String {
    match handle(request) {
        Ok(value) => value,
        Err(message) => error_reply(&message),
    }
}

pub fn error_reply(message: &str) -> String {
    json!({ "error": message }).to_string()
}

fn handle(request: &str) -> Result<String, String> {
    let req: Value = serde_json::from_str(request).map_err(|e| format!("bad request: {e}"))?;
    let method = req
        .get("method")
        .and_then(Value::as_str)
        .ok_or_else(|| "missing method".to_string())?;

    match method {
        "response_byte_limit" => return Ok(json!({ "byteLimit": RESPONSE_BYTE_LIMIT }).to_string()),
        "parse_fixture_response" => {
            let record: ResponseRecord = match serde_json::from_value(req["response"].clone()) {
                Ok(record) => record,
                Err(_) => {
                    return Ok(json!({ "coreError": CoreError::UnsupportedMarkup }).to_string())
                }
            };
            return Ok(match record.fixture_part() {
                Ok(part) => json!({ "part": part, "generation": record.generation,
                    "identity": cover_key_for(&record.final_url) }),
                Err(error) => json!({ "coreError": error }),
            }
            .to_string());
        }
        "parse_work_fixture" => {
            let record: ResponseRecord = match serde_json::from_value(req["response"].clone()) {
                Ok(record) => record,
                Err(_) => {
                    return Ok(json!({ "coreError": CoreError::UnsupportedMarkup }).to_string())
                }
            };
            return Ok(match crate::work::parse_work_fixture(&record) {
                Ok(work) => json!({ "work": work, "generation": record.generation }),
                Err(error) => json!({ "coreError": error }),
            }
            .to_string());
        }
        "cover_params" => {
            let key = text(&req, "coverKey")?;
            return Ok(json!(cover_params(&key)).to_string());
        }
        "cover_key_for" => {
            let identity = text(&req, "sourceIdentity")?;
            return Ok(json!({ "coverKey": cover_key_for(&identity) }).to_string());
        }
        _ => {}
    }

    let db_path = text(&req, "dbPath")?;
    let mut store = Store::open(&db_path)?;

    let reply = match method {
        "begin_download" => {
            let spec: DownloadSpec =
                serde_json::from_value(req["download"].clone()).map_err(|_| "bad download")?;
            download_result(store.begin_download(&spec), |_| json!({ "ok": true }))
        }
        "parse_download_response" => {
            let id = text(&req, "downloadId")?;
            let record: ResponseRecord =
                serde_json::from_value(req["response"].clone()).map_err(|_| "bad response")?;
            let generation = i64::try_from(record.generation).map_err(|_| "bad generation")?;
            download_result(
                store
                    .check_download_generation(&id, generation)
                    .and_then(|_| record.fixture_part()?.require_work(&id)),
                |part| json!({ "part": part, "generation": record.generation, "identity": id }),
            )
        }
        "stage_part" => {
            let part: StagedPart =
                serde_json::from_value(req["part"].clone()).map_err(|_| "bad part")?;
            download_result(store.stage_part(&part), |_| json!({ "ok": true }))
        }
        "publish_download" => download_result(
            store.publish_download(&text(&req, "downloadId")?, number(&req, "generation")?),
            |revision_id| json!({ "revisionId": revision_id }),
        ),
        "get_download_job" => download_result(
            store.download_job(&text(&req, "downloadId")?),
            |job| json!({ "job": job }),
        ),
        "download_status" => download_result(
            store.has_downloaded_copy(&text(&req, "downloadId")?),
            |downloaded| json!({ "downloaded": downloaded }),
        ),
        "pause_download" => download_result(
            store.pause_download(&text(&req, "downloadId")?, number(&req, "generation")?),
            |_| json!({ "ok": true }),
        ),
        "resume_download" => download_result(
            store.resume_download(&text(&req, "downloadId")?, number(&req, "generation")?),
            |_| json!({ "ok": true }),
        ),
        "cancel_download" => download_result(
            store.cancel_download(&text(&req, "downloadId")?, number(&req, "generation")?),
            |_| json!({ "ok": true }),
        ),
        "remove_download" => download_result(
            store.remove_download(&text(&req, "downloadId")?),
            |removed| json!({ "removed": removed }),
        ),
        "fail_download" => download_result(
            store.fail_download(
                &text(&req, "downloadId")?,
                number(&req, "generation")?,
                serde_json::from_value(req.get("lastError").cloned().ok_or("missing lastError")?)
                    .map_err(|_| "bad lastError")?,
            ),
            |_| json!({ "ok": true }),
        ),
        "enqueue_download" => {
            let input: DownloadJobInput =
                serde_json::from_value(req.get("input").cloned().ok_or("missing input")?)
                    .map_err(|_| "bad download input")?;
            json!({ "job": store.enqueue_download(&input)? })
        }
        "list_download_jobs" => json!({ "jobs": store.list_download_jobs()? }),
        "get_download_job_row" => json!({
            "job": store.get_download_job(&text(&req, "workId")?)?
        }),
        "start_download" => {
            store.start_download_job(&text(&req, "workId")?, number(&req, "generation")?)?;
            json!({ "ok": true })
        }
        "set_download_progress" => {
            store.set_download_job_progress(
                &text(&req, "workId")?,
                number(&req, "generation")?,
                number(&req, "pagesDone")?,
                number(&req, "pagesTotal")?,
            )?;
            json!({ "ok": true })
        }
        "pause_download_job" => {
            store.pause_download_job(&text(&req, "workId")?, number(&req, "generation")?)?;
            json!({ "ok": true })
        }
        "wait_download_job" => {
            store.wait_download_job(
                &text(&req, "workId")?,
                number(&req, "generation")?,
                &text(&req, "reason")?,
            )?;
            json!({ "ok": true })
        }
        "fail_download_job" => {
            store.fail_download_job(
                &text(&req, "workId")?,
                number(&req, "generation")?,
                &text(&req, "message")?,
            )?;
            json!({ "ok": true })
        }
        "resume_download_job" => json!({
            "job": store.resume_download_job(&text(&req, "workId")?)?
        }),
        "cancel_download_job" => {
            store.cancel_download_job(&text(&req, "workId")?)?;
            json!({ "ok": true })
        }
        "recover_interrupted_download_jobs" => {
            json!({ "jobs": store.recover_interrupted_download_jobs()? })
        }
        "schema_version" => json!({ "schemaVersion": store.schema_version()? }),
        "seed" => {
            let payload: SeedPayload =
                serde_json::from_value(req.get("payload").cloned().ok_or("missing payload")?)
                    .map_err(|e| format!("bad seed payload: {e}"))?;
            json!(store.seed(&payload)?)
        }
        "upsert_live_work" => {
            let payload: LiveWorkPayload =
                serde_json::from_value(req.get("payload").cloned().ok_or("missing payload")?)
                    .map_err(|e| format!("bad live work payload: {e}"))?;
            json!({ "work": store.upsert_live_work(&payload)? })
        }
        "begin_partial_live_work" => {
            let payload: BeginPartialLiveWorkPayload =
                serde_json::from_value(req.get("payload").cloned().ok_or("missing payload")?)
                    .map_err(|e| format!("bad partial live work payload: {e}"))?;
            json!(store.begin_partial_live_work(&payload)?)
        }
        "append_live_page" => json!(store.append_live_page(
            &text(&req, "workId")?,
            number(&req, "revisionId")?,
            number(&req, "pageNumber")?,
            &paragraphs(&req)?,
        )?),
        "evict_partial_sessions" => json!({
            "removed": store.evict_stale_partial_revisions(number(&req, "cutoffCreatedAt")?)?
        }),
        "list_works" => {
            let collection = req
                .get("collection")
                .and_then(Value::as_str)
                .unwrap_or("all");
            json!({ "works": store.list_works(collection)? })
        }
        "open_work" => {
            let work_id = text(&req, "workId")?;
            json!({ "work": store.open_work(&work_id)? })
        }
        "open_reader" => {
            let work_id = text(&req, "workId")?;
            json!({ "manifest": store.open_reader(&work_id)? })
        }
        "read_blocks" => json!({ "blocks": store.read_blocks(
            number(&req, "revisionId")?,
            number(&req, "from")?,
            number(&req, "limit")?,
            number(&req, "byteBudget")?,
        )? }),
        "locate" => {
            let work_id = text(&req, "workId")?;
            let anchor = anchor(&req)?;
            json!(store.locate(&work_id, &anchor)?)
        }
        "anchor_for_block" => json!({ "anchor": store.anchor_for_block(
            number(&req, "revisionId")?,
            number(&req, "ordinal")?,
            number(&req, "utf16Offset")?,
        )? }),
        "save_position" => {
            let work_id = text(&req, "workId")?;
            let anchor = anchor(&req)?;
            store.save_position(&work_id, &anchor)?;
            json!({ "ok": true })
        }
        "get_position" => {
            let work_id = text(&req, "workId")?;
            json!({ "anchor": store.get_position(&work_id)? })
        }
        "add_bookmark" => {
            let work_id = text(&req, "workId")?;
            let anchor = anchor(&req)?;
            let note = req.get("note").and_then(Value::as_str);
            json!({ "id": store.add_bookmark(&work_id, &anchor, note)? })
        }
        "list_bookmarks" => {
            let work_id = text(&req, "workId")?;
            json!({ "bookmarks": store.list_bookmarks(&work_id)? })
        }
        "resolve_bookmarks" => {
            let work_id = text(&req, "workId")?;
            let bookmarks = store
                .list_bookmarks(&work_id)?
                .into_iter()
                .map(|bookmark| {
                    let located = store.locate(&work_id, &bookmark.anchor)?;
                    Ok(json!({ "bookmark": bookmark, "located": located }))
                })
                .collect::<Result<Vec<_>, String>>()?;
            json!({ "bookmarks": bookmarks })
        }
        "delete_bookmark" => {
            store.delete_bookmark(number(&req, "id")?)?;
            json!({ "ok": true })
        }
        "update_bookmark" => {
            let note = req.get("note").and_then(Value::as_str);
            store.update_bookmark(number(&req, "id")?, note)?;
            json!({ "ok": true })
        }
        "clear_history" => {
            json!({ "deleted": store.clear_history()? })
        }
        "storage_stats" => {
            json!({ "stats": store.storage_stats()? })
        }
        "download_storage" => {
            json!({ "storage": store.download_storage()? })
        }
        "set_saved" => {
            let work_id = text(&req, "workId")?;
            let saved = req
                .get("saved")
                .and_then(Value::as_bool)
                .ok_or("missing saved")?;
            store.set_saved(&work_id, saved)?;
            json!({ "ok": true })
        }
        "is_saved" => {
            let work_id = text(&req, "workId")?;
            json!({ "saved": store.is_saved(&work_id)? })
        }
        "touch_history" => {
            let work_id = text(&req, "workId")?;
            store.touch_history(&work_id)?;
            json!({ "ok": true })
        }
        "search_local" => {
            let work_id = text(&req, "workId")?;
            let query = text(&req, "query")?;
            let limit = req.get("limit").and_then(Value::as_i64).unwrap_or(50);
            json!({ "hits": store.search_local(&work_id, &query, limit)? })
        }
        "search_all" => {
            let query = text(&req, "query")?;
            let limit = req.get("limit").and_then(Value::as_i64).unwrap_or(50);
            json!({ "hits": store.search_all(&query, limit)? })
        }
        "save_search" => {
            json!({ "search": store.save_search(&text(&req, "name")?, &text(&req, "payload")?)? })
        }
        "list_saved_searches" => json!({ "items": store.list_saved_searches()? }),
        "rename_saved_search" => {
            json!({ "search": store.rename_saved_search(number(&req, "id")?, &text(&req, "newName")?)? })
        }
        "delete_saved_search" => {
            let removed = store.delete_saved_search(number(&req, "id")?)?;
            json!({ "ok": true, "removed": removed })
        }
        "get_search_pref" => {
            json!({ "value": store.get_search_pref(&text(&req, "key")?)? })
        }
        "set_search_pref" => {
            store.set_search_pref(&text(&req, "key")?, &text(&req, "value")?)?;
            json!({ "ok": true })
        }
        "clear_search_pref" => {
            store.clear_search_pref(&text(&req, "key")?)?;
            json!({ "ok": true })
        }
        "set_reading_status" => {
            store.set_reading_status(
                &text(&req, "workId")?,
                &text(&req, "status")?,
                &text(&req, "source")?,
            )?;
            json!({ "ok": true })
        }
        "list_reading_states" => json!({ "items": store.list_reading_states()? }),
        "get_reading_state" => {
            json!({ "state": store.get_reading_state(&text(&req, "workId")?)? })
        }
        "enqueue_reading_queue" => {
            let input: ReadingQueueInput =
                serde_json::from_value(req.get("input").cloned().ok_or("missing input")?)
                    .map_err(|_| "bad reading queue input")?;
            json!({ "item": store.enqueue_reading_queue(&input)? })
        }
        "list_reading_queue" => json!({ "items": store.list_reading_queue()? }),
        "remove_reading_queue" => {
            let removed = store.remove_reading_queue(&text(&req, "workId")?)?;
            json!({ "ok": true, "removed": removed })
        }
        "move_reading_queue" => {
            let moved =
                store.move_reading_queue(&text(&req, "workId")?, number(&req, "direction")?)?;
            json!({ "ok": true, "moved": moved })
        }
        "push_reading_jump" => {
            let input: ReadingJumpInput = serde_json::from_value(req["input"].clone())
                .map_err(|_| "bad reading jump input")?;
            json!({ "jump": store.push_reading_jump(&input)? })
        }
        "list_reading_jumps" => {
            json!({ "jumps": store.list_reading_jumps(&text(&req, "workId")?)? })
        }
        "delete_reading_jump" => {
            let removed = store.delete_reading_jump(number(&req, "id")?)?;
            json!({ "removed": removed })
        }
        "clear_reading_jumps" => {
            let removed = store.clear_reading_jumps(&text(&req, "workId")?)?;
            json!({ "removed": removed })
        }
        "add_highlight" => {
            let input: HighlightInput =
                serde_json::from_value(req["input"].clone()).map_err(|_| "bad highlight input")?;
            json!({ "highlight": store.add_highlight(&input)? })
        }
        "list_highlights" => {
            json!({ "highlights": store.list_highlights(&text(&req, "workId")?)? })
        }
        "update_highlight" => {
            let color = req.get("color").and_then(Value::as_str);
            let note = req.get("note").and_then(Value::as_str);
            json!({ "highlight": store.update_highlight(number(&req, "id")?, color, note)? })
        }
        "delete_highlight" => {
            let removed = store.delete_highlight(number(&req, "id")?)?;
            json!({ "removed": removed })
        }
        "list_reading_notes" => json!({ "notes": store.list_reading_notes()? }),
        "save_reading_session" => {
            let input: ReadingSessionInput = serde_json::from_value(req["input"].clone())
                .map_err(|_| "bad reading session input")?;
            json!({ "session": store.save_reading_session(&input)? })
        }
        "list_reading_sessions" => json!({ "sessions": store.list_reading_sessions()? }),
        "clear_reading_sessions" => {
            let removed = store.clear_reading_sessions()?;
            json!({ "removed": removed })
        }
        "list_lists" => json!({ "lists": store.list_lists()? }),
        "create_list" => json!({ "id": store.create_list(&text(&req, "name")?)? }),
        "rename_list" => {
            store.rename_list(number(&req, "id")?, &text(&req, "name")?)?;
            json!({ "ok": true })
        }
        "delete_list" => {
            store.delete_list(number(&req, "id")?)?;
            json!({ "ok": true })
        }
        "move_list" => {
            store.move_list(number(&req, "id")?, number(&req, "position")?)?;
            json!({ "ok": true })
        }
        "add_to_list" => {
            json!({ "added": store.add_to_list(number(&req, "listId")?, &text(&req, "workId")?)? })
        }
        "remove_from_list" => {
            store.remove_from_list(number(&req, "listId")?, &text(&req, "workId")?)?;
            json!({ "ok": true })
        }
        "list_items" => {
            json!({ "works": store.list_items(number(&req, "listId")?)? })
        }
        "export_local_metadata_backup" => json!(store.export_local_metadata_backup()?),
        "preview_local_metadata_restore" => {
            let backup_json = bounded_backup_text(&req)?;
            json!({ "preview": store.preview_local_metadata_restore(backup_json.as_bytes())? })
        }
        "restore_local_metadata_backup" => {
            let backup_json = bounded_backup_text(&req)?;
            json!({ "summary": store.restore_local_metadata_backup(backup_json.as_bytes())? })
        }
        other => return Err(format!("unknown method: {other}")),
    };

    Ok(reply.to_string())
}

fn download_result<T>(result: Result<T, CoreError>, value: impl FnOnce(T) -> Value) -> Value {
    match result {
        Ok(result) => value(result),
        Err(error) => json!({ "coreError": error }),
    }
}

fn text(req: &Value, key: &str) -> Result<String, String> {
    req.get(key)
        .and_then(Value::as_str)
        .map(str::to_string)
        .ok_or_else(|| format!("missing {key}"))
}

fn bounded_backup_text(req: &Value) -> Result<&str, String> {
    let backup_json = req
        .get("backupJson")
        .and_then(Value::as_str)
        .ok_or_else(|| "missing backupJson".to_string())?;
    if backup_json.len() > MAX_BACKUP_BYTES {
        return Err("backup exceeds maximum size".to_string());
    }
    Ok(backup_json)
}

fn number(req: &Value, key: &str) -> Result<i64, String> {
    req.get(key)
        .and_then(Value::as_i64)
        .ok_or_else(|| format!("missing {key}"))
}

fn paragraphs(req: &Value) -> Result<Vec<String>, String> {
    let items = req
        .get("paragraphs")
        .and_then(Value::as_array)
        .ok_or_else(|| "missing paragraphs".to_string())?;
    items
        .iter()
        .map(|item| {
            item.as_str()
                .map(str::to_string)
                .ok_or_else(|| "paragraphs must be strings".to_string())
        })
        .collect()
}

fn anchor(req: &Value) -> Result<Anchor, String> {
    let value = req.get("anchor").ok_or("missing anchor")?;
    serde_json::from_value(value.clone()).map_err(|e| format!("bad anchor: {e}"))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn unknown_method_is_an_error_not_a_panic() {
        let reply = dispatch(r#"{"method":"nope"}"#);
        assert!(reply.contains("\"error\""));
    }

    #[test]
    fn cover_params_needs_no_database() {
        let reply = dispatch(r#"{"method":"cover_params","coverKey":"work:21"}"#);
        let value: Value = serde_json::from_str(&reply).unwrap();
        assert_eq!(value["palette"], 0);
        assert_eq!(value["motif"], 0);
        assert_eq!(value["phase"], 159);
    }

    #[test]
    fn malformed_request_is_reported() {
        assert!(dispatch("not json").contains("bad request"));
        assert!(dispatch(r#"{"method":"list_works"}"#).contains("missing dbPath"));
    }

    #[test]
    fn error_reply_escapes_quotes_and_control_characters() {
        let reply = error_reply("quote \" slash \\ line\nnext");
        let parsed: Value = serde_json::from_str(&reply).unwrap();
        assert_eq!(parsed["error"], "quote \" slash \\ line\nnext");
    }

    #[test]
    fn fixture_response_requires_known_content_and_uses_final_identity() {
        let final_url = "http://fixture.invalid/final";
        let request = |body: &[u8]| {
            json!({"method":"parse_fixture_response", "response": {
                "bytes": body, "finalUrl": final_url, "status": 200,
                "contentType": crate::transport::FIXTURE_CONTENT_TYPE,
                "charset": "UTF-8", "generation": 9
            }})
            .to_string()
        };
        let valid: Value = serde_json::from_str(&dispatch(&request(
            br#"{"title":"Fixture","paragraphs":["A test paragraph."],"next":"part-two"}"#,
        )))
        .unwrap();
        assert_eq!(valid["identity"], cover_key_for(final_url));
        assert_eq!(valid["generation"], 9);
        assert_eq!(valid["part"]["next"], "part-two");
        let invalid: Value =
            serde_json::from_str(&dispatch(&request(b"<html>Unknown</html>"))).unwrap();
        assert_eq!(invalid["coreError"], "UnsupportedMarkup");
    }

    #[test]
    fn download_job_lifecycle_is_exposed_by_json_dispatch() {
        let nonce = std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos();
        let db = std::env::temp_dir()
            .join(format!("litapp-api-job-{}-{nonce}.db", std::process::id()))
            .to_string_lossy()
            .to_string();
        let id = format!("url:{}", "a".repeat(64));
        let call = |method: &str, extra: Value| {
            let mut request = json!({"method":method,"dbPath":db});
            request
                .as_object_mut()
                .unwrap()
                .extend(extra.as_object().unwrap().clone());
            serde_json::from_str::<Value>(&dispatch(&request.to_string())).unwrap()
        };
        assert_eq!(
            call(
                "begin_download",
                json!({"download": {
                    "downloadId":id,"generation":7,"sourceRevision":1,"partCount":2
                }})
            )["ok"],
            true
        );
        assert_eq!(
            call("get_download_job", json!({"downloadId":id}))["job"]["state"],
            "running"
        );
        assert_eq!(
            call("pause_download", json!({"downloadId":id,"generation":7}))["ok"],
            true
        );
        assert_eq!(
            call("resume_download", json!({"downloadId":id,"generation":7}))["ok"],
            true
        );
        assert_eq!(
            call(
                "fail_download",
                json!({"downloadId":id,"generation":7,"lastError":"StorageFailure"})
            )["ok"],
            true
        );
        let job = call("get_download_job", json!({"downloadId":id}));
        assert_eq!(job["job"]["state"], "failed");
        assert_eq!(job["job"]["lastError"], "StorageFailure");
        assert!(call(
            "fail_download",
            json!({"downloadId":id,"generation":7,"lastError":"arbitrary text"})
        )["error"]
            .is_string());
        assert_eq!(
            call("cancel_download", json!({"downloadId":id,"generation":7}))["ok"],
            true
        );
    }

    #[test]
    fn download_job_control_is_exposed_by_json_dispatch() {
        let nonce = std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos();
        let db = std::env::temp_dir()
            .join(format!(
                "litapp-api-control-{}-{nonce}.db",
                std::process::id()
            ))
            .to_string_lossy()
            .to_string();
        let call = |method: &str, extra: Value| {
            let mut request = json!({"method":method,"dbPath":db});
            request
                .as_object_mut()
                .unwrap()
                .extend(extra.as_object().unwrap().clone());
            serde_json::from_str::<Value>(&dispatch(&request.to_string())).unwrap()
        };
        let input = json!({
            "workId": "lit:api-job",
            "slug": "api-job",
            "title": "API Job",
            "author": "Author",
            "category": "STORY",
            "contentType": "story",
            "allowDownload": true
        });
        let enqueued = call("enqueue_download", json!({"input": input}));
        assert_eq!(enqueued["job"]["workId"], "lit:api-job");
        assert_eq!(enqueued["job"]["state"], "queued");
        assert_eq!(enqueued["job"]["pagesDone"], 0);
        assert_eq!(enqueued["job"]["allowDownload"], true);
        let generation = enqueued["job"]["generation"].as_i64().unwrap();
        assert_eq!(
            call("list_download_jobs", json!({}))["jobs"]
                .as_array()
                .unwrap()
                .len(),
            1
        );
        assert_eq!(
            call("get_download_job_row", json!({"workId": "lit:api-job"}))["job"]["state"],
            "queued"
        );
        assert_eq!(
            call(
                "start_download",
                json!({"workId": "lit:api-job", "generation": generation})
            )["ok"],
            true
        );
        assert_eq!(
            call(
                "set_download_progress",
                json!({
                    "workId": "lit:api-job",
                    "generation": generation,
                    "pagesDone": 1,
                    "pagesTotal": 3
                })
            )["ok"],
            true
        );
        let progressed = call("get_download_job_row", json!({"workId": "lit:api-job"}));
        assert_eq!(progressed["job"]["pagesDone"], 1);
        assert_eq!(progressed["job"]["pagesTotal"], 3);
        assert_eq!(
            call(
                "pause_download_job",
                json!({"workId": "lit:api-job", "generation": generation})
            )["ok"],
            true
        );
        assert_eq!(
            call("get_download_job_row", json!({"workId": "lit:api-job"}))["job"]["state"],
            "paused"
        );
        let resumed = call("resume_download_job", json!({"workId": "lit:api-job"}));
        let next_generation = resumed["job"]["generation"].as_i64().unwrap();
        assert!(next_generation > generation);
        assert_eq!(resumed["job"]["state"], "queued");
        assert_eq!(
            call(
                "start_download",
                json!({"workId": "lit:api-job", "generation": next_generation})
            )["ok"],
            true
        );
        assert_eq!(
            call(
                "wait_download_job",
                json!({
                    "workId": "lit:api-job",
                    "generation": next_generation,
                    "reason": "Waiting for Wi-Fi"
                })
            )["ok"],
            true
        );
        assert_eq!(
            call(
                "fail_download_job",
                json!({
                    "workId": "lit:api-job",
                    "generation": next_generation,
                    "message": "Network unavailable"
                })
            )["ok"],
            true
        );
        let failed = call("get_download_job_row", json!({"workId": "lit:api-job"}));
        assert_eq!(failed["job"]["state"], "failed");
        assert_eq!(failed["job"]["lastError"], "Network unavailable");
        let third = call("resume_download_job", json!({"workId": "lit:api-job"}));
        assert!(third["job"]["generation"].as_i64().unwrap() > next_generation);
        assert_eq!(
            call("recover_interrupted_download_jobs", json!({}))["jobs"]
                .as_array()
                .unwrap()
                .len(),
            0
        );
        assert_eq!(
            call("cancel_download_job", json!({"workId": "lit:api-job"}))["ok"],
            true
        );
        assert_eq!(
            call("get_download_job_row", json!({"workId": "lit:api-job"}))["job"]["state"],
            "cancelled"
        );
        assert!(call("resume_download_job", json!({"workId": "lit:api-job"}))["error"].is_string());
        let storage = call("download_storage", json!({}));
        assert_eq!(storage["storage"]["savedBytes"], 0);
        assert_eq!(storage["storage"]["cacheBytes"], 0);
        assert!(storage["storage"]["works"].as_array().unwrap().is_empty());
    }
}
