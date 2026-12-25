package com.litapp.core

import com.litapp.data.Anchor
import com.litapp.data.Bookmark
import com.litapp.data.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnotationsPolicyTest {

    private fun annotation(
        id: String = "a1",
        workId: String = "work:a",
        revisionId: Long = 7L,
        startOrdinal: Long = 1L,
        startOffset: Long = 2L,
        endOrdinal: Long = 3L,
        endOffset: Long = 4L,
        color: String = "amber",
        tag: String? = "favorite",
        note: String? = "Remember this scene",
        createdAt: Long = 100L,
        updatedAt: Long = 100L,
    ) = Annotation(
        id = id,
        workId = workId,
        revisionId = revisionId,
        startOrdinal = startOrdinal,
        startUtf16Offset = startOffset,
        endOrdinal = endOrdinal,
        endUtf16Offset = endOffset,
        color = color,
        tag = tag,
        note = note,
        createdAt = createdAt,
        updatedAt = updatedAt,
    )

    private fun bookmark(
        id: Long = 1L,
        workId: String = "work:a",
        revisionId: Long = 7L,
        ordinal: Long = 2L,
        offset: Long = 5L,
        note: String? = "Existing bookmark note",
        snippet: String = "SOURCE_SNIPPET_SECRET",
        lead: String = "SOURCE_LEAD_SECRET",
        chapterTitle: String = "Chapter One",
    ) = Bookmark(
        id = id,
        workId = workId,
        anchor = Anchor(
            revisionId = revisionId,
            ordinal = ordinal,
            textHash = "hash",
            utf16Offset = offset,
            lead = lead,
        ),
        note = note,
        snippet = snippet,
        chapterIndex = 0L,
        chapterTitle = chapterTitle,
        createdAt = 100L,
    )

    private fun work(
        id: String = "work:a",
        title: String = "Work A",
        author: String = "Author A",
        revisionId: Long = 7L,
    ) = Work(
        id = id,
        coverKey = "cover",
        title = title,
        author = author,
        category = "Romance",
        contentType = "story",
        wordCount = 5000,
        blockCount = 20,
        chapterCount = 2,
        revisionId = revisionId,
    )

    @Test
    fun annotationValidationRejectsInvalidRangesAndDocumentBounds() {
        assertNull(validateAnnotation(annotation()))
        assertEquals(AnnotationValidationError.BlankId, validateAnnotation(annotation(id = " ")))
        assertEquals(AnnotationValidationError.BlankWorkId, validateAnnotation(annotation(workId = "")))
        assertEquals(AnnotationValidationError.InvalidRevision, validateAnnotation(annotation(revisionId = -1L)))
        assertEquals(AnnotationValidationError.BlankColor, validateAnnotation(annotation(color = " ")))
        assertEquals(
            AnnotationValidationError.InvalidRange,
            validateAnnotation(annotation(startOffset = -1L)),
        )
        assertEquals(
            AnnotationValidationError.InvalidRange,
            validateAnnotation(annotation(startOrdinal = 3L, endOrdinal = 1L)),
        )
        assertEquals(
            AnnotationValidationError.InvalidRange,
            validateAnnotation(annotation(startOrdinal = 2L, startOffset = 5L, endOrdinal = 2L, endOffset = 5L)),
        )
        assertEquals(
            AnnotationValidationError.InvalidRange,
            validateAnnotation(annotation(startOrdinal = 2L, startOffset = 5L, endOrdinal = 2L, endOffset = 4L)),
        )

        val lengths = mapOf(0L to 10L, 1L to 20L, 2L to 30L, 3L to 40L)
        assertTrue(annotationFitsDocument(annotation(), blockCount = 4L) { lengths[it] })
        assertFalse(annotationFitsDocument(annotation(), blockCount = 3L) { lengths[it] })
        assertFalse(annotationFitsDocument(annotation(endOffset = 41L), blockCount = 4L) { lengths[it] })
        assertFalse(annotationFitsDocument(annotation(), blockCount = 0L) { lengths[it] })
        assertFalse(annotationFitsDocument(annotation(), blockCount = 4L) { null })
    }

    @Test
    fun addEditAndDeletePreserveExistingBookmarksAndNotes() {
        val existingBookmark = bookmark()
        val library = JournalLibrary(bookmarks = listOf(existingBookmark))
        val added = addAnnotation(library, annotation(note = "  Remember this scene  ", tag = " favorite "))
        assertTrue(added.ok)
        assertEquals(1, added.library.annotations.size)
        assertEquals("Remember this scene", added.library.annotations.single().note)
        assertEquals("favorite", added.library.annotations.single().tag)
        assertEquals(listOf(existingBookmark), added.library.bookmarks)

        val duplicate = addAnnotation(added.library, annotation(note = "Duplicate"))
        assertEquals(AnnotationValidationError.DuplicateId, duplicate.error)
        assertEquals(added.library, duplicate.library)

        val invalid = addAnnotation(library, annotation(startOffset = -4L))
        assertEquals(AnnotationValidationError.InvalidRange, invalid.error)
        assertEquals(library, invalid.library)

        val edited = editAnnotation(
            added.library,
            added.library.annotations.single().copy(
                color = "pine",
                tag = null,
                note = "  Edited note  ",
                updatedAt = 200L,
            ),
        )
        assertTrue(edited.ok)
        val saved = edited.library.annotations.single()
        assertEquals("Edited note", saved.note)
        assertNull(saved.tag)
        assertEquals("pine", saved.color)
        assertEquals(100L, saved.createdAt)
        assertEquals(200L, saved.updatedAt)
        assertEquals(listOf(existingBookmark), edited.library.bookmarks)

        val changedAnchor = editAnnotation(
            edited.library,
            saved.copy(workId = "work:b"),
        )
        assertEquals(AnnotationValidationError.AnchorChanged, changedAnchor.error)
        val changedRevision = editAnnotation(
            edited.library,
            saved.copy(revisionId = 8L),
        )
        assertEquals(AnnotationValidationError.AnchorChanged, changedRevision.error)
        assertEquals(
            AnnotationValidationError.NotFound,
            editAnnotation(edited.library, saved.copy(id = "missing")).error,
        )

        val afterAnnotationDelete = deleteAnnotation(edited.library, saved.id)
        assertTrue(afterAnnotationDelete.annotations.isEmpty())
        assertEquals(listOf(existingBookmark), afterAnnotationDelete.bookmarks)

        val withAnnotation = addAnnotation(afterAnnotationDelete, annotation()).library
        val afterBookmarkDelete = deleteBookmark(withAnnotation, existingBookmark.id)
        assertTrue(afterBookmarkDelete.bookmarks.isEmpty())
        assertEquals(1, afterBookmarkDelete.annotations.size)
    }

    @Test
    fun annotationResolvesAcrossReflowAndBecomesUnresolvedOnRevisionChange() {
        val saved = annotation(note = "Keep my note")
        val lengths = mapOf(1L to 20L, 3L to 20L)
        val first = resolveAnnotationInDocument(saved, currentRevisionId = 7L, blockCount = 10L) { lengths[it] }
        val afterReflow = resolveAnnotationInDocument(saved, currentRevisionId = 7L, blockCount = 10L) { lengths[it] }
        assertEquals(AnnotationResolution.Resolved, first.resolution)
        assertNull(first.reason)
        assertEquals(first, afterReflow)
        assertEquals(saved.startOrdinal, afterReflow.annotation.startOrdinal)
        assertEquals(saved.startUtf16Offset, afterReflow.annotation.startUtf16Offset)
        assertEquals(saved.endOrdinal, afterReflow.annotation.endOrdinal)
        assertEquals(saved.endUtf16Offset, afterReflow.annotation.endUtf16Offset)
        assertEquals("Keep my note", afterReflow.annotation.note)

        val outOfBounds = resolveAnnotationInDocument(saved, currentRevisionId = 7L, blockCount = 10L) { 1L }
        assertEquals(AnnotationResolution.Unresolved, outOfBounds.resolution)
        assertEquals(AnnotationUnresolvedReason.OutOfBounds, outOfBounds.reason)

        val changedRevision = resolveAnnotationInDocument(saved, currentRevisionId = 8L, blockCount = 10L) { lengths[it] }
        assertEquals(AnnotationResolution.Unresolved, changedRevision.resolution)
        assertEquals(AnnotationUnresolvedReason.RevisionChanged, changedRevision.reason)
        assertEquals("Keep my note", changedRevision.annotation.note)

        val invalidLibrary = JournalLibrary(
            annotations = listOf(saved.copy(startUtf16Offset = -1L)),
        )
        val invalid = resolveAnnotation(invalidLibrary.annotations.single(), currentRevisionId = 7L)
        assertEquals(AnnotationResolution.Unresolved, invalid.resolution)
        assertEquals(AnnotationUnresolvedReason.InvalidRange, invalid.reason)
    }

    @Test
    fun migrationPreservesExistingDataAndDropsLegacyProse() {
        val existingBookmark = bookmark(note = "Existing bookmark note")
        val existingAnnotation = annotation(id = "a-old", note = "Old note")
        val library = JournalLibrary(
            annotations = listOf(existingAnnotation),
            bookmarks = listOf(existingBookmark),
        )
        val legacy = listOf(
            LegacyAnnotationRecord(
                id = "a-legacy",
                workId = "work:a",
                revisionId = 7L,
                startOrdinal = 4L,
                startUtf16Offset = 1L,
                endOrdinal = 5L,
                endUtf16Offset = 2L,
                color = "plum",
                tag = "migrated",
                note = "Migrated note",
                excerpt = "COPIED_PROSE_SECRET",
                createdAt = 50L,
                updatedAt = 60L,
            ),
            LegacyAnnotationRecord(
                id = "a-old",
                workId = "work:a",
                revisionId = 7L,
                startOrdinal = 1L,
                startUtf16Offset = 0L,
                endOrdinal = 1L,
                endUtf16Offset = 4L,
                color = "amber",
                note = "Should not overwrite",
                excerpt = "DUPLICATE_PROSE_SECRET",
            ),
            LegacyAnnotationRecord(
                id = "a-invalid",
                workId = "work:a",
                revisionId = 7L,
                startOrdinal = 3L,
                startUtf16Offset = 0L,
                endOrdinal = 1L,
                endUtf16Offset = 0L,
                color = "amber",
                note = "Invalid range",
            ),
        )

        val result = migrateLegacyAnnotations(library, legacy)
        assertEquals(1, result.migratedCount)
        assertEquals(2, result.skippedCount)
        assertEquals(2, result.droppedProseCount)
        assertEquals(listOf("a-old", "a-legacy"), result.library.annotations.map { it.id })
        assertEquals("Old note", result.library.annotations.first().note)
        assertEquals("Migrated note", result.library.annotations.last().note)
        assertEquals("migrated", result.library.annotations.last().tag)
        assertEquals(listOf(existingBookmark), result.library.bookmarks)
        assertEquals("Existing bookmark note", result.library.bookmarks.single().note)

        val export = buildJournalExport(result.library, mapOf("work:a" to JournalWorkMeta.from(work())))
        assertTrue(export is JournalExportResult.Completed)
        val json = (export as JournalExportResult.Completed).document.json
        assertFalse(json.contains("COPIED_PROSE_SECRET"))
        assertFalse(json.contains("DUPLICATE_PROSE_SECRET"))
    }

    @Test
    fun journalAggregatesAndSearchesNotesAndBookmarkMetadataByWorkAndSeries() {
        val saga = JournalSeriesMeta("series:1", "Saga One")
        val works = mapOf(
            "work:a" to JournalWorkMeta.from(work("work:a", "Work A", "Author A"), saga),
            "work:b" to JournalWorkMeta.from(work("work:b", "Work B", "Author B"), saga),
            "work:c" to JournalWorkMeta.from(work("work:c", "Work C", "Author C")),
        )
        val library = JournalLibrary(
            annotations = listOf(
                annotation(id = "a1", workId = "work:a", note = "The river crossing"),
                annotation(id = "b1", workId = "work:b", note = "A quiet ending", tag = "ending"),
            ),
            bookmarks = listOf(
                bookmark(id = 1L, workId = "work:a", note = "Bookmark note on A"),
                bookmark(id = 2L, workId = "work:c", note = "Standalone bookmark note"),
            ),
        )
        val entries = buildJournalEntries(library, works)
        assertEquals(4, entries.size)
        assertEquals(2, entries.count { it.kind == JournalEntryKind.Highlight })
        assertEquals(2, entries.count { it.kind == JournalEntryKind.Bookmark })

        assertTrue(searchJournalEntries(entries, JournalSearchQuery(text = "river")).any { it.id == "a1" })
        assertTrue(searchJournalEntries(entries, JournalSearchQuery(text = "Bookmark note")).any { it.id == "1" })
        assertTrue(searchJournalEntries(entries, JournalSearchQuery(text = "Saga One")).all { it.seriesId == "series:1" })
        assertTrue(searchJournalEntries(entries, JournalSearchQuery(text = "SOURCE_SNIPPET_SECRET")).isEmpty())
        assertTrue(searchJournalEntries(entries, JournalSearchQuery(text = "SOURCE_LEAD_SECRET")).isEmpty())
        assertTrue(searchJournalEntries(entries, JournalSearchQuery(tag = "ending")).map { it.id }.containsAll(listOf("b1")))
        assertEquals(
            setOf("a1", "b1", "1"),
            searchJournalEntries(entries, JournalSearchQuery(seriesId = "series:1")).map { it.id }.toSet(),
        )

        val byWork = aggregateJournalByWork(entries)
        assertEquals(listOf("work:a", "work:b", "work:c"), byWork.map { it.workId })
        val workA = byWork.first()
        assertEquals(1, workA.annotationCount)
        assertEquals(1, workA.bookmarkCount)
        assertEquals(2, workA.noteCount)
        assertEquals("Saga One", workA.seriesTitle)

        val bySeries = aggregateJournalBySeries(entries)
        assertEquals(2, bySeries.size)
        assertEquals("Saga One", bySeries.first().seriesTitle)
        assertEquals(listOf("work:a", "work:b"), bySeries.first().works.map { it.workId })
        assertNull(bySeries.last().seriesId)
        assertEquals(listOf("work:c"), bySeries.last().works.map { it.workId })

        val changedRevisionWorks = works.mapValues { (key, meta) ->
            if (key == "work:a") meta.copy(revisionId = 8L) else meta
        }
        val unresolvedA = buildJournalEntries(library, changedRevisionWorks)
            .filter { it.workId == "work:a" }
        assertEquals(2, unresolvedA.size)
        assertTrue(unresolvedA.all { !it.resolved })
        assertTrue(unresolvedA.all { it.unresolvedReason == AnnotationUnresolvedReason.RevisionChanged })
        assertTrue(unresolvedA.all { it.userNote != null })
    }

    @Test
    fun exportPreviewAndBuilderAllowlistLocationsAndUserNotesOnly() {
        val works = mapOf(
            "work:a" to JournalWorkMeta.from(work("work:a", "Work A", "Author A"), JournalSeriesMeta("series:1", "Saga")),
            "work:private" to JournalWorkMeta.from(work("work:private", "Private Work", "Author P")),
        )
        val library = JournalLibrary(
            annotations = listOf(
                annotation(id = "a1", workId = "work:a", note = "User note here"),
                annotation(id = "p1", workId = "work:private", note = "PRIVATE_NOTE_SECRET"),
            ),
            bookmarks = listOf(
                bookmark(id = 1L, workId = "work:a", note = "Bookmark note", snippet = "SOURCE_SNIPPET_SECRET", lead = "SOURCE_LEAD_SECRET"),
            ),
        )
        val before = library
        val preview = previewJournalExport(library, works, permittedWorkIds = setOf("work:a"))
        assertEquals(before, library)
        assertEquals(2, preview.entries.size)
        assertEquals(1, preview.annotationCount)
        assertEquals(1, preview.bookmarkCount)
        assertEquals(2, preview.noteCount)
        assertEquals(1, preview.workCount)
        assertEquals(1, preview.seriesCount)
        assertEquals(1, preview.excludedCount)
        assertFalse(preview.sourceExcerptsIncluded)
        assertFalse(preview.credentialsIncluded)
        assertFalse(preview.privateFeedsIncluded)
        assertTrue(preview.entries.all { it.workId == "work:a" })

        val result = buildJournalExport(library, works, permittedWorkIds = setOf("work:a"))
        assertTrue(result is JournalExportResult.Completed)
        val document = (result as JournalExportResult.Completed).document
        assertEquals(preview, document.preview)
        assertTrue(document.json.contains("\"note\":\"User note here\""))
        assertTrue(document.json.contains("\"note\":\"Bookmark note\""))
        assertTrue(document.json.contains("\"startOrdinal\":1"))
        assertTrue(document.json.contains("\"startUtf16Offset\":2"))
        assertTrue(document.json.contains("\"sourceExcerptsIncluded\":false"))
        assertTrue(document.json.contains("\"credentialsIncluded\":false"))
        assertTrue(document.json.contains("\"privateFeedsIncluded\":false"))
        assertFalse(document.json.contains("SOURCE_SNIPPET_SECRET"))
        assertFalse(document.json.contains("SOURCE_LEAD_SECRET"))
        assertFalse(document.json.contains("PRIVATE_NOTE_SECRET"))
        assertFalse(document.json.contains("work:private"))
        assertFalse(document.json.contains("textHash"))

        val invalidLibrary = library.copy(
            annotations = library.annotations + annotation(id = "bad", workId = "work:a", startOffset = -1L),
        )
        val previewWithInvalid = previewJournalExport(invalidLibrary, works, permittedWorkIds = setOf("work:a"))
        assertEquals(2, previewWithInvalid.entries.size)
        assertEquals(2, previewWithInvalid.excludedCount)
    }

    @Test
    fun exportCancellationReturnsNoPartialDocument() {
        val works = mapOf("work:a" to JournalWorkMeta.from(work()))
        val library = JournalLibrary(
            annotations = listOf(
                annotation(id = "a1", note = "First note"),
                annotation(id = "a2", note = "Second note"),
            ),
            bookmarks = listOf(bookmark(note = "Bookmark note")),
        )

        assertEquals(
            JournalExportResult.Cancelled,
            buildJournalExport(library, works, isCancelled = { true }),
        )

        var checks = 0
        val midLoop = buildJournalExport(
            library,
            works,
            isCancelled = {
                checks += 1
                checks >= 2
            },
        )
        assertEquals(JournalExportResult.Cancelled, midLoop)

        val completed = buildJournalExport(library, works, isCancelled = { false })
        assertTrue(completed is JournalExportResult.Completed)
        assertEquals(3, (completed as JournalExportResult.Completed).document.preview.entries.size)
        assertEquals(3, completed.document.preview.noteCount)
    }

    @Test
    fun deletionRemovesEntriesFromSearchGroupsAndExportButKeepsOtherNotes() {
        val works = mapOf("work:a" to JournalWorkMeta.from(work()))
        val library = JournalLibrary(
            annotations = listOf(annotation(id = "a1", note = "Delete my highlight note")),
            bookmarks = listOf(bookmark(id = 1L, note = "Keep bookmark note")),
        )
        val afterDeleteAnnotation = deleteAnnotation(library, "a1")
        val entriesAfterAnnotationDelete = buildJournalEntries(afterDeleteAnnotation, works)
        assertEquals(1, entriesAfterAnnotationDelete.size)
        assertEquals(JournalEntryKind.Bookmark, entriesAfterAnnotationDelete.single().kind)
        assertTrue(searchJournalEntries(entriesAfterAnnotationDelete, JournalSearchQuery(text = "highlight")).isEmpty())
        assertEquals("Keep bookmark note", entriesAfterAnnotationDelete.single().userNote)

        val afterDeleteBookmark = deleteBookmark(afterDeleteAnnotation, 1L)
        val entriesAfterBookmarkDelete = buildJournalEntries(afterDeleteBookmark, works)
        assertTrue(entriesAfterBookmarkDelete.isEmpty())
        assertTrue(aggregateJournalByWork(entriesAfterBookmarkDelete).isEmpty())
        assertTrue(aggregateJournalBySeries(entriesAfterBookmarkDelete).isEmpty())
        val export = buildJournalExport(afterDeleteBookmark, works)
        assertTrue(export is JournalExportResult.Completed)
        val preview = (export as JournalExportResult.Completed).document.preview
        assertEquals(0, preview.annotationCount)
        assertEquals(0, preview.bookmarkCount)
        assertEquals(0, preview.noteCount)
    }
}
