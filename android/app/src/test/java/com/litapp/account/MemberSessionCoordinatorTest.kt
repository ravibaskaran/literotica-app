package com.litapp.account

import com.litapp.core.MemberSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberSessionCoordinatorTest {
    private val session = MemberSession("token", 42L, "member", 2_000L)

    @Test
    fun generationsInvalidateOlderCallbacks() {
        val coordinator = MemberSessionCoordinator()
        val first = coordinator.beginSignIn()
        assertTrue(coordinator.isCurrent(first))
        val second = coordinator.beginSignIn()
        assertFalse(coordinator.isCurrent(first))
        assertTrue(coordinator.isCurrent(second))
    }

    @Test
    fun restoreRejectsUnusableSessionWithoutTakingOwnership() {
        val coordinator = MemberSessionCoordinator()
        val before = coordinator.generation
        assertNull(coordinator.beginRestore(session.copy(jwt = " ")))
        assertEquals(before, coordinator.generation)
        assertNull(coordinator.beginRestore(session.copy(userId = 0L)))
        assertNull(coordinator.current)
    }

    @Test
    fun restoreAndSignInRequireAuthorizedVerificationBeforeData() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        assertEquals(MemberSessionStatus.Verifying, coordinator.status)
        assertFalse(coordinator.canRequestData())
        assertNull(coordinator.sessionForDataRequest(generation))
        assertTrue(coordinator.beginVerification(generation))
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertTrue(coordinator.canRequestData())
        assertEquals(session, coordinator.sessionForDataRequest(generation))
    }

    @Test
    fun acceptVerifiedPromotesOnlyCurrentGenerationAndConsumesPendingRouteOnce() {
        val coordinator = MemberSessionCoordinator()
        coordinator.requestRoute(AccountSection.Lists, listId = 21)
        val staleGeneration = coordinator.beginSignIn()
        val currentGeneration = coordinator.beginSignIn()
        assertFalse(coordinator.acceptVerified(session, staleGeneration))
        assertNull(coordinator.current)
        assertTrue(coordinator.acceptVerified(session, currentGeneration))
        assertEquals(MemberSessionStatus.Verified, coordinator.status)
        assertFalse(coordinator.quarantined)
        assertTrue(coordinator.canRequestData())
        assertEquals(21, coordinator.resumedRoute?.listId)
        assertNull(coordinator.pendingRoute)
        assertFalse(coordinator.acceptVerified(session, staleGeneration))
    }

    @Test
    fun concurrentVerificationIsCoalescedForSameGeneration() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginSignIn()
        assertTrue(coordinator.acceptSignedIn(session, generation))
        assertTrue(coordinator.beginVerification(generation))
        assertFalse(coordinator.beginVerification(generation))
        coordinator.finishVerification(generation)
        assertTrue(coordinator.beginVerification(generation))
    }

    @Test
    fun staleOutcomeCannotChangeNewerAccountState() {
        val coordinator = MemberSessionCoordinator()
        val old = coordinator.beginRestore(session)!!
        val new = coordinator.beginSignIn()
        coordinator.acceptSignedIn(session.copy(userId = 99L, username = "other"), new)
        assertNull(coordinator.applyCheckOutcome(old, MemberCheckOutcome.Ok))
        assertEquals(MemberSessionStatus.Verifying, coordinator.status)
        assertEquals(99L, coordinator.current?.userId)
    }

    @Test
    fun unauthorizedClearsSessionWhileTransientOutcomeQuarantinesAndKeepsSession() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok)
        assertTrue(coordinator.markRejected(generation))
        assertEquals(MemberSessionStatus.Verifying, coordinator.status)
        assertEquals(MemberSessionStatus.Unavailable, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Offline))
        assertEquals(session, coordinator.current)
        assertFalse(coordinator.canRequestData())
        assertEquals(MemberSessionStatus.RateLimited, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.RateLimited))
        assertEquals(MemberSessionStatus.ChallengeRequired, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Challenge("url")))
        assertEquals(session, coordinator.current)
        assertEquals(MemberSessionStatus.ExpiredOrRevoked, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Unauthorized))
        assertNull(coordinator.current)
        assertNull(coordinator.sessionForDataRequest(generation))
    }

    @Test
    fun signOutInvalidatesLocallyAndClearsRoutes() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok)
        coordinator.requestRoute(AccountSection.Lists, listId = 3)
        assertNotNull(coordinator.resumedRoute)
        val ended = coordinator.current
        coordinator.resetLocal(MemberSessionStatus.SignedOut)
        assertNotNull(ended)
        assertNull(coordinator.current)
        assertNull(coordinator.resumedRoute)
        assertNull(coordinator.pendingRoute)
        assertFalse(coordinator.isCurrent(generation))
        assertFalse(coordinator.canRequestData())
    }

    @Test
    fun pendingRouteResumesOnceOnlyAfterVerifiedSameAccount() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        coordinator.requestRoute(AccountSection.Collections, listId = 7)
        assertEquals(7, coordinator.pendingRoute?.listId)
        assertNull(coordinator.resumedRoute)
        coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok)
        assertNull(coordinator.pendingRoute)
        assertEquals(AccountSection.Collections, coordinator.resumedRoute?.section)
        coordinator.clearResumedRoute()
        assertNull(coordinator.resumedRoute)
    }

    @Test
    fun pendingRouteIsDiscardedForDifferentAccountAfterSwitch() {
        val coordinator = MemberSessionCoordinator()
        val first = coordinator.beginRestore(session)!!
        coordinator.requestRoute(AccountSection.Tools)
        coordinator.resetLocal(MemberSessionStatus.SignedOut)
        val second = coordinator.beginSignIn()
        coordinator.acceptSignedIn(session.copy(userId = 77L), second)
        coordinator.applyCheckOutcome(second, MemberCheckOutcome.Ok)
        assertNull(coordinator.resumedRoute)
        assertEquals(AccountSection.Tools, coordinator.pendingRoute?.section ?: AccountSection.Tools)
        assertFalse(coordinator.isCurrent(first))
    }

    @Test
    fun dataFailureQuarantinesWhileKeepingVerifiedRowsVisibleUntilRecheck() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session)!!
        coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok)
        assertTrue(coordinator.canRequestData())
        assertTrue(coordinator.quarantineDataFailure(generation))
        assertEquals(MemberSessionStatus.Verified, coordinator.status)
        assertTrue(coordinator.quarantined)
        assertFalse(coordinator.canRequestData())
        assertNull(coordinator.sessionForDataRequest(generation))
        assertTrue(coordinator.beginVerification(generation))
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertFalse(coordinator.quarantined)
        assertTrue(coordinator.canRequestData())
        assertFalse(coordinator.quarantineDataFailure(generation + 99))
    }

    @Test
    fun listLoadDeduplicationIsGenerationScoped() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginSignIn()
        coordinator.acceptSignedIn(session, generation)
        assertFalse(coordinator.listsAreLoaded(generation))
        coordinator.markListsLoaded(generation)
        assertTrue(coordinator.listsAreLoaded(generation))
        coordinator.invalidateLists()
        assertFalse(coordinator.listsAreLoaded(generation))
        val next = coordinator.beginSignIn()
        assertFalse(coordinator.listsAreLoaded(generation))
        assertFalse(coordinator.listsAreLoaded(next))
    }

    @Test
    fun signedOutRouteRetainedThroughBeginSignInAndConsumedOnceAfterVerification() {
        val coordinator = MemberSessionCoordinator()
        coordinator.requestRoute(AccountSection.Lists, listId = 11)
        assertEquals(11, coordinator.pendingRoute?.listId)
        val generation = coordinator.beginSignIn()
        assertEquals(11, coordinator.pendingRoute?.listId)
        assertTrue(coordinator.acceptSignedIn(session, generation))
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertNull(coordinator.pendingRoute)
        assertEquals(AccountSection.Lists, coordinator.resumedRoute?.section)
        assertEquals(11, coordinator.resumedRoute?.listId)
    }

    @Test
    fun consumedPendingRouteIsNotResumedAgainOnRepeatedVerificationOutcome() {
        val coordinator = MemberSessionCoordinator()
        coordinator.requestRoute(AccountSection.Lists, listId = 12)
        val generation = coordinator.beginSignIn()
        assertTrue(coordinator.acceptSignedIn(session, generation))
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertNotNull(coordinator.resumedRoute)
        assertNull(coordinator.pendingRoute)
        coordinator.clearResumedRoute()
        assertNull(coordinator.resumedRoute)
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertNull(coordinator.resumedRoute)
        assertNull(coordinator.pendingRoute)
    }

    @Test
    fun boundPendingRouteMismatchingVerifiedAccountIsDiscarded() {
        val coordinator = MemberSessionCoordinator()
        val restoreGeneration = coordinator.beginRestore(session)!!
        coordinator.requestRoute(AccountSection.Lists, listId = 8)
        assertEquals(42L, coordinator.pendingRoute?.expectedUserId)
        val signInGeneration = coordinator.beginSignIn()
        assertNotNull(coordinator.pendingRoute)
        assertTrue(
            coordinator.acceptSignedIn(session.copy(userId = 99L, username = "other"), signInGeneration),
        )
        assertEquals(
            MemberSessionStatus.Verified,
            coordinator.applyCheckOutcome(signInGeneration, MemberCheckOutcome.Ok),
        )
        assertNull(coordinator.resumedRoute)
        assertNull(coordinator.pendingRoute)
        assertFalse(coordinator.isCurrent(restoreGeneration))
    }

    @Test
    fun markClearedDiscardsPendingAndResumedRoutes() {
        val coordinator = MemberSessionCoordinator()
        coordinator.requestRoute(AccountSection.Collections, listId = 5)
        assertNotNull(coordinator.pendingRoute)
        coordinator.markCleared(MemberSessionStatus.SignedOut)
        assertNull(coordinator.pendingRoute)
        assertNull(coordinator.resumedRoute)

        val generation = coordinator.beginRestore(session)!!
        coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok)
        coordinator.requestRoute(AccountSection.Collections, listId = 6)
        assertNotNull(coordinator.resumedRoute)
        coordinator.markCleared(MemberSessionStatus.SignedOut)
        assertNull(coordinator.pendingRoute)
        assertNull(coordinator.resumedRoute)
        assertFalse(coordinator.canRequestData())
    }

    @Test
    fun explicitDiscardPendingRouteCancelsSignedOutIntent() {
        val coordinator = MemberSessionCoordinator()
        coordinator.requestRoute(AccountSection.Tools)
        val generation = coordinator.beginSignIn()
        assertNotNull(coordinator.pendingRoute)
        coordinator.discardPendingRoute()
        assertNull(coordinator.pendingRoute)
        assertTrue(coordinator.acceptSignedIn(session, generation))
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertNull(coordinator.resumedRoute)
        assertNull(coordinator.pendingRoute)
    }

    @Test
    fun staleVerificationOutcomeDoesNotConsumePendingRoute() {
        val coordinator = MemberSessionCoordinator()
        coordinator.requestRoute(AccountSection.Collections, listId = 9)
        val first = coordinator.beginSignIn()
        val second = coordinator.beginSignIn()
        assertNull(coordinator.applyCheckOutcome(first, MemberCheckOutcome.Ok))
        assertNull(coordinator.resumedRoute)
        assertEquals(9, coordinator.pendingRoute?.listId)
        assertTrue(coordinator.acceptSignedIn(session, second))
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(second, MemberCheckOutcome.Ok))
        assertEquals(9, coordinator.resumedRoute?.listId)
        assertNull(coordinator.pendingRoute)
    }

    @Test
    fun identityLockedStatusDoesNotResumePendingRouteUntilVerified() {
        val coordinator = MemberSessionCoordinator()
        coordinator.requestRoute(AccountSection.Lists, listId = 3)
        val generation = coordinator.beginSignIn()
        assertTrue(coordinator.acceptSignedIn(session, generation))
        assertEquals(
            MemberSessionStatus.IdentityLocked,
            coordinator.applyCheckOutcome(generation, MemberCheckOutcome.IdentityUnconfirmed),
        )
        assertNull(coordinator.resumedRoute)
        assertEquals(3, coordinator.pendingRoute?.listId)
        assertFalse(coordinator.canRequestData())
        assertNull(coordinator.sessionForDataRequest(generation))
        assertEquals(MemberSessionStatus.Verified, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertEquals(3, coordinator.resumedRoute?.listId)
        assertNull(coordinator.pendingRoute)
    }

    @Test
    fun okOutcomeWithoutAMemberSessionKeepsPendingRouteUnconsumed() {
        val coordinator = MemberSessionCoordinator()
        coordinator.requestRoute(AccountSection.Collections, listId = 4)
        val generation = coordinator.generation
        assertEquals(MemberSessionStatus.SignedOut, coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertNull(coordinator.resumedRoute)
        assertEquals(4, coordinator.pendingRoute?.listId)
        assertFalse(coordinator.canRequestData())
    }
}
