package com.litapp.ui

import com.litapp.data.Block
import org.junit.Assert.assertEquals
import org.junit.Test

class PoetryModelTest {
    @Test
    fun keepsEachStanzaAndItsIntentionalLineBreaksInStoredOrder() {
        val blocks = listOf(
            Block(ordinal = 1, chapterIndex = 0, text = "Across the yard\nthe summer lifts."),
            Block(ordinal = 0, chapterIndex = 0, text = "At the gate\none feather caught."),
        )

        val stanzas = poetryStanzas(blocks)

        assertEquals(listOf(0L, 1L), stanzas.map { it.ordinal })
        assertEquals("At the gate\none feather caught.", stanzas[0].text)
        assertEquals(listOf("At the gate", "one feather caught."), stanzas[0].text.split('\n'))
        assertEquals("Across the yard\nthe summer lifts.", stanzas[1].text)
    }

    @Test
    fun anchorOffsetIdentifiesItsIntentionalLineUsingUtf16Indices() {
        val stanza = PoetryStanza(ordinal = 4, text = "The moon\n🌙 above the hill")
        val offset = stanza.text.indexOf("above")

        assertEquals("🌙 above the hill", stanza.text.substring(stanza.lineRangeAt(offset)))
        assertEquals("The moon", stanza.text.substring(stanza.lineRangeAt(1)))
    }

    @Test
    fun onlyNormalizesLineEndingStyleNotPoemWhitespace() {
        val blocks = listOf(Block(ordinal = 0, chapterIndex = 0, text = "A  line\r\nnext\rline"))

        assertEquals("A  line\nnext\nline", poetryStanzas(blocks).single().text)
    }
}
