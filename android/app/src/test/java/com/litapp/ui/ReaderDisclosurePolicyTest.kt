package com.litapp.ui

import com.litapp.core.storyTagPreview
import com.litapp.data.Chapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderDisclosurePolicyTest {

    private fun chapters(count: Int, blocksPerChapter: Long = 3L): List<Chapter> =
        (0 until count).map { index ->
            Chapter(
                index = index.toLong(),
                title = "Chapter title ${index + 1}",
                firstOrdinal = index * blocksPerChapter,
                blockCount = blocksPerChapter,
            )
        }

    // --- disclosure state -------------------------------------------------

    @Test
    fun allThreePanelsStartCollapsedAndTheHeadersStayDiscoverable() {
        val state = ReaderDisclosurePolicy.collapsed("lit:1")
        for (section in ReaderDisclosureSection.entries) {
            assertFalse(section.title, state.isExpanded(section))
        }
        assertEquals(0, state.savedFlags)
        assertTrue(state.allCollapsedForTest())
        assertEquals("Tags, collapsed", ReaderDisclosurePolicy.headerLabel(ReaderDisclosureSection.Tags, false))
        assertEquals(
            "Story details, expanded",
            ReaderDisclosurePolicy.headerLabel(ReaderDisclosureSection.StoryDetails, true),
        )
        assertEquals("Chapters, expanded", ReaderDisclosurePolicy.headerLabel(ReaderDisclosureSection.Chapters, true))
    }

    @Test
    fun openingOrClosingOnePanelLeavesTheOtherTwoAlone() {
        var state = ReaderDisclosurePolicy.collapsed("lit:1")

        state = state.toggle(ReaderDisclosureSection.Tags)
        assertTrue(state.isExpanded(ReaderDisclosureSection.Tags))
        assertFalse(state.isExpanded(ReaderDisclosureSection.StoryDetails))
        assertFalse(state.isExpanded(ReaderDisclosureSection.Chapters))

        state = state.toggle(ReaderDisclosureSection.Chapters)
        assertTrue(state.isExpanded(ReaderDisclosureSection.Tags))
        assertFalse(state.isExpanded(ReaderDisclosureSection.StoryDetails))
        assertTrue(state.isExpanded(ReaderDisclosureSection.Chapters))

        state = state.toggle(ReaderDisclosureSection.Tags)
        assertFalse(state.isExpanded(ReaderDisclosureSection.Tags))
        assertFalse(state.isExpanded(ReaderDisclosureSection.StoryDetails))
        assertTrue(state.isExpanded(ReaderDisclosureSection.Chapters))

        assertEquals(0, state.collapseAll().openFlags)
        // Collapsing never forgets which work it belongs to.
        assertEquals("lit:1", state.collapseAll().workId)
    }

    @Test
    fun openPanelsSurviveRotationThroughOneSavedInt() {
        val before = ReaderDisclosurePolicy.collapsed("lit:7")
            .toggle(ReaderDisclosureSection.StoryDetails)
            .toggle(ReaderDisclosureSection.Chapters)
        val after = ReaderDisclosurePolicy.restore("lit:7", "lit:7", before.savedFlags)
        assertEquals(before, after)
        assertFalse(after.isExpanded(ReaderDisclosureSection.Tags))
        assertTrue(after.isExpanded(ReaderDisclosureSection.StoryDetails))
        assertTrue(after.isExpanded(ReaderDisclosureSection.Chapters))
    }

    @Test
    fun aDifferentWorkOrNoSavedStateStartsCollapsedAgain() {
        assertEquals(
            ReaderDisclosurePolicy.collapsed("lit:2"),
            ReaderDisclosurePolicy.restore("lit:2", "lit:1", ReaderDisclosurePolicy.KNOWN_FLAGS),
        )
        assertEquals(
            ReaderDisclosurePolicy.collapsed("lit:2"),
            ReaderDisclosurePolicy.restore("lit:2", null, ReaderDisclosurePolicy.KNOWN_FLAGS),
        )
        // Unknown bits from a newer build are dropped, the known three survive.
        assertEquals(7, ReaderDisclosurePolicy.restore("lit:2", "lit:2", 0xFF).openFlags)
    }

    // --- tags -------------------------------------------------------------

    @Test
    fun tagsPreviewShowsTheChipsTag67KeptAndLabelsTheRemainder() {
        val three = ReaderDisclosurePolicy.tagsPanel(
            storyTagPreview(listOf("slow burn", "first time", "outdoors")),
        )
        assertEquals(listOf("slow burn", "first time", "outdoors"), three.visible)
        assertNull(three.moreLabel)
        assertNull(three.unavailableMessage)

        val short = ReaderDisclosurePolicy.tagsPanel(storyTagPreview(listOf("slow burn", "first time")))
        assertEquals(listOf("slow burn", "first time"), short.visible)
        assertNull(short.moreLabel)

        val overflow = ReaderDisclosurePolicy.tagsPanel(
            storyTagPreview(listOf("a", "b", "c", "d", "e")),
        )
        assertEquals(listOf("a", "b", "c"), overflow.visible)
        assertEquals("+2 more", overflow.moreLabel)

        // Duplicate spelling never reaches the panel: TAG67 already keeps one chip.
        val duplicate = ReaderDisclosurePolicy.tagsPanel(storyTagPreview(listOf("Romance", "romance")))
        assertEquals(listOf("Romance"), duplicate.visible)
        assertNull(duplicate.moreLabel)
    }

    @Test
    fun tagsPanelSaysSoWhenTheWorkHasNoTags() {
        assertEquals(ReaderDisclosurePolicy.NO_TAGS, ReaderDisclosurePolicy.tagsPanel(null).unavailableMessage)
        assertEquals(
            ReaderDisclosurePolicy.NO_TAGS,
            ReaderDisclosurePolicy.tagsPanel(storyTagPreview(listOf(" ", "<b></b>"))).unavailableMessage,
        )
        assertTrue(ReaderDisclosurePolicy.tagsPanel(null).visible.isEmpty())
    }

    // --- story details ----------------------------------------------------

    @Test
    fun detailsPanelListsOnlyKnownFactsInOneOrderWithoutRepeatingTheTitle() {
        val panel = ReaderDisclosurePolicy.detailsPanel(
            author = " Ada Lovelace ",
            category = "Romance",
            duration = "about 12 min",
            stats = listOf(
                ReaderDetailFact("Views", "1.2k"),
                ReaderDetailFact("Words", "3,400"),
                ReaderDetailFact("Rating", " "),
                ReaderDetailFact("Author", "Someone Else"),
            ),
            synopsis = "A long night in the hills.",
        )
        assertEquals(
            listOf(
                ReaderDetailFact("Author", "Ada Lovelace"),
                ReaderDetailFact("Category", "Romance"),
                ReaderDetailFact("Reading time", "about 12 min"),
                ReaderDetailFact("Views", "1.2k"),
                ReaderDetailFact("Words", "3,400"),
            ),
            panel.facts,
        )
        assertEquals("A long night in the hills.", panel.synopsis)
        assertNull(panel.unavailableMessage)
        // The header above already shows the title; a details row would repeat it.
        assertTrue(panel.facts.none { it.label == "Title" })
    }

    @Test
    fun detailsPanelKeepsTheHeaderDiscoverableAndSaysWhenNothingIsKnown() {
        val blank = ReaderDisclosurePolicy.detailsPanel(
            author = "",
            category = " ",
            duration = null,
            stats = emptyList(),
            synopsis = "   ",
        )
        assertTrue(blank.facts.isEmpty())
        assertEquals("", blank.synopsis)
        assertEquals(ReaderDisclosurePolicy.NO_DETAILS, blank.unavailableMessage)

        val onlySynopsis = ReaderDisclosurePolicy.detailsPanel("", "", null, emptyList(), "One line.")
        assertTrue(onlySynopsis.facts.isEmpty())
        assertEquals("One line.", onlySynopsis.synopsis)
        assertNull(onlySynopsis.unavailableMessage)
    }

    // --- chapters ---------------------------------------------------------

    @Test
    fun chaptersPanelSaysSoWhenTheManifestHasNoChapters() {
        val none = ReaderDisclosurePolicy.chaptersPanel(emptyList(), anchorOrdinal = null)
        assertEquals(ReaderChapterKind.None, none.kind)
        assertTrue(none.entries.isEmpty())
        assertEquals(ReaderDisclosurePolicy.NO_CHAPTERS, none.unavailableMessage)
        assertNull(none.allChaptersLabel)
        assertNull(none.seriesLabel)
    }

    @Test
    fun aLongWorkPreviewsTheCurrentChapterWithItsNeighbours() {
        val panel = ReaderDisclosurePolicy.chaptersPanel(chapters(12), anchorOrdinal = 12L)
        assertEquals(ReaderChapterKind.Chapters, panel.kind)
        assertEquals(listOf("Chapter 4", "Chapter 5", "Chapter 6"), panel.entries.map { it.label })
        assertEquals(listOf(3L, 4L, 5L), panel.entries.map { it.index })
        assertEquals(listOf(false, true, false), panel.entries.map { it.isCurrent })
        assertEquals(
            listOf(ChapterState.Finished, ChapterState.Current, ChapterState.Unread),
            panel.entries.map { it.state },
        )
        assertEquals(12, panel.knownCount)
        assertEquals(9, panel.hiddenCount)
        assertEquals("All chapters (12)", panel.allChaptersLabel)
        assertNull(panel.unavailableMessage)

        val first = ReaderDisclosurePolicy.chaptersPanel(chapters(12), anchorOrdinal = 0L)
        assertEquals(listOf(0L, 1L, 2L), first.entries.map { it.index })

        val last = ReaderDisclosurePolicy.chaptersPanel(chapters(12), anchorOrdinal = 33L)
        assertEquals(listOf(9L, 10L, 11L), last.entries.map { it.index })
    }

    @Test
    fun aShortWorkShowsEveryChapterAndNoAllChaptersLink() {
        val panel = ReaderDisclosurePolicy.chaptersPanel(chapters(3), anchorOrdinal = 3L)
        assertEquals(3, panel.entries.size)
        assertEquals(0, panel.hiddenCount)
        assertNull(panel.allChaptersLabel)
        assertEquals(listOf("Chapter 1", "Chapter 2", "Chapter 3"), panel.entries.map { it.label })
    }

    @Test
    fun chapterBoundariesFollowTheContentsPolicy() {
        val panel = ReaderDisclosurePolicy.chaptersPanel(chapters(3), anchorOrdinal = 3L)
        assertEquals(
            listOf(ChapterState.Finished, ChapterState.Current, ChapterState.Unread),
            panel.entries.map { it.state },
        )
        // Exactly on a chapter's first ordinal is that chapter, not the one before.
        assertEquals(1L, panel.entries.first { it.isCurrent }.index)
        // Before any stored position the header shows chapter one, so it is current here too.
        val unstarted = ReaderDisclosurePolicy.chaptersPanel(chapters(3), anchorOrdinal = null)
        assertEquals(0L, unstarted.entries.first { it.isCurrent }.index)
    }

    @Test
    fun aPartialWorkListsOnlyLoadedChaptersAndOffersTheExistingLoadAction() {
        val panel = ReaderDisclosurePolicy.chaptersPanel(
            chapters = chapters(5),
            anchorOrdinal = 0L,
            partial = true,
            pagesLoaded = 2,
            pagesTotal = 9,
        )
        assertEquals(5, panel.knownCount)
        assertEquals("Loaded 2 of 9 pages.", panel.note)
        assertEquals("All loaded chapters", panel.allChaptersLabel)
        assertEquals("Load next page", panel.loadLabel)
        // A whole-work count is never inferred from the pages the provider reported.
        val allLabel = panel.allChaptersLabel ?: error("expected an all-chapters label")
        assertFalse(allLabel.contains("9"))
        assertFalse(allLabel.contains("5"))
    }

    @Test
    fun aCompleteWorkHasNoPartialNoteAndNoLoadAction() {
        val panel = ReaderDisclosurePolicy.chaptersPanel(chapters(5), anchorOrdinal = 0L)
        assertNull(panel.note)
        assertNull(panel.loadLabel)
    }

    @Test
    fun oneContinuousTextIsLabelledAsProviderPagesNotChapters() {
        val panel = ReaderDisclosurePolicy.chaptersPanel(
            chapters = chapters(1, blocksPerChapter = 40L),
            anchorOrdinal = 0L,
            partial = true,
            pagesLoaded = 1,
            pagesTotal = 5,
        )
        assertEquals(ReaderChapterKind.ProviderPages, panel.kind)
        assertTrue(panel.entries.isEmpty())
        assertEquals(ReaderDisclosurePolicy.CONTINUOUS_TEXT, panel.note)
        assertNull(panel.allChaptersLabel)
        assertEquals(1, panel.knownCount)
    }

    @Test
    fun aSeriesPartIsNamedOnlyWhenBothNumbersAreConfirmed() {
        assertEquals(
            "Part 2 of 5",
            ReaderDisclosurePolicy.chaptersPanel(
                chapters(4),
                anchorOrdinal = 0L,
                series = ReaderSeriesPart(number = 2, count = 5),
            ).seriesLabel,
        )
        assertNull(
            ReaderDisclosurePolicy.chaptersPanel(chapters(4), 0L, series = ReaderSeriesPart(0, 5)).seriesLabel,
        )
        assertNull(
            ReaderDisclosurePolicy.chaptersPanel(chapters(4), 0L, series = ReaderSeriesPart(6, 5)).seriesLabel,
        )
    }

    @Test
    fun chapterRowsAreSpokenWithoutChromeOrProgressNumbers() {
        val panel = ReaderDisclosurePolicy.chaptersPanel(chapters(3), anchorOrdinal = 3L)
        assertEquals("Chapter 1, Chapter title 1, finished", panel.entries[0].spoken)
        assertEquals("Chapter 2, Chapter title 2, current chapter", panel.entries[1].spoken)
        assertEquals("Chapter 3, Chapter title 3, unread", panel.entries[2].spoken)
        assertTrue(panel.entries.none { it.spoken.contains("%") })
    }

    // --- separation from reading state -----------------------------------

    @Test
    fun expandingAPanelIsNotReadingInputAndCarriesNoProgress() {
        val fields = ReaderDisclosureState::class.java.declaredFields.map { it.name.lowercase() }
        for (banned in listOf("progress", "percent", "ordinal", "utf16", "spoken", "word")) {
            assertTrue("$banned leaked into disclosure state: $fields", fields.none { it.contains(banned) })
        }
        val before = ReaderDisclosurePolicy.chaptersPanel(chapters(4), anchorOrdinal = 0L)
        var state = ReaderDisclosurePolicy.collapsed("lit:1")
        for (section in ReaderDisclosureSection.entries) state = state.toggle(section)
        val after = ReaderDisclosurePolicy.chaptersPanel(chapters(4), anchorOrdinal = 0L)
        assertEquals(before, after)
        assertEquals(7, state.savedFlags)
    }

    private fun ReaderDisclosureState.allCollapsedForTest(): Boolean =
        ReaderDisclosureSection.entries.none { isExpanded(it) }
}
