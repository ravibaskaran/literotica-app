package com.litapp.account

import com.litapp.core.MemberSession
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.ArrayDeque
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Vault/coordinator boundary coverage for Account AC-02, AC-04 and AC-07.
 * Exercises the real MemberVaultOwner and MemberSessionCoordinator state
 * transitions through an in-memory MemberVaultBackend. AppState and Compose
 * wiring are reviewed separately; this module has no AppState/Robolectric
 * runtime test because Repo is a concrete native wrapper.
 */
class AccountRecoveryBoundaryTest {
    private fun session(userId: Long): MemberSession =
        MemberSession("jwt-$userId", userId, "user$userId", 2_000L)

    private fun MemberVaultReadResult.freshOutcome(): VaultReadOutcome? =
        (this as? MemberVaultReadResult.Fresh)?.outcome

    private fun await(latch: CountDownLatch) {
        assertTrue(latch.await(5, TimeUnit.SECONDS))
    }

    // AC-02: credential presence and stale reads after removal or switch.

    @Test
    fun staleReadAfterInvalidationReturnsStaleAndFreshReadIsAbsent() = runBlocking {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        val beforeRemoval = owner.beginAttempt()

        assertEquals(VaultClearOutcome.Cleared, owner.invalidate())

        assertEquals(MemberVaultReadResult.Stale, owner.read(beforeRemoval))
        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
        assertEquals(0, fake.saveCalls)
    }

