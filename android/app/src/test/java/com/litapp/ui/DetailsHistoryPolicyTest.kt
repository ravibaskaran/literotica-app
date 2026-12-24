package com.litapp.ui

import com.litapp.data.Work
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DetailsHistoryPolicyTest {
    private fun work(id: String) = Work(
        id = id,
        coverKey = id,
        title = "Story $id",
        author = "Author",
        category = "Category",
        contentType = "text",
        wordCount = 100,
        blockCount = 10,
        chapterCount = 1,
        revisionId = 1,
    )

    @Test
    fun tagSearchFromDetailsKeepsTheDeeperDetailsStack() {
        val older = work("older") to Route.Search
        val current = work("current") to Route.Browse
        val stack = mutableListOf(older)
        val snapshot = captureDetailsHistory(Route.Details, current.first, current.second, stack)
        stack.add(work("later") to Route.Details)

        assertEquals(current.first, snapshot?.selected)
        assertEquals(Route.Browse, snapshot?.from)
        assertEquals(listOf(older), snapshot?.stack)
    }

    @Test
    fun tagSearchFromOtherOriginsOrWithoutDetailsHasNoSnapshot() {
        val current = work("current")
        assertNull(captureDetailsHistory(Route.TagsHub, current, Route.Browse, emptyList()))
        assertNull(captureDetailsHistory(Route.Details, null, Route.Browse, emptyList()))
    }
}
