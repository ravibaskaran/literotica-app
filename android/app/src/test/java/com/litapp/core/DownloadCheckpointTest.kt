package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadCheckpointTest {
    private val checkpoint = DownloadCheckpoint(
        generation = 5,
        sourceRevision = 2,
        state = DownloadJobState.Running,
        partCount = 4,
        completedPartIndices = setOf(0, 2),
        lastError = null,
    )

    @Test fun runningCheckpointSkipsEveryVerifiedIndexEvenIfThereAreGaps() {
        assertEquals(listOf(1, 3), checkpoint.pendingPartIndices)
    }

    @Test fun nonRunningJobsDoNotOfferPartsToAcquire() {
        DownloadJobState.entries.filterNot { it == DownloadJobState.Running }.forEach { state ->
            assertEquals(emptyList<Int>(), checkpoint.copy(state = state).pendingPartIndices)
        }
    }
}
