package com.litapp.ui

import com.litapp.core.LiveSubmission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseHomePolicyTest {

    @Test
    fun modes_keep_contract_order_and_route_browse_defaults_to_new_stories_surface() {
        assertEquals(BrowseHomeMode.New, BrowseHomePolicy.initialMode())
        assertEquals(
            listOf(
                BrowseHomeMode.New,
                BrowseHomeMode.TopStories,
                BrowseHomeMode.Categories,
                BrowseHomeMode.Tags,
            ),
            BrowseHomePolicy.modes(),
        )
        assertEquals(
            listOf("New", "Top Stories", "Categories", "Tags"),
            BrowseHomePolicy.modes().map { BrowseHomePolicy.modeLabel(it) },
        )

        val defaultMode = BrowseHomePolicy.initialMode()
        assertEquals(BrowseHomeMode.New, defaultMode)
        assertEquals(BrowseHomeSurface.NewStories, BrowseHomePolicy.surfaceFor(Route.Browse, defaultMode))
        assertEquals(BrowseHomeSurface.NewStories, BrowseHomePolicy.surfaceFor(Route.Browse, BrowseHomeMode.New))
    }

    @Test
    fun browse_modes_map_to_matching_surfaces_and_non_browse_routes_have_none() {
        assertEquals(BrowseHomeSurface.TopStories, BrowseHomePolicy.surfaceFor(Route.Browse, BrowseHomeMode.TopStories))
        assertEquals(BrowseHomeSurface.Categories, BrowseHomePolicy.surfaceFor(Route.Browse, BrowseHomeMode.Categories))
        assertEquals(BrowseHomeSurface.Tags, BrowseHomePolicy.surfaceFor(Route.Browse, BrowseHomeMode.Tags))

        for (route in Route.entries.filterNot { it == Route.Browse }) {
            for (mode in BrowseHomeMode.entries) {
                assertNull("${route.name}/$mode", BrowseHomePolicy.surfaceFor(route, mode))
            }
        }
    }

    @Test
    fun lead_selection_skips_invalid_items_and_keeps_source_order() {
        val blankTitle = submission(1, "   ", "blank-title")
        val blankSlug = submission(2, "Blank slug", "   ")
        val firstValid = submission(3, "Harbor Light", "harbor-light")
        val secondValid = submission(4, "Quiet Meadow", "quiet-meadow")
        val sourceOrdered = listOf(blankTitle, blankSlug, firstValid, secondValid)

        assertEquals(2, BrowseHomePolicy.leadIndex(sourceOrdered))
        assertEquals(firstValid, BrowseHomePolicy.leadFor(sourceOrdered))
        assertEquals(listOf(blankTitle, blankSlug, secondValid), BrowseHomePolicy.rowsAfterLead(sourceOrdered))

        val beforeLead = submission(1, "", "missing-title")
        val lead = submission(2, "Harbor Light", "harbor-light-a")
        val sameTitle = submission(3, "Harbor Light", "harbor-light-b")
        val later = submission(4, "Quiet Meadow", "quiet-meadow")
        val items = listOf(beforeLead, lead, sameTitle, later)

        assertEquals(1, BrowseHomePolicy.leadIndex(items))
        assertEquals(lead, BrowseHomePolicy.leadFor(items))
        val rows = BrowseHomePolicy.rowsAfterLead(items)
        assertEquals(listOf(beforeLead, sameTitle, later), rows)
        assertFalse(rows.any { it.id == lead.id })
        assertEquals(listOf(1, 3, 4), rows.map { it.id })

        val allInvalid = listOf(
            submission(1, "", "missing-title"),
            submission(2, "Missing slug", "   "),
            submission(3, "  ", "  "),
        )
        assertEquals(-1, BrowseHomePolicy.leadIndex(allInvalid))
        assertNull(BrowseHomePolicy.leadFor(allInvalid))
        assertEquals(allInvalid, BrowseHomePolicy.rowsAfterLead(allInvalid))
        assertEquals(listOf(1, 2, 3), BrowseHomePolicy.rowsAfterLead(allInvalid).map { it.id })

        val leadWithMissingMeta = submission(
            id = 1,
            title = "Harbor Light",
            slug = "harbor-light",
            authorName = "  ",
            description = "",
            wordsCount = 0,
        )
        val second = submission(
            id = 2,
            title = "Quiet Meadow",
            slug = "quiet-meadow",
            authorName = "",
            description = "   ",
        )
        val third = submission(id = 3, title = "Salt Water", slug = "salt-water", wordsCount = 0)
        val missingMetaItems = listOf(leadWithMissingMeta, second, third)

        assertEquals(0, BrowseHomePolicy.leadIndex(missingMetaItems))
        assertEquals(leadWithMissingMeta, BrowseHomePolicy.leadFor(missingMetaItems))
        assertEquals(listOf(second, third), BrowseHomePolicy.rowsAfterLead(missingMetaItems))
        assertNull(StoryDurationPolicy.label(leadWithMissingMeta.wordsCount))
    }

    @Test
    fun empty_and_single_item_feeds_have_expected_lead_and_rows() {
        val empty = emptyList<LiveSubmission>()
        assertEquals(-1, BrowseHomePolicy.leadIndex(empty))
        assertNull(BrowseHomePolicy.leadFor(empty))
        assertEquals(emptyList<LiveSubmission>(), BrowseHomePolicy.rowsAfterLead(empty))

        val only = submission(1, "Harbor Light", "harbor-light")
        val single = listOf(only)
        assertEquals(0, BrowseHomePolicy.leadIndex(single))
        assertEquals(only, BrowseHomePolicy.leadFor(single))
        assertTrue(BrowseHomePolicy.rowsAfterLead(single).isEmpty())
    }

    @Test
    fun loading_gates_refetch_initial_or_retryable_states_and_skip_loaded_in_flight_or_failed() {
        val challenge = "https://literotica.com/challenge"

        assertTrue(BrowseHomePolicy.shouldLoadTopStories(null, false, false, null, null))
        assertTrue(BrowseHomePolicy.shouldLoadTopStories(1, true, true, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadTopStories(0, false, false, null, null))
        assertTrue(BrowseHomePolicy.shouldLoadTopStories(0, false, false, "offline", null))
        assertTrue(BrowseHomePolicy.shouldLoadTopStories(0, false, false, null, challenge))
        assertFalse(BrowseHomePolicy.shouldLoadTopStories(0, true, false, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadTopStories(0, false, true, null, null))

        assertTrue(BrowseHomePolicy.shouldLoadCategories(false, false, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadCategories(true, false, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadCategories(false, true, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadCategories(false, false, "offline", null))
        assertFalse(BrowseHomePolicy.shouldLoadCategories(false, false, null, challenge))
        assertTrue(BrowseHomePolicy.shouldLoadTags(false, false, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadTags(true, false, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadTags(false, true, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadTags(false, false, "offline", null))
        assertFalse(BrowseHomePolicy.shouldLoadTags(false, false, null, challenge))

        assertFalse(BrowseHomePolicy.shouldLoadTopStories(0, true, false, "offline", challenge))
        assertFalse(BrowseHomePolicy.shouldLoadTopStories(0, false, true, "offline", challenge))
        assertFalse(BrowseHomePolicy.shouldLoadCategories(true, false, "offline", challenge))
        assertFalse(BrowseHomePolicy.shouldLoadCategories(false, true, "offline", challenge))
        assertFalse(BrowseHomePolicy.shouldLoadTags(true, false, "offline", challenge))
        assertFalse(BrowseHomePolicy.shouldLoadTags(false, true, "offline", challenge))
    }
}

private fun submission(
    id: Int,
    title: String,
    slug: String,
    authorName: String = "Fictional Author $id",
    description: String = "A fictional neutral summary.",
    wordsCount: Int = 1200,
): LiveSubmission = LiveSubmission(
    id = id,
    title = title,
    slug = slug,
    description = description,
    authorName = authorName,
    authorId = 1000 + id,
    categoryId = 1,
    categoryName = "Fiction",
    wordsCount = wordsCount,
    rateAll = 0.0,
    isHot = false,
    isNew = true,
    writersPick = false,
    contestWinner = false,
    tags = emptyList(),
    series = null,
    type = "story",
)
