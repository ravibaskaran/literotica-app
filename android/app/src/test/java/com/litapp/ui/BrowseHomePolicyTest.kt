package com.litapp.ui

import com.litapp.core.LiveSubmission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowseHomePolicyTest {

    @Test
    fun initial_mode_is_new_and_modes_keep_contract_order() {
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
    }

    @Test
    fun routeBrowseUsesNewStoriesSurfaceByDefault() {
        val defaultMode = BrowseHomePolicy.initialMode()
        assertEquals(BrowseHomeMode.New, defaultMode)
        assertEquals(BrowseHomeSurface.NewStories, BrowseHomePolicy.surfaceFor(Route.Browse, defaultMode))
        assertEquals(BrowseHomeSurface.NewStories, BrowseHomePolicy.surfaceFor(Route.Browse, BrowseHomeMode.New))
    }

    @Test
    fun browse_modes_map_to_matching_surfaces() {
        assertEquals(BrowseHomeSurface.TopStories, BrowseHomePolicy.surfaceFor(Route.Browse, BrowseHomeMode.TopStories))
        assertEquals(BrowseHomeSurface.Categories, BrowseHomePolicy.surfaceFor(Route.Browse, BrowseHomeMode.Categories))
        assertEquals(BrowseHomeSurface.Tags, BrowseHomePolicy.surfaceFor(Route.Browse, BrowseHomeMode.Tags))
    }

    @Test
    fun non_browse_routes_have_no_browse_surface() {
        for (route in Route.entries.filterNot { it == Route.Browse }) {
            for (mode in BrowseHomeMode.entries) {
                assertNull("${route.name}/$mode", BrowseHomePolicy.surfaceFor(route, mode))
            }
        }
    }

    @Test
    fun lead_selection_skips_blank_titles_and_slugs_in_source_order() {
        val blankTitle = submission(1, "   ", "blank-title")
        val blankSlug = submission(2, "Blank slug", "   ")
        val firstValid = submission(3, "Harbor Light", "harbor-light")
        val secondValid = submission(4, "Quiet Meadow", "quiet-meadow")
        val items = listOf(blankTitle, blankSlug, firstValid, secondValid)

        assertEquals(2, BrowseHomePolicy.leadIndex(items))
        assertEquals(firstValid, BrowseHomePolicy.leadFor(items))
        assertEquals(listOf(blankTitle, blankSlug, secondValid), BrowseHomePolicy.rowsAfterLead(items))
    }

    @Test
    fun empty_feed_has_no_lead_or_rows() {
        val items = emptyList<LiveSubmission>()
        assertEquals(-1, BrowseHomePolicy.leadIndex(items))
        assertNull(BrowseHomePolicy.leadFor(items))
        assertEquals(emptyList<LiveSubmission>(), BrowseHomePolicy.rowsAfterLead(items))
    }

    @Test
    fun single_valid_item_becomes_lead_with_no_following_rows() {
        val only = submission(1, "Harbor Light", "harbor-light")
        val items = listOf(only)

        assertEquals(0, BrowseHomePolicy.leadIndex(items))
        assertEquals(only, BrowseHomePolicy.leadFor(items))
        assertTrue(BrowseHomePolicy.rowsAfterLead(items).isEmpty())
    }

    @Test
    fun lead_is_removed_once_and_same_title_different_ids_remain_in_order() {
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
    }

    @Test
    fun all_invalid_items_have_no_lead_and_preserve_rows() {
        val items = listOf(
            submission(1, "", "missing-title"),
            submission(2, "Missing slug", "   "),
            submission(3, "  ", "  "),
        )

        assertEquals(-1, BrowseHomePolicy.leadIndex(items))
        assertNull(BrowseHomePolicy.leadFor(items))
        assertEquals(items, BrowseHomePolicy.rowsAfterLead(items))
        assertEquals(listOf(1, 2, 3), BrowseHomePolicy.rowsAfterLead(items).map { it.id })
    }

    @Test
    fun first_valid_lead_accepts_missing_author_description_and_duration_and_keeps_order() {
        val lead = submission(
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
        val items = listOf(lead, second, third)

        assertEquals(0, BrowseHomePolicy.leadIndex(items))
        assertEquals(lead, BrowseHomePolicy.leadFor(items))
        assertEquals(listOf(second, third), BrowseHomePolicy.rowsAfterLead(items))
        assertNull(StoryDurationPolicy.label(lead.wordsCount))
    }

    @Test
    fun top_stories_loading_gate_skips_loaded_feed_and_loads_initial_or_retryable_states() {
        assertTrue(BrowseHomePolicy.shouldLoadTopStories(null, false, false, null, null))
        assertTrue(BrowseHomePolicy.shouldLoadTopStories(1, true, true, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadTopStories(0, false, false, null, null))
        assertTrue(BrowseHomePolicy.shouldLoadTopStories(0, false, false, "offline", null))
        assertTrue(BrowseHomePolicy.shouldLoadTopStories(0, false, false, null, "https://literotica.com/challenge"))
        assertFalse(BrowseHomePolicy.shouldLoadTopStories(0, true, false, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadTopStories(0, false, true, null, null))
    }

    @Test
    fun categories_and_tags_loading_gates_skip_loaded_or_in_flight_or_failed_states() {
        assertTrue(BrowseHomePolicy.shouldLoadCategories(false, false, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadCategories(true, false, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadCategories(false, true, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadCategories(false, false, "offline", null))
        assertFalse(BrowseHomePolicy.shouldLoadCategories(false, false, null, "https://literotica.com/challenge"))
        assertTrue(BrowseHomePolicy.shouldLoadTags(false, false, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadTags(true, false, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadTags(false, true, null, null))
        assertFalse(BrowseHomePolicy.shouldLoadTags(false, false, "offline", null))
        assertFalse(BrowseHomePolicy.shouldLoadTags(false, false, null, "https://literotica.com/challenge"))
    }

    @Test
    fun loading_gates_do_not_refetch_in_flight_or_loaded_surfaces_with_stale_error_or_challenge() {
        val challenge = "https://literotica.com/challenge"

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
