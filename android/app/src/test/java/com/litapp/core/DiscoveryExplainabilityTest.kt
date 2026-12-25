package com.litapp.core

import com.litapp.data.ReadingStateRow
import com.litapp.data.SearchFilters
import com.litapp.data.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryExplainabilityTest {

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

    private fun completed(id: String, at: Long = 100) = ReadingStateRow(
        workId = id,
        status = "completed",
        source = "explicit",
        markUpdatedAt = at,
    )

    private fun inProgress(id: String, at: Long = 100) = ReadingStateRow(
        workId = id,
        positionUpdatedAt = at,
        positionOrdinal = 0,
        positionBlockCount = 4,
    )

    private fun series(id: Int, vararg slugs: String): LiveSeriesInfo {
        val items = slugs.mapIndexed { index, slug ->
            LiveSeriesItem(id = index + 1, title = "Part ${index + 1}", slug = slug)
        }
        return LiveSeriesInfo(
            id = id,
            title = "Series $id",
            url = "series-$id",
            order = items.map { it.id },
            items = items,
        )
    }

    @Test
    fun disabledByDefaultReturnsEmptyResult() {
        val works = listOf(work("lit:a"))
        val defaultResult = buildExplainableDiscovery(works = works)
        assertTrue(defaultResult.empty)
        assertTrue(defaultResult.disabled)
        assertFalse(defaultResult.personalized)
        assertFalse(defaultResult.coldStart)

        val prefs = DiscoveryPreferences(enabled = true)
        val enabledResult = buildExplainableDiscovery(works = works, preferences = prefs)
        assertFalse(enabledResult.disabled)
        assertTrue(enabledResult.coldStart)

        val disabledResult = buildExplainableDiscovery(works = works, preferences = prefs.disabled())
        assertTrue(disabledResult.disabled)
        assertTrue(disabledResult.empty)
    }

    @Test
    fun coldStartFallbackWithoutHistoryIsDeterministicAndLocalOnly() {
        val works = listOf(
            work("lit:z", title = "Zed", author = "B"),
            work("lit:a", title = "Alpha", author = "A"),
            work("lit:a", title = "Alpha duplicate", author = "A"),
            work("lit:b", title = "Beta", author = "C"),
            work("lit:audio", title = "Audio", contentType = "audio"),
        )
        val result = buildExplainableDiscovery(
            works = works,
            preferences = DiscoveryPreferences(enabled = true),
            limit = 2,
        )
        assertTrue(result.coldStart)
        assertFalse(result.personalized)
        assertFalse(result.disabled)
        assertEquals(listOf("lit:a", "lit:b"), result.suggestions.map { it.workId })
        assertTrue(result.suggestions.all { it.kind == DiscoveryReasonKind.ColdStart })
        assertTrue(result.suggestions.all { it.reason == "Available on this device" })
    }

    @Test
    fun completionSignalExplainsBecauseYouFinishedWithPriority() {
        val done = work("lit:done", title = "Done One", author = "Done Author")
        val works = listOf(
            done,
            work("lit:by-author", title = "By Author", author = "Done Author"),
            work("lit:by-tag", title = "By Tag", author = "Other One"),
            work("lit:by-series", title = "By Series", author = "Other Two"),
            work("lit:unrelated", title = "Unrelated", author = "Nobody"),
        )
        val result = buildExplainableDiscovery(
            works = works,
            readingStates = mapOf("lit:done" to completed("lit:done", 100)),
            tagsByWorkId = mapOf(
                "lit:done" to listOf("Office"),
                "lit:by-tag" to listOf("office"),
            ),
            series = listOf(series(7, "done", "by-series")),
            preferences = DiscoveryPreferences(enabled = true),
            limit = 5,
        )
        assertFalse(result.coldStart)
        assertTrue(result.personalized)
        assertEquals(
            listOf("lit:by-author", "lit:by-series", "lit:by-tag"),
            result.suggestions.map { it.workId },
        )
        assertTrue(result.suggestions.all { it.kind == DiscoveryReasonKind.FinishedWork })
        assertTrue(result.suggestions.all { it.reason == "Because you finished Done One" })
        assertFalse("lit:done" in result.suggestions.map { it.workId })
        assertFalse("lit:unrelated" in result.suggestions.map { it.workId })
    }

    @Test
    fun inProgressHistoryExplainsSameSeriesAuthorAndTag() {
        val historyWork = work("lit:history", title = "History", author = "Shared Author")
        val works = listOf(
            historyWork,
            work("lit:series-next", title = "Series Next", author = "Other Author"),
            work("lit:same-author", title = "Same Author", author = "shared author"),
            work("lit:same-tag", title = "Same Tag", author = "Different Author"),
        )
        val result = buildExplainableDiscovery(
            works = works,
            history = listOf(historyWork),
            readingStates = mapOf("lit:history" to inProgress("lit:history", 100)),
            tagsByWorkId = mapOf(
                "lit:history" to listOf("office"),
                "lit:same-tag" to listOf("Office"),
            ),
            series = listOf(series(3, "history", "series-next")),
            preferences = DiscoveryPreferences(enabled = true),
            limit = 5,
        )
        assertFalse(result.coldStart)
        assertTrue(result.personalized)
        val byId = result.suggestions.associateBy { it.workId }
        assertEquals("Same series", byId["lit:series-next"]?.reason)
        assertEquals(DiscoveryReasonKind.SameSeries, byId["lit:series-next"]?.kind)
        assertEquals("Same author", byId["lit:same-author"]?.reason)
        assertEquals(DiscoveryReasonKind.SameAuthor, byId["lit:same-author"]?.kind)
        assertEquals("Same tag: Office", byId["lit:same-tag"]?.reason)
        assertEquals(DiscoveryReasonKind.SameTag, byId["lit:same-tag"]?.kind)
        assertFalse("lit:history" in byId)
        assertEquals(
            listOf("lit:series-next", "lit:same-author", "lit:same-tag"),
            result.suggestions.map { it.workId },
        )
    }

    @Test
    fun respectsExclusionsHiddenReadWorksCompletedHistoryAndDeferredMedia() {
        val signal = work("lit:signal", title = "Signal", author = "Shared")
        val works = listOf(
            signal,
            work("lit:valid", author = "Shared"),
            work("lit:excluded-tag", author = "Shared"),
            work("lit:excluded-category", author = "Shared", category = "Horror"),
            work("lit:completed", author = "Shared"),
            work("lit:in-progress", author = "Shared"),
            work("lit:hidden-read", author = "Shared"),
            work("lit:hidden-pref", author = "Shared"),
            work("lit:audio", author = "Shared", contentType = "audio"),
        )
        val result = buildExplainableDiscovery(
            works = works,
            history = listOf(signal),
            readingStates = mapOf(
                "lit:signal" to inProgress("lit:signal", 100),
                "lit:completed" to completed("lit:completed", 100),
                "lit:in-progress" to inProgress("lit:in-progress", 100),
            ),
            filters = SearchFilters(
                excludedCategories = setOf("horror"),
                excludedTags = setOf("slow"),
                hideRead = true,
            ),
            tagsByWorkId = mapOf("lit:excluded-tag" to listOf("Slow")),
            preferences = DiscoveryPreferences(
                enabled = true,
                hiddenWorkIds = setOf("lit:hidden-pref"),
            ),
            hiddenReadWorkIds = setOf("lit:hidden-read"),
            limit = 10,
        )
        assertEquals(listOf("lit:valid"), result.suggestions.map { it.workId })
        assertEquals("Because you finished Title lit:completed", result.suggestions.single().reason)
    }

    @Test
    fun deduplicatesDiversifiesAndBackfillsSingleAuthorResults() {
        val historyWork = work("lit:history", title = "History", author = "Prolific")
        val works = listOf(
            historyWork,
            work("lit:p1", title = "Prolific One", author = "Prolific"),
            work("lit:p2", title = "Prolific Two", author = "Prolific"),
            work("lit:p3", title = "Prolific Three", author = "Prolific"),
            work("lit:other", title = "Zeta Other", author = "Other"),
            work("lit:p1", title = "Prolific One Duplicate", author = "Prolific"),
        )
        val prefs = DiscoveryPreferences(enabled = true)
        val tags = mapOf(
            "lit:history" to listOf("shared"),
            "lit:other" to listOf("Shared"),
        )
        val diverse = buildExplainableDiscovery(
            works = works,
            history = listOf(historyWork),
            readingStates = mapOf("lit:history" to inProgress("lit:history", 100)),
            tagsByWorkId = tags,
            preferences = prefs,
            limit = 2,
        )
        assertEquals(listOf("lit:p1", "lit:other"), diverse.suggestions.map { it.workId })
        assertEquals("Same author", diverse.suggestions[0].reason)
        assertEquals("Same tag: Shared", diverse.suggestions[1].reason)

        val singleAuthor = buildExplainableDiscovery(
            works = works.filter { it.id != "lit:other" },
            history = listOf(historyWork),
            readingStates = mapOf("lit:history" to inProgress("lit:history", 100)),
            preferences = prefs,
            limit = 3,
        )
        assertEquals(3, singleAuthor.suggestions.size)
        assertTrue(singleAuthor.suggestions.all { it.kind == DiscoveryReasonKind.SameAuthor })
        assertEquals(
            setOf("lit:p1", "lit:p2", "lit:p3"),
            singleAuthor.suggestions.map { it.workId }.toSet(),
        )
    }

    @Test
    fun orderingIsDeterministicAcrossCandidateInputOrder() {
        val historyWork = work("lit:h", title = "History", author = "Shared")
        val works = listOf(
            historyWork,
            work("lit:b", title = "Beta", author = "Shared"),
            work("lit:a", title = "Alpha", author = "Shared"),
            work("lit:c", title = "Gamma", author = "Shared"),
        )
        val prefs = DiscoveryPreferences(enabled = true)
        val forward = buildExplainableDiscovery(
            works = works,
            history = listOf(historyWork),
            readingStates = mapOf("lit:h" to inProgress("lit:h", 100)),
            preferences = prefs,
            limit = 5,
            maxPerAuthor = 2,
        )
        val reversed = buildExplainableDiscovery(
            works = works.reversed(),
            history = listOf(historyWork),
            readingStates = mapOf("lit:h" to inProgress("lit:h", 100)),
            preferences = prefs,
            limit = 5,
            maxPerAuthor = 2,
        )
        assertEquals(forward, reversed)
        assertEquals(listOf("lit:a", "lit:b", "lit:c"), forward.suggestions.map { it.workId })
    }

    @Test
    fun resetAndDisableClearLocalBehaviorAsDocumented() {
        val historyWork = work("lit:history", title = "History", author = "Shared")
        val works = listOf(
            historyWork,
            work("lit:match", title = "Match", author = "Shared"),
            work("lit:hidden", title = "Hidden", author = "Shared"),
        )
        val states = mapOf("lit:history" to inProgress("lit:history", 100))
        val prefs = DiscoveryPreferences(enabled = true, hiddenWorkIds = setOf("lit:hidden"))
        val personalized = buildExplainableDiscovery(
            works = works,
            history = listOf(historyWork),
            readingStates = states,
            preferences = prefs,
        )
        assertEquals(listOf("lit:match"), personalized.suggestions.map { it.workId })
        assertEquals("Same author", personalized.suggestions.single().reason)

        val reset = buildExplainableDiscovery(
            works = works,
            history = listOf(historyWork),
            readingStates = states,
            preferences = prefs.reset(),
        )
        assertFalse(reset.coldStart)
        assertEquals(setOf("lit:match", "lit:hidden"), reset.suggestions.map { it.workId }.toSet())
        assertTrue(reset.suggestions.all { it.reason == "Same author" })

        val resetSignals = buildExplainableDiscovery(
            works = works,
            history = listOf(historyWork),
            readingStates = states,
            preferences = prefs,
            resetSignals = true,
        )
        assertTrue(resetSignals.coldStart)
        assertFalse(resetSignals.personalized)
        assertEquals(listOf("lit:match"), resetSignals.suggestions.map { it.workId })
        assertEquals("Available on this device", resetSignals.suggestions.single().reason)

        val disabled = buildExplainableDiscovery(
            works = works,
            history = listOf(historyWork),
            readingStates = states,
            preferences = prefs.disabled(),
        )
        assertTrue(disabled.disabled)
        assertTrue(disabled.empty)
        assertEquals(emptyList<String>(), disabled.suggestions.map { it.workId })
    }

    @Test
    fun explicitUnreadIsNotTreatedAsCompletion() {
        val unreadWork = work("lit:unread", title = "Unread Work", author = "Shared")
        val candidate = work("lit:candidate", title = "Candidate", author = "Shared")
        val result = buildExplainableDiscovery(
            works = listOf(unreadWork, candidate),
            readingStates = mapOf(
                "lit:unread" to ReadingStateRow(
                    workId = "lit:unread",
                    status = "unread",
                    source = "explicit",
                    markUpdatedAt = 200,
                    positionUpdatedAt = 100,
                    positionOrdinal = 0,
                    positionBlockCount = 4,
                ),
            ),
            preferences = DiscoveryPreferences(enabled = true),
        )
        assertTrue(result.coldStart)
        assertEquals(listOf("lit:candidate", "lit:unread"), result.suggestions.map { it.workId })
        assertTrue(result.suggestions.all { it.reason == "Available on this device" })
    }
}
