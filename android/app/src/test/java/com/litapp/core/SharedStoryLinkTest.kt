package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedStoryLinkTest {

    @Test
    fun parsesOfficialLinksRejectsUnsafeLinksAndDeduplicatesSharedOpen() {
        assertEquals("my-story_1", parseSharedStorySlug("https://www.literotica.com/s/my-story_1"))
        assertEquals("my-story_1", parseSharedStorySlug("  https://literotica.com/s/my-story_1 \n"))
        assertEquals("MyStory", parseSharedStorySlug("HTTPS://WWW.LITEROTICA.COM/s/MyStory"))
        assertEquals("story-123", parseSharedStorySlug("https://www.literotica.com/s/story-123"))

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

        assertTrue(shouldIgnoreSharedOpen("story", "story", null, null))
        assertTrue(shouldIgnoreSharedOpen("story", null, "lit:story", null))
        assertTrue(shouldIgnoreSharedOpen("story", null, null, "lit:story"))
        assertFalse(shouldIgnoreSharedOpen("story", "other", "lit:other", "lit:second"))
        assertFalse(shouldIgnoreSharedOpen("story", null, null, null))
    }

    @Test
    fun slugNormalizersRejectTraversalQueriesFragmentsAndPercentEncoding() {
        val unsafe = listOf(
            "story?x=1",
            "story#part",
            "story%2Fextra",
            "../story",
            "a/b",
            "story and more",
        )
        unsafe.forEach { raw ->
            assertEquals("", normalizeLiveSlug("https://www.literotica.com/s/$raw"))
            assertEquals("", LiteroticaApiClient.normalizeStorySlug(raw))
        }
        assertEquals("my-story", normalizeLiveSlug("https://www.literotica.com/s/my-story"))
        assertEquals("MyStory_1", LiteroticaApiClient.normalizeStorySlug(" /MyStory_1/ "))
    }

    @Test
    fun rejectsArchiveAndHostedLookalikesAndPreservesExactSlugCase() {
        val lookalikes = listOf(
            "https://archive.literotica.com/s/story",
            "https://hosted.literotica.com/s/story",
            "https://www.literotica.com.evil.test/s/story",
            "https://www.literotica.com/s/story/extra",
            "https://www.literotica.com/s/story?download=1",
            "https://www.literotica.com/s/story#hosted",
            "https://litxdb.com/s/story",
        )
        lookalikes.forEach { raw ->
            assertNull("expected rejection for $raw", parseSharedStorySlug(raw))
        }
        assertEquals("Story_One-2", parseSharedStorySlug("https://www.literotica.com/s/Story_One-2"))
        assertTrue(parseSharedStorySlug("https://www.literotica.com/s/Story_One-2") != "story_one-2")
    }
}
