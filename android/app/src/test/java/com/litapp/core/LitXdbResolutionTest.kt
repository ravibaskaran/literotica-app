package com.litapp.core

import com.litapp.data.LitXdbSearchItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LitXdbResolutionTest {

    private fun item(
        slug: String = "my-story",
        url: String = "https://www.literotica.com/s/$slug",
        title: String = "My Story",
        author: String = "Author",
        category: String = "category",
        description: String = "Summary",
        wordCount: Int? = 1200,
        hosted: Boolean = false,
        gone: Boolean = false,
    ): LitXdbSearchItem = LitXdbSearchItem(
        slug = slug,
        url = url,
        title = title,
        description = description,
        author = author,
        category = category,
        wordCount = wordCount,
        hosted = hosted,
        gone = gone,
    )

    private fun assertRejected(value: LitXdbSearchItem, reason: LitxdbRejectReason) {
        val result = resolveLitxdbItem(value)
        assertTrue("expected rejection but was $result", result is LitxdbItemResolution.Rejected)
        assertEquals(reason, (result as LitxdbItemResolution.Rejected).reason)
    }

    @Test
    fun resolvesOfficialItemToSharedNativeWorkIdentity() {
        val source = item(
            slug = "my-story",
            url = "https://literotica.com/s/my-story",
            title = "  My Story  ",
            author = "  Author Name  ",
            category = "  Romance  ",
            description = "Summary text",
            wordCount = 4321,
        )
        val result = resolveLitxdbItem(source)
        assertTrue(result is LitxdbItemResolution.Resolved)
        val resolved = result as LitxdbItemResolution.Resolved

        assertEquals("my-story", resolved.slug)
        assertEquals("Summary text", resolved.description)
        assertEquals(source, resolved.item)
        assertEquals("lit:my-story", resolved.work.id)
        assertEquals("lit:my-story", resolved.work.coverKey)
        assertEquals("My Story", resolved.work.title)
        assertEquals("Author Name", resolved.work.author)
        assertEquals("ROMANCE", resolved.work.category)
        assertEquals("story", resolved.work.contentType)
        assertEquals(4321L, resolved.work.wordCount)
        assertEquals(0L, resolved.work.blockCount)
        assertEquals(1L, resolved.work.chapterCount)
        assertEquals(0L, resolved.work.revisionId)
        assertFalse(resolved.work.id.startsWith("litxdb:"))
    }

    @Test
    fun defaultsCategoryAndWordCountWithoutInventingMetadata() {
        val blankCategory = resolveLitxdbItem(
            item(category = "   ", wordCount = null),
        ) as LitxdbItemResolution.Resolved
        assertEquals("Story", blankCategory.work.category)
        assertEquals(0L, blankCategory.work.wordCount)

        val zero = resolveLitxdbItem(item(wordCount = 0)) as LitxdbItemResolution.Resolved
        assertEquals(0L, zero.work.wordCount)

        val negative = resolveLitxdbItem(item(wordCount = -25)) as LitxdbItemResolution.Resolved
        assertEquals(0L, negative.work.wordCount)
    }

    @Test
    fun officialWorkMatchesLiveSubmissionIdentityForSameSlug() {
        val resolved = resolveLitxdbItem(item(slug = "shared-story")) as LitxdbItemResolution.Resolved
        val submission = LiveSubmission(
            id = 42,
            title = "Shared Story",
            slug = "shared-story",
            description = "",
            authorName = "Author",
            authorId = 1,
            categoryId = 1,
            categoryName = "Romance",
            wordsCount = 1200,
            rateAll = 0.0,
            isHot = false,
            isNew = false,
            writersPick = false,
            contestWinner = false,
            tags = emptyList(),
            series = null,
            type = "story",
        )
        assertEquals("lit:shared-story", submission.workId)
        assertEquals(submission.workId, resolved.work.id)
        assertEquals(submission.toWork().id, resolved.work.id)
    }

    @Test
    fun rejectsHostedGoneAndMissingFields() {
        assertRejected(item(hosted = true), LitxdbRejectReason.HostedOnly)
        assertRejected(
            item(slug = "", url = "", title = "", author = "", hosted = true),
            LitxdbRejectReason.HostedOnly,
        )
        assertRejected(item(gone = true), LitxdbRejectReason.Gone)

        assertRejected(item(title = ""), LitxdbRejectReason.MissingFields)
        assertRejected(item(title = "   "), LitxdbRejectReason.MissingFields)
        assertRejected(item(author = ""), LitxdbRejectReason.MissingFields)
        assertRejected(item(author = "   "), LitxdbRejectReason.MissingFields)
        assertRejected(item(slug = ""), LitxdbRejectReason.MissingFields)
        assertRejected(item(slug = "   "), LitxdbRejectReason.MissingFields)
        assertRejected(item(url = ""), LitxdbRejectReason.MissingFields)
        assertRejected(item(url = "   "), LitxdbRejectReason.MissingFields)
    }

    @Test
    fun rejectsMalformedAndLookalikeUrls() {
        val urls = listOf(
            "http://www.literotica.com/s/story",
            "ftp://www.literotica.com/s/story",
            "https://www.literotica.com.evil.test/s/story",
            "https://evil.test/www.literotica.com/s/story",
            "https://www.literotica.com@evil.test/s/story",
            "https://user:pass@www.literotica.com/s/story",
            "https://www.literotica.com:443/s/story",
            "https://www.literotica.com/s/story?x=1",
            "https://www.literotica.com/s/story?",
            "https://www.literotica.com/s/story#part",
            "https://www.literotica.com/s/story%2Fextra",
            "https://www.literotica.com/s/story/",
            "https://www.literotica.com/s/../story",
            "https://www.literotica.com/s/a/b",
            "https://www.literotica.com/s/",
            "https://www.literotica.com/i/story",
            "https://archive.literotica.com/s/story",
            "https://hosted.literotica.com/s/story",
            "https://litxdb.com/s/story",
            "https://www.literotica.com/s/story and more",
            " https://www.literotica.com/s/story",
            "https://www.literotica.com/s/story ",
            "https://www.literotica.com/s/story\n",
            "not a url",
        )
        urls.forEach { url ->
            assertRejected(item(slug = "story", url = url), LitxdbRejectReason.MalformedOrLookalikeUrl)
        }
    }

    @Test
    fun rejectsSlugMismatchWhitespaceAndInvalidMetadata() {
        assertRejected(
            item(slug = "story-b", url = "https://www.literotica.com/s/story-a"),
            LitxdbRejectReason.SlugMismatch,
        )
        assertRejected(
            item(slug = "Story", url = "https://www.literotica.com/s/story"),
            LitxdbRejectReason.SlugMismatch,
        )
        assertRejected(
            item(slug = "story_1", url = "https://www.literotica.com/s/story-1"),
            LitxdbRejectReason.SlugMismatch,
        )

        assertRejected(
            item(slug = "story ", url = "https://www.literotica.com/s/story"),
            LitxdbRejectReason.InvalidMetadata,
        )
        assertRejected(
            item(slug = " story", url = "https://www.literotica.com/s/story"),
            LitxdbRejectReason.InvalidMetadata,
        )
        assertRejected(
            item(slug = "sto ry", url = "https://www.literotica.com/s/sto%20ry"),
            LitxdbRejectReason.InvalidMetadata,
        )
        assertRejected(
            item(slug = "story\u0000", url = "https://www.literotica.com/s/story"),
            LitxdbRejectReason.InvalidMetadata,
        )
        assertRejected(
            item(title = "Bad\nTitle"),
            LitxdbRejectReason.InvalidMetadata,
        )
        assertRejected(
            item(title = "a".repeat(501)),
            LitxdbRejectReason.InvalidMetadata,
        )
        assertRejected(
            item(author = "a".repeat(201)),
            LitxdbRejectReason.InvalidMetadata,
        )
        assertRejected(
            item(author = "Bad\u0007Author"),
            LitxdbRejectReason.InvalidMetadata,
        )

        val maxBounds = resolveLitxdbItem(
            item(title = "t".repeat(500), author = "a".repeat(200)),
        )
        assertTrue(maxBounds is LitxdbItemResolution.Resolved)
    }

    @Test
    fun explicitOpenPolicyReturnsSlugOnlyForResolvedRow() {
        assertEquals("my-story", litxdbOfficialOpenSlug(item()))
        assertNull(litxdbOfficialOpenSlug(item(hosted = true)))
        assertNull(litxdbOfficialOpenSlug(item(gone = true)))
        assertNull(
            litxdbOfficialOpenSlug(
                item(slug = "other", url = "https://www.literotica.com/s/my-story"),
            ),
        )
        assertNull(
            litxdbOfficialOpenSlug(
                item(slug = "story", url = "https://archive.literotica.com/s/story"),
            ),
        )
        assertNull(litxdbOfficialOpenSlug(item(title = "", slug = "story", url = "https://www.literotica.com/s/story")))
    }

    @Test
    fun pageResolvesMixed23ValidAnd2HostedRowsInProviderOrder() {
        val valid = (0 until 23).map { index ->
            item(slug = "story-$index", title = "Story $index", author = "Author $index")
        }
        val hosted = listOf(
            item(slug = "hosted-1", title = "Hosted One", hosted = true),
            item(slug = "hosted-2", title = "Hosted Two", hosted = true),
        )
        val page = resolveLitxdbPage(valid.take(10) + hosted + valid.drop(10))

        assertEquals(23, page.works.size)
        assertEquals(23, page.resolved.size)
        assertEquals(2, page.rejectedCount)
        assertEquals(0, page.duplicateCount)
        assertEquals(mapOf(LitxdbRejectReason.HostedOnly to 2), page.rejectedReasons)
        assertEquals((0 until 23).map { "lit:story-$it" }, page.works.map { it.id })
        assertEquals(page.works, page.resolved.map { it.work })
    }

    @Test
    fun pageDeduplicatesByCanonicalSlugKeepingFirstValidRow() {
        val first = item(
            slug = "dup",
            url = "https://www.literotica.com/s/dup",
            title = "First Title",
        )
        val second = item(
            slug = "dup",
            url = "https://literotica.com/s/dup",
            title = "Second Title",
        )
        val other = item(slug = "other", title = "Other")
        val otherAgain = item(slug = "other", title = "Other Again", url = "HTTPS://WWW.LITEROTICA.COM/s/other")
        val page = resolveLitxdbPage(listOf(first, second, other, otherAgain))

        assertEquals(listOf("lit:dup", "lit:other"), page.works.map { it.id })
        assertEquals(listOf("First Title", "Other"), page.works.map { it.title })
        assertEquals(2, page.resolved.size)
        assertEquals(first, page.resolved[0].item)
        assertEquals(0, page.rejectedCount)
        assertEquals(2, page.duplicateCount)
        assertTrue(page.rejectedReasons.isEmpty())

        val rejectedThenValid = resolveLitxdbPage(
            listOf(
                item(slug = "same", hosted = true),
                item(slug = "same"),
            ),
        )
        assertEquals(listOf("lit:same"), rejectedThenValid.works.map { it.id })
        assertEquals(0, rejectedThenValid.duplicateCount)
        assertEquals(1, rejectedThenValid.rejectedCount)
    }

    @Test
    fun pageCountsMisleadingDomainsMissingFieldsRemovedAndGoneRows() {
        val valid = item(slug = "kept", title = "Kept")
        val rows = listOf(
            valid,
            item(slug = "lookalike", url = "https://www.literotica.com.evil.test/s/lookalike"),
            item(slug = "archive", url = "https://archive.literotica.com/s/archive"),
            item(title = ""),
            item(author = "   "),
            item(slug = "removed", gone = true),
            item(slug = "hosted", hosted = true),
            item(slug = "mismatch", url = "https://www.literotica.com/s/other"),
        )
        val page = resolveLitxdbPage(rows)

        assertEquals(listOf("lit:kept"), page.works.map { it.id })
        assertEquals(1, page.resolved.size)
        assertEquals(0, page.duplicateCount)
        assertEquals(7, page.rejectedCount)
        assertEquals(
            mapOf(
                LitxdbRejectReason.MalformedOrLookalikeUrl to 2,
                LitxdbRejectReason.MissingFields to 2,
                LitxdbRejectReason.Gone to 1,
                LitxdbRejectReason.HostedOnly to 1,
                LitxdbRejectReason.SlugMismatch to 1,
            ),
            page.rejectedReasons,
        )
    }

    @Test
    fun pageWithZeroAcceptableRowsReturnsEmptyWorksAndCountsRejections() {
        val rows = listOf(
            item(slug = "hosted", hosted = true),
            item(slug = "gone", gone = true),
            item(slug = "bad-url", url = "https://evil.test/s/bad-url"),
            item(slug = "mismatch", url = "https://www.literotica.com/s/other"),
            item(title = ""),
            item(slug = "bad slug", url = "https://www.literotica.com/s/bad-slug"),
        )
        val page = resolveLitxdbPage(rows)

        assertTrue(page.works.isEmpty())
        assertTrue(page.resolved.isEmpty())
        assertEquals(rows.size, page.rejectedCount)
        assertEquals(0, page.duplicateCount)
        assertEquals(rows.size, page.rejectedReasons.values.sum())
        assertEquals(1, page.rejectedReasons[LitxdbRejectReason.HostedOnly])
        assertEquals(1, page.rejectedReasons[LitxdbRejectReason.Gone])
        assertEquals(1, page.rejectedReasons[LitxdbRejectReason.MalformedOrLookalikeUrl])
        assertEquals(1, page.rejectedReasons[LitxdbRejectReason.SlugMismatch])
        assertEquals(1, page.rejectedReasons[LitxdbRejectReason.MissingFields])
        assertEquals(1, page.rejectedReasons[LitxdbRejectReason.InvalidMetadata])

        val emptyPage = resolveLitxdbPage(emptyList())
        assertTrue(emptyPage.works.isEmpty())
        assertTrue(emptyPage.resolved.isEmpty())
        assertEquals(0, emptyPage.rejectedCount)
        assertEquals(0, emptyPage.duplicateCount)
        assertTrue(emptyPage.rejectedReasons.isEmpty())
    }
}
