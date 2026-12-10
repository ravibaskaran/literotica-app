package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class FixtureSearchRequestTest {
    private val oldPage = page("old")
    private val newPage = page("new")

    @Test
    fun superseding_a_request_interrupts_its_work_and_only_publishes_the_new_result() {
        val requests = FixtureSearchRequests(Executors.newSingleThreadExecutor())
        val started = CountDownLatch(1)
        val interrupted = CountDownLatch(1)
        val published = mutableListOf<SearchPage>()
        try {
            requests.submit(SearchSpec(query = "old"), search = {
                started.countDown()
                try {
                    CountDownLatch(1).await()
                } catch (_: InterruptedException) {
                    interrupted.countDown()
                }
                oldPage
            }, onResult = published::add)
            assertTrue(started.await(2, TimeUnit.SECONDS))

            requests.submit(SearchSpec(query = "new"), search = { newPage }, onResult = published::add)

            assertTrue("superseded work should receive thread interruption", interrupted.await(2, TimeUnit.SECONDS))
            waitUntil { published.isNotEmpty() }
            assertEquals(listOf(newPage), published)
        } finally {
            requests.close()
        }
    }

    @Test
    fun a_late_response_that_ignores_cancellation_is_discarded_by_generation() {
        val requests = FixtureSearchRequests(Executors.newFixedThreadPool(2))
        val started = CountDownLatch(1)
        val releaseOld = CountDownLatch(1)
        val oldFinished = CountDownLatch(1)
        val published = mutableListOf<SearchPage>()
        try {
            val old = requests.submit(SearchSpec(query = "old"), search = {
                started.countDown()
                while (true) {
                    try {
                        releaseOld.await()
                        break
                    } catch (_: InterruptedException) {
                        // Model work that cannot stop immediately after interruption.
                    }
                }
                oldFinished.countDown()
                oldPage
            }, onResult = published::add)
            assertTrue(started.await(2, TimeUnit.SECONDS))

            val newer = requests.submit(SearchSpec(query = "new"), search = { newPage }, onResult = published::add)
            waitUntil { published == listOf(newPage) }
            releaseOld.countDown()
            assertTrue(oldFinished.await(2, TimeUnit.SECONDS))

            assertFalse(requests.isCurrent(old))
            assertTrue(requests.isCurrent(newer))
            assertEquals(listOf(newPage), published)
        } finally {
            releaseOld.countDown()
            requests.close()
        }
    }

    private fun waitUntil(assertion: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2)
        while (!assertion() && System.nanoTime() < deadline) Thread.yield()
        assertTrue("condition was not reached before timeout", assertion())
    }

    private fun page(title: String): SearchPage {
        val id = "$title-id"
        val work = Work(id, id, title, "Fixture author", "STORY", "story", 1, 0, 0, 1)
        val spec = SearchSpec(query = title)
        return SearchPage(spec, listOf(work), 0, 1, null, null)
    }
}
