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
import org.junit.Assert.assertTrue
import org.junit.Test

private data class ReflowTypography(
    val name: String,
    val lineStarts: List<Int>,
    val lineHeightPx: Int,
    val paragraphSpacingPx: Int,
    val textLength: Long = 160L,
) {
    fun layout(): ReflowLayout = ReflowLayout(lineStarts, lineHeightPx)
}

private data class ReflowLayout(
    val lineStarts: List<Int>,
    val lineHeightPx: Int,
) {
    val heightPx: Int get() = lineStarts.size * lineHeightPx

    fun offsetAtViewportY(y: Int): Long {
        if (lineStarts.isEmpty() || lineHeightPx <= 0) return 0L
        val clamped = y.coerceIn(0, (heightPx - 1).coerceAtLeast(0))
        val line = (clamped / lineHeightPx).coerceIn(0, lineStarts.lastIndex)
        return lineStarts[line].toLong()
    }

    fun cursorTop(offset: Long): Int {
        if (lineStarts.isEmpty() || lineHeightPx <= 0) return 0
        var line = 0
        for (index in lineStarts.indices) {
            if (lineStarts[index].toLong() <= offset) line = index else break
        }
        return line * lineHeightPx
    }
}

private val INITIAL_TYPOGRAPHY = ReflowTypography(
    name = "initial",
    lineStarts = listOf(0, 20, 40, 60, 80, 100, 120),
    lineHeightPx = 20,
    paragraphSpacingPx = 18,
)

private val REFLOWED_TYPOGRAPHY = ReflowTypography(
    name = "reflowed",
    lineStarts = listOf(0, 28, 56, 84, 112),
    lineHeightPx = 28,
    paragraphSpacingPx = 24,
)

private data class SavedReflowSample(
    val candidate: ProseViewportCandidate,
    val selectionGeneration: Long,
)

/**
 * Pure JVM lifecycle mirror of Screens.kt:2481 and 2599-2722. No Compose
 * runtime proof is claimed (T-06). The sampler is keyed on
 * (selectionGeneration, restoreIndex, settings), restarts with a fresh
 * production ProseViewportSampleGate when settings or selection changes,
 * flushes its local accepted candidate on cancellation, and emits the
 * production viewport sample formula only when resumeReady is true.
 */
