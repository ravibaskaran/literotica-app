package com.litapp.core

import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpDestinationsTest {

    private val expectedUrls = setOf(
        "https://www.literotica.com/series",
        "https://www.literotica.com/comments/stories",
        "https://www.literotica.com/contests/",
        "https://www.literotica.com/series/se/literotica-readers-monthly-awards",
        "https://www.literotica.com/faq/",
        "https://www.literotica.com/resources/writer-resources",
        "https://www.literotica.com/resources/tos",
        "https://www.literotica.com/resources/privacy",
        "https://www.literotica.com/resources/dmca",
        "https://www.literotica.com/resources/2257_info",
        "https://www.literotica.com/stories/quest/bug_report.php",
        "https://www.literotica.com/book/",
    )

    private val allowedHosts = setOf("literotica.com", "www.literotica.com", "auth.literotica.com")

    @Test
    fun groupsAndLinksHaveNonBlankFields() {
        val groups = helpDirectory()
        assertTrue(groups.isNotEmpty())
        groups.forEach { group ->
            assertTrue("Group title must not be blank", group.title.isNotBlank())
            assertTrue("Group '${group.title}' must have links", group.links.isNotEmpty())
            group.links.forEach { link ->
                assertTrue("Link title must not be blank", link.title.isNotBlank())
                assertTrue("Link '${link.title}' subtitle must not be blank", link.subtitle.isNotBlank())
                assertTrue("Link '${link.title}' URL must not be blank", link.url.isNotBlank())
            }
        }
    }

    @Test
    fun everyUrlIsPinnedOfficialHttps() {
        helpDirectory().flatMap { it.links }.forEach { link ->
            assertTrue("${link.url} must start with https://", link.url.startsWith("https://"))
            val uri: URI? = try {
                URI(link.url)
            } catch (_: Exception) {
                null
            }
            assertNotNull("${link.url} must parse as a URI", uri)
            assertEquals("https", uri?.scheme)
            assertTrue("${link.url} host must be pinned", uri?.host in allowedHosts)
            assertEquals("${link.url} must not include userInfo", null, uri?.userInfo)
        }
    }

    @Test
    fun allVerifiedDestinationsPresentExactlyOnce() {
        val urls = helpDirectory().flatMap { it.links }.map { it.url }
        assertEquals("Expected 12 destinations", expectedUrls.size, urls.size)
        assertEquals("No duplicate URLs", urls.size, urls.toSet().size)
        assertEquals(expectedUrls, urls.toSet())
    }

    @Test
    fun faqSubtitleListsAllEightCategories() {
        val faq = helpDirectory().flatMap { it.links }.firstOrNull { it.title == "FAQ" }
        assertNotNull("FAQ link must exist", faq)
        listOf(
            "Stories", "Publishing", "Membership", "Control Panel",
            "Audio", "Contests", "Chat", "Forum",
        ).forEach { category ->
            assertTrue(
                "FAQ subtitle must list $category",
                faq!!.subtitle.contains(category),
            )
        }
    }

    @Test
    fun linkTitlesAreUnique() {
        val titles = helpDirectory().flatMap { it.links }.map { it.title }
        assertEquals("Link titles must be unique", titles.size, titles.toSet().size)
    }
}
