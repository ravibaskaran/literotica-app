package com.litapp.core

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class EndpointConfigTest {
    private val fallback = "https://www.literotica.com/".toHttpUrl()

    private fun jwt(payloadJson: String): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"none"}""".toByteArray(Charsets.UTF_8))
        val payload = encoder.encodeToString(payloadJson.toByteArray(Charsets.UTF_8))
        return "$header.$payload.signature"
    }

    @Test
    fun pinnedOriginAllowsOnlyExactPinnedHttpsDefaultPortHostsWithoutUserInfo() {
        listOf(
            "https://literotica.com/",
            "https://www.literotica.com/path",
            "https://auth.literotica.com/",
            "https://WWW.LITEROTICA.COM/",
            "https://www.literotica.com:443/",
        ).forEach { raw ->
            assertTrue(raw, EndpointConfig.isPinnedOrigin(raw.toHttpUrl()))
        }
        listOf(
            "http://www.literotica.com/",
            "https://evil.literotica.com/",
            "https://notliterotica.com/",
            "https://literotica.com.evil.com/",
            "https://www.literotica.com:8443/",
            "https://auth.literotica.com:80/",
            "https://user@www.literotica.com/",
            "https://user:pass@auth.literotica.com/",
        ).forEach { raw ->
            assertFalse(raw, EndpointConfig.isPinnedOrigin(raw.toHttpUrl()))
        }
    }

    @Test
    fun pinnedUrlFallsBackForNonPinnedPortsUserInfoSchemesAndSubdomains() {
        assertSame(fallback, EndpointConfig.pinnedUrl(null, fallback))
        assertSame(fallback, EndpointConfig.pinnedUrl("", fallback))
        assertSame(fallback, EndpointConfig.pinnedUrl("http://www.literotica.com/", fallback))
        assertSame(fallback, EndpointConfig.pinnedUrl("https://www.literotica.com:8443/", fallback))
        assertSame(fallback, EndpointConfig.pinnedUrl("https://user@www.literotica.com/", fallback))
        assertSame(fallback, EndpointConfig.pinnedUrl("https://evil.literotica.com/", fallback))

        val pinned = "https://auth.literotica.com/login".toHttpUrl()
        assertEquals(pinned, EndpointConfig.pinnedUrl("https://auth.literotica.com/login", fallback))
    }

    @Test
    fun authOriginOfPreservesNonDefaultPort() {
        assertEquals("https://auth.literotica.com", authOriginOf("https://auth.literotica.com/check".toHttpUrl()))
        assertEquals("https://auth.literotica.com", authOriginOf("https://auth.literotica.com:443/".toHttpUrl()))
        assertEquals(
            "https://auth.literotica.com:8443",
            authOriginOf("https://auth.literotica.com:8443/check".toHttpUrl()),
        )
    }

    @Test
    fun authAndMemberEndpointValidatorsRejectNon443PortsAndUserInfoBeforeNetwork() {
        val token = newFreshAuthAttemptToken(
            1L,
            1L,
            "https://auth.literotica.com:8443",
            "member",
            "pw",
        )
        val portAuthConfig = EndpointConfig.default().copy(
            authBaseUrl = "https://auth.literotica.com:8443/".toHttpUrl(),
        )
        val portAuthClient = LiteroticaApiClient(portAuthConfig)
        assertEquals("https://auth.literotica.com:8443", portAuthClient.authOrigin())
        assertTrue(
            portAuthClient.exchangeFresh("member", "pw", token) is FreshAuthTransportResult.Failure,
        )

        val userInfoAuthConfig = EndpointConfig.default().copy(
            authBaseUrl = "https://user:pass@auth.literotica.com/".toHttpUrl(),
        )
        val userInfoToken = newFreshAuthAttemptToken(
            2L,
            1L,
            authOriginOf(userInfoAuthConfig.authBaseUrl),
            "member",
            "pw",
        )
        assertTrue(
            LiteroticaApiClient(userInfoAuthConfig).exchangeFresh("member", "pw", userInfoToken) is
                FreshAuthTransportResult.Failure,
        )

        val validJwt = jwt("""{"sub":42,"exp":4102444800}""")
        val portMemberConfig = EndpointConfig.default().copy(
            apiV3BaseUrl = "https://literotica.com:8443/api/3/".toHttpUrl(),
        )
        val portMemberRead = LiteroticaApiClient(portMemberConfig).verifyMemberRead(validJwt)
        assertTrue(portMemberRead is MemberReadAcceptance.Rejected)
        assertEquals(
            MemberReadIssue.UnexpectedShape,
            (portMemberRead as MemberReadAcceptance.Rejected).issue,
        )

        val userInfoMemberConfig = EndpointConfig.default().copy(
            apiV3BaseUrl = "https://user:pass@literotica.com/api/3/".toHttpUrl(),
        )
        val userInfoMemberRead = LiteroticaApiClient(userInfoMemberConfig).verifyMemberRead(validJwt)
        assertTrue(userInfoMemberRead is MemberReadAcceptance.Rejected)
        assertEquals(
            MemberReadIssue.UnexpectedShape,
            (userInfoMemberRead as MemberReadAcceptance.Rejected).issue,
        )
    }
}
