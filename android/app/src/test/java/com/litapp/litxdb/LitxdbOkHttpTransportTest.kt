package com.litapp.litxdb

import com.litapp.data.LitXdbSearchOptions
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import java.net.UnknownHostException
import java.security.KeyStore
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.net.SocketFactory
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLException
import javax.net.ssl.SSLServerSocket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager
import okhttp3.Dns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Exercises the real OkHttp routing in [LitxdbOkHttpTransport] against a local synthetic TLS server.
 *
 * DNS answers and socket connects are injected, so no external network is used. The server
 * certificate is a self-signed fixture with SAN dns:litxdb.com, created only for this test.
 */
private const val TEST_STORE_PASSWORD = "changeit"

private const val TEST_CERT_P12_BASE64 = """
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
1SX7Y2akAJXDGrEpXpsjcG2VOfkCAicQ
"""

private val testKeyStore: KeyStore by lazy {
    KeyStore.getInstance("PKCS12").apply {
        load(ByteArrayInputStream(Base64.getMimeDecoder().decode(TEST_CERT_P12_BASE64)), TEST_STORE_PASSWORD.toCharArray())
    }
}

/** Client-side material that trusts only the synthetic fixture certificate. */
private val trustedClientFactory: Pair<SSLSocketFactory, X509TrustManager> by lazy {
    val trustManager = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        .apply { init(testKeyStore) }
        .trustManagers
        .filterIsInstance<X509TrustManager>()
        .single()
    val context = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), null) }
    (context.socketFactory as SSLSocketFactory) to trustManager
}

private fun ipv6(lastByte: Int): InetAddress = InetAddress.getByAddress(
    byteArrayOf(0x20, 0x01, 0x0d, 0xb8.toByte(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, lastByte.toByte()),
)

/** Host text used as the synthetic route key; the SDK stubs type [InetAddress.getHostAddress] as nullable. */
private val InetAddress.host: String get() = hostAddress ?: ""

private val IPV6_DEAD: InetAddress = ipv6(0x20)
private val IPV6_WORKING: InetAddress = ipv6(0x10)
private val IPV4_WORKING: InetAddress = InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1))
private val IPV4_DEAD: InetAddress = InetAddress.getByAddress(byteArrayOf(203.toByte(), 0, 113, 10))

private val SEARCH_REQUEST: LitxdbHttpRequest =
    (buildLitxdbSearchRequest("lighthouse", LitXdbSearchOptions(), 0) as LitxdbBuildResult.Built).request

private data class TestRequest(
    val method: String,
    val path: String,
    val headers: Map<String, String>,
    val body: String,
)

private data class TestReply(
    val status: Int = 200,
    val headers: List<Pair<String, String>> = emptyList(),
    val body: String = """{"total":0,"results":[]}""",
    val closeWithoutResponse: Boolean = false,
    val delayMillis: Long = 0,
    /** Close-delimited body: no Content-Length, so the client can only stop at its own cap. */
    val omitContentLength: Boolean = false,
)

/** One-shot HTTP/1.1 server on 127.0.0.1 with a TLS listener built from the fixture certificate. */
private class TlsTestServer(private val reply: (TestRequest) -> TestReply) : AutoCloseable {
    private val listener: SSLServerSocket = run {
        val keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            .apply { init(testKeyStore, TEST_STORE_PASSWORD.toCharArray()) }
        val context = SSLContext.getInstance("TLS").apply { init(keyManagers.keyManagers, null, null) }
        context.serverSocketFactory.createServerSocket(
            0,
            16,
            InetAddress.getByAddress(byteArrayOf(127, 0, 0, 1)),
        ) as SSLServerSocket
    }
    private val stopped = AtomicBoolean(false)
    private val acceptor = Thread({ acceptLoop() }, "litxdb-test-server").apply {
        isDaemon = true
        start()
    }

    val port: Int get() = listener.localPort
    val requests = CopyOnWriteArrayList<TestRequest>()
    val connections = AtomicInteger()
    val requestCount: Int get() = requests.size

