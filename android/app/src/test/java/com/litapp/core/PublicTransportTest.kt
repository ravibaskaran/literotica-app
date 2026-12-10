package com.litapp.core

import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPOutputStream
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PublicTransportTest {
    @get:Rule val server = MockWebServer()

    private fun transport(limit: Int = 1024) = PublicTransport(server.url("/"), limit)

    @Test fun classifiesHeadersWithoutHandingOffBodyOrRetrying() {
        val client = transport(8)
        val cases = listOf(
            Triple(200, "challenge", TransportError.ChallengeConfirmed),
            Triple(403, "ChAlLeNgE", TransportError.ChallengeConfirmed),
            Triple(503, "challenge", TransportError.ChallengeConfirmed),
            Triple(401, null, TransportError.Restricted),
            Triple(403, null, TransportError.Restricted),
            Triple(451, null, TransportError.Restricted),
            Triple(404, null, TransportError.NotFoundRemote),
            Triple(429, null, TransportError.Unavailable),
            Triple(500, null, TransportError.Unavailable),
        )
        cases.forEach { (status, header, expected) ->
            val fixture = MockResponse().setResponseCode(status).setBody("x".repeat(40))
                .addHeader("Retry-After", "0")
            if (header != null) fixture.addHeader("cf-mitigated", header)
            server.enqueue(fixture)
            // A fallback response makes any unintended follow-up fail the assertion immediately.
            val before = server.requestCount
            assertEquals(FetchResult.Failed(expected), client.request(server.url("/"), 1).fetch())
            assertEquals(before + 1, server.requestCount)
        }
    }

    @Test fun followsOnlySameOriginAndNeverSendsServerCookies() {
        server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", "/works/part-one")
            .addHeader("Set-Cookie", "fixture=synthetic; Path=/"))
        server.enqueue(MockResponse().setBody("fixture").addHeader("Content-Type", "text/plain; charset=UTF-8"))
        val client = transport()
        val result = client.request(server.url("/old"), 9).fetch() as FetchResult.Body
        assertEquals(server.url("/works/part-one"), result.record.finalUrl)
        assertEquals(server.url("/works/part-two"), result.record.finalUrl.resolve("part-two"))
        assertEquals("text/plain; charset=UTF-8", result.record.contentType)
        assertEquals("UTF-8", result.record.charset)
        assertEquals(9L, result.record.generation)
        assertEquals(200, result.record.status)
        assertNull(server.takeRequest().getHeader("Cookie"))
        assertNull(server.takeRequest().getHeader("Cookie"))
        server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", "https://different.invalid/"))
        assertEquals(FetchResult.Failed(TransportError.Restricted), client.request(server.url("/"), 10).fetch())
        assertEquals(3, server.requestCount)
    }

    @Test fun boundsChunkedAndDecompressedBodiesAndRejectsTruncation() {
        val client = transport(16)
        val url = server.url("/")
        server.enqueue(MockResponse().setBody("a".repeat(17)))
        server.enqueue(MockResponse().setChunkedBody("a".repeat(17), 3))
        val compressed = ByteArrayOutputStream().apply {
            GZIPOutputStream(this).use { it.write("a".repeat(80).toByteArray()) }
        }.toByteArray()
        server.enqueue(MockResponse().setBody(Buffer().write(compressed)).addHeader("Content-Encoding", "gzip"))
        repeat(3) { assertEquals(FetchResult.Failed(TransportError.PayloadTooLarge), client.request(url, 1).fetch()) }
        server.enqueue(MockResponse().setBody("short").setHeader("Content-Length", "12")
            .setSocketPolicy(SocketPolicy.DISCONNECT_AT_END))
        assertEquals(FetchResult.Failed(TransportError.Unavailable), client.request(url, 1).fetch())
        server.enqueue(MockResponse().setChunkedBody("a".repeat(16), 5))
        assertEquals(16, (client.request(url, 1).fetch() as FetchResult.Body).record.bytes.size)
    }

    @Test fun cancellationStopsTheCallAndPreventsHandoff() {
        server.enqueue(MockResponse().setBody("fixture").setBodyDelay(30, TimeUnit.SECONDS))
        val run = transport().request(server.url("/"), 1)
        val executor = Executors.newSingleThreadExecutor()
        try {
            val fetch = executor.submit<FetchResult> { run.fetch() }
            assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            run.cancel()
            assertEquals(FetchResult.Cancelled, fetch.get(5, TimeUnit.SECONDS))
            val record = ResponseRecord(byteArrayOf(), server.url("/"), 200, null, null, 1)
            assertNull(run.handOff(record) { error("Cancelled request reached parser") })
            assertEquals(1, server.requestCount)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test fun failuresAreExhaustiveAndDistinct() {
        val states = TransportError.entries.map { it.readerFailure() } + CoreError.entries.map { it.readerFailure() }
        assertEquals(ReaderFailure.entries.toSet(), states.toSet())
        assertEquals(states.size, states.toSet().size)
        assertEquals(FetchResult.Failed(TransportError.Offline), transport().request(server.url("/"), 1, offline = true).fetch())
        assertEquals(0, server.requestCount)
    }
}
