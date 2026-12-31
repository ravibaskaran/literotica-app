package com.litapp.ui

import com.litapp.core.resolveReaderStart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private data class SavedProseSample(
    val candidate: ProseViewportCandidate,
    val selectionGeneration: Long,
)

/**
 * Mirrors Screens.kt's shared latestCandidate for pause, per-effect local
 * accepted candidate for finally, and production commit decision on top of the
 * production viewport pipeline.
 */
private class ProseSaveSession(
    private val scope: CoroutineScope,
    var selectionGeneration: Long = 0L,
) {
    private var candidates = MutableSharedFlow<ProseViewportCandidate?>(extraBufferCapacity = 16)
    private var pipeline: Job? = null

    var latestCandidate: ProseViewportCandidate? = null
    var latestCandidateSelectionGeneration: Long = selectionGeneration
    var lastCommittedCandidate: ProseViewportCandidate? = null
    var savedAnchor: ProseViewportCandidate? = null
    val saved = mutableListOf<SavedProseSample>()

    suspend fun start(debounceMillis: Long) {
        val flow = MutableSharedFlow<ProseViewportCandidate?>(extraBufferCapacity = 16)
        candidates = flow
        val generation = selectionGeneration
        latestCandidate = null
        latestCandidateSelectionGeneration = generation
        val gate = ProseViewportSampleGate()
        var localLatestCandidate: ProseViewportCandidate? = null
        pipeline = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                collectProseViewportSaves(
                    candidates = flow,
                    gate = gate,
                    debounceMillis = debounceMillis,
                    onAccepted = { candidate ->
                        localLatestCandidate = candidate
                        latestCandidate = candidate
                        latestCandidateSelectionGeneration = generation
                    },
                    onSave = { candidate ->
                        flushCandidate(candidate, generation)
                    },
                )
            } finally {
                withContext(NonCancellable) {
                    flushCandidate(localLatestCandidate, generation)
                }
            }
        }
        // debounce launches its upstream collection asynchronously, so wait
        // for the SharedFlow subscriber before emitting test candidates.
        withTimeout(5_000L) {
            flow.subscriptionCount.first { it > 0 }
        }
    }

    fun emit(candidate: ProseViewportCandidate?) {
        check(candidates.subscriptionCount.value > 0) { "pipeline is not collecting" }
        check(candidates.tryEmit(candidate)) { "candidate buffer is full" }
    }

    fun pause() {
        flushCandidate(latestCandidate, latestCandidateSelectionGeneration)
    }

    fun flushCandidate(
        candidate: ProseViewportCandidate?,
        capturedSelectionGeneration: Long,
    ) {
        if (candidate == null) return
        if (!shouldCommitProseViewportSave(
                candidate = candidate,
                lastCommitted = lastCommittedCandidate,
                capturedSelectionGeneration = capturedSelectionGeneration,
                currentSelectionGeneration = selectionGeneration,
            )
        ) {
            return
        }
        saved += SavedProseSample(candidate, capturedSelectionGeneration)
        savedAnchor = candidate
        lastCommittedCandidate = candidate
    }

    suspend fun awaitSavedCount(count: Int, timeoutMillis: Long = 5_000L) {
        withTimeout(timeoutMillis) {
            while (saved.size < count) delay(10L)
        }
    }

    suspend fun cancelPipeline() {
        pipeline?.cancelAndJoin()
        pipeline = null
    }
}

class ProseViewportSavePipelineTest {

    @Test
    fun rejectedInitialBaselineViewportNeverReachesTimedDebounceSave() = runBlocking {
        val session = ProseSaveSession(this)
        session.start(debounceMillis = 50L)
        session.emit(ProseViewportCandidate(0L, 0L))
        delay(180L)

        assertTrue("rejected baseline must not save after debounce", session.saved.isEmpty())
        assertNull(session.lastCommittedCandidate)
        session.cancelPipeline()
        assertTrue(session.saved.isEmpty())
    }

    @Test
    fun rejectedInitialAndProgrammaticCandidatesNeverReachLifecycleOrFinallyFlush() = runBlocking {
        val session = ProseSaveSession(this)
        session.start(debounceMillis = 60L)
        session.emit(ProseViewportCandidate(0L, 0L))
        delay(5L)
        assertNull(session.latestCandidate)
        session.pause()
        assertTrue("baseline before debounce must not save", session.saved.isEmpty())

        delay(180L)
        assertTrue("baseline after debounce must not save", session.saved.isEmpty())
        session.pause()
        session.cancelPipeline()
        assertTrue("finally flush must not save rejected baseline", session.saved.isEmpty())
        assertNull(session.savedAnchor)
    }

