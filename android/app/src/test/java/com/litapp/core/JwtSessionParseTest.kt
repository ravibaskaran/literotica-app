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

        val blankUsername = jwt("""{"sub":42,"username":"   ","name":"display","exp":2000}""")
        val fromBlankUsername = LiteroticaApiClient.parseJwtSession(blankUsername, nowEpochSeconds = 1000L)
        assertNotNull(fromBlankUsername)
        assertEquals(42L, fromBlankUsername?.userId)
        assertEquals("display", fromBlankUsername?.username)
    }

    @Test
    fun missingUsernameClaimYieldsEmptyDisplayName() {
        val token = jwt("""{"sub":42,"exp":2000}""")

        val session = LiteroticaApiClient.parseJwtSession(token, nowEpochSeconds = 1000L)

        assertNotNull(session)
        assertEquals(42L, session?.userId)
        assertEquals("", session?.username)
    }

    @Test
    fun rejectsBlankAndMalformedToken() {
        assertNull(LiteroticaApiClient.parseJwtSession("", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("   ", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("not-a-jwt", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("a.b", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("a..c", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("a.!!!.c", 1000L))
        val valid = jwt("""{"sub":42,"exp":2000}""")
        val parts = valid.split('.')
        assertNull(LiteroticaApiClient.parseJwtSession("${parts[0]}+.${parts[1]}.${parts[2]}", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("${parts[0]}.${parts[1]}/.${parts[2]}", 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession("${parts[0]}.${parts[1]}=.${parts[2]}", 1000L))
    }

    @Test
    fun rejectsMissingOrInvalidSubject() {
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":null,"exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":"abc","exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":0,"exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":-3,"exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":1.5,"exp":2000}"""), 1000L))
        // A typed or decoded username is display-only and never becomes identity.
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"username":"reader","exp":2000}"""), 1000L))
    }

    @Test
    fun rejectsContradictorySubjectAliases() {
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"userid":99,"exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"user_id":99,"exp":2000}"""), 1000L))
        assertNull(LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"uid":"other","exp":2000}"""), 1000L))
        assertEquals(42L, LiteroticaApiClient.parseJwtSession(jwt("""{"sub":42,"userid":42,"exp":2000}"""), 1000L)?.userId)
    }

    @Test
    fun strictResponseRequiresRawJwtStringWithoutHtmlOrTrailingGarbage() {
        val token = jwt("""{"sub":42,"exp":2000}""")
        assertEquals(42L, parseStrictJwtResponse(token, 1000L)?.userId)
        assertEquals(42L, parseStrictJwtResponse("\"$token\"", 1000L)?.userId)
        assertNull(parseStrictJwtResponse("$token trailing", 1000L))
        assertNull(parseStrictJwtResponse("<html>$token</html>", 1000L))
        assertNull(parseStrictJwtResponse("Just a moment $token", 1000L))
        assertNull(parseStrictJwtResponse("", 1000L))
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
