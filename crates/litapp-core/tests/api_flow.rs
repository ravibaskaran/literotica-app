//! Contract test for the JSON dispatcher: the reply keys here are the keys the
//! Android side reads, so a rename on either side fails this test.

use litapp_core::api::dispatch;
use serde_json::{json, Value};

fn temp_db(name: &str) -> String {
    let nanos = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap()
        .as_nanos();
    std::env::temp_dir()
        .join(format!(
            "litapp-api-{name}-{}-{nanos}.db",
            std::process::id()
        ))
        .to_string_lossy()
        .to_string()
}

fn call(db: &str, mut request: Value) -> Value {
    request
        .as_object_mut()
        .expect("request object")
        .insert("dbPath".to_string(), json!(db));
    let reply = dispatch(&request.to_string());
    serde_json::from_str(&reply).expect("reply is json")
}

fn seed_request() -> Value {
    json!({
        "method": "seed",
        "payload": {
            "version": "api-test-1",
            "works": [{
                "key": "work:21",
                "title": "The Last Light",
                "author": "Elias Reed",
                "category": "NON-EROTIC",
                "contentType": "story",
                "chapters": [{
                    "title": "The ferry road",
                    "paragraphs": [
                        "By the time the ferry reached the island, every window along the quay had gone dark.",
                        "Only the lighthouse kept its little square of gold."
                    ]
                }]
            }]
        }
    })
}

#[test]
fn replies_use_the_keys_the_app_reads() {
    let db = temp_db("keys");
    let seeded = call(&db, seed_request());
    assert_eq!(seeded["skipped"], json!(false));
    assert_eq!(seeded["insertedWorks"], json!(1));

    let works = call(&db, json!({"method": "list_works", "collection": "all"}));
    let list = works["works"].as_array().expect("works array");
    assert_eq!(list.len(), 1);
    assert_eq!(list[0]["coverKey"], json!("work:21"));
    assert_eq!(list[0]["contentType"], json!("story"));
    assert_eq!(list[0]["blockCount"], json!(2));

    let manifest = call(&db, json!({"method": "open_reader", "workId": "work:21"}));
    assert_eq!(manifest["manifest"]["workId"], json!("work:21"));
    assert_eq!(
        manifest["manifest"]["chapters"][0]["title"],
        json!("The ferry road")
    );
    let revision_id = manifest["manifest"]["revisionId"].as_i64().unwrap();

    let blocks = call(
        &db,
        json!({"method": "read_blocks", "revisionId": revision_id, "from": 0, "limit": 32, "byteBudget": 65536}),
    );
    assert_eq!(blocks["blocks"].as_array().unwrap().len(), 2);

    let anchor = call(
        &db,
        json!({"method": "anchor_for_block", "revisionId": revision_id, "ordinal": 1, "utf16Offset": 5}),
    );
    assert_eq!(anchor["anchor"]["ordinal"], json!(1));

    let located = call(
        &db,
        json!({"method": "locate", "workId": "work:21", "anchor": anchor["anchor"]}),
    );
    assert_eq!(located["resolution"], json!("exact"));
    assert_eq!(located["offset"], json!(5));

    let bookmark = call(
        &db,
        json!({"method": "add_bookmark", "workId": "work:21", "anchor": anchor["anchor"], "note": "Keeper's lamp"}),
    );
    let bookmark_id = bookmark["id"].as_i64().expect("bookmark id");

    let bookmarks = call(
        &db,
        json!({"method": "list_bookmarks", "workId": "work:21"}),
    );
    assert_eq!(bookmarks["bookmarks"].as_array().unwrap().len(), 1);
    assert_eq!(bookmarks["bookmarks"][0]["note"], json!("Keeper's lamp"));

    call(&db, json!({"method": "delete_bookmark", "id": bookmark_id}));
    let empty = call(
        &db,
        json!({"method": "list_bookmarks", "workId": "work:21"}),
    );
    assert!(empty["bookmarks"].as_array().unwrap().is_empty());

    let second = call(
        &db,
        json!({"method": "add_bookmark", "workId": "work:21", "anchor": anchor["anchor"], "note": null}),
    );
    let second_id = second["id"].as_i64().expect("second bookmark id");
    call(
        &db,
        json!({"method": "update_bookmark", "id": second_id, "note": "Keeper's lamp"}),
    );
    let noted = call(
        &db,
        json!({"method": "list_bookmarks", "workId": "work:21"}),
    );
    assert_eq!(noted["bookmarks"][0]["note"], json!("Keeper's lamp"));
    call(
        &db,
        json!({"method": "update_bookmark", "id": second_id, "note": "   "}),
    );
    let cleared = call(
        &db,
        json!({"method": "list_bookmarks", "workId": "work:21"}),
    );
    assert!(cleared["bookmarks"][0]["note"].is_null());

    let stats = call(&db, json!({"method": "storage_stats"}));
    assert_eq!(stats["stats"]["works"], json!(1));
    assert_eq!(stats["stats"]["bookmarks"], json!(1));
    assert!(stats["stats"]["dbBytes"].as_i64().unwrap() > 0);

    let removed = call(&db, json!({"method": "clear_history"}));
    assert_eq!(
        removed["deleted"],
        json!(0),
        "history is empty at this point"
    );

    let hits = call(
        &db,
        json!({"method": "search_local", "workId": "work:21", "query": "lighthouse", "limit": 10}),
    );
    assert_eq!(hits["hits"].as_array().unwrap().len(), 1);

    call(
        &db,
        json!({"method": "set_saved", "workId": "work:21", "saved": true}),
    );
    assert_eq!(
        call(&db, json!({"method": "is_saved", "workId": "work:21"}))["saved"],
        json!(true)
    );
    call(&db, json!({"method": "touch_history", "workId": "work:21"}));
    assert_eq!(
        call(
            &db,
            json!({"method": "list_works", "collection": "history"})
        )["works"]
            .as_array()
            .unwrap()
            .len(),
        1
    );
    let cleared_history = call(&db, json!({"method": "clear_history"}));
    assert_eq!(cleared_history["deleted"], json!(1));
    assert!(call(
        &db,
        json!({"method": "list_works", "collection": "history"})
    )["works"]
        .as_array()
        .unwrap()
        .is_empty());

    call(
        &db,
        json!({"method": "save_position", "workId": "work:21", "anchor": anchor["anchor"]}),
    );
    let position = call(&db, json!({"method": "get_position", "workId": "work:21"}));
    assert_eq!(position["anchor"]["ordinal"], json!(1));

    assert_eq!(
        call(&db, json!({"method": "schema_version"}))["schemaVersion"],
        json!(litapp_core::store::SCHEMA_VERSION)
    );

    // Local lists and the cross-work search share the same dispatcher.
    let created = call(
        &db,
        json!({"method": "create_list", "name": "For a rainy day"}),
    );
    let list_id = created["id"].as_i64().expect("list id");
    let added = call(
        &db,
        json!({"method": "add_to_list", "listId": list_id, "workId": "work:21"}),
    );
    assert_eq!(added["added"], json!(true));
    let again = call(
        &db,
        json!({"method": "add_to_list", "listId": list_id, "workId": "work:21"}),
    );
    assert_eq!(again["added"], json!(false));
    let lists = call(&db, json!({"method": "list_lists"}));
    assert_eq!(lists["lists"][0]["name"], json!("For a rainy day"));
    assert_eq!(lists["lists"][0]["itemCount"], json!(1));
    let items = call(&db, json!({"method": "list_items", "listId": list_id}));
    assert_eq!(items["works"][0]["id"], json!("work:21"));

    let offline = call(
        &db,
        json!({"method": "list_works", "collection": "offline"}),
    );
    assert_eq!(offline["works"].as_array().unwrap().len(), 1);
    let global = call(&db, json!({"method": "search_all", "query": "lighthouse"}));
    assert_eq!(global["hits"][0]["workId"], json!("work:21"));
}

