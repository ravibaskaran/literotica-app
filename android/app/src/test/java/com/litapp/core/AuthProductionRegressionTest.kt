package com.litapp.core

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import java.util.Base64

/**
 * H-02 v2 production-boundary regression coverage for the auth transport, credential
 * validation, strict JWT parsing and proof binding. Offline, synthetic only.
 */
class AuthProductionRegressionTest {
    private val apiClient = LiteroticaApiClient(EndpointConfig.default())
    private val authUrl = "https://auth.literotica.com/check".toHttpUrl()
    private val siteUrl = "https://literotica.com/check".toHttpUrl()

    private fun jwt(payloadJson: String): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"none"}""".toByteArray(Charsets.UTF_8))
        val payload = encoder.encodeToString(payloadJson.toByteArray(Charsets.UTF_8))
        return "$header.$payload.signature"
    }

    private fun cookie(
        name: String,
        value: String,
        host: String = authUrl.host,
        path: String = "/",
        expiresAt: Long = Long.MAX_VALUE,
    ): Cookie = Cookie.Builder()
        .name(name)
        .value(value)
        .hostOnlyDomain(host)
        .path(path)
        .expiresAt(expiresAt)
        .build()

    @Test
    fun malformedCredentialsAndOriginMismatchAreRejectedBeforeNetwork() {
        assertEquals("https://auth.literotica.com", apiClient.authOrigin())
        val token = newFreshAuthAttemptToken(
            1L,
            3L,
            DEFAULT_AUTH_ORIGIN,
            "synthetic-reader",
            "synthetic-password-not-real",
        )
        assertTrue(apiClient.exchangeFresh("   ", "synthetic-password-not-real", token) is FreshAuthTransportResult.Rejected)
        assertTrue(apiClient.exchangeFresh("synthetic-reader", "", token) is FreshAuthTransportResult.Rejected)
        assertTrue(apiClient.exchangeFresh("synthetic-reader", "line\nbreak", token) is FreshAuthTransportResult.Rejected)
        val wrongOrigin = newFreshAuthAttemptToken(
            2L,
            3L,
            "https://www.literotica.com",
            "synthetic-reader",
            "synthetic-password-not-real",
        )
        assertTrue(
            apiClient.exchangeFresh("synthetic-reader", "synthetic-password-not-real", wrongOrigin) is
                FreshAuthTransportResult.Failure,
        )
        assertFalse(areLoginCredentialsWellFormed("", "pw"))
        assertFalse(areLoginCredentialsWellFormed("user", ""))
        assertTrue(areLoginCredentialsWellFormed(" user ", "pass word"))
    }

    @Test
    fun verifyMemberReadRejectsMalformedTokenBeforeNetwork() {
        assertTrue(apiClient.verifyMemberRead("") is MemberReadAcceptance.Rejected)
        assertTrue(apiClient.verifyMemberRead("not-a-jwt") is MemberReadAcceptance.Rejected)
        val rejected = apiClient.verifyMemberRead("a.b.c")
        assertTrue(rejected is MemberReadAcceptance.Rejected)
        assertEquals(MemberReadIssue.InvalidToken, (rejected as MemberReadAcceptance.Rejected).issue)
    }

    @Test
    fun attemptCookieJarReplacesSameNameKeepsHostScopeAndDropsExpiredCookies() {
        val jar = AuthAttemptCookieJar()
        jar.saveFromResponse(authUrl, listOf(cookie("sid", "first")))
        jar.saveFromResponse(authUrl, listOf(cookie("sid", "second")))
        jar.saveFromResponse(authUrl, listOf(cookie("theme", "dark")))
        jar.saveFromResponse(siteUrl, listOf(cookie("sid", "site", host = siteUrl.host)))
        jar.saveFromResponse(authUrl, listOf(cookie("temp", "old", expiresAt = 1L)))

        val sentToAuth = jar.loadForRequest(authUrl)
        assertEquals(setOf("sid", "theme"), sentToAuth.map { it.name }.toSet())
        assertEquals("second", sentToAuth.first { it.name == "sid" }.value)
        assertEquals(2, sentToAuth.size)

        val sentToSite = jar.loadForRequest(siteUrl)
        assertEquals("site", sentToSite.first { it.name == "sid" }.value)
        assertTrue(sentToSite.none { it.value == "second" })

        assertFalse(jar.isEmpty())
        jar.clear()
        assertTrue(jar.isEmpty())
    }

    @Test
    fun authAttemptInheritsBoundedNoRedirectNoRetryTransport() {
        val first = apiClient.beginAuthAttempt()
        val second = apiClient.beginAuthAttempt()

        assertFalse(first.client.followRedirects)
        assertTrue(first.client.retryOnConnectionFailure)
        assertEquals(20_000, first.client.callTimeoutMillis)
        assertSame(first.cookies, first.client.cookieJar)
        assertFalse(first.client.cookieJar === CookieJar.NO_COOKIES)
        assertTrue(first.client.networkInterceptors.any { it is AuthReplayBlockingInterceptor })
        assertTrue(first.client !== second.client)
        assertTrue(first.client.cookieJar !== second.client.cookieJar)

        first.close()
        second.close()
    }

    @Test
    fun authReplayGuardAllowsOnlyOneNetworkAttemptPerLogicalRequest() {
        listOf(
            AuthRequestStage.Login,
            AuthRequestStage.Check,
            AuthRequestStage.Logout,
            AuthRequestStage.MemberRestore,
        ).forEach { stage ->
            val guard = AuthReplayGuard(stage)
            guard.beginAttempt()
            try {
                guard.beginAttempt()
                throw AssertionError("second $stage network attempt should be blocked")
            } catch (blocked: AuthReplayBlockedException) {
                assertEquals(AuthNetworkFailure.Io, classifyAuthNetworkFailure(blocked))
            }
        }
    }

    @Test
    fun authNetworkFailureClassifierUsesNestedCausesAndStageSpecificSafeMessages() {
        assertEquals(
            AuthNetworkFailure.Dns,
            classifyAuthNetworkFailure(IOException("wrapper", UnknownHostException("synthetic-host"))),
        )
        assertEquals(AuthNetworkFailure.Timeout, classifyAuthNetworkFailure(SocketTimeoutException("synthetic")))
        assertEquals(AuthNetworkFailure.Tls, classifyAuthNetworkFailure(SSLException("synthetic")))
        assertEquals(AuthNetworkFailure.Connect, classifyAuthNetworkFailure(ConnectException("synthetic")))
        assertEquals(AuthNetworkFailure.Connect, classifyAuthNetworkFailure(SocketException("synthetic reset")))
        assertEquals(AuthNetworkFailure.Io, classifyAuthNetworkFailure(IOException("synthetic")))

        val messages = mapOf(
            AuthRequestStage.Login to "Sign-in network failure:",
            AuthRequestStage.Check to "Token verification network failure:",
            AuthRequestStage.Logout to "Sign-out network failure:",
            AuthRequestStage.MemberRestore to "Session verification network failure:",
        )
        messages.forEach { (stage, prefix) ->
            val message = authNetworkMessage(stage, AuthNetworkFailure.Dns)
            assertTrue(message.startsWith(prefix))
            assertFalse(message.contains("synthetic-reader"))
            assertFalse(message.contains("synthetic-password-not-real"))
        }
    }

    @Test
    fun strictJwtParseRejectsNonObjectPayloadTrailingGarbageAndInvalidExpiryShapes() {
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""[1,2,3]"""), 1_000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":2000} trailing"""), 1_000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":true}"""), 1_000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":[2000]}"""), 1_000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":2000.5}"""), 1_000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":{}}"""), 1_000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":[42],"exp":2000}"""), 1_000L))
    }

    @Test
    fun clearanceSeedingAndClientStorageRejectNonClearanceCookies() {
        val jar = AuthAttemptCookieJar()
        jar.seedClearance(
            authUrl,
            mapOf(
                "cf_clearance" to "clearance",
                "__cf_bm" to "bot",
                "session" to "must-not-be-seeded",
            ),
        )
        assertEquals(
            setOf("cf_clearance", "__cf_bm"),
            jar.loadForRequest(authUrl).map { it.name }.toSet(),
        )

        apiClient.setCloudflareClearance(
            "synthetic-agent",
            mapOf(
                "cf_clearance" to "clearance",
                "session" to "must-not-be-retained",
                "remember_me" to "must-not-be-retained",
            ),
        )
        val attempt = apiClient.beginAuthAttempt()
        assertEquals(
            setOf("cf_clearance"),
            attempt.cookies.loadForRequest(authUrl).map { it.name }.toSet(),
        )
        attempt.close()
        apiClient.clearCloudflareClearance()
    }

    @Test
    fun clearanceSeedingReplacesSameIdentityDomainScopedCookie() {
        val jar = AuthAttemptCookieJar()
        val stale = Cookie.Builder()
            .name("cf_clearance")
            .value("stale")
            .domain(authUrl.host)
            .path("/")
            .expiresAt(Long.MAX_VALUE)
            .build()
        jar.saveFromResponse(authUrl, listOf(stale))
        jar.seedClearance(authUrl, mapOf("cf_clearance" to "fresh"))
        val clearance = jar.loadForRequest(authUrl).filter { it.name == "cf_clearance" }
        assertEquals(1, clearance.size)
        assertEquals("fresh", clearance.single().value)
    }
}