private class ReflowProseSession(
    private val scope: CoroutineScope,
    initialTypography: ReflowTypography,
    private val focusOrdinal: Long?,
    private val restoredOrdinal: Long?,
    private val selectedOffset: Long,
    initialStoredAnchor: ProseViewportCandidate?,
    private val revisionId: Long = 7L,
) {
    private val workId = "work:a"
    private val epoch = 1L
    var selectionGeneration = 0L
        private set

    var typography = initialTypography
        private set
    private val layoutByOrdinal = mutableMapOf<Long, ReflowLayout>()

    var resumeReady = false
        private set
    var latestCandidate: ProseViewportCandidate? = null
    var latestCandidateSelectionGeneration: Long = 0L
    var lastCommittedCandidate: ProseViewportCandidate? = null
    var passivePosition: ReaderPositionTarget? = null
    var durableAnchor: ProseViewportCandidate? = initialStoredAnchor
        private set
    val saved = mutableListOf<SavedReflowSample>()

    private var anchorOrdinal = 0L
    private var scrollOffsetPx = 0
    private var candidates = MutableSharedFlow<ProseViewportCandidate?>(extraBufferCapacity = 64)
    private var pipeline: Job? = null

    init {
        for (ordinal in 0L..31L) layoutByOrdinal[ordinal] = typography.layout()
    }

    private fun resumeOrdinal(): Long? =
        readerResumeOrdinal(passivePosition, focusOrdinal, restoredOrdinal)

    private fun resumeOffset(): Long =
        readerResumeOffset(passivePosition, selectedOffset)

    private fun restoreAtCurrentTypography() {
        resumeReady = false
        val target = resumeOrdinal()
        if (target != null) {
            val layout = layoutByOrdinal[target]
            if (layout != null) {
                anchorOrdinal = target
                scrollOffsetPx = 0
                val requested = resumeOffset().coerceIn(0L, typography.textLength)
                val y = layout.cursorTop(requested).coerceAtLeast(0)
                if (y > 0) scrollOffsetPx = y
            }
        }
        resumeReady = true
    }

    private fun candidateFromViewport(): ProseViewportCandidate? {
        if (!resumeReady) return null
        var ordinal = anchorOrdinal
        var top = -scrollOffsetPx
        while (ordinal <= 31L) {
            val layout = layoutByOrdinal[ordinal] ?: return null
            val bottom = top + layout.heightPx
            if (bottom > 0) {
                val y = (0 - top).coerceIn(0, layout.heightPx)
                return ProseViewportCandidate(ordinal, layout.offsetAtViewportY(y))
            }
            ordinal += 1
            top = bottom + typography.paragraphSpacingPx
        }
        return null
    }

    suspend fun startSampler(debounceMillis: Long) {
        val flow = MutableSharedFlow<ProseViewportCandidate?>(extraBufferCapacity = 64)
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
        withTimeout(5_000L) {
            flow.subscriptionCount.first { it > 0 }
        }
    }

    fun openInitial() {
        restoreAtCurrentTypography()
        emit(candidateFromViewport())
    }

    suspend fun changeTypography(newTypography: ReflowTypography, debounceMillis: Long) {
        typography = newTypography
        layoutByOrdinal.clear()
        for (ordinal in 0L..31L) layoutByOrdinal[ordinal] = newTypography.layout()
        resumeReady = false
        val previous = pipeline
        previous?.cancel()
        pipeline = null
        // Start the replacement effect (which resets shared latestCandidate)
        // before the cancelled effect's finally runs, matching the worst-case
        // cancellation ordering the local accepted candidate must survive.
        startSampler(debounceMillis)
        previous?.join()
        restoreAtCurrentTypography()
        emit(candidateFromViewport())
    }

    suspend fun changeSelectionGeneration(newGeneration: Long, debounceMillis: Long) {
        selectionGeneration = newGeneration
        val previous = pipeline
        previous?.cancel()
        pipeline = null
        startSampler(debounceMillis)
        previous?.join()
        emit(candidateFromViewport())
    }

    fun userScrollTo(ordinal: Long, lineStartOffset: Long) {
        val layout = layoutByOrdinal.getValue(ordinal)
        anchorOrdinal = ordinal
        scrollOffsetPx = 0
        val y = layout.cursorTop(lineStartOffset)
        if (y > 0) scrollOffsetPx = y
        emit(candidateFromViewport())
    }

    fun pause() {
        flushCandidate(latestCandidate, latestCandidateSelectionGeneration)
    }

    private fun emit(candidate: ProseViewportCandidate?) {
        check(candidates.subscriptionCount.value > 0) { "sampler is not collecting" }
        check(candidates.tryEmit(candidate)) { "candidate buffer is full" }
    }

    private fun flushCandidate(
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
        if (!maySaveProsePosition(workId, revisionId, epoch, workId, revisionId, epoch, "prose")) return
        saved += SavedReflowSample(candidate, capturedSelectionGeneration)
        durableAnchor = candidate
        lastCommittedCandidate = candidate
        passivePosition = ReaderPositionTarget(candidate.ordinal, candidate.utf16Offset)
    }

    suspend fun cancelSampler() {
        pipeline?.cancelAndJoin()
        pipeline = null
    }
}

class ReaderReflowContinuityTest {

    @Test
    fun typographyChangeBeforeMovementDoesNotWriteReflowedLocation() = runBlocking {
        val stored = ProseViewportCandidate(5L, 50L)
        val session = ReflowProseSession(
            scope = this,
            initialTypography = INITIAL_TYPOGRAPHY,
            focusOrdinal = 5L,
            restoredOrdinal = 5L,
            selectedOffset = 50L,
            initialStoredAnchor = stored,
        )
        session.startSampler(debounceMillis = 300L)
        session.openInitial()
        delay(40L)
        assertTrue("initial baseline must not save", session.saved.isEmpty())
        assertEquals(stored, session.durableAnchor)

        session.changeTypography(REFLOWED_TYPOGRAPHY, debounceMillis = 300L)
        delay(900L)
        session.pause()
        session.cancelSampler()

        assertTrue(
            "passive typography reflow must not write a durable location: ${session.saved}",
            session.saved.isEmpty(),
        )
        assertEquals(stored, session.durableAnchor)
        val reopened = resolveReaderStart(
            startOrdinal = null,
            startOffset = 0L,
            storedAnchorOrdinal = session.durableAnchor?.ordinal,
            storedAnchorRevisionId = 7L,
            locatedResolution = "exact",
            locatedOrdinal = session.durableAnchor?.ordinal,
            locatedOffset = session.durableAnchor?.utf16Offset,
            currentRevisionId = 7L,
            blockCount = 32L,
            isPartial = false,
        )
        assertEquals(5L, reopened.ordinal)
        assertEquals(50L, reopened.offset)
    }

