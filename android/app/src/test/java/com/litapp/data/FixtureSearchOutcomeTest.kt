package com.litapp.data

import com.litapp.core.ReaderFailure
import org.junit.Assert.assertEquals
import org.junit.Test

class FixtureSearchOutcomeTest {
    @Test fun emptyRequiresSuccessRatherThanAbsenceOfRows() {
        assertEquals(FixtureSearchOutcome.Empty, FixtureSearchOutcome.classify(0))
        assertEquals(FixtureSearchOutcome.Results, FixtureSearchOutcome.classify(1))
        assertEquals(FixtureSearchOutcome.VerificationRequired, FixtureSearchOutcome.classify(0, ReaderFailure.VerificationRequired))
        assertEquals(FixtureSearchOutcome.Restricted, FixtureSearchOutcome.classify(0, ReaderFailure.Restricted))
        assertEquals(FixtureSearchOutcome.Unsupported, FixtureSearchOutcome.classify(0, ReaderFailure.UnsupportedMarkup))
    }
}