    private fun acceptLoop() {
        while (!stopped.get()) {
            val accepted = try {
                listener.accept()
            } catch (e: IOException) {
                return
            }
            connections.incrementAndGet()
            Thread({ handle(accepted) }, "litxdb-test-connection").apply {
                isDaemon = true
                start()
            }
        }
    }

    private fun handle(accepted: Socket) {
        try {
            val tls = accepted as SSLSocket
            // Bounds every read so a blocked follow-up or an aborted handshake cannot hang the suite.
            tls.soTimeout = 3_000
            tls.use {
                it.startHandshake()
                val input = BufferedInputStream(it.inputStream)
                val requestLine = readHttpLine(input) ?: return
                val headers = LinkedHashMap<String, String>()
                while (true) {
                    val line = readHttpLine(input) ?: return
                    if (line.isEmpty()) break
                    val separator = line.indexOf(':')
                    if (separator > 0) {
                        headers[line.substring(0, separator).trim().lowercase()] =
                            line.substring(separator + 1).trim()
                    }
                }
                val body = readBody(input, headers["content-length"]?.toIntOrNull() ?: 0)
                val parts = requestLine.split(' ')
                val request = TestRequest(parts[0], parts.getOrNull(1).orEmpty(), headers, body)
                requests.add(request)
                val response = reply(request)
                if (response.delayMillis > 0) Thread.sleep(response.delayMillis)
                if (response.closeWithoutResponse) return
                writeResponse(it.outputStream, response)
            }
        } catch (e: Exception) {
            // Expected for aborted handshakes, cancelled calls and blocked follow-ups.
        }
    }

    override fun close() {
        stopped.set(true)
        try {
            listener.close()
        } catch (e: IOException) {
            // Already closed.
        }
        acceptor.interrupt()
    }
}

private fun readHttpLine(input: InputStream): String? {
    val buffer = ByteArrayOutputStream()
    while (true) {
        val byte = input.read()
        if (byte < 0) return if (buffer.size() == 0) null else buffer.toString("ISO-8859-1")
        if (byte == '\n'.code) break
        if (byte != '\r'.code) buffer.write(byte)
    }
    return buffer.toString("ISO-8859-1")
}

private fun readBody(input: InputStream, length: Int): String {
    if (length <= 0) return ""
    val bytes = ByteArray(length)
    var read = 0
    while (read < length) {
        val count = input.read(bytes, read, length - read)
        if (count < 0) break
        read += count
    }
    return String(bytes, 0, read, Charsets.UTF_8)
}

private fun writeResponse(output: OutputStream, response: TestReply) {
    val body = response.body.toByteArray(Charsets.UTF_8)
    val head = buildString {
        append("HTTP/1.1 ${response.status} Test\r\n")
        response.headers.forEach { (name, value) -> append("$name: $value\r\n") }
        if (response.headers.none { (name, _) -> name.equals("content-length", ignoreCase = true) } &&
            !response.omitContentLength
        ) {
            append("Content-Length: ${body.size}\r\n")
        }
        append("Connection: close\r\n\r\n")
    }
    output.write(head.toByteArray(Charsets.ISO_8859_1))
    output.write(body)
    output.flush()
}

/**
 * Socket factory that records each address OkHttp routes to and either connects the synthetic
 * loopback server or throws a ConnectException for an address marked as unreachable.
 */
