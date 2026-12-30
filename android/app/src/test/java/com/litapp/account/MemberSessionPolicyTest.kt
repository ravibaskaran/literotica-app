package com.litapp.account

import com.litapp.core.MemberSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberSessionPolicyTest {
    private val session = MemberSession("token", 42L, "member", 1_000L)

    @Test
    fun validRestoreRequiresTokenAndPositiveUserId() {
        assertTrue(isValidRestoredSession(session))
        assertFalse(isValidRestoredSession(session.copy(jwt = "  ")))
        assertFalse(isValidRestoredSession(session.copy(userId = 0L)))
    }

    @Test
    fun missingExpiryIsNotTreatedAsKnownExpiryOrLocalExpiry() {
        val noExpiry = session.copy(expiresAtEpochSeconds = 0L)
        assertFalse(hasKnownLocalExpiry(noExpiry))
        assertFalse(isLocallyExpired(noExpiry, nowEpochSeconds = 9_999_999L))
        assertFalse(isLocallyExpired(session, nowEpochSeconds = 999L))
        assertTrue(isLocallyExpired(session, nowEpochSeconds = 1_000L))
    }

    @Test
    fun onlyVerifiedStatusAllowsCredentialUse() {
        assertTrue(canUseMemberCredentials(MemberSessionStatus.Verified, quarantined = false))
        assertFalse(canUseMemberCredentials(MemberSessionStatus.Verified, quarantined = true))
        MemberSessionStatus.entries.filterNot { it == MemberSessionStatus.Verified }.forEach { status ->
            assertFalse(canUseMemberCredentials(status, quarantined = false))
        }
    }

    @Test
    fun checkOutcomesClassifyWithoutClearingOnTransientFailure() {
        assertEquals(MemberSessionStatus.Verified, classifyMemberCheck(MemberCheckOutcome.Ok))
        assertEquals(MemberSessionStatus.ExpiredOrRevoked, classifyMemberCheck(MemberCheckOutcome.Unauthorized))
        assertEquals(MemberSessionStatus.Unavailable, classifyMemberCheck(MemberCheckOutcome.Offline))
        assertEquals(MemberSessionStatus.Unavailable, classifyMemberCheck(MemberCheckOutcome.NotFound))
        assertEquals(MemberSessionStatus.Unavailable, classifyMemberCheck(MemberCheckOutcome.Unavailable))
        assertEquals(MemberSessionStatus.RateLimited, classifyMemberCheck(MemberCheckOutcome.RateLimited))
        assertEquals(
            MemberSessionStatus.ChallengeRequired,
            classifyMemberCheck(MemberCheckOutcome.Challenge("https://www.literotica.com/verify")),
        )
        assertTrue(shouldClearSessionAfterRecheck(MemberCheckOutcome.Unauthorized))
        listOf(
            MemberCheckOutcome.Ok,
            MemberCheckOutcome.Offline,
            MemberCheckOutcome.RateLimited,
            MemberCheckOutcome.NotFound,
            MemberCheckOutcome.Unavailable,
            MemberCheckOutcome.Challenge(null),
        ).forEach { assertFalse(shouldClearSessionAfterRecheck(it)) }
    }

    @Test
    fun recheckOutcomeKeepsTransientFailuresRetryableAndLocksOnlyUnconfirmedIdentity() {
        val transient = IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Offline)
        val baseDecision = decideIdentity(transient)
        assertEquals(MemberCheckOutcome.Offline, memberCheckOutcomeForRecheck(baseDecision))
        assertEquals(
            MemberCheckOutcome.Offline,
            memberCheckOutcomeForRecheck(
                decideIdentity(IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.Timeout)),
            ),
        )
        assertEquals(
            MemberCheckOutcome.RateLimited,
            memberCheckOutcomeForRecheck(
                decideIdentity(IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.RateLimited)),
            ),
        )
        assertEquals(
            MemberCheckOutcome.Unavailable,
            memberCheckOutcomeForRecheck(
                decideIdentity(IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.ServiceUnavailable)),
            ),
        )
        assertEquals(
            MemberCheckOutcome.Unavailable,
            memberCheckOutcomeForRecheck(
                decideIdentity(IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.NotFound)),
            ),
        )
        assertEquals(
            MemberCheckOutcome.IdentityUnconfirmed,
            memberCheckOutcomeForRecheck(
                decideIdentity(
                    IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.MalformedReturnedIdentity),
                ),
            ),
        )
        assertEquals(
            MemberCheckOutcome.IdentityUnconfirmed,
            memberCheckOutcomeForRecheck(
                decideIdentity(
                    IdentityConfirmationOutcome.Unconfirmed(IdentityUnconfirmedReason.RestrictedScope),
                ),
            ),
        )
        assertEquals(
            MemberCheckOutcome.Unauthorized,
            memberCheckOutcomeForRecheck(
                decideIdentity(IdentityConfirmationOutcome.Rejected(IdentityRejectedReason.RevokedCredentials)),
            ),
        )
        assertEquals(
            MemberCheckOutcome.Unavailable,
            memberCheckOutcomeForRecheck(
                decideIdentity(
                    IdentityConfirmationOutcome.TransientFailure(IdentityTransientReason.ChallengeRequired),
                ),
            ),
        )
    }

    @Test
    fun staleGenerationResultsAreIgnored() {
        assertFalse(isStaleMemberResult(3L, 3L))
        assertTrue(isStaleMemberResult(2L, 3L))
    }

    @Test
    fun pendingRouteResumesOnlyForSameVerifiedAccountAndCurrentGeneration() {
        val route = PendingMemberRoute(AccountSection.Lists, expectedUserId = 42L)
        assertTrue(shouldResumePendingRoute(route, 7L, 7L, 42L, MemberSessionStatus.Verified))
        assertFalse(shouldResumePendingRoute(route, 6L, 7L, 42L, MemberSessionStatus.Verified))
        assertFalse(shouldResumePendingRoute(route, 7L, 7L, 99L, MemberSessionStatus.Verified))
        assertFalse(shouldResumePendingRoute(route, 7L, 7L, 42L, MemberSessionStatus.Verifying))
        assertFalse(shouldResumePendingRoute(route, 7L, 7L, 42L, MemberSessionStatus.Verified, cancelled = true))
        assertTrue(
            shouldResumePendingRoute(route.copy(expectedUserId = null), 7L, 7L, 99L, MemberSessionStatus.Verified),
        )
        assertFalse(shouldResumePendingRoute(null, 7L, 7L, 42L, MemberSessionStatus.Verified))
    }

    @Test
    fun writeFailureProducesHonestPersistenceWarning() {
        assertNull(persistenceWarningForWrite(failed = false))
        assertNotNull(persistenceWarningForWrite(failed = true))
        assertTrue(persistenceWarningForWrite(failed = true)!!.contains("could not be saved"))
    }

    @Test
    fun recoveryMessagesAndLabelsCoverEveryStatus() {
        MemberSessionStatus.entries.forEach { status ->
            assertTrue(memberStatusLabel(status).isNotBlank())
        }
        assertNull(memberRecoveryMessage(MemberSessionStatus.Verified))
        assertNull(memberRecoveryMessage(MemberSessionStatus.SignedOut))
        listOf(
            MemberSessionStatus.Restoring,
            MemberSessionStatus.Verifying,
            MemberSessionStatus.Unavailable,
            MemberSessionStatus.ChallengeRequired,
            MemberSessionStatus.ExpiredOrRevoked,
            MemberSessionStatus.RateLimited,
        ).forEach { status ->
            assertNotNull(memberRecoveryMessage(status))
        }
    }

    @Test
    fun verificationIsRequiredForExpiredOrUnknownSessionAndVerifiedStatus() {
        assertTrue(needsVerificationBeforeUse(session, MemberSessionStatus.Verifying, nowEpochSeconds = 500L))
        assertFalse(needsVerificationBeforeUse(session, MemberSessionStatus.Verified, nowEpochSeconds = 500L))
        assertTrue(needsVerificationBeforeUse(session, MemberSessionStatus.Verified, nowEpochSeconds = 1_000L))
        assertTrue(needsVerificationBeforeUse(session.copy(expiresAtEpochSeconds = 0L), MemberSessionStatus.Verified, 500L))
        assertTrue(needsVerificationBeforeUse(session.copy(expiresAtEpochSeconds = -1L), MemberSessionStatus.Verified, 500L))
        assertTrue(needsVerificationBeforeUse(session.copy(expiresAtEpochSeconds = 0L), MemberSessionStatus.Verifying, 1L))
        assertFalse(needsVerificationBeforeUse(null, MemberSessionStatus.SignedOut, 1L))
    }
}
