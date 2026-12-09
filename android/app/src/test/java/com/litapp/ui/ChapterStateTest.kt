package com.litapp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterStateTest {

    @Test
    fun no_position_leaves_every_chapter_unread() {
        assertEquals(ChapterState.Unread, chapterState(null, 0, 14))
        assertEquals(ChapterState.Unread, chapterState(null, 14, 15))
    }

    @Test
    fun the_chapter_holding_the_position_is_current() {
        assertEquals(ChapterState.Current, chapterState(3, 0, 14))
        assertEquals(ChapterState.Current, chapterState(14, 14, 15))
        assertEquals(ChapterState.Current, chapterState(13, 0, 14))
    }

    @Test
    fun a_chapter_entirely_behind_the_position_is_finished() {
        assertEquals(ChapterState.Finished, chapterState(14, 0, 14))
        assertEquals(ChapterState.Finished, chapterState(30, 0, 14))
    }

    @Test
    fun a_chapter_that_starts_after_the_position_is_unread() {
        // This is the case the device check caught: chapters two to four were
        // shown as finished while the reader was still in chapter one.
        assertEquals(ChapterState.Unread, chapterState(3, 14, 15))
        assertEquals(ChapterState.Unread, chapterState(3, 29, 14))
    }

    @Test
    fun the_percentage_counts_whole_blocks_and_the_offset_inside_the_current_one() {
        // Block 3 of 14 with no offset inside it: three blocks are behind.
        assertEquals(21, chapterPercent(ChapterState.Current, 3, 0, 100, 0, 14))
        // Half way through block 3.
        assertEquals(25, chapterPercent(ChapterState.Current, 3, 50, 100, 0, 14))
        // The first block, fully read.
        assertEquals(7, chapterPercent(ChapterState.Current, 0, 100, 100, 0, 14))
    }

    @Test
    fun only_the_current_chapter_has_a_percentage() {
        assertEquals(0, chapterPercent(ChapterState.Finished, 20, 0, 100, 0, 14))
        assertEquals(0, chapterPercent(ChapterState.Unread, 3, 0, 100, 14, 15))
        assertEquals(0, chapterPercent(ChapterState.Current, null, 0, 0, 0, 14))
    }

    @Test
    fun an_unknown_block_length_counts_the_current_block_as_read() {
        // With no length to divide by, the block the reader is in counts as
        // finished, so the first of fourteen blocks reads 7 percent.
        assertEquals(7, chapterPercent(ChapterState.Current, 0, 0, 0, 0, 14))
        // The last block, fully read, reaches exactly one hundred.
        assertEquals(100, chapterPercent(ChapterState.Current, 13, 100, 100, 0, 14))
        // An offset past the block length cannot exceed one hundred either.
        assertEquals(100, chapterPercent(ChapterState.Current, 13, 500, 100, 0, 14))
    }
}
