use litapp_core::anchor::Anchor;
use litapp_core::store::{
    HighlightInput, ReadingJumpInput, ReadingSessionInput, SeedPayload, Store,
    MAX_READING_JUMPS_PER_WORK,
};

fn temp_db(name: &str) -> String {
    let nanos = std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .unwrap()
        .as_nanos();
    std::env::temp_dir()
        .join(format!(
            "litapp-journal-{name}-{}-{nanos}.db",
            std::process::id()
        ))
        .to_string_lossy()
        .to_string()
}

fn seeded(name: &str) -> (Store, String, String) {
    let path = temp_db(name);
    let mut store = Store::open(&path).expect("open store");
    let payload: SeedPayload = serde_json::from_value(serde_json::json!({
        "version": "journal-test-1",
        "works": [{
            "key": "work:journal",
            "title": "Quiet Margin",
            "author": "Tester",
            "category": "NON-EROTIC",
            "contentType": "story",
            "chapters": [{ "title": "Opening", "paragraphs": [
                "A first paragraph with enough words to anchor.",
                "A second paragraph for highlights and notes."
            ] }]
        }]
    }))
    .expect("seed payload");
    store.seed(&payload).expect("seed");
    let work_id = store.list_works("all").expect("list works")[0].id.clone();
    (store, path, work_id)
}

fn anchor(revision_id: i64, ordinal: i64) -> Anchor {
    Anchor {
        revision_id,
        ordinal,
        text_hash: "hash".to_string(),
        utf16_offset: 0,
        lead: String::new(),
    }
}

#[test]
fn reading_jumps_are_bounded_deduplicated_and_persisted() {
    let (mut store, path, work_id) = seeded("jumps");
    for ordinal in 0..(MAX_READING_JUMPS_PER_WORK + 5) {
        let jump = store
            .push_reading_jump(&ReadingJumpInput {
                work_id: work_id.clone(),
                anchor: anchor(1, ordinal),
                kind: "contents".to_string(),
                label: Some(format!("Paragraph {}", ordinal + 1)),
            })
            .expect("push jump");
        assert_eq!(jump.anchor.ordinal, ordinal);
    }
    let jumps = store.list_reading_jumps(&work_id).expect("list jumps");
    assert_eq!(jumps.len(), MAX_READING_JUMPS_PER_WORK as usize);
    assert_eq!(
        jumps.first().unwrap().anchor.ordinal,
        MAX_READING_JUMPS_PER_WORK + 4
    );

    // Pushing the same anchor and kind updates the newest label instead of duplicating it.
    let duplicate = store
        .push_reading_jump(&ReadingJumpInput {
            work_id: work_id.clone(),
            anchor: anchor(1, MAX_READING_JUMPS_PER_WORK + 4),
            kind: "contents".to_string(),
            label: Some("Renamed departure".to_string()),
        })
        .expect("dedupe jump");
    assert_eq!(duplicate.label.as_deref(), Some("Renamed departure"));
    assert_eq!(
        store.list_reading_jumps(&work_id).unwrap().len(),
        MAX_READING_JUMPS_PER_WORK as usize
    );

    assert!(store
        .delete_reading_jump(duplicate.id)
        .expect("delete jump"));
    assert!(!store
        .delete_reading_jump(duplicate.id)
        .expect("delete missing"));
    assert_eq!(
        store.list_reading_jumps(&work_id).unwrap().len(),
        (MAX_READING_JUMPS_PER_WORK - 1) as usize
    );

    drop(store);
    let reopened = Store::open(&path).expect("reopen store");
    assert_eq!(
        reopened.list_reading_jumps(&work_id).unwrap().len(),
        (MAX_READING_JUMPS_PER_WORK - 1) as usize
    );
}

#[test]
fn highlights_and_notes_keep_ranges_without_prose() {
    let (mut store, path, work_id) = seeded("highlights");
    let empty = store.add_highlight(&HighlightInput {
        work_id: work_id.clone(),
        revision_id: 1,
        start_ordinal: 0,
        start_offset: 0,
        end_ordinal: 0,
        end_offset: 0,
        color: Some("amber".to_string()),
        note: None,
    });
    assert!(
        empty.is_err(),
        "empty range without a note must be rejected"
    );

    let backwards = store.add_highlight(&HighlightInput {
        work_id: work_id.clone(),
        revision_id: 1,
        start_ordinal: 1,
        start_offset: 5,
        end_ordinal: 0,
        end_offset: 1,
        color: None,
        note: Some("Bad range".to_string()),
    });
    assert!(backwards.is_err(), "reversed range must be rejected");

    let saved = store
        .add_highlight(&HighlightInput {
            work_id: work_id.clone(),
            revision_id: 1,
            start_ordinal: 1,
            start_offset: 0,
            end_ordinal: 1,
            end_offset: 12,
            color: Some("amber".to_string()),
            note: Some("  Keep this note  ".to_string()),
        })
        .expect("add highlight");
    assert_eq!(saved.note.as_deref(), Some("Keep this note"));
    assert_eq!(store.list_highlights(&work_id).unwrap().len(), 1);

    let updated = store
        .update_highlight(saved.id, Some("slate"), Some("Edited note"))
        .expect("update")
        .expect("highlight row");
    assert_eq!(updated.color.as_deref(), Some("slate"));
    assert_eq!(updated.note.as_deref(), Some("Edited note"));

    let notes = store.list_reading_notes().expect("notes");
    assert_eq!(notes.len(), 1);
    assert_eq!(notes[0].note, "Edited note");
    assert_eq!(notes[0].work_title, "Quiet Margin");
    assert_eq!(notes[0].source, "highlight");

    drop(store);
    let mut reopened = Store::open(&path).expect("reopen store");
    assert_eq!(reopened.list_highlights(&work_id).unwrap().len(), 1);
    assert!(reopened.delete_highlight(saved.id).expect("delete"));
    assert!(reopened.list_reading_notes().unwrap().is_empty());
}

#[test]
fn reading_sessions_are_idempotent_by_client_id_and_clearable() {
    let (mut store, _path, work_id) = seeded("sessions");
    let input = ReadingSessionInput {
        work_id: work_id.clone(),
        revision_id: 1,
        client_session_id: "session-1".to_string(),
        started_at: 1_000,
        ended_at: 2_000,
        active_ms: 600_000,
        words_estimate: 2_200,
    };
    let first = store.save_reading_session(&input).expect("save session");
    let second = store
        .save_reading_session(&ReadingSessionInput {
            active_ms: 900_000,
            ..input.clone()
        })
        .expect("duplicate save");
    assert_eq!(first.id, second.id);
    assert_eq!(
        second.active_ms, 600_000,
        "duplicate client session id keeps the first row"
    );

    let invalid = store.save_reading_session(&ReadingSessionInput {
        client_session_id: "".to_string(),
        ..input.clone()
    });
    assert!(invalid.is_err());
    assert_eq!(store.list_reading_sessions().unwrap().len(), 1);
    assert_eq!(store.clear_reading_sessions().expect("clear"), 1);
    assert!(store.list_reading_sessions().unwrap().is_empty());
}
