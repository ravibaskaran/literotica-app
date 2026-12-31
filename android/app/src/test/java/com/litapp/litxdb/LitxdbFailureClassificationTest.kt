package com.litapp.litxdb

import com.litapp.data.LitXdbSearchOptions
import java.io.IOException
import java.util.concurrent.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Locks the complete client-side failure mapping: typed transport codes, legacy fake strings,
 * HTTP statuses and cancellation. Every case must stay one logical request with no auto retry.
 */
class LitxdbFailureClassificationTest {

    private class RecordingTransport(
        private val handler: (LitxdbHttpRequest) -> LitxdbHttpResponse,
    ) : LitxdbHttpTransport {
        val requests = mutableListOf<LitxdbHttpRequest>()

        override fun execute(request: LitxdbHttpRequest): LitxdbHttpResponse {
            requests.add(request)
            return handler(request)
        }
    }

    private fun searchWith(response: LitxdbHttpResponse): Pair<LitxdbClientOutcome, RecordingTransport> {
        val transport = RecordingTransport { response }
        return LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0) to transport
    }

    private fun lookupWith(response: LitxdbHttpResponse): Pair<LitxdbLookupOutcome, RecordingTransport> {
        val transport = RecordingTransport { response }
        return LitxdbSearchClient(transport).lookupCategories() to transport
    }

    private data class TransportCase(
        val code: String,
        val failure: LitxdbTransportFailure,
        val message: String,
    )

    private val typedCases = listOf(
        TransportCase(
            LitxdbErrorCode.DNS_FAILURE,
            LitxdbTransportFailure.Dns,
            "Couldn't find LitXDB. Check your connection and try again.",
        ),
        TransportCase(
            LitxdbErrorCode.CONNECT_FAILURE,
            LitxdbTransportFailure.Connect,
            "Couldn't connect to LitXDB. Check your connection and try again.",
        ),
        TransportCase(
            LitxdbErrorCode.TLS_FAILURE,
            LitxdbTransportFailure.Tls,
            "Couldn't make a secure connection to LitXDB. Try again later.",
        ),
        TransportCase(
            LitxdbErrorCode.TIMEOUT,
            LitxdbTransportFailure.Timeout,
            "LitXDB didn't respond in time. Try again.",
        ),
        TransportCase(
            LitxdbErrorCode.IO_FAILURE,
            LitxdbTransportFailure.UnknownIo,
            "Couldn't reach LitXDB. Check your connection and try again.",
        ),
    )

    @Test
    fun typedTransportCodesMapToExactCopyCategoryAndRetryability() {
        for (case in typedCases) {
            val (outcome, transport) = searchWith(LitxdbHttpResponse(status = 0, error = case.code))

            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertEquals(case.code, case.failure, unavailable.failure)
            assertEquals(case.code, case.message, unavailable.message)
            assertTrue(case.code, unavailable.retryable)
            assertEquals(case.code, 1, transport.requests.size)
        }
    }

    @Test
    fun legacyFakeErrorStringsMapToTheSameTypedCategories() {
        val legacy = listOf(
            "timeout" to LitxdbTransportFailure.Timeout,
            "SocketTimeoutException" to LitxdbTransportFailure.Timeout,
            "InterruptedIOException" to LitxdbTransportFailure.Timeout,
            "ConnectException" to LitxdbTransportFailure.Connect,
            "UnknownHostException" to LitxdbTransportFailure.Dns,
            "SSLHandshakeException" to LitxdbTransportFailure.Tls,
        )
        for ((code, failure) in legacy) {
            val (outcome, transport) = searchWith(LitxdbHttpResponse(status = 0, error = code))

            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertEquals(code, failure, unavailable.failure)
            assertTrue(code, unavailable.retryable)
            assertTrue(code, unavailable.message.startsWith("Couldn't") || unavailable.message.contains("didn't"))
            assertEquals(code, 1, transport.requests.size)
        }
    }

    @Test
    fun unknownCodesWithoutAStatusStayRetryableButNonZeroStatusesDoNot() {
        val (zero, zeroTransport) = searchWith(LitxdbHttpResponse(status = 0, error = "unexpected_code"))
        val zeroUnavailable = zero as LitxdbClientOutcome.Unavailable
        assertEquals(LitxdbTransportFailure.UnknownIo, zeroUnavailable.failure)
        assertTrue(zeroUnavailable.retryable)
        assertEquals(1, zeroTransport.requests.size)

        val (http, httpTransport) = searchWith(LitxdbHttpResponse(status = 200, error = "unexpected_code"))
        val httpUnavailable = http as LitxdbClientOutcome.Unavailable
        assertEquals(LitxdbTransportFailure.UnknownIo, httpUnavailable.failure)
        assertFalse(httpUnavailable.retryable)
        assertEquals(1, httpTransport.requests.size)
    }

    @Test
    fun statusZeroWithoutAnErrorCodeIsARetryableUnknownIo() {
        val (outcome, transport) = searchWith(LitxdbHttpResponse(status = 0))
        val unavailable = outcome as LitxdbClientOutcome.Unavailable
        assertEquals(LitxdbTransportFailure.UnknownIo, unavailable.failure)
        assertEquals("Couldn't reach LitXDB. Check your connection and try again.", unavailable.message)
        assertTrue(unavailable.retryable)
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun disallowedAndOversizedFailuresUseExactPolicyCopy() {
        val (disallowed, disallowedTransport) = searchWith(
            LitxdbHttpResponse(status = 0, error = LitxdbErrorCode.DISALLOWED_REQUEST),
        )
        val rejected = disallowed as LitxdbClientOutcome.Rejected
        assertEquals("LitXDB request was not allowed.", rejected.message)
        assertEquals(1, disallowedTransport.requests.size)

        val (tooLarge, tooLargeTransport) = searchWith(
            LitxdbHttpResponse(status = 200, error = LitxdbErrorCode.RESPONSE_TOO_LARGE),
        )
        val unavailable = tooLarge as LitxdbClientOutcome.Unavailable
        assertEquals("LitXDB response is too large.", unavailable.message)
        assertFalse(unavailable.retryable)
        assertNull(unavailable.failure)
        assertEquals(1, tooLargeTransport.requests.size)

        val (lookupDisallowed, _) = lookupWith(
            LitxdbHttpResponse(status = 0, error = LitxdbErrorCode.DISALLOWED_REQUEST),
        )
        assertEquals("LitXDB request was not allowed.", (lookupDisallowed as LitxdbLookupOutcome.Rejected).message)

        val (lookupTooLarge, _) = lookupWith(
            LitxdbHttpResponse(status = 0, error = LitxdbErrorCode.RESPONSE_TOO_LARGE),
        )
        assertFalse((lookupTooLarge as LitxdbLookupOutcome.Unavailable).retryable)
    }

    @Test
    fun requestTimeoutStatusIsATypedRetryableTimeout() {
        val (outcome, transport) = searchWith(LitxdbHttpResponse(status = 408))
        val unavailable = outcome as LitxdbClientOutcome.Unavailable
        assertEquals(LitxdbTransportFailure.Timeout, unavailable.failure)
        assertEquals("LitXDB didn't respond in time. Try again.", unavailable.message)
        assertTrue(unavailable.retryable)
        assertEquals(1, transport.requests.size)

        val (lookup, lookupTransport) = lookupWith(LitxdbHttpResponse(status = 408))
        val lookupUnavailable = lookup as LitxdbLookupOutcome.Unavailable
        assertEquals(LitxdbTransportFailure.Timeout, lookupUnavailable.failure)
        assertTrue(lookupUnavailable.retryable)
        assertEquals(1, lookupTransport.requests.size)
    }

    @Test
    fun honestEmptyResultIsSuccessAndStaysDistinctFromSchemaFailures() {
        val (empty, emptyTransport) = searchWith(LitxdbHttpResponse(200, body = """{"total":0,"results":[]}"""))
        val success = empty as LitxdbClientOutcome.Success
        assertEquals(0, success.parsed.page.total)
        assertTrue(success.parsed.page.items.isEmpty())
        assertEquals(0, success.parsed.rejectedCount)
        assertEquals(1, emptyTransport.requests.size)

        val (malformed, malformedTransport) = searchWith(LitxdbHttpResponse(200, body = """{"total":0}"""))
        assertEquals(
            "LitXDB response is missing a results array.",
            (malformed as LitxdbClientOutcome.Schema).message,
        )
        assertEquals(1, malformedTransport.requests.size)

        val (notJson, notJsonTransport) = searchWith(LitxdbHttpResponse(200, body = "<html>ok</html>"))
        assertEquals(
            "LitXDB returned malformed or unexpected JSON.",
            (notJson as LitxdbClientOutcome.Schema).message,
        )
        assertEquals(1, notJsonTransport.requests.size)
    }

    @Test
    fun httpStatusesNeverTriggerASecondRequest() {
        val challenge = searchWith(LitxdbHttpResponse(403, body = "<html>challenge</html>"))
        assertTrue(challenge.first is LitxdbClientOutcome.Challenge)
        assertEquals(1, challenge.second.requests.size)

        val mitigated = searchWith(LitxdbHttpResponse(503, headers = mapOf("CF-MITIGATED" to "Challenge")))
        assertTrue(mitigated.first is LitxdbClientOutcome.Challenge)
        assertEquals(1, mitigated.second.requests.size)

        val limited = searchWith(LitxdbHttpResponse(429, headers = mapOf("Retry-After" to "7")))
        assertEquals(7, (limited.first as LitxdbClientOutcome.RateLimited).retryAfterSeconds)
        assertEquals(1, limited.second.requests.size)

        for (status in listOf(500, 502, 503, 599)) {
            val (outcome, transport) = searchWith(LitxdbHttpResponse(status))
            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertTrue("status=$status", unavailable.retryable)
            assertNull("status=$status", unavailable.failure)
            assertEquals("status=$status", 1, transport.requests.size)
        }

        for (status in listOf(400, 404, 421, 451)) {
            val (outcome, transport) = searchWith(LitxdbHttpResponse(status))
            assertTrue("status=$status outcome=$outcome", outcome is LitxdbClientOutcome.Rejected)
            assertEquals("status=$status", 1, transport.requests.size)
        }

        for (status in listOf(301, 302, 307)) {
            val (outcome, transport) = searchWith(
                LitxdbHttpResponse(status, headers = mapOf("Location" to "https://evil.example/")),
            )
            assertTrue("status=$status outcome=$outcome", outcome is LitxdbClientOutcome.Rejected)
            assertEquals("status=$status", 1, transport.requests.size)
        }
    }

    @Test
    fun cancellationFromTheTransportIsRethrownAndNothingIsPublished() {
        val byCode = RecordingTransport { LitxdbHttpResponse(status = 0, error = LitxdbErrorCode.CANCELLED) }
        try {
            LitxdbSearchClient(byCode).search("lighthouse", LitXdbSearchOptions(), 0)
            fail("a cancelled transport code must not be published as an outcome")
        } catch (e: CancellationException) {
            assertEquals(1, byCode.requests.size)
        }

        val byException = RecordingTransport { throw CancellationException("litxdb_test_cancel") }
        try {
            LitxdbSearchClient(byException).lookupTags("ocean")
            fail("a transport CancellationException must be rethrown")
        } catch (e: CancellationException) {
            assertEquals(1, byException.requests.size)
        }
    }

    @Test
    fun lookupOutcomesMirrorTheSearchMapping() {
        for (case in typedCases) {
            val (outcome, transport) = lookupWith(LitxdbHttpResponse(status = 0, error = case.code))

            val unavailable = outcome as LitxdbLookupOutcome.Unavailable
            assertEquals(case.code, case.failure, unavailable.failure)
            assertEquals(case.code, case.message, unavailable.message)
            assertTrue(case.code, unavailable.retryable)
            assertEquals(case.code, 1, transport.requests.size)
        }

        val (challenge, challengeTransport) = lookupWith(LitxdbHttpResponse(403))
        assertTrue(challenge is LitxdbLookupOutcome.Challenge)
        assertEquals(1, challengeTransport.requests.size)

        val (limited, limitedTransport) = lookupWith(LitxdbHttpResponse(429, headers = mapOf("Retry-After" to "3")))
        assertEquals(3, (limited as LitxdbLookupOutcome.RateLimited).retryAfterSeconds)
        assertEquals(1, limitedTransport.requests.size)

        val (unavailable, unavailableTransport) = lookupWith(LitxdbHttpResponse(500))
        assertTrue((unavailable as LitxdbLookupOutcome.Unavailable).retryable)
        assertEquals(1, unavailableTransport.requests.size)

        val (rejected, rejectedTransport) = lookupWith(LitxdbHttpResponse(400))
        assertTrue(rejected is LitxdbLookupOutcome.Rejected)
        assertEquals(1, rejectedTransport.requests.size)
    }

    @Test
    fun messagesNeverCarryExceptionTextUrlsQueriesOrAddresses() {
        val leaking = RecordingTransport {
            throw IOException("boom https://litxdb.com/api/search?q=lighthouse from 203.0.113.10")
        }
        val thrown = LitxdbSearchClient(leaking).search("lighthouse", LitXdbSearchOptions(), 0)
        val thrownUnavailable = thrown as LitxdbClientOutcome.Unavailable

        val messages = mutableListOf(thrownUnavailable.message)
        for (case in typedCases) {
            val (outcome, _) = searchWith(LitxdbHttpResponse(status = 0, error = case.code))
            messages.add((outcome as LitxdbClientOutcome.Unavailable).message)
        }
        messages.add(
            (searchWith(LitxdbHttpResponse(0)).first as LitxdbClientOutcome.Unavailable).message,
        )
        messages.add(
            (searchWith(LitxdbHttpResponse(0, error = LitxdbErrorCode.DISALLOWED_REQUEST)).first as LitxdbClientOutcome.Rejected).message,
        )
        messages.add(
            (searchWith(LitxdbHttpResponse(200, error = LitxdbErrorCode.RESPONSE_TOO_LARGE)).first as LitxdbClientOutcome.Unavailable).message,
        )
        messages.add((searchWith(LitxdbHttpResponse(500)).first as LitxdbClientOutcome.Unavailable).message)
        messages.add((searchWith(LitxdbHttpResponse(404)).first as LitxdbClientOutcome.Rejected).message)
        messages.add((searchWith(LitxdbHttpResponse(429)).first as LitxdbClientOutcome.RateLimited).message)

        val forbidden = listOf("boom", "http", "litxdb.com", "q=", "lighthouse", "203.0.113", "Exception", "java.")
        for (message in messages) {
            assertTrue("empty message", message.isNotBlank())
            for (token in forbidden) {
                assertFalse("message leaked $token: $message", message.contains(token))
            }
        }
    }
}
