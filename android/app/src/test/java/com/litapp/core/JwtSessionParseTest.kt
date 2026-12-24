package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Base64

class JwtSessionParseTest {

    private fun jwt(payloadJson: String): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"none"}""".toByteArray(Charsets.UTF_8))
        val payload = encoder.encodeToString(payloadJson.toByteArray(Charsets.UTF_8))
        return "$header.$payload.signature"
    }

    @Test
    fun validClaimsParse() {
        val token = jwt("""{"sub":42,"username":"reader","exp":2000}""")

        val session = LiteroticaApiClient.parseJwtSession(token, nowEpochSeconds = 1000L)

        assertEquals(MemberSession(token, 42L, "reader", 2000L), session)
    }

    @Test
    fun nameClaimIsUsedOnlyWhenUsernameClaimIsAbsent() {
        val token = jwt("""{"sub":"42","name":"display","exp":2000}""")

        val session = LiteroticaApiClient.parseJwtSession(token, nowEpochSeconds = 1000L)

        assertNotNull(session)
        assertEquals(42L, session?.userId)
        assertEquals("display", session?.username)
    }

    @Test
    fun fallbackUsernameIsNeverUsedAsIdentityOrName() {
        val token = jwt("""{"sub":42,"exp":2000}""")

        val session = LiteroticaApiClient.parseJwtSession(token, "typed-username", nowEpochSeconds = 1000L)

        assertNotNull(session)
        assertEquals(42L, session?.userId)
        assertEquals("", session?.username)
        assertEquals("", LiteroticaApiClient.parseJwtSession(token, 1000L)?.username)
    }

    @Test
    fun rejectsBlankAndMalformedToken() {
        assertNull(LiteroticaApiClient.parseJwtSession("", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("   ", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("not-a-jwt", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("a.b", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("a..c", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("a.!!!.c", 1000L))
    }

    @Test
    fun rejectsMissingOrInvalidSubject() {
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":null,"exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":"abc","exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":0,"exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":-3,"exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":1.5,"exp":2000}"""), 1000L))
    }

    @Test
    fun rejectsMissingInvalidZeroNegativeOrExpiredExpiry() {
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":null}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":"soon"}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":0}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":-10}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":1000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"exp":900}"""), 1000L))
    }
}
