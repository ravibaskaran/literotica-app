package com.litapp.core

import com.litapp.data.ReadingQueueItem
import com.litapp.data.ReadingStatus
import com.litapp.data.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryQueuePolicyTest {

    private fun work(
        id: String,
        title: String = "Title $id",
        author: String = "Author",
        contentType: String = "story",
    ) = Work(
        id = id,
        coverKey = id,
        title = title,
        author = author,
        category = "Romance",
        contentType = contentType,
        wordCount = 2200,
        blockCount = 10,
        chapterCount = 1,
        revisionId = 1,
    )

    private fun queueItem(
        workId: String,
        position: Long,
        title: String = "Queued $workId",
        author: String = "Author",
        contentType: String = "story",
        addedAt: Long = position,
        updatedAt: Long = 1,
    ) = ReadingQueueItem(
        workId = workId,
        slug = workId.removePrefix("lit:"),
        title = title,
        author = author,
        category = "Romance",
        contentType = contentType,
        position = position,
        addedAt = addedAt,
        updatedAt = updatedAt,
    )

    private fun resumeEntry(
        workId: String,
        title: String = "Resume $workId",
        author: String = "Author",
        decision: ResumeDecision = ResumeDecision.OpenPassage,
    ) = ReadingResumeEntry(
        workId = workId,
        title = title,
        author = author,
        status = ReadingStatus.InProgress,
        passage = if (decision == ResumeDecision.Unavailable) null else ResumePosition(1, 2, 0),
        progressPercent = 30,
        remainingMinutes = 5,
        partialIncomplete = false,
        fallback = if (decision == ResumeDecision.Unavailable) ResumeFallback.Unavailable else ResumeFallback.None,
        fallbackMessage = if (decision == ResumeDecision.Unavailable) RESUME_UNAVAILABLE_MESSAGE else null,
        decision = decision,
        resumeLabel = if (decision == ResumeDecision.Unavailable) RESUME_UNAVAILABLE_LABEL else RESUME_LABEL,
    )

    @Test
    fun emptyLibraryReturnsFiveOrderedSectionsWithHonestEmptyStates() {
        val sections = buildLibraryShelfSections()
        assertEquals(
            listOf(
                LibraryShelfKind.Resume,
                LibraryShelfKind.UpNext,
                LibraryShelfKind.InProgress,
                LibraryShelfKind.SavedNotStarted,
                LibraryShelfKind.Completed,
            ),
            sections.map { it.kind },
        )
        assertEquals(
            listOf(
                LIBRARY_RESUME_EMPTY,
                LIBRARY_UP_NEXT_EMPTY,
                LIBRARY_IN_PROGRESS_EMPTY,
                LIBRARY_SAVED_NOT_STARTED_EMPTY,
                LIBRARY_COMPLETED_EMPTY,
            ),
            sections.map { it.emptyMessage },
        )
        assertTrue(sections.all { it.items.isEmpty() })
        assertTrue(sections.all { it.title == it.kind.title })
        assertTrue(sections.all { !it.emptyMessage.isNullOrBlank() })
    }

    @Test
    fun populatedSectionsClearTheirEmptyMessage() {
        val sections = buildLibraryShelfSections(
            works = listOf(work("lit:r"), work("lit:q"), work("lit:p"), work("lit:s"), work("lit:c")),
            saved = listOf(work("lit:s")),
            queue = listOf(queueItem("lit:q", 1)),
            history = listOf(work("lit:p"), work("lit:c")),
            resumeEntries = listOf(resumeEntry("lit:r")),
            statusForWorkId = { id ->
                when (id) {
                    "lit:r", "lit:p" -> ReadingStatus.InProgress
                    "lit:q", "lit:s" -> ReadingStatus.Unread
                    "lit:c" -> ReadingStatus.Completed
                    else -> ReadingStatus.Unread
                }
            },
        )
        assertTrue(sections.all { it.items.isNotEmpty() })
        assertTrue(sections.all { it.emptyMessage == null })
    }

    @Test
    fun dedupesWorksAcrossSectionsWithResumeThenQueueThenProgressPrecedence() {
        val sections = buildLibraryShelfSections(
            works = listOf(work("lit:r"), work("lit:q"), work("lit:p"), work("lit:s"), work("lit:c")),
            saved = listOf(work("lit:s")),
            queue = listOf(queueItem("lit:r", 1), queueItem("lit:q", 2)),
            history = listOf(work("lit:p"), work("lit:c"), work("lit:r")),
            resumeEntries = listOf(resumeEntry("lit:r")),
            statusForWorkId = { id ->
                when (id) {
                    "lit:r", "lit:q", "lit:p" -> ReadingStatus.InProgress
                    "lit:s" -> ReadingStatus.Unread
                    "lit:c" -> ReadingStatus.Completed
                    else -> ReadingStatus.Unread
                }
            },
        )
        val byKind = sections.associateBy { it.kind }
        assertEquals(listOf("lit:r"), byKind.getValue(LibraryShelfKind.Resume).items.map { it.workId })
        assertEquals(listOf("lit:q"), byKind.getValue(LibraryShelfKind.UpNext).items.map { it.workId })
        assertEquals(listOf("lit:p"), byKind.getValue(LibraryShelfKind.InProgress).items.map { it.workId })
        assertEquals(listOf("lit:s"), byKind.getValue(LibraryShelfKind.SavedNotStarted).items.map { it.workId })
        assertEquals(listOf("lit:c"), byKind.getValue(LibraryShelfKind.Completed).items.map { it.workId })
        val allIds = sections.flatMap { section -> section.items.map { it.workId } }
        assertEquals(allIds.size, allIds.distinct().size)
        assertEquals(setOf("lit:r", "lit:q", "lit:p", "lit:s", "lit:c"), allIds.toSet())
    }

    @Test
    fun queueOrderIsDeterministicAndSkipsCompletedAndDeferredMedia() {
        val queue = listOf(
            queueItem("lit:qB", position = 2, addedAt = 2),
            queueItem("lit:qA", position = 1, addedAt = 5),
            queueItem("lit:qC", position = 1, addedAt = 1),
            queueItem("lit:qC", position = 1, addedAt = 1, title = "Duplicate"),
            queueItem("lit:qDone", position = 3, addedAt = 3),
            queueItem("lit:qAudio", position = 4, addedAt = 4, contentType = "audio"),
        )
        val sections = buildLibraryShelfSections(
            queue = queue,
            statusForWorkId = { id ->
                if (id == "lit:qDone") ReadingStatus.Completed else ReadingStatus.Unread
            },
        )
        val byKind = sections.associateBy { it.kind }
        val upNext = byKind.getValue(LibraryShelfKind.UpNext)
        assertEquals(listOf("lit:qC", "lit:qA", "lit:qB"), upNext.items.map { it.workId })
        assertEquals(listOf(1L, 2L, 3L), upNext.items.map { it.queuePosition })
        assertEquals("Queued lit:qC", upNext.items.first().title)
        assertTrue(upNext.items.all { it.queued })
        assertEquals(listOf("lit:qDone"), byKind.getValue(LibraryShelfKind.Completed).items.map { it.workId })
        val allIds = sections.flatMap { section -> section.items.map { it.workId } }
        assertFalse("lit:qAudio" in allIds)
        assertEquals(allIds.size, allIds.distinct().size)
    }

    @Test
    fun resumeSectionUsesFirstResumableEntryAndSkipsUnavailable() {
        val sections = buildLibraryShelfSections(
            works = listOf(work("lit:r2"), work("lit:r3")),
            resumeEntries = listOf(
                resumeEntry("lit:u", decision = ResumeDecision.Unavailable),
                resumeEntry("lit:r2"),
                resumeEntry("lit:r3"),
            ),
            statusForWorkId = { id ->
                when (id) {
                    "lit:r2", "lit:r3" -> ReadingStatus.InProgress
                    else -> ReadingStatus.Unread
                }
            },
        )
        val byKind = sections.associateBy { it.kind }
        val resume = byKind.getValue(LibraryShelfKind.Resume)
        assertEquals(listOf("lit:r2"), resume.items.map { it.workId })
        assertEquals(ResumeDecision.OpenPassage, resume.items.first().resume!!.decision)
        assertEquals("Resume", resume.items.first().resume!!.resumeLabel)
        assertEquals(
            listOf("lit:r3"),
            byKind.getValue(LibraryShelfKind.InProgress).items.map { it.workId },
        )
        val allIds = sections.flatMap { section -> section.items.map { it.workId } }
        assertFalse("lit:u" in allIds)
    }

    @Test
    fun savedNotStartedIncludesSavedAndOfflineUnreadOnlyInDeterministicOrder() {
        val s2 = work("lit:s2", title = "Zeta")
        val s1 = work("lit:s1", title = "Beta")
        val o1 = work("lit:o1", title = "Alpha")
        val sections = buildLibraryShelfSections(
            works = listOf(work("lit:done"), work("lit:progress")),
            saved = listOf(s2, s1),
            offline = listOf(o1, s1),
            history = listOf(work("lit:done"), work("lit:progress")),
            statusForWorkId = { id ->
                when (id) {
                    "lit:s2", "lit:s1", "lit:o1" -> ReadingStatus.Unread
                    "lit:done" -> ReadingStatus.Completed
                    "lit:progress" -> ReadingStatus.InProgress
                    else -> ReadingStatus.Unread
                }
            },
        )
        val byKind = sections.associateBy { it.kind }
        val savedSection = byKind.getValue(LibraryShelfKind.SavedNotStarted)
        assertEquals(listOf("lit:s2", "lit:s1", "lit:o1"), savedSection.items.map { it.workId })
        assertFalse(savedSection.items.first().savedOffline)
        assertTrue(savedSection.items[1].savedOffline)
        assertTrue(savedSection.items[2].savedOffline)
        assertEquals(
            listOf("lit:progress"),
            byKind.getValue(LibraryShelfKind.InProgress).items.map { it.workId },
        )
        assertEquals(
            listOf("lit:done"),
            byKind.getValue(LibraryShelfKind.Completed).items.map { it.workId },
        )
    }

    @Test
    fun inProgressAndCompletedOrderByHistoryThenTitleThenWorkId() {
        val pA = work("lit:pA", title = "Alpha")
        val pB = work("lit:pB", title = "Beta")
        val pC = work("lit:pC", title = "Gamma")
        val cA = work("lit:cA", title = "Alpha")
        val cB = work("lit:cB", title = "Beta")
        val sections = buildLibraryShelfSections(
            works = listOf(pC, pA, cB, pB, cA),
            history = listOf(pB, cB),
            statusForWorkId = { id ->
                when (id) {
                    "lit:pA", "lit:pB", "lit:pC" -> ReadingStatus.InProgress
                    "lit:cA", "lit:cB" -> ReadingStatus.Completed
                    else -> ReadingStatus.Unread
                }
            },
        )
        val byKind = sections.associateBy { it.kind }
        assertEquals(
            listOf("lit:pB", "lit:pA", "lit:pC"),
            byKind.getValue(LibraryShelfKind.InProgress).items.map { it.workId },
        )
        assertEquals(
            listOf("lit:cB", "lit:cA"),
            byKind.getValue(LibraryShelfKind.Completed).items.map { it.workId },
        )
    }

    @Test
    fun deferredMediaIsExcludedFromEveryShelf() {
        val audio = work("lit:audio", contentType = "audio")
        val poetry = work("lit:poetry", contentType = "poetry")
        val story = work("lit:story")
        val sections = buildLibraryShelfSections(
            works = listOf(audio, poetry, story),
            saved = listOf(story),
            queue = listOf(queueItem("lit:queuedAudio", 1, contentType = "audio")),
            resumeEntries = listOf(resumeEntry("lit:audio")),
            statusForWorkId = { id ->
                when (id) {
                    "lit:audio" -> ReadingStatus.InProgress
                    "lit:poetry" -> ReadingStatus.Completed
                    else -> ReadingStatus.Unread
                }
            },
        )
        val allIds = sections.flatMap { section -> section.items.map { it.workId } }
        assertFalse("lit:audio" in allIds)
        assertFalse("lit:poetry" in allIds)
        assertFalse("lit:queuedAudio" in allIds)
        assertEquals(listOf("lit:story"), allIds)
    }

    @Test
    fun moveQueueItemReordersAndNormalizesPositionsPersistently() {
        val original = listOf(
            queueItem("lit:a", position = 1, title = "A"),
            queueItem("lit:b", position = 2, title = "B"),
            queueItem("lit:c", position = 3, title = "C"),
        )
        val moved = moveQueueItem(original, "lit:b", -1)
        assertTrue(moved.changed)
        assertEquals(listOf("lit:b", "lit:a", "lit:c"), moved.items.map { it.workId })
        assertEquals(listOf(1L, 2L, 3L), moved.items.map { it.position })
        assertEquals("B", moved.items.first().title)
        assertEquals(3, original.size)

        val down = moveQueueItem(moved.items, "lit:a", 1)
        assertTrue(down.changed)
        assertEquals(listOf("lit:b", "lit:c", "lit:a"), down.items.map { it.workId })
        assertEquals(listOf(1L, 2L, 3L), down.items.map { it.position })

        val boundary = moveQueueItem(down.items, "lit:a", 1)
        assertFalse(boundary.changed)
        assertEquals(down.items, boundary.items)

        val invalidDirection = moveQueueItem(down.items, "lit:b", 0)
        assertFalse(invalidDirection.changed)

        val missing = moveQueueItem(down.items, "lit:missing", -1)
        assertFalse(missing.changed)

        val normalized = moveQueueItem(
            listOf(queueItem("lit:a", 5), queueItem("lit:b", 5, addedAt = 2)),
            "lit:a",
            -1,
        )
        assertTrue(normalized.changed)
        assertEquals(listOf("lit:a", "lit:b"), normalized.items.map { it.workId })
        assertEquals(listOf(1L, 2L), normalized.items.map { it.position })
    }

    @Test
    fun removeQueueItemRemovesAndRenumbersWithoutTouchingOtherItems() {
        val original = listOf(
            queueItem("lit:a", position = 1, title = "A"),
            queueItem("lit:b", position = 2, title = "B"),
            queueItem("lit:c", position = 3, title = "C"),
        )
        val removed = removeQueueItem(original, "lit:b")
        assertTrue(removed.changed)
        assertEquals(listOf("lit:a", "lit:c"), removed.items.map { it.workId })
        assertEquals(listOf(1L, 2L), removed.items.map { it.position })
        assertEquals(listOf("A", "C"), removed.items.map { it.title })

        val absent = removeQueueItem(original, "lit:missing")
        assertFalse(absent.changed)
        assertEquals(original, absent.items)

        val duplicate = removeQueueItem(
            listOf(
                queueItem("lit:a", 1, title = "First"),
                queueItem("lit:a", 2, title = "Duplicate"),
                queueItem("lit:b", 3),
            ),
            "lit:a",
        )
        assertTrue(duplicate.changed)
        assertEquals(listOf("lit:b"), duplicate.items.map { it.workId })
        assertEquals(listOf(1L), duplicate.items.map { it.position })
        assertNotNull(duplicate.items.first().slug)
    }
}
