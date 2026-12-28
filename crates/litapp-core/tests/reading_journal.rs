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
fn highlight_updates_are_partial_and_accept_4000_character_notes() {
    let (mut store, _path, work_id) = seeded("highlight-limits");
    let saved = store
        .add_highlight(&HighlightInput {
            work_id: work_id.clone(),
            revision_id: 1,
            start_ordinal: 0,
            start_offset: 0,
            end_ordinal: 0,
            end_offset: 4,
            color: Some("amber".to_string()),
            note: Some("initial".to_string()),
        })
        .expect("add highlight");
    let long_note = "\u{1F600}".repeat(4000);
    assert!(long_note.len() > 4000);
    let note_only = store
        .update_highlight(saved.id, None, Some(&long_note))
        .expect("note-only update")
        .expect("highlight row");
    assert_eq!(note_only.color.as_deref(), Some("amber"));
    assert_eq!(note_only.note.as_deref(), Some(long_note.as_str()));
    assert!(store
        .update_highlight(saved.id, None, Some(&"x".repeat(4001)))
        .is_err());

    let color_only = store
        .update_highlight(saved.id, Some("slate"), None)
        .expect("color-only update")
        .expect("highlight row");
    assert_eq!(color_only.color.as_deref(), Some("slate"));
    assert_eq!(color_only.note.as_deref(), Some(long_note.as_str()));

    let renamed = store
        .update_highlight(saved.id, None, Some("short note"))
        .expect("note update")
        .expect("highlight row");
    assert_eq!(renamed.color.as_deref(), Some("slate"));
    assert_eq!(renamed.note.as_deref(), Some("short note"));

    let cleared = store
        .update_highlight(saved.id, Some(""), Some("   "))
        .expect("clear update")
        .expect("highlight row");
    assert!(cleared.color.is_none());
    assert!(cleared.note.is_none());
}

#[test]
fn reading_jump_label_truncates_long_or_multibyte_bookmark_notes() {
    let (mut store, _path, work_id) = seeded("jump-label");
    let boundary_label = format!("{}{}", "a".repeat(118), "\u{1F600}");
    let jump = store
        .push_reading_jump(&ReadingJumpInput {
            work_id: work_id.clone(),
            anchor: anchor(1, 0),
            kind: "bookmark".to_string(),
            label: Some(boundary_label),
        })
        .expect("push long label");
    assert_eq!(jump.label, Some("a".repeat(118)));

    let long_note = "bookmark note ".repeat(400);
    let jump = store
        .push_reading_jump(&ReadingJumpInput {
            work_id,
            anchor: anchor(1, 1),
            kind: "bookmark".to_string(),
            label: Some(long_note),
        })
        .expect("push bookmark note label");
    let label = jump.label.expect("stored label");
    assert!(label.len() <= 120);
    assert!(label.starts_with("bookmark note"));
}

