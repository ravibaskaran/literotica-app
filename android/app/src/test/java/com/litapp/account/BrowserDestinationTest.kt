package com.litapp.account

import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BrowserDestinationTest {
    @Test
    fun onlyThePinnedAccountRouteCanLaunchTheBrowserInTheFixtureBuild() {
        assertEquals(
            listOf("https://www.literotica.com/my/"),
            BrowserDestination.entries.map { it.url },
        )
        BrowserDestination.entries.forEach {
            val uri = URI(it.url)
            assertEquals("https", uri.scheme)
            assertEquals(-1, uri.port)
            assertNull(uri.userInfo)
            assertNull(uri.query)
            assertNull(uri.fragment)
        }
    }

    @Test
    fun accountEntryMatchesTheVerifiedControlPanelDestination() {
        val panel = DestinationRegistry.destinations.single { it.key == DestinationKey.CONTROL_PANEL }
        assertEquals(panel.target.toString(), BrowserDestination.Account.url)
    }
}
