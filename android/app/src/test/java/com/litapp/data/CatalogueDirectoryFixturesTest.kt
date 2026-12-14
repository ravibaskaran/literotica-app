package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogueDirectoryFixturesTest {
    private val lastLight = work("work:21", "The Last Light", "Mara Vale")
    private val inlandLine = work("work:6", "The Inland Line", "Elias Reed")
    private val works = listOf(lastLight, inlandLine)

    @Test
    fun seriesKeepsDeclaredOrderAndOnlyLinksTheBundledCurrentPart() {
        val series = CatalogueDirectoryFixtures.series(works)!!

        assertEquals(listOf(1, 2, 3), series.entries.map { it.order })
        assertEquals(listOf("First Soundings", "The Last Light", "Low Water"), series.entries.map { it.title })
        assertNull(series.entries[0].bundledWork)
        assertSame(lastLight, series.entries[1].bundledWork)
        assertNull(series.entries[2].bundledWork)
        assertEquals("work:21", series.currentWorkId)
    }

    @Test
    fun seriesProjectionDoesNotReplaceOrMutateAWorksOwnChapterMetadata() {
        val before = lastLight.copy()
        val series = CatalogueDirectoryFixtures.series(works)!!

        assertSame(lastLight, series.entries[1].bundledWork)
        assertEquals(before, lastLight)
        assertEquals(before.chapterCount, series.entries[1].bundledWork?.chapterCount)
    }

    @Test
    fun authorProjectionUsesOnlyBundledWorksWithThatFictionalAuthorLabel() {
        val authors = CatalogueDirectoryFixtures.authors(works)
        val mara = authors.single { it.name == "Mara Vale" }

        assertEquals(listOf("work:21"), mara.works.map { it.id })
        assertSame(lastLight, mara.works.single())
        assertTrue(mara.id.startsWith("fixture:author:"))
        assertEquals(mara.id, CatalogueDirectoryFixtures.series(works)?.authorId)
    }

    @Test
    fun directoryIdentitiesDeduplicateWorksAndSeriesResolutionRequiresMembership() {
        val repeated = works + lastLight

        assertEquals(listOf("work:21"), CatalogueDirectoryFixtures.authors(repeated)
            .single { it.id == "fixture:author:mara-vale" }.works.map { it.id })
        assertEquals("Harbour Notes", CatalogueDirectoryFixtures.seriesForWork(repeated, "work:21")?.title)
        assertNull(CatalogueDirectoryFixtures.seriesForWork(repeated, "work:6"))
        assertNull(CatalogueDirectoryFixtures.seriesForWork(repeated, "missing-work"))
    }

    @Test
    fun authorFixtureKeyPreservesExistingPunctuationForSavedPreferences() {
        val linden = work("work:linden", "River Glass", "R. Linden")
        val distinctPunctuation = work("work:linden-alt", "River Light", "R Linden")
        val authors = CatalogueDirectoryFixtures.authors(listOf(linden, distinctPunctuation))

        assertEquals("fixture:author:r.-linden", authors.single { it.name == "R. Linden" }.id)
        assertEquals("fixture:author:r-linden", authors.single { it.name == "R Linden" }.id)
    }

    @Test
    fun localAuthorSavesToggleSeparatelyAndNeverCreateSiteFollowState() {
        val saves = LocalAuthorSaves()
        val authorId = "fixture:author:mara-vale"

        assertFalse(saves.contains(authorId))
        assertTrue(saves.toggle(authorId))
        assertTrue(saves.contains(authorId))
        assertFalse(saves.toggle(authorId))
        assertFalse(saves.contains(authorId))
    }

    @Test
    fun localAuthorSaveSnapshotCanBePersistedAndRestoredWithoutChangingFixtureWorks() {
        val before = works.toList()
        val first = LocalAuthorSaves()
        first.toggle("fixture:author:mara-vale")

        val restored = LocalAuthorSaves(first.snapshot())

        assertTrue(restored.contains("fixture:author:mara-vale"))
        assertEquals(setOf("fixture:author:mara-vale"), restored.snapshot())
        assertEquals(before, works)
        assertSame(lastLight, works.first())
    }

    @Test
    fun seriesNeedsItsBundledCurrentWorkIdentity() {
        assertNull(CatalogueDirectoryFixtures.series(listOf(inlandLine)))
        assertNotNull(CatalogueDirectoryFixtures.series(works))
    }

    @Test
    fun seriesCoverBelongsToSeriesAndIsIndependentOfWorkIdentity() {
        val series = CatalogueDirectoryFixtures.series(works)!!
        val cover = CatalogueDirectoryFixtures.usableSeriesCover(series)!!

        assertEquals(series.id, cover.seriesId)
        assertFalse(cover.seriesId == lastLight.id)
        assertTrue(cover.mediaId.startsWith("fixture-series-cover-"))
        assertTrue(cover.attribution.contains("not a work attachment"))
    }

    @Test
    fun missingOrMisownedSeriesCoverUsesJacketFallback() {
        val series = CatalogueDirectoryFixtures.series(works)!!

        assertNull(CatalogueDirectoryFixtures.usableSeriesCover(series.copy(cover = null)))
        assertNull(CatalogueDirectoryFixtures.usableSeriesCover(series.copy(cover = series.cover!!.copy(seriesId = lastLight.id))))
    }

    private fun work(id: String, title: String, author: String) = Work(
        id = id,
        coverKey = id,
        title = title,
        author = author,
        category = "NON-EROTIC",
        contentType = "story",
        wordCount = 500,
        blockCount = 3,
        chapterCount = 2,
        revisionId = 1,
    )
}
