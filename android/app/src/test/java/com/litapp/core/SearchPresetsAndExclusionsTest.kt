package com.litapp.core

import com.litapp.data.SearchFilters
import com.litapp.data.SearchSort
import com.litapp.data.SearchSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchPresetsAndExclusionsTest {

    private fun submission(
        tags: List<String> = emptyList(),
        categoryName: String = "Romance",
    ) = LiveSubmission(
        id = 1,
        title = "Fixture",
        slug = "fixture",
        description = "",
        authorName = "Author",
        authorId = 2,
        categoryId = 3,
        categoryName = categoryName,
        wordsCount = 2200,
        rateAll = 0.0,
        downloadPermission = DownloadPermission.Allowed,
        isHot = false,
        isNew = false,
        writersPick = false,
        contestWinner = false,
        tags = tags,
        series = null,
        type = "story",
    )

    @Test
    fun normalizeSearchTermsTrimsLowercasesDropsBlanksAndDuplicates() {
        assertEquals(
            setOf("office", "slow"),
            normalizeSearchTerms(" slow, Office , slow,,  "),
        )
        assertTrue(normalizeSearchTerms(" , , ").isEmpty())
    }

    @Test
    fun validateSearchExclusionsRejectsContradictionsAndExcessiveLists() {
        assertNull(validateSearchExclusions(SearchFilters()))
        assertEquals(
            "A category cannot be both included and excluded.",
            validateSearchExclusions(
                SearchFilters(categories = setOf("Romance"), excludedCategories = setOf("romance")),
            ),
        )
        assertEquals(
            "A tag cannot be both included and excluded.",
            validateSearchExclusions(
                SearchFilters(tags = setOf("Office"), excludedTags = setOf("office")),
            ),
        )
        val manyTags = (1..21).map { "tag$it" }.toSet()
        assertEquals(
            "Exclude at most 20 tags.",
            validateSearchExclusions(SearchFilters(excludedTags = manyTags)),
        )
        val manyCategories = (1..21).map { "cat$it" }.toSet()
        assertEquals(
            "Exclude at most 20 categories.",
            validateSearchExclusions(SearchFilters(excludedCategories = manyCategories)),
        )
        assertNull(
            validateSearchExclusions(
                SearchFilters(
                    categories = setOf("Romance"),
                    excludedCategories = setOf("Sci-Fi"),
                    tags = setOf("Office"),
                    excludedTags = setOf("Outdoor"),
                ),
            ),
        )
    }

    @Test
    fun effectiveSearchQueryQuotesOnlyExactPhrasesWithoutDoubleQuoting() {
        assertEquals("slow office", effectiveSearchQuery("  slow office  ", false))
        assertEquals("\"slow office\"", effectiveSearchQuery("  slow office  ", true))
        assertEquals("\"slow office\"", effectiveSearchQuery("\"slow office\"", true))
        assertEquals("", effectiveSearchQuery("   ", true))
        assertEquals("slow, office", effectiveSearchQuery(" slow, , office ", false))
        assertEquals("\"slow, office\"", effectiveSearchQuery(" slow, , office ", true))
        assertEquals("slow, office", effectiveSearchQuery("slow, office, ", false))
        assertEquals("", effectiveSearchQuery(" , , ", true))
    }

    @Test
    fun describeSearchRestrictionsUseCleanedQueryTerms() {
        val spec = SearchSpec(query = " slow, , office ", filters = SearchFilters())
        val filters = describeSearchFilters(spec)
        assertTrue(filters.contains("Query: slow, office"))
        assertEquals("Query: slow, office · Language: English", describeSearchSummary(spec, LitLanguage.English.id))
    }

    @Test
    fun isExcludedSubmissionMatchesTagsAndCategoryCaseInsensitively() {
        val sub = submission(tags = listOf("Office", "Slow"), categoryName = "Romance")
        assertTrue(isExcludedSubmission(sub, SearchFilters(excludedTags = setOf("office"))))
        assertTrue(isExcludedSubmission(sub, SearchFilters(excludedCategories = setOf("ROMANCE"))))
        assertFalse(isExcludedSubmission(sub, SearchFilters(excludedTags = setOf("outdoor"))))
        assertFalse(isExcludedSubmission(sub, SearchFilters(excludedCategories = setOf("Sci-Fi"))))
        assertFalse(isExcludedSubmission(sub, SearchFilters()))
    }

    @Test
    fun hasLocalResultFiltersDetectsExclusionsAndHideRead() {
        assertFalse(hasLocalResultFilters(SearchFilters()))
        assertTrue(hasLocalResultFilters(SearchFilters(excludedTags = setOf("slow"))))
        assertTrue(hasLocalResultFilters(SearchFilters(excludedCategories = setOf("Romance"))))
        assertTrue(hasLocalResultFilters(SearchFilters(hideRead = true)))
    }

    @Test
    fun shouldAutoApplyDefaultPresetUsesArmedPendingAndBlankDraft() {
        assertTrue(shouldAutoApplyDefaultPreset(pending = true, pinnedId = 7L, draftQuery = "", explicitQuery = false))
        assertFalse(shouldAutoApplyDefaultPreset(pending = true, pinnedId = 7L, draftQuery = "", explicitQuery = true))
        assertFalse(shouldAutoApplyDefaultPreset(pending = true, pinnedId = 7L, draftQuery = "explicit", explicitQuery = false))
        assertFalse(shouldAutoApplyDefaultPreset(pending = true, pinnedId = null, draftQuery = "", explicitQuery = false))
        assertFalse(shouldAutoApplyDefaultPreset(pending = false, pinnedId = 7L, draftQuery = "", explicitQuery = false))
        // Submitting does not block a later fresh entry once the draft is blank.
        assertTrue(shouldAutoApplyDefaultPreset(pending = true, pinnedId = 7L, draftQuery = "   ", explicitQuery = false))
    }

    @Test
    fun describeSearchRestrictionsListsEveryActiveConstraintAndLanguage() {
        val spec = SearchSpec(
            query = "slow night",
            scope = com.litapp.data.SearchScope.Stories,
            sort = SearchSort.Title,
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
        )
        val items = describeSearchRestrictions(spec, LitLanguage.English.id)
        assertTrue(items.contains("Query: slow night"))
        assertTrue(items.contains("Exact phrase"))
        assertTrue(items.contains("Author: Writer"))
        assertTrue(items.contains("Categories: Romance"))
        assertTrue(items.contains("Tags: office"))
        assertTrue(items.contains("Excluded categories: Sci-Fi"))
        assertTrue(items.contains("Excluded tags: outdoor"))
        assertTrue(items.contains("Hide read"))
        assertTrue(items.contains("Popular"))
        assertTrue(items.contains("Contest winner"))
        assertTrue(items.contains("Editor's choice"))
        assertTrue(items.contains("Sort: Newest"))
        assertTrue(items.contains("Language: English"))
        val summary = describeSearchSummary(SearchSpec(), LitLanguage.English.id)
        assertEquals("No filters", summary)

        val withTimeLimit = describeSearchRestrictions(
            spec,
            LitLanguage.English.id,
            AvailableTimeOption.TenMinutes,
        )
        assertTrue(withTimeLimit.contains("Time limit: Up to 10 min"))
    }

    @Test
    fun describeSearchRestrictionsIncludeActiveTimeLimit() {
        val spec = SearchSpec(query = "slow night")
        assertEquals(
            listOf("Query: slow night", "Time limit: Up to 10 min"),
            describeSearchFilters(spec, AvailableTimeOption.TenMinutes),
        )
        assertEquals(
            listOf("Query: slow night", "Time limit: Up to 10 min", "Language: English"),
            describeSearchRestrictions(spec, LitLanguage.English.id, AvailableTimeOption.TenMinutes),
        )
        assertEquals(
            "Time limit: Long reads · Language: English",
            describeSearchSummary(SearchSpec(), LitLanguage.English.id, AvailableTimeOption.LongReads),
        )
        assertEquals(
            "Query: slow night · Time limit: Up to 20 min · Language: English",
            describeSearchSummary(spec, LitLanguage.English.id, AvailableTimeOption.TwentyMinutes),
        )
        assertEquals(
            "Query: slow night · Language: English",
            describeSearchSummary(spec, LitLanguage.English.id),
        )
    }
}
