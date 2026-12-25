package com.litapp.core

import com.litapp.data.Anchor
import com.litapp.data.Located
import com.litapp.data.ReadingEstimate
import com.litapp.data.ReadingStateRow
import com.litapp.data.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingResumePolicyTest {

    private fun work(
        id: String = "lit:a",
        title: String = "Story A",
        author: String = "Author A",
        revisionId: Long = 2,
        blockCount: Long = 10,
    ) = Work(
        id = id,
        coverKey = id,
        title = title,
        author = author,
        category = "Romance",
        contentType = "story",
        wordCount = 2200,
        blockCount = blockCount,
        chapterCount = 1,
        revisionId = revisionId,
    )

    private fun state(
        workId: String = "lit:a",
        status: String? = null,
        source: String? = null,
        markUpdatedAt: Long? = null,
        positionUpdatedAt: Long? = 100,
        positionOrdinal: Long? = 4,
        positionBlockCount: Long? = 10,
    ) = ReadingStateRow(
        workId = workId,
        status = status,
        source = source,
        markUpdatedAt = markUpdatedAt,
        positionUpdatedAt = positionUpdatedAt,
        positionOrdinal = positionOrdinal,
        positionBlockCount = positionBlockCount,
    )

    private fun anchor(
        revisionId: Long = 2,
        ordinal: Long = 4,
        offset: Long = 7,
    ) = Anchor(
        revisionId = revisionId,
        ordinal = ordinal,
        textHash = "hash",
        utf16Offset = offset,
        lead = "Lead",
    )

    private fun located(
        ordinal: Long = 4,
        offset: Long = 7,
        resolution: String = "exact",
    ) = Located(ordinal = ordinal, offset = offset, resolution = resolution, blockLength = 100)

    private fun position(
        revisionId: Long = 2,
        ordinal: Long = 4,
        offset: Long = 7,
        updatedAt: Long? = 100,
        intentional: Boolean = true,
        relocated: Boolean = false,
        savedRevisionId: Long? = revisionId,
    ) = ResumePosition(
        revisionId = revisionId,
        ordinal = ordinal,
        utf16Offset = offset,
        updatedAt = updatedAt,
        intentional = intentional,
        relocated = relocated,
        savedRevisionId = savedRevisionId,
    )

    private fun resumableEntry(workId: String) = ReadingResumeEntry(
        workId = workId,
        title = "Title $workId",
        author = "Author",
        status = com.litapp.data.ReadingStatus.InProgress,
        passage = ResumePosition(revisionId = 1, ordinal = 2, utf16Offset = 0),
        progressPercent = 30,
        remainingMinutes = 5,
        partialIncomplete = false,
        fallback = ResumeFallback.None,
        fallbackMessage = null,
        decision = ResumeDecision.OpenPassage,
        resumeLabel = RESUME_LABEL,
    )

    @Test
    fun buildsReadyEntryWithSupportedProgressAndRemainingTime() {
        val mapped = resumePositionFromAnchor(
            anchor = anchor(revisionId = 2, ordinal = 4, offset = 7),
            located = located(ordinal = 4, offset = 7, resolution = "exact"),
            currentRevisionId = 2,
            updatedAt = 50,
        )
        assertNotNull(mapped)
        assertEquals(2L, mapped!!.revisionId)
        assertEquals(4L, mapped.ordinal)
        assertEquals(7L, mapped.utf16Offset)
        assertFalse(mapped.relocated)
        assertEquals(2L, mapped.savedRevisionId)

        val entry = readingResumeEntry(
            work = work(),
            state = state(positionUpdatedAt = 50, positionOrdinal = 4, positionBlockCount = 10),
            position = mapped,
            estimate = ReadingEstimate(totalMinutes = 10, remainingMinutes = 5),
        )
        assertNotNull(entry)
        entry!!
        assertEquals("lit:a", entry.workId)
        assertEquals("Story A", entry.title)
        assertEquals("Author A", entry.author)
        assertEquals(com.litapp.data.ReadingStatus.InProgress, entry.status)
        assertEquals(ResumeFallback.None, entry.fallback)
        assertNull(entry.fallbackMessage)
        assertEquals(ResumeDecision.OpenPassage, entry.decision)
        assertEquals("Resume", entry.resumeLabel)
        assertTrue(entry.resumable)
        assertEquals(4L, entry.passage!!.ordinal)
        assertEquals(7L, entry.passage!!.utf16Offset)
        assertEquals(50, entry.progressPercent)
        assertEquals(5, entry.remainingMinutes)
        assertFalse(entry.partialIncomplete)
    }

    @Test
    fun progressAndRemainingTimeAreOmittedWhenUnsupported() {
        val partial = readingResumeEntry(
            work = work(),
            state = state(),
            position = position(),
            estimate = ReadingEstimate(totalMinutes = 10, remainingMinutes = 5),
            partialIncomplete = true,
        )!!
        assertNull(partial.progressPercent)
        assertNull(partial.remainingMinutes)
        assertEquals(ResumeDecision.OpenPassage, partial.decision)

        val noRemaining = readingResumeEntry(
            work = work(),
            state = state(),
            position = position(),
            estimate = ReadingEstimate(totalMinutes = 10, remainingMinutes = null),
        )!!
        assertEquals(50, noRemaining.progressPercent)
        assertNull(noRemaining.remainingMinutes)

        val unknownBlockCount = readingResumeEntry(
            work = work(blockCount = 0L),
            state = state(positionBlockCount = 0L),
            position = position(ordinal = 2),
            estimate = ReadingEstimate(totalMinutes = 10, remainingMinutes = 5),
        )!!
        assertNull(unknownBlockCount.progressPercent)
        assertNull(unknownBlockCount.remainingMinutes)
        assertEquals(ResumeDecision.OpenPassage, unknownBlockCount.decision)

        val lastParagraph = readingResumeEntry(
            work = work(blockCount = 10L),
            state = state(positionOrdinal = 9, positionBlockCount = 10),
            position = position(ordinal = 9),
            estimate = ReadingEstimate(totalMinutes = 10, remainingMinutes = 0),
        )!!
        assertEquals(100, lastParagraph.progressPercent)
        assertEquals(0, lastParagraph.remainingMinutes)
    }

    @Test
    fun explicitUnreadWinsUntilNewerReadingResumes() {
        assertNull(
            readingResumeEntry(
                work = work(),
                state = state(
                    status = "unread",
                    source = "explicit",
                    markUpdatedAt = 200,
                    positionUpdatedAt = 100,
                ),
                position = position(),
            ),
        )
        val resumed = readingResumeEntry(
            work = work(),
            state = state(
                status = "unread",
                source = "explicit",
                markUpdatedAt = 200,
                positionUpdatedAt = 201,
            ),
            position = position(updatedAt = 201),
        )
        assertNotNull(resumed)
        assertEquals(com.litapp.data.ReadingStatus.InProgress, resumed!!.status)
    }

    @Test
    fun chooseLastIntentionalPassagePrefersLatestValidAndIgnoresAutoRestore() {
        val choice = chooseLastIntentionalPassage(
            currentRevisionId = 2,
            blockCount = 20,
            candidates = listOf(
                position(ordinal = 0, updatedAt = 500, intentional = false),
                position(ordinal = 5, offset = 3, updatedAt = 100),
                position(ordinal = 12, offset = 8, updatedAt = 200),
            ),
        )
        assertEquals(12L, choice.position!!.ordinal)
        assertEquals(8L, choice.position!!.utf16Offset)
        assertEquals(ResumeFallback.None, choice.fallback)
        assertNull(choice.message)

        val tie = chooseLastIntentionalPassage(
            currentRevisionId = 2,
            blockCount = 20,
            candidates = listOf(
                position(ordinal = 5, updatedAt = 100),
                position(ordinal = 6, updatedAt = 100),
            ),
        )
        assertEquals(6L, tie.position!!.ordinal)

        val empty = chooseLastIntentionalPassage(2, 20, emptyList())
        assertNull(empty.position)
        assertEquals(ResumeFallback.None, empty.fallback)
        assertNull(empty.message)
    }

    @Test
    fun reflowWithinSameRevisionKeepsLastIntentionalPassageAndProgress() {
        val mapped = resumePositionFromAnchor(
            anchor = anchor(revisionId = 2, ordinal = 2, offset = 1),
            located = located(ordinal = 5, offset = 4, resolution = "moved"),
            currentRevisionId = 2,
            updatedAt = 90,
        )!!
        assertTrue(mapped.relocated)
        assertEquals(2L, mapped.revisionId)
        assertEquals(5L, mapped.ordinal)
        assertEquals(2L, mapped.savedRevisionId)

        val choice = chooseLastIntentionalPassage(2, 10, listOf(mapped))
        assertEquals(5L, choice.position!!.ordinal)
        assertEquals(ResumeFallback.None, choice.fallback)

        val entry = readingResumeEntry(
            work = work(revisionId = 2, blockCount = 10),
            state = state(positionOrdinal = 5, positionBlockCount = 10),
            position = mapped,
            estimate = ReadingEstimate(totalMinutes = 10, remainingMinutes = 4),
        )!!
        assertEquals(60, entry.progressPercent)
        assertEquals(4, entry.remainingMinutes)
        assertEquals(ResumeFallback.None, entry.fallback)
    }

    @Test
    fun changedRevisionIsExplicitAndRecoveredWhenLocated() {
        val mapped = resumePositionFromAnchor(
            anchor = anchor(revisionId = 1, ordinal = 8, offset = 2),
            located = located(ordinal = 5, offset = 4, resolution = "moved"),
            currentRevisionId = 2,
            updatedAt = 90,
        )!!
        assertEquals(2L, mapped.revisionId)
        assertEquals(1L, mapped.savedRevisionId)
        assertTrue(mapped.relocated)

        val recovered = readingResumeEntry(
            work = work(revisionId = 2, blockCount = 10),
            state = state(positionOrdinal = 5, positionBlockCount = 10),
            position = mapped,
            estimate = ReadingEstimate(totalMinutes = 10, remainingMinutes = 4),
        )!!
        assertEquals(ResumeFallback.ChangedRevision, recovered.fallback)
        assertEquals(RESUME_REVISION_CHANGED_MESSAGE, recovered.fallbackMessage)
        assertEquals(ResumeDecision.OpenPassage, recovered.decision)
        assertEquals("Resume", recovered.resumeLabel)
        assertEquals(5L, recovered.passage!!.ordinal)
        assertNull(recovered.progressPercent)
        assertNull(recovered.remainingMinutes)

        val storedOnly = resumePositionFromAnchor(
            anchor = anchor(revisionId = 1, ordinal = 8, offset = 2),
            located = located(ordinal = 0, offset = 0, resolution = "not_found"),
            currentRevisionId = 2,
            updatedAt = 90,
        )!!
        assertEquals(1L, storedOnly.revisionId)
        assertFalse(storedOnly.relocated)
        val startOver = readingResumeEntry(
            work = work(revisionId = 2, blockCount = 10),
            state = state(positionOrdinal = 8, positionBlockCount = 10),
            position = storedOnly,
            estimate = ReadingEstimate(totalMinutes = 10, remainingMinutes = 4),
        )!!
        assertEquals(ResumeFallback.ChangedRevision, startOver.fallback)
        assertEquals(ResumeDecision.OpenStart, startOver.decision)
        assertEquals("Start from beginning", startOver.resumeLabel)
        assertNull(startOver.passage)
        assertNull(startOver.progressPercent)
        assertNull(startOver.remainingMinutes)
        assertTrue(startOver.resumable)
    }

    @Test
    fun deletedAndUnavailableItemsAreExcludedWithClearFallbacks() {
        val deleted = readingResumeEntry(
            work = work(id = "lit:gone"),
            state = state(workId = "lit:gone"),
            position = position(),
            availability = ResumeWorkAvailability.Deleted,
        )!!
        assertEquals(ResumeFallback.Deleted, deleted.fallback)
        assertEquals(RESUME_DELETED_MESSAGE, deleted.fallbackMessage)
        assertEquals(ResumeDecision.Unavailable, deleted.decision)
        assertEquals("Unavailable", deleted.resumeLabel)
        assertFalse(deleted.resumable)
        assertNull(deleted.progressPercent)
        assertNull(deleted.remainingMinutes)

        val unavailable = readingResumeEntry(
            work = null,
            state = state(workId = "lit:lost"),
            position = position(),
            availability = ResumeWorkAvailability.Unavailable,
            fallbackTitle = "Lost Story",
        )!!
        assertEquals(ResumeFallback.Unavailable, unavailable.fallback)
        assertEquals(RESUME_UNAVAILABLE_MESSAGE, unavailable.fallbackMessage)
        assertEquals(ResumeDecision.Unavailable, unavailable.decision)
        assertEquals("Lost Story", unavailable.title)

        val missingPosition = readingResumeEntry(
            work = work(id = "lit:no-pos"),
            state = state(workId = "lit:no-pos"),
            position = null,
        )!!
        assertEquals(ResumeFallback.Unavailable, missingPosition.fallback)
        assertEquals(ResumeDecision.Unavailable, missingPosition.decision)
        assertFalse(missingPosition.resumable)

        val ready = resumableEntry("lit:ok")
        val model = buildReadingResumeModel(
            localQueueIds = listOf("lit:gone", "lit:ok", "lit:gone"),
            localHistoryIds = listOf("lit:lost", "lit:no-pos", "lit:ok", "lit:private"),
            entriesByWorkId = mapOf(
                "lit:gone" to deleted,
                "lit:lost" to unavailable,
                "lit:no-pos" to missingPosition,
                "lit:ok" to ready,
                "lit:private" to resumableEntry("lit:private"),
            ),
        )
        assertEquals(listOf("lit:ok", "lit:private"), model.entries.map { it.workId })
        assertEquals(
            listOf("lit:gone", "lit:lost", "lit:no-pos"),
            model.excluded.map { it.workId },
        )
        assertEquals(
            listOf(ResumeFallback.Deleted, ResumeFallback.Unavailable, ResumeFallback.Unavailable),
            model.excluded.map { it.fallback },
        )
        assertTrue(model.excluded.all { it.message.isNotBlank() })
    }

    @Test
    fun modelOrdersQueueThenHistoryUniqueAndIgnoresNonLocalEntries() {
        val entries = listOf("lit:q1", "lit:q2", "lit:h1", "lit:h2", "lit:website")
            .associateWith { resumableEntry(it) }
        val model = buildReadingResumeModel(
            localQueueIds = listOf("lit:q1", "lit:q2", "lit:q1", ""),
            localHistoryIds = listOf("lit:h1", "lit:q2", "lit:h2"),
            entriesByWorkId = entries,
        )
        assertEquals(
            listOf("lit:q1", "lit:q2", "lit:h1", "lit:h2"),
            model.entries.map { it.workId },
        )
        assertEquals(model.entries.size, model.entries.map { it.workId }.distinct().size)
        assertTrue(model.excluded.isEmpty())
    }

    @Test
    fun nonLocalEntriesAndNonProgressStatesNeverEnterResumeModel() {
        val notInProgress = resumableEntry("lit:done").copy(
            status = com.litapp.data.ReadingStatus.Completed,
        )
        val model = buildReadingResumeModel(
            localQueueIds = listOf("lit:q1"),
            localHistoryIds = listOf("lit:done"),
            entriesByWorkId = mapOf(
                "lit:q1" to resumableEntry("lit:q1"),
                "lit:done" to notInProgress,
                "lit:website" to resumableEntry("lit:website"),
            ),
        )
        assertEquals(listOf("lit:q1"), model.entries.map { it.workId })
        assertTrue(model.excluded.isEmpty())
    }

    @Test
    fun builderReturnsNullWhenNotInProgressAndStateFallbackPositionWorks() {
        assertNull(
            readingResumeEntry(
                work = work(),
                state = state(positionUpdatedAt = null, positionOrdinal = null, positionBlockCount = null),
                position = position(),
            ),
        )
        assertNull(
            readingResumeEntry(
                work = work(),
                state = state(status = "completed", source = "explicit", markUpdatedAt = 50),
                position = position(),
            ),
        )
        val fromState = resumePositionFromState(
            state = state(workId = "lit:a", positionOrdinal = 3, positionUpdatedAt = 99),
            revisionId = 5,
        )!!
        assertEquals(5L, fromState.revisionId)
        assertEquals(3L, fromState.ordinal)
        assertEquals(0L, fromState.utf16Offset)
        assertEquals(99L, fromState.updatedAt)
        assertTrue(fromState.intentional)
        assertEquals(5L, fromState.savedRevisionId)
        assertNull(resumePositionFromState(null, 5))
    }

    @Test
    fun outOfRangePassageIsUnavailableWithExplicitFallback() {
        val entry = readingResumeEntry(
            work = work(revisionId = 2, blockCount = 10),
            state = state(positionOrdinal = 99, positionBlockCount = 10),
            position = position(revisionId = 2, ordinal = 99),
        )!!
        assertEquals(ResumeFallback.Unavailable, entry.fallback)
        assertEquals(RESUME_POSITION_UNAVAILABLE_MESSAGE, entry.fallbackMessage)
        assertEquals(ResumeDecision.Unavailable, entry.decision)
        assertNull(entry.passage)
        assertNull(entry.progressPercent)
        assertNull(entry.remainingMinutes)
    }
}
