package com.litapp.core

import com.litapp.data.SearchFilters
import com.litapp.data.SearchSort
import com.litapp.data.SearchSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRecoveryTest {

    private fun richDraft() = SearchDraftState(
        query = "slow night",
        spec = SearchSpec(
            query = "slow night",
            scope = com.litapp.data.SearchScope.Stories,
            sort = SearchSort.WordCount,
            filters = SearchFilters(
                categories = setOf("Romance"),
                author = "Writer",
                tags = setOf("office"),
                popular = true,
                winner = true,
                editorsChoice = true,
                liveSort = "date desc",
                excludedTags = setOf("outdoor"),
                excludedCategories = setOf("Sci-Fi"),
                hideRead = true,
                exactPhrase = true,
            ),
        ),
        availableTimeOption = AvailableTimeOption.TenMinutes,
    )

    @Test
    fun removeConstraintClearsOnlyTheChosenConstraint() {
        val draft = richDraft()
        val queryRemoved = removeConstraint(draft, SearchConstraintKind.Query)
        assertEquals("", queryRemoved.query)
        assertEquals("", queryRemoved.spec.query)
        assertEquals(draft.filters.copy(exactPhrase = true), queryRemoved.filters)
        assertEquals(draft.spec.sort, queryRemoved.spec.sort)

        assertEquals(draft.query, removeConstraint(draft, SearchConstraintKind.ExactPhrase).query)
        assertFalse(removeConstraint(draft, SearchConstraintKind.ExactPhrase).filters.exactPhrase)
        assertEquals(
            draft.filters.copy(author = null),
            removeConstraint(draft, SearchConstraintKind.Author).filters,
        )
        assertEquals(
            draft.filters.copy(tags = emptySet()),
            removeConstraint(draft, SearchConstraintKind.IncludedTags).filters,
        )
        assertEquals(
            draft.filters.copy(categories = emptySet()),
            removeConstraint(draft, SearchConstraintKind.IncludedCategories).filters,
        )
        assertEquals(
            draft.filters.copy(excludedTags = emptySet()),
            removeConstraint(draft, SearchConstraintKind.ExcludedTags).filters,
        )
        assertEquals(
            draft.filters.copy(excludedCategories = emptySet()),
            removeConstraint(draft, SearchConstraintKind.ExcludedCategories).filters,
        )
        assertEquals(
            draft.filters.copy(popular = false, winner = false, editorsChoice = false),
            removeConstraint(draft, SearchConstraintKind.Flags).filters,
        )
        val sortRemoved = removeConstraint(draft, SearchConstraintKind.Sort)
        assertEquals(SearchSort.Title, sortRemoved.spec.sort)
        assertEquals(null, sortRemoved.filters.liveSort)
        assertEquals(draft.filters.copy(liveSort = null), sortRemoved.filters)
        assertEquals(draft.query, sortRemoved.query)

        listOf(
            SearchConstraintKind.Query,
            SearchConstraintKind.ExactPhrase,
            SearchConstraintKind.Author,
            SearchConstraintKind.IncludedTags,
            SearchConstraintKind.IncludedCategories,
            SearchConstraintKind.ExcludedTags,
            SearchConstraintKind.ExcludedCategories,
            SearchConstraintKind.Flags,
            SearchConstraintKind.Sort,
        ).forEach { kind ->
            assertEquals(AvailableTimeOption.TenMinutes, removeConstraint(draft, kind).availableTimeOption)
        }
        val timeRemoved = removeConstraint(draft, SearchConstraintKind.TimeLimit)
        assertNull(timeRemoved.availableTimeOption)
        assertEquals(draft.query, timeRemoved.query)
        assertEquals(draft.spec, timeRemoved.spec)
    }

    @Test
    fun timeLimitIsAnActiveConstraintAndCanBeRemovedAlone() {
        val timeOnly = SearchDraftState("", SearchSpec(), availableTimeOption = AvailableTimeOption.ThirtyMinutes)
        assertEquals(
            listOf(SearchConstraintKind.TimeLimit to "time limit"),
            activeSearchConstraints(timeOnly),
        )
        assertTrue(searchDraftHasConstraints(timeOnly))
        val removed = removeConstraint(timeOnly, SearchConstraintKind.TimeLimit)
        assertNull(removed.availableTimeOption)
        assertFalse(searchDraftHasConstraints(removed))
    }

    @Test
    fun swapQueryToAuthorClearsQueryAndExactPhraseButKeepsOtherFilters() {
        val draft = richDraft()
        val swapped = swapQueryToAuthor(draft)
        assertEquals("", swapped.query)
        assertEquals("", swapped.spec.query)
        assertEquals("slow night", swapped.filters.author)
        assertFalse(swapped.filters.exactPhrase)
        assertEquals(draft.filters.tags, swapped.filters.tags)
        assertEquals(draft.filters.excludedTags, swapped.filters.excludedTags)
        assertEquals(draft.filters.liveSort, swapped.filters.liveSort)
        assertEquals(draft.spec.sort, swapped.spec.sort)
        assertEquals(AvailableTimeOption.TenMinutes, swapped.availableTimeOption)
        val blank = SearchDraftState("  ", draft.spec)
        assertEquals(blank, swapQueryToAuthor(blank))
    }

    @Test
    fun exactPhraseAndBroadDraftToggleOnlyPhraseFlag() {
        val broad = SearchDraftState(
            query = "slow night",
            spec = SearchSpec(query = "slow night"),
            availableTimeOption = AvailableTimeOption.TwentyMinutes,
        )
        val exact = exactPhraseDraft(broad)
        assertTrue(exact.filters.exactPhrase)
        assertEquals("slow night", exact.query)
        assertEquals(AvailableTimeOption.TwentyMinutes, exact.availableTimeOption)
        val back = broadDraft(exact)
        assertFalse(back.filters.exactPhrase)
        assertEquals(broad, back)
        assertEquals(back, broadenSearch(exact))
    }

    @Test
    fun clearedQueryTermsDropBlankTermsAndRecoveryDraftsUseThem() {
        assertEquals("slow, office", cleanedQueryTerms(" slow, , office "))
        assertEquals("slow", cleanedQueryTerms("slow, "))
        assertEquals("", cleanedQueryTerms(" , , "))
        assertEquals(
            "slow, office",
            clearedQueryTerms(SearchDraftState(" slow, , office ", SearchSpec())),
        )
        assertTrue(activeSearchConstraints(SearchDraftState(" , , ", SearchSpec())).isEmpty())
        assertFalse(searchDraftHasConstraints(SearchDraftState(" , , ", SearchSpec())))
        val raw = SearchDraftState(
            query = " slow, , office ",
            spec = SearchSpec(query = " slow, , office "),
        )
        val exact = exactPhraseDraft(raw)
        assertTrue(exact.filters.exactPhrase)
        assertEquals("slow, office", exact.query)
        assertEquals("slow, office", exact.spec.query)
        val broad = broadDraft(exact)
        assertFalse(broad.filters.exactPhrase)
        assertEquals("slow, office", broad.query)
        assertEquals("slow, office", broad.spec.query)
        val swapped = swapQueryToAuthor(raw)
        assertEquals("", swapped.query)
        assertEquals("slow, office", swapped.filters.author)
        assertFalse(swapped.filters.exactPhrase)
        val blankRaw = SearchDraftState(" , , ", raw.spec)
        assertEquals(blankRaw, swapQueryToAuthor(blankRaw))
        assertTrue(activeSearchConstraints(SearchDraftState("  ", SearchSpec())).isEmpty())
        assertFalse(searchDraftHasConstraints(SearchDraftState("", SearchSpec())))
        assertTrue(searchDraftHasConstraints(richDraft()))
        assertTrue(
            activeSearchConstraints(richDraft()).map { it.first }.containsAll(
                listOf(
                    SearchConstraintKind.Query,
                    SearchConstraintKind.ExactPhrase,
                    SearchConstraintKind.Author,
                    SearchConstraintKind.IncludedTags,
                    SearchConstraintKind.IncludedCategories,
                    SearchConstraintKind.ExcludedTags,
                    SearchConstraintKind.ExcludedCategories,
                    SearchConstraintKind.Flags,
                    SearchConstraintKind.Sort,
                    SearchConstraintKind.TimeLimit,
                ),
            ),
        )
        assertEquals(
            SearchConstraintKind.TimeLimit to "time limit",
            activeSearchConstraints(richDraft()).last(),
        )
    }
}
