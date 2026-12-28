package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderOpenOwnershipTest {

    /** Mirrors the AppState helper pattern: every published side effect checks current first. */
    private class SimulatedReaderOpens {
        val ownership = ReaderOpenOwnership()
        var busy = false
        var openedWork: String? = null
        var error: String? = null

        fun begin(loading: Boolean): ReaderOpenRequest {
            val request = ownership.begin(loading)
            busy = ownership.loading
            return request
        }

        fun setBusy(request: ReaderOpenRequest, loading: Boolean) {
            if (ownership.setLoading(request, loading)) busy = loading
        }

        fun succeed(request: ReaderOpenRequest, work: String) {
            if (!ownership.isCurrent(request)) return
            openedWork = work
            error = null
            finish(request)
        }

        fun fail(request: ReaderOpenRequest, message: String) {
            if (!ownership.isCurrent(request)) return
            error = message
            finish(request)
        }

        fun cancel(request: ReaderOpenRequest): Boolean {
            val cleared = ownership.cancel(request)
            if (cleared) busy = false
            return cleared
        }

        fun invalidateBackOrLanguage() {
            ownership.invalidate()
            busy = false
        }

        fun finish(request: ReaderOpenRequest): Boolean {
            val cleared = ownership.finish(request)
            if (cleared) busy = false
            return cleared
        }
    }

    @Test
    fun slowOpenThenFastOpenIgnoresDelayedOldSuccessAndFailureWhileAndAfterNewerFinishes() {
        val app = SimulatedReaderOpens()
        val slowA = app.begin(loading = true)
        val fastB = app.begin(loading = true)

        assertTrue(app.busy)
        assertFalse(app.ownership.isCurrent(slowA))
        assertTrue(app.ownership.isCurrent(fastB))

        app.fail(slowA, "old failure")
        assertNull(app.error)
        assertNull(app.openedWork)
        assertTrue(app.busy)
        assertTrue(app.ownership.isCurrent(fastB))

        app.succeed(slowA, "story-a")
        assertNull(app.openedWork)
        assertTrue(app.busy)

        app.succeed(fastB, "story-b")
        assertEquals("story-b", app.openedWork)
        assertNull(app.error)
        assertFalse(app.busy)

        app.succeed(slowA, "story-a")
        app.fail(slowA, "late old failure after B")
        assertEquals("story-b", app.openedWork)
        assertNull(app.error)
        assertFalse(app.busy)
        assertFalse(app.finish(slowA))
    }

    @Test
    fun staleFinishAndStaleLoadingChangesCannotClearNewerBusy() {
        val ownership = ReaderOpenOwnership()
        val a = ownership.begin(loading = true)
        val b = ownership.begin(loading = true)

        assertFalse(ownership.setLoading(a, false))
        assertFalse(ownership.finish(a))
        assertTrue(ownership.loading)
        assertTrue(ownership.isCurrent(b))

        assertTrue(ownership.setLoading(b, false))
        assertFalse(ownership.loading)
        assertTrue(ownership.setLoading(b, true))
        assertTrue(ownership.loading)

        assertTrue(ownership.finish(b))
        assertFalse(ownership.loading)
        assertFalse(ownership.finish(b))
        assertFalse(ownership.finish(a))
    }

    @Test
    fun cancellationDuringBOnlyClearsBCurrentBusyAndIgnoresStaleAndCancelledResults() {
        val app = SimulatedReaderOpens()
        val slowA = app.begin(loading = true)
        val currentB = app.begin(loading = true)

        assertFalse(app.cancel(slowA))
        assertTrue(app.busy)
        assertTrue(app.ownership.isCurrent(currentB))

        assertTrue(app.cancel(currentB))
        assertFalse(app.busy)
        assertNull(app.ownership.currentRequest)

        app.succeed(slowA, "story-a")
        app.fail(slowA, "old failure")
        app.succeed(currentB, "cancelled-b")
        app.fail(currentB, "cancelled-b failure")

        assertNull(app.openedWork)
        assertNull(app.error)
        assertFalse(app.busy)

        val nextC = app.begin(loading = true)
        assertTrue(app.ownership.isCurrent(nextC))
        assertTrue(app.busy)
        app.succeed(nextC, "story-c")
        assertEquals("story-c", app.openedWork)
        assertFalse(app.busy)
    }

    @Test
    fun backOrLanguageChangeInvalidatesInFlightOpenBeforeCompletion() {
        val app = SimulatedReaderOpens()
        val slowA = app.begin(loading = true)

        app.invalidateBackOrLanguage()
        assertFalse(app.busy)
        assertNull(app.ownership.currentRequest)

        app.succeed(slowA, "story-a")
        app.fail(slowA, "old failure")
        assertFalse(app.finish(slowA))

        assertNull(app.openedWork)
        assertNull(app.error)
        assertFalse(app.busy)

        val nextB = app.begin(loading = true)
        assertTrue(app.ownership.isCurrent(nextB))
        assertTrue(app.busy)
        app.succeed(nextB, "story-b")
        assertEquals("story-b", app.openedWork)
        assertFalse(app.busy)
    }

    @Test
    fun networkOpenThenLocalCacheOpenClearsBusyAndWins() {
        val app = SimulatedReaderOpens()
        val slowNetworkA = app.begin(loading = true)
        assertTrue(app.busy)

        val localCacheB = app.begin(loading = false)
        assertFalse(app.busy)
        assertFalse(app.ownership.isCurrent(slowNetworkA))
        assertTrue(app.ownership.isCurrent(localCacheB))

        app.setBusy(slowNetworkA, true)
        assertFalse(app.busy)
        app.succeed(slowNetworkA, "old-network-story")
        assertNull(app.openedWork)

        app.succeed(localCacheB, "local-story")
        assertEquals("local-story", app.openedWork)
        assertNull(app.error)
        assertFalse(app.busy)
    }

    @Test
    fun localCacheOpenThenNetworkOpenLetsLatestNetworkIntentWin() {
        val app = SimulatedReaderOpens()
        val localA = app.begin(loading = false)
        val networkB = app.begin(loading = true)
        assertTrue(app.busy)

        app.succeed(localA, "old-local-story")
        assertNull(app.openedWork)
        assertTrue(app.busy)

        app.succeed(networkB, "network-story")
        assertEquals("network-story", app.openedWork)
        assertFalse(app.busy)
    }

    @Test
    fun queueNetworkOpenAndSeriesLocalOpenShareOneOwnerWithLatestWinningAcrossLocalAndNetwork() {
        val queueApp = SimulatedReaderOpens()
        val queueA = queueApp.begin(loading = false)
        queueApp.setBusy(queueA, true)
        assertTrue(queueApp.busy)

        val seriesLocalB = queueApp.begin(loading = false)
        assertFalse(queueApp.busy)
        assertFalse(queueApp.ownership.isCurrent(queueA))
        assertTrue(queueApp.ownership.isCurrent(seriesLocalB))

        queueApp.fail(queueA, "queue failed late")
        assertNull(queueApp.error)

        queueApp.succeed(seriesLocalB, "series-part-local")
        assertEquals("series-part-local", queueApp.openedWork)
        assertFalse(queueApp.busy)

        val seriesApp = SimulatedReaderOpens()
        val seriesA = seriesApp.begin(loading = false)
        seriesApp.setBusy(seriesA, true)
        val queueB = seriesApp.begin(loading = false)
        seriesApp.setBusy(queueB, true)

        assertTrue(seriesApp.busy)
        assertFalse(seriesApp.finish(seriesA))
        assertTrue(seriesApp.busy)

        seriesApp.fail(seriesA, "series failed late")
        assertNull(seriesApp.error)

        seriesApp.succeed(queueB, "queue-story")
        assertEquals("queue-story", seriesApp.openedWork)
        assertNull(seriesApp.error)
        assertFalse(seriesApp.busy)
    }

    @Test
    fun latestValidIntentWinsAcrossSeveralOverlappingOpens() {
        val app = SimulatedReaderOpens()
        val first = app.begin(loading = true)
        val second = app.begin(loading = true)
        val third = app.begin(loading = true)

        app.succeed(first, "first")
        app.fail(second, "second failed")
        assertNull(app.openedWork)
        assertNull(app.error)
        assertTrue(app.busy)
        assertTrue(app.ownership.isCurrent(third))

        app.succeed(third, "third")
        assertEquals("third", app.openedWork)
        assertNull(app.error)
        assertFalse(app.busy)
    }

    @Test
    fun rotationRetainsInFlightOwnershipAndReaderReturnStillRoutesToOrigin() {
        val app = SimulatedReaderOpens()
        val inFlight = app.begin(loading = true)

        // Rotation keeps AppState/ownership untouched; no begin/invalidate is called.
        assertTrue(app.ownership.isCurrent(inFlight))
        assertTrue(app.busy)

        app.succeed(inFlight, "rotated-story")
        assertEquals("rotated-story", app.openedWork)
        assertFalse(app.busy)

        // Reader Back invalidates only finished/open state and keeps normal return routing.
        app.invalidateBackOrLanguage()
        assertFalse(app.busy)
        assertNull(app.error)
        val readerFrom = readerReturnRoute(Route.Library, Route.Browse)
        assertEquals(Route.Library, readerFrom)
        assertEquals(Route.Library, readerReturnRoute(Route.Contents, readerFrom))
        assertEquals(Route.Library, readerReturnRoute(Route.Find, readerFrom))

        val nextOpen = app.begin(loading = true)
        assertTrue(app.ownership.isCurrent(nextOpen))
        app.succeed(nextOpen, "next-story")
        assertEquals("next-story", app.openedWork)
        assertFalse(app.busy)
    }
}