    @Test
    fun acceptedGenuineMovementSavesExactOrdinalAndUtf16OffsetAfterDebounce() = runBlocking {
        val session = ProseSaveSession(this)
        session.start(debounceMillis = 50L)
        session.emit(ProseViewportCandidate(4L, 2L))
        delay(2L)
        session.emit(ProseViewportCandidate(7L, 19L))
        session.awaitSavedCount(1)
        delay(80L)

        assertEquals(
            listOf(SavedProseSample(ProseViewportCandidate(7L, 19L), 0L)),
            session.saved,
        )
        assertEquals(ProseViewportCandidate(7L, 19L), session.savedAnchor)
        session.cancelPipeline()
        assertEquals(1, session.saved.size)
    }

    @Test
    fun returningToInitialPositionAfterMovementIsDeliberateAndSavesBaselineCandidate() = runBlocking {
        val session = ProseSaveSession(this)
        val initial = ProseViewportCandidate(5L, 11L)
        session.start(debounceMillis = 50L)
        session.emit(initial)
        delay(2L)
        session.emit(ProseViewportCandidate(8L, 3L))
        session.awaitSavedCount(1)
        delay(20L)
        session.emit(initial)
        session.awaitSavedCount(2)
        delay(80L)

        assertEquals(
            listOf(
                SavedProseSample(ProseViewportCandidate(8L, 3L), 0L),
                SavedProseSample(initial, 0L),
            ),
            session.saved,
        )
        session.cancelPipeline()
        assertEquals(2, session.saved.size)
    }

    @Test
    fun pauseOrBackBeforeDebounceSavesAcceptedLatestCandidateOnce() = runBlocking {
        val session = ProseSaveSession(this)
        session.start(debounceMillis = 500L)
        session.emit(ProseViewportCandidate(2L, 0L))
        delay(2L)
        session.emit(ProseViewportCandidate(6L, 15L))
        delay(30L)

        assertTrue(session.saved.isEmpty())
        session.pause()
        assertEquals(
            listOf(SavedProseSample(ProseViewportCandidate(6L, 15L), 0L)),
            session.saved,
        )
        session.cancelPipeline()
        assertEquals(1, session.saved.size)
    }

    @Test
    fun pauseAndBackAfterDebounceAreIdempotent() = runBlocking {
        val session = ProseSaveSession(this)
        session.start(debounceMillis = 50L)
        session.emit(ProseViewportCandidate(2L, 0L))
        delay(2L)
        session.emit(ProseViewportCandidate(6L, 15L))
        session.awaitSavedCount(1)
        delay(80L)

        assertEquals(1, session.saved.size)
        session.pause()
        session.cancelPipeline()
        assertEquals(1, session.saved.size)
        assertEquals(ProseViewportCandidate(6L, 15L), session.savedAnchor)
    }

    @Test
    fun rejectedOnlyCandidateDoesNotSaveOnPauseBackOrTimedDebounce() = runBlocking {
        val session = ProseSaveSession(this)
        session.start(debounceMillis = 50L)
        session.emit(ProseViewportCandidate(0L, 0L))
        delay(5L)
        session.pause()
        assertTrue(session.saved.isEmpty())
        delay(180L)
        assertTrue("rejected-only candidate must not save", session.saved.isEmpty())
        session.pause()
        session.cancelPipeline()
        assertTrue(session.saved.isEmpty())
    }

    @Test
    fun capturedSelectionGenerationIsPassedAndStaleGenerationIsNotCommitted() = runBlocking {
        val session = ProseSaveSession(this, selectionGeneration = 3L)
        session.start(debounceMillis = 60L)
        session.emit(ProseViewportCandidate(1L, 0L))
        delay(2L)
        session.emit(ProseViewportCandidate(2L, 14L))
        delay(5L)

        session.selectionGeneration = 4L
        delay(180L)
        assertTrue("stale generation must not commit", session.saved.isEmpty())
        assertNull(session.lastCommittedCandidate)
        session.flushCandidate(ProseViewportCandidate(2L, 14L), capturedSelectionGeneration = 3L)
        assertTrue(session.saved.isEmpty())
        session.cancelPipeline()
        assertTrue(session.saved.isEmpty())

        session.start(debounceMillis = 60L)
        session.emit(ProseViewportCandidate(2L, 14L))
        delay(2L)
        session.emit(ProseViewportCandidate(2L, 21L))
        session.awaitSavedCount(1)
        delay(80L)
        assertEquals(
            listOf(SavedProseSample(ProseViewportCandidate(2L, 21L), selectionGeneration = 4L)),
            session.saved,
        )
        session.cancelPipeline()
        assertEquals(1, session.saved.size)
    }

