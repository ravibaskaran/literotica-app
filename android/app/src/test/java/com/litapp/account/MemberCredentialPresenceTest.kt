package com.litapp.account

import com.litapp.core.MemberSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemberCredentialPresenceTest {
    private val session = MemberSession("token", 42L, "member", 1_000L)

    @Test
    fun readOutcomesMapToPresence() {
        assertEquals(
            MemberCredentialPresence.Present,
            credentialPresenceForReadOutcome(VaultReadOutcome.Restored(session)),
        )
        assertEquals(
            MemberCredentialPresence.Absent,
            credentialPresenceForReadOutcome(VaultReadOutcome.Absent),
        )
        VaultFailureReason.entries.forEach { reason ->
            assertEquals(
                MemberCredentialPresence.ReadFailed,
                credentialPresenceForReadOutcome(VaultReadOutcome.TransientFailure(reason)),
            )
            assertEquals(
                MemberCredentialPresence.ReadFailed,
                credentialPresenceForReadOutcome(VaultReadOutcome.Unrecoverable(reason)),
            )
        }
    }

    @Test
    fun hadCredentialDoesNotOverrideFreshReadOutcome() {
        assertEquals(
            MemberCredentialPresence.Present,
            credentialPresenceForReadOutcome(VaultReadOutcome.Restored(session), hadCredential = false),
        )
        assertEquals(
            MemberCredentialPresence.Absent,
            credentialPresenceForReadOutcome(VaultReadOutcome.Absent, hadCredential = true),
        )
        assertEquals(
            MemberCredentialPresence.ReadFailed,
            credentialPresenceForReadOutcome(
                VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible),
                hadCredential = true,
            ),
        )
    }

    @Test
    fun staleReadResultIsIgnored() {
        assertEquals(
            MemberCredentialPresence.Present,
            credentialPresenceForReadResult(
                MemberVaultReadResult.Fresh(VaultReadOutcome.Restored(session)),
            ),
        )
        assertEquals(
            MemberCredentialPresence.Absent,
            credentialPresenceForReadResult(MemberVaultReadResult.Fresh(VaultReadOutcome.Absent)),
        )
        assertNull(credentialPresenceForReadResult(MemberVaultReadResult.Stale))
    }

    @Test
    fun saveOnlyMovesPresenceOnSuccess() {
        assertEquals(
            MemberCredentialPresence.Present,
            credentialPresenceAfterSave(MemberVaultSaveResult.Saved(pendingClearResolved = false)),
        )
        assertNull(
            credentialPresenceAfterSave(
                MemberVaultSaveResult.Failed(VaultFailureReason.StorageInaccessible, pendingClearResolved = false),
            ),
        )
        assertNull(credentialPresenceAfterSave(MemberVaultSaveResult.Skipped))
    }

    @Test
    fun clearMapsDurableSuccessToAbsentAndFailureKeepsPresent() {
        assertEquals(MemberCredentialPresence.Absent, credentialPresenceAfterClear(VaultClearOutcome.Cleared))
        assertEquals(MemberCredentialPresence.Absent, credentialPresenceAfterClear(VaultClearOutcome.Durable))
        assertEquals(
            MemberCredentialPresence.Present,
            credentialPresenceAfterClear(VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible)),
        )
        assertEquals(MemberCredentialPresence.Present, credentialPresenceAfterClear(null))
    }

    @Test
    fun clearAttemptPreservesReadFailedStateWhenClearFails() {
        val failed = VaultClearOutcome.Failed(VaultFailureReason.StorageInaccessible)
        assertEquals(
            MemberCredentialPresence.ReadFailed,
            credentialPresenceAfterClearAttempt(failed, MemberCredentialPresence.ReadFailed),
        )
        assertEquals(
            MemberCredentialPresence.ReadFailed,
            credentialPresenceAfterClearAttempt(null, MemberCredentialPresence.ReadFailed),
        )
        assertEquals(
            MemberCredentialPresence.Present,
            credentialPresenceAfterClearAttempt(failed, MemberCredentialPresence.Present),
        )
        assertEquals(
            MemberCredentialPresence.Absent,
            credentialPresenceAfterClearAttempt(VaultClearOutcome.Cleared, MemberCredentialPresence.ReadFailed),
        )
        assertEquals(
            MemberCredentialPresence.Absent,
            credentialPresenceAfterClearAttempt(VaultClearOutcome.Durable, MemberCredentialPresence.Present),
        )
    }

    @Test
    fun removalOfferedOnlyWhenCredentialExistsOrReadFailed() {
        assertTrue(canOfferRemoveSavedLogin(MemberCredentialPresence.Present))
        assertTrue(canOfferRemoveSavedLogin(MemberCredentialPresence.ReadFailed))
        assertFalse(canOfferRemoveSavedLogin(MemberCredentialPresence.Checking))
        assertFalse(canOfferRemoveSavedLogin(MemberCredentialPresence.Absent))
    }

    @Test
    fun presenceLabelsAreConciseAndDistinct() {
        assertEquals("Checking saved login", credentialPresenceLabel(MemberCredentialPresence.Checking))
        assertEquals("No saved login", credentialPresenceLabel(MemberCredentialPresence.Absent))
        assertEquals("Saved login on this device", credentialPresenceLabel(MemberCredentialPresence.Present))
        assertEquals("Saved login could not be read", credentialPresenceLabel(MemberCredentialPresence.ReadFailed))
    }

    @Test
    fun readFailureMessagesSeparateUnavailableStorageFromUnusableRecord() {
        val storageCopy = "Couldn't read saved login storage. It was not erased. Try again."
        val recordCopy = "Saved login could not be read and needs to be removed or signed in again."
        listOf(
            VaultFailureReason.StorageInaccessible,
            VaultFailureReason.KeyStoreUnavailable,
            VaultFailureReason.EncryptionFailed,
            VaultFailureReason.Unknown,
            null,
        ).forEach { reason ->
            val message = credentialReadFailureMessage(reason)
            assertEquals(storageCopy, message)
            assertFalse(message.contains("KeyStore"))
            assertFalse(message.contains("Exception"))
        }
        listOf(VaultFailureReason.KeyMissing, VaultFailureReason.CorruptRecord).forEach { reason ->
            val message = credentialReadFailureMessage(reason)
            assertEquals(recordCopy, message)
            assertFalse(message.contains("KeyMissing"))
            assertFalse(message.contains("Corrupt"))
        }
    }
}
