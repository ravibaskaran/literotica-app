package com.litapp.data

import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

enum class SearchScope { Stories, Poetry, Members }
enum class SearchSort { Title, WordCount }
enum class SearchEngine { Literotica, LitXdb }

/** Immutable committed request. Its value equality is the identity used to bind continuations. */
data class SearchFilters(
    val categories: Set<String> = emptySet(),
    val author: String? = null,
    val tags: Set<String> = emptySet(),
    val popular: Boolean = false,
    val winner: Boolean = false,
    val editorsChoice: Boolean = false,
    val liveSort: String? = null,
    val excludedTags: Set<String> = emptySet(),
    val excludedCategories: Set<String> = emptySet(),
    val hideRead: Boolean = false,
    val exactPhrase: Boolean = false,
)

/** Trim, drop blank, and sort tag input without case-folding or inventing source semantics. */
fun normalizeSearchTags(input: String): Set<String> = input
    .split(',')
    .map(String::trim)
    .filter(String::isNotEmpty)
    .distinct()
    .sorted()
    .toCollection(LinkedHashSet())

data class SearchSpec(
    val query: String = "",
    val scope: SearchScope = SearchScope.Stories,
    val sort: SearchSort = SearchSort.Title,
    val filters: SearchFilters = SearchFilters(),
    val engine: SearchEngine = SearchEngine.Literotica,
    val litxdb: LitXdbSearchOptions = LitXdbSearchOptions(),
) {
    fun unsupportedConstraint(capabilities: SearchSourceCapabilities): SearchConstraint? = when {
        query.isNotBlank() && SearchConstraint.Words !in capabilities.supportedConstraints -> SearchConstraint.Words
        filters.tags.isNotEmpty() && SearchConstraint.Tags !in capabilities.supportedConstraints -> SearchConstraint.Tags
        filters.categories.isNotEmpty() && SearchConstraint.Categories !in capabilities.supportedConstraints -> SearchConstraint.Categories
        else -> null
    }
}

/** A continuation is valid only for the exact query, scope, sort, and filters that created it. */
data class SearchCursor(val spec: SearchSpec, val offset: Int, val pageSize: Int = 25)

data class SearchPage(
    val spec: SearchSpec,
    val works: List<Work>,
    val offset: Int,
    val total: Int,
    val previous: SearchCursor?,
    val next: SearchCursor?,
)

enum class SearchConstraint { Words, Tags, Categories }

/** Explicit per-source support. An absent capability must not be treated as an empty result. */
data class SearchSourceCapabilities(
    val supportedConstraints: Set<SearchConstraint> = emptySet(),
)

sealed interface SearchOutcome {
    data class Results(val page: SearchPage) : SearchOutcome
    data class Unsupported(val constraint: SearchConstraint) : SearchOutcome
}

data class SearchListPosition(val index: Int = 0, val offset: Int = 0) {
    fun save(index: Int, offset: Int) = SearchListPosition(index.coerceAtLeast(0), offset.coerceAtLeast(0))
}

/** Owns single-flight cancellation and generation checks for story search requests. */
class StorySearchRequests(
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { task ->
        Thread(task, "story-search").apply { isDaemon = true }
    },
) : AutoCloseable {
    class Request internal constructor(val generation: Long, val spec: SearchSpec)

    private val lock = Any()
    private var generation = 0L
    private var active: Future<*>? = null

    fun <T> submit(
        spec: SearchSpec,
        search: () -> T,
        onResult: (T) -> Unit,
        onFailure: (Throwable) -> Unit = {},
    ): Request {
        val request: Request
        synchronized(lock) {
            active?.cancel(true)
            request = Request(++generation, spec)
            active = executor.submit {
                try {
                    val page = search()
                    publishIfCurrent(request) { onResult(page) }
                } catch (cancelled: InterruptedException) {
                    Thread.currentThread().interrupt()
                } catch (cancelled: CancellationException) {
                    // A shared client cancelled by a newer submission or by the user is not a failure.
                } catch (error: Throwable) {
                    publishIfCurrent(request) { onFailure(error) }
                } finally {
                    synchronized(lock) {
                        if (generation == request.generation) active = null
                    }
                }
            }
        }
        return request
    }

    fun cancel(): Long = synchronized(lock) {
        active?.cancel(true)
        active = null
        ++generation
    }

    fun isCurrent(request: Request): Boolean = synchronized(lock) { generation == request.generation }

    private inline fun publishIfCurrent(request: Request, publish: () -> Unit) {
        synchronized(lock) {
            if (generation == request.generation && !Thread.currentThread().isInterrupted) publish()
        }
    }

    override fun close() {
        cancel()
        executor.shutdownNow()
    }
}
