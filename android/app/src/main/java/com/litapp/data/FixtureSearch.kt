package com.litapp.data

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.Locale

enum class SearchScope { Stories, Poetry, Members }
enum class SearchSort { Title, WordCount }

data class SearchFilters(
    val categories: Set<String> = emptySet(),
    val author: String? = null,
)

data class SearchSpec(
    val query: String = "",
    val scope: SearchScope = SearchScope.Stories,
    val sort: SearchSort = SearchSort.Title,
    val filters: SearchFilters = SearchFilters(),
)

/** A continuation is valid only for the exact query, scope, sort, and filters that created it. */
data class SearchCursor(val spec: SearchSpec, val offset: Int)

data class SearchPage(
    val spec: SearchSpec,
    val works: List<Work>,
    val offset: Int,
    val total: Int,
    val previous: SearchCursor?,
    val next: SearchCursor?,
)

data class SearchListPosition(val index: Int = 0, val offset: Int = 0) {
    fun save(index: Int, offset: Int) = SearchListPosition(index.coerceAtLeast(0), offset.coerceAtLeast(0))
}

object FixtureSearch {
    const val PAGE_SIZE = 3

    fun bundledWorks(corpus: List<Work>, bundledCoverKeys: Set<String>): List<Work> =
        corpus.filter { it.coverKey in bundledCoverKeys }

    fun readableStories(corpus: List<Work>): List<Work> =
        corpus.filter { it.contentType.equals("story", ignoreCase = true) && it.blockCount > 0 }

    fun page(
        corpus: List<Work>,
        spec: SearchSpec,
        cursor: SearchCursor? = null,
        pageSize: Int = PAGE_SIZE,
    ): SearchPage {
        require(pageSize > 0)
        val query = spec.query.trim()
        val matches = corpus.filter { work ->
            val scopeMatches = when (spec.scope) {
                SearchScope.Stories -> work.contentType.equals("story", ignoreCase = true)
                SearchScope.Poetry -> work.contentType.equals("poetry", ignoreCase = true)
                // Member-scope search uses only the explicitly fictional seed author labels.
                SearchScope.Members -> true
            }
            val queryMatches = query.isBlank() || when (spec.scope) {
                SearchScope.Members -> work.author.contains(query, ignoreCase = true)
                else -> listOf(work.title, work.author, work.category).any { it.contains(query, ignoreCase = true) }
            }
            scopeMatches && queryMatches &&
                (spec.filters.categories.isEmpty() || spec.filters.categories.any { work.category.equals(it, ignoreCase = true) }) &&
                (spec.filters.author == null || work.author.equals(spec.filters.author, ignoreCase = true))
        }.let { filtered ->
            when (spec.sort) {
                SearchSort.Title -> filtered.sortedWith(compareBy<Work> { it.title.lowercase(Locale.ROOT) }.thenBy { it.id })
                SearchSort.WordCount -> filtered.sortedWith(compareBy<Work> { it.wordCount }.thenBy { it.title.lowercase(Locale.ROOT) }.thenBy { it.id })
            }
        }

        val requestedOffset = cursor?.takeIf { it.spec == spec }?.offset ?: 0
        val offset = requestedOffset.coerceIn(0, matches.size)
        val end = (offset + pageSize).coerceAtMost(matches.size)
        return SearchPage(
            spec = spec,
            works = matches.subList(offset, end),
            offset = offset,
            total = matches.size,
            previous = if (offset > 0) SearchCursor(spec, (offset - pageSize).coerceAtLeast(0)) else null,
            next = if (end < matches.size) SearchCursor(spec, end) else null,
        )
    }

    /** Applies filter drafts to the committed page state, preserving its query and scope. */
    fun applyFilters(
        corpus: List<Work>,
        current: SearchPage,
        filters: SearchFilters,
        sort: SearchSort,
    ): SearchPage = page(corpus, current.spec.copy(filters = filters, sort = sort))

    fun categories(corpus: List<Work>): List<String> = corpus.map { it.category }.distinct().sorted()
    fun authors(corpus: List<Work>): List<String> = corpus.map { it.author }.distinct().sorted()
}

/** Owns cancellation and publication identity for fixture-backed catalogue requests. */
class FixtureSearchRequests(
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { task ->
        Thread(task, "fixture-search").apply { isDaemon = true }
    },
) : AutoCloseable {
    class Request internal constructor(val generation: Long, val spec: SearchSpec)

    private val lock = Any()
    private var generation = 0L
    private var active: Future<*>? = null

    fun submit(
        spec: SearchSpec,
        search: () -> SearchPage,
        onResult: (SearchPage) -> Unit,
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
