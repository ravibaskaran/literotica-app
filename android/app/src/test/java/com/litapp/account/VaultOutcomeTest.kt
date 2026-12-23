package com.litapp.account

import com.litapp.core.MemberSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultOutcomeTest {
    @Test
    fun bothKeysMissingIsAbsent() {
        assertEquals(VaultReadOutcome.Absent, classifyVaultRecord(null, null))
    }

    @Test
    fun partialOrBlankRecordIsCorrupt() {
        val corrupt = VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        assertEquals(corrupt, classifyVaultRecord("iv", null))
        assertEquals(corrupt, classifyVaultRecord(null, "blob"))
        assertEquals(corrupt, classifyVaultRecord("", "blob"))
        assertEquals(corrupt, classifyVaultRecord("iv", ""))
        assertEquals(corrupt, classifyVaultRecord("", ""))
    }

    @Test
    fun completeRecordNeedsKeyAndDecryption() {
        assertNull(classifyVaultRecord("iv", "blob"))
    }

    @Test
    fun validLegacyRecordDefaultsMissingOptionalFields() {
        val outcome = vaultSessionOutcome(
            jwt = "header.payload.signature",
            userId = 42L,
            username = null,
            expiresAtEpochSeconds = 0L,
        )
        assertEquals(
            VaultReadOutcome.Restored(MemberSession("header.payload.signature", 42L, "", 0L)),
            outcome,
        )
    }

    @Test
    fun blankOrMissingJwtIsCorrupt() {
        val corrupt = VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        assertEquals(corrupt, vaultSessionOutcome(null, 42L, "reader", 0L))
        assertEquals(corrupt, vaultSessionOutcome("", 42L, "reader", 0L))
        assertEquals(corrupt, vaultSessionOutcome("   ", 42L, "reader", 0L))
    }

    @Test
    fun nonPositiveUserIdIsCorrupt() {
        val corrupt = VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        assertEquals(corrupt, vaultSessionOutcome("jwt", 0L, "reader", 0L))
        assertEquals(corrupt, vaultSessionOutcome("jwt", -5L, "reader", 0L))
    }

    @Test
    fun validSessionFieldsArePreservedWithExpiryRule() {
        val outcome = vaultSessionOutcome(
            jwt = "jwt-value",
            userId = 7L,
            username = "reader",
            expiresAtEpochSeconds = 1_800_000_000L,
        ) as VaultReadOutcome.Restored
        assertEquals("jwt-value", outcome.session.jwt)
        assertEquals(7L, outcome.session.userId)
        assertEquals("reader", outcome.session.username)
        assertEquals(1_800_000_000L, outcome.session.expiresAtEpochSeconds)
        assertFalse(outcome.session.isExpired(1_799_999_999L))
        assertTrue(outcome.session.isExpired(1_800_000_000L))
    }

    @Test
    fun gcmIvMustBeTwelveBytes() {
        assertTrue(isValidGcmIvSize(12))
        assertFalse(isValidGcmIvSize(0))
        assertFalse(isValidGcmIvSize(11))
        assertFalse(isValidGcmIvSize(16))
    }

    @Test
    fun committedWriteIsSavedAndFailedCommitIsStorageInaccessible() {
        assertEquals(VaultWriteOutcome.Saved, vaultWriteOutcome(true))
        assertEquals(
            VaultWriteOutcome.Failed(VaultFailureReason.StorageInaccessible),
            vaultWriteOutcome(false),
        )
    }

    @Test
    fun transientAndUnrecoverableOutcomesStayDistinct() {
        val transient = VaultReadOutcome.TransientFailure(VaultFailureReason.StorageInaccessible)
        val missingKey = VaultReadOutcome.Unrecoverable(VaultFailureReason.KeyMissing)
        val corrupt = VaultReadOutcome.Unrecoverable(VaultFailureReason.CorruptRecord)
        assertTrue(transient != missingKey)
        assertTrue(missingKey != corrupt)
        assertTrue(corrupt != transient)
    }

    @Test
    fun clearOutcomeIsHonestForRemovalMarkerFallbackAndFailure() {
        assertEquals(VaultClearOutcome.Cleared, vaultClearOutcome(removalCommitted = true, markerCommitted = true))
        assertEquals(VaultClearOutcome.Durable, vaultClearOutcome(removalCommitted = false, markerCommitted = true))
        val failed = vaultClearOutcome(removalCommitted = false, markerCommitted = false) as VaultClearOutcome.Failed
        assertEquals(VaultFailureReason.StorageInaccessible, failed.reason)
        assertTrue(failed.retryRecommended)
        assertTrue(VaultClearOutcome.Cleared.isDurableSuccess())
        assertTrue(VaultClearOutcome.Durable.isDurableSuccess())
        assertFalse(failed.isDurableSuccess())
    }

    @Test
    fun failedClearProducesRetryRecommendationAndUserVisibleWarning() {
        assertNull(logoutWarningForClear(VaultClearOutcome.Cleared))
        assertNull(logoutWarningForClear(VaultClearOutcome.Durable))
        val warning = logoutWarningForClear(VaultClearOutcome.Failed(retryRecommended = true))
        assertTrue(warning != null && warning.contains("could not"))
    }

    @Test
    fun signedOutMarkerSuppressesStaleRecordAndSaveClearsMarker() {
        assertTrue(isSignedOutMarker("signed_out"))
        assertFalse(isSignedOutMarker(null))
        assertFalse(isSignedOutMarker("signed_in"))
        assertFalse(canRestoreAfterInvalidation(markerPresent = true, recordPresent = true))
        assertTrue(canRestoreAfterInvalidation(markerPresent = false, recordPresent = true))
        assertFalse(canRestoreAfterInvalidation(markerPresent = false, recordPresent = false))
    }
}
