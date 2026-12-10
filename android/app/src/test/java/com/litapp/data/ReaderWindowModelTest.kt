package com.litapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderWindowModelTest {
    private fun blocks(count: Int) = (0 until count).map { ordinal ->
        Block(ordinal.toLong(), 0L, "paragraph-$ordinal")
    }

    private fun manifest(count: Int) = ReaderManifest(
        workId = "work:long",
        revisionId = 7L,
        blockCount = count.toLong(),
        chapters = listOf(Chapter(0L, "Long chapter", 0L, count.toLong())),
    )

    private fun loader(all: List<Block>): (Long, Long, Long) -> List<Block> = { from, limit, _ ->
        all.drop(from.toInt()).take(limit.toInt())
    }

    @Test
    fun loadsOrdinalWindowsAndEvictsLeastRecentlyUsedWithinBound() {
        val all = blocks(10)
        val calls = mutableListOf<Long>()
        val load = loader(all).let { base ->
            { from: Long, limit: Long, byteBudget: Long ->
                calls += from
                base(from, limit, byteBudget)
            }
        }
        val model = ReaderWindowModel(manifest(10), windowSize = 2, maxWindows = 2)

        assertEquals(listOf(0L, 1L), model.windowFor(1, load).map { it.ordinal })
        assertEquals(listOf(2L, 3L), model.windowFor(2, load).map { it.ordinal })
        model.windowFor(0, load) // Refresh window 0 in the LRU order.
        assertEquals(listOf(4L, 5L), model.windowFor(5, load).map { it.ordinal })

        assertEquals(2, model.cachedWindowCount)
        assertEquals(4, model.cachedBlockCount)
        assertEquals(2L, model.blockAt(2, load)?.ordinal) // Window 2 was evicted and reloads.
        assertEquals(listOf(0L, 2L, 4L, 2L), calls)
        assertTrue(model.cachedBlockCount <= 2 * 2)
    }

    @Test
    fun fillsTheWindowAcrossShortByteBoundedBatchesBeforeCaching() {
        val model = ReaderWindowModel(manifest(6), windowSize = 4)
        val all = blocks(6)
        val offsets = mutableListOf<Long>()
        val shortLoad: (Long, Long, Long) -> List<Block> = { from, limit, budget ->
            assertEquals(65_536L, budget)
            offsets += from
            all.drop(from.toInt()).take(minOf(2, limit.toInt()))
        }

        assertEquals(0L, model.blockAt(0, shortLoad)?.ordinal)
        assertEquals(3L, model.blockAt(3, shortLoad)?.ordinal)
        assertEquals(listOf(0L, 2L), offsets)
        assertEquals(4, model.cachedBlockCount)
    }

    @Test
    fun emptyAndOutOfRangeReadsDoNotCallLoader() {
        val empty = ReaderWindowModel(manifest(0), windowSize = 3)
        var called = false
        val noLoad: (Long, Long, Long) -> List<Block> = { _, _, _ -> called = true; emptyList() }
        assertEquals(emptyList<Block>(), empty.windowFor(0, noLoad))
        assertNull(empty.blockAt(0, noLoad))
        assertEquals(emptyList<Block>(), empty.windowFor(-1, noLoad))
        assertEquals(emptyList<Block>(), empty.windowFor(1, noLoad))
        assertTrue(!called)
    }

    @Test
    fun rejectsNonContiguousLoaderResultsInsteadOfBreakingOrdinalIdentity() {
        val model = ReaderWindowModel(manifest(4), windowSize = 2)
        val malformed: (Long, Long, Long) -> List<Block> = { _, _, _ ->
            listOf(Block(9L, 0L, "wrong ordinal"))
        }

        assertThrows(IllegalArgumentException::class.java) {
            model.windowFor(0, malformed)
        }
        assertEquals(0, model.cachedWindowCount)
    }

    @Test
    fun blockLookupAndClearKeepPersistedOrdinals() {
        val model = ReaderWindowModel(manifest(5), windowSize = 2, maxWindows = 1)
        val all = blocks(5)

        assertEquals("paragraph-4", model.blockAt(4, loader(all))?.text)
        assertEquals(1, model.cachedWindowCount)
        model.clear()
        assertEquals(0, model.cachedWindowCount)
        assertEquals(0, model.cachedBlockCount)
    }
}
