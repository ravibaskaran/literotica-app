package com.litapp.account

import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserDestinationTest {
    private val observedMyFragments = listOf(
        "https://www.literotica.com/my/#/activity/all",
        "https://www.literotica.com/my/#/activity/latest_works",
        "https://www.literotica.com/my/#/lists",
        "https://www.literotica.com/my/#/lists/favorite-stories",
        "https://www.literotica.com/my/#/following",
        "https://www.literotica.com/my/#/works/stories/published",
        "https://www.literotica.com/my/#/series/stories",
        "https://www.literotica.com/my/#/user/profile",
        "https://www.literotica.com/my/#/editors/editors",
    )

    @Test
    fun accountRootUrlStaysExactWithoutGenericControlPanelActionLabel() {
        assertEquals("https://www.literotica.com/my/", BrowserDestination.Account.url)
        assertTrue(BrowserDestination.Account.action.isNotBlank())
        assertFalse(BrowserDestination.Account.action.contains("control panel", ignoreCase = true))
    }

    @Test
    fun onlyEnumeratedPinnedRoutesCanLaunchTheBrowser() {
        BrowserDestination.entries.forEach { destination ->
            assertTrue(destination.title.isNotBlank())
            assertTrue(destination.action.isNotBlank())
            assertTrue(destination.url, isApprovedBrowserDestination(destination.url))
            val uri = URI(destination.url)
            assertEquals("https", uri.scheme)
            assertEquals("www.literotica.com", uri.host)
            assertEquals("www.literotica.com", uri.rawAuthority)
            assertEquals(-1, uri.port)
            assertNull(uri.userInfo)
            assertNull(uri.query)
            assertNull(uri.rawQuery)
        }
        assertEquals(
            BrowserDestination.entries.size,
            BrowserDestination.entries.map { it.url }.distinct().size,
        )
    }

    @Test
    fun observedMyHomeFragmentsMatchAccountCoverageExactly() {
        assertEquals(
            observedMyFragments,
            BrowserDestination.entries.map { it.url }.filter { it.startsWith("https://www.literotica.com/my/#/") },
        )
        assertEquals("https://www.literotica.com/faq/", BrowserDestination.Faq.url)
        assertEquals(
            listOf(
                "https://www.literotica.com/my/",
                "https://www.literotica.com/my/#/activity/all",
                "https://www.literotica.com/my/#/activity/latest_works",
                "https://www.literotica.com/my/#/lists",
                "https://www.literotica.com/my/#/lists/favorite-stories",
                "https://www.literotica.com/my/#/following",
                "https://www.literotica.com/my/#/works/stories/published",
                "https://www.literotica.com/my/#/series/stories",
                "https://www.literotica.com/my/#/user/profile",
                "https://www.literotica.com/my/#/editors/editors",
                "https://www.literotica.com/faq/",
            ),
            BrowserDestination.entries.map { it.url },
        )
    }

    @Test
    fun validatorRejectsArbitraryAndUnobservedUrls() {
        val rejected = listOf(
            "",
            " ",
            "https://www.literotica.com/my/#/activity",
            "https://www.literotica.com/my/#/settings",
            "https://www.literotica.com/my/#/activity/all/extra",
            "https://www.literotica.com/my/#/activity/all?x=1",
            "https://www.literotica.com/my/#/activity/all/../profile",
            "https://www.literotica.com/faq/#/activity/all",
            "https://www.literotica.com/",
            "https://www.literotica.com/s/some-story",
            "https://www.literotica.com/my",
            "https://www.literotica.com/my/#/",
        )
        rejected.forEach { url -> assertFalse(url, isApprovedBrowserDestination(url)) }
    }

    @Test
    fun validatorRejectsLookalikeHostsAndWrongSchemes() {
        val rejected = listOf(
            "http://www.literotica.com/my/",
            "http://literotica.com/my/",
            "https://literotica.com/my/",
            "https://auth.literotica.com/my/",
            "https://www.literotica.com.evil.example/my/",
            "https://evil.example/https://www.literotica.com/my/",
            "https://www-literotica-com.evil.example/my/",
            "https://www.literotica.com./my/",
            "HTTPS://www.literotica.com/my/",
            "javascript:https://www.literotica.com/my/",
            "https://www.literotica.com/my/ ",
        )
        rejected.forEach { url -> assertFalse(url, isApprovedBrowserDestination(url)) }
    }

    @Test
    fun validatorRejectsCredentialsPortsQueriesAndInjectedFragments() {
        val rejected = listOf(
            "https://user:pass@www.literotica.com/my/",
            "https://user@www.literotica.com/my/",
            "https://www.literotica.com:443/my/",
            "https://www.literotica.com:8443/my/",
            "https://www.literotica.com/my/?next=https://evil.example/",
            "https://www.literotica.com/my/?token=secret",
            "https://www.literotica.com/faq/?x=1",
            "https://www.literotica.com/my/%23/activity/all",
            "https://www.literotica.com/my/#/activity%2Fall",
            "https://www.literotica.com/my/#/follow%69ng",
            "https://www.literotica.com/my/#/activity/all#/profile",
        )
        rejected.forEach { url -> assertFalse(url, isApprovedBrowserDestination(url)) }
    }

    @Test
    fun fragmentsAreLimitedToObservedFragments() {
        val expectedFragments = setOf(
            "/activity/all",
            "/activity/latest_works",
            "/lists",
            "/lists/favorite-stories",
            "/following",
            "/works/stories/published",
            "/series/stories",
            "/user/profile",
            "/editors/editors",
        )
        val actualFragments = BrowserDestination.entries.mapNotNull { URI(it.url).rawFragment }.toSet()
        assertEquals(expectedFragments, actualFragments)
        assertNull(URI(BrowserDestination.Account.url).rawFragment)
        assertNull(URI(BrowserDestination.Faq.url).rawFragment)
    }

    @Test
    fun mx03UnavailableBrowserCopyIsActionableAndNamedDestinationsResolve() {
        val copy = com.litapp.ui.BROWSER_UNAVAILABLE_MESSAGE
        assertTrue(copy.contains("No browser"))
        assertTrue(copy.contains("retry", ignoreCase = true))
        BrowserDestination.entries.filter { it != BrowserDestination.Account }.forEach { destination ->
            assertTrue(isApprovedBrowserDestination(destination.url))
            assertEquals(destination, resolveBrowserDestination(destination.url))
        }
        assertNull(resolveBrowserDestination(BrowserDestination.Account.url))
    }

    @Test
    fun resolverReturnsOnlyNamedDisplayDestinationsAndNeverGenericAccountRoot() {
        BrowserDestination.entries.forEach { destination ->
            assertEquals(destination, browserDestinationFor(destination.url))
            assertNotNull(browserDestinationFor(destination.url))
            if (destination == BrowserDestination.Account) {
                assertNull(resolveBrowserDestination(destination.url))
            } else {
                assertEquals(destination, resolveBrowserDestination(destination.url))
            }
        }
        assertNull(browserDestinationFor(null))
        assertNull(browserDestinationFor("https://evil.example/my/"))
        assertNull(browserDestinationFor("https://www.literotica.com/my/?token=secret"))
        assertNull(resolveBrowserDestination(null))
        assertNull(resolveBrowserDestination(""))
        assertNull(resolveBrowserDestination(BrowserDestination.Account.url))
        assertNull(resolveBrowserDestination("https://www.literotica.com/my/#/activity/unknown"))
        assertNull(resolveBrowserDestination("https://user:pass@www.literotica.com/my/"))
    }
}
