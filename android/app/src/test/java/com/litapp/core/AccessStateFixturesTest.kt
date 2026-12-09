package com.litapp.core

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class AccessStateFixturesTest {
    @get:Rule val server = MockWebServer()

    private data class Case(
        val id: String,
        val sourceUrl: String,
        val status: Int,
        val contentType: String,
        val headerName: String,
        val headerValue: String,
        val bodyFile: String,
        val bodyBytes: Int,
        val transportState: String,
    )

    private fun repositoryRoot(): Path {
        var path: Path? = Paths.get(System.getProperty("user.dir")).toAbsolutePath()
        while (path != null) {
            if (Files.isRegularFile(path.resolve("fixtures/access-state/cases.tsv"))) return path
            path = path.parent
        }
        throw AssertionError("Synthetic access-state fixtures were not found")
    }

    private fun cases(root: Path): List<Case> = Files.readAllLines(
        root.resolve("fixtures/access-state/cases.tsv"), StandardCharsets.UTF_8,
    ).filter { it.isNotBlank() && !it.startsWith("#") }.map { line ->
        val fields = line.split('\t')
        assertEquals("Malformed synthetic fixture manifest row", 10, fields.size)
        Case(
            id = fields[0], sourceUrl = fields[1], status = fields[2].toInt(),
            contentType = fields[3], headerName = fields[4], headerValue = fields[5],
            bodyFile = fields[6], bodyBytes = fields[7].ifBlank { "0" }.toInt(),
            transportState = fields[8],
        )
    }

    @Test fun syntheticCasesUseLoopbackAndProduceDistinctTransportStates() {
        val root = repositoryRoot()
        val cases = cases(root)
        assertEquals(setOf("normal", "generic-denial", "challenge", "unparseable-200", "over-cap"),
            cases.map { it.id }.toSet())
        val observed = mutableMapOf<String, String>()

        cases.forEach { case ->
            val anchor = case.sourceUrl.toHttpUrl()
            assertTrue("${case.id} anchor must use the reserved .invalid domain", anchor.host.endsWith(".invalid"))
            assertEquals("https", anchor.scheme)

            val bytes = if (case.bodyFile.isNotEmpty()) {
                Files.readAllBytes(root.resolve("fixtures/access-state/${case.bodyFile}"))
            } else {
                ByteArray(case.bodyBytes) { 'x'.code.toByte() }
            }
            val fixture = MockResponse().setResponseCode(case.status).setBody(Buffer().write(bytes))
                .addHeader("Content-Type", case.contentType)
            if (case.headerName.isNotEmpty()) fixture.addHeader(case.headerName, case.headerValue)
            server.enqueue(fixture)

            val requestUrl = server.url("/synthetic/${case.id}")
            val result = PublicTransport(server.url("/"), 1024 * 1024).request(requestUrl, 1).fetch()
            val request = requireNotNull(server.takeRequest(5, TimeUnit.SECONDS)) {
                "${case.id} did not reach loopback MockWebServer"
            }
            assertEquals("/synthetic/${case.id}", request.path)
            assertNull("Synthetic request must not replay cookies", request.getHeader("Cookie"))

            val state = when (result) {
                is FetchResult.Body -> {
                    assertEquals(case.status, result.record.status)
                    assertArrayEquals(bytes, result.record.bytes)
                    assertTrue(case.transportState == "Body")
                    "Body"
                }
                is FetchResult.Failed -> result.error.readerFailure().name
                FetchResult.Cancelled -> "Cancelled"
            }
            assertEquals(case.id, case.transportState, state)
            observed[case.id] = state
        }

        assertEquals(setOf("Body", "Restricted", "VerificationRequired", "PayloadTooLarge"), observed.values.toSet())
        assertEquals(cases.size, server.requestCount)
    }

    @Test fun scopedFixtureAndQaDenylistScanFindsNoSensitiveData() {
        val root = repositoryRoot()
        val files = mutableListOf<Path>()
        Files.walk(root.resolve("fixtures")).use { paths ->
            paths.filter(Files::isRegularFile).forEach(files::add)
        }
        listOf(
            root.resolve("docs/delivery/PROGRESS.md"),
            root.resolve("docs/delivery/DEVICE-TEST-CHECKLIST.md"),
        ).filter(Files::isRegularFile).forEach(files::add)
        root.toFile().walkTopDown()
            .onEnter { it.name !in setOf(".git", ".gradle", ".kotlin", "build", "target", "node_modules") }
            .filter { it.isFile && it.extension.equals("log", ignoreCase = true) }
            .forEach { files.add(it.toPath()) }

        val forbidden = listOf(
            "cf_clearance" to Regex("cf_clearance", RegexOption.IGNORE_CASE),
            "__cf_bm" to Regex("__cf_bm", RegexOption.IGNORE_CASE),
            "Set-Cookie" to Regex("Set-Cookie", RegexOption.IGNORE_CASE),
            "Cookie:" to Regex("Cookie:", RegexOption.IGNORE_CASE),
            "Authorization:" to Regex("Authorization:", RegexOption.IGNORE_CASE),
        ) + listOfNotNull(System.getenv("LITAPP_TEST_ACCOUNT_USERNAME")?.trim()?.takeIf(String::isNotEmpty)
            ?.let { "test account username" to Regex(Regex.escape(it), RegexOption.IGNORE_CASE) })
        val privateUrl = Regex("https?://(?:www\\.)?literotica\\.com/my/[^\\s\"'<>]*\\?[^\\s\"'<>]*",
            RegexOption.IGNORE_CASE)

        files.distinct().forEach { file ->
            val text = Files.readString(file, StandardCharsets.UTF_8)
            val path = root.relativize(file).toString().replace('\\', '/')
            forbidden.forEach { (label, pattern) ->
                assertFalse("Denylist violation in $path ($label)", pattern.containsMatchIn(text))
            }
            assertFalse("Denylist violation in $path (private member URL)", privateUrl.containsMatchIn(text))
        }
    }

    @Test fun malformedSuccessMapsToUnsupportedMarkupInsteadOfAConnectionFailure() {
        // The Rust shared-fixture test supplies this exact parser outcome.
        assertEquals(ReaderFailure.UnsupportedMarkup, CoreError.UnsupportedMarkup.readerFailure())
    }
}
