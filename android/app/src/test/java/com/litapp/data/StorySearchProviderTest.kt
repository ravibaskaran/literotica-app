package com.litapp.data

import com.litapp.core.LivePagedSubmissions
import com.litapp.core.LiveResult
import com.litapp.core.LiveSearchSort
import com.litapp.core.LiveSubmission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StorySearchProviderTest {

    private fun submission(
        id: Int,
        type: String = "story",
        title: String = "Story $id",
        author: String = "Author $id",
        category: String = "Romance",
        words: Int = 1000 + id,
    ) = LiveSubmission(
        id = id,
        title = title,
        slug = "story-$id",
        description = "",
        authorName = author,
        authorId = 100 + id,
        categoryId = 7,
        categoryName = category,
        wordsCount = words,
        rateAll = 0.0,
        isHot = false,
        isNew = false,
        writersPick = false,
        contestWinner = false,
        tags = emptyList(),
        series = null,
        type = type,
    )

    private data class RecordedSearch(
        val query: String,
        val tags: Set<String>,
        val categoryIds: List<Int>,
        val author: String?,
        val sort: LiveSearchSort,
        val popular: Boolean,
        val winner: Boolean,
        val editorsChoice: Boolean,
        val page: Int,
        val languageId: Int,
    )

    private fun providerFor(
        result: LiveResult<LivePagedSubmissions>,
        calls: MutableList<RecordedSearch> = mutableListOf(),
        mapCategoryIds: (Set<String>) -> List<Int> = { emptyList() },
        mapQuery: (SearchSpec) -> String = ::literoticaSearchQuery,
        mapSort: (SearchSpec) -> LiveSearchSort = ::literoticaLiveSort,
        capabilities: SearchSourceCapabilities = literoticaSearchCapabilities(),
    ) = LiteroticaStorySearchProvider(
        searchStories = { query, tags, categoryIds, author, sort, popular, winner, editorsChoice, page, languageId ->
            calls.add(
                RecordedSearch(
                    query = query,
                    tags = tags,
                    categoryIds = categoryIds,
                    author = author,
                    sort = sort,
                    popular = popular,
                    winner = winner,
                    editorsChoice = editorsChoice,
                    page = page,
                    languageId = languageId,
                ),
            )
            result
        },
        mapCategoryIds = mapCategoryIds,
        mapQuery = mapQuery,
        mapSort = mapSort,
        capabilities = capabilities,
    )

    @Test
    fun converts_official_page_works_and_preserves_paging_and_unsupported_count() {
        val supported = (1..23).map { submission(id = it) }
        val audio = (24..25).map { submission(id = it, type = "audio") }
        val allRows = supported + audio
        val live = LivePagedSubmissions(
            items = allRows.filterNot { it.type.equals("audio", ignoreCase = true) },
            page = 2,
            totalPages = 5,
            total = 120,
            unsupportedMediaCount = allRows.size - supported.size,
            pageSize = 25,
        )
        val calls = mutableListOf<RecordedSearch>()
        val provider = providerFor(LiveResult.Ok(live), calls)
        val spec = SearchSpec(query = "slow night")

        val outcome = provider.search(
            StorySearchProviderRequest(
                spec = spec,
                page = 2,
                languageId = 1,
                generation = 9L,
            ),
        )

        assertTrue(outcome is StorySearchProviderOutcome.Results)
        val page = (outcome as StorySearchProviderOutcome.Results).page
        assertEquals(1, calls.size)
        assertEquals(spec, page.spec)
        assertEquals(23, page.works.size)
        assertEquals(supported.map { it.toWork() }, page.works)
        assertEquals(25, page.offset)
        assertEquals(120, page.total)
        assertTrue(page.hasPrevious)
        assertTrue(page.hasNext)
        assertEquals(25, page.pageSize)
        assertEquals(2, page.unsupportedMediaCount)
    }

    @Test
    fun first_and_last_official_pages_set_previous_and_next_flags() {
        val live = LivePagedSubmissions(
            items = listOf(submission(1)),
            page = 1,
            totalPages = 4,
            total = 80,
            pageSize = 25,
        )
        val first = providerFor(LiveResult.Ok(live)).search(
            StorySearchProviderRequest(SearchSpec(query = "x"), 1, 25, 1, 1L),
        ) as StorySearchProviderOutcome.Results
        assertFalse(first.page.hasPrevious)
        assertTrue(first.page.hasNext)
        assertEquals(0, first.page.offset)

        val lastLive = live.copy(page = 4)
        val last = providerFor(LiveResult.Ok(lastLive)).search(
            StorySearchProviderRequest(SearchSpec(query = "x"), 4, 25, 1, 2L),
        ) as StorySearchProviderOutcome.Results
        assertTrue(last.page.hasPrevious)
        assertFalse(last.page.hasNext)
        assertEquals(75, last.page.offset)
    }

    @Test
    fun forwards_exact_official_search_arguments() {
        val calls = mutableListOf<RecordedSearch>()
        val provider = providerFor(
            result = LiveResult.Ok(
                LivePagedSubmissions(
                    items = emptyList(),
                    page = 3,
                    totalPages = 3,
                    total = 51,
                    pageSize = 25,
                ),
            ),
            calls = calls,
            mapCategoryIds = { labels ->
                labels.mapNotNull { label ->
                    when (label) {
                        "Romance" -> 3
                        "Office" -> 5
                        else -> null
                    }
                }
            },
        )
        val spec = SearchSpec(
            query = "  slow office ",
            sort = SearchSort.WordCount,
            filters = SearchFilters(
                tags = setOf("office", "slow"),
                categories = setOf("Romance", "Office"),
                author = "Writer",
                popular = true,
                winner = true,
                editorsChoice = true,
                liveSort = "comments desc",
                exactPhrase = true,
            ),
            engine = SearchEngine.Literotica,
        )

        provider.search(
            StorySearchProviderRequest(
                spec = spec,
                page = 3,
                pageSize = 25,
                languageId = 4,
                generation = 12L,
            ),
        )

        assertEquals(
            listOf(
                RecordedSearch(
                    query = "\"slow office\"",
                    tags = setOf("office", "slow"),
                    categoryIds = listOf(3, 5),
                    author = "Writer",
                    sort = LiveSearchSort.CommentsDesc,
                    popular = true,
                    winner = true,
                    editorsChoice = true,
                    page = 3,
                    languageId = 4,
                ),
            ),
            calls,
        )
    }

    @Test
    fun injectable_query_and_sort_mappers_are_used() {
        val calls = mutableListOf<RecordedSearch>()
        val provider = providerFor(
            result = LiveResult.Ok(
                LivePagedSubmissions(
                    items = emptyList(),
                    page = 1,
                    totalPages = 1,
                    total = 0,
                ),
            ),
            calls = calls,
            mapQuery = { "custom:${it.query}" },
            mapSort = { LiveSearchSort.DateAsc },
        )

        provider.search(
            StorySearchProviderRequest(
                spec = SearchSpec(query = "query"),
                page = 1,
                languageId = 2,
                generation = 3L,
            ),
        )

        assertEquals("custom:query", calls.single().query)
        assertEquals(LiveSearchSort.DateAsc, calls.single().sort)
        assertEquals(2, calls.single().languageId)
    }

    @Test
    fun default_official_search_is_unchanged_when_litxdb_is_not_used() {
        val raw = LivePagedSubmissions(
            items = listOf(submission(1), submission(2)),
            page = 1,
            totalPages = 1,
            total = 2,
            unsupportedMediaCount = 0,
            pageSize = 25,
        )
        val calls = mutableListOf<RecordedSearch>()
        val provider = providerFor(LiveResult.Ok(raw), calls)
        val spec = SearchSpec(query = "quiet story")

        assertEquals(SearchEngine.Literotica, spec.engine)
        val outcome = provider.search(
            StorySearchProviderRequest(
                spec = spec,
                page = 1,
                languageId = 1,
                generation = 1L,
            ),
        ) as StorySearchProviderOutcome.Results

        assertEquals(SearchEngine.Literotica, provider.engine)
        assertEquals("quiet story", calls.single().query)
        assertEquals(LiveSearchSort.Relevant, calls.single().sort)
        assertEquals(1, calls.single().page)
        assertEquals(1, calls.single().languageId)
        assertEquals(raw.items.map { it.toWork() }, outcome.page.works)
        assertEquals(SearchPage(spec, raw.items.map { it.toWork() }, 0, 2, null, null).works, outcome.page.works)
        assertEquals(0, outcome.page.offset)
        assertEquals(2, outcome.page.total)
        assertFalse(outcome.page.hasPrevious)
        assertFalse(outcome.page.hasNext)
        assertEquals(25, outcome.page.pageSize)
        assertEquals(0, outcome.page.unsupportedMediaCount)
    }

    @Test
    fun maps_official_failures_and_challenge_honestly() {
        val challenge = outcomeFor(
            LiveResult.ChallengeRequired("https://www.literotica.com/verify", "Verify in app."),
        )
        assertEquals(
            StorySearchProviderOutcome.Challenge("https://www.literotica.com/verify", "Verify in app."),
            challenge,
        )

        assertEquals(
            StorySearchProviderOutcome.Failure("Offline", retryable = true),
            outcomeFor(LiveResult.Offline("Offline")),
        )
        assertEquals(
            StorySearchProviderOutcome.Failure("Sign in", retryable = false),
            outcomeFor(LiveResult.Unauthorized("Sign in")),
        )
        assertEquals(
            StorySearchProviderOutcome.Failure("Slow down", retryable = true),
            outcomeFor(LiveResult.RateLimited("Slow down")),
        )
        assertEquals(
            StorySearchProviderOutcome.Failure("Not found", retryable = false),
            outcomeFor(LiveResult.NotFound("Not found")),
        )
        assertEquals(
            StorySearchProviderOutcome.Failure("Unavailable", retryable = true),
            outcomeFor(LiveResult.Unavailable("Unavailable")),
        )
    }

    private fun outcomeFor(result: LiveResult<LivePagedSubmissions>): StorySearchProviderOutcome =
        providerFor(result).search(
            StorySearchProviderRequest(SearchSpec(query = "x"), 1, 25, 1, 7L),
        )

    @Test
    fun search_spec_engine_and_cursor_identity_preserve_defaults_and_equality() {
        val default = SearchSpec()
        assertEquals(SearchEngine.Literotica, default.engine)
        assertEquals(SearchSpec(query = "q"), SearchSpec(query = "q", engine = SearchEngine.Literotica))

        val litxdb = default.copy(engine = SearchEngine.LitXdb)
        assertEquals(SearchEngine.LitXdb, litxdb.engine)
        assertNotEquals(default, litxdb)

        val cursor = SearchCursor(spec = default, offset = 25, pageSize = 25)
        assertEquals(SearchCursor(spec = SearchSpec(), offset = 25, pageSize = 25), cursor)
        assertEquals(default, cursor.spec)
        assertNotEquals(cursor, cursor.copy(spec = default.copy(engine = SearchEngine.LitXdb)))
        assertNotEquals(cursor, cursor.copy(offset = 50))
        assertEquals(25, StorySearchProviderRequest(default, 1, languageId = 1, generation = 1L).pageSize)
        assertEquals(SearchEngine.Literotica, providerFor(LiveResult.Unavailable("x")).engine)
    }

    @Test
    fun official_capabilities_and_unsupported_constraints_work() {
        val capabilities = literoticaSearchCapabilities()
        assertEquals(
            setOf(SearchConstraint.Words, SearchConstraint.Tags, SearchConstraint.Categories),
            capabilities.supportedConstraints,
        )
        assertEquals(capabilities, providerFor(LiveResult.Unavailable("x")).capabilities)

        assertNull(SearchSpec(query = "q").unsupportedConstraint(capabilities))
        assertNull(SearchSpec(filters = SearchFilters(tags = setOf("t"))).unsupportedConstraint(capabilities))
        assertNull(SearchSpec(filters = SearchFilters(categories = setOf("c"))).unsupportedConstraint(capabilities))

        val none = SearchSourceCapabilities(emptySet())
        assertEquals(SearchConstraint.Words, SearchSpec(query = "q").unsupportedConstraint(none))
        assertEquals(SearchConstraint.Tags, SearchSpec(filters = SearchFilters(tags = setOf("t"))).unsupportedConstraint(none))
        assertEquals(
            SearchConstraint.Categories,
            SearchSpec(filters = SearchFilters(categories = setOf("c"))).unsupportedConstraint(none),
        )
        val noTags = SearchSourceCapabilities(setOf(SearchConstraint.Words, SearchConstraint.Categories))
        assertEquals(
            SearchConstraint.Tags,
            SearchSpec(query = "q", filters = SearchFilters(tags = setOf("t"))).unsupportedConstraint(noTags),
        )
    }

    @Test
    fun provider_returns_unsupported_without_calling_upstream_when_capability_missing() {
        val calls = mutableListOf<RecordedSearch>()
        val provider = providerFor(
            result = LiveResult.Unavailable("must not be called"),
            calls = calls,
            capabilities = SearchSourceCapabilities(setOf(SearchConstraint.Words)),
        )

        val outcome = provider.search(
            StorySearchProviderRequest(
                spec = SearchSpec(filters = SearchFilters(tags = setOf("office"))),
                page = 1,
                languageId = 1,
                generation = 5L,
            ),
        )

        assertEquals(StorySearchProviderOutcome.Unsupported(SearchConstraint.Tags), outcome)
        assertTrue(calls.isEmpty())
    }
}
