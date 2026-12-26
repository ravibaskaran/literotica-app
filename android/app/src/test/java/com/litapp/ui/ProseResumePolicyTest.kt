package com.litapp.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProseResumePolicyTest {
    @Test
    fun acceptsOnlyTheCurrentProseReaderEpoch() {
        assertTrue(maySaveProsePosition("work:a", 7, 10, "work:a", 7, 10, "prose"))
        assertFalse(maySaveProsePosition("work:a", 7, 10, "work:b", 7, 10, "prose"))
        assertFalse(maySaveProsePosition("work:a", 6, 10, "work:a", 7, 10, "prose"))
        assertFalse(maySaveProsePosition("work:a", 7, 10, "work:a", 7, 11, "prose"))
        assertFalse(maySaveProsePosition("work:a", 0, 10, "work:a", 0, 10, "prose"))
        assertFalse(maySaveProsePosition("work:a", 7, 10, "work:a", 7, 10, "poetry"))
        assertFalse(maySaveProsePosition("work:a", 7, 10, "work:a", 7, 10, "audio"))
    }

    @Test
    fun viewportSamplesKeepTheExactBlockAndUtf16Offset() {
        val sample = ProseViewportCandidate(301, 47)
        assertTrue(maySaveProsePosition("work:long", 12, 3, "work:long", 12, 3, "prose"))
        assertEquals(301L, sample.ordinal) // A bounded-window ordinal is not a local list index.
        assertEquals(47L, sample.utf16Offset) // Keep the precise text-layout offset.
    }

    @Test
    fun pauseAndDisposeFlushesAreIdempotentButNewSamplesCommit() {
        val committed = ProseViewportCandidate(301, 47)
        assertFalse(shouldCommitProseCandidate(null, committed))
        assertFalse(shouldCommitProseCandidate(committed, committed))
        assertTrue(shouldCommitProseCandidate(ProseViewportCandidate(302, 0), committed))
    }

    @Test
    fun sampleGateIgnoresBaselineViewportUntilTheReaderActuallyScrolls() {
        val gate = ProseViewportSampleGate()
        val scrolledToB = ProseViewportCandidate(20, 5)
        assertFalse(gate.accept(scrolledToB))
        // An explicit selection restarts the sampler at the same viewport; it must
        // not become a newer passive sample and override the selected passage.
        assertFalse(gate.accept(scrolledToB))
        assertTrue(gate.accept(ProseViewportCandidate(21, 0)))
        assertTrue(gate.accept(scrolledToB))
    }

    @Test
    fun reenteringSameReaderUsesLatestPassiveTargetButNewExplicitJumpWins() {
        val latest = ReaderPositionTarget(301, 47)
        // Contents/Settings remove the screen but retain the same ReaderState.
        assertEquals(301L, readerResumeOrdinal(latest, 4, 4))
        assertEquals(47L, readerResumeOffset(latest, 0))
        // openReader creates a new epoch and clears passivePosition for an explicit jump.
        assertEquals(4L, readerResumeOrdinal(null, 4, 4))
        assertEquals(0L, readerResumeOffset(null, 0))
    }
}