    @Test
    fun typographyChangeAfterGenuineScrollDoesNotOverwriteCommittedLocation() = runBlocking {
        val session = ReflowProseSession(
            scope = this,
            initialTypography = INITIAL_TYPOGRAPHY,
            focusOrdinal = 5L,
            restoredOrdinal = 5L,
            selectedOffset = 50L,
            initialStoredAnchor = ProseViewportCandidate(5L, 50L),
        )
        session.startSampler(debounceMillis = 40L)
        session.openInitial()
        delay(10L)
        session.userScrollTo(20L, 60L)
        delay(180L)
        assertEquals(
            listOf(SavedReflowSample(ProseViewportCandidate(20L, 60L), 0L)),
            session.saved,
        )
        assertEquals(ProseViewportCandidate(20L, 60L), session.durableAnchor)
        session.pause()
        assertEquals(1, session.saved.size)

        session.changeTypography(REFLOWED_TYPOGRAPHY, debounceMillis = 40L)
        delay(180L)
        session.pause()
        session.cancelSampler()

        assertEquals(
            "typography reflow after a committed scroll must not add a save",
            1,
            session.saved.size,
        )
        assertEquals(ProseViewportCandidate(20L, 60L), session.durableAnchor)
    }

    @Test
    fun reflowDuringPendingDebouncePreservesPendingUserScroll() = runBlocking {
        val session = ReflowProseSession(
            scope = this,
            initialTypography = INITIAL_TYPOGRAPHY,
            focusOrdinal = 5L,
            restoredOrdinal = 5L,
            selectedOffset = 50L,
            initialStoredAnchor = ProseViewportCandidate(5L, 50L),
        )
        session.startSampler(debounceMillis = 300L)
        session.openInitial()
        delay(40L)
        session.userScrollTo(20L, 20L)
        delay(40L)
        assertTrue("user scroll must still be pending debounce", session.saved.isEmpty())
        assertEquals(ProseViewportCandidate(20L, 20L), session.latestCandidate)

        session.changeTypography(REFLOWED_TYPOGRAPHY, debounceMillis = 300L)
        delay(900L)
        session.pause()
        session.cancelSampler()

        assertEquals(
            "restoration must not drop the pending user scroll or save the old focus",
            listOf(SavedReflowSample(ProseViewportCandidate(20L, 20L), 0L)),
            session.saved,
        )
        assertEquals(ProseViewportCandidate(20L, 20L), session.durableAnchor)
    }

    @Test
    fun pauseAndBackDuringPassiveReflowDoNotFlushReflowedCandidate() = runBlocking {
        val stored = ProseViewportCandidate(5L, 50L)
        val session = ReflowProseSession(
            scope = this,
            initialTypography = INITIAL_TYPOGRAPHY,
            focusOrdinal = 5L,
            restoredOrdinal = 5L,
            selectedOffset = 50L,
            initialStoredAnchor = stored,
        )
        session.startSampler(debounceMillis = 500L)
        session.openInitial()
        delay(20L)
        session.changeTypography(REFLOWED_TYPOGRAPHY, debounceMillis = 500L)
        delay(50L)

        session.pause()
        assertTrue(
            "activity pause must not commit a passive reflow candidate: ${session.saved}",
            session.saved.isEmpty(),
        )
        assertEquals(stored, session.durableAnchor)

        session.cancelSampler()
        assertTrue(
            "route cancel/finally flush must not commit a passive reflow candidate: ${session.saved}",
            session.saved.isEmpty(),
        )
        assertEquals(stored, session.durableAnchor)
    }