private class RoutingSocketFactory(
    private val serverPort: Int,
    private val deadHosts: Set<String>,
    private val attempts: MutableList<String>,
    private val beforeConnect: ((String) -> Unit)? = null,
) : SocketFactory() {
    override fun createSocket(): Socket = RoutingSocket()

    private fun unusedOverload(): Nothing = throw UnsupportedOperationException("unused socket factory overload")

    override fun createSocket(host: String, port: Int): Socket = unusedOverload()
    override fun createSocket(host: String, port: Int, localHost: InetAddress, localPort: Int): Socket = unusedOverload()
    override fun createSocket(host: InetAddress, port: Int): Socket = unusedOverload()
    override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int): Socket =
        unusedOverload()

    private inner class RoutingSocket : Socket() {
        private val delegate = Socket()

        override fun connect(endpoint: SocketAddress, timeout: Int) {
            val target = endpoint as InetSocketAddress
            val host = target.address.host
            synchronized(attempts) { attempts.add(host) }
            beforeConnect?.invoke(host)
            if (host in deadHosts) throw ConnectException("synthetic route down")
            delegate.connect(InetSocketAddress(InetAddress.getLoopbackAddress(), serverPort), timeout)
        }

        override fun getInputStream(): InputStream = delegate.getInputStream()
        override fun getOutputStream(): OutputStream = delegate.getOutputStream()
        override fun setSoTimeout(timeout: Int) { delegate.soTimeout = timeout }
        override fun getSoTimeout(): Int = delegate.soTimeout
        override fun setTcpNoDelay(on: Boolean) { delegate.tcpNoDelay = on }
        override fun setKeepAlive(on: Boolean) { delegate.keepAlive = on }
        override fun setReuseAddress(on: Boolean) { delegate.reuseAddress = on }
        override fun close() { delegate.close() }
        override fun isClosed(): Boolean = delegate.isClosed
        override fun isConnected(): Boolean = delegate.isConnected
        override fun isBound(): Boolean = delegate.isBound
        override fun isInputShutdown(): Boolean = delegate.isInputShutdown
        override fun isOutputShutdown(): Boolean = delegate.isOutputShutdown
        override fun shutdownInput() { delegate.shutdownInput() }
        override fun shutdownOutput() { delegate.shutdownOutput() }
        override fun getInetAddress(): InetAddress = delegate.inetAddress
        override fun getPort(): Int = delegate.port
        override fun getLocalAddress(): InetAddress = delegate.localAddress
        override fun getLocalPort(): Int = delegate.localPort
        override fun toString(): String = "litxdb-test-socket"
    }
}

private fun dnsOf(addresses: List<InetAddress>): Dns = object : Dns {
    override fun lookup(hostname: String): List<InetAddress> = addresses
}

private fun transportFor(
    server: TlsTestServer,
    dnsAddresses: List<InetAddress>,
    deadHosts: Set<String> = emptySet(),
    attempts: MutableList<String> = mutableListOf(),
    connectionRecovery: Boolean = true,
    callTimeoutMillis: Long = 5_000,
    readTimeoutMillis: Long = 3_000,
    beforeConnect: ((String) -> Unit)? = null,
    trustFixture: Boolean = true,
    dnsResolver: Dns? = null,
): LitxdbOkHttpTransport {
    val socketFactory = RoutingSocketFactory(server.port, deadHosts, attempts, beforeConnect)
    val dns = dnsResolver ?: dnsOf(dnsAddresses)
    return if (trustFixture) {
        LitxdbOkHttpTransport(
            dns = dns,
            socketFactory = socketFactory,
            sslSocketFactory = trustedClientFactory.first,
            trustManager = trustedClientFactory.second,
            connectionRecovery = connectionRecovery,
            connectTimeoutMillis = 3_000,
            readTimeoutMillis = readTimeoutMillis,
            writeTimeoutMillis = 3_000,
            callTimeoutMillis = callTimeoutMillis,
        )
    } else {
        LitxdbOkHttpTransport(
            dns = dns,
            socketFactory = socketFactory,
            connectionRecovery = connectionRecovery,
            connectTimeoutMillis = 3_000,
            readTimeoutMillis = readTimeoutMillis,
            writeTimeoutMillis = 3_000,
            callTimeoutMillis = callTimeoutMillis,
        )
    }
}

class LitxdbOkHttpTransportTest {

