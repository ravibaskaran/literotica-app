package com.litapp.core

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeAuthExchangeTest {
    private val authUrl = "https://auth.literotica.com/check".toHttpUrl()
    private val siteUrl = "https://www.literotica.com/".toHttpUrl()

    private fun cookie(
        name: String,
        value: String,
        host: String = authUrl.host,
        expiresAt: Long = Long.MAX_VALUE,
    ): Cookie = Cookie.Builder()
        .name(name)
        .value(value)
        .hostOnlyDomain(host)
        .path("/")
        .expiresAt(expiresAt)
        .build()

    @Test
    fun loginBodyAcceptsJsonOrPlainSuccessAndRejectsHtmlChallengeErrorsAndOversize() {
        assertEquals(LoginBodyCheck.Accepted, validateLoginResponseBody("""{"status":"ok"}"""))
        assertEquals(LoginBodyCheck.Accepted, validateLoginResponseBody("""{"user":{"id":1}}"""))
        assertEquals(LoginBodyCheck.Accepted, validateLoginResponseBody("ok"))
        assertEquals(LoginBodyCheck.Empty, validateLoginResponseBody(""))
        assertEquals(LoginBodyCheck.Empty, validateLoginResponseBody(null))
        assertEquals(LoginBodyCheck.ChallengePage, validateLoginResponseBody("<html>Just a moment...</html>"))
        assertEquals(LoginBodyCheck.ChallengePage, validateLoginResponseBody("""{"body":"cf-browser-verification"}"""))
        assertEquals(LoginBodyCheck.HtmlPage, validateLoginResponseBody("<html><body>Login</body></html>"))
        assertEquals(LoginBodyCheck.MalformedJson, validateLoginResponseBody("""{"status":"""))
        assertEquals(LoginBodyCheck.MalformedJson, validateLoginResponseBody("""{"status":"ok"} trailing"""))
        assertEquals(LoginBodyCheck.ErrorResponse, validateLoginResponseBody("""{"success":false}"""))
        assertEquals(LoginBodyCheck.ErrorResponse, validateLoginResponseBody("""{"ok":false}"""))
        assertEquals(LoginBodyCheck.ErrorResponse, validateLoginResponseBody("""{"error":"invalid password"}"""))
        assertEquals(LoginBodyCheck.ErrorResponse, validateLoginResponseBody("""{"errors":["bad"]}"""))
        assertEquals(LoginBodyCheck.ErrorResponse, validateLoginResponseBody("""{"status":"failed"}"""))
        assertEquals(LoginBodyCheck.ErrorResponse, validateLoginResponseBody("false"))
        assertEquals(LoginBodyCheck.Oversized, validateLoginResponseBody("x".repeat(100), maxBytes = 10))
    }

    @Test
    fun cookieContextRequiresNonClearanceCookieForAuthHost() {
        assertEquals(
            AuthCookieContext.SessionCookiePresent,
            classifyAuthCookieContext(listOf(cookie("PHPSESSID", "s")), authUrl),
        )
        assertEquals(
            AuthCookieContext.SessionCookiePresent,
            classifyAuthCookieContext(
                listOf(cookie("cf_clearance", "c"), cookie("PHPSESSID", "s")),
                authUrl,
            ),
        )
        assertEquals(
            AuthCookieContext.ClearanceOnly,
            classifyAuthCookieContext(listOf(cookie("cf_clearance", "c")), authUrl),
        )
        assertEquals(
            AuthCookieContext.Empty,
            classifyAuthCookieContext(listOf(cookie("cf_clearance", "c", host = siteUrl.host)), authUrl),
        )
        assertEquals(
            AuthCookieContext.Empty,
            classifyAuthCookieContext(emptyList(), authUrl),
        )
        assertEquals(
            AuthCookieContext.Empty,
            classifyAuthCookieContext(listOf(cookie("PHPSESSID", "s", expiresAt = 1L)), authUrl),
        )
        assertTrue(isClearanceCookieName("cf_clearance"))
        assertTrue(isClearanceCookieName("__cf_bm"))
        assertFalse(isClearanceCookieName("PHPSESSID"))
    }

    @Test
    fun activityWallSchemaAcceptsValidEmptyAndRowsAndRejectsGuestOrUnexpectedShapes() {
        val validEmpty = validateActivityWallBody("""{"data":[],"new_activity_count":0}""")
        assertEquals(ActivityWallBodyResult.Valid(0), validEmpty)
        val validRows = validateActivityWallBody(
            """{"data":[{"id":1},{"id":2}],"new_activity_count":5}""",
        )
        assertEquals(ActivityWallBodyResult.Valid(2), validRows)
        assertEquals(
            ActivityWallBodyResult.Rejected(ActivityWallRejection.GuestFallback),
            validateActivityWallBody("""{"error":"login required"}"""),
        )
        assertEquals(
            ActivityWallBodyResult.Rejected(ActivityWallRejection.GuestFallback),
            validateActivityWallBody("""{"authenticated":false}"""),
        )
        assertEquals(
            ActivityWallBodyResult.Rejected(ActivityWallRejection.UnexpectedShape),
            validateActivityWallBody("""{"data":[]}"""),
        )
        assertEquals(
            ActivityWallBodyResult.Rejected(ActivityWallRejection.UnexpectedShape),
            validateActivityWallBody("""{"new_activity_count":0}"""),
        )
        assertEquals(
            ActivityWallBodyResult.Rejected(ActivityWallRejection.UnexpectedShape),
            validateActivityWallBody("""{"data":["bad"],"new_activity_count":0}"""),
        )
        assertEquals(
            ActivityWallBodyResult.Rejected(ActivityWallRejection.MalformedJson),
            validateActivityWallBody("""{"data":[],"""),
        )
        assertEquals(
            ActivityWallBodyResult.Rejected(ActivityWallRejection.HtmlPage),
            validateActivityWallBody("<html><body>Sign in</body></html>"),
        )
        assertEquals(
            ActivityWallBodyResult.Rejected(ActivityWallRejection.ChallengePage),
            validateActivityWallBody("Just a moment..."),
        )
        assertEquals(
            ActivityWallBodyResult.Rejected(ActivityWallRejection.ErrorResponse),
            validateActivityWallBody("""{"success":false}"""),
        )
        assertEquals(
            ActivityWallBodyResult.Rejected(ActivityWallRejection.Oversized),
            validateActivityWallBody("x".repeat(100), maxBytes = 10),
        )
    }

    @Test
    fun credentialsRequireNonBlankBoundedValues() {
        assertTrue(areLoginCredentialsWellFormed(" member ", "pass word"))
        assertFalse(areLoginCredentialsWellFormed("", "pw"))
        assertFalse(areLoginCredentialsWellFormed("   ", "pw"))
        assertFalse(areLoginCredentialsWellFormed("user\n", "pw"))
        assertFalse(areLoginCredentialsWellFormed("user", ""))
        assertFalse(areLoginCredentialsWellFormed("user", "line\nbreak"))
    }
}
