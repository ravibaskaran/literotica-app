package com.litapp.ui

import com.litapp.account.MemberListSort
import com.litapp.account.SortableMemberItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryControlsPolicyTest {

    @Test
    fun contests_empty_copy_distinguishes_unfiltered_from_category_filtered() {
        val unfiltered = contestsEmptyCopy(categoryFiltered = false)
        assertEquals("No contest winners", unfiltered.title)
        assertTrue(unfiltered.body.contains("No contest winners", ignoreCase = true))
        assertFalse(unfiltered.body.contains("category", ignoreCase = true))

        val filtered = contestsEmptyCopy(categoryFiltered = true)
        assertEquals("No contest winners", filtered.title)
        assertTrue(filtered.body.contains("category filter", ignoreCase = true))
    }

    @Test
    fun member_sort_choices_keep_date_added_and_hide_unavailable_date_sorts() {
        val items = listOf(
            SortableMemberItem(workId = "1", title = "Beta", dateAddedEpochSec = 100L),
        )
        val state = memberSortChoiceState(
            allowedSorts = listOf(
                MemberListSort.DateAdded,
                MemberListSort.TitleAZ,
                MemberListSort.DatePublished,
            ),
            items = items,
            selectedSort = MemberListSort.TitleAZ,
        )
        assertEquals(MemberListSort.TitleAZ, state.effectiveSort)
        assertEquals(listOf(MemberListSort.DateAdded, MemberListSort.TitleAZ), state.visibleSorts)
    }

    @Test
    fun member_sort_choices_fall_back_to_date_added_when_selection_is_not_allowed() {
        val state = memberSortChoiceState(
            allowedSorts = listOf(MemberListSort.DateAdded),
            items = emptyList(),
            selectedSort = MemberListSort.TitleAZ,
        )
        assertEquals(MemberListSort.DateAdded, state.effectiveSort)
        assertEquals(listOf(MemberListSort.DateAdded), state.visibleSorts)
    }

    @Test
    fun member_sort_choices_keep_date_added_even_without_date_metadata() {
        val noDates = listOf(SortableMemberItem(workId = "1", title = "Alpha"))
        val state = memberSortChoiceState(
            allowedSorts = listOf(MemberListSort.DateAdded, MemberListSort.DatePublished),
            items = noDates,
            selectedSort = MemberListSort.DateAdded,
        )
        assertEquals(MemberListSort.DateAdded, state.effectiveSort)
        assertEquals(listOf(MemberListSort.DateAdded), state.visibleSorts)
    }

    @Test
    fun member_sort_choices_show_date_published_when_metadata_is_usable() {
        val published = listOf(
            SortableMemberItem(workId = "1", title = "Alpha", datePublishedEpochSec = 200L),
        )
        val state = memberSortChoiceState(
            allowedSorts = listOf(MemberListSort.DateAdded, MemberListSort.DatePublished),
            items = published,
            selectedSort = MemberListSort.DatePublished,
        )
        assertEquals(MemberListSort.DatePublished, state.effectiveSort)
        assertEquals(
            listOf(MemberListSort.DateAdded, MemberListSort.DatePublished),
            state.visibleSorts,
        )
    }

    @Test
    fun member_sort_choices_fall_back_when_selected_visible_sort_loses_metadata() {
        val noDates = listOf(SortableMemberItem(workId = "1", title = "Alpha"))
        val state = memberSortChoiceState(
            allowedSorts = listOf(MemberListSort.DateAdded, MemberListSort.DatePublished),
            items = noDates,
            selectedSort = MemberListSort.DatePublished,
        )
        assertEquals(MemberListSort.DateAdded, state.effectiveSort)
        assertEquals(listOf(MemberListSort.DateAdded), state.visibleSorts)
    }

    @Test
    fun discovery_filter_trigger_uses_shared_label_and_description() {
        assertEquals("Filters", DISCOVERY_FILTERS_LABEL)
        assertEquals("Open advanced search", DISCOVERY_FILTERS_DESCRIPTION)
    }
}
