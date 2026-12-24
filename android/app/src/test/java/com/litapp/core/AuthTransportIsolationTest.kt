package com.litapp.core

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthTransportIsolationTest {

    private val apiClient = LiteroticaApiClient(EndpointConfig.default())
    private val authUrl = "https://auth.literotica.com/check".toHttpUrl()

    private fun cookie(name: String, value: String): Cookie =
        Cookie.Builder()
            .name(name)
            .value(value)
            .hostOnlyDomain(authUrl.host)
            .path("/")
            .expiresAt(Long.MAX_VALUE)
            .build()

    @Test
    fun isolatedCookieScopesDoNotShareCookies() {
        val first = AuthAttemptCookieJar()
        val second = AuthAttemptCookieJar()

        first.saveFromResponse(authUrl, listOf(cookie("sid", "first")))

        assertEquals(listOf("first"), first.loadForRequest(authUrl).map { it.value })
        assertTrue(second.loadForRequest(authUrl).isEmpty())

        second.saveFromResponse(authUrl, listOf(cookie("sid", "second")))

        assertEquals(listOf("first"), first.loadForRequest(authUrl).map { it.value })
        assertEquals(listOf("second"), second.loadForRequest(authUrl).map { it.value })
    }

    @Test
    fun overlappingAttemptsUseSeparateJarsAndClearingOneLeavesTheOtherIntact() {
        val first = apiClient.beginAuthAttempt()
        val second = apiClient.beginAuthAttempt()

        assertNotSame(first.cookies, second.cookies)
        assertNotSame(first.client.cookieJar, second.client.cookieJar)
        assertSame(first.cookies, first.client.cookieJar)
        assertSame(second.cookies, second.client.cookieJar)

        first.cookies.saveFromResponse(authUrl, listOf(cookie("sid", "first")))
        second.cookies.saveFromResponse(authUrl, listOf(cookie("sid", "second")))

        first.close()

        assertTrue(first.cookies.isEmpty())
        assertTrue(first.client.cookieJar.loadForRequest(authUrl).isEmpty())
        assertEquals(listOf("second"), second.cookies.loadForRequest(authUrl).map { it.value })

        second.close()
        assertTrue(second.cookies.isEmpty())
    }

    @Test
    fun lateLogoutUsesPublicTransportAndDoesNotTouchActiveAttemptCookies() {
        val attempt = apiClient.beginAuthAttempt()
        attempt.cookies.saveFromResponse(authUrl, listOf(cookie("sid", "inflight")))

        val plan = apiClient.logoutTransportPlan()

        assertNull(plan.cookiesToClearAfter)
        assertSame(CookieJar.NO_COOKIES, plan.client.cookieJar)
        assertNotSame(attempt.client, plan.client)
        assertNotSame(attempt.cookies, plan.client.cookieJar)
        assertTrue(plan.client.cookieJar.loadForRequest(authUrl).isEmpty())

        // Exercise logout's post-request cleanup path without touching the network.
        plan.cookiesToClearAfter?.clear()

        assertEquals(listOf("inflight"), attempt.cookies.loadForRequest(authUrl).map { it.value })
        attempt.close()
        assertTrue(attempt.cookies.isEmpty())
    }
}
