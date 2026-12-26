package com.litapp.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FindScreenTest {
    @Test
    fun failureCopyAppearsOnlyForTheUnchangedFailedQuery() {
        assertTrue(findFailureVisible("quiet", "quiet", searchFailed = true))
        assertFalse(findFailureVisible("quiet", "quiet", searchFailed = false))
        assertFalse(findFailureVisible("quiet sea", "quiet", searchFailed = true))
        assertFalse(findFailureVisible("", "", searchFailed = true))
    }
}
