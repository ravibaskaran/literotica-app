package com.litapp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthorsHubTest {

    @Test
    fun authorSearchRejectsBlankQuery() {
        assertFalse(LiteroticaApiClient.isAuthorSearchQueryValid(""))
        assertFalse(LiteroticaApiClient.isAuthorSearchQueryValid("   "))
        assertTrue(LiteroticaApiClient.isAuthorSearchQueryValid("curious1723"))
    }

    @Test
    fun supportedAuthorTopPeriodsOmitsUnstableAllPeriod() {
        assertEquals(
            listOf(LivePeriod.Today, LivePeriod.Week, LivePeriod.Month, LivePeriod.Year),
            LiteroticaApiClient.supportedAuthorTopPeriods,
        )
    }

    @Test
    fun computePagedTotalPagesHandlesFiftyPerPageAuthors() {
        assertEquals(1, LiteroticaApiClient.computePagedTotalPages(0, LiteroticaApiClient.AUTHORS_PAGE_SIZE))
        assertEquals(4, LiteroticaApiClient.computePagedTotalPages(172, LiteroticaApiClient.AUTHORS_PAGE_SIZE))
        assertEquals(10, LiteroticaApiClient.computePagedTotalPages(500, LiteroticaApiClient.AUTHORS_PAGE_SIZE))
    }
}
