package com.litapp.account

import com.litapp.core.MemberSession
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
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
    fun staleReadsAfterInvalidationReturnStaleAndFreshReadIsAbsent() = runBlocking {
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

        // An in-flight read that started before invalidation returns Stale.
        val inFlightFake = FakeVaultBackend()
        val inFlightOwner = MemberVaultOwner(inFlightFake)
        inFlightFake.seed(session(1L))
        val readEntered = CountDownLatch(1)
        val releaseRead = CountDownLatch(1)
        inFlightFake.onRead = {
            readEntered.countDown()
            releaseRead.await()
        }
        val readToken = inFlightOwner.beginAttempt()
        val readJob = async(Dispatchers.IO) { inFlightOwner.read(readToken) }
        await(readEntered)

        val invalidationJob = async(start = CoroutineStart.UNDISPATCHED) { inFlightOwner.invalidate() }
        releaseRead.countDown()

        assertEquals(MemberVaultReadResult.Stale, readJob.await())
        assertEquals(VaultClearOutcome.Cleared, invalidationJob.await())
        assertEquals(
            VaultReadOutcome.Absent,
            inFlightOwner.read(inFlightOwner.beginAttempt()).freshOutcome(),
        )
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

    // AC-07: coordinator generation guards, single verification and routes.

    @Test
    fun coordinatorRejectsLateResultsAndNeverResumesStaleRoutesAfterLogoutOrSwitch() {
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

        val routeCoordinator = MemberSessionCoordinator()
        routeCoordinator.requestRoute(AccountSection.Collections, listId = 5)
        val generation = routeCoordinator.beginSignIn()
        assertTrue(routeCoordinator.acceptSignedIn(session(1L), generation))
        routeCoordinator.resetLocal(MemberSessionStatus.SignedOut)
        assertNull(routeCoordinator.pendingRoute)
        assertNull(routeCoordinator.resumedRoute)
        assertNull(routeCoordinator.applyCheckOutcome(generation, MemberCheckOutcome.Ok))
        assertNull(routeCoordinator.resumedRoute)

        val active = routeCoordinator.beginRestore(session(1L))!!
        routeCoordinator.applyCheckOutcome(active, MemberCheckOutcome.Ok)
        routeCoordinator.requestRoute(AccountSection.Lists, listId = 6)
        assertEquals(6, routeCoordinator.resumedRoute?.listId)
        routeCoordinator.resetLocal(MemberSessionStatus.SignedOut)
        assertNull(routeCoordinator.resumedRoute)
        assertNull(routeCoordinator.pendingRoute)
        assertEquals(MemberSessionStatus.SignedOut, routeCoordinator.status)
        assertFalse(routeCoordinator.canRequestData())

        val switchCoordinator = MemberSessionCoordinator()
        val switchGenerationA = switchCoordinator.beginRestore(session(1L))!!
        switchCoordinator.requestRoute(AccountSection.Collections, listId = 8)
        assertEquals(1L, switchCoordinator.pendingRoute?.expectedUserId)

        val switchGenerationB = switchCoordinator.beginSignIn()
        assertTrue(switchCoordinator.acceptSignedIn(session(2L), switchGenerationB))
        assertEquals(
            MemberSessionStatus.Verified,
            switchCoordinator.applyCheckOutcome(switchGenerationB, MemberCheckOutcome.Ok),
        )
        assertNull(switchCoordinator.resumedRoute)
        assertNull(switchCoordinator.pendingRoute)
        assertFalse(switchCoordinator.isCurrent(switchGenerationA))
    }

    @Test
    fun verificationInFlightCoalescesAndQuarantineClearsOwnedSession() {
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

        val quarantineCoordinator = MemberSessionCoordinator()
        val quarantineGeneration = quarantineCoordinator.beginRestore(session(1L))!!
        assertEquals(
            MemberSessionStatus.Verified,
            quarantineCoordinator.applyCheckOutcome(quarantineGeneration, MemberCheckOutcome.Ok),
        )

        assertTrue(quarantineCoordinator.markRejected(quarantineGeneration))
        assertTrue(quarantineCoordinator.quarantined)
        assertEquals(MemberSessionStatus.Verifying, quarantineCoordinator.status)
        assertFalse(quarantineCoordinator.canRequestData())
        assertFalse(quarantineCoordinator.markRejected(quarantineGeneration + 1))

        assertEquals(
            MemberSessionStatus.Unavailable,
            quarantineCoordinator.applyCheckOutcome(quarantineGeneration, MemberCheckOutcome.Offline),
        )
        assertEquals(session(1L), quarantineCoordinator.current)
        assertTrue(quarantineCoordinator.quarantined)
        assertFalse(quarantineCoordinator.canRequestData())

        assertEquals(
            MemberSessionStatus.ExpiredOrRevoked,
            quarantineCoordinator.applyCheckOutcome(quarantineGeneration, MemberCheckOutcome.Unauthorized),
        )
        assertNull(quarantineCoordinator.current)
        assertFalse(quarantineCoordinator.quarantined)
        assertFalse(quarantineCoordinator.isCurrent(quarantineGeneration))
        assertFalse(quarantineCoordinator.canRequestData())
        assertNull(quarantineCoordinator.sessionForDataRequest(quarantineGeneration))
    }

    // Negative cases.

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