    @Test
    fun reproductionWithoutRecoveryStopsAtTheFirstUnreachableAddress() {
        TlsTestServer { TestReply() }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV6_DEAD, IPV4_WORKING),
                deadHosts = setOf(IPV6_DEAD.host),
                attempts = attempts,
                connectionRecovery = false,
            )

            val response = transport.execute(SEARCH_REQUEST)

            assertEquals(0, response.status)
            assertEquals(LitxdbErrorCode.CONNECT_FAILURE, response.error)
            assertEquals(listOf(IPV6_DEAD.host), attempts)
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun recoveryReachesTheNextAddressAndSendsExactlyOneRequest() {
        TlsTestServer { TestReply() }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV6_DEAD, IPV4_WORKING),
                deadHosts = setOf(IPV6_DEAD.host),
                attempts = attempts,
            )

            val outcome = LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0)

            assertTrue("outcome=$outcome", outcome is LitxdbClientOutcome.Success)
            assertEquals(listOf(IPV6_DEAD.host, IPV4_WORKING.host), attempts)
            assertEquals(1, server.requestCount)
            assertEquals(1, server.connections.get())
            val request = server.requests.single()
            assertEquals("POST", request.method)
            assertEquals("/api/search", request.path)
            assertEquals("litxdb.com", request.headers["host"])
            assertTrue(request.body.contains("\"q\":\"lighthouse\""))
        }
    }

    @Test
    fun workingIpv6FirstIsUsedWithoutTouchingTheDeadIpv4Route() {
        TlsTestServer { TestReply() }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV6_WORKING, IPV4_DEAD),
                deadHosts = setOf(IPV4_DEAD.host),
                attempts = attempts,
            )

            val response = transport.execute(SEARCH_REQUEST)

            assertEquals(200, response.status)
            assertEquals(listOf(IPV6_WORKING.host), attempts)
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun ipv4OnlyAddressSucceedsWithOneRequest() {
        TlsTestServer { TestReply() }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV4_WORKING),
                attempts = attempts,
            )

            val outcome = LitxdbSearchClient(transport).search("", LitXdbSearchOptions(), 0)

            assertTrue("outcome=$outcome", outcome is LitxdbClientOutcome.Success)
            assertEquals(listOf(IPV4_WORKING.host), attempts)
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun everyRouteDownYieldsTypedConnectFailureAndBoundedAttempts() {
        TlsTestServer { TestReply() }.use { server ->
            val attempts = mutableListOf<String>()
            val dead = setOf(IPV6_DEAD.host, IPV4_DEAD.host)
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV6_DEAD, IPV4_DEAD),
                deadHosts = dead,
                attempts = attempts,
            )

            val outcome = LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0)

            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertEquals(LitxdbTransportFailure.Connect, unavailable.failure)
            assertTrue(unavailable.retryable)
            assertEquals("Couldn't connect to LitXDB. Check your connection and try again.", unavailable.message)
            assertEquals(dead, attempts.toSet())
            assertTrue("attempts=$attempts", attempts.size <= 4)
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun cancelActiveDuringAddressFallbackReturnsCancelledWithoutSending() {
        TlsTestServer { TestReply() }.use { server ->
            val attempts = mutableListOf<String>()
            val firstAttemptStarted = CountDownLatch(1)
            val releaseFirstAttempt = CountDownLatch(1)
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV6_DEAD, IPV4_WORKING),
                deadHosts = setOf(IPV6_DEAD.host),
                attempts = attempts,
                callTimeoutMillis = 8_000,
                beforeConnect = { host ->
                    if (host == IPV6_DEAD.host) {
                        firstAttemptStarted.countDown()
                        releaseFirstAttempt.await(5, TimeUnit.SECONDS)
                    }
                },
            )
            val response = AtomicReference<LitxdbHttpResponse>()
            val worker = Thread({ response.set(transport.execute(SEARCH_REQUEST)) }, "litxdb-cancel-test")
            worker.isDaemon = true
            worker.start()

            assertTrue(firstAttemptStarted.await(5, TimeUnit.SECONDS))
            transport.cancelActive()
            releaseFirstAttempt.countDown()
            worker.join(5_000)

            assertFalse("execute did not return after cancelActive", worker.isAlive)
            assertEquals(0, response.get().status)
            assertEquals(LitxdbErrorCode.CANCELLED, response.get().error)
            // Whether OkHttp briefly reaches the second route is not asserted; no request may be written.
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun serverClosingAfterTheRequestIsNeverRetriedOverTheWire() {
        TlsTestServer { TestReply(closeWithoutResponse = true) }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                // Two viable routes, so a post-send follow-up has somewhere to go if OkHttp tries one.
                dnsAddresses = listOf(IPV6_WORKING, IPV4_WORKING),
                attempts = attempts,
            )

            val outcome = LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0)

            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertTrue(unavailable.retryable)
            // A close after the request was written is a post-send I/O failure, not a connect failure.
            assertEquals(LitxdbTransportFailure.UnknownIo, unavailable.failure)
            // OkHttp 4.12.1 does retry a request whose connection dies after the write. The second
            // attempt opens a connection but the replay guard refuses it before any request byte, so
            // the server sees two connections and exactly one HTTP request.
            assertEquals(
                "attempts=$attempts connections=${server.connections.get()}",
                1,
                server.requestCount,
            )
            assertEquals("attempts=$attempts", 2, attempts.size)
            assertEquals("attempts=$attempts", 2, server.connections.get())
        }
    }

    @Test
    fun serverStatusesAreClassifiedFromOneOutboundRequest() {
        // 408 without Retry-After: OkHttp follows up once; the replay guard refuses the second write.
        assertStatusReply(TestReply(status = 408, body = ""), expectedConnections = 2) { outcome ->
            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertTrue(unavailable.retryable)
            assertEquals(LitxdbTransportFailure.Timeout, unavailable.failure)
            assertEquals("LitXDB didn't respond in time. Try again.", unavailable.message)
        }
        // 503 without Retry-After: this OkHttp version does not follow up, so the guard is not involved.
        assertStatusReply(TestReply(status = 503, body = ""), expectedConnections = 1) { outcome ->
            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertTrue(unavailable.retryable)
            assertNull(unavailable.failure)
            assertEquals("LitXDB is temporarily unavailable.", unavailable.message)
        }
        // 503 with Retry-After: 0 is the automatic follow-up path: the guard returns the stored
        // response headers and no body, and the client still classifies the first response.
        assertStatusReply(
            TestReply(status = 503, headers = listOf("Retry-After" to "0"), body = ""),
            expectedConnections = 2,
        ) { outcome ->
            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertTrue(unavailable.retryable)
            assertNull(unavailable.failure)
            assertEquals("LitXDB is temporarily unavailable.", unavailable.message)
        }
        assertStatusReply(
            TestReply(status = 503, headers = listOf("Cf-Mitigated" to "challenge"), body = ""),
            expectedConnections = 1,
        ) {
            val challenge = it as LitxdbClientOutcome.Challenge
            assertEquals("LitXDB requires a browser check.", challenge.message)
        }
        assertStatusReply(TestReply(status = 421, body = ""), expectedConnections = 1) { outcome ->
            val rejected = outcome as LitxdbClientOutcome.Rejected
            assertEquals("LitXDB rejected the request.", rejected.message)
        }
    }

    private fun assertStatusReply(
        reply: TestReply,
        expectedConnections: Int,
        assertOutcome: (LitxdbClientOutcome) -> Unit,
    ) {
        TlsTestServer { reply }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV4_WORKING),
                attempts = attempts,
            )

            val outcome = LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0)

            assertOutcome(outcome)
            assertEquals(
                "status ${reply.status} attempts=$attempts connections=${server.connections.get()}",
                1,
                server.requestCount,
            )
            assertEquals(
                "status ${reply.status} attempts=$attempts requests=${server.requestCount}",
                expectedConnections,
                server.connections.get(),
            )
        }
    }

    @Test
    fun untrustedCertificateFailsAsTlsWithoutAFollowUpRequest() {
        TlsTestServer { TestReply() }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV4_WORKING),
                attempts = attempts,
                trustFixture = false,
            )

            val response = transport.execute(SEARCH_REQUEST)

            assertEquals(0, response.status)
            assertEquals(LitxdbErrorCode.TLS_FAILURE, response.error)
            assertEquals(0, server.requestCount)
            assertTrue(server.connections.get() >= 1)

            val outcome = LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0)
            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertEquals(LitxdbTransportFailure.Tls, unavailable.failure)
            assertTrue(unavailable.retryable)
            assertEquals("Couldn't make a secure connection to LitXDB. Try again later.", unavailable.message)
        }
    }

    @Test
    fun fixtureCertificateOnlyNamesLitxdbCom() {
        TlsTestServer { TestReply() }.use { server ->
            Socket(InetAddress.getLoopbackAddress(), server.port).use { raw ->
                val tls = trustedClientFactory.first
                    .createSocket(raw, "other.example", server.port, true) as SSLSocket
                tls.sslParameters = tls.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                try {
                    tls.startHandshake()
                    fail("the fixture certificate must not verify for a host it does not name")
                } catch (e: SSLException) {
                    // Expected: SAN is dns:litxdb.com only.
                }
            }
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun callDeadlineProducesTypedTimeoutNotCancellation() {
        TlsTestServer { TestReply(delayMillis = 1_500) }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV4_WORKING),
                attempts = attempts,
                callTimeoutMillis = 250,
            )

            val startedAt = System.nanoTime()
            val outcome = LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0)
            val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000

            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertEquals(LitxdbTransportFailure.Timeout, unavailable.failure)
            assertTrue(unavailable.retryable)
            assertEquals("LitXDB didn't respond in time. Try again.", unavailable.message)
            assertTrue("deadline did not fire before the reply: ${elapsedMillis}ms", elapsedMillis < 1_500)
            assertEquals(1, server.requestCount)
            assertEquals(listOf(IPV4_WORKING.host), attempts)
        }
    }

    @Test
    fun declaredOversizedBodyIsRejectedWithoutSecondRequest() {
        TlsTestServer {
            TestReply(
                headers = listOf("Content-Length" to (LITXDB_MAX_RESPONSE_BYTES + 1).toString()),
                body = "",
            )
        }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV4_WORKING),
                attempts = attempts,
            )

            val outcome = LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0)

            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertFalse(unavailable.retryable)
            assertEquals("LitXDB response is too large.", unavailable.message)
            assertEquals(1, server.requestCount)
        }
    }

    @Test
    fun dnsFailureIsTypedAndSendsNothing() {
        TlsTestServer { TestReply() }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = emptyList(),
                attempts = attempts,
                dnsResolver = object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> =
                        throw UnknownHostException("synthetic lookup failure")
                },
            )

            val outcome = LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0)

            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertEquals(LitxdbTransportFailure.Dns, unavailable.failure)
            assertTrue(unavailable.retryable)
            assertEquals("Couldn't find LitXDB. Check your connection and try again.", unavailable.message)
            assertEquals(0, server.requestCount)
            assertTrue("attempts=$attempts", attempts.isEmpty())
        }
    }

    @Test
    fun readTimeoutProducesTypedTimeoutWithOneRequest() {
        TlsTestServer { TestReply(delayMillis = 1_500) }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV4_WORKING),
                attempts = attempts,
                readTimeoutMillis = 400,
            )

            val startedAt = System.nanoTime()
            val outcome = LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0)
            val elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000

            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertEquals(LitxdbTransportFailure.Timeout, unavailable.failure)
            assertTrue(unavailable.retryable)
            assertEquals("LitXDB didn't respond in time. Try again.", unavailable.message)
            assertTrue("read timeout did not fire before the reply: ${elapsedMillis}ms", elapsedMillis < 1_500)
            assertEquals(1, server.requestCount)
            assertEquals(listOf(IPV4_WORKING.host), attempts)
        }
    }

    @Test
    fun streamedOversizedBodyIsRejectedWithoutSecondRequest() {
        val oversized = "x".repeat(LITXDB_MAX_RESPONSE_BYTES + 16)
        TlsTestServer { TestReply(body = oversized, omitContentLength = true) }.use { server ->
            val attempts = mutableListOf<String>()
            val transport = transportFor(
                server = server,
                dnsAddresses = listOf(IPV4_WORKING),
                attempts = attempts,
            )

            val outcome = LitxdbSearchClient(transport).search("lighthouse", LitXdbSearchOptions(), 0)

            val unavailable = outcome as LitxdbClientOutcome.Unavailable
            assertFalse(unavailable.retryable)
            assertEquals("LitXDB response is too large.", unavailable.message)
            assertEquals(1, server.requestCount)
        }
    }
}
