package com.litapp.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudflareNavigationPolicyTest {
    @Test
    fun pinnedOriginAllowsOnlyExactHttpsLiteroticaHostsWithoutCredentialsOrNon443Port() {
        assertTrue(isPinnedLiteroticaOrigin("https", "literotica.com", -1, null))
        assertTrue(isPinnedLiteroticaOrigin("https", "www.literotica.com", -1, null))
        assertTrue(isPinnedLiteroticaOrigin("https", "auth.literotica.com", 443, null))
        assertTrue(isPinnedLiteroticaOrigin("HTTPS", "WWW.LITEROTICA.COM", -1, null))

        assertFalse(isPinnedLiteroticaOrigin("http", "www.literotica.com", -1, null))
        assertFalse(isPinnedLiteroticaOrigin("https", "evil.literotica.com", -1, null))
        assertFalse(isPinnedLiteroticaOrigin("https", "notliterotica.com", -1, null))
        assertFalse(isPinnedLiteroticaOrigin("https", "literotica.com.evil.com", -1, null))
        assertFalse(isPinnedLiteroticaOrigin("https", "literotica.com.", -1, null))
        assertFalse(isPinnedLiteroticaOrigin("https", "www.literotica.com", 8443, null))
        assertFalse(isPinnedLiteroticaOrigin("https", "www.literotica.com", -1, "user"))
        assertFalse(isPinnedLiteroticaOrigin("https", null, -1, null))
    }

    @Test
    fun challengeNavigationAllowsExactWidgetOnlyInSubframes() {
        assertTrue(isAllowedChallengeNavigation("https", "www.literotica.com", -1, null, true))
        assertTrue(isAllowedChallengeNavigation("https", "auth.literotica.com", 443, null, false))
        assertFalse(isAllowedChallengeNavigation("https", "challenges.cloudflare.com", -1, null, true))

        assertTrue(isAllowedChallengeNavigation("https", "challenges.cloudflare.com", -1, null, false))
        assertTrue(isAllowedChallengeNavigation("https", "challenges.cloudflare.com", 443, null, false))
        assertFalse(isAllowedChallengeNavigation("http", "challenges.cloudflare.com", -1, null, false))
        assertFalse(isAllowedChallengeNavigation("https", "challenges.cloudflare.com", 8443, null, false))
        assertFalse(isAllowedChallengeNavigation("https", "challenges.cloudflare.com", -1, "user", false))
        assertFalse(isAllowedChallengeNavigation("https", "evil.challenges.cloudflare.com", -1, null, false))
        assertFalse(isAllowedChallengeNavigation("https", "challenges.cloudflare.com.evil.com", -1, null, false))
        assertFalse(isAllowedChallengeNavigation("https", "evil.com", -1, null, false))
    }
}
