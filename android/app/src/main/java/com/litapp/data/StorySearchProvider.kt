package com.litapp.data

import com.litapp.core.LiveCategory
import com.litapp.core.LivePagedSubmissions
import com.litapp.core.LiveSubmission
import com.litapp.core.LiveResult
import com.litapp.core.LiveSearchSort
import com.litapp.core.effectiveSearchQuery
import com.litapp.core.toLiveSort

/** Official story-search call matching [com.litapp.core.LiteroticaApiClient.searchStories]. */
typealias OfficialStorySearch = (
    query: String,
    tags: Set<String>,
    categoryIds: List<Int>,
    author: String?,
    sort: LiveSearchSort,
    popular: Boolean,
    winner: Boolean,
    editorsChoice: Boolean,
    page: Int,
    languageId: Int,
) -> LiveResult<LivePagedSubmissions>

/** Immutable committed request. Generation and provider identify the owned request. */
data class StorySearchProviderRequest(
    val spec: SearchSpec,
    val page: Int,
    val pageSize: Int = 25,
    val languageId: Int,
    val generation: Long,
)

data class SearchProviderPage(
    val spec: SearchSpec,
    val works: List<Work>,
    val offset: Int,
    val total: Int,
    val hasPrevious: Boolean,
    val hasNext: Boolean,
    val pageSize: Int,
    val unsupportedMediaCount: Int = 0,
    val liveItems: List<LiveSubmission> = emptyList(),
    val pageNumber: Int = 0,
    val totalPages: Int = 0,
)

sealed interface StorySearchProviderOutcome {
    data class Results(val page: SearchProviderPage) : StorySearchProviderOutcome
    data class Unsupported(val constraint: SearchConstraint) : StorySearchProviderOutcome
    data class Challenge(val verifyUrl: String?, val message: String) : StorySearchProviderOutcome
    data class Failure(val message: String, val retryable: Boolean = true) : StorySearchProviderOutcome
}

interface StorySearchProvider {
    val engine: SearchEngine
    val capabilities: SearchSourceCapabilities
    fun search(request: StorySearchProviderRequest): StorySearchProviderOutcome
}

fun literoticaSearchCapabilities(): SearchSourceCapabilities = SearchSourceCapabilities(
    setOf(SearchConstraint.Words, SearchConstraint.Tags, SearchConstraint.Categories),
)

fun literoticaSearchQuery(spec: SearchSpec): String =
    effectiveSearchQuery(spec.query, spec.filters.exactPhrase)

fun literoticaLiveSort(spec: SearchSpec): LiveSearchSort = when (spec.filters.liveSort) {
    "date desc" -> LiveSearchSort.DateDesc
    "date asc" -> LiveSearchSort.DateAsc
    "vote desc" -> LiveSearchSort.VoteDesc
    "vote asc" -> LiveSearchSort.VoteAsc
    "comments desc" -> LiveSearchSort.CommentsDesc
    "comments asc" -> LiveSearchSort.CommentsAsc
    "relevant" -> LiveSearchSort.Relevant
    else -> spec.sort.toLiveSort()
}

fun literoticaCategoryIds(labels: Set<String>, categories: List<LiveCategory>): List<Int> =
    labels.mapNotNull { label ->
        categories.firstOrNull { it.name.equals(label, ignoreCase = true) }?.id
    }

/**
 * Wraps the official Literotica story search. The category mapper must resolve
 * committed category labels against the current live category list.
 */
class LiteroticaStorySearchProvider(
    private val searchStories: OfficialStorySearch,
    private val mapCategoryIds: (Set<String>) -> List<Int>,
    private val mapQuery: (SearchSpec) -> String = ::literoticaSearchQuery,
    private val mapSort: (SearchSpec) -> LiveSearchSort = ::literoticaLiveSort,
    override val capabilities: SearchSourceCapabilities = literoticaSearchCapabilities(),
) : StorySearchProvider {
    override val engine: SearchEngine = SearchEngine.Literotica

    override fun search(request: StorySearchProviderRequest): StorySearchProviderOutcome {
        val spec = request.spec
        spec.unsupportedConstraint(capabilities)?.let { return StorySearchProviderOutcome.Unsupported(it) }
        val result = searchStories(
            mapQuery(spec),
            spec.filters.tags,
            mapCategoryIds(spec.filters.categories),
            spec.filters.author,
            mapSort(spec),
            spec.filters.popular,
            spec.filters.winner,
            spec.filters.editorsChoice,
            request.page.coerceAtLeast(1),
            request.languageId,
        )
        return when (result) {
            is LiveResult.Ok -> {
                val live = result.value
                val pageSize = live.pageSize.coerceAtLeast(1)
                StorySearchProviderOutcome.Results(
                    SearchProviderPage(
                        spec = spec,
                        works = live.items.map { it.toWork() },
                        offset = (live.page - 1) * pageSize,
                        total = live.total,
                        hasPrevious = live.page > 1,
                        hasNext = live.page < live.totalPages,
                        pageSize = pageSize,
                        unsupportedMediaCount = live.unsupportedMediaCount,
                        liveItems = live.items,
                        pageNumber = live.page,
                        totalPages = live.totalPages,
                    ),
                )
            }
            is LiveResult.ChallengeRequired -> StorySearchProviderOutcome.Challenge(result.verifyUrl, result.message)
            is LiveResult.Offline -> StorySearchProviderOutcome.Failure(result.message, retryable = true)
            is LiveResult.Unauthorized -> StorySearchProviderOutcome.Failure(result.message, retryable = false)
            is LiveResult.RateLimited -> StorySearchProviderOutcome.Failure(result.message, retryable = true)
            is LiveResult.NotFound -> StorySearchProviderOutcome.Failure(result.message, retryable = false)
            is LiveResult.Unavailable -> StorySearchProviderOutcome.Failure(result.message, retryable = true)
        }
    }
}
