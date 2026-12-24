package com.litapp.core

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

/**
 * NA-05 production-boundary regression coverage for the auth transport, login gate
 * short-circuit and strict JWT parsing. Offline, deterministic, synthetic data only.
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
    fun loginRefusesBeforeNetworkWhileProductionGateIsUnavailable() {
        val result = apiClient.login("synthetic-reader", "synthetic-password-not-real")

        assertTrue(result is LiveResult.Unavailable)
        val message = (result as LiveResult.Unavailable).message
        assertTrue(message.isNotBlank())
        assertTrue(message.contains("Native sign-in is disabled", ignoreCase = true))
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
        assertFalse(first.client.retryOnConnectionFailure)
        assertEquals(20_000, first.client.callTimeoutMillis)
        assertSame(first.cookies, first.client.cookieJar)
        assertFalse(first.client.cookieJar === CookieJar.NO_COOKIES)
        assertTrue(first.client !== second.client)
        assertTrue(first.client.cookieJar !== second.client.cookieJar)

        first.close()
        second.close()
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
    fun typedFallbackUsernameIsIgnoredAndBlankClaimFallsBackToNameOnly() {
        val withBlankUsername = jwt("""{"sub":42,"username":"   ","name":"display","exp":2000}""")
        val session = LiteroticaApiClient.parseJwtSession(withBlankUsername, "typed-fallback", 1_000L)
        assertNotNull(session)
        assertEquals(42L, session?.userId)
        assertEquals("display", session?.username)
        assertFalse(session?.username == "typed-fallback")

        val withoutName = jwt("""{"sub":42,"exp":2000}""")
        val empty = LiteroticaApiClient.parseJwtSession(withoutName, "typed-fallback", 1_000L)
        assertEquals("", empty?.username)
    }
}
