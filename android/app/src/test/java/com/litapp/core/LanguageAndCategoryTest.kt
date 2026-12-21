package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Test

private data class ExpectedLanguage(
    val id: Int,
    val nativeName: String,
    val englishName: String,
    val code: String,
)

class LanguageAndCategoryTest {

    @Test
    fun litLanguageEntriesMatchVerifiedIdsNamesAndCodes() {
        val expected = listOf(
            ExpectedLanguage(1, "English", "English", "EN"),
            ExpectedLanguage(2, "Español", "Spanish", "ES"),
            ExpectedLanguage(3, "Deutsch", "German", "DE"),
            ExpectedLanguage(4, "Français", "French", "FR"),
            ExpectedLanguage(5, "Nederlands", "Dutch", "NL"),
            ExpectedLanguage(6, "Italiano", "Italian", "IT"),
            ExpectedLanguage(7, "Română", "Romanian", "RO"),
            ExpectedLanguage(8, "Português", "Portuguese", "PT"),
        )
        assertEquals(8, LitLanguage.entries.size)
        assertEquals(expected.map { it.id }, LitLanguage.entries.map { it.id })
        LitLanguage.entries.forEachIndexed { idx, lang ->
            assertEquals(expected[idx].nativeName, lang.nativeName)
            assertEquals(expected[idx].englishName, lang.englishName)
            assertEquals(expected[idx].code, lang.code)
        }
    }

    @Test
    fun litLanguageFromIdFallsBackToEnglishForMissingOrUnknownIds() {
        assertEquals(LitLanguage.English, LitLanguage.fromId(null))
        assertEquals(LitLanguage.English, LitLanguage.fromId(0))
        assertEquals(LitLanguage.English, LitLanguage.fromId(99))
        assertEquals(LitLanguage.English, LitLanguage.fromId(-1))
        for (lang in LitLanguage.entries) {
            assertEquals(lang, LitLanguage.fromId(lang.id))
        }
    }

    @Test
    fun submissionCountParsingHandlesNumbersStringsNullsAndNegatives() {
        assertEquals(1234, parseSubmissionCount(1234))
        assertEquals(456, parseSubmissionCount(" 456 "))
        assertEquals(90, parseSubmissionCount(90.7))
        assertEquals(0, parseSubmissionCount(null))
        assertEquals(0, parseSubmissionCount(-5))
        assertEquals(0, parseSubmissionCount("-7"))
        assertEquals(0, parseSubmissionCount("not-a-number"))
        assertEquals(0, parseSubmissionCount(""))
    }

    @Test
    fun liveCategoryHoldsSubmissionCount() {
        val category = LiveCategory(
            id = 26,
            name = "Mature",
            pageUrl = "/c/mature",
            submissionCount = 90312,
            type = "story",
        )
        assertEquals(26, category.id)
        assertEquals("Mature", category.name)
        assertEquals(90312, category.submissionCount)
    }
}