#[test]
fn annotation_and_session_inputs_are_bounded_and_owned() {
    let path = temp_db("annotation-bounds");
    let mut store = Store::open(&path).expect("open store");
    let payload: SeedPayload = serde_json::from_value(serde_json::json!({
        "version": "bounds-1",
        "works": [
            {
                "key": "work:one",
                "title": "One", "author": "A", "category": "FICTION", "contentType": "story",
                "chapters": [{"title": "One", "paragraphs": ["Short paragraph for bounds."]}]
            },
            {
                "key": "work:two",
                "title": "Two", "author": "A", "category": "FICTION", "contentType": "story",
                "chapters": [{"title": "One", "paragraphs": ["Other work paragraph."]}]
            }
        ]
    }))
    .expect("seed payload");
    store.seed(&payload).expect("seed");
    let one = store.open_reader("work:one").unwrap().unwrap();
    let two = store.open_reader("work:two").unwrap().unwrap();

    assert!(store
        .add_highlight(&HighlightInput {
            work_id: "work:one".into(),
            revision_id: two.revision_id,
            start_ordinal: 0,
            start_offset: 0,
            end_ordinal: 0,
            end_offset: 1,
            color: None,
            note: Some("cross work".into()),
        })
        .is_err());
    assert!(store
        .add_highlight(&HighlightInput {
            work_id: "work:one".into(),
            revision_id: one.revision_id,
            start_ordinal: 0,
            start_offset: 0,
            end_ordinal: 0,
            end_offset: 999,
            color: None,
            note: Some("oversized".into()),
        })
        .is_err());
    assert!(store
        .add_highlight(&HighlightInput {
            work_id: "work:one".into(),
            revision_id: one.revision_id,
            start_ordinal: 9,
            start_offset: 0,
            end_ordinal: 9,
            end_offset: 1,
            color: None,
            note: Some("missing block".into()),
        })
        .is_err());
    store
        .add_highlight(&HighlightInput {
            work_id: "work:one".into(),
            revision_id: one.revision_id,
            start_ordinal: 0,
            start_offset: 0,
            end_ordinal: 0,
            end_offset: 4,
            color: Some("amber".into()),
            note: None,
        })
        .expect("valid highlight");

    let mut bad_anchor = anchor(1, 0);
    bad_anchor.revision_id = two.revision_id;
    assert!(store
        .push_reading_jump(&ReadingJumpInput {
            work_id: "work:one".into(),
            anchor: bad_anchor,
            kind: "contents".into(),
            label: None,
        })
        .is_err());
    let mut long_hash = anchor(one.revision_id, 0);
    long_hash.text_hash = "a".repeat(17);
    assert!(store
        .push_reading_jump(&ReadingJumpInput {
            work_id: "work:one".into(),
            anchor: long_hash,
            kind: "contents".into(),
            label: None,
        })
        .is_err());
    let mut long_lead = anchor(one.revision_id, 0);
    long_lead.lead = "l".repeat(49);
    assert!(store
        .push_reading_jump(&ReadingJumpInput {
            work_id: "work:one".into(),
            anchor: long_lead,
            kind: "contents".into(),
            label: None,
        })
        .is_err());

    let base = ReadingSessionInput {
        work_id: "work:one".into(),
        revision_id: one.revision_id,
        client_session_id: "session-bounds".into(),
        started_at: 1_000,
        ended_at: 2_000,
        active_ms: 1_000,
        words_estimate: 10,
    };
    let mut bad = base.clone();
    bad.active_ms = i64::MAX;
    assert!(store.save_reading_session(&bad).is_err());
    let mut bad = base.clone();
    bad.words_estimate = -1;
    assert!(store.save_reading_session(&bad).is_err());
    let mut bad = base.clone();
    bad.words_estimate = i64::MAX;
    assert!(store.save_reading_session(&bad).is_err());
    let mut bad = base.clone();
    bad.started_at = -1;
    assert!(store.save_reading_session(&bad).is_err());
    let mut bad = base.clone();
    bad.ended_at = i64::MAX;
    assert!(store.save_reading_session(&bad).is_err());
    let mut bad = base.clone();
    bad.ended_at = bad.started_at + 1;
    bad.active_ms = 2_000;
    assert!(store.save_reading_session(&bad).is_err());
    let mut bad = base.clone();
    bad.revision_id = two.revision_id;
    assert!(store.save_reading_session(&bad).is_err());
    let saved = store.save_reading_session(&base).expect("valid session");
    assert_eq!(saved.active_ms, 1_000);

    let missing_revision = 9_999_999;
    assert!(store
        .push_reading_jump(&ReadingJumpInput {
            work_id: "work:one".into(),
            anchor: anchor(missing_revision, 0),
            kind: "contents".into(),
            label: None,
        })
        .is_err());
    assert!(store
        .add_highlight(&HighlightInput {
            work_id: "work:one".into(),
            revision_id: missing_revision,
            start_ordinal: 0,
            start_offset: 0,
            end_ordinal: 0,
            end_offset: 1,
            color: None,
            note: Some("missing revision".into()),
        })
        .is_err());
    let mut missing_session = base.clone();
    missing_session.client_session_id = "session-missing-revision".into();
    missing_session.revision_id = missing_revision;
    assert!(store.save_reading_session(&missing_session).is_err());
}

#[test]
fn reading_sessions_are_idempotent_by_client_id_and_clearable() {
    let (mut store, _path, work_id) = seeded("sessions");
    let input = ReadingSessionInput {
        work_id: work_id.clone(),
        revision_id: 1,
        client_session_id: "session-1".to_string(),
        started_at: 1_000,
        ended_at: 1_000_000,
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