    @Test
    fun inFlightReadAfterInvalidationReturnsStaleInsteadOfRemovedCredential() {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        val readEntered = CountDownLatch(1)
        val releaseRead = CountDownLatch(1)
        fake.onRead = {
            readEntered.countDown()
            releaseRead.await()
        }
        runBlocking {
            val readToken = owner.beginAttempt()
            val readJob = async(Dispatchers.IO) { owner.read(readToken) }
            await(readEntered)

            val invalidationJob = async(start = CoroutineStart.UNDISPATCHED) { owner.invalidate() }
            releaseRead.countDown()

            assertEquals(MemberVaultReadResult.Stale, readJob.await())
            assertEquals(VaultClearOutcome.Cleared, invalidationJob.await())
            assertEquals(
                VaultReadOutcome.Absent,
                owner.read(owner.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun readingAfterPendingClearReturnsAbsentWhileBackendStillHoldsRecord() = runBlocking {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        fake.clearPlan.add(VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible))

        assertTrue(owner.invalidate() is VaultClearOutcome.Failed)
        assertTrue(owner.hasPendingClear())
        assertTrue(fake.hasRecord())

        val read = owner.read(owner.beginAttempt())
        assertEquals(VaultReadOutcome.Absent, read.freshOutcome())
        assertEquals(0, fake.readCalls)
    }

    @Test
    fun accountSwitchInvalidateThenSaveBReadsBAndOldAReadIsStale() = runBlocking {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        val tokenA = owner.beginAttempt()
        assertEquals(
            VaultReadOutcome.Restored(session(1L)),
            owner.read(tokenA).freshOutcome(),
        )

        assertEquals(VaultClearOutcome.Cleared, owner.invalidate())
        val tokenB = owner.beginAttempt()
        assertEquals(
            MemberVaultSaveResult.Saved(pendingClearResolved = false),
            owner.save(session(2L), tokenB),
        )

        assertEquals(MemberVaultReadResult.Stale, owner.read(tokenA))
        assertEquals(
            VaultReadOutcome.Restored(session(2L)),
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
    }

    @Test
    fun readOutcomesDistinguishAbsentRestoredTransientAndUnrecoverable() = runBlocking {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)

        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )

        fake.seed(session(1L))
        assertEquals(
            VaultReadOutcome.Restored(session(1L)),
            owner.read(owner.beginAttempt()).freshOutcome(),
        )

        fake.readPlan.add(VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible))
        assertEquals(
            VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible),
            owner.read(owner.beginAttempt()).freshOutcome(),
        )

        fake.readPlan.add(VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord))
        assertEquals(
            VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord),
            owner.read(owner.beginAttempt()).freshOutcome(),
        )

        fake.readPlan.add(VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing))
        assertEquals(
            VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing),
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
    }

    // AC-04: local removal ownership and truthful clear outcomes.

    @Test
    fun localInvalidationOnlyClearsVaultAndHasNoRemoteLogoutPath() = runBlocking {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))

        assertEquals(VaultClearOutcome.Cleared, owner.invalidate())

        assertTrue(fake.signedOutMarker)
        assertFalse(fake.hasRecord())
        assertEquals(1, fake.clearCalls)
        assertEquals(0, fake.saveCalls)
        assertEquals(0, fake.readCalls)
        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
        // MemberVaultOwner holds only MemberVaultBackend; no remote client is reachable.
        assertEquals(0, fake.saveCalls)
    }

    @Test
    fun failedPendingClearKeepsPendingThenRetryClearsVault() = runBlocking {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        fake.clearPlan.add(VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible))
        fake.clearPlan.add(VaultClearOutcome.Cleared)

        val failed = owner.invalidate()
        assertTrue(failed is VaultClearOutcome.Failed)
        assertTrue((failed as VaultClearOutcome.Failed).retryRecommended)
        assertTrue(owner.hasPendingClear())
        assertTrue(fake.hasRecord())
        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )

        assertEquals(VaultClearOutcome.Cleared, owner.retryPendingClear())
        assertFalse(owner.hasPendingClear())
        assertTrue(fake.signedOutMarker)
        assertFalse(fake.hasRecord())
        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
        assertEquals(2, fake.clearCalls)
    }

    @Test
    fun retryLandingDurableOutcomeKeepsSignedOutMarkerPendingCleanupAndAbsentRead() = runBlocking {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        fake.clearPlan.add(VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible))
        fake.clearPlan.add(VaultClearOutcome.Durable)
        fake.clearPlan.add(VaultClearOutcome.Cleared)

        assertTrue(owner.invalidate() is VaultClearOutcome.Failed)
        assertTrue(owner.hasPendingClear())

        assertEquals(VaultClearOutcome.Durable, owner.retryPendingClear())
        assertTrue(owner.hasPendingClear())
        assertTrue(fake.signedOutMarker)
        assertTrue(fake.hasRecord())
        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )

        assertEquals(VaultClearOutcome.Cleared, owner.retryPendingClear())
        assertFalse(owner.hasPendingClear())
        assertTrue(fake.signedOutMarker)
        assertFalse(fake.hasRecord())
        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
    }

    @Test
    fun oldSaveAfterLocalRemovalCannotResurrectCredential() = runBlocking {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        val oldToken = owner.beginAttempt()

        assertEquals(VaultClearOutcome.Cleared, owner.invalidate())

        assertEquals(
            MemberVaultSaveResult.Skipped,
            owner.save(session(1L), oldToken),
        )
        assertEquals(
            MemberVaultSaveResult.Skipped,
            owner.save(session(2L), oldToken),
        )
        assertEquals(0, fake.saveCalls)
        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
    }

    // AC-07: coordinator generation guards, single verification and routes.

    @Test
    fun coordinatorRejectsLateResultsAfterLogoutAndAccountSwitch() {
        val coordinator = MemberSessionCoordinator()
        val generationA = coordinator.beginRestore(session(1L))!!
        assertEquals(
            MemberSessionStatus.Verified,
            coordinator.applyCheckOutcome(generationA, MemberCheckOutcome.Ok),
        )

        coordinator.resetLocal(MemberSessionStatus.SignedOut)
        assertFalse(coordinator.isCurrent(generationA))
        assertNull(coordinator.applyCheckOutcome(generationA, MemberCheckOutcome.Ok))
        assertFalse(coordinator.beginVerification(generationA))
        assertFalse(coordinator.markRejected(generationA))
        assertNull(coordinator.sessionForDataRequest(generationA))

        val generationB = coordinator.beginSignIn()
        assertTrue(coordinator.acceptSignedIn(session(2L), generationB))
        assertEquals(
            MemberSessionStatus.Verified,
            coordinator.applyCheckOutcome(generationB, MemberCheckOutcome.Ok),
        )
        assertNull(coordinator.applyCheckOutcome(generationA, MemberCheckOutcome.Unauthorized))
        assertFalse(coordinator.acceptSignedIn(session(1L), generationA))
        assertEquals(2L, coordinator.current?.userId)
        assertTrue(coordinator.canRequestData())
    }

    @Test
    fun pendingRouteIsNotResumedAfterLogout() {
        val coordinator = MemberSessionCoordinator()
        coordinator.requestRoute(AccountSection.Collections, listId = 5)
        val generation = coordinator.beginSignIn()
        assertTrue(coordinator.acceptSignedIn(session(1L), generation))
        coordinator.resetLocal(MemberSessionStatus.SignedOut)
        assertNull(coordinator.pendingRoute)
        assertNull(coordinator.resumedRoute)
        assertNull(coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertNull(coordinator.resumedRoute)

        val active = coordinator.beginRestore(session(1L))!!
        coordinator.applyCheckOutcome(active, MemberCheckOutcome.Ok)
        coordinator.requestRoute(AccountSection.Lists, listId = 6)
        assertEquals(6, coordinator.resumedRoute?.listId)
        coordinator.resetLocal(MemberSessionStatus.SignedOut)
        assertNull(coordinator.resumedRoute)
        assertNull(coordinator.pendingRoute)
        assertEquals(MemberSessionStatus.SignedOut, coordinator.status)
        assertFalse(coordinator.canRequestData())
    }

    @Test
    fun pendingRouteForOldAccountIsNotResumedAfterSwitch() {
        val coordinator = MemberSessionCoordinator()
        val generationA = coordinator.beginRestore(session(1L))!!
        coordinator.requestRoute(AccountSection.Collections, listId = 8)
        assertEquals(1L, coordinator.pendingRoute?.expectedUserId)

        val generationB = coordinator.beginSignIn()
        assertTrue(coordinator.acceptSignedIn(session(2L), generationB))
        assertEquals(
            MemberSessionStatus.Verified,
            coordinator.applyCheckOutcome(generationB, MemberCheckOutcome.Ok),
        )
        assertNull(coordinator.resumedRoute)
        assertNull(coordinator.pendingRoute)
        assertFalse(coordinator.isCurrent(generationA))
    }

    @Test
    fun oneVerificationInFlightCoalescesAndStaleFinishCannotReleaseNewOwner() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginSignIn()
        assertTrue(coordinator.acceptSignedIn(session(1L), generation))

        assertTrue(coordinator.beginVerification(generation))
        assertTrue(coordinator.isVerificationInFlight())
        assertFalse(coordinator.beginVerification(generation))

        coordinator.finishVerification(generation)
        assertFalse(coordinator.isVerificationInFlight())
        assertTrue(coordinator.beginVerification(generation))
        assertFalse(coordinator.beginVerification(generation + 1))

        val next = coordinator.beginSignIn()
        assertFalse(coordinator.isVerificationInFlight())
        assertFalse(coordinator.beginVerification(generation))
        assertTrue(coordinator.beginVerification(next))
        coordinator.finishVerification(generation)
        assertTrue(coordinator.isVerificationInFlight())
    }

    @Test
    fun rejectedAndUnauthorizedOutcomesQuarantineThenClearOwnedSession() {
        val coordinator = MemberSessionCoordinator()
        val generation = coordinator.beginRestore(session(1L))!!
        assertEquals(
            MemberSessionStatus.Verified,
            coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok),
        )

        assertTrue(coordinator.markRejected(generation))
        assertTrue(coordinator.quarantined)
        assertEquals(MemberSessionStatus.Verifying, coordinator.status)
        assertFalse(coordinator.canRequestData())
        assertFalse(coordinator.markRejected(generation + 1))

        assertEquals(
            MemberSessionStatus.Unavailable,
            coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Offline),
        )
        assertEquals(session(1L), coordinator.current)
        assertTrue(coordinator.quarantined)
        assertFalse(coordinator.canRequestData())

        assertEquals(
            MemberSessionStatus.ExpiredOrRevoked,
            coordinator.applyCheckOutcome(generation, MemberCheckOutcome.Unauthorized),
        )
        assertNull(coordinator.current)
        assertFalse(coordinator.quarantined)
        assertFalse(coordinator.isCurrent(generation))
        assertFalse(coordinator.canRequestData())
        assertNull(coordinator.sessionForDataRequest(generation))
    }

    // Negative and cancellation cases.

    @Test
    fun failedSaveAfterPendingClearRollsBackToSignedOut() = runBlocking {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        val oldInvalidation = owner.beginInvalidation()
        val tokenB = owner.beginAttempt()
        fake.clearPlan.add(VaultClearOutcome.Cleared)
        fake.savePlan.add(VaultWriteOutcome.Failed(VaultFailureReason.StorageInaccessible))

        assertEquals(
            MemberVaultSaveResult.Failed(
                reason = VaultFailureReason.StorageInaccessible,
                pendingClearResolved = true,
            ),
            owner.save(session(2L), tokenB),
        )
        assertFalse(owner.hasPendingClear())
        assertTrue(fake.signedOutMarker)
        assertFalse(fake.hasRecord())
        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
        assertNull(owner.completeInvalidation(oldInvalidation))
        assertEquals(1, fake.saveCalls)
    }

    @Test
    fun staleClearAfterAccountBSavedDoesNotEraseB() = runBlocking {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        val oldInvalidation = owner.beginInvalidation()
        val tokenB = owner.beginAttempt()
        fake.clearPlan.add(VaultClearOutcome.Cleared)

        assertEquals(
            MemberVaultSaveResult.Saved(pendingClearResolved = true),
            owner.save(session(2L), tokenB),
        )
        assertNull(owner.completeInvalidation(oldInvalidation))
        assertNull(owner.retryPendingClear())
        assertFalse(owner.hasPendingClear())
        assertEquals(1, fake.clearCalls)
        assertEquals(1, fake.saveCalls)
        assertEquals(
            VaultReadOutcome.Restored(session(2L)),
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
    }

    @Test
    fun cancellationDuringInvalidationStillCompletesDurably() {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        val clearEntered = CountDownLatch(1)
        val releaseClear = CountDownLatch(1)
        fake.onClear = {
            clearEntered.countDown()
            releaseClear.await()
        }
        runBlocking {
            val job = launch(Dispatchers.IO) { owner.invalidate() }
            await(clearEntered)
            job.cancel()
            releaseClear.countDown()
            job.join()

            assertFalse(owner.hasPendingClear())
            assertTrue(fake.signedOutMarker)
            assertFalse(fake.hasRecord())
            assertEquals(
                VaultReadOutcome.Absent,
                owner.read(owner.beginAttempt()).freshOutcome(),
            )
        }
    }

    private class FakeVaultBackend : MemberVaultBackend {
        @Volatile
        var record: MemberSession? = null

        @Volatile
        var signedOutMarker: Boolean = false

        @Volatile
        var onRead: (() -> Unit)? = null

        @Volatile
        var onSave: (() -> Unit)? = null

        @Volatile
        var onClear: (() -> Unit)? = null

        val readPlan = ArrayDeque<VaultReadOutcome>()
        val savePlan = ArrayDeque<VaultWriteOutcome>()
        val clearPlan = ArrayDeque<VaultClearOutcome>()

        private val readCallCount = AtomicInteger(0)
        private val saveCallCount = AtomicInteger(0)
        private val clearCallCount = AtomicInteger(0)

        val readCalls: Int get() = readCallCount.get()
        val saveCalls: Int get() = saveCallCount.get()
        val clearCalls: Int get() = clearCallCount.get()

        fun seed(session: MemberSession) {
            record = session
            signedOutMarker = false
        }

        fun hasRecord(): Boolean = record != null

        override fun hasPendingCleanup(): Boolean = signedOutMarker && record != null

        override fun read(): VaultReadOutcome {
            readCallCount.incrementAndGet()
            onRead?.invoke()
            readPlan.pollFirst()?.let { return it }
            if (signedOutMarker) return VaultReadOutcome.Absent
            val current = record ?: return VaultReadOutcome.Absent
            return VaultReadOutcome.Restored(current)
        }

        override fun save(session: MemberSession): VaultWriteOutcome {
            saveCallCount.incrementAndGet()
            onSave?.invoke()
            val previousRecord = record
            val previousMarker = signedOutMarker
            return when (val outcome = savePlan.pollFirst() ?: VaultWriteOutcome.Saved) {
                VaultWriteOutcome.Saved -> {
                    record = session
                    signedOutMarker = false
                    outcome
                }
                is VaultWriteOutcome.Failed -> {
                    // Mirrors TokenVault's best-effort rollback to the previous record and marker.
                    record = previousRecord
                    signedOutMarker = previousMarker
                    outcome
                }
            }
        }

        override fun clearDurably(): VaultClearOutcome {
            clearCallCount.incrementAndGet()
            onClear?.invoke()
            val outcome = clearPlan.pollFirst() ?: VaultClearOutcome.Cleared
            return when (outcome) {
                VaultClearOutcome.Cleared -> {
                    record = null
                    signedOutMarker = true
                    outcome
                }
                VaultClearOutcome.Durable -> {
                    signedOutMarker = true
                    outcome
                }
                is VaultClearOutcome.Failed -> outcome
            }
        }
    }
}
