package com.litapp.ui

import com.litapp.data.Block

/** A stored block is one stable stanza; its explicit newlines are intentional lines. */
data class PoetryStanza(val ordinal: Long, val text: String) {
    fun lineRangeAt(utf16Offset: Int): IntRange {
        val offset = utf16Offset.coerceIn(0, text.length)
        val start = text.lastIndexOf('\n', (offset - 1).coerceAtLeast(0)).let { if (offset == 0) 0 else it + 1 }
        val newline = text.indexOf('\n', offset)
        val endExclusive = if (newline < 0) text.length else newline
        return start until endExclusive
    }
}

/** Keep blocks separate for stanza spacing and preserve every intentional LF for display and anchors. */
fun poetryStanzas(blocks: List<Block>): List<PoetryStanza> = blocks
    .sortedBy(Block::ordinal)
    .map { PoetryStanza(it.ordinal, it.text.replace("\r\n", "\n").replace('\r', '\n')) }