#[test]
fn highlight_update_is_partial_and_live_download_requires_a_job_via_dispatch() {
    let db = temp_db("partial-highlight");
    call(&db, seed_request());
    let manifest = call(&db, json!({"method": "open_reader", "workId": "work:21"}));
    let revision_id = manifest["manifest"]["revisionId"].as_i64().unwrap();
    let added = call(
        &db,
        json!({"method": "add_highlight", "input": {
            "workId": "work:21",
            "revisionId": revision_id,
            "startOrdinal": 0,
            "startOffset": 0,
            "endOrdinal": 0,
            "endOffset": 4,
            "color": "amber",
            "note": "original"
        }}),
    );
    let id = added["highlight"]["id"].as_i64().unwrap();
    let note_only = call(
        &db,
        json!({"method": "update_highlight", "id": id, "note": "edited"}),
    );
    assert_eq!(note_only["highlight"]["color"], json!("amber"));
    assert_eq!(note_only["highlight"]["note"], json!("edited"));
    let color_only = call(
        &db,
        json!({"method": "update_highlight", "id": id, "color": "slate"}),
    );
    assert_eq!(color_only["highlight"]["color"], json!("slate"));
    assert_eq!(color_only["highlight"]["note"], json!("edited"));
    let cleared = call(
        &db,
        json!({"method": "update_highlight", "id": id, "note": ""}),
    );
    assert_eq!(cleared["highlight"]["color"], json!("slate"));
    assert!(cleared["highlight"]["note"].is_null());

    let rejected = call(
        &db,
        json!({"method": "upsert_live_work", "payload": {
            "workId": "lit:no-job",
            "coverKey": "lit:no-job",
            "title": "No Job",
            "author": "A. Reed",
            "category": "FICTION",
            "contentType": "story",
            "sourceId": "no-job",
            "chapters": [{"title": "One", "paragraphs": ["Body."]}],
            "markDownloaded": true
        }}),
    );
    assert!(rejected["error"].as_str().unwrap().contains("download job"));
    assert!(call(&db, json!({"method": "open_work", "workId": "lit:no-job"}))["work"].is_null());
}

#[test]
fn errors_are_reported_as_json_not_panics() {
    let db = temp_db("errors");
    let missing_work = call(&db, json!({"method": "open_work", "workId": "work:404"}));
    assert!(missing_work["work"].is_null());

    let unknown = call(&db, json!({"method": "does_not_exist"}));
    assert!(unknown["error"]
        .as_str()
        .unwrap()
        .contains("unknown method"));

    let no_path = serde_json::from_str::<Value>(&dispatch(
        &json!({"method": "list_works", "collection": "all"}).to_string(),
    ))
    .unwrap();
    assert!(no_path["error"].as_str().unwrap().contains("dbPath"));
}