    @Test
    fun backFinallyFlushDuringPassiveReflowDoesNotWrite() = runBlocking {
        val stored = ProseViewportCandidate(5L, 50L)
        val session = ReflowProseSession(
            scope = this,
            initialTypography = INITIAL_TYPOGRAPHY,
            focusOrdinal = 5L,
            restoredOrdinal = 5L,
            selectedOffset = 50L,
            initialStoredAnchor = stored,
        )
        session.startSampler(debounceMillis = 500L)
        session.openInitial()
        delay(20L)
        session.changeTypography(REFLOWED_TYPOGRAPHY, debounceMillis = 500L)
        delay(50L)
        session.cancelSampler()

        assertTrue(
            "Back cancellation finally flush must not commit a passive reflow candidate: ${session.saved}",
            session.saved.isEmpty(),
        )
        assertEquals(stored, session.durableAnchor)
    }

    @Test
    fun clampedPartialReopenKeepsProtectedLaterPageAnchorAcrossTypographyChange() = runBlocking {
        val stored = ProseViewportCandidate(20L, 7L)
        val start = resolveReaderStart(
            startOrdinal = null,
            startOffset = 0L,
            storedAnchorOrdinal = stored.ordinal,
            storedAnchorRevisionId = 7L,
            locatedResolution = "clamped",
            locatedOrdinal = 9L,
            locatedOffset = 40L,
            currentRevisionId = 7L,
            blockCount = 10L,
            isPartial = true,
        )
        assertEquals(9L, start.ordinal)
        assertEquals(40L, start.offset)
        val session = ReflowProseSession(
            scope = this,
            initialTypography = INITIAL_TYPOGRAPHY,
            focusOrdinal = start.ordinal,
            restoredOrdinal = start.ordinal,
            selectedOffset = start.offset,
            initialStoredAnchor = stored,
        )
        session.startSampler(debounceMillis = 50L)
        session.openInitial()
        delay(10L)
        assertTrue(session.saved.isEmpty())

        session.changeTypography(REFLOWED_TYPOGRAPHY, debounceMillis = 50L)
        delay(200L)
        session.pause()
        session.cancelSampler()

        assertTrue(
            "clamped partial baseline must stay protected through reflow: ${session.saved}",
            session.saved.isEmpty(),
        )
        assertEquals(stored, session.durableAnchor)
        val reload = resolveReaderStart(
            startOrdinal = null,
            startOffset = 0L,
            storedAnchorOrdinal = session.durableAnchor?.ordinal,
            storedAnchorRevisionId = 7L,
            locatedResolution = "exact",
            locatedOrdinal = session.durableAnchor?.ordinal,
            locatedOffset = session.durableAnchor?.utf16Offset,
            currentRevisionId = 7L,
            blockCount = 30L,
            isPartial = false,
        )
        assertEquals(20L, reload.ordinal)
        assertEquals(7L, reload.offset)
    }

    @Test
    fun staleSelectionGenerationCandidateIsRejectedAcrossSamplerRestart() = runBlocking {
        val stored = ProseViewportCandidate(5L, 50L)
        val session = ReflowProseSession(
            scope = this,
            initialTypography = INITIAL_TYPOGRAPHY,
            focusOrdinal = 5L,
            restoredOrdinal = 5L,
            selectedOffset = 50L,
            initialStoredAnchor = stored,
        )
        session.startSampler(debounceMillis = 300L)
        session.openInitial()
        delay(40L)
        session.userScrollTo(20L, 20L)
        delay(40L)
        assertEquals(ProseViewportCandidate(20L, 20L), session.latestCandidate)

        session.changeSelectionGeneration(1L, debounceMillis = 50L)
        delay(180L)
        session.pause()
        assertTrue("stale generation candidate must not commit: ${session.saved}", session.saved.isEmpty())
        assertEquals(stored, session.durableAnchor)

        session.userScrollTo(21L, 0L)
        delay(140L)
        session.cancelSampler()
        assertEquals(
            listOf(SavedReflowSample(ProseViewportCandidate(21L, 0L), 1L)),
            session.saved,
        )
        assertEquals(ProseViewportCandidate(21L, 0L), session.durableAnchor)
    }
}
