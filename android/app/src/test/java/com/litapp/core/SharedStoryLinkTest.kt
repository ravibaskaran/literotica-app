package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedStoryLinkTest {

    @Test
    fun acceptsOfficialHttpsStoryLinksWithOuterWhitespaceAndCaseVariants() {
        assertEquals("my-story_1", parseSharedStorySlug("https://www.literotica.com/s/my-story_1"))
        assertEquals("my-story_1", parseSharedStorySlug("  https://literotica.com/s/my-story_1 \n"))
        assertEquals("MyStory", parseSharedStorySlug("HTTPS://WWW.LITEROTICA.COM/s/MyStory"))
        assertEquals("story-123", parseSharedStorySlug("https://www.literotica.com/s/story-123"))
    }

    @Test
    fun rejectsUnsafeOrMalformedLinks() {
        val rejected = listOf(
            null,
            "",
            "   ",
            "http://www.literotica.com/s/story",
            "https://www.literotica.com.evil.test/s/story",
            "https://evil.test/www.literotica.com/s/story",
            "https://user:pass@www.literotica.com/s/story",
            "https://www.literotica.com:443/s/story",
            "https://www.literotica.com/s/story?x=1",
            "https://www.literotica.com/s/story?",
            "https://www.literotica.com/s/story#part",
            "https://www.literotica.com/s/story%2Fextra",
            "https://www.literotica.com/s/../story",
            "https://www.literotica.com/s/story/",
            "https://www.literotica.com/s/a/b",
            "https://www.literotica.com/i/story",
            "https://www.literotica.com/s/",
            "https://www.literotica.com/",
            "https://www.literotica.com/s/story and more",
            "https://www.literotica.com/s/story\nhttps://www.literotica.com/s/other",
            "Check this https://www.literotica.com/s/story",
            "https://www.literotica.com/s/" + "a".repeat(201),
            "ftp://www.literotica.com/s/story",
        )
        rejected.forEach { raw ->
            assertNull("expected rejection for $raw", parseSharedStorySlug(raw))
        }
    }

    @Test
    fun shouldIgnoreSharedOpenDeduplicatesActiveAndAlreadyDisplayedWork() {
        assertTrue(shouldIgnoreSharedOpen("story", "story", null, null))
        assertTrue(shouldIgnoreSharedOpen("story", null, "lit:story", null))
        assertTrue(shouldIgnoreSharedOpen("story", null, null, "lit:story"))
        assertFalse(shouldIgnoreSharedOpen("story", "other", "lit:other", "lit:second"))
        assertFalse(shouldIgnoreSharedOpen("story", null, null, null))
    }
}
