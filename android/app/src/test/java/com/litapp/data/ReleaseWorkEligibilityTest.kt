package com.litapp.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseWorkEligibilityTest {
    @Test
    fun identifiesAudioAndPoetryWithoutChangingOtherWorkTypes() {
        assertTrue(work("audio").isDeferredMedia())
        assertTrue(work("PoEtRy").isDeferredMedia())
        assertFalse(work("story").isDeferredMedia())
        assertFalse(work("illustrated").isDeferredMedia())
        assertFalse(work("interactive").isDeferredMedia())
    }

    private fun work(contentType: String) = Work(
        id = "work:test",
        coverKey = "cover:test",
        title = "Test work",
        author = "Fixture author",
        category = "Test",
        contentType = contentType,
        wordCount = 1,
        blockCount = 1,
        chapterCount = 1,
        revisionId = 1,
    )
}
