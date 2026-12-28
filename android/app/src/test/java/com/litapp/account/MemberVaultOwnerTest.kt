package com.litapp.account

import com.litapp.core.MemberSession
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.ArrayDeque
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class MemberVaultOwnerTest {
    private fun session(userId: Long): MemberSession =
        MemberSession("jwt-$userId", userId, "user$userId", 2_000L)

    private fun MemberVaultReadResult.freshOutcome(): VaultReadOutcome? =
        (this as? MemberVaultReadResult.Fresh)?.outcome

    private fun await(latch: CountDownLatch) {
        assertTrue(latch.await(5, TimeUnit.SECONDS))
    }

    @Test
    fun twoLifecycleOwnersShareOneOrderingBoundary() {
        runBlocking {
            val fake = FakeVaultBackend()
            val owner = MemberVaultOwner(fake)
            val first = MemberSessionCoordinator()
            val second = MemberSessionCoordinator()

            first.beginSignIn()
            val firstToken = owner.beginAttempt()
            assertEquals(MemberVaultSaveResult.Saved(false), owner.save(session(1L), firstToken))

            // Recreation: second owner restores the same durable session.
            second.beginSignIn()
            val secondToken = owner.beginAttempt()
            assertEquals(
                VaultReadOutcome.Restored(session(1L)),
                owner.read(secondToken).freshOutcome(),
            )

            // First owner's delayed save is fenced by the shared owner.
            assertEquals(MemberVaultSaveResult.Skipped, owner.save(session(2L), firstToken))
            assertEquals(1, fake.saveCalls)

            // Logout from the second owner clears the one shared vault.
            assertEquals(VaultClearOutcome.Cleared, owner.invalidate())
            assertEquals(
                VaultReadOutcome.Absent,
                owner.read(owner.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun rotationRecreationRestoresSavedSessionAndOldTokenIsStale() {
        runBlocking {
            val fake = FakeVaultBackend()
            val owner = MemberVaultOwner(fake)
            val beforeRotation = owner.beginAttempt()
            assertEquals(MemberVaultSaveResult.Saved(false), owner.save(session(7L), beforeRotation))

            val afterRotation = owner.beginAttempt()
            assertEquals(
                VaultReadOutcome.Restored(session(7L)),
                owner.read(afterRotation).freshOutcome(),
            )
            assertEquals(MemberVaultReadResult.Stale, owner.read(beforeRotation))

            assertEquals(
                MemberVaultSaveResult.Skipped,
                owner.save(session(8L), beforeRotation),
            )
            assertEquals(1, fake.saveCalls)
            assertEquals(
                VaultReadOutcome.Restored(session(7L)),
                owner.read(owner.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun inFlightSaveVersusLogoutEndsSignedOut() {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        val saveEntered = CountDownLatch(1)
        val releaseSave = CountDownLatch(1)
        fake.onSave = {
            saveEntered.countDown()
            releaseSave.await()
        }
        runBlocking {
            val token = owner.beginAttempt()
            val saveJob = async(Dispatchers.IO) { owner.save(session(2L), token) }
            await(saveEntered)

            val logoutJob = async(start = CoroutineStart.UNDISPATCHED) { owner.invalidate() }
            releaseSave.countDown()

            assertEquals(MemberVaultSaveResult.Skipped, saveJob.await())
            assertEquals(VaultClearOutcome.Cleared, logoutJob.await())
            assertFalse(owner.hasPendingClear())
            assertEquals(
                VaultReadOutcome.Absent,
                owner.read(owner.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun saveDoesNotClearNewerPendingInvalidationRegisteredDuringSave() {
        val fake = FakeVaultBackend()
        val owner = MemberVaultOwner(fake)
        fake.seed(session(1L))
        val clearEntered = CountDownLatch(1)
        val releaseClear = CountDownLatch(1)
        fake.onClear = {
            clearEntered.countDown()
            releaseClear.await()
        }
        fake.clearPlan.add(VaultClearOutcome.Cleared)
        fake.clearPlan.add(VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible))

        runBlocking {
            owner.beginInvalidation()
            val tokenB = owner.beginAttempt()
            val saveJob = async(Dispatchers.IO) { owner.save(session(2L), tokenB) }
            await(clearEntered)

            val newLogoutJob = async(start = CoroutineStart.UNDISPATCHED) { owner.invalidate() }
            releaseClear.countDown()

            assertEquals(MemberVaultSaveResult.Skipped, saveJob.await())
            assertTrue(newLogoutJob.await() is VaultClearOutcome.Failed)
            assertTrue(owner.hasPendingClear())
            assertEquals(0, fake.saveCalls)
        }
    }

    @Test
    fun oldClearAfterAccountBSignsInDoesNotEraseB() {
        runBlocking {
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
    }

    @Test
    fun failedClearRecordsPendingAndRetryDurableKeepsPendingUntilCleared() {
        runBlocking {
            val fake = FakeVaultBackend()
            val owner = MemberVaultOwner(fake)
            fake.seed(session(1L))
            fake.clearPlan.add(VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible))
            fake.clearPlan.add(VaultClearOutcome.Durable)
            fake.clearPlan.add(VaultClearOutcome.Cleared)

            val failed = owner.invalidate()
            assertTrue(failed is VaultClearOutcome.Failed)
            assertTrue((failed as VaultClearOutcome.Failed).retryRecommended)
            assertTrue(owner.hasPendingClear())
            assertTrue(fake.hasRecord())
            // A pending logout prevents a recreated owner restoring the old record.
            assertEquals(
                VaultReadOutcome.Absent,
                owner.read(owner.beginAttempt()).freshOutcome(),
            )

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
            assertEquals(3, fake.clearCalls)
            assertTrue(fake.signedOutMarker)
            assertFalse(fake.hasRecord())
            assertEquals(
                VaultReadOutcome.Absent,
                owner.read(owner.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun failedRetryKeepsPendingClearAndAbsentRead() {
        runBlocking {
            val fake = FakeVaultBackend()
            val owner = MemberVaultOwner(fake)
            fake.seed(session(1L))
            fake.clearPlan.add(VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible))
            fake.clearPlan.add(VaultClearOutcome.Failed(VaultFailureReason.KeyStoreUnavailable))
            fake.clearPlan.add(VaultClearOutcome.Cleared)

            assertTrue(owner.invalidate() is VaultClearOutcome.Failed)
            val secondFailure = owner.retryPendingClear()
            assertEquals(VaultFailureReason.KeyStoreUnavailable, (secondFailure as VaultClearOutcome.Failed).reason)
            assertTrue(owner.hasPendingClear())
            assertTrue(fake.hasRecord())
            assertEquals(
                VaultReadOutcome.Absent,
                owner.read(owner.beginAttempt()).freshOutcome(),
            )

            assertEquals(VaultClearOutcome.Cleared, owner.retryPendingClear())
            assertFalse(owner.hasPendingClear())
            assertEquals(3, fake.clearCalls)
            assertFalse(fake.hasRecord())
        }
    }

    @Test
    fun newOwnerAfterRestartDetectsPendingCleanupAndRetryCompletes() {
        runBlocking {
            val fake = FakeVaultBackend()
            fake.seed(session(1L))
            val first = MemberVaultOwner(fake)
            fake.clearPlan.add(VaultClearOutcome.Durable)
            assertEquals(VaultClearOutcome.Durable, first.invalidate())
            assertTrue(first.hasPendingClear())
            assertTrue(fake.hasPendingCleanup())

            val restarted = MemberVaultOwner(fake)
            assertTrue(restarted.hasPendingClear())
            assertEquals(
                VaultReadOutcome.Absent,
                restarted.read(restarted.beginAttempt()).freshOutcome(),
            )

            fake.clearPlan.add(VaultClearOutcome.Cleared)
            assertEquals(VaultClearOutcome.Cleared, restarted.retryPendingClear())
            assertFalse(restarted.hasPendingClear())
            assertTrue(fake.signedOutMarker)
            assertFalse(fake.hasRecord())
            assertFalse(fake.hasPendingCleanup())
            assertEquals(
                VaultReadOutcome.Absent,
                restarted.read(restarted.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun restartedOwnerBSignInWithDurableCleanupResolvesByReplacement() {
        runBlocking {
            val fake = FakeVaultBackend()
            fake.seed(session(1L))
            val first = MemberVaultOwner(fake)
            fake.clearPlan.add(VaultClearOutcome.Durable)
            assertEquals(VaultClearOutcome.Durable, first.invalidate())

            val restarted = MemberVaultOwner(fake)
            assertTrue(restarted.hasPendingClear())
            // Save pre-clear lands Durable again; a committed replacement save resolves pending.
            fake.clearPlan.add(VaultClearOutcome.Durable)
            assertEquals(
                MemberVaultSaveResult.Saved(pendingClearResolved = true),
                restarted.save(session(2L), restarted.beginAttempt()),
            )
            assertFalse(restarted.hasPendingClear())
            assertFalse(fake.signedOutMarker)
            assertEquals(session(2L), fake.record)
            assertNull(restarted.retryPendingClear())
            assertEquals(
                VaultReadOutcome.Restored(session(2L)),
                restarted.read(restarted.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun durablePendingClearWithFailedReplacementSaveKeepsRetry() {
        runBlocking {
            val fake = FakeVaultBackend()
            fake.seed(session(1L))
            val owner = MemberVaultOwner(fake)
            fake.clearPlan.add(VaultClearOutcome.Durable)
            assertEquals(VaultClearOutcome.Durable, owner.invalidate())

            val tokenB = owner.beginAttempt()
            fake.clearPlan.add(VaultClearOutcome.Durable)
            fake.savePlan.add(VaultWriteOutcome.Failed(VaultFailureReason.StorageInaccessible))
            assertEquals(
                MemberVaultSaveResult.Failed(
                    reason = VaultFailureReason.StorageInaccessible,
                    pendingClearResolved = false,
                ),
                owner.save(session(2L), tokenB),
            )
            assertTrue(owner.hasPendingClear())
            assertTrue(fake.signedOutMarker)
            assertTrue(fake.hasRecord())
            assertEquals(
                VaultReadOutcome.Absent,
                owner.read(owner.beginAttempt()).freshOutcome(),
            )

            fake.clearPlan.add(VaultClearOutcome.Cleared)
            assertEquals(VaultClearOutcome.Cleared, owner.retryPendingClear())
            assertFalse(owner.hasPendingClear())
            assertEquals(3, fake.clearCalls)
            assertFalse(fake.hasRecord())
        }
    }

    @Test
    fun staleRetryFromRestartedOwnerAfterBSavedCannotEraseB() {
        val fake = FakeVaultBackend()
        fake.seed(session(1L))
        val first = MemberVaultOwner(fake)
        fake.clearPlan.add(VaultClearOutcome.Durable)
        runBlocking { assertEquals(VaultClearOutcome.Durable, first.invalidate()) }

        val restarted = MemberVaultOwner(fake)
        assertTrue(restarted.hasPendingClear())

        val clearEntered = CountDownLatch(1)
        val releaseClear = CountDownLatch(1)
        fake.onClear = {
            clearEntered.countDown()
            releaseClear.await()
        }
        fake.clearPlan.add(VaultClearOutcome.Cleared)
        runBlocking {
            val tokenB = restarted.beginAttempt()
            val saveJob = async(Dispatchers.IO) { restarted.save(session(2L), tokenB) }
            await(clearEntered)
            // Captured while B's save owns the mutation; it must be fenced once B commits.
            val staleRetry = async(Dispatchers.IO) { restarted.retryPendingClear() }
            releaseClear.countDown()

            assertEquals(MemberVaultSaveResult.Saved(pendingClearResolved = true), saveJob.await())
            assertNull(staleRetry.await())
            assertFalse(restarted.hasPendingClear())
            assertEquals(session(2L), fake.record)
            assertEquals(
                VaultReadOutcome.Restored(session(2L)),
                restarted.read(restarted.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun failedSaveAfterPendingClearRollsBackToSignedOut() {
        runBlocking {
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
    }

    @Test
    fun pendingClearFailurePreventsSaveAndKeepsPending() {
        runBlocking {
            val fake = FakeVaultBackend()
            val owner = MemberVaultOwner(fake)
            fake.seed(session(1L))
            owner.beginInvalidation()
            val tokenB = owner.beginAttempt()
            fake.clearPlan.add(VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible))

            assertEquals(
                MemberVaultSaveResult.Failed(
                    reason = VaultFailureReason.StorageInaccessible,
                    pendingClearResolved = false,
                ),
                owner.save(session(2L), tokenB),
            )
            assertTrue(owner.hasPendingClear())
            assertEquals(0, fake.saveCalls)
            assertTrue(fake.hasRecord())
            assertEquals(
                VaultReadOutcome.Absent,
                owner.read(owner.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun delayedSaveWithStaleGenerationIsSkipped() {
        runBlocking {
            val fake = FakeVaultBackend()
            val owner = MemberVaultOwner(fake)
            fake.seed(session(1L))
            val delayedToken = owner.beginAttempt()

            assertEquals(VaultClearOutcome.Cleared, owner.invalidate())
            assertEquals(
                MemberVaultSaveResult.Skipped,
                owner.save(session(2L), delayedToken),
            )
            assertEquals(0, fake.saveCalls)
            assertEquals(
                VaultReadOutcome.Absent,
                owner.read(owner.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun lateReadAfterSignInIsStale() {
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

            val signInToken = owner.beginAttempt()
            releaseRead.countDown()

            assertEquals(MemberVaultReadResult.Stale, readJob.await())
            assertTrue(owner.isCurrent(signInToken))
            assertFalse(owner.isCurrent(readToken))
        }
    }

    @Test
    fun cancelledInvalidationStillCompletesDurably() {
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

    @Test
    fun retryAfterAccountBSavedCannotEraseB() {
        runBlocking {
            val fake = FakeVaultBackend()
            val owner = MemberVaultOwner(fake)
            fake.seed(session(1L))
            fake.clearPlan.add(VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible))
            assertTrue(owner.invalidate() is VaultClearOutcome.Failed)

            val tokenB = owner.beginAttempt()
            fake.clearPlan.add(VaultClearOutcome.Cleared)
            assertEquals(
                MemberVaultSaveResult.Saved(pendingClearResolved = true),
                owner.save(session(2L), tokenB),
            )

            assertNull(owner.retryPendingClear())
            assertFalse(owner.hasPendingClear())
            assertEquals(2, fake.clearCalls)
            assertEquals(
                VaultReadOutcome.Restored(session(2L)),
                owner.read(owner.beginAttempt()).freshOutcome(),
            )
        }
    }

    @Test
    fun synchronousSignInOrCancelInvalidationFencesInFlightSaveAndBlocksRestore() = runBlocking {
        val fake = FakeVaultBackend()
        fake.seed(session(1L))
        val owner = MemberVaultOwner(fake)
        val saveEntered = CountDownLatch(1)
        val releaseSave = CountDownLatch(1)
        fake.onSave = {
            saveEntered.countDown()
            releaseSave.await()
        }
        val token = owner.beginAttempt()
        val saveJob = async(Dispatchers.IO) { owner.save(session(2L), token) }
        await(saveEntered)

        // Sign-in start/cancel registers invalidation synchronously before any suspension.
        val invalidation = owner.beginInvalidation()
        releaseSave.countDown()

        assertEquals(MemberVaultSaveResult.Skipped, saveJob.await())
        assertTrue(owner.hasPendingClear())
        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
        assertEquals(VaultClearOutcome.Cleared, owner.completeInvalidation(invalidation))
        assertFalse(owner.hasPendingClear())
        assertEquals(
            VaultReadOutcome.Absent,
            owner.read(owner.beginAttempt()).freshOutcome(),
        )
        assertFalse(fake.hasRecord())
    }

    @Test
    fun processRegistryReturnsSameOwnerAndResetIsolates() {
        MemberVaultOwnerRegistry.resetForTests()
        try {
            var creations = 0
            val first = MemberVaultOwnerRegistry.forProcess {
                creations += 1
                FakeVaultBackend()
            }
            val second = MemberVaultOwnerRegistry.forProcess {
                creations += 1
                FakeVaultBackend()
            }
            assertSame(first, second)
            assertEquals(1, creations)

            MemberVaultOwnerRegistry.resetForTests()
            val third = MemberVaultOwnerRegistry.forProcess { FakeVaultBackend() }
            assertNotSame(first, third)
        } finally {
            MemberVaultOwnerRegistry.resetForTests()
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
        val savePlan = ArrayDeque<VaultWriteOutcome>()
        val clearPlan = ArrayDeque<VaultClearOutcome>()
        private val saveCallCount = AtomicInteger(0)
        private val clearCallCount = AtomicInteger(0)
        val saveCalls: Int get() = saveCallCount.get()
        val clearCalls: Int get() = clearCallCount.get()

        fun seed(session: MemberSession) {
            record = session
            signedOutMarker = false
        }

        fun hasRecord(): Boolean = record != null

        override fun hasPendingCleanup(): Boolean = signedOutMarker && record != null

        override fun read(): VaultReadOutcome {
            onRead?.invoke()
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
                    // Mirrors TokenVault's best-effort rollback to the previous record/marker.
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
