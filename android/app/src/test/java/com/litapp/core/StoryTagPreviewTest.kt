package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoryTagPreviewTest {

    @Test
    fun absentTagsGiveNoPreview() {
        assertNull(storyTagPreview(null))
        assertNull(storyTagPreview(emptyList()))
        assertNull(storyTagPreview(listOf("", "   ", "<b></b>", "<br />", "&nbsp;", "---")))
    }

    @Test
    fun oneTagIsVisibleWithNoRemainder() {
        val preview = preview(listOf("romance"))
        assertEquals(listOf("romance"), preview.visible)
        assertEquals(0, preview.remainingCount)
        assertEquals(1, preview.totalCount)
    }

    @Test
    fun threeTagsFillTheDefaultLimitExactly() {
        val preview = preview(listOf("romance", "slow burn", "office"))
        assertEquals(listOf("romance", "slow burn", "office"), preview.visible)
        assertEquals(0, preview.remainingCount)
        assertEquals(3, preview.totalCount)
    }

    @Test
    fun fourthTagBecomesRemainingCount() {
        val preview = preview(listOf("alpha", "beta", "gamma", "delta"))
        assertEquals(listOf("alpha", "beta", "gamma"), preview.visible)
        assertEquals(1, preview.remainingCount)
        assertEquals(4, preview.totalCount)
    }

    @Test
    fun duplicatesDedupeCaseInsensitivelyKeepingFirstSpelling() {
        val preview = preview(listOf("Romance", "romance", "ROMANCE"))
        assertEquals(listOf("Romance"), preview.visible)
        assertEquals(0, preview.remainingCount)

        val mixed = preview(listOf("A", "a", "B", "C", "D"))
        assertEquals(listOf("A", "B", "C"), mixed.visible)
        assertEquals(1, mixed.remainingCount)
        assertEquals(4, mixed.totalCount)
    }

    @Test
    fun unicodeTagsSurviveAndDedupe() {
        val accented = preview(listOf("Café", "CAFÉ", "naïve"))
        assertEquals(listOf("Café", "naïve"), accented.visible)

        val scripts = preview(listOf("Ελλάδα", "日本語", "Émile"))
        assertEquals(listOf("Ελλάδα", "日本語", "Émile"), scripts.visible)
        assertEquals(0, scripts.remainingCount)
    }

    @Test
    fun longTagIsKeptWholeForTheChipToWrap() {
        val long = "a".repeat(400)
        val preview = preview(listOf(long, "short"))
        assertEquals(listOf(long, "short"), preview.visible)
        assertEquals(400, preview.visible.first().length)
    }

    @Test
    fun markupOnlyValuesAreDroppedAndInlineMarkupIsCleaned() {
        assertNull(storyTagPreview(listOf("<b></b>", "<i> </i>", "&nbsp;", "<br/>", "·", "★")))

        val preview = preview(listOf("<b>Romance</b>", "&amp; more"))
        assertEquals(listOf("Romance", "& more"), preview.visible)
    }

    @Test
    fun mixedWhitespaceIsTrimmedAndCollapsed() {
        val preview = preview(listOf("  Romance  ", "\tSci-Fi\n", "A  B", "C\r\nD"), limit = 10)
        assertEquals(listOf("Romance", "Sci-Fi", "A B", "C D"), preview.visible)
    }

    @Test
    fun cleanupHappensBeforeDedupeAndRemainderCount() {
        val preview = preview(listOf(" Tag ", "<b>tag</b>", "TAG", "Other", "Third", "Fourth"))
        assertEquals(listOf("Tag", "Other", "Third"), preview.visible)
        assertEquals(1, preview.remainingCount)
        assertEquals(4, preview.totalCount)
    }

    @Test
    fun limitBoundsAreDefined() {
        val tags = listOf("one", "two", "three", "four")
        assertNull(storyTagPreview(tags, limit = 0))
        assertNull(storyTagPreview(tags, limit = -1))

        val single = preview(tags, limit = 1)
        assertEquals(listOf("one"), single.visible)
        assertEquals(3, single.remainingCount)

        val over = preview(tags, limit = 10)
        assertEquals(tags, over.visible)
        assertEquals(0, over.remainingCount)

        val exact = preview(tags, limit = 4)
        assertEquals(tags, exact.visible)
        assertEquals(0, exact.remainingCount)
    }

    @Test
    fun sourceOrderIsKeptWithoutSortingOrRanking() {
        val preview = preview(listOf("zebra", "alpha", "mango", "kiwi"))
        assertEquals(listOf("zebra", "alpha", "mango"), preview.visible)
        assertEquals(1, preview.remainingCount)
    }

    @Test
    fun sameInputGivesSamePreview() {
        val tags = listOf("b", "A", "a ", "<i></i>", "c", "d")
        val first = preview(tags)
        val second = preview(tags)
        assertEquals(first, second)
        assertEquals(listOf("b", "A", "c"), first.visible)
        assertEquals(1, first.remainingCount)
    }

    private fun preview(tags: List<String>?, limit: Int = STORY_TAG_PREVIEW_LIMIT): StoryTagPreview =
        storyTagPreview(tags, limit) ?: throw AssertionError("expected a preview for $tags")
}
