package com.litapp.data

import com.litapp.core.ReaderFailure

internal enum class FixtureSearchOutcome {
    Results, Empty, VerificationRequired, Restricted, Unsupported;

    companion object {
        fun classify(resultCount: Int, failure: ReaderFailure? = null): FixtureSearchOutcome =
            when (failure) {
                ReaderFailure.VerificationRequired -> VerificationRequired
                ReaderFailure.Restricted -> Restricted
                null -> if (resultCount == 0) Empty else Results
                else -> Unsupported
            }
    }
}