    @Test
    fun savedLaterPagePositionSurvivesClampedPartialReopenWaitExitAndReload() = runBlocking {
        val revisionId = 7L
        val storedOrdinal = 20L
        val storedOffset = 7L
        val firstLoaded = resolveReaderStart(
            startOrdinal = null,
            startOffset = 0L,
            storedAnchorOrdinal = storedOrdinal,
            storedAnchorRevisionId = revisionId,
            locatedResolution = "clamped",
            locatedOrdinal = 9L,
            locatedOffset = 4L,
            currentRevisionId = revisionId,
            blockCount = 10L,
            isPartial = true,
        )
        assertEquals(9L, firstLoaded.ordinal)
        assertEquals(4L, firstLoaded.offset)
        assertTrue(firstLoaded.message.orEmpty().contains("last loaded paragraph"))
        assertTrue(firstLoaded.message.orEmpty().contains("page that isn't loaded yet"))

        val session = ProseSaveSession(this)
        session.savedAnchor = ProseViewportCandidate(storedOrdinal, storedOffset)
        session.start(debounceMillis = 50L)
        session.emit(ProseViewportCandidate(firstLoaded.ordinal!!, firstLoaded.offset))
        delay(180L)
        session.pause()
        assertEquals(
            "original saved anchor must survive clamped partial reopen",
            ProseViewportCandidate(storedOrdinal, storedOffset),
            session.savedAnchor,
        )
        assertTrue(session.saved.isEmpty())
        session.cancelPipeline()
        assertEquals(
            ProseViewportCandidate(storedOrdinal, storedOffset),
            session.savedAnchor,
        )
        assertTrue(session.saved.isEmpty())

        val afterMorePages = resolveReaderStart(
            startOrdinal = null,
            startOffset = 0L,
            storedAnchorOrdinal = storedOrdinal,
            storedAnchorRevisionId = revisionId,
            locatedResolution = "exact",
            locatedOrdinal = storedOrdinal,
            locatedOffset = storedOffset,
            currentRevisionId = revisionId,
            blockCount = 30L,
            isPartial = false,
        )
        assertEquals(storedOrdinal, afterMorePages.ordinal)
        assertEquals(storedOffset, afterMorePages.offset)
        assertEquals("Resumed at your saved position.", afterMorePages.message)
    }

    @Test
    fun explicitSelectionRestartRejectsBaselineAndPreSelectionGeneration() = runBlocking {
        val session = ProseSaveSession(this, selectionGeneration = 0L)
        session.start(debounceMillis = 50L)
        session.emit(ProseViewportCandidate(3L, 0L))
        delay(2L)
        session.emit(ProseViewportCandidate(5L, 8L))
        delay(5L)

        session.selectionGeneration = 1L
        session.cancelPipeline()
        assertTrue("stale pre-selection candidate must not commit", session.saved.isEmpty())
        session.flushCandidate(ProseViewportCandidate(5L, 8L), capturedSelectionGeneration = 0L)
        assertTrue(session.saved.isEmpty())

        val selectedViewport = ProseViewportCandidate(12L, 3L)
        session.start(debounceMillis = 50L)
        session.emit(selectedViewport)
        delay(160L)
        assertTrue("new sampler baseline after selection must not save", session.saved.isEmpty())

        session.emit(ProseViewportCandidate(14L, 9L))
        session.awaitSavedCount(1)
        delay(80L)
        assertEquals(
            listOf(SavedProseSample(ProseViewportCandidate(14L, 9L), selectionGeneration = 1L)),
            session.saved,
        )
        session.cancelPipeline()
        assertEquals(1, session.saved.size)
    }

    @Test
    fun deliberateScrollAfterClampedPartialReopenSupersedesProtectedAnchor() = runBlocking {
        val session = ProseSaveSession(this)
        session.savedAnchor = ProseViewportCandidate(20L, 7L)
        session.start(debounceMillis = 50L)
        session.emit(ProseViewportCandidate(9L, 4L))
        delay(180L)
        assertTrue("clamped baseline must not supersede saved anchor", session.saved.isEmpty())
        assertEquals(ProseViewportCandidate(20L, 7L), session.savedAnchor)

        session.emit(ProseViewportCandidate(4L, 12L))
        session.awaitSavedCount(1)
        delay(80L)
        assertEquals(
            listOf(SavedProseSample(ProseViewportCandidate(4L, 12L), 0L)),
            session.saved,
        )
        assertEquals(ProseViewportCandidate(4L, 12L), session.savedAnchor)
        session.cancelPipeline()
        assertEquals(1, session.saved.size)
    }
}
