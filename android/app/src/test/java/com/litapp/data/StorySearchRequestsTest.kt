package com.litapp.data

import java.util.concurrent.CancellationException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorySearchRequestsTest {

    @Test
    fun cancelled_search_publishes_neither_result_nor_failure() {
        val requests = StorySearchRequests()
        try {
            val started = CountDownLatch(1)
            val resultCount = AtomicInteger()
            val failureCount = AtomicInteger()
            requests.submit(
                spec = SearchSpec(),
                search = {
                    started.countDown()
                    throw CancellationException("LitXDB request cancelled")
                },
                onResult = { resultCount.incrementAndGet() },
                onFailure = { failureCount.incrementAndGet() },
            )
            assertTrue("search body never ran", started.await(5, TimeUnit.SECONDS))
            // A later request drains the single-thread executor, so it runs only after the cancelled one finished.
            val drained = CountDownLatch(1)
            requests.submit(
                spec = SearchSpec(),
                search = { "ok" },
                onResult = {
                    resultCount.incrementAndGet()
                    drained.countDown()
                },
                onFailure = { failureCount.incrementAndGet() },
            )
            assertTrue("executor did not drain", drained.await(5, TimeUnit.SECONDS))
            assertEquals(0, failureCount.get())
            assertEquals(1, resultCount.get())
        } finally {
            requests.close()
        }
    }

    @Test
    fun superseded_cancellation_does_not_publish() {
        val requests = StorySearchRequests()
        try {
            val firstStarted = CountDownLatch(1)
            val gate = CountDownLatch(1)
            val resultCount = AtomicInteger()
            val failureCount = AtomicInteger()
            requests.submit(
                spec = SearchSpec(),
                search = {
                    firstStarted.countDown()
                    try {
                        gate.await(5, TimeUnit.SECONDS)
                    } catch (ignored: InterruptedException) {
                        // Superseded: the client turns a cancelled transport call into CancellationException.
                    }
                    throw CancellationException("LitXDB request cancelled")
                },
                onResult = { resultCount.incrementAndGet() },
                onFailure = { failureCount.incrementAndGet() },
            )
            assertTrue("first search never ran", firstStarted.await(5, TimeUnit.SECONDS))
            val secondDone = CountDownLatch(1)
            requests.submit(
                spec = SearchSpec(),
                search = { "ok" },
                onResult = {
                    resultCount.incrementAndGet()
                    secondDone.countDown()
                },
                onFailure = { failureCount.incrementAndGet() },
            )
            gate.countDown()
            assertTrue("superseding request did not publish", secondDone.await(5, TimeUnit.SECONDS))
            assertEquals(0, failureCount.get())
            assertEquals(1, resultCount.get())
        } finally {
            requests.close()
        }
    }

    @Test
    fun normal_failure_still_reaches_onFailure() {
        val requests = StorySearchRequests()
        try {
            val failed = CountDownLatch(1)
            val failure = AtomicReference<Throwable?>(null)
            val resultCount = AtomicInteger()
            requests.submit(
                spec = SearchSpec(),
                search = { throw IllegalStateException("boom") },
                onResult = { resultCount.incrementAndGet() },
                onFailure = {
                    failure.set(it)
                    failed.countDown()
                },
            )
            assertTrue("failure was not published", failed.await(5, TimeUnit.SECONDS))
            assertEquals(0, resultCount.get())
            assertEquals("boom", failure.get()?.message)
            assertNull(failure.get()?.cause)
            assertEquals(IllegalStateException::class.java, failure.get()?.javaClass)
        } finally {
            requests.close()
        }
    }
}
