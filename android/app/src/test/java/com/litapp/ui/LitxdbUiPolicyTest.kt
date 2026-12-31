package com.litapp.ui

import com.litapp.core.LITXDB_MAX_TAG_GROUPS
import com.litapp.core.SearchEnginePreferenceOption
import com.litapp.core.validateLitxdbOptions
import com.litapp.data.LitXdbSearchOptions
import com.litapp.data.LitXdbSort
import com.litapp.data.LitXdbTagGroup
import com.litapp.data.LitXdbTagLogic
import com.litapp.data.SearchEngine
import com.litapp.data.SearchFilters
import com.litapp.data.SearchPresetCodec
import com.litapp.data.SearchSort
import com.litapp.data.SearchSpec
import com.litapp.litxdb.LitXdbTermsStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LitxdbUiPolicyTest {

    @Test
    fun engineLabelsAndPreferenceCopyAreStable() {
        assertEquals("Literotica", searchEngineLabel(SearchEngine.Literotica))
        assertEquals("LitXDB", searchEngineLabel(SearchEngine.LitXdb))
        assertEquals("Literotica", searchEnginePreferenceChoiceLabel(SearchEnginePreferenceOption.OfficialDefault))
        assertEquals("LitXDB", searchEnginePreferenceChoiceLabel(SearchEnginePreferenceOption.LitxdbDefault))
        assertEquals(
            "Remember last used",
            searchEnginePreferenceChoiceLabel(SearchEnginePreferenceOption.RememberLastUsed),
        )
        assertEquals(
            "Default engine: Literotica / LitXDB / Remember last used",
            SEARCH_ENGINE_PRECEDENCE_COPY,
        )
    }

    @Test
    fun effectiveSortLabelMatchesOfficialFallbackAndLiveSortOverrides() {
        assertEquals("Relevance", effectiveSearchSortLabel(SearchFilters(), SearchSort.Title))
        assertEquals("Votes (high)", effectiveSearchSortLabel(SearchFilters(), SearchSort.WordCount))
        assertEquals("Newest", effectiveSearchSortLabel(SearchFilters(liveSort = "date desc"), SearchSort.WordCount))
        assertEquals("Oldest", effectiveSearchSortLabel(SearchFilters(liveSort = "date asc"), SearchSort.Title))
        assertEquals("Comments", effectiveSearchSortLabel(SearchFilters(liveSort = "comments desc"), SearchSort.Title))
        assertEquals("Votes (low)", effectiveSearchSortLabel(SearchFilters(liveSort = "vote asc"), SearchSort.Title))
        assertEquals("relevant", effectiveOfficialLiveSortValue(SearchFilters(), SearchSort.Title))
        assertEquals("vote desc", effectiveOfficialLiveSortValue(SearchFilters(), SearchSort.WordCount))
        assertEquals(
            "date desc",
            effectiveOfficialLiveSortValue(SearchFilters(liveSort = "date desc"), SearchSort.WordCount),
        )
    }

    @Test
    fun effectiveSortLabelUsesLitxdbOptionsOnlyForLitxdb() {
        assertEquals(
            "Rating",
            effectiveSearchSortLabel(
                filters = SearchFilters(liveSort = "date desc"),
                sort = SearchSort.WordCount,
                engine = SearchEngine.LitXdb,
                litxdb = LitXdbSearchOptions(sort = LitXdbSort.Rating),
            ),
        )
        assertEquals(
            "Newest",
            effectiveSearchSortLabel(
                filters = SearchFilters(),
                sort = SearchSort.Title,
                engine = SearchEngine.LitXdb,
                litxdb = LitXdbSearchOptions(sort = LitXdbSort.Newest),
            ),
        )
        assertEquals(
            "Views",
            effectiveSearchSortLabel(
                filters = SearchFilters(),
                sort = SearchSort.Title,
                engine = SearchEngine.LitXdb,
                litxdb = LitXdbSearchOptions(sort = LitXdbSort.Views),
            ),
        )
    }

    @Test
    fun litxdbFilterChipsSummarizeAndRemoveOneCriterionAtATime() {
        assertTrue(litxdbActiveFilterChips(LitXdbSearchOptions()).isEmpty())
        val options = LitXdbSearchOptions(
            minRating = 4,
            minWords = 1_000,
            maxWords = 50_000,
            includeSeries = true,
            sort = LitXdbSort.Newest,
            categories = setOf("Romance", "Office"),
            tagGroups = listOf(
                LitXdbTagGroup(tags = setOf("slow burn", "office"), logic = LitXdbTagLogic.All),
                LitXdbTagGroup(tags = setOf("winter"), logic = LitXdbTagLogic.Any),
            ),
            excludedTags = setOf("audio"),
        )
        val chips = litxdbActiveFilterChips(options)
        assertEquals(
            listOf(
                "Rating: 4+ stars",
                "Min words: 1000",
                "Max words: 50000",
                "Include series/chapter length",
                "Sort: Newest",
                "Category: Office",
                "Category: Romance",
                "Tags (All): office, slow burn",
                "Tags (Any): winter",
                "Excluded tags: audio",
            ),
            chips.map { it.label },
        )
        assertEquals(options.copy(minRating = null), chips[0].updated)
        assertEquals(options.copy(minWords = null), chips[1].updated)
        assertEquals(options.copy(maxWords = null), chips[2].updated)
        assertEquals(options.copy(includeSeries = false), chips[3].updated)
        assertEquals(options.copy(sort = LitXdbSort.Rating), chips[4].updated)
        assertEquals(options.copy(categories = setOf("Romance")), chips[5].updated)
        assertEquals(options.copy(categories = setOf("Office")), chips[6].updated)
        assertEquals(
            options.copy(tagGroups = listOf(options.tagGroups[1])),
            chips[7].updated,
        )
        assertEquals(
            options.copy(tagGroups = listOf(options.tagGroups[0])),
            chips[8].updated,
        )
        assertEquals(options.copy(excludedTags = emptySet()), chips[9].updated)
    }

    @Test
    fun wordBoundInputKeepsUnsetSeparateFromZeroAndFeedsPolicyValidation() {
        assertNull((parseLitxdbWordBoundInput("") as LitxdbWordBoundInput.Parsed).value)
        assertNull((parseLitxdbWordBoundInput("   ") as LitxdbWordBoundInput.Parsed).value)
        assertEquals(1_000, (parseLitxdbWordBoundInput("1000") as LitxdbWordBoundInput.Parsed).value)
        assertEquals(0, (parseLitxdbWordBoundInput("0") as LitxdbWordBoundInput.Parsed).value)
        assertEquals(-5, (parseLitxdbWordBoundInput("-5") as LitxdbWordBoundInput.Parsed).value)
        assertEquals(LitxdbWordBoundInput.Invalid, parseLitxdbWordBoundInput("abc"))
        assertEquals(LitxdbWordBoundInput.Invalid, parseLitxdbWordBoundInput("12.5"))

        val zero = (parseLitxdbWordBoundInput("0") as LitxdbWordBoundInput.Parsed).value
        val negative = (parseLitxdbWordBoundInput("-5") as LitxdbWordBoundInput.Parsed).value
        assertEquals(
            "Minimum words must be between 1 and 10000000.",
            validateLitxdbOptions(LitXdbSearchOptions(minWords = zero)),
        )
        assertEquals(
            "Maximum words must be between 1 and 10000000.",
            validateLitxdbOptions(LitXdbSearchOptions(maxWords = negative)),
        )
        assertEquals(
            "Minimum words cannot be greater than maximum words.",
            validateLitxdbOptions(LitXdbSearchOptions(minWords = 500, maxWords = 100)),
        )
    }

    @Test
    fun tagHelpersRejectDuplicatesContradictionsAndExcessGroups() {
        val base = LitXdbSearchOptions(
            tagGroups = listOf(LitXdbTagGroup(tags = setOf("office"), logic = LitXdbTagLogic.Any)),
        )
        val added = litxdbAddTagToGroup(base, 0, " slow burn ")
        assertTrue(added.changed)
        assertEquals(setOf("office", "slow burn"), added.options.tagGroups[0].tags)

        val duplicate = litxdbAddTagToGroup(base, 0, "Office")
        assertFalse(duplicate.changed)
        assertEquals("That tag is already in this group.", duplicate.message)

        val twoGroups = base.copy(tagGroups = base.tagGroups + LitXdbTagGroup(tags = setOf("winter")))
        val duplicateAcrossGroups = litxdbAddTagToGroup(twoGroups, 0, "WINTER")
        assertFalse(duplicateAcrossGroups.changed)
        assertEquals("A tag can appear in only one group.", duplicateAcrossGroups.message)

        val conflictWithExcluded = litxdbAddTagToGroup(base.copy(excludedTags = setOf("winter")), 0, "Winter")
        assertFalse(conflictWithExcluded.changed)
        assertEquals("A tag cannot be both included and excluded.", conflictWithExcluded.message)

        val excluded = litxdbAddExcludedTag(base, "winter")
        assertTrue(excluded.changed)
        assertEquals(setOf("winter"), excluded.options.excludedTags)
        val excludedConflict = litxdbAddExcludedTag(base, "OFFICE")
        assertFalse(excludedConflict.changed)
        assertEquals("A tag cannot be both included and excluded.", excludedConflict.message)

        val toggledOff = litxdbToggleTagInGroup(base, 0, "OFFICE")
        assertTrue(toggledOff.changed)
        assertTrue(toggledOff.options.tagGroups[0].tags.isEmpty())
        val excludedOff = litxdbToggleExcludedTag(base.copy(excludedTags = setOf("winter")), "WINTER")
        assertTrue(excludedOff.changed)
        assertTrue(excludedOff.options.excludedTags.isEmpty())

        val maxGroups = (1..LITXDB_MAX_TAG_GROUPS).map { index ->
            LitXdbTagGroup(tags = setOf("tag$index"))
        }
        val tooMany = litxdbAddTagGroup(LitXdbSearchOptions(tagGroups = maxGroups))
        assertFalse(tooMany.changed)
        assertEquals("Use at most $LITXDB_MAX_TAG_GROUPS tag groups.", tooMany.message)
        assertEquals(1, litxdbRemoveTagGroup(twoGroups, 0).tagGroups.size)
        assertEquals("winter", litxdbRemoveTagGroup(twoGroups, 0).tagGroups.single().tags.single())
    }

    @Test
    fun categoryHelpersTrimAndToggleWithoutCaseDuplicates() {
        val added = litxdbAddCategory(LitXdbSearchOptions(), " Romance ")
        assertTrue(added.changed)
        assertEquals(setOf("Romance"), added.options.categories)
        val duplicate = litxdbAddCategory(added.options, "romance")
        assertFalse(duplicate.changed)
        assertEquals("That category is already selected.", duplicate.message)
        val toggledOff = litxdbToggleCategory(added.options, "ROMANCE")
        assertTrue(toggledOff.changed)
        assertTrue(toggledOff.options.categories.isEmpty())
        val toggledOn = litxdbToggleCategory(LitXdbSearchOptions(), "Office")
        assertTrue(toggledOn.changed)
        assertEquals(setOf("Office"), toggledOn.options.categories)
    }

    @Test
    fun termsStatusLabelsAndSavedPresetEngineLabels() {
        assertEquals("Confirmed on this device", litxdbTermsStatusLabel(LitXdbTermsStatus.CONFIRMED))
        assertEquals("Not confirmed", litxdbTermsStatusLabel(LitXdbTermsStatus.MISSING))
        assertEquals("Updated notice needs confirmation", litxdbTermsStatusLabel(LitXdbTermsStatus.NEEDS_RECONFIRMATION))

        val litxdbSpec = SearchSpec(
            query = "quiet story",
            engine = SearchEngine.LitXdb,
            litxdb = LitXdbSearchOptions(minRating = 4, sort = LitXdbSort.Newest),
        )
        val payload = SearchPresetCodec.encode("quiet story", litxdbSpec, languageId = 1)
        val decodedLitxdb = requireNotNull(SearchPresetCodec.decode(payload))
        assertEquals(SearchEngine.LitXdb, decodedLitxdb.spec.engine)
        assertEquals("LitXDB", searchEngineLabel(decodedLitxdb.spec.engine))

        val legacy = requireNotNull(
            SearchPresetCodec.decode(
                """{"version":1,"query":"x","scope":"Stories","sort":"Title","filters":{},"languageId":1}""",
            ),
        )
        assertEquals(SearchEngine.Literotica, legacy.spec.engine)
        assertEquals("Literotica", searchEngineLabel(legacy.spec.engine))
    }
}
