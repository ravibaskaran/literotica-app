package com.litapp.core

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.*
import org.junit.Test

class WorkFixtureAdapterTest {
    private val policy = FixtureUrlPolicy

    @Test fun rejectsUnconfiguredOrUnsafeFixtureOrigins() {
        assertTrue(policy.accepts("https://fixture.invalid/redirected/work/42".toHttpUrl()))
        listOf(
            "http://fixture.invalid/work/42",
            "https://fixture.invalid:8443/work/42",
            "https://fixture.invalid.evil/work/42",
            "https://user@fixture.invalid/work/42",
            "https://fixture.invalid/work/42?token=secret",
            "https://fixture.invalid/work/42#fragment",
        ).forEach { value ->
            assertFalse(value, policy.accepts(value.toHttpUrl()))
        }
    }

    @Test fun resolvesContinuationFromRedirectedFinalPathButKeepsItOnFixtureOrigin() {
        val finalUrl = "https://fixture.invalid/redirected/chapter/1".toHttpUrl()
        assertEquals(
            "https://fixture.invalid/redirected/chapter/2".toHttpUrl(),
            policy.resolveNext(finalUrl, "2"),
        )
        assertEquals(
            "https://fixture.invalid/redirected/chapter/chapter-two".toHttpUrl(),
            policy.resolveNext(finalUrl, "chapter-two"),
        )
        assertNull(policy.resolveNext(finalUrl, "https://fixture.invalid/chapter/2"))
        assertNull(policy.resolveNext(finalUrl, "//other.invalid/chapter/2"))
        assertNull(policy.resolveNext(finalUrl, "../chapter/2"))
        assertNull(policy.resolveNext(finalUrl, "chapter/../private"))
        assertNull(policy.resolveNext(finalUrl, "?token=secret"))
    }

    @Test fun projectionPreservesFinalUrlPathAndAcceptsOnlySafeWorkLinks() {
        val finalUrl = "https://fixture.invalid/redirected/work/42".toHttpUrl()
        val parsed = WorkFixtureProjection.create(
            policy = policy,
            finalUrl = finalUrl,
            identity = "work:42",
            coverKey = "work:42",
            canonicalUrl = "https://fixture.invalid/redirected/work/42",
            title = "The Sample",
            blocks = listOf(block(ordinal = 0, paragraphIndex = 3)),
            next = "chapter-two",
        )
        assertNotNull(parsed)
        assertEquals(finalUrl, parsed!!.canonicalUrl)
        assertEquals("https://fixture.invalid/redirected/work/chapter-two".toHttpUrl(), parsed.next)

        assertNull(WorkFixtureProjection.create(
            policy, finalUrl, "work:42", "work:42", "https://fixture.invalid/redirected/work/other", "The Sample",
            listOf(block(0, 0)), null,
        ))
        assertNull(WorkFixtureProjection.create(
            policy, finalUrl, "work:42", "work:42", finalUrl.toString(), "The Sample",
            listOf(block(0, 0)), "chapter-two?token=secret",
        ))
    }

    @Test fun rejectsEmptyOrUnstableBlocksRatherThanProjectingAnEmptyWork() {
        val finalUrl = "https://fixture.invalid/work/42".toHttpUrl()
        val base = arrayOf("work:42", "work:42", finalUrl.toString(), "The Sample")
        assertNull(WorkFixtureProjection.create(policy, finalUrl, base[0], base[1], base[2], base[3], emptyList(), null))
        assertNull(WorkFixtureProjection.create(policy, finalUrl, base[0], base[1], base[2], base[3], listOf(block(1, 0)), null))
        assertNull(WorkFixtureProjection.create(policy, finalUrl, base[0], base[1], base[2], base[3], listOf(block(0, -1)), null))
        assertNull(WorkFixtureProjection.create(policy, finalUrl, base[0], base[1], base[2], base[3], listOf(block(0, 0, text = " ")), null))
        assertNull(WorkFixtureProjection.create(policy, finalUrl, base[0], base[1], base[2], base[3], listOf(block(0, 0, hash = "not-a-hash")), null))
    }

    private fun block(ordinal: Long, paragraphIndex: Long, text: String = "fixture paragraph", hash: String = "a".repeat(64)) =
        WorkFixtureBlock(ordinal, paragraphIndex, text, hash)
}
