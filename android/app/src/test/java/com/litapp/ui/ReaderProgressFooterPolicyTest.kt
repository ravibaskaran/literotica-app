package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderProgressFooterPolicyTest {

    private fun label(
        complete: Boolean = true,
        wordCount: Long? = null,
        wordsReadSoFar: Long? = null,
        currentPage: Int? = null,
        loadedPages: Int? = null,
        pagesTotal: Int? = null,
        hasReliableWordProgress: Boolean = false,
    ): String = readerProgressLabel(
        complete = complete,
        wordCount = wordCount,
        wordsReadSoFar = wordsReadSoFar,
        currentPage = currentPage,
        loadedPages = loadedPages,
        pagesTotal = pagesTotal,
        hasReliableWordProgress = hasReliableWordProgress,
    )

    @Test
    fun complete_text_with_reliable_words_shows_word_percent_without_eta() {
        val text = label(
            wordCount = 10_000L,
            wordsReadSoFar = 2_500L,
            hasReliableWordProgress = true,
        )
        assertEquals("25% · 2,500 of 10,000 words", text)
        assertFalse(text.contains("min"))
        assertFalse(text.contains("left"))
    }

    @Test
    fun complete_text_at_start_and_final_passage_use_word_counts() {
        assertEquals(
            "0% · 0 of 10,000 words",
            label(wordCount = 10_000L, wordsReadSoFar = 0L, hasReliableWordProgress = true),
        )
        assertEquals(
            "100% · 10,000 of 10,000 words",
            label(wordCount = 10_000L, wordsReadSoFar = 10_000L, hasReliableWordProgress = true),
        )
        assertEquals(
            "100% · 10,000 of 10,000 words",
            label(wordCount = 10_000L, wordsReadSoFar = 10_500L, hasReliableWordProgress = true),
        )
    }

    @Test
    fun uneven_paragraphs_drive_the_percent_not_block_count() {
        val counts = listOf(10L, 1L, 100L, 5L)
        val read = cumulativeWordsRead(counts, currentBlockIndex = 2)
        assertEquals(111L, read)
        assertEquals(
            "95% · 111 of 116 words",
            label(
                wordCount = counts.sum(),
                wordsReadSoFar = read,
                hasReliableWordProgress = true,
            ),
        )
    }

    @Test
    fun partial_text_never_shows_percent_even_with_word_counts() {
        val text = label(
            complete = false,
            wordCount = 10_000L,
            wordsReadSoFar = 2_500L,
            currentPage = 2,
            loadedPages = 2,
            pagesTotal = 5,
            hasReliableWordProgress = true,
        )
        assertEquals("Page 2 of 5 · 2 loaded", text)
        assertFalse(text.contains("%"))
        assertFalse(text.contains("words"))
    }

    @Test
    fun partial_text_without_current_page_shows_loaded_coverage_only() {
        assertEquals(
            "2 of 5 loaded",
            label(complete = false, loadedPages = 2, pagesTotal = 5),
        )
        assertEquals(
            "Page 2 of 5",
            label(complete = false, currentPage = 2, pagesTotal = 5),
        )
    }

    @Test
    fun complete_text_without_reliable_words_falls_back_to_pages() {
        val text = label(
            complete = true,
            wordCount = 10_000L,
            wordsReadSoFar = 2_500L,
            currentPage = 3,
            loadedPages = 10,
            pagesTotal = 10,
            hasReliableWordProgress = false,
        )
        assertEquals("Page 3 of 10", text)
        assertFalse(text.contains("%"))
    }

    @Test
    fun unknown_and_zero_counts_never_fabricate_progress() {
        assertEquals("", label())
        assertEquals("", label(complete = false))
        assertEquals(
            "",
            label(wordCount = 0L, wordsReadSoFar = 0L, hasReliableWordProgress = true),
        )
        assertEquals(
            "Page 1 of 4",
            label(
                wordCount = 0L,
                wordsReadSoFar = 0L,
                currentPage = 1,
                pagesTotal = 4,
                hasReliableWordProgress = true,
            ),
        )
    }

    @Test
    fun out_of_range_pages_clamp_to_the_reported_total() {
        assertEquals(
            "Page 5 of 5 · 5 loaded",
            label(complete = false, currentPage = 9, loadedPages = 99, pagesTotal = 5),
        )
    }

    @Test
    fun cumulative_words_stop_at_the_current_block_and_clamp_bad_input() {
        val counts = listOf(10L, 1L, 100L, 5L)
        assertEquals(0L, cumulativeWordsRead(counts, -1))
        assertEquals(10L, cumulativeWordsRead(counts, 0))
        assertEquals(11L, cumulativeWordsRead(counts, 1))
        assertEquals(116L, cumulativeWordsRead(counts, 99))
        assertEquals(0L, cumulativeWordsRead(emptyList(), 3))
        assertEquals(7L, cumulativeWordsRead(listOf(-4L, 0L, 7L), 2))
    }

    @Test
    fun prefix_sums_answer_current_block_reads_without_rescanning() {
        val prefix = cumulativeWordCounts(listOf(10L, 1L, 100L, 5L))
        assertEquals(listOf(10L, 11L, 111L, 116L), prefix)
        assertEquals(111L, wordsReadThroughBlock(prefix, 2))
        assertEquals(116L, wordsReadThroughBlock(prefix, 99))
        assertEquals(0L, wordsReadThroughBlock(prefix, -1))
        assertEquals(0L, wordsReadThroughBlock(emptyList(), 0))
    }

    @Test
    fun block_word_counting_ignores_blank_tokens() {
        assertEquals(0L, countBlockWords(""))
        assertEquals(0L, countBlockWords("  \n\t "))
        assertEquals(3L, countBlockWords("one  two\nthree"))
        assertTrue(countBlockWords("a b") == 2L)
    }

    @Test
    fun progress_percent_is_floored_and_clamped() {
        assertEquals(0, readerProgressPercent(0L, 100L))
        assertEquals(33, readerProgressPercent(33L, 100L))
        assertEquals(99, readerProgressPercent(99L, 100L))
        assertEquals(100, readerProgressPercent(100L, 100L))
        assertEquals(100, readerProgressPercent(250L, 100L))
        assertEquals(0, readerProgressPercent(10L, 0L))
    }
}
