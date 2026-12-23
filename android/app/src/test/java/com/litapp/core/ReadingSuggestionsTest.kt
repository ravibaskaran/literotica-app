package com.litapp.core

import com.litapp.data.ReadingStatus
import com.litapp.data.SavedSearch
import com.litapp.data.SearchFilters
import com.litapp.data.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingSuggestionsTest {

    private fun work(
        id: String,
        title: String = "Title $id",
        author: String = "Author",
        category: String = "Romance",
        contentType: String = "story",
    ) = Work(
        id = id,
        coverKey = id,
        title = title,
        author = author,
        category = category,
        contentType = contentType,
        wordCount = 2200,
        blockCount = 10,
        chapterCount = 1,
        revisionId = 1,
    )

    private val history = listOf(work("lit:read", title = "Read", author = "Recent Author", category = "Romance"))

    @Test
    fun emptyHistoryReturnsNoSuggestions() {
        val candidates = listOf(work("lit:a"))
        assertTrue(
            buildLocalSuggestions(
                history = emptyList(),
                candidates = candidates,
                readingStates = emptyMap(),
                filters = SearchFilters(),
                savedSearches = emptyList(),
            ).isEmpty(),
        )
    }

    @Test
    fun suggestsSameAuthorOrCategoryWithExplainableReason() {
        val candidates = listOf(
            work("lit:cat", title = "Category pick", author = "Other", category = "Romance"),
            work("lit:auth", title = "Author pick", author = "Recent Author", category = "Crime"),
        )
        val suggestions = buildLocalSuggestions(
            history = history,
            candidates = candidates,
            readingStates = emptyMap(),
            filters = SearchFilters(),
            savedSearches = emptyList(),
        )
        assertEquals(listOf("lit:auth", "lit:cat"), suggestions.map { it.workId })
        assertEquals("More by Recent Author", suggestions[0].reason)
        assertEquals("Because you read Romance stories", suggestions[1].reason)
    }

    @Test
    fun respectsCategoryExclusionsCompletedHideReadAudioAndHistory() {
        val candidates = listOf(
            work("lit:read", title = "Read", author = "Recent Author", category = "Romance"),
            work("lit:completed", author = "Recent Author", category = "Romance"),
            work("lit:audio", author = "Recent Author", contentType = "audio"),
            work("lit:excluded", author = "Recent Author", category = "Horror"),
            work("lit:inprogress", author = "Recent Author", category = "Crime"),
            work("lit:ok", author = "Recent Author", category = "Crime"),
        )
        val states = mapOf(
            "lit:completed" to ReadingStatus.Completed,
            "lit:inprogress" to ReadingStatus.InProgress,
            "lit:ok" to ReadingStatus.Unread,
        )
        val suggestions = buildLocalSuggestions(
            history = history,
            candidates = candidates,
            readingStates = states,
            filters = SearchFilters(excludedCategories = setOf("horror"), hideRead = true),
            savedSearches = emptyList(),
        )
        assertEquals(listOf("lit:ok"), suggestions.map { it.workId })
    }

    @Test
    fun dedupesLimitsAndTieBreaksStably() {
        val candidates = listOf(
            work("lit:z", title = "Zed", author = "Recent Author"),
            work("lit:a", title = "Alpha", author = "Recent Author"),
            work("lit:a", title = "Alpha duplicate", author = "Recent Author"),
            work("lit:b", title = "Beta", author = "Recent Author"),
            work("lit:c", title = "Gamma", author = "Recent Author"),
        )
        val suggestions = buildLocalSuggestions(
            history = history,
            candidates = candidates,
            readingStates = emptyMap(),
            filters = SearchFilters(),
            savedSearches = emptyList(),
            limit = 3,
        )
        assertEquals(listOf("lit:a", "lit:b", "lit:c"), suggestions.map { it.workId })
        assertEquals(3, suggestions.size)
        assertTrue(suggestions.map { it.workId }.toSet().size == suggestions.size)
    }

    @Test
    fun savedSearchExplanationComesFromPurePayloadMetadata() {
        val payload = "{\"version\":1,\"query\":\"\",\"scope\":\"Stories\",\"sort\":\"Title\"," +
            "\"filters\":{\"categories\":[\"Mystery\"],\"author\":null,\"tags\":[],\"excludedCategories\":[\"Horror\"]}," +
            "\"languageId\":1}"
        val saved = SavedSearch(id = 4, name = "Cozy mystery", payload = payload, createdAt = 1, updatedAt = 1)
        val candidates = listOf(
            work("lit:mystery", author = "Unrelated", category = "Mystery"),
            work("lit:excluded", author = "Unrelated", category = "Horror"),
            work("lit:other", author = "Unrelated", category = "Drama"),
        )
        val suggestions = buildLocalSuggestions(
            history = history,
            candidates = candidates,
            readingStates = emptyMap(),
            filters = SearchFilters(),
            savedSearches = listOf(saved),
        )
        assertEquals(listOf("lit:mystery"), suggestions.map { it.workId })
        assertEquals("In your saved search Cozy mystery", suggestions[0].reason)
    }

    @Test
    fun poetryIsDeferredAndExcludedFromSuggestions() {
        val candidates = listOf(
            work("lit:poetry", author = "Recent Author", contentType = "poetry"),
            work("lit:story", author = "Recent Author", contentType = "story"),
        )
        val suggestions = buildLocalSuggestions(
            history = history,
            candidates = candidates,
            readingStates = emptyMap(),
            filters = SearchFilters(),
            savedSearches = emptyList(),
        )
        assertEquals(listOf("lit:story"), suggestions.map { it.workId })
    }

    @Test
    fun exclusionsAndHideReadRespectInProgressWithoutExcludingUnread() {
        val candidates = listOf(
            work("lit:unread", author = "Recent Author"),
            work("lit:progress", author = "Recent Author"),
        )
        val states = mapOf("lit:progress" to ReadingStatus.InProgress)
        val suggestions = buildLocalSuggestions(
            history = history,
            candidates = candidates,
            readingStates = states,
            filters = SearchFilters(hideRead = true),
            savedSearches = emptyList(),
        )
        assertEquals(listOf("lit:unread"), suggestions.map { it.workId })
    }
}
